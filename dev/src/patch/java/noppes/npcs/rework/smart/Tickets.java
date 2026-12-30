package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.ForgeChunkManager;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;

/** The world goes on around a smart NPC as around a player: his chunks stay loaded while his team has a task. */
public final class Tickets {
    private Tickets() { }

    private static final String TAG = "RwSmartTicket";
    private static final int RADIUS = 3;

    private static final class Hold {
        final WorldServer world;
        Hold(WorldServer w) { world = w; }
        final List<ForgeChunkManager.Ticket> tickets = new ArrayList<ForgeChunkManager.Ticket>();
        final Map<Long, ForgeChunkManager.Ticket> by = new HashMap<Long, ForgeChunkManager.Ticket>();
        final Set<Long> blank = new LinkedHashSet<Long>();
    }

    private static final Map<Integer, Hold> HOLDS = new HashMap<Integer, Hold>();
    private static boolean warned;

    /** Tickets of the last run say nothing about today; everything else goes on to the callback that was there. */
    public static ForgeChunkManager.LoadingCallback callback(final ForgeChunkManager.LoadingCallback next) {
        return new ForgeChunkManager.LoadingCallback() {
            @Override public void ticketsLoaded(List<ForgeChunkManager.Ticket> tickets, World world) {
                List<ForgeChunkManager.Ticket> rest = new ArrayList<ForgeChunkManager.Ticket>();
                for (ForgeChunkManager.Ticket t : tickets) { if (t.getModData().getBoolean(TAG)) { ForgeChunkManager.releaseTicket(t); } else { rest.add(t); } }
                next.ticketsLoaded(rest, world);
            }
        };
    }

    /** M26: slaves at work keep their chunks too, also when there are no smart NPCs to do it for them. */
    public static void forSlaves(MinecraftServer server) { if (CustomNpcs.RwSmart < 1) { tick(server); } }

    static void tick(MinecraftServer server) {
        if (server.getTickCounter() % 20 == 0) { plan(); }
        // New land is made a few chunks a tick, the nearest first, so that a walk into the unknown is no hitch.
        for (Map.Entry<Integer, Hold> e : HOLDS.entrySet()) {
            WorldServer w = DimensionManager.getWorld(e.getKey());
            if (w == null) { continue; }
            int n = 0;
            for (Iterator<Long> it = e.getValue().blank.iterator(); it.hasNext() && n < 2; ) {
                long k = it.next();
                it.remove();
                int x = (int) k, z = (int) (k >> 32);
                if (w.getChunkProvider().getLoadedChunk(x, z) != null) { continue; }
                w.getChunkProvider().provideChunk(x, z);
                n++;
            }
        }
    }

