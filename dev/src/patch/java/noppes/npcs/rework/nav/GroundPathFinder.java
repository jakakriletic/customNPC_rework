package noppes.npcs.rework.nav;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathFinder;
import net.minecraft.pathfinding.RwPathFinder;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/** Both public vanilla overloads must select the same graph and metric. No navigator state here. */
final class GroundPathFinder extends PathFinder {
    private final RwWalkNodeProcessor processor;
    private final RwPathFinder diagonal;
    private final boolean probe;

    GroundPathFinder(RwWalkNodeProcessor processor, boolean probe) {
        super(processor);
        this.processor = processor;
        this.probe = probe;
        this.diagonal = new RwPathFinder(processor, RwPathFinder.VANILLA_NODES, true);
    }

    @Override
    public Path findPath(IBlockAccess world, EntityLiving entity, BlockPos target, float range) {
        boolean enabled = PathDiagonal.on();
        this.processor.setDiagonal(enabled);
        if (enabled) { PathDiagonal.searched(this.probe); }
        return enabled ? this.diagonal.findPath(world, entity, target, range)
                : super.findPath(world, entity, target, range);
    }

    @Override
    public Path findPath(IBlockAccess world, EntityLiving entity, Entity target, float range) {
        boolean enabled = PathDiagonal.on();
        this.processor.setDiagonal(enabled);
        if (enabled) { PathDiagonal.searched(this.probe); }
        return enabled ? this.diagonal.findPath(world, entity, target.posX,
                target.getEntityBoundingBox().minY, target.posZ, range)
                : super.findPath(world, entity, target, range);
    }
}
