package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/** Land and water round a ship that lies still, block by block: where a man walks, where he swims, and how he gets from the beach to her side and back. */
final class Shore {
    static final byte SHUT = 0, LAND = 1, WATER = 2;
    final int x0, z0, w, h;
    final byte[] kind;
    /** Where his feet are. */
    final int[] feet;

    Shore(int x0, int z0, int w, int h) { this.x0 = x0; this.z0 = z0; this.w = w; this.h = h; kind = new byte[w * h]; feet = new int[w * h]; }

    int at(int x, int z) { return x < x0 || z < z0 || x >= x0 + w || z >= z0 + h ? -1 : (z - z0) * w + x - x0; }
    int x(int i) { return x0 + i % w; }
    int z(int i) { return z0 + i / w; }
    byte kind(int x, int z) { int i = at(x, z); return i < 0 ? SHUT : kind[i]; }

    /** How far every place is from one place, and the next step towards it. */
    static final class Flood {
        final float[] cost;
        final int[] next;
        Flood(int n) { cost = new float[n]; next = new int[n]; Arrays.fill(cost, Float.MAX_VALUE); Arrays.fill(next, -1); }
        boolean reaches(int i) { return i >= 0 && cost[i] < Float.MAX_VALUE; }
    }

    Flood flood(int from) {
        final Flood f = new Flood(w * h);
        PriorityQueue<double[]> open = new PriorityQueue<double[]>(256, Comparator.comparingDouble(a -> a[0]));
        open.add(new double[] {0, from});
        f.cost[from] = 0;
        while (!open.isEmpty()) {
            double[] n = open.poll();
            int i = (int) n[1], x = x(i), z = z(i);
            if (n[0] > f.cost[i] + 1e-3) { continue; }
            for (int dx = -1; dx <= 1; dx++) { for (int dz = -1; dz <= 1; dz++) {
                int j = dx == 0 && dz == 0 ? -1 : at(x + dx, z + dz);
                if (j < 0 || !step(i, j) || dx != 0 && dz != 0 && (!step(i, at(x + dx, z)) || !step(i, at(x, z + dz)))) { continue; }
                double c = n[0] + (dx != 0 && dz != 0 ? 1.414 : 1) * (kind[j] == WATER ? 1.4 : 1);
                if (c < f.cost[j] - 1e-3) { f.cost[j] = (float) c; f.next[j] = i; open.add(new double[] {f.cost[j], j}); }
            } }
        }
        return f;
    }

    /** How much dry land hangs together there, counted up to so much. */
    int ground(int from, int most) {
        java.util.Set<Integer> seen = new java.util.HashSet<Integer>();
        java.util.ArrayDeque<Integer> open = new java.util.ArrayDeque<Integer>();
        seen.add(from);
        open.add(from);
        while (!open.isEmpty() && seen.size() < most) {
            int i = open.poll();
            for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) { int j = at(x(i) + d[0], z(i) + d[1]); if (j >= 0 && kind[j] == LAND && step(i, j) && seen.add(j)) { open.add(j); } }
        }
        return seen.size();
    }

    /** One block up or down; out of the water also onto a bank two high. */
    private boolean step(int a, int b) {
        if (b < 0 || kind[b] == SHUT || kind[a] == SHUT) { return false; }
        return Math.abs(feet[a] - feet[b]) <= (kind[a] == kind[b] ? 1 : 2);
    }

    /** The steps from there to the source, the first one where he stands. */
    List<int[]> way(Flood f, int from) {
        List<int[]> l = new ArrayList<int[]>();
        for (int i = from; i >= 0; i = f.next[i]) { l.add(new int[] {x(i), feet[i], z(i), kind[i]}); }
        return l;
    }
}
