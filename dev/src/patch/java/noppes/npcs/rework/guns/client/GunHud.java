package noppes.npcs.rework.guns.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import noppes.npcs.rework.guns.GunSpec;
import org.lwjgl.opengl.GL11;

/** Crosshair that opens with the spread, marks of a hit, rounds left, and the picture in a scope. */
final class GunHud {
    private GunHud() { }

    private static void open() {
        GlStateManager.disableTexture2D(); GlStateManager.enableBlend(); GlStateManager.disableAlpha(); GlStateManager.disableDepth(); GlStateManager.depthMask(false);
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.disableCull();
    }
    private static void close() { GlStateManager.depthMask(true); GlStateManager.enableDepth(); GlStateManager.enableCull(); GlStateManager.enableAlpha(); GlStateManager.enableTexture2D(); GlStateManager.color(1, 1, 1, 1); }

    private static void rect(double x0, double y0, double x1, double y1, int argb) {
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        int a = argb >>> 24, r = argb >> 16 & 255, g = argb >> 8 & 255, l = argb & 255;
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        b.pos(x0, y1, 0).color(r, g, l, a).endVertex(); b.pos(x1, y1, 0).color(r, g, l, a).endVertex(); b.pos(x1, y0, 0).color(r, g, l, a).endVertex(); b.pos(x0, y0, 0).color(r, g, l, a).endVertex();
        Tessellator.getInstance().draw();
    }
    private static void line(double x0, double y0, double x1, double y1, double w, int argb) {
        double dx = x1 - x0, dy = y1 - y0, n = Math.sqrt(dx * dx + dy * dy), nx = -dy / n * w / 2, ny = dx / n * w / 2;
        int a = argb >>> 24, r = argb >> 16 & 255, g = argb >> 8 & 255, l = argb & 255;
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        b.pos(x0 + nx, y0 + ny, 0).color(r, g, l, a).endVertex(); b.pos(x1 + nx, y1 + ny, 0).color(r, g, l, a).endVertex(); b.pos(x1 - nx, y1 - ny, 0).color(r, g, l, a).endVertex(); b.pos(x0 - nx, y0 - ny, 0).color(r, g, l, a).endVertex();
        Tessellator.getInstance().draw();
    }
    private static void ring(double x, double y, double r0, double r1, int in, int out) {
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        b.begin(GL11.GL_TRIANGLE_STRIP, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i <= 96; i++) {
            double a = i * Math.PI / 48, c = Math.cos(a), s = Math.sin(a);
            b.pos(x + c * r0, y + s * r0, 0).color(in >> 16 & 255, in >> 8 & 255, in & 255, in >>> 24).endVertex(); b.pos(x + c * r1, y + s * r1, 0).color(out >> 16 & 255, out >> 8 & 255, out & 255, out >>> 24).endVertex();
        }
        Tessellator.getInstance().draw();
        GlStateManager.shadeModel(GL11.GL_FLAT);
    }

