package noppes.npcs.rework.army;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.Iterator;

/**
 * Ground of the loaded chunks as a marching army sees it: one class per block and one walking cost per cell a man can
 * stand in. A section (16x16x16) is read from the world once and then shared by every member and every path field,
 * so looking ahead costs array reads, not world reads. No Minecraft types: {@link MarchWorld} is the source.
 */
final class MarchTerrain {
    /** Block classes. AIR, WATER, SLOW, DOOR and LADDER can be walked through; SOLID, LEAVES and HATCH (a closed wooden trapdoor) can be stood on. */
    static final byte AIR = 0, SOLID = 1, TALL = 2, WATER = 3, DANGER = 4, LEAVES = 5, SLOW = 6, DOOR = 7, LADDER = 8, HATCH = 9;
    /** Extra cost of entering a cell, in tenths of a block. */
    static final int SWIM = 22, WADE = 12, CROWN = 60, COBWEB = 15, DOORWAY = 10, NEAR_DANGER = 40, WALL = 2, EDGE = 5, RUNG = 5, HATCHWAY = 25;
    /** Deepest step down a march plans (vanilla damage starts above 3). */
    static final int DROP = 3;
    static final int NONE = Integer.MIN_VALUE;

    interface Source {
        boolean loaded(int cx, int cz);
        /** Writes 4096 classes at index y&lt;&lt;8|z&lt;&lt;4|x; false when the whole section is air (out untouched). */
        boolean section(int cx, int cy, int cz, byte[] out);
        /** One above the highest block of the column that stops light (leaves count), in a loaded chunk. */
        int height(int x, int z);
    }

    /** One chunk. Arrays are filled when first needed. */
    static final class Tile {
        final int cx, cz;
        final byte[][] cls = new byte[16][];
        /** 0 = nobody can stand here, else 1 + extra cost of entering; negative: he can only hang on a ladder here. */
        final byte[][] node = new byte[16][];
        byte[][] wide;
        int born, used;
        Tile(int cx, int cz) { this.cx = cx; this.cz = cz; }
    }

    private static final byte[] EMPTY = new byte[4096];
    private final Source source;
    private final Long2ObjectOpenHashMap<Tile> tiles = new Long2ObjectOpenHashMap<Tile>();
    private Tile last;
    private int now;

    MarchTerrain(Source source) { this.source = source; }

    /** A ladder leaned against a wall: a way between two standing cells that the blocks do not show. */
    static final class Link {
        final int fx, fy, fz, tx, ty, tz;
        /** Tenths; the men who wait at its foot count too. */
        int cost;
        Link(int fx, int fy, int fz, int tx, int ty, int tz) { this.fx = fx; this.fy = fy; this.fz = fz; this.tx = tx; this.ty = ty; this.tz = tz; }
        /** The line of a climber's feet: x, y, z at the bottom and at the top, just outside the wall. */
        double[] way() {
            double dx = Integer.signum(tx - fx), dz = Integer.signum(tz - fz);
            double off = Math.abs(tx - fx) + Math.abs(tz - fz) > 1 ? 0 : -0.2;
            return new double[] {fx + 0.5 + dx * off, fy, fz + 0.5 + dz * off, tx + 0.5 - dx * 0.83, ty, tz + 0.5 - dz * 0.83};
        }
    }
    /** Tenths that the men waiting at a ladder add to the way over it, by column. */
    private final it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap crowds = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
    int crowd(int x, int z) { return crowds.isEmpty() ? 0 : crowds.get(key(x, z)); }
    void crowd(int x, int z, int cost) { crowds.put(key(x, z), cost); }
    void noCrowds() { crowds.clear(); }
    /** There is something to climb on somewhere; without it nobody has to look for ladders on his way. */
    private boolean climbable;
    boolean climbable() { return climbable || links.length > 0; }
    /** Goes up when a leaned ladder comes or goes: ways made before that are out of date. */
    int version;
    private static final Link[] NO_LINKS = {};
    private Link[] links = NO_LINKS;
    Link[] links() { return links; }
    void link(Link l) { version++; links = java.util.Arrays.copyOf(links, links.length + 1); links[links.length - 1] = l; }
    void unlink(Link l) {
        java.util.List<Link> left = new java.util.ArrayList<Link>(java.util.Arrays.asList(links));
        if (!left.remove(l)) { return; }
        version++;
        links = left.isEmpty() ? NO_LINKS : left.toArray(new Link[left.size()]);
    }

