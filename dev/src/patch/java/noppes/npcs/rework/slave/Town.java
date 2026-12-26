package noppes.npcs.rework.slave;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Random;

import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Plans a whole settlement for the land that is there: the harbour front where the water is deep, a square, streets that follow the slope,
 * houses with their doors to the street, lamps, gardens, fields and boats. Everything is computed in local coordinates: the sea, or the way in,
 * lies to local north.
 */
final class Town {
    enum Kind { HARBOUR, VILLAGE, FORT, HAMLET }

    /** What was asked for. */
    static final class Wish {
        Kind kind = Kind.VILLAGE;
        Style.Theme theme;
        /** 1 a handful of houses, 2 a small town, 3 a town. */
        int size = 2;
        long seed = System.nanoTime() & 0xFFFFFF;
        String name = "";
        /** Buildings asked for by name, on top of the usual ones or, with only, instead of them. */
        final List<String> extra = new ArrayList<String>();
        int houses;
        Boolean walls, market, boats, lamps, gardens, lighthouse;

        private static byte b(Boolean x) { return (byte) (x == null ? 0 : x ? 1 : 2); }
        private static Boolean b(byte x) { return x == 0 ? null : (Boolean) (x == 1); }
        net.minecraft.nbt.NBTTagCompound write() {
            net.minecraft.nbt.NBTTagCompound c = new net.minecraft.nbt.NBTTagCompound();
            c.setString("Kind", kind.name()); c.setString("Theme", theme == null ? "" : theme.name()); c.setInteger("Size", size); c.setLong("Seed", seed); c.setString("Name", name); c.setInteger("Houses", houses); c.setString("Extra", String.join(",", extra));
            c.setByteArray("Flags", new byte[] {b(walls), b(market), b(boats), b(lamps), b(gardens), b(lighthouse)});
            return c;
        }
        static Wish read(net.minecraft.nbt.NBTTagCompound c) {
            Wish q = new Wish();
            try { q.kind = Kind.valueOf(c.getString("Kind")); } catch (IllegalArgumentException bad) { /* the usual one */ }
            try { q.theme = c.getString("Theme").isEmpty() ? null : Style.Theme.valueOf(c.getString("Theme")); } catch (IllegalArgumentException bad) { /* by the climate */ }
            q.size = c.getInteger("Size"); q.seed = c.getLong("Seed"); q.name = c.getString("Name"); q.houses = c.getInteger("Houses");
            for (String s : c.getString("Extra").split(",")) { if (Arrays.asList(KINDS).contains(s)) { q.extra.add(s); } }
            byte[] f = c.getByteArray("Flags");
            if (f.length == 6) { q.walls = b(f[0]); q.market = b(f[1]); q.boats = b(f[2]); q.lamps = b(f[3]); q.gardens = b(f[4]); q.lighthouse = b(f[5]); }
            return q;
        }
    }

    private final World w;
    private final Wish q;
    private final Random r;
    private final Canvas c = new Canvas();
    private int R, N;
    private Frame f;
    private int turns;
    private int[][] h;
    private boolean[][] wet, sea, firm;
    /** 0 free, 1 street, 2 building, 3 decoration, 4 on the water. */
    private byte[][] occ;
    private int[][] road;
    private final List<String> done = new ArrayList<String>();
    private final List<int[]> streets = new ArrayList<int[]>();
    private int houses, target, fronts, water;
    String note = "";

    private Town(World w, Wish q) { this.w = w; this.q = q; this.r = new Random(q.seed); }

    static final String[] KINDS = {"cottage", "townhouse", "tavern", "warehouse", "smithy", "chapel", "lighthouse", "watchtower", "windmill", "barn", "hall", "stall", "well", "fountain", "field", "garden"};

    /** {width, depth} */
    static int[] size(String kind) {
        switch (kind) {
            case "tavern": return new int[] {13, 10};
            case "warehouse": return new int[] {9, 12};
            case "smithy": return new int[] {11, 8};
            case "chapel": return new int[] {9, 15};
            case "lighthouse": return new int[] {9, 9};
            case "watchtower": return new int[] {5, 5};
            case "windmill": return new int[] {9, 9};
            case "barn": return new int[] {9, 10};
            case "hall": return new int[] {13, 10};
            case "stall": return new int[] {5, 4};
            case "field": return new int[] {11, 9};
            case "garden": return new int[] {6, 5};
            default: return new int[] {7, 7};
        }
    }

    static void draw(String kind, Frame g, Style s, Random r, int a, int b, int floors) {
        switch (kind) {
            case "tavern": Houses.tavern(g, s, r); break;
            case "warehouse": Houses.warehouse(g, s, r); break;
            case "smithy": Houses.smithy(g, s, r); break;
            case "chapel": Houses.chapel(g, s, r); break;
            case "lighthouse": Houses.lighthouse(g, s, r); break;
            case "watchtower": Houses.watchtower(g, s, r); break;
            case "windmill": Houses.windmill(g, s, r); break;
            case "barn": Houses.barn(g, s, r); break;
            case "hall": Houses.hall(g, s, r); break;
            case "stall": Houses.stall(g, s, r); break;
            case "well": Houses.well(g, s); break;
            case "fountain": Houses.fountain(g, s); break;
            case "field": Houses.field(g, s, r, a, b); break;
            case "garden": Houses.garden(g, s, r, a, b); break;
            default: Houses.house(g, s, r, a, b, floors, kind.equals("townhouse") && floors > 1 && !s.flat);
        }
    }

    static String title(String kind) {
        switch (kind) {
            case "cottage": return Slaves.t("Hiška", "Cottage");
            case "townhouse": return Slaves.t("Meščanska hiša", "Townhouse");
            case "tavern": return Slaves.t("Gostilna", "Tavern");
            case "warehouse": return Slaves.t("Skladišče", "Warehouse");
            case "smithy": return Slaves.t("Kovačnica", "Smithy");
            case "chapel": return Slaves.t("Kapela", "Chapel");
            case "lighthouse": return Slaves.t("Svetilnik", "Lighthouse");
            case "watchtower": return Slaves.t("Stražni stolp", "Watchtower");
            case "windmill": return Slaves.t("Mlin na veter", "Windmill");
            case "barn": return Slaves.t("Hlev", "Barn");
            case "hall": return Slaves.t("Mestna hiša", "Town hall");
            case "stall": return Slaves.t("Stojnica", "Market stall");
            case "well": return Slaves.t("Vodnjak", "Well");
            case "fountain": return Slaves.t("Fontana", "Fountain");
            case "field": return Slaves.t("Njiva", "Field");
            case "garden": return Slaves.t("Vrt", "Garden");
            default: return kind;
        }
    }

    // ---- the whole

    /** A plan for the land around a place, or null with the reason in the out list. */
    static Plan make(World w, BlockPos middle, Wish q, List<String> out) {
        Town t = new Town(w, q);
        Plan p = t.run(middle);
        if (!t.note.isEmpty()) { out.add(t.note); }
        return p;
    }

