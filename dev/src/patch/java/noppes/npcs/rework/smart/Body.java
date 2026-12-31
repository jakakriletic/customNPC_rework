package noppes.npcs.rework.smart;

import java.util.Arrays;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.math.BlockPos;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;
import si.ladja.npcbaritone.api.DoorMode;
import si.ladja.npcbaritone.api.INpcNavigator;
import si.ladja.npcbaritone.api.NavState;
import si.ladja.npcbaritone.api.NpcBaritone;
import si.ladja.npcbaritone.api.SpeedMode;
import si.ladja.npcbaritone.api.work.INpcWorker;
import si.ladja.npcbaritone.api.work.IWorkPermission;
import si.ladja.npcbaritone.api.work.IWorkerListener;
import si.ladja.npcbaritone.api.work.WorkArea;
import si.ladja.npcbaritone.api.work.WorkerSpec;
import si.ladja.npcbaritone.core.api.pathing.goals.Goal;
import si.ladja.npcbaritone.core.api.pathing.goals.GoalBlock;
import si.ladja.npcbaritone.core.api.pathing.goals.GoalGetToBlock;
import si.ladja.npcbaritone.core.api.pathing.goals.GoalNear;
import si.ladja.npcbaritone.core.api.pathing.goals.GoalRunAway;
import si.ladja.npcbaritone.core.api.pathing.goals.GoalXZ;
import si.ladja.npcbaritone.core.api.pathing.goals.GoalYLevel;

/**
 * Legs of a smart NPC: NPC Baritone's worker, which walks, swims, bridges, climbs up and digs its way like a player. The only class
 * that links to that mod; without it a smart NPC says so and stays put.
 *
 * <p>Every walk has a key. Acts ask for their walk each tick; the same key goes on, another one replaces it.
 */
final class Body {
    enum Way { MOVING, THERE, FAILED }

    private static final int STALL = 400;

    private final Mind m;
    private final EntityNPCInterface npc;
    private INpcWorker worker;
    private BlockPos centre;
    private String key = "";
    private Way way = Way.THERE;
    private boolean fresh;
    private int stall;
    /** Of the last walk that failed. */
    String why = "";
    private double sx, sy, sz;
    /** Set by the last call of a walk; a walk nobody asked for in this tick is stopped. */
    private int asked;

    private int easyAt = -1;
    /** The next walk of this tick is a stroll and not a march: at the pace of a man who has time. */
    void easy() { easyAt = npc.ticksExisted; }
    private int hasteAt = -1;
    /** The next walk of this tick is a run. Whoever has no soul runs anyway, as players do. */
    void haste() { hasteAt = npc.ticksExisted; }
    /** M40: a general does not race about: he walks as a player walks. He runs in a fight, after a lord who runs, over what cannot be taken at a walk, or when he is a lively one. */
    private boolean marches() { return !m.role().soul.isEmpty() && m.role().temper < 2 && hasteAt != npc.ticksExisted && stall < 20 && !m.fight.busy(); }

    Body(Mind m) { this.m = m; this.npc = m.npc; }

    private final IWorkPermission rules = new IWorkPermission() {
        @Override public boolean canBreak(BlockPos pos, IBlockState state) { return m.role().canDig() && m.rules.mayBreak(pos, state); }
        @Override public boolean canPlace(BlockPos pos, IBlockState state) { return m.rules.mayPlace(pos); }
    };

    private final IWorkerListener ears = new IWorkerListener() {
        @Override public void onBlockPlaced(EntityLiving e, BlockPos pos, IBlockState state) { m.rules.placed(pos); }
        @Override public void onBlockBroken(EntityLiving e, BlockPos pos, IBlockState state) { m.rules.gone(pos); m.dug++; }
        @Override public void onDone(EntityLiving e) { way = Way.THERE; }
        @Override public void onFailed(EntityLiving e, String reason) { way = Way.FAILED; INpcNavigator n = worker == null ? null : worker.navigator(); why = reason + (n == null ? "" : "/" + n.failReason()); }
    };

