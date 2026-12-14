package noppes.npcs.rework.mount.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.entity.RenderAbstractHorse;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import noppes.npcs.rework.mount.EntityRwMount;

/** Clone mount, client: the vanilla horse model with the mount's own texture (one 128x128 horse sheet). */
public class MountRender extends RenderAbstractHorse {
    private static final Map<String, ResourceLocation> TEXTURES = new HashMap<>();

    public MountRender(RenderManager manager) {
        super(manager);
    }

    public static void install() {
        RenderingRegistry.registerEntityRenderingHandler(EntityRwMount.class, MountRender::new);
    }

    @Override
    protected ResourceLocation getEntityTexture(AbstractHorse entity) {
        String name = entity instanceof EntityRwMount ? ((EntityRwMount) entity).getTexture() : EntityRwMount.DEFAULT_TEXTURE;
        return TEXTURES.computeIfAbsent(name, ResourceLocation::new);
    }
}
