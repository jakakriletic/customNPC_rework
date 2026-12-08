package noppes.npcs.rework.skin;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.Proxy;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;

/** Q573: terminal ticket state alone does not prove that HTTP sockets closed.
 * A raw HTTP peer observes EOF, independently of HttpURLConnection internals.
 * Before the fix JDK8's keep-alive cleaner leaves responses alive across retries.
 */
public class SkinSocketDeadlineTest {
    @Test public void heldBodyClosesBeforeRetryRatherThanEnteringKeepAliveCleanup() throws Exception {
        deadlines(false);
    }

    @Test public void trickleSocketsCloseBySharedDeadlineWithoutPeerCleanup() throws Exception {
        deadlines(true);
    }

    private void deadlines(boolean trickle) throws Exception {
        try (Peer peer = new Peer(trickle); SkinLoader loader = new SkinLoader(Proxy.NO_PROXY)) {
            SkinLoader.Ticket ticket = loader.admit("http://127.0.0.1:" + peer.server.getLocalPort() + "/skin");
            long guard = System.nanoTime() + TimeUnit.SECONDS.toNanos(27);
            while (ticket.pending() && System.nanoTime() < guard) { Thread.sleep(5); }
            assertEquals(ticket.failure, SkinLoader.State.FAILED, ticket.state);
            assertEquals(2, ticket.attempts);
            // This wait observes EOF, never closes a response on the loader's behalf.
            while (peer.closedCount() < 2 && System.nanoTime() < guard) { Thread.sleep(5); }
            assertTrue(peer.errors.toString(), peer.errors.isEmpty());
            assertEquals("exactly one retry at the actual HTTP peer", 2, peer.attempts.size());
            assertEquals("both sockets closed by client, without fixture cleanup", 2, peer.closedCount());
            Attempt first = peer.attempts.get(0), second = peer.attempts.get(1);
            assertTrue("retry waits 1s after first socket EOF (100ms observation allowance)",
                second.startNs - first.closedNs >= TimeUnit.MILLISECONDS.toNanos(900));
            assertTrue("first response respects read/attempt deadline (250ms observation allowance)",
                first.closedNs - first.startNs <= TimeUnit.MILLISECONDS.toNanos(trickle ? 15250 : 5250));
            assertTrue("last socket, not just ticket state, ends by 25s + 250ms observation",
                second.closedNs - ticket.startedNs <= SkinLoader.TOTAL_NS + TimeUnit.MILLISECONDS.toNanos(250));
            if (!trickle) {
                assertTrue("second held body also respects 5s read timeout",
                    second.closedNs - second.startNs <= TimeUnit.MILLISECONDS.toNanos(5250));
            }
            assertEquals(0, loader.reservedBytes());
        }
    }

    private static final class Attempt {
        final long startNs = System.nanoTime();
        volatile long closedNs;
    }

    private static final class Peer implements AutoCloseable {
        final ServerSocket server = new ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"));
        final List<Attempt> attempts = new CopyOnWriteArrayList<>();
        final List<Socket> sockets = new CopyOnWriteArrayList<>();
        final List<Throwable> errors = new CopyOnWriteArrayList<>();
        final ExecutorService executor = Executors.newFixedThreadPool(4);
        volatile boolean stopping;

        Peer(boolean trickle) throws IOException {
            executor.submit(() -> {
                try {
                    while (!stopping) {
                        Socket socket = server.accept(); sockets.add(socket);
                        executor.submit(() -> respond(socket, trickle));
                    }
                } catch (IOException e) { if (!stopping) { errors.add(e); } }
            });
        }

        private void respond(Socket socket, boolean trickle) {
            Attempt attempt = null;
            try (Socket owned = socket) {
                owned.setSoTimeout(5000);
                BufferedReader request = new BufferedReader(new InputStreamReader(owned.getInputStream(), StandardCharsets.US_ASCII));
                // Behave like a normal HTTP/1.1 peer: persistent by default,
                // close when requested. The test asserts socket EOF, not a header.
                boolean close = false;
                String line;
                while ((line = request.readLine()) != null && !line.isEmpty()) {
                    close |= line.equalsIgnoreCase("Connection: close");
                }
                attempt = new Attempt(); attempts.add(attempt);
                OutputStream response = owned.getOutputStream();
                response.write(("HTTP/1.1 200 OK\r\nContent-Type: image/png\r\nContent-Length: 256\r\nConnection: "
                    + (close ? "close" : "keep-alive") + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                response.flush();
                owned.setSoTimeout(100);
                long nextByte = System.nanoTime();
                while (!stopping) {
                    if (trickle && System.nanoTime() >= nextByte) {
                        response.write(1); response.flush(); nextByte = System.nanoTime() + TimeUnit.SECONDS.toNanos(1);
                    }
                    try {
                        if (owned.getInputStream().read() == -1) { attempt.closedNs = System.nanoTime(); return; }
                    } catch (SocketTimeoutException ignored) { }
                }
            } catch (SocketException e) {
                // A reset/broken pipe also proves that the remote client closed
                // the transport; the fixture never shuts its sockets until close().
                if (!stopping && attempt != null) { attempt.closedNs = System.nanoTime(); }
                else if (!stopping) { errors.add(e); }
            } catch (IOException e) { if (!stopping) { errors.add(e); } }
        }

        int closedCount() { int count = 0; for (Attempt a : attempts) { if (a.closedNs != 0) { count++; } } return count; }

        @Override public void close() throws Exception {
            stopping = true; server.close();
            for (Socket socket : sockets) { socket.close(); }
            executor.shutdownNow();
            assertTrue("raw HTTP peer threads ended", executor.awaitTermination(5, TimeUnit.SECONDS));
        }
    }
}
