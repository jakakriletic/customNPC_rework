package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.common.BiomeDictionary;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;

/** M22.3: the ships of a general, from the first man who climbs aboard to the last who runs up the beach. The mod with the ships is not required: without it nothing here happens. */
class Fleet {
    /** Ships so far from the muster are his to take. */
    private static final int NEAR = 160;

    final Team t;
    final List<Vessel> ships = new ArrayList<Vessel>();
    private final Map<UUID, Integer> lost = new HashMap<UUID, Integer>();
    private final Map<Vessel, Integer> since = new HashMap<Vessel, Integer>();
    private final Set<UUID> late = new HashSet<UUID>();
    private boolean loaded;
    private int told;
    final boolean trace = Boolean.getBoolean("rework.smart.fleet");

    Fleet(Team t) { this.t = t; }

    boolean any() { load(); return !ships.isEmpty(); }
    /** While they board, sail and land, the horses go where the fleet leads them. */
    boolean busy() { War.Phase p = t.war.on() ? t.war.phase() : null; return p == War.Phase.EMBARK || p == War.Phase.SAIL || p == War.Phase.LAND; }

    // ---- whether it takes ships

    /** Whether there is a sea between two places that one does not simply swim. */
    static boolean across(final World w, BlockPos a, BlockPos b) {
        final Map<Long, Boolean> known = new HashMap<Long, Boolean>();
        SeaWay.Chart wet = (x, z) -> {
            long k = (long) x << 32 | z & 0xFFFFFFFFL;
            Boolean v = known.get(k);
            if (v == null) {
                BlockPos p = new BlockPos(SeaWay.mid(x), 64, SeaWay.mid(z));
                v = w.isBlockLoaded(p) ? w.getBlockState(Places.surface(w, p.getX(), p.getZ()).down()).getMaterial().isLiquid() : BiomeDictionary.hasType(w.getBiomeProvider().getBiome(p), BiomeDictionary.Type.OCEAN);
                known.put(k, v);
            }
            return v ? 1 : -1;
        };
        List<int[]> way = SeaWay.find((x, z) -> wet.cost(x, z) > 0 ? 8 : 1, SeaWay.cell(a.getX()), SeaWay.cell(a.getZ()), SeaWay.cell(b.getX()), SeaWay.cell(b.getZ()), 12000);
        double far = SeaWay.longest(wet, way);
        int[] e = way.get(way.size() - 1);
        boolean there = e[0] == SeaWay.cell(b.getX()) && e[1] == SeaWay.cell(b.getZ());
        LogWriter.info("RWFLEET way over land from " + a + " to " + b + ": " + way.size() + " cells" + (there ? "" : ", does not arrive") + ", longest swim " + Math.round(far));
        return far > 40 || !there;
    }

    // ---- the ships and who goes on which

