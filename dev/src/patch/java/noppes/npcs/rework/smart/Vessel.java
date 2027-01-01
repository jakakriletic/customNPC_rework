package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.common.BiomeDictionary;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * M22.3: one ship of a general's fleet. Who has which place on her deck, how they come up her side and down again, and the helmsman's work: a course through deep
 * water, the wheel, and her bow to the beach. Places and ways on board are in her own measure, as in {@link Deck}.
 */
final class Vessel {
    enum Stage { CREW, FETCH, BOARD, SAIL, BEACH, LAND, WAIT }

    final UUID id;
    final Fleet fleet;
    final World world;
    Object ship;
    Stage stage = Stage.CREW;
    /** Everybody who has a place on her, and who of them is on board. */
    final Map<UUID, BlockPos> places = new LinkedHashMap<UUID, BlockPos>();
    final Set<UUID> in = new HashSet<UUID>();
    /** The land she lies at, or makes for. */
    BlockPos quay;

    private EnumFacing bow = EnumFacing.EAST;
    private BlockPos helm;
    private final List<BlockPos> room = new ArrayList<BlockPos>(), stalls = new ArrayList<BlockPos>();
    private final List<Gate> rails = new ArrayList<Gate>();
    /** Where one gets on and off just now. */
    private final List<Gate> gates = new ArrayList<Gate>();
    private Shore shore;
    private Vec3d middle = Vec3d.ZERO;
    double halfLong, halfWide;
    private int level, draught;

    /** A spot at the rail, and the column beside the ship. */
    private static final class Gate {
        final BlockPos deck, side;
        /** From here to every place on deck, and from every place to here. */
        Map<BlockPos, BlockPos> back, off;
        Shore.Flood way;
        int foot = -1;
        Gate(BlockPos deck, BlockPos side) { this.deck = deck; this.side = side; }
    }

    Vessel(Fleet fleet, World world, UUID id) { this.fleet = fleet; this.world = world; this.id = id; }

    boolean there() { ship = Ships.ship(world, id); return ship != null && Ships.sound(ship); }
    Vec3d at() { return Ships.world(ship, middle); }

    // ---- what kind of ship she is

    /** Looks her over once: her decks, the places on them and where one gets over the side. False when nobody could stand on her. */
    boolean survey() {
        AxisAlignedBB b = Ships.local(ship);
        if (b == null) { return false; }
        bow = Ships.bow(world, ship);
        helm = Ships.helm(ship);
        boolean x = bow.getAxis() == EnumFacing.Axis.X;
        halfLong = (x ? b.maxX - b.minX : b.maxZ - b.minZ) / 2;
        halfWide = (x ? b.maxZ - b.minZ : b.maxX - b.minX) / 2;
        middle = new Vec3d((b.minX + b.maxX) / 2, b.minY, (b.minZ + b.maxZ) / 2);
        // The decks are what one gets to from the middle and back again; a ledge on the outside, from which nobody can climb on, is none of them.
        List<BlockPos> spots = new ArrayList<BlockPos>();
        for (BlockPos p : BlockPos.getAllInBox(new BlockPos(b.minX, b.minY, b.minZ), new BlockPos(b.maxX, b.maxY, b.maxZ))) { if (stand(p)) { spots.add(p.toImmutable()); } }
        final BlockPos heart = helm != null ? helm : new BlockPos(middle.x, (b.minY + b.maxY) / 2, middle.z);
        Collections.sort(spots, Comparator.comparingDouble(p -> p.distanceSq(heart)));
        Set<BlockPos> seen = new HashSet<BlockPos>();
        List<BlockPos> best = null;
        int tries = 0;
        for (BlockPos p : spots) {
            if (seen.contains(p)) { continue; }
            if (++tries > 40) { break; }
            List<BlockPos> l = new ArrayList<BlockPos>();
            Deck.reach(world, p, l, new HashMap<BlockPos, Integer>(), 0, false);
            seen.add(p);
            if (best != null && best.size() >= l.size()) { continue; }
            l.retainAll(Deck.reach(world, p, new ArrayList<BlockPos>(), new HashMap<BlockPos, Integer>(), 0, true).keySet());
            seen.addAll(l);
            if (best != null && best.size() >= l.size()) { continue; }
            List<Gate> g = new ArrayList<Gate>();
            for (BlockPos q : l) { if (!stand(q)) { continue; } for (EnumFacing f : EnumFacing.HORIZONTALS) { BlockPos o = Deck.outside(world, q, f); if (o != null) { g.add(new Gate(q, o)); } } }
            if (g.isEmpty()) { continue; }
            best = l;
            rails.clear();
            rails.addAll(g);
        }
        if (best == null) { return false; }
        Set<BlockPos> free = new HashSet<BlockPos>();
        for (BlockPos p : best) { if (stand(p) && world.isAirBlock(p) && world.isAirBlock(p.up()) && (helm == null || p.distanceSq(helm) > 5)) { free.add(p); } }
        for (BlockPos p : best) {
            boolean ok = true;
            for (BlockPos q : BlockPos.getAllInBox(p.add(-1, 0, -1), p.add(1, 0, 1))) { ok = ok && free.contains(q); }
            if (ok) { stalls.add(p); }
        }
        // Every other plank first, so that they do not stand on each other's feet.
        for (int k = 0; k < 2; k++) { for (BlockPos p : best) { if (free.contains(p) && (p.getX() + p.getZ() & 1) == k) { room.add(p); } } }
        return !room.isEmpty();
    }

    private boolean stand(BlockPos p) { return Deck.stands(world, p) && !Deck.ladder(world, p) && !Deck.ladder(world, p.down()) && Deck.box(world, p.down()) != null; }

    int size() { return room.size(); }
    /** How many are comfortable on her. */
    int fair() { return Math.min(room.size(), Math.max(12, room.size() / 16)); }
    /** How many horses still find a place, each on three by three planks. */
    int horses() {
        List<BlockPos> l = new ArrayList<BlockPos>();
        for (BlockPos p : stalls) { boolean ok = true; for (BlockPos q : l) { ok &= q.getY() != p.getY() || Math.abs(q.getX() - p.getX()) > 2 || Math.abs(q.getZ() - p.getZ()) > 2; } if (ok) { l.add(p); } }
        return l.size();
    }

