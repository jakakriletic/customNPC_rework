package noppes.npcs.rework.guns.client;

import java.util.Collections;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EnumPlayerModelParts;
import noppes.npcs.rework.guns.GunSpec;
import org.lwjgl.opengl.GL11;

/** Draws the first person: the gun with its moving parts, both arms with the player's skin, the flash and the dot of the sight. */
final class GunHands {
    private GunHands() { }

    static void draw(GunPose p, GunSpec g, float ads, float flash, int flashLook, boolean dot) {
        Minecraft mc = Minecraft.getMinecraft();
        AbstractClientPlayer me = mc.player;
        GlStateManager.matrixMode(org.lwjgl.opengl.GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.scale(GunPose.zoom, GunPose.zoom, 1);
        GlStateManager.translate(0, 0, -GunPose.back);
        GlStateManager.matrixMode(org.lwjgl.opengl.GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.enableRescaleNormal();
        GlStateManager.disableCull();
        GlStateManager.color(1, 1, 1, 1);
        float lx = OpenGlHelper.lastBrightnessX, ly = OpenGlHelper.lastBrightnessY;
        if (flash > 0.3F && g.flash != 0) { OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, Math.max(lx, 200), ly); }
        if (!me.isInvisible()) {
            arm(me, p.rightHand, p.rightArm, true);
            arm(me, p.leftHand, p.leftArm, false);
        }
        if (p.prop != null) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(p.leftHand[0], p.leftHand[1] + 2.3F * GunPose.armScale(), p.leftHand[2] - GunPose.armScale());
            GlStateManager.scale(p.scale, p.scale, p.scale);
            GunMesh.of(p.prop).draw(null, 1);
            GlStateManager.popMatrix();
        }
        GlStateManager.pushMatrix();
        Mat.gl(p.gun);
        GunMesh.of(g.id).draw(p.parts, 0.55F - 0.42F * ads);
        GlStateManager.popMatrix();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lx, ly);
        if (flash > 0 || dot) { glow(p, g, flash, flashLook, dot); }
        GlStateManager.enableCull();
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(org.lwjgl.opengl.GL11.GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(org.lwjgl.opengl.GL11.GL_MODELVIEW);
    }

