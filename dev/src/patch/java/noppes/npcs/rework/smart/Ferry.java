package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.pathfinding.Path;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.army.ArmyWaypoints;

/**
 * M31: soldiers on a ship somebody else steers. They walk to her, climb her side, stand at their posts on deck wherever she sails, and go ashore again when they
 * are told to. The ways and places are those of {@link Vessel}; nobody of ours touches her wheel.
 */
public final class Ferry extends Fleet {
    /** What is going on with one ship just now. */
    private static final class Job {
        final boolean out;
        final Map<UUID, Approach> freight = new HashMap<>();
        final Map<UUID, Integer> tries = new HashMap<UUID, Integer>();
        final List<Consumer<String>> done = new ArrayList<Consumer<String>>();
        BlockPos to;
        int age, late = 900, lost, all;
        /** Where she lay when the ways were found. */
        Vec3d lay = Vec3d.ZERO;
        Job(boolean out) { this.out = out; }
    }
    private final Map<Vessel, Job> jobs = new HashMap<Vessel, Job>();
    private final Map<Vessel, Integer> gone = new HashMap<Vessel, Integer>();
    private final Map<UUID, Integer> over = new HashMap<UUID, Integer>();
    private int now;

    Ferry(Team t) { super(t); }

    Vessel sailing;
    @Override boolean wheels() { return sailing != null; }
    @Override void beached(Vessel v) { v.stage = Vessel.Stage.WAIT; }
    void relinquish(Vessel v) {
        if (sailing == v) { sailing = null; v.stage = Vessel.Stage.CREW; v.release(); }
    }
    void cancelBoarding(Vessel v) {
        Job j = jobs.get(v);
        if (j != null && !j.out) { stop(v, j); note(); }
    }
    // A real boarding order must override the ordinary STAY behaviour (which wanders up to seven blocks).
    void freight(Vessel v, List<EntityNPCInterface> party) {
        Job j = jobs.get(v);
        if (j != null && !j.out) {
            for (EntityNPCInterface n : party) {
                if (v.places.containsKey(n.getUniqueID())) { j.freight.put(n.getUniqueID(), new Approach()); }
            }
        }
    }

    boolean approach(Mind m) {
        UUID id = m.npc.getUniqueID();
        for (Map.Entry<Vessel, Job> entry : jobs.entrySet()) {
            if (!entry.getValue().freight.containsKey(id)) { continue; }
            Vessel v = entry.getKey();
            if (v.in.contains(id) || v.quay == null || v.ship == null) { m.body.halt(); }
            else { m.body.near(v.quay, 1); }
            return true;
        }
        return false;
    }

    static final class Approach {
        private double best = Double.POSITIVE_INFINITY;
        private int stalled;

        // Once per second, after the normal shore/climb route has failed.
        boolean assist(double distance, double gap, double speed) {
            if (distance + 0.75 < best) { best = distance; stalled = 0; }
            else { stalled++; }
            return stalled >= 8 && Math.abs(speed) < 0.03 && gap <= 8 && distance <= 10;
        }
    }

    boolean transferring(Vessel v) { return jobs.containsKey(v); }
    @Override boolean any() { return !ships.isEmpty(); }

    // ---- orders

    /** The ship meant by whoever speaks: the one under his feet, else the nearest one. Null when there is none. */
    static Object meant(World w, EntityPlayer who, BlockPos near) {
        if (!Ships.steers()) { return null; }
        if (who != null && who.world == w) {
            Object s = Ships.under(who);
            if (s == null) { UUID k = Ships.stationed(who); s = k == null ? null : Ships.ship(w, k); }
            if (s != null && (near == null || gap(s, new Vec3d(near)) < 24)) { return s; }
        }
        if (near == null) { List<Object> l = who == null ? new ArrayList<Object>() : lying(w, who.getPositionVector()); return l.isEmpty() ? null : l.get(0); }
        Vec3d c = new Vec3d(near);
        Object best = null;
        double low = 24;
        { for (Object s : Ships.all(w)) { if (Ships.sound(s) && gap(s, c) < low) { low = gap(s, c); best = s; } } }
        return best;
    }

