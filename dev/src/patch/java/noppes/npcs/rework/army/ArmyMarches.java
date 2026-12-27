package noppes.npcs.rework.army;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import noppes.npcs.LogWriter;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.formation.FormationMath;
import noppes.npcs.rework.formation.PathTrack;
import noppes.npcs.rework.formation.Slot;
import noppes.npcs.rework.formation.SlotAssigner;
import noppes.npcs.rework.formation.Squad;
import noppes.npcs.rework.formation.SquadManager;
import noppes.npcs.rework.formation.SquadOrder;

/** M11.3: server-thread adapter. Durable intent lives in ArmyRegistry; all runtime references die at stop.
 * M11.5: bounded legs keep company membership and lanes until the durable goal is reached.
 * M11.6: chunk tickets travel with up to RwArmyMaxMarches armies. Only enabled servers register a listener.
 * 24. 12. 2026: a new order, stance or member reaches a walking army without stopping anybody (ArmyFreeMarch).
 */
public final class ArmyMarches {
    private static ArmyMarches installed;
    private final MinecraftServer server;
    private final Map<String, Run> runs = new HashMap<String, Run>();
    private final Set<EntityNPCInterface> passive = new HashSet<EntityNPCInterface>();
    private final ArmyTickets tickets = new ArmyTickets();
    private final Set<String> queued = new HashSet<String>();
    /** M11.6: members a run lost because they stopped ticking, with their ticksExisted at the loss. */
    private final Map<String, Map<EntityNPCInterface, Integer>> stale = new HashMap<String, Map<EntityNPCInterface, Integer>>();
    private int ticks;

    private static final class Run {
        final List<EntityNPCInterface> members;
        final List<Squad> squads = new ArrayList<Squad>();
        boolean joining;
        boolean finalLeg;
        int age, paths, legs, totalPaths;
        double yaw, remaining = Double.POSITIVE_INFINITY;
        List<List<EntityNPCInterface>> companies;
        Slot[] lanes;
        /** M11.11: a free-for-all march replaces companies and squads. */
        ArmyFreeMarch free;
        Run(List<EntityNPCInterface> members) { this.members = members; }
        void cancel() {
            if (installed != null) { installed.passive.removeAll(members); }
            for (Squad s : squads) { s.cancelArmy(); }
            if (free != null) { free.cancel(); }
        }
    }

    private ArmyMarches(MinecraftServer server) { this.server = server; }

    public static void install(MinecraftServer server) {
        clear();
        if (ArmyCommandService.enabled()) {
            installed = new ArmyMarches(server);
            MinecraftForge.EVENT_BUS.register(installed);
        }
    }

    public static void clear() {
        noppes.npcs.rework.general.GeneralServer.clear();
        if (installed != null) {
            for (Run r : installed.runs.values()) { r.cancel(); }
            installed.runs.clear();
            installed.stale.clear();
            installed.tickets.releaseAll("released");
            ArmyFreeMarch.clearAll();
            MinecraftForge.EVENT_BUS.unregister(installed);
            installed = null;
        }
    }

    /** M11.6: before the last save at server stopping, so no army ticket reaches forcedchunks.dat. */
    public static void releaseTickets() {
        if (installed != null) { installed.tickets.releaseAll("released-at-stop"); }
    }

    public static void cancel(String army) {
        if (installed != null) {
            Run r = installed.runs.remove(Army.key(army));
            if (r != null) { r.cancel(); }
        }
    }

    /** Only members controlled by an active passive army order. No world lookup at switch 0. */
    public static boolean isPassive(EntityNPCInterface npc) {
        return ArmyCommandService.enabled() && installed != null && !npc.world.isRemote
                && installed.passive.contains(npc);
    }

    /** M19: his army holds its ground (it stands at its goal and was not told to go for the enemy). */
    public static boolean stands(EntityNPCInterface npc) {
        if (installed == null || npc.getRwArmy().isEmpty()) { return false; }
        ArmyWorldData data = ArmyWorldData.get(installed.server);
        ArmyOrder order = data == null ? null : data.registry().order(npc.getRwArmy());
        return order != null && order.stance != ArmyOrder.Stance.ENGAGE && (order.state == ArmyOrder.State.ARRIVED || order.state == ArmyOrder.State.BLOCKED);
    }

    /** M20: his army was sent against the enemy; the others keep what they have, a wall above all. */
    public static boolean sent(EntityNPCInterface npc) {
        if (installed == null || npc.getRwArmy().isEmpty()) { return false; }
        ArmyWorldData data = ArmyWorldData.get(installed.server);
        ArmyOrder order = data == null ? null : data.registry().order(npc.getRwArmy());
        return order != null && order.stance == ArmyOrder.Stance.ENGAGE;
    }