    private Plan run(BlockPos m) {
        int s = q.size < 1 ? 1 : Math.min(3, q.size);
        R = s == 1 ? 34 : s == 2 ? 50 : 72;
        target = q.houses > 0 ? Math.min(80, q.houses) : s == 1 ? 6 : s == 2 ? 14 : 30;
        if (q.kind == Kind.HAMLET) { target = Math.min(target, 7); }
        if (q.theme == null) { q.theme = climate(m); }
        N = 2 * R + 1;
        if (q.kind == Kind.HARBOUR) {
            survey(m, 0);
            int[] a = anchorage();
            if (a == null) { note = Slaves.t("Tu ni obale z dovolj odprto vodo, zato je načrt vas.", "There is no shore with open water here, so the plan is a village."); q.kind = Kind.VILLAGE; }
            else {
                BlockPos shore = f.p(a[0], 0, a[1]);
                turns = a[2];
                // The sea is to the north now, and most of the land in the south.
                BlockPos in = new BlockPos(0, 0, R - 26).rotate(net.minecraft.util.Rotation.values()[turns]);
                survey(new BlockPos(shore.getX() + in.getX(), 0, shore.getZ() + in.getZ()), turns);
                harbour();
            }
        }
        if (q.kind != Kind.HARBOUR) { survey(m, r.nextInt(4)); village(); }
        if (c.empty()) { note = Slaves.t("Na tem terenu ni prostora za načrt.", "There is no room for a plan on this land."); return null; }
        return c.plan(q.name.isEmpty() ? name() : q.name, w);
    }

    private Style.Theme climate(BlockPos m) {
        net.minecraft.world.biome.Biome b = w.getBiome(m);
        float t = b.getTemperature(m);
        if (q.kind == Kind.HARBOUR && t > 0.2F && t < 1.1F) { return Style.Theme.HARBOUR; }
        return t <= 0.25F ? Style.Theme.NORDIC : t >= 1.5F ? Style.Theme.DESERT : t >= 0.9F ? Style.Theme.SOUTH : Style.Theme.VILLAGE;
    }

    private String name() {
        String[] sea = {"Galebov zaliv", "Stara luka", "Solni rt", "Tihi zaliv", "Sidrišče", "Bela obala", "Ribiški pristan", "Koralni zaliv"}, land = {"Bistri dol", "Zeleni log", "Kamniti brod", "Lipovec", "Javorje", "Medvedji gaj", "Sončni griček", "Stari mlin"}, seaEn = {"Gull Bay", "Old Harbour", "Salt Point", "Quiet Cove", "Anchor's Rest", "White Shore", "Fishers' Haven", "Coral Bay"}, landEn = {"Clearwater Dale", "Greenwood", "Stoneford", "Linden", "Maplestead", "Bear Grove", "Sunny Hill", "Old Mill"};
        String[] a = q.kind == Kind.HARBOUR ? Slaves.en() ? seaEn : sea : Slaves.en() ? landEn : land;
        return a[r.nextInt(a.length)];
    }

    // ---- the land

    private boolean in(int x, int z) { return x >= -R && x <= R && z >= -R && z <= R; }
    private int h(int x, int z) { return h[x + R][z + R]; }
    private boolean wet(int x, int z) { return wet[x + R][z + R]; }
    private boolean sea(int x, int z) { return in(x, z) && sea[x + R][z + R]; }
    private byte occ(int x, int z) { return occ[x + R][z + R]; }
    private void occ(int x, int z, int v) { if (in(x, z)) { occ[x + R][z + R] = (byte) v; } }

