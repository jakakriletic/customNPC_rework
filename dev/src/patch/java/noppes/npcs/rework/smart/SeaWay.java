package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/** The way of a ship over the sea, and of men over land, in cells of eight blocks. Knows nothing of the world but what a {@link Chart} tells it. */
final class SeaWay {
    private SeaWay() { }

    static final int CELL = 8;

    /** What a cell costs; below 0 = nobody gets through. */
    interface Chart { double cost(int cx, int cz); }

    static int cell(double v) { return (int) Math.floor(v / CELL); }
    static double mid(int c) { return c * CELL + CELL / 2.0; }
    private static long key(int x, int z) { return (long) x << 32 | z & 0xFFFFFFFFL; }

    private static final class Node {
        final int x, z;
        final double cost, rank;
        final Node from;
        Node(int x, int z, double cost, double rank, Node from) { this.x = x; this.z = z; this.cost = cost; this.rank = rank; this.from = from; }
    }

    /** Cells from start to end, or as near to the end as one can get within so many cells; never empty. */
    static List<int[]> find(Chart c, int sx, int sz, int ex, int ez, int most) {
        PriorityQueue<Node> open = new PriorityQueue<Node>(256, Comparator.comparingDouble(n -> n.rank));
        Map<Long, Boolean> shut = new HashMap<Long, Boolean>();
        Node best = new Node(sx, sz, 0, far(sx, sz, ex, ez), null);
        double low = best.rank;
        open.add(best);
        while (!open.isEmpty() && shut.size() < most) {
            Node n = open.poll();
            if (shut.put(key(n.x, n.z), true) != null) { continue; }
            double h = far(n.x, n.z, ex, ez);
            if (h < low - 0.01) { low = h; best = n; }
            if (h < 0.5) { break; }
            for (int dx = -1; dx <= 1; dx++) { for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0 || shut.containsKey(key(n.x + dx, n.z + dz))) { continue; }
                double k = c.cost(n.x + dx, n.z + dz);
                if (k < 0 || dx != 0 && dz != 0 && (c.cost(n.x + dx, n.z) < 0 || c.cost(n.x, n.z + dz) < 0)) { continue; }
                double g = n.cost + k * (dx != 0 && dz != 0 ? 1.414 : 1);
                open.add(new Node(n.x + dx, n.z + dz, g, g + far(n.x + dx, n.z + dz, ex, ez), n));
            } }
        }
        List<int[]> l = new ArrayList<int[]>();
        for (Node n = best; n != null; n = n.from) { l.add(0, new int[] {n.x, n.z}); }
        return l;
    }

    private static double far(int x, int z, int ex, int ez) { return Math.hypot(x - ex, z - ez); }

    /** Only the corners: a straight course wherever nothing dearer than open water lies in it. */
    static List<int[]> straight(Chart c, List<int[]> way) {
        List<int[]> l = new ArrayList<int[]>();
        int i = 0;
        l.add(way.get(0));
        while (i < way.size() - 1) {
            int j = way.size() - 1;
            while (j > i + 1 && !clear(c, way.get(i), way.get(j))) { j--; }
            l.add(way.get(j));
            i = j;
        }
        return l;
    }

    static boolean clear(Chart c, int[] a, int[] b) {
        int n = Math.max(1, (int) Math.ceil(Math.hypot(a[0] - b[0], a[1] - b[1]) * 3));
        for (int i = 0; i <= n; i++) {
            double k = c.cost((int) Math.round(a[0] + (b[0] - a[0]) * (double) i / n), (int) Math.round(a[1] + (b[1] - a[1]) * (double) i / n));
            if (k < 0 || k > 1.5) { return false; }
        }
        return true;
    }

    /** The longest stretch of a way, in blocks, on cells of this kind. */
    static double longest(Chart kind, List<int[]> way) {
        double top = 0, run = 0;
        for (int i = 1; i < way.size(); i++) {
            int[] a = way.get(i - 1), b = way.get(i);
            run = kind.cost(b[0], b[1]) > 0 ? run + Math.hypot(a[0] - b[0], a[1] - b[1]) * CELL : 0;
            top = Math.max(top, run);
        }
        return top;
    }

    /** The wheel that brings the bow onto the course and takes the swing off in time: error in degrees, + = to starboard. */
    static double wheel(double error, double rate, double most) {
        double want = error / 12;
        if (most > 0) { want = Math.max(-most * 0.6, Math.min(most * 0.6, want)); }
        return Math.max(-1, Math.min(1, want - rate));
    }
}