    private static void glow(GunPose p, GunSpec g, float flash, int look, boolean dot) {
        Minecraft mc = Minecraft.getMinecraft();
        float lx = OpenGlHelper.lastBrightnessX, ly = OpenGlHelper.lastBrightnessY;
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        GlStateManager.depthMask(false);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.004F);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
        if (flash > 0) {
            float[] m = Mat.of(p.gun, GunPose.of(g.id).point("muzzle"));
            float s = (g.type.equals("pistol") || g.type.equals("smg") ? 0.085F : g.type.equals("shotgun") || g.type.equals("sniper") ? 0.17F : 0.115F) * (0.75F + 0.5F * flash) * 1.4F;
            // From the side the flame is long; from behind one sees the star.
            mc.getTextureManager().bindTexture(GunFx.GLOW);
            card(m[0], m[1], m[2], s * 1.9F, 0, 0, 1, g.flash, 0.55F * flash);
            mc.getTextureManager().bindTexture(GunFx.FLASH);
            card(m[0], m[1], m[2], s, look * 37 % 90 - 45, (look & 3) * 0.25F, 0.25F, mixed(g.flash), Math.min(1, flash * 1.5F));
            GlStateManager.pushMatrix();
            Mat.gl(p.gun);
            GlStateManager.translate(GunPose.of(g.id).point("muzzle")[0], GunPose.of(g.id).point("muzzle")[1], -GunPose.of(g.id).point("muzzle")[2]);
            mc.getTextureManager().bindTexture(GunFx.GLOW);
            float w = s / p.scale * 0.42F, l = s / p.scale * 2.3F;
            GlStateManager.rotate(look * 53 % 90, 0, 0, 1);
            BufferBuilder b = Tessellator.getInstance().getBuffer();
            b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
            float r = (g.flash >> 16 & 255) / 255F, gr = (g.flash >> 8 & 255) / 255F, bl = (g.flash & 255) / 255F, a = 0.9F * flash;
            for (int i = 0; i < 2; i++) {
                float x = i == 0 ? w : 0, y = i == 0 ? 0 : w;
                b.pos(-x, -y, 0).tex(0, 0.5).color(r, gr, bl, a).endVertex(); b.pos(x, y, 0).tex(1, 0.5).color(r, gr, bl, a).endVertex(); b.pos(x * 0.4, y * 0.4, -l).tex(1, 1).color(r, gr, bl, a).endVertex(); b.pos(-x * 0.4, -y * 0.4, -l).tex(0, 1).color(r, gr, bl, a).endVertex();
            }
            Tessellator.getInstance().draw();
            GlStateManager.popMatrix();
        }
        float[] d = GunPose.of(g.id).points.get("dot");
        if (dot && d != null) {
            float[] m = Mat.of(p.gun, d);
            // On the glass, but in line with the eye, as a collimator does it.
            float k = -m[2];
            mc.getTextureManager().bindTexture(GunFx.GLOW);
            card(m[0] * 0.25F, m[1] * 0.25F, m[2] + 0.004F, 0.0065F * k / 0.4F, 0, 0, 1, 0xFF2010, 0.9F);
            GlStateManager.disableTexture2D();
            card(m[0] * 0.25F, m[1] * 0.25F, m[2] + 0.005F, 0.0013F * k / 0.4F, 0, 0, 1, 0xFF6050, 1);
            GlStateManager.enableTexture2D();
        }
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lx, ly);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.enableLighting();
        GlStateManager.color(1, 1, 1, 1);
    }
    /** Nearly white, with a breath of the colour. */
    private static int mixed(int c) { return ((c >> 16 & 255) + 510) / 3 << 16 | ((c >> 8 & 255) + 510) / 3 << 8 | ((c & 255) + 510) / 3; }

    private static void card(float x, float y, float z, float s, float turn, float u, float du, int rgb, float a) {
        float r = (rgb >> 16 & 255) / 255F, g = (rgb >> 8 & 255) / 255F, l = (rgb & 255) / 255F, c = (float) Math.cos(Math.toRadians(turn)) * s, n = (float) Math.sin(Math.toRadians(turn)) * s;
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        b.pos(x - c + n, y - n - c, z).tex(u, 1).color(r, g, l, a).endVertex();
        b.pos(x + c + n, y + n - c, z).tex(u + du, 1).color(r, g, l, a).endVertex();
        b.pos(x + c - n, y + n + c, z).tex(u + du, 0).color(r, g, l, a).endVertex();
        b.pos(x - c - n, y - n + c, z).tex(u, 0).color(r, g, l, a).endVertex();
        Tessellator.getInstance().draw();
    }

    // ---- arms

    private static float[] unit(float x, float y, float z) { float n = (float) Math.sqrt(x * x + y * y + z * z); return new float[] {x / n, y / n, z / n}; }

    /** The player's own arm with its own four by twelve pixels, the fist at the gun and the shoulder out of the picture. */
    private static void arm(AbstractClientPlayer me, float[] hand, float[] shoulder, boolean right) {
        float s = GunPose.armScale();
        float[] y = GunPose.along(hand, shoulder), x = unit(y[2] - 0.001F * y[1], 0.001F * y[0], -y[0]), z = {x[1] * y[2] - x[2] * y[1], x[2] * y[0] - x[0] * y[2], x[0] * y[1] - x[1] * y[0]};
        GlStateManager.pushMatrix();
        Mat.gl(new float[] {x[0], y[0], z[0], hand[0], x[1], y[1], z[1], hand[1], x[2], y[2], z[2], hand[2], 0, 0, 0, 1});
        GlStateManager.scale(s, s, s);
        Minecraft.getMinecraft().getTextureManager().bindTexture(me.getLocationSkin());
        boolean slim = me.getSkinType().equals("slim");
        float w = slim ? 1.5F : 2, more = GunPose.armEnd(hand) - 10;
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_NORMAL);
        box(b, w, 0, more, right ? 40 : 32, right ? 16 : 48, slim ? 3 : 4);
        if (me.isWearing(right ? EnumPlayerModelParts.RIGHT_SLEEVE : EnumPlayerModelParts.LEFT_SLEEVE)) { box(b, w, 0.25F, more, right ? 40 : 48, right ? 32 : 48, slim ? 3 : 4); }
        Tessellator.getInstance().draw();
        GlStateManager.popMatrix();
    }

    private static void box(BufferBuilder b, float w, float out, float more, int u, int v, int wide) {
        float x = w + out, z = 2 + out, low = -2 - out;
        // The skin runs from the shoulder (v + 4) to the hand (v + 16).
        float end = 10 + (more > 0 ? 0 : out);
        int[] at = {u, u + 4, u + 4 + wide, u + 8 + wide, u + 8 + 2 * wide};
        side(b, -x, -z, -x, z, low, end, at[0], at[1], v + 16, v + 4, -1, 0);
        side(b, -x, z, x, z, low, end, at[1], at[2], v + 16, v + 4, 0, 1);
        side(b, x, z, x, -z, low, end, at[2], at[3], v + 16, v + 4, 1, 0);
        side(b, x, -z, -x, -z, low, end, at[3], at[4], v + 16, v + 4, 0, -1);
        // More sleeve: its first rows once more, in their own size.
        if (more > 0) {
            side(b, -x, -z, -x, z, end, end + more, at[0], at[1], v + 4 + more, v + 4, -1, 0);
            side(b, -x, z, x, z, end, end + more, at[1], at[2], v + 4 + more, v + 4, 0, 1);
            side(b, x, z, x, -z, end, end + more, at[2], at[3], v + 4 + more, v + 4, 1, 0);
            side(b, x, -z, -x, -z, end, end + more, at[3], at[4], v + 4 + more, v + 4, 0, -1);
        }
        float u0 = u + 4 + wide, u1 = u0 + wide;
        b.pos(-x, low, z).tex(u0 / 64F, v / 64F).normal(0, -1, 0).endVertex(); b.pos(x, low, z).tex(u1 / 64F, v / 64F).normal(0, -1, 0).endVertex();
        b.pos(x, low, -z).tex(u1 / 64F, (v + 4) / 64F).normal(0, -1, 0).endVertex(); b.pos(-x, low, -z).tex(u0 / 64F, (v + 4) / 64F).normal(0, -1, 0).endVertex();
    }
    private static void side(BufferBuilder b, float x0, float z0, float x1, float z1, float y0, float y1, float u0, float u1, float v0, float v1, float nx, float nz) {
        b.pos(x0, y0, z0).tex(u0 / 64, v0 / 64).normal(nx, 0, nz).endVertex(); b.pos(x1, y0, z1).tex(u1 / 64, v0 / 64).normal(nx, 0, nz).endVertex();
        b.pos(x1, y1, z1).tex(u1 / 64, v1 / 64).normal(nx, 0, nz).endVertex(); b.pos(x0, y1, z0).tex(u0 / 64, v1 / 64).normal(nx, 0, nz).endVertex();
    }
}
