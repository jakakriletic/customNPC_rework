package noppes.npcs.rework.core;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.border.WorldBorder;
import net.minecraft.world.chunk.Chunk;

/**
 * M18: the block boxes an entity can bump into ({@code World.getCollisionBoxes}, the private one), asked at every
 * movement. The loops, their order and the calls to the blocks are the original ones; the chunk is looked up once per
 * column instead of once per block, the world border once per search when all of it is inside, and air is not asked.
 */
public final class BlockBoxes {
    private static List<AxisAlignedBB> pending;
    private static List<AxisAlignedBB> expected;
    private static int start;

    private BlockBoxes() {
    }

    /** From the start of the method: the result as 0 or 1, or -1 when the original has to run. */
    public static int collect(World world, Entity entity, AxisAlignedBB box, boolean anyBlock, List<AxisAlignedBB> out) {
        if (anyBlock || ChunkMap.mode() == ChunkMap.ORIGINAL) {
            return -1;
        }
        ChunkMap chunks = ChunkMap.of(world);
        if (chunks == null) {
            return -1;
        }
        if (ChunkMap.mode() == ChunkMap.VERIFY) {
            expected = new ArrayList<AxisAlignedBB>();
            start = out.size();
            pending = out;
            scan(world, chunks, entity, box, expected, false);
            return -1;
        }
        scan(world, chunks, entity, box, out, true);
        return out.isEmpty() ? 0 : 1;
    }

    /** Before every original return: compares in {@link ChunkMap#VERIFY}. */
    public static void check(List<AxisAlignedBB> out) {
        if (pending != null && pending == out) {
            ChunkMap.differs("collision boxes", !out.subList(start, out.size()).equals(expected));
            pending = null;
            expected = null;
        }
    }

    private static void scan(World world, ChunkMap chunks, Entity entity, AxisAlignedBB box, List<AxisAlignedBB> out,
            boolean real) {
        int x0 = MathHelper.floor(box.minX) - 1;
        int x1 = MathHelper.ceil(box.maxX) + 1;
        int y0 = MathHelper.floor(box.minY) - 1;
        int y1 = MathHelper.ceil(box.maxY) + 1;
        int z0 = MathHelper.floor(box.minZ) - 1;
        int z1 = MathHelper.ceil(box.maxZ) + 1;
        boolean outside = entity != null && entity.isOutsideBorder();
        boolean inside = entity != null && world.isInsideWorldBorder(entity);
        BlockPos.PooledMutableBlockPos pos = BlockPos.PooledMutableBlockPos.retain();
        try {
            // Past the border an entity inside meets stone. Both corner columns inside: all are.
            WorldBorder border = inside ? world.getWorldBorder() : null;
            if (inside && border.contains(pos.setPos(x0, 0, z0)) && border.contains(pos.setPos(x1 - 1, 0, z1 - 1))) {
                border = null;
            }
            for (int x = x0; x < x1; ++x) {
                for (int z = z0; z < z1; ++z) {
                    boolean edgeX = x == x0 || x == x1 - 1;
                    boolean edgeZ = z == z0 || z == z1 - 1;
                    if (edgeX && edgeZ) {
                        continue;
                    }
                    Chunk chunk = chunks.find(x >> 4, z >> 4);
                    if (chunk == null) {
                        continue;
                    }
                    int top = edgeX || edgeZ ? y1 - 1 : y1;
                    for (int y = y0; y < top; ++y) {
                        if (real && entity != null && outside == inside) {
                            entity.setOutsideBorder(!inside);
                        }
                        pos.setPos(x, y, z);
                        IBlockState state;
                        if (border != null && !border.contains(pos)) {
                            state = Blocks.STONE.getDefaultState();
                        } else if (y < 0 || y >= 256) {
                            continue;
                        } else {
                            chunk.unloadQueued = false;
                            state = chunk.getBlockState(x, y, z);
                            if (state.getBlock() == Blocks.AIR) {
                                continue;
                            }
                        }
                        if (Cubes.is(state, world, pos)) {
                            if (box.minX < x + 1 && box.maxX > x && box.minY < y + 1 && box.maxY > y && box.minZ < z + 1 && box.maxZ > z) {
                                out.add(new AxisAlignedBB(x, y, z, x + 1, y + 1, z + 1));
                            }
                            continue;
                        }
                        state.addCollisionBoxToList(world, pos, box, out, entity, false);
                    }
                }
            }
        } finally {
            pos.release();
        }
    }
}
