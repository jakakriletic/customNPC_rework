package noppes.npcs.rework.smart;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.hook.EntityHook;
import noppes.npcs.rework.hook.HookItem;
import noppes.npcs.rework.hook.Hooks;

/** M22.4b: the grappling hook in the hands of a smart NPC: up a wall, over a gap, out of a fall, away from a fight, and somebody else off his feet. */
final class Swing {
    private static final boolean TRACE = Boolean.getBoolean("rwsmart.trace");
    private enum Why { WALL, FALL, YANK, DOWN }

    private final Mind m;
    private final EntityNPCInterface npc;
    private final Why why;
    private final Vec3d at;
    private final EntityLivingBase prey;
    private EntityHook hook;
    private int age, near;
    private final double from;

    private Swing(Mind m, Why why, Vec3d at, EntityLivingBase prey) { this.m = m; this.npc = m.npc; this.why = why; this.at = at; this.prey = prey; this.from = npc.posY; }

    static boolean has(Mind m) { return HookItem.item != null && m.pack.has(HookItem::is); }
    String text() { return why == Why.WALL ? "plezam po vrvi" : why == Why.DOWN ? "spuščam se po vrvi" : why == Why.FALL ? "lovim se s kavljem" : "kavelj: " + prey.getName(); }

    // ---- when

    /** Up to a place that lies well above him, or over to one with a gap before it; null when no wall offers itself. */
    static Swing to(Mind m, BlockPos goal, double least) { return to(m, goal, least, false); }
    /** Over: there is no way on foot, so a wall is worth climbing even if the goal is not up there. */
    static Swing to(Mind m, BlockPos goal, double least, boolean over) {
        EntityNPCInterface n = m.npc;
        if (!n.onGround || n.isRiding() || !has(m)) { return null; }
        double dx = goal.getX() + 0.5 - n.posX, dy = goal.getY() - n.posY, dz = goal.getZ() + 0.5 - n.posZ, now = way(dx, dy, dz, over);
        Vec3d eye = eye(n);
        float yaw = (float) Math.toDegrees(MathHelper.atan2(dz, dx)) - 90;
        Vec3d best = null;
        double top = least;
        for (int a = 0; a < 21; a++) {
            float y = yaw + (a % 2 == 0 ? 1 : -1) * ((a + 1) / 2) * 7;
            // Close under a wall only the steepest throws reach its top.
            for (float p = -8; p <= 88; p += p < 64 ? 6 : 2.4F) {
                RayTraceResult r = ray(n, eye, y, -p, 42);
                if (r == null || m.banned(r.getBlockPos())) { continue; }
                BlockPos f = ledge(n, r);
                if (f == null) { continue; }
                double far = r.hitVec.distanceTo(eye), up = f.getY() - n.posY;
                if (far < 4 || up < 2.5 && far < 9 || !Places.stands(n.world, f)) { continue; }
                double gain = now - way(goal.getX() - f.getX(), goal.getY() - f.getY(), goal.getZ() - f.getZ(), over) - Math.abs(a) * 0.05 - (r.sideHit == net.minecraft.util.EnumFacing.DOWN ? 8 : 0);
                if (gain > top) { top = gain; best = r.hitVec; }
            }
        }
        return best == null ? null : new Swing(m, Why.WALL, best, null);
    }
    /** Height is dearer than distance: it is what the rope is for. */
    private static double way(double x, double y, double z, boolean over) { return Math.sqrt(x * x + z * z) + (over && y < 0 ? -y * 0.02 : Math.abs(y) * 2); }