    /** The worker, attached and with a work area around the place he is at now. */
    private boolean attach() {
        BlockPos at = new BlockPos(npc);
        boolean lost = worker == null || !worker.active();
        if (!lost && centre != null && Math.abs(at.getX() - centre.getX()) < 24 && Math.abs(at.getZ() - centre.getZ()) < 24) { return true; }
        try {
            WorkerSpec spec = WorkerSpec.builder().inventory(m.pack).area(WorkArea.box(new BlockPos(at.getX() - 72, 1, at.getZ() - 72), new BlockPos(at.getX() + 72, 255, at.getZ() + 72)))
                    .owner(m.hands.ghost().getGameProfile()).permission(rules).build();
            INpcWorker w = NpcBaritone.worker(npc, spec);
            if (w == null) { return false; }
            if (w != worker) {
                worker = w;
                w.addListener(ears);
                INpcNavigator nav = w.navigator();
                if (nav != null) { nav.setSpeedMode(SpeedMode.PLAYER); nav.setDoorMode(DoorMode.WOODEN); }
                // Who holds an office walks round a harbour and does not take the short way through its basin, where the walls let nobody out.
                if (nav != null && noppes.npcs.rework.village.Villages.office(npc.getUniqueID()) && !nav.setProfile("avoid_water")) { LogWriter.info("RWSMART " + npc.getName() + " has no profile avoid_water"); }
                key = "";
            }
            WorkView.on(npc, m.pack);
            centre = at;
            return true;
        } catch (RuntimeException e) {
            LogWriter.error("RWSMART no legs for " + npc.getName(), e);
            return false;
        }
    }

    private int toldAt;
    private Way walk(String want, Goal goal, double x, double z, double r) {
        Way w = m.saddle.ride(want, goal, x, z, r);
        if (w != null) {
            asked = npc.ticksExisted;
            if (m.saddle.mounted()) { if (worker != null && worker.busy()) { worker.cancel(); } fresh = true; stall = 0; key = want; way = w; }
            return w;
        }
        w = go(want, goal);
        if (w == Way.FAILED && wedged()) { return Way.MOVING; }
        if (w == Way.FAILED && npc.ticksExisted - toldAt > 200) { toldAt = npc.ticksExisted; LogWriter.info("RWSMART " + npc.getName() + " no way to " + want + " from " + new BlockPos(npc) + ": " + why); if (npc.isInWater() && !why.startsWith("stalled")) { m.snag(); } }
        return w;
    }

    /** Set down in a fence, or a block was put where he stood: from there no way leads anywhere, so he squeezes out to the nearest free place. */
    private boolean wedged() {
        BlockPos f = new BlockPos(npc.posX, npc.posY + 0.1, npc.posZ);
        net.minecraft.util.math.AxisAlignedBB b = npc.world.getBlockState(f).getCollisionBoundingBox(npc.world, f);
        if (b == null || b.maxY < 1 || npc.isRiding() || !npc.getEntityBoundingBox().shrink(0.05).intersects(b.offset(f))) { return false; }
        BlockPos s = Places.stand(npc.world, f, 2);
        if (s == null) { return false; }
        LogWriter.info("RWSMART " + npc.getName() + " was wedged at " + f + ", steps out to " + s);
        npc.setPositionAndUpdate(s.getX() + 0.5, s.getY(), s.getZ() + 0.5);
        key = "";
        return true;
    }

