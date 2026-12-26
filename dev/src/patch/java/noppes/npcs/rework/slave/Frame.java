package noppes.npcs.rework.slave;

import net.minecraft.block.*;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** A drawing board of its own for one building: x to the right, z to the back, the door looks to local north; turned as the building stands. */
final class Frame {
    final Canvas c;
    final World w;
    final BlockPos at;
    final Rotation r;

    /** at: the local origin at the level of the feet. */
    Frame(Canvas c, World w, BlockPos at, int turns) { this.c = c; this.w = w; this.at = at; this.r = Rotation.values()[turns & 3]; }

    BlockPos p(int x, int y, int z) { return at.add(new BlockPos(x, y, z).rotate(r)); }
    /** The same board, moved by local steps. */
    Frame move(int x, int y, int z) { return new Frame(c, w, p(x, y, z), r.ordinal()); }

    /** Air is only drawn where something has to go. */
    void put(int x, int y, int z, IBlockState s) {
        BlockPos q = p(x, y, z);
        if (s.getBlock() == Blocks.AIR && w.isBlockLoaded(q) && w.isAirBlock(q)) { c.drop(q); return; }
        c.put(q, s.withRotation(r));
    }
    void drop(int x, int y, int z) { c.drop(p(x, y, z)); }
    void fill(int x, int y, int z, IBlockState s) { c.fill(p(x, y, z), s.withRotation(r)); }
    IBlockState get(int x, int y, int z) { return c.get(p(x, y, z)); }
    boolean empty(int x, int y, int z) { IBlockState s = get(x, y, z); return s == null || s.getBlock() == Blocks.AIR; }

    void box(int x0, int y0, int z0, int x1, int y1, int z1, IBlockState s) { for (int y = y0; y <= y1; y++) { for (int x = x0; x <= x1; x++) { for (int z = z0; z <= z1; z++) { put(x, y, z, s); } } } }
    void walls(int x0, int y0, int z0, int x1, int y1, int z1, IBlockState s) { for (int y = y0; y <= y1; y++) { for (int x = x0; x <= x1; x++) { for (int z = z0; z <= z1; z++) { if (x == x0 || x == x1 || z == z0 || z == z1) { put(x, y, z, s); } } } } }

    /** The natural ground under a local column, as local feet level. */
    int ground(int x, int z) { BlockPos q = p(x, 0, z); return w.isBlockLoaded(q) ? Floor.ground(w, q.getX(), q.getZ()) - at.getY() : 0; }

    /** Down to firm ground, at most n deep. */
    void footing(int x, int y, int z, int n, IBlockState s) {
        for (int i = 0; i < n; i++, y--) {
            BlockPos q = p(x, y, z);
            if (!w.isBlockLoaded(q)) { return; }
            IBlockState b = w.getBlockState(q);
            if (b.isFullCube() && b.getMaterial().blocksMovement() && !b.getBlock().isWood(w, q) && b.getMaterial() != net.minecraft.block.material.Material.LEAVES) { return; }
            c.put(q, s.withRotation(r));
        }
    }

    // ---- states, in local directions

    static final EnumFacing N = EnumFacing.NORTH, S = EnumFacing.SOUTH, E = EnumFacing.EAST, W = EnumFacing.WEST;
    static IBlockState st(Block b) { return b.getDefaultState(); }
    /** Stairs whose high side is towards f. */
    static IBlockState stairs(Block b, EnumFacing f, boolean upside) { return b.getDefaultState().withProperty(BlockStairs.FACING, f).withProperty(BlockStairs.HALF, upside ? BlockStairs.EnumHalf.TOP : BlockStairs.EnumHalf.BOTTOM); }
    static IBlockState slab(IBlockState s, boolean top) { return s.withProperty(BlockSlab.HALF, top ? BlockSlab.EnumBlockHalf.TOP : BlockSlab.EnumBlockHalf.BOTTOM); }
    static IBlockState log(IBlockState s, EnumFacing.Axis a) { return s.withProperty(BlockLog.LOG_AXIS, a == EnumFacing.Axis.X ? BlockLog.EnumAxis.X : a == EnumFacing.Axis.Y ? BlockLog.EnumAxis.Y : BlockLog.EnumAxis.Z); }
    static IBlockState torch(EnumFacing f) { return Blocks.TORCH.getDefaultState().withProperty(BlockTorch.FACING, f); }
    static IBlockState ladder(EnumFacing f) { return Blocks.LADDER.getDefaultState().withProperty(BlockLadder.FACING, f); }
    /** Lies flat against the wall it hangs on; open like a shutter. */
    static IBlockState shutter(Block b, EnumFacing f) { return b.getDefaultState().withProperty(BlockTrapDoor.FACING, f).withProperty(BlockTrapDoor.OPEN, true); }

    /** A door in a wall that looks to f from outside: both halves. */
    void door(int x, int y, int z, Block b, EnumFacing f, boolean right) {
        IBlockState d = b.getDefaultState().withProperty(BlockDoor.FACING, f.getOpposite()).withProperty(BlockDoor.HINGE, right ? BlockDoor.EnumHingePosition.RIGHT : BlockDoor.EnumHingePosition.LEFT);
        put(x, y, z, d.withProperty(BlockDoor.HALF, BlockDoor.EnumDoorHalf.LOWER));
        put(x, y + 1, z, d.withProperty(BlockDoor.HALF, BlockDoor.EnumDoorHalf.UPPER));
    }
    void bed(int x, int y, int z, EnumFacing f) {
        IBlockState b = Blocks.BED.getDefaultState().withProperty(BlockBed.FACING, f);
        put(x, y, z, b.withProperty(BlockBed.PART, BlockBed.EnumPartType.FOOT));
        put(x + f.getFrontOffsetX(), y, z + f.getFrontOffsetZ(), b.withProperty(BlockBed.PART, BlockBed.EnumPartType.HEAD));
    }
}