    /** Down a wall towards the goal: the claw at his feet, over the edge and hand under hand to the ground. */
    static Swing down(Mind m, BlockPos goal) {
        EntityNPCInterface n = m.npc;
        BlockPos f = m.feet(), best = null;
        if (!n.onGround || n.isRiding() || !has(m) || !n.world.getBlockState(f.down()).isFullCube()) { return null; }
        double low = Math.sqrt(goal.distanceSq(f.getX(), goal.getY(), f.getZ())) + 2;
        for (int x = -4; x < 5; x++) {
            for (int z = -4; z < 5; z++) {
                BlockPos p = f.add(x, 0, z);
                if (!Places.free(n.world, p) || !Places.free(n.world, p.up()) || !Places.free(n.world, p.down())) { continue; }
                int deep = 1;
                while (deep < 44 && Places.free(n.world, p.down(deep))) { deep++; }
                if (deep < 4 || deep > 42 || !Places.stands(n.world, p.down(deep - 1))) { continue; }
                // Straight to the edge, no pillar in the way.
                if (!Places.clear(n.world, new Vec3d(n.posX, n.posY + 0.6, n.posZ), new Vec3d(p.getX() + 0.5, n.posY + 0.6, p.getZ() + 0.5))) { continue; }
                double d = Math.sqrt(goal.distanceSq(p.getX(), goal.getY(), p.getZ())) + Math.sqrt(x * x + z * z) * 0.6 + Math.abs(p.getY() - deep + 1 - goal.getY()) * 0.5;
                if (d < low) { low = d; best = p; }
            }
        }
        if (best == null) { return null; }
        Swing s = new Swing(m, Why.DOWN, new Vec3d(n.posX, f.getY() - 0.02, n.posZ), null);
        s.edge = new Vec3d(best.getX() + 0.5, best.getY(), best.getZ() + 0.5);
        return s;
    }
    private Vec3d edge;

    /** The ledge above what the claw would hold: he pulls himself onto it. */
    private static BlockPos ledge(EntityNPCInterface n, RayTraceResult r) {
        BlockPos b = r.getBlockPos();
        for (int i = 1; i <= 3; i++) { if (Places.stands(n.world, b.up(i))) { return b.up(i); } }
        return null;
    }

    /** In a long fall: anything solid round him, best above and beside. */
    static Swing fall(Mind m) {
        EntityNPCInterface n = m.npc;
        if (n.isRiding() || !has(m) || Hooks.of(n) != null) { return null; }
        BlockPos b = new BlockPos(n);
        for (int i = 1; i < 5; i++) { if (n.world.getBlockState(b.down(i)).getMaterial().isLiquid()) { return null; } }
        Vec3d eye = eye(n), best = null;
        double low = 26;
        for (int a = 0; a < 16; a++) {
            for (int p = -12; p <= 60; p += 12) {
                RayTraceResult r = ray(n, eye, a * 22.5F, -p, 30);
                if (r == null) { continue; }
                double d = r.hitVec.distanceTo(eye) + (p < 10 ? 6 : 0);
                if (d < low) { low = d; best = r.hitVec; }
            }
        }
        return best == null ? null : new Swing(m, Why.FALL, best, null);
    }

    /** Whom it is worth pulling over: one who runs, rides, flies or stands where the legs do not get. */
    static Swing yank(Mind m, EntityLivingBase t, double d) {
        EntityNPCInterface n = m.npc;
        if (d < 5 || d > 26 || !has(m) || n.isRiding() || t.width * t.width * t.height > 5.5 || !(t instanceof EntityPlayer || t instanceof EntityNPCInterface || t instanceof EntityBlaze)) { return null; }
        Vec3d v = new Vec3d(t.posX - t.prevPosX, 0, t.posZ - t.prevPosZ), to = new Vec3d(t.posX - n.posX, 0, t.posZ - n.posZ).normalize();
        boolean off = v.dotProduct(to) > 0.12, high = t.posY - n.posY > 2, sly = m.team != null && m.team.task.kind == Task.Kind.KILL;
        if (!(off || high || t.isRiding() || t instanceof EntityBlaze || sly && n.getRNG().nextInt(3) == 0)) { return null; }
        // Not over a gap or lava between them: he is wanted here.
        return new Swing(m, Why.YANK, null, t);
    }

    // ---- how

    private static Vec3d eye(EntityNPCInterface n) { return new Vec3d(n.posX, n.posY + n.getEyeHeight() - 0.15, n.posZ); }
    private static RayTraceResult ray(EntityNPCInterface n, Vec3d eye, float yaw, float pitch, double far) {
        double q = Math.toRadians(-pitch), r = Math.toRadians(yaw + 90);
        RayTraceResult t = n.world.rayTraceBlocks(eye, eye.addVector(Math.cos(r) * Math.cos(q) * far, Math.sin(q) * far, Math.sin(r) * Math.cos(q) * far), false, true, false);
        return t == null || t.typeOfHit != RayTraceResult.Type.BLOCK || !n.world.getBlockState(t.getBlockPos()).getMaterial().isSolid() ? null : t;
    }

