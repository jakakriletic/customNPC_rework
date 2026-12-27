package noppes.npcs.rework.mount;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * M22.1: the way of a horse over the land. A horse is wider than a block, so it goes along the corners of the blocks and needs two by two of them free;
 * it steps up one, jumps up two if it is a good jumper, drops three and swims. It breaks and builds nothing.
 */
public final class Ride {
    public static final class Spot {
        public final int x, y, z;
        final double g, f;
        final Spot from;
        final boolean jump;
        Spot(int x, int y, int z, double g, double f, Spot from, boolean jump) { this.x = x; this.y = y; this.z = z; this.g = g; this.f = f; this.from = from; this.jump = jump; }
    }

    private static final byte NONE = 0, FREE = 1, SOLID = 2, LOW = 3, WATER = 4, BAD = 5, WALL = 6, LEAF = 7;

    /** Loaded, and with its trees and lakes already there. */
    public static boolean ready(World w, int x, int z) {
        net.minecraft.world.chunk.Chunk c = w.getChunkProvider().getLoadedChunk(x >> 4, z >> 4);
        return c != null && c.isTerrainPopulated();
    }

    private final World w;
    private final Long2ByteOpenHashMap known = new Long2ByteOpenHashMap();
    private final BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
    /** What the horse jumps. */
    private final boolean jumper;

    public Ride(World w, boolean jumper) { this.w = w; this.jumper = jumper; }

    private static long key(int x, int y, int z) { return ((long) x & 0x3FFFFFFL) << 38 | ((long) y & 0xFFFL) << 26 | (long) z & 0x3FFFFFFL; }

    private byte at(int x, int y, int z) {
        long k = key(x, y, z);
        byte b = known.get(k);
        if (b == NONE) { known.put(k, b = look(x, y, z)); }
        return b;
    }

    private byte look(int x, int y, int z) {
        p.setPos(x, y, z);
        if (y < 1 || y > 254 || !ready(w, x, z)) { return WALL; }
        IBlockState s = w.getBlockState(p);
        Material m = s.getMaterial();
        if (m == Material.AIR) { return FREE; }
        if (m == Material.WATER) { return WATER; }
        if (m == Material.LAVA || m == Material.FIRE || m == Material.CACTUS || m == Material.PORTAL || m == Material.WEB || s.getBlock() == net.minecraft.init.Blocks.MAGMA) { return BAD; }
        AxisAlignedBB b = s.getCollisionBoundingBox(w, p);
        if (b == null) { return FREE; }
        if (b.maxY <= 0.55) { return LOW; }
        return b.maxY > 1.01 ? WALL : m == Material.LEAVES ? LEAF : SOLID;
    }

    /** What it costs the horse to stand here, below 0 when it cannot. */
    private double stand(int x, int y, int z) { return stand(x - 1, x, y, z - 1, z); }

    /** Half the width of a horse and a little more. */
    private static final double HALF = 0.72;

    private double stand(int x0, int x1, int y, int z0, int z1) {
        int ground = 0, wet = 0;
        double extra = 0;
        for (int a = x0; a <= x1; a++) { for (int c = z0; c <= z1; c++) {
            byte feet = at(a, y, c), body = at(a, y + 1, c), head = at(a, y + 2, c), under = at(a, y - 1, c);
            if (feet == SOLID || feet == LEAF || feet == WALL || feet == BAD || body != FREE && body != LOW || head == SOLID || head == BAD || head == WATER || under == BAD) { return -1; }
            if (feet == WATER) { wet++; }
            else if (under == LEAF) { ground++; extra += 0.6; }
            else if (feet == LOW || under == SOLID) { ground++; if (under == SOLID && farm(a, y - 1, c)) { extra += 1; } }
        } }
        if (ground == 0 && wet < 2) { return -1; }
        return extra + (wet > 1 ? 3.5 : ground < 3 ? 0.3 : 0);
    }
    private boolean farm(int x, int y, int z) { p.setPos(x, y, z); return w.getBlockState(p).getBlock() == net.minecraft.init.Blocks.FARMLAND; }

    /** Where the horse stands when it is at this corner and about this height, or -1. */
    public int level(int x, int y, int z) {
        for (int d : new int[] {0, 1, -1, -2, -3, 2}) { if (stand(x, y + d, z) >= 0) { return y + d; } }
        return -1;
    }

    /** Room above him to step up: it lifts itself first and then goes on. */
    private boolean room(int x0, int x1, int y, int z0, int z1) {
        for (int a = x0; a <= x1; a++) { for (int c = z0; c <= z1; c++) { byte b = at(a, y + 2, c); if (b != FREE && b != LOW) { return false; } } }
        return true;
    }