    /** Takes the ships that lie near and gives everybody a place; what is in the way, or null. */
    String gather(Mind g, BlockPos muster) {
        clear();
        boolean sl = Talk.sl();
        if (!Ships.steers()) { return sl ? "brez ladijskega moda ne znamo čez morje" : "without the mod with the ships we cannot cross the sea"; }
        World w = g.npc.world;
        for (Mind m : t.live) { m.saddle.ready(); }
        List<EntityLivingBase> all = everybody();
        int men = 0, horses = 0, room = 0, fair = 0, foreign = 0;
        for (EntityLivingBase e : all) { if (e instanceof AbstractHorse) { horses++; } else { men++; } }
        List<Vessel> l = new ArrayList<Vessel>();
        final Vec3d c = new Vec3d(muster);
        List<Object> near = new ArrayList<Object>();
        for (Object s : Ships.all(w)) { if (Ships.sound(s) && gap(s, c) < NEAR) { near.add(s); } }
        Collections.sort(near, Comparator.comparingDouble(s -> gap(s, c)));
        for (Object s : near) {
            UUID k = Ships.id(s);
            String who = Ships.captain(k);
            boolean used = false;
            for (Team o : Teams.all()) { if (o != t) { for (Vessel v : o.war.fleet.ships) { used |= v.id.equals(k); } } }
            if (used || !who.isEmpty() && !who.equals("ALLY") || crewed(w, s)) { foreign++; continue; }
            Vessel v = new Vessel(this, w, k);
            if (!v.there() || !v.survey()) { continue; }
            LogWriter.info("RWFLEET " + v.name() + " " + (who.isEmpty() ? "nobody's" : who) + ", room for " + v.size() + " or " + v.horses() + " horses, " + Math.round(v.halfLong * 2) + " x " + Math.round(v.halfWide * 2));
            l.add(v);
            room += v.size();
            fair += v.fair();
            if (l.size() >= 6 || room >= men + horses * 9 && fair >= men + horses * 2) { break; }
        }
        if (l.isEmpty()) { return foreign > 0 ? (sl ? "tu so samo tuje ladje; pripelji nam svojo" : "only foreign ships here; bring us one of yours") : (sl ? "do tja je morje, ladje pa ni; pripelji jo sem k obali" : "there is a sea between and we have no ship; bring one to this shore"); }
        Collections.sort(l, Comparator.comparingInt(v -> -v.size()));
        ships.addAll(l);
        // One of the elite on every ship to steer her, then all the others where there is most room; horses go first, they need most.
        int k = 0, left = 0, grazing = 0;
        List<EntityLivingBase> order = new ArrayList<EntityLivingBase>();
        for (EntityLivingBase e : all) { if (e instanceof AbstractHorse) { order.add(e); } }
        for (EntityLivingBase e : all) { if (!(e instanceof AbstractHorse)) { if (k < ships.size() && Smart(e)) { ships.get(k++).place(e); } else { order.add(e); } } }
        while (ships.size() > Math.max(1, k)) { ships.remove(ships.size() - 1); }
        for (EntityLivingBase e : order) {
            Vessel best = null;
            boolean horse = e instanceof AbstractHorse;
            for (Vessel v : ships) { int n = horse ? v.horses() : v.size(); if (n > 0 && (!horse || v.size() > 9 + men / ships.size()) && (best == null || n > (horse ? best.horses() : best.size()))) { best = v; } }
            if (best == null || !best.place(e)) { if (!horse) { left++; } else { grazing++; } }
        }
        for (Vessel v : ships) { if (v.moor(muster)) { v.stage = Vessel.Stage.BOARD; } else { v.open(); v.stage = Vessel.Stage.FETCH; } since.put(v, 0); }
        save();
        t.report(g.npc.getName(), "na ladje! " + (ships.size() == 1 ? "Ena ladja" : ships.size() + " ladje") + ", " + men + " mož" + (horses > 0 ? " in " + horses + " konj" : "") + (left > 0 ? "; " + left + " mož ostane na kopnem" : "") + (grazing > 0 ? "; za " + grazing + " konj ni prostora" : ""));
        return null;
    }

    static double gap(Object s, Vec3d c) { AxisAlignedBB b = Ships.bounds(s); return b == null ? 1e9 : Math.hypot(Math.max(0, Math.max(b.minX - c.x, c.x - b.maxX)), Math.max(0, Math.max(b.minZ - c.z, c.z - b.maxZ))); }
    private static boolean Smart(EntityLivingBase e) { return e instanceof EntityNPCInterface && RoleSmart.on((EntityNPCInterface) e); }
    /** A player stands at her wheel or walks her deck who is not the one we serve. */
    private boolean crewed(World w, Object s) {
        for (EntityPlayer p : w.playerEntities) { if (!p.getUniqueID().equals(t.giver) && !p.isSpectator() && (Ships.under(p) == s || Ships.id(s).equals(Ships.stationed(p)))) { return true; } }
        return false;
    }

    /** The elite with the general first, their horses, the men. */
    private List<EntityLivingBase> everybody() {
        List<EntityLivingBase> l = new ArrayList<EntityLivingBase>();
        Mind g = t.general();
        if (g != null) { l.add(g.npc); }
        for (Mind m : t.live) { if (m != g && m.npc.isEntityAlive()) { l.add(m.npc); } }
        // The horses of those who fight on them first, in case there is not room for all.
        for (int k = 0; k < 2; k++) { for (Mind m : t.live) { WarPlan.Unit u = t.war.unit(m); if (u == WarPlan.Unit.INFANTRY || u == WarPlan.Unit.ASSASSIN ? k == 1 : k == 0) { AbstractHorse h = m.saddle.horse(); if (h != null && h.isEntityAlive()) { l.add(h); } } } }
        l.addAll(t.war.men);
        return l;
    }

