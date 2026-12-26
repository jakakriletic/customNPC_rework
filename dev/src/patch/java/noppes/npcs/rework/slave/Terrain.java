package noppes.npcs.rework.slave;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.BlockLog;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Fits a plan that was drawn for another place to the ground it stands on now: room above its floors, a footing under them. */
final class Terrain {
    private Terrain() { }

    /** Ground that stays: a tree is felled before anything is built. */
    static boolean firm(World w, BlockPos p) {
        if (!w.isBlockLoaded(p)) { return true; }
        IBlockState b = w.getBlockState(p);
        return b.isFullCube() && b.getMaterial().blocksMovement() && !wood(b);
    }
    private static boolean wood(IBlockState b) { return b.getMaterial() == Material.LEAVES || b.getBlock() instanceof BlockLog || b.getMaterial() == Material.PLANTS; }
    private static boolean earthy(IBlockState s) { return s.getBlock() == Blocks.GRASS_PATH || s.getBlock() == Blocks.FARMLAND || s.isFullCube() && s.getMaterial().blocksMovement() && s.getMaterial() != Material.LEAVES; }

    /** What one lot has in a column: its lowest and highest cell, the lowest block, and the top of what stands on it without a gap. */
    private static final class Col { int low, high, top; IBlockState s; boolean stands; }

    /** The ground has to be known, also where nobody has been yet. */
    private static void open(World w, Plan p) {
        if (w.isRemote || p.x1 - p.x0 > 512 || p.z1 - p.z0 > 512) { return; }
        for (int x = p.x0 - 1 >> 4; x <= p.x1 + 1 >> 4; x++) { for (int z = p.z0 - 1 >> 4; z <= p.z1 + 1 >> 4; z++) { w.getChunkFromChunkCoords(x, z); } }
    }

    /**
     * Sets a town at the height that suits most of it. True if it fits there as it was drawn; elsewhere its streets would hang in the air
     * or run into a hill, so it has to be laid out anew.
     */
    static boolean fits(World w, Plan p) {
        open(w, p);
        List<Integer> off = new ArrayList<Integer>();
        for (Plan.Lot l : p.lots) {
            if (l.kind.equals("boat") || l.kind.equals("pier") || l.kind.equals("quay") || l.kind.equals("decor") || l.kind.equals("wall")) { continue; }
            for (Map.Entry<Long, Col> e : columns(p, l).entrySet()) {
                Col a = e.getValue();
                if (!a.stands) { continue; }
                off.add(Floor.ground(w, (int) (e.getKey() >> 32), (int) (long) e.getKey()) - (level(l) ? l.feet : a.top + 1));
            }
        }
        if (off.isEmpty()) { return true; }
        java.util.Collections.sort(off);
        int mid = off.get(off.size() / 2), bad = 0;
        for (int o : off) { if (Math.abs(o - mid) > 3) { bad++; } }
        if (mid != 0) { p.move(0, mid, 0, 0); }
        return bad * 10 <= off.size();
    }

