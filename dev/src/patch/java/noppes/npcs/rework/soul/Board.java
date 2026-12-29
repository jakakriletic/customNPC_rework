package noppes.npcs.rework.soul;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import noppes.npcs.rework.slave.Foreman;

/**
 * The drawing board of an architect: blocks over a copy of the land. What is drawn later covers what was drawn before; what people have built stays
 * unless he was told that it may go. Coordinates are those of the {@link Land}.
 */
final class Board {
    static final int MOST = 90000;

    /** The door through which a script reaches the board; the only one. */
    public interface Op { Object op(String what, Object a, Object b, Object c, Object d, Object e, Object f, Object g); }

    static final class Lot { final String name, kind; int cells; final int[] box = {999, 999, 999, -999, -999, -999}; Lot(String n, String k) { name = n; kind = k; } }
    private static final class Cell { IBlockState s; Lot lot; }

    final Land land;
    private final boolean mayRemove;
    private final Map<Long, Cell> cells = new LinkedHashMap<Long, Cell>();
    private final Map<String, Lot> lots = new LinkedHashMap<String, Lot>();
    private Lot now;
    final StringBuilder said = new StringBuilder();
    /** Set while a script runs: when it has to be over. */
    volatile long stop;
    String title = "";

    Board(Land land, boolean mayRemove) { this.land = land; this.mayRemove = mayRemove; }

    static final List<String> KINDS = java.util.Arrays.asList("house", "wall", "street", "pier", "decor");
    static final class Bad extends RuntimeException { Bad(String s) { super(s); } }

    private static long key(int x, int y, int z) { return (long) (x + 512) << 20 | (long) (y + 256) << 10 | z + 512; }
    private static int kx(long k) { return (int) (k >> 20) - 512; }
    private static int ky(long k) { return (int) (k >> 10 & 1023) - 256; }
    private static int kz(long k) { return (int) (k & 1023) - 512; }

    void lot(String name, String kind) {
        String n = clean(name.isEmpty() ? "Del" : name, 40);
        Lot l = lots.get(n);
        if (l == null) { lots.put(n, l = new Lot(n, KINDS.contains(kind) ? kind : "house")); }
        now = l;
    }
    /** Small letters without their hooks, to compare names. */
    static String plain(String s) { return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(java.util.Locale.ROOT).trim(); }
    static String clean(String s, int most) { s = s.replaceAll("[\\p{Cntrl}\u00a7]", " ").trim(); return s.length() > most ? s.substring(0, most) : s; }

    void set(int x, int y, int z, IBlockState s) {
        if (!land.in(x, z)) { throw new Bad("x " + x + " z " + z + " lies outside the area (-" + land.r + ".." + land.r + ")"); }
        int wy = y + land.cy;
        if (wy < 2 || wy > 250) { throw new Bad("y " + y + " is too " + (wy < 2 ? "deep" : "high")); }
        if (now == null) { lot(title.isEmpty() ? "Stavba" : title, "house"); }
        long k = key(x, y, z);
        Cell c = cells.get(k);
        if (c == null) { if (cells.size() >= MOST) { throw new Bad("too many blocks (more than " + MOST + ")"); } cells.put(k, c = new Cell()); }
        c.s = s;
        c.lot = now;
    }
    /** Takes back what was drawn there. */
    void erase(int x, int y, int z) { cells.remove(key(x, y, z)); }
    IBlockState drawn(int x, int y, int z) { Cell c = cells.get(key(x, y, z)); return c == null ? null : c.s; }
    IBlockState at(int x, int y, int z) { IBlockState s = drawn(x, y, z); return s != null ? s : land.at(x, y, z); }
    int size() { return cells.size(); }
    void wipe() { cells.clear(); lots.clear(); now = null; }
    /** Where anything is drawn: x0 z0 x1 z1, or null. */
    int[] box() {
        if (cells.isEmpty()) { return null; }
        int[] b = {999, 999, -999, -999};
        for (long k : cells.keySet()) { b[0] = Math.min(b[0], kx(k)); b[1] = Math.min(b[1], kz(k)); b[2] = Math.max(b[2], kx(k)); b[3] = Math.max(b[3], kz(k)); }
        return b;
    }
    /** A sheet with the same drawing, so that a script that fails spoils nothing. */
    Board copy() {
        Board b = new Board(land, mayRemove);
        b.title = title; b.houses = houses;
        for (Lot l : lots.values()) { b.lots.put(l.name, new Lot(l.name, l.kind)); }
        for (Map.Entry<Long, Cell> e : cells.entrySet()) { Cell c = new Cell(); c.s = e.getValue().s; c.lot = b.lots.get(e.getValue().lot.name); b.cells.put(e.getKey(), c); }
        b.now = now == null ? null : b.lots.get(now.name);
        return b;
    }