    Vessel of(EntityLivingBase e) { for (Vessel v : ships) { if (v.places.containsKey(e.getUniqueID())) { return v; } } return null; }
    boolean aboard(EntityLivingBase e) { for (Vessel v : ships) { if (v.in.contains(e.getUniqueID())) { return true; } } return false; }

    /** Who steers her: one of the elite on board. */
    Mind skipper(Vessel v) { for (Mind m : t.live) { if (m.npc.isEntityAlive() && v.in.contains(m.npc.getUniqueID())) { return m; } } return null; }

    // ---- one second of the fleet

    /** On board with everybody; true when all ships are ready to sail. */
    boolean embark(Mind g, BlockPos muster, boolean home) {
        load();
        boolean all = !ships.isEmpty();
        List<EntityLivingBase> who = everybody();
        for (Vessel v : ships) {
            if (!v.there()) { continue; }
            BlockPos near = home && v.quay != null ? v.quay : muster;
            int age = since.containsKey(v) ? since.get(v) + 20 : 20;
            since.put(v, age);
            if (v.stage == Vessel.Stage.CREW || v.stage == Vessel.Stage.WAIT) { if (v.moor(near)) { v.stage = Vessel.Stage.BOARD; } else { v.open(); v.stage = Vessel.Stage.FETCH; } }
            if (v.stage == Vessel.Stage.FETCH) {
                all = false;
                Mind m = first(v);
                if (m == null) { continue; }
                if (v.in.contains(m.npc.getUniqueID())) { v.course(near); continue; }
                if (!v.moves(m.npc)) { m.saddle.down("to the ship"); if (!v.board(m.npc) && age > 1200) { v.in.add(m.npc.getUniqueID()); v.back(m.npc); LogWriter.info("RWFLEET " + m.npc.getName() + " could not reach " + v.name() + " and was set on her"); } }
                continue;
            }
            if (v.stage != Vessel.Stage.BOARD) { all = false; continue; }
            // She drifts a little as they come up her side.
            if (v.moving.isEmpty() && age % 200 == 0) { v.moor(near); }
            int missing = 0;
            for (EntityLivingBase e : who) {
                if (!v.places.containsKey(e.getUniqueID()) || v.in.contains(e.getUniqueID())) { continue; }
                missing++;
                if (v.moves(e)) { continue; }
                Mind m = e instanceof EntityNPCInterface ? mind(e) : null;
                // Called to the ships nobody runs after somebody else any more; he only defends himself.
                if (m != null && m.fight.busy()) { EntityLivingBase f = m.fight.target(); if (f != null && f.isEntityAlive() && (f.getDistanceSq(e) < 49 || age < 200) && age < 1600) { continue; } m.fight.drop(); }
                if (m != null && m.saddle.mounted()) { m.saddle.down("on board"); }
                if (v.board(e)) { if (m != null) { m.body.halt(); } continue; }
                // His own ship is elsewhere, but he stands beside another that has room.
                if (m == null && !(e instanceof AbstractHorse) && age % 60 == 0 && !e.isRiding()) {
                    for (Vessel o : ships) {
                        if (o == v || o.stage != Vessel.Stage.BOARD || o.size() == 0 || o.places.size() >= o.fair() * 2 || !o.place(e)) { continue; }
                        if (o.board(e)) { v.leave(e); break; }
                        o.leave(e);
                    }
                    if (v.moves(e) || !v.places.containsKey(e.getUniqueID())) { continue; }
                }
                // A horse comes when it is whistled for.
                if (e instanceof AbstractHorse && age > 200 && age < 1500 && age % 200 == 0 && v.quay != null && !e.isBeingRidden() && e.getDistanceSq(v.quay) > 36) { ((AbstractHorse) e).getNavigator().clearPath(); e.setPositionAndUpdate(v.quay.getX() + 0.5, v.quay.getY(), v.quay.getZ() + 0.5); continue; }
                if (age > 1500) { LogWriter.info("RWFLEET " + e.getName() + " is lifted aboard from " + new BlockPos(e)); v.back(e); arrived(v, e, false); }
                else if (age > 900 && v.quay != null && !e.isRiding() && late.add(e.getUniqueID())) {
                    // Whoever has lost his way is fetched, so that sixty do not wait for one.
                    LogWriter.info("RWFLEET " + e.getName() + " is late, from " + new BlockPos(e));
                    e.setPositionAndUpdate(v.quay.getX() + 0.5, v.quay.getY(), v.quay.getZ() + 0.5);
                    e.fallDistance = 0;
                }
            }
            if (missing > 0 && age > 1500) { v.haul(); }
            if (missing > 0 && age < 2400) { all = false; }
            if (missing > 0 && age % 300 == 0) { LogWriter.info("RWFLEET " + v.state() + " waits for " + missing); }
        }
        if (all) { for (Vessel v : ships) { v.dismiss(); } }
        return all;
    }

