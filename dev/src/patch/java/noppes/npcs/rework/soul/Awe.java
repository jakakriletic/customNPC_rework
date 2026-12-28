package noppes.npcs.rework.soul;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.smart.Puppet;

/**
 * The slaves of Davinci's Vessels before a character who serves the same lord: they never raise a hand against him or his men, and run when he
 * comes close. By themselves they take everybody for an enemy who has a player or a slave in his sights, whatever the reason.
 */
public final class Awe {
    private Awe() { }
    private static final String SLAVE = "com.elytradev.davincisvessels.common.entity.EntitySlave";
    private static final double SEES = 40;
    private static Method ignored, ignore;
    private static Field retreat, running;
    private static boolean broken;
    private static final List<EntityTameable> NEAR = new ArrayList<EntityTameable>();

    static boolean slave(Entity e) { return e instanceof EntityTameable && e.getClass().getName().equals(SLAVE); }
    private static boolean ready(Entity e) {
        if (ignore == null && !broken) {
            try {
                Class<?> c = e.getClass();
                Method was = c.getMethod("combatTargetIgnored", EntityLivingBase.class);
                retreat = c.getDeclaredField("retreat"); retreat.setAccessible(true);
                running = retreat.getType().getSuperclass().getDeclaredField("running"); running.setAccessible(true);
                ignored = was;
                ignore = c.getMethod("ignoreCombatTarget", EntityLivingBase.class);
            } catch (ReflectiveOperationException other) { broken = true; LogWriter.error("RWSOUL: another version of the slaves, they fight as they like", other); }
        }
        return !broken;
    }

    /** Every tick: they forget him after 30 s or when he has moved four blocks. */
    static void tick(int now) {
        if (now % 10 == 0) { NEAR.clear(); }
        for (Puppet p : Puppet.all()) {
            EntityNPCInterface n = p.npc();
            UUID lord = p.lord();
            if (lord == null || n.world == null) { continue; }
            if (now % 10 == 0) {
                for (EntityTameable s : n.world.getEntitiesWithinAABB(EntityTameable.class, n.getEntityBoundingBox().grow(SEES, 24, SEES))) { if (slave(s) && !NEAR.contains(s)) { NEAR.add(s); } }
            }
            for (EntityTameable s : NEAR) {
                if (s.isDead || s.world != n.world || !lord.equals(s.getOwnerId()) || !ready(s)) { continue; }
                spare(s, n);
                EntityLivingBase t = s.getAttackTarget(), r = s.getRevengeTarget();
                if (t instanceof EntityNPCInterface && t != n && p.mine((EntityNPCInterface) t)) { spare(s, t); }
                if (r instanceof EntityNPCInterface && r != t && r != n && p.mine((EntityNPCInterface) r)) { spare(s, r); }
            }
        }
    }
    private static void spare(EntityTameable s, EntityLivingBase e) {
        try {
            // Asking also clears what has run out.
            if (!(Boolean) ignored.invoke(s, e) || s.getAttackTarget() == e) { ignore.invoke(s, e); }
            if (s.getRevengeTarget() == e) { s.setRevengeTarget(null); }
        } catch (ReflectiveOperationException bad) { broken = true; LogWriter.error("RWSOUL slaves", bad); }
    }

    @SubscribeEvent
    public void join(EntityJoinWorldEvent e) {
        if (!e.getWorld().isRemote && slave(e.getEntity()) && ready(e.getEntity())) { EntityTameable s = (EntityTameable) e.getEntity(); s.tasks.addTask(1, new Run(s)); }
    }
    static Awe events() { return new Awe(); }

    /** From how near he frightens them: while he fights from afar; whoever is called to follow or stay keeps only out of arm's reach; and one gets used to him who just stands there. */
    static double fear(boolean fights, boolean calm) { return fights ? 11 : calm ? 3 : 7; }

    private static final class Run extends EntityAIBase {
        private final EntityTameable s;
        private EntityNPCInterface from;
        private int until, calm, path;
        Run(EntityTameable s) { this.s = s; setMutexBits(3); }

        private EntityNPCInterface dread(boolean on) {
            EntityNPCInterface best = null;
            double low = 1e9;
            for (Puppet p : Puppet.all()) {
                EntityNPCInterface n = p.npc();
                if (n.world != s.world || !n.isEntityAlive() || p.asleep() || !s.isTamed() || !s.getOwnerId().equals(p.lord())) { continue; }
                double d = s.getDistanceSq(n), r = fear(p.fights(), s.ticksExisted < calm) + (on ? 4 : 0);
                if (d < r * r && d < low && (on || d < 9 || s.canEntityBeSeen(n))) { low = d; best = n; }
            }
            return best;
        }
        @Override public boolean shouldExecute() {
            if (s.ticksExisted % 5 != 0 || s.isRiding() || s.getLeashed()) { return false; }
            from = dread(false);
            return from != null;
        }
        @Override public boolean shouldContinueExecuting() { return s.ticksExisted < until && (from = dread(true)) != null; }
        @Override public void startExecuting() { until = s.ticksExisted + 120; path = 0; s.setAttackTarget(null); flag(true); }
        @Override public void resetTask() { calm = s.ticksExisted + 900; from = null; s.getNavigator().clearPath(); s.setSprinting(false); flag(false); }
        @Override public void updateTask() {
            if (!s.isInWater()) { s.setSprinting(true); }
            if (--path > 0) { return; }
            Vec3d to = RandomPositionGenerator.findRandomTargetBlockAwayFrom(s, 12, 5, from.getPositionVector());
            path = to != null && s.getNavigator().tryMoveToXYZ(to.x, to.y, to.z, 1.3) ? 10 : 2;
        }
        /** To the slave it is a retreat like any other: he drops his work, cries out and takes it up again afterwards. */
        private void flag(boolean on) { try { running.setBoolean(retreat.get(s), on); } catch (ReflectiveOperationException bad) { broken = true; } }
    }
}
