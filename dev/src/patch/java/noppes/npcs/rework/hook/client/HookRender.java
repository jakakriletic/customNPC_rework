package noppes.npcs.rework.hook.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import noppes.npcs.rework.hook.EntityHook;
import noppes.npcs.rework.hook.HookItem;
import org.lwjgl.opengl.GL11;

/** The claw with its four prongs and the twisted rope: it snakes in flight, trembles when it takes hold, sags when it is slack and lies round corners. */
@SideOnly(Side.CLIENT)
public final class HookRender extends Render<EntityHook> {
    private static final ResourceLocation METAL = new ResourceLocation("rwhook", "textures/entity/claw.png"), ROPE = new ResourceLocation("rwhook", "textures/entity/rope.png");
    private final Claw claw = new Claw();

    HookRender(RenderManager m) { super(m); shadowSize = 0; }
    @Override protected ResourceLocation getEntityTexture(EntityHook e) { return METAL; }

    private static final class Claw extends ModelBase {
        private final ModelRenderer shaft, ring;
        private final ModelRenderer[] arm = new ModelRenderer[4], tip = new ModelRenderer[4];
        Claw() {
            textureWidth = textureHeight = 32;
            shaft = new ModelRenderer(this, 0, 0);
            shaft.addBox(-0.5F, -0.5F, -7, 1, 1, 7);
            ring = new ModelRenderer(this, 0, 10);
            ring.addBox(-1, -1, -1.5F, 2, 2, 2);
            for (int i = 0; i < 4; i++) {
                arm[i] = new ModelRenderer(this, 0, 16);
                arm[i].addBox(-0.5F, -0.5F, -4, 1, 1, 4);
                arm[i].rotateAngleZ = i * (float) Math.PI / 2;
                tip[i] = new ModelRenderer(this, 12, 16);
                tip[i].addBox(-0.5F, -0.5F, -3, 1, 1, 3);
                tip[i].setRotationPoint(0, 0, -4);
                arm[i].addChild(tip[i]);
            }
        }
        void draw(float open) {
            shaft.render(0.0625F);
            ring.render(0.0625F);
            for (int i = 0; i < 4; i++) { arm[i].rotateAngleX = -0.35F - open * 0.95F; tip[i].rotateAngleX = 0.25F + open * 0.75F; arm[i].render(0.0625F); }
        }
    }

    @Override public boolean shouldRender(EntityHook e, net.minecraft.client.renderer.culling.ICamera c, double x, double y, double z) { return true; }

    @Override public void doRender(EntityHook e, double x, double y, double z, float yaw, float t) {
        int s = e.state();
        float held = e.held + t;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(e.prevRotationYaw + (e.rotationYaw - e.prevRotationYaw) * t, 0, 1, 0);
        GlStateManager.rotate(-e.rotationPitch, 1, 0, 0);
        if (s == EntityHook.FLY || s == EntityHook.BACK) { GlStateManager.rotate((e.ticksExisted + t) * 37, 0, 0, 1); }
        GlStateManager.enableRescaleNormal();
        GlStateManager.disableCull();
        bindTexture(METAL);
        GlStateManager.scale(1.15F, 1.15F, 1.15F);
        claw.draw(s == EntityHook.FLY ? 0.35F : s == EntityHook.BACK ? 0.1F : Math.min(1, 0.35F + held * 0.3F));
        GlStateManager.enableCull();
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
    }

    /** All ropes, after the world: the game leaves out entities whose part of the world is out of sight, and the claw often is. */
    static void ropes(Iterable<EntityHook> all, float t) {
        HookRender r = null;
        Minecraft mc = Minecraft.getMinecraft();
        for (EntityHook e : all) {
            EntityLivingBase o = e.isDead || e.world != mc.world ? null : e.owner();
            if (o == null || o.isInvisible() && o != mc.player) { continue; }
            if (r == null) {
                Render<EntityHook> x = mc.getRenderManager().getEntityClassRenderObject(EntityHook.class);
                if (!(x instanceof HookRender)) { return; }
                r = (HookRender) x;
                mc.entityRenderer.enableLightmap();
                GlStateManager.enableTexture2D();
                GlStateManager.disableBlend();
                GlStateManager.enableDepth();
                GlStateManager.depthMask(true);
                GlStateManager.color(1, 1, 1, 1);
            }
            r.rope(e, o, e.state(), e.held + t, t);
        }
        if (r != null) { GlStateManager.disableLighting(); mc.entityRenderer.disableLightmap(); }
    }

