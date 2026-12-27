package noppes.npcs.rework.general.client;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/** M29: the eagle of the general, a bird of a few dozen boxes; its nose looks to -z. Sizes in sixteenths of a block. */
final class Eagle {
    private static final int BROWN = 0x5a3a20, DARK = 0x3a2413, LIGHT = 0x7b5430, WHITE = 0xf2ead6, GOLD = 0xe8aa2c, BLACK = 0x17110c;
    private static BufferBuilder b;

    private Eagle() { }

    /** At the present place. @param beat phase of the wings, @param flap how hard (0 glides), @param bank degrees */
    static void draw(double beat, float flap, float bank, float pitch, float light) {
        GlStateManager.pushMatrix();
        GlStateManager.rotate(pitch, 1, 0, 0); GlStateManager.rotate(bank, 0, 0, 1);
        GlStateManager.scale(1 / 16F, 1 / 16F, 1 / 16F);
        GlStateManager.disableTexture2D(); GlStateManager.disableLighting(); GlStateManager.disableCull(); GlStateManager.enableDepth(); GlStateManager.depthMask(true); GlStateManager.disableBlend();
        boxes(light, new double[][] {{-3, -2.6, -7, 3, 2.6, 6, BROWN}, {-2.4, -3, -6, 2.4, -1, 3, LIGHT}, {-2, -1.4, -11, 2, 2.6, -7, WHITE}, {-1.7, -.6, -14, 1.7, 2.9, -10.4, WHITE}, {-.8, -.4, -16.4, .8, 1.3, -14, GOLD}, {-.6, -1.4, -16.6, .6, -.4, -15.4, GOLD},
                {-1.85, 1, -13, 1.85, 1.8, -12.2, BLACK}, {-2.4, -1, 6, 2.4, 1.4, 9, DARK}, {-3.4, -.4, 9, 3.4, .5, 13, WHITE}, {-4.2, -.3, 13, 4.2, .3, 16, WHITE}, {-2, -4.6, 2, -.8, -2.4, 5, GOLD}, {.8, -4.6, 2, 2, -2.4, 5, GOLD}});
        float s = (float) Math.sin(beat), late = (float) Math.sin(beat - 0.9);
        for (int side = -1; side <= 1; side += 2) {
            GlStateManager.pushMatrix();
            GlStateManager.scale(side, 1, 1);
            GlStateManager.translate(2.6, 1.2, -1);
            GlStateManager.rotate(6 + s * 34 * flap, 0, 0, 1);
            boxes(light, new double[][] {{0, -.8, -5.5, 12, .9, 0, BROWN}, {0, -.4, 0, 12, .4, 5, LIGHT}, {1, -.3, 5, 12, .2, 8.5, DARK}});
            GlStateManager.translate(12, 0, 0);
            GlStateManager.rotate(-9 + late * 30 * flap, 0, 0, 1); GlStateManager.rotate(9, 0, 1, 0);
            boxes(light, new double[][] {{0, -.6, -5, 9, .6, 0, BROWN}, {0, -.3, 0, 9, .3, 4.5, LIGHT}, {0, -.25, 4.5, 8, .15, 7.5, DARK}});
            // the fingers of the wing
            for (int i = 0; i < 5; i++) { GlStateManager.pushMatrix(); GlStateManager.translate(8.6, 0, -4 + i * 1.9); GlStateManager.rotate(18 - i * 15, 0, 1, 0); GlStateManager.rotate(5 + late * 10 * flap, 0, 0, 1); boxes(light, new double[][] {{0, -.2, -.8, 10 - i * 1.3, .2, .8, i == 0 ? DARK : BLACK}}); GlStateManager.popMatrix(); }
            GlStateManager.popMatrix();
        }
        GlStateManager.enableTexture2D(); GlStateManager.enableCull(); GlStateManager.color(1, 1, 1, 1);
        GlStateManager.popMatrix();
    }

    private static void boxes(float light, double[][] all) {
        b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (double[] k : all) {
            double x0 = k[0], y0 = k[1], z0 = k[2], x1 = k[3], y1 = k[4], z1 = k[5]; int c = (int) k[6];
            quad(c, light, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
            quad(c, light * .62F, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
            quad(c, light * .82F, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0); quad(c, light * .82F, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
            quad(c, light * .72F, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0); quad(c, light * .72F, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
        }
        Tessellator.getInstance().draw();
    }
    private static void quad(int c, float l, double... v) { for (int i = 0; i < 12; i += 3) { b.pos(v[i], v[i + 1], v[i + 2]).color((c >> 16 & 255) / 255F * l, (c >> 8 & 255) / 255F * l, (c & 255) / 255F * l, 1).endVertex(); } }
}
