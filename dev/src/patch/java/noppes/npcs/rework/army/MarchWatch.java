package noppes.npcs.rework.army;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IWorldEventListener;
import net.minecraft.world.World;

/** Tells the terrain which blocks change, so a wall that falls or a ladder that is set counts at once. */
final class MarchWatch implements IWorldEventListener {
    private final MarchTerrain terrain;
    MarchWatch(MarchTerrain terrain) { this.terrain = terrain; }

    @Override public void notifyBlockUpdate(World world, BlockPos pos, IBlockState before, IBlockState after, int flags) {
        if (before != after && terrain.size() > 0) { terrain.changed(pos.getX(), pos.getY(), pos.getZ()); }
    }
    @Override public void notifyLightSet(BlockPos pos) { }
    @Override public void markBlockRangeForRenderUpdate(int x1, int y1, int z1, int x2, int y2, int z2) { }
    @Override public void playSoundToAllNearExcept(EntityPlayer player, SoundEvent sound, SoundCategory category, double x, double y, double z, float volume, float pitch) { }
    @Override public void playRecord(SoundEvent sound, BlockPos pos) { }
    @Override public void spawnParticle(int id, boolean ignoreRange, double x, double y, double z, double sx, double sy, double sz, int... parameters) { }
    @Override public void spawnParticle(int id, boolean ignoreRange, boolean minimum, double x, double y, double z, double sx, double sy, double sz, int... parameters) { }
    @Override public void onEntityAdded(Entity entity) { }
    @Override public void onEntityRemoved(Entity entity) { }
    @Override public void broadcastSound(int id, BlockPos pos, int data) { }
    @Override public void playEvent(EntityPlayer player, int type, BlockPos pos, int data) { }
    @Override public void sendBlockBreakProgress(int breaker, BlockPos pos, int progress) { }
}