    /** The hand of him who holds it, in world coordinates. */
    private Vec3d hand(EntityLivingBase o, float t) {
        Minecraft mc = Minecraft.getMinecraft();
        int k = o.getPrimaryHand() == EnumHandSide.RIGHT ? 1 : -1;
        if (!HookItem.is(o.getHeldItemMainhand())) { k = -k; }
        Vec3d at = new Vec3d(o.lastTickPosX + (o.posX - o.lastTickPosX) * t, o.lastTickPosY + (o.posY - o.lastTickPosY) * t, o.lastTickPosZ + (o.posZ - o.lastTickPosZ) * t);
        if (o == mc.player && mc.gameSettings.thirdPersonView == 0) {
            float f = mc.gameSettings.fovSetting / 100F;
            Vec3d v = new Vec3d(k * -0.42 * f, -0.26 * f, 0.55)
                    .rotatePitch(-(o.prevRotationPitch + (o.rotationPitch - o.prevRotationPitch) * t) * 0.017453292F).rotateYaw(-(o.prevRotationYaw + (o.rotationYaw - o.prevRotationYaw) * t) * 0.017453292F);
            return at.add(v).addVector(0, o.getEyeHeight(), 0);
        }
        float a = (o.prevRenderYawOffset + MathHelper.wrapDegrees(o.renderYawOffset - o.prevRenderYawOffset) * t) * 0.017453292F;
        double sin = MathHelper.sin(a), cos = MathHelper.cos(a), h = o.height / 1.8;
        return at.addVector((-cos * k * 0.36 - sin * 0.35) * h, (o.isSneaking() ? 0.75 : 0.95) * h, (-sin * k * 0.36 + cos * 0.35) * h);
    }

    private void rope(EntityHook e, EntityLivingBase o, int s, float held, float t) {
        Vec3d end = hand(o, t), a = new Vec3d(e.lastTickPosX + (e.posX - e.lastTickPosX) * t, e.lastTickPosY + (e.posY - e.lastTickPosY) * t, e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * t);
        a = a.subtract(Vec3d.fromPitchYaw(-e.rotationPitch, -e.rotationYaw).scale(0.45));
        List<Vec3d> l = new ArrayList<Vec3d>();
        l.add(a);
        List<Vec3d> b = e.rope.bends;
        if (e.holds()) { for (int i = 1; i < b.size(); i++) { l.add(b.get(i)); } }
        Vec3d p = l.get(l.size() - 1), d = end.subtract(p);
        double far = d.lengthVector();
        if (far > 0.05) {
            Vec3d u = d.scale(1 / far).crossProduct(new Vec3d(0, 1, 0));
            u = u.lengthSquared() < 1e-4 ? new Vec3d(1, 0, 0) : u.normalize();
            Vec3d v = u.crossProduct(d.scale(1 / far));
            double slack = e.holds() ? Math.min(6, Math.max(0, e.rope.slack(end) - 0.4)) : 0, sag = Math.min(3.5, Math.sqrt(3 * far * slack / 8));
            double wave = Math.min(1, far / 9) * (s == EntityHook.FLY ? 0.34 : s == EntityHook.BACK ? 0.22 : 0.3 * Math.exp(-held / 3.5));
            double phase = (e.ticksExisted + t) * (e.holds() ? 3.1 : 1.6);
            int n = MathHelper.clamp((int) (far * 2.5), 6, 56);
            for (int i = 1; i <= n; i++) {
                double q = i / (double) n, amp = Math.sin(Math.PI * q) * wave, w = q * far * 0.95 - phase;
                l.add(p.add(d.scale(q)).add(u.scale(Math.sin(w) * amp)).add(v.scale((e.holds() ? 0.3 : 1) * Math.cos(w) * amp)).addVector(0, -4 * sag * q * (1 - q), 0));
            }
        }
        double r = o == Minecraft.getMinecraft().player && Minecraft.getMinecraft().gameSettings.thirdPersonView == 0 ? 0.017 : 0.026, vx = renderManager.viewerPosX, vy = renderManager.viewerPosY, vz = renderManager.viewerPosZ, len = 0;
        bindTexture(ROPE);
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        Tessellator te = Tessellator.getInstance();
        BufferBuilder bb = te.getBuffer();
        bb.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
        Vec3d[] was = null;
        int lightWas = 0;
        for (int i = 0; i < l.size(); i++) {
            Vec3d c = l.get(i), way = l.get(Math.min(i + 1, l.size() - 1)).subtract(l.get(Math.max(i - 1, 0)));
            Vec3d u = way.crossProduct(new Vec3d(0, 1, 0));
            u = u.lengthSquared() < 1e-6 ? new Vec3d(1, 0, 0) : u.normalize();
            Vec3d v = u.crossProduct(way).normalize();
            Vec3d[] ring = {c.add(u.scale(r)).add(v.scale(r)), c.add(u.scale(-r)).add(v.scale(r)), c.add(u.scale(-r)).add(v.scale(-r)), c.add(u.scale(r)).add(v.scale(-r))};
            int light = e.world.getCombinedLight(new BlockPos(c), 0);
            if (was != null) {
                double next = len + c.distanceTo(l.get(i - 1)) * 2;
                for (int k = 0; k < 4; k++) {
                    int m = (k + 1) % 4, g = k == 0 ? 255 : k == 2 ? 140 : 200;
                    put(bb, was[k], vx, vy, vz, g, 0, len, lightWas); put(bb, was[m], vx, vy, vz, g, 1, len, lightWas);
                    put(bb, ring[m], vx, vy, vz, g, 1, next, light); put(bb, ring[k], vx, vy, vz, g, 0, next, light);
                }
                len = next;
            }
            was = ring;
            lightWas = light;
        }
        te.draw();
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
    }

    private static void put(BufferBuilder b, Vec3d p, double x, double y, double z, int g, double u, double v, int light) {
        b.pos(p.x - x, p.y - y, p.z - z).color(g, g, g, 255).tex(u, v).lightmap(light >> 16 & 65535, light & 65535).endVertex();
    }
}