    /** A block has changed: what was read around it is read again. */
    void changed(int x, int y, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Tile t = tiles.get(key(x + dx >> 4, z + dz >> 4));
                if (t == null) { continue; }
                if (dx == 0 && dz == 0) { t.cls[y >> 4] = null; }
                for (int cy = Math.max(0, y - 2 >> 4); cy <= Math.min(15, y + 4 >> 4); cy++) { t.node[cy] = null; if (t.wide != null) { t.wide[cy] = null; } }
            }
        }
    }

    static long key(int cx, int cz) { return ((long) cx << 32) ^ (cz & 0xffffffffL); }

    /** Server tick for ageing; drops chunks nobody asked for in a while. */
    void time(int tick) {
        now = tick;
        if (tick % 200 != 0) { return; }
        last = null;
        for (Iterator<Tile> it = tiles.values().iterator(); it.hasNext();) {
            Tile t = it.next();
            if (now - t.used > 600 || !source.loaded(t.cx, t.cz)) { it.remove(); }
        }
    }

    /** The chunk, or null when it is not loaded. */
    Tile tile(int cx, int cz) {
        Tile t = last;
        if (t != null && t.cx == cx && t.cz == cz) { return t; }
        t = tiles.get(key(cx, cz));
        if (t == null) {
            if (!source.loaded(cx, cz)) { return null; }
            t = new Tile(cx, cz);
            t.born = now;
            tiles.put(key(cx, cz), t);
        }
        t.used = now;
        last = t;
        return t;
    }

    /** Reads the chunk again next time when it is older than {@code age} ticks (blocks may have changed). */
    void refresh(int cx, int cz, int age) {
        Tile t = tiles.get(key(cx, cz));
        if (t != null && now - t.born >= age) {
            tiles.remove(key(cx, cz));
            if (last == t) { last = null; }
        }
    }

    int size() { return tiles.size(); }

    byte cls(int x, int y, int z) {
        if (y < 0) { return DANGER; }
        if (y > 255) { return AIR; }
        Tile t = tile(x >> 4, z >> 4);
        return t == null ? TALL : classes(t, y >> 4)[(y & 15) << 8 | (z & 15) << 4 | x & 15];
    }

    byte[] classes(Tile t, int cy) {
        byte[] c = t.cls[cy];
        if (c == null) {
            byte[] fresh = new byte[4096];
            c = source.section(t.cx, cy, t.cz, fresh) ? fresh : EMPTY;
            t.cls[cy] = c;
        }
        return c;
    }

    static boolean pass(byte c) { return c == AIR || c == WATER || c == SLOW || c == DOOR || c == LADDER; }

    /** 0 when a man (or, wide, a horse) cannot stand with his feet in this cell, else 1 + cost of entering it. */
    int node(int x, int y, int z, boolean wide) {
        if (y < 1 || y > 253) { return 0; }
        Tile t = tile(x >> 4, z >> 4);
        return t == null ? 0 : Math.max(0, nodes(t, y >> 4, wide)[(y & 15) << 8 | (z & 15) << 4 | x & 15]);
    }

    /** He can hold on to a ladder with his feet in this cell, but not stand in it: on the rungs, just above the last one, in a hatch over it. */
    boolean hangs(int x, int y, int z) {
        if (y < 1 || y > 253) { return false; }
        Tile t = tile(x >> 4, z >> 4);
        return t != null && nodes(t, y >> 4, false)[(y & 15) << 8 | (z & 15) << 4 | x & 15] < 0;
    }

    byte[] nodes(Tile t, int cy, boolean wide) {
        if (wide && t.wide == null) { t.wide = new byte[16][]; }
        byte[][] store = wide ? t.wide : t.node;
        byte[] n = store[cy];
        if (n == null) {
            n = wide ? wideNodes(t, cy) : manNodes(t, cy);
            store[cy] = n;
        }
        return n;
    }

    private byte[] manNodes(Tile t, int cy) {
        byte[] here = classes(t, cy), below = cy > 0 ? classes(t, cy - 1) : null, above = cy < 15 ? classes(t, cy + 1) : EMPTY;
        if (here == EMPTY && (below == EMPTY || below == null)) { return EMPTY; }
        byte[] out = new byte[4096];
        boolean any = false;
        for (int i = 0; i < 4096; i++) {
            byte f = here[i];
            if (!pass(f) && f != HATCH) { continue; }
            byte h = i < 3840 ? here[i + 256] : above[i - 3840];
            byte b = i >= 256 ? here[i - 256] : below == null ? DANGER : below[i + 3840];
            if (f == LADDER && b != SOLID && b != LEAVES && b != HATCH || (f == AIR || f == HATCH) && b == LADDER) {
                // On a ladder: his head may be under a hatch, he opens it.
                if (pass(h) || h == HATCH && f != HATCH) { out[i] = (byte) -(1 + RUNG + (f == HATCH ? HATCHWAY : 0)); any = climbable = true; }
                continue;
            }
            if (f == HATCH || !pass(h) || f == WATER && h == WATER) { continue; }
            int extra;
            if (f == WATER) { extra = b == SOLID ? WADE : SWIM; }
            else if (b == SOLID || b == HATCH) { extra = 0; }
            else if (b == LEAVES) { extra = CROWN; }
            else { continue; }
            if (f == SLOW || h == SLOW) { extra += COBWEB; }
            if (f == DOOR) { extra += DOORWAY; }
            int y = cy << 4 | i >> 8;
            extra += around((t.cx << 4) + (i & 15), y, (t.cz << 4) + (i >> 4 & 15), f == WATER);
            out[i] = (byte) Math.min(127, 1 + extra);
            any = true;
        }
        return any ? out : EMPTY;
    }

    /** Beside a wall, a drop or something that burns: a man keeps a step away from it when the way is free. */
    private int around(int x, int y, int z, boolean water) {
        int extra = 0;
        boolean danger = false;
        for (int d = 0; d < 4; d++) {
            int nx = x + MarchField.DX[d], nz = z + MarchField.DZ[d];
            byte feet = peek(nx, y, nz), under = peek(nx, y - 1, nz);
            if (feet == DANGER || under == DANGER) { danger = true; }
            if (feet == TALL || !pass(peek(nx, y + 1, nz))) { extra += WALL; }
            else if (!water && pass(feet) && under == AIR && peek(nx, y - 2, nz) == AIR && peek(nx, y - 3, nz) == AIR
                    && peek(nx, y - 4, nz) == AIR) { extra += EDGE; }
        }
        return extra + (danger ? NEAR_DANGER : 0);
    }

    /** As cls, but an unloaded neighbour is plain air: the edge of the loaded world is not a wall. */
    private byte peek(int x, int y, int z) {
        if (y < 0 || y > 255) { return AIR; }
        Tile t = tile(x >> 4, z >> 4);
        return t == null ? AIR : classes(t, y >> 4)[(y & 15) << 8 | (z & 15) << 4 | x & 15];
    }

    /** A horse is 1.4 wide and carries a rider: three high, with nothing taller than a step beside it. */
    private byte[] wideNodes(Tile t, int cy) {
        byte[] man = nodes(t, cy, false);
        if (man == EMPTY) { return EMPTY; }
        byte[] out = new byte[4096];
        for (int i = 0; i < 4096; i++) {
            if (man[i] <= 0) { continue; }
            int x = (t.cx << 4) + (i & 15), y = cy << 4 | i >> 8, z = (t.cz << 4) + (i >> 4 & 15);
            boolean fits = pass(peek(x, y + 2, z));
            for (int dx = -1; fits && dx <= 1; dx++) {
                for (int dz = -1; fits && dz <= 1; dz++) {
                    byte feet = peek(x + dx, y, z + dz);
                    fits = feet != TALL && feet != DANGER && pass(peek(x + dx, y + 1, z + dz)) && pass(peek(x + dx, y + 2, z + dz));
                }
            }
            if (fits) { out[i] = man[i]; }
        }
        return out;
    }

    /**
     * Feet height reached by a step from height {@code y} at (px, pz) into column (x, z): one up, level or at most
     * {@code drop} down, with room for the body all the way. NONE when there is no such step.
     */
    int step(int px, int y, int pz, int x, int z, int drop, boolean wide) {
        if (node(x, y, z, wide) != 0) { return y; }
        if (node(x, y + 1, z, wide) != 0) { return pass(cls(px, y + 2, pz)) ? y + 1 : NONE; }
        if (!pass(cls(x, y + 1, z)) || !pass(cls(x, y, z))) { return NONE; }
        for (int d = 1; d <= drop; d++) {
            if (node(x, y - d, z, wide) != 0) { return y - d; }
            if (!pass(cls(x, y - d, z))) { return NONE; }
        }
        return NONE;
    }

    /** The standing cell of a body whose feet are at {@code y}: its own column first, then the block that holds its edge. */
    int floor(double x, double y, double z, boolean wide) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z), by = (int) Math.floor(y + 0.05);
        for (int d = 0; d <= 4; d++) {
            if (node(bx, by - d, bz, wide) != 0) { return by - d; }
            if (d == 0 && node(bx, by + 1, bz, wide) != 0) { return by + 1; }
            if (!pass(cls(bx, by - d, bz))) { break; }
        }
        for (int d = 2; d <= 8; d++) { if (node(bx, by + d, bz, wide) != 0) { return by + d; } } // under water
        return NONE;
    }

    /** Ground (never a tree crown) of the column under the open sky, NONE when there is none or it is not loaded. */
    int surface(int x, int z, boolean wide) {
        Tile t = tile(x >> 4, z >> 4);
        if (t == null) { return NONE; }
        int top = Math.min(253, source.height(x, z) + 1);
        for (int y = top; y > Math.max(0, top - 48); y--) {
            if (node(x, y, z, wide) != 0 && cls(x, y - 1, z) != LEAVES) { return y; }
        }
        return NONE;
    }

    /** Standable height of the column nearest to the hint (never a tree crown), within {@code reach} blocks. */
    int near(int x, int hint, int z, int reach, boolean wide) {
        for (int d = 0; d <= reach; d++) {
            if (node(x, hint + d, z, wide) != 0 && cls(x, hint + d - 1, z) != LEAVES) { return hint + d; }
            if (d > 0 && node(x, hint - d, z, wide) != 0 && cls(x, hint - d - 1, z) != LEAVES) { return hint - d; }
        }
        return NONE;
    }
}