    static void settle(World w, Plan p) {
        open(w, p);
        Canvas c = new Canvas();
        for (Plan.Lot l : p.lots) {
            c.lot(l.name, l.kind, l.feet);
            for (int i = l.from; i < l.to; i++) { IBlockState s = p.state(i); if (p.drawn || s.getBlock() != Blocks.AIR) { c.put(p.pos(i), s); } }
        }
        // All footings come before all digging, so that nobody digs away what a neighbour stands on.
        List<Map<Long, Col>> all = new ArrayList<Map<Long, Col>>();
        for (int n = 0; n < p.lots.size(); n++) {
            Plan.Lot l = p.lots.get(n);
            Map<Long, Col> cols = columns(p, l);
            all.add(cols);
            c.at(n);
            if (l.kind.equals("boat")) { continue; }
            for (Map.Entry<Long, Col> e : cols.entrySet()) {
                int x = (int) (e.getKey() >> 32), z = (int) (long) e.getKey();
                Col a = e.getValue();
                if (!a.stands || !earthy(a.s) || !w.isBlockLoaded(new BlockPos(x, 0, z)) || l.kind.equals("pier") && !(a.s.getBlock() instanceof BlockLog)) { continue; }
                int deep = 0;
                while (deep < 14 && !c.taken(new BlockPos(x, a.low - 1 - deep, z)) && !firm(w, new BlockPos(x, a.low - 1 - deep, z))) { deep++; }
                boolean rim = !cols.containsKey(Site.col(x + 1, z)) || !cols.containsKey(Site.col(x - 1, z)) || !cols.containsKey(Site.col(x, z + 1)) || !cols.containsKey(Site.col(x, z - 1));
                IBlockState under = under(a.s, l.kind, deep, rim);
                for (int k = 1; k <= deep; k++) { c.fill(new BlockPos(x, a.low - k, z), under); }
            }
        }
        for (int n = 0; n < p.lots.size(); n++) {
            Plan.Lot l = p.lots.get(n);
            c.at(n);
            for (Map.Entry<Long, Col> e : all.get(n).entrySet()) {
                int x = (int) (e.getKey() >> 32), z = (int) (long) e.getKey();
                Col a = e.getValue();
                if (!a.stands || !w.isBlockLoaded(new BlockPos(x, 0, z))) { continue; }
                int from = !p.drawn && level(l) ? Math.min(l.feet, a.top + 1) : a.top + 1;
                int to = Math.max(Math.max(a.high, from + 3), Math.min(Floor.ground(w, x, z), from + 8));
                for (int y = from; y <= to; y++) { BlockPos q = new BlockPos(x, y, z); if (!w.isAirBlock(q)) { c.fill(q, Blocks.AIR.getDefaultState()); } }
            }
        }
        Plan n = c.plan(p.name, w);
        p.lots.clear(); p.lots.addAll(n.lots);
        p.palette.clear(); p.palette.addAll(n.palette);
        p.at = n.at; p.what = n.what;
        p.bounds();
        p.recount();
        p.version++;
        p.dirty = true;
    }

    /** Whether a lot has one floor; streets, walls and what stands along them follow the ground. */
    private static boolean level(Plan.Lot l) { return !l.kind.equals("street") && !l.kind.equals("wall") && !l.kind.equals("decor"); }

    private static Map<Long, Col> columns(Plan p, Plan.Lot l) {
        Map<Long, Col> cols = new LinkedHashMap<Long, Col>();
        Set<Long> own = new HashSet<Long>();
        for (int i = l.from; i < l.to; i++) {
            IBlockState s = p.state(i);
            if (s.getBlock() == Blocks.AIR) { continue; }
            BlockPos q = p.pos(i);
            own.add(q.toLong());
            Col a = cols.get(Site.col(q.getX(), q.getZ()));
            if (a == null) { cols.put(Site.col(q.getX(), q.getZ()), a = new Col()); a.low = a.high = q.getY(); a.s = s; }
            if (q.getY() < a.low) { a.low = q.getY(); a.s = s; }
            a.high = Math.max(a.high, q.getY());
        }
        for (Map.Entry<Long, Col> e : cols.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = (int) (long) e.getKey();
            Col a = e.getValue();
            a.top = a.low;
            while (own.contains(new BlockPos(x, a.top + 1, z).toLong())) { a.top++; }
            if (!p.drawn && level(l)) { a.stands = a.low <= l.feet; continue; }
            // Whatever hangs high over its neighbours is a crown, a lamp or a walk on a wall.
            int low = a.low;
            for (int i = -2; i <= 2; i++) { for (int k = -2; k <= 2; k++) { Col b = cols.get(Site.col(x + i, z + k)); if (b != null) { low = Math.min(low, b.low); } } }
            a.stands = a.low <= low + 2 && a.s.getMaterial() != Material.LEAVES;
        }
        return cols;
    }

    private static IBlockState under(IBlockState s, String kind, int deep, boolean rim) {
        Block b = s.getBlock();
        IBlockState dirt = Blocks.DIRT.getDefaultState(), stone = Blocks.COBBLESTONE.getDefaultState();
        if (b == Blocks.GRASS || b == Blocks.DIRT || b == Blocks.FARMLAND || b instanceof BlockLog && kind.equals("decor")) { return dirt; }
        if (b == Blocks.SAND) { return Blocks.SANDSTONE.getDefaultState(); }
        if (b instanceof BlockFalling || b == Blocks.GRASS_PATH) { return deep > 2 ? stone : dirt; }
        return s.getMaterial() == Material.WOOD && !(b instanceof BlockLog) ? rim ? stone : dirt : s;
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
