package noppes.npcs.rework.hook;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** A rope that bends round corners. The side that moves the body does the sums: the client for its player, the server for NPCs; everybody else only for the picture. */
public final class Rope {
    /** From the claw to the last corner before the hand. */
    public final List<Vec3d> bends = new ArrayList<Vec3d>();
    public double length;
    private double speed;

    void clear() { bends.clear(); }
    boolean empty() { return bends.isEmpty(); }
    void start(Vec3d claw, Vec3d hand) { bends.clear(); bends.add(claw); length = claw.distanceTo(hand) + 0.1; speed = 0; }
    void anchor(Vec3d claw) { if (bends.isEmpty()) { bends.add(claw); } else { bends.set(0, claw); } }

    public Vec3d pivot() { return bends.get(bends.size() - 1); }
    double used() { double s = 0; for (int i = 1; i < bends.size(); i++) { s += bends.get(i).distanceTo(bends.get(i - 1)); } return s; }
    public double slack(Vec3d hand) { return bends.isEmpty() ? 0 : Math.max(0, length - used() - pivot().distanceTo(hand)); }

    /** The rope of somebody else, only looked at: tight while it carries him. */
    void seen(Vec3d hand, boolean hangs) { double d = used() + pivot().distanceTo(hand); if (hangs || length < d) { length = d + 0.1; } }

    /** Lays the rope round the corners between the claw and the hand, and off them again. */
    void follow(World w, Vec3d claw, Vec3d hand) {
        if (bends.isEmpty()) { start(claw, hand); }
        while (bends.size() > 1 && hit(w, bends.get(bends.size() - 2), hand) == null) { bends.remove(bends.size() - 1); }
        for (int i = 0; i < 3 && bends.size() < 9; i++) {
            RayTraceResult r = hit(w, pivot(), hand);
            if (r == null) { return; }
            Vec3d c = corner(w, r, hand);
            if (c == null || c.squareDistanceTo(pivot()) < 0.04 || c.squareDistanceTo(hand) < 0.04) { return; }
            bends.add(c);
        }
    }

    /** What is between two points, both a little off the wall they may touch. */
    private static RayTraceResult hit(World w, Vec3d a, Vec3d b) {
        Vec3d d = b.subtract(a);
        double l = d.lengthVector();
        if (l < 0.4) { return null; }
        d = d.scale(1 / l);
        RayTraceResult r = w.rayTraceBlocks(a.add(d.scale(0.12)), b.subtract(d.scale(0.12)), false, true, false);
        // The ship mod answers with a block of the ship, stored far away: the rope does not bend round a hull.
        return r == null || r.typeOfHit != RayTraceResult.Type.BLOCK || r.getBlockPos().distanceSqToCenter(r.hitVec.x, r.hitVec.y, r.hitVec.z) > 16 ? null : r;
    }

    /** The edge of the block the rope lies over: the nearest one to where it goes in from which the hand is in sight. */
    private static Vec3d corner(World w, RayTraceResult r, Vec3d hand) {
        AxisAlignedBB q = w.getBlockState(r.getBlockPos()).getCollisionBoundingBox(w, r.getBlockPos());
        if (q == null) { return null; }
        AxisAlignedBB b = q.offset(r.getBlockPos()).grow(0.07);
        double[][] s = {{b.minX, b.maxX}, {b.minY, b.maxY}, {b.minZ, b.maxZ}};
        double[] at = {r.hitVec.x, r.hitVec.y, r.hitVec.z};
        int face = r.sideHit.getAxis().ordinal(), up = r.sideHit.getAxisDirection().getOffset() > 0 ? 1 : 0;
        Vec3d best = null;
        double low = 1e9;
        for (int k = 0; k < 3; k++) {
            if (k == face) { continue; }
            for (int j = 0; j < 2; j++) {
                double[] c = at.clone();
                c[face] = s[face][up];
                c[k] = s[k][j];
                Vec3d v = new Vec3d(c[0], c[1], c[2]);
                if (w.getBlockState(new BlockPos(v)).getCollisionBoundingBox(w, new BlockPos(v)) != null && w.getBlockState(new BlockPos(v)).isFullCube()) { continue; }
                double d = v.distanceTo(r.hitVec) + (hit(w, v, hand) == null ? 0 : 3);
                if (d < low) { low = d; best = v; }
            }
        }
        return best;
    }

    /** One tick on the rope, before the body moves: reeling in, letting out, or only not getting longer. */
    void move(EntityLivingBase e, Vec3d hand, boolean reel, boolean down, double top) {
        Vec3d p = pivot(), to = p.subtract(hand), v = new Vec3d(e.motionX, e.motionY, e.motionZ);
        double d = Math.max(0.01, to.lengthVector());
        to = to.scale(1 / d);
        if (reel) {
            speed = Math.min(top, speed + 0.13);
            // Slower over the last bit, or he would shoot past.
            double left = used() + d - 1, want = Math.min(speed, left * 0.34), in = v.dotProduct(to);
            Vec3d side = v.subtract(to.scale(in));
            // Wound up to the claw: he hangs there quietly, under it; a rope holds nobody up from below.
            v = side.scale(left < 0.7 ? 0.6 : 0.93).add(to.scale(in < want ? Math.min(want, in + 0.32) : Math.max(want, in - 0.2))).addVector(0, left >= 0.7 ? 0.07 : to.y > 0.3 ? 0.0784 : 0, 0);
            length = Math.max(1, Math.min(length, used() + d));
        } else {
            speed = Math.max(0, speed - 0.2);
            if (down) { length = Math.min(EntityHook.RANGE + 8, length + 0.34); }
        }
        double free = Math.max(0.6, length - used());
        Vec3d next = hand.add(v).subtract(p);
        double far = next.lengthVector();
        if (far > free) {
            v = p.add(next.scale(free / far)).subtract(hand);
            double k = v.lengthVector();
            if (k > 1.9) { v = v.scale(1.9 / k); }
        }
        e.motionX = v.x; e.motionY = v.y; e.motionZ = v.z;
    }
}