    /** The feet's height after a step from y to this corner, or -1. */
    private int step(int y, int x, int z, int fx, int fz) {
        if (stand(x, y, z) >= 0) { return y; }
        if (stand(x, y + 1, z) >= 0) { return room(fx - 1, fx, y, fz - 1, fz) ? y + 1 : -1; }
        for (int i = 0; i < 4; i++) { int a = x - (i & 1), c = z - (i >> 1); byte b = at(a, y, c); if (b != FREE && b != LOW && b != WATER || at(a, y + 1, c) != FREE) { return -1; } }
        for (int d = 1; d < 4; d++) { if (stand(x, y - d, z) >= 0) { return y - d; } }
        return -1;
    }

    /** The same for a horse that is just anywhere, as wide as it is. */
    private int slide(int y, double x, double z, double fx, double fz) {
        int x0 = (int) Math.floor(x - HALF), x1 = (int) Math.floor(x + HALF), z0 = (int) Math.floor(z - HALF), z1 = (int) Math.floor(z + HALF);
        if (stand(x0, x1, y, z0, z1) >= 0) { return y; }
        if (stand(x0, x1, y + 1, z0, z1) >= 0) { return room((int) Math.floor(fx - HALF), (int) Math.floor(fx + HALF), y, (int) Math.floor(fz - HALF), (int) Math.floor(fz + HALF)) ? y + 1 : -1; }
        for (int a = x0; a <= x1; a++) { for (int c = z0; c <= z1; c++) { byte b = at(a, y, c); if (b != FREE && b != LOW && b != WATER || at(a, y + 1, c) != FREE) { return -1; } } }
        for (int d = 1; d < 4; d++) { if (stand(x0, x1, y - d, z0, z1) >= 0) { return y - d; } }
        return -1;
    }

    /** A straight ride without a jump between two places? Then the height it ends at, else -1. */
    public int straight(double x, int y, double z, double tx, double tz) {
        double dx = tx - x, dz = tz - z, d = Math.sqrt(dx * dx + dz * dz);
        for (double s = 0.4; s < d + 0.4 && y >= 0; s += 0.4) { double q = Math.min(s, d), o = s - 0.4; y = slide(y, x + dx / d * q, z + dz / d * q, x + dx / d * o, z + dz / d * o); }
        return y;
    }

    /** The corner to start from: where he stands, or the nearest one with room. */
    public BlockPos start(double x, double y, double z) {
        int cx = (int) Math.round(x), cz = (int) Math.round(z), cy = (int) Math.floor(y + 0.2);
        BlockPos best = null;
        double low = 1e9;
        for (int a = cx - 2; a <= cx + 2; a++) { for (int c = cz - 2; c <= cz + 2; c++) {
            double d = (a - x) * (a - x) + (c - z) * (c - z);
            // One he can get to from here, if there is any.
            if (d < low + 99 && d > 0.01 && straight(x, cy, z, a, c) < 0) { d += 100; }
            if (d >= low) { continue; }
            int l = level(a, cy, c);
            if (l >= 0 && Math.abs(l - cy) < 2) { low = d; best = new BlockPos(a, l, c); }
        } }
        return best;
    }

    /** How far straight on in a direction, up to most. */
    public double run(double x, int y, double z, double dx, double dz, double most) {
        for (double s = 0.7; s <= most; s += 0.7) { y = slide(y, x + dx * s, z + dz * s, x + dx * (s - 0.7), z + dz * (s - 0.7)); if (y < 0 || at((int) Math.floor(x + dx * s), y, (int) Math.floor(z + dz * s)) == WATER) { return s - 0.7; } }
        return most;
    }

    /** Everybody has his own idea of the best way: up to a third more for some patches of land. */
    int taste;
    private double whim(int x, int z) { int h = (x >> 2) * 73428767 ^ (z >> 2) * 912931 ^ taste * 31337; h ^= h >>> 13; return (h * 1540483477 >>> 24) * 0.0013; }

    /** Whether the search came to the goal, not only nearer. */
    boolean whole;
    int looked;