    private Mind mind(EntityLivingBase e) { for (Mind m : t.live) { if (m.npc == e) { return m; } } return null; }
    /** The one who fetches a ship that lies out at sea. */
    private Mind first(Vessel v) { for (UUID k : v.places.keySet()) { for (Mind m : t.live) { if (m.npc.getUniqueID().equals(k) && m.npc.isEntityAlive()) { return m; } } } return null; }

    /** Where this one of the elite has to go before he can board, or null: to the beach, or out to a ship he is to fetch. */
    BlockPos errand(Mind m) {
        Vessel v = of(m.npc);
        if (v == null || v.ship == null) { return null; }
        if (v.stage == Vessel.Stage.FETCH && first(v) == m) { Vec3d p = v.at(); return new BlockPos(p.x, 63, p.z); }
        return v.stage == Vessel.Stage.BOARD ? v.quay : null;
    }
    boolean fetches(Mind m) { Vessel v = of(m.npc); return v != null && v.stage == Vessel.Stage.FETCH && first(v) == m; }

    void sail(BlockPos to) { for (Vessel v : ships) { if (v.there()) { v.course(to); } } save(); }

    /** Under way: nobody is lost over the side. True when the first ship has come to the beach. */
    boolean voyage(Mind g, String where) {
        load();
        boolean there = false;
        double far = 0;
        for (Vessel v : ships) { there |= v.stage == Vessel.Stage.LAND || v.stage == Vessel.Stage.WAIT; if (v.there()) { far = Math.max(far, v.left()); if (v.stage == Vessel.Stage.CREW) { v.course(t.war.shoreGoal()); } } keep(v); }
        if (++told % 60 == 0) { t.report(g.npc.getName(), "še " + Math.round(far / 10) * 10 + " blokov do cilja"); }
        if (told % 15 == 0) { LogWriter.info("RWFLEET " + state()); }
        return there;
    }

    private final Map<UUID, String> was = new HashMap<UUID, String>();
    /** For the tests: tells when the world has forgotten somebody who has a place on her. */
    void check(Vessel v, String when) {
        net.minecraft.world.WorldServer w = (net.minecraft.world.WorldServer) v.world;
        for (UUID k : v.places.keySet()) {
            net.minecraft.entity.Entity e = w.getEntityFromUuid(k);
            if (e instanceof EntityLivingBase && !e.isEntityAlive()) { net.minecraft.util.DamageSource d = ((EntityLivingBase) e).getLastDamageSource(); if (was.remove(k) != null) { LogWriter.info("RWFLEET " + when + " died: " + e.getName() + " at " + new BlockPos(e) + " of " + (d == null ? "?" : d.getDamageType() + " by " + d.getTrueSource())); } continue; }
            if (e != null) { was.put(k, e.getName() + " at " + new BlockPos(e) + " chunk " + e.chunkCoordX + " " + e.chunkCoordZ + (v.in.contains(k) ? " in" : " out") + (v.moves(e) ? " moving" : "") + (Ships.stationed(e) != null ? " stationed" : "") + (e.getRidingEntity() != null ? " on " + e.getRidingEntity().getName() : "")); }
            else if (was.containsKey(k)) { LogWriter.info("RWFLEET FORGOTTEN " + when + " " + was.remove(k) + " of " + v.name() + " at " + new BlockPos(v.at())); }
        }
    }

    /** Everybody of hers is where he belongs. */
    private void keep(Vessel v) {
        if (v.ship == null) { return; }
        for (EntityLivingBase e : everybody()) {
            UUID k = e.getUniqueID();
            if (!v.in.contains(k) || v.moves(e)) { continue; }
            if (v.aboard(e)) { lost.remove(k); if (!Smart(e) && Ships.stationed(e) == null) { v.post(e); } continue; }
            Integer n = lost.get(k);
            lost.put(k, n = n == null ? 1 : n + 1);
            if (n > 2) { lost.remove(k); LogWriter.info("RWFLEET " + e.getName() + " went overboard at " + new BlockPos(e) + " and is hauled in"); v.back(e); if (!Smart(e)) { v.post(e); } }
        }
    }

