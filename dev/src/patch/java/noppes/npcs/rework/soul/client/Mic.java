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
import noppes.npcs.rework.soul.Gate;
import noppes.npcs.rework.soul.Voice;

/** The microphone of Windows. It listens while the key is held, or all the time when the player has opened it; then only what sounds like speech leaves it. */
final class Mic {
    private final ConcurrentLinkedQueue<byte[]> out = new ConcurrentLinkedQueue<byte[]>();
    private final float[] levels = new float[128];
    private volatile int at;
    private volatile boolean on;
    private TargetDataLine line;
    private AudioFormat format;
    private Thread thread;
    volatile String wrong = "";
    /** Marks between the pieces of an open microphone: somebody begins to speak, has ended, it was nothing. */
    static final byte[] BEGIN = new byte[0], END = new byte[0], NOTHING = new byte[0];
    private volatile boolean open;
    volatile boolean hears;
    boolean open() { return on && open; }

    /** Opened, not yet listening. */
    void ready() {
        if (line != null || System.getProperty("rwsoul.mic") != null) { return; }
        Thread t = new Thread("RwSoul microphone opens") { @Override public void run() { unlock(); } };
        t.setDaemon(true);
        t.start();
    }
    private synchronized boolean unlock() {
        if (line != null && line.isOpen()) { return true; }
        // Most cards give 16000 at once; the others are brought down to it.
        for (float r : new float[] {16000, 48000, 44100}) { for (int ch = 1; ch <= 2; ch++) {
            AudioFormat f = new AudioFormat(r, 16, ch, true, false);
            try {
                DataLine.Info i = new DataLine.Info(TargetDataLine.class, f);
                TargetDataLine l = source.line(i);
                if (l == null) { continue; }
                l.open(f, (int) (r * ch * 2) / 2);
                line = l; format = f; wrong = "";
                LogWriter.info("RWSOUL microphone " + f);
                return true;
            } catch (Exception no) { wrong = String.valueOf(no.getMessage()); }
        } }
        if (wrong.isEmpty()) { wrong = "ni ga"; }
        return false;
    }

    /** Where the line comes from; a test gives its own. */
    interface Source { TargetDataLine line(DataLine.Info i) throws Exception; }
    Source source = new Source() { @Override public TargetDataLine line(DataLine.Info i) throws Exception { return AudioSystem.isLineSupported(i) ? (TargetDataLine) AudioSystem.getLine(i) : null; } };

    /** Tenths of a second without the least noise. A live microphone always hums a little; one that was pulled out and put in again gives pure nothing for ever. */
    private int dead;
    /** Reads the next tenth of a second, all channels but the first left out; a dead line is opened anew. Null when there is nothing to be had just now. */
    private short[] next(boolean open) {
        if (line == null) { if (!unlock()) { return null; } line.start(); }
        TargetDataLine l = line;
        int ch = format.getChannels(), rate = (int) format.getSampleRate();
        byte[] b = new byte[rate / 10 * ch * 2];
        int k = l.read(b, 0, b.length) / 2 / ch;
        if (!on) { return k > 0 ? first(b, k, ch, rate) : null; }
        boolean any = false;
        for (int i = 0; i < k * ch * 2 && !any; i++) { any = b[i] != 0; }
        dead = any ? 0 : dead + 1;
        // Within the first half second, so that most of the sentence is saved; a muted one may be silent too, therefore not all the time.
        if (dead == 4 || k <= 0 || open && dead > 0 && dead % 60 == 0) {
            LogWriter.info("RWSOUL the microphone gives nothing, opened anew");
            close(false);
            if (!unlock()) { return null; }
            line.start();
            if (k <= 0) { try { Thread.sleep(100); } catch (InterruptedException e) { return null; } }
        }
        return k > 0 ? first(b, k, ch, rate) : new short[0];
    }
    private static short[] first(byte[] b, int k, int ch, int rate) {
        short[] s = new short[k];
        for (int i = 0; i < k; i++) { s[i] = (short) (b[i * ch * 2] & 255 | b[i * ch * 2 + 1] << 8); }
        return down(s, rate);
    }

