package noppes.npcs.rework.nav;

import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.climb.Climbs;
import noppes.npcs.rework.climb.LadderPath;

/**
 * M20: a path of an NPC may go up and down ladders, also through a closed wooden hatch at their upper end. Everything
 * else as in {@link RwWalkNodeProcessor}. The climbing itself: {@link LadderPath}.
 */
public final class RwLadderNodeProcessor extends RwWalkNodeProcessor {
    /** One who holds on to a ladder starts from there, not from the ground below. */
    @Override
    public PathPoint getStart() {
        if (this.entity instanceof EntityNPCInterface && ((EntityNPCInterface) this.entity).rwClimb != null) {
            return this.openPoint(net.minecraft.util.math.MathHelper.floor(this.entity.posX), net.minecraft.util.math.MathHelper.floor(this.entity.posY + 0.5), net.minecraft.util.math.MathHelper.floor(this.entity.posZ));
        }
        return super.getStart();
    }

    @Override
    public int findPathOptions(PathPoint[] options, PathPoint current, PathPoint target, float range) {
        int n = super.findPathOptions(options, current, target, range);
        if (!Climbs.on() || !(this.entity instanceof EntityNPCInterface) || this.entity.width > 1.0F || this.entity.isRiding()) { return n; }
        BlockPos at = new BlockPos(current.x, current.y, current.z);
        boolean here = this.rung(at), below = this.rung(at.down());
        // The game lets a man step off into the air when it is no more than three blocks down; on a ladder he climbs to its foot.
        if (here && below) {
            int kept = 0;
            for (int i = 0; i < n; i++) { if (options[i].y >= current.y || options[i].x == current.x && options[i].z == current.z) { options[kept++] = options[i]; } }
            n = kept;
        }
        // Up: hands on a rung, now or with the next step; the cell above the last rung is the way onto the wall.
        if (here || this.rung(at.up())) {
            if (this.fits(at.up(2)) && this.fits(at.up())) { n = this.add(options, n, current.x, current.y + 1, current.z, target, range); }
        }
        if (below) { n = this.add(options, n, current.x, current.y - 1, current.z, target, range); }
        // From a floor sideways onto a ladder that goes down from there.
        for (EnumFacing d : EnumFacing.HORIZONTALS) {
            BlockPos to = at.offset(d);
            if ((this.rung(to) || this.rung(to.down())) && this.fits(to) && this.fits(to.up())) {
                n = this.add(options, n, to.getX(), to.getY(), to.getZ(), target, range);
            }
        }
        return n;
    }

    private int add(PathPoint[] options, int n, int x, int y, int z, PathPoint target, float range) {
        PathPoint p = this.openPoint(x, y, z);
        if (p.visited || p.distanceTo(target) >= range || n >= options.length) { return n; }
        for (int i = 0; i < n; i++) { if (options[i] == p) { return n; } }
        p.nodeType = PathNodeType.OPEN;
        p.costMalus = Math.max(p.costMalus, 0.4F);
        options[n] = p;
        return n + 1;
    }

    /** A rung, or the wooden hatch above the last one, open or shut. */
    private boolean rung(BlockPos pos) {
        if (LadderPath.ladder(this.blockaccess, pos, this.entity)) { return true; }
        IBlockState s = this.blockaccess.getBlockState(pos);
        return s.getBlock() instanceof BlockTrapDoor && s.getMaterial() != Material.IRON && LadderPath.ladder(this.blockaccess, pos.down(), this.entity);
    }

    private boolean hatch(BlockPos pos) {
        IBlockState s = this.blockaccess.getBlockState(pos);
        return s.getBlock() instanceof BlockTrapDoor && s.getMaterial() != Material.IRON && !s.getValue(BlockTrapDoor.OPEN);
    }

    private boolean fits(BlockPos pos) {
        IBlockState s = this.blockaccess.getBlockState(pos);
        if (s.getMaterial().isLiquid()) { return false; }
        if (s.getBlock().isLadder(s, this.blockaccess, pos, this.entity) || hatch(pos)) { return true; }
        AxisAlignedBB box = s.getCollisionBoundingBox(this.blockaccess, pos);
        return box == null || s.getBlock() instanceof BlockTrapDoor;
    }
}
