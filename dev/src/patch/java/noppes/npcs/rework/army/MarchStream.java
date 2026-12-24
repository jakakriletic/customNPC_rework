package noppes.npcs.rework.army;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Side by side ways for one marching army. All shortest ways to one goal run together into one line; so the army's own
 * {@link MarchField} only gives the middle of a broad band, and every few members get a field of their own inside it that
 * keeps to their part of the band and off the ground the neighbours already use. The band narrows where the ground does
 * and opens again behind it. Built in slices like the main field; until it is ready the main field leads.
 */
final class MarchStream {
    /** Members that share one way (they still keep apart from each other), and the most ways of one army. */
    static final double SHARE = 2.5;
    static final int MOST = 20;
    /** Blocks of the way that are planned ahead, room beside the outermost lane, and blocks behind the army. */
    static final int AHEAD = 170;
    static final double BESIDE = 14, BEHIND = 40;
    /** Tenths per block walked: for every block off the lane, at most, and for ground another way uses. */
    static final int OFF = 1, OFF_MOST = 9, WORN = 8;
    /** Search on this far (tenths) past the last member of a lane. */
    static final int MARGIN = 100;
    private static final byte OUT = 127;

    private final MarchTerrain terrain;
    private final MarchField main;
    private final boolean wide;
    /** Members in the order given; the way each one takes, and his place beside its middle (blocks). */
    final int[] group;
    final double[] rest;
    private final MarchField[] ways;
    private final double[] middle;
    private final int[][] feet;
    private final double[] endX, endZ;
    /** The band: blocks (in halves) across from its middle line, and ground in use, by column. */
    private int x0, z0, w, d;
    private byte[] off = new byte[0], worn = new byte[0];
    private double[] px, pz;
    private int size, at;
    private boolean painted;