    /** gap: half the opening in pixels. */
    static void cross(ScaledResolution r, GunSpec g, float gap, float seen, float hit, int kind) {
        double x = r.getScaledWidth_double() / 2, y = r.getScaledHeight_double() / 2, p = 1.0 / r.getScaleFactor();
        open();
        if (seen > 0.02F) {
            int c = (int) (230 * seen) << 24 | 0xFFFFFF, d = (int) (120 * seen) << 24;
            if (g.pellets > 1) { ring(x, y, gap + 1.5, gap + 2.7, d, d); ring(x, y, gap + 1.9, gap + 2.5, c, c); rect(x - 0.5, y - 0.5, x + 0.5, y + 0.5, c); }
            else {
                double l = 4.5, w = 0.5;
                for (int i = 0; i < 4; i++) {
                    double ax = i == 0 ? -1 : i == 1 ? 1 : 0, ay = i == 2 ? 1 : i == 3 ? -1 : 0;
                    if (i == 3 && !g.type.equals("sniper") && !g.type.equals("launcher")) { continue; }
                    double x0 = x + ax * gap, x1 = x + ax * (gap + l), y0 = y + ay * gap, y1 = y + ay * (gap + l);
                    rect(Math.min(x0, x1) - (ax == 0 ? w : 0) - p, Math.min(y0, y1) - (ay == 0 ? w : 0) - p, Math.max(x0, x1) + (ax == 0 ? w : 0) + p, Math.max(y0, y1) + (ay == 0 ? w : 0) + p, d);
                    rect(Math.min(x0, x1) - (ax == 0 ? w : 0), Math.min(y0, y1) - (ay == 0 ? w : 0), Math.max(x0, x1) + (ax == 0 ? w : 0), Math.max(y0, y1) + (ay == 0 ? w : 0), c);
                }
                rect(x - w, y - w, x + w, y + w, c);
            }
        }
        if (hit > 0) {
            int c = (int) (255 * Math.min(1, hit * 1.6F)) << 24 | (kind == 2 ? 0xFF3A30 : kind == 1 ? 0xFFC83C : 0xFFFFFF);
            double s = 3.5 + (1 - hit) * 2 + (kind == 2 ? 1.5 : 0), e = s + (kind == 2 ? 5.5 : 4.2);
            for (int i = 0; i < 4; i++) { double ax = (i & 1) == 0 ? -1 : 1, ay = i < 2 ? -1 : 1; line(x + ax * s, y + ay * s, x + ax * e, y + ay * e, kind == 0 ? 1 : 1.5, c); }
        }
        close();
    }

