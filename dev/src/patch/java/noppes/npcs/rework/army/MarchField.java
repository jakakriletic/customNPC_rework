package noppes.npcs.rework.army;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Walking distance to the goal from every cell around a marching army (a flow field). One search serves the whole
 * army: each member reads the way on from wherever it stands, so nobody waits for a path of its own and nobody has to
 * follow somebody else's. Built backwards from the goal in slices of a few milliseconds.
 *
 * <p>Only loaded chunks are searched. Where they end, the search starts from the edge with the straight distance that
 * is left, so an army marches towards a goal far beyond the loaded world. {@code learned} remembers what earlier
 * fields of the same order found out about chunks that are out of sight now, so a dead end is not entered twice.
 */
final class MarchField {
    static final int INF = Integer.MAX_VALUE;
    static final int[] DX = {1, -1, 0, 0, 1, 1, -1, -1}, DZ = {0, 0, 1, -1, 1, -1, 1, -1};
    /** Tenths of a block. */
    static final int STRAIGHT = 10, DIAGONAL = 14, CLIMB = 4;
    /** A block up and down a ladder, and getting onto it (one at a time). */
    static final int UP = 12, DOWN = 11, GRAB = 45;
    static final int[] DESCENT = {0, 1, 5, 12};
    /** Unknown ground is taken for a bit longer than the straight line. */
    static final double UNKNOWN = 1.15;
    /** Search on this far (tenths) past the last member, so members pushed about still have a way. */
    static final int MARGIN = 240;
    private static final int UNSET = 0xffff;

    enum Kind { GOAL, AROUND, NEAREST }

    private static final class Cells {
        final MarchTerrain.Tile tile;
        final int index;
        final char[][] dist = new char[16][];
        /** Neighbours at (dx+1)*3+(dz+1), null outside the region. */
        final Cells[] beside = new Cells[9];
        Cells(MarchTerrain.Tile tile, int index) { this.tile = tile; this.index = index; }
    }

    private final MarchTerrain terrain;
    private final boolean wide;
    private final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<Cells> region =
            new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<Cells>();
    private final List<Cells> cells = new ArrayList<Cells>();
    private final Long2IntOpenHashMap learned;
    /** One way of a band of ways: what a step costs besides the ground, and nothing outside the band. */
    private final MarchStream band;
    private final int lane;
    private final int[] members;
    /** Cells of members that the search has not reached yet. */
    private final LongOpenHashSet waiting = new LongOpenHashSet();
    final double goalX, goalZ;
    final int goalHint;
    /** Where the field really leads: the goal, or the reachable cell nearest to it. */
    int endX, endY, endZ;
    /** GOAL: led by the goal itself; AROUND: by the edge of the loaded world; NEAREST: the goal cannot be reached. */
    Kind kind;
    private boolean done, border, flood;
    private int base, limit = -1, asked, farthest, visited;
    private int margin = MARGIN, most = Integer.MAX_VALUE;
    /** The whole pocket around the seeds, however far the members are; and no second try from another end. */
    private boolean whole, plain;
    private final MarchTerrain.Link[] links;
    /** Outer chunk sides (chunk, direction) whose cells still have to be put on the heap. */
    private final List<int[]> edges = new ArrayList<int[]>();
    private long[] heap = new long[4096];
    private int heapSize;
    private Cells last;
    private double bestGap;
    private int bestNode = -1;

    /**
     * @param chunks chunks to search ({@link MarchTerrain#key}); unloaded ones are left out
     * @param members standing cells of the members as x, y, z triples
     */
    MarchField(MarchTerrain terrain, boolean wide, double goalX, int goalHint, double goalZ, LongOpenHashSet chunks,
            int[] members, Long2IntOpenHashMap learned) {
        this(terrain, wide, goalX, goalHint, goalZ, chunks, members, learned, null, 0);
        int[] goal = goalCell();
        if (goal == null) { startAround(); } else { start(Kind.GOAL, goal[0], goal[1], goal[2]); }
    }