    /** She touches the beach. */
    void beached(Vessel v) {
        BlockPos to = t.war.shoreGoal();
        BlockPos q = v.quay == null ? to : v.quay;
        boolean ok = v.moor(q) || v.moor(q, 90);
        LogWriter.info("RWFLEET " + v.name() + " is at the beach" + (ok ? "" : ", but nobody gets ashore"));
        if (t.war.phase() == War.Phase.EMBARK) {
            since.put(v, 0);
            if (ok) { v.stage = Vessel.Stage.BOARD; } else { v.open(); v.stage = Vessel.Stage.BOARD; }
        } else if (ok) { v.lands(); }
        else { v.course(to); }
        save();
    }

    /** Over the side with everybody; true when the last one is ashore. */
    boolean land(Mind g, BlockPos goal) {
        load();
        if (++told % 15 == 0) { LogWriter.info("RWFLEET " + state()); }
        boolean all = true;
        List<EntityLivingBase> who = everybody();
        for (Vessel v : ships) {
            if (!v.there() || v.stage == Vessel.Stage.WAIT) { continue; }
            all = false;
            if (v.stage == Vessel.Stage.CREW) { if (v.moor(goal)) { v.lands(); } continue; }
            if (v.stage != Vessel.Stage.LAND) { keep(v); continue; }
            int age = since.containsKey(v) ? since.get(v) + 20 : 20;
            since.put(v, age);
            if (age == 20) { since.put(v, 21); }
            double[] d = v.quay == null ? new double[] {0, 0} : War.dir(v.quay, goal);
            BlockPos to = v.quay == null ? goal : new BlockPos(v.quay.getX() + d[0] * 9, v.quay.getY(), v.quay.getZ() + d[1] * 9);
            for (EntityLivingBase e : who) {
                if (!v.in.contains(e.getUniqueID()) || v.moves(e)) { continue; }
                if (!v.aboard(e)) { v.in.remove(e.getUniqueID()); continue; }
                if (!v.land(e, to) && age > 400) { v.in.remove(e.getUniqueID()); e.dismountRidingEntity(); e.setPositionAndUpdate(to.getX() + 0.5, Places.surface(v.world, to.getX(), to.getZ()).getY(), to.getZ() + 0.5); LogWriter.info("RWFLEET " + e.getName() + " found no way over the side"); }
            }
            if (v.in.isEmpty() && v.moving.isEmpty() || age > 1800) { v.dismiss(); v.in.clear(); v.stage = Vessel.Stage.WAIT; since.put(v, 0); save(); LogWriter.info("RWFLEET " + v.name() + " is empty and waits"); }
        }
        return all;
    }
    void homeward() { late.clear(); lost.clear(); for (Vessel v : ships) { since.put(v, 0); } }
    void landing() { for (Vessel v : ships) { since.put(v, 0); } }

    /** Whether one of ours takes her wheel. */
    boolean wheels() { return true; }

    /** One has come to his place, or has firm ground under his feet. */
    void arrived(Vessel v, EntityLivingBase e, boolean out) {
        if (out) {
            v.in.remove(e.getUniqueID());
            if (e instanceof EntityNPCInterface) { ((EntityNPCInterface) e).ais.setStartPos(new BlockPos(e)); }
            if (e instanceof AbstractHorse) { ((AbstractHorse) e).setHomePosAndDistance(new BlockPos(e), 8); }
        } else {
            v.in.add(e.getUniqueID());
            if (!Smart(e)) { v.post(e); }
        }
    }

    // ---- the whole

    void tick() { if (t.live.isEmpty()) { return; } if (t.notes.hasKey("Fleet")) { load(); } for (Vessel v : ships) { v.tick(); if (trace && v.world.getTotalWorldTime() % 20 == 0) { check(v, String.valueOf(t.war.on() ? t.war.phase() : null)); } } }

