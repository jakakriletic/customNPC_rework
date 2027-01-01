package noppes.npcs.rework.army;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.climb.Climbs;
import noppes.npcs.rework.formation.FormationMath;
import noppes.npcs.rework.formation.FormationMoveTask;
import noppes.npcs.rework.formation.SquadOrder;

/**
 * March of one army (owner decisions 13. and 24. 12. 2026): everybody sets off at once on a line of his own, nobody waits
 * and nobody queues; the formation is taken only at the goal.
 *
 * <p>One {@link MarchField} (walking distance to the goal around the army) is shared by all members, so there is no path
 * search to wait for. Every member holds his own lane in a broad front, walks straight along it while the ground allows,
 * and otherwise picks his own way round ({@link MarchSteer}). He is steered every tick by direction, not from path point
 * to path point, and steps up a block without stopping. Members at the back walk a little faster; the front never
 * slows down. A member that cannot get through is reported blocked and never holds the others. Never teleports.
 * Runs on the server thread from {@link ArmyMarches}.
 */
public final class ArmyFreeMarch {
    /** Vanilla path searches per army per tick: only for members that are stuck or cannot see their slot. */
    public static final int PATH_BUDGET = 4;
    /** Members look ahead this often. */
    static final int PLAN = 5;
    static final int LANES = 10, MEMBER_SEARCH = 30, STALE = 40, MAX_CHUNKS = 420, REFRESH = 300;
    static final double SETTLE = 10.0, ARRIVE = 0.5, LEAVE = 1.5, SNAP = 0.3, MOVED = 24;
    /** Blocks around the goal that must be loaded before slots are placed on real ground. */
    static final int GOAL_AREA = 24;
    /** From this near a member heads for his own slot whenever he sees it. */
    static final double SEE_SLOT = 26;
    /** March pace in blocks per tick at speed 1 (a walking player), and its limit. */
    static final double PACE = 0.2, MAX_PACE = 0.55, HORSE = 1.3;
    /** Blocks between lanes of neighbours, and how far sideways a member may be before he only heads for the goal. */
    static final double LANE = 1.8, STRAY = 24;
    /** Half the width (blocks) in which an army goes round something big. */
    static final double BERTH = 14;
    /** Ticks a member may look for a way to his own place among the others before he takes the nearest free one. */
    static final int NEAR = 160;
    /** No progress for this long means stuck. */
    static final int NO_PROGRESS = 50;

    /** What all marches of one world share. */
    private static final class Ground {
        final MarchTerrain terrain;
        final MarchCrowd crowd = new MarchCrowd();
        int tick = -1;
        Ground(World world) { terrain = ArmyGround.of(world); }
    }

    private static final Map<World, Ground> grounds = new IdentityHashMap<World, Ground>();
    private static final List<EntityNPCInterface> removeFrom = new ArrayList<EntityNPCInterface>();
    private static final List<EntityAIBase> removeTask = new ArrayList<EntityAIBase>();
    private static final Set<ArmyFreeMarch> live = new HashSet<ArmyFreeMarch>();
    private static final Map<EntityNPCInterface, ArmyFreeMarch> marching = new IdentityHashMap<EntityNPCInterface, ArmyFreeMarch>();
    private static int ids;

    /** MARCH: his own line or way; OWN: a vanilla path to get free; SLOT: straight onto his place; HOLD: stands. */
    enum Phase { MARCH, OWN, SLOT, HOLD }

    private final class Member {
        final EntityNPCInterface npc;
        final Task task;
        final ArmyFreePlan.Walker walk = new ArmyFreePlan.Walker();
        final MarchSteer.Body body = new MarchSteer.Body();
        final float step;
        /** Small personal difference in pace, so a front does not move like one block. */
        final double pace;
        Phase phase = Phase.MARCH;
        int lastSearch = -1000, lastTicks, stale, planned = -1000, cellsUntil = -1, hopUntil = -1, bumps, near = -1;
        double sx, sy, sz, face;
        /** Local slot in the formation at the goal (latecomers are placed behind these). */
        noppes.npcs.rework.formation.Slot local;
        /** Place across the front (blocks from its middle), and where he is now. */
        double lane, lat;
        /** Direction he was told to walk, speed factor for catching up. */
        double dx, dz, hurry = 1;
        boolean own;
        int left = MarchField.INF, best = MarchField.INF, bestAt;
        boolean busy, ticking = true;
        /** His own way inside the army's band ({@link MarchStream}); null while there is none. */
        MarchField way;
        /** Where he last planned and how far that plan holds (blocks); since when he is among the slots. */
        double fromX, fromZ, reach = 99;
        /** Cut off from everybody else when the last field was made; the way he climbs out ({@link MarchRescue}). */
        boolean cut;
        int[] out;
        int outAt, outSince, outNext;
        /** M28: a rider who finds the way of his horse himself, until when, and when he may again. */
        int leadUntil = -1, leadNext;

        Member(EntityNPCInterface npc) {
            this.npc = npc; this.task = new Task(this); lastTicks = npc.ticksExisted; step = npc.stepHeight;
            pace = 0.95 + 0.1 * ((npc.getUniqueID().getLeastSignificantBits() >>> 7 & 1023) / 1023.0);
            body.id = ids++ & 1023;
        }
        ArmyFreeMarch march() { return ArmyFreeMarch.this; }
        boolean controls() { return !finished && ticking && !busy && !npc.isDead; }
        void progress() { best = MarchField.INF; bestAt = ticks; }
    }

    /** Same priority and mutex as a formation member: wander, return home and moving path do not run. */
    private static final class Task extends EntityAIBase {
        private final Member m;
        Task(Member m) { this.m = m; setMutexBits(FormationMoveTask.MUTEX); }
        @Override public boolean shouldExecute() { return m.controls(); }
        @Override public boolean shouldContinueExecuting() { return m.controls(); }
        @Override public void updateTask() {
            if (m.phase == Phase.HOLD) { hold(m); }
            else if (m.phase != Phase.OWN) { m.march().drive(m); }
        }
    }

    private final String army;
    private ArmyOrder order;
    private final World world;
    private final Ground ground;
    private final MarchSteer steer;
    private final List<Member> members = new ArrayList<Member>();
    /** Fields for men and for horses: in use, and being built. */
    private final MarchField[] field = new MarchField[2], next = new MarchField[2];
    /** Side by side ways through the current fields, being made: one entry for men, one for horses. */
    private final MarchStream[] streams = new MarchStream[2];
    private final List<List<Member>> streamOf = new ArrayList<List<Member>>(Arrays.asList(new ArrayList<Member>(), new ArrayList<Member>()));
    private int ways;
    private final Long2IntOpenHashMap[] learned = {new Long2IntOpenHashMap(), new Long2IntOpenHashMap()};
    private int ticks, budget, searches, fields, builtAt = -1000;
    private long fieldNanos;
    private double builtX, builtZ;
    private boolean finished, rebuild = true, passed;
    /** M20: chunks of the field in use; the ground from which the real goal can be reached, when a wall lies between; the leaned ladders it counts with. */
    private LongOpenHashSet chunks = new LongOpenHashSet();
    private MarchField beyond;
    private int version, walledAt = -1000;
    /** Slots were placed on real ground; false while the goal area was not loaded (a far target). */
    private boolean grounded;
    /** The slots were checked against the walking distance around the goal. */
    private boolean checked;
    /** Members of the last full slot layout; latecomer rows keep its width. */
    private int layoutN = 1;
    private double yaw, goalX, goalY, goalZ, radius;
    /** Middle of the marching members, direction of the front, and the direction its lanes were dealt for. */
    private double midX, midZ, frontX, frontZ, lanesX, lanesZ;

    private ArmyFreeMarch(String army, World world, ArmyOrder order) {
        this.army = army; this.world = world; this.order = order;
        Ground g = grounds.get(world);
        if (g == null) { grounds.put(world, g = new Ground(world)); }
        ground = g;
        steer = new MarchSteer(g.terrain);
    }

    /** Everybody starts to walk on the next tick. Never null. */
    static ArmyFreeMarch start(String army, List<EntityNPCInterface> npcs, ArmyOrder order) {
        ArmyFreeMarch f = new ArmyFreeMarch(army, npcs.get(0).world, order);
        for (EntityNPCInterface npc : npcs) { f.enlist(npc); }
        live.add(f);
        f.aim();
        LogWriter.info("RWARMY freeforall " + army + " members=" + f.members.size() + " speed=" + order.speed
                + " front=" + Math.round(f.frontWidth()));
        return f;
    }

