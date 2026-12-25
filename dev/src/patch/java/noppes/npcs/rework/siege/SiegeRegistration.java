package noppes.npcs.rework.siege;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.EntityEntryBuilder;

/** The entity type of the siege ladder, on both sides whatever the switches. */
public final class SiegeRegistration {
    @SubscribeEvent
    public void entities(RegistryEvent.Register<EntityEntry> event) {
        event.getRegistry().register(EntityEntryBuilder.create().entity(EntitySiegeLadder.class)
                .id(new ResourceLocation("customnpcs", "siege_ladder"), 97).name("customnpcs.siege_ladder").tracker(160, 20, false).build());
    }
}
