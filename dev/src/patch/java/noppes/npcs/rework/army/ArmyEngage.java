package noppes.npcs.rework.army;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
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

    private ArmyEngage() { }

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
                if (npc.isDead || npc.isKilled() || npc.getAttackTarget() != null || npc.isAttacking()) { continue; }
                EntityLivingBase enemy = enemy(npc, under ? ON_THE_WAY : RADIUS, taken);
                if (enemy != null) { npc.setAttackTarget(enemy); count(taken, enemy); }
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
            d = score(d, n == null ? 0 : n);
            if (d < bestD) { bestD = d; best = o; }
        }
        return best;
    }
}
