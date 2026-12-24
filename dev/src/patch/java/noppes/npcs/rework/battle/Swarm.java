package noppes.npcs.rework.battle;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.List;

/** Who is where: a fine grid for elbows and a coarse one for finding enemies. Built anew every tick. */
final class Swarm {
    static final double FINE = 2, COARSE = 8;
    private final Long2IntOpenHashMap fine = new Long2IntOpenHashMap(), coarse = new Long2IntOpenHashMap();
    private Body[] all = new Body[256];
    private int size;

    Swarm() { fine.defaultReturnValue(-1); coarse.defaultReturnValue(-1); }

    private static long key(int a, int b) { return (long) a << 32 ^ b & 0xffffffffL; }
    private static int cell(double v, double size) { return (int) Math.floor(v / size); }

    void build(List<? extends Body> bodies) {
        fine.clear(); coarse.clear();
        if (all.length < bodies.size()) { all = new Body[bodies.size() * 2]; }
        size = 0;
        for (Body b : bodies) {
            if (!b.alive) { continue; }
            all[size] = b;
            b.near = fine.put(key(cell(b.x, FINE), cell(b.z, FINE)), size);
            b.far = coarse.put(key(cell(b.x, COARSE), cell(b.z, COARSE)), size);
            size++;
        }
        for (int i = size; i < all.length && all[i] != null; i++) { all[i] = null; }
    }

    interface Visit { void see(Body b, double dx, double dz, double d); }

    /** Everybody within {@code r} (small) but himself. dx, dz point from him to the other. */
    void around(Body me, double x, double z, double r, Visit v) {
        int x0 = cell(x - r, FINE), x1 = cell(x + r, FINE), z0 = cell(z - r, FINE), z1 = cell(z + r, FINE);
        for (int gx = x0; gx <= x1; gx++) {
            for (int gz = z0; gz <= z1; gz++) {
                for (int i = fine.get(key(gx, gz)); i >= 0; i = all[i].near) {
                    Body b = all[i];
                    if (b == me) { continue; }
                    double dx = b.x - x, dz = b.z - z, d = dx * dx + dz * dz;
                    if (d < r * r) { v.see(b, dx, dz, Math.sqrt(d)); }
                }
            }
        }
    }

    /** Rings of coarse cells, near ones first; stops after the ring in which {@code v} said it has enough. */
    interface Search { void see(Body b, double dx, double dz, double d); boolean enough(double beyond); }

    void rings(Body me, double r, Search v) {
        int cx = cell(me.x, COARSE), cz = cell(me.z, COARSE), most = (int) Math.ceil(r / COARSE);
        for (int ring = 0; ring <= most; ring++) {
            for (int gx = cx - ring; gx <= cx + ring; gx++) {
                boolean edge = gx == cx - ring || gx == cx + ring;
                for (int gz = cz - ring; gz <= cz + ring; gz += edge ? 1 : Math.max(1, 2 * ring)) {
                    for (int i = coarse.get(key(gx, gz)); i >= 0; i = all[i].far) {
                        Body b = all[i];
                        if (b == me) { continue; }
                        double dx = b.x - me.x, dz = b.z - me.z, d = dx * dx + dz * dz;
                        if (d < r * r) { v.see(b, dx, dz, Math.sqrt(d)); }
                    }
                }
            }
            if (v.enough(ring * COARSE)) { return; }
        }
    }
}
