package noppes.npcs.rework.soul;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

import com.google.gson.JsonParser;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.FMLEventChannel;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.internal.FMLProxyPacket;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.smart.Puppet;

/**
 * Speech both ways, all of it on the computer of the server: what a player says into his microphone is written down by whisper.cpp, what a soul says is
 * spoken by Piper. Both are free programs in customnpcs/voice; without them people type and read. No sound leaves this computer.
 */
public final class Voice implements Souls.Mouth {
    public static final String CHANNEL = "rwvoice";
    /** From the player: he presses the key or begins to speak, a piece of sound, he lets go, he thinks better of it, his microphone is open. To him: who can be spoken to, a piece of a voice, what was understood, with whom he is in a talk, somebody falls silent. */
    public static final byte START = 1, PIECE = 2, END = 3, DROP = 4, WHO = 5, SOUND = 6, HEARD = 7, TALK = 8, HUSH = 9, OPEN = 10;
    public static final int RATE = 16000, MOST = RATE * 40;
    public interface Ear { void hear(ByteBuf b); }
    public static Ear client;
    private static FMLEventChannel channel;
    private static final Voice ONE = new Voice();

    private static final class Speech { UUID to; boolean open; final List<short[]> pieces = new ArrayList<short[]>(); int n; long since; }
    private static final Map<UUID, Speech> SPEECHES = new HashMap<UUID, Speech>();
    private static final Map<UUID, String> TOLD = new HashMap<UUID, String>(), PARTNERS = new HashMap<UUID, String>();
    /** Whose microphone listens without a key. */
    private static final java.util.Set<UUID> OPENED = new java.util.HashSet<UUID>();
    static boolean open(EntityPlayerMP p) { return OPENED.contains(p.getUniqueID()); }
    static boolean speaking(UUID p) { return SPEECHES.containsKey(p); }
    private static final ExecutorService EARS = one("RwSoul ears"), MOUTH = one("RwSoul mouth");
    private static ExecutorService one(final String n) { return Executors.newSingleThreadExecutor(new ThreadFactory() { @Override public Thread newThread(Runnable r) { Thread t = new Thread(r, n); t.setDaemon(true); return t; } }); }

    private Voice() { }

    static void install() {
        if (channel != null || CustomNpcs.RwVoice < 1) { return; }
        channel = NetworkRegistry.INSTANCE.newEventDrivenChannel(CHANNEL);
        channel.register(ONE);
        Souls.mouth = ONE;
    }

    // ---- the wire

    public static void toServer(ByteBuf b) { channel.sendToServer(new FMLProxyPacket(new PacketBuffer(b), CHANNEL)); }
    private static void send(EntityPlayerMP p, ByteBuf b) { channel.sendTo(new FMLProxyPacket(new PacketBuffer(b), CHANNEL), p); }
    public static void text(ByteBuf b, String s) { byte[] u = s.getBytes(StandardCharsets.UTF_8); b.writeShort(u.length); b.writeBytes(u); }
    public static String text(ByteBuf b) { byte[] u = new byte[Math.min(b.readUnsignedShort(), b.readableBytes())]; b.readBytes(u); return new String(u, StandardCharsets.UTF_8); }

    @SubscribeEvent public void client(FMLNetworkEvent.ClientCustomPacketEvent e) { if (client != null) { client.hear(Unpooled.copiedBuffer(e.getPacket().payload())); } }
    @SubscribeEvent public void server(FMLNetworkEvent.ServerCustomPacketEvent e) {
        ByteBuf b = e.getPacket().payload();
        if (!(e.getHandler() instanceof NetHandlerPlayServer) || b.readableBytes() < 1 || b.readableBytes() > 20000) { return; }
        final EntityPlayerMP p = ((NetHandlerPlayServer) e.getHandler()).player;
        final byte what = b.readByte();
        final byte[] rest = new byte[b.readableBytes()];
        b.readBytes(rest);
        p.getServerWorld().addScheduledTask(new Runnable() { @Override public void run() { from(p, what, rest); } });
    }

