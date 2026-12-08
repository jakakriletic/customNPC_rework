package noppes.npcs.rework.skin;

import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URL;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStreamImpl;

/** M12.2 / Q567. No Minecraft/GL types and no work on an admitting thread.
 * Four fixed workers, bounded FIFO admission, one watchdog (never a replacement
 * downloader). DNS and third-party ImageIO plugins are not interruptible sandboxes.
 */
public final class SkinLoader implements AutoCloseable {
    public static final int WORKERS = 4, QUEUE = 64, CAPACITY = 1024;
    public static final int MAX_BODY = 8 * 1024 * 1024, MAX_SIDE = 2048;
    public static final long MAX_PIXELS = 4194304L, MEMORY = 64L * 1024 * 1024;
    public static final long ATTEMPT_NS = 15000000000L, TOTAL_NS = 25000000000L;
    public enum State { QUEUED, DOWNLOADING, DECODED, UPLOADED, FAILED, CANCELLED }
    /** M12.3: where the decoded bytes came from. */
    public enum Source { NETWORK, DISK, REVALIDATED, STALE }

    public static final class Ticket {
        public final String url;
        public final long admittedNs = System.nanoTime();
        public volatile State state = State.QUEUED;
        public volatile Source source;
        public volatile String failure = "";
        /** A resource reload asks the server even for a fresh disk entry (Q587). */
        public final boolean revalidate;
        private SkinDiskCache.Meta meta; // worker only
        public volatile int attempts, width, height;
        public volatile long startedNs, decodedNs, bytesRead;
        private volatile BufferedImage image;
        private volatile HttpURLConnection connection;
        private volatile long deadline;
        private volatile boolean cancelled;
        private boolean dispatched, running;
        private long reserved;
        private Ticket(String url, boolean revalidate) { this.url = url; this.revalidate = revalidate; }
        public boolean pending() { return state == State.QUEUED || state == State.DOWNLOADING || state == State.DECODED; }
    }

    private final Proxy proxy;
    private final Map<String, Ticket> active = new LinkedHashMap<String, Ticket>();
    private final ArrayBlockingQueue<Ticket> queue = new ArrayBlockingQueue<Ticket>(QUEUE);
    private final Object decodeLock = new Object();
    private final List<Thread> threads = new ArrayList<Thread>();
    private volatile boolean closed;
    private boolean started;
    private long reserved, peakReserved;
    private int peakActive, peakQueue, working, peakWorking;
    private static final AtomicInteger IDS = new AtomicInteger();
    private final SkinDiskCache cache;
    public SkinLoader(Proxy proxy) { this(proxy, null); }
    /** A null cache is the M12.2 memory-only path. */
    public SkinLoader(Proxy proxy, SkinDiskCache cache) { this.proxy = proxy == null ? Proxy.NO_PROXY : proxy; this.cache = cache; }
    public SkinDiskCache cache() { return cache; }

