package noppes.npcs.rework.rig;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * Mysterious Man's blue magic ball: it leaves the crystal of his staff, follows its target, bursts on
 * contact or on a wall and hurts the target and, weaker, the enemies round it. No entity, so nothing to
 * save: the server flies the ball that counts, every client flies its own copy by the same rule
 * ({@link #step}) and draws it (rig/client/RigOrbs). An orb still flying when its caster unloads fades.
 */
public final class MagicOrb {
    /** Blocks per tick and the longest flight. */
    public static final double SPEED = 0.7;
    public static final int MAX_TICKS = 50;
    static final double HIT = 0.9;
    /** Part of the damage for the other enemies in the burst. */
    static final float SPLASH_DAMAGE = 0.5F;

    public double x, y, z;
    final EntityLivingBase target;
    final float damage, splash;
    int age;

    public MagicOrb(double x, double y, double z, EntityLivingBase target, float damage) {
        this(x, y, z, target, damage, 0);
    }

    MagicOrb(double x, double y, double z, EntityLivingBase target, float damage, float splash) {
        this.x = x; this.y = y; this.z = z;
        this.target = target;
        this.damage = damage;
        this.splash = splash;
    }

    /** One step toward the point (tx, ty, tz); true once the orb reaches it. */
    public boolean step(double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - y, dz = tz - z;
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d <= HIT + SPEED) {
            x = tx; y = ty; z = tz;
            return true;
        }
        x += dx / d * SPEED; y += dy / d * SPEED; z += dz / d * SPEED;
        return false;
    }

    /** The first wall between two points, or null. */
    public static Vec3d wall(World world, double x, double y, double z, double tx, double ty, double tz) {
        RayTraceResult hit = world.rayTraceBlocks(new Vec3d(x, y, z), new Vec3d(tx, ty, tz), false, true, false);
        return hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK ? null : hit.hitVec;
    }

    /** Server tick; false when the orb is gone. */
    boolean tick(EntityNPCInterface caster, WorldServer world) {
        if (++age > MAX_TICKS || target.isDead || target.world != world) {
            return false;
        }
        double fromX = x, fromY = y, fromZ = z;
        boolean arrived = step(target.posX, target.posY + target.height * .5, target.posZ);
        Vec3d wall = wall(world, fromX, fromY, fromZ, x, y, z);
        if (wall != null) {
            x = wall.x; y = wall.y; z = wall.z;
        } else if (!arrived) {
            return true;
        }
        burst(caster, world, wall == null);
        return false;
    }

    private void burst(EntityNPCInterface caster, WorldServer world, boolean onTarget) {
        world.playSound(null, x, y, z, SoundEvents.ENTITY_FIREWORK_LARGE_BLAST, SoundCategory.HOSTILE, 1.1F, .7F);
        world.playSound(null, x, y, z, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.HOSTILE, .7F, .8F);
        if (onTarget && RigEvents.canHit(caster, target)) {
            target.attackEntityFrom(DamageSource.causeIndirectMagicDamage(caster, caster), damage);
        }
        if (splash <= 0) { return; }
        AxisAlignedBB box = new AxisAlignedBB(x - splash, y - splash, z - splash, x + splash, y + splash, z + splash);
        for (EntityLivingBase near : world.getEntitiesWithinAABB(EntityLivingBase.class, box)) {
            if (onTarget && near == target || !RigEvents.canHit(caster, near) || !inBurst(near, x, y, z, splash)
                    || wall(world, x, y + .1, z, near.posX, near.posY + near.height * .5, near.posZ) != null) { continue; }
            near.attackEntityFrom(DamageSource.causeIndirectMagicDamage(caster, caster), damage * SPLASH_DAMAGE);
        }
    }

    /** Whether the burst touches the entity's box (distance to its nearest point). */
    static boolean inBurst(EntityLivingBase e, double x, double y, double z, double radius) {
        AxisAlignedBB b = e.getEntityBoundingBox();
        double dx = Math.max(0, Math.max(b.minX - x, x - b.maxX)), dy = Math.max(0, Math.max(b.minY - y, y - b.maxY)),
                dz = Math.max(0, Math.max(b.minZ - z, z - b.maxZ));
        return dx * dx + dy * dy + dz * dz <= radius * radius;
    }

    /** What the clients need: caster, target and the starting point in hundredths of a block (at most 64 characters). */
    static String encode(int caster, int target, double x, double y, double z) {
        return caster + "," + target + "," + Math.round(x * 100) + "," + Math.round(y * 100) + "," + Math.round(z * 100);
    }

    /** caster, target, x, y, z of {@link #encode}; null for anything else. */
    public static double[] decode(String text) {
        String[] part = text == null ? new String[0] : text.split(",", -1);
        if (part.length != 5) { return null; }
        double[] out = new double[5];
        try {
            for (int i = 0; i < 5; i++) { out[i] = i < 2 ? Integer.parseInt(part[i]) : Long.parseLong(part[i]) / 100.0; }
        } catch (NumberFormatException bad) {
            return null;
        }
        return out;
    }
}
