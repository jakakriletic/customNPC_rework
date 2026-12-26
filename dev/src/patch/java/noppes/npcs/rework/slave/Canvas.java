package noppes.npcs.rework.slave;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;

/** Where an architect draws. A cell belongs to the lot that drew it first. */
final class Canvas {
    private static final class Draft { final Plan.Lot lot = new Plan.Lot(); final Map<Long, IBlockState> cells = new LinkedHashMap<Long, IBlockState>(); }

    private final List<Draft> drafts = new ArrayList<Draft>();
    private final Map<Long, Draft> owner = new HashMap<Long, Draft>();
    private Draft now;

    Canvas lot(String name, String kind, int feet) {
        now = new Draft();
        now.lot.name = name; now.lot.kind = kind; now.lot.feet = feet;
        drafts.add(now);
        return this;
    }

    void put(int x, int y, int z, IBlockState s) {
        if (y < 1 || y > 254) { return; }
        long k = new BlockPos(x, y, z).toLong();
        Draft d = owner.get(k);
        if (d != null && d != now) {
            // Room that a street has asked for gives way to a wall, or a fountain at its side would have a gap in its rim.
            if (!d.lot.kind.equals("street") || s.getBlock() == Blocks.AIR || d.cells.get(k).getBlock() != Blocks.AIR || now.lot.kind.equals("street") || now.lot.kind.equals("decor")) { return; }
            d.cells.remove(k);
        }
        owner.put(k, now);
        now.cells.put(k, s);
    }
    void put(BlockPos p, IBlockState s) { put(p.getX(), p.getY(), p.getZ(), s); }
    /** Only where nothing of this lot is yet. */
    void fill(BlockPos p, IBlockState s) { if (!owner.containsKey(p.toLong())) { put(p, s); } }
    void drop(BlockPos p) { long k = p.toLong(); if (owner.get(k) == now) { owner.remove(k); now.cells.remove(k); } }
    void level(int feet) { if (now.lot.feet == 0) { now.lot.feet = feet; } }
    /** Goes on with a lot drawn before. */
    void at(int i) { now = drafts.get(Math.min(i, drafts.size() - 1)); }
    /** Whoever drew it, this is what stands there now. */
    void over(BlockPos p, IBlockState s) { Draft d = owner.get(p.toLong()); if (d == null) { put(p, s); } else { d.cells.put(p.toLong(), s); } }
    boolean taken(BlockPos p) { return owner.containsKey(p.toLong()); }
    IBlockState get(BlockPos p) { Draft d = owner.get(p.toLong()); return d == null ? null : d.cells.get(p.toLong()); }
    boolean empty() { return owner.isEmpty(); }
    int lots() { return drafts.size(); }

    private boolean holds(net.minecraft.world.World w, BlockPos p) { IBlockState s = get(p); if (s == null) { s = w != null && w.isBlockLoaded(p) ? w.getBlockState(p) : Blocks.AIR.getDefaultState(); if (s.getMaterial() == net.minecraft.block.material.Material.WOOD) { return false; } } return s.isFullCube() && s.getMaterial().blocksMovement() && s.getMaterial() != net.minecraft.block.material.Material.LEAVES; }
    /** Torches that would hang on a window are turned to a wall, or left out. */
    private void torches(net.minecraft.world.World w) {
        for (Draft d : drafts) { for (Map.Entry<Long, IBlockState> e : new ArrayList<Map.Entry<Long, IBlockState>>(d.cells.entrySet())) {
            if (!(e.getValue().getBlock() instanceof net.minecraft.block.BlockTorch)) { continue; }
            BlockPos p = BlockPos.fromLong(e.getKey());
            net.minecraft.util.EnumFacing f = e.getValue().getValue(net.minecraft.block.BlockTorch.FACING), to = null;
            if (f == net.minecraft.util.EnumFacing.UP ? w == null && get(p.down()) == null || get(p.down()) != null && get(p.down()).getMaterial().blocksMovement() || holds(w, p.down()) : holds(w, p.offset(f.getOpposite()))) { continue; }
            for (net.minecraft.util.EnumFacing k : net.minecraft.util.EnumFacing.HORIZONTALS) { if (holds(w, p.offset(k.getOpposite()))) { to = k; } }
            if (to != null) { d.cells.put(e.getKey(), Blocks.TORCH.getDefaultState().withProperty(net.minecraft.block.BlockTorch.FACING, to)); } else { d.cells.remove(e.getKey()); owner.remove(e.getKey()); }
        } }
    }

    /** A path under a solid block turns to earth, and sand or gravel over water falls. */
    private void sound(net.minecraft.world.World w) {
        for (Draft d : drafts) { for (Map.Entry<Long, IBlockState> e : d.cells.entrySet()) {
            BlockPos p = BlockPos.fromLong(e.getKey());
            net.minecraft.block.Block b = e.getValue().getBlock();
            if (b == Blocks.GRASS_PATH || b == Blocks.FARMLAND) { IBlockState up = get(p.up()); if (up == null ? w != null && Terrain.firm(w, p.up()) && w.isBlockLoaded(p) : up.getMaterial().isSolid()) { e.setValue(Blocks.DIRT.getDefaultState()); } }
            else if (b instanceof net.minecraft.block.BlockFalling) {
                IBlockState low = get(p.down());
                if (low == null) { low = w != null && w.isBlockLoaded(p) ? Terrain.firm(w, p.down()) ? Blocks.STONE.getDefaultState() : Blocks.AIR.getDefaultState() : Blocks.STONE.getDefaultState(); }
                if (!low.getMaterial().blocksMovement()) { e.setValue(b == Blocks.SAND ? Blocks.SANDSTONE.getDefaultState() : Blocks.COBBLESTONE.getDefaultState()); }
            }
        } }
    }

    Plan plan(String name, net.minecraft.world.World w) { torches(w); sound(w); return plan(name); }
    Plan plan(String name) {
        List<Plan.Lot> lots = new ArrayList<Plan.Lot>();
        List<IBlockState> palette = new ArrayList<IBlockState>();
        Map<IBlockState, Short> index = new IdentityHashMap<IBlockState, Short>();
        long[] at = new long[owner.size()];
        short[] what = new short[owner.size()];
        int n = 0;
        for (Draft d : drafts) {
            boolean any = false;
            d.lot.from = n;
            for (Map.Entry<Long, IBlockState> e : d.cells.entrySet()) {
                IBlockState s = e.getValue();
                any |= s.getBlock() != Blocks.AIR;
                Short i = index.get(s);
                if (i == null) { index.put(s, i = (short) palette.size()); palette.add(s); }
                at[n] = e.getKey(); what[n++] = i;
            }
            d.lot.to = n;
            if (n > d.lot.from && any) { lots.add(d.lot); }
        }
        return Plan.of(name, lots, at, what, palette);
    }
}