    /** A place for a man, or for a horse; false when she is full. */
    boolean place(Entity e) {
        if (places.containsKey(e.getUniqueID())) { return true; }
        boolean horse = e instanceof AbstractHorse;
        List<BlockPos> l = horse ? stalls : room;
        if (l.isEmpty()) { return false; }
        BlockPos p = l.remove(0);
        places.put(e.getUniqueID(), p);
        took(p, horse ? 1 : 0);
        return true;
    }
    /** He goes on another ship. */
    void leave(Entity e) { BlockPos p = places.remove(e.getUniqueID()); if (p != null && !(e instanceof AbstractHorse)) { room.add(p); } }

    /** After a restart: the places that are taken already. */
    void took(BlockPos p, int r) {
        final int k = r;
        room.removeIf(q -> q.getY() == p.getY() && Math.abs(q.getX() - p.getX()) <= k && Math.abs(q.getZ() - p.getZ()) <= k);
        stalls.removeIf(q -> q.getY() == p.getY() && Math.abs(q.getX() - p.getX()) <= 1 + k && Math.abs(q.getZ() - p.getZ()) <= 1 + k);
    }

    // ---- the shore beside her

    /** Finds out how one gets from here to land, nearest to that place; false when land is too far or she is not at rest. */
    boolean moor(BlockPos near) { return moor(near, 38); }
    /** A ship that ran aground further out has a longer way to swim. */
    boolean moor(BlockPos near, int most) {
        AxisAlignedBB b = Ships.bounds(ship);
        gates.clear();
        shore = null;
        if (b == null) { return false; }
        int r = 40, x0 = MathHelper.floor(b.minX) - r, z0 = MathHelper.floor(b.minZ) - r;
        Shore s = new Shore(x0, z0, MathHelper.ceil(b.maxX) + r - x0, MathHelper.ceil(b.maxZ) + r - z0);
        for (int i = 0; i < s.kind.length; i++) { ground(s, i, b); }
        List<Integer> land = new ArrayList<Integer>();
        for (int i = 0; i < s.kind.length; i++) { if (s.kind[i] == Shore.LAND && (s.x(i) & 3) == 0 && (s.z(i) & 3) == 0) { land.add(i); } }
        // Rather the beach before her bow than one a little nearer to the goal on the other side of a bay.
        final Vec3d c = at();
        Collections.sort(land, Comparator.comparingDouble(i -> Math.hypot(s.x(i) - near.getX(), s.z(i) - near.getZ()) + 1.5 * Math.hypot(s.x(i) - c.x, s.z(i) - c.z)));
        // A wall, a hill or a pier may cut those places off from the water: then whatever land one gets to from her own side.
        List<Integer> goals = new ArrayList<Integer>();
        for (int k = 0, tried = 0; k < land.size() && tried < (most > 38 ? 9 : 4); k += 1 + tried * 7, tried++) { goals.add(land.get(k)); }
        for (int k = 0, own = goals.size(); k <= goals.size(); k++) {
            if (k >= own && k == goals.size()) { if (k > own || !fromHer(s, near, most, goals)) { break; } }
            Shore.Flood f = s.flood(goals.get(k));
            List<Gate> l = new ArrayList<Gate>();
            for (Gate g : rails) { g.foot = foot(s, g); if (f.reaches(g.foot)) { l.add(g); } }
            if (l.isEmpty()) { continue; }
            Collections.sort(l, Comparator.comparingDouble(g -> f.cost[g.foot] + (g.deck.getY() - middle.y) * 0.8));
            double low = f.cost[l.get(0).foot];
            if (low > most) { continue; }
            for (Gate g : l) {
                boolean apart = f.cost[g.foot] < low + 16;
                for (Gate o : gates) { apart &= o.side.distanceSq(g.side) > 6.5; }
                if (!apart || gates.size() > 7) { continue; }
                g.back = Deck.reach(world, g.deck, new ArrayList<BlockPos>(), new HashMap<BlockPos, Integer>(), 0, false);
                g.off = Deck.reach(world, g.deck, new ArrayList<BlockPos>(), new HashMap<BlockPos, Integer>(), 0, true);
                g.way = s.flood(g.foot);
                gates.add(g);
            }
            shore = s;
            quay = null;
            float best = Float.MAX_VALUE;
            for (int i = 0; i < s.kind.length; i++) { if (s.kind[i] == Shore.LAND && f.reaches(i) && gates.get(0).way.cost[i] < best) { best = gates.get(0).way.cost[i]; quay = new BlockPos(s.x(i), s.feet[i], s.z(i)); } }
            LogWriter.info("RWFLEET " + name() + " lies at " + quay + ", " + gates.size() + " ways over the side, " + Math.round(best) + " to the land");
            return quay != null;
        }
        LogWriter.info("RWFLEET " + name() + " finds no land in reach near " + near + "; ways over the side " + rails.size() + ", land " + land.size());
        return false;
    }

    /** How far it is from the rail down to the land; a ship that flies has to come down for her men. */
    int drop() { return gates.isEmpty() || quay == null ? 0 : (int) (Ships.world(ship, new Vec3d(gates.get(0).deck.getX() + 0.5, gates.get(0).deck.getY(), gates.get(0).deck.getZ() + 0.5)).y - quay.getY()); }
    static final int HIGH = 24;

    /** Land that can be reached from her side, not a mere rock; nearest to that place first. */
    private boolean fromHer(Shore s, BlockPos near, int most, List<Integer> goals) {
        int had = goals.size();
        boolean[] seen = new boolean[s.kind.length];
        List<double[]> found = new ArrayList<double[]>();
        int floods = 0;
        for (Gate g : rails) {
            int foot = foot(s, g);
            if (foot < 0 || seen[foot] || floods++ > 5) { continue; }
            Shore.Flood f = s.flood(foot);
            for (int i = 0; i < seen.length; i++) {
                if (!f.reaches(i) || seen[i]) { continue; }
                seen[i] = true;
                if (s.kind[i] == Shore.LAND && f.cost[i] <= most && s.ground(i, 40) >= 40) { found.add(new double[] {f.cost[i] + 0.4 * Math.hypot(s.x(i) - near.getX(), s.z(i) - near.getZ()), i}); }
            }
        }
        Collections.sort(found, Comparator.comparingDouble(a -> a[0]));
        for (int k = 0; k < found.size() && goals.size() < had + 4; k += 1 + k * 3) { goals.add((int) found.get(k)[1]); }
        if (fleet.trace) { draw(s); }
        return goals.size() > had;
    }