    /** The first beach that was reached. */
    BlockPos beach() { for (Vessel v : ships) { if (v.quay != null && (v.stage == Vessel.Stage.LAND || v.stage == Vessel.Stage.WAIT)) { return v.quay; } } return null; }
    /** Where the men are to go: to the ship that waits for most. */
    BlockPos quay() {
        BlockPos p = null;
        int most = 0;
        for (Vessel v : ships) { int n = v.places.size() - v.in.size() - v.moving.size(); if (v.quay != null && v.stage == Vessel.Stage.BOARD && (p == null || n > most)) { p = v.quay; most = n; } }
        return p;
    }
    boolean sunk() { load(); for (Vessel v : ships) { if (v.there()) { return false; } } return true; }

    /** How unwelcome a beach is because another ship makes for it. */
    double crowd(Vessel me, BlockPos p, Vec3d c) { double s = 0; for (Vessel v : ships) { if (v != me && v.quay != null && v.stage != Vessel.Stage.BOARD) { double d = Math.sqrt(p.distanceSq(v.quay.getX(), p.getY(), v.quay.getZ())), r = v.halfWide + me.halfLong + 3; if (d < r) { s += 60 + (r - d) * 4; } if (v.ship != null && v.stage != Vessel.Stage.WAIT && v.stage != Vessel.Stage.LAND && cross(c, p.getX(), p.getZ(), v.at(), v.quay.getX(), v.quay.getZ())) { s += 60; } } } return s; }

    /** The middle of the ships under way. */
    Vec3d centre() { double x = 0, z = 0; int n = 0; for (Vessel v : ships) { if (v.ship != null && !v.lies()) { Vec3d c = v.at(); x += c.x; z += c.z; n++; } } return n == 0 ? Vec3d.ZERO : new Vec3d(x / n, 0, z / n); }

    /** Whether two courses cut each other. */
    private static boolean cross(Vec3d a, double ax, double az, Vec3d b, double bx, double bz) { return side(a.x, a.z, ax, az, b.x, b.z) != side(a.x, a.z, ax, az, bx, bz) && side(b.x, b.z, bx, bz, a.x, a.z) != side(b.x, b.z, bx, bz, ax, az); }
    private static boolean side(double x, double z, double tx, double tz, double px, double pz) { return (tx - x) * (pz - z) - (tz - z) * (px - x) > 0; }

    /** 0 nobody touches her; else which way she goes to get clear, 1 ahead or -1 astern. */
    int tangled(Vessel me, double hx, double hz) {
        boolean first = true;
        Vec3d c = me.at();
        for (Vessel v : ships) {
            if (v == me) { first = false; continue; }
            if (v.ship == null || !Ships.bounds(v.ship).grow(4, 0, 4).intersects(Ships.bounds(me.ship))) { continue; }
            Vec3d o = v.at();
            double x = o.x - c.x, z = o.z - c.z, k = (x * hx + z * hz) / Math.max(1e-6, Math.hypot(x, z) * Math.hypot(hx, hz));
            return Math.abs(k) < 0.3 ? first ? -1 : 1 : k > 0 ? -1 : 1;
        }
        return 0;
    }

    /** Whether another ship is so near, in lengths of both, that she must not swing. */
    boolean near(Vessel me, double lengths) { Vec3d c = me.at(); for (Vessel v : ships) { if (v != me && v.ship != null) { Vec3d o = v.at(); if (Math.hypot(o.x - c.x, o.z - c.z) < (me.halfLong + v.halfLong) * lengths) { return true; } } } return false; }

    /** Far ahead of the others: she takes in sail, so that they come to the beach together. */
    boolean leads(Vessel me) { double l = me.left(); if (l < 90) { return false; } for (Vessel v : ships) { if (v != me && v.ship != null && !v.lies() && v.left() > l + 50) { return true; } } return false; }

    /** She lies still as long as one before her backs out or turns close by. */
    boolean waits(Vessel me) {
        Vec3d c = me.at();
        for (Vessel v : ships) {
            if (v == me) { return false; }
            if (v.ship == null || !v.swings()) { continue; }
            Vec3d o = v.at();
            if (Math.hypot(o.x - c.x, o.z - c.z) < me.halfLong + v.halfLong + 14) { return true; }
        }
        return false;
    }

    /** Whether another ship lies there. */
    boolean moored(Vessel me, double x, double z, double r) {
        for (Vessel v : ships) { if (v != me && v.ship != null && v.lies()) { AxisAlignedBB b = Ships.bounds(v.ship); if (x > b.minX - r && x < b.maxX + r && z > b.minZ - r && z < b.maxZ + r) { return true; } } }
        return false;
    }

