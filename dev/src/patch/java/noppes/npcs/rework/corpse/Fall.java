package noppes.npcs.rework.corpse;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * The way of a body that dies up in the air (28. 12. 2026, owner). The server works it out once, at death, and lets the
 * body lie at its end from the start (so it is saved where it will lie); a client that sees it fresh plays the same way
 * from the same few numbers. At a wall it loses its sideways speed and drops down along it.
 */
public final class Fall {
    static final double PULL = 0.08, DRAG = 0.98;
    /** Longest fall: more than from the top of the world to its bottom. */
    static final int MOST = 200;
    final double x, y, z, vx, vy, vz;
    /** Tick from which it falls straight down. */
    int wall = MOST;
    /** Tick at which it lies. */
    public int ticks;
    /** Where it lies. */
    public double restX, restY, restZ;
    /** It flew lying flat: it does not tip over first. */
    public boolean flat;

    Fall(double x, double y, double z, double vx, double vy, double vz) { this.x = x; this.y = y; this.z = z; this.vx = vx; this.vy = vy; this.vz = vz; }

    /** What stands in the way from a to b, or null. */
    interface Ground { RayTraceResult hit(Vec3d a, Vec3d b); }

    static Ground of(World world) {
        return (a, b) -> world.isBlockLoaded(new BlockPos(b)) ? world.rayTraceBlocks(a, b, false, true, false)
                : new RayTraceResult(RayTraceResult.Type.BLOCK, a, EnumFacing.NORTH, new BlockPos(b));
    }

    /** Works out where and when it lands; null: nowhere (the void). */
    static Fall plan(Ground ground, double x, double y, double z, double vx, double vy, double vz) {
        Fall f = new Fall(x, y, z, vx, Math.min(0.4, vy), vz);
        double px = x, py = y, pz = z, sx = vx, sy = f.vy, sz = vz;
        for (int t = 1; t <= MOST && py > -8; t++) {
            sy = (sy - PULL) * DRAG; sx *= DRAG; sz *= DRAG;
            if (t >= f.wall) { sx = sz = 0; }
            Vec3d a = new Vec3d(px, py, pz);
            RayTraceResult h = ground.hit(a, a.addVector(sx, sy, sz));
            if (h != null && h.sideHit != EnumFacing.UP && t < f.wall) {
                f.wall = t; sx = sz = 0;
                h = ground.hit(a, a.addVector(0, sy, 0));
            }
            if (h != null && sy < 0) {
                f.ticks = t; f.restX = h.hitVec.x; f.restY = h.hitVec.y; f.restZ = h.hitVec.z;
                return f;
            }
            px += sx; py += sy; pz += sz;
        }
        return null;
    }

    /** Where it is after so many ticks. */
    Vec3d at(int tick) {
        if (tick >= ticks) { return new Vec3d(restX, restY, restZ); }
        double px = x, py = y, pz = z, sx = vx, sy = vy, sz = vz;
        for (int t = 1; t <= tick; t++) {
            sy = (sy - PULL) * DRAG; sx *= DRAG; sz *= DRAG;
            if (t < wall) { px += sx; pz += sz; }
            py += sy;
        }
        return new Vec3d(px, py, pz);
    }

    /** Degrees it has turned head over heels: whole turns, so that it lands as it will lie. */
    public float turned(float tick) { return tick >= ticks ? 0 : 360F * Math.round(ticks / 26F) * tick / ticks; }

    NBTTagCompound write() {
        NBTTagCompound c = new NBTTagCompound();
        double[] d = {x, y, z, vx, vy, vz, restX, restY, restZ};
        for (int i = 0; i < d.length; i++) { c.setDouble("" + i, d[i]); }
        c.setInteger("Wall", wall); c.setInteger("Ticks", ticks); c.setBoolean("Flat", flat);
        return c;
    }

    static Fall read(NBTTagCompound c) {
        Fall f = new Fall(c.getDouble("0"), c.getDouble("1"), c.getDouble("2"), c.getDouble("3"), c.getDouble("4"), c.getDouble("5"));
        f.restX = c.getDouble("6"); f.restY = c.getDouble("7"); f.restZ = c.getDouble("8");
        f.wall = c.getInteger("Wall"); f.ticks = Math.max(0, Math.min(MOST, c.getInteger("Ticks"))); f.flat = c.getBoolean("Flat");
        return f;
    }
}
