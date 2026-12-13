package noppes.npcs.rework.rig;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.WorldServer;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * Mysterious Man's blue magic ball (13. 12. 2026, owner): a server-side orb drawn with particles that flies
 * from the staff to its target, follows it and hurts it on contact. No entity, so nothing to save or sync;
 * an orb still flying when its caster unloads simply fades.
 */
final class MagicOrb {
    /** Blocks per tick and the longest flight. */
    static final double SPEED = 0.7;
    static final int MAX_TICKS = 50;
    static final double HIT = 0.9;

    double x, y, z;
    final EntityLivingBase target;
    final float damage;
    int age;

    MagicOrb(double x, double y, double z, EntityLivingBase target, float damage) {
        this.x = x; this.y = y; this.z = z;
        this.target = target;
        this.damage = damage;
    }

    /** One step toward the point (tx, ty, tz); true once the orb reaches it. */
    boolean step(double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - y, dz = tz - z;
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d <= HIT + SPEED) {
            x = tx; y = ty; z = tz;
            return true;
        }
        x += dx / d * SPEED; y += dy / d * SPEED; z += dz / d * SPEED;
        return false;
    }

    /** Server tick; false when the orb is gone. */
    boolean tick(EntityNPCInterface caster, WorldServer world) {
        if (++age > MAX_TICKS || target.isDead || target.world != world) {
            return false;
        }
        boolean arrived = step(target.posX, target.posY + target.height * .5, target.posZ);
        ball(world, x, y, z, arrived ? 40 : 9, arrived ? .55 : .22);
        if (!arrived) {
            return true;
        }
        if (RigEvents.canHit(caster, target)) {
            target.attackEntityFrom(DamageSource.causeIndirectMagicDamage(caster, caster), damage);
        }
        return false;
    }

    /** A blue glowing ball (or a burst) of coloured dust, with a few white sparks. */
    static void ball(WorldServer world, double x, double y, double z, int n, double r) {
        java.util.Random rand = world.rand;
        for (int i = 0; i < n; i++) {
            double ox = (rand.nextDouble() - .5) * 2 * r, oy = (rand.nextDouble() - .5) * 2 * r, oz = (rand.nextDouble() - .5) * 2 * r;
            boolean core = i % 3 == 0;
            // REDSTONE with count 0 reads the offsets as an RGB colour (red must not be 0).
            world.spawnParticle(EnumParticleTypes.REDSTONE, x + ox, y + oy, z + oz, 0,
                    core ? .35 : .01, core ? .95 : .55, 1.0, 1.0);
        }
        world.spawnParticle(EnumParticleTypes.END_ROD, x, y, z, 1, r * .3, r * .3, r * .3, .005);
    }
}