    /** What is known about the land round her, for the tests. */
    private void draw(Shore s) {
        for (int z = 0; z < s.h; z += 2) {
            StringBuilder b = new StringBuilder();
            for (int x = 0; x < s.w; x += 2) { int i = z * s.w + x; boolean gate = false; for (Gate g : rails) { int k = foot(s, g); if (k == i || k == i + 1 || k == i + s.w) { gate = true; break; } } b.append(gate ? '@' : s.kind[i] == Shore.SHUT ? '#' : s.kind[i] == Shore.WATER ? '~' : (char) ('a' + Math.max(0, Math.min(25, s.feet[i] - 60)))); }
            LogWriter.info("RWFLEET map z " + (s.z0 + z) + " " + b);
        }
        LogWriter.info("RWFLEET map x from " + s.x0 + ", two blocks a letter");
    }

    /** Out at sea: ways up her side for whoever comes swimming. */
    void open() {
        AxisAlignedBB b = Ships.bounds(ship);
        gates.clear();
        int r = 12, x0 = MathHelper.floor(b.minX) - r, z0 = MathHelper.floor(b.minZ) - r;
        shore = new Shore(x0, z0, MathHelper.ceil(b.maxX) + r - x0, MathHelper.ceil(b.maxZ) + r - z0);
        for (int i = 0; i < shore.kind.length; i++) { ground(shore, i, b); }
        for (Gate g : rails) {
            g.foot = foot(shore, g);
            boolean apart = g.foot >= 0 && gates.size() < 4;
            for (Gate o : gates) { apart &= o.side.distanceSq(g.side) > 80; }
            if (!apart) { continue; }
            g.back = Deck.reach(world, g.deck, new ArrayList<BlockPos>(), new HashMap<BlockPos, Integer>(), 0, false);
            g.way = shore.flood(g.foot);
            gates.add(g);
        }
    }

    private int foot(Shore s, Gate g) {
        Vec3d v = Ships.world(ship, new Vec3d(g.side.getX() + 0.5, g.side.getY(), g.side.getZ() + 0.5));
        int x = MathHelper.floor(v.x), z = MathHelper.floor(v.z);
        for (int[] d : new int[][] {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) { if (s.kind(x + d[0], z + d[1]) != Shore.SHUT) { return s.at(x + d[0], z + d[1]); } }
        return -1;
    }

    /** The ground under the sky; a wooden pier is ground too, only trees are not. */
    private BlockPos quayside(int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, Math.min(250, world.getHeight(x, z) + 1), z);
        while (p.getY() > 1) {
            IBlockState s = world.getBlockState(p);
            if (s.getMaterial().isLiquid()) { return p.up(); }
            if (s.getMaterial() != Material.LEAVES && !s.getBlock().isWood(world, p)) {
                AxisAlignedBB b = s.getCollisionBoundingBox(world, p);
                // On a slab one stands in the block itself, not above it.
                if (b != null) { return b.maxY <= 0.55 ? p.toImmutable() : p.up(); }
            }
            p.setY(p.getY() - 1);
        }
        return new BlockPos(x, 64, z);
    }

    private void ground(Shore s, int i, AxisAlignedBB b) {
        int x = s.x(i), z = s.z(i);
        if (!world.isBlockLoaded(new BlockPos(x, 64, z))) { return; }
        BlockPos p = quayside(x, z);
        IBlockState under = world.getBlockState(p.down());
        s.feet[i] = p.getY();
        AxisAlignedBB low = Deck.box(world, p);
        if (low != null && low.maxY > 0.55 || Deck.box(world, p.up()) != null || world.getBlockState(p).getMaterial().isLiquid()) { return; }
        if (under.getMaterial() == Material.LAVA || under.getMaterial() == Material.FIRE || under.getMaterial() == Material.CACTUS) { return; }
        // The top of a fence or a wall is no place for feet.
        AxisAlignedBB sole = Deck.box(world, p.down());
        if (sole != null && sole.maxY > 1.01) { return; }
        // Through her planks nobody swims.
        if (x + 1 > b.minX && x < b.maxX && z + 1 > b.minZ && z < b.maxZ) {
            for (double y : new double[] {-1.2, -0.3, 0.6}) { Vec3d v = Ships.local(ship, new Vec3d(x + 0.5, p.getY() + y, z + 0.5)); if (Deck.box(world, new BlockPos(v)) != null) { return; } }
        }
        s.kind[i] = under.getMaterial().isLiquid() ? Shore.WATER : Shore.LAND;
    }

    // ---- over the side

    private static final int WALK = 0, SWIM = 1, CLIMB = 2, DECK = 3, DROP = 4;

    /** Somebody on his way to his place or ashore. The way is laid block by block, so he is led along it and nothing can push him off. */
    static final class Mover {
        final EntityLivingBase e;
        final boolean out;
        final Gate gate;
        final List<double[]> way = new ArrayList<double[]>();
        /** How many steps it is to the rail; whoever is nearer to it goes first. */
        int step, rail;
        double fall;
        /** Where he is on his way; the ship pushes everybody off her planks, so his own position does not tell. */
        double x, y, z;
        Mover(EntityLivingBase e, Gate g, boolean out) { this.e = e; this.gate = g; this.out = out; }
    }
    final List<Mover> moving = new ArrayList<Mover>();

    boolean moves(Entity e) { for (Mover v : moving) { if (v.e == e) { return true; } } return false; }

