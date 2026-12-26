package noppes.npcs.rework.guns;

import java.util.Random;

import net.minecraft.util.math.Vec3d;

/** Where the pellets of a shot go: the same numbers on the server that hits with them and on the client that draws them. */
public final class GunMath {
    private GunMath() { }

    public static Vec3d look(float yaw, float pitch) {
        double y = Math.toRadians(-yaw) - Math.PI, p = Math.toRadians(-pitch), c = -Math.cos(p);
        return new Vec3d(Math.sin(y) * c, Math.sin(p), Math.cos(y) * c);
    }

    /** Evenly over a cone of that many degrees. */
    public static Vec3d[] spread(Vec3d dir, float degrees, int seed, int n) {
        Vec3d[] out = new Vec3d[n];
        Random r = new Random(seed * 341873128712L);
        Vec3d side = Math.abs(dir.y) > 0.99 ? new Vec3d(1, 0, 0) : dir.crossProduct(new Vec3d(0, 1, 0)).normalize(), up = side.crossProduct(dir);
        for (int i = 0; i < n; i++) {
            // Pellets share out the circle between them, so that no pattern is all on one side.
            double a = (i + r.nextDouble()) * 2 * Math.PI / n * (n > 1 ? 2.399963 / (2 * Math.PI / n) : 1), d = Math.tan(Math.toRadians(degrees)) * Math.sqrt(n > 1 ? (i + r.nextDouble()) / n : r.nextDouble());
            out[i] = dir.add(side.scale(Math.cos(a) * d)).add(up.scale(Math.sin(a) * d)).normalize();
        }
        return out;
    }

    /** What an explosion does that far from its middle. */
    public static float blast(double distance, float radius) { return distance >= radius ? 0 : distance < radius * 0.2 ? 1 : (float) (1 - 0.85 * (distance - radius * 0.2) / (radius * 0.8)); }

    /** Rounds as a gun counts them: how many it lacks, how many are loose in the pocket, how many one item holds. Answers {rounds put in, items used, loose rounds after}. */
    public static int[] load(int lacks, int loose, int per, int items) {
        int in = Math.min(lacks, loose + per * items), use = Math.max(0, (in - loose + per - 1) / per);
        return new int[] {in, use, loose + use * per - in};
    }
}
