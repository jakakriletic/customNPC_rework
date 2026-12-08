package noppes.npcs.rework.skin;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** M12.3 / Q583-Q590. Disk cache of validated URL skin bytes, used only on
 * SkinLoader workers (never on the render thread). One file per exact URL:
 * SHA-256(URL UTF-8).skin with the URL, freshness, validators and SHA-256 of the
 * body. Written to a private temp file and published by an atomic rename.
 * A bad entry is removed and the network is used; an unusable directory leaves
 * the loader on its memory path. Only own inactive entries are evicted.
 */
public final class SkinDiskCache {
    public static final long DEFAULT_LIMIT = 256L * 1024 * 1024;
    /** No explicit freshness and no validator (RFC 9111 heuristic, Q585). */
    public static final long HEURISTIC_MS = 24L * 3600 * 1000;
    /** Explicit lifetimes are capped so a mutable URL is never locked longer (Q585). */
    public static final long MAX_FRESH_MS = 7L * 24 * 3600 * 1000;
    static final int MAGIC = 0x52575331; // "RWS1"
    static final int MAX_URL = 8192, MAX_VALIDATOR = 1024;
    private static final String SUFFIX = ".skin";
    private static final long STALE_TEMP_MS = 10L * 60 * 1000;

    /** Freshness and storage decision for one response (RFC 9111 §4.2, §5.2). */
    public static final class Policy {
        public final boolean store, staleOnError;
        public final long freshUntil;
        public final String etag, lastModified;
        Policy(boolean store, boolean staleOnError, long freshUntil, String etag, String lastModified) {
            this.store = store; this.staleOnError = staleOnError; this.freshUntil = freshUntil;
            this.etag = etag == null ? "" : etag; this.lastModified = lastModified == null ? "" : lastModified;
        }
        /** Private cache rules for one fixed request shape (GET, Accept image/*,
         * fixed User-Agent). Header values may be null. */
        public static Policy of(String cacheControl, String expires, String date, String age, String vary,
                                String etag, String lastModified, long now) {
            boolean store = true, noCache = false, mustRevalidate = false; long maxAge = -1;
            if (cacheControl != null) {
                for (String raw : cacheControl.split(",")) {
                    String d = raw.trim().toLowerCase(Locale.ROOT);
                    if (d.equals("no-store")) { store = false; }
                    else if (d.equals("no-cache") || d.startsWith("no-cache=")) { noCache = true; }
                    else if (d.equals("must-revalidate") || d.equals("proxy-revalidate")) { mustRevalidate = true; }
                    else if (d.startsWith("max-age=")) {
                        try { maxAge = Math.max(0, Long.parseLong(unquote(d.substring(8)))); } catch (NumberFormatException e) { maxAge = 0; }
                    }
                }
            }
            if (vary != null) {
                for (String raw : vary.split(",")) {
                    String f = raw.trim().toLowerCase(Locale.ROOT);
                    // The request never changes these; any other variant is not reusable.
                    if (!f.isEmpty() && !f.equals("accept") && !f.equals("user-agent") && !f.equals("accept-encoding")) { store = false; }
                }
            }
            if (etag != null && etag.length() > MAX_VALIDATOR) { etag = null; }
            if (lastModified != null && lastModified.length() > MAX_VALIDATOR) { lastModified = null; }
            boolean validator = (etag != null && !etag.isEmpty()) || (lastModified != null && !lastModified.isEmpty());
            long lifetime;
            if (noCache) { lifetime = 0; }
            else if (maxAge >= 0) {
                long ageSeconds = 0;
                if (age != null) { try { ageSeconds = Math.max(0, Long.parseLong(age.trim())); } catch (NumberFormatException ignored) { } }
                lifetime = Math.max(0, maxAge - ageSeconds) * 1000L;
            } else if (expires != null) {
                long e = parseDate(expires), d = date == null ? now : parseDate(date);
                lifetime = e < 0 || d < 0 ? 0 : Math.max(0, e - d);
            } else { lifetime = validator ? 0 : HEURISTIC_MS; }
            lifetime = Math.min(lifetime, MAX_FRESH_MS);
            return new Policy(store, !noCache && !mustRevalidate, now + lifetime, etag, lastModified);
        }
        private static String unquote(String s) { return s.startsWith("\"") && s.endsWith("\"") && s.length() > 1 ? s.substring(1, s.length() - 1) : s; }
    }

    /** Header of a stored entry. The body is read and verified separately. */
    public static final class Meta {
        public final String url, etag, lastModified;
        public final long stored, freshUntil;
        public final boolean staleOnError;
        final int length; final byte[] sha; final long offset; final File file;
        Meta(String url, long stored, long freshUntil, boolean staleOnError, String etag, String lastModified,
             int length, byte[] sha, long offset, File file) {
            this.url = url; this.stored = stored; this.freshUntil = freshUntil; this.staleOnError = staleOnError;
            this.etag = etag; this.lastModified = lastModified; this.length = length; this.sha = sha;
            this.offset = offset; this.file = file;
        }
        /** A clock that went backwards is treated as stale (revalidate). */
        public boolean fresh(long now) { return now >= stored && now < freshUntil; }
        public int length() { return length; }
    }