    /**
     * @param feet standing cells as x, y, z triples
     * @param lane place of each member across the front (blocks, along (-frontZ, frontX))
     * @param slots x, z pairs where each member finally wants to stand
     */
    MarchStream(MarchTerrain terrain, MarchField main, boolean wide, int[] feet, final double[] lane, double[] slots) {
        this.terrain = terrain; this.main = main; this.wide = wide;
        final int n = lane.length;
        group = new int[n]; rest = new double[n];
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) { order[i] = i; }
        Arrays.sort(order, (a, b) -> Double.compare(lane[a], lane[b]));
        int k = Math.max(1, Math.min(MOST, (int) Math.round(n / SHARE)));
        ways = new MarchField[k]; middle = new double[k]; this.feet = new int[k][]; endX = new double[k]; endZ = new double[k];
        for (int g = 0; g < k; g++) {
            int from = n * g / k, to = n * (g + 1) / k;
            int[] f = this.feet[g] = new int[(to - from) * 3];
            for (int i = from; i < to; i++) {
                int m = order[i];
                group[m] = g;
                middle[g] += lane[m] / (to - from);
                endX[g] += slots[m * 2] / (to - from); endZ[g] += slots[m * 2 + 1] / (to - from);
                System.arraycopy(feet, m * 3, f, (i - from) * 3, 3);
            }
            for (int i = from; i < to; i++) { rest[order[i]] = lane[order[i]] - middle[g]; }
        }
        route(feet, order[n / 2]);
    }

    /** The way of the man in the middle, smoothed, drawn out behind the army and past the goal. */
    private void route(int[] feet, int man) {
        int[] cells = new int[AHEAD * 3];
        int n = main.descend(feet[man * 3], feet[man * 3 + 1], feet[man * 3 + 2], AHEAD, cells);
        if (n < 12) { size = 0; return; }
        double[] rx = new double[n + 1], rz = new double[n + 1];
        rx[0] = feet[man * 3] + 0.5; rz[0] = feet[man * 3 + 2] + 0.5;
        for (int i = 0; i < n; i++) { rx[i + 1] = cells[i * 3] + 0.5; rz[i + 1] = cells[i * 3 + 2] + 0.5; }
        double[] sx = new double[n + 1], sz = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            int r = Math.min(9, Math.min(i, n - i));
            for (int j = i - r; j <= i + r; j++) { sx[i] += rx[j] / (2 * r + 1); sz[i] += rz[j] / (2 * r + 1); }
        }
        int back = (int) BEHIND, past = (int) BESIDE, far = Math.min(14, n);
        size = back + n + 1 + past;
        px = new double[size]; pz = new double[size];
        double ax = sx[0] - sx[far], az = sz[0] - sz[far], al = Math.max(1.0E-3, Math.hypot(ax, az));
        double bx = sx[n] - sx[n - far], bz = sz[n] - sz[n - far], bl = Math.max(1.0E-3, Math.hypot(bx, bz));
        for (int i = 0; i < size; i++) {
            int j = i - back;
            if (j < 0) { px[i] = sx[0] - ax / al * j; pz[i] = sz[0] - az / al * j; }
            else if (j <= n) { px[i] = sx[j]; pz[i] = sz[j]; }
            else { px[i] = sx[n] + bx / bl * (j - n); pz[i] = sz[n] + bz / bl * (j - n); }
        }
        boolean goal = main.kind != MarchField.Kind.AROUND && Math.hypot(main.endX + 0.5 - rx[n], main.endZ + 0.5 - rz[n]) < 2;
        for (int g = 0; g < ways.length; g++) {
            double ex = sx[n] - bz / bl * middle[g], ez = sz[n] + bx / bl * middle[g];
            if (!goal) { endX[g] = ex; endZ[g] = ez; }
        }
    }

    /** Distance across from the middle line for every column of the band. */
    private void paint() {
        double half = BESIDE;
        for (double m : middle) { half = Math.max(half, Math.abs(m) + BESIDE); }
        half = Math.min(60, half);
        double lx = 1e9, lz = 1e9, hx = -1e9, hz = -1e9;
        for (int i = 0; i < size; i++) { lx = Math.min(lx, px[i]); hx = Math.max(hx, px[i]); lz = Math.min(lz, pz[i]); hz = Math.max(hz, pz[i]); }
        x0 = (int) Math.floor(lx - half) - 1; z0 = (int) Math.floor(lz - half) - 1;
        w = (int) Math.ceil(hx + half) + 2 - x0; d = (int) Math.ceil(hz + half) + 2 - z0;
        off = new byte[w * d]; worn = new byte[w * d];
        Arrays.fill(off, OUT);
        double nx = 0, nz = 0;
        for (int i = 0; i < size; i++) {
            int a = Math.max(0, i - 2), b = Math.min(size - 1, i + 2);
            double tx = px[b] - px[a], tz = pz[b] - pz[a], tl = Math.max(1.0E-6, Math.hypot(tx, tz));
            double mx = -tz / tl, mz = tx / tl;
            // In a bend the outside is wider than the inside: fill the fan between two cross lines.
            int fan = i == 0 ? 1 : Math.max(1, (int) Math.ceil(Math.hypot(mx - nx, mz - nz) * half / 0.6));
            for (int k = 1; k <= fan; k++) {
                double part = k / (double) fan, cx = i == 0 ? mx : nx + (mx - nx) * part, cz = i == 0 ? mz : nz + (mz - nz) * part;
                double cl = Math.max(1.0E-6, Math.hypot(cx, cz));
                double ox = i == 0 ? px[0] : px[i - 1] + (px[i] - px[i - 1]) * part, oz = i == 0 ? pz[0] : pz[i - 1] + (pz[i] - pz[i - 1]) * part;
                for (double o = -half; o <= half; o += 0.5) {
                    int c = column((int) Math.floor(ox + cx / cl * o), (int) Math.floor(oz + cz / cl * o));
                    if (c >= 0 && Math.abs(o * 2) < Math.abs(off[c])) { off[c] = (byte) Math.round(o * 2); }
                }
            }
            nx = mx; nz = mz;
        }
        // Single columns the cross lines missed.
        for (int z = 1; z < d - 1; z++) {
            for (int x = 1; x < w - 1; x++) {
                int c = z * w + x;
                if (off[c] == OUT && off[c - 1] != OUT && off[c + 1] != OUT) { off[c] = off[c - 1]; }
                else if (off[c] == OUT && off[c - w] != OUT && off[c + w] != OUT) { off[c] = off[c - w]; }
            }
        }
    }

    private int column(int x, int z) {
        x -= x0; z -= z0;
        return x < 0 || z < 0 || x >= w || z >= d ? -1 : z * w + x;
    }

    /** Extra tenths for a step over this column on the way of the given lane (half blocks); -1 outside the band. */
    int extra(int x, int z, int lane) {
        int c = column(x, z);
        if (c < 0 || off[c] == OUT) { return -1; }
        return Math.min(OFF_MOST, Math.abs(off[c] - lane) * OFF >> 1) + worn[c];
    }

    /** Works until the deadline. True when all ways are ready (or none can be made). */
    boolean step(long deadline) {
        if (size == 0) { return true; }
        if (!painted) { paint(); painted = true; if (System.nanoTime() >= deadline) { return false; } }
        while (at < ways.length) {
            // From the middle outwards: the inner ways are the shortest, the outer ones make room.
            int k = ways.length, g = k / 2 + (at % 2 == 0 ? at / 2 : -(at + 1) / 2);
            if (g >= k) { g = k - 1; }
            if (ways[g] == null) {
                int[] end = end(g);
                if (end == null) { ways[g] = main; at++; continue; }
                LongOpenHashSet chunks = new LongOpenHashSet();
                for (int x = x0 >> 4; x <= x0 + w >> 4; x++) {
                    for (int z = z0 >> 4; z <= z0 + d >> 4; z++) { if (main.covers(x << 4, z << 4)) { chunks.add(MarchTerrain.key(x, z)); } }
                }
                ways[g] = new MarchField(terrain, wide, end, chunks, feet[g], this, (int) Math.round(middle[g] * 2));
            }
            if (!ways[g].step(deadline)) { return false; }
            wear(ways[g], feet[g]);
            at++;
        }
        return true;
    }

    /** Standing cell nearest to the end of a way that belongs to the ground around it. */
    private int[] end(int g) {
        int gx = (int) Math.floor(endX[g]), gz = (int) Math.floor(endZ[g]);
        int[] best = null;
        double least = Double.MAX_VALUE;
        int hint = hint(gx, gz);
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                int y = terrain.near(gx + dx, hint, gz + dz, 12, wide);
                if (y == MarchTerrain.NONE) { continue; }
                int c = main.cost(gx + dx, y, gz + dz);
                if (c == MarchField.INF) { continue; }
                double v = c * 0.1 + 1.5 * Math.hypot(dx, dz);
                if (v < least) { least = v; best = new int[] {gx + dx, y, gz + dz}; }
            }
        }
        return best;
    }

    private int hint(int x, int z) {
        int y = terrain.surface(x, z, wide);
        return main.kind != MarchField.Kind.AROUND && Math.hypot(x - main.endX, z - main.endZ) < 40 ? main.endY : y == MarchTerrain.NONE ? main.endY : y;
    }

    /** Marks the ground this way uses, so the next ones run beside it. */
    private void wear(MarchField f, int[] at) {
        int[] cells = new int[(AHEAD + 60) * 3];
        int m = at.length / 6 * 3, n = f.descend(at[m], at[m + 1], at[m + 2], AHEAD + 60, cells);
        for (int i = 0; i < n; i++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int c = column(cells[i * 3] + dx, cells[i * 3 + 2] + dz);
                    if (c >= 0) { worn[c] = (byte) Math.min(20, worn[c] + (dx == 0 && dz == 0 ? WORN - 2 : 1)); }
                }
            }
        }
    }

    /** The way of member {@code i} (index as given), or null when there is none of his own. */
    MarchField way(int i) { MarchField f = ways[group[i]]; return f == main ? null : f; }

    int count() { return ways.length; }
    int visited() { int n = 0; for (MarchField f : ways) { if (f != null && f != main) { n += f.visited(); } } return n; }
}