    /** On board from where he stands, if there is a way for him. */
    boolean board(EntityLivingBase e) {
        BlockPos p = places.get(e.getUniqueID());
        if (p == null || shore == null || moves(e)) { return false; }
        int i = shore.at(MathHelper.floor(e.posX), MathHelper.floor(e.posZ));
        if (i < 0 || Math.abs(shore.feet[i] - e.posY) > 2.5) { return false; }
        Gate g = gate(i, null, p);
        if (g == null || g.way.cost[i] > 75) { return false; }
        Mover v = new Mover(e, g, false);
        for (int[] c : shore.way(g.way, i)) { v.way.add(new double[] {c[3] == Shore.WATER ? SWIM : WALK, c[0] + 0.5, c[3] == Shore.WATER ? c[1] - 1.45 : c[1], c[2] + 0.5}); }
        double top = rail(g);
        v.rail = v.way.size();
        v.way.add(new double[] {CLIMB, g.side.getX() + 0.5, top, g.side.getZ() + 0.5});
        v.way.add(new double[] {CLIMB, g.deck.getX() + 0.5, top, g.deck.getZ() + 0.5});
        List<BlockPos> l = new ArrayList<BlockPos>();
        for (BlockPos q = p; q != null && !q.equals(g.deck); q = g.back.get(q)) { l.add(0, q); }
        l.add(0, g.deck);
        for (BlockPos q : l) { v.way.add(new double[] {DECK, q.getX() + 0.5, q.getY() + floor(q), q.getZ() + 0.5}); }
        begin(v);
        return true;
    }

    /** Ashore; false when there is no way. */
    boolean land(EntityLivingBase e, BlockPos to) {
        if (shore == null || moves(e)) { return false; }
        Vec3d here = Ships.local(ship, new Vec3d(e.posX, e.posY, e.posZ));
        BlockPos p = places.get(e.getUniqueID());
        if (p == null) { p = new BlockPos(here.x, here.y + 0.3, here.z); }
        Gate g = gate(-1, p, null);
        if (g == null) { if (fleet.trace) { LogWriter.info("RWFLEET no way for " + e.getName() + " from " + p + " to any of " + gates.size() + " gates, first " + gates.get(0).deck + " knows " + gates.get(0).back.size()); } return false; }
        int best = -1;
        double low = 1e9;
        for (int i = 0; i < shore.kind.length; i++) {
            if (shore.kind[i] != Shore.LAND || taken.contains(i) || !g.way.reaches(i)) { continue; }
            double d = g.way.cost[i] * 0.6 + Math.hypot(shore.x(i) - to.getX(), shore.z(i) - to.getZ());
            if (d < low) { low = d; best = i; }
        }
        if (best < 0) { if (fleet.trace) { LogWriter.info("RWFLEET no land for " + e.getName() + " by the gate " + g.deck); } return false; }
        for (int dx = -1; dx <= 1; dx++) { for (int dz = -1; dz <= 1; dz++) { if (e instanceof AbstractHorse || (dx & dz) == 0) { taken.add(shore.at(shore.x(best) + dx, shore.z(best) + dz)); } } }
        Mover v = new Mover(e, g, true);
        for (BlockPos q = p; q != null; q = q.equals(g.deck) ? null : g.off.get(q)) { v.way.add(new double[] {DECK, q.getX() + 0.5, q.getY() + floor(q), q.getZ() + 0.5}); }
        double top = rail(g);
        v.rail = v.way.size();
        v.way.add(new double[] {CLIMB, g.deck.getX() + 0.5, top, g.deck.getZ() + 0.5});
        v.way.add(new double[] {CLIMB, g.side.getX() + 0.5, top, g.side.getZ() + 0.5});
        List<int[]> l = shore.way(g.way, best);
        Collections.reverse(l);
        int[] f = l.get(0);
        // Into the water he jumps; to dry ground he lets himself down.
        v.way.add(new double[] {f[3] == Shore.WATER ? DROP : CLIMB + 10, f[0] + 0.5, f[3] == Shore.WATER ? f[1] - 1.45 : f[1], f[2] + 0.5});
        for (int[] c : l) { v.way.add(new double[] {c[3] == Shore.WATER ? SWIM : WALK, c[0] + 0.5, c[3] == Shore.WATER ? c[1] - 1.45 : c[1], c[2] + 0.5}); }
        begin(v);
        return true;
    }
    private final Set<Integer> taken = new HashSet<Integer>();

    private double floor(BlockPos q) { AxisAlignedBB b = Deck.box(world, q); return b != null && b.maxY < 0.6 ? b.maxY : 0; }
    private double rail(Gate g) {
        double top = 0;
        for (EnumFacing f : EnumFacing.HORIZONTALS) { if (g.side.getX() * f.getFrontOffsetX() + g.side.getZ() * f.getFrontOffsetZ() > g.deck.getX() * f.getFrontOffsetX() + g.deck.getZ() * f.getFrontOffsetZ()) { AxisAlignedBB b = Deck.box(world, g.deck.offset(f)); if (b != null) { top = Math.max(top, b.maxY); } } }
        return g.deck.getY() + top + 0.05;
    }

    /** The way over the side that is nearest for him and not crowded: from a place ashore, or from one on deck. */
    private Gate gate(int i, BlockPos p, BlockPos to) {
        Gate best = null;
        double low = 1e9;
        for (Gate g : gates) {
            if (i >= 0 ? !g.way.reaches(i) || !g.back.containsKey(to) : !g.off.containsKey(p)) { continue; }
            double d = i >= 0 ? g.way.cost[i] : Math.sqrt(p.distanceSq(g.deck));
            for (Mover v : moving) { if (v.gate == g) { d += 2.5; } }
            if (d < low) { low = d; best = g; }
        }
        return best;
    }

    /** Whoever hangs at her side for too long is pulled up. */
    void haul() { for (int k = 0; k < moving.size(); k++) { Mover v = moving.get(k); if (!v.out) { end(v); moving.remove(k--); back(v.e); LogWriter.info("RWFLEET " + v.e.getName() + " is pulled aboard " + name() + ", step " + v.step + " of " + v.way.size()); fleet.arrived(this, v.e, false); } } }

    /** She sails off: whoever climbs already is pulled up, whoever is still in the water or on land stays behind. */
    void castOff() {
        for (int k = 0; k < moving.size(); k++) {
            Mover v = moving.get(k);
            if (v.out) { continue; }
            end(v);
            moving.remove(k--);
            if (v.step >= v.rail) { back(v.e); fleet.arrived(this, v.e, false); }
        }
    }

    /** His place is free again. */
    void vacate(UUID k) { BlockPos p = places.remove(k); in.remove(k); if (p != null) { room.add(p); } }

