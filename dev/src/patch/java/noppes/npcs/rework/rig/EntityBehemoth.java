package noppes.npcs.rework.rig;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

public final class EntityBehemoth extends EntitySiegius {
    public static final ResourceLocation ID = new ResourceLocation("customnpcs", "behemoth");
    private static final int SLAM_RANGE = 5, SLAM_EVERY = 140;      // blocks, ticks
    private long nextSlam;

    public EntityBehemoth(World world) {
        super(world, "behemoth", "Behemoth", "Gallic Tribes", "log_swing", 2.3F, 4.7F, 500, 50, 5, 36, 2);
        display.setBossbar(2);
        display.setBossColor(2);
    }

    /** Surrounded he rams the log into the ground, otherwise he swings it forwards (the pack's script does the same). */
    @Override protected String attackOn(Entity target) {
        int near = 0, aside = 0;
        for (EntityLivingBase other : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(SLAM_RANGE))) {
            double x = other.posX - posX, z = other.posZ - posZ, far = Math.sqrt(x * x + z * z);
            if (far > SLAM_RANGE || !RigEvents.canHit(this, other)) { continue; }
            near++;
            double yaw = rotationYaw * 0.017453292F;
            if (z * Math.cos(yaw) - x * Math.sin(yaw) < far * .5) { aside++; }
        }
        if (near < 2 || aside == 0 || world.getTotalWorldTime() < nextSlam) { return super.attackOn(target); }
        nextSlam = world.getTotalWorldTime() + SLAM_EVERY;
        return "log_slam";
    }

    @Override public void knockBack(Entity source, float strength, double x, double z) {
        // Like the troll, the giant stands its ground.
    }
}
