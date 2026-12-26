package noppes.npcs.rework.guns.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import noppes.npcs.rework.guns.EntityGunShot;

/** The rocket or grenade itself, with its smoke. */
final class GunShotRender extends Render<EntityGunShot> {
    GunShotRender(RenderManager m) { super(m); shadowSize = 0; }
    @Override protected ResourceLocation getEntityTexture(EntityGunShot e) { return null; }
    @Override public boolean shouldRender(EntityGunShot e, ICamera c, double x, double y, double z) { return e.isInRangeToRender3d(x, y, z); }
    @Override public void doRender(EntityGunShot e, double x, double y, double z, float yaw, float t) {
        if (e.gun == null || e.ticksExisted < 1) { return; }
        boolean rocket = e.gun.shot.model.equals("rocket");
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(180 - (e.prevRotationYaw + (e.rotationYaw - e.prevRotationYaw) * t), 0, 1, 0);
        GlStateManager.rotate(-(e.prevRotationPitch + (e.rotationPitch - e.prevRotationPitch) * t), 1, 0, 0);
        GlStateManager.rotate((e.ticksExisted + t) * (rocket ? 30 : 60), 0, 0, 1);
        float s = rocket ? 1 / 45F : 1 / 26F;
        GlStateManager.scale(s, s, s);
        GlStateManager.enableRescaleNormal();
        GlStateManager.disableCull();
        if (rocket) { OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 200, OpenGlHelper.lastBrightnessY); }
        GunMesh.of(e.gun.shot.model).draw(null, 1);
        GlStateManager.enableCull();
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
    }

    /** Smoke behind it, once a tick. */
    static void trail(EntityGunShot e, GunFx fx) {
        if (e.gun == null || !e.gun.shot.smoke) { return; }
        boolean rocket = e.gun.shot.model.equals("rocket");
        Vec3d a = new Vec3d(e.prevPosX, e.prevPosY, e.prevPosZ), d = e.getPositionVector().subtract(a);
        int n = rocket ? 4 : 1;
        for (int i = 0; i < n; i++) {
            Vec3d p = a.add(d.scale(i / (double) n));
            int c = 130 + (int) (Math.random() * 60);
            fx.puff(p, new Vec3d((Math.random() - 0.5) * 0.03, 0.01, (Math.random() - 0.5) * 0.03), rocket ? 0.13F : 0.05F, rocket ? 0.014F : 0.008F, rocket ? 26 : 12, c << 16 | c << 8 | c, false);
            if (rocket) { fx.puff(p, Vec3d.ZERO, 0.24F, -0.05F, 3, 0xFFA040, true); }
        }
    }
}