    private void begin(Mover v) {
        Vec3d s = new Vec3d(v.e.posX, v.e.posY, v.e.posZ);
        if (v.e.isRiding()) { v.e.dismountRidingEntity(); }
        v.x = s.x; v.y = s.y; v.z = s.z;
        moving.add(v);
        if (v.e instanceof EntityNPCInterface) { ((EntityNPCInterface) v.e).rwLed = true; }
        if (v.e instanceof EntityLiving) { ((EntityLiving) v.e).getNavigator().clearPath(); }
    }
    private void end(Mover v) {
        if (v.e instanceof EntityNPCInterface) { EntityNPCInterface n = (EntityNPCInterface) v.e; n.rwLed = false; n.rwClimbs(false); }
        v.e.fallDistance = 0;
        v.e.motionX = v.e.motionY = v.e.motionZ = 0;
    }
    void dismiss() { for (Mover v : moving) { end(v); } moving.clear(); }

    private void move() {
        if (fleet.trace && moving.size() > 0 && world.getTotalWorldTime() % 100 == 0) { Mover v = moving.get(0); LogWriter.info("RWFLEET first of " + moving.size() + ": step " + v.step + "/" + v.way.size() + " rail " + v.rail + " at " + (int) v.x + " " + (int) v.y + " " + (int) v.z); }
        for (int k = 0; k < moving.size(); k++) {
            Mover v = moving.get(k);
            if (v.e.isDead || !v.e.isEntityAlive() || v.e.world != world) { end(v); moving.remove(k--); if (v.e.isDead || v.out) { in.remove(v.e.getUniqueID()); } continue; }
            if (advance(v)) { continue; }
            end(v);
            moving.remove(k--);
            fleet.arrived(this, v.e, v.out);
        }
    }

    private Vec3d point(double[] p) { return p[0] == DECK || p[0] == CLIMB ? Ships.world(ship, new Vec3d(p[1], p[2], p[3])) : new Vec3d(p[1], p[2], p[3]); }

    private boolean advance(Mover v) {
        EntityLivingBase e = v.e;
        boolean horse = e instanceof AbstractHorse;
        e.fallDistance = 0;
        e.motionX = e.motionY = e.motionZ = 0;
        if (v.step >= v.way.size()) { return false; }
        double[] p = v.way.get(v.step);
        int mode = (int) p[0];
        // One after the other up the same side.
        if (!v.out && mode != DECK || v.out && mode != WALK && mode != SWIM) {
            for (Mover o : moving) {
                if (o == v || o.gate != v.gate || o.out != v.out || o.step >= o.way.size()) { continue; }
                int mine = v.rail - v.step, his = o.rail - o.step;
                boolean before = his < mine || his == mine && moving.indexOf(o) < moving.indexOf(v);
                double gap = o.e instanceof AbstractHorse || horse ? 2.6 : 1.5;
                if (before && (o.x - v.x) * (o.x - v.x) + (o.y - v.y) * (o.y - v.y) + (o.z - v.z) * (o.z - v.z) < gap * gap) { return true; }
            }
        }
        double left = mode == WALK ? horse ? 0.3 : 0.22 : mode == SWIM ? horse ? 0.2 : 0.17 : mode == DECK ? 0.2 : mode == DROP ? v.fall = Math.min(1.2, v.fall + 0.08) : 0.15;
        double x = v.x, y = v.y, z = v.z;
        for (int guard = 0; guard < 6 && left > 1e-4 && v.step < v.way.size(); guard++) {
            p = v.way.get(v.step);
            Vec3d t = point(p);
            double dx = t.x - x, dy = t.y - y, dz = t.z - z, flat = Math.sqrt(dx * dx + dz * dz);
            boolean steep = p[0] == CLIMB || p[0] == DROP || p[0] == CLIMB + 10;
            double d = steep ? Math.sqrt(flat * flat + dy * dy) : flat;
            if (!steep) { y += Math.max(-0.3, Math.min(0.3, dy)); }
            if (d <= left) { x = t.x; z = t.z; if (steep) { y = t.y; } left -= d; if (!steep && Math.abs(t.y - y) > 0.3) { break; } v.step++; continue; }
            x += dx / d * left;
            z += dz / d * left;
            if (steep) { y += dy / d * left; }
            left = 0;
        }
        double mx = x - v.x, mz = z - v.z;
        v.x = x; v.y = y; v.z = z;
        e.setPosition(x, y, z);
        e.onGround = mode != DROP;
        if (mx * mx + mz * mz > 1e-3) {
            float yaw = (float) Math.toDegrees(Math.atan2(-mx, mz));
            e.rotationYaw = e.rotationYawHead = e.renderYawOffset = yaw;
        } else if (mode == CLIMB) {
            Vec3d d = Ships.world(ship, new Vec3d(v.gate.deck.getX() + 0.5, 0, v.gate.deck.getZ() + 0.5));
            e.rotationYaw = e.rotationYawHead = e.renderYawOffset = (float) Math.toDegrees(Math.atan2(v.x - d.x, d.z - v.z));
        }
        e.rotationPitch = 0;
        if (e instanceof EntityNPCInterface) { ((EntityNPCInterface) e).rwClimbs(mode == CLIMB || mode == CLIMB + 10); }
        return v.step < v.way.size();
    }

    // ---- the tick

    /** Whether he is on board: at his post, or on her planks. */
    boolean aboard(Entity e) { UUID s = Ships.stationed(e); return s != null ? s.equals(id) : !moves(e) && Ships.under(e) == ship; }

    void post(EntityLivingBase e) { BlockPos p = places.get(e.getUniqueID()); if (p != null && !Ships.station(e, ship, p, bow)) { Vec3d v = Ships.world(ship, new Vec3d(p.getX() + 0.5, p.getY() + 0.05, p.getZ() + 0.5)); e.setPositionAndUpdate(v.x, v.y, v.z); } }
    void back(EntityLivingBase e) { BlockPos p = places.get(e.getUniqueID()); if (p != null) { Vec3d v = Ships.world(ship, new Vec3d(p.getX() + 0.5, p.getY() + 0.05, p.getZ() + 0.5)); e.setPositionAndUpdate(v.x, v.y, v.z); e.fallDistance = 0; } }

    void tick() {
        if (!there()) { return; }
        move();
        // Again and again: a captain who comes back to life takes the wheel too.
        if (fleet.wheels() && stage != Stage.CREW && (!held || world.getTotalWorldTime() % 40 == 0)) { held = true; Ships.steer(world, id, bow, () -> { double[] a = steer(); asked = a; return a; }); }
    }
    private boolean held;
    /** What was asked of her last, for the tests. */
    private double[] asked = {0, 0, 0};
    void release() { dismiss(); if (held) { held = false; Ships.steer(world, id, bow, null); } }