    private void survey(BlockPos m, int turns) {
        this.turns = turns;
        f = new Frame(c, w, new BlockPos(m.getX(), 0, m.getZ()), turns);
        h = new int[N][N]; wet = new boolean[N][N]; sea = new boolean[N][N]; firm = new boolean[N][N]; occ = new byte[N][N]; road = new int[N][N];
        for (int x = -R; x <= R; x++) { for (int z = -R; z <= R; z++) {
            BlockPos p = f.p(x, 0, z);
            w.getChunkFromBlockCoords(p);
            int y = Floor.ground(w, p.getX(), p.getZ());
            h[x + R][z + R] = y;
            IBlockState s = w.getBlockState(new BlockPos(p.getX(), y - 1, p.getZ()));
            wet[x + R][z + R] = s.getMaterial().isLiquid();
            firm[x + R][z + R] = Mine.natural(s) && y > 2 || s.getMaterial().isLiquid();
        } }
        // Only wide water is the sea.
        boolean[][] seen = new boolean[N][N];
        for (int x = 0; x < N; x++) { for (int z = 0; z < N; z++) {
            if (!wet[x][z] || seen[x][z]) { continue; }
            List<int[]> all = new ArrayList<int[]>();
            ArrayDeque<int[]> open = new ArrayDeque<int[]>();
            open.add(new int[] {x, z}); seen[x][z] = true;
            while (!open.isEmpty()) {
                int[] a = open.poll();
                all.add(a);
                for (int[] d : D4) { int u = a[0] + d[0], v = a[1] + d[1]; if (u >= 0 && v >= 0 && u < N && v < N && wet[u][v] && !seen[u][v]) { seen[u][v] = true; open.add(new int[] {u, v}); } }
            }
            if (all.size() > 220) { for (int[] a : all) { sea[a[0]][a[1]] = true; } }
        } }
    }
    private static final int[][] D4 = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};

    /** {x, z, turns}: where a pier goes out, with open water before it and land that is not too steep behind. */
    private int[] anchorage() {
        int[] best = null;
        double low = Double.MAX_VALUE;
        for (int x = -R + 3; x <= R - 3; x++) { for (int z = -R + 3; z <= R - 3; z++) {
            if (wet(x, z)) { continue; }
            for (int k = 0; k < 4; k++) {
                int dx = D4[k][0], dz = D4[k][1];
                if (!sea(x + dx, z + dz)) { continue; }
                int open = 0;
                while (open < 26 && sea(x + dx * (open + 1), z + dz * (open + 1))) { open++; }
                if (open < 14) { continue; }
                double d = Math.sqrt(x * x + z * z) * 0.6 - open * 0.6;
                int land = 0;
                for (int i = 0; i <= 24; i += 2) { for (int j = -18; j <= 18; j += 6) {
                    int u = x - dx * i + dz * j, v = z - dz * i + dx * j;
                    if (!in(u, v)) { d += 0.6; continue; }
                    if (wet(u, v) || !firm[u + R][v + R]) { d += 1.6; } else { land++; d += Math.min(6, Math.max(0, h(u, v) - h(x, z) - i * 0.12)) * 0.4; }
                } }
                // Water to both sides, for the boats.
                for (int j = -10; j <= 10; j += 5) { if (!sea(x + dx * 6 + dz * j, z + dz * 6 + dx * j)) { d += 4; } }
                if (land > 40 && d < low) { low = d; best = new int[] {x, z, k}; }
            }
        } }
        return best;
    }

    // ---- streets

    /** A street step by step: along x or z, with a little drift to where the ground is level. Every node: x, z, level. */
    private List<int[]> wander(boolean alongX, int from, int to, int at, int[] must) {
        List<int[]> l = new ArrayList<int[]>();
        int c = at, dir = to > from ? 1 : -1, last = Integer.MIN_VALUE;
        for (int t = from, i = 0; t != to + dir; t += dir, i++) {
            int x = alongX ? t : c, z = alongX ? c : t;
            if (!in(x, z)) { break; }
            if (wet(x, z) || !firm[x + R][z + R]) { if (l.size() > 0) { break; } continue; }
            if (occ(x, z) == 2) { break; }
            if (last != Integer.MIN_VALUE && Math.abs(h(x, z) - last) > 4) { break; }
            last = h(x, z);
            l.add(new int[] {x, z, last});
            if (i > 6 && i % 5 == 0) {
                int best = 0;
                double low = 99;
                for (int o = -1; o <= 1; o++) {
                    double v = r.nextDouble() * 1.3 + Math.abs(c + o - at) * 0.25;
                    for (int k = 1; k <= 8; k += 2) { int u = alongX ? t + dir * k : c + o * 2, g = alongX ? c + o * 2 : t + dir * k; if (in(u, g)) { v += Math.abs(h(u, g) - last) * 0.4 + (wet(u, g) ? 3 : 0) + (occ(u, g) == 2 ? 9 : 0); } }
                    if (v < low) { low = v; best = o; }
                }
                c += best;
            }
        }
        return l;
    }

    private void levels(List<int[]> l) {
        boolean[] fix = new boolean[l.size()];
        int[] was = new int[l.size()];
        for (int i = 0; i < l.size(); i++) { was[i] = l.get(i)[2]; }
        for (int i = 0; i < l.size(); i++) {
            int[] n = l.get(i);
            if (occ(n[0], n[1]) == 1 && road[n[0] + R][n[1] + R] > 0) { n[2] = road[n[0] + R][n[1] + R]; fix[i] = true; continue; }
            // The middle of five.
            int[] m = new int[5];
            for (int k = -2; k <= 2; k++) { m[k + 2] = was[Math.max(0, Math.min(l.size() - 1, i + k))]; }
            Arrays.sort(m);
            n[2] = m[2];
        }
        for (int i = 1; i < l.size(); i++) { if (!fix[i]) { l.get(i)[2] = Math.max(l.get(i - 1)[2] - 1, Math.min(l.get(i - 1)[2] + 1, l.get(i)[2])); } }
        for (int i = l.size() - 2; i >= 0; i--) { if (!fix[i]) { l.get(i)[2] = Math.max(l.get(i + 1)[2] - 1, Math.min(l.get(i + 1)[2] + 1, l.get(i)[2])); } }
    }

    private void pave(int x, int z, int y, boolean fine, EnumFacing step) {
        if (!in(x, z) || occ(x, z) == 2 || occ(x, z) == 1) { return; }
        occ(x, z, 1);
        road[x + R][z + R] = y;
        surface(x, z, y, Style.street(q.theme, r, fine));
        if (step != null) { f.put(x, y, z, Frame.stairs(q.theme == Style.Theme.DESERT ? Blocks.SANDSTONE_STAIRS : Blocks.STONE_STAIRS, step, false)); }
    }
    private void surface(int x, int z, int y, IBlockState s) {
        f.put(x, y - 1, z, s);
        for (int k = 0; k <= Math.max(3, Math.min(8, h(x, z) - y + 1)); k++) { BlockPos p = f.p(x, y + k, z); if (!w.isAirBlock(p) && !c.taken(p)) { c.put(p, Blocks.AIR.getDefaultState()); } }
        f.footing(x, y - 2, z, 8, q.theme == Style.Theme.DESERT ? Blocks.SANDSTONE.getDefaultState() : wet(x, z) || y - h(x, z) > 1 ? Blocks.COBBLESTONE.getDefaultState() : Blocks.DIRT.getDefaultState());
    }

    /** Draws a street of a width along its nodes, in lots of some twenty steps. */
    private void street(List<int[]> l, int half, boolean fine, String name) {
        if (l.size() < 3) { return; }
        levels(l);
        for (int i = 0; i < l.size(); i++) {
            if (i % 22 == 0) { c.lot(name, "street", l.get(i)[2]); }
            int[] a = l.get(i), n = l.get(Math.min(l.size() - 1, i + 1)), b = l.get(Math.max(0, i - 1));
            int dx = n[0] - b[0], dz = n[1] - b[1];
            boolean alongX = Math.abs(dx) >= Math.abs(dz);
            EnumFacing step = null;
            if (n[2] > a[2]) { step = alongX ? n[0] > a[0] ? EnumFacing.EAST : EnumFacing.WEST : n[1] > a[1] ? EnumFacing.SOUTH : EnumFacing.NORTH; }
            else if (b[2] > a[2]) { step = alongX ? b[0] > a[0] ? EnumFacing.EAST : EnumFacing.WEST : b[1] > a[1] ? EnumFacing.SOUTH : EnumFacing.NORTH; }
            for (int o = -half; o <= half; o++) { pave(alongX ? a[0] : a[0] + o, alongX ? a[1] + o : a[1], a[2], fine, step); }
        }
    }

    // ---- houses along a line

    private interface At { int of(int t); }

    /**
     * Buildings side by side. t runs along x or z; front(t) is the first free cell beside the street and side says on which side of it they stand.
     */
    private void row(boolean alongX, int from, int to, int side, At front, At level, String zone, int most) {
        int k = alongX ? side > 0 ? 0 : 2 : side > 0 ? 3 : 1, made = 0;
        String next = null;
        int misses = 0;
        for (int t = from; t <= to && made < most; ) {
            if (houses >= target && !zone.equals("plaza")) { return; }
            if (next == null) { next = pick(zone); misses = 0; }
            int[] wd = dims(next);
            int back = Integer.MIN_VALUE;
            for (int i = 0; i < wd[0]; i++) { int v = front.of(t + i); back = back == Integer.MIN_VALUE ? v : side > 0 ? Math.max(back, v) : Math.min(back, v); }
            back += side * (zone.equals("street") ? r.nextInt(2) : 0);
            int door = t + wd[0] / 2, ox, oz;
            if (alongX) { ox = side > 0 ? t : t + wd[0] - 1; oz = back + side; } else { ox = back + side; oz = side > 0 ? t + wd[0] - 1 : t; }
            int y = level.of(door);
            if (t + wd[0] - 1 <= to && fits(ox, oz, k, wd[0], wd[1], y, zone.equals("front"))) {
                build(next, ox, oz, k, wd, y);
                yard(ox, oz, k, wd, y, alongX, front.of(door));
                t += wd[0] + 1 + r.nextInt(zone.equals("street") ? 4 : 2);
                made++;
                next = null;
            } else if (++misses > 5 && !next.equals("cottage")) { put(next); next = zone.equals("street") || zone.equals("plaza") ? "cottage" : pick("street"); misses = 0; t++; }
            else { t++; }
        }
        if (next != null) { put(next); }
    }

    /** What still has to be built somewhere, and what goes well in between. */
    private final ArrayDeque<String> must = new ArrayDeque<String>();
    private void put(String k) { if (!k.equals("cottage") && !k.equals("townhouse")) { must.addFirst(k); } }
    private String pick(String zone) {
        for (java.util.Iterator<String> i = must.iterator(); i.hasNext(); ) {
            String k = i.next();
            boolean quay = k.equals("warehouse") || k.equals("tavern"), square = k.equals("hall") || k.equals("chapel") || k.equals("tavern") || k.equals("smithy");
            if (zone.equals("front") ? quay : zone.equals("plaza") ? square : !k.equals("hall") || r.nextInt(3) == 0) { i.remove(); return k; }
        }
        double town = zone.equals("front") || zone.equals("plaza") ? 0.75 : q.kind == Kind.HARBOUR || q.kind == Kind.FORT ? 0.45 : 0.15;
        return r.nextDouble() < town ? "townhouse" : "cottage";
    }

    private int[] dims(String k) {
        if (k.equals("cottage")) { return memo(new int[] {7 + 2 * (houses * 7 + (int) q.seed & 1), 7 + (houses * 5 + (int) (q.seed >> 3)) % 3, 1}); }
        if (k.equals("townhouse")) { return memo(new int[] {7 + (houses * 3 + (int) (q.seed >> 2)) % 3 / 2 * 2, 8 + (houses + (int) (q.seed >> 4)) % 3, target >= 24 && houses % 4 == 1 ? 3 : 2}); }
        int[] s = size(k);
        return new int[] {s[0], s[1], 1};
    }
    private static int[] memo(int[] a) { return a; }

    /** House cell to town cell. */
    private static int hx(int k, int x, int z) { return k == 0 ? x : k == 1 ? -z : k == 2 ? -x : z; }
    private static int hz(int k, int x, int z) { return k == 0 ? z : k == 1 ? x : k == 2 ? -z : -x; }

    private boolean fits(int ox, int oz, int k, int a, int b, int y, boolean quay) {
        int bad = 0;
        for (int x = -1; x <= a; x++) { for (int z = 0; z <= b; z++) {
            int u = ox + hx(k, x, z), v = oz + hz(k, x, z);
            boolean rim = x < 0 || x == a || z == b;
            if (!in(u, v)) { return false; }
            byte o = occ(u, v);
            if (rim) { if (o == 2 || o == 1 && z < b) { return false; } continue; }
            if (o != 0 || !firm[u + R][v + R]) { return false; }
            if (wet(u, v)) { if (!quay || ++bad > 24) { return false; } }
            int d = h(u, v) - y;
            if (d > 4 || d < -5) { return false; }
            if (d > 2 || d < -2) { if (++bad > a * b / 3) { return false; } }
        } }
        return true;
    }

    private void build(String kind, int ox, int oz, int k, int[] wd, int y) {
        for (int x = 0; x < wd[0]; x++) { for (int z = 0; z < wd[1]; z++) { occ(ox + hx(k, x, z), oz + hz(k, x, z), 2); } }
        Style s = Style.of(q.theme, r);
        if (last != null) { for (int i = 0; i < 4 && s.wall == last.wall && s.roof == last.roof; i++) { s = Style.of(q.theme, r); } }
        last = s;
        c.lot(title(kind), kind, y);
        Frame g = new Frame(c, w, f.p(ox, y, oz), turns + k);
        draw(kind, g, s, r, wd[0], wd[1], wd[2]);
        done.add(kind);
        houses++;
    }
    private Style last;

    /** From the door to the street. */
    private void yard(int ox, int oz, int k, int[] wd, int y, boolean alongX, int front) {
        int door = wd[0] / 2;
        for (int z = -1; z >= -4; z--) { for (int x = door - 1; x <= door + 1; x++) {
            int u = ox + hx(k, x, z), v = oz + hz(k, x, z);
            if (!in(u, v) || occ(u, v) == 1) { continue; }
            if (alongX ? (v - front) * (k == 0 ? 1 : -1) < 0 : (u - front) * (k == 3 ? 1 : -1) < 0) { continue; }
            if (c.taken(f.p(u, y - 1, v))) { continue; }
            occ(u, v, 1); road[u + R][v + R] = y;
            surface(u, v, y, Style.street(q.theme, r, false));
        } }
    }

    // ---- a square

    private int[] square(int x, int z, int hw, int hd) {
        int[] all = new int[(2 * hw + 1) * (2 * hd + 1)];
        int n = 0;
        for (int a = -hw; a <= hw; a++) { for (int b = -hd; b <= hd; b++) { if (!in(x + a, z + b) || wet(x + a, z + b) || !firm[x + a + R][z + b + R]) { return null; } all[n++] = h(x + a, z + b); } }
        Arrays.sort(all);
        return new int[] {all[n / 2], all[n - 1 - n / 20] - all[n / 20]};
    }

    private void plaza(int x, int z, int hw, int hd, int y) {
        c.lot(Slaves.t("Trg", "Square"), "square", y);
        for (int a = -hw; a <= hw; a++) { for (int b = -hd; b <= hd; b++) {
            if (Math.abs(a) == hw && Math.abs(b) == hd || occ(x + a, z + b) == 2) { continue; }
            int m = Math.max(Math.abs(a), Math.abs(b));
            boolean ring = m == 5 || Math.abs(a) == hw || Math.abs(b) == hd;
            occ(x + a, z + b, 1); road[x + a + R][z + b + R] = y;
            surface(x + a, z + b, y, ring ? q.theme == Style.Theme.DESERT ? Blocks.HARDENED_CLAY.getDefaultState() : Blocks.STONE.getDefaultState().withProperty(net.minecraft.block.BlockStone.VARIANT, net.minecraft.block.BlockStone.EnumType.ANDESITE_SMOOTH) : Style.street(q.theme, r, true));
        } }
        Style s = Style.of(q.theme, r);
        boolean market = q.market == null ? q.size > 1 : q.market;
        c.lot(title(q.size > 1 ? "fountain" : "well"), "fountain", y);
        Frame g = new Frame(c, w, f.p(x, y, z), turns);
        if (q.size > 1) { Houses.fountain(g, s); } else { Houses.well(g, s); }
        if (hw >= 8) { for (int a = -1; a <= 1; a += 2) { for (int b = -1; b <= 1; b += 2) { tree(x + a * (hw - 2), z + b * (hd - 1), y); } } }
        if (market && hw >= 7) {
            c.lot(Slaves.t("Tržnica", "Market"), "market", y);
            int[][] at = {{-hw + 1, -hd + 3, 3}, {hw - 1, -hd + 3, 1}, {-hw + 1, hd - 3, 3}, {hw - 1, hd - 3, 1}};
            for (int[] p : at) {
                int k = p[2] == 3 ? 1 : 3;
                // They stand at the rim and look to the middle.
                Frame st = new Frame(c, w, f.p(x + p[0] + (k == 1 ? 3 : -3), y, z + p[1] + (k == 1 ? -2 : 2)), turns + k);
                Houses.stall(st, Style.of(q.theme, r), r);
            }
        }
    }

    private void tree(int x, int z, int y) {
        if (q.theme == Style.Theme.DESERT) { return; }
        IBlockState leaf = Blocks.LEAVES.getDefaultState().withProperty(BlockLeaves.DECAYABLE, false).withProperty(BlockLeaves.CHECK_DECAY, false);
        f.put(x, y - 1, z, Blocks.GRASS.getDefaultState());
        for (int k = 0; k < 5; k++) { f.put(x, y + k, z, Style.OAK.log); }
        for (int a = -2; a <= 2; a++) { for (int b = -2; b <= 2; b++) { for (int k = 3; k <= 6; k++) { double d = a * a + b * b + (k - 4.4) * (k - 4.4) * 1.5; if (d <= 5.2 + r.nextDouble()) { f.fill(x + a, y + k, z + b, leaf); } } } }
    }

    // ---- both kinds of town

    private void program(String... k) { must.addAll(Arrays.asList(k)); for (String e : q.extra) { if (Arrays.asList(KINDS).contains(e) && !e.equals("field") && !e.equals("garden") && !e.equals("lighthouse") && !e.equals("windmill") && !must.contains(e)) { must.add(e); } } }

    private void harbour() {
        // Local z = 0 is the edge of the quay; the shore point lies at x = 0.
        int z0 = -(R - 26);
        while (z0 < R && wet(0, z0)) { z0++; }
        water = 0;
        for (int z = z0; z > -R && water == 0; z--) { if (sea(0, z)) { water = h(0, z); } }
        final int y = water + 1, q0 = z0;
        int half = q.size == 1 ? 15 : q.size == 2 ? 25 : 38;
        c.lot(Slaves.t("Obala", "Quay"), "quay", y);
        int lots = 0;
        for (int x = 0; x <= half; x++) { for (int side = -1; side <= 1; side += 2) {
            if (x == 0 && side > 0) { continue; }
            int u = x * side;
            if (x % 13 == 12 && side < 0) { c.lot(Slaves.t("Obala", "Quay"), "quay", y); lots++; }
            // Not through a hill, not over the open deep.
            int deep = 0;
            BlockPos b = f.p(u, water - 1, q0);
            while (deep < 9 && w.getBlockState(b.down(deep)).getMaterial().isLiquid()) { deep++; }
            if (deep >= 9 || h(u, q0 + 3) - y > 4) { continue; }
            for (int z = 0; z <= 4; z++) {
                if (!in(u, q0 + z)) { continue; }
                occ(u, q0 + z, 1); road[u + R][q0 + z + R] = y;
                f.put(u, y - 1, q0 + z, z == 0 ? Blocks.STONEBRICK.getDefaultState() : Style.street(q.theme, r, true));
                for (int k = 0; k <= Math.max(3, Math.min(8, h(u, q0 + z) - y + 1)); k++) { BlockPos p = f.p(u, y + k, q0 + z); if (!w.isAirBlock(p) && !c.taken(p)) { c.put(p, Blocks.AIR.getDefaultState()); } }
                f.footing(u, y - 2, q0 + z, 10, z == 0 ? Blocks.STONEBRICK.getDefaultState() : Blocks.COBBLESTONE.getDefaultState());
            }
            if (x % 6 == 5) { f.put(u, y, q0, Blocks.COBBLESTONE_WALL.getDefaultState()); }
        } }
        // The pier, with what lies at it.
        int l = 0;
        while (l < (q.size == 1 ? 14 : 24) && sea(0, q0 - 1 - l)) { l++; }
        Style s = Style.of(q.theme, r);
        if (l > 6) {
            c.lot(Slaves.t("Pomol", "Pier"), "pier", y);
            Houses.pier(new Frame(c, w, f.p(0, water, q0 - 1), turns), s, r, l, l > 12);
            for (int x = -7; x <= 7; x++) { for (int z = 0; z < l; z++) { occ(x, q0 - 1 - z, 4); } }
            boolean boats = q.boats == null || q.boats;
            if (boats && l >= 20 && deep(8, q0 - 1 - l / 2, 4, 9, 2)) { c.lot(Slaves.t("Jadrnica", "Trader"), "boat", y); Houses.cog(new Frame(c, w, f.p(7, water, q0 - 1 - l / 2 + 1), turns), s, r); }
            if (boats) {
                int[][] at = {{-6, q0 - 4, 0}, {-12, q0 - 4, 1}, {13, q0 - 4, 1}, {-19, q0 - 5, 0}};
                for (int i = 0; i < (q.size == 1 ? 2 : 4); i++) { int[] p = at[i]; if (deep(p[0], p[1], 3, 4, 1)) { c.lot(Slaves.t("Čoln", "Boat"), "boat", y); Houses.dinghy(new Frame(c, w, f.p(p[0], water, p[1]), turns + p[2]), Style.of(q.theme, r)); } }
            }
        }
        int pz = plazaAt(0, q0 + 22, q0 + 34);
        int hw = q.size == 3 ? 10 : 8, hd = q.size == 3 ? 9 : 7, py = pz == Integer.MIN_VALUE ? 0 : square(0, pz, hw, hd)[0];
        if (q.size == 1) { program("tavern", "warehouse"); } else if (q.size == 2) { program("tavern", "warehouse", "hall", "chapel", "smithy", "warehouse"); } else { program("warehouse", "tavern", "warehouse", "hall", "chapel", "smithy", "tavern", "warehouse", "barn", "watchtower"); }
        if (pz != Integer.MIN_VALUE && q.size > 1) { plaza(0, pz, hw, hd, py); } else { pz = q0 + 24; }
        streets(pz, q0 + 5, true);
        row(true, -half, -3, 1, t -> q0 + 4, t -> y, "front", 3 + q.size);
        row(true, 3, half, 1, t -> q0 + 4, t -> y, "front", 3 + q.size);
        rest(pz, hw, hd, py);
        if (q.lighthouse == null ? q.size > 1 : q.lighthouse) { beacon(q0); }
        finish();
    }

    private boolean deep(int x, int z, int a, int b, int d) {
        for (int i = -a; i <= a; i++) { for (int j = -b; j <= b; j++) { if (!sea(x + i, z + j)) { return false; } if (d > 1) { for (int k = 1; k <= d; k++) { if (!w.getBlockState(f.p(x + i, water - k, z + j)).getMaterial().isLiquid()) { return false; } } } } }
        return true;
    }

    private void village() {
        int pz = plazaAt(0, -10, 10), hw = q.size == 3 ? 9 : 7, hd = q.size == 3 ? 8 : 7;
        if (q.kind == Kind.FORT) { program("hall", "watchtower", "smithy", "tavern", "barn", "warehouse"); }
        else if (q.size == 1) { program("tavern"); }
        else if (q.size == 2) { program("tavern", "chapel", "smithy", "barn"); }
        else { program("hall", "tavern", "chapel", "smithy", "barn", "tavern", "barn", "watchtower"); }
        int py = 0;
        if (pz != Integer.MIN_VALUE && square(0, pz, hw, hd) != null) { py = square(0, pz, hw, hd)[0]; plaza(0, pz, hw, hd, py); } else { pz = 0; }
        streets(pz, -R + 4, false);
        rest(pz, hw, hd, py);
        if (q.walls == null ? q.kind == Kind.FORT : q.walls) { wall(); }
        finish();
    }

    private int plazaAt(int x, int from, int to) {
        int best = Integer.MIN_VALUE;
        double low = 9;
        int hw = q.size == 3 ? 10 : 8, hd = q.size == 3 ? 9 : 7;
        for (int z = from; z <= to; z++) { int[] s = square(x, z, hw, hd); if (s != null) { double d = s[1] + Math.abs(z - (from + to) / 2) * 0.12; if (d < low) { low = d; best = z; } } }
        return best;
    }

    /** The net of streets: one from the front through the square, one across, more for a bigger town. */
    private void streets(int pz, int front, boolean quay) {
        int far = q.size == 1 ? 14 : R - 5, wide = q.size == 1 ? 24 : R - 6;
        String m = Slaves.t("Glavna ulica", "Main street"), n = Slaves.t("Ulica", "Street");
        line(wander(false, pz, front, 0, null), 1, true, m, false, front, pz);
        line(wander(false, pz, Math.min(R - 4, pz + far), 0, null), 1, true, m, false, pz, 0);
        line(wander(true, 0, wide, pz, null), 1, false, n, true, 0, 0);
        line(wander(true, 0, -wide, pz, null), 1, false, n, true, 0, 0);
        if (q.size > 1) {
            int d = q.size == 3 ? 27 : 24;
            for (int side = -1; side <= 1; side += 2) {
                int x = side * (d + r.nextInt(3));
                line(wander(false, pz, quay ? front : Math.max(-R + 6, pz - 30), x, null), 1, false, n, false, 0, 0);
                line(wander(false, pz, Math.min(R - 6, pz + 26), x, null), 1, false, n, false, 0, 0);
            }
            if (pz + d < R - 8) { line(wander(true, 0, wide, pz + d, null), 1, false, n, true, 0, 0); line(wander(true, 0, -wide, pz + d, null), 1, false, n, true, 0, 0); }
        }
    }
    private final List<Object[]> lines = new ArrayList<Object[]>();
    private void line(List<int[]> l, int half, boolean fine, String name, boolean alongX, int a, int b) {
        // It ends where it meets nothing any more.
        if (l.size() < 6) { return; }
        street(l, half, fine, name);
        lines.add(new Object[] {l, alongX});
    }

    private void rest(int pz, int hw, int hd, final int py) {
        final int z = pz;
        if (py > 0) {
            row(true, -hw, hw, 1, t -> z + hd, t -> py, "plaza", 3);
            row(true, -hw, hw, -1, t -> z - hd, t -> py, "plaza", 3);
            row(false, z - hd, z + hd, 1, t -> hw, t -> py, "plaza", 2);
            row(false, z - hd, z + hd, -1, t -> -hw, t -> py, "plaza", 2);
        }
        // Along the streets, the middle of the town first.
        for (Object[] o : lines) {
            @SuppressWarnings("unchecked") final List<int[]> l = (List<int[]>) o[0];
            final boolean ax = (Boolean) o[1];
            int a = Integer.MAX_VALUE, b = Integer.MIN_VALUE;
            for (int[] n : l) { int t = ax ? n[0] : n[1]; a = Math.min(a, t); b = Math.max(b, t); }
            final int from = a, to = b;
            final int[] mid = new int[to - from + 1], lv = new int[to - from + 1];
            for (int[] n : l) { int t = (ax ? n[0] : n[1]) - from; mid[t] = ax ? n[1] : n[0]; lv[t] = n[2]; }
            for (int i = 1; i < mid.length; i++) { if (lv[i] == 0) { lv[i] = lv[i - 1]; mid[i] = mid[i - 1]; } }
            for (int side = -1; side <= 1; side += 2) {
                final int s = side;
                row(ax, from, to, s, t -> mid[Math.max(0, Math.min(mid.length - 1, t - from))] + s, t -> lv[Math.max(0, Math.min(lv.length - 1, t - from))], "street", 99);
            }
        }
    }

    /** The lighthouse, where the land reaches out. */
    private void beacon(int q0) {
        int[] best = null;
        double low = Double.MAX_VALUE;
        for (int x = -R + 6; x <= R - 6; x++) { for (int z = -R + 6; z <= Math.min(R - 6, q0 + 14); z++) {
            if (wet(x, z) || Math.abs(x) < 16) { continue; }
            int ox = x - 4, oz = z + 4, near = 99;
            if (!fits(ox + 8, oz, 2, 9, 9, h(x, z), false)) { continue; }
            for (int d = 5; d <= 9 && near == 99; d++) { for (int[] v : D4) { if (sea(x + v[0] * d, z + v[1] * d)) { near = d; } } }
            if (near == 99) { continue; }
            double s = z * 0.8 + Math.abs(Math.abs(x) - 30) * 0.5 + near;
            if (s < low) { low = s; best = new int[] {ox + 8, oz, h(x, z)}; }
        } }
        if (best != null) { build("lighthouse", best[0], best[1], 2, new int[] {9, 9, 1}, best[2]); link(best[0] - 4, best[1] + 1, best[2]); }
    }

    /** The shortest good way from a door to the next street. */
    private void link(int x, int z, int y) {
        int[][] from = new int[N][N];
        double[][] g = new double[N][N];
        for (double[] a : g) { Arrays.fill(a, 1.0E9); }
        PriorityQueue<double[]> open = new PriorityQueue<double[]>((a, b) -> Double.compare(a[0], b[0]));
        if (!in(x, z) || wet(x, z)) { return; }
        g[x + R][z + R] = 0; from[x + R][z + R] = -1;
        open.add(new double[] {0, x, z});
        int ex = 0, ez = 0;
        boolean found = false;
        while (!open.isEmpty()) {
            double[] a = open.poll();
            int u = (int) a[1], v = (int) a[2];
            if (a[0] > g[u + R][v + R]) { continue; }
            if (occ(u, v) == 1 && (u != x || v != z)) { ex = u; ez = v; found = true; break; }
            for (int i = 0; i < 4; i++) {
                int s = u + D4[i][0], t = v + D4[i][1];
                if (!in(s, t) || wet(s, t) || occ(s, t) == 2 || occ(s, t) == 3 || !firm[s + R][t + R]) { continue; }
                int d = Math.abs(h(s, t) - h(u, v));
                if (d > 2) { continue; }
                double n = a[0] + 1 + d * 3 + r.nextDouble() * 0.4;
                if (n < g[s + R][t + R]) { g[s + R][t + R] = n; from[s + R][t + R] = i; open.add(new double[] {n, s, t}); }
            }
        }
        if (!found) { return; }
        List<int[]> l = new ArrayList<int[]>();
        for (int u = ex, v = ez; ; ) { l.add(new int[] {u, v, h(u, v)}); if (u == x && v == z) { break; } int i = from[u + R][v + R]; u -= D4[i][0]; v -= D4[i][1]; }
        l.get(l.size() - 1)[2] = y;
        if (l.size() < 3) { return; }
        levels(l);
        c.lot(Slaves.t("Pot", "Path"), "street", y);
        for (int i = 0; i < l.size(); i++) {
            int[] a = l.get(i), n = l.get(Math.min(l.size() - 1, i + 1));
            EnumFacing step = n[2] > a[2] ? EnumFacing.getFacingFromVector(n[0] - a[0], 0, n[1] - a[1]) : null;
            pave(a[0], a[1], a[2], false, step);
            for (int[] d : new int[][] {{1, 0}, {0, 1}}) { int u = a[0] + d[0], v = a[1] + d[1]; if (in(u, v) && !wet(u, v) && occ(u, v) == 0 && Math.abs(h(u, v) - a[2]) < 3) { pave(u, v, a[2], false, null); } }
        }
    }

    /** What makes it a place to live in: outlying farms, gardens, trees, lamps, benches. */
    private void finish() {
        List<String> far = new ArrayList<String>();
        boolean farms = q.kind != Kind.HARBOUR || q.size == 3;
        if (farms) { far.add("field"); if (q.size > 1) { far.add("field"); far.add("windmill"); } if (q.size > 2) { far.add("field"); far.add("field"); } }
        for (String e : q.extra) { if (e.equals("windmill") || e.equals("field") || e.equals("lighthouse") && !done.contains("lighthouse")) { far.add(e); } }
        for (String k : must) { if (!k.equals("cottage")) { far.add(k); } }
        for (String k : far) { outlying(k); }
        if (q.gardens == null || q.gardens) { for (int i = 0, n = 0; i < 260 && n < houses / 2 + 1; i++) { if (patch("garden", 5 + r.nextInt(3), 4 + r.nextInt(3), 1)) { n++; } } }
        if (q.lamps == null || q.lamps) { lamps(); }
        c.lot(Slaves.t("Drevesa", "Trees"), "decor", 0);
        int lot = 0;
        for (int i = 0, n = 0; i < 400 && n < 6 * q.size; i++) {
            int x = r.nextInt(N) - R, z = r.nextInt(N) - R;
            if (!free(x - 2, z - 2, x + 2, z + 2, 2) || !byStreet(x, z, 7)) { continue; }
            if (n % 4 == 0 && n > 0) { c.lot(Slaves.t("Drevesa", "Trees"), "decor", 0); }
            tree(x, z, h(x, z));
            c.level(h(x, z));
            for (int a = -1; a <= 1; a++) { for (int b = -1; b <= 1; b++) { occ(x + a, z + b, 3); } }
            n++;
        }
    }

    private boolean free(int x0, int z0, int x1, int z1, int slope) {
        int lo = 999, hi = -999;
        for (int x = x0; x <= x1; x++) { for (int z = z0; z <= z1; z++) { if (!in(x, z) || occ(x, z) != 0 || wet(x, z) || !firm[x + R][z + R]) { return false; } lo = Math.min(lo, h(x, z)); hi = Math.max(hi, h(x, z)); } }
        return hi - lo <= slope;
    }
    private boolean byStreet(int x, int z, int d) { for (int a = -d; a <= d; a++) { for (int b = -d; b <= d; b++) { if (in(x + a, z + b) && occ(x + a, z + b) == 1) { return true; } } } return false; }

    private boolean patch(String kind, int a, int b, int slope) {
        int x = r.nextInt(N) - R, z = r.nextInt(N) - R, k = r.nextInt(4);
        int x0 = Math.min(x, x + hx(k, a - 1, b - 1)), x1 = Math.max(x, x + hx(k, a - 1, b - 1)), z0 = Math.min(z, z + hz(k, a - 1, b - 1)), z1 = Math.max(z, z + hz(k, a - 1, b - 1));
        if (!in(x0, z0) || !in(x1, z1) || !free(x0 - 1, z0 - 1, x1 + 1, z1 + 1, slope) || !byStreet((x0 + x1) / 2, (z0 + z1) / 2, 8)) { return false; }
        int y = h((x0 + x1) / 2, (z0 + z1) / 2);
        for (int u = x0; u <= x1; u++) { for (int v = z0; v <= z1; v++) { occ(u, v, 3); } }
        c.lot(title(kind), kind, y);
        draw(kind, new Frame(c, w, f.p(x, y, z), turns + k), Style.of(q.theme, r), r, a, b, 1);
        return true;
    }

    /** A place of its own a little outside, with a path to it. */
    private void outlying(String kind) {
        int[] wd = kind.equals("field") ? new int[] {9 + 2 * r.nextInt(3), 8 + r.nextInt(4), 1} : dims(kind);
        int[] best = null;
        double low = Double.MAX_VALUE;
        for (int i = 0; i < 500; i++) {
            int x = r.nextInt(N) - R, z = r.nextInt(N) - R, k = r.nextInt(4);
            int mx = x + hx(k, wd[0] / 2, wd[1] / 2), mz = z + hz(k, wd[0] / 2, wd[1] / 2);
            if (!in(mx, mz)) { continue; }
            int y = h(mx, mz);
            if (!fits(x, z, k, wd[0], wd[1], y, false)) { continue; }
            int u = x + hx(k, wd[0] / 2, -1), v = z + hz(k, wd[0] / 2, -1);
            if (!in(u, v) || occ(u, v) > 1 || wet(u, v)) { continue; }
            int lo = 999, hi = -999;
            for (int a = 0; a < wd[0]; a += 2) { for (int b = 0; b < wd[1]; b += 2) { int g = h(x + hx(k, a, b), z + hz(k, a, b)); lo = Math.min(lo, g); hi = Math.max(hi, g); } }
            double d = (hi - lo) * 5 + Math.sqrt(mx * mx + mz * mz) * 0.2 + (kind.equals("windmill") ? -y : 0);
            if (d < low) { low = d; best = new int[] {x, z, k, y, u, v}; }
        }
        if (best == null || low > 30 && kind.equals("field")) { return; }
        if (kind.equals("field")) {
            for (int a = 0; a < wd[0]; a++) { for (int b = 0; b < wd[1]; b++) { occ(best[0] + hx(best[2], a, b), best[1] + hz(best[2], a, b), 3); } }
            c.lot(title(kind), kind, best[3]);
            Houses.field(new Frame(c, w, f.p(best[0], best[3], best[1]), turns + best[2]), Style.of(q.theme, r), r, wd[0], wd[1]);
        } else { build(kind, best[0], best[1], best[2], wd, best[3]); }
        if (occ(best[4], best[5]) == 0) { link(best[4], best[5], best[3]); }
    }

    private void lamps() {
        Style s = Style.of(q.theme, r);
        List<int[]> at = new ArrayList<int[]>();
        for (int z = -R + 2; z <= R - 2; z++) { for (int x = -R + 2; x <= R - 2; x++) {
            if (occ(x, z) != 0 || wet(x, z) || !firm[x + R][z + R]) { continue; }
            int y = 0;
            for (int[] d : D4) { if (occ(x + d[0], z + d[1]) == 1) { y = road[x + d[0] + R][z + d[1] + R]; } }
            if (y == 0 || Math.abs(h(x, z) - y) > 1) { continue; }
            boolean near = false;
            for (int[] o : at) { near |= (o[0] - x) * (o[0] - x) + (o[1] - z) * (o[1] - z) < 81; }
            for (int[] d : D4) { near |= occ(x + d[0], z + d[1]) == 2; }
            if (near) { continue; }
            at.add(new int[] {x, z, h(x, z)});
        } }
        at.sort((a, b) -> Integer.compare(a[0] * a[0] + a[1] * a[1], b[0] * b[0] + b[1] * b[1]));
        // Neighbours in one lot, so that nobody runs through the whole town for one lamp.
        List<int[]> left = new ArrayList<int[]>(at);
        while (!left.isEmpty()) {
            final int[] a = left.get(0);
            left.sort((p, o) -> Integer.compare((p[0] - a[0]) * (p[0] - a[0]) + (p[1] - a[1]) * (p[1] - a[1]), (o[0] - a[0]) * (o[0] - a[0]) + (o[1] - a[1]) * (o[1] - a[1])));
            c.lot(Slaves.t("Svetilke", "Lamps"), "decor", a[2]);
            for (int i = 0; i < 4 && !left.isEmpty(); i++) {
                int[] p = left.remove(0);
                occ(p[0], p[1], 3);
                Frame g = new Frame(c, w, f.p(p[0], p[2], p[1]), turns);
                g.put(0, -1, 0, Blocks.COBBLESTONE.getDefaultState());
                Houses.lamp(g, 0, 0, 0, s.trim);
            }
        }
    }

    /** A stone wall round the whole, with a walk behind the battlements, corner towers and gates where the streets go out. */
    private void wall() {
        int x0 = R, x1 = -R, z0 = R, z1 = -R;
        for (int x = -R; x <= R; x++) { for (int z = -R; z <= R; z++) { if (occ(x, z) == 2) { x0 = Math.min(x0, x); x1 = Math.max(x1, x); z0 = Math.min(z0, z); z1 = Math.max(z1, z); } } }
        x0 = Math.max(-R + 4, x0 - 4); z0 = Math.max(-R + 4, z0 - 4); x1 = Math.min(R - 4, x1 + 4); z1 = Math.min(R - 4, z1 + 4);
        if (x1 - x0 < 20 || z1 - z0 < 20) { return; }
        IBlockState b = q.theme == Style.Theme.DESERT ? Blocks.SANDSTONE.getDefaultState() : Blocks.STONEBRICK.getDefaultState(), rough = q.theme == Style.Theme.DESERT ? b : Blocks.COBBLESTONE.getDefaultState();
        List<int[]> l = new ArrayList<int[]>();
        for (int x = x0; x < x1; x++) { l.add(new int[] {x, z0, 0, 1}); }
        for (int z = z0; z < z1; z++) { l.add(new int[] {x1, z, -1, 0}); }
        for (int x = x1; x > x0; x--) { l.add(new int[] {x, z1, 0, -1}); }
        for (int z = z1; z > z0; z--) { l.add(new int[] {x0, z, 1, 0}); }
        int[] y = new int[l.size()];
        for (int i = 0; i < y.length; i++) { y[i] = h(l.get(i)[0], l.get(i)[1]); }
        for (int k = 0; k < 2; k++) { for (int i = 0; i < y.length; i++) { y[i] = Math.max(y[i], y[(i + y.length - 1) % y.length] - 1); } for (int i = y.length - 1; i >= 0; i--) { y[i] = Math.max(y[i], y[(i + 1) % y.length] - 1); } }
        for (int i = 0; i < y.length; i++) {
            int[] p = l.get(i);
            if (i % 24 == 0) { c.lot(Slaves.t("Obzidje", "Wall"), "wall", h(p[0], p[1])); }
            boolean gate = occ(p[0], p[1]) == 1;
            int top = y[i] + 4;
            if (wet(p[0], p[1]) && sea(p[0], p[1])) { continue; }
            for (int v = top; v >= h(p[0], p[1]) - 1; v--) { if (gate && v < h(p[0], p[1]) + 4) { break; } f.put(p[0], v, p[1], r.nextInt(5) == 0 ? rough : b); }
            f.put(p[0], top + 1, p[1], (i & 1) == 0 ? b : Frame.slab(q.theme == Style.Theme.DESERT ? Style.stone(net.minecraft.block.BlockStoneSlab.EnumType.SAND) : Style.stone(net.minecraft.block.BlockStoneSlab.EnumType.SMOOTHBRICK), false));
            f.put(p[0] + p[2], top, p[1] + p[3], Frame.slab(Style.SPRUCE.slab, true));
            if (i % 12 == 6) { f.put(p[0] + p[2], top + 1, p[1] + p[3], Blocks.TORCH.getDefaultState()); }
        }
        for (int[] p : new int[][] {{x0, z0}, {x1, z0}, {x1, z1}, {x0, z1}}) {
            int g = h(p[0], p[1]);
            if (wet(p[0], p[1])) { continue; }
            // The corner belongs to the wall's lot already; the tower stands inside it.
            int sx = p[0] == x0 ? 1 : -1, sz = p[1] == z0 ? 1 : -1, ox = sx > 0 ? p[0] + 2 : p[0] - 6, oz = sz > 0 ? p[1] + 2 : p[1] - 6;
            boolean ok = true;
            for (int a = 0; a < 5; a++) { for (int e = 0; e < 5; e++) { ok &= in(ox + a, oz + e) && occ(ox + a, oz + e) == 0; } }
            if (ok) { build("watchtower", ox, oz, 0, new int[] {5, 5, 1}, h(ox + 2, oz)); }
        }
    }
}