    void start() { start(false); }
    void start(final boolean listen) {
        out.clear();
        open = listen;
        hears = false;
        wrong = "";
        for (int i = 0; i < levels.length; i++) { levels[i] = 0; }
        on = true;
        final Thread old = thread;
        thread = new Thread("RwSoul microphone") {
            @Override public void run() {
                try {
                    if (old != null) { old.join(1000); }
                    String f = System.getProperty("rwsoul.mic");
                    if (f != null) { if (listen) { tapes(new File(f)); } else { tape(new File(f)); } } else if (unlock()) { if (listen) { stay(); } else { listen(); } }
                } catch (Exception bad) { wrong = String.valueOf(bad.getMessage()); LogWriter.info("RWSOUL microphone: " + bad); close(); }
            }
        };
        thread.setDaemon(true);
        thread.start();
    }
    /** Open: frame after frame goes through the gate. */
    private void stay() {
        line.flush();
        line.start();
        dead = 0;
        gate = new Gate(); early.clear(); rest = new short[0]; half2 = null;
        while (on) {
            short[] s = next(true);
            if (s == null) { if (!on) { break; } try { Thread.sleep(3000); } catch (InterruptedException e) { break; } continue; }
            if (s.length > 0) { through(s); }
        }
        if (gate.on()) { out.add(NOTHING); }
        hears = false;
        TargetDataLine l = line;
        if (l != null) { l.stop(); }
    }
    private Gate gate;
    /** The last moments before a voice was noticed: the first sound of a word is soft. */
    private final java.util.ArrayDeque<short[]> early = new java.util.ArrayDeque<short[]>();
    private short[] rest, half2;
    private void through(short[] s) {
        short[] a = new short[rest.length + s.length];
        System.arraycopy(rest, 0, a, 0, rest.length);
        System.arraycopy(s, 0, a, rest.length, s.length);
        int i = 0;
        for (; i + Gate.FRAME <= a.length; i += Gate.FRAME) {
            short[] f = java.util.Arrays.copyOfRange(a, i, i + Gate.FRAME);
            int g = gate.feed(a, i);
            if (g == Gate.NOTHING) { early.add(f); if (early.size() > 25) { early.poll(); } continue; }
            if (g == Gate.BEGINS) { hears = true; out.add(BEGIN); for (short[] x : early) { gather(x); } early.clear(); }
            gather(f);
            if (g == Gate.ENDS || g == Gate.WAS_NOTHING) { if (half2 != null) { out.add(Adpcm.pack(half2, 0, half2.length)); half2 = null; } out.add(g == Gate.ENDS ? END : NOTHING); hears = false; }
        }
        rest = java.util.Arrays.copyOfRange(a, i, a.length);
    }
    private void gather(short[] f) {
        short[] a = new short[(half2 == null ? 0 : half2.length) + f.length];
        if (half2 != null) { System.arraycopy(half2, 0, a, 0, half2.length); }
        System.arraycopy(f, 0, a, a.length - f.length, f.length);
        if (a.length < 3200) { half2 = a; return; }
        out.add(Adpcm.pack(a, 0, a.length));
        half2 = null;
    }
    /** For tests: whenever the file is new it is played into the open microphone, else the room is quiet. */
    private void tapes(File f) throws Exception {
        java.util.Random r = new java.util.Random(1);
        gate = new Gate(); early.clear(); rest = new short[0]; half2 = null;
        long seen = f.lastModified();
        short[] s = new short[0];
        for (int at = 0; on; at += 1600) {
            if (at >= s.length && f.lastModified() != seen) { Thread.sleep(200); seen = f.lastModified(); int[] rate = {Voice.RATE}; s = Tape.read(Files.readAllBytes(f.toPath()), rate); s = Tape.rate(s, rate[0], Voice.RATE); at = 0; }
            short[] q = new short[1600];
            for (int i = 0; i < q.length; i++) { q[i] = (short) Math.max(-32768, Math.min(32767, r.nextGaussian() * 12 + (at + i < s.length ? s[at + i] : 0))); }
            through(q);
            Thread.sleep(100);
        }
        hears = false;
    }

    private void listen() {
        line.flush();
        line.start();
        dead = 0;
        short[] half = null;
        while (on) {
            short[] s = next(false);
            if (s == null) { break; }
            if (s.length > 0) { half = piece(s, half); }
        }
        TargetDataLine l = line;
        if (l == null) { if (half != null) { out.add(Adpcm.pack(half, 0, half.length)); } return; }
        int ch = format.getChannels(), rate = (int) format.getSampleRate();
        byte[] b = new byte[rate / 10 * ch * 2];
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

    void stop() {
        on = false;
        Thread t = thread;
        if (t == null) { return; }
        try { t.join(350); } catch (InterruptedException gone) { /* what is there is sent */ }
        // Waits for a sound that never comes: the device is gone. The next word opens it anew.
        if (t.isAlive()) { final TargetDataLine l = line; line = null; if (l != null) { Thread c = new Thread("RwSoul microphone closes") { @Override public void run() { l.close(); } }; c.setDaemon(true); c.start(); } }
    }
    void close() { close(true); }
    private synchronized void close(boolean end) { if (end) { on = false; } if (line != null) { line.close(); line = null; } }
    List<byte[]> pieces() { List<byte[]> l = new ArrayList<byte[]>(); for (byte[] b; (b = out.poll()) != null; ) { l.add(b); } return l; }
    /** How loud it was, i tenths of a second ago. */
    float level(int i) { return i > 120 ? 0 : levels[at - i & 127]; }

    /** The wav reader of the server side. */
    private static final class Tape {
        static short[] read(byte[] b, int[] rate) throws java.io.IOException { return Voice.unwav(b, rate); }
        static short[] rate(short[] s, int a, int b) { return Voice.rate(s, a, b); }
    }
}
