package noppes.npcs.rework.staffs.client;

import net.minecraft.util.math.Vec3d;

/** A place with three axes of its own: what is drawn in it turns, grows and moves with it. */
final class Frame {
    double x, y, z, ax = 1, ay, az, bx, by = 1, bz, cx, cy, cz = 1;

    static Frame at(double x, double y, double z) { Frame f = new Frame(); f.x = x; f.y = y; f.z = z; return f; }
    static Frame at(Vec3d v) { return at(v.x, v.y, v.z); }
    /** Its Y points along dir. */
    static Frame along(Vec3d at, Vec3d dir, double roll) {
        Frame f = at(at);
        Vec3d b = dir.lengthSquared() < 1e-10 ? new Vec3d(0, 1, 0) : dir.normalize(), a = (Math.abs(b.y) > 0.95 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0)).crossProduct(b).normalize(), c = a.crossProduct(b);
        f.ax = a.x; f.ay = a.y; f.az = a.z; f.bx = b.x; f.by = b.y; f.bz = b.z; f.cx = c.x; f.cy = c.y; f.cz = c.z;
        return roll == 0 ? f : f.turn(roll, 1);
    }
    /** Its Z looks along dir, its Y as much upwards as it can; X is to the left of who looks that way. */
    static Frame toward(Vec3d at, Vec3d dir) {
        Vec3d c = dir.lengthSquared() < 1e-10 ? new Vec3d(0, 0, 1) : dir.normalize(), a = (Math.abs(c.y) > 0.98 ? new Vec3d(0, 0, 1) : new Vec3d(0, 1, 0)).crossProduct(c).normalize(), b = c.crossProduct(a);
        Frame f = at(at);
        f.ax = a.x; f.ay = a.y; f.az = a.z; f.bx = b.x; f.by = b.y; f.bz = b.z; f.cx = c.x; f.cy = c.y; f.cz = c.z;
        return f;
    }
    Frame copy() { Frame f = at(x, y, z); f.ax = ax; f.ay = ay; f.az = az; f.bx = bx; f.by = by; f.bz = bz; f.cx = cx; f.cy = cy; f.cz = cz; return f; }
    Frame move(double a, double b, double c) { double p = px(a, b, c), q = py(a, b, c), r = pz(a, b, c); x = p; y = q; z = r; return this; }
    /** Degrees about its own X (0), Y (1) or Z (2). */
    Frame turn(double deg, int axis) {
        double r = Math.toRadians(deg), s = Math.sin(r), c = Math.cos(r);
        if (axis == 0) { double p = bx * c + cx * s, q = by * c + cy * s, o = bz * c + cz * s; cx = cx * c - bx * s; cy = cy * c - by * s; cz = cz * c - bz * s; bx = p; by = q; bz = o; }
        else if (axis == 1) { double p = ax * c - cx * s, q = ay * c - cy * s, o = az * c - cz * s; cx = cx * c + ax * s; cy = cy * c + ay * s; cz = cz * c + az * s; ax = p; ay = q; az = o; }
        else { double p = ax * c + bx * s, q = ay * c + by * s, o = az * c + bz * s; bx = bx * c - ax * s; by = by * c - ay * s; bz = bz * c - az * s; ax = p; ay = q; az = o; }
        return this;
    }
    Frame size(double s) { return size(s, s, s); }
    Frame size(double p, double q, double r) { ax *= p; ay *= p; az *= p; bx *= q; by *= q; bz *= q; cx *= r; cy *= r; cz *= r; return this; }
    double px(double a, double b, double c) { return x + ax * a + bx * b + cx * c; }
    double py(double a, double b, double c) { return y + ay * a + by * b + cy * c; }
    double pz(double a, double b, double c) { return z + az * a + bz * b + cz * c; }
    Vec3d of(double a, double b, double c) { return new Vec3d(px(a, b, c), py(a, b, c), pz(a, b, c)); }
}
