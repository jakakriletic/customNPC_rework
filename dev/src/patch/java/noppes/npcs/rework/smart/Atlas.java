package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

/** Where the rare blocks of the loaded chunks are. One map per world, shared by all smart NPCs; a chunk is read again after a minute. */
final class Atlas {
    private static final Map<World, Atlas> ALL = new WeakHashMap<World, Atlas>();
    static final Set<Block> RARE = new HashSet<Block>(java.util.Arrays.asList(Blocks.LOG, Blocks.LOG2, Blocks.SAND, Blocks.GRAVEL, Blocks.COAL_ORE, Blocks.IRON_ORE, Blocks.GOLD_ORE, Blocks.DIAMOND_ORE, Blocks.REDSTONE_ORE,
            Blocks.LIT_REDSTONE_ORE, Blocks.EMERALD_ORE, Blocks.LAPIS_ORE, Blocks.OBSIDIAN, Blocks.QUARTZ_ORE, Blocks.GLOWSTONE, Blocks.REEDS, Blocks.LAVA, Blocks.WATER, Blocks.END_PORTAL_FRAME, Blocks.END_PORTAL, Blocks.PORTAL,
            Blocks.MOB_SPAWNER, Blocks.NETHER_BRICK, Blocks.CRAFTING_TABLE, Blocks.FURNACE, Blocks.CHEST, Blocks.WEB, Blocks.WOOL));
    private static final long OLD = 1200;

    private static final class Page { long time; final Map<Block, List<BlockPos>> at = new HashMap<Block, List<BlockPos>>(); }

    private final Map<Long, Page> pages = new HashMap<Long, Page>();
    private long budgetTick;
    private int budget;

    static Atlas of(World w) { Atlas a = ALL.get(w); if (a == null) { ALL.put(w, a = new Atlas()); } return a; }
    static void clear() { ALL.clear(); }

    /** The page of a chunk; null when the chunk is not loaded or this tick has read enough. */
    private Page page(World w, int cx, int cz) {
        long now = w.getTotalWorldTime(), key = net.minecraft.util.math.ChunkPos.asLong(cx, cz);
        Page p = pages.get(key);
        if (p != null && now - p.time < OLD) { return p; }
        Chunk c = w.getChunkProvider().getLoadedChunk(cx, cz);
        if (c == null || !c.isTerrainPopulated()) { return p; }
        if (now != budgetTick) { budgetTick = now; budget = 3; }
        if (budget-- <= 0) { return p; }
        if (pages.size() > 4000) { pages.clear(); }
        p = new Page();
        p.time = now - w.rand.nextInt(200);
        ExtendedBlockStorage[] all = c.getBlockStorageArray();
        for (int s = all.length - 1; s >= 0; s--) {
            ExtendedBlockStorage st = all[s];
            if (st == null || st.isEmpty()) { continue; }
            for (int y = 15; y >= 0; y--) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        IBlockState b = st.get(x, y, z);
                        Block k = b.getBlock();
                        if (k == Blocks.STONE || k == Blocks.AIR || !RARE.contains(k)) { continue; }
                        if ((k == Blocks.LAVA || k == Blocks.WATER) && b.getValue(net.minecraft.block.BlockLiquid.LEVEL) != 0) { continue; }
                        List<BlockPos> l = p.at.get(k);
                        if (l == null) { p.at.put(k, l = new ArrayList<BlockPos>()); }
                        if (l.size() < 200) { l.add(new BlockPos(cx * 16 + x, st.getYLocation() + y, cz * 16 + z)); }
                    }
                }
            }
        }
        pages.put(key, p);
        return p;
    }

    /** How far the last question got: false while chunks are still being read, so "nothing found" is not yet the truth. */
    boolean complete = true;

    interface Score { /** Lower is better, infinity = no. */ double of(BlockPos p); }

    BlockPos best(World w, BlockPos from, int chunks, Block[] blocks, Score score) {
        complete = true;
        BlockPos best = null;
        double low = Double.POSITIVE_INFINITY;
        int cx = from.getX() >> 4, cz = from.getZ() >> 4;
        for (int r = 0; r <= chunks; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) { continue; }
                    Page p = page(w, cx + dx, cz + dz);
                    if (p == null) { if (w.getChunkProvider().getLoadedChunk(cx + dx, cz + dz) != null) { complete = false; } continue; }
                    for (Block b : blocks) {
                        List<BlockPos> l = p.at.get(b);
                        if (l == null) { continue; }
                        for (BlockPos q : l) {
                            double rough = q.distanceSq(from);
                            if (rough >= low * low) { continue; }
                            double s = score.of(q);
                            if (s < low && w.getBlockState(q).getBlock() == b) { low = s; best = q; }
                        }
                    }
                }
            }
            if (best != null && low < r * 16) { break; }
        }
        return best;
    }

    /** All known places of a block within some chunks. */
    List<BlockPos> all(World w, BlockPos from, int chunks, Block b) {
        complete = true;
        List<BlockPos> out = new ArrayList<BlockPos>();
        for (int dx = -chunks; dx <= chunks; dx++) {
            for (int dz = -chunks; dz <= chunks; dz++) {
                Page p = page(w, (from.getX() >> 4) + dx, (from.getZ() >> 4) + dz);
                if (p == null) { if (w.getChunkProvider().getLoadedChunk((from.getX() >> 4) + dx, (from.getZ() >> 4) + dz) != null) { complete = false; } continue; }
                List<BlockPos> l = p.at.get(b);
                if (l != null) { for (BlockPos q : l) { if (w.getBlockState(q).getBlock() == b) { out.add(q); } } }
            }
        }
        return out;
    }

    /** Can be seen from some side: a neighbour is air, water or anything one looks past. */
    static boolean open(World w, BlockPos p) {
        for (EnumFacing f : EnumFacing.values()) { BlockPos q = p.offset(f); if (w.isBlockLoaded(q) && !w.getBlockState(q).isOpaqueCube() && w.getBlockState(q).getBlock() != Blocks.LAVA) { return true; } }
        return false;
    }
}