    /** The later ship gives way to the one before her. */
    boolean yields(Vessel me, double hx, double hz) {
        Vec3d c = me.at();
        for (Vessel v : ships) {
            if (v == me) { return false; }
            // Whoever lies at a beach is an island on the chart, not somebody to wait for.
            if (v.ship == null || v.lies()) { continue; }
            Vec3d o = v.at();
            double x = o.x - c.x, z = o.z - c.z, d = Math.hypot(x, z);
            if (d < me.halfLong + v.halfLong + 8 && x * hx + z * hz > 0.5 * d * Math.hypot(hx, hz)) { return true; }
        }
        return false;
    }

    /** Places whose land has to be awake, with the radius in chunks. */
    Map<BlockPos, Integer> awake() {
        Map<BlockPos, Integer> l = new HashMap<BlockPos, Integer>();
        for (Vessel v : ships) {
            if (v.ship == null) { continue; }
            l.put(new BlockPos(v.at()), 4);
            BlockPos a = v.ahead();
            if (v.stage == Vessel.Stage.SAIL && a != null && a.distanceSq(new BlockPos(v.at())) < 420 * 420) { l.put(a, 6); }
        }
        return l;
    }

    String state() { StringBuilder b = new StringBuilder(); for (Vessel v : ships) { b.append(b.length() == 0 ? "" : " | ").append(v.state()); } return b.toString(); }

    void clear() {
        for (Vessel v : ships) {
            v.release();
            for (EntityLivingBase e : everybody()) { if (v.in.contains(e.getUniqueID()) && Ships.stationed(e) != null) { e.dismountRidingEntity(); if (e instanceof EntityNPCInterface) { ((EntityNPCInterface) e).ais.setStartPos(new BlockPos(e)); } } }
        }
        ships.clear(); lost.clear(); since.clear(); late.clear();
        told = 0;
        loaded = true;
        t.notes.removeTag("Fleet");
    }
    void forget() { for (Vessel v : ships) { v.release(); } ships.clear(); lost.clear(); since.clear(); loaded = false; }

    // ---- what survives a restart

    void save() { save(t.notes); Teams.dirty(); }

    void save(NBTTagCompound notes) {
        NBTTagList l = new NBTTagList();
        for (Vessel v : ships) {
            NBTTagCompound c = new NBTTagCompound(), p = new NBTTagCompound();
            c.setString("Id", v.id.toString());
            c.setString("Stage", v.stage.name());
            for (Map.Entry<UUID, BlockPos> e : v.places.entrySet()) { p.setLong(e.getKey().toString(), e.getValue().toLong()); }
            c.setTag("Places", p);
            NBTTagList in = new NBTTagList();
            for (UUID k : v.in) { in.appendTag(new NBTTagString(k.toString())); }
            c.setTag("In", in);
            if (v.quay != null) { c.setLong("Quay", v.quay.toLong()); }
            l.appendTag(c);
        }
        notes.setTag("Fleet", l);
    }

    private void load() {
        if (loaded || !t.notes.hasKey("Fleet")) { return; }
        Mind g = t.general();
        if (g == null || !Ships.steers()) { return; }
        loaded = true;
        NBTTagList l = t.notes.getTagList("Fleet", 10);
        for (int i = 0; i < l.tagCount(); i++) {
            NBTTagCompound c = l.getCompoundTagAt(i), p = c.getCompoundTag("Places");
            Vessel v = new Vessel(this, g.npc.world, UUID.fromString(c.getString("Id")));
            if (!v.there() || !v.survey()) { LogWriter.info("RWFLEET " + v.name() + " is gone"); continue; }
            for (String k : p.getKeySet()) { BlockPos q = BlockPos.fromLong(p.getLong(k)); v.places.put(UUID.fromString(k), q); v.took(q, 0); }
            NBTTagList in = c.getTagList("In", 8);
            for (int k = 0; k < in.tagCount(); k++) { v.in.add(UUID.fromString(in.getStringTagAt(k))); }
            if (c.hasKey("Quay")) { v.quay = BlockPos.fromLong(c.getLong("Quay")); }
            Vessel.Stage s = Vessel.Stage.valueOf(c.getString("Stage"));
            v.stage = s == Vessel.Stage.WAIT ? s : Vessel.Stage.CREW;
            ships.add(v);
        }
        LogWriter.info("RWFLEET " + t.name + " is back: " + state());
    }
}
