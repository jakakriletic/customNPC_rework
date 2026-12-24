package si.ladja.xaerofleet.qa;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import si.ladja.xaerofleet.client.ArmyClient;
import si.ladja.xaerofleet.network.ArmyMarker;

/**
 * QA cinema (development only): a smooth camera for the spectator player and a recorder that pipes the game's own
 * frames to ffmpeg, so the game window need not be in front. Camera moves are evaluated every rendered frame with
 * the partial tick, so they are smooth at any frame rate.
 * <ul>
 * <li>{@code !cam x y z yaw pitch ticks} glide there (ease in/out); with {@code !look} set, yaw/pitch are ignored.</li>
 * <li>{@code !look x y z} keep looking at a point; {@code !look army name} at an army; {@code !look off}.</li>
 * <li>{@code !orbit cx cy cz radius height fromDeg toDeg ticks} circle around a point, looking at it.</li>
 * <li>{@code !track army back height side ticks} ride along behind an army (relative to its march direction).</li>
 * <li>{@code !camstop} hold the camera where it is; {@code !hud 0|1} hide or show the HUD.</li>
 * <li>{@code !rec name [fps]} start recording to {@code <game>/qa/video/name.mp4}; {@code !rec stop}.</li>
 * </ul>
 */
final class QaCinema {
    private QaCinema() { }

    private enum Kind { NONE, GLIDE, ORBIT, TRACK, HOLD }
    private static Kind kind = Kind.NONE;
    private static double[] from, to, orbit;
    private static double start, length;
    private static double lookX = Double.NaN, lookY, lookZ;
    private static String lookArmy, trackArmy;
    private static double trackBack, trackHeight, trackSide;
    private static double trackX = Double.NaN, trackZ, trackDir;
    private static long clientTicks;

    /** Key bindings held down by !key ... down, pressed again every client tick (the game would release them). */
    private static final java.util.Set<net.minecraft.client.settings.KeyBinding> held = new java.util.HashSet<>();

    static void tick() {
        clientTicks++;
        for (net.minecraft.client.settings.KeyBinding k : held) { net.minecraft.client.settings.KeyBinding.setKeyBindState(k.getKeyCode(), true); }
        // Army markers come only while the map is open: ask for them every second while the camera follows armies.
        if ((lookArmy != null || kind == Kind.TRACK) && clientTicks % 20 == 0 && Minecraft.getMinecraft().player != null) {
            si.ladja.xaerofleet.network.FleetNetwork.CHANNEL.sendToServer(new si.ladja.xaerofleet.network.ArmyRequest());
        }
    }

    /** Centre of the named armies (comma separated), null when none is known. */
    private static double[] centre(String names) {
        double x = 0, y = 0, z = 0; int n = 0;
        for (String name : names.split(",")) {
            ArmyMarker m = marker(name);
            if (m != null && m.members > 0) { x += m.x; y += m.y; z += m.z; n++; }
        }
        return n == 0 ? null : new double[] {x / n, y / n, z / n};
    }
    private static double smoothX = Double.NaN, smoothY, smoothZ;

    private static double now() { return clientTicks + Minecraft.getMinecraft().getRenderPartialTicks(); }