    /** How far she floats above what is below her. */
    static int lift(World w, Object s) {
        net.minecraft.util.math.AxisAlignedBB b = Ships.bounds(s);
        return b == null ? 0 : (int) (b.minY - w.getHeight(new BlockPos((b.minX + b.maxX) / 2, 0, (b.minZ + b.maxZ) / 2)).getY());
    }
    /** What people call a ship: on the water or aground, not in the hands of an enemy; the nearest first. */
    static List<Object> lying(World w, final Vec3d c) {
        List<Object> l = new ArrayList<Object>();
        if (!Ships.steers()) { return l; }
        for (Object s : Ships.all(w)) { String k = Ships.captain(Ships.id(s)); if (Ships.sound(s) && gap(s, c) < 160 && lift(w, s) <= 4 && !k.equals("PIRATE") && !k.equals("ENEMY")) { l.add(s); } }
        java.util.Collections.sort(l, java.util.Comparator.comparingDouble(s -> gap(s, c)));
        return l;
    }

    Vessel vessel(Object s) { UUID k = Ships.id(s); for (Vessel v : ships) { if (v.id.equals(k)) { return v; } } return null; }

    /** These men on that ship. What is to be said now; whatever cannot be done comes as an IllegalStateException. */
    String board(World w, Object s, List<EntityNPCInterface> men, Consumer<String> done) {
        String who = Ships.captain(Ships.id(s));
        if (who.equals("PIRATE") || who.equals("ENEMY")) { throw new IllegalStateException("that ship has an enemy captain"); }
        // Known before anybody moves: a ship high in the air is out of reach.
        int up = lift(w, s);
        if (up > Vessel.HIGH) { throw new IllegalStateException("she floats " + up + " blocks up in the air, no man climbs that; whoever steers must bring her down to the ground or the water first"); }
        Vessel v = vessel(s);
        boolean fresh = v == null;
        if (fresh) {
            v = new Vessel(this, w, Ships.id(s));
            if (!v.there() || !v.survey()) { throw new IllegalStateException("there is no deck on that ship where men could stand and which one can reach over her side"); }
            for (Team o : Teams.all()) { for (Fleet f : new Fleet[] {o.war.fleet, o.ferry}) { for (Vessel x : f.ships) { if (x.id.equals(v.id)) { for (BlockPos p : x.places.values()) { v.took(p, 0); } } } } }
        }
        v.there();
        for (EntityPlayer p : w.playerEntities) { if (Ships.under(p) == s) { Vec3d l = Ships.local(s, p.getPositionVector()); v.took(new BlockPos(l.x, l.y + 0.3, l.z), 1); } }
        Job j = jobs.get(v);
        if (j != null && j.out) { throw new IllegalStateException("men are just going ashore from her; wait until they are down"); }
        List<EntityNPCInterface> go = new ArrayList<EntityNPCInterface>();
        int in = 0;
        double x = 0, z = 0, far = 0;
        for (EntityNPCInterface n : men) {
            if (v.places.containsKey(n.getUniqueID())) { in++; continue; }
            for (Vessel o : ships) { if (o != v && o.places.containsKey(n.getUniqueID())) { throw new IllegalStateException(n.getName() + " and others are aboard another ship; they must go ashore first"); } }
            go.add(n); x += n.posX; z += n.posZ;
        }
        if (go.isEmpty()) { throw new IllegalStateException(in > 0 ? "all of them are aboard already or on their way" : "nobody to go aboard"); }
        BlockPos from = new BlockPos(x / go.size(), go.get(0).posY, z / go.size());
        if (v.moving.isEmpty() && !v.moor(from) && !v.moor(from, 90)) { throw new IllegalStateException("she lies too far from land: from her side one would swim more than 90 blocks. Whoever steers must bring her nearer to the shore"); }
        if (v.moving.isEmpty() && v.drop() > Vessel.HIGH) { throw new IllegalStateException("she floats " + v.drop() + " blocks up in the air, no man climbs that; whoever steers must bring her down to the ground or the water first"); }
        if (j == null) { jobs.put(v, j = new Job(false)); }
        j.lay = v.at();
        if (fresh) { ships.add(v); }
        // Those nearest to her go first, so that they do not stand in each other's way.
        final Vec3d c = v.at();
        java.util.Collections.sort(go, java.util.Comparator.comparingDouble(n -> n.getDistanceSq(c.x, n.posY, c.z)));
        int left = 0, k = 0;
        for (EntityNPCInterface n : go) {
            if (!v.place(n)) { left++; continue; }
            k++;
            far = Math.max(far, Math.sqrt(n.getDistanceSq(c.x, n.posY, c.z)));
            if (n.isRiding()) { n.dismountRidingEntity(); }
            if (n.rwVassal != null) { n.rwVassal.ship = true; }
            if (v.quay != null) { n.ais.setStartPos(v.quay); }
        }
        if (k == 0) { if (v.places.isEmpty()) { drop(v); } throw new IllegalStateException("she is full: no place is left on her deck"); }
        j.all += k;
        j.late = Math.max(j.late, j.age + 700 + (int) (far * 8));
        if (done != null) { j.done.add(done); }
        note();
        LogWriter.info("RWFERRY " + t.name + ": " + k + " men to ship " + v.id.toString().substring(0, 4) + " by " + v.quay + ", farthest " + (int) far + (left > 0 ? ", no room for " + left : ""));
        return k + " men go aboard the ship at x " + (int) c.x + " z " + (int) c.z + (in > 0 ? ", " + in + " are there already" : "") + (left > 0 ? "; for " + left + " there is no room and they stay ashore" : "") + ". They walk to x " + v.quay.getX() + " z " + v.quay.getZ() + " and climb her side; that takes " + (far > 60 ? "a minute or two" : "half a minute or so") + ", and the ship must lie still meanwhile";
    }

