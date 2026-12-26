package noppes.npcs.rework.diag;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.concurrent.Future;
import io.netty.util.concurrent.GenericFutureListener;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldServer;

/**
 * M23: players who only look, for measuring what a crowd of real ones costs the server thread. Their packets are written on another
 * thread, as Netty does, counted and thrown away. Exists only with {@code -Drework.diag.viewers=true}, never on a normal server.
 */
final class Viewers {
    static final boolean ALLOWED = Boolean.getBoolean("rework.diag.viewers");
    private static final List<EntityPlayerMP> ALL = new ArrayList<EntityPlayerMP>();
    private static final AtomicLong PACKETS = new AtomicLong(), BYTES = new AtomicLong();
    private static ExecutorService writer;
    private static long since;

    private Viewers() { }

    private static final class Sink extends NetworkManager {
        Sink() { super(EnumPacketDirection.SERVERBOUND); new EmbeddedChannel(this); }
        @Override public void sendPacket(final Packet<?> p) {
            writer.execute(() -> {
                PacketBuffer b = new PacketBuffer(Unpooled.buffer(64));
                try { p.writePacketData(b); BYTES.addAndGet(b.readableBytes() + 3); } catch (Exception | LinkageError e) { /* only a count */ } finally { b.release(); }
                PACKETS.incrementAndGet();
            });
        }
        @Override @SafeVarargs public final void sendPacket(Packet<?> p, GenericFutureListener<? extends Future<? super Void>> l, GenericFutureListener<? extends Future<? super Void>>... more) { sendPacket(p); }
        @Override public boolean isChannelOpen() { return true; }
    }

    static String set(MinecraftServer server, int n, int x, int z, int spread) {
        if (!ALLOWED) { return "RWDIAG viewers are off (-Drework.diag.viewers=true)"; }
        for (EntityPlayerMP p : ALL) { server.getPlayerList().playerLoggedOut(p); }
        ALL.clear();
        if (writer == null) { writer = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "RwDiag viewers"); t.setDaemon(true); return t; }); }
        WorldServer w = server.getWorld(0);
        for (int i = 0; i < n; i++) {
            double a = 2.399963 * i, r = spread * Math.sqrt((i + 0.5) / n);
            int px = x + (int) Math.round(Math.cos(a) * r), pz = z + (int) Math.round(Math.sin(a) * r);
            EntityPlayerMP p = new EntityPlayerMP(server, w, new GameProfile(UUID.nameUUIDFromBytes(("viewer" + i).getBytes()), "Gledalec" + i), new PlayerInteractionManager(w));
            BlockPos top = w.getTopSolidOrLiquidBlock(new BlockPos(px, 0, pz));
            p.setPosition(px + 0.5, top.getY() + 6, pz + 0.5);
            new NetHandlerPlayServer(server, new Sink(), p);
            server.getPlayerList().playerLoggedIn(p);
            p.setGameType(GameType.SPECTATOR);
            ALL.add(p);
        }
        PACKETS.set(0); BYTES.set(0); since = System.nanoTime();
        return "RWDIAG viewers " + n;
    }

    /** Another number of threads for the path searches of NPC Baritone, in the middle of a battle and without dropping a search. */
    static String threads(int n, int queue) {
        if (!ALLOWED) { return "RWDIAG search threads: only while measuring (-Drework.diag.viewers=true)"; }
        try {
            Class<?> c = Class.forName("si.ladja.npcbaritone.core.SearchExecutor");
            java.lang.reflect.Method m = c.getDeclaredMethod("pool");
            m.setAccessible(true);
            java.util.concurrent.ThreadPoolExecutor p = (java.util.concurrent.ThreadPoolExecutor) m.invoke(null);
            if (n > p.getMaximumPoolSize()) { p.setMaximumPoolSize(n); p.setCorePoolSize(n); } else { p.setCorePoolSize(n); p.setMaximumPoolSize(n); }
            java.lang.reflect.Field q = c.getDeclaredField("queueLimit");
            q.setAccessible(true);
            q.setInt(null, queue);
            return "RWDIAG search threads=" + p.getMaximumPoolSize() + " queue=" + queue;
        } catch (ReflectiveOperationException | LinkageError e) { return "RWDIAG search threads: " + e; }
    }

    /** Packets and bytes to all of them since the last question. */
    static String status() {
        double s = Math.max(0.001, (System.nanoTime() - since) / 1e9);
        String t = String.format(java.util.Locale.ROOT, "RWDIAG viewers=%d packets/s=%.0f KB/s each=%.1f", ALL.size(), PACKETS.get() / s, ALL.isEmpty() ? 0 : BYTES.get() / s / 1024 / ALL.size());
        PACKETS.set(0); BYTES.set(0); since = System.nanoTime();
        return t;
    }
}