    static String command(String cmd, String arg) {
        Minecraft mc = Minecraft.getMinecraft();
        String[] a = arg.trim().isEmpty() ? new String[0] : arg.trim().split("\\s+");
        EntityPlayerSP p = mc.player;
        switch (cmd) {
            case "!cam": {
                if (p == null) { return "ERR no player"; }
                from = new double[] {p.posX, p.posY, p.posZ, p.rotationYaw, p.rotationPitch};
                to = new double[] {d(a[0]), d(a[1]), d(a[2]), d(a[3]), d(a[4])};
                // Turn the short way round.
                while (to[3] - from[3] > 180) { to[3] -= 360; }
                while (to[3] - from[3] < -180) { to[3] += 360; }
                length = Math.max(1, d(a[5])); start = now(); kind = Kind.GLIDE;
                return "OK cam " + arg;
            }
            case "!look":
                if (a.length == 0 || a[0].equals("off")) { lookX = Double.NaN; lookArmy = null; return "OK look off"; }
                if (a[0].equals("army")) { lookArmy = a[1]; lookX = 0; smoothX = Double.NaN; return "OK look army " + a[1]; }
                lookArmy = null; lookX = d(a[0]); lookY = d(a[1]); lookZ = d(a[2]);
                return "OK look " + arg;
            case "!orbit":
                orbit = new double[] {d(a[0]), d(a[1]), d(a[2]), d(a[3]), d(a[4]), d(a[5]), d(a[6])};
                length = Math.max(1, d(a[7])); start = now(); kind = Kind.ORBIT;
                return "OK orbit " + arg;
            case "!track":
                trackArmy = a[0]; trackBack = d(a[1]); trackHeight = d(a[2]); trackSide = d(a[3]);
                length = Math.max(1, d(a[4])); start = now(); trackX = Double.NaN; kind = Kind.TRACK;
                return "OK track " + arg;
            case "!mount": return mount(d(a[0]));
            case "!ground": return ground(d(a[0]), d(a[1]));
            case "!render":
                mc.gameSettings.renderDistanceChunks = Integer.parseInt(a[0]);
                mc.renderGlobal.setDisplayListEntitiesDirty();
                return "OK render " + a[0];
            case "!key": return key(a[0], a.length > 1 ? a[1] : "tap");
            case "!click": return click(Integer.parseInt(a[0]), Integer.parseInt(a[1]), a.length > 2 ? Integer.parseInt(a[2]) : 0);
            case "!camstop": kind = Kind.HOLD; return "OK camstop";
            case "!hud": mc.gameSettings.hideGUI = a.length > 0 && a[0].equals("0"); return "OK hud " + arg;
            case "!rec":
                if (a.length > 0 && a[0].equals("stop")) { return stopRec(); }
                return startRec(a.length > 0 ? a[0] : "qa", a.length > 1 ? Integer.parseInt(a[1]) : 30);
            default: return null;
        }
    }

    private static double d(String s) { return Double.parseDouble(s); }

    /** {@code !ground x z}: put the player on the ground (tree crowns are not ground) at x z, server side. */
    private static String ground(double x, double z) {
        Minecraft mc = Minecraft.getMinecraft();
        net.minecraft.server.integrated.IntegratedServer srv = mc.getIntegratedServer();
        if (srv == null || mc.player == null) { return "ERR no integrated server"; }
        final java.util.UUID me = mc.player.getUniqueID();
        final int dim = mc.player.dimension;
        srv.addScheduledTask(() -> {
            net.minecraft.world.WorldServer w = srv.getWorld(dim);
            net.minecraft.entity.player.EntityPlayerMP pl = srv.getPlayerList().getPlayerByUUID(me);
            if (pl == null) { return; }
            w.getChunkProvider().provideChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
            net.minecraft.util.math.BlockPos top = w.getTopSolidOrLiquidBlock(new net.minecraft.util.math.BlockPos(x, 0, z));
            pl.setPositionAndUpdate(Math.floor(x) + 0.5, top.getY(), Math.floor(z) + 0.5);
            ArmyQa.log("OK ground " + (int) x + "," + top.getY() + "," + (int) z);
        });
        return "OK ground scheduled";
    }

