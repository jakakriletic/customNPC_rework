package noppes.npcs.rework.smart;

import java.util.List;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * M30: a commander leads his company against somebody by name, or against whoever is hostile round a place ("@x y z"). He goes before them, lets them close up out of
 * reach, calls out, and they run together; he fights in the first rank. When nobody stands any more, he tells how it went and serves on as before.
 */
final class Charge extends Act implements Mind.Patient {
    static final int FIELD = 36;
    private enum Stage { MARCH, CLOSE_UP, FIGHT }

    private final String who;
    private final BlockPos place;
    private Stage stage = Stage.MARCH;
    private int wait, calm, men = -1;
    private boolean met, called;
    private BlockPos at;
    /** Those nobody gets at, on a roof or over the water, and how long he has tried with the present one. */
    private final java.util.Set<java.util.UUID> beyond = new java.util.HashSet<java.util.UUID>();
    private int tried;
    private float hurt;
    private EntityLivingBase with;

    Charge(String arg) {
        int[] p = arg.startsWith("@") ? new Task(Task.Kind.GO, arg.substring(1).trim(), 0).place() : null;
        place = p == null ? null : new BlockPos(p[0], p[1], p[2]);
        who = p == null ? arg : "";
    }

    @Override String text() { return stage == Stage.MARCH ? "peljem četo v napad" : stage == Stage.CLOSE_UP ? "postrojim četo za juriš" : "naskok" + (who.isEmpty() ? "" : ": " + who); }
    @Override void stop(Mind m) { super.stop(m); m.fight.leave(); m.fight.committed = false; if (m.company.size() > 0) { m.company.order(Company.Order.AUTO, "", null); } }

