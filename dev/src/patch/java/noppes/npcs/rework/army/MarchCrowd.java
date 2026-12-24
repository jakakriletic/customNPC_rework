package noppes.npcs.rework.army;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.Arrays;

/**
 * Who marches where in one world: positions of all marching members (rebuilt every tick) and the ground walked on a
 * moment ago. Members keep an arm's length from each other and prefer ground nobody has just used, so an army moves as
 * a broad front of single lines instead of a queue. Pure arithmetic, no Minecraft types.
 */
final class MarchCrowd {
    /** Ground stays "just walked on" for this long. */
    static final int FRESH = 80;
    private static final double CELL = 2;
    private final Long2IntOpenHashMap head = new Long2IntOpenHashMap(), walked = new Long2IntOpenHashMap();
    private double[] x = new double[64], z = new double[64];
    private int[] id = new int[64], next = new int[64];
    private int size, now;

    MarchCrowd() { head.defaultReturnValue(-1); walked.defaultReturnValue(Integer.MIN_VALUE); }

    void begin(int tick) {
        now = tick;
        head.clear();
        size = 0;
        if (tick % 400 == 0) { walked.clear(); }
    }

    private static long key(int a, int b) { return (long) a << 32 ^ b & 0xffffffffL; }

    void add(int who, double px, double pz, boolean mark) {
        if (size == x.length) {
            x = Arrays.copyOf(x, size * 2); z = Arrays.copyOf(z, size * 2);
            id = Arrays.copyOf(id, size * 2); next = Arrays.copyOf(next, size * 2);
        }
        x[size] = px; z[size] = pz; id[size] = who;
        long k = key((int) Math.floor(px / CELL), (int) Math.floor(pz / CELL));
        next[size] = head.put(k, size);
        size++;
        if (mark) { walked.put(key((int) Math.floor(px), (int) Math.floor(pz)), now << 10 | who & 1023); }
    }

    /** Somebody else walked over this block a moment ago. */
    boolean used(int who, int bx, int bz) {
        int v = walked.get(key(bx, bz));
        return v != Integer.MIN_VALUE && (v & 1023) != (who & 1023) && (now & 0x3fffff) - (v >>> 10) <= FRESH;
    }

    /**
     * Sideways push (positive = along (-uz, ux)) that keeps member {@code who} apart from the others within
     * {@code reach}. Only sideways: nobody brakes for the man in front, he goes past him.
     */
    double aside(int who, double px, double pz, double ux, double uz, double reach) {
        double push = 0;
        int cx = (int) Math.floor(px / CELL), cz = (int) Math.floor(pz / CELL);
        for (int gx = cx - 1; gx <= cx + 1; gx++) {
            for (int gz = cz - 1; gz <= cz + 1; gz++) {
                for (int i = head.get(key(gx, gz)); i >= 0; i = next[i]) {
                    if (id[i] == who) { continue; }
                    double dx = px - x[i], dz = pz - z[i], d = Math.sqrt(dx * dx + dz * dz);
                    if (d >= reach) { continue; }
                    double ahead = -(dx * ux + dz * uz), side = dx * -uz + dz * ux;
                    if (ahead < -0.4) { continue; } // he is behind: his business
                    double way = Math.abs(side) < 0.15 ? ((who ^ id[i]) & 1) == 0 && who < id[i] ? -1 : 1 : Math.signum(side);
                    push += way * (reach - d) / reach;
                }
            }
        }
        return Math.max(-1, Math.min(1, push));
    }

    int size() { return size; }
}
