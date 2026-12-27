package noppes.npcs.rework.mount;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import noppes.npcs.entity.EntityNPCInterface;

/** M28: counts riders who want to go on and do not. Costs nothing until {@code /rwmount watch} switches it on. */
public final class RideWatch {
    private static final class Seen { double x, z; int still, wants; String how = "", kept = ""; }
    private static RideWatch on;
    private final Map<EntityNPCInterface, Seen> riders = new IdentityHashMap<EntityNPCInterface, Seen>();
    private final List<String> worst = new ArrayList<String>();
    private long wants, still, stops;
    private int longest;

    public static void start() { stop(); on = new RideWatch(); MinecraftForge.EVENT_BUS.register(on); }
    public static void stop() { if (on != null) { MinecraftForge.EVENT_BUS.unregister(on); on = null; } }

    @SubscribeEvent public void tick(TickEvent.WorldTickEvent e) {
        if (e.world.isRemote || e.phase != TickEvent.Phase.END) { return; }
        for (Entity x : e.world.loadedEntityList) {
            if (!(x instanceof EntityNPCInterface) || !(x.getRidingEntity() instanceof AbstractHorse) || !x.isEntityAlive()) { continue; }
            EntityNPCInterface npc = (EntityNPCInterface) x;
            Seen s = riders.get(npc);
            if (s == null) { riders.put(npc, s = new Seen()); s.x = npc.posX; s.z = npc.posZ; }
            boolean near = npc.getAttackTarget() != null && npc.getDistance(npc.getAttackTarget()) < 3.6, go = !near && (npc.rwFighter != null || npc.rwMarching || !npc.getNavigator().noPath() || npc.getAttackTarget() != null && npc.getDistance(npc.getAttackTarget()) > 4);
            double v = Math.hypot(npc.posX - s.x, npc.posZ - s.z);
            s.x = npc.posX; s.z = npc.posZ;
            if (!go) { close(npc, s); continue; }
            wants++; s.wants++;
            if (v < 0.03) { still++; s.still++; s.how = npc.rwFighter != null ? "battle " + noppes.npcs.rework.battle.Battles.describe(npc) : npc.rwMarching ? "march" : npc.getNavigator().noPath() ? "no path" : "path"; if (s.still == 25) { s.how += look(npc); } else if (s.still > 25) { s.how = s.kept; } s.kept = s.how; } else { close(npc, s); }
        }
    }

    private void close(EntityNPCInterface npc, Seen s) {
        if (s.still >= 30) {
            stops++; longest = Math.max(longest, s.still);
            if (worst.size() < 400) { worst.add(String.format(Locale.ROOT, "%5d ticks at %.1f %.1f %.1f %s", s.still, npc.posX, npc.posY, npc.posZ, s.how)); }
        }
        s.still = 0;
    }

    /** For tests: n of a clone in a square of rows on the ground around a place, whose land is loaded for good. */
    public static String put(World w, String clone, int tab, int n, int x, int z) {
        net.minecraft.nbt.NBTTagCompound c = noppes.npcs.controllers.ServerCloneController.Instance.getCloneData(null, clone, tab);
        if (c == null) { return "RWRIDE no clone " + clone + " in " + tab; }
        int side = (int) Math.ceil(Math.sqrt(n)), made = 0;
        for (int a = (x >> 4) - 4; a <= (x >> 4) + 4; a++) { for (int b = (z >> 4) - 4; b <= (z >> 4) + 4; b++) { w.getChunkFromChunkCoords(a, b); } }
        for (int i = 0; i < n; i++) {
            Entity e = net.minecraft.entity.EntityList.createEntityFromNBT(c.copy(), w);
            int px = x + (i % side - side / 2) * 3, pz = z + (i / side - side / 2) * 3, y = w.getHeight(px, pz);
            // Not on a tree.
            while (y > 5) { net.minecraft.block.state.IBlockState s = w.getBlockState(new net.minecraft.util.math.BlockPos(px, y - 1, pz)); if (s.getMaterial() != net.minecraft.block.material.Material.LEAVES && s.getMaterial() != net.minecraft.block.material.Material.WOOD && s.getMaterial().blocksMovement()) { break; } y--; }
            if (e instanceof EntityNPCInterface) { ((EntityNPCInterface) e).ais.setStartPos(new net.minecraft.util.math.BlockPos(px, y, pz)); }
            e.setPosition(px + 0.5, y, pz + 0.5);
            if (w.spawnEntity(e)) { made++; }
        }
        return "RWRIDE put " + made + " " + clone;
    }

    /** How the horse stands: height of the ground around it, 7 by 7, relative to its feet (# = more than 4 up). */
    private static String look(EntityNPCInterface npc) {
        AbstractHorse h = (AbstractHorse) npc.getRidingEntity();
        StringBuilder b = new StringBuilder(String.format(Locale.ROOT, " yaw %.0f/%.0f fwd %.2f ai %.2f col %s ground %s at %.2f %.2f", npc.rotationYaw, h.rotationYaw, npc.moveForward, h.getAIMoveSpeed(), h.collidedHorizontally, h.onGround, h.posX, h.posZ));
        net.minecraft.util.math.AxisAlignedBB own = h.getEntityBoundingBox();
        for (net.minecraft.util.math.AxisAlignedBB q : h.world.getCollisionBoxes(h, own.grow(0.06, 0, 0.06))) { if (q.maxY > own.minY + 0.01) { b.append(String.format(Locale.ROOT, " [%.1f %.1f %.1f..%.1f %.1f %.1f]", q.minX, q.minY, q.minZ, q.maxX, q.maxY, q.maxZ)); } }
        int x = (int) Math.floor(h.posX), y = (int) Math.floor(h.posY + 0.05), z = (int) Math.floor(h.posZ);
        for (int dz = -3; dz <= 3; dz++) {
            b.append(dz == -3 ? " |" : "|");
            for (int dx = -3; dx <= 3; dx++) {
                int k = 0;
                net.minecraft.util.math.BlockPos.MutableBlockPos p = new net.minecraft.util.math.BlockPos.MutableBlockPos();
                int top = -9;
                for (int d = -4; d <= 4; d++) { p.setPos(x + dx, y + d, z + dz); if (h.world.getBlockState(p).getCollisionBoundingBox(h.world, p) != null) { if (d > top) { if (top > -9 && d > top + 3) { break; } top = d; } } }
                b.append(top == -9 ? "  v" : String.format(" %2d", top + 1));
            }
        }
        return b.toString();
    }

    public static String report() {
        if (on == null) { return "RWRIDE off"; }
        for (Map.Entry<EntityNPCInterface, Seen> e : on.riders.entrySet()) { on.close(e.getKey(), e.getValue()); }
        java.util.Collections.sort(on.worst, java.util.Collections.reverseOrder());
        StringBuilder b = new StringBuilder(String.format(Locale.ROOT, "RWRIDE riders=%d wants=%d still=%.1f%% stops=%d longest=%d", on.riders.size(), on.wants, on.wants == 0 ? 0 : 100.0 * on.still / on.wants, on.stops, on.longest));
        int off = 0; for (EntityNPCInterface n : on.riders.keySet()) { if (n.isEntityAlive() && !n.isRiding()) { off++; } }
        b.append(" onfoot=").append(off);
        for (int i = 0; i < Math.min(8, on.worst.size()); i++) { b.append("\nRWRIDE ").append(on.worst.get(i)); }
        return b.toString();
    }
}