    private static void from(final EntityPlayerMP p, byte what, byte[] b) {
        Speech s = SPEECHES.get(p.getUniqueID());
        switch (what) {
            case START: {
                Puppet to = null;
                if (b.length == 4) { int id = Unpooled.wrappedBuffer(b).readInt(); for (Puppet q : Puppet.all()) { if (q.npc().getEntityId() == id && reaches(p, q)) { to = q; } } }
                boolean open = b.length == 4 && Unpooled.wrappedBuffer(b).readInt() == -1;
                if (to == null && !open) { return; }
                s = new Speech();
                s.open = open;
                if (open) { s.since = System.currentTimeMillis(); SPEECHES.put(p.getUniqueID(), s); ears(true); return; }
                s.to = to.npc().getUniqueID();
                s.since = System.currentTimeMillis();
                SPEECHES.put(p.getUniqueID(), s);
                Soul q = Souls.on() ? Souls.of(to) : null;
                if (q != null) { q.listen(to, p); }
                ears(true);
                return;
            }
            case PIECE: if (s != null && s.n < MOST) { short[] q = Adpcm.open(b); s.pieces.add(q); s.n += q.length; } return;
            case OPEN: if (b.length == 1 && b[0] == 1) { OPENED.add(p.getUniqueID()); } else { OPENED.remove(p.getUniqueID()); } return;
            case DROP: SPEECHES.remove(p.getUniqueID()); return;
            case END: {
                SPEECHES.remove(p.getUniqueID());
                if (s == null || s.n < RATE * 3 / 10) { return; }
                final short[] all = new short[s.n];
                int k = 0;
                for (short[] q : s.pieces) { System.arraycopy(q, 0, all, k, q.length); k += q.length; }
                final UUID to = s.to;
                hear(all, s.open, new Then() { @Override public void on(String text, String wrong) { understood(p, to, text, wrong); } });
                return;
            }
            default:
        }
    }
    /** Near by, or his own general anywhere: a lord has a horn that carries over the whole land. */
    static boolean reaches(EntityPlayerMP p, Puppet q) { return q.npc().isEntityAlive() && (p.world == q.npc().world && p.getDistanceSq(q.npc()) < 48 * 48 || p.getUniqueID().equals(q.lord())); }

    private static void understood(EntityPlayerMP p, UUID to, String text, String wrong) {
        // Without a key silence and noise are nothing to complain of.
        if (text.isEmpty()) { if (to != null) { heard(p, "", wrong, "", true); } return; }
        Address.For f = Address.say(p, text, true, to);
        if (f == Address.For.OTHER) { Puppet.other(p, text); }
        // What was not for anybody here is not written down anywhere.
        if (to == null) { LogWriter.info("RWSOUL that was for " + (f == Address.For.NOBODY ? "nobody here" : f.name().toLowerCase(Locale.ROOT))); }
        if (Address.last != null) { heard(p, text, "", Address.last.name(), f == Address.For.SOUL); }
    }
    private static void heard(EntityPlayerMP p, String text, String wrong, String who, boolean sure) {
        ByteBuf b = Unpooled.buffer();
        b.writeByte(HEARD);
        text(b, text); text(b, wrong); text(b, who); b.writeBoolean(sure);
        send(p, b);
    }

