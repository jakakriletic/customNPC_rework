package noppes.npcs.rework.slave;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockOldLeaf;
import net.minecraft.block.BlockNewLeaf;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockSapling;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** The trees around a crew: found column by column, felled whole, planted again. */
final class Woods {
    static final class Tree {
        BlockPos base;
        final List<BlockPos> logs = new ArrayList<BlockPos>(), leaves = new ArrayList<BlockPos>();
        IBlockState sapling;
        Worker by;
        long until;
        int fails;
    }

    static final int RADIUS = 72;

    private final Crew crew;
    private final List<Tree> trees = new ArrayList<Tree>();
    private final Set<Long> known = new HashSet<Long>();
    private int x, z, ring;
    private BlockPos middle;
    private long sweptAt = -100000;
    /** The last sweep found nothing. */
    boolean none;
    private int found;
    /** Columns of this sweep that were not loaded; what nobody saw is not bare land. */
    private int dark;

    Woods(Crew crew) { this.crew = crew; }

    private static boolean leaf(World w, BlockPos p, IBlockState s) { return s.getBlock().isLeaves(s, w, p) || s.getMaterial() == Material.LEAVES; }
    private static boolean wild(IBlockState s) { return !(s.getBlock() instanceof BlockLeaves) || !s.getPropertyKeys().contains(BlockLeaves.DECAYABLE) || s.getValue(BlockLeaves.DECAYABLE); }

    /** The whole tree a log is part of, or null when it is no tree but somebody's wall. */
    static Tree tree(World w, BlockPos log) {
        Tree t = new Tree();
        Set<Long> seen = new HashSet<Long>();
        ArrayDeque<BlockPos> next = new ArrayDeque<BlockPos>();
        next.add(log);
        seen.add(log.toLong());
        int crown = 0;
        while (!next.isEmpty()) {
            BlockPos p = next.poll();
            t.logs.add(p);
            if (t.logs.size() > 260) { return null; }
            if (t.base == null || p.getY() < t.base.getY()) { t.base = p; }
            for (int a = -1; a <= 1; a++) { for (int b = -1; b <= 1; b++) { for (int c = -1; c <= 1; c++) {
                BlockPos q = p.add(a, b, c);
                if (!w.isBlockLoaded(q) || !seen.add(q.toLong())) { continue; }
                IBlockState s = w.getBlockState(q);
                if (s.getBlock().isWood(w, q)) { next.add(q); }
                else if (leaf(w, q, s)) { if (wild(s)) { crown++; t.leaves.add(q); } }
                else if (s.getMaterial() == Material.WOOD || s.getMaterial() == Material.GLASS || s.getMaterial() == Material.CLOTH) { return null; }
            } } }
        }
        if (crown < 4) { return null; }
        IBlockState soil = w.getBlockState(t.base.down());
        if (soil.getMaterial() != Material.GROUND && soil.getMaterial() != Material.GRASS && soil.getMaterial() != Material.CLAY && soil.getMaterial() != Material.WATER && soil.getMaterial() != Material.SAND) { return null; }
        // The rest of the crown, leaf by leaf, as long as no other tree is nearer.
        ArrayDeque<BlockPos> l = new ArrayDeque<BlockPos>(t.leaves);
        Set<Long> in = new HashSet<Long>();
        for (BlockPos p : t.leaves) { in.add(p.toLong()); }
        while (!l.isEmpty() && t.leaves.size() < 700) {
            BlockPos p = l.poll();
            for (net.minecraft.util.EnumFacing f : net.minecraft.util.EnumFacing.VALUES) {
                BlockPos q = p.offset(f);
                if (in.contains(q.toLong()) || !w.isBlockLoaded(q)) { continue; }
                IBlockState s = w.getBlockState(q);
                if (!leaf(w, q, s) || !wild(s) || away(t, q) > 4) { continue; }
                in.add(q.toLong());
                if (foreign(w, q, seen)) { continue; }
                t.leaves.add(q);
                l.add(q);
            }
        }
        for (BlockPos p : t.leaves) {
            IBlockState s = w.getBlockState(p);
            BlockPlanks.EnumType k = s.getBlock() instanceof BlockOldLeaf ? s.getValue(BlockOldLeaf.VARIANT) : s.getBlock() instanceof BlockNewLeaf ? s.getValue(BlockNewLeaf.VARIANT) : null;
            if (k != null && k != BlockPlanks.EnumType.DARK_OAK) { t.sapling = Blocks.SAPLING.getDefaultState().withProperty(BlockSapling.TYPE, k); }
            break;
        }
        return t;
    }
    private static int away(Tree t, BlockPos p) {
        int best = 99;
        for (BlockPos l : t.logs) { best = Math.min(best, Math.abs(l.getX() - p.getX()) + Math.abs(l.getY() - p.getY()) + Math.abs(l.getZ() - p.getZ())); if (best <= 4) { break; } }
        return best;
    }
    private static boolean foreign(World w, BlockPos p, Set<Long> own) {
        for (net.minecraft.util.EnumFacing f : net.minecraft.util.EnumFacing.VALUES) { BlockPos q = p.offset(f); if (!own.contains(q.toLong()) && w.isBlockLoaded(q) && w.getBlockState(q).getBlock().isWood(w, q)) { return true; } }
        return false;
    }

