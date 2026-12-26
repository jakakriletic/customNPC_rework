package noppes.npcs.rework.soul.client;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.TargetDataLine;

import noppes.npcs.LogWriter;
import noppes.npcs.rework.soul.Adpcm;
import noppes.npcs.rework.soul.Voice;

/** The microphone of Windows. It listens only while the key is held. */
final class Mic {
    private final ConcurrentLinkedQueue<byte[]> out = new ConcurrentLinkedQueue<byte[]>();
    private final float[] levels = new float[128];
    private volatile int at;
    private volatile boolean on;
    private TargetDataLine line;
    private AudioFormat format;
    private Thread thread;
    volatile String wrong = "";

    /** Opened, not yet listening. */
    void ready() {
        if (line != null || System.getProperty("rwsoul.mic") != null) { return; }
        Thread t = new Thread("RwSoul microphone opens") { @Override public void run() { open(); } };
        t.setDaemon(true);
        t.start();
    }
    private synchronized boolean open() {
        if (line != null && line.isOpen()) { return true; }
        // Most cards give 16000 at once; the others are brought down to it.
        for (float r : new float[] {16000, 48000, 44100}) { for (int ch = 1; ch <= 2; ch++) {
            AudioFormat f = new AudioFormat(r, 16, ch, true, false);
            try {
                DataLine.Info i = new DataLine.Info(TargetDataLine.class, f);
                if (!AudioSystem.isLineSupported(i)) { continue; }
                TargetDataLine l = (TargetDataLine) AudioSystem.getLine(i);
                l.open(f, (int) (r * ch * 2) / 2);
                line = l; format = f; wrong = "";
                LogWriter.info("RWSOUL microphone " + f);
                return true;
            } catch (Exception no) { wrong = String.valueOf(no.getMessage()); }
        } }
        if (wrong.isEmpty()) { wrong = "ni ga"; }
        return false;
    }

    void start() {
        out.clear();
        wrong = "";
        for (int i = 0; i < levels.length; i++) { levels[i] = 0; }
        on = true;
        final Thread old = thread;
        thread = new Thread("RwSoul microphone") {
            @Override public void run() {
                try {
                    if (old != null) { old.join(1000); }
                    String f = System.getProperty("rwsoul.mic");
                    if (f != null) { tape(new File(f)); } else if (open()) { listen(); }
                } catch (Exception bad) { wrong = String.valueOf(bad.getMessage()); LogWriter.info("RWSOUL microphone: " + bad); close(); }
            }
        };
        thread.setDaemon(true);
        thread.start();
    }
    private void listen() {
        TargetDataLine l = line;
        int ch = format.getChannels(), rate = (int) format.getSampleRate(), n = rate / 10;
        byte[] b = new byte[n * ch * 2];
        l.flush();
        l.start();
        short[] half = null;
        while (on) {
            int k = l.read(b, 0, b.length) / 2 / ch;
            if (k <= 0) { break; }
            short[] s = new short[k];
            for (int i = 0; i < k; i++) { s[i] = (short) (b[i * ch * 2] & 255 | b[i * ch * 2 + 1] << 8); }
            half = piece(down(s, rate), half);
        }
        // What the card still holds: the last syllable.
        int rest = Math.min(b.length, l.available()) / 2 / ch * 2 * ch;
        if (rest > 0) { int k = l.read(b, 0, rest) / 2 / ch; short[] s = new short[Math.max(0, k)]; for (int i = 0; i < k; i++) { s[i] = (short) (b[i * ch * 2] & 255 | b[i * ch * 2 + 1] << 8); } half = piece(down(s, rate), half); }
        l.stop();
        if (half != null) { out.add(Adpcm.pack(half, 0, half.length)); }
    }
    /** To 16000 a second, averaged, so that nothing high folds back into the voice. */
    private static short[] down(short[] s, int rate) {
        if (rate == Voice.RATE) { return s; }
        double q = rate / (double) Voice.RATE;
        short[] o = new short[(int) (s.length / q)];
        for (int i = 0; i < o.length; i++) { int a = (int) (i * q), e = Math.min(s.length, Math.max(a + 1, (int) ((i + 1) * q))), v = 0; for (int k = a; k < e; k++) { v += s[k]; } o[i] = (short) (v / Math.max(1, e - a)); }
        return o;
    }
    /** Every fifth of a second goes on its way. */
    private short[] piece(short[] s, short[] half) {
        double e = 0;
        for (short v : s) { e += (double) v * v; }
        levels[at + 1 & 127] = (float) Math.min(1, Math.pow(Math.sqrt(e / Math.max(1, s.length)) / 9000, 0.6));
        at = at + 1 & 127;
        if (half == null) { return s; }
        short[] a = new short[half.length + s.length];
        System.arraycopy(half, 0, a, 0, half.length);
        System.arraycopy(s, 0, a, half.length, s.length);
        out.add(Adpcm.pack(a, 0, a.length));
        return null;
    }
    /** For tests: a file instead of a voice, in its own time. */
    private void tape(File f) throws Exception {
        int[] rate = {Voice.RATE};
        short[] s = Tape.read(Files.readAllBytes(f.toPath()), rate), half = null;
        s = Tape.rate(s, rate[0], Voice.RATE);
        for (int i = 0; i < s.length && on; i += 1600) { half = piece(java.util.Arrays.copyOfRange(s, i, Math.min(s.length, i + 1600)), half); Thread.sleep(100); }
        if (half != null) { out.add(Adpcm.pack(half, 0, half.length)); }
    }

    void stop() { on = false; Thread t = thread; if (t != null) { try { t.join(350); } catch (InterruptedException gone) { /* what is there is sent */ } } }
    synchronized void close() { on = false; if (line != null) { line.close(); line = null; } }
    List<byte[]> pieces() { List<byte[]> l = new ArrayList<byte[]>(); for (byte[] b; (b = out.poll()) != null; ) { l.add(b); } return l; }
    /** How loud it was, i tenths of a second ago. */
    float level(int i) { return i > 120 ? 0 : levels[at - i & 127]; }

    /** The wav reader of the server side. */
    private static final class Tape {
        static short[] read(byte[] b, int[] rate) throws java.io.IOException { return Voice.unwav(b, rate); }
        static short[] rate(short[] s, int a, int b) { return Voice.rate(s, a, b); }
    }
}