    private Way go(String want, Goal goal) {
        asked = npc.ticksExisted;
        if (!attach()) { why = "no legs"; return Way.FAILED; }
        INpcNavigator nav = worker.navigator();
        SpeedMode pace = easyAt == npc.ticksExisted && stall < 20 ? SpeedMode.OWN : SpeedMode.PLAYER;
        if (nav != null && nav.speedMode() != pace) { nav.setSpeedMode(pace); }
        if (!want.equals(key)) {
            key = want;
            way = Way.MOVING;
            stall = 0;
            fresh = true;
        }
        if (way != Way.MOVING) { return way; }
        if (m.deck.aboard()) {
            if (worker.busy()) { worker.cancel(); }
            fresh = true;
            return way = m.deck.go(want, goal);
        }
        if (goal.isInGoal(new BlockPos(npc.posX, npc.posY + 0.1, npc.posZ)) && (npc.onGround || npc.isInWater() || npc.isOnLadder())) {
            halt();
            key = want;
            return way = Way.THERE;
        }
        if (fresh || !worker.busy()) {
            // Also after a fight or a rebuild of the AI: the errand is still wanted, so it is given again.
            fresh = false;
            if (worker.paused()) { worker.resume(); }
            if (!worker.goTo(goal)) { why = "refused/" + (worker.navigator() == null ? "" : "" + worker.navigator().failReason()); return way = Way.FAILED; }
        }
        // To the library a speed of 1 means that he may walk only, 0 that he may sprint.
        if (!m.role().soul.isEmpty()) { npc.getNavigator().setSpeed(marches() ? 1 : 0); }
        // Bobbing up and down in a pool is no headway.
        double d = (npc.posX - sx) * (npc.posX - sx) + (npc.posZ - sz) * (npc.posZ - sz);
        if (d > 1.5 || Math.abs(npc.posY - sy) > 1.7) { stall = 0; sx = npc.posX; sy = npc.posY; sz = npc.posZ; }
        else if (stall == 40) { stall++; m.company.room(); }
        else if (++stall > (npc.isSwingInProgress ? STALL * 4 : STALL)) { m.snag(); why = "stalled in " + state(); halt(); key = want; return way = Way.FAILED; }
        return way;
    }

    /** To a place on his own feet, whatever else he could do. */
    Way foot(String want, BlockPos p, int r) { return go(want, new GoalNear(p, r)); }
    private Way walk(String want, Goal goal, BlockPos p, double r) { return walk(want, goal, p.getX() + 0.5, p.getZ() + 0.5, r); }

    Way at(BlockPos p) { return walk("at" + p.toLong(), new GoalBlock(p), p, 0); }
    Way near(BlockPos p, int r) {
        // What lies high above him or cannot be reached on foot is a matter for the rope.
        double dx = p.getX() + 0.5 - npc.posX, dz = p.getZ() + 0.5 - npc.posZ, up = p.getY() - npc.posY;
        boolean close = dx * dx + dz * dz < 44 * 44;
        if (close && up > 4 && m.hop(p, 5)) { halt(); return Way.MOVING; }
        Way w = onFoot(p, r);
        if (w == Way.FAILED && close && dx * dx + dz * dz + up * up > (r + 3) * (r + 3) && m.over(p)) { halt(); return Way.MOVING; }
        return w;
    }
    private Way onFoot(BlockPos p, int r) {
        // In the nether nobody digs his way under the sea of lava: from down there he would not come up again.
        final boolean dry = npc.dimension == -1 && p.getY() > 31;
        return walk("near" + r + ":" + p.toLong(), !dry ? new GoalNear(p, r) : new GoalNear(p, r) {
            @Override public double heuristic(int x, int y, int z) { return super.heuristic(x, y, z) + (y < 32 ? 60 + (32 - y) * 40 : 0); }
        }, p, r);
    }
    Way nextTo(BlockPos p) { return walk("next" + p.toLong(), new GoalGetToBlock(p), p, 0); }
    Way xz(int x, int z) { return walk("xz" + x + "," + z, new GoalXZ(x, z), x + 0.5, z + 0.5, 0); }
    Way level(int y) { return walk("y" + y, new GoalYLevel(y), Double.NaN, 0, 0); }

    /** Within r blocks of a column, at any height. */
    Way column(int x, int z, int r) {
        final Goal in = new GoalXZ(x, z);
        return walk("col" + x + "," + z + "," + r, new Goal() {
            @Override public boolean isInGoal(int ax, int ay, int az) { return (ax - x) * (ax - x) + (az - z) * (az - z) <= r * r; }
            @Override public double heuristic(int ax, int ay, int az) { return in.heuristic(ax, ay, az); }
            @Override public String toString() { return "Column{" + x + "," + z + "}"; }
        }, x + 0.5, z + 0.5, r);
    }

    /** As far as dist away from every given place. */
    Way away(double dist, String name, BlockPos... from) {
        double x = 0, z = 0;
        for (BlockPos p : from) { x += npc.posX - p.getX(); z += npc.posZ - p.getZ(); }
        double l = Math.max(0.5, Math.sqrt(x * x + z * z));
        boolean ride = m.saddle.mounted();
        return walk("away" + name, new GoalRunAway(dist, from), ride ? npc.posX + x / l * dist * 1.5 : Double.NaN, npc.posZ + z / l * dist * 1.5, 0);
    }

