package noppes.npcs.rework.render;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.util.ResourceLocation;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.battle.Block;

/** Shared, rigid segmentata pieces. The six draws follow the already animated bones, including guard poses. */
public final class LegionKit extends ModelBase implements LayerRenderer<EntityNPCInterface> {
    private static final ResourceLocation LINE = new ResourceLocation("rwgeneral", "textures/legion.png");
    private static final ResourceLocation ELITE = new ResourceLocation("rwgeneral", "textures/praetorian.png");
    private final RenderLivingBase<?> renderer;
    private final ModelRenderer helm, crest, cuirass, left, right, shin;

    public LegionKit(RenderLivingBase<?> renderer) {
        this.renderer = renderer;
        textureWidth = textureHeight = 64;
        helm = new ModelRenderer(this, 0, 0);
        helm.addBox(-4, -8, -4, 8, 3, 8, .65F);
        helm.setTextureOffset(36, 0).addBox(-4, -5.8F, -5, 8, 1, 1, .32F);
        helm.setTextureOffset(0, 0).addBox(-4, -5, 3, 8, 5, 1, .56F);
        for (int x : new int[] {-4, 3}) {
            helm.setTextureOffset(36, 4).addBox(x, -5, -4, 1, 5, 3, .50F);
        }
        crest = new ModelRenderer(this, 36, 14);
        crest.addBox(-1, -12, -4, 2, 4, 9);
        crest.setTextureOffset(36, 27).addBox(-1, -10, 4, 2, 4, 2, -.15F);
        cuirass = new ModelRenderer(this, 0, 12);
        cuirass.addBox(-4, 0, -2, 8, 11, 4, .55F);
        cuirass.setTextureOffset(0, 28).addBox(-4, 10.5F, -2, 8, 2, 4, .66F);
        cuirass.setTextureOffset(36, 34).addBox(-2, 12, -3, 4, 4, 1, .04F);
        left = arm(-1);
        right = arm(-3);
        shin = new ModelRenderer(this, 0, 47);
        shin.addBox(-2, 4, -2, 4, 8, 4, .38F);
        shin.setTextureOffset(18, 47).addBox(-2, 0, -2, 4, 4, 4, .45F);
    }

    private ModelRenderer arm(int x) {
        ModelRenderer m = new ModelRenderer(this, 0, 35);
        m.addBox(x, -2, -2, 4, 4, 4, .72F);
        m.setTextureOffset(18, 35).addBox(x, 2, -2, 4, 2, 4, .43F);
        m.setTextureOffset(36, 42).addBox(x, 5, -2, 4, 4, 4, .31F);
        return m;
    }

    public static boolean wears(EntityNPCInterface n) {
        return Block.legionary(n.display.getName());
    }

    public static boolean skip(EntityNPCInterface n, LayerRenderer<?> layer) {
        if (layer instanceof LegionKit) { return !wears(n); }
        if (!wears(n)) { return false; }
        String c = layer.getClass().getName();
        return c.equals("moe.plushie.armourers_workshop.common.addons.AddonCustomNPCS$SkinLayerRendererCustomNPC")
                || c.equals("moe.plushie.armourers_workshop.client.render.entity.SkinLayerRendererBibed");
    }

    private static void piece(ModelRenderer part, ModelRenderer bone, float scale) {
        if (bone.isHidden || !bone.showModel) { return; }
        ModelBase.copyModelAngles(bone, part);
        part.render(scale);
    }

    @Override public void doRenderLayer(EntityNPCInterface n, float swing, float amount, float pt, float age,
            float yaw, float pitch, float scale) {
        if (!wears(n) || n.isInvisible() || !(renderer.getMainModel() instanceof ModelBiped)) { return; }
        ModelBiped model = (ModelBiped) renderer.getMainModel();
        boolean elite = "Jug legionar elite".equalsIgnoreCase(n.display.getName());
        renderer.bindTexture(elite ? ELITE : LINE);
        piece(helm, model.bipedHead, scale);
        if (elite) { piece(crest, model.bipedHead, scale); }
        piece(cuirass, model.bipedBody, scale);
        piece(left, model.bipedLeftArm, scale);
        piece(right, model.bipedRightArm, scale);
        piece(shin, model.bipedLeftLeg, scale);
        piece(shin, model.bipedRightLeg, scale);
    }

    @Override public boolean shouldCombineTextures() { return true; }
}