    private void trace(String s) { if (TRACE) { noppes.npcs.LogWriter.info("RWTRACE HOOK " + npc.getName() + " " + why + " " + s + " age " + age + " at " + new BlockPos(npc) + (at == null ? "" : " claw " + new BlockPos(at)) + (hook == null ? "" : " state " + hook.state() + " held " + hook.held)); } }

    void stop() { trace("over"); npc.resetActiveHand(); if (hook != null && !hook.isDead) { hook.release(); } Hooks.hands(npc, false, false); }

    /** False when it is over. */
    boolean tick() {
        if (++age > 220 || !npc.isEntityAlive()) { stop(); return false; }
        ItemStack s = m.pack.find(HookItem::is);
        if (s.isEmpty()) { stop(); return false; }
        m.body.halt();
        m.body.keys(0, 0, false);
        m.hands.guard(false);
        m.hands.draw = 0;
        m.hands.hold(s);
        Vec3d to = prey != null ? new Vec3d(prey.posX, prey.posY + prey.height * 0.6, prey.posZ) : at;
        if (hook == null) {
            m.hands.look(to.x, to.y, to.z);
            // A glance and a swing of the arm before it flies; falling there is no time for either.
            if (age < (why == Why.FALL ? 1 : why == Why.YANK || why == Why.DOWN ? 4 : 8)) { return true; }
            if (prey != null) {
                if (!prey.isEntityAlive() || !m.hands.sees(prey)) { return false; }
                double t = eye(npc).distanceTo(to) / EntityHook.SPEED;
                to = to.addVector((prey.posX - prey.prevPosX) * t, 0, (prey.posZ - prey.prevPosZ) * t);
            }
            hook = Hooks.shoot(npc, to);
            trace("throws");
            npc.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
            s.damageItem(1, npc);
            m.hands.clean();
            return true;
        }
        int state = hook.isDead ? EntityHook.BACK : hook.state();
        if (why == Why.YANK) { m.hands.look(to.x, to.y, to.z); return state != EntityHook.BACK || !hook.isDead && hook.caught() == prey && age < 12; }
        if (Hooks.climbing(npc)) { return true; }
        if (state == EntityHook.FLY) { return true; }
        if (state == EntityHook.BACK) {
            if (npc.onGround || age > 200) { if (why == Why.WALL && npc.posY < from + 1.5 && at != null) { m.ban(new BlockPos(at), 1200); } stop(); return false; }
            return Hooks.rides(npc);
        }
        if (why == Why.DOWN) {
            boolean off = npc.posY < from - 0.9;
            Hooks.hands(npc, false, true);
            if (!off) { m.hands.look(edge.x, npc.posY, edge.z); m.body.toward(edge.x, edge.z, false); if (age > 90) { stop(); return false; } }
            else if (Math.abs(npc.posX - edge.x) + Math.abs(npc.posZ - edge.z) > 0.5 && npc.posY > from - 2) { m.body.toward(edge.x, edge.z, false); }
            if (off && npc.onGround || npc.isInWater()) { stop(); return false; }
            return true;
        }
        if (why == Why.FALL) {
            // Caught. Down on the rope as soon as the swing is out of it.
            Hooks.hands(npc, false, hook.held > 12);
            if (npc.onGround && hook.held > 3 || npc.isInWater()) { stop(); return false; }
            return true;
        }
        Hooks.hands(npc, true, false);
        m.hands.look(at.x, at.y, at.z);
        if (!npc.isHandActive()) { npc.setActiveHand(net.minecraft.util.EnumHand.MAIN_HAND); }
        // Hanging under the claw without a ledge: let go and never here again.
        near = Math.abs(npc.motionY) < 0.1 && Math.abs(npc.motionX) + Math.abs(npc.motionZ) < 0.1 ? near + 1 : 0;
        if (near > 25) { m.ban(new BlockPos(at), 2400); stop(); return false; }
        return true;
    }
}
