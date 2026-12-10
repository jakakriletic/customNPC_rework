package noppes.npcs.rework.formation;

import java.util.List;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.pathfinding.RwNavigatorAccess;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.army.ArmyWaypoints;

/**
 * Enota v svetu: povezava med {@link SquadPlanner} in NPC-ji.
 *
 * <p>Tick enote tece na zacetku ticka sveta ({@link SquadManager}), preden se posodobijo
 * entitete: prebere polozaje, poklice planer in po potrebi poisce nadaljevanje poti. Ukaze
 * nato izvedejo taski clanov v svojem ticku ({@link #drive(int)}).
 *
 * <h2>Kako clan hodi</h2>
 * <ul>
 *   <li>{@code STEER}: navigator dobi pot z <b>eno samo tocko</b> nekoliko pred mestom
 *       clana. Iskanja poti ni; vanilla {@code PathNavigate} in {@code EntityMoveHelper}
 *       poskrbita za hojo, skok na stopnico in animacijo, CustomNPCs pa vidi
 *       {@code Walking = 1}, kot pri vsaki drugi poti.</li>
 *   <li>{@code PATH}: clan je dalec ali obtical, zato dobi pravo iskanje poti
 *       ({@code tryMoveToXYZ}), najvec {@link #PATH_BUDGET} na enoto na tick in najvec
 *       enkrat na {@link #PATH_INTERVAL} tickov na clana.</li>
 * </ul>
 */
public final class Squad {
    /** Najvec pravih iskanj poti na enoto na tick. */
    public static final int PATH_BUDGET = 4;
    public static final int PATH_INTERVAL = 20;
    public static final int REPLAN_INTERVAL = 20;
    /** Clan, ki se toliko tickov ni posodobil, je izven nalozenih chunkov in izpade. */
    public static final int STALE_LIMIT = 40;
    /** Predtek premikajocega se mesta; ne velja za kolono ali mirujoce sidro. */
    public static final double LEAD = 2.0;
    /**
     * Terminalna hitrost na tleh je priblizno {@code 2,2 * (atribut * speedIn)^2} blokov na
     * tick: pospesek je kvadraten v hitrosti ({@code EntityMoveHelper} nastavi
     * {@code moveForward} in {@code AIMoveSpeed} na isto vrednost), trenje tal 0,546.
     */
    public static final double GROUND_SPEED_COEFF = 2.2;
    /** Razdalja, do katere se zadnja tocka poti steje za cilj (ista meja kot v D-015). */
    public static final double GOAL_REACHED = 2.0;
    /** Konec poti zadnjega iskanja, blizji cilju od tega, pomeni uspesno iskanje. */
    public static final double ARRIVED = 1.5;

    private final int id;
    private final World world;
    private final Terrain terrain;
    private final String label;
    private final SquadOrder order;
    private final EntityNPCInterface[] members;
    private final FormationMoveTask[] tasks;
    private final SquadPlanner planner;
    private final double[] attr;

    private final double[] px;
    private final double[] py;
    private final double[] pz;
    private final boolean[] eligible;
    private final int[] lastTicksExisted;
    private final int[] staleTicks;
    private final int[] lastPathTick;
    private final double[] lastPathX;
    private final double[] lastPathZ;
    /** Pot zadnjega pravega iskanja (PATH): obvoz, ki ga clan morda se ni prehodil. */
    private final Path[] recovery;
    private final double[] lastFace;

    private int ticks;
    private int pathBudget;
    private int replanCooldown;
    private int pathRequests;
    /**
     * Razlogi clanskih iskanj (diagnostika FA5, D-066): rok {@link #PATH_INTERVAL},
     * premik cilja nad 3 bloke, opuscena pot; ter iskanja v SETTLING in nad STEER_MAX.
     * Vsako clansko iskanje steje v natanko en razlog (prednost: opuscena, premik, rok).
     */
    private int byInterval;
    private int byMove;
    private int byLost;
    private int inSettling;
    private int beyondSteer;
    private int alive;
    private boolean finished;
    private final boolean pathless;
    private boolean armyPath;

