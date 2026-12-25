package noppes.npcs.rework.smart;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.util.EnumHand;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * The player behind a smart NPC's hands: digging, placing and using items ask the game for a player. He is never in the world and
 * nothing is ever sent to him, but claim mods see who it is.
 */
final class Ghost extends FakePlayer {
    Ghost(WorldServer world, String name) {
        super(world, new GameProfile(UUID.nameUUIDFromBytes(("rwsmart:" + name).getBytes(StandardCharsets.UTF_8)), "[" + (name.length() > 14 ? name.substring(0, 14) : name) + "]"));
        connection = new NetHandlerPlayServer(world.getMinecraftServer(), new NetworkManager(EnumPacketDirection.SERVERBOUND), this) {
            @Override public void sendPacket(Packet<?> packet) { }
            @Override public void update() { }
        };
    }

    /** Stands where the NPC stands, looks where he looks and holds the stack. */
    Ghost as(EntityNPCInterface npc, ItemStack held) {
        setLocationAndAngles(npc.posX, npc.posY, npc.posZ, npc.rotationYawHead, npc.rotationPitch);
        onGround = true;
        isDead = false;
        setHealth(20);
        inventory.currentItem = 0;
        setHeldItem(EnumHand.MAIN_HAND, held);
        return this;
    }

    @Override public float getEyeHeight() { return 1.62F; }
    @Override public boolean isInvisibleToPlayer(net.minecraft.entity.player.EntityPlayer p) { return true; }
    @Override public boolean isOnSameTeam(Entity e) { return false; }
}
