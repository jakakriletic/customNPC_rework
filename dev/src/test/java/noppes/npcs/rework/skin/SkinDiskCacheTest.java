package noppes.npcs.rework.skin;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import javax.imageio.ImageIO;
import noppes.npcs.client.renderer.ImageBufferDownloadAlt;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

/** M12.3: real loopback HTTP and real files; a "restart" is a new loader and
 * cache object on the same directory. The controller owns the JUnit launch. */
public class SkinDiskCacheTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();
    private HttpServer server;
    private ExecutorService http;
    private String base;
    private File dir;
    private final AtomicLong clock = new AtomicLong(1800000000000L);
    private final List<SkinLoader> loaders = new ArrayList<SkinLoader>();
    /** One row per request: path, If-None-Match, If-Modified-Since, status. */
    private final List<String[]> log = new CopyOnWriteArrayList<String[]>();

    @Before public void setup() throws Exception {
        dir = new File(folder.getRoot(), "customnpcs/cache/url-skins/v1");
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        http = Executors.newFixedThreadPool(4); server.setExecutor(http); server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
    }
    @After public void cleanup() throws Exception {
        for (SkinLoader l : loaders) { l.close(); }
        server.stop(0); http.shutdownNow(); assertTrue(http.awaitTermination(10, TimeUnit.SECONDS));
        for (SkinLoader l : loaders) { assertEquals("no retained CPU reservation", 0, l.reservedBytes()); }
    }
    private SkinDiskCache cache(long limit) { return new SkinDiskCache(dir, limit, clock::get); }
    private SkinLoader restart() { return restart(cache(SkinDiskCache.DEFAULT_LIMIT)); }
    private SkinLoader restart(SkinDiskCache c) { SkinLoader l = new SkinLoader(Proxy.NO_PROXY, c); loaders.add(l); return l; }

    private interface Reply { void reply(HttpExchange x, int count) throws IOException; }
    private void route(String path, Reply r) {
        AtomicInteger count = new AtomicInteger();
        server.createContext(path, x -> {
            try { r.reply(x, count.incrementAndGet()); }
            finally { x.close(); }
        });
    }
    private void send(HttpExchange x, int status, byte[] body, String... headers) throws IOException {
        for (int i = 0; i < headers.length; i += 2) { x.getResponseHeaders().add(headers[i], headers[i + 1]); }
        log.add(new String[]{x.getRequestURI().getPath(), x.getRequestHeaders().getFirst("If-None-Match"),
            x.getRequestHeaders().getFirst("If-Modified-Since"), Integer.toString(status)});
        if (body == null) { x.sendResponseHeaders(status, -1); return; }
        x.sendResponseHeaders(status, body.length); x.getResponseBody().write(body);
    }
    private List<String[]> requests(String path) {
        List<String[]> r = new ArrayList<String[]>();
        for (String[] row : log) { if (row[0].equals(path)) { r.add(row); } }
        return r;
    }
    private static byte[] png(int w, int h, int seed) throws Exception {
        BufferedImage b = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) { for (int x = 0; x < w; x++) {
            b.setRGB(x, y, ((x + y + seed) % 3 == 0 ? 0x77 : 0xff) << 24 | (x * 37 + seed & 255) << 16 | (y * 13 & 255) << 8 | seed & 255);
        } }
        ByteArrayOutputStream out = new ByteArrayOutputStream(); ImageIO.write(b, "png", out); return out.toByteArray();
    }
    /** Waits for a terminal state, checks pixels against the original CNPC parser and uploads. */
    private SkinLoader.Ticket load(SkinLoader l, String path, boolean revalidate, byte[] expected) throws Exception {
        SkinLoader.Ticket t = l.admit(base + path, revalidate);
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (t.pending() && t.state != SkinLoader.State.DECODED && System.nanoTime() < until) { Thread.sleep(5); }
        if (expected == null) { assertEquals(t.failure, SkinLoader.State.FAILED, t.state); return t; }
        assertEquals(t.failure, SkinLoader.State.DECODED, t.state);
        BufferedImage got = l.ready(t);
        BufferedImage want = new ImageBufferDownloadAlt().parseUserSkin(ImageIO.read(new ByteArrayInputStream(expected)));
        assertArrayEquals(want.getRGB(0, 0, t.width, t.height, null, 0, t.width), got.getRGB(0, 0, t.width, t.height, null, 0, t.width));
        l.uploaded(t); assertEquals(0, l.reservedBytes());
        return t;
    }
    private File entry(String path) { return new File(dir, SkinDiskCache.name(base + path)); }
    private List<String> files() {
        String[] names = dir.list(); List<String> r = new ArrayList<String>();
        if (names != null) { Collections.addAll(r, names); } Collections.sort(r); return r;
    }

    @Test public void freshEntryAfterRestartLoadsWithoutAnyRequest() throws Exception {
        byte[] image = png(64, 64, 1);
        route("/fresh", (x, n) -> send(x, 200, image, "Cache-Control", "public, max-age=3600", "ETag", "\"a\""));
        assertEquals(SkinLoader.Source.NETWORK, load(restart(), "/fresh", false, image).source);
        assertTrue(entry("/fresh").isFile()); assertEquals(Collections.singletonList(entry("/fresh").getName()), files());
        SkinLoader warm = restart();
        SkinLoader.Ticket t = load(warm, "/fresh", false, image);
        assertEquals(SkinLoader.Source.DISK, t.source); assertEquals(0, t.attempts);
        assertEquals(1, requests("/fresh").size()); assertEquals(1, warm.cache().hits());
    }
    @Test public void noCacheIsRevalidatedWithEtagAnd304TransfersNoBody() throws Exception {
        byte[] image = png(64, 32, 2);
        route("/nocache", (x, n) -> {
            if ("\"v1\"".equals(x.getRequestHeaders().getFirst("If-None-Match"))) { send(x, 304, null, "Cache-Control", "no-cache", "ETag", "\"v1\""); }
            else { send(x, 200, image, "Cache-Control", "no-cache", "ETag", "\"v1\""); }
        });
        load(restart(), "/nocache", false, image);
        for (int i = 0; i < 2; i++) {
            SkinLoader l = restart(); SkinLoader.Ticket t = load(l, "/nocache", false, image);
            assertEquals(SkinLoader.Source.REVALIDATED, t.source); assertEquals(1, l.cache().revalidated());
        }
        List<String[]> r = requests("/nocache"); assertEquals(3, r.size());
        assertNull(r.get(0)[1]); assertEquals("\"v1\"", r.get(1)[1]); assertEquals("304", r.get(1)[3]); assertEquals("304", r.get(2)[3]);
    }
    @Test public void expiredEntryUsesLastModifiedAndFreshnessFollowsMaxAge() throws Exception {
        byte[] image = png(64, 64, 3); String modified = "Tue, 01 Dec 2026 10:00:00 GMT";
        route("/expired", (x, n) -> {
            if (modified.equals(x.getRequestHeaders().getFirst("If-Modified-Since"))) { send(x, 304, null, "Cache-Control", "max-age=60"); }
            else { send(x, 200, image, "Cache-Control", "max-age=60", "Last-Modified", modified); }
        });
        load(restart(), "/expired", false, image);
        clock.addAndGet(30000);
        assertEquals(SkinLoader.Source.DISK, load(restart(), "/expired", false, image).source);
        clock.addAndGet(60000);
        assertEquals(SkinLoader.Source.REVALIDATED, load(restart(), "/expired", false, image).source);
        // The 304 renewed freshness for another 60 s.
        clock.addAndGet(30000);
        assertEquals(SkinLoader.Source.DISK, load(restart(), "/expired", false, image).source);
        List<String[]> r = requests("/expired"); assertEquals(2, r.size()); assertEquals(modified, r.get(1)[2]);
    }
    @Test public void changedResourceReplacesTheEntry() throws Exception {
        byte[] first = png(64, 64, 4), second = png(64, 64, 5);
        route("/changed", (x, n) -> {
            if (n == 1) { send(x, 200, first, "Cache-Control", "max-age=0", "ETag", "\"c1\""); }
            else if ("\"c2\"".equals(x.getRequestHeaders().getFirst("If-None-Match"))) { send(x, 304, null, "Cache-Control", "max-age=0"); }
            else { send(x, 200, second, "Cache-Control", "max-age=0", "ETag", "\"c2\""); }
        });
        load(restart(), "/changed", false, first);
        assertEquals(SkinLoader.Source.NETWORK, load(restart(), "/changed", false, second).source);
        assertEquals(SkinLoader.Source.REVALIDATED, load(restart(), "/changed", false, second).source);
        List<String[]> r = requests("/changed");
        assertEquals("\"c1\"", r.get(1)[1]); assertEquals("200", r.get(1)[3]); assertEquals("\"c2\"", r.get(2)[1]);
    }
    @Test public void noStoreAndUnsupportedVariantsAreNeverWritten() throws Exception {
        byte[] image = png(64, 64, 6);
        route("/nostore", (x, n) -> send(x, 200, image, "Cache-Control", "no-store"));
        route("/varystar", (x, n) -> send(x, 200, image, "Cache-Control", "max-age=3600", "Vary", "*"));
        route("/varycookie", (x, n) -> send(x, 200, image, "Cache-Control", "max-age=3600", "Vary", "Cookie"));
        route("/varyaccept", (x, n) -> send(x, 200, image, "Cache-Control", "max-age=3600", "Vary", "Accept, User-Agent"));
        route("/later", (x, n) -> send(x, 200, image, "Cache-Control", n == 1 ? "max-age=3600" : "no-store"));
        SkinLoader l = restart();
        for (String p : new String[]{"/nostore", "/varystar", "/varycookie", "/varyaccept", "/later"}) { load(l, p, false, image); }
        assertEquals(java.util.Arrays.asList(entry("/later").getName(), entry("/varyaccept").getName()).stream().sorted().collect(java.util.stream.Collectors.toList()), files());
        // A later no-store answer removes the old stored response.
        assertEquals(SkinLoader.Source.NETWORK, load(restart(), "/later", true, image).source);
        assertFalse(entry("/later").exists());
        assertEquals(SkinLoader.Source.NETWORK, load(restart(), "/nostore", false, image).source);
    }
    @Test public void damagedEntriesAreRemovedAndDownloadedAgain() throws Exception {
        byte[] image = png(64, 64, 7), other = png(64, 64, 8);
        route("/victim", (x, n) -> send(x, 200, image, "Cache-Control", "max-age=3600"));
        route("/other", (x, n) -> send(x, 200, other, "Cache-Control", "max-age=3600"));
        SkinLoader cold = restart(); load(cold, "/victim", false, image); load(cold, "/other", false, other);
        File victim = entry("/victim"); byte[] good = Files.readAllBytes(victim.toPath());
        List<Runnable> damage = new ArrayList<Runnable>();
        damage.add(() -> flip(victim, victim.length() - 1));            // body digest
        damage.add(() -> flip(victim, 0));                              // magic
        damage.add(() -> truncate(victim, victim.length() - 10));       // length
        damage.add(() -> truncate(victim, 3));                          // header
        damage.add(() -> copy(entry("/other"), victim));                // identity (another URL)
        int expectedRequests = 1;
        for (Runnable d : damage) {
            d.run();
            SkinLoader l = restart(); SkinLoader.Ticket t = load(l, "/victim", false, image);
            assertEquals(SkinLoader.Source.NETWORK, t.source); assertEquals(1, l.cache().corrupt());
            assertEquals(++expectedRequests, requests("/victim").size());
            assertSameLength("rewritten from the network", good.length, Files.readAllBytes(victim.toPath()).length);
            assertEquals(SkinLoader.Source.DISK, load(restart(), "/victim", false, image).source);
        }
        assertEquals(1, requests("/other").size());
    }
    private static void assertSameLength(String m, int a, int b) { assertEquals(m, a, b); }
    @Test public void decodableEntryWithRejectedImageIsRemoved() throws Exception {
        byte[] image = png(64, 64, 9);
        route("/rejected", (x, n) -> send(x, 200, n == 1 ? "not an image".getBytes(StandardCharsets.UTF_8) : image, "Cache-Control", "max-age=3600"));
        byte[] big = png(2049, 64, 1);
        route("/big", (x, n) -> send(x, 200, big, "Cache-Control", "max-age=3600"));
        SkinLoader l = restart(); load(l, "/rejected", false, null); load(l, "/big", false, null);
        assertTrue("invalid or oversized bytes are never published", files().isEmpty());
        // A digest-valid entry whose bytes are not an image is still rejected.
        SkinDiskCache c = cache(SkinDiskCache.DEFAULT_LIMIT);
        c.store(base + "/rejected", SkinDiskCache.Policy.of("max-age=3600", null, null, null, null, null, null, clock.get()),
            "plain".getBytes(StandardCharsets.UTF_8), 5, Collections::emptySet);
        SkinLoader warm = restart(); SkinLoader.Ticket t = load(warm, "/rejected", false, image);
        assertEquals(SkinLoader.Source.NETWORK, t.source); assertEquals(1, warm.cache().corrupt());
    }
    @Test public void unusableDirectoryKeepsTheMemoryPath() throws Exception {
        byte[] image = png(64, 64, 10);
        route("/memory", (x, n) -> send(x, 200, image, "Cache-Control", "max-age=3600"));
        assertTrue(dir.getParentFile().mkdirs()); assertTrue(dir.createNewFile());
        SkinLoader l = restart();
        assertEquals(SkinLoader.Source.NETWORK, load(l, "/memory", false, image).source);
        assertEquals(SkinLoader.Source.NETWORK, load(restart(), "/memory", false, image).source);
        assertTrue(l.cache().unavailable()); assertEquals(0, l.cache().writes()); assertTrue(dir.isFile());
    }
    @Test public void failedWriteLeavesTheHealthyEntry() throws Exception {
        byte[] first = png(64, 64, 11), second = png(64, 64, 12);
        route("/keep", (x, n) -> send(x, 200, n == 1 ? first : second, "Cache-Control", "max-age=0", "ETag", "\"k" + n + "\""));
        load(restart(), "/keep", false, first);
        byte[] good = Files.readAllBytes(entry("/keep").toPath());
        try (RandomAccessFile open = new RandomAccessFile(entry("/keep"), "r")) {
            // Windows refuses to replace a file another handle holds open without
            // delete sharing. The new response is still shown from memory.
            SkinLoader l = restart(); assertEquals(SkinLoader.Source.NETWORK, load(l, "/keep", false, second).source);
            if (l.cache().writeFailures() == 0) { return; } // a platform that allows the rename
            assertEquals(0, l.cache().writes());
        }
        assertSameLength("previous valid entry intact", good.length, Files.readAllBytes(entry("/keep").toPath()).length);
        assertTrue(java.util.Arrays.equals(good, Files.readAllBytes(entry("/keep").toPath())));
        for (String n : files()) { assertFalse("no temp left " + n, n.endsWith(".tmp")); }
    }
    @Test public void goneRemovesAndServerErrorServesStaleUnlessForbidden() throws Exception {
        byte[] image = png(64, 64, 13);
        route("/gone", (x, n) -> { if (n == 1) { send(x, 200, image, "Cache-Control", "max-age=3600"); } else { send(x, 404, new byte[]{1}); } });
        route("/stale", (x, n) -> { if (n == 1) { send(x, 200, image, "Cache-Control", "max-age=0", "ETag", "\"s\""); } else { send(x, 503, new byte[]{1}); } });
        route("/strict", (x, n) -> { if (n == 1) { send(x, 200, image, "Cache-Control", "max-age=0, must-revalidate", "ETag", "\"m\""); } else { send(x, 503, new byte[]{1}); } });
        SkinLoader cold = restart(); for (String p : new String[]{"/gone", "/stale", "/strict"}) { load(cold, p, false, image); }
        SkinLoader l = restart();
        load(l, "/gone", true, null); assertFalse(entry("/gone").exists()); assertEquals(1, l.cache().removed());
        SkinLoader.Ticket s = load(l, "/stale", false, image);
        assertEquals(SkinLoader.Source.STALE, s.source); assertEquals(2, s.attempts); assertTrue(entry("/stale").isFile());
        assertEquals(3, requests("/stale").size()); assertEquals("\"s\"", requests("/stale").get(2)[1]);
        SkinLoader.Ticket m = load(l, "/strict", false, null);
        assertEquals(2, m.attempts); assertTrue("failure keeps the healthy entry", entry("/strict").isFile());
        assertEquals(1, l.cache().stale());
    }
    @Test public void reloadRevalidatesEvenAFreshEntry() throws Exception {
        byte[] image = png(64, 64, 14);
        route("/reload", (x, n) -> {
            if ("\"r\"".equals(x.getRequestHeaders().getFirst("If-None-Match"))) { send(x, 304, null, "Cache-Control", "max-age=3600"); }
            else { send(x, 200, image, "Cache-Control", "max-age=3600", "ETag", "\"r\""); }
        });
        load(restart(), "/reload", false, image);
        SkinLoader l = restart();
        assertEquals(SkinLoader.Source.DISK, load(l, "/reload", false, image).source);
        assertEquals(SkinLoader.Source.REVALIDATED, load(l, "/reload", true, image).source);
        List<String[]> r = requests("/reload"); assertEquals(2, r.size()); assertEquals("304", r.get(1)[3]);
    }
    @Test public void limitEvictsLeastRecentlyUsedOwnInactiveEntriesOnly() throws Exception {
        byte[] body = png(64, 64, 15);
        SkinDiskCache.Policy p = SkinDiskCache.Policy.of("max-age=3600", null, null, null, null, null, null, clock.get());
        assertTrue(dir.mkdirs());
        File foreign = new File(dir, "readme.txt"); Files.write(foreign.toPath(), new byte[4096]);
        // Same URL length as every entry below, so one size.
        SkinDiskCache sizing = cache(Long.MAX_VALUE); sizing.store("http://x/9", p, body, body.length, Collections::emptySet);
        long one = sizing.bytes(); sizing.remove("http://x/9"); assertEquals(0, sizing.bytes());
        SkinDiskCache c = cache(2 * one + one / 2);
        for (int i = 0; i < 3; i++) { clock.addAndGet(1000); c.store("http://x/" + i, p, body, body.length, Collections::emptySet); }
        assertFalse("oldest evicted", exists("http://x/0"));
        assertEquals(1, c.evictions()); assertEquals(2, c.entries()); assertTrue(c.bytes() <= 2 * one + one / 2);
        // Use refreshes recency: 1 is now newer than 2.
        clock.addAndGet(1000); assertNotNull(c.body(c.head("http://x/1")));
        clock.addAndGet(1000); c.store("http://x/3", p, body, body.length, Collections::emptySet);
        assertFalse(exists("http://x/2")); assertTrue(exists("http://x/1"));
        // An active URL is never evicted, even when it is the oldest.
        clock.addAndGet(1000); c.store("http://x/4", p, body, body.length, () -> Collections.singleton(SkinDiskCache.name("http://x/1")));
        assertTrue(exists("http://x/1")); assertFalse(exists("http://x/3")); assertTrue(exists("http://x/4"));
        assertEquals(3, c.evictions()); assertEquals(2, c.entries());
        assertTrue("foreign files untouched", foreign.isFile() && foreign.length() == 4096);
        // A restart indexes exactly the own files on disk.
        SkinDiskCache again = cache(Long.MAX_VALUE); assertNotNull(again.head("http://x/4"));
        assertEquals(2, again.entries()); assertEquals(2 * one, again.bytes());
    }
    private boolean exists(String url) { return new File(dir, SkinDiskCache.name(url)).exists(); }
    @Test public void staleOwnTempFilesAreRemovedForeignOnesKept() throws Exception {
        assertTrue(dir.mkdirs());
        String hex = SkinDiskCache.name("http://x/t").substring(0, 64);
        File old = new File(dir, hex + ".123.tmp"), recent = new File(dir, hex + ".456.tmp"), foreign = new File(dir, "notes.tmp");
        for (File f : new File[]{old, recent, foreign}) { assertTrue(f.createNewFile()); }
        assertTrue(old.setLastModified(clock.get() - 3600000L)); assertTrue(recent.setLastModified(clock.get()));
        assertNull(cache(SkinDiskCache.DEFAULT_LIMIT).head("http://x/t"));
        assertFalse(old.exists()); assertTrue(recent.exists()); assertTrue(foreign.exists());
    }
    @Test public void policyFollowsRfc9111ForAPrivateCache() {
        long now = clock.get();
        SkinDiskCache.Policy p = SkinDiskCache.Policy.of("public, max-age=100", null, null, "40", null, null, null, now);
        assertEquals(now + 60000, p.freshUntil); assertTrue(p.store); assertTrue(p.staleOnError);
        p = SkinDiskCache.Policy.of(null, "Thu, 01 Jan 2026 01:00:00 GMT", "Thu, 01 Jan 2026 00:00:00 GMT", null, null, null, null, now);
        assertEquals(now + 3600000, p.freshUntil);
        p = SkinDiskCache.Policy.of(null, "0", null, null, null, null, null, now);
        assertEquals("invalid Expires is already stale", now, p.freshUntil);
        p = SkinDiskCache.Policy.of("max-age=3600, no-cache", null, null, null, null, "\"e\"", null, now);
        assertEquals(now, p.freshUntil); assertFalse(p.staleOnError); assertTrue(p.store);
        p = SkinDiskCache.Policy.of("No-Store", null, null, null, null, null, null, now); assertFalse(p.store);
        p = SkinDiskCache.Policy.of(null, null, null, null, null, null, null, now);
        assertEquals("no validator: 24 h heuristic", now + SkinDiskCache.HEURISTIC_MS, p.freshUntil);
        p = SkinDiskCache.Policy.of(null, null, null, null, null, "\"e\"", null, now);
        assertEquals("validator without freshness: revalidate", now, p.freshUntil);
        p = SkinDiskCache.Policy.of("max-age=31536000, immutable", null, null, null, null, null, null, now);
        assertEquals("explicit lifetime capped", now + SkinDiskCache.MAX_FRESH_MS, p.freshUntil);
        p = SkinDiskCache.Policy.of("max-age=60, proxy-revalidate", null, null, null, "accept-encoding", null, null, now);
        assertTrue(p.store); assertFalse(p.staleOnError);
        assertFalse(SkinDiskCache.Policy.of("max-age=60", null, null, null, "Accept, *", null, null, now).store);
        // A clock that went backwards revalidates instead of trusting the entry.
        SkinDiskCache.Meta m = new SkinDiskCache.Meta("u", now, now + 1000, true, "", "", 1, new byte[32], 0, null);
        assertTrue(m.fresh(now + 999)); assertFalse(m.fresh(now + 1000)); assertFalse(m.fresh(now - 1));
    }

    private static void flip(File f, long at) {
        try (RandomAccessFile r = new RandomAccessFile(f, "rw")) { r.seek(at); int v = r.read(); r.seek(at); r.write(v ^ 0x5a); }
        catch (IOException e) { throw new IllegalStateException(e); }
    }
    private static void truncate(File f, long length) {
        try (RandomAccessFile r = new RandomAccessFile(f, "rw")) { r.setLength(length); }
        catch (IOException e) { throw new IllegalStateException(e); }
    }
    private static void copy(File from, File to) {
        try { Files.copy(from.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING); }
        catch (IOException e) { throw new IllegalStateException(e); }
    }
}