    // ---- the course

    private final List<double[]> marks = new ArrayList<double[]>();
    private int leg, sinceMove, astern, still, hits, wait, patience, idle;
    private double lx, lz;
    double speed;
    private int[] end;
    private final Map<Long, Byte> sea = new HashMap<Long, Byte>();
    private BlockPos aim;
    private boolean landing;

    /** Lays a course to the water nearest to this place, as far as it is known. */
    void course(BlockPos to) {
        aim = to;
        landing = false;
        stage = Stage.SAIL;
        lay(to.getX(), to.getZ());
        backing = 0;
        sinceMove = hits = astern = wait = 0;
        from = at();
        lx = from.x; lz = from.z;
        // From a beach she goes out the way she came in, and turns where there is room.
        if (fleet instanceof Ferry) {
            Vec3d h = heading();
            freightHelm.start(h.x, h.z);
        } else if (off() > 60) { backing = 700; }
    }

    private void lay(double tx, double tz) {
        AxisAlignedBB b = Ships.bounds(ship);
        level = level();
        draught = Math.max(2, MathHelper.ceil(level + 1 - b.minY));
        sea.clear();
        Vec3d c = at();
        final int sx = SeaWay.cell(c.x), sz = SeaWay.cell(c.z), ring = halfWide > 3 ? halfWide > 11 ? 2 : 1 : 0;
        SeaWay.Chart chart = (x, z) -> cost(x, z, ring, Math.max(Math.abs(x - sx), Math.abs(z - sz)) <= 2);
        List<int[]> way = SeaWay.find(chart, sx, sz, SeaWay.cell(tx), SeaWay.cell(tz), 9000), l = SeaWay.straight(chart, way);
        marks.clear();
        for (int i = 1; i < l.size(); i++) { marks.add(new double[] {SeaWay.mid(l.get(i)[0]), SeaWay.mid(l.get(i)[1])}); }
        if (marks.isEmpty()) { marks.add(new double[] {c.x, c.z}); }
        end = way.get(way.size() - 1);
        leg = 0;
        LogWriter.info("RWFLEET " + name() + " course from " + Math.round(c.x) + " " + Math.round(c.z) + " to " + Math.round(tx) + " " + Math.round(tz) + ": " + way.size() + " cells, " + marks.size() + " legs, ends at " + (int) SeaWay.mid(end[0]) + " " + (int) SeaWay.mid(end[1]) + ", draught " + draught + ", beam " + Math.round(halfWide * 2));
    }

    private final FreightHelm freightHelm = new FreightHelm();
    private int backing, push = -1;
    private Vec3d from = Vec3d.ZERO;
    private Vec3d heading() { Vec3d c = at(); return Ships.world(ship, middle.addVector(bow.getFrontOffsetX() * 8, 0, bow.getFrontOffsetZ() * 8)).subtract(c); }
    /** How far her bow is off the course. */
    private double off() { Vec3d c = at(), h = heading(); double[] m = marks.get(leg); return Math.abs(error(h.x, h.z, m[0] - c.x, m[1] - c.z)); }
    boolean lies() { return stage != Stage.SAIL; }
    /** She turns, backs or lies: another has to keep away from her. */
    boolean swings() { return stage == Stage.SAIL && (backing > 0 || astern > 0 || off() > 25); }

    /** Where the course ends just now; the land round it is wanted. */
    BlockPos ahead() { return end == null ? null : new BlockPos(SeaWay.mid(end[0]), 64, SeaWay.mid(end[1])); }
    double left() { if (marks.isEmpty()) { return 0; } Vec3d c = at(); double d = 0, x = c.x, z = c.z; for (int i = leg; i < marks.size(); i++) { d += Math.hypot(marks.get(i)[0] - x, marks.get(i)[1] - z); x = marks.get(i)[0]; z = marks.get(i)[1]; } return d; }

    private int level() {
        AxisAlignedBB b = Ships.bounds(ship);
        for (int[] o : new int[][] {{-3, 0}, {3, 0}, {0, -3}, {0, 3}}) {
            int x = MathHelper.floor((o[0] < 0 ? b.minX : o[0] > 0 ? b.maxX : (b.minX + b.maxX) / 2) + o[0]), z = MathHelper.floor((o[1] < 0 ? b.minZ : o[1] > 0 ? b.maxZ : (b.minZ + b.maxZ) / 2) + o[1]);
            BlockPos p = Places.surface(world, x, z).down();
            if (world.getBlockState(p).getMaterial() == Material.WATER) { return p.getY(); }
        }
        return world.getSeaLevel() - 1;
    }

    private double cost(int x, int z, int ring, boolean near) {
        byte k = raw(x, z);
        if (k == 0) { return -1; }
        double c = k == 1 ? 1 : 7;
        for (int dx = -ring - 1; dx <= ring + 1; dx++) { for (int dz = -ring - 1; dz <= ring + 1; dz++) {
            if (raw(x + dx, z + dz) != 0) { continue; }
            if (Math.max(Math.abs(dx), Math.abs(dz)) <= ring) { if (!near) { return -1; } c = 6; } else { c = Math.max(c, 2.5); }
        } }
        return c;
    }

    /** 0 land or shallows, 1 deep water, 2 nobody knows yet. */
    private byte raw(int x, int z) {
        long k = (long) x << 32 | z & 0xFFFFFFFFL;
        Byte b = sea.get(k);
        if (b != null) { return b; }
        int bx = x * SeaWay.CELL, bz = z * SeaWay.CELL;
        byte v = 1;
        if (!world.isBlockLoaded(new BlockPos(bx, 64, bz))) { v = BiomeDictionary.hasType(world.getBiomeProvider().getBiome(new BlockPos(bx + 4, 64, bz + 4)), BiomeDictionary.Type.OCEAN) ? (byte) 1 : (byte) 2; }
        else if (fleet.moored(this, bx + 4, bz + 4, 3)) { v = 0; }
        else { for (int[] o : new int[][] {{4, 4}, {1, 1}, {6, 1}, {1, 6}, {6, 6}}) { if (!deep(bx + o[0], bz + o[1])) { v = 0; break; } } }
        sea.put(k, v);
        return v;
    }