    /** {@code !mount r}: every CNPC NPC within r of the player that rides nothing mounts the nearest free horse
     * (on the integrated server thread; vanilla 1.12 has no ride command). */
    private static String mount(double r) {
        Minecraft mc = Minecraft.getMinecraft();
        net.minecraft.server.integrated.IntegratedServer srv = mc.getIntegratedServer();
        if (srv == null || mc.player == null) { return "ERR no integrated server"; }
        final java.util.UUID me = mc.player.getUniqueID();
        final int dim = mc.player.dimension;
        srv.addScheduledTask(() -> {
            net.minecraft.world.WorldServer w = srv.getWorld(dim);
            net.minecraft.entity.player.EntityPlayer pl = w.getPlayerEntityByUUID(me);
            if (pl == null) { return; }
            net.minecraft.util.math.AxisAlignedBB box = pl.getEntityBoundingBox().grow(r);
            java.util.List<net.minecraft.entity.passive.AbstractHorse> horses =
                    w.getEntitiesWithinAABB(net.minecraft.entity.passive.AbstractHorse.class, box);
            int n = 0;
            for (net.minecraft.entity.EntityLiving e : w.getEntitiesWithinAABB(net.minecraft.entity.EntityLiving.class, box)) {
                net.minecraft.util.ResourceLocation key = net.minecraft.entity.EntityList.getKey(e);
                if (key == null || !key.toString().equals("customnpcs:customnpc") || e.isRiding()) { continue; }
                net.minecraft.entity.passive.AbstractHorse best = null;
                for (net.minecraft.entity.passive.AbstractHorse h : horses) {
                    if (h.isBeingRidden()) { continue; }
                    if (best == null || h.getDistanceSq(e) < best.getDistanceSq(e)) { best = h; }
                }
                if (best == null) { break; }
                if (e.startRiding(best, true)) { n++; }
            }
            ArmyQa.log("OK mount " + n + " of " + horses.size() + " horses");
        });
        return "OK mount scheduled";
    }

