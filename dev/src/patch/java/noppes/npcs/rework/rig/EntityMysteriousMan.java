package noppes.npcs.rework.rig;

import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

public final class EntityMysteriousMan extends EntitySiegius {
    public static final ResourceLocation ID = new ResourceLocation("customnpcs", "mysterious_man");

    public EntityMysteriousMan(World world) {
        super(world, "mysterious_man", "Mysterious Man", "Battle Mage", "cast_bolt", .85F, 2.4F, 2000, 45, 16, 24, 3);
        display.setBossbar(2);
        display.setBossColor(2);
    }
}
