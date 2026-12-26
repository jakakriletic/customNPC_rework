package noppes.npcs.rework.slave;

import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.BlockVine;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** What a cell is to a pair of feet. Coarse on purpose: a slave walks from cell to cell, never against a wall. */
final class Floor {
    private Floor() { }

    /** Carries on its top; stand inside at half height; air; to climb; water; a door; nothing for anybody. */
    static final byte BLOCK = 0, HALF = 1, OPEN = 2, CLIMB = 3, WATER = 4, DOOR = 5, BAD = 6;

    private static final Map<IBlockState, Byte> KNOWN = new IdentityHashMap<IBlockState, Byte>();

    static byte kind(World w, BlockPos p) {
        if (p.getY() < 0 || !w.isBlockLoaded(p)) { return BAD; }
        if (p.getY() > 255) { return OPEN; }
        return kind(w, p, w.getBlockState(p));
    }

    static byte kind(World w, BlockPos p, IBlockState s) {
        Byte k = KNOWN.get(s);
        if (k == null) { KNOWN.put(s, k = look(w, p, s)); }
        return k;
    }

    private static byte look(World w, BlockPos p, IBlockState s) {
        Block b = s.getBlock();
        Material m = s.getMaterial();
        if (m == Material.AIR) { return OPEN; }
        if (m == Material.WATER) { return WATER; }
        if (m == Material.LAVA || m == Material.FIRE || m == Material.PORTAL || m == Material.WEB || b == Blocks.CACTUS || b == Blocks.MAGMA) { return BAD; }
        if (b instanceof BlockScaffold || b instanceof BlockLadder || b instanceof BlockVine) { return CLIMB; }
        if (b instanceof BlockDoor) { return m == Material.IRON ? BAD : DOOR; }
        if (b instanceof BlockFenceGate) { return DOOR; }
        if (b instanceof BlockStairs) { return s.getValue(BlockStairs.HALF) == BlockStairs.EnumHalf.BOTTOM ? HALF : BLOCK; }
        if (b instanceof BlockTrapDoor) { return s.getValue(BlockTrapDoor.OPEN) || s.getValue(BlockTrapDoor.HALF) == BlockTrapDoor.DoorHalf.BOTTOM ? OPEN : BLOCK; }
        AxisAlignedBB a;
        try { a = s.getCollisionBoundingBox(w, p); } catch (RuntimeException odd) { return BAD; }
        if (a == null || a.maxY - a.minY < 1.0E-4) { return OPEN; }
        boolean wide = a.maxX - a.minX > 0.55 && a.maxZ - a.minZ > 0.55;
        if (a.maxY > 1.01 || !wide) { return BAD; }
        return a.maxY <= 0.26 ? OPEN : a.maxY <= 0.63 ? HALF : a.maxY >= 0.8 ? BLOCK : BAD;
    }

    static boolean open(byte k) { return k == OPEN || k == CLIMB || k == DOOR; }
    /** Room for a body, whatever is under it. */
    static boolean room(World w, BlockPos p) { byte k = kind(w, p); return (open(k) || k == WATER) && head(w, p.up()); }
    private static boolean head(World w, BlockPos p) { byte k = kind(w, p); return open(k) || k == WATER; }

    /** Whether one can be with the feet in p without falling or drowning. */
    static boolean stands(World w, BlockPos p) {
        byte k = kind(w, p);
        switch (k) {
            case OPEN: case DOOR: {
                if (!head(w, p.up())) { return false; }
                byte u = kind(w, p.down());
                return u == BLOCK || u == CLIMB;
            }
            case HALF: return open(kind(w, p.up())) && kind(w, p.up(2)) != BLOCK && kind(w, p.up(2)) != BAD;
            case CLIMB: return head(w, p.up());
            // Afloat: his head is above the water.
            case WATER: return open(kind(w, p.up()));
            default: return false;
        }
    }

    /** The height of his feet in that cell. */
    static double height(World w, BlockPos p) {
        byte k = kind(w, p);
        if (k == HALF) { return p.getY() + 0.5; }
        if (k == WATER) { return p.getY() + 0.25; }
        if (k == OPEN && w.isBlockLoaded(p)) {
            IBlockState s = w.getBlockState(p);
            if (s.getMaterial() != Material.AIR) { AxisAlignedBB a = s.getCollisionBoundingBox(w, p); if (a != null && a.maxY < 0.3 && a.maxX - a.minX > 0.9 && a.maxZ - a.minZ > 0.9) { return p.getY() + a.maxY; } }
            BlockPos d = p.down();
            IBlockState u = w.getBlockState(d);
            // Farmland, paths and chests are not quite full.
            AxisAlignedBB a = kind(w, d, u) == BLOCK && !(u.getBlock() instanceof BlockStairs) ? u.getCollisionBoundingBox(w, d) : null;
            if (a != null && a.maxY < 1 && a.maxY > 0.79) { return d.getY() + a.maxY; }
        }
        return p.getY();
    }

    /** The nearest cell to stand in within r blocks, or null. */
    static BlockPos near(World w, BlockPos p, int r) {
        BlockPos best = null;
        double low = Double.MAX_VALUE;
        for (int y = -r; y <= r; y++) { for (int x = -r; x <= r; x++) { for (int z = -r; z <= r; z++) {
            double d = x * x + y * y * 1.5 + z * z;
            if (d < low) { BlockPos q = p.add(x, y, z); if (kind(w, q) != WATER && stands(w, q)) { low = d; best = q; } }
        } } }
        return best;
    }

    /** Grass, flowers, snow and other things that give way to a block. */
    static boolean gives(World w, BlockPos p, IBlockState s) { return s.getMaterial() == Material.AIR || s.getBlock().isReplaceable(w, p); }

    /** The feet level on the natural ground of a column: below trees, plants and scaffolds; the surface of water counts as ground. */
    static int ground(World w, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, Math.min(255, w.getChunkFromChunkCoords(x >> 4, z >> 4).getTopFilledSegment() + 16), z);
        while (p.getY() > 1) {
            IBlockState s = w.getBlockState(p);
            Material m = s.getMaterial();
            boolean soft = m == Material.AIR || m == Material.LEAVES || m == Material.PLANTS || m == Material.VINE || m == Material.SNOW && s.getBlock() == Blocks.SNOW_LAYER
                    || s.getBlock() instanceof BlockScaffold || s.getBlock().isWood(w, p) || !m.isLiquid() && s.getBlock().isReplaceable(w, p);
            if (!soft) { return p.getY() + 1; }
            p.setY(p.getY() - 1);
        }
        return 1;
    }
    static boolean water(World w, int x, int z) { return w.getBlockState(new BlockPos(x, ground(w, x, z) - 1, z)).getMaterial().isLiquid(); }
}
