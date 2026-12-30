package noppes.npcs.rework.rig;

import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.EntityEntryBuilder;
import noppes.npcs.rework.dragon.EntityIceDragon;

/** The creatures with their own models: on every client, on a dedicated server only with RwAnimCore=1 (see Entries). */
public final class RigCreatures {
    @SubscribeEvent
    public void entities(RegistryEvent.Register<EntityEntry> event) {
        event.getRegistry().register(EntityEntryBuilder.create()
                .entity(EntityBehemoth.class).id(EntityBehemoth.ID, 90).name("customnpcs.behemoth")
                .tracker(128, 1, true).egg(0x66412A, 0x1694AB).build());
        event.getRegistry().register(EntityEntryBuilder.create()
                .entity(EntityMysteriousMan.class).id(EntityMysteriousMan.ID, 91).name("customnpcs.mysterious_man")
                .tracker(128, 1, true).egg(0x601090, 0x00E4E6).build());
        event.getRegistry().register(EntityEntryBuilder.create()
                .entity(EntityMaceRider.class).id(EntityMaceRider.ID, 92).name("customnpcs.mace_rider")
                .tracker(128, 1, true).egg(0x524136, 0x006A9F).build());
        event.getRegistry().register(EntityEntryBuilder.create()
                .entity(EntityIceDragon.class).id(EntityIceDragon.ID, 95).name("customnpcs.ice_dragon")
                .tracker(256, 1, true).egg(0x22374F, 0x9FE8FF).build());
    }
}