    /** Whoever of these is aboard goes ashore; null = everybody. */
    String ashore(Object s, Collection<EntityNPCInterface> men, BlockPos to, Consumer<String> done) {
        Vessel v = s == null ? null : vessel(s);
        if (v == null) { for (Vessel o : ships) { if (!o.in.isEmpty()) { v = o; } } }
        if (v == null || v.places.isEmpty()) { throw new IllegalStateException("none of your men are aboard a ship"); }
        if (!v.there()) { throw new IllegalStateException("their ship is not in sight"); }
        Job j = jobs.get(v);
        if (j != null && !j.out) { stop(v, j); }
        BlockPos c = to != null ? to : new BlockPos(v.at());
        if (v.moving.isEmpty() && !v.moor(c) && !v.moor(c, 90)) { throw new IllegalStateException("no land within reach of the ship; bring her to a shore first"); }
        if (v.moving.isEmpty() && v.drop() > Vessel.HIGH) { throw new IllegalStateException("she floats " + v.drop() + " blocks up in the air, they would fall to their death; whoever steers must bring her down first"); }
        int k = 0;
        boolean more = false;
        Job n = j != null && j.out ? j : new Job(true);
        for (UUID u : new ArrayList<UUID>(v.places.keySet())) {
            Entity e = find(v, u);
            if (men != null && (!(e instanceof EntityNPCInterface) || !men.contains(e))) { continue; }
            if (n.tries.containsKey(u)) { more = true; continue; }
            n.tries.put(u, 0);
            k++;
        }
        if (k == 0 && more) { return "those are on their way ashore already"; }
        if (k == 0) { throw new IllegalStateException("those men are not aboard"); }
        n.all += k;
        n.to = to != null ? to : v.quay;
        n.lay = v.at();
        n.late = n.age + 700;
        if (done != null && n.done.isEmpty()) { n.done.add(done); }
        if (n != j) { v.lands(); }
        jobs.put(v, n);
        LogWriter.info("RWFERRY " + t.name + ": " + k + " men ashore from " + v.id.toString().substring(0, 4) + " to " + v.quay);
        return k + " men go over the side and gather by x " + v.quay.getX() + " z " + v.quay.getZ();
    }