    private Squad(int id, World world, String label, SquadOrder order, EntityNPCInterface[] members,
            SquadPlanner planner, double[] attr, boolean pathless) {
        this.id = id;
        this.world = world;
        this.terrain = new WorldTerrain(world);
        this.label = label;
        this.order = order;
        this.members = members;
        this.planner = planner;
        this.attr = attr;
        this.pathless = pathless;
        int n = members.length;
        this.tasks = new FormationMoveTask[n];
        this.px = new double[n];
        this.py = new double[n];
        this.pz = new double[n];
        this.eligible = new boolean[n];
        this.lastTicksExisted = new int[n];
        this.staleTicks = new int[n];
        this.lastPathTick = new int[n];
        this.lastPathX = new double[n];
        this.lastPathZ = new double[n];
        this.recovery = new Path[n];
        this.lastFace = new double[n];
        java.util.Arrays.fill(lastPathTick, -PATH_INTERVAL);
        java.util.Arrays.fill(lastFace, Double.NaN);
        for (int i = 0; i < n; i++) {
            tasks[i] = new FormationMoveTask(this, i);
            lastTicksExisted[i] = members[i].ticksExisted;
        }
    }

    /**
     * Sestavi enoto: izbere vodjo, poisce eno pot, dodeli mesta in namesti taske.
     *
     * @return enota ali {@code null}, ce ni nobenega uporabnega clana
     */
    static Squad create(int id, World world, String label, List<EntityNPCInterface> candidates, SquadOrder order) {
        return create(id, world, label, candidates, order, null);
    }

    static Squad create(int id, World world, String label, List<EntityNPCInterface> candidates, SquadOrder order,
            PathTrack shared) {
        java.util.List<EntityNPCInterface> list = new java.util.ArrayList<EntityNPCInterface>();
        for (EntityNPCInterface npc : candidates) {
            if (npc != null && npc.world == world && !npc.isDead && !npc.isKilled() && !npc.isRiding()) {
                list.add(npc);
            }
        }
        int n = list.size();
        if (n == 0) {
            return null;
        }
        EntityNPCInterface[] members = list.toArray(new EntityNPCInterface[n]);
        double[] xs = new double[n];
        double[] zs = new double[n];
        double cx = 0;
        double cz = 0;
        for (int i = 0; i < n; i++) {
            xs[i] = members[i].posX;
            zs[i] = members[i].posZ;
            cx += xs[i];
            cz += zs[i];
        }
        cx /= n;
        cz /= n;
        int leader = 0;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            double d = (xs[i] - cx) * (xs[i] - cx) + (zs[i] - cz) * (zs[i] - cz);
            if (d < best) {
                best = d;
                leader = i;
            }
        }

        EntityNPCInterface lead = members[leader];
        Path path = shared == null ? findAnchorPath(lead, order, CustomNpcs.NpcNavRange) : null;
        PathTrack track = shared == null ? toTrack(path) : shared;
        boolean pathless = track == null;
        boolean reaches;
        if (pathless) {
            track = PathTrack.straight(lead.posX, lead.posY, lead.posZ, order.x, order.y, order.z);
            reaches = true;
        } else {
            reaches = reachesGoal(track, order);
        }

        double finalYaw = order.yaw;
        if (Double.isNaN(finalYaw)) {
            finalYaw = track.yawAt(track.length(), 6.0, 0.0);
            if (Double.isNaN(finalYaw)) {
                finalYaw = lead.rotationYaw;
            }
        }
        boolean willForm = order.formFirst && track.length() >= SquadPlanner.FORM_SKIP;
        double assignYaw = willForm ? track.yawAt(0, 0, SquadPlanner.LOOK_AHEAD) : finalYaw;
        if (Double.isNaN(assignYaw)) {
            assignYaw = finalYaw;
        }