    /** M28: where his army is on its way to, or null. */
    public static net.minecraft.util.math.Vec3d goal(EntityNPCInterface npc) {
        if (installed == null || npc.getRwArmy().isEmpty()) { return null; }
        ArmyWorldData data = ArmyWorldData.get(installed.server);
        ArmyOrder o = data == null ? null : data.registry().order(npc.getRwArmy());
        return o != null && o.active() && o.dimension == npc.dimension && o.via.isEmpty() ? new net.minecraft.util.math.Vec3d(o.x, o.y, o.z) : null;
    }

    public static boolean hasActiveOrder(EntityNPCInterface npc) {
        if (installed == null || npc.getRwArmy().isEmpty()) { return false; }
        ArmyWorldData data = ArmyWorldData.get(installed.server);
        ArmyOrder order = data == null ? null : data.registry().order(npc.getRwArmy());
        return order != null && order.active() && order.dimension == npc.dimension;
    }

    /** An NPC leaves its army; the others walk on. Never touches an unrelated /rwsquad. */
    public static void detach(EntityNPCInterface npc) {
        if (installed == null) { return; }
        for (Map.Entry<String, Run> e : new ArrayList<Map.Entry<String, Run>>(installed.runs.entrySet())) {
            Run r = e.getValue();
            if (!r.members.contains(npc)) { continue; }
            if (r.free == null || !r.free.drop(npc)) { cancel(e.getKey()); continue; }
            r.members.remove(npc);
            installed.passive.remove(npc);
        }
    }

    /** Time all marches may spend on their fields in one tick, and the share of an army that has none yet. */
    private static final long FIELD_NANOS = 2500000L, FIRST_NANOS = 8000000L;

    /** Less of it on a server that is close to its 50 ms, so looking for ways never costs a tick. */
    private static long spare(MinecraftServer server, long most) {
        long sum = 0;
        for (long t : server.tickTimeArray) { sum += t; }
        double left = 45.0 - sum / (double) server.tickTimeArray.length * 1.0E-6;
        return (long) (most * Math.max(0.2, Math.min(1, left / 20)));
    }

    /** The army already walks and its order changed: everybody turns on the spot, nobody stops. */
    private void adopt(ArmyRegistry reg, Army army, Run r, ArmyOrder order) {
        ArmyOrder old = r.free.order();
        r.free.redirect(order);
        passive.removeAll(r.members);
        if (order.stance == ArmyOrder.Stance.PASSIVE) {
            passive.addAll(r.members);
            if (old.stance != order.stance) {
                for (EntityNPCInterface npc : r.members) { npc.setAttackTarget(null); npc.setRevengeTarget(null); }
            }
        }
        if (order.x != old.x || order.y != old.y || order.z != old.z || order.stance != old.stance) {
            LogWriter.info("RWARMY redirect " + army.name() + " target=" + order.x + "," + order.y + "," + order.z
                    + " via=" + order.via.size() + " stance=" + order.stance);
        }
        state(reg, army.name(), ArmyOrder.State.MOVING);
        r.free.redirect(reg.order(army.name()));
    }

    public static String status(String army) {
        Run r = installed == null ? null : installed.runs.get(Army.key(army));
        String held = installed == null || ArmyTickets.maxMarches() == 0 ? "" : " " + installed.tickets.status(army);
        if (r != null && r.free != null) { return r.free.status() + held; }
        return (r == null ? "companies=0 members=0 paths=0" : "companies=" + r.squads.size()
                + " members=" + r.members.size() + " paths=" + r.paths + " age=" + r.age
                + " legs=" + r.legs + " totalPaths=" + r.totalPaths) + held;
    }

    /**
     * QA 10. 12.: like a Total War unit in a wood, a formation that cannot hold together (no complete path, men
     * stuck behind trees, leg timeout) breaks ranks instead of stopping: the same order goes on as free-for-all,
     * which reaches the goal through forest. Once per order; a free march that fails is really blocked.
     */
    private boolean loosen(ArmyRegistry reg, Army army, Run r, ArmyOrder order) {
        if (order.mode == ArmyOrder.Mode.FREEFORALL) { return false; }
        r.cancel(); runs.remove(army.key());
        reg.order(army.name(), order.withMode(ArmyOrder.Mode.FREEFORALL).withState(ArmyOrder.State.MOVING));
        ArmyWorldData.get(server).markDirty();
        LogWriter.info("RWARMY loosen " + army.name() + " from=" + order.mode + " legs=" + r.legs);
        return true;
    }

