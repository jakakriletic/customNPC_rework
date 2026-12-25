package noppes.npcs.rework.climb;

import net.minecraft.block.BlockVine;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import noppes.npcs.entity.EntityNPCInterface;

/** Ladders on the path of an ordinary NPC: where a path may go up or down, and taking hold when he gets there. */
public final class LadderPath {
    private LadderPath() { }

    public static boolean ladder(IBlockAccess world, BlockPos pos, EntityLiving who) {
        IBlockState s = world.getBlockState(pos);
        return !(s.getBlock() instanceof BlockVine) && s.getBlock().isLadder(s, world, pos, who);
    }

    /**
     * The path goes up or down a ladder from the point he has nearly reached: he takes hold. True while he climbs or waits
     * at the ladder for his turn; the path goes on where the climb ends.
     */
    public static boolean follow(EntityNPCInterface npc, Path path, double speed) {
        if (npc.rwClimb != null) {
            if (!npc.rwClimb.waits() || path.isFinished()) { return true; }
            PathPoint end = path.getFinalPathPoint();
            if (end != null && end.x == net.minecraft.util.math.MathHelper.floor(npc.posX) && end.z == net.minecraft.util.math.MathHelper.floor(npc.posZ) && Math.abs(end.y - npc.posY) < 0.9) {
                path.setCurrentPathIndex(path.getCurrentPathLength()); // nowhere better to go: he stays where he is
                return true;
            }
            Climbs.release(npc);
        }
        int i = path.getCurrentPathIndex(), n = path.getCurrentPathLength();
        if (i >= n) { return false; }
        // The foot is the point he heads for, or the one he has just left.
        int foot = vertical(path, i) ? i : i > 0 && vertical(path, i - 1) ? i - 1 : -1;
        if (foot < 0) { return false; }
        PathPoint f = path.getPathPointFromIndex(foot);
        double dx = f.x + 0.5 - npc.posX, dz = f.z + 0.5 - npc.posZ;
        double d = dx * dx + dz * dz;
        if (d > 3.2 || Math.abs(f.y - npc.posY) > 1.3) { return false; }
        int top = foot + 1;
        while (vertical(path, top)) { top++; }
        PathPoint t = path.getPathPointFromIndex(top), out = top + 1 < n ? path.getPathPointFromIndex(top + 1) : t;
        boolean up = t.y > f.y;
        int low = Math.min(f.y, t.y);
        while (low > 1 && ladder(npc.world, new BlockPos(f.x, low - 1, f.z), npc)) { low--; }
        long key = Climbs.key(f.x, low, f.z);
        if (d > 0.8) { // not there yet; above an occupied ladder he stops well before the edge
            if (up || Climbs.free(npc, key, false)) { return false; }
            Climbs.waits(npc);
            return true;
        }
        double[] way = up ? new double[] {f.x + 0.5, Math.max(t.y, out.y), f.z + 0.5, out.x + 0.5, out.y, out.z + 0.5}
                : new double[] {f.x + 0.5, f.y, f.z + 0.5, t.x + 0.5, t.y, t.z + 0.5};
        float yaw = Climbs.facing(npc.world, f.x, Math.max(f.y, t.y), f.z, out.x - t.x, out.z - t.z);
        // Never past the last point: a finished path would get him a new one from here, and at the top he would walk back over the edge.
        if (Climbs.mount(npc, key, way, yaw, 1)) { path.setCurrentPathIndex(Math.min(n - 1, up ? top + 2 : top + 1)); } else { Climbs.waits(npc); }
        return true;
    }

    /** From this point the path goes straight up or down. */
    private static boolean vertical(Path path, int i) {
        if (i + 1 >= path.getCurrentPathLength()) { return false; }
        PathPoint a = path.getPathPointFromIndex(i), b = path.getPathPointFromIndex(i + 1);
        return a.x == b.x && a.z == b.z && a.y != b.y;
    }
}
