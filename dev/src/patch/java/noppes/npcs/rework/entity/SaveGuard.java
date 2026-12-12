package noppes.npcs.rework.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Entity duplication guard (RwSaveGuard, default 1).
 *
 * Two bugs made worlds pile up thousands of copies of the same entity (same UUID):
 *
 * 1. The original EntityCustomNpc.writeToNBTOptional called writeToNBTAtomically, which skips the
 *    vanilla "not riding" check. An NPC in a boat (or on a horse) was saved twice: by its vehicle
 *    as a passenger and by its chunk as a free entity. Every reload added one more copy.
 *    {@link #skipChunkSave} restores the vanilla rule for NPCs.
 *
 * 2. Vanilla 1.12 WorldServer.loadEntities refuses an entity whose UUID is already loaded
 *    ("Keeping entity ... that already exists"), but leaves the refused copy in the chunk's entity
 *    lists. It never ticks, yet the chunk writes it again on every save, so a duplicate can never
 *    go away. {@link #onChunkLoad} drops those refused copies from the chunk right after load,
 *    for every entity type, so existing worlds heal themselves on their next save.
 *
 * 0 = original behaviour, 1 = guard on.
 */
public final class SaveGuard {
    private static final Logger LOG = LogManager.getLogger("customnpcs/SaveGuard");
    private static int mode = 1;
    private static long purged;

    private SaveGuard() {}

    public static void setMode(int m) { mode = m; }
    public static int mode() { return mode; }
    public static long purged() { return purged; }

    /** True when a chunk must not write this NPC as a free entity. */
    public static boolean skipChunkSave(Entity self) {
        if (mode < 1) return false;
        Entity vehicle = self.getRidingEntity();
        // Vanilla contract: a passenger is written by its vehicle (Entity#writeToNBT "Passengers").
        if (vehicle != null && !vehicle.isDead && vehicle.isPassenger(self)) return true;
        return isRefusedCopy(self.world, self);
    }

    /** A copy the world refused because another entity with its UUID is the live one. */
    public static boolean isRefusedCopy(World world, Entity e) {
        if (!(world instanceof WorldServer) || e instanceof EntityPlayer) return false;
        Entity live = ((WorldServer) world).getEntityFromUuid(e.getUniqueID());
        return live != null && live != e;
    }

    public static Object createEventHandler() { return new Handler(); }

    public static final class Handler {
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public void onChunkLoad(ChunkEvent.Load event) {
            if (mode < 1) return;
            World world = event.getWorld();
            if (world == null || world.isRemote) return;
            Chunk chunk = event.getChunk();
            List<Entity> refused = null;
            for (net.minecraft.util.ClassInheritanceMultiMap<Entity> section : chunk.getEntityLists()) {
                for (Entity e : section) {
                    if (e.isDead || isRefusedCopy(world, e)) {
                        if (refused == null) refused = new ArrayList<>();
                        refused.add(e);
                    }
                }
            }
            if (refused == null) return;
            for (Entity e : refused) chunk.removeEntity(e);
            purged += refused.size();
            Entity first = refused.get(0);
            UUID id = first.getUniqueID();
            LOG.info("Removed {} refused duplicate entities from chunk {},{} in dim {} (e.g. {} {})",
                    refused.size(), chunk.x, chunk.z, world.provider.getDimension(),
                    net.minecraft.entity.EntityList.getKey(first), id);
        }
    }
}