    /** How many of these are aboard or on their way there. */
    int aboard(Collection<EntityNPCInterface> men) { int k = 0; for (EntityNPCInterface n : men) { for (Vessel v : ships) { if (v.places.containsKey(n.getUniqueID())) { k++; } } } return k; }

    /** All who are aboard but one. */
    List<EntityNPCInterface> men(EntityNPCInterface but) { List<EntityNPCInterface> l = new ArrayList<EntityNPCInterface>(); for (Vessel v : ships) { for (UUID u : v.places.keySet()) { Entity e = find(v, u); if (e instanceof EntityNPCInterface && e != but) { l.add((EntityNPCInterface) e); } } } return l; }

    String report() {
        StringBuilder b = new StringBuilder();
        for (Vessel v : ships) {
            Map<String, Integer> k = new TreeMap<String, Integer>();
            for (UUID u : v.in) { Entity e = find(v, u); if (e != null) { Integer n = k.get(e.getName()); k.put(e.getName(), n == null ? 1 : n + 1); } }
            Job j = jobs.get(v);
            b.append(b.length() == 0 ? "" : "\n").append("ship at ").append(v.ship == null ? "an unknown place" : "x " + (int) v.at().x + " z " + (int) v.at().z).append(": ").append(v.in.size()).append(" of your men aboard ").append(k).append(j == null ? "" : j.out ? ", going ashore now" : ", " + (v.places.size() - v.in.size()) + " still on their way to her").append(", room for ").append(v.size()).append(" more");
        }
        return b.toString();
    }

    // ---- the work

    private static Entity find(Vessel v, UUID k) { return ((WorldServer) v.world).getEntityFromUuid(k); }

    @Override void tick() {
        now++;
        if (ships.isEmpty()) { if (now % 100 == 0 && t.notes.hasKey("Ferry")) { load(); } return; }
        for (Vessel v : new ArrayList<Vessel>(ships)) {
            if (!v.there()) {
                Integer g = gone.get(v);
                gone.put(v, g = g == null ? 1 : g + 1);
                // Taken apart or sunk: the men are their own masters again.
                if (g > 200) { Job j = jobs.get(v); drop(v); tell(j, "The ship is gone; the men are where she was."); }
                continue;
            }
            gone.remove(v);
            v.tick();
            if ((now + v.id.hashCode()) % 20 != 0) { continue; }
            Job j = jobs.get(v);
            if (j != null) { if (j.out) { out(v, j); } else { in(v, j); } }
            if (ships.contains(v)) { keep(v); }
        }
    }