    static void rounds(ScaledResolution r, GunSpec g, int n, int more, boolean busy, float bump) {
        Minecraft mc = Minecraft.getMinecraft();
        FontRenderer f = mc.fontRenderer;
        int x = r.getScaledWidth() - 8, y = r.getScaledHeight() - 34;
        String a = busy && !g.single() ? "--" : "" + n, b = " / " + (more >= 9999 ? "\u221E" : "" + more);
        boolean low = n <= Math.max(1, g.magazine / 5);
        GlStateManager.enableBlend();
        float s = 2 + bump * 0.18F;
        int wb = f.getStringWidth(b), wa = f.getStringWidth(a);
        f.drawStringWithShadow(g.name, x - f.getStringWidth(g.name), y - 9, 0xFFD8D8D8);
        f.drawStringWithShadow(b, x - wb, y + 8, 0xFFB0B0B0);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x - wb - 1, y + 16, 0);
        GlStateManager.scale(s, s, 1);
        f.drawStringWithShadow(a, -wa, -8, n == 0 ? 0xFFFF5040 : low ? 0xFFFFB040 : 0xFFFFFFFF);
        GlStateManager.popMatrix();
        // One mark for a round while they can be counted, a bar when there are more.
        int wide = 66, top = y + 19;
        Gui.drawRect(x - wide - 1, top - 1, x + 1, top + 4, 0x70000000);
        if (g.magazine <= 22) { float w = wide / (float) g.magazine; open(); for (int i = 0; i < g.magazine; i++) { rect(x - (i + 1) * w + 0.7, top, x - i * w, top + 3, i < n ? low ? 0xFFFFB040 : 0xFFF0F0F0 : 0x40FFFFFF); } close(); }
        else { open(); rect(x - wide, top, x, top + 3, 0x40FFFFFF); rect(x - wide * Math.min(1, n / (double) g.magazine), top, x, top + 3, low ? 0xFFFFB040 : 0xFFF0F0F0); close(); }
        GlStateManager.color(1, 1, 1, 1);
    }

    /** seen: how far the eye is at the scope; x and y: how the picture swims, in parts of its radius. */
    static void scope(ScaledResolution r, GunSpec g, float seen, float mx, float my) {
        double w = r.getScaledWidth_double(), h = r.getScaledHeight_double(), rad = h * 0.44, x = w / 2 + mx * rad, y = h / 2 + my * rad, p = 1.0 / r.getScaleFactor();
        int a = (int) (255 * seen), black = a << 24;
        open();
        ring(x, y, rad, w + h, black | 0x050506, black | 0x050506);
        ring(x, y, rad * 0.9, rad, 0x000000, (int) (a * 0.85) << 24);
        ring(x, y, rad, rad + 1.2, black | 0x30343A, black | 0x101216);
        double cx = w / 2, cy = h / 2, t = Math.max(p, 0.5);
        String s = g.scope;
        if (s.equals("pixel")) {
            int c = a << 24 | g.flash, b = black;
            for (int k = 0; k < 2; k++) {
                double e = k == 0 ? 0.8 : 0; int q = k == 0 ? b : c;
                for (int i = 0; i < 4; i++) { double ax = i == 0 ? -1 : i == 1 ? 1 : 0, ay = i == 2 ? 1 : i == 3 ? -1 : 0; for (int j = 0; j < 3; j++) { double d = rad * (0.10 + j * 0.13), z = 2.2 - j * 0.4; rect(cx + ax * d - z - e, cy + ay * d - z - e, cx + ax * d + z + e, cy + ay * d + z + e, q); } }
                rect(cx - 1 - e, cy - 1 - e, cx + 1 + e, cy + 1 + e, q);
            }
        } else if (s.equals("ring")) {
            ring(cx, cy, rad * 0.10, rad * 0.10 + 1.2, black | 0x101010, black | 0x101010);
            line(cx - rad, cy, cx - rad * 0.10, cy, t, black | 0x101010); line(cx + rad * 0.10, cy, cx + rad, cy, t, black | 0x101010); line(cx, cy + rad * 0.10, cx, cy + rad, t, black | 0x101010);
        } else if (s.equals("pso")) {
            int c = black | 0x141414;
            for (int i = 0; i < 4; i++) { double d = i * rad * 0.13; line(cx - 4 + i * 0.5, cy + d + 4 - i * 0.5, cx, cy + d, 1.1, i == 0 ? a << 24 | 0xC02818 : c); line(cx, cy + d, cx + 4 - i * 0.5, cy + d + 4 - i * 0.5, 1.1, i == 0 ? a << 24 | 0xC02818 : c); }
            for (int i = 1; i < 11; i++) { double d = i * rad * 0.06, z = i % 5 == 0 ? 5 : 2.5; line(cx - d - 8, cy + 2 - z, cx - d - 8, cy + 2, t, c); line(cx + d + 8, cy + 2 - z, cx + d + 8, cy + 2, t, c); }
            line(cx - rad * 0.72, cy + rad * 0.42, cx - rad * 0.30, cy + rad * 0.42, t, c);
            for (int i = 0; i < 5; i++) { line(cx - rad * (0.72 - i * 0.09), cy + rad * (0.18 + i * 0.045), cx - rad * (0.63 - i * 0.09), cy + rad * (0.225 + i * 0.03), t, c); }
        } else {
            int c = black | 0x0A0A0A;
            line(cx - rad, cy, cx + rad, cy, t, c); line(cx, cy - rad, cx, cy + rad, t, c);
            line(cx - rad, cy, cx - rad * 0.55, cy, 2.4, c); line(cx + rad * 0.55, cy, cx + rad, cy, 2.4, c); line(cx, cy + rad * 0.55, cx, cy + rad, 2.4, c);
            for (int i = 1; i < 6; i++) { double d = i * rad * 0.09; for (int k = -1; k < 2; k += 2) { ring(cx + k * d, cy, 0, 1.1, c, c); ring(cx, cy + k * d, 0, 1.1, c, c); } }
            rect(cx - 0.6, cy - 0.6, cx + 0.6, cy + 0.6, a << 24 | 0xD02818);
        }
        close();
    }
}
