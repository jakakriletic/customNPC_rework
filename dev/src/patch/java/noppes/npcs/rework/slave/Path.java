package noppes.npcs.rework.slave;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** A search for a way over cells, a slice of it a tick. Where the ground is too steep it may put up a scaffold, which is taken away later. */
final class Path {
    interface Goal {
        boolean at(BlockPos p);
        double left(int x, int y, int z);
    }

    enum State { RUNNING, FOUND, NONE }

    /** Walking; the cell gets a scaffold and he climbs on it; a scaffold down the cliff. */
    static final byte WALK = 0, RISE = 1, SHAFT = 2;

    static final class Node implements Comparable<Node> {
        final BlockPos p;
        final byte how;
        final double g, f;
        final Node from;
        boolean done;
        Node(BlockPos p, byte how, double g, double f, Node from) { this.p = p; this.how = how; this.g = g; this.f = f; this.from = from; }
        @Override public int compareTo(Node o) { return Double.compare(f, o.f); }
        /** Hanging on a scaffold that is not there yet. */
        boolean virtual() { return how == RISE; }
    }

    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
    static final int MOST = 14000;

    private final World w;
    private final Goal goal;
    private final boolean scaffolds;
    private final int most;
    private final Long2ObjectOpenHashMap<Node> seen = new Long2ObjectOpenHashMap<Node>();
    private final PriorityQueue<Node> open = new PriorityQueue<Node>();
    State state = State.RUNNING;
    int count;
    private Node end, near;
    private final double far;
    /** Too far to be found in one go: the way leads only a good part nearer, from there he looks again. */
    boolean part;

    Path(World w, BlockPos from, Goal goal, boolean scaffolds, int most) {
        this.w = w; this.goal = goal; this.scaffolds = scaffolds; this.most = most;
        Node n = new Node(from, WALK, 0, goal.left(from.getX(), from.getY(), from.getZ()), null);
        seen.put(from.toLong(), n);
        open.add(n);
        near = n;
        far = goal.left(from.getX(), from.getY(), from.getZ());
    }

    /** Looks at up to n more cells; how many it did look at. */
    int run(int n) {
        int i = 0;
        while (state == State.RUNNING && i < n) {
            Node a = open.poll();
            if (a == null || count > most) {
                if (a != null && near != null && goal.left(near.p.getX(), near.p.getY(), near.p.getZ()) < far - 6) { end = near; part = true; state = State.FOUND; } else { state = State.NONE; }
                break;
            }
            if (a.done) { continue; }
            a.done = true;
            i++; count++;
            if (!a.virtual() && a.how == WALK && goal.left(a.p.getX(), a.p.getY(), a.p.getZ()) < goal.left(near.p.getX(), near.p.getY(), near.p.getZ())) { near = a; }
            if (!a.virtual() && goal.at(a.p)) { end = a; state = State.FOUND; break; }
            spread(a);
        }
        return i;
    }

    List<Node> way() {
        List<Node> l = new ArrayList<Node>();
        for (Node n = end; n != null; n = n.from) { l.add(n); }
        Collections.reverse(l);
        return l;
    }

    private void add(Node from, BlockPos p, byte how, double cost) {
        long k = p.toLong();
        Node was = seen.get(k);
        double g = from.g + cost;
        if (was != null && (was.done || was.g <= g)) { return; }
        Node n = new Node(p, how, g, g + goal.left(p.getX(), p.getY(), p.getZ()), from);
        if (was != null) { was.done = true; }
        seen.put(k, n);
        open.add(n);
    }

    private byte k(BlockPos p) { return Floor.kind(w, p); }

    private void spread(Node a) {
        BlockPos p = a.p;
        byte in = k(p);
        boolean virtual = a.virtual();
        double slow = in == Floor.WATER ? 2.2 : 1;
        boolean up1 = Floor.open(k(p.up(2))) || k(p.up(2)) == Floor.WATER;
        for (int i = 0; i < 8; i++) {
            int dx = SIDES[i][0], dz = SIDES[i][1];
            BlockPos b = p.add(dx, 0, dz);
            if (i > 3) {
                // Across the corner only over open, level ground.
                if (virtual || in == Floor.CLIMB || in == Floor.DOOR || k(b) == Floor.DOOR || k(b) == Floor.CLIMB) { continue; }
                if (Floor.room(w, p.add(dx, 0, 0)) && Floor.room(w, p.add(0, 0, dz)) && Floor.stands(w, b)) { add(a, b, WALK, 1.414 * slow); }
                continue;
            }
            if (Floor.stands(w, b)) { add(a, b, WALK, (k(b) == Floor.WATER ? 2.2 : 1) * slow); continue; }
            BlockPos u = b.up();
            if (up1 && Floor.stands(w, u) && (k(u) != Floor.HALF || in == Floor.HALF || in == Floor.CLIMB)) { add(a, u, WALK, 1.6 * slow); continue; }
            if (virtual || !Floor.room(w, b)) { continue; }
            BlockPos d = b;
            int deep = 0;
            boolean found = false;
            while (deep < 24) {
                d = d.down(); deep++;
                byte kd = k(d);
                if (Floor.stands(w, d)) { found = true; break; }
                if (kd != Floor.OPEN && kd != Floor.WATER && kd != Floor.CLIMB) { break; }
            }
            if (!found) { continue; }
            if (deep <= 3 || k(d) == Floor.WATER && deep < 6) { add(a, d, WALK, 1 + deep * 0.4); }
            else if (scaffolds && k(d) == Floor.OPEN && in != Floor.WATER) { add(a, d, SHAFT, 8 + deep * 3); }
        }
        BlockPos u = p.up(), d = p.down();
        if ((in == Floor.CLIMB || k(u) == Floor.CLIMB) && Floor.stands(w, u)) { add(a, u, WALK, 1.3); }
        if (k(d) == Floor.CLIMB && Floor.stands(w, d)) { add(a, d, WALK, 1.1); }
        if (scaffolds && (in == Floor.OPEN || virtual) && up1 && k(u) == Floor.OPEN && !Floor.stands(w, u)) {
            // Up along a wall, or through the air right beside one that has just ended.
            boolean wall = false;
            for (int i = 0; i < 4 && !wall; i++) { BlockPos s = p.add(SIDES[i][0], 0, SIDES[i][1]); wall = k(s) == Floor.BLOCK && k(s.up()) != Floor.BAD; }
            if (wall) { add(a, u, RISE, virtual ? 4 : 12); }
        }
    }
}
