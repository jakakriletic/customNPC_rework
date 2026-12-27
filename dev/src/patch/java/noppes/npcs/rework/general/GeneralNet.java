package noppes.npcs.rework.general;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.PacketBuffer;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.FMLEventChannel;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.internal.FMLProxyPacket;

/**
 * M29: channel {@value #CHANNEL}, only with RwArmies>=1. The client asks for a picture (LOOK) while its screen is open, and sends orders; the server
 * answers and pushes nothing by itself but words about orders he gave.
 */
public final class GeneralNet {
    public static final String CHANNEL = "rwgeneral";
    public static final int LOOK = 1, ORDER = 2, CLOSE = 3, PICTURE = 4, WORDS = 5;
    private static final int EVERY = 8;
    private static FMLEventChannel channel;
    private final Map<EntityPlayerMP, int[]> last = new WeakHashMap<EntityPlayerMP, int[]>();

    private GeneralNet() { }

    public static synchronized void init() {
        if (channel != null) { return; }
        channel = NetworkRegistry.INSTANCE.newEventDrivenChannel(CHANNEL);
        channel.register(new GeneralNet());
        MinecraftForge.EVENT_BUS.register(new GeneralServer());
    }

    /** Null without the switch. */
    public static FMLEventChannel channel() { return channel; }

    public static FMLProxyPacket packet(int kind, byte[] data) {
        PacketBuffer b = new PacketBuffer(Unpooled.buffer(data.length + 1));
        b.writeByte(kind); b.writeBytes(data);
        return new FMLProxyPacket(b, CHANNEL);
    }

    static void words(EntityPlayerMP p, String text) {
        if (p != null && !p.hasDisconnected()) { channel.sendTo(packet(WORDS, text.getBytes(java.nio.charset.StandardCharsets.UTF_8)), p); }
    }

    @SubscribeEvent public void got(FMLNetworkEvent.ServerCustomPacketEvent e) {
        if (!(e.getHandler() instanceof NetHandlerPlayServer)) { return; }
        final EntityPlayerMP p = ((NetHandlerPlayServer) e.getHandler()).player;
        final MinecraftServer server = p.getServer();
        ByteBuf b = e.getPacket().payload();
        if (server == null || b.readableBytes() < 1 || b.readableBytes() > Order.MAX_BYTES + 1) { return; }
        final int kind = b.readByte();
        final byte[] data = new byte[b.readableBytes()];
        b.readBytes(data);
        server.addScheduledTask(() -> {
            if (p.hasDisconnected()) { return; }
            int now = server.getTickCounter();
            int[] l = last.computeIfAbsent(p, q -> new int[] {-999, -999, 0});
            if (kind == LOOK) {
                if (now - l[0] < EVERY || !GeneralStaff.carried(p)) { return; }
                l[0] = now;
                Picture v = GeneralServer.look(p);
                if (v != null) { channel.sendTo(packet(PICTURE, v.encode()), p); }
            } else if (kind == ORDER) {
                // A few orders in one moment are fine, a flood is not.
                if (now - l[1] >= 20) { l[1] = now; l[2] = 0; }
                if (++l[2] > 12 || !GeneralStaff.carried(p) || !p.isEntityAlive()) { return; }
                Order o = Order.decode(data);
                if (o != null) { words(p, GeneralServer.give(p, o)); }
            } else if (kind == CLOSE) { GeneralServer.gone(p); }
        });
    }
}