    private Member enlist(EntityNPCInterface npc) {
        Member m = new Member(npc);
        members.add(m);
        marching.put(npc, this);
        return m;
    }

    ArmyOrder order() { return order; }
    boolean isFinished() { return finished; }
    /** Everybody knows his way; until then this march gets more time than a refresh of ways that are in use. */
    boolean hasField() { return (field[0] != null || field[1] != null) && (ways > 0 || streams[0] == null && streams[1] == null); }

    /** A new destination (or stance, speed, waypoint) for an army already on the move: nobody stops, all turn. */
    void redirect(ArmyOrder to) {
        boolean same = to.translate == order.translate && to.x == order.x && to.y == order.y && to.z == order.z && to.shape == order.shape
                && to.files == order.files && Double.compare(to.yaw, order.yaw) == 0;
        order = to;
        passed = false;
        if (same) { return; }
        for (Member m : members) {
            if (m.phase == Phase.OWN) { m.npc.getNavigator().clearPath(); }
            m.phase = Phase.MARCH;
            m.local = null;
            m.near = -1;
            m.way = null;
            m.out = null;
            m.walk.clear(ticks, m.npc.posX, m.npc.posZ);
            m.progress();
            m.planned = -1000; m.cellsUntil = m.hopUntil = -1;
        }
        aim();
    }

    /** Sets up everything that follows from the destination. */
    private void aim() {
        goalX = order.x; goalY = order.y; goalZ = order.z;
        middle();
        double dx = goalX - midX, dz = goalZ - midZ, d = Math.hypot(dx, dz);
        double way = d < 1 ? members.get(0).npc.rotationYaw : FormationMath.yawOf(dx, dz);
        frontX = FormationMath.forwardX(way); frontZ = FormationMath.forwardZ(way);
        yaw = Double.isNaN(order.yaw) ? way : order.yaw;
        Arrays.fill(field, null);
        Arrays.fill(next, null);
        Arrays.fill(streams, null);
        beyond = null;
        ways = 0;
        for (Long2IntOpenHashMap l : learned) { l.clear(); }
        rebuild = true; builtAt = -1000;
        assignSlots();
        dealLanes();
        for (int i = 0; i < members.size(); i++) { plan(members.get(i)); }
    }

    /** M7 U7: an army member steered here uses vanilla navigation, like a formation member. */
    public static boolean contains(EntityNPCInterface npc) { return marching.containsKey(npc); }

    /** Task removal happens at the army tick (world tick END), never inside an NPC's own task loop. */
    static void flushRemovals() {
        for (int i = 0; i < removeFrom.size(); i++) { removeFrom.get(i).tasks.removeTask(removeTask.get(i)); }
        removeFrom.clear(); removeTask.clear();
    }

    // ---- slots at the goal

    /** Every member gets its own destination slot around the goal, on standable ground where possible.
     * A new member reassigns all slots, so the formation stays complete; nobody restarts its walk. */
    private void assignSlots() {
        grounded = goalLoaded();
        checked = false;
        int n = members.size();
        double[] xs = new double[n], zs = new double[n];
        for (int i = 0; i < n; i++) { xs[i] = members.get(i).npc.posX; zs[i] = members.get(i).npc.posZ; }
        noppes.npcs.rework.formation.Slot[] chosen = new noppes.npcs.rework.formation.Slot[n];
        if (order.translate) {
            // Snapshot each offset once. A field rebuild or casualty must not re-dress the ranks.
            double cx = 0, cz = 0;
            for (int i = 0; i < n; i++) { cx += xs[i]; cz += zs[i]; }
            Set<Long> occupied = new HashSet<Long>();
            layoutN = n; radius = 0;
            for (int i = 0; i < n; i++) {
                Member m = members.get(i);
                if (m.local == null) { m.local = ArmyFreePlan.offset(xs[i] - cx / n, zs[i] - cz / n, yaw); }
                place(m, m.local, new double[] {FormationMath.worldX(goalX, yaw, m.local),
                        FormationMath.worldZ(goalZ, yaw, m.local), yaw}, occupied);
            }
            return;
        }
        int[] kinds = new int[n];
        for (int i = 0; i < n; i++) { kinds[i] = noppes.npcs.rework.battle.Battles.place(members.get(i).npc); }
        double[][] dest = ArmyFreePlan.destinations(xs, zs, kinds, goalX, goalZ, yaw,
                ArmyFreePlan.slots(order.shape, n, order.files), chosen);
        layoutN = n;
        radius = 0;
        Set<Long> used = new HashSet<Long>();
        for (int i = 0; i < n; i++) {
            place(members.get(i), chosen[i], dest[i], used);
            if (members.get(i).phase == Phase.HOLD) { members.get(i).phase = Phase.MARCH; }
        }
    }

    private void place(Member m, noppes.npcs.rework.formation.Slot local, double[] dest, Set<Long> used) {
        m.local = local;
        double[] spot = standable(dest[0], goalY, dest[1], used, m.body.wide);
        m.sx = spot[0]; m.sy = spot[1]; m.sz = spot[2]; m.face = dest[2];
        radius = Math.max(radius, Math.hypot(m.sx - goalX, m.sz - goalZ));
    }

    /** Somebody already stands in the formation at the goal. */
    private boolean anyHeld() {
        for (Member m : members) { if (m.phase == Phase.HOLD && m.local != null) { return true; } }
        return false;
    }

    /**
     * Owner request (QA 13. 12. 2026): members that join after the formation began to stand get new slots behind
     * it; nobody already given a slot moves.
     */
    private void appendSlots(List<Member> fresh) {
        List<noppes.npcs.rework.formation.Slot> held = new ArrayList<noppes.npcs.rework.formation.Slot>();
        Set<Long> used = new HashSet<Long>();
        for (Member m : members) {
            if (fresh.contains(m) || m.local == null) { continue; }
            held.add(m.local);
            used.add(MarchTerrain.key((int) Math.floor(m.sx), (int) Math.floor(m.sz)));
        }
        int k = fresh.size();
        noppes.npcs.rework.formation.Slot[] slots = ArmyFreePlan.appended(
                held.toArray(new noppes.npcs.rework.formation.Slot[held.size()]), k, order.shape, layoutN, order.files);
        double[] xs = new double[k], zs = new double[k];
        for (int i = 0; i < k; i++) { xs[i] = fresh.get(i).npc.posX; zs[i] = fresh.get(i).npc.posZ; }
        noppes.npcs.rework.formation.Slot[] chosen = new noppes.npcs.rework.formation.Slot[k];
        double[][] dest = ArmyFreePlan.destinations(xs, zs, goalX, goalZ, yaw, slots, chosen);
        for (int i = 0; i < k; i++) { place(fresh.get(i), chosen[i], dest[i], used); }
        LogWriter.info("RWARMY freeforall-append " + army + " new=" + k + " held=" + held.size());
    }

    /** The whole slot area around the goal is loaded, so every slot can stand on real ground. */
    private boolean goalLoaded() {
        return world.isAreaLoaded(new BlockPos(goalX, goalY, goalZ), GOAL_AREA);
    }