    private void in(Vessel v, Job j) {
        j.age += 20;
        Vec3d c = v.at();
        if (c.squareDistanceTo(j.lay) > 36 && v.in.size() < v.places.size()) {
            // She has moved: whoever is at her side is pulled up, the others need new ways.
            v.castOff();
            if (Ships.speed(v.id) > 0.12 || !v.moor(v.quay == null ? new BlockPos(c) : v.quay)) { if (j.age % 200 == 0 || Ships.speed(v.id) > 0.12) { finish(v, j, true); } return; }
            j.lay = c;
        } else if (v.moving.isEmpty() && j.age % 200 == 0 && v.in.size() < v.places.size()) { v.moor(v.quay == null ? new BlockPos(c) : v.quay); }
        int missing = 0;
        for (UUID u : new ArrayList<UUID>(v.places.keySet())) {
            if (v.in.contains(u)) { continue; }
            Entity f = find(v, u);
            if (!(f instanceof EntityNPCInterface) || !f.isEntityAlive() || ((EntityNPCInterface) f).isKilled()) { if (f != null || j.age > 200) { v.vacate(u); j.lost++; } else { missing++; } continue; }
            EntityNPCInterface n = (EntityNPCInterface) f;
            missing++;
            if (v.moves(n)) { continue; }
            if (n.rwVassal != null) { n.rwVassal.ship = true; }
            EntityLivingBase foe = n.getAttackTarget();
            if (foe != null) { if (foe.isEntityAlive() && foe.getDistanceSq(n) < 100 && j.age < 500) { continue; } n.setAttackTarget(null); }
            if (v.aboard(n)) { v.in.add(u); arrived(v, n, false); continue; }
            if (v.board(n)) { Mind m = Teams.mind(n); if (m != null) { m.body.halt(); if (m.saddle.mounted()) { m.saddle.down("on board"); } } continue; }
            if (v.quay == null) { continue; }
            Approach approach = j.freight.get(u);
            if (approach != null && approach.assist(Math.sqrt(n.getDistanceSq(v.quay)),
                    Fleet.gap(v.ship, n.getPositionVector()), Ships.speed(v.id)) && v.drop() <= Vessel.HIGH) {
                Mind mind = Teams.mind(n);
                if (mind != null) { mind.body.halt(); }
                n.getNavigator().clearPath();
                v.back(n);
                arrived(v, n, false);
                continue;
            }
            if (j.age > j.late + 400) { LogWriter.info("RWFERRY " + n.getName() + " is lifted aboard from " + new BlockPos(n)); v.back(n); v.in.add(u); arrived(v, n, false); continue; }
            if (j.age > j.late && n.getDistanceSq(v.quay) > 36) { LogWriter.info("RWFERRY " + n.getName() + " has lost his way at " + new BlockPos(n) + " and is fetched"); n.getNavigator().clearPath(); n.setPositionAndUpdate(v.quay.getX() + 0.5, v.quay.getY(), v.quay.getZ() + 0.5); n.fallDistance = 0; continue; }
            Mind m = Teams.mind(n);
            if (m != null) { if (m.puppet().way != Serve.Way.STAY || !v.quay.equals(m.puppet().post)) { m.puppet().stay(v.quay); } }
            else if (n.getNavigator().noPath() || j.age % 60 == 0) { walk(n, v.quay); }
        }
        if (missing > 0 && j.age > j.late + 500) { v.haul(); }
        if (missing == 0) { finish(v, j, false); }
    }

    private static void walk(EntityNPCInterface n, BlockPos to) {
        double[] p = ArmyWaypoints.next(n.posX, n.posY, n.posZ, to.getX() + 0.5, to.getY(), to.getZ() + 0.5, CustomNpcs.NpcNavRange, n.getNavigator().getPathSearchRange());
        if (p == null || !n.world.isBlockLoaded(new BlockPos(p[0], p[1], p[2]))) { return; }
        BlockPos s = Places.stand(n.world, new BlockPos(p[0], p[1], p[2]), 8);
        Path w = s == null ? n.getNavigator().getPathToXYZ(p[0], p[1], p[2]) : n.getNavigator().getPathToXYZ(s.getX() + 0.5, s.getY(), s.getZ() + 0.5);
        if (w != null) { n.getNavigator().setPath(w, 1.3); }
    }

