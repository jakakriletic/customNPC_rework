package noppes.npcs.rework.army;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Where ladders help: places along a wall whose foot our men can reach and from whose top they get to the goal (or the
 * enemy) much sooner than round the wall, if there is a way round at all. Looks over the edges of everything the goal can
 * be reached from; works in slices. Pure arithmetic over {@link MarchTerrain} and two {@link MarchField}s.
 */
final class SiegePlan {
    static final int LOW = 3, HIGH = 12;
    /** A ladder must save at least so much walking (tenths). */
    static final int WORTH = 200;
    /** Blocks between two ladders. */
    static final double APART = 4.2;

    static final class Spot {
        final MarchTerrain.Link link;
        final double score;
        Spot(MarchTerrain.Link link, double score) { this.link = link; this.score = score; }
        int height() { return link.ty - link.fy; }
    }

    private final MarchTerrain terrain;
    private final MarchField near, goal;
    private final List<Spot> all = new ArrayList<Spot>();
    private int chunk;

    /** @param near walking distance from our men; @param goal walking distance to the goal */
    SiegePlan(MarchTerrain terrain, MarchField near, MarchField goal) { this.terrain = terrain; this.near = near; this.goal = goal; }

    /** True when every edge was looked at. */
    boolean step(long deadline) {
        while (chunk < goal.chunks()) {
            goal.each(chunk++, this::look);
            if (System.nanoTime() >= deadline) { return chunk >= goal.chunks(); }
        }
        return true;
    }

    /** A cell somebody can walk to the goal from: is it the top of a wall? */
    private void look(int x, int y, int z, int left) {
        if (terrain.cls(x, y - 1, z) != MarchTerrain.SOLID) { return; }
        for (int d = 0; d < 4; d++) {
            int dx = MarchField.DX[d], dz = MarchField.DZ[d], ax = x + dx, az = z + dz;
            if (!open(ax, y - 2, az) || !open(ax, y - 1, az) || !open(ax, y, az) || !open(ax, y + 1, az)) { continue; }
            int fy = MarchTerrain.NONE;
            for (int h = LOW; h <= HIGH + 1; h++) {
                if (terrain.node(ax, y - h, az, false) > 0) { fy = y - h; break; }
                if (!open(ax, y - h, az)) { break; }
            }
            if (fy == MarchTerrain.NONE || y - fy > HIGH) { continue; }
            int h = y - fy, out = 1;
            // One step farther out it leans better.
            if (h >= 4 && terrain.node(ax + dx, fy, az + dz, false) > 0) {
                out = 2;
                for (int k = 1; k < h * 0.6 + 2 && out == 2; k++) { if (!open(ax + dx, fy + k, az + dz)) { out = 1; } }
            }
            int fx = x + dx * out, fz = z + dz * out, way = near.cost(fx, fy, fz);
            if (way == MarchField.INF) { continue; }
            int now = goal.cost(fx, fy, fz), by = left + MarchField.UP * h + MarchField.GRAB;
            if (now != MarchField.INF && now - by < WORTH) { continue; }
            MarchTerrain.Link l = new MarchTerrain.Link(fx, fy, fz, x, y, z);
            l.cost = MarchField.UP * h + MarchField.GRAB;
            all.add(new Spot(l, way + 0.6 * left + 14 * h + (out == 1 ? 25 : 0)));
        }
    }

    private boolean open(int x, int y, int z) { byte c = terrain.cls(x, y, z); return c == MarchTerrain.AIR || c == MarchTerrain.SLOW; }

    /** The best places, apart from each other and from ladders that stand already. */
    List<Spot> best(int count, List<MarchTerrain.Link> taken) {
        Collections.sort(all, (a, b) -> Double.compare(a.score, b.score));
        List<Spot> out = new ArrayList<Spot>();
        for (Spot s : all) {
            if (out.size() >= count) { break; }
            boolean free = true;
            for (Spot o : out) { free &= apart(s.link, o.link); }
            for (MarchTerrain.Link l : taken) { free &= apart(s.link, l); }
            if (free) { out.add(s); }
        }
        return out;
    }
    private static boolean apart(MarchTerrain.Link a, MarchTerrain.Link b) {
        return Math.abs(a.ty - b.ty) > 6 || Math.hypot(a.tx - b.tx, a.tz - b.tz) >= APART && Math.hypot(a.fx - b.fx, a.fz - b.fz) >= APART - 1;
    }
    int found() { return all.size(); }
}
