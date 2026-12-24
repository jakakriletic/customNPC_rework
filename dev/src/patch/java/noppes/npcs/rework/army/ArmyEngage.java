package noppes.npcs.rework.army;

import java.util.List;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.AxisAlignedBB;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * QA bitka (12. 12. 2026): an army that has arrived and holds with stance Engage joins a fight near it, like a unit
 * in Total War that is not on hold. Without this its members only noticed enemies inside their own CNPC aggro range,
 * so a company 25 blocks behind the melee (or archers just out of range) stood idle while the battle went on.
 * Every member without a target looks for the nearest living NPC of a faction it attacks within {@link #RADIUS};
 * CNPC's own combat AI then fights and, afterwards, walks back to the slot (its home). Passive armies never do this.
 */
final class ArmyEngage {
    /** Blocks around a holding member in which an enemy NPC draws it into the fight. */
    static final double RADIUS = 32;
    /** Members look once per this many ticks (the member list is built once per look). */
    static final int EVERY = 20;

    private ArmyEngage() { }

    static void tick(MinecraftServer server, ArmyRegistry reg, long ticks) {
        if (ticks % EVERY != 0) { return; }
        for (Army army : reg.list()) {
            ArmyOrder order = reg.order(army.name());
            if (!holdsEngaged(order)) { continue; }
            List<EntityNPCInterface> members = ArmyCommandService.members(server, army.name());
            for (EntityNPCInterface npc : members) {
                if (npc.isDead || npc.isKilled() || npc.getAttackTarget() != null || npc.isAttacking()) { continue; }
                EntityLivingBase enemy = nearestEnemy(npc);
                if (enemy != null) { npc.setAttackTarget(enemy); }
            }
        }
    }

    /** The army is not marching and stays in the fight: it stands at (or as near as it got to) its goal, stance Engage. */
    static boolean holdsEngaged(ArmyOrder order) {
        return order != null && order.stance == ArmyOrder.Stance.ENGAGE
                && (order.state == ArmyOrder.State.ARRIVED || order.state == ArmyOrder.State.BLOCKED);
    }

    private static EntityLivingBase nearestEnemy(EntityNPCInterface npc) {
        AxisAlignedBB box = npc.getEntityBoundingBox().grow(RADIUS, 8, RADIUS);
        EntityLivingBase best = null;
        double bestD = RADIUS * RADIUS;
        for (EntityNPCInterface o : npc.world.getEntitiesWithinAABB(EntityNPCInterface.class, box)) {
            if (o == npc || o.isDead || o.isKilled() || !npc.faction.isAggressiveToNpc(o)) { continue; }
            double d = npc.getDistanceSq(o);
            if (d < bestD) { bestD = d; best = o; }
        }
        return best;
    }
}
