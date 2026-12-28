package noppes.npcs.rework.staffs.client;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Whom a spell has turned into gold or covered with ice: the body is drawn once more in that. */
final class Glaze implements LayerRenderer<EntityLivingBase> {
    static final int GOLD = 0, ICE = 1, SHADOW = 2, STARS = 3;
    private static final ResourceLocation[] SKIN = {new ResourceLocation("textures/blocks/gold_block.png"), new ResourceLocation("textures/blocks/ice_packed.png"), new ResourceLocation("textures/blocks/obsidian.png"), new ResourceLocation("textures/entity/end_portal.png")};
    private static final float[][] COLOR = {{1, 0.95F, 0.72F, 1}, {0.85F, 0.95F, 1, 0.72F}, {0.75F, 0.2F, 0.25F, 0.7F}, {0.8F, 0.95F, 1, 0.55F}};
    private static final Map<Entity, int[]> ON = new WeakHashMap<Entity, int[]>();
    private final RenderLivingBase<?> of;

    private Glaze(RenderLivingBase<?> r) { of = r; }

    static void on(Entity e, int kind, int ticks) { ON.put(e, new int[] {kind, e.ticksExisted, e.ticksExisted + ticks}); }
    static void off(Entity e) { ON.remove(e); }
    static void install(RenderManager m) {
        for (Render<?> r : m.entityRenderMap.values()) { if (r instanceof RenderLivingBase) { add((RenderLivingBase<?>) r); } }
        for (RenderPlayer r : m.getSkinMap().values()) { add(r); }
    }
    @SuppressWarnings({"unchecked", "rawtypes"}) private static void add(RenderLivingBase<?> r) { ((RenderLivingBase) r).addLayer(new Glaze(r)); }

    @Override public void doRenderLayer(EntityLivingBase e, float limb, float amount, float t, float age, float yaw, float pitch, float scale) {
        int[] g = ON.isEmpty() ? null : ON.get(e);
        if (g == null) { return; }
        double a = e.ticksExisted + t, k = Show.clamp((a - g[1]) / 5) * Show.clamp((g[2] - a) / 3);
        if (a > g[2]) { ON.remove(e); return; }
        float[] c = COLOR[g[0]];
        float lx = OpenGlHelper.lastBrightnessX, ly = OpenGlHelper.lastBrightnessY;
        Minecraft.getMinecraft().getTextureManager().bindTexture(SKIN[g[0]]);
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend(); GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.color(c[0], c[1], c[2], (float) (c[3] * k));
        GlStateManager.enablePolygonOffset(); GlStateManager.doPolygonOffset(-1, -2);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, Math.max(lx, 150), Math.max(ly, 150));
        // The picture of a skin is four times as large as that of a block.
        GlStateManager.matrixMode(GL11.GL_TEXTURE); GlStateManager.pushMatrix(); GlStateManager.scale(4, g[0] == GOLD ? 2 : 4, 1); GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        try { of.getMainModel().render(e, limb, amount, age, yaw, pitch, scale); }
        finally {
            GlStateManager.matrixMode(GL11.GL_TEXTURE); GlStateManager.popMatrix(); GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lx, ly);
            GlStateManager.doPolygonOffset(0, 0); GlStateManager.disablePolygonOffset();
            GlStateManager.color(1, 1, 1, 1); GlStateManager.disableBlend();
            GlStateManager.popMatrix();
        }
    }
    @Override public boolean shouldCombineTextures() { return false; }
}