    private boolean deep(int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = level + 2; y > level - draught; y--) {
            Material m = world.getBlockState(p.setPos(x, y, z)).getMaterial();
            if (y > level ? m.blocksMovement() : m != Material.WATER) { return false; }
        }
        return true;
    }

    /** The best beach near the end of the course: close to the goal, close to deep water and with open land behind. */
    private boolean beach(BlockPos goal) {
        Vec3d c = at();
        int ring = halfWide > 3 ? halfWide > 11 ? 2 : 1 : 0;
        // The ships land side by side as they came, none cuts across the others.
        Vec3d mid = fleet.centre();
        double al = Math.max(1, Math.hypot(goal.getX() - mid.x, goal.getZ() - mid.z)), ax = (goal.getX() - mid.x) / al, az = (goal.getZ() - mid.z) / al, mine = (c.x - mid.x) * -az + (c.z - mid.z) * ax;
        double low = 1e9;
        double[] mark = null;
        BlockPos at = null;
        Map<Long, BlockPos> top = new HashMap<Long, BlockPos>();
        sea.clear();
        for (int x = end[0] - 9; x <= end[0] + 9; x++) { for (int z = end[1] - 9; z <= end[1] + 9; z++) {
            if (raw(x, z) != 1 || cost(x, z, ring, false) < 0) { continue; }
            double mx = SeaWay.mid(x), mz = SeaWay.mid(z);
            for (int a = 0; a < 16; a++) {
                double dx = Math.cos(a * Math.PI / 8), dz = Math.sin(a * Math.PI / 8);
                for (int r = 6; r <= halfLong + 26; r += 2) {
                    BlockPos p = top(top, mx + dx * r, mz + dz * r);
                    if (p == null) { break; }
                    if (world.getBlockState(p.down()).getMaterial().isLiquid()) { continue; }
                    double d = Math.hypot(p.getX() - goal.getX(), p.getZ() - goal.getZ());
                    double s = d + Math.max(0, r - halfLong) * 2 + Math.max(0, 45 - d) * 4 + Math.hypot(mx - c.x, mz - c.z) * 0.15 + Math.abs((p.getX() - mid.x) * -az + (p.getZ() - mid.z) * ax - mine) * 0.35 + Math.max(0, p.getY() - level - 2) * 12 + fleet.crowd(this, p, c);
                    double[] g = War.dir(p, goal);
                    if (s < low) {
                        double y = p.getY();
                        for (int i = 3; i <= 24 && s < low; i += 3) { BlockPos q = top(top, p.getX() + g[0] * i, p.getZ() + g[1] * i); if (q == null || world.getBlockState(q.down()).getMaterial().isLiquid()) { s += i > d ? 0 : 9; } else { s += Math.max(0, Math.abs(q.getY() - y) - 2) * 3; y = q.getY(); } }
                    }
                    if (s < low) { low = s; mark = new double[] {mx, mz}; at = p; }
                    break;
                }
            }
        } }
        if (at == null) { return false; }
        quay = at;
        landing = true;
        LogWriter.info("RWFLEET " + name() + " beach " + at + " from " + (int) mark[0] + " " + (int) mark[1] + ", worth " + Math.round(low));
        lay(mark[0], mark[1]);
        marks.set(marks.size() - 1, mark);
        return true;
    }

    private BlockPos top(Map<Long, BlockPos> known, double x, double z) {
        int bx = MathHelper.floor(x) & ~1, bz = MathHelper.floor(z) & ~1;
        long k = (long) bx << 32 | bz & 0xFFFFFFFFL;
        if (!known.containsKey(k)) { known.put(k, world.isBlockLoaded(new BlockPos(bx, 64, bz)) ? Places.surface(world, bx, bz) : null); }
        return known.get(k);
    }

    /** Whether the course still holds with what is known by now. */
    private boolean holds() {
        sea.clear();
        Vec3d c = at();
        double x = c.x, z = c.z, far = 0;
        for (int i = leg; i < marks.size() && far < 90; i++) {
            double[] m = marks.get(i);
            double d = Math.hypot(m[0] - x, m[1] - z);
            for (double k = 12; k < d && far + k < 90; k += 6) { if (raw(SeaWay.cell(x + (m[0] - x) * k / d), SeaWay.cell(z + (m[1] - z) * k / d)) == 0 && k < d - 8) { return false; } }
            far += d;
            x = m[0]; z = m[1];
        }
        return true;
    }

    /** One tick at the wheel. */
    private double[] steer() {
        if (ship == null || fleet.skipper(this) == null || stage != Stage.SAIL && stage != Stage.BEACH) { return new double[] {0, 0, 1}; }
        Vec3d c = at(), n = Ships.world(ship, middle.addVector(bow.getFrontOffsetX() * 8, 0, bow.getFrontOffsetZ() * 8));
        double hx = n.x - c.x, hz = n.z - c.z;
        speed = Ships.speed(id);
        if (++sinceMove >= 100) {
            // Scraping along a bank is no way to get on either.
            boolean stuck = Math.hypot(c.x - lx, c.z - lz) < (Math.abs(speed) < 0.03 ? 5 : 2.5) && wait == 0;
            if (fleet instanceof Ferry && freightHelm.turned(hx, hz)) { stuck = false; }
            sinceMove = 0; lx = c.x; lz = c.z;
            // Two that have run into each other: the first goes on, the other makes room.
            int row = stuck ? fleet.tangled(this, hx, hz) : 0;
            if (row != 0) { hits++; push = row = hits % 4 > 1 ? -row : row; astern = 100; LogWriter.info("RWFLEET " + name() + " is tangled with another, goes " + (row > 0 ? "ahead" : "astern")); }
            else if (stuck && stage == Stage.SAIL && astern <= 0) { push = -1; backing = 0; hits++; astern = fleet instanceof Ferry ? 60 : 90 + 30 * (hits % 3); LogWriter.info("RWFLEET " + name() + " has run aground at " + Math.round(c.x) + " " + Math.round(c.z)); }
        }
        if (astern > 0) {
            if (--astern == 0) { if (landing) { landing = false; if (hits > 3) { stage = Stage.BEACH; quay = quay == null ? aim : quay; } } if (stage == Stage.SAIL) { lay(aim.getX(), aim.getZ()); } }
            return new double[] {push, push > 0 || fleet.near(this, 1.1) ? 0 : hits % 2 == 0 ? 0.6 : -0.6, 0};
        }
        if (stage == Stage.SAIL && fleet.waits(this) && idle < 600) {
            wait = 1;
            // Whoever waits side by side with the one that turns is in her way: she makes room. And nobody waits for ever.
            int row = ++idle % 160 == 0 ? fleet.tangled(this, hx, hz) : 0;
            if (row == 0) { return new double[] {0, 0, 1}; }
            push = idle / 160 % 2 == 1 ? row : -row;
            astern = 100;
            LogWriter.info("RWFLEET " + name() + " makes room, goes " + (push > 0 ? "ahead" : "astern"));
            return new double[] {push, 0, 0};
        }
        if (idle > 0 && (idle < 600 || ++idle > 1000)) { idle = 0; }
        if (backing > 0) {
            wait = 0;
            if (--backing == 0 || Math.hypot(c.x - from.x, c.z - from.z) > halfLong + 22) { backing = 0; lay(aim.getX(), aim.getZ()); }
            return new double[] {-1, 0, 0};
        }
        if (stage == Stage.BEACH) {
            AxisAlignedBB b = Ships.bounds(ship);
            double gap = Math.hypot(Math.max(0, Math.max(b.minX - quay.getX(), quay.getX() - b.maxX)), Math.max(0, Math.max(b.minZ - quay.getZ(), quay.getZ() - b.maxZ)));
            double approach = error(hx, hz, quay.getX() - c.x, quay.getZ() - c.z);
            if (fleet instanceof Ferry && gap >= 2.5 && Math.abs(approach) > 15 && wait < 700) {
                // A slow pivot is not a landing. Count only ticks without rotation towards the timeout.
                still = 0;
                double rate = Ships.turning(id);
                if (Math.abs(rate) < 0.01) { wait++; }
                return freightHelm.drive(approach, speed, rate, Ships.turns(id), 0.35);
            }
            still = Math.abs(speed) < 0.02 ? still + 1 : 0;
            if (++wait > 60 && still > 30 || gap < 2.5 || wait > 700) {
                if (Math.abs(speed) > 0.01 && wait < 900) { return new double[] {0, 0, 1}; }
                wait = still = 0;
                fleet.beached(this);
                return new double[] {0, 0, 1};
            }
            if (fleet instanceof Ferry) {
                return freightHelm.drive(approach, speed, Ships.turning(id), Ships.turns(id), gap > 14 ? 0.6 : 0.35);
            }
            return new double[] {gap > 14 ? 0.6 : 0.35, wheel(hx, hz, quay.getX() - c.x, quay.getZ() - c.z), 0};
        }
        // The land comes into sight: look for the best beach, and mind what nobody knew before.
        double far = Math.hypot(SeaWay.mid(end[0]) - c.x, SeaWay.mid(end[1]) - c.z);
        if (sinceMove % 50 == 25 && backing <= 0) {
            if (!landing && far < 220 && loaded(end)) { if (!beach(aim) && far < 40) { lay(aim.getX(), aim.getZ()); if (++hits > 6) { quay = aim; stage = Stage.BEACH; } } }
            else if (!holds()) { double[] m = landing ? marks.get(marks.size() - 1) : new double[] {aim.getX(), aim.getZ()}; lay(m[0], m[1]); }
        }
        double[] m = marks.get(leg);
        while (leg < marks.size() - 1 && Math.hypot(m[0] - c.x, m[1] - c.z) < Math.max(12, halfLong * 0.7)) { m = marks.get(++leg); }
        double d = Math.hypot(m[0] - c.x, m[1] - c.z);
        if (leg == marks.size() - 1 && d < Math.max(10, halfLong * 0.5)) { if (landing) { stage = Stage.BEACH; wait = still = 0; } return new double[] {0, 0, 1}; }
        double w = wheel(hx, hz, m[0] - c.x, m[1] - c.z), off = Math.abs(error(hx, hz, m[0] - c.x, m[1] - c.z));
        // Two ships do not go through the same narrows side by side.
        if (fleet.yields(this, hx, hz) && ++patience < 400) { wait = 1; return new double[] {0, w, 1}; }
        wait = 0;
        if (patience >= 400 && ++patience > 700) { patience = 0; }
        double slow = off > 80 ? 0.45 : off > 35 ? 0.7 : fleet.leads(this) ? 0.5 : 1;
        double ahead = leg == marks.size() - 1 ? Math.min(slow, Math.max(0.35, d / 60)) : slow;
        if (fleet instanceof Ferry) {
            return freightHelm.drive(error(hx, hz, m[0] - c.x, m[1] - c.z), speed, Ships.turning(id), Ships.turns(id), ahead);
        }
        return new double[] {ahead, w, 0};
    }

    private boolean loaded(int[] c) { for (int x = -7; x <= 7; x += 7) { for (int z = -7; z <= 7; z += 7) { if (!world.isBlockLoaded(new BlockPos(SeaWay.mid(c[0] + x), 64, SeaWay.mid(c[1] + z)))) { return false; } } } return true; }
    static double error(double hx, double hz, double wx, double wz) { return MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(-hz, hx) - Math.atan2(-wz, wx))); }
    private double wheel(double hx, double hz, double wx, double wz) { return SeaWay.wheel(error(hx, hz, wx, wz), Ships.turning(id), Ships.turns(id)); }

    void lands() { taken.clear(); stage = Stage.LAND; }
    String name() { return fleet.t.name + "/" + id.toString().substring(0, 4); }
    String state() { return id.toString().substring(0, 4) + " " + stage + " " + in.size() + "/" + places.size() + (moving.isEmpty() ? "" : " moving " + moving.size()) + (ship == null ? " gone" : " at " + new BlockPos(at()).toString().replaceAll("BlockPos|[{}]", "") + " v " + Math.round(speed * 100) / 100.0) + (stage == Stage.SAIL ? " left " + Math.round(left()) + String.format(java.util.Locale.ROOT, " asks %.2f %.2f %.0f leg %d/%d back %d/%d off %.0f patience %d", asked[0], asked[1], asked[2], leg, marks.size(), backing, astern, off(), patience) : ""); }
}