    private void state(ArmyRegistry reg, String name, ArmyOrder.State state) {
        ArmyOrder order = reg.order(name);
        if (order.state != state) {
            reg.order(name, order.withState(state));
            ArmyWorldData.get(server).markDirty();
            LogWriter.info("RWARMY order " + name + " state=" + state + " " + status(name));
        }
    }

    private static boolean emptied(Run r) {
        for (Squad s : r.squads) { if (s.emptied()) { return true; } }
        return false;
    }

    public static boolean eligible(EntityNPCInterface npc) { return eligible(npc, false); }

    /** QA 12. 12. (bitka): a rider on a saddled horse it steers marches too, in free-for-all only. */
    public static boolean eligible(EntityNPCInterface npc, boolean mounted) {
        return !npc.isDead && !npc.isKilled() && (!npc.isRiding() || mounted && rides(npc)) && npc.ais.movementType != 1;
    }

    /** The NPC rides a saddled horse and is its controlling passenger (the horse goes where the rider walks). */
    public static boolean rides(EntityNPCInterface npc) {
        net.minecraft.entity.Entity v = npc.getRidingEntity();
        return v instanceof net.minecraft.entity.passive.AbstractHorse && ((net.minecraft.entity.passive.AbstractHorse) v).isHorseSaddled()
                && v.getControllingPassenger() == npc;
    }

