package noppes.npcs.rework.shield.client;

import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import noppes.npcs.rework.shield.Scutum;

public final class ShieldClient {
    @SubscribeEvent public void models(ModelRegistryEvent e) {
        for (Scutum s : Scutum.ALL) { ModelLoader.setCustomModelResourceLocation(s, 0, new ModelResourceLocation("rwshield:scutum_" + s.kind, "inventory")); }
    }
}