        Slot[] slots;
        if (order.scatter() != null) {
            slots = order.scatter();
            if (slots.length != n) { throw new IllegalArgumentException("swarm member count"); }
        } else if (order.shape == SquadOrder.Shape.MARCH) {
            slots = FormationShape.keep(xs, zs, assignYaw);
        } else {
            Slot[] shape;
            switch (order.shape) {
                case OBRAMBA:
                    shape = FormationShape.ring(n, order.param);
                    break;
                case KOLONA:
                    shape = FormationShape.column(n, (int) Math.round(order.param));
                    break;
                default:
                    shape = FormationShape.legion(n, (int) Math.round(order.param));
                    break;
            }
            int[] assignment = SlotAssigner.assign(xs, zs, shape, assignYaw);
            slots = new Slot[n];
            for (int i = 0; i < n; i++) {
                slots[i] = shape[assignment[i]];
            }
        }

        double[] attr = new double[n];
        double[] vmax = new double[n];
        double speedIn = order.speed * SquadOrder.SCRIPT_SPEED_FACTOR;
        for (int i = 0; i < n; i++) {
            attr[i] = Math.max(0.01, members[i].getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue());
            double a = Math.min(1.0, attr[i] * speedIn);
            vmax[i] = Math.min(1.0, GROUND_SPEED_COEFF * a * a);
        }
        SquadPlanner planner = new SquadPlanner(slots, vmax, track, reaches, order.x, order.y, order.z, finalYaw,
                new WorldTerrain(world), order.formFirst, order.anchor);
        if (order.scatter() != null) { planner.finalGap(2); planner.beginLooseMarch(); }
        // Taski se namestijo sele v ticku enote: ukaz lahko pride iz skripte, ki tece med
        // tickom NPC-ja, in takrat se mnozice taskov ne sme spreminjati.
        Squad squad = new Squad(id, world, label, order, members, planner, attr, pathless);
        squad.armyPath = shared != null;
        return squad;
    }

    /**
     * Vanilla WalkNodeProcessor rejects neighbours farther than FOLLOW_RANGE from
     * the requested goal, so a distant goal returns null rather than a partial path.
     * Reuse the proven M11.5 waypoint geometry, but let the real navigator find
     * every leg. The order retains its final goal; reachesGoal/replaceTrack keep
     * requesting continuations. A waypoint is never a fabricated straight route.
     * The caller supplies the current config range, keeping this adapter independent
     * of mod initialization; the navigator still supplies its actual search range.
     */
    static Path findAnchorPath(EntityNPCInterface npc, SquadOrder order, int configuredRange) {
        PathNavigate nav = npc.getNavigator();
        double[] target = ArmyWaypoints.next(npc.posX, npc.posY, npc.posZ,
                order.x, order.y, order.z, configuredRange, nav.getPathSearchRange());
        if (target == null) { return null; }
        // A member may still hold a one-point steering path. Never accept it as
        // the next anchor leg through PathNavigate's cached-target shortcut.
        nav.clearPath();
        return nav.getPathToXYZ(target[0], target[1], target[2]);
    }

    public static PathTrack toTrack(Path path) {
        if (path == null || path.getCurrentPathLength() == 0) {
            return null;
        }
        int len = path.getCurrentPathLength();
        double[] xs = new double[len];
        double[] ys = new double[len];
        double[] zs = new double[len];
        for (int i = 0; i < len; i++) {
            PathPoint p = path.getPathPointFromIndex(i);
            xs[i] = p.x + 0.5;
            ys[i] = p.y;
            zs[i] = p.z + 0.5;
        }
        return new PathTrack(xs, ys, zs);
    }

    private static boolean reachesGoal(PathTrack track, SquadOrder order) {
        double dx = track.endX() - order.x;
        double dz = track.endZ() - order.z;
        double dy = track.endY() - order.y;
        // cilj je lahko blok tal (skripta je ciljala blok, v katerega gleda igralec)
        double dyFeet = Math.min(Math.abs(dy), Math.abs(dy - 1.0));
        return Math.sqrt(dx * dx + dz * dz + dyFeet * dyFeet) <= GOAL_REACHED;
    }

    /** Tick enote; klice ga {@link SquadManager} na zacetku ticka sveta. */
    void tick() {
        if (finished) {
            return;
        }
        ticks++;
        pathBudget = PATH_BUDGET;
        alive = 0;
        boolean fighting = false;
        for (int i = 0; i < members.length; i++) {
            EntityNPCInterface npc = members[i];
            if (npc == null) {
                eligible[i] = false;
                continue;
            }
            boolean ok = npc.world == world && !npc.isDead && !npc.isKilled();
            if (ok) {
                staleTicks[i] = npc.ticksExisted == lastTicksExisted[i] ? staleTicks[i] + 1 : 0;
                lastTicksExisted[i] = npc.ticksExisted;
                ok = staleTicks[i] <= STALE_LIMIT;
            }
            if (!ok) {
                drop(i);
                eligible[i] = false;
                continue;
            }
            alive++;
            ensureTask(i);
            boolean busy = busy(npc);
            if (armyPath && busy) { fighting = true; recovery[i] = null; }
            eligible[i] = !busy;
            px[i] = npc.posX;
            py[i] = npc.posY;
            pz[i] = npc.posZ;
        }
        if (alive == 0) {
            finished = true;
            return;
        }
        planner.blockCompletion(armyPath && fighting);
        planner.update(px, py, pz, eligible);
        for (int i = 0; i < members.length; i++) {
            if (!Double.isNaN(planner.faceYaw[i])) {
                lastFace[i] = planner.faceYaw[i];
            }
        }
        if (replanCooldown > 0) {
            replanCooldown--;
        }
        if (planner.needsReplan() && replanCooldown == 0) {
            if (armyPath) { planner.giveUp(); }
            else { replan(CustomNpcs.NpcNavRange); }
            replanCooldown = REPLAN_INTERVAL;
        }
        if (planner.phase() == SquadPlanner.Phase.DONE) {
            finish();
        }
    }

    /**
     * Nadaljevanje delne poti. Isce clan, ki je sidru najblizji, ker iskanje poti vedno
     * zacne pri entiteti; zacetek poti za sidrom se odreze ({@link PathTrack#fromAnchor}).
     */
    private void replan(int configuredRange) {
        double ax = planner.anchorX();
        double ay = planner.anchorY();
        double az = planner.anchorZ();
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < members.length; i++) {
            if (members[i] == null || !eligible[i]) {
                continue;
            }
            double d = (px[i] - ax) * (px[i] - ax) + (pz[i] - az) * (pz[i] - az);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        if (best < 0) {
            return;
        }
        Path path = findAnchorPath(members[best], order, configuredRange);
        pathRequests++;
        PathTrack raw = toTrack(path);
        if (raw == null) {
            planner.replaceTrack(null, false);
            return;
        }
        double[] xs = new double[raw.size()];
        double[] ys = new double[raw.size()];
        double[] zs = new double[raw.size()];
        for (int i = 0; i < raw.size(); i++) {
            PathPoint p = path.getPathPointFromIndex(i);
            xs[i] = p.x + 0.5;
            ys[i] = p.y;
            zs[i] = p.z + 0.5;
        }
        PathTrack next = PathTrack.fromAnchor(ax, ay, az, xs, ys, zs);
        planner.replaceTrack(next, reachesGoal(next, order));
    }

    /** Ali task clana {@code i} ta tick vodi NPC-ja. */
    boolean controls(int i) {
        return !finished && members[i] != null && eligible[i] && (!armyPath || !busy(members[i]));
    }

    private boolean busy(EntityNPCInterface npc) {
        // The target can be acquired after WorldTick.START. Yield before the attack AI runs,
        // including that first tick; retain the member and its destination for its return.
        return npc.isRiding() || order.engage && (npc.isAttacking() || armyPath &&
                (npc.getAttackTarget() != null && npc.getAttackTarget().isEntityAlive()
                || npc.getRevengeTarget() != null && npc.getRevengeTarget().isEntityAlive()));
    }

    /** Izvedba ukaza planerja za clana {@code i}; klice ga task v ticku NPC-ja. */
    void drive(int i) {
        EntityNPCInterface npc = members[i];
        if (npc == null) {
            return;
        }
        PathNavigate nav = npc.getNavigator();
        int mode = planner.mode[i];
        if (mode == SquadPlanner.HOLD) {
            stopHorizontal(npc);
            double face = planner.faceYaw[i];
            if (!Double.isNaN(face)) {
                face(npc, (float) face, false);
            }
            return;
        }
        double speedIn = speedIn(i, planner.speed[i]);
        double tx = planner.targetX[i];
        double ty = planner.targetY[i];
        double tz = planner.targetZ[i];
        boolean detour = activeRecovery(i, nav);
        if (refineArmyArrival(armyPath, detour, planner, i, npc, terrain, speedIn)) {
            nav.clearPath();
            return;
        }
        if (mode == SquadPlanner.STEER) {
            if (detour) {
                // Nedokoncan obvoz ohranimo tudi ob novem STEER cilju: blizina
                // novega mesta ne dokazuje proste crte (G/7 na 1f792335).
                nav.setSpeed(speedIn);
                return;
            }
            if (planner.following[i]) {
                // Zaprta ravna crta: hoja po skupni poti, brez predteka (P4, Q258).
                steer(nav, planner.aimX[i], planner.aimY[i], planner.aimZ[i], speedIn);
                return;
            }
            if (planner.phase() == SquadPlanner.Phase.MARCHING
                    && planner.anchorSpeed() > 0 && !planner.trailing[i]) {
                tx += FormationMath.forwardX(planner.yaw()) * LEAD;
                tz += FormationMath.forwardZ(planner.yaw()) * LEAD;
            }
            steer(nav, tx, ty, tz, speedIn);
            return;
        }
        double moved = Math.hypot(tx - lastPathX[i], tz - lastPathZ[i]);
        if (recoveryArrived(i, npc, tx, tz, moved)) {
            // Iskanje je uspelo in clan je na koncu poti ob istem cilju: ostanek prevozi
            // naravnost. Novo iskanje do iste tocke bi vrnilo le ze prehojeno pot, vsakih
            // 5 tickov, dokler traja kazen obticanja (FA5 G na 637ad98f: 36 iskanj).
            steer(nav, tx, ty, tz, speedIn);
            return;
        }
        boolean due = ticks - lastPathTick[i] >= PATH_INTERVAL;
        // Takoj (po 5 tickih) samo, ce je navigator opustil nedokoncano pot zadnjega
        // iskanja; neuspelo ali delno iskanje se ponovi sele po PATH_INTERVAL.
        Path route = recovery[i];
        boolean lost = route != null && !route.isFinished() && nav.getPath() != route;
        if (((due && !detour) || moved > 3.0 || lost) && pathBudget > 0 && ticks - lastPathTick[i] >= 5) {
            pathBudget--;
            pathRequests++;
            if (lost) {
                byLost++;
            } else if (moved > 3.0) {
                byMove++;
            } else {
                byInterval++;
            }
            if (planner.phase() == SquadPlanner.Phase.SETTLING) {
                inSettling++;
            }
            if (planner.error[i] > SquadPlanner.STEER_MAX) {
                beyondSteer++;
            }
            lastPathTick[i] = ticks;
            lastPathX[i] = tx;
            lastPathZ[i] = tz;
            // Eno pravo iskanje na obticanje; clan nato prehodi obvoz (D-080, Q64).
            planner.searched(i);
            if (nav.tryMoveToXYZ(tx, ty, tz, speedIn)) {
                // Nova pot dobi svoje okno vanilla casovne meje, ne stenskega casa
                // prejsnjih STEER poti (D-077; navigator sled 4a7a6623, 5 izgub G).
                RwNavigatorAccess.restartTimeout(nav);
            }
            recovery[i] = nav.getPath();
        } else {
            nav.setSpeed(speedIn);
        }
    }

    /**
     * Native pathFollow accepts a box (0.45 per axis for a normal NPC), wider than
     * the planner's 0.4 radius. Finish that last, walkable metre using the SAME
     * move helper. Never widen arrival, teleport, interrupt a detour or change /rwsquad.
     */
    static boolean refineArmyArrival(boolean army, boolean detour, SquadPlanner planner, int i,
            EntityNPCInterface npc, Terrain terrain, double speedIn) {
        if (!army || detour || planner.phase() != SquadPlanner.Phase.SETTLING
                || planner.mode[i] == SquadPlanner.HOLD) { return false; }
        double distance = Math.hypot(planner.targetX[i] - npc.posX, planner.targetZ[i] - npc.posZ);
        if (distance > 1
                || Math.abs(planner.targetY[i] - npc.posY) > 0.5
                || !SquadPlanner.straightWalkable(terrain, npc.posX, npc.posY, npc.posZ,
                        planner.targetX[i], planner.targetZ[i])) { return false; }
        npc.getMoveHelper().setMoveTo(planner.targetX[i], planner.targetY[i], planner.targetZ[i], speedIn);
        return true;
    }

    /**
     * Ali clan se hodi po nedokoncani poti zadnjega iskanja. STEER je ne sme
     * zamenjati z ravno potjo niti ob premiku cilja. PATH lahko izrecno zahteva
     * zamenjavo ob premiku nad 3 bloke; periodicni rok sam je ne prekine.
     * Koncane, pociscene ali zamenjane poti ne obujamo.
     */
    private boolean activeRecovery(int i, PathNavigate nav) {
        Path route = recovery[i];
        return route != null && nav.getPath() == route && !route.isFinished();
    }

    /**
     * Ali je clan prehodil celotno pot zadnjega iskanja, ta se konca ob cilju
     * (najvec {@link #ARRIVED} bloka vodoravno), cilj se ni premaknil za vec kot 3 bloke
     * in clan je v dosegu ravne hoje ({@link SquadPlanner#STEER_MAX}). Delna pot,
     * ki se konca dalec od cilja, ne steje.
     */
    private boolean recoveryArrived(int i, EntityNPCInterface npc, double tx, double tz, double moved) {
        Path route = recovery[i];
        if (route == null || !route.isFinished() || route.getCurrentPathLength() == 0 || moved > 3.0) {
            return false;
        }
        PathPoint end = route.getFinalPathPoint();
        if (Math.hypot(end.x + 0.5 - tx, end.z + 0.5 - tz) > ARRIVED) {
            return false;
        }
        return Math.hypot(tx - npc.posX, tz - npc.posZ) <= SquadPlanner.STEER_MAX;
    }

    /** Pot z eno tocko; iskanja ni. */
    private static void steer(PathNavigate nav, double tx, double ty, double tz, double speedIn) {
        PathPoint point = new PathPoint((int) Math.floor(tx), (int) Math.floor(ty), (int) Math.floor(tz));
        Path current = nav.getPath();
        if (current != null && current.isFinished()) {
            // Pot z isto tocko bi setPath obdrzal kot ze koncano; zato jo najprej pocisti.
            nav.clearPath();
        }
        nav.setPath(new Path(new PathPoint[] {point}), speedIn);
        nav.setSpeed(speedIn);
    }

    private double speedIn(int i, double blocksPerTick) {
        double max = order.speed * SquadOrder.SCRIPT_SPEED_FACTOR;
        double s = Math.sqrt(Math.max(0, blocksPerTick) / GROUND_SPEED_COEFF) / attr[i];
        return Math.max(0.05, Math.min(max, s));
    }

    /**
     * clearPath alone leaves the previous input, queued helper action and
     * horizontal inertia intact. HOLD and completion must stop at the acquired
     * position; do not teleport or cancel gravity / vertical movement.
     */
    private static void stopHorizontal(EntityNPCInterface npc) {
        npc.getNavigator().clearPath();
        npc.getMoveHelper().action = EntityMoveHelper.Action.WAIT;
        npc.setAIMoveSpeed(0);
        npc.setMoveForward(0);
        npc.setMoveStrafing(0);
        npc.motionX = 0;
        npc.motionZ = 0;
    }

    private static void face(EntityNPCInterface npc, float yaw, boolean persist) {
        npc.rotationYaw = yaw;
        npc.rotationYawHead = yaw;
        npc.renderYawOffset = yaw;
        if (persist) {
            int orientation = (int) Math.round(((yaw % 360.0) + 360.0) % 360.0);
            if (npc.ais.orientation != orientation) {
                npc.ais.orientation = orientation;
                npc.updateClient = true;
            }
        }
    }

    /** Namesti task clana, ce ga je CustomNPCs ob {@code updateTasks} pobrisal. */
    void ensureTask(int i) {
        EntityNPCInterface npc = members[i];
        if (npc == null) {
            return;
        }
        EntityAITasks t = npc.tasks;
        for (EntityAITasks.EntityAITaskEntry e : t.taskEntries) {
            if (e.action == tasks[i]) {
                return;
            }
        }
        t.addTask(FormationMoveTask.PRIORITY, tasks[i]);
    }

    /**
     * Odstranitev taska je odlozena na zacetek naslednjega ticka sveta
     * ({@link SquadManager#scheduleRemoval}); do takrat je task neaktiven, ker
     * {@link #controls(int)} vrne false.
     */
    private void removeTask(int i) {
        EntityNPCInterface npc = members[i];
        if (npc != null) {
            SquadManager.scheduleRemoval(npc, tasks[i]);
        }
    }

    private void drop(int i) {
        removeTask(i);
        members[i] = null;
    }

    /** Izpusti enega clana (npr. ker je dobil nov ukaz v drugi enoti). */
    boolean release(EntityNPCInterface npc) {
        for (int i = 0; i < members.length; i++) {
            if (members[i] == npc) {
                removeTask(i);
                npc.getNavigator().clearPath();
                members[i] = null;
                eligible[i] = false;
                return true;
            }
        }
        return false;
    }

    /** Konec: sidranje na koncna mesta, smer pogleda, odstranitev taskov. */
    private void finish() {
        if (armyPath && planner.unsettledAtEnd() != 0) {
            for (int i = 0; i < members.length; i++) {
                EntityNPCInterface npc = members[i];
                if (npc != null && !planner.settled[i]) {
                    noppes.npcs.LogWriter.info("RWARMY unsettled " + label + " uuid=" + npc.getUniqueID()
                            + " position=" + npc.posX + "," + npc.posY + "," + npc.posZ
                            + " target=" + planner.targetX[i] + "," + planner.targetY[i] + "," + planner.targetZ[i]
                            + " error=" + planner.error[i]);
                }
            }
        }
        for (int i = 0; i < members.length; i++) {
            EntityNPCInterface npc = members[i];
            if (npc == null) {
                continue;
            }
            removeTask(i);
            npc.getNavigator().clearPath();
            if (!eligible[i]) {
                continue;
            }
            stopHorizontal(npc);
            double yaw = Double.isNaN(lastFace[i]) ? planner.finalYaw() : lastFace[i];
            if (order.anchor) {
                npc.ais.setStartPos(new BlockPos(planner.targetX[i], planner.targetY[i], planner.targetZ[i]));
            }
            face(npc, (float) yaw, order.anchor);
        }
        finished = true;
    }

    /** Takojsnja ustavitev brez sidranja. */
    void cancel() {
        for (int i = 0; i < members.length; i++) {
            if (members[i] != null) {
                removeTask(i);
                members[i].getNavigator().clearPath();
                members[i] = null;
            }
        }
        finished = true;
    }

    /** M11.3: an explicit army stop also clears horizontal input, including during a join. */
    public void cancelArmy() {
        for (EntityNPCInterface npc : members) { if (npc != null) { stopHorizontal(npc); } }
        cancel();
    }

    public boolean isFinished() {
        return finished;
    }

    /** M11.6: finished because every member died, unloaded or stopped ticking, not because the path failed. */
    public boolean emptied() { return finished && alive == 0; }

    public double progress() { return planner.progress(); }
    public void limitAdvance(double distance) { planner.limitAdvance(distance); }

    /** Completion is geometric, not merely the planner's settle timeout. */
    public boolean arrived() {
        if (!finished || planner.goalUnreachable() || planner.unsettledAtEnd() != 0 || alive == 0) { return false; }
        for (int i = 0; i < members.length; i++) {
            EntityNPCInterface npc = members[i];
            if (npc == null || !eligible[i] || Math.hypot(npc.posX - planner.targetX[i],
                    npc.posZ - planner.targetZ[i]) > SquadPlanner.UNSETTLE
                    || Math.abs(npc.posY - planner.targetY[i]) > 1.5) { return false; }
        }
        return true;
    }

    /**
     * QA 10. 12.: good enough to start the next leg of a long march: the company finished with a reachable goal
     * and most members stand within {@code tolerance} blocks of their slots (horizontally: on a slope a slot can sit
     * metres above the man who stands right under it). A few men off their slot after a forest leg used to stop the
     * whole army as "blocked"; the next leg collects them.
     */
    public boolean closeEnough(double tolerance) {
        if (!finished || planner.goalUnreachable() || alive == 0) { return false; }
        int count = 0, near = 0;
        for (int i = 0; i < members.length; i++) {
            EntityNPCInterface npc = members[i];
            if (npc == null || !eligible[i]) { continue; }
            count++;
            if (Math.hypot(npc.posX - planner.targetX[i], npc.posZ - planner.targetZ[i]) <= tolerance) { near++; }
        }
        return count > 0 && near * 2 > count;
    }

    boolean contains(EntityNPCInterface npc) {
        for (EntityNPCInterface m : members) {
            if (m == npc) {
                return true;
            }
        }
        return false;
    }

    World world() {
        return world;
    }

    int id() {
        return id;
    }

    /** Ena vrstica stanja, z markerjem za razclenjevanje iz loga. */
    public String status() {
        int stragglers = 0;
        int excused = 0;
        int trailing = 0;
        int settled = 0;
        int onTrack = 0;
        for (int i = 0; i < members.length; i++) {
            if (members[i] == null) {
                continue;
            }
            if (planner.following[i]) {
                onTrack++;
            }
            if (planner.straggler[i]) {
                stragglers++;
            }
            if (planner.excused[i]) {
                excused++;
            }
            if (planner.trailing[i]) {
                trailing++;
            }
            if (planner.settled[i]) {
                settled++;
            }
        }
        return String.format(java.util.Locale.ROOT,
                "RWSQUAD enota=%d ime=%s oblika=%s faza=%s clanov=%d/%d ostane=%.1f hitrost=%.3f/%.3f"
                        + " zaostali=%d opraviceni=%d kolona=%d na_mestu=%d iskanj=%d obnov=%d obtical=%d"
                        + " brez_poti=%s cilj_nedosegljiv=%s neporavnani=%d tick=%d"
                        + " iskanj_rok=%d iskanj_premik=%d iskanj_izgub=%d iskanj_postav=%d iskanj_dalec=%d"
                        + " po_poti=%d zaostanek_max=%.3f",
                id, label, order.shape, planner.phase(), alive, members.length, planner.remaining(),
                planner.anchorSpeed(), planner.cruise(), stragglers, excused, trailing, settled, pathRequests,
                planner.replans(), planner.stuckEvents(), pathless, planner.goalUnreachable(),
                planner.unsettledAtEnd(), ticks, byInterval, byMove, byLost, inSettling, beyondSteer,
                onTrack, planner.marchLagMax());
    }
}