    /** One way of a band, from its members to the given standing cell. */
    MarchField(MarchTerrain terrain, boolean wide, int[] end, LongOpenHashSet chunks, int[] members, MarchStream band, int lane) {
        this(terrain, wide, end[0] + 0.5, end[1], end[2] + 0.5, chunks, members, null, band, lane);
        start(Kind.GOAL, end[0], end[1], end[2]);
    }

    /**
     * The way to the nearest of many standing cells (x, y, z triples), from the members; without members the whole pocket
     * from which they can be reached. At most {@code most} cells.
     */
    static MarchField toNearest(MarchTerrain terrain, boolean wide, int[] ends, LongOpenHashSet chunks, int[] members, int margin, int most) {
        MarchField f = new MarchField(terrain, wide, ends[0] + 0.5, ends[1], ends[2] + 0.5, chunks, members, null, null, 0);
        f.plain = true; f.margin = margin; f.most = most; f.whole = members.length == 0;
        f.reset(Kind.GOAL);
        f.endX = ends[0]; f.endY = ends[1]; f.endZ = ends[2];
        for (int i = 0; i < ends.length; i += 3) { f.seed(f.at(ends[i], ends[i + 2]), ends[i], ends[i + 1], ends[i + 2], 0); }
        return f;
    }

    private MarchField(MarchTerrain terrain, boolean wide, double goalX, int goalHint, double goalZ, LongOpenHashSet chunks,
            int[] members, Long2IntOpenHashMap learned, MarchStream band, int lane) {
        links = wide ? new MarchTerrain.Link[0] : terrain.links();
        this.terrain = terrain; this.wide = wide; this.members = members; this.learned = learned;
        this.goalX = goalX; this.goalZ = goalZ; this.goalHint = goalHint; this.band = band; this.lane = lane;
        for (long key : chunks) {
            int cx = (int) (key >> 32), cz = (int) key;
            MarchTerrain.Tile t = terrain.tile(cx, cz);
            if (t == null || cells.size() >= 65000) { continue; }
            Cells c = new Cells(t, cells.size());
            cells.add(c);
            region.put(key, c);
        }
        for (Cells c : cells) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    c.beside[(dx + 1) * 3 + dz + 1] = region.get(MarchTerrain.key(c.tile.cx + dx, c.tile.cz + dz));
                }
            }
        }
    }

    /** The standable cell for the goal: its own column first, then rings around it; null while it is not loaded. */
    private int[] goalCell() {
        int gx = (int) Math.floor(goalX), gz = (int) Math.floor(goalZ);
        for (int reach = 6; reach <= 24; reach += 18) {
            for (int r = 0; r <= 4; r++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r || at(gx + dx, gz + dz) == null) { continue; }
                        int y = terrain.near(gx + dx, goalHint, gz + dz, reach, wide);
                        if (y != MarchTerrain.NONE) { return new int[] {gx + dx, y, gz + dz}; }
                    }
                }
            }
        }
        return null;
    }

    private Cells at(int x, int z) {
        int cx = x >> 4, cz = z >> 4;
        Cells c = last;
        if (c != null && c.tile.cx == cx && c.tile.cz == cz) { return c; }
        c = region.get(MarchTerrain.key(cx, cz));
        if (c != null) { last = c; }
        return c;
    }

    private void reset(Kind next) {
        kind = next;
        for (Cells c : cells) { Arrays.fill(c.dist, null); }
        heapSize = 0; base = 0; limit = -1; farthest = 0; border = false;
        waiting.clear();
        for (int i = 0; i < members.length; i += 3) {
            if (at(members[i], members[i + 2]) != null) { waiting.add(cell(members[i], members[i + 1], members[i + 2])); }
        }
        asked = waiting.size();
    }

    private static long cell(int x, int y, int z) { return (long) (x & 0x3ffffff) << 34 | (long) (z & 0x3ffffff) << 8 | y & 255; }

    private void start(Kind next, int x, int y, int z) {
        reset(next);
        endX = x; endY = y; endZ = z;
        seed(at(x, z), x, y, z, 0);
    }

    /** The goal is out of sight (or cut off from here): every way out of the loaded world leads towards it. */
    private void startAround() {
        reset(Kind.AROUND);
        endX = (int) Math.floor(goalX); endY = goalHint; endZ = (int) Math.floor(goalZ);
        int least = INF;
        for (Cells c : cells) {
            for (int d = 0; d < 4; d++) {
                if (c.beside[(DX[d] + 1) * 3 + DZ[d] + 1] != null) { continue; }
                edges.add(new int[] {c.index, d});
                for (int k = 0; k < 16; k += 5) { least = Math.min(least, edge(c, d, k)[2]); }
            }
        }
        base = least == INF ? 0 : Math.max(0, least - 100);
    }

    /** Cell k of an outer side of a chunk as x, z and the distance taken for the unknown ground beyond it. */
    private int[] edge(Cells c, int d, int k) {
        long out = MarchTerrain.key(c.tile.cx + DX[d], c.tile.cz + DZ[d]);
        int x = (c.tile.cx << 4) + (DX[d] > 0 ? 15 : DX[d] < 0 ? 0 : k), z = (c.tile.cz << 4) + (DZ[d] > 0 ? 15 : DZ[d] < 0 ? 0 : k);
        double left = Math.hypot(x + 0.5 - goalX, z + 0.5 - goalZ) * STRAIGHT * UNKNOWN;
        return new int[] {x, z, Math.max(learned != null && learned.containsKey(out) ? learned.get(out) : 0, (int) Math.min(1.0E8, left))};
    }

    private void seed(Cells c, int x, int y, int z, int cost) {
        if (c == null || cost >= UNSET) { return; }
        int i = (y & 15) << 8 | (z & 15) << 4 | x & 15;
        char[] d = dist(c, y >> 4);
        if (cost < d[i]) { d[i] = (char) cost; push(cost, c.index, y << 8 | (z & 15) << 4 | x & 15); }
    }

    private static final java.util.ArrayDeque<char[]> SPARE = new java.util.ArrayDeque<char[]>();

    private static char[] dist(Cells c, int cy) {
        char[] d = c.dist[cy];
        if (d == null) {
            d = SPARE.poll();
            if (d == null) { d = new char[4096]; }
            Arrays.fill(d, (char) UNSET);
            c.dist[cy] = d;
        }
        return d;
    }

    private boolean kept;
    /** Somebody else still reads it. */
    void keep() { kept = true; }

    /** Nobody reads this field any more: its memory serves the next one. Server thread only. */
    void recycle() {
        if (kept) { return; }
        for (Cells c : cells) { for (int i = 0; i < 16; i++) { if (c.dist[i] != null) { if (SPARE.size() < 600) { SPARE.push(c.dist[i]); } c.dist[i] = null; } } }
        limit = -1;
    }

    /** Works until the deadline (System.nanoTime). True when the field is ready to be used. */
    boolean step(long deadline) {
        int n = 0;
        while (!done) {
            if (!edges.isEmpty()) {
                int[] e = edges.remove(edges.size() - 1);
                Cells c = cells.get(e[0]);
                for (int k = 0; k < 16; k++) {
                    int[] s = edge(c, e[1], k);
                    int y = terrain.surface(s[0], s[1], wide);
                    if (y != MarchTerrain.NONE) { seed(c, s[0], y, s[1], Math.max(0, s[2] - base)); }
                }
                if (System.nanoTime() >= deadline) { return false; }
                continue;
            }
            if (heapSize == 0 || visited >= most || !flood && !whole && waiting.isEmpty() && limit > farthest + (band == null ? margin : MarchStream.MARGIN)) { finished(); continue; }
            if ((++n & 63) == 0 && System.nanoTime() >= deadline) { return false; }
            long top = pop();
            int cost = (int) (top >>> 32), at = (int) top;
            Cells c = cells.get(at >>> 16);
            int y = at >> 8 & 255, i = at & 0xfff;
            if (c.dist[y >> 4][i] != cost) { continue; }
            limit = Math.max(limit, cost);
            visited++;
            settle(c, y, i & 15, i >> 4 & 15, cost);
        }
        return true;
    }

    private void settle(Cells c, int y, int lx, int lz, int cost) {
        int x = (c.tile.cx << 4) + lx, z = (c.tile.cz << 4) + lz;
        if (!waiting.isEmpty() && waiting.remove(cell(x, y, z))) { farthest = Math.max(farthest, cost); }
        if (flood) {
            double gap = Math.hypot(x + 0.5 - goalX, z + 0.5 - goalZ) + 2 * Math.abs(y - goalHint);
            if (bestNode < 0 || gap < bestGap) { bestGap = gap; endX = x; endY = y; endZ = z; bestNode = 1; }
        }
        int code = node(c, lx, y, lz), enter = cost + Math.abs(code) - 1;
        if (band != null) {
            int more = band.extra(x, z, lane);
            if (more < 0) { return; }
            enter += more;
        }
        for (MarchTerrain.Link l : links) {
            if (l.tx == x && l.tz == z && l.ty == y) { seed(at(l.fx, l.fz), l.fx, l.fy, l.fz, enter + l.cost); }
            else if (l.fx == x && l.fz == z && l.fy == y) { seed(at(l.tx, l.tz), l.tx, l.ty, l.tz, enter + l.cost + 100); }
        }
        if (!wide) {
            // Up and down a ladder: this cell or the one above it is on the rungs.
            int low = y > 1 ? node(c, lx, y - 1, lz) : 0, high = y < 253 ? node(c, lx, y + 1, lz) : 0;
            boolean hatch = cls(c, lx, y, lz) == MarchTerrain.HATCH;
            if (low != 0 && (code < 0 || low < 0 && cls(c, lx, y - 1, lz) == MarchTerrain.HATCH)) { seed(c, x, y - 1, z, enter + UP + (low > 0 ? GRAB + terrain.crowd(x, z) : 0)); }
            if (high < 0 || code < 0 && high > 0 && hatch) { seed(c, x, y + 1, z, enter + DOWN + (high > 0 ? GRAB + terrain.crowd(x, z) : 0)); }
            if (code < 0) {
                for (int d = 0; d < 4 && !hatch; d++) {
                    int ux = lx + DX[d], uz = lz + DZ[d];
                    Cells u = ((ux | uz) & ~15) == 0 ? c : c.beside[((ux >> 4) + 1) * 3 + (uz >> 4) + 1];
                    if (u != null && node(u, ux & 15, y, uz & 15) > 0) { seed(u, x + DX[d], y, z + DZ[d], enter + STRAIGHT + GRAB + terrain.crowd(x, z)); }
                }
                return;
            }
        }
        boolean rises = pass(c, lx, y + 2, lz);
        for (int d = 0; d < 8; d++) {
            int ux = lx + DX[d], uz = lz + DZ[d];
            Cells u = c;
            if (((ux | uz) & ~15) != 0) {
                u = c.beside[((ux >> 4) + 1) * 3 + (uz >> 4) + 1];
                if (u == null) { border = true; continue; }
            }
            int mx = ux & 15, mz = uz & 15;
            int from = Math.max(1, y - 1), to = Math.min(253, y + MarchTerrain.DROP);
            for (int uy = from; uy <= to; uy++) {
                int there = node(u, mx, uy, mz);
                if (there == 0 || there < 0 && (d >= 4 || uy > y)) { continue; }
                int step = d < 4 ? STRAIGHT : DIAGONAL;
                if (uy < y) {
                    if (!pass(u, mx, uy + 2, mz)) { continue; }
                    step += CLIMB;
                } else if (uy > y) {
                    if (!rises || !clear(c, lx, lz, y + 2, uy + 1)) { continue; }
                    step += DESCENT[uy - y];
                }
                if (d >= 4) {
                    int top = Math.max(uy, y);
                    if (!open(c, ux, lz, top) || !open(c, lx, uz, top)) { continue; }
                }
                int total = enter + step;
                if (total >= UNSET) { continue; }
                char[] dist = dist(u, uy >> 4);
                int i = (uy & 15) << 8 | mz << 4 | mx;
                if (total < dist[i]) { dist[i] = (char) total; push(total, u.index, uy << 8 | mz << 4 | mx); }
            }
        }
    }

    private int node(Cells c, int lx, int y, int lz) {
        byte[] n = (wide ? c.tile.wide : c.tile.node) == null ? null : (wide ? c.tile.wide : c.tile.node)[y >> 4];
        if (n == null) { n = terrain.nodes(c.tile, y >> 4, wide); }
        return n[(y & 15) << 8 | lz << 4 | lx];
    }

    private byte cls(Cells c, int lx, int y, int lz) { return terrain.classes(c.tile, y >> 4)[(y & 15) << 8 | lz << 4 | lx]; }

    private boolean pass(Cells c, int lx, int y, int lz) {
        if (y > 255) { return true; }
        return MarchTerrain.pass(terrain.classes(c.tile, y >> 4)[(y & 15) << 8 | lz << 4 | lx]);
    }

    private boolean clear(Cells c, int lx, int lz, int from, int to) {
        for (int y = from; y <= to; y++) { if (!pass(c, lx, y, lz)) { return false; } }
        return true;
    }

    /** Room for a body in the column beside a diagonal step (local coordinates may lie in the next chunk). */
    private boolean open(Cells c, int lx, int lz, int y) {
        Cells u = ((lx | lz) & ~15) == 0 ? c : c.beside[((lx >> 4) + 1) * 3 + (lz >> 4) + 1];
        return u == null || pass(u, lx & 15, y, lz & 15) && pass(u, lx & 15, y + 1, lz & 15);
    }

    private void finished() {
        if (flood) {
            // The whole pocket the army stands in was walked: lead to its cell nearest the goal.
            flood = false;
            if (bestNode < 0) { done = true; return; }
            start(Kind.NEAREST, endX, endY, endZ);
            return;
        }
        if (band == null && !plain && kind == Kind.GOAL && asked > 0 && waiting.size() >= asked) {
            if (border) { startAround(); return; }
            // The goal is walled in: as near as this side gets.
            for (int i = 0; i < members.length; i += 3) {
                if (at(members[i], members[i + 2]) != null) {
                    start(Kind.NEAREST, members[i], members[i + 1], members[i + 2]);
                    flood = true; // walk the whole pocket first
                    return;
                }
            }
        }
        if (heapSize == 0) { limit = UNSET - 1; }
        done = true;
        if (learned != null) { learn(); }
        heap = null;
    }

    private void learn() {
        for (Cells c : cells) {
            int least = INF;
            for (char[] d : c.dist) {
                if (d == null) { continue; }
                for (char v : d) { if (v <= limit && v < least) { least = v; } }
            }
            long key = MarchTerrain.key(c.tile.cx, c.tile.cz);
            if (least != INF) { learned.put(key, base + least); }
        }
    }

    interface Visit { void see(int x, int y, int z, int left); }
    /** Every cell of one of its chunks that has a way, with the walking distance left. */
    void each(int chunk, Visit v) {
        Cells c = cells.get(chunk);
        int x = c.tile.cx << 4, z = c.tile.cz << 4;
        for (int cy = 0; cy < 16; cy++) {
            char[] d = c.dist[cy];
            if (d == null) { continue; }
            for (int i = 0; i < 4096; i++) { if (d[i] <= limit && d[i] != UNSET) { v.see(x | i & 15, cy << 4 | i >> 8, z | i >> 4 & 15, base + d[i]); } }
        }
    }

    boolean ready() { return done; }
    int visited() { return visited; }
    int chunks() { return cells.size(); }
    boolean covers(int x, int z) { return at(x, z) != null; }

    /** Tenths of a block of walking left from this cell; INF when unknown or cut off. */
    int cost(int x, int y, int z) {
        Cells c = at(x, z);
        if (c == null || y < 0 || y > 255) { return INF; }
        char[] d = c.dist[y >> 4];
        if (d == null) { return INF; }
        int v = d[(y & 15) << 8 | (z & 15) << 4 | x & 15];
        return v > limit || v == UNSET ? INF : base + v;
    }

    /** What {@link #cost} would be from here over open level ground. */
    double open(double x, double z) {
        double dx = Math.abs(x - endX - 0.5), dz = Math.abs(z - endZ - 0.5);
        return STRAIGHT * Math.max(dx, dz) + (DIAGONAL - STRAIGHT) * Math.min(dx, dz);
    }

    /**
     * Follows the field cell by cell from (x, y, z) for {@code n} steps into {@code out} as x, y, z triples; returns the
     * number of cells written (0 at the end of the field). Two cells above each other, or far apart ({@link MarchTerrain.Link}), are a climb.
     */
    int descend(int x, int y, int z, int n, int[] out) {
        int at = cost(x, y, z), k = 0;
        while (k < n && at != INF) {
            int bx = 0, by = 0, bz = 0, best = at;
            boolean hangs = !wide && terrain.hangs(x, y, z);
            for (int d = 0; d < 8 && !hangs; d++) {
                int nx = x + DX[d], nz = z + DZ[d];
                int ny = terrain.step(x, y, z, nx, nz, MarchTerrain.DROP, wide);
                if (ny == MarchTerrain.NONE) { continue; }
                int c = cost(nx, ny, nz);
                if (c >= best) { continue; }
                if (d >= 4) {
                    int top = Math.max(y, ny);
                    if (!MarchTerrain.pass(terrain.cls(nx, top, z)) || !MarchTerrain.pass(terrain.cls(nx, top + 1, z))
                            || !MarchTerrain.pass(terrain.cls(x, top, nz)) || !MarchTerrain.pass(terrain.cls(x, top + 1, nz))) { continue; }
                }
                best = c; bx = nx; by = ny; bz = nz;
            }
            if (!wide) {
                boolean hatch = terrain.cls(x, y, z) == MarchTerrain.HATCH;
                for (int k2 = 0; k2 < 14; k2++) {
                    int nx = x, ny = y, nz = z;
                    if (k2 == 0) { if (!terrain.hangs(x, y + 1, z) && !(hangs && hatch && terrain.node(x, y + 1, z, false) != 0)) { continue; } ny++; }
                    else if (k2 == 1) { if (!hangs && !(terrain.cls(x, y - 1, z) == MarchTerrain.HATCH && terrain.hangs(x, y - 1, z))) { continue; } ny--; }
                    else {
                        int d = k2 - 2 & 3;
                        nx += DX[d]; nz += DZ[d];
                        if (k2 >= 10) { if (hangs || terrain.cls(nx, y, nz) == MarchTerrain.HATCH || !terrain.hangs(nx, y, nz)) { continue; } }
                        else {
                            if (!hangs) { continue; }
                            if (k2 >= 6) { ny++; if (!MarchTerrain.pass(terrain.cls(x, y + 2, z))) { continue; } }
                            if (terrain.node(nx, ny, nz, false) == 0) { continue; }
                        }
                    }
                    int c = cost(nx, ny, nz);
                    if (c < best) { best = c; bx = nx; by = ny; bz = nz; }
                }
                for (MarchTerrain.Link l : links) {
                    if (l.fx == x && l.fz == z && l.fy == y && cost(l.tx, l.ty, l.tz) < best) { best = cost(bx = l.tx, by = l.ty, bz = l.tz); }
                    else if (l.tx == x && l.tz == z && l.ty == y && cost(l.fx, l.fy, l.fz) < best) { best = cost(bx = l.fx, by = l.fy, bz = l.fz); }
                }
            }
            if (best >= at) { break; }
            out[k * 3] = x = bx; out[k * 3 + 1] = y = by; out[k * 3 + 2] = z = bz;
            at = best; k++;
        }
        return k;
    }

    // ---- binary heap of cost << 32 | chunk << 16 | cell; the cell index is y<<8|z<<4|x, 16 bits

    private void push(int cost, int chunk, int cell) {
        if (heapSize == heap.length) { heap = Arrays.copyOf(heap, heapSize * 2); }
        long v = (long) cost << 32 | (long) chunk << 16 | cell;
        int i = heapSize++;
        while (i > 0) {
            int p = i - 1 >> 1;
            if (heap[p] <= v) { break; }
            heap[i] = heap[p];
            i = p;
        }
        heap[i] = v;
    }

    private long pop() {
        long top = heap[0], v = heap[--heapSize];
        int i = 0;
        while (true) {
            int c = 2 * i + 1;
            if (c >= heapSize) { break; }
            if (c + 1 < heapSize && heap[c + 1] < heap[c]) { c++; }
            if (heap[c] >= v) { break; }
            heap[i] = heap[c];
            i = c;
        }
        heap[i] = v;
        return top;
    }
}