    /** Twice a second: tells every player who listens to him, when that has changed. */
    static void tick(int ticks) {
        if (channel == null || ticks % 20 != 0) { return; }
        List<Puppet> all = Puppet.all();
        for (EntityPlayerMP p : Souls.mc().getPlayerList().getPlayers()) {
            StringBuilder key = new StringBuilder();
            ByteBuf b = Unpooled.buffer();
            b.writeByte(WHO);
            b.writeBoolean(whisper() != null);
            int at = b.writerIndex(), n = 0;
            b.writeByte(0);
            for (Puppet q : all) {
                if (n >= 32 || !reaches(p, q)) { continue; }
                n++;
                boolean lord = p.getUniqueID().equals(q.lord());
                b.writeInt(q.npc().getEntityId()); b.writeBoolean(lord); text(b, q.name());
                key.append(q.npc().getEntityId()).append(lord).append(q.name()).append(';');
            }
            b.setByte(at, n);
            key.append(whisper() != null);
            String with = Address.partner(p), was = PARTNERS.put(p.getUniqueID(), with);
            if (!with.equals(was == null ? "" : was)) { ByteBuf t = Unpooled.buffer(); t.writeByte(TALK); text(t, with); send(p, t); }
            String old = TOLD.put(p.getUniqueID(), key.toString());
            if (n == 0 && old == null || key.toString().equals(old)) { continue; }
            LogWriter.info("RWSOUL " + p.getName() + " may speak to " + key);
            send(p, b);
        }
        if (ticks % 200 == 0) {
            for (Iterator<UUID> i = TOLD.keySet().iterator(); i.hasNext(); ) { if (Souls.mc().getPlayerList().getPlayerByUUID(i.next()) == null) { i.remove(); } }
            PARTNERS.keySet().retainAll(TOLD.keySet()); OPENED.retainAll(TOLD.keySet()); SPEECHES.keySet().retainAll(TOLD.keySet());
            if (ears != null && System.currentTimeMillis() - used > 1800000) { deaf(); }
        }
    }

    // ---- ears: whisper.cpp

    interface Then { void on(String text, String wrong); }
    static File dir() { File f = new File(CustomNpcs.Dir, "voice"); f.mkdirs(); return f; }
    private static volatile Process ears;
    private static boolean hooked;
    private static int port;
    private static volatile long used;
    private static File program;
    private static long looked;

    /** The program, wherever in the folder it lies. */
    private static synchronized File whisper() {
        if (Integer.getInteger("rwsoul.ears") != null) { return dir(); }
        long now = System.currentTimeMillis();
        if (now - looked > 15000) { looked = now; program = find(dir(), 3, "whisper-server.exe", "whisper-server"); if (program != null && model() == null) { program = null; } }
        return program;
    }
    private static File find(File d, int deep, String... names) {
        File[] l = d.listFiles();
        if (l == null) { return null; }
        for (File f : l) { if (f.isFile() && Arrays.asList(names).contains(f.getName().toLowerCase(Locale.ROOT))) { return f; } }
        if (deep > 0) { for (File f : l) { if (f.isDirectory()) { File r = find(f, deep - 1, names); if (r != null) { return r; } } } }
        return null;
    }
    private static File model() {
        File best = null;
        for (File d : new File[] {dir(), new File(dir(), "models")}) { File[] l = d.listFiles(); if (l != null) { for (File f : l) { if (f.getName().startsWith("ggml-") && f.getName().endsWith(".bin") && (best == null || f.length() > best.length())) { best = f; } } } }
        return best;
    }

