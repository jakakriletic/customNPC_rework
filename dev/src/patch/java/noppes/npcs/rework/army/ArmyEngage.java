package noppes.npcs.rework.army;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.AxisAlignedBB;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * 24. 12. 2026: an army on the march with stance Engage does the same in a smaller circle (an attack move): whoever sees
 * an enemy goes for him and marches on when it is over, and men spread over the enemies instead of all taking the nearest.
 *
 * QA bitka (12. 12. 2026): an army that has arrived and holds with stance Engage joins a fight near it, like a unit
 * in Total War that is not on hold. Without this its members only noticed enemies inside their own CNPC aggro range,
 * so a company 25 blocks behind the melee (or archers just out of range) stood idle while the battle went on.
 * Every member without a target looks for the nearest living NPC of a faction it attacks within {@link #RADIUS};
 * CNPC's own combat AI then fights and, afterwards, walks back to the slot (its home). Passive armies never do this.
 */
final class ArmyEngage {
    /** Blocks around a holding member in which an enemy NPC draws it into the fight. */
    static final double RADIUS = 32;
    /** The same for a member on the march. */
    static final double ON_THE_WAY = 22;
    /** Blocks of distance one more attacker on the same enemy counts for. */
    static final double SHARED = 4;
    /** Members look once per this many ticks (the member list is built once per look). */
    static final int EVERY = 20;

    /** Fights that get nowhere; server thread only. */
    private static final Map<EntityNPCInterface, FightWatch> WATCH = new WeakHashMap<EntityNPCInterface, FightWatch>();

    private ArmyEngage() { }

    /** A man of an army that is ready to fight has an enemy and gets somewhere with him; asked a few times a second. */
    static boolean fights(EntityNPCInterface npc) {
        if (npc.rwFighter != null) { return true; }
        EntityLivingBase enemy = npc.getAttackTarget();
        // Who hit him counts only where he can hit back: under the arrows of a far archer he walks on.
        if (enemy == null || !enemy.isEntityAlive()) { enemy = npc.getRevengeTarget(); }
        FightWatch watch = WATCH.get(npc);
        if (enemy == null || !enemy.isEntityAlive() || !npc.isInRange(enemy, npc.stats.aggroRange)) {
            if (watch != null) { watch.over(); }
            return false;
        }
        if (watch == null) { WATCH.put(npc, watch = new FightWatch()); }
        double distance = npc.getDistance(enemy), reach = reach(npc, enemy);
        boolean sight = distance <= Math.max(reach, FightWatch.CLOSE) && npc.getEntitySenses().canSee(enemy);
        if (watch.worth(npc.ticksExisted, enemy, distance, sight && distance <= reach,
                sight && distance <= FightWatch.CLOSE && climb(npc, enemy) <= 1.6)) { return true; }
        npc.setAttackTarget(null);
        npc.setRevengeTarget(null);
        return false;
    }

    private static double reach(EntityNPCInterface npc, EntityLivingBase enemy) {
        double melee = npc.stats.melee.getRange() + enemy.width;
        return npc.inventory.getProjectile() == null ? melee : Math.max(melee, npc.stats.ranged.getRange());
    }

    /** Blocks between the ground under the two. */
    private static double climb(EntityNPCInterface npc, EntityLivingBase enemy) {
        return Math.abs(npc.getLowestRidingEntity().posY - enemy.getLowestRidingEntity().posY);
    }

    /** He has just left an enemy alone he cannot get to. */
    static boolean apart(EntityNPCInterface npc) {
        FightWatch watch = WATCH.get(npc);
        return watch != null && watch.apart(npc.ticksExisted);
    }

    static void tick(MinecraftServer server, ArmyRegistry reg, long ticks) {
        if (ticks % EVERY != 0) { return; }
        for (Army army : reg.list()) {
            ArmyOrder order = reg.order(army.name());
            boolean under = marchesEngaged(order);
            if (!under && !holdsEngaged(order)) { continue; }
            List<EntityNPCInterface> members = ArmyCommandService.members(server, army.name());
            Map<EntityLivingBase, Integer> taken = new IdentityHashMap<EntityLivingBase, Integer>();
            for (EntityNPCInterface npc : members) { if (npc.getAttackTarget() != null) { count(taken, npc.getAttackTarget()); } }
            for (EntityNPCInterface npc : members) {
                if (npc.isDead || npc.isKilled()) { continue; }
                if (npc.getAttackTarget() != null && (under || fights(npc))) { continue; }
                boolean apart = apart(npc);
                EntityLivingBase enemy = enemy(npc, apart ? FightWatch.CLOSE : under ? ON_THE_WAY : RADIUS, taken);
                if (enemy != null && (!apart || npc.getEntitySenses().canSee(enemy))) { npc.setAttackTarget(enemy); count(taken, enemy); }
            }
        }
    }

    /** The army is not marching and stays in the fight: it stands at (or as near as it got to) its goal, stance Engage. */
    static boolean holdsEngaged(ArmyOrder order) {
        return order != null && order.stance == ArmyOrder.Stance.ENGAGE
                && (order.state == ArmyOrder.State.ARRIVED || order.state == ArmyOrder.State.BLOCKED);
    }

    /** The army walks and fights whoever stands in its way. */
    static boolean marchesEngaged(ArmyOrder order) {
        return order != null && order.stance == ArmyOrder.Stance.ENGAGE && order.state == ArmyOrder.State.MOVING;
    }

    private static void count(Map<EntityLivingBase, Integer> taken, EntityLivingBase enemy) {
        Integer n = taken.get(enemy);
        taken.put(enemy, n == null ? 1 : n + 1);
    }

    /** How good an enemy is for him: near, and not already in the hands of many others. */
    static double score(double distance, int attackers) { return distance + SHARED * Math.min(attackers, 6); }

    private static EntityLivingBase enemy(EntityNPCInterface npc, double radius, Map<EntityLivingBase, Integer> taken) {
        AxisAlignedBB box = npc.getEntityBoundingBox().grow(radius, 8, radius);
        EntityLivingBase best = null;
        double bestD = Double.MAX_VALUE;
        for (EntityNPCInterface o : npc.world.getEntitiesWithinAABB(EntityNPCInterface.class, box)) {
            if (o == npc || o.isDead || o.isKilled() || !npc.faction.isAggressiveToNpc(o)) { continue; }
            double d = npc.getDistance(o);
            if (d > radius) { continue; }
            Integer n = taken.get(o);
            d = score(d, n == null ? 0 : n) + 2 * Math.max(0, climb(npc, o) - 2); // up a cliff is a long way round
            if (d < bestD) { bestD = d; best = o; }
        }
        return best;
    }
}