    private static void plan() {
        Map<Integer, LinkedHashSet<Long>> want = new HashMap<Integer, LinkedHashSet<Long>>();
        int minds = 0;
        for (Team t : Teams.all()) {
            if (t.task.kind == Task.Kind.FREE || t.task.kind == Task.Kind.STOP) { continue; }
            for (Map.Entry<java.util.UUID, Team.Member> e : t.members.entrySet()) {
                Team.Member v = e.getValue();
                if (v.gone || ++minds > Teams.max()) { continue; }
                                for (Mind m : t.live) { if (m.npc.getUniqueID().equals(e.getKey())) { v.dim = m.npc.dimension; v.x = m.npc.posX; v.z = m.npc.posZ; } }
                if (!DimensionManager.isDimensionRegistered(v.dim)) { continue; }
                LinkedHashSet<Long> s = want.get(v.dim);
                if (s == null) { want.put(v.dim, s = new LinkedHashSet<Long>()); }
                int cx = net.minecraft.util.math.MathHelper.floor(v.x) >> 4, cz = net.minecraft.util.math.MathHelper.floor(v.z) >> 4, r = RADIUS;
                for (int k = 0; k <= r; k++) { for (int x = -k; x <= k; x++) { for (int z = -k; z <= k; z++) { if (Math.max(Math.abs(x), Math.abs(z)) == k) { s.add(ChunkPos.asLong(cx + x, cz + z)); } } } }
            }
        }
        // The battlefield of a war: the general looks at all of it before he sends anybody in.
        for (Team t : Teams.all()) {
            net.minecraft.util.math.BlockPos g = t.war.field();
            LinkedHashSet<Long> s = g == null ? null : want.get(t.general().npc.dimension);
            if (t.general() != null && want.containsKey(t.general().npc.dimension)) {
                // A ship needs the sea under her, and the helmsman wants to see the beach he makes for.
                Map<net.minecraft.util.math.BlockPos, Integer> sea = t.war.fleet.awake();
                if (t.ferry.sailing != null) { sea.putAll(t.ferry.awake()); }
                for (Map.Entry<net.minecraft.util.math.BlockPos, Integer> f : sea.entrySet()) { for (int x = -f.getValue(); x <= f.getValue(); x++) { for (int z = -f.getValue(); z <= f.getValue(); z++) { want.get(t.general().npc.dimension).add(ChunkPos.asLong((f.getKey().getX() >> 4) + x, (f.getKey().getZ() >> 4) + z)); } } }
            }
            if (s == null) { continue; }
            for (int k = 0; k <= 6; k++) { for (int x = -k; x <= k; x++) { for (int z = -k; z <= k; z++) { if (Math.max(Math.abs(x), Math.abs(z)) == k) { s.add(ChunkPos.asLong((g.getX() >> 4) + x, (g.getZ() >> 4) + z)); } } } }
        }
        noppes.npcs.rework.slave.Crews.chunks(want);
        noppes.npcs.rework.village.Villages.chunks(want);
        for (int dim : want.keySet()) { if (DimensionManager.getWorld(dim) == null) { DimensionManager.initDimension(dim); } }
        for (Iterator<Map.Entry<Integer, Hold>> it = HOLDS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Hold> e = it.next();
            if (!want.containsKey(e.getKey())) { for (ForgeChunkManager.Ticket t : e.getValue().tickets) { ForgeChunkManager.releaseTicket(t); } it.remove(); }
        }
        for (Map.Entry<Integer, LinkedHashSet<Long>> e : want.entrySet()) {
            WorldServer w = DimensionManager.getWorld(e.getKey());
            if (w == null) { continue; }
            Hold h = HOLDS.get(e.getKey());
            // The dimension went to sleep and woke up as another object: the old tickets hold nothing any more.
            if (h == null || h.world != w) { HOLDS.put(e.getKey(), h = new Hold(w)); }
            for (Iterator<Map.Entry<Long, ForgeChunkManager.Ticket>> it = h.by.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<Long, ForgeChunkManager.Ticket> f = it.next();
                if (!e.getValue().contains(f.getKey())) { ForgeChunkManager.unforceChunk(f.getValue(), pos(f.getKey())); h.blank.remove(f.getKey()); it.remove(); }
            }
            for (long k : e.getValue()) {
                if (h.by.containsKey(k)) { continue; }
                ForgeChunkManager.Ticket t = room(h, w);
                if (t == null) { break; }
                ForgeChunkManager.forceChunk(t, pos(k));
                h.by.put(k, t);
                h.blank.add(k);
            }
        }
    }

    private static ForgeChunkManager.Ticket room(Hold h, WorldServer w) {
        for (ForgeChunkManager.Ticket t : h.tickets) { if (t.getChunkList().size() < t.getMaxChunkListDepth()) { return t; } }
        ForgeChunkManager.Ticket t = ForgeChunkManager.requestTicket(CustomNpcs.instance, w, ForgeChunkManager.Type.NORMAL);
        if (t == null) { if (!warned) { warned = true; LogWriter.info("RWSMART no more chunk tickets for this mod (forgeChunkLoading.cfg)"); } return null; }
        t.getModData().setBoolean(TAG, true);
        h.tickets.add(t);
        return t;
    }

    private static ChunkPos pos(long k) { return new ChunkPos((int) k, (int) (k >> 32)); }

    static void release() {
        for (Hold h : HOLDS.values()) { for (ForgeChunkManager.Ticket t : h.tickets) { if (DimensionManager.getWorld(t.world.provider.getDimension()) == t.world) { ForgeChunkManager.releaseTicket(t); } } }
        HOLDS.clear();
    }
}