    /**
     * QA 10. 12.: /summon builds the NPC at (0,0,0) before moving it, so CNPC already fixes its home there and
     * walks or teleports it back to the world origin a moment later. A fresh NPC whose home is the origin while
     * it stands elsewhere takes the spot it was spawned on as its home.
     */
    @SubscribeEvent
    public void join(net.minecraftforge.event.entity.EntityJoinWorldEvent e) {
        if (e.getWorld().isRemote || !(e.getEntity() instanceof EntityNPCInterface)) { return; }
        EntityNPCInterface npc = (EntityNPCInterface) e.getEntity();
        net.minecraft.util.math.BlockPos here = new net.minecraft.util.math.BlockPos(npc);
        if (net.minecraft.util.math.BlockPos.ORIGIN.equals(npc.ais.startPos()) && here.distanceSq(net.minecraft.util.math.BlockPos.ORIGIN) > 16) {
            npc.ais.setStartPos(here);
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.WorldTickEvent e) {
        if (e.world.isRemote || e.phase != TickEvent.Phase.END || e.world != server.getWorld(0)) { return; }
        if (!ArmyCommandService.enabled()) { clear(); return; }
        ticks++;
        ArmyFreeMarch.flushRemovals();
        // Intent is loaded even before the first NPC appears; active orders resume as chunks load.
        ArmyRegistry reg = ArmyWorldData.get(server).registry();
        ArmyEngage.tick(server, reg, ticks);
        int walking = 0, fresh = 0;
        for (Run r : runs.values()) {
            if (r.free != null && !r.free.isFinished()) { walking++; if (!r.free.hasField()) { fresh++; } }
        }
        for (Army army : reg.list()) {
            ArmyOrder saved = reg.order(army.name());
            if (saved == null || !saved.active()) { stale.remove(army.key()); continue; }
            Run r = runs.get(army.key());
            if (r != null && r.free != null && (r.free.isFinished() || saved.mode != ArmyOrder.Mode.FREEFORALL
                    || saved.dimension != r.free.order().dimension)) {
                r.cancel(); runs.remove(army.key()); r = null; // a finished march, or one in another world
            }
            if (saved.mode != ArmyOrder.Mode.FREEFORALL && r == null) {
                // QA 13. 12. 2026: no march waits any more; an order saved with companies resumes free-for-all.
                saved = saved.withMode(ArmyOrder.Mode.FREEFORALL);
                reg.order(army.name(), saved);
                ArmyWorldData.get(server).markDirty();
            }
            final ArmyOrder order = saved;
            if (r == null || ticks % 20 == 0) {
                List<EntityNPCInterface> live = ArmyCommandService.members(server, army.name());
                Map<EntityNPCInterface, Integer> frozen = stale.get(army.key());
                if (frozen != null) {
                    // Still listed but not ticking (its chunk is unloading or outside any loaded area) => not live.
                    frozen.keySet().retainAll(new HashSet<EntityNPCInterface>(live));
                    frozen.entrySet().removeIf(f -> f.getKey().ticksExisted != f.getValue().intValue());
                    if (frozen.isEmpty()) { stale.remove(army.key()); frozen = null; }
                }
                final Map<EntityNPCInterface, Integer> skip = frozen;
                live.removeIf(npc -> !eligible(npc, order.mode == ArmyOrder.Mode.FREEFORALL) || npc.world.provider.getDimension() != order.dimension
                        || skip != null && skip.containsKey(npc));
                Set<EntityNPCInterface> now = new HashSet<EntityNPCInterface>(live);
                if (r != null && r.free != null && !now.equals(new HashSet<EntityNPCInterface>(r.members))) {
                    // M11.11: a member that joins or leaves never restarts the others.
                    if (live.isEmpty()) {
                        r.cancel(); runs.remove(army.key());
                        state(reg, army.name(), ArmyOrder.State.WAITING); continue;
                    }
                    if (order.stance == ArmyOrder.Stance.PASSIVE) {
                        passive.removeAll(r.members); passive.addAll(live);
                        for (EntityNPCInterface npc : live) {
                            if (!r.members.contains(npc)) { npc.setAttackTarget(null); npc.setRevengeTarget(null); }
                        }
                    }
                    r.free.sync(live);
                    r.members.clear(); r.members.addAll(live);
                } else if (r != null && !now.equals(new HashSet<EntityNPCInterface>(r.members))) {
                    r.cancel(); runs.remove(army.key()); r = null;
                }
                if (r == null) {
                    if (live.isEmpty()) { state(reg, army.name(), ArmyOrder.State.WAITING); continue; }
                    if (live.size() > 2048) { state(reg, army.name(), ArmyOrder.State.BLOCKED); continue; }
                    r = build(army.name(), live, order);
                    runs.put(army.key(), r);
                    if (r.squads.isEmpty() && r.free == null) {
                        if (!loosen(reg, army, r, order)) { state(reg, army.name(), ArmyOrder.State.BLOCKED); }
                        continue;
                    }
                    if (order.stance == ArmyOrder.Stance.PASSIVE) {
                        passive.addAll(live);
                        for (EntityNPCInterface npc : live) {
                            npc.setAttackTarget(null); npc.setRevengeTarget(null);
                        }
                    }
                    state(reg, army.name(), r.joining ? ArmyOrder.State.JOINING : ArmyOrder.State.MOVING);
                }
            }
            r.age++;
            if (r.free != null) {
                if (r.free.order() != order) { adopt(reg, army, r, order); }
                r.free.field(r.free.hasField() ? spare(server, FIELD_NANOS) / Math.max(1, walking) : spare(server, FIRST_NANOS) / Math.max(1, fresh));
                r.free.tick(ticks);
                if (r.free.passed()) {
                    // A waypoint: on to the next one without a stop (the army turns at the next tick).
                    reg.order(army.name(), reg.order(army.name()).advance());
                    ArmyWorldData.get(server).markDirty();
                    LogWriter.info("RWARMY waypoint-passed " + army.name() + " left=" + reg.order(army.name()).via.size());
                } else if (r.free.emptied()) {
                    // Like a company that lost every member to an unload: wait for chunks, not blocked.
                    Map<EntityNPCInterface, Integer> frozen = new HashMap<EntityNPCInterface, Integer>();
                    for (EntityNPCInterface npc : r.members) { frozen.put(npc, npc.ticksExisted); }
                    stale.put(army.key(), frozen);
                    r.cancel(); runs.remove(army.key());
                    state(reg, army.name(), ArmyOrder.State.WAITING);
                } else if (r.free.done()) {
                    LogWriter.info("RWARMY freeforall-end " + army.name() + " " + r.free.status());
                    boolean arrived = r.free.arrived() > 0 && !r.free.fellShort();
                    r.free.finish();
                    r.cancel();
                    state(reg, army.name(), arrived ? ArmyOrder.State.ARRIVED : ArmyOrder.State.BLOCKED);
                }
                continue;
            }
            double slowest = Double.POSITIVE_INFINITY;
            boolean done = true, arrived = true;
            for (Squad s : r.squads) {
                done &= s.isFinished(); arrived &= s.arrived() || (!r.joining && !r.finalLeg && s.closeEnough(6));
                slowest = Math.min(slowest, s.progress());
            }
            if (!r.joining) {
                for (Squad s : r.squads) { s.limitAdvance(slowest + ArmyCompanies.MAX_LEAD); }
            }
            if (done || r.age >= 2400) {
                if (r.joining && done && arrived) {
                    r.cancel(); runs.remove(army.key()); // rebuild with the reunited membership, same durable goal
                } else if (!r.joining && done && arrived && !r.finalLeg) {
                    // A geometric arrival ends ONE leg. Keep the membership, lanes and durable goal.
                    for (Squad s : r.squads) { s.cancelArmy(); }
                    r.squads.clear(); r.age = 0;
                    startLeg(army.name(), r, order);
                    if (r.squads.isEmpty() && !loosen(reg, army, r, order)) {
                        state(reg, army.name(), ArmyOrder.State.BLOCKED); r.cancel();
                    }
                } else if (done && !arrived && emptied(r)) {
                    // M11.6: a company lost every member to an unload; that waits for chunks, it is not a blocked
                    // path. The run is rebuilt once they tick again (a ticket or a player loads them).
                    Map<EntityNPCInterface, Integer> frozen = new HashMap<EntityNPCInterface, Integer>();
                    for (EntityNPCInterface npc : r.members) { frozen.put(npc, npc.ticksExisted); }
                    stale.put(army.key(), frozen);
                    r.cancel(); runs.remove(army.key());
                    state(reg, army.name(), ArmyOrder.State.WAITING);
                } else if (done && arrived || !loosen(reg, army, r, order)) {
                    state(reg, army.name(), done && arrived ? ArmyOrder.State.ARRIVED : ArmyOrder.State.BLOCKED);
                    r.cancel(); // timeout never implies arrival and never teleports
                }
            }
        }
        if (ticks % 20 == 0 && (ArmyTickets.maxMarches() > 0 || !tickets.holders().isEmpty())) { tickets(reg); }
        tickets.generate(ticks);
    }

    /** M11.6: once per second; which armies hold chunks and which chunks. Nothing at RwArmyMaxMarches=0. */
    private void tickets(ArmyRegistry reg) {
        List<String> active = new ArrayList<String>();
        Map<String, String> names = new HashMap<String, String>();
        Map<String, WorldServer> worlds = new HashMap<String, WorldServer>();
        for (Army army : reg.list()) {
            ArmyOrder order = reg.order(army.name());
            WorldServer world = order == null ? null : DimensionManager.getWorld(order.dimension);
            if (order == null || !order.active() || world == null) { continue; }
            active.add(army.key()); names.put(army.key(), army.name()); worlds.put(army.key(), world);
        }
        List<String> granted = ArmyTicketPlan.slots(tickets.holders(), active, ArmyTickets.maxMarches());
        queued.retainAll(active);
        queued.removeAll(granted);
        for (String key : active) {
            if (!granted.contains(key) && queued.add(key)) {
                LogWriter.info("RWARMY tickets " + names.get(key) + " queued slots=" + granted.size() + "/"
                        + ArmyTickets.maxMarches() + " (marches without tickets)");
            }
        }
        Map<String, LinkedHashSet<Long>> wanted = new HashMap<String, LinkedHashSet<Long>>();
        Map<String, Boolean> resume = new HashMap<String, Boolean>();
        Map<String, List<EntityNPCInterface>> lives = new HashMap<String, List<EntityNPCInterface>>();
        for (String key : active) {
            Run r = runs.get(key);
            List<EntityNPCInterface> live = new ArrayList<EntityNPCInterface>();
            if (r != null) {
                for (EntityNPCInterface npc : r.members) {
                    if (!npc.isDead && npc.world == worlds.get(key)) { live.add(npc); }
                }
            }
            lives.put(key, live);
            if (live.isEmpty() || ArmyTickets.maxMarches() == 0) { continue; }
            // Keep the saved last known position current (queued armies too), so a march that lost its
            // chunks or a restart without players resumes here once it holds a slot.
            List<ArmyClusters.Point> points = new ArrayList<ArmyClusters.Point>();
            for (EntityNPCInterface npc : live) {
                points.add(new ArmyClusters.Point(npc.world.provider.getDimension(), npc.posX, npc.posY, npc.posZ));
            }
            ArmyClusters.Cluster main = ArmyClusters.cluster(points, ArmyCommandService.clusterRadius(),
                    ArmyClusters.DEFAULT_MIN_MEMBERS).get(0);
            if (reg.noteSeen(key, main.dimension, main.x, main.y, main.z, server.getWorld(0).getTotalWorldTime())) {
                ArmyWorldData.get(server).markDirty();
            }
        }
        for (String key : granted) {
            Army army = reg.get(names.get(key));
            ArmyOrder order = reg.order(army.name());
            List<EntityNPCInterface> live = lives.get(key);
            if (!live.isEmpty()) {
                double[] xs = new double[live.size()], zs = new double[live.size()];
                for (int i = 0; i < live.size(); i++) { xs[i] = live.get(i).posX; zs[i] = live.get(i).posZ; }
                wanted.put(key, order.mode == ArmyOrder.Mode.FREEFORALL
                        ? ArmyTicketPlan.marching(xs, zs, order.x, order.z, ArmyTicketPlan.RADIUS, ArmyTicketPlan.MAX_CHUNKS_FREE)
                        : ArmyTicketPlan.members(xs, zs, ArmyTicketPlan.RADIUS, ArmyTicketPlan.MAX_CHUNKS_PER_MARCH));
            } else if (army.lastSeen() >= 0 && army.lastDimension() == order.dimension) {
                wanted.put(key, ArmyTicketPlan.resume(army.lastX(), army.lastZ()));
                resume.put(key, Boolean.TRUE);
            }
        }
        tickets.apply(granted, names, worlds, wanted, resume);
    }

    private Run build(String army, List<EntityNPCInterface> live, ArmyOrder order) {
        Collections.sort(live, Comparator.comparing(npc -> npc.getUniqueID().toString()));
        Run run = new Run(live);
        if (order.mode == ArmyOrder.Mode.FREEFORALL) {
            // M11.11: no join phase, no companies; every member starts from where it stands.
            noppes.npcs.rework.formation.SquadManager.stop(live);
            run.free = ArmyFreeMarch.start(army, live, order);
            return run;
        }
        double[] xs = new double[live.size()], zs = new double[live.size()];
        for (int i = 0; i < live.size(); i++) { xs[i] = live.get(i).posX; zs[i] = live.get(i).posZ; }
        boolean[] inMain = ArmyCompanies.mainMembers(xs, zs, ArmyCommandService.clusterRadius());
        List<EntityNPCInterface> joined = new ArrayList<EntityNPCInterface>();
        double mainX = 0, mainZ = 0;
        for (int i = 0; i < live.size(); i++) {
            if (inMain[i]) { joined.add(live.get(i)); mainX += xs[i]; mainZ += zs[i]; }
        }
        final double centreX = mainX / joined.size(), centreZ = mainZ / joined.size();
        EntityNPCInterface leader = Collections.min(joined, Comparator.comparingDouble(npc ->
                Math.hypot(npc.posX - centreX, npc.posZ - centreZ)));
        List<EntityNPCInterface> behind = new ArrayList<EntityNPCInterface>(live);
        behind.removeAll(joined);
        World world = leader.world;
        if (!behind.isEmpty()) {
            run.joining = true;
            List<List<EntityNPCInterface>> groups = ArmyCompanies.split(behind, order.companySize);
            Slot[] slots = ArmyCompanies.macro(groups.size(), order.companySize, SquadOrder.Shape.OBRAMBA);
            for (int i = 0; i < groups.size(); i++) {
                double x = FormationMath.worldX(centreX, 0, slots[i]);
                double z = FormationMath.worldZ(centreZ, 0, slots[i]);
                List<EntityNPCInterface> group = groups.get(i);
                double gx = 0, gz = 0;
                for (EntityNPCInterface npc : group) { gx += npc.posX; gz += npc.posZ; }
                final double groupX = gx / group.size(), groupZ = gz / group.size();
                EntityNPCInterface joinLeader = Collections.min(group, Comparator.comparingDouble(npc ->
                        Math.hypot(npc.posX - groupX, npc.posZ - groupZ)));
                double[] target = ArmyWaypoints.next(joinLeader.posX, joinLeader.posY, joinLeader.posZ,
                        x, leader.posY, z, CustomNpcs.NpcNavRange, joinLeader.getNavigator().getPathSearchRange());
                if (target != null) { target[1] = ground(joinLeader.world, target[0], target[2], target[1]); }
                PathTrack approach = target == null ? null : anchorPath(joinLeader.getNavigator(), target);
                if (target == null) { run.cancel(); run.squads.clear(); return run; }
                if (!complete(approach, target[0], target[1], target[2])) {
                    run.cancel(); run.squads.clear();
                    LogWriter.info("RWARMY blocked " + army + " reason=no-complete-join-path");
                    return run;
                }
                SquadOrder join = new SquadOrder(SquadOrder.Shape.LEGIJA, 4, target[0], target[1], target[2], 0,
                        order.speed, order.stance == ArmyOrder.Stance.ENGAGE, false, false);
                Squad s = SquadManager.start(world, army + "-join-" + i, group, join, approach);
                if (s != null) { run.squads.add(s); run.paths++; }
            }
            LogWriter.info("RWARMY join " + army + " stragglers=" + behind.size());
            return run;
        }
        startLeg(army, run, order);
        return run;
    }

    private void startLeg(String army, Run run, ArmyOrder order) {
        List<EntityNPCInterface> live = run.members;
        double centreX = 0, centreZ = 0;
        for (EntityNPCInterface npc : live) { centreX += npc.posX; centreZ += npc.posZ; }
        final double x = centreX / live.size(), z = centreZ / live.size();
        EntityNPCInterface leader = Collections.min(live, Comparator.comparingDouble(npc ->
                Math.hypot(npc.posX - x, npc.posZ - z)));
        double distance = ArmyWaypoints.distance(leader.posX, leader.posY, leader.posZ, order.x, order.y, order.z);
        if (run.legs > 0 && distance > run.remaining - 1) {
            LogWriter.info("RWARMY blocked " + army + " reason=no-leg-progress"); return;
        }
        double range = Math.min(CustomNpcs.NpcNavRange, leader.getNavigator().getPathSearchRange());
        double[] target = ArmyWaypoints.next(leader.posX, leader.posY, leader.posZ, order.x, order.y, order.z,
                CustomNpcs.NpcNavRange, leader.getNavigator().getPathSearchRange());
        if (target == null) { LogWriter.info("RWARMY blocked " + army + " reason=invalid-range"); return; }
        run.finalLeg = ArmyWaypoints.finalLeg(target, order.x, order.y, order.z);
        if (!run.finalLeg) { target[1] = ground(leader.world, target[0], target[2], target[1]); }
        LogWriter.info("RWARMY waypoint " + army + " from=" + leader.posX + "," + leader.posY + "," + leader.posZ
                + " target=" + target[0] + "," + target[1] + "," + target[2] + " manhattan="
                + ArmyWaypoints.distance(leader.posX, leader.posY, leader.posZ, target[0], target[1], target[2])
                + " range=" + range + " final=" + run.finalLeg);
        PathTrack path = anchorPath(leader.getNavigator(), target);
        run.paths = 1; run.totalPaths++; run.legs++; run.remaining = distance;
        // QA 10. 12.: in forest the search often ends a few blocks short of the waypoint. A partial path that
        // brings the army clearly nearer its goal becomes this leg; the next leg searches on from its end.
        if (!complete(path, target[0], target[1], target[2]) && path != null && !run.finalLeg) {
            double left = ArmyWaypoints.distance(path.endX(), path.endY(), path.endZ(), order.x, order.y, order.z);
            if (distance - left >= 4) {
                target = new double[] {path.endX(), path.endY(), path.endZ()};
                LogWriter.info("RWARMY waypoint " + army + " partial end=" + target[0] + "," + target[1] + "," + target[2]);
            }
        }
        if (!complete(path, target[0], target[1], target[2])) {
            LogWriter.info("RWARMY blocked " + army + " reason=no-complete-path ticks=" + leader.ticksExisted
                    + " onGround=" + leader.onGround + " updateAI=" + leader.updateAI
                    + " end=" + (path == null ? "null" : path.endX() + "," + path.endY() + "," + path.endZ()));
            return;
        }
        if (run.companies == null) {
            run.yaw = path.yawAt(path.length(), 6, 0);
            if (Double.isNaN(run.yaw)) { run.yaw = leader.rotationYaw; }
        }
        double yaw = run.yaw;
        World world = leader.world;
        if (run.companies == null) {
            // Neighbours go into the same company. A deterministic UUID breaks distance ties.
            List<EntityNPCInterface> spatial = new ArrayList<EntityNPCInterface>();
            List<EntityNPCInterface> remaining = new ArrayList<EntityNPCInterface>(live);
            while (!remaining.isEmpty()) {
                EntityNPCInterface first = remaining.get(0);
                remaining.sort(Comparator.comparingDouble(npc -> npc.getDistanceSq(first)));
                int n = Math.min(order.companySize, remaining.size());
                spatial.addAll(remaining.subList(0, n)); remaining.subList(0, n).clear();
            }
            List<List<EntityNPCInterface>> groups = ArmyCompanies.split(spatial, order.companySize);
            Slot[] slots = ArmyCompanies.macro(groups.size(), order.companySize, order.shape);
            if (order.mode == ArmyOrder.Mode.SWARM && groups.size() > 1) {
                long[] seeds = new long[groups.size()];
                for (int i = 0; i < seeds.length; i++) { seeds[i] = army.hashCode() * 31L + i; }
                slots = ArmySwarm.scatter(seeds, 2 * ArmySwarm.radius(order.companySize, ArmySwarm.SEPARATION) + 2);
            }
            double[] cx = new double[groups.size()], cz = new double[groups.size()];
            for (int i = 0; i < groups.size(); i++) {
                for (EntityNPCInterface npc : groups.get(i)) { cx[i] += npc.posX; cz[i] += npc.posZ; }
                cx[i] = cx[i] / groups.get(i).size() - path.x(0);
                cz[i] = cz[i] / groups.get(i).size() - path.z(0);
            }
            int[] assignment = order.mode == ArmyOrder.Mode.SWARM ? new int[groups.size()]
                    : SlotAssigner.assign(cx, cz, slots, yaw);
            if (order.mode == ArmyOrder.Mode.SWARM) {
                if (groups.size() == 1) { slots = new Slot[] {new Slot(0, 0)}; }
                for (int i = 0; i < assignment.length; i++) { assignment[i] = i; }
            }
            run.companies = groups;
            run.lanes = new Slot[groups.size()];
            for (int i = 0; i < groups.size(); i++) { run.lanes[i] = slots[assignment[i]]; }
        }
        List<List<EntityNPCInterface>> groups = run.companies;
        for (int i = 0; i < groups.size(); i++) {
            PathTrack lane = ArmyCompanies.lane(path, run.lanes[i], yaw);
            Slot[] scatter = null;
            if (order.mode == ArmyOrder.Mode.SWARM) {
                long[] seeds = new long[groups.get(i).size()];
                for (int j = 0; j < seeds.length; j++) {
                    java.util.UUID id = groups.get(i).get(j).getUniqueID();
                    seeds[j] = id.getMostSignificantBits() ^ id.getLeastSignificantBits();
                }
                scatter = ArmySwarm.scatter(seeds, ArmySwarm.SEPARATION);
            }
            SquadOrder company = new SquadOrder(order.shape, order.shape == SquadOrder.Shape.OBRAMBA ? 3 :
                    order.shape == SquadOrder.Shape.KOLONA ? 2 : 4, lane.endX(), lane.endY(), lane.endZ(), yaw,
                    order.speed, order.stance == ArmyOrder.Stance.ENGAGE, run.finalLeg, true, scatter);
            Squad s = SquadManager.start(world, army + "-company-" + i, groups.get(i), company, lane);
            if (s != null) { run.squads.add(s); }
        }
        LogWriter.info("RWARMY march " + army + " companies=" + run.squads.size() + " members=" + live.size()
                + " paths=1 size=" + order.companySize);
    }

    /**
     * A new army leg takes ownership of the leader's navigation. A dormant chunk can retain
     * its old, unfinished member path; vanilla returns that path for the same target without
     * searching the newly loaded terrain. Invalidate it BEFORE the single anchor request.
     * Do not retry a fresh failure or reinterpret an incomplete path as arrival.
     */
    static PathTrack anchorPath(PathNavigate navigator, double[] target) {
        PathTrack old = Squad.toTrack(navigator.getPath());
        navigator.clearPath();
        PathTrack fresh = Squad.toTrack(navigator.getPathToXYZ(target[0], target[1], target[2]));
        if (old != null) {
            LogWriter.info("RWARMY anchor-refresh oldEnd=" + old.endX() + "," + old.endY() + "," + old.endZ()
                    + " freshEnd=" + (fresh == null ? "null" : fresh.endX() + "," + fresh.endY() + "," + fresh.endZ()));
        }
        return fresh;
    }

    /**
     * QA 10. 12.: a waypoint between start and goal got a height interpolated between the two, often metres
     * above or below the real terrain, so a good path to it counted as incomplete and the army stood "blocked"
     * in any hilly forest. A waypoint stands on the ground (leaves and plants do not count).
     */
    static double ground(World world, double x, double z, double fallback) {
        net.minecraft.util.math.BlockPos column = new net.minecraft.util.math.BlockPos(x, fallback, z);
        if (!world.isBlockLoaded(column)) { return fallback; }
        net.minecraft.util.math.BlockPos top = world.getTopSolidOrLiquidBlock(column);
        return top.getY() > 0 ? top.getY() : fallback;
    }

    private static boolean complete(PathTrack path, double x, double y, double z) {
        return path != null && Math.hypot(path.endX() - x, path.endZ() - z) <= Squad.GOAL_REACHED
                && Math.abs(path.endY() - y) <= Squad.GOAL_REACHED;
    }
}