    /** Nearest free cell somebody can stand in and walk to (not a roof or a pit the army cannot reach). */
    private double[] standable(double x, double y, double z, Set<Long> used, boolean wide) {
        MarchField f = field[wide ? 1 : 0];
        boolean check = f != null && f.kind != MarchField.Kind.AROUND;
        // Beside his place; else, where the ground is tight, the free cell nearest to the goal; else anywhere he can stand.
        for (int pass = check ? 0 : 2; pass < 3; pass++) {
            double cx = pass == 1 ? goalX : x, cz = pass == 1 ? goalZ : z;
            for (int r = 0; r <= (pass == 1 ? 24 : 5); r++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) { continue; }
                        int bx = (int) Math.floor(cx) + dx, bz = (int) Math.floor(cz) + dz;
                        int sy = ground.terrain.near(bx, (int) Math.floor(y + 0.05), bz, 10, wide);
                        if (sy == MarchTerrain.NONE || used.contains(MarchTerrain.key(bx, bz))) { continue; }
                        if (pass < 2 && !reachable(f, bx, sy, bz)) { continue; }
                        used.add(MarchTerrain.key(bx, bz));
                        boolean exact = r == 0 && pass != 1;
                        return new double[] {exact ? x : bx + 0.5, sy, exact ? z : bz + 0.5};
                    }
                }
            }
        }
        return new double[] {x, y, z};
    }

    /** The cell belongs to the ground around the goal: not on a roof, a ledge or behind a wall. */
    private boolean reachable(MarchField f, int x, int y, int z) {
        int c = f.cost(x, y, z);
        return c != MarchField.INF && c <= 100 + 22 * Math.hypot(x + 0.5 - goalX, z + 0.5 - goalZ);
    }

    /** With the ground around the goal known: places nobody can walk to are given up for ones that can be reached. */
    private void checkSlots() {
        checked = true;
        Set<Long> used = new HashSet<Long>();
        List<Member> bad = new ArrayList<Member>();
        for (Member m : members) {
            MarchField f = field[m.body.wide ? 1 : 0];
            int x = (int) Math.floor(m.sx), z = (int) Math.floor(m.sz);
            boolean ok = m.phase == Phase.HOLD || f == null || f.kind == MarchField.Kind.AROUND
                    || reachable(f, x, (int) Math.floor(m.sy + 0.05), z);
            if (!ok || !used.add(MarchTerrain.key(x, z))) { bad.add(m); }
        }
        for (Member m : bad) {
            double[] spot = standable(m.sx, goalY, m.sz, used, m.body.wide);
            m.sx = spot[0]; m.sy = spot[1]; m.sz = spot[2];
            radius = Math.max(radius, Math.hypot(m.sx - goalX, m.sz - goalZ));
        }
        if (!bad.isEmpty()) { LogWriter.info("RWARMY freeforall-slots " + army + " moved=" + bad.size()); }
    }

    /** He has been trying to get to his place among the others for too long: the free ground beside him is good enough. */
    private void settle(Member m) {
        EntityNPCInterface npc = m.npc;
        Set<Long> used = new HashSet<Long>();
        for (Member o : members) {
            if (o != m) { used.add(MarchTerrain.key((int) Math.floor(o.sx), (int) Math.floor(o.sz))); }
        }
        double[] spot = standable(npc.posX, footY(npc), npc.posZ, used, m.body.wide);
        m.sx = spot[0]; m.sy = spot[1]; m.sz = spot[2];
        m.near = -1;
        if (m.phase == Phase.OWN) { npc.getNavigator().clearPath(); }
        m.phase = Phase.MARCH;
        m.progress();
    }

    /** Membership changed: drop the gone, add the new; nobody else restarts. */
    void sync(Collection<EntityNPCInterface> now) {
        Set<EntityNPCInterface> want = new HashSet<EntityNPCInterface>(now);
        for (int i = members.size() - 1; i >= 0; i--) {
            Member m = members.get(i);
            if (!want.remove(m.npc)) { release(m); members.remove(i); }
        }
        boolean standing = anyHeld();
        List<Member> fresh = new ArrayList<Member>();
        for (EntityNPCInterface npc : want) { fresh.add(enlist(npc)); }
        if (fresh.isEmpty()) { return; }
        if (!order.translate && standing && grounded) { appendSlots(fresh); } else { assignSlots(); }
        dealLanes();
    }

    /** One member leaves for good; the others walk on. False when he was the last. */
    boolean drop(EntityNPCInterface npc) {
        for (int i = members.size() - 1; i >= 0; i--) {
            if (members.get(i).npc == npc) { release(members.get(i)); members.remove(i); }
        }
        return !members.isEmpty();
    }

    private static void homeHere(EntityNPCInterface npc) {
        BlockPos here = new BlockPos(npc.posX, npc.posY + 0.5, npc.posZ);
        if (!here.equals(npc.ais.startPos())) { npc.ais.setStartPos(here); }
    }

    private void release(Member m) {
        // Stopped or sent elsewhere under way: this is his place now, he does not walk back to where he was made.
        if (m.phase != Phase.HOLD && !m.npc.isDead) { homeHere(m.npc); }
        removeFrom.add(m.npc); removeTask.add(m.task);
        if (marching.get(m.npc) == this) { marching.remove(m.npc); }
        m.npc.stepHeight = m.step;
        m.npc.rwMarching = false;
        m.npc.getNavigator().clearPath();
    }

    // ---- the front

    private void middle() {
        double x = 0, z = 0; int n = 0;
        for (Member m : members) { if (m.phase != Phase.HOLD && m.ticking) { x += m.npc.posX; z += m.npc.posZ; n++; } }
        if (n == 0) {
            for (Member m : members) { x += m.npc.posX; z += m.npc.posZ; n++; }
        }
        midX = x / Math.max(1, n); midZ = z / Math.max(1, n);
    }

    private double frontWidth() { return ArmyFreePlan.front(members.size(), LANE); }

    /** Everybody gets his own place across the front, in the order the members stand now: no two paths cross. */
    private void dealLanes() {
        lanesX = frontX; lanesZ = frontZ;
        List<Member> order = new ArrayList<Member>();
        for (Member m : members) {
            m.lat = lateral(m);
            if (m.phase != Phase.HOLD) { order.add(m); }
        }
        Collections.sort(order, (a, b) -> Double.compare(a.lat, b.lat));
        int n = order.size();
        double width = ArmyFreePlan.front(n, LANE);
        for (int i = 0; i < n; i++) {
            Member m = order.get(i);
            // Half a step of personal jitter: a line of men, not a comb.
            m.lane = this.order.translate ? m.lat : n == 1 ? 0 : (i / (n - 1.0) - 0.5) * width + (m.pace - 1) * 12;
            // Round a big obstacle the same order, in a narrower stream.
            if (m.way == null) { m.body.berth = n == 1 ? 0 : (i / (n - 1.0) - 0.5) * Math.min(width, 2 * BERTH); }
        }
    }

    /** Blocks from the middle of the army across its direction, positive along (-frontZ, frontX). */
    private double lateral(Member m) { return (m.npc.posX - midX) * -frontZ + (m.npc.posZ - midZ) * frontX; }

    private void front() {
        middle();
        double x = 0, z = 0;
        for (Member m : members) { if (m.controls() && m.phase == Phase.MARCH) { x += m.dx; z += m.dz; } }
        double len = Math.hypot(x, z);
        if (len > 0.2) {
            x = frontX * 3 + x / len; z = frontZ * 3 + z / len;
            len = Math.hypot(x, z);
            if (len > 1.0E-3) { frontX = x / len; frontZ = z / len; }
        }
        if (frontX * lanesX + frontZ * lanesZ < 0.8) { dealLanes(); }
        // Those at the back step out; the front keeps its pace and never waits.
        List<Integer> all = new ArrayList<Integer>();
        for (Member m : members) {
            m.lat = lateral(m);
            if (m.controls() && m.phase == Phase.MARCH && m.left != MarchField.INF) { all.add(m.left); }
        }
        if (all.isEmpty()) { return; }
        Collections.sort(all);
        int mid = all.get(all.size() / 2);
        for (Member m : members) {
            double behind = m.left == MarchField.INF ? 0 : (m.left - mid) / 10.0 - 5;
            m.hurry = 1 + Math.max(0, Math.min(0.3, behind / 50));
        }
    }

    // ---- the shared field

    /** Time for this army's field this tick; the caller splits the world's budget. */
    void field(long nanos) {
        // A refresh can find only held or inactive members. Keep the current field
        // and retry when someone can march, without resetting their progress.
        MarchField man = pending(next);
        if (man == null && wantsField()) {
            begin();
            man = pending(next);
        }
        if (man == null) {
            if (beyond != null && !beyond.ready()) { long at = System.nanoTime(); beyond.step(at + nanos); fieldNanos += System.nanoTime() - at; return; }
            streams(nanos);
            return;
        }
        long from = System.nanoTime(), until = from + nanos;
        boolean ready = true;
        for (MarchField f : next) { if (f != null && !f.step(until)) { ready = false; break; } }
        fieldNanos += System.nanoTime() - from;
        if (!ready) { return; }
        field[0] = next[0]; field[1] = next[1];
        next[0] = next[1] = null;
        for (Member m : members) {
            m.progress();
            MarchField f = field[m.body.wide ? 1 : 0];
            m.cut = f != null && m.controls() && m.phase != Phase.HOLD && !m.body.wide
                    && f.covers((int) Math.floor(m.npc.posX), (int) Math.floor(m.npc.posZ))
                    && steer.left(f, m.npc.posX, footY(m.npc), m.npc.posZ, false) == MarchField.INF;
        }
        if (man.kind == MarchField.Kind.NEAREST && Math.hypot(man.endX + 0.5 - goalX, man.endZ + 0.5 - goalZ) > 1.5) {
            // Walled in or on the other side of something nobody can cross: form up as near as the army gets.
            LogWriter.info("RWARMY freeforall-nearest " + army + " goal=" + (int) goalX + "," + (int) goalY + "," + (int) goalZ
                    + " end=" + man.endX + "," + man.endY + "," + man.endZ);
            walledAt = ticks;
            if (beyond == null && Siege.has(npcs())) {
                int y = ground.terrain.near((int) Math.floor(goalX), (int) Math.floor(goalY + 0.05), (int) Math.floor(goalZ), 8, false);
                if (y != MarchTerrain.NONE) { beyond = MarchField.toNearest(ground.terrain, false, new int[] {(int) Math.floor(goalX), y, (int) Math.floor(goalZ)}, chunks, new int[0], 0, 60000); }
            }
            goalX = man.endX + 0.5; goalY = man.endY; goalZ = man.endZ + 0.5;
            assignSlots();
            checked = true;
        } else if (!grounded && goalLoaded()) {
            assignSlots();
            checked = true;
            LogWriter.info("RWARMY freeforall-slots " + army + " grounded at goal");
        } else if (!checked && grounded && man.kind == MarchField.Kind.GOAL) { checkSlots(); }
        for (int k = 0; k < 2; k++) { streams[k] = field[k] == null ? null : stream(k); }
    }

    /** Ways for everybody who still has some way to go; small groups near the goal need none. */
    private MarchStream stream(int k) {
        List<Member> of = streamOf.get(k);
        of.clear();
        for (Member m : members) {
            if (m.controls() && (m.body.wide ? 1 : 0) == k && m.phase == Phase.MARCH
                    && Math.hypot(m.npc.posX - m.sx, m.npc.posZ - m.sz) > SEE_SLOT) { of.add(m); }
        }
        if (of.size() < 4) { return null; }
        int[] feet = new int[of.size() * 3];
        double[] lane = new double[of.size()], slots = new double[of.size() * 2];
        for (int i = 0; i < of.size(); i++) {
            Member m = of.get(i);
            int y = ground.terrain.floor(m.npc.posX, footY(m.npc), m.npc.posZ, m.body.wide);
            feet[i * 3] = (int) Math.floor(m.npc.posX);
            feet[i * 3 + 1] = y == MarchTerrain.NONE ? (int) Math.floor(footY(m.npc)) : y;
            feet[i * 3 + 2] = (int) Math.floor(m.npc.posZ);
            lane[i] = m.lane; slots[i * 2] = m.sx; slots[i * 2 + 1] = m.sz;
        }
        return new MarchStream(ground.terrain, field[k], k == 1, feet, lane, slots);
    }

    private void streams(long nanos) {
        for (int k = 0; k < 2; k++) {
            MarchStream s = streams[k];
            if (s == null) { continue; }
            long from = System.nanoTime();
            boolean ready = s.step(from + nanos);
            fieldNanos += System.nanoTime() - from;
            if (!ready) { return; }
            List<Member> of = streamOf.get(k);
            ways = 0;
            for (int i = 0; i < of.size(); i++) {
                Member m = of.get(i);
                m.way = s.way(i);
                if (m.way != null) { m.body.berth = s.rest[i]; ways++; }
            }
            of.clear();
            streams[k] = null;
        }
    }

    static MarchField pending(MarchField[] pair) {
        return pair[0] != null ? pair[0] : pair[1];
    }

    private boolean wantsField() {
        if (members.isEmpty()) { return false; }
        if (rebuild) { return ticks - builtAt >= 20; }
        if (version != ground.terrain.version || ground.terrain.climbable() && ticks - builtAt > 160 && ticks % 20 == 0 && Climbs.queues(members.get(0).npc, 60)) { return ticks - builtAt >= 20; }
        MarchField f = field[0] != null ? field[0] : field[1];
        if (f == null) { return true; }
        if (ticks - builtAt < 40) { return false; }
        if (f.kind == MarchField.Kind.AROUND) {
            return Math.hypot(midX - builtX, midZ - builtZ) > MOVED || ticks - builtAt > REFRESH;
        }
        return ticks - builtAt > REFRESH * 2 || Math.hypot(midX - builtX, midZ - builtZ) > MOVED * 2.5;
    }

    private void begin() {
        boolean needed = false;
        for (Member m : members) {
            if (m.ticking && m.phase != Phase.HOLD) { needed = true; break; }
        }
        if (!needed) { return; }
        version = ground.terrain.version;
        ArmyGround.crowds(world, ground.terrain);
        rebuild = false; builtAt = ticks; builtX = midX; builtZ = midZ; fields++;
        LongOpenHashSet at = new LongOpenHashSet();
        List<int[]> cells = new ArrayList<int[]>();
        cells.add(null); cells.add(null);
        int[] n = new int[2];
        int[][] feet = {new int[members.size() * 3], new int[members.size() * 3]};
        for (Member m : members) {
            if (!m.ticking || m.phase == Phase.HOLD) { continue; }
            EntityNPCInterface npc = m.npc;
            at.add(MarchTerrain.key((int) Math.floor(npc.posX) >> 4, (int) Math.floor(npc.posZ) >> 4));
            int w = m.body.wide ? 1 : 0, y = ground.terrain.floor(npc.posX, footY(npc), npc.posZ, m.body.wide);
            if (y == MarchTerrain.NONE) { y = (int) Math.floor(footY(npc)); }
            feet[w][n[w]++] = (int) Math.floor(npc.posX); feet[w][n[w]++] = y; feet[w][n[w]++] = (int) Math.floor(npc.posZ);
        }
        chunks = ArmyFreePlan.region(at, goalX, goalZ, MAX_CHUNKS, new ArmyFreePlan.Loaded() {
            @Override public boolean loaded(int cx, int cz) { return ground.terrain.tile(cx, cz) != null; }
        });
        for (long c : chunks) { ground.terrain.refresh((int) (c >> 32), (int) c, 100); }
        for (int w = 0; w < 2; w++) {
            if (n[w] == 0) { continue; }
            next[w] = new MarchField(ground.terrain, w == 1, goalX, (int) Math.floor(goalY + 0.05), goalZ, chunks,
                    Arrays.copyOf(feet[w], n[w]), learned[w]);
        }
    }

    // ---- ticks

    /** One army tick at world tick END. */
    void tick(int serverTick) {
        if (finished) { return; }
        ticks++;
        budget = PATH_BUDGET;
        if (ground.tick != serverTick) {
            ground.tick = serverTick;
            ground.terrain.time((int) world.getTotalWorldTime());
            ground.crowd.begin(serverTick);
            for (ArmyFreeMarch f : live) {
                if (f.ground != ground || f.finished) { continue; }
                for (Member m : f.members) {
                    if (!m.npc.isDead) { ground.crowd.add(m.body.id, m.npc.posX, m.npc.posZ, m.phase == Phase.MARCH); }
                }
            }
        }
        int ticking = 0;
        for (Member m : members) {
            EntityNPCInterface npc = m.npc;
            m.stale = npc.ticksExisted == m.lastTicks ? m.stale + 1 : 0;
            m.lastTicks = npc.ticksExisted;
            m.ticking = !npc.isDead && !npc.isKilled() && npc.world == world && m.stale <= STALE;
            if (!m.ticking) { continue; }
            ticking++;
            if ((ticks + m.body.id & 3) == 0 || ticks < 4) { ensureTask(m); }
            boolean was = m.busy;
            if ((ticks + m.body.id) % 5 == 0 || was && !hasEnemy(npc) || npc.rwFighter != null) { m.busy = busy(npc); }
            m.body.wide = mount(npc) != null;
            boolean control = m.controls();
            npc.stepHeight = control ? 1.0f : m.step;
            npc.rwMarching = control && m.phase != Phase.HOLD;
            // Ready to fight on the way: CNPC lets him go for enemies only near his home, so home walks with him.
            if (control && order.stance == ArmyOrder.Stance.ENGAGE && m.phase != Phase.HOLD && (ticks + m.body.id) % 20 == 0 && npc.onGround) { homeHere(npc); }
            if (was && !m.busy) {
                m.phase = Phase.MARCH; m.planned = -1000; m.progress(); m.walk.reset(ticks, npc.posX, npc.posZ);
            }
        }
        if (ticking == 0) { return; }
        if (ticks % 20 == 7 && CustomNpcs.RwSiege > 0) { siege(); }
        if (ticks % LANES == 0) { front(); }
        for (int i = 0; i < members.size(); i++) {
            Member m = members.get(i);
            if (m.controls() && ((ticks + i) % PLAN == 0 || m.planned < 0 || m.phase == Phase.MARCH && m.reach < 4
                    && Math.hypot(m.npc.posX - m.fromX, m.npc.posZ - m.fromZ) >= m.reach - 0.2)) { decide(m); }
        }
        if (!order.via.isEmpty() && !passed && ticks % 10 == 0) { passed = throughWaypoint(); }
    }

    /** Half the army has come by the waypoint: the whole army turns to the next one without stopping. */
    private boolean throughWaypoint() {
        int near = 0, n = 0;
        for (Member m : members) {
            if (!m.ticking) { continue; }
            n++;
            if (Math.hypot(m.npc.posX - goalX, m.npc.posZ - goalZ) <= 10 + radius) { near++; }
        }
        return n > 0 && near * 2 >= n;
    }

    /** The order can go on to its next waypoint. */
    boolean passed() { return passed; }

    /** A wall between them and the goal, or a long way round: men with ladders of the army put them up. */
    private void siege() {
        List<EntityNPCInterface> men = new ArrayList<EntityNPCInterface>();
        for (Member m : members) { if (m.controls() && !m.body.wide) { men.add(m.npc); } }
        if (men.isEmpty()) { return; }
        int faction = men.get(0).getFaction().id;
        if (walledAt >= 0 && version != ground.terrain.version) {
            // A ladder stands: on to where they were sent.
            walledAt = -1000;
            for (Member m : members) { if (m.phase == Phase.HOLD) { m.phase = Phase.MARCH; } m.walk.clear(ticks, m.npc.posX, m.npc.posZ); m.progress(); }
            aim();
            return;
        }
        MarchField f = walledAt >= 0 ? beyond : field[0] != null && field[0].kind == MarchField.Kind.GOAL ? field[0] : null;
        if (f != null && f.ready() && (Siege.has(men) || Siege.of(world, faction, false) != null)) { Siege.of(world, faction, true).want(men, f, chunks); }
    }

    private final double[] to = new double[2];
    /** With a ladder on his shoulder: to the place where it goes up, and there he raises it. */
    private void bear(Member m) {
        int k = Siege.guide(m.npc, to);
        m.phase = Phase.MARCH; m.planned = ticks; m.reach = 3; m.own = false;
        m.dx = k == 1 ? to[0] : 0; m.dz = k == 1 ? to[1] : 0;
        if (k == 2) { face(m.npc, FormationMath.yawOf(to[0], to[1]), false); m.body.ux = to[0]; m.body.uz = to[1]; }
        m.progress(); m.walk.reset(ticks, m.npc.posX, m.npc.posZ);
    }

    /** The way goes up or down a ladder here: to its foot, onto it, or he waits until there is room. */
    private boolean ladder(Member m) {
        if (m.body.wide || !ground.terrain.climbable() || !Climbs.on() || m.hopUntil > ticks) { return false; }
        MarchSteer.Body b = m.body;
        MarchField f = m.way != null && steer.left(m.way, b.x, b.y, b.z, false) != MarchField.INF ? m.way : field[0];
        int y = ground.terrain.floor(b.x, b.y, b.z, false);
        if (f == null || y == MarchTerrain.NONE) { return false; }
        MarchClimb c = MarchClimb.ahead(ground.terrain, f, (int) Math.floor(b.x), y, (int) Math.floor(b.z));
        if (c == null) { return false; }
        if (c.gone) {
            if (f == m.way) { m.way = null; m.planned = -1000; }
            m.dx = m.dz = 0; b.ux = b.uz = 0; m.progress(); m.walk.reset(ticks, b.x, b.z);
            return true;
        }
        if (m.phase == Phase.OWN) { m.npc.getNavigator().clearPath(); }
        m.phase = Phase.MARCH; m.planned = ticks; m.own = false;
        double dx = c.sx() - b.x, dz = c.sz() - b.z, d = Math.hypot(dx, dz);
        if (d > 0.8 && !c.early(m.npc, d)) { m.dx = dx / d; m.dz = dz / d; m.reach = d; return true; }
        if (d > 0.8 || !c.mount(m.npc)) { m.dx = m.dz = 0; b.ux = b.uz = 0; }
        m.progress(); m.walk.reset(ticks, b.x, b.z);
        return true;
    }

    private void decide(Member m) {
        EntityNPCInterface npc = m.npc;
        if (npc.rwClimb != null || npc.rwAloft) { m.progress(); m.walk.reset(ticks, npc.posX, npc.posZ); m.planned = -1000; return; }
        if (npc.rwSiege != null) { bear(m); return; }
        double toSlot = Math.hypot(npc.posX - m.sx, npc.posZ - m.sz), dy = Math.abs(footY(npc) - m.sy);
        if (m.phase == Phase.HOLD) {
            if (toSlot <= LEAVE && dy <= 1.5) { return; }
            m.phase = Phase.MARCH; m.progress();
        }
        if (toSlot <= ARRIVE && dy <= 1.5) {
            m.phase = Phase.HOLD; stopHorizontal(npc);
            return;
        }
        if (m.out != null) { return; }
        body(m);
        m.left = steer.left(field[m.body.wide ? 1 : 0], npc.posX, footY(npc), npc.posZ, m.body.wide);
        if (m.cut && m.left == MarchField.INF && ticks >= m.outNext && climb(m)) { return; }
        if (m.leadUntil > ticks) { m.progress(); m.walk.reset(ticks, npc.posX, npc.posZ); return; }
        if (m.body.wide && ticks >= m.leadNext && toSlot > 3 && field[1] != null && (m.left == MarchField.INF || m.walk.fails() > 0 || ticks - m.bestAt > 24)) {
            // Squeezed in where the shared field sees no room for a horse: he looks for himself, and comes back onto the common way.
            m.leadUntil = ticks + 80; m.leadNext = ticks + 100; m.planned = ticks; m.phase = Phase.MARCH;
            return;
        }
        if (atGoal(m, toSlot)) {
            if (m.near < 0) { m.near = ticks; }
            if (ticks - m.near > NEAR) { settle(m); return; }
        } else { m.near = -1; }
        int now = m.left != MarchField.INF && toSlot > SEE_SLOT ? m.left : (int) (toSlot * 10);
        if (now < m.best - 10) { m.best = now; m.bestAt = ticks; }
        if (toSlot > 2 && ladder(m)) { return; }
        if (ticks - m.bestAt > 25 && ground.terrain.climbable() && Climbs.queues(npc, 12)) { m.progress(); m.walk.reset(ticks, npc.posX, npc.posZ); } // his turn on the ladder comes
        boolean still = m.walk.stuck(ticks, npc.posX, npc.posZ);
        if (m.walk.blocked()) {
            if (m.walk.retryDue(ticks)) { recover(m); }
            return;
        }
        if (still || ticks - m.bestAt > (m.phase == Phase.OWN ? NO_PROGRESS * 3 : NO_PROGRESS)) { recover(m); return; }
        if (m.phase == Phase.OWN && !npc.getNavigator().noPath()) {
            npc.getNavigator().setSpeed(speedIn(npc, paceOf(m)));
            return;
        }
        plan(m);
    }

    /** Fallen into a pit nobody can walk out of: he climbs out, instead of being left behind. */
    private boolean climb(Member m) {
        m.outNext = ticks + 100;
        EntityNPCInterface npc = m.npc;
        MarchField f = field[0];
        int y = ground.terrain.floor(npc.posX, footY(npc), npc.posZ, false);
        if (f == null || m.body.wide || y == MarchTerrain.NONE) { return false; }
        m.out = MarchRescue.way(ground.terrain, f, (int) Math.floor(npc.posX), y, (int) Math.floor(npc.posZ), false);
        if (m.out == null) { return false; }
        if (m.phase == Phase.OWN) { npc.getNavigator().clearPath(); }
        m.phase = Phase.MARCH;
        m.outAt = 0; m.outSince = ticks;
        LogWriter.info("RWARMY freeforall-climb " + army + " uuid=" + npc.getUniqueID() + " from=" + (int) Math.floor(npc.posX) + ","
                + y + "," + (int) Math.floor(npc.posZ) + " cells=" + m.out.length / 3);
        return true;
    }

    /** One tick of climbing out, cell by cell; up a ledge hand over hand. */
    private void climbOn(Member m) {
        EntityNPCInterface npc = m.npc;
        int i = m.outAt * 3;
        double dx = m.out[i] + 0.5 - npc.posX, dz = m.out[i + 2] + 0.5 - npc.posZ, d = Math.hypot(dx, dz), up = m.out[i + 1] - npc.posY;
        if (d < 0.35 && Math.abs(up) < 0.7) {
            m.outSince = ticks;
            if (++m.outAt * 3 >= m.out.length) { m.out = null; m.cut = false; m.planned = -1000; m.progress(); m.walk.reset(ticks, npc.posX, npc.posZ); }
            return;
        }
        if (ticks - m.outSince > 80) { m.out = null; m.planned = -1000; return; }
        if (!npc.getNavigator().noPath()) { npc.getNavigator().clearPath(); }
        npc.getMoveHelper().setMoveTo(npc.posX + dx, npc.posY, npc.posZ + dz, speedIn(npc, 0.14));
        npc.fallDistance = 0;
        if (up > 0.05 && d < 1.4) { npc.motionY = Math.max(npc.motionY, 0.2); }
        if (d > 1.0E-3) { m.body.ux = dx / d; m.body.uz = dz / d; }
    }

    private void body(Member m) {
        MarchSteer.Body b = m.body;
        b.x = m.npc.posX; b.y = footY(m.npc); b.z = m.npc.posZ;
        b.gx = m.sx; b.gz = m.sz;
        double far = Math.hypot(m.sx - b.x, m.sz - b.z), off = m.lane - m.lat;
        // Out into his lane at once, back in towards his slot over the last stretch.
        double ease = Math.max(0, Math.min(1, (far - 16) / 24));
        b.shift = order.translate || Math.abs(off) > STRAY + frontWidth() / 2 ? 0 : Math.max(-0.75, Math.min(0.75, off / 8)) * ease;
    }

    /** Among the slots, on the ground around the goal. */
    private boolean atGoal(Member m, double toSlot) {
        MarchField f = field[m.body.wide ? 1 : 0];
        return f != null && f.kind != MarchField.Kind.AROUND && m.left != MarchField.INF && toSlot <= 2 * radius + 6
                && m.left <= 10 * (radius + 8);
    }

    /** New direction for a walking member. */
    private void plan(Member m) {
        EntityNPCInterface npc = m.npc;
        m.planned = ticks;
        body(m);
        MarchSteer.Body b = m.body;
        double far = Math.hypot(m.sx - b.x, m.sz - b.z);
        if (m.hopUntil > ticks) { return; }
        if (far <= SEE_SLOT && steer.straight(b, m.sx, m.sy, m.sz)) {
            m.phase = Phase.SLOT; m.own = true;
            return;
        }
        m.phase = Phase.MARCH;
        m.reach = 99; m.fromX = b.x; m.fromZ = b.z;
        MarchField f = field[b.wide ? 1 : 0];
        int to = m.way == null ? MarchField.INF : steer.left(m.way, b.x, b.y, b.z, b.wide);
        boolean led = to != MarchField.INF && to > 50;
        if (m.cellsUntil > ticks && f != null && cells(m, led ? m.way : f)) { return; }
        boolean inside = !led && f != null && f.kind != MarchField.Kind.AROUND && m.left != MarchField.INF
                && m.left <= 10 * (radius + 5);
        if (inside || far <= 5) {
            // Among the slots, his own out of sight: a short search round whatever is in the way.
            if (own(m, m.sx, m.sy, m.sz)) { return; }
            f = null;
        }
        if (steer.plan(b, f, led ? m.way : null, ground.crowd)) { m.dx = steer.ux; m.dz = steer.uz; m.own = steer.own; m.reach = steer.reach; }
        else if (f == null || !cells(m, f)) { m.dx = (m.sx - b.x) / Math.max(1, far); m.dz = (m.sz - b.z) / Math.max(1, far); }
    }

    private final int[] ahead = new int[16 * 3];

    /** Exactly along the field, cell by cell: through a gap too tight for a free line. */
    private boolean cells(Member m, MarchField f) {
        MarchSteer.Body b = m.body;
        int y = ground.terrain.floor(b.x, b.y, b.z, b.wide);
        int n = y == MarchTerrain.NONE ? 0 : f.descend((int) Math.floor(b.x), y, (int) Math.floor(b.z), 2, ahead);
        if (n == 0) { return false; }
        int k = n > 1 && Math.hypot(ahead[0] + 0.5 - b.x, ahead[2] + 0.5 - b.z) < 0.45 ? 1 : 0;
        double dx = ahead[k * 3] + 0.5 - b.x, dz = ahead[k * 3 + 2] + 0.5 - b.z, d = Math.hypot(dx, dz);
        if (d < 0.05) { return false; }
        m.dx = dx / d; m.dz = dz / d; m.own = false; m.reach = d;
        return true;
    }

    /** Stuck: along the field cell by cell; a hop aside with a fresh look at the ground; a vanilla path. In turn. */
    private void recover(Member m) {
        EntityNPCInterface npc = m.npc;
        m.bestAt = ticks;
        // Close to his slot but held up (a ledge, a crowd): he has arrived where he stands.
        if (m.walk.fails() >= 2 && onGround(npc) && Math.hypot(npc.posX - m.sx, npc.posZ - m.sz) <= SETTLE) {
            m.sx = npc.posX; m.sy = footY(npc); m.sz = npc.posZ;
            m.phase = Phase.HOLD;
            stopHorizontal(npc);
            return;
        }
        body(m);
        int attempt = m.walk.recovery(ticks, npc.posX, npc.posZ);
        if (m.phase == Phase.OWN) { npc.getNavigator().clearPath(); }
        m.phase = Phase.MARCH;
        MarchField f = field[m.body.wide ? 1 : 0];
        switch (attempt % 3) {
            case 0:
                m.cellsUntil = ticks + 60;
                break;
            case 1:
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        ground.terrain.refresh(((int) Math.floor(npc.posX) >> 4) + dx, ((int) Math.floor(npc.posZ) >> 4) + dz, 20);
                    }
                }
                rebuild = true;
                double side = npc.getRNG().nextBoolean() ? 1 : -1, back = npc.getRNG().nextDouble() * 0.8;
                double hx = -m.dz * side - m.dx * back, hz = m.dx * side - m.dz * back, h = Math.max(1.0E-3, Math.hypot(hx, hz));
                m.dx = hx / h; m.dz = hz / h; m.hopUntil = ticks + 14;
                break;
            default:
                int y = ground.terrain.floor(npc.posX, footY(npc), npc.posZ, m.body.wide);
                int n = f == null || y == MarchTerrain.NONE ? 0
                        : f.descend((int) Math.floor(npc.posX), y, (int) Math.floor(npc.posZ), 14, ahead);
                if (n > 2) { own(m, ahead[n * 3 - 3] + 0.5, ahead[n * 3 - 2], ahead[n * 3 - 1] + 0.5); }
                else { own(m, m.sx, m.sy, m.sz); }
        }
        if (m.walk.blocked() && attempt == ArmyFreePlan.MAX_FAILS) {
            LogWriter.info("RWARMY freeforall-blocked " + army + " uuid=" + npc.getUniqueID() + " at="
                    + (int) npc.posX + "," + (int) footY(npc) + "," + (int) npc.posZ);
        }
        m.planned = m.phase == Phase.OWN || m.hopUntil > ticks ? ticks : -1000;
    }

    /** One vanilla search, bounded in range; true while the member follows it. */
    private boolean own(Member m, double tx, double ty, double tz) {
        if (budget <= 0 || ticks - m.lastSearch < MEMBER_SEARCH) { return false; }
        EntityNPCInterface npc = m.npc;
        double[] b = ArmyWaypoints.next(npc.posX, footY(npc), npc.posZ, tx, ty, tz, CustomNpcs.NpcNavRange, searchRange(npc));
        if (b == null) { return false; }
        budget--; searches++; m.lastSearch = ticks;
        PathNavigate nav = npc.getNavigator();
        nav.clearPath();
        Path p = search(npc, b[0], b[1], b[2]);
        if (p == null || p.getCurrentPathLength() < 2) { return false; }
        nav.setPath(p, speedIn(npc, paceOf(m)));
        m.phase = Phase.OWN;
        return true;
    }

    // ---- walking (inside the NPC's own tick)

    private double paceOf(Member m) {
        double v = Math.min(MAX_PACE, PACE * Math.pow(order.speed, 0.75)) * (order.translate ? 1 : m.pace * m.hurry);
        IAttributeInstance a = m.npc.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED);
        double base = a.getBaseValue();
        // The NPC's own walking speed counts, within reason, so an army stays together; slowness still slows.
        v *= Math.max(0.8, Math.min(1.25, base / 0.25));
        if (base > 0) { v *= Math.min(1.5, a.getAttributeValue() / base); }
        return m.body.wide ? v * HORSE : v;
    }

    /**
     * Speed argument of the move helper that gives {@code v} blocks per tick on the ground. Vanilla accelerates by the
     * square of the speed (it is both the acceleration and the stick); a ridden horse by its own speed times the
     * rider's stick.
     */
    static double speedIn(EntityNPCInterface npc, double v) {
        double own = Math.max(1.0E-3, npc.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue());
        EntityLiving horse = mount(npc);
        if (horse != null) {
            double h = Math.max(0.05, horse.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue());
            return Math.min(1, v * 0.463 / h) / own;
        }
        return Math.min(1, Math.sqrt(v / 2.16)) / own;
    }

    private void drive(Member m) {
        EntityNPCInterface npc = m.npc;
        if (npc.rwClimb != null || npc.rwAloft) { return; }
        if (m.out != null) { climbOn(m); return; }
        if (m.leadUntil > ticks) {
            npc.getMoveHelper().action = EntityMoveHelper.Action.WAIT;
            if (!npc.getNavigator().noPath()) { npc.getNavigator().clearPath(); }
            if (noppes.npcs.rework.mount.Rider.march(npc, m.sx, m.sz, (float) Math.min(0.7, paceOf(m) * 1.8))) { double r = Math.toRadians(npc.rotationYaw); m.dx = m.body.ux = -Math.sin(r); m.dz = m.body.uz = Math.cos(r); return; }
            m.leadUntil = -1; m.leadNext = ticks + 60; m.planned = -1000;
        }
        EntityLiving walker = mount(npc) != null ? mount(npc) : npc;
        MarchSteer.Body b = m.body;
        double x = npc.posX, z = npc.posZ, wx = m.dx, wz = m.dz, v = paceOf(m);
        if (m.phase == Phase.SLOT) {
            wx = m.sx - x; wz = m.sz - z;
            double d = Math.hypot(wx, wz);
            if (d < 0.12) { hold(m); return; }
            wx /= d; wz /= d;
            v = Math.min(v, 0.05 + d * 0.14); // comes to a stop on his place instead of over it
        }
        // Winding between trees or up a stair he slows down enough to hit the next step.
        boolean tight = m.phase == Phase.MARCH && m.reach < 2.5;
        if (tight) { v = Math.min(v, 0.14 + 0.08 * m.reach); }
        if (wx * wx + wz * wz < 0.25) { npc.getMoveHelper().action = EntityMoveHelper.Action.WAIT; return; }
        if (!tight && m.cellsUntil <= ticks || m.phase == Phase.SLOT) {
            // Room for everybody on open ground; at a gate or round a house the way comes first.
            double side = ground.crowd.aside(b.id, x, z, wx, wz, b.wide ? 2.6 : 1.3) * (m.own ? 0.9 : 0.3);
            if (Math.abs(side) > 0.03) {
                double ax = wx - wz * side, az = wz + wx * side, al = Math.hypot(ax, az);
                ax /= al; az /= al;
                if (free(npc, x + ax * 0.9, z + az * 0.9, b.wide)) { wx = ax; wz = az; }
            }
        }
        // Turns like a man on foot: quickly, but not on the spot.
        double have = b.ux * b.ux + b.uz * b.uz;
        if (have < 0.5) { b.ux = wx; b.uz = wz; }
        else {
            double dot = b.ux * wx + b.uz * wz, cross = b.ux * wz - b.uz * wx;
            double angle = Math.atan2(cross, dot), most = Math.toRadians(tight ? 60 : m.phase == Phase.SLOT ? 40 : 22);
            angle = Math.max(-most, Math.min(most, angle));
            double cos = Math.cos(angle), sin = Math.sin(angle), ux = b.ux * cos - b.uz * sin;
            b.uz = b.ux * sin + b.uz * cos; b.ux = ux;
            double l = Math.hypot(b.ux, b.uz);
            b.ux /= l; b.uz /= l;
            if (dot < 0.4) { v *= 0.5; }
        }
        double on = v * 2 + 0.35;
        if (edge(npc, x + b.ux * on, z + b.uz * on, b.wide)) {
            // Carried towards a deep drop in a bend: straight onto the planned way, or stop short of it.
            b.ux = wx; b.uz = wz;
            walker.motionX *= 0.3; walker.motionZ *= 0.3;
            v = edge(npc, x + wx * 0.7, z + wz * 0.7, b.wide) ? 0.02 : Math.min(v, 0.12);
            m.planned = -1000;
        }
        if (!npc.getNavigator().noPath()) { npc.getNavigator().clearPath(); }
        npc.getMoveHelper().setMoveTo(x + b.ux * 3, footY(npc), z + b.uz * 3, speedIn(npc, v));
        if (walker.isInWater()) {
            // Vanilla wades at half a block per second; a marching man swims about two.
            walker.motionX += b.ux * 0.02; walker.motionZ += b.uz * 0.02;
            if (walker.collidedHorizontally) { walker.motionY = Math.max(walker.motionY, 0.2); }
        } else if (walker.collidedHorizontally && walker.onGround) {
            if (m.bumps == 1) { b.pressed = 3; m.planned = -1000; }
            if (++m.bumps >= 3) { walker.getJumpHelper().setJumping(); m.bumps = 0; m.planned = -1000; }
            door(npc, b);
        } else { m.bumps = 0; }
    }

    /** Over there the ground is gone, deeper than a march goes down. */
    private boolean edge(EntityNPCInterface npc, double x, double z, boolean wide) {
        int px = (int) Math.floor(npc.posX), pz = (int) Math.floor(npc.posZ), nx = (int) Math.floor(x), nz = (int) Math.floor(z);
        if (px == nx && pz == nz) { return false; }
        int y = ground.terrain.floor(npc.posX, footY(npc), npc.posZ, wide);
        if (y == MarchTerrain.NONE) { return false; }
        for (int d = 0; d <= MarchTerrain.DROP + 1; d++) {
            if (!MarchTerrain.pass(ground.terrain.cls(nx, y - d, nz)) || ground.terrain.cls(nx, y - d, nz) == MarchTerrain.WATER) { return false; }
        }
        return true;
    }

    /** The next step in this direction is ordinary ground. */
    private boolean free(EntityNPCInterface npc, double x, double z, boolean wide) {
        int px = (int) Math.floor(npc.posX), pz = (int) Math.floor(npc.posZ), nx = (int) Math.floor(x), nz = (int) Math.floor(z);
        if (px == nx && pz == nz) { return true; }
        int y = ground.terrain.floor(npc.posX, footY(npc), npc.posZ, wide);
        return y != MarchTerrain.NONE && ground.terrain.step(px, y, pz, nx, nz, 1, wide) != MarchTerrain.NONE;
    }

    /** A closed wooden door in the way: opened by an NPC that may use doors. */
    private void door(EntityNPCInterface npc, MarchSteer.Body b) {
        if (npc.ais.doorInteract == 2) { return; }
        BlockPos p = new BlockPos(npc.posX + b.ux * 0.8, npc.posY + 0.1, npc.posZ + b.uz * 0.8);
        IBlockState s = world.getBlockState(p);
        if (s.getBlock() instanceof BlockDoor && s.getMaterial() == Material.WOOD && !BlockDoor.isOpen(world, p)) {
            ((BlockDoor) s.getBlock()).toggleDoor(world, p, true);
        }
    }

    private static void hold(Member m) {
        // Members walking to rear slots push the holders: step straight back onto the slot.
        if (Math.hypot(m.npc.posX - m.sx, m.npc.posZ - m.sz) > SNAP) {
            m.npc.getNavigator().clearPath();
            m.npc.getMoveHelper().setMoveTo(m.sx, m.sy, m.sz, speedIn(m.npc, 0.08));
        } else {
            stopHorizontal(m.npc);
            // Settle onto the slot centre: a held member pressed by a neighbour drifts back, it does not stay
            // up to SNAP off (two such neighbours would stand 0.4 apart). A small step, no turning.
            m.npc.motionX = settle(m.sx - m.npc.posX);
            m.npc.motionZ = settle(m.sz - m.npc.posZ);
            face(m.npc, m.face, false);
        }
    }

    /*
     * QA bitka 3 (12. 12. 2026): a rider sits a block above the ground and is never onGround. A member on a horse it
     * steers is measured by the horse: its feet, its ground contact, its size and its own navigator.
     */
    private static EntityLiving mount(EntityNPCInterface npc) {
        return ArmyMarches.rides(npc) ? (EntityLiving) npc.getRidingEntity() : null;
    }

    static double footY(EntityNPCInterface npc) {
        EntityLiving h = mount(npc);
        return h != null ? h.posY : npc.posY;
    }

    private static boolean onGround(EntityNPCInterface npc) {
        EntityLiving h = mount(npc);
        return h != null ? h.onGround : npc.onGround;
    }

    private static float searchRange(EntityNPCInterface npc) {
        EntityLiving h = mount(npc);
        return (h != null ? h : npc).getNavigator().getPathSearchRange();
    }

    /** A path to the point for the body that walks: the NPC, or the horse it rides (searched, not set on it). */
    private static Path search(EntityNPCInterface npc, double x, double y, double z) {
        EntityLiving h = mount(npc);
        if (h == null) { return npc.getNavigator().getPathToXYZ(x, y, z); }
        PathNavigate hn = h.getNavigator();
        hn.clearPath(); // vanilla copies the rider's path here every tick; a cached one would be returned unsearched
        return hn.getPathToXYZ(x, y, z);
    }

    private boolean busy(EntityNPCInterface npc) {
        return npc.rwFighter != null || npc.isRiding() && !ArmyMarches.rides(npc) || order.stance == ArmyOrder.Stance.ENGAGE && ArmyEngage.fights(npc);
    }

    private static boolean hasEnemy(EntityNPCInterface npc) {
        return npc.getAttackTarget() != null && npc.getAttackTarget().isEntityAlive()
                || npc.getRevengeTarget() != null && npc.getRevengeTarget().isEntityAlive();
    }

    private void ensureTask(Member m) {
        EntityAITasks t = m.npc.tasks;
        for (EntityAITasks.EntityAITaskEntry e : t.taskEntries) { if (e.action == m.task) { return; } }
        t.addTask(FormationMoveTask.PRIORITY, m.task);
    }

    // ---- result

    /** Every ticking member holds its slot or has given up; fighting members are not done yet. */
    boolean done() {
        if (finished) { return true; }
        if (!order.via.isEmpty()) { return false; }
        if (walledAt >= 0 && (ticks - walledAt < 160 && Siege.has(npcs()) || Siege.coming(world, members.get(0).npc.getFaction().id))) { return false; }
        boolean any = false;
        for (Member m : members) {
            if (!m.ticking) { continue; }
            any = true;
            // Somebody locked in for good does not keep the others on the march.
            boolean lost = m.cut && m.out == null && m.left == MarchField.INF && m.walk.fails() >= 2;
            if (m.busy || m.phase != Phase.HOLD && !lost && !m.walk.gaveUp(ticks)) { return false; }
        }
        return any;
    }

    /** The army stands clearly away from where it was sent: nobody could get there. */
    boolean fellShort() { return Math.hypot(goalX - order.x, goalZ - order.z) > 8 || Math.abs(goalY - order.y) > 8; }

    /** No member ticks any more (all unloaded or dead): the march waits for chunks. */
    boolean emptied() {
        for (Member m : members) { if (m.ticking) { return false; } }
        return true;
    }

    int arrived() { int n = 0; for (Member m : members) { if (m.ticking && m.phase == Phase.HOLD) { n++; } } return n; }

    String status() {
        int arrived = 0, blocked = 0, moving = 0, fighting = 0, waiting = 0, own = 0;
        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (Member m : members) {
            if (m.ticking && m.phase != Phase.HOLD) {
                double side = lateral(m);
                lo = Math.min(lo, side); hi = Math.max(hi, side);
            }
            if (!m.ticking) { waiting++; }
            else if (m.busy) { fighting++; }
            else if (m.phase == Phase.HOLD) { arrived++; }
            else if (m.walk.blocked()) { blocked++; }
            else { moving++; if (m.own) { own++; } }
        }
        MarchField f = field[0] != null ? field[0] : field[1];
        return "mode=freeforall members=" + members.size() + " arrived=" + arrived + " moving=" + moving
                + " blocked=" + blocked + " fighting=" + fighting + " unloaded=" + waiting + " ownline=" + own
                + " fields=" + fields + " ways=" + ways + " final=" + (f != null && f.kind != MarchField.Kind.AROUND) + " searches=" + searches
                + " age=" + ticks + " spread=" + (hi < lo ? 0 : Math.round(hi - lo))
                + " fieldms=" + fieldNanos / 1000000L;
    }

    /** End: arrived members take their slot as home and face the formation direction; tasks go away. */
    void finish() {
        if (finished) { return; }
        for (Member m : members) {
            if (m.ticking && m.phase == Phase.HOLD) {
                stopHorizontal(m.npc);
                m.npc.ais.setStartPos(new BlockPos(m.sx, m.sy, m.sz));
                face(m.npc, m.face, true);
            } else if (m.ticking && !m.busy) {
                stopHorizontal(m.npc);
            }
        }
        cancel();
    }

    /** Immediate stop without anchoring; safe from a script call (task removal is deferred). */
    void cancel() {
        if (finished) { return; }
        finished = true;
        live.remove(this);
        for (Member m : members) {
            release(m);
            if (!m.busy) { stopHorizontal(m.npc); }
        }
    }

    List<EntityNPCInterface> npcs() {
        List<EntityNPCInterface> out = new ArrayList<EntityNPCInterface>();
        for (Member m : members) { out.add(m.npc); }
        return out;
    }

    static void clearAll() {
        for (ArmyFreeMarch f : new ArrayList<ArmyFreeMarch>(live)) { f.cancel(); }
        live.clear(); marching.clear(); grounds.clear();
        Siege.clear(); ArmyGround.clear();
        flushRemovals();
    }

    /** Horizontal step toward the slot centre while holding: a fraction of the offset, none within 2 cm. */
    static double settle(double off) {
        return Math.abs(off) < 0.02 ? 0 : Math.max(-0.05, Math.min(0.05, off * 0.3));
    }

    private static void stopHorizontal(EntityNPCInterface npc) {
        npc.getNavigator().clearPath();
        npc.getMoveHelper().action = EntityMoveHelper.Action.WAIT;
        npc.setAIMoveSpeed(0);
        npc.setMoveForward(0);
        npc.setMoveStrafing(0);
        npc.motionX = 0;
        npc.motionZ = 0;
    }

    private static void face(EntityNPCInterface npc, double yaw, boolean persist) {
        float y = (float) yaw;
        npc.rotationYaw = y; npc.rotationYawHead = y; npc.renderYawOffset = y;
        EntityLiving horse = mount(npc);
        if (horse != null) { horse.rotationYaw = horse.prevRotationYaw = y; horse.rotationYawHead = y; horse.renderYawOffset = y; }
        if (persist) {
            int orientation = (int) Math.round(((yaw % 360.0) + 360.0) % 360.0);
            if (npc.ais.orientation != orientation) { npc.ais.orientation = orientation; npc.updateClient = true; }
        }
    }
}