    private void out(Vessel v, Job j) {
        j.age += 20;
        if (v.at().squareDistanceTo(j.lay) > 36) {
            if (Ships.speed(v.id) > 0.12) { jobs.remove(v); note(); tell(j, "The ship has sailed on; " + v.in.size() + " men are still aboard."); return; }
            if (v.moving.isEmpty()) { v.moor(j.to); j.lay = v.at(); }
        }
        int left = 0;
        for (UUID u : new ArrayList<UUID>(j.tries.keySet())) {
            Entity f = find(v, u);
            if (!v.places.containsKey(u)) { j.tries.remove(u); continue; }
            if (!(f instanceof EntityLivingBase) || !f.isEntityAlive()) { v.vacate(u); j.tries.remove(u); j.lost++; continue; }
            EntityLivingBase e = (EntityLivingBase) f;
            left++;
            if (v.moves(e)) { continue; }
            if (!v.aboard(e)) { v.in.remove(u); down(v, e); j.tries.remove(u); left--; continue; }
            if (!v.land(e, j.to) && j.age > j.late && v.quay != null) {
                LogWriter.info("RWFERRY " + e.getName() + " finds no way over the side and is set ashore");
                e.dismountRidingEntity();
                e.setPositionAndUpdate(v.quay.getX() + 0.5, v.quay.getY(), v.quay.getZ() + 0.5);
                e.fallDistance = 0;
                v.in.remove(u); down(v, e); j.tries.remove(u); left--;
            }
        }
        if (left > 0 && j.age < 2400) { return; }
        jobs.remove(v);
        note();
        tell(j, (j.all - j.lost) + " men are ashore by x " + v.quay.getX() + " z " + v.quay.getZ() + (v.places.isEmpty() ? ". The ship is empty of your men" : "; " + v.places.size() + " stay aboard") + ".");
        if (v.places.isEmpty()) { drop(v); }
    }

    private void finish(Vessel v, Job j, boolean sailed) {
        jobs.remove(v);
        int left = 0;
        for (UUID u : new ArrayList<UUID>(v.places.keySet())) { if (!v.in.contains(u)) { Entity e = find(v, u); if (e instanceof EntityLivingBase) { down(v, (EntityLivingBase) e); } else { v.vacate(u); } left++; } }
        note();
        LogWriter.info("RWFERRY " + t.name + ": " + v.in.size() + " aboard, " + left + " left behind, " + j.lost + " lost, after " + j.age / 20 + " s" + (sailed ? ", she sailed" : ""));
        tell(j, (left == 0 && j.lost == 0 ? "All are aboard: " : "") + report() + "." + (left > 0 ? " " + left + " did not get aboard" + (sailed ? " because the ship moved off" : "") + " and are still ashore." : "") + (j.lost > 0 ? " " + j.lost + " fell or were lost on the way." : "") + " They stand at their posts and stay aboard while she sails, until they are told to go ashore.");
        if (v.places.isEmpty()) { drop(v); }
    }

    /** An order is overtaken by another one: whoever is not aboard yet stays where he is. */
    private void stop(Vessel v, Job j) {
        v.castOff();
        for (UUID u : new ArrayList<UUID>(v.places.keySet())) { if (!v.in.contains(u)) { Entity e = find(v, u); if (e instanceof EntityLivingBase) { down(v, (EntityLivingBase) e); } else { v.vacate(u); } } }
        jobs.remove(v);
    }

    private static void tell(Job j, String text) { if (j != null) { for (Consumer<String> c : j.done) { c.accept(text); } } }

    @Override void arrived(Vessel v, EntityLivingBase e, boolean out) {
        if (out) { v.in.remove(e.getUniqueID()); down(v, e); Job j = jobs.get(v); if (j != null) { j.tries.remove(e.getUniqueID()); } return; }
        v.in.add(e.getUniqueID());
        if (!(e instanceof EntityNPCInterface) || Teams.mind((EntityNPCInterface) e) == null) { v.post(e); }
    }

    /** He belongs to her no longer. */
    private void down(Vessel v, EntityLivingBase e) {
        v.vacate(e.getUniqueID());
        over.remove(e.getUniqueID());
        if (!(e instanceof EntityNPCInterface)) { return; }
        EntityNPCInterface n = (EntityNPCInterface) e;
        if (n.rwVassal != null) { n.rwVassal.ship = false; }
        n.ais.setStartPos(new BlockPos(n));
        Mind m = Teams.mind(n);
        if (m != null && m.puppet().way == Serve.Way.STAY) { m.puppet().post = m.feet(); }
    }