    /** Loads a plan that is already there. */
    void load(noppes.npcs.rework.slave.Plan p) {
        for (noppes.npcs.rework.slave.Plan.Lot l : p.lots) {
            lot(l.name.replaceAll(" \\d+$", ""), l.kind);
            for (int i = l.from; i < l.to; i++) { BlockPos q = p.pos(i); if (land.in(q.getX() - land.cx, q.getZ() - land.cz)) { set(q.getX() - land.cx, q.getY() - land.cy, q.getZ() - land.cz, p.state(i)); } }
        }
    }

    // ---- what a script may ask for

    private static int i(Object o) { if (!(o instanceof Number) || Double.isNaN(((Number) o).doubleValue())) { throw new Bad("a number is missing or is not a number (" + o + ")"); } return (int) Math.floor(((Number) o).doubleValue() + 1.0E-6); }

    Object call(String what, Object a, Object b, Object c, Object d, Object e, Object f, Object g) {
        if (System.nanoTime() > stop) { throw new Bad("the script ran too long"); }
        switch (what) {
            case "set": set(i(a), i(b), i(c), Blocks12.of(String.valueOf(d))); return null;
            case "fill": {
                int x0 = Math.min(i(a), i(d)), x1 = Math.max(i(a), i(d)), y0 = Math.min(i(b), i(e)), y1 = Math.max(i(b), i(e)), z0 = Math.min(i(c), i(f)), z1 = Math.max(i(c), i(f));
                if ((long) (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1) > MOST) { throw new Bad("that box is too large"); }
                IBlockState s = Blocks12.of(String.valueOf(g));
                for (int y = y0; y <= y1; y++) { for (int x = x0; x <= x1; x++) { for (int z = z0; z <= z1; z++) { set(x, y, z, s); } } }
                return null;
            }
            case "erase": erase(i(a), i(b), i(c)); return null;
            case "limit": return land.r;
            case "g": return land.g(i(a), i(b));
            case "wet": return land.wet(i(a), i(b));
            case "tree": return land.tree(i(a), i(b)) == 2;
            case "built": return land.built(i(a), i(b));
            case "at": return name(at(i(a), i(b), i(c)));
            case "lot": lot(String.valueOf(a), String.valueOf(b)); return null;
            case "print": if (said.length() < 3000) { said.append(clean(String.valueOf(a), 400)).append('\n'); } return null;
            case "houses": { StringBuilder s = new StringBuilder("["); for (int[] h : land.houses) { if (s.length() > 1) { s.append(','); } s.append('[').append(h[0]).append(',').append(h[1]).append(',').append(h[2]).append(',').append(h[3]).append(',').append(h[4]).append(',').append(h[5]).append(']'); } return s.append(']').toString(); }
            case "size": { if (!Foreman.kinds().contains(String.valueOf(a))) { throw new Bad("no ready building '" + a + "'; there are " + Foreman.kinds()); } int[] s = Foreman.size(String.valueOf(a)); return s[0] + "," + s[1]; }
            case "ready": return ready(String.valueOf(a), String.valueOf(b), i(c), i(d), i(e), i(f), i(g));
            default: throw new Bad("unknown " + what);
        }
    }
    /** Draws a ready-made building; it needs the thread of the world. */
    interface Ready { List<Map.Entry<BlockPos, IBlockState>> get(String kind, String theme, int x, int y, int z, int turns, int seed); }
    Ready houses;
    private Object ready(String kind, String theme, int x, int y, int z, int turns, int seed) {
        if (!Foreman.kinds().contains(kind)) { throw new Bad("no ready building '" + kind + "'; there are " + Foreman.kinds()); }
        for (Map.Entry<BlockPos, IBlockState> e : houses.get(kind, theme, x, y, z, turns, seed)) { BlockPos p = e.getKey(); set(p.getX() - land.cx, p.getY() - land.cy, p.getZ() - land.cz, e.getValue()); }
        return null;
    }
    static String name(IBlockState s) { return Block.REGISTRY.getNameForObject(s.getBlock()).getResourcePath(); }

