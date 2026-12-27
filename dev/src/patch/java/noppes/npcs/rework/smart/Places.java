package noppes.npcs.rework.smart;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Simple questions about places. */
final class Places {
    private Places() { }

    static boolean free(World w, BlockPos p) { IBlockState s = w.getBlockState(p); return s.getCollisionBoundingBox(w, p) == null && !s.getMaterial().isLiquid() && s.getMaterial() != Material.FIRE && s.getMaterial() != Material.PORTAL; }
    static boolean floor(World w, BlockPos p) { IBlockState s = w.getBlockState(p); return s.isSideSolid(w, p, net.minecraft.util.EnumFacing.UP) && s.getBlock() != Blocks.MAGMA && s.getBlock() != Blocks.CACTUS; }
    /** One can stand with the feet at p. */
    static boolean stands(World w, BlockPos p) { return free(w, p) && free(w, p.up()) && floor(w, p.down()); }

    /** The nearest place to stand within r blocks, or null. */
    static BlockPos stand(World w, BlockPos p, int r) {
        BlockPos best = null;
        double low = Double.MAX_VALUE;
        for (int y = -r; y <= r; y++) { for (int x = -r; x <= r; x++) { for (int z = -r; z <= r; z++) {
            double d = x * x + y * y * 1.5 + z * z;
            if (d < low && stands(w, p.add(x, y, z))) { low = d; best = p.add(x, y, z); }
        } } }
        return best;
    }

    /** A place somebody named with numbers: with a height in the air (a map or a flying player gives such) the ground under it is meant. */
    static BlockPos ground(World w, BlockPos p) {
        if (!w.isBlockLoaded(p) || p.getY() < 1 || Ships.deck(w, new net.minecraft.util.math.Vec3d(p.getX() + 0.5, p.getY(), p.getZ() + 0.5), 4) != null) { return p; }
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos(p);
        while (q.getY() > 1 && free(w, q)) { q.setY(q.getY() - 1); }
        return p.getY() - q.getY() > 3 && q.getY() > 1 ? q.up() : p;
    }
    /** {@link Task#place()} in the world. */
    static BlockPos given(World w, int[] p) { return p[1] < 0 ? surface(w, p[0], p[2]) : ground(w, new BlockPos(p[0], p[1], p[2])); }

    static BlockPos dry(World w, BlockPos p, int r) { return stand(w, p, r); }

    /** The ground under the sky at a column: the feet's block. */
    static BlockPos surface(World w, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, Math.min(250, w.getHeight(x, z) + 1), z);
        while (p.getY() > 1) {
            IBlockState s = w.getBlockState(p);
            if (s.getMaterial().isLiquid()) { return p.up(); }
            if (s.getMaterial() != Material.LEAVES && s.getMaterial() != Material.WOOD && s.getCollisionBoundingBox(w, p) != null) { return p.up(); }
            p.setY(p.getY() - 1);
        }
        return new BlockPos(x, 64, z);
    }

    /** Flat enough for a house: size x size columns whose ground is within one block, no water, no tree right on it. */
    static BlockPos plot(World w, BlockPos near, int size, int range, java.util.Random r) {
        for (int i = 0; i < 60; i++) {
            int x = near.getX() + r.nextInt(range * 2 + 1) - range, z = near.getZ() + r.nextInt(range * 2 + 1) - range;
            if (!w.isBlockLoaded(new BlockPos(x, 64, z)) || !w.isBlockLoaded(new BlockPos(x + size, 64, z + size))) { continue; }
            int lo = 999, hi = 0;
            boolean ok = true;
            for (int a = 0; a < size && ok; a += 2) { for (int b = 0; b < size && ok; b += 2) {
                BlockPos s = surface(w, x + a, z + b);
                lo = Math.min(lo, s.getY()); hi = Math.max(hi, s.getY());
                ok = hi - lo <= 1 && !w.getBlockState(s.down()).getMaterial().isLiquid() && free(w, s) && w.getTileEntity(s) == null && Know.natural(w.getBlockState(s.down()));
            } }
            if (ok) { return new BlockPos(x, lo, z); }
        }
        return null;
    }

    /** Nobody but the air between two places? */
    static boolean clear(World w, net.minecraft.util.math.Vec3d a, net.minecraft.util.math.Vec3d b) { return w.rayTraceBlocks(a, b, false, true, false) == null; }
}