    public Ticket admit(String url) { return admit(url, false); }
    /** Null is backpressure, not failure. The texture retries on later frames.
     * The active register never evicts queued requests in favour of new ones. */
    public synchronized Ticket admit(String url, boolean revalidate) {
        if (closed) { return null; }
        Ticket old = active.get(url);
        if (old != null) { return old.cancelled ? null : old; }
        if (active.size() >= CAPACITY) { return null; }
        Ticket t = new Ticket(url, revalidate); active.put(url, t);
        peakActive = Math.max(peakActive, active.size());
        if (!started) { start(); }
        pump(); return t;
    }
    private void start() {
        started = true;
        for (int i = 0; i < WORKERS; i++) {
            Thread worker = new Thread(() -> work(), "RwSkin-worker-" + IDS.incrementAndGet());
            worker.setDaemon(true); threads.add(worker); worker.start();
        }
        Thread watchdog = new Thread(() -> watch(), "RwSkin-watchdog-" + IDS.incrementAndGet());
        watchdog.setDaemon(true); threads.add(watchdog); watchdog.start();
    }
    private void pump() {
        for (Ticket t : active.values()) {
            if (!t.dispatched && !t.cancelled && t.state == State.QUEUED) {
                if (!queue.offer(t)) { break; }
                t.dispatched = true; peakQueue = Math.max(peakQueue, queue.size());
            }
        }
    }
    private void work() {
        while (!closed) {
            Ticket t;
            try { t = queue.take(); } catch (InterruptedException e) { continue; }
            synchronized (this) {
                if (t.cancelled) { retire(t); continue; }
                t.running = true; working++; peakWorking = Math.max(peakWorking, working);
                t.startedNs = System.nanoTime(); t.state = State.DOWNLOADING; pump();
            }
            try { run(t); }
            finally {
                synchronized (this) {
                    t.running = false; working--;
                    if (t.cancelled) { t.state = State.CANCELLED; }
                    if (t.state != State.DECODED) { release(t); retire(t); }
                    notifyAll();
                }
            }
        }
    }
    private void run(Ticket t) {
        long total = t.startedNs + TOTAL_NS;
        if (cache != null) {
            // M12.3: disk work on this worker only, inside the same active deadline.
            t.deadline = total;
            try {
                SkinDiskCache.Meta m = cache.head(t.url);
                if (m != null && !t.revalidate && m.fresh(cache.now())) {
                    Stored stored = cached(t, m);
                    if (stored != null) { t.source = Source.DISK; decoded(t, stored.image); cache.counted("hit"); return; }
                    m = null;
                }
                t.meta = m;
            } catch (IOException | RuntimeException e) {
                synchronized (this) { release(t); if (!t.cancelled) { t.failure = e.getClass().getSimpleName() + ": " + e.getMessage(); t.state = State.FAILED; } }
                return;
            }
        }
        for (int attempt = 0; attempt < 2; attempt++) {
            t.attempts = attempt + 1;
            t.deadline = Math.min(total, System.nanoTime() + ATTEMPT_NS);
            try {
                decoded(t, fetch(t));
                return;
            } catch (IOException | RuntimeException e) {
                synchronized (this) { release(t); }
                if (t.cancelled) { return; }
                if (e instanceof Gone && cache != null) { cache.remove(t.url); t.meta = null; }
                if (e instanceof Permanent || attempt == 1 || System.nanoTime() + 1000000000L >= total) {
                    // RFC 9111 §4.2.4: a stored response may be served stale when the
                    // origin cannot be reached, unless it forbade that (Q586).
                    if (!(e instanceof Permanent) && t.meta != null && t.meta.staleOnError) {
                        t.deadline = System.nanoTime() + ATTEMPT_NS;
                        try {
                            Stored stored = cached(t, t.meta);
                            if (stored != null) { t.source = Source.STALE; decoded(t, stored.image); cache.counted("stale"); return; }
                        } catch (IOException | RuntimeException ignored) { synchronized (this) { release(t); } }
                    }
                    synchronized (this) {
                        if (!t.cancelled) { t.failure = e.getClass().getSimpleName() + ": " + e.getMessage(); t.state = State.FAILED; }
                    }
                    return;
                }
                // Retry delay consumes the same total active deadline. No scheduled queue grows.
                t.deadline = total;
                synchronized (this) {
                    long until = System.nanoTime() + 1000000000L;
                    while (!t.cancelled && !closed && System.nanoTime() < until) {
                        try { wait(Math.max(1, (until - System.nanoTime()) / 1000000L)); }
                        catch (InterruptedException ignored) { }
                    }
                }
            }
        }
    }
    private BufferedImage fetch(Ticket t) throws IOException {
        URL url;
        try { url = new URL(t.url); } catch (IOException e) { throw new Permanent("URL", e); }
        for (int redirects = 0; ; redirects++) {
            check(t);
            if (!url.getProtocol().equals("http") && !url.getProtocol().equals("https")) { throw new Permanent("HTTP/HTTPS only"); }
            HttpURLConnection c = (HttpURLConnection) url.openConnection(proxy);
            t.connection = c;
            try {
                c.setInstanceFollowRedirects(false); c.setUseCaches(false);
                c.setConnectTimeout(timeout(t)); c.setReadTimeout(timeout(t));
                c.setRequestProperty("User-Agent", "CustomNPCs-Rework/1.12.2");
                c.setRequestProperty("Accept", "image/*");
                // JDK8 KeepAliveStream.close() can hand an incomplete response
                // to its asynchronous cleaner instead of closing the socket.
                // A retry can then overlap that response or outlive our deadline.
                // Use a nonpersistent response for this bounded URL job only;
                // leave Minecraft's other HTTP users and global properties alone.
                c.setRequestProperty("Connection", "close");
                SkinDiskCache.Meta m = t.meta;
                if (m != null) {
                    if (!m.etag.isEmpty()) { c.setRequestProperty("If-None-Match", m.etag); }
                    if (!m.lastModified.isEmpty()) { c.setRequestProperty("If-Modified-Since", m.lastModified); }
                }
                int status = c.getResponseCode(); check(t);
                if (status == 304) {
                    if (m == null) { throw new Permanent("unexpected 304"); }
                    SkinDiskCache.Policy policy = policy(c);
                    Stored stored = cached(t, m);
                    // Damaged stored body: the next attempt asks without validators.
                    if (stored == null) { t.meta = null; throw new IOException("cache entry"); }
                    cache.refresh(m, policy, stored.body, this::keep);
                    t.source = Source.REVALIDATED; cache.counted("revalidated"); return stored.image;
                }
                if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                    String location = c.getHeaderField("Location");
                    if (redirects >= 5 || location == null) { throw new Permanent("redirect limit/location"); }
                    url = new URL(url, location); continue;
                }
                if (status / 100 != 2) {
                    if (status == 408 || status == 429 || status >= 500) { throw new IOException("HTTP " + status); }
                    if (status == 404 || status == 410) { throw new Gone("HTTP " + status); }
                    throw new Permanent("HTTP " + status);
                }
                long declared = c.getContentLengthLong();
                if (declared > MAX_BODY) { throw new Permanent("body length"); }
                int capacity = declared < 0 ? MAX_BODY : (int) declared;
                reserve(t, capacity);
                byte[] body = new byte[capacity]; int length = 0;
                try (InputStream in = c.getInputStream()) {
                    while (true) {
                        check(t); c.setReadTimeout(timeout(t));
                        if (length == body.length) {
                            int extra = in.read(); if (extra < 0) { break; }
                            t.bytesRead++; throw new Permanent(capacity == MAX_BODY ? "body bytes" : "body length mismatch");
                        }
                        int got = in.read(body, length, Math.min(8192, body.length - length));
                        if (got < 0) { break; } length += got; t.bytesRead += got;
                    }
                }
                check(t);
                // One decoder at a time prevents four encoded-body reservations from
                // deadlocking while all request two 16 MiB rasters. Upload releases ready memory.
                BufferedImage image;
                synchronized (decodeLock) { check(t); image = decode(t, body, length); }
                // Only bytes that passed every limit and decoded are published (Q584).
                if (cache != null && status == 200) { cache.store(t.url, policy(c), body, length, this::keep); }
                t.source = Source.NETWORK; return image;
            } finally { t.connection = null; c.disconnect(); }
        }
    }
    private void decoded(Ticket t, BufferedImage image) throws IOException {
        synchronized (this) {
            check(t);
            t.image = image; resizeReservation(t, 4L * image.getWidth() * image.getHeight());
            t.width = image.getWidth(); t.height = image.getHeight();
            t.decodedNs = System.nanoTime(); t.state = State.DECODED;
        }
    }
    private static final class Stored {
        final BufferedImage image; final byte[] body;
        Stored(BufferedImage image, byte[] body) { this.image = image; this.body = body; }
    }
    /** Verified stored bytes through the same limits/decoder; null means the
     * entry was bad, removed, and its reservation released. */
    private Stored cached(Ticket t, SkinDiskCache.Meta m) throws IOException {
        reserve(t, m.length());
        byte[] body = cache.body(m);
        if (body == null) { synchronized (this) { release(t); } return null; }
        try {
            synchronized (decodeLock) { check(t); return new Stored(decode(t, body, body.length), body); }
        } catch (Permanent e) {
            if (closed || t.cancelled) { throw e; }
            cache.rejected(m); synchronized (this) { release(t); } return null;
        }
    }
    private SkinDiskCache.Policy policy(HttpURLConnection c) {
        return SkinDiskCache.Policy.of(joined(c, "Cache-Control"), c.getHeaderField("Expires"), c.getHeaderField("Date"),
            c.getHeaderField("Age"), joined(c, "Vary"), c.getHeaderField("ETag"), c.getHeaderField("Last-Modified"), cache.now());
    }
    private static String joined(HttpURLConnection c, String name) {
        List<String> values = null;
        for (Map.Entry<String, List<String>> e : c.getHeaderFields().entrySet()) {
            if (name.equalsIgnoreCase(e.getKey())) { values = e.getValue(); }
        }
        if (values == null || values.isEmpty()) { return null; }
        StringBuilder b = new StringBuilder();
        for (String v : values) { if (b.length() > 0) { b.append(','); } b.append(v); }
        return b.toString();
    }
    /** Cache files of URLs that are queued or in flight are never evicted. */
    private synchronized java.util.Set<String> keep() {
        java.util.Set<String> names = new java.util.HashSet<String>();
        for (String url : active.keySet()) { names.add(SkinDiskCache.name(url)); }
        return names;
    }
    private BufferedImage decode(Ticket t, byte[] body, int length) throws IOException {
        try (ByteImageInput in = new ByteImageInput(body, length)) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) { throw new Permanent("not an image"); }
            ImageReader reader = readers.next();
            BufferedImage source = null;
            try {
                reader.setInput(in, true, true);
                int w, h;
                try { w = reader.getWidth(0); h = reader.getHeight(0); }
                catch (IOException | RuntimeException e) { throw new Permanent("image header", e); }
                long pixels = (long) w * h;
                if (w < 1 || h < 1 || w > MAX_SIDE || h > MAX_SIDE || pixels > MAX_PIXELS) { throw new Permanent("image dimensions"); }
                // Encoded buffer + decoder raster + original CNPC-compatible ARGB copy.
                reserve(t, body.length + 8L * pixels); check(t);
                try { source = reader.read(0); }
                catch (IOException | RuntimeException e) { throw new Permanent("image decode", e); }
                check(t);
                if (source == null || source.getWidth() != w || source.getHeight() != h) { throw new Permanent("image decode"); }
                BufferedImage argb = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                Graphics g = argb.getGraphics();
                try { g.drawImage(source, 0, 0, null); } finally { g.dispose(); }
                return argb;
            } finally { if (source != null) { source.flush(); } reader.dispose(); }
        }
    }
    private int timeout(Ticket t) throws IOException {
        check(t); return (int) Math.max(1, Math.min(5000, (t.deadline - System.nanoTime() + 999999L) / 1000000L));
    }
    private void check(Ticket t) throws IOException {
        if (closed || t.cancelled) { throw new Permanent("cancelled"); }
        if (System.nanoTime() >= t.deadline) { throw new IOException("active deadline"); }
    }
    private synchronized void reserve(Ticket t, long want) throws IOException {
        while (reserved - t.reserved + want > MEMORY) {
            check(t);
            try { wait(50); } catch (InterruptedException e) { check(t); }
        }
        check(t); resizeReservation(t, want);
    }
    private void resizeReservation(Ticket t, long want) {
        reserved += want - t.reserved; t.reserved = want; peakReserved = Math.max(peakReserved, reserved); notifyAll();
    }
    private void release(Ticket t) {
        t.image = null; resizeReservation(t, 0);
    }
    private void retire(Ticket t) {
        if (active.get(t.url) == t) { active.remove(t.url); } pump();
    }
    /** Called by the GL owner, which must not retain the returned image. */
    public synchronized BufferedImage ready(Ticket t) { return t != null && !t.cancelled && t.state == State.DECODED ? t.image : null; }
    public synchronized void uploaded(Ticket t) {
        if (t == null || t.cancelled || t.state != State.DECODED) { return; }
        t.state = State.UPLOADED; release(t); retire(t);
    }
    /** Never disconnect/close a network stream on the render thread. */
    public synchronized void cancel(Ticket t) {
        if (t == null || t.state == State.CANCELLED) { return; }
        t.cancelled = true; t.state = State.CANCELLED;
        if (!t.running) { queue.remove(t); release(t); retire(t); }
        notifyAll();
    }
    private void watch() {
        while (!closed) {
            List<HttpURLConnection> expired = new ArrayList<HttpURLConnection>();
            synchronized (this) {
                long now = System.nanoTime();
                for (Ticket t : active.values()) {
                    HttpURLConnection c = t.connection;
                    if (c != null && (t.cancelled || now >= t.deadline)) { expired.add(c); }
                }
            }
            for (HttpURLConnection c : expired) { c.disconnect(); }
            try { Thread.sleep(50); } catch (InterruptedException ignored) { }
        }
    }
    public synchronized long reservedBytes() { return reserved; }
    public synchronized long peakReservedBytes() { return peakReserved; }
    public synchronized int activeCount() { return active.size(); }
    public synchronized int peakActiveCount() { return peakActive; }
    public synchronized int queuedCount() { return queue.size(); }
    public synchronized int peakQueuedCount() { return peakQueue; }
    public synchronized int workingCount() { return working; }
    public synchronized int peakWorkingCount() { return peakWorking; }
    /** Primarily for deterministic controller-owned unit cleanup. No replacement threads. */
    @Override public synchronized void close() {
        for (Ticket t : new ArrayList<Ticket>(active.values())) { cancel(t); }
        closed = true; notifyAll(); for (Thread t : threads) { t.interrupt(); }
    }
    private static class Permanent extends IOException {
        Permanent(String message) { super(message); }
        Permanent(String message, Throwable cause) { super(message, cause); }
    }
    /** 404/410: the stored entry is no longer valid either. */
    private static final class Gone extends Permanent { Gone(String message) { super(message); } }
    /** Bounded encoded bytes without ImageIO's second encoded-body memory/disk cache. */
    private static final class ByteImageInput extends ImageInputStreamImpl {
        private final byte[] data; private final int length;
        ByteImageInput(byte[] data, int length) { this.data = data; this.length = length; }
        @Override public int read() throws IOException {
            checkClosed(); bitOffset = 0; return streamPos >= length ? -1 : data[(int) streamPos++] & 255;
        }
        @Override public int read(byte[] target, int offset, int count) throws IOException {
            checkClosed(); bitOffset = 0;
            if (offset < 0 || count < 0 || offset > target.length - count) { throw new IndexOutOfBoundsException(); }
            if (count == 0) { return 0; }
            if (streamPos >= length) { return -1; }
            int n = (int) Math.min(count, length - streamPos);
            System.arraycopy(data, (int) streamPos, target, offset, n); streamPos += n; return n;
        }
        @Override public long length() { return length; }
    }
}