    // ---- the outcome

    private static boolean firm(IBlockState s) { return s.getMaterial().blocksMovement() && s.getMaterial() != Material.LEAVES && !(s.getBlock() instanceof net.minecraft.block.BlockLog); }

    /** Blocks that belong to somebody's house. */
    private boolean theirs(int x, int y, int z, IBlockState have) {
        if (have.getMaterial() == Material.AIR || y < land.g(x, z) - 1) { return false; }
        if (Land.manmade(have)) { return true; }
        if (!(have.getBlock() instanceof net.minecraft.block.BlockLog)) { return false; }
        for (int[] h : land.houses) { if (x >= h[0] && x <= h[2] && z >= h[1] && z <= h[3]) { return !land.leafy(x, y, z); } }
        return false;
    }

    private int kept, floating;
    private final Map<String, Integer> keptWhat = new HashMap<String, Integer>();
    private String floats = "";

    private static boolean soil(IBlockState s) { Material m = s.getMaterial(); return m == Material.AIR || m.isLiquid() || m == Material.GROUND || m == Material.GRASS || m == Material.SAND || m == Material.CLAY; }

    /** The drawing in parts of a size at which many can work side by side, in coordinates of the world. */
    List<Foreman.Part> parts() {
        kept = 0; keptWhat.clear();
        boolean changed = false;
        for (Lot l : lots.values()) { l.cells = 0; l.box[0] = l.box[1] = l.box[2] = 999; l.box[3] = l.box[4] = l.box[5] = -999; }
        Map<Lot, Map<Long, Foreman.Part>> tiles = new LinkedHashMap<Lot, Map<Long, Foreman.Part>>();
        for (Lot l : lots.values()) { tiles.put(l, new LinkedHashMap<Long, Foreman.Part>()); }
        Map<Lot, int[]> size = new HashMap<Lot, int[]>();
        for (Map.Entry<Long, Cell> e : cells.entrySet()) { grow(e.getValue().lot.box, kx(e.getKey()), ky(e.getKey()), kz(e.getKey())); }
        for (Lot l : lots.values()) { size.put(l, l.box.clone()); l.box[0] = l.box[1] = l.box[2] = 999; l.box[3] = l.box[4] = l.box[5] = -999; }
        for (Map.Entry<Long, Cell> e : cells.entrySet()) {
            int x = kx(e.getKey()), y = ky(e.getKey()), z = kz(e.getKey());
            Cell c = e.getValue();
            IBlockState have = land.at(x, y, z);
            // What stands above ground as it should stays part of the work: left out, the digging that follows would take it for something in the way.
            boolean right = have == c.s;
            // Walls of baked clay count as ground like the hills of a mesa, so the level of the ground alone does not tell.
            if (right && (soil(have) || have.getBlock() == Blocks.STONE && y <= land.g(x, z))) { continue; }
            changed |= !right;
            if (!right && !mayRemove && theirs(x, y, z, have)) { kept++; String n = name(have); keptWhat.put(n, keptWhat.containsKey(n) ? keptWhat.get(n) + 1 : 1); continue; }
            if (c.s.getBlock() == Blocks.AIR && have.getMaterial() == Material.AIR) { continue; }
            Lot l = c.lot;
            int[] b = size.get(l);
            int tile = l.kind.equals("wall") || l.kind.equals("street") || l.kind.equals("pier") ? 14 : b[3] - b[0] > 34 || b[5] - b[2] > 34 ? 24 : 9999;
            long t = (long) Math.floorDiv(x - b[0], tile) << 32 | Math.floorDiv(z - b[2], tile);
            Map<Long, Foreman.Part> m = tiles.get(l);
            Foreman.Part p = m.get(t);
            if (p == null) { m.put(t, p = new Foreman.Part(m.isEmpty() ? l.name : l.name + " " + (m.size() + 1), l.kind)); }
            p.cells.add(new java.util.AbstractMap.SimpleEntry<BlockPos, IBlockState>(new BlockPos(x + land.cx, y + land.cy, z + land.cz), c.s));
            l.cells++;
            grow(l.box, x, y, z);
        }
        List<Foreman.Part> out = new ArrayList<Foreman.Part>();
        // What stands from the version before and has no place in this one goes first.
        Foreman.Part away = null;
        int[] from = null;
        for (int[] o : land.ours) {
            IBlockState s = drawn(o[0], o[1], o[2]);
            if (s != null && s.getBlock() != Blocks.AIR) { continue; }
            if (away == null || away.cells.size() > 400 || Math.abs(o[0] - from[0]) > 14 || Math.abs(o[2] - from[2]) > 14) { from = o; out.add(away = new Foreman.Part(Soul.sl() ? "Podiranje" : "Taking down", "decor")); }
            away.cells.add(new java.util.AbstractMap.SimpleEntry<BlockPos, IBlockState>(new BlockPos(o[0] + land.cx, o[1] + land.cy, o[2] + land.cz), Blocks.AIR.getDefaultState()));
        }
        if (!changed && out.isEmpty()) { return out; }
        for (Map<Long, Foreman.Part> m : tiles.values()) { out.addAll(m.values()); }
        return out;
    }
    private static void grow(int[] b, int x, int y, int z) { b[0] = Math.min(b[0], x); b[1] = Math.min(b[1], y); b[2] = Math.min(b[2], z); b[3] = Math.max(b[3], x); b[4] = Math.max(b[4], y); b[5] = Math.max(b[5], z); }