    /** Everybody of hers is where he belongs. */
    private void keep(Vessel v) {
        Job j = jobs.get(v);
        for (UUID u : new ArrayList<UUID>(v.in)) {
            Entity f = find(v, u);
            if (!(f instanceof EntityNPCInterface)) { continue; }
            EntityNPCInterface n = (EntityNPCInterface) f;
            if (!n.isEntityAlive() || n.isKilled()) { v.vacate(u); note(); continue; }
            if (v.moves(n) || j != null && j.out && j.tries.containsKey(u)) { continue; }
            Mind m = Teams.mind(n);
            if (m != null) {
                // He minds himself on deck; his post goes with the ship, and once he has left her he is no longer one of hers.
                if (v.aboard(n)) { over.remove(u); if (m.puppet().way == Serve.Way.STAY) { m.puppet().post = m.feet(); m.puppet().postDim = n.dimension; m.puppet().since = n.world.getTotalWorldTime(); } }
                else if (late(u) > 6) { down(v, n); }
                continue;
            }
            if (n.rwVassal != null) { n.rwVassal.ship = true; }
            if (v.aboard(n)) { over.remove(u); n.ais.setStartPos(new BlockPos(n)); if (Ships.stationed(n) == null) { v.post(n); } continue; }
            if (late(u) > 2) { over.remove(u); LogWriter.info("RWFERRY " + n.getName() + " went overboard at " + new BlockPos(n) + " and is hauled in"); v.back(n); v.post(n); }
        }
        if (v.places.isEmpty() && jobs.get(v) == null) { drop(v); }
    }
    private int late(UUID u) { Integer k = over.get(u); over.put(u, k = k == null ? 1 : k + 1); return k; }

    private void drop(Vessel v) {
        relinquish(v);
        v.dismiss();
        for (UUID u : new ArrayList<UUID>(v.places.keySet())) { Entity e = find(v, u); if (e instanceof EntityLivingBase) { if (v.ship != null && Ships.stationed(e) != null) { e.dismountRidingEntity(); } down(v, (EntityLivingBase) e); } }
        ships.remove(v); jobs.remove(v); gone.remove(v);
        note();
    }
    /** All are let go where they are. */
    void drop() { for (Vessel v : new ArrayList<Vessel>(ships)) { drop(v); } }

    // ---- what survives a restart

    private void note() { save(t.notes); Teams.dirty(); }

    @Override void save(NBTTagCompound notes) {
        if (ships.isEmpty()) { notes.removeTag("Ferry"); return; }
        NBTTagList l = new NBTTagList();
        for (Vessel v : ships) {
            NBTTagCompound c = new NBTTagCompound(), p = new NBTTagCompound();
            c.setString("Id", v.id.toString());
            c.setInteger("Dim", v.world.provider.getDimension());
            for (UUID u : v.in) { if (v.places.containsKey(u)) { p.setLong(u.toString(), v.places.get(u).toLong()); } }
            c.setTag("Places", p);
            if (v.quay != null) { c.setLong("Quay", v.quay.toLong()); }
            l.appendTag(c);
        }
        notes.setTag("Ferry", l);
    }

    private void load() {
        if (!Ships.steers()) { return; }
        NBTTagList l = t.notes.getTagList("Ferry", 10);
        for (int i = 0; i < l.tagCount(); i++) {
            NBTTagCompound c = l.getCompoundTagAt(i), p = c.getCompoundTag("Places");
            WorldServer w = net.minecraftforge.common.DimensionManager.getWorld(c.getInteger("Dim"));
            if (w == null || p.getKeySet().isEmpty()) { continue; }
            Vessel v = new Vessel(this, w, UUID.fromString(c.getString("Id")));
            if (!v.there() || !v.survey()) { continue; }
            for (String k : p.getKeySet()) { UUID u = UUID.fromString(k); BlockPos q = BlockPos.fromLong(p.getLong(k)); v.places.put(u, q); v.in.add(u); v.took(q, 0); }
            if (c.hasKey("Quay")) { v.quay = BlockPos.fromLong(c.getLong("Quay")); }
            ships.add(v);
            LogWriter.info("RWFERRY " + t.name + " is back with " + v.in.size() + " men aboard");
        }
    }
}