    /** Stops walking and digging. */
    void halt() {
        key = "";
        if (worker != null && worker.active()) { worker.cancel(); }
    }

    /** Called after all thinking of a tick. */
    void settle() { if (!key.isEmpty() && way == Way.MOVING && npc.ticksExisted - asked > 2) { halt(); } }

    // ---- without the library: the keys under his fingers, for fights and short dashes

    private float ahead, left;
    private boolean run;
    private int keysAt = -1;
    private final float[] keys = new float[2];

    /** Holds the keys down for this tick. */
    void keys(float ahead, float left, boolean run) {
        if (moving() && !m.deck.aboard()) { halt(); }
        this.ahead = ahead; this.left = left; this.run = run && ahead > 0 && !npc.isHandActive() && !npc.isSneaking() && m.hunger.food > 6 && !npc.isInWater();
        keysAt = npc.ticksExisted;
    }

    /** Towards a place without turning the eyes from the enemy: the two of the eight ways of the keys that come nearest. */
    void toward(double x, double z, boolean run) {
        double a = Math.toRadians(net.minecraft.util.math.MathHelper.wrapDegrees(Math.toDegrees(net.minecraft.util.math.MathHelper.atan2(z - npc.posZ, x - npc.posX)) - 90 - npc.rotationYaw));
        double f = Math.cos(a), s = -Math.sin(a);
        keys(f > 0.38 ? 1 : f < -0.38 ? -1 : 0, s > 0.38 ? 1 : s < -0.38 ? -1 : 0, run);
    }

    float[] steer() {
        if (npc.isRiding() && m.saddle.mounted()) { return m.saddle.reins(); }
        if (keysAt != npc.ticksExisted) { return null; }
        npc.setSprinting(run);
        npc.setAIMoveSpeed(run ? 0.13F : 0.1F);
        npc.jumpMovementFactor = run ? 0.026F : 0.02F;
        float k = npc.isHandActive() ? 0.196F : npc.isSneaking() ? 0.294F : 0.98F;
        keys[0] = left * k; keys[1] = ahead * k;
        return keys;
    }

    int stall() { return moving() ? stall : 0; }
    boolean moving() { return !key.isEmpty() && way == Way.MOVING; }

    /** The AI tasks were rebuilt: the game's own navigator stands in the place of ours. */
    void rebuilt() {
        INpcNavigator nav = NpcBaritone.get(npc);
        if (nav != null) { nav.reinstall(); }
        fresh = true;
    }

    void release() {
        if (worker != null) { worker.cancel(); NpcBaritone.release(npc); NpcBaritone.detach(npc); worker = null; }
    }

    String state() {
        INpcNavigator nav = worker == null ? null : worker.navigator();
        NavState s = nav == null ? null : nav.state();
        String step = "";
        try {
            // Only words for the log; read by name, so that no other class of the library is linked.
            Object b = Class.forName("si.ladja.npcbaritone.forge.Attach").getMethod("get", EntityLiving.class).invoke(null, npc), c = call(call(b, "getPathingBehavior"), "getCurrent");
            java.util.List<?> l = (java.util.List<?>) call(call(c, "getPath"), "movements");
            int i = (Integer) call(c, "getPosition");
            step = " step " + i + "/" + l.size() + (i < l.size() ? " " + l.get(i).getClass().getSimpleName() + " " + call(l.get(i), "getSrc") + ">" + call(l.get(i), "getDest") : "");
        } catch (ReflectiveOperationException | RuntimeException none) { step = " no path"; }
        return key + "/" + way + step + m.deck.state() + m.saddle.state() + " yaw " + (int) npc.rotationYaw + " pitch " + (int) npc.rotationPitch + (npc.isSneaking() ? " sneak" : "") + (npc.onGround ? "" : " air") + " in " + npc.world.getBlockState(new BlockPos(npc)).getBlock().getRegistryName() + "/" + s + (nav != null && nav.failReason() != null ? "/" + nav.failReason() : "") + " stall=" + stall;
    }

    private static Object call(Object o, String name) throws ReflectiveOperationException { java.lang.reflect.Method m = o.getClass().getMethod(name); m.setAccessible(true); return m.invoke(o); }
}
