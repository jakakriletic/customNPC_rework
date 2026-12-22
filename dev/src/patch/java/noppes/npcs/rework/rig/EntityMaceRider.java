package noppes.npcs.rework.rig;

import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

public final class EntityMaceRider extends EntitySiegius {
    public static final ResourceLocation ID = new ResourceLocation("customnpcs", "mace_rider");

    public EntityMaceRider(World world) {
        super(world, "mace_rider", "Mace Rider", "Gallic Tribes", "chain_strike", 1.45F, 2.95F, 190, 14, 4, 16, 6);
    }
}
