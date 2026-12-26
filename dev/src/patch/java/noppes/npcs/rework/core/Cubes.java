package noppes.npcs.rework.core;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * M23: blocks whose collision box is always the whole block, because their class changes none of the methods that say so. For them
 * {@link BlockBoxes} makes a box only when the mover really touches it; the ground under standing NPCs was a sixth of all garbage.
 */
final class Cubes {
    private static final Block[] KNOWN = new Block[256];
    private static final boolean[] CUBE = new boolean[256];
    private static Class<?> plainState;

    private Cubes() {
    }

    /** Only on the thread of {@link ChunkMap}. */
    static boolean is(IBlockState state, World world, BlockPos pos) {
        Block block = state.getBlock();
        int slot = System.identityHashCode(block) & 255;
        if (KNOWN[slot] != block) {
            CUBE[slot] = cube(block, world, pos);
            KNOWN[slot] = block;
        }
        return CUBE[slot] && state.getClass() == plainState;
    }

    private static boolean cube(Block block, World world, BlockPos pos) {
        if (plainState == null) {
            plainState = Blocks.STONE.getDefaultState().getClass();
        }
        Class<?> c = block.getClass();
        return kept(c, new String[] { "addCollisionBoxToList", "func_185477_a" }, IBlockState.class, World.class, BlockPos.class, AxisAlignedBB.class,
                        java.util.List.class, Entity.class, boolean.class)
                && kept(c, new String[] { "getCollisionBoundingBox", "func_180646_a" }, IBlockState.class, IBlockAccess.class, BlockPos.class)
                && kept(c, new String[] { "getBoundingBox", "func_185496_a" }, IBlockState.class, IBlockAccess.class, BlockPos.class)
                && block.getDefaultState().getClass() == plainState
                && Block.FULL_BLOCK_AABB.equals(block.getDefaultState().getCollisionBoundingBox(world, pos));
    }

    private static boolean kept(Class<?> c, String[] names, Class<?>... args) {
        for (String name : names) {
            try {
                return c.getMethod(name, args).getDeclaringClass() == Block.class;
            } catch (NoSuchMethodException e) {
                continue;
            } catch (LinkageError e) {
                return false;
            }
        }
        return false;
    }
}