    private final File dir;
    private final long limit;
    private final LongSupplier clock;
    private final Map<String, long[]> index = new HashMap<String, long[]>(); // name -> {bytes, lastUse}
    private boolean scanned, unavailable;
    private long bytes;
    private int hits, revalidated, stale, writes, writeFailures, corrupt, evictions, removed;

    public SkinDiskCache(File dir, long limit) { this(dir, limit, System::currentTimeMillis); }
    public SkinDiskCache(File dir, long limit, LongSupplier clock) { this.dir = dir; this.limit = limit; this.clock = clock; }
    public long now() { return clock.getAsLong(); }
    public File directory() { return dir; }

    public static String name(String url) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(url.getBytes(StandardCharsets.UTF_8));
            StringBuilder b = new StringBuilder(64 + SUFFIX.length());
            for (byte v : h) { b.append(Character.forDigit((v >> 4) & 15, 16)).append(Character.forDigit(v & 15, 16)); }
            return b.append(SUFFIX).toString();
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    private static boolean own(String n) { return n.length() == 64 + SUFFIX.length() && n.endsWith(SUFFIX) && n.substring(0, 64).matches("[0-9a-f]{64}"); }
    private static boolean ownTemp(String n) { return n.length() > 65 && n.endsWith(".tmp") && n.substring(0, 64).matches("[0-9a-f]{64}") && n.charAt(64) == '.'; }

