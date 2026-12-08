package noppes.npcs.rework.skin;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import noppes.npcs.client.renderer.ImageBufferDownloadAlt;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

/** Real loopback HTTP, original CNPC parser oracle, and bounded-resource probes.
 * Controller owns the JUnit launch. No Minecraft launch or mutable production limits. */
public class SkinLoaderTest {
    private SkinLoader loader;
    private HttpServer server;
    private ExecutorService http;
    private String base;
    private final CountDownLatch release = new CountDownLatch(1);
    @Before public void setup() throws Exception {
        loader = new SkinLoader(Proxy.NO_PROXY);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        http = Executors.newFixedThreadPool(4);
        server.setExecutor(http); server.start(); base = "http://127.0.0.1:" + server.getAddress().getPort();
    }
    @After public void cleanup() throws Exception {
        release.countDown(); loader.close(); server.stop(0); http.shutdownNow();
        assertTrue("HTTP fixture threads ended", http.awaitTermination(10, TimeUnit.SECONDS));
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (loader.reservedBytes() != 0 && System.nanoTime() < end) { Thread.sleep(10); }
        assertEquals("no retained CPU reservation", 0, loader.reservedBytes());
    }
    private void reply(HttpExchange x, int status, byte[] bytes) throws IOException {
        try { x.sendResponseHeaders(status, bytes.length); x.getResponseBody().write(bytes); }
        finally { x.close(); }
    }
    private byte[] png(int w, int h) throws Exception {
        BufferedImage b = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) { for (int x = 0; x < w; x++) {
            b.setRGB(x, y, ((x + y) % 3 == 0 ? 0x77 : 0xff) << 24 | (x * 37 & 255) << 16 | (y * 13 & 255) << 8 | 0x51);
        } }
        ByteArrayOutputStream out = new ByteArrayOutputStream(); ImageIO.write(b, "png", out); return out.toByteArray();
    }
    private void await(SkinLoader.Ticket t, SkinLoader.State state, int seconds) throws Exception {
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        while (t.state != state && System.nanoTime() < until) {
            if (t.state == SkinLoader.State.FAILED || t.state == SkinLoader.State.CANCELLED) { break; }
            Thread.sleep(5);
        }
        assertEquals(t.failure, state, t.state);
    }
    @Test public void allowedImagesMatchOriginalParserExactlyAndUploadDropsRaster() throws Exception {
        int[][] sizes = {{64,32},{64,64},{256,256},{96,48},{2048,2048}};
        for (int i = 0; i < sizes.length; i++) {
            byte[] body = png(sizes[i][0], sizes[i][1]); String path = "/image" + i;
            server.createContext(path, x -> reply(x, 200, body));
            SkinLoader.Ticket t = loader.admit(base + path); await(t, SkinLoader.State.DECODED, 15);
            BufferedImage got = loader.ready(t);
            BufferedImage expected = new ImageBufferDownloadAlt().parseUserSkin(ImageIO.read(new java.io.ByteArrayInputStream(body)));
            assertEquals(expected.getWidth(), got.getWidth()); assertEquals(expected.getHeight(), got.getHeight());
            assertArrayEquals(expected.getRGB(0,0,t.width,t.height,null,0,t.width), got.getRGB(0,0,t.width,t.height,null,0,t.width));
            assertTrue(t.pending()); assertEquals(1, t.attempts);
            loader.uploaded(t); assertNull(loader.ready(t)); assertEquals(SkinLoader.State.UPLOADED, t.state);
            assertFalse(t.pending()); assertEquals(0, loader.reservedBytes());
        }
        assertTrue(loader.peakReservedBytes() <= SkinLoader.MEMORY);
    }
    @Test public void dimensionsRejectedBeforeDecodeAndNoRetry() throws Exception {
        byte[] big = png(2049,64); server.createContext("/big", x -> reply(x, 200, big));
        SkinLoader.Ticket t = loader.admit(base + "/big"); await(t, SkinLoader.State.FAILED, 10);
        assertTrue(t.failure.contains("dimensions")); assertEquals(1, t.attempts); assertNull(loader.ready(t));
        assertTrue("never reserved oversized decode rasters", loader.peakReservedBytes() <= SkinLoader.MAX_BODY);
    }
    @Test public void unknownLengthBodyIsLimitedByActualBytes() throws Exception {
        server.createContext("/body", x -> {
            try {
                x.sendResponseHeaders(200, 0); byte[] chunk = new byte[8192];
                for (int i = 0; i <= SkinLoader.MAX_BODY / chunk.length; i++) { x.getResponseBody().write(chunk); }
            } catch (IOException ignored) { } finally { x.close(); }
        });
        SkinLoader.Ticket t = loader.admit(base + "/body"); await(t, SkinLoader.State.FAILED, 15);
        assertTrue(t.failure, t.failure.contains("body bytes")); assertEquals(SkinLoader.MAX_BODY + 1L, t.bytesRead);
        assertEquals(1, t.attempts);
    }
    @Test public void advertisedOversizeIsRejectedWithoutBodyAllocation() throws Exception {
        server.createContext("/length", x -> { x.sendResponseHeaders(200, SkinLoader.MAX_BODY + 1L); x.close(); });
        SkinLoader.Ticket t = loader.admit(base + "/length"); await(t, SkinLoader.State.FAILED, 10);
        assertTrue(t.failure.contains("body length")); assertEquals(0, t.bytesRead); assertEquals(0, loader.peakReservedBytes());
    }
    @Test public void corruptRecognizedImageIsPermanent() throws Exception {
        byte[] complete = png(64,64); byte[] truncated = java.util.Arrays.copyOf(complete, complete.length / 2);
        AtomicInteger requests = new AtomicInteger();
        server.createContext("/corrupt", x -> { requests.incrementAndGet(); reply(x,200,truncated); });
        SkinLoader.Ticket t = loader.admit(base + "/corrupt"); await(t,SkinLoader.State.FAILED,10);
        assertTrue(t.failure,t.failure.contains("image decode")); assertEquals(1,t.attempts); assertEquals(1,requests.get());
    }
    @Test public void maximumRastersCannotDeadlockTheMemoryBudget() throws Exception {
        byte[] image = png(2048,2048); server.createContext("/max", x -> reply(x,200,image));
        List<SkinLoader.Ticket> tickets = new ArrayList<SkinLoader.Ticket>();
        for (int i = 0; i < 8; i++) { tickets.add(loader.admit(base + "/max?id=" + i)); }
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(40); int done;
        do {
            done = 0;
            for (SkinLoader.Ticket t : tickets) {
                assertNotEquals(t.failure,SkinLoader.State.FAILED,t.state);
                if (t.state == SkinLoader.State.DECODED) { assertEquals(2048,t.width); loader.uploaded(t); }
                if (t.state == SkinLoader.State.UPLOADED) { done++; }
            }
            if (done == 8) { break; } Thread.sleep(5);
        } while (System.nanoTime() < until);
        assertEquals(8,done); assertTrue(loader.peakReservedBytes() <= SkinLoader.MEMORY);
        assertTrue(loader.peakReservedBytes() >= 32L * 1024 * 1024);
    }
    @Test public void permanentFailuresDoNotRetryAndSchemesCannotEscapeHttp() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        server.createContext("/404", x -> { calls.incrementAndGet(); reply(x,404,new byte[]{1}); });
        server.createContext("/invalid", x -> reply(x,200,"not an image".getBytes(StandardCharsets.UTF_8)));
        for (String url : new String[]{base + "/404",base + "/invalid","file:/absent.png","not a URL"}) {
            SkinLoader.Ticket t = loader.admit(url); await(t, SkinLoader.State.FAILED, 10); assertEquals(1, t.attempts);
        }
        assertEquals(1, calls.get());
    }
    @Test public void retryIsOnceWithRealDelayAndSharedDeadline() throws Exception {
        byte[] image = png(64,64); AtomicInteger attempts = new AtomicInteger();
        server.createContext("/retry", x -> reply(x,attempts.incrementAndGet()==1?503:200,image));
        SkinLoader.Ticket t = loader.admit(base + "/retry"); await(t, SkinLoader.State.DECODED, 15);
        assertEquals(2, attempts.get()); assertEquals(2, t.attempts);
        assertTrue(t.decodedNs - t.startedNs >= TimeUnit.SECONDS.toNanos(1)); loader.uploaded(t);
    }
    @Test public void redirectsHaveExactLimitAndValidateEachProtocol() throws Exception {
        AtomicInteger loops = new AtomicInteger();
        server.createContext("/loop", x -> { loops.incrementAndGet(); x.getResponseHeaders().set("Location", "/loop"); reply(x,302,new byte[]{1}); });
        server.createContext("/file", x -> { x.getResponseHeaders().set("Location", "file:/not-http"); reply(x,302,new byte[]{1}); });
        SkinLoader.Ticket t = loader.admit(base + "/loop"); await(t, SkinLoader.State.FAILED, 10);
        assertEquals(6, loops.get()); assertEquals(1, t.attempts);
        t = loader.admit(base + "/file"); await(t, SkinLoader.State.FAILED, 10);
        assertTrue(t.failure.contains("HTTP/HTTPS")); assertEquals(1, t.attempts);
    }
    @Test public void heldHeadersFinishBeforeFixtureCleanupWithoutExtraWorkers() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        server.createContext("/held", x -> {
            calls.incrementAndGet();
            try { release.await(28,TimeUnit.SECONDS); } catch (InterruptedException ignored) { }
            x.close();
        });
        SkinLoader.Ticket t = loader.admit(base + "/held"); await(t, SkinLoader.State.FAILED, 26);
        assertEquals(2, t.attempts); assertEquals(2, calls.get());
        assertTrue(System.nanoTime() - t.startedNs < SkinLoader.TOTAL_NS);
    }
    @Test public void slowBodyCannotExtendAttemptBySendingOneBytePerReadTimeout() throws Exception {
        server.createContext("/trickle", x -> {
            try {
                x.sendResponseHeaders(200,0);
                for (int i = 0; i < 28; i++) { x.getResponseBody().write(1); x.getResponseBody().flush(); Thread.sleep(1000); }
            } catch (IOException | InterruptedException ignored) { } finally { x.close(); }
        });
        SkinLoader.Ticket t = loader.admit(base + "/trickle"); await(t, SkinLoader.State.FAILED, 27);
        assertEquals(2, t.attempts);
        assertTrue("active URL finished by 25s (one 250ms scheduler allowance)", System.nanoTime() - t.startedNs <= SkinLoader.TOTAL_NS + 250000000L);
    }
    @Test public void fiveHundredRequestsProgressThroughFourWorkersAndBoundedQueue() throws Exception {
        byte[] image = png(64,64); AtomicInteger live = new AtomicInteger(), peak = new AtomicInteger(), count = new AtomicInteger();
        CountDownLatch firstFour = new CountDownLatch(4);
        server.createContext("/many", x -> {
            int current = live.incrementAndGet(); peak.accumulateAndGet(current, Math::max); count.incrementAndGet(); firstFour.countDown();
            try { release.await(3,TimeUnit.SECONDS); reply(x,200,image); }
            catch (InterruptedException e) { x.close(); } finally { live.decrementAndGet(); }
        });
        List<SkinLoader.Ticket> tickets = new ArrayList<SkinLoader.Ticket>();
        for (int i = 0; i < 500; i++) {
            String url = base + "/many?id=" + i; SkinLoader.Ticket t = loader.admit(url); assertNotNull(t);
            assertSame(t,loader.admit(url)); tickets.add(t);
        }
        assertTrue(firstFour.await(3,TimeUnit.SECONDS)); assertEquals(4,peak.get()); assertEquals(4,loader.workingCount());
        assertTrue(loader.queuedCount() <= 64); release.countDown();
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(60); int done;
        do {
            done = 0;
            for (SkinLoader.Ticket t : tickets) {
                assertNotEquals(t.failure,SkinLoader.State.FAILED,t.state);
                if (t.state == SkinLoader.State.DECODED) { loader.uploaded(t); }
                if (t.state == SkinLoader.State.UPLOADED) { done++; }
            }
            if (done == 500) { break; } Thread.sleep(5);
        } while (System.nanoTime() < until);
        assertEquals(500,done); assertEquals(500,count.get()); assertEquals(4,peak.get());
        assertEquals(4,loader.peakWorkingCount());
        assertTrue(loader.peakQueuedCount() <= 64); assertTrue(loader.peakReservedBytes() <= SkinLoader.MEMORY);
    }
    @Test public void registryBackpressureIsNotPermanentFailureAndCancellationCannotPublish() throws Exception {
        CountDownLatch four = new CountDownLatch(4); byte[] image = png(64,64);
        server.createContext("/blocked", x -> {
            four.countDown();
            try { release.await(4,TimeUnit.SECONDS); reply(x,200,image); }
            catch (InterruptedException e) { x.close(); }
        });
        List<SkinLoader.Ticket> all = new ArrayList<SkinLoader.Ticket>();
        for (int i = 0; i < SkinLoader.CAPACITY; i++) { all.add(loader.admit(base + "/blocked?id=" + i)); }
        assertTrue(four.await(3,TimeUnit.SECONDS)); assertEquals(1024,loader.activeCount());
        assertNull(loader.admit(base + "/overflow"));
        SkinLoader.Ticket first = all.get(0); loader.cancel(first);
        SkinLoader.Ticket queued = all.get(1023); loader.cancel(queued);
        SkinLoader.Ticket overflow = loader.admit(base + "/overflow"); assertNotNull(overflow); loader.cancel(overflow);
        for (SkinLoader.Ticket t : all) { loader.cancel(t); }
        release.countDown();
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (loader.activeCount() > 0 && System.nanoTime() < until) { Thread.sleep(5); }
        assertEquals(0,loader.activeCount()); assertNull(loader.ready(first)); assertNull(loader.ready(queued));
        assertEquals(SkinLoader.State.CANCELLED,first.state); assertEquals(0,loader.reservedBytes());
        assertTrue(loader.peakActiveCount() <= 1024);
    }
}
