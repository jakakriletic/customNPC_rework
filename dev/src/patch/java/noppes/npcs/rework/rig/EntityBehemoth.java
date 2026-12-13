package noppes.npcs.rework.rig;

import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

public final class EntityBehemoth extends EntitySiegius {
    public static final ResourceLocation ID = new ResourceLocation("customnpcs", "behemoth");

    public EntityBehemoth(World world) {
        super(world, "behemoth", "Behemoth", "Gallic Tribes", "log_swing", 2.3F, 4.7F, 500, 50, 5, 36, 2);
        display.setBossbar(2);
        display.setBossColor(2);
    }

    @Override public void knockBack(Entity source, float strength, double x, double z) {
        // Like the troll, the giant stands its ground.
    }
}