    /** First use on a worker: create/inspect the directory and index own files. */
    private synchronized boolean ready() {
        if (scanned) { return !unavailable; }
        scanned = true;
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) { unavailable = true; return false; }
        File[] files = dir.listFiles();
        if (files == null) { unavailable = true; return false; }
        long now = now();
        for (File f : files) {
            String n = f.getName();
            if (own(n) && f.isFile()) { index.put(n, new long[]{f.length(), f.lastModified()}); bytes += f.length(); }
            // Leftover of an interrupted write by this or an earlier client.
            else if (ownTemp(n) && f.isFile() && now - f.lastModified() > STALE_TEMP_MS) { f.delete(); }
        }
        return true;
    }

    /** Returns null when absent or bad; a bad own entry is removed. */
    public Meta head(String url) {
        if (!ready()) { return null; }
        String n = name(url); File f = new File(dir, n);
        // Another client sharing the directory may have published it after our scan.
        if (!f.isFile()) { synchronized (this) { forget(n); } return null; }
        synchronized (this) { if (!index.containsKey(n)) { index.put(n, new long[]{f.length(), f.lastModified()}); bytes += f.length(); } }
        try (DataInputStream in = new DataInputStream(new FileInputStream(f))) {
            if (in.readInt() != MAGIC) { throw new IOException("magic"); }
            String stored = text(in, MAX_URL);
            long at = in.readLong(), until = in.readLong(); int flags = in.readUnsignedByte();
            String etag = text(in, MAX_VALIDATOR), modified = text(in, MAX_VALIDATOR);
            int length = in.readInt(); byte[] sha = new byte[32]; in.readFully(sha);
            long offset = 4 + 4 + utf(stored) + 8 + 8 + 1 + 4 + utf(etag) + 4 + utf(modified) + 4 + 32;
            if (!stored.equals(url)) { throw new IOException("identity"); }
            if (length < 1 || length > SkinLoader.MAX_BODY || f.length() != offset + length) { throw new IOException("length"); }
            return new Meta(stored, at, until, (flags & 1) != 0, etag, modified, length, sha, offset, f);
        } catch (IOException | RuntimeException e) { bad(n); return null; }
    }
    /** Verified body bytes, or null (entry removed). Caller reserved meta.length(). */
    public byte[] body(Meta m) {
        String n = m.file.getName();
        try (InputStream in = new FileInputStream(m.file)) {
            long skip = m.offset;
            while (skip > 0) { long s = in.skip(skip); if (s <= 0) { throw new IOException("short"); } skip -= s; }
            byte[] b = new byte[m.length]; int at = 0;
            while (at < b.length) { int got = in.read(b, at, b.length - at); if (got < 0) { throw new IOException("short"); } at += got; }
            if (in.read() >= 0 || !Arrays.equals(sha(b, b.length), m.sha)) { throw new IOException("digest"); }
            touch(n, m.file); return b;
        } catch (IOException | RuntimeException e) { bad(n); return null; }
    }
    /** The decoded image of an otherwise intact entry was rejected. */
    public void rejected(Meta m) { bad(m.file.getName()); }

    /** Publish validated bytes. Failure leaves the existing entry untouched. */
    public void store(String url, Policy p, byte[] body, int length, Supplier<Set<String>> keep) {
        if (!p.store) { remove(url); return; }
        if (url.getBytes(StandardCharsets.UTF_8).length > MAX_URL || !ready()) { return; }
        String n = name(url); File target = new File(dir, n), tmp = null;
        try {
            ByteArrayOutputStream head = new ByteArrayOutputStream(256);
            DataOutputStream h = new DataOutputStream(head);
            h.writeInt(MAGIC); text(h, url); h.writeLong(now()); h.writeLong(p.freshUntil); h.writeByte(p.staleOnError ? 1 : 0);
            text(h, p.etag); text(h, p.lastModified); h.writeInt(length); h.write(sha(body, length)); h.flush();
            tmp = File.createTempFile(n.substring(0, 64) + ".", ".tmp", dir);
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                head.writeTo(out); out.write(body, 0, length); out.getFD().sync();
            }
            try { Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException e) { Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING); }
            tmp = null;
            synchronized (this) {
                long[] old = index.put(n, new long[]{target.length(), now()});
                bytes += target.length() - (old == null ? 0 : old[0]); writes++;
            }
            trim(keep);
        } catch (IOException | RuntimeException e) {
            synchronized (this) { writeFailures++; }
        } finally { if (tmp != null) { tmp.delete(); } }
    }
    /** 304: keep the verified body, replace freshness and validators. */
    public void refresh(Meta m, Policy p, byte[] body, Supplier<Set<String>> keep) {
        String etag = p.etag.isEmpty() ? m.etag : p.etag, modified = p.lastModified.isEmpty() ? m.lastModified : p.lastModified;
        store(m.url, new Policy(p.store, p.staleOnError, p.freshUntil, etag, modified), body, body.length, keep);
    }
    public void remove(String url) {
        if (!ready()) { return; }
        String n = name(url); File f = new File(dir, n);
        if (!f.exists()) { synchronized (this) { forget(n); } return; }
        if (f.delete() || !f.exists()) { synchronized (this) { forget(n); removed++; } }
    }
    private void bad(String n) {
        new File(dir, n).delete();
        synchronized (this) { forget(n); corrupt++; }
    }
    private void forget(String n) { long[] old = index.remove(n); if (old != null) { bytes -= old[0]; } }
    private void touch(String n, File f) {
        long now = now(); f.setLastModified(now);
        synchronized (this) { long[] e = index.get(n); if (e != null) { e[1] = now; } }
    }
    /** Least recently used own entries first; never an active URL. */
    private void trim(Supplier<Set<String>> active) {
        synchronized (this) { if (bytes <= limit) { return; } }
        Set<String> keep = active.get(); // outside our lock: the loader lock is taken inside
        while (true) {
            String victim = null;
            synchronized (this) {
                if (bytes <= limit) { return; }
                long oldest = Long.MAX_VALUE;
                for (Map.Entry<String, long[]> e : index.entrySet()) {
                    if (keep.contains(e.getKey()) || e.getValue()[1] >= oldest) { continue; }
                    oldest = e.getValue()[1]; victim = e.getKey();
                }
                if (victim == null) { return; }
            }
            File f = new File(dir, victim);
            boolean gone = f.delete() || !f.exists();
            synchronized (this) { if (gone) { forget(victim); evictions++; } else { long[] e = index.get(victim); if (e != null) { e[1] = Long.MAX_VALUE - 1; } } }
            if (!gone) { return; }
        }
    }
    synchronized void counted(String what) {
        if (what.equals("hit")) { hits++; } else if (what.equals("revalidated")) { revalidated++; } else if (what.equals("stale")) { stale++; }
    }

    private static byte[] sha(byte[] b, int length) {
        try { MessageDigest d = MessageDigest.getInstance("SHA-256"); d.update(b, 0, length); return d.digest(); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    private static int utf(String s) { return s.getBytes(StandardCharsets.UTF_8).length; }
    private static void text(DataOutputStream out, String s) throws IOException { byte[] b = s.getBytes(StandardCharsets.UTF_8); out.writeInt(b.length); out.write(b); }
    private static String text(DataInputStream in, int max) throws IOException {
        int n = in.readInt(); if (n < 0 || n > max) { throw new IOException("text"); }
        byte[] b = new byte[n]; in.readFully(b); return new String(b, StandardCharsets.UTF_8);
    }
    static long parseDate(String s) {
        for (String pattern : new String[]{"EEE, dd MMM yyyy HH:mm:ss zzz", "EEEE, dd-MMM-yy HH:mm:ss zzz", "EEE MMM d HH:mm:ss yyyy"}) {
            SimpleDateFormat f = new SimpleDateFormat(pattern, Locale.US); f.setTimeZone(TimeZone.getTimeZone("GMT")); f.setLenient(false);
            try { Date d = f.parse(s.trim()); if (d != null) { return d.getTime(); } } catch (java.text.ParseException ignored) { }
        }
        return -1;
    }

    public synchronized boolean unavailable() { return scanned && unavailable; }
    public synchronized long bytes() { return bytes; }
    public synchronized int entries() { return index.size(); }
    public synchronized int hits() { return hits; }
    public synchronized int revalidated() { return revalidated; }
    public synchronized int stale() { return stale; }
    public synchronized int writes() { return writes; }
    public synchronized int writeFailures() { return writeFailures; }
    public synchronized int corrupt() { return corrupt; }
    public synchronized int evictions() { return evictions; }
    public synchronized int removed() { return removed; }
}
