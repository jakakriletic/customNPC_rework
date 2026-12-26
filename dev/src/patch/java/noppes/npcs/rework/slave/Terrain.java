package noppes.npcs.rework.slave;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Fits a plan that was drawn for another place to the ground it stands on now: room above its floors, a footing under them. */
final class Terrain {
    private Terrain() { }

    static void settle(World w, Plan p) {
        Canvas c = new Canvas();
        for (Plan.Lot l : p.lots) {
            c.lot(l.name, l.kind, l.feet);
            Map<Long, int[]> cols = new HashMap<Long, int[]>();
            Map<Long, IBlockState> low = new LinkedHashMap<Long, IBlockState>();
            Set<Long> own = new HashSet<Long>();
            for (int i = l.from; i < l.to; i++) {
                IBlockState s = p.state(i);
                if (s.getBlock() == Blocks.AIR) { continue; }
                BlockPos q = p.pos(i);
                c.put(q, s);
                own.add(q.toLong());
                long k = Site.col(q.getX(), q.getZ());
                int[] a = cols.get(k);
                if (a == null) { cols.put(k, a = new int[] {q.getY(), q.getY()}); low.put(k, s); }
                if (q.getY() < a[0]) { a[0] = q.getY(); low.put(k, s); }
                a[1] = Math.max(a[1], q.getY());
            }
            for (Map.Entry<Long, int[]> e : cols.entrySet()) {
                int x = (int) (e.getKey() >> 32), z = (int) (long) e.getKey();
                if (!w.isBlockLoaded(new BlockPos(x, 0, z))) { continue; }
                int[] a = e.getValue();
                boolean floor = a[0] <= l.feet;
                if (floor) { for (int y = l.feet; y <= Math.max(a[1], l.feet + 3); y++) { BlockPos q = new BlockPos(x, y, z); if (!own.contains(q.toLong()) && !w.isAirBlock(q)) { c.fill(q, Blocks.AIR.getDefaultState()); } } }
                IBlockState s = low.get(e.getKey());
                if (floor && s.isFullCube() && s.getMaterial().blocksMovement()) {
                    for (int y = a[0] - 1, n = 0; n < 12; y--, n++) { BlockPos q = new BlockPos(x, y, z); IBlockState b = w.getBlockState(q); if (b.isFullCube() && b.getMaterial().blocksMovement()) { break; } c.fill(q, s.getBlock() == Blocks.GRASS ? Blocks.DIRT.getDefaultState() : s); }
                }
            }
        }
        Plan n = c.plan(p.name);
        p.lots.clear(); p.lots.addAll(n.lots);
        p.palette.clear(); p.palette.addAll(n.palette);
        p.at = n.at; p.what = n.what;
        p.bounds();
        p.recount();
        p.version++;
        p.dirty = true;
    }

    /** A drawing board of a finished thing: blocks at local places, set down at a corner. */
    static Plan of(World w, String name, List<Map.Entry<BlockPos, IBlockState>> cells, int feet) {
        Canvas c = new Canvas();
        c.lot(name, "structure", feet);
        for (Map.Entry<BlockPos, IBlockState> e : new ArrayList<Map.Entry<BlockPos, IBlockState>>(cells)) { c.put(e.getKey(), e.getValue()); }
        Plan p = c.plan(name);
        settle(w, p);
        return p;
    }
}