    /**
     * From a corner towards a place: all the way, or as near as the loaded land and the number of steps allow. Empty when it leads nowhere.
     * shun: dead ends of before, {x, z} each.
     */
    List<Spot> find(int x, int y, int z, double tx, double tz, double r, int most, List<int[]> shun) {
        whole = false;
        looked = 0;
        List<Spot> way = new ArrayList<Spot>();
        y = level(x, y, z);
        if (y < 0) { return way; }
        PriorityQueue<Spot> open = new PriorityQueue<Spot>(256, (a, b) -> Double.compare(a.f, b.f));
        Long2ObjectOpenHashMap<Spot> best = new Long2ObjectOpenHashMap<Spot>();
        Spot s = new Spot(x, y, z, 0, guess(x, z, tx, tz, shun), null, false), near = s;
        double low = s.f;
        open.add(s);
        best.put(key(x, y, z), s);
        while (!open.isEmpty() && looked < most) {
            Spot n = open.poll();
            if (best.get(key(n.x, n.y, n.z)) != n) { continue; }
            looked++;
            double h = guess(n.x, n.z, tx, tz, shun);
            if (h < low - 0.01) { low = h; near = n; }
            if ((n.x - tx) * (n.x - tx) + (n.z - tz) * (n.z - tz) <= r * r) { near = n; whole = true; break; }
            for (int i = 0; i < 8; i++) {
                int dx = i < 4 ? (i == 0 ? 1 : i == 1 ? -1 : 0) : (i & 1) == 0 ? 1 : -1, dz = i < 4 ? (i == 2 ? 1 : i == 3 ? -1 : 0) : (i & 2) == 0 ? 1 : -1;
                int a = n.x + dx, c = n.z + dz, b = step(n.y, a, c, n.x, n.z);
                if (i > 3 && (b < 0 || step(n.y, n.x + dx, n.z, n.x, n.z) < 0 || step(n.y, n.x, n.z + dz, n.x, n.z) < 0)) { continue; }
                if (b < 0) { if (jumper && i < 4) { jump(n, dx, dz, tx, tz, shun, open, best); } continue; }
                double cost = (i > 3 ? 1.414 : 1) * (1 + whim(a, c) + stand(a, b, c)) + (b > n.y ? 0.4 : (n.y - b) * 0.5);
                add(new Spot(a, b, c, n.g + cost, 0, n, false), tx, tz, shun, open, best);
            }
        }
        // The first one too: he gets onto it before he goes on.
        for (Spot q = near; q != null; q = q.from) { way.add(q); }
        Collections.reverse(way);
        return way;
    }

    /** Up onto a ledge of two blocks, or over a hedge or fence with ground behind it. */
    private void jump(Spot n, int dx, int dz, double tx, double tz, List<int[]> shun, PriorityQueue<Spot> open, Long2ObjectOpenHashMap<Spot> best) {
        if (at(n.x, n.y, n.z) == WATER) { return; }
        for (int i = 0; i < 4; i++) { if (at(n.x - (i & 1), n.y + 3, n.z - (i >> 1)) != FREE) { return; } }
        int x = n.x + dx, z = n.z + dz;
        if (stand(x, n.y + 2, z) >= 0) { add(new Spot(x, n.y + 2, z, n.g + 6, 0, n, true), tx, tz, shun, open, best); return; }
        for (int i = 0; i < 4; i++) { for (int y = 1; y < 4; y++) { byte b = at(x - (i & 1), n.y + y, z - (i >> 1)); if (y == 1 ? b == BAD : b != FREE) { return; } } }
        for (int k = 2; k < 4; k++) {
            int a = n.x + dx * k, c = n.z + dz * k;
            if (stand(a, n.y, c) >= 0) { if (k == 3) { add(new Spot(a, n.y, c, n.g + 9, 0, n, true), tx, tz, shun, open, best); return; } }
            else { for (int i = 0; i < 4; i++) { byte b = at(a - (i & 1), n.y + 1, c - (i >> 1)); if (b == SOLID || b == BAD || at(a - (i & 1), n.y + 2, c - (i >> 1)) != FREE) { return; } } }
        }
    }

    private static void add(Spot s, double tx, double tz, List<int[]> shun, PriorityQueue<Spot> open, Long2ObjectOpenHashMap<Spot> best) {
        long k = key(s.x, s.y, s.z);
        Spot o = best.get(k);
        if (o != null && o.g <= s.g + 1e-6) { return; }
        s = new Spot(s.x, s.y, s.z, s.g, s.g + 1.25 * guess(s.x, s.z, tx, tz, shun), s.from, s.jump);
        best.put(k, s);
        open.add(s);
    }

    private static double guess(int x, int z, double tx, double tz, List<int[]> shun) {
        double dx = Math.abs(x - tx), dz = Math.abs(z - tz), h = Math.max(dx, dz) + 0.414 * Math.min(dx, dz);
        for (int[] s : shun) { double q = Math.max(Math.abs(x - s[0]), Math.abs(z - s[1])); if (q < 12) { h += (12 - q) * 3; } }
        return h;
    }
}
