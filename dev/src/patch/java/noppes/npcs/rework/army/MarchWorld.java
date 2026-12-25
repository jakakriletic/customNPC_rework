package noppes.npcs.rework.army;

import it.unimi.dsi.fastutil.objects.Reference2ByteOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBasePressurePlate;
import net.minecraft.block.BlockCactus;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockMagma;
import net.minecraft.block.BlockPane;
import net.minecraft.block.BlockSign;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.BlockVine;
import net.minecraft.block.BlockWall;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

/** {@link MarchTerrain} read from a server world. Never loads a chunk. */
final class MarchWorld implements MarchTerrain.Source {
    private static final byte UNKNOWN = -1;
    private final World world;
    private final Reference2ByteOpenHashMap<IBlockState> known = new Reference2ByteOpenHashMap<IBlockState>();

    MarchWorld(World world) { this.world = world; known.defaultReturnValue(UNKNOWN); }

    private Chunk chunk(int cx, int cz) { return world.getChunkProvider().getLoadedChunk(cx, cz); }

    @Override public boolean loaded(int cx, int cz) { return chunk(cx, cz) != null; }

    @Override public int height(int x, int z) {
        Chunk c = chunk(x >> 4, z >> 4);
        return c == null ? 0 : c.getHeightValue(x & 15, z & 15);
    }

    @Override public boolean section(int cx, int cy, int cz, byte[] out) {
        Chunk c = chunk(cx, cz);
        ExtendedBlockStorage s = c == null ? null : c.getBlockStorageArray()[cy];
        if (s == null || s.isEmpty()) { return false; }
        IBlockState last = null;
        byte cls = 0;
        boolean any = false;
        for (int i = 0; i < 4096; i++) {
            IBlockState b = s.get(i & 15, i >> 8, i >> 4 & 15);
            if (b != last) {
                last = b;
                cls = known.getByte(b);
                if (cls == UNKNOWN) {
                    cls = classify(b, new BlockPos((cx << 4) + (i & 15), (cy << 4) + (i >> 8), (cz << 4) + (i >> 4 & 15)));
                    known.put(b, cls);
                }
            }
            out[i] = cls;
            any |= cls != MarchTerrain.AIR;
        }
        return any;
    }

    /** Anything a man can climb on by hand; vines hang everywhere in a forest and are left alone. */
    private boolean ladder(IBlockState state, BlockPos pos) {
        if (state.getBlock() instanceof BlockVine) { return false; }
        try { return state.getBlock().isLadder(state, world, pos, null); } catch (RuntimeException odd) { return false; } // asks who is climbing
    }

    private byte classify(IBlockState state, BlockPos pos) {
        Material m = state.getMaterial();
        Block b = state.getBlock();
        if (m == Material.LAVA || m == Material.FIRE || b instanceof BlockCactus || b instanceof BlockMagma) { return MarchTerrain.DANGER; }
        if (m == Material.WATER) { return MarchTerrain.WATER; }
        if (m == Material.WEB) { return MarchTerrain.SLOW; }
        if (m == Material.LEAVES) { return MarchTerrain.LEAVES; }
        if (b instanceof BlockDoor) { return m == Material.IRON ? MarchTerrain.TALL : MarchTerrain.DOOR; }
        if (b instanceof BlockFenceGate) { return state.getValue(BlockFenceGate.OPEN) ? MarchTerrain.AIR : MarchTerrain.TALL; }
        if (b instanceof BlockTrapDoor) { return state.getValue(BlockTrapDoor.OPEN) ? MarchTerrain.AIR : m == Material.IRON ? MarchTerrain.SOLID : MarchTerrain.HATCH; }
        if (b instanceof BlockFence || b instanceof BlockWall || b instanceof BlockPane) { return MarchTerrain.TALL; }
        if (ladder(state, pos)) { return MarchTerrain.LADDER; }
        if (!m.blocksMovement() || b instanceof BlockSign || b instanceof BlockBasePressurePlate) { return MarchTerrain.AIR; }
        try {
            AxisAlignedBB box = state.getCollisionBoundingBox(world, pos);
            if (box == null || box == Block.NULL_AABB) { return MarchTerrain.AIR; }
            return box.maxY > 1.01 ? MarchTerrain.TALL : MarchTerrain.SOLID;
        } catch (RuntimeException odd) {
            return MarchTerrain.SOLID; // a modded block that cannot answer without its tile entity
        }
    }
}