    /** Blocks that hang in the air with nothing between them and the ground. */
    private void loose() {
        floating = 0;
        floats = "";
        Set<Long> seen = new HashSet<Long>();
        ArrayDeque<Long> q = new ArrayDeque<Long>();
        int[][] d = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (Map.Entry<Long, Cell> e : cells.entrySet()) {
            if (e.getValue().s.getBlock() == Blocks.AIR) { continue; }
            int x = kx(e.getKey()), y = ky(e.getKey()), z = kz(e.getKey());
            boolean held = y <= land.g(x, z);
            for (int[] k : d) { int a = x + k[0], b = y + k[1], c = z + k[2]; held |= !cells.containsKey(key(a, b, c)) && firm(land.at(a, b, c)); }
            if (held && seen.add(e.getKey())) { q.add(e.getKey()); }
        }
        while (!q.isEmpty()) {
            long k = q.poll();
            // Stairs of a roof and chains of a lamp hold each other by the edges too.
            for (int a = -1; a <= 1; a++) { for (int b = -1; b <= 1; b++) { for (int c = -1; c <= 1; c++) {
                if (Math.abs(a) + Math.abs(b) + Math.abs(c) > 2) { continue; }
                long n = key(kx(k) + a, ky(k) + b, kz(k) + c);
                Cell o = cells.get(n);
                if (o != null && o.s.getBlock() != Blocks.AIR && seen.add(n)) { q.add(n); }
            } } }
        }
        int told = 0;
        for (Map.Entry<Long, Cell> e : cells.entrySet()) {
            if (e.getValue().s.getBlock() == Blocks.AIR || seen.contains(e.getKey())) { continue; }
            floating++;
            if (told++ < 4) { floats += " (" + kx(e.getKey()) + " " + ky(e.getKey()) + " " + kz(e.getKey()) + " " + name(e.getValue().s) + " of " + e.getValue().lot.name + ")"; }
        }
    }

    String report() {
        loose();
        StringBuilder b = new StringBuilder();
        int n = 0;
        for (Lot l : lots.values()) { n += l.cells; }
        b.append(n).append(" blocks to place or dig in ").append(lots.size()).append(" lots:\n");
        for (Lot l : lots.values()) { b.append("  ").append(l.name).append(" [").append(l.kind).append("] ").append(l.cells).append(" blocks").append(l.cells == 0 ? "" : ", x " + l.box[0] + ".." + l.box[3] + " y " + l.box[1] + ".." + l.box[4] + " z " + l.box[2] + ".." + l.box[5]).append('\n'); }
        if (kept > 0) { b.append("NOT changed, because people have built there: ").append(kept).append(" blocks ").append(keptWhat).append(". Move your building or go round it.\n"); }
        if (floating > 0) { b.append("WARNING ").append(floating).append(" blocks hang in the air:").append(floats).append('\n'); }
        if (said.length() > 0) { b.append("Printed:\n").append(said); }
        return b.toString();
    }
}
