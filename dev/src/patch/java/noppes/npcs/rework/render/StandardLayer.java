package noppes.npcs.rework.render;

import net.minecraft.client.model.ModelBanner;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.BannerTextures;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.item.ItemBanner;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityBanner;
import net.minecraft.util.ResourceLocation;
import noppes.npcs.entity.EntityNPCInterface;

/** A banner in either hand of an NPC stands on a tall pole on his back, so that a standard bearer is seen over the whole army. */
public final class StandardLayer implements LayerRenderer<EntityNPCInterface> {
    private static final ModelBanner MODEL = new ModelBanner();
    private static final TileEntityBanner DESIGN = new TileEntityBanner();
    private final RenderLivingBase<?> render;

    public StandardLayer(RenderLivingBase<?> render) { this.render = render; }

    public static boolean is(ItemStack stack) { return stack.getItem() instanceof ItemBanner; }

    public static ItemStack of(EntityNPCInterface npc) {
        ItemStack stack = npc.getHeldItemOffhand();
        if (is(stack)) { return stack; }
        stack = npc.getHeldItemMainhand();
        return is(stack) ? stack : ItemStack.EMPTY;
    }

    @Override
    public void doRenderLayer(EntityNPCInterface npc, float limbSwing, float limbSwingAmount, float partialTicks, float age, float yaw, float pitch, float scale) {
        ItemStack stack = of(npc);
        if (stack.isEmpty() || !(this.render.getMainModel() instanceof ModelBiped)) { return; }
        DESIGN.setItemValues(stack, false);
        ResourceLocation cloth = BannerTextures.BANNER_DESIGNS.getResourceLocation(DESIGN.getPatternResourceLocation(), DESIGN.getPatternList(), DESIGN.getColorList());
        if (cloth == null) { return; }
        this.render.bindTexture(cloth);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.pushMatrix();
        ((ModelBiped) this.render.getMainModel()).bipedBody.postRender(scale);
        GlStateManager.translate(0, -0.7f, 0.24f);
        GlStateManager.rotate(-4, 1, 0, 0);
        GlStateManager.scale(0.7f, 0.7f, 0.7f);
        MODEL.bannerSlate.rotationPointY = -32;
        MODEL.bannerSlate.rotateAngleX = (-0.0125f + 0.02f * (float) Math.cos((npc.getEntityId() % 64 + age) * 0.12f) - Math.min(0.12f, limbSwingAmount * 0.1f)) * (float) Math.PI;
        MODEL.bannerSlate.render(0.0625f);
        MODEL.bannerStand.render(0.0625f);
        MODEL.bannerTop.render(0.0625f);
        GlStateManager.translate(0, 22 * 0.0625f, 0);
        MODEL.bannerStand.render(0.0625f);
        GlStateManager.popMatrix();
    }

    @Override
    public boolean shouldCombineTextures() { return false; }
}
