package net.minecraft.client.renderer.entity;

import java.util.List;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.EntityLivingBase;

/** M17: the layer list of another renderer (protected in RenderLivingBase), for NPCs drawn as another creature. */
public final class RwRenderAccess {
    private RwRenderAccess() {
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static List<LayerRenderer<?>> layers(RenderLivingBase<?> r) {
        return (List) r.layerRenderers;
    }

    /**
     * The layers as RenderLivingBase.doRender asks for them. RenderCustomNpc was compiled against an original
     * RenderNPCInterface without this method, so only the call through the base class reaches its override (the
     * layers of the creature the NPC is drawn as); a call from RenderNPCInterface would draw the human ones.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void renderLayers(RenderLivingBase r, EntityLivingBase e, float swing, float amount, float partialTicks,
            float age, float turn, float pitch, float scale) {
        r.renderLayers(e, swing, amount, partialTicks, age, turn, pitch, scale);
    }
}
