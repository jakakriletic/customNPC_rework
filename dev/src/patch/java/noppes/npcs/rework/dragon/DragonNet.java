package noppes.npcs.rework.dragon;

import io.netty.buffer.Unpooled;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.PacketBuffer;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.FMLEventChannel;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.internal.FMLProxyPacket;

/** Channel {@value #CHANNEL}, server to client: what the cold leaves behind and whom he carries. Everything else is in the data of the entity. */
public final class DragonNet {
    public static final String CHANNEL = "rwdragon";
    public static final int FROZEN = 1, SPIKES = 2, BURST = 3, HELD = 4;
    private static FMLEventChannel channel;
    public interface Ear { void hear(PacketBuffer b); }
    /** Set by the client; called on its network thread with a copy of its own. */
    public static Ear client;
    /** Client: who is in the claws of which dragon. */
    public static final java.util.Map<Integer, Integer> HOLDS = new java.util.concurrent.ConcurrentHashMap<Integer, Integer>();

    private DragonNet() { }

    static void install() { if (channel == null) { channel = NetworkRegistry.INSTANCE.newEventDrivenChannel(CHANNEL); channel.register(new DragonNet()); } }

    @SubscribeEvent public void got(FMLNetworkEvent.ClientCustomPacketEvent e) {
        if (client != null && e.getPacket().payload().readableBytes() <= 64) { client.hear(new PacketBuffer(e.getPacket().payload().copy())); }
    }

    private static PacketBuffer b(int kind) { PacketBuffer b = new PacketBuffer(Unpooled.buffer()); b.writeByte(kind); return b; }
    private static void near(World w, double x, double z, PacketBuffer b) {
        if (channel == null) { return; }
        for (EntityPlayer p : w.playerEntities) {
            if (p instanceof EntityPlayerMP && p.getDistanceSq(x, p.posY, z) < 200 * 200) { channel.sendTo(new FMLProxyPacket(new PacketBuffer(b.copy()), CHANNEL), (EntityPlayerMP) p); }
        }
    }
    /** ticks 0: thawed, -1: the ice is broken. */
    static void frozen(Entity e, int ticks) { PacketBuffer b = b(FROZEN); b.writeVarInt(e.getEntityId()); b.writeShort(ticks); near(e.world, e.posX, e.posZ, b); }
    static void spikes(World w, double x, double y, double z, float r, int n) { PacketBuffer b = b(SPIKES); at(b, x, y, z); b.writeFloat(r); b.writeByte(n); near(w, x, z, b); }
    static void burst(World w, double x, double y, double z, float r) { PacketBuffer b = b(BURST); at(b, x, y, z); b.writeFloat(r); near(w, x, z, b); }
    static void held(EntityIceDragon d, Entity e) { PacketBuffer b = b(HELD); b.writeVarInt(d.getEntityId()); b.writeVarInt(e == null ? 0 : e.getEntityId() + 1); near(d.world, d.posX, d.posZ, b); }
    static boolean holds(EntityIceDragon d, Entity e) { Integer i = HOLDS.get(d.getEntityId()); return i != null && i == e.getEntityId(); }
    private static void at(PacketBuffer b, double x, double y, double z) { b.writeFloat((float) x); b.writeFloat((float) y); b.writeFloat((float) z); }
}
