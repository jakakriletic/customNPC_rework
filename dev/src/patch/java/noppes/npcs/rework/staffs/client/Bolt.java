package noppes.npcs.rework.staffs.client;

import net.minecraft.util.math.Vec3d;

/** Lightning: a crooked way that is another one every two ticks. */
final class Bolt {
    private Bolt() { }

    static Vec3d[] way(Vec3d a, Vec3d b, int seed, double wild) {
        double l = a.distanceTo(b);
        int n = (int) Math.max(2, Math.min(34, l * 2.1));
        Vec3d[] p = new Vec3d[n + 1];
        Frame f = Frame.along(a, b.subtract(a), 0);
        double amp = wild * Math.min(1.1, 0.12 + l * 0.05);
        for (int i = 0; i <= n; i++) {
            double k = (double) i / n, hold = Math.min(1, Math.min(k, 1 - k) * 5);
            // A broad bend and small corners.
            double u = (Math.sin(k * 5 + Show.noise(seed) * 6) * 0.45 + Show.noise(seed + i * 7, -1, 1)) * amp * hold, v = (Math.cos(k * 4 + Show.noise(seed + 3) * 6) * 0.45 + Show.noise(seed + i * 13 + 5, -1, 1)) * amp * hold;
            p[i] = i == 0 ? a : i == n ? b : f.of(u, k * l, v);
        }
        return p;
    }
    static void draw(Paint p, Vec3d[] w, double r, int core, int rim, double strong) {
        if (strong <= 0.02) { return; }
        p.skin(Paint.WHITE); p.relief = 0.15F;
        for (int i = 0; i + 1 < w.length; i++) {
            // Close to the eye it is as thin as farther away.
            double k = r * (0.75 + 0.5 * Show.noise(i * 31 + w.length)) * Math.max(0.10, Math.min(1, (p.eye.distanceTo(w[i]) + p.eye.distanceTo(w[i + 1])) / 9));
            // Seen along its length a piece would be a slab.
            Vec3d d = w[i + 1].subtract(w[i]).normalize(), to = w[i].subtract(p.eye).normalize();
            k *= Math.max(0.3, Math.min(1, 1.35 * d.crossProduct(to).lengthVector()));
            if (strong > 0.45) { p.rod(Paint.BODY, w[i], w[i + 1], k, k, core, 1, Paint.FULL); }
            p.rod(Paint.INK, w[i], w[i + 1], k * 2.1, k * 2.1, rim, (float) (0.42 * strong), Paint.FULL);
            p.rod(Paint.GLOW, w[i], w[i + 1], k * 5, k * 5, rim, (float) (0.10 * strong), Paint.FULL);
        }
        p.relief = 1;
    }
    /** The whole of it: the way and what splits off. */
    static void strike(Paint p, Vec3d a, Vec3d b, int seed, double r, int core, int rim, double strong) {
        Vec3d[] w = way(a, b, seed, 1);
        draw(p, w, r, core, rim, strong);
        double l = a.distanceTo(b);
        for (int i = 0; i < Math.min(6, l * 0.5); i++) {
            int at = 1 + (int) (Show.noise(seed + i * 17) * (w.length - 2));
            Vec3d d = b.subtract(a).normalize().add(new Vec3d(Show.noise(seed + i * 5 + 1, -1, 1), Show.noise(seed + i * 5 + 2, -1, 0.7), Show.noise(seed + i * 5 + 3, -1, 1))).normalize().scale(Math.min(l * 0.3, Show.noise(seed + i * 9, 0.6, 2.1)));
            draw(p, way(w[at], w[at].add(d), seed + 100 + i, 0.8), r * 0.5, core, rim, strong * 0.8);
        }
    }
}
