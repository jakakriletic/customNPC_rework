package noppes.npcs.rework.battle;

import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.common.network.FMLEventChannel;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.internal.FMLProxyPacket;

/**
 * Channel {@value #CHANNEL}, server to client: one packet per tick and player with everything his battle did in this tick.
 * NAMES: the moves in the order of their numbers. ACTS: pairs of entity id and code. HORN: kind and place.
 * ARROWS: where arrows stuck in the ground, place (3 floats) and direction of flight (3 bytes).
 */
public final class BattleNet {
    public static final String CHANNEL = "rwbattle";
    public static final int NAMES = 1, ACTS = 2, HORN = 3, ARROWS = 4;
    /** Codes: below 100 a stance (kind * 8 + arms), then what happened to him, from 128 on a move. */
    public static final int HIT = 100, HIT_HARD = 101, WARDED = 102, FELL = 103, MOVE = 128;
    /** Stance kinds. */
    public static final int NONE = 0, GUARD = 1, RUN = 2, RIDE = 3, FIRST_RANK = 4, REAR_RANK = 7;
    /** Kind of a stance code; the ranks of a block of pikes stand on guard. */
    public static int kind(int stance) { int k = stance >> 3; return k >= FIRST_RANK ? GUARD : k; }
    /** Horns. */
    public static final int CHARGE = 0, RETREAT = 1, VICTORY = 2;
    private static FMLEventChannel channel;

    private BattleNet() { }

    public static synchronized FMLEventChannel init() {
        if (channel == null) { channel = NetworkRegistry.INSTANCE.newEventDrivenChannel(CHANNEL); }
        return channel;
    }

    static PacketBuffer buffer(int kind) {
        PacketBuffer b = new PacketBuffer(Unpooled.buffer());
        b.writeByte(kind);
        return b;
    }

    static PacketBuffer names(Moves moves) {
        PacketBuffer b = buffer(NAMES);
        b.writeVarInt(moves.all.size());
        for (Move m : moves.all) { b.writeString(m.name); }
        return b;
    }

    static void send(PacketBuffer b, EntityPlayerMP player) {
        if (channel != null) { channel.sendTo(new FMLProxyPacket(b, CHANNEL), player); }
    }

    /** A horn that all who are near enough hear. */
    public static void sound(net.minecraft.world.World w, int kind, double x, double y, double z) {
        for (net.minecraft.entity.player.EntityPlayer p : w.playerEntities) { if (p instanceof EntityPlayerMP && p.getDistanceSq(x, y, z) < 220 * 220) { send(horn(kind, x, y, z), (EntityPlayerMP) p); } }
    }

    static PacketBuffer horn(int kind, double x, double y, double z) {
        PacketBuffer b = buffer(HORN);
        b.writeByte(kind); b.writeFloat((float) x); b.writeFloat((float) y); b.writeFloat((float) z);
        return b;
    }

    /** Decoded names or null. */
    public static String[] readNames(PacketBuffer b) {
        int n = b.readVarInt();
        if (n < 0 || n > 1000) { return null; }
        String[] out = new String[n];
        for (int i = 0; i < n; i++) { out[i] = b.readString(64); }
        return out;
    }
}