    /** Starts it when it does not run; a model needs some seconds to load, so this begins with the first word. */
    private static synchronized boolean ears(boolean start) {
        used = System.currentTimeMillis();
        // A server for speech that somebody else runs; also for tests.
        if (Integer.getInteger("rwsoul.ears") != null) { port = Integer.getInteger("rwsoul.ears"); return true; }
        if (ears != null && ears.isAlive()) { return true; }
        File w = whisper(), m = model();
        if (!start || w == null || m == null) { return false; }
        try {
            try (ServerSocket s = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) { port = s.getLocalPort(); }
            List<String> c = new ArrayList<String>(Arrays.asList(w.getAbsolutePath(), "-m", m.getAbsolutePath(), "--host", "127.0.0.1", "--port", "" + port, "-l", language(), "-t", "4"));
            // On a graphics card there is time to weigh several readings; on the processor one sentence takes long enough as it is.
            if (card(w.getParentFile())) { c.addAll(Arrays.asList("-bs", "5", "-bo", "5")); }
            ProcessBuilder b = new ProcessBuilder(c);
            b.directory(w.getParentFile());
            b.redirectErrorStream(true);
            b.redirectOutput(ProcessBuilder.Redirect.to(new File(dir(), "whisper.log")));
            ears = b.start();
            if (!hooked) { hooked = true; Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() { @Override public void run() { Process p = ears; if (p != null) { p.destroy(); } } })); }
            LogWriter.info("RWSOUL ears open: " + m.getName() + " on port " + port);
            return true;
        } catch (IOException bad) { LogWriter.info("RWSOUL no ears: " + bad.getMessage()); return false; }
    }
    private static boolean card(File d) { String[] l = d.list(); if (l != null) { for (String n : l) { if (n.matches("(lib)?(ggml-(cuda|vulkan).*|cublas(?!Lt).*)")) { return true; } } } return false; }
    private static synchronized void deaf() { if (ears != null) { ears.destroy(); ears = null; } }
    private static String language() { return "en".equalsIgnoreCase(CustomNpcs.RwSmartLanguage) ? "en" : "sl"; }

    static void hear(short[] s, Then then) { hear(s, false, then); }
    private static void hear(final short[] s, final boolean open, final Then then) {
        if (!ears(true)) { then.on("", Soul.sl() ? "Na strežniku ni programa za prepoznavo govora (mapa customnpcs/voice)." : "The server has no program that understands speech (folder customnpcs/voice)."); return; }
        if (nobodySpeaks(s)) { LogWriter.info("RWSOUL heard " + String.format("%.1f", s.length / (double) RATE) + " s without a voice"); if (open) { return; } then.on("", Soul.sl() ? "Nič nisem slišal. Je mikrofon vklopljen?" : "Nothing was heard. Is the microphone on?"); return; }
        final StringBuilder names = new StringBuilder();
        for (Puppet p : Puppet.all()) { names.append(p.name()).append(", "); }
        EARS.execute(new Runnable() { @Override public void run() {
            String t = "", w = "";
            long t0 = System.nanoTime();
            try { t = ask(s, names.toString()); } catch (IOException bad) { w = Soul.sl() ? "Nisem razumel (" + bad.getMessage() + ")." : "Not understood (" + bad.getMessage() + ")."; }
            t = t.replaceAll("\\[[^\\]]*\\]|\\([^)]*\\)", " ").replaceAll("\\s+", " ").trim();
            // What it invents when there is only noise.
            if (t.matches("(?i)[\\s.…-]*|.*(podnapis|titlovi|subtitles|hvala za ogled|hvala što pratite|hvala na svi|ďakujem za|thanks for watching).*")) { t = ""; if (w.isEmpty()) { w = Soul.sl() ? "Nič nisem slišal." : "Nothing was heard."; } }
            if (open && invented(t)) { t = ""; }
            LogWriter.info("RWSOUL heard " + String.format("%.1f", s.length / (double) RATE) + " s of speech in " + (System.nanoTime() - t0) / 1000000 + " ms" + (open ? "" : ": " + t) + w);
            final String a = t, b = w;
            Souls.later(new Runnable() { @Override public void run() { then.on(a, b); } });
        } });
    }

    private static final String HINT = "Gregor, zgradi obzidje okoli gradu. Dovolj, tiho bodi. Dej mi nared en stražni stolp, pa postav še watchtowerje. Koliko sužnjev dela v rudniku? Mami, takoj pridem! Vitezi in lokostrelci naj napadejo. Kaj praviš, Gregor? Pokaži mi načrt in začni graditi.", HINT_EN = "Gregor, build a wall around the castle. Put up watchtowers and a gate. How many slaves work in the mine? Let the knights and archers attack. Where is the chest? Show me the plan and start building.";
    /** Out of noise it may make the very sentences it was given as an example, one after the other; a single one of them somebody may really say. */
    static boolean invented(String t) { String h = " " + String.join(" ", Address.words(Soul.sl() ? HINT : HINT_EN)) + " ", x = String.join(" ", Address.words(t)); return Address.words(t).size() > 7 && h.contains(" " + x + " "); }
    private static String ask(short[] s, String names) throws IOException {
        loud(s);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        String cut = "rwvoice" + Long.toHexString(System.nanoTime());
        field(o, cut, "language", language());
        field(o, cut, "response_format", "json");
        field(o, cut, "temperature", "0.0");
        // Whole sentences, one of them as people really speak, help it more than a list of words (18 % wrong words instead of 21 %).
        field(o, cut, "prompt", names + (Soul.sl() ? HINT : HINT_EN));
        o.write(("--" + cut + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"a.wav\"\r\nContent-Type: audio/wav\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        o.write(wav(s, RATE));
        o.write(("\r\n--" + cut + "--\r\n").getBytes(StandardCharsets.UTF_8));
        IOException last = null;
        // Right after the start the model is still being read.
        for (int i = 0; i < 60; i++) {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL("http://127.0.0.1:" + port + "/inference").openConnection();
                c.setConnectTimeout(1000); c.setReadTimeout(150000); c.setDoOutput(true); c.setRequestMethod("POST");
                c.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + cut);
                c.setFixedLengthStreamingMode(o.size());
                try (OutputStream q = c.getOutputStream()) { o.writeTo(q); }
                if (c.getResponseCode() != 200) { throw new IOException("answer " + c.getResponseCode()); }
                try (InputStream q = c.getInputStream()) { return new JsonParser().parse(new InputStreamReader(q, StandardCharsets.UTF_8)).getAsJsonObject().get("text").getAsString(); }
            } catch (java.net.ConnectException early) { last = early; if (!ears(false)) { throw new IOException("the program for speech ended; see customnpcs/voice/whisper.log"); } try { Thread.sleep(500); } catch (InterruptedException stop) { throw early; } }
            catch (RuntimeException odd) { throw new IOException("odd answer"); }
        }
        throw last;
    }
    private static void field(ByteArrayOutputStream o, String cut, String n, String v) throws IOException { o.write(("--" + cut + "\r\nContent-Disposition: form-data; name=\"" + n + "\"\r\n\r\n" + v + "\r\n").getBytes(StandardCharsets.UTF_8)); }

    /** Noise and hum stay equally loud all the time, speech goes up and down: measured 1.0 to 1.7 against 7 and more. In silence whisper would invent words. */
    static boolean nobodySpeaks(short[] s) {
        int w = RATE / 50, n = s.length / w;
        if (n < 5) { return true; }
        double[] e = new double[n];
        for (int i = 0; i < n; i++) { double q = 0; for (int k = 0; k < w; k++) { q += (double) s[i * w + k] * s[i * w + k]; } e[i] = Math.sqrt(q / w); }
        Arrays.sort(e);
        double high = e[(int) ((n - 1) * 0.9)], low = e[(int) ((n - 1) * 0.15)];
        return high < 40 || high / (low + 1) < 2.5;
    }

    /** A quiet microphone is made louder. */
    private static void loud(short[] s) { int m = 1; for (short v : s) { m = Math.max(m, Math.abs((int) v)); } double k = Math.min(12, 26000.0 / m); if (k > 1.2) { for (int i = 0; i < s.length; i++) { s[i] = (short) (s[i] * k); } } }
    static byte[] wav(short[] s, int rate) {
        java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(44 + s.length * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(36 + s.length * 2).put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII)).putInt(16).putShort((short) 1).putShort((short) 1).putInt(rate).putInt(rate * 2).putShort((short) 2).putShort((short) 16).put("data".getBytes(StandardCharsets.US_ASCII)).putInt(s.length * 2);
        for (short v : s) { b.putShort(v); }
        return b.array();
    }
    /** Mono sound out of a wav file; its rate goes to rate[0]. */
    public static short[] unwav(byte[] f, int[] rate) throws IOException {
        java.nio.ByteBuffer b = java.nio.ByteBuffer.wrap(f).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        if (f.length < 44 || b.getInt(0) != 0x46464952) { throw new IOException("no wav"); }
        int at = 12, ch = 1;
        while (at + 8 <= f.length) {
            int id = b.getInt(at), n = b.getInt(at + 4);
            if (id == 0x20746D66) { ch = b.getShort(at + 10); rate[0] = b.getInt(at + 12); if (b.getShort(at + 22) != 16) { throw new IOException("16 bit only"); } }
            if (id == 0x61746164) { if (n < 0 || n > f.length - at - 8) { n = f.length - at - 8; } short[] s = new short[n / 2 / ch]; for (int i = 0; i < s.length; i++) { s[i] = b.getShort(at + 8 + i * 2 * ch); } return s; }
            at += 8 + n + (n & 1);
        }
        throw new IOException("no sound in it");
    }
    public static short[] rate(short[] s, int from, int to) {
        if (from == to) { return s; }
        short[] o = new short[(int) ((long) s.length * to / from)];
        for (int i = 0; i < o.length; i++) { double x = (double) i * from / to; int k = (int) x; double d = x - k; o[i] = (short) (s[Math.min(k, s.length - 1)] * (1 - d) + s[Math.min(k + 1, s.length - 1)] * d); }
        return o;
    }

    // ---- a mouth: Piper

    /** One running program for every voice and pace. */
    private static final class Speaker { Process p; OutputStream in; BufferedReader out; long used; }
    private static final Map<String, Speaker> SPEAKERS = new HashMap<String, Speaker>();
    private static volatile int turn;
    /** Whoever was interrupted, and at which of his speeches. */
    private static final Map<UUID, Integer> CUT = new java.util.concurrent.ConcurrentHashMap<UUID, Integer>(), SPOKE = new java.util.concurrent.ConcurrentHashMap<UUID, Integer>();
    private static boolean cut(UUID who, int t) { Integer c = CUT.get(who); return c != null && t <= c; }
    /** Somebody speaks to him: he stops in the middle of the word, as people do. */
    static void hush(Puppet q) {
        UUID id = q.npc().getUniqueID();
        q.hush();
        Integer s = SPOKE.remove(id);
        if (channel == null || s == null) { return; }
        CUT.put(id, s);
        for (EntityPlayerMP p : Souls.mc().getPlayerList().getPlayers()) { ByteBuf b = Unpooled.buffer(5); b.writeByte(HUSH); b.writeInt(q.npc().getEntityId()); send(p, b); }
    }
    private static File piper;
    private static long sought;
    // ---- M30: a voice with feelings, by a program of its own in customnpcs/voice/feelings: govorec.py, <voice>.wav or .npz, and program.txt with the path of Python

    private static final Map<String, Long> FELT = new java.util.concurrent.ConcurrentHashMap<String, Long>();
    private static File feelings() { return new File(dir(), "feelings"); }
    /** Whether his voice is one that acts and not only reads. */
    static boolean feels(Character c) {
        if (c.voice.isEmpty() || CustomNpcs.RwVoice < 2) { return false; }
        Long at = FELT.get(c.voice);
        if (at != null && System.currentTimeMillis() - Math.abs(at) < 15000) { return at > 0; }
        File d = feelings();
        boolean on = new File(d, "govorec.py").exists() && new File(d, "program.txt").exists() && (new File(d, c.voice + ".wav").exists() || new File(d, c.voice + ".npz").exists());
        FELT.put(c.voice, on ? System.currentTimeMillis() : -System.currentTimeMillis());
        return on;
    }
    /** It takes some seconds to wake; that is done while he still thinks. */
    static void warm(final Character c) {
        if (feels(c) && System.getProperty("rwsoul.mouth") == null) { MOUTH.execute(new Runnable() { @Override public void run() { try { speaker(c); } catch (IOException bad) { LogWriter.info("RWSOUL no voice: " + bad.getMessage()); } } }); }
    }
    /** Sentences, but no crumbs: a single word sounds like nothing. */
    static List<String> sentences(String t, boolean feels) {
        List<String> l = new ArrayList<String>();
        for (String s : t.split("(?<=[.!?…])\\s+")) {
            if (s.trim().isEmpty()) { continue; }
            String last = l.isEmpty() ? "" : l.get(l.size() - 1);
            if (feels && !l.isEmpty() && (Soul.plain(last).length() < 24 || Soul.plain(s).length() < 12)) { l.set(l.size() - 1, last + " " + s.trim()); } else { l.add(s.trim()); }
        }
        return l;
    }

    /** Whether he can be heard; else people have to read. */
    static synchronized boolean speaks(Character c) {
        if (channel == null || c.voice.isEmpty() || CustomNpcs.RwVoice < 2) { return false; }
        if (System.getProperty("rwsoul.mouth") != null) { return true; }
        if (feels(c)) { return true; }
        long now = System.currentTimeMillis();
        if (now - sought > 15000) { sought = now; piper = find(dir(), 3, "piper.exe", "piper"); }
        return piper != null && find(dir(), 3, c.voice.toLowerCase(Locale.ROOT) + ".onnx") != null;
    }

    @Override public void say(final EntityNPCInterface who, final Character c, final String text, final Runnable failed) {
        if (c.voice.isEmpty() || CustomNpcs.RwVoice < 2) { return; }
        final int id = who.getEntityId(), t = ++turn;
        final UUID me = who.getUniqueID();
        SPOKE.put(me, t);
        MOUTH.execute(new Runnable() { @Override public void run() {
            // Sentence by sentence, so the first one is heard while the others are still being made.
            for (final String s : sentences(feels(c) ? text : Soul.plain(text), feels(c))) {
                if (cut(me, t)) { return; }
                try {
                    long t0 = System.nanoTime();
                    final int[] rate = {22050};
                    final short[] w = speak(c, s, rate);
                    if (w == null) { Souls.later(failed); return; }
                    LogWriter.info("RWSOUL spoke " + String.format("%.1f", w.length / (double) rate[0]) + " s in " + (System.nanoTime() - t0) / 1000000 + " ms");
                    Souls.later(new Runnable() { @Override public void run() { spread(me, id, t, w, rate[0], (float) c.pitch); } });
                } catch (IOException bad) { LogWriter.info("RWSOUL no voice: " + bad.getMessage()); Souls.later(failed); return; }
            }
        } });
    }

    static short[] speak(Character c, String s, int[] rate) throws IOException {
        // For tests: a recording instead of the program.
        if (System.getProperty("rwsoul.mouth") != null) { return unwav(Files.readAllBytes(new File(System.getProperty("rwsoul.mouth")).toPath()), rate); }
        boolean feels = feels(c);
        Speaker p = speaker(c);
        if (p == null) { return null; }
        p.used = System.currentTimeMillis();
        p.in.write(((feels ? c.voice + "\t" : "") + s.replaceAll("\\s+", " ") + "\n").getBytes(StandardCharsets.UTF_8));
        p.in.flush();
        String f = p.out.readLine();
        if (f == null) { SPEAKERS.values().remove(p); throw new IOException("the program for the voice ended; see customnpcs/voice/" + (feels ? "feelings.log" : "piper.log")); }
        if (f.trim().isEmpty()) { throw new IOException("the voice failed at: " + s); }
        File w = new File(f.trim());
        byte[] b = Files.readAllBytes(w.toPath());
        w.delete();
        return unwav(b, rate);
    }
    /** The program that speaks for him, started when it does not run. */
    private static Speaker speaker(Character c) throws IOException {
        if (feels(c)) {
            Speaker q = SPEAKERS.get("feelings");
            if (q != null && q.p.isAlive()) { return q; }
            File d = feelings();
            ProcessBuilder b = new ProcessBuilder(new String(Files.readAllBytes(new File(d, "program.txt").toPath()), StandardCharsets.UTF_8).replace("\uFEFF", "").trim().split("\\R")[0].trim(), "-X", "utf8", "-I", new File(d, "govorec.py").getAbsolutePath());
            b.directory(d);
            b.redirectError(ProcessBuilder.Redirect.to(new File(dir(), "feelings.log")));
            SPEAKERS.put("feelings", q = start(b));
            return q;
        }
        File exe = find(dir(), 3, "piper.exe", "piper"), v = find(dir(), 3, c.voice.toLowerCase(Locale.ROOT) + ".onnx");
        if (exe == null || v == null) { return null; }
        // A deeper voice is played slower, so it has to be spoken faster.
        String pace = String.format(Locale.ROOT, "%.2f", c.pitch / c.pace), key = v.getName() + pace;
        Speaker p = SPEAKERS.get(key);
        if (p == null || !p.p.isAlive()) {
            File tmp = new File(System.getProperty("java.io.tmpdir"), "rwsoul");
            tmp.mkdirs();
            ProcessBuilder b = new ProcessBuilder(exe.getAbsolutePath(), "--model", v.getAbsolutePath(), "--output_dir", tmp.getAbsolutePath(), "--length_scale", pace, "--sentence_silence", "0.1", "--quiet");
            b.directory(exe.getParentFile());
            b.redirectError(ProcessBuilder.Redirect.to(new File(dir(), "piper.log")));
            SPEAKERS.put(key, p = start(b));
        }
        return p;
    }
    private static Speaker start(ProcessBuilder b) throws IOException {
        Speaker p = new Speaker();
        p.p = b.start();
        p.in = p.p.getOutputStream();
        p.out = new BufferedReader(new InputStreamReader(p.p.getInputStream(), StandardCharsets.UTF_8));
        return p;
    }

    /** To everybody near, and to his lord wherever he is. */
    private static void spread(UUID me, int id, int t, short[] w, int rate, float pitch) {
        Puppet q = null;
        for (Puppet x : Puppet.all()) { if (x.npc().getUniqueID().equals(me)) { q = x; } }
        if (q == null || cut(me, t)) { return; }
        List<EntityPlayerMP> near = new ArrayList<EntityPlayerMP>();
        for (EntityPlayerMP p : Souls.mc().getPlayerList().getPlayers()) { if (p.world == q.npc().world && p.getDistanceSq(q.npc()) < 40 * 40 || p.getUniqueID().equals(q.lord())) { near.add(p); } }
        if (near.isEmpty()) { return; }
        // Pieces no larger than a chunk of land.
        for (int i = 0; i < w.length; i += 40000) {
            byte[] a = Adpcm.pack(w, i, Math.min(w.length, i + 40000));
            for (EntityPlayerMP p : near) {
                ByteBuf b = Unpooled.buffer(a.length + 64);
                b.writeByte(SOUND); b.writeInt(id); b.writeInt(t); b.writeInt(rate); b.writeFloat(pitch); b.writeBoolean(p.world != q.npc().world || p.getDistanceSq(q.npc()) > 40 * 40);
                b.writeDouble(q.npc().posX); b.writeDouble(q.npc().posY + q.npc().getEyeHeight()); b.writeDouble(q.npc().posZ);
                b.writeBytes(a);
                send(p, b);
            }
        }
    }

    static String state() { return "ears: " + (whisper() == null ? "none" : (model() == null ? "elsewhere" : model().getName()) + (ears(false) ? ", awake" : ", asleep")) + "; voice: " + (find(dir(), 3, "piper.exe", "piper") == null ? "none" : "Piper") + (new File(feelings(), "program.txt").exists() ? ", with feelings" : ""); }

    static void stop() {
        deaf();
        SPEECHES.clear(); TOLD.clear(); PARTNERS.clear(); OPENED.clear(); CUT.clear(); SPOKE.clear();
        MOUTH.execute(new Runnable() { @Override public void run() { for (Speaker s : SPEAKERS.values()) { s.p.destroy(); } SPEAKERS.clear(); } });
    }
}
