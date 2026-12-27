package noppes.npcs.rework.general.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import noppes.npcs.rework.formation.FormationMath;
import noppes.npcs.rework.general.Deploy;
import org.lwjgl.opengl.GL11;

/** M29: marks on the ground: rings under the chosen, dots where they will stand, the ways and the directions. Two passes: faint through grass and trees, full on the ground. */
final class Marks {
    private BufferBuilder b;
    private double cx, cy, cz;

    void draw(War war, Plan plan, View view, War.Troop hover, float time) {
        cx = view.cx; cy = view.cy; cz = view.cz;
        GlStateManager.pushMatrix();
        Art.bind();
        GlStateManager.disableCull(); GlStateManager.depthMask(false); GlStateManager.disableAlpha(); GlStateManager.disableFog();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
        Minecraft.getMinecraft().entityRenderer.disableLightmap();
        b = Tessellator.getInstance().getBuffer();
        for (int pass = 0; pass < 2; pass++) {
            float k = pass == 0 ? .3F : 1;
            if (pass == 0) { GlStateManager.disableDepth(); } else { GlStateManager.enableDepth(); }
            b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
            for (War.Troop t : war.own) {
                boolean h = t == hover;
                for (War.Soldier s : t.men) {
                    if (war.chosen.contains(s.m.id)) { mark(s.x, s.y + .06, s.z, wide(s) * (1.02 + .06 * Math.sin(time * .15)), 0, 124, 32, 0xffd24a, k); }
                    else if (h) { mark(s.x, s.y + .06, s.z, wide(s), 0, 124, 32, 0xffffff, k * .8F); }
                    else { mark(s.x, s.y + .05, s.z, wide(s) * .55, 34, 124, 16, 0xd8483c, k * .5F); }
                }
                if (t.chosen > 0 && t.u.way.length >= 3 && t.u.state >= 0 && t.u.state <= 2) { way(t, k * .75F, time); }
            }
            for (War.Troop t : war.foes) { for (War.Soldier s : t.men) { if (t == hover) { mark(s.x, s.y + .06, s.z, wide(s), 0, 124, 32, 0xff4a3a, k); } else { mark(s.x, s.y + .05, s.z, wide(s) * .55, 34, 124, 16, 0x4aa8ea, k * .5F); } } }
            for (int id : war.chosen) { War.Soldier s = war.men.get(id); if (s != null && s.m.unit < 0) { mark(s.x, s.y + .06, s.z, wide(s), 0, 124, 32, 0xffffff, k); } }
            if (plan != null) { plan(plan, k, time); }
            Tessellator.getInstance().draw();
        }
        GlStateManager.enableDepth(); GlStateManager.depthMask(true); GlStateManager.enableCull(); GlStateManager.enableAlpha(); GlStateManager.disableBlend(); GlStateManager.color(1, 1, 1, 1);
        GlStateManager.popMatrix();
    }

    private static double wide(War.Soldier s) { return s.m.kind == 6 ? 3.4 : s.m.kind == 4 ? 1.15 : .72; }

    private void plan(Plan p, float k, float time) {
        double wave = 1 + .12 * Math.sin(time * .25);
        for (int i = 0; i + 2 < p.dots.length; i += 3) { mark(p.dots[i], p.dots[i + 1] + .07, p.dots[i + 2], .42 * wave, 34, 124, 16, 0xffffff, k); }
        for (int i = 0; i < p.places.length; i++) {
            Deploy.Place a = p.places[i];
            War.Pick w = p.picks.get(i);
            line(w.x, w.y + .3, w.z, a.x, p.ys[i] + .3, a.z, .11, 0xffffff, k * .8F, time);
            double r = 0;
            for (noppes.npcs.rework.formation.Slot s : a.slots) { r = Math.max(r, -s.back); }
            double fx = FormationMath.forwardX(a.yaw), fz = FormationMath.forwardZ(a.yaw), d = r + 3;
            arrow(a.x + fx * d, p.ys[i] + .12, a.z + fz * d, a.yaw, 1.7, 0xffe28a, k);
        }
    }

    private void way(War.Troop t, float k, float time) {
        double x = t.x, y = t.y, z = t.z;
        float[] w = t.u.way;
        for (int i = 0; i + 2 < w.length; i += 3) {
            line(x, y + .3, z, w[i], w[i + 1] + .3, w[i + 2], .1, 0xffd24a, k, time);
            x = w[i]; y = w[i + 1]; z = w[i + 2];
            mark(x, y + .1, z, 1, 0, 124, 32, 0xffd24a, k);
        }
        if (!Float.isNaN(t.u.yaw)) { arrow(x + FormationMath.forwardX(t.u.yaw) * 2.4, y + .12, z + FormationMath.forwardZ(t.u.yaw) * 2.4, t.u.yaw, 1.1, 0xffd24a, k); }
    }

    private void v(double x, double y, double z, double u, double w, int c, float a) { b.pos(x - cx, y - cy, z - cz).tex(u / 256, w / 256).color(c >> 16 & 255, c >> 8 & 255, c & 255, Math.min(255, (int) (a * 255))).endVertex(); }
    /** A flat picture on the ground, r blocks from its middle to its edge. */
    private void mark(double x, double y, double z, double r, double u, double w, double s, int c, float a) { v(x - r, y, z - r, u, w, c, a); v(x - r, y, z + r, u, w + s, c, a); v(x + r, y, z + r, u + s, w + s, c, a); v(x + r, y, z - r, u + s, w, c, a); }
    private void arrow(double x, double y, double z, double yaw, double r, int c, float a) {
        double fx = FormationMath.forwardX(yaw) * r, fz = FormationMath.forwardZ(yaw) * r, sx = FormationMath.rightX(yaw) * r, sz = FormationMath.rightZ(yaw) * r;
        v(x + fx - sx, y, z + fz - sz, 52, 124, c, a); v(x - fx - sx, y, z - fz - sz, 52, 156, c, a); v(x - fx + sx, y, z - fz + sz, 84, 156, c, a); v(x + fx + sx, y, z + fz + sz, 84, 124, c, a);
    }
    /** Dashes that run towards the goal. */
    private void line(double x0, double y0, double z0, double x1, double y1, double z1, double r, int c, float a, float time) {
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0, d = Math.sqrt(dx * dx + dz * dz);
        if (d < .5) { return; }
        double sx = -dz / d * r, sz = dx / d * r, step = 1.6;
        for (double q = time * .06 % step - step; q < d; q += step) {
            double p = Math.max(0, q) / d, e = Math.min(d, q + 1) / d;
            if (e <= p) { continue; }
            v(x0 + dx * p - sx, y0 + dy * p, z0 + dz * p - sz, 87, 125, c, a); v(x0 + dx * e - sx, y0 + dy * e, z0 + dz * e - sz, 87, 131, c, a); v(x0 + dx * e + sx, y0 + dy * e, z0 + dz * e + sz, 93, 131, c, a); v(x0 + dx * p + sx, y0 + dy * p, z0 + dz * p + sz, 93, 125, c, a);
        }
    }
}