    /** Whether our people have a quarrel with this one: by faction, or because he strikes at us. */
    static boolean hostile(Mind m, EntityLivingBase e) {
        if (e == null || !e.isEntityAlive() || e == m.npc) { return false; }
        if (e instanceof EntityNPCInterface) {
            EntityNPCInterface n = (EntityNPCInterface) e;
            if (n.isKilled() || Teams.friends(m.npc, n)) { return false; }
            if (n.faction.isAggressiveToNpc(m.npc) || m.npc.faction.isAggressiveToNpc(n)) { return true; }
            EntityLivingBase t = n.getAttackTarget();
            return t != null && (t == m.npc || t instanceof EntityNPCInterface && Teams.friends(m.npc, (EntityNPCInterface) t));
        }
        if (e instanceof EntityLiving && ((EntityLiving) e).getAttackTarget() == m.npc) { return true; }
        // The dead in the caves under the field are nobody's battle.
        if (!e.world.canSeeSky(new BlockPos(e).up()) && !m.npc.canEntityBeSeen(e)) { return false; }
        return e instanceof IMob && !(e instanceof EntityCreeper) && !(e instanceof EntityEnderman) && !(e instanceof EntityPigZombie);
    }
    static EntityLivingBase nearest(Mind m, BlockPos c, double r) { return nearest(m, c, r, null); }
    private static EntityLivingBase nearest(Mind m, BlockPos c, double r, java.util.Set<java.util.UUID> skip) {
        EntityLivingBase best = null;
        double low = 1e18;
        for (EntityLivingBase e : m.npc.world.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(c).grow(r, 24, r))) { double d = e.getDistanceSq(m.npc); if (d < low && (skip == null || !skip.contains(e.getUniqueID())) && hostile(m, e)) { low = d; best = e; } }
        return best;
    }

    private EntityLivingBase foe(Mind m) {
        if (place != null) { return nearest(m, place, FIELD, beyond); }
        EntityLivingBase e = Goals.find(m, who);
        return e == null || beyond.contains(e.getUniqueID()) || !e.isEntityAlive() || e instanceof EntityPlayer && ((EntityPlayer) e).capabilities.disableDamage ? null : e;
    }

    @Override R tick(Mind m) {
        if (men < 0) { men = m.company.size(); }
        EntityLivingBase e = age % 5 == 1 || stage == Stage.MARCH ? foe(m) : last5;
        last5 = e;
        // Out of the ranks and after him.
        if (!called) { called = true; if (m.company.size() > 0 && m.company.stands()) { m.company.order(Company.Order.FOLLOW, "", null); } }
        if (e != null) { met = true; calm = 0; at = new BlockPos(e); }
        else if (stage == Stage.FIGHT || place == null || m.npc.getDistanceSq(place) < 16 * 16) {
            // A while of quiet: the field is ours, or there was nobody.
            if (++calm > (met ? 50 : 100)) { over(m); }
            return R.RUN;
        }
        BlockPos goal = at != null ? at : place;
        if (goal == null) { return R.RUN; }
        double d = Math.sqrt(m.npc.getDistanceSq(goal));
        if (stage != Stage.FIGHT && e != null && (m.npc.getRevengeTarget() == e || d < 9 || engaged(m))) { go(m, false); }
        switch (stage) {
            case MARCH: {
                if (e != null && d < 26) { m.body.halt(); stage = Stage.CLOSE_UP; wait = 0; return R.RUN; }
                // Whoever leads is not alone in front.
                if (wait > 0) { wait--; m.body.halt(); if (e != null) { m.hands.look(goal); } if (near(m, 9) >= 0.6) { wait = 0; } return R.RUN; }
                if (age % 40 == 0 && near(m, 18) < 0.5) { wait = 80; return R.RUN; }
                m.body.near(new BlockPos(goal.getX() & ~3, goal.getY(), goal.getZ() & ~3), e == null ? 8 : 20);
                return R.RUN;
            }
            case CLOSE_UP:
                m.body.halt();
                m.hands.look(goal);
                if (++wait > 160 || wait > 25 && near(m, 9) >= 0.75) { go(m, true); }
                return R.RUN;
            default:
                m.fight.committed = true;
                if (e != null) {
                    if (e != with || e.getHealth() < hurt || m.npc.getDistanceSq(e) > 100 && m.body.moving()) { with = e; tried = 0; }
                    hurt = e.getHealth();
                    if (++tried > 300) { beyond.add(e.getUniqueID()); last5 = null; tried = 0; return R.RUN; }
                }
                if (e != null) { m.fight.hunt(e); }
                return R.RUN;
        }
    }
    private EntityLivingBase last5;

    private void go(Mind m, boolean cry) {
        stage = Stage.FIGHT;
        m.company.order(Company.Order.ATTACK, who, place == null ? null : place);
        if (Puppet.souls != null) { Puppet.souls.shout(m.puppet(), "charge"); }
        if (cry) { m.npc.swingArm(net.minecraft.util.EnumHand.MAIN_HAND); }
        m.company.cheer(3);
        noppes.npcs.rework.battle.BattleNet.sound(m.npc.world, noppes.npcs.rework.battle.BattleNet.CHARGE, m.npc.posX, m.npc.posY, m.npc.posZ);
    }
    private boolean engaged(Mind m) { int n = 0; for (EntityNPCInterface x : m.company.here()) { if (x.getAttackTarget() != null && x.getDistanceSq(x.getAttackTarget()) < 16) { n++; } } return n > 1; }
    /** The part of his men within this distance. */
    private static double near(Mind m, double r) {
        List<EntityNPCInterface> l = m.company.here();
        if (l.isEmpty()) { return 1; }
        int n = 0;
        for (EntityNPCInterface x : l) { if (x.getDistanceSq(m.npc) < r * r) { n++; } }
        return n / (double) l.size();
    }

    private void over(Mind m) {
        if (m.team.done) { return; }
        m.team.done = true;
        int left = m.company.size();
        String t = !met ? "You came there, but found no enemy." : "The fight is over, no enemy is left there." + (men > 0 ? " You went with " + men + " men, " + left + " are on their feet." : "") + " " + (beyond.isEmpty() ? "" : beyond.size() + " of them are where nobody can get at them. ") + "Your own health is " + (int) (100 * m.npc.getHealth() / m.npc.getMaxHealth()) + " %.";
        if (met) { m.company.cheer(4); }
        m.puppet().back();
        if (Puppet.souls != null) { Puppet.souls.told(m.puppet(), t); }
    }
}