    /** Looks at some more columns, from the middle outwards, again and again. */
    void tick() {
        World w = crew.world();
        BlockPos home = crew.home() == null || crew.grove == null ? crew.home() : crew.grove;
        long t = crew.time();
        if (w == null || home == null) { return; }
        if (middle == null) {
            if (t - sweptAt < (trees.isEmpty() ? 600 : 2400) && t >= sweptAt) { return; }
            middle = home; ring = 0; x = z = 0; found = 0; dark = 0;
        }
        for (int i = 0; i < 160 && middle != null; i++) {
            look(w, middle.getX() + x, middle.getZ() + z);
            // Around the ring of this radius.
            if (x == ring && z == ring || ring == 0) { ring += 1; if (ring > RADIUS) { middle = null; sweptAt = t; none = trees.isEmpty() && dark < 9000; return; } x = -ring; z = -ring; }
            else if (z == -ring || z == ring) { if (x < ring) { x++; } else { x = -ring; z++; } }
            else if (x == -ring) { x = ring; } else { x = -ring; z++; }
        }
        if (!trees.isEmpty()) { none = false; }
    }

    private void look(World w, int cx, int cz) {
        // The trees between the houses of a village stay; its own wood is there to be cut.
        if (crew.estate != null && crew.estate.holds(new BlockPos(cx, 0, cz)) && !crew.estate.wood(cx, cz)) { return; }
        BlockPos p = new BlockPos(cx, 0, cz);
        if (!w.isBlockLoaded(p)) { dark++; return; }
        int top = w.getHeight(cx, cz);
        IBlockState s = Blocks.AIR.getDefaultState();
        for (int y = top; y > top - 26 && y > 2; y--) {
            BlockPos q = new BlockPos(cx, y, cz);
            s = w.getBlockState(q);
            if (s.getMaterial() == Material.AIR || leaf(w, q, s) || s.getMaterial() == Material.VINE || s.getMaterial() == Material.SNOW || s.getMaterial() == Material.PLANTS) { continue; }
            if (!s.getBlock().isWood(w, q)) { return; }
            if (known.contains(q.toLong())) { return; }
            Tree t = tree(w, q);
            if (t == null) { known.add(q.toLong()); return; }
            for (BlockPos l : t.logs) { known.add(l.toLong()); }
            trees.add(t);
            found++;
            return;
        }
    }

    /** Looks again from the start, somewhere else. */
    void afresh() { trees.clear(); known.clear(); middle = null; none = false; sweptAt = -100000; }
    boolean looking() { return middle != null || sweptAt < 0; }
    int count() { return trees.size(); }

    Tree take(Worker m) {
        long now = crew.time();
        BlockPos home = crew.grove == null ? crew.home() : crew.grove;
        Tree best = null;
        double low = Double.MAX_VALUE;
        for (Tree t : trees) {
            if (t.by != null && t.by != m && now < t.until && t.by.alive()) { continue; }
            double d = t.base.distanceSq(m.npc.posX, m.npc.posY, m.npc.posZ) + (home == null ? 0 : t.base.distanceSq(home) * 0.5) + t.fails * 900;
            // What stands in the way of a plan goes first.
            if (d < low) { low = d; best = t; }
        }
        if (best != null) { best.by = m; best.until = now + 1200; }
        return best;
    }

    void gone(Tree t) { trees.remove(t); for (BlockPos p : t.logs) { known.remove(p.toLong()); } if (trees.isEmpty()) { sweptAt = Math.min(sweptAt, crew.time() - 500); } }
    void failed(Tree t) { t.by = null; if (++t.fails > 3) { trees.remove(t); } }

    /** Whether it still stands. */
    static boolean stands(World w, Tree t) { return w.isBlockLoaded(t.base) && w.getBlockState(t.base).getBlock().isWood(w, t.base); }
}
