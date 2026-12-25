package noppes.npcs.rework.smart;

import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLog;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import noppes.npcs.CustomNpcs;

/**
 * What a smart NPC may break and where he may place. By default only what nature made and what his own team placed, so houses of
 * players stay whole; with RwSmartGrief=1 everything. Also asked from path search threads: no world access here.
 */
final class Rules {
    private final Mind m;
    /** Trees he has checked, and other blocks an act has decided on. */
    final Set<Long> granted = java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<Long, Boolean>());

    /** The middle of the old ruin he is after. */
    volatile BlockPos wild;

    Rules(Mind m) { this.m = m; }

    boolean mayBreak(BlockPos pos, IBlockState state) {
        Block b = state.getBlock();
        if (b == Blocks.MOB_SPAWNER || b == Blocks.END_PORTAL_FRAME || b == Blocks.PORTAL) { return false; }
        if (CustomNpcs.RwSmartGrief >= 1) { return true; }
        // Strongholds and fortresses are nobody's house.
        BlockPos w = wild;
        if (w != null && Math.abs(pos.getX() - w.getX()) < 120 && Math.abs(pos.getZ() - w.getZ()) < 120 && (b == Blocks.STONEBRICK || b == Blocks.IRON_BARS || b == Blocks.MONSTER_EGG || b == Blocks.STONE_BRICK_STAIRS || b == Blocks.NETHER_BRICK || b == Blocks.NETHER_BRICK_FENCE || b == Blocks.NETHER_BRICK_STAIRS)) { return true; }
        long key = pos.toLong();
        if (granted.contains(key) || m.own(key)) { return true; }
        if (b == Blocks.COBBLESTONE || b == Blocks.TORCH || b instanceof BlockLog || b == Blocks.OBSIDIAN) { return false; }
        return Know.NATURAL.contains(b);
    }

    boolean mayPlace(BlockPos pos) { return pos.getY() < 254; }

    void placed(BlockPos pos) { m.own(pos.toLong(), true); }
    void gone(BlockPos pos) { long k = pos.toLong(); granted.remove(k); m.own(k, false); }
}
