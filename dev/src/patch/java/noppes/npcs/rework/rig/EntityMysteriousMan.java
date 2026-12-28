package noppes.npcs.rework.rig;

import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

public final class EntityMysteriousMan extends EntitySiegius {
    public static final ResourceLocation ID = new ResourceLocation("customnpcs", "mysterious_man");

    private long nextWhirl;

    public EntityMysteriousMan(World world) {
        super(world, "mysterious_man", "Mysterious Man", "Battle Mage", "cast_bolt", .85F, 2.8F, 2000, 45, 16, 24, 3);
        display.setBossbar(2);
        display.setBossColor(2);
    }

    @Override protected String attackOn(Entity target) {
        // As in the pack's script.js: balls, and only seldom a whirl against somebody right beside him.
        if (world.getTotalWorldTime() >= nextWhirl && getDistance(target) - target.width / 2 < 2) {
            nextWhirl = world.getTotalWorldTime() + 240;
            return "staff_whirl";
        }
        return rand.nextFloat() < .4F && rwRig.library().has("cast_volley") ? "cast_volley" : "cast_bolt";
    }
}