    private static double ease(double t) { t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); }

    /** Every rendered frame, before the world is drawn. */
    static void frameStart() {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP p = mc.player;
        if (p == null || kind == Kind.NONE) { return; }
        double t = (now() - start) / length;
        double x = p.posX, y = p.posY, z = p.posZ, yaw = p.rotationYaw, pitch = p.rotationPitch;
        switch (kind) {
            case GLIDE: {
                double e = ease(t);
                x = from[0] + (to[0] - from[0]) * e; y = from[1] + (to[1] - from[1]) * e; z = from[2] + (to[2] - from[2]) * e;
                yaw = from[3] + (to[3] - from[3]) * e; pitch = from[4] + (to[4] - from[4]) * e;
                break;
            }
            case ORBIT: {
                double deg = orbit[5] + (orbit[6] - orbit[5]) * Math.max(0, Math.min(1, t));
                double r = Math.toRadians(deg);
                x = orbit[0] + Math.cos(r) * orbit[3]; z = orbit[2] + Math.sin(r) * orbit[3]; y = orbit[1] + orbit[4];
                double[] l = lookAngles(x, y + 1.62, z, orbit[0], orbit[1], orbit[2]);
                yaw = l[0]; pitch = l[1];
                break;
            }
            case TRACK: {
                double[] c = centre(trackArmy);
                if (c == null) { break; }
                double ax = c[0], az = c[2];
                double cy = c[1];
                if (Double.isNaN(trackX)) { trackX = ax; trackZ = az; trackDir = Math.toRadians(p.rotationYaw); }
                double mx = ax - trackX, mz = az - trackZ;
                if (Math.hypot(mx, mz) > 0.05) { trackDir = lerpAngle(trackDir, Math.atan2(-mx, mz), 0.02); }
                trackX += (ax - trackX) * 0.05; trackZ += (az - trackZ) * 0.05;
                double fx = -Math.sin(trackDir), fz = Math.cos(trackDir);
                x = trackX - fx * trackBack + fz * trackSide; z = trackZ - fz * trackBack - fx * trackSide;
                y = cy + trackHeight;
                double[] l = lookAngles(x, y + 1.62, z, trackX, cy + 1, trackZ);
                yaw = l[0]; pitch = l[1];
                break;
            }
            default: break;
        }
        if (kind == Kind.GLIDE && !Double.isNaN(lookX)) {
            double lx = lookX, lz = lookZ;
            double ly = lookY;
            if (lookArmy != null) {
                double[] c = centre(lookArmy);
                if (c != null) {
                    if (Double.isNaN(smoothX)) { smoothX = c[0]; smoothY = c[1]; smoothZ = c[2]; }
                    smoothX += (c[0] - smoothX) * 0.03; smoothY += (c[1] - smoothY) * 0.03; smoothZ += (c[2] - smoothZ) * 0.03;
                }
                lx = Double.isNaN(smoothX) ? x : smoothX; ly = Double.isNaN(smoothX) ? y : smoothY + 1; lz = Double.isNaN(smoothX) ? z : smoothZ;
            }
            double[] l = lookAngles(x, y + 1.62, z, lx, ly, lz);
            yaw = l[0]; pitch = l[1];
        }
        p.motionX = p.motionY = p.motionZ = 0;
        p.setPosition(x, y, z);
        p.prevPosX = p.lastTickPosX = x; p.prevPosY = p.lastTickPosY = y; p.prevPosZ = p.lastTickPosZ = z;
        p.rotationYaw = p.prevRotationYaw = (float) yaw;
        p.rotationPitch = p.prevRotationPitch = (float) pitch;
        p.rotationYawHead = p.prevRotationYawHead = (float) yaw;
    }

    private static double lerpAngle(double a, double b, double f) {
        double d = b - a;
        while (d > Math.PI) { d -= 2 * Math.PI; }
        while (d < -Math.PI) { d += 2 * Math.PI; }
        return a + d * f;
    }

    private static double[] lookAngles(double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - y, dz = tz - z;
        double yaw = Math.toDegrees(Math.atan2(dz, dx)) - 90;
        double pitch = -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        return new double[] {yaw, pitch};
    }

    private static ArmyMarker marker(String name) {
        for (ArmyMarker m : ArmyClient.markers()) { if (m.name.equals(name)) { return m; } }
        return null;
    }

    // ---- recorder ----
    private static Process ffmpeg;
    private static Thread writer;
    private static BlockingQueue<byte[]> frames;
    private static ByteBuffer pixels;
    private static int recW, recH, dropped, written;
    private static long nextFrame, frameNanos;
    private static File recFile;
    private static final byte[] END = new byte[0];

    private static String startRec(String name, int fps) {
        if (ffmpeg != null) { return "ERR already recording"; }
        Minecraft mc = Minecraft.getMinecraft();
        recW = mc.displayWidth; recH = mc.displayHeight;
        File dir = new File(new File(".").getAbsoluteFile(), "qa/video");
        dir.mkdirs();
        recFile = new File(dir, name + ".mp4");
        String exe = System.getenv("QA_FFMPEG") != null ? System.getenv("QA_FFMPEG") : "ffmpeg";
        try {
            ffmpeg = new ProcessBuilder(exe, "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgba",
                    "-s", recW + "x" + recH, "-use_wallclock_as_timestamps", "1", "-i", "-",
                    "-vf", "vflip,scale=1280:-2", "-r", String.valueOf(fps), "-c:v", "libx264", "-preset", "veryfast",
                    "-crf", "20", "-pix_fmt", "yuv420p", recFile.getAbsolutePath())
                    .redirectErrorStream(true).redirectOutput(new File(dir, name + ".log")).start();
        } catch (IOException ex) { ffmpeg = null; return "ERR ffmpeg " + ex; }
        frames = new ArrayBlockingQueue<byte[]>(6);
        pixels = BufferUtils.createByteBuffer(recW * recH * 4);
        dropped = 0; written = 0;
        frameNanos = 1_000_000_000L / fps; nextFrame = System.nanoTime();
        final OutputStream os = ffmpeg.getOutputStream();
        writer = new Thread(() -> {
            try {
                while (true) {
                    byte[] f = frames.take();
                    if (f == END) { break; }
                    os.write(f);
                }
            } catch (IOException | InterruptedException ignored) {
            } finally { try { os.close(); } catch (IOException ignored) { } }
        }, "qa-recorder");
        writer.setDaemon(true);
        writer.start();
        return "OK rec " + recFile.getName() + " " + recW + "x" + recH + " @" + fps;
    }

    private static String stopRec() {
        if (ffmpeg == null) { return "ERR not recording"; }
        try {
            frames.put(END);
            writer.join(30000);
            ffmpeg.waitFor();
        } catch (InterruptedException ignored) { }
        String r = "OK rec stop " + recFile.getName() + " frames=" + written + " dropped=" + dropped + " exit=" + ffmpeg.exitValue();
        ffmpeg = null; writer = null; frames = null; pixels = null;
        return r;
    }

    /** Every rendered frame, after the world and GUI were drawn, with the game framebuffer still bound. */
    static void frameEnd() {
        if (ffmpeg == null) { return; }
        long t = System.nanoTime();
        if (t < nextFrame) { return; }
        nextFrame = Math.max(nextFrame + frameNanos, t - frameNanos);
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.displayWidth != recW || mc.displayHeight != recH) { return; }
        pixels.clear();
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
        GL11.glReadPixels(0, 0, recW, recH, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
        byte[] f = new byte[recW * recH * 4];
        pixels.get(f);
        if (frames.offer(f)) { written++; } else { dropped++; }
    }

    /** !key sneak|attack|use|jump|sprint|forward|back|left|right down|up|tap: hold, release or press once. */
    private static String key(String name, String how) {
        net.minecraft.client.settings.GameSettings g = Minecraft.getMinecraft().gameSettings;
        net.minecraft.client.settings.KeyBinding k;
        switch (name) {
            case "sneak": k = g.keyBindSneak; break;
            case "attack": k = g.keyBindAttack; break;
            case "use": k = g.keyBindUseItem; break;
            case "jump": k = g.keyBindJump; break;
            case "sprint": k = g.keyBindSprint; break;
            case "forward": k = g.keyBindForward; break;
            case "back": k = g.keyBindBack; break;
            case "left": k = g.keyBindLeft; break;
            case "right": k = g.keyBindRight; break;
            default: return "ERR key " + name;
        }
        if (how.equals("down")) { held.add(k); net.minecraft.client.settings.KeyBinding.setKeyBindState(k.getKeyCode(), true); net.minecraft.client.settings.KeyBinding.onTick(k.getKeyCode()); }
        else if (how.equals("up")) { held.remove(k); net.minecraft.client.settings.KeyBinding.setKeyBindState(k.getKeyCode(), false); }
        else { net.minecraft.client.settings.KeyBinding.onTick(k.getKeyCode()); }
        return "OK key " + name + " " + how;
    }

    /** !click x y [button]: a click in the open screen at GUI coordinates (scaled, as !dump and screenshots/2). */
    private static String click(int x, int y, int button) {
        net.minecraft.client.gui.GuiScreen s = Minecraft.getMinecraft().currentScreen;
        if (s == null) { return "ERR click no screen"; }
        try {
            java.lang.reflect.Method down = net.minecraft.client.gui.GuiScreen.class.getDeclaredMethod("mouseClicked", int.class, int.class, int.class);
            java.lang.reflect.Method up = net.minecraft.client.gui.GuiScreen.class.getDeclaredMethod("mouseReleased", int.class, int.class, int.class);
            down.setAccessible(true); up.setAccessible(true);
            down.invoke(s, x, y, button);
            if (Minecraft.getMinecraft().currentScreen == s) { up.invoke(s, x, y, button); }
            return "OK click " + x + "," + y + " " + s.getClass().getSimpleName();
        } catch (ReflectiveOperationException e) { return "ERR click " + e; }
    }
}
