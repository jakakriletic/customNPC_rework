package noppes.npcs.rework.general.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** M29: drawing with the atlas made by audit/m29-orodja/slike.js. */
final class Art {
    static final ResourceLocation ATLAS = new ResourceLocation("rwgeneral", "textures/gui/general.png");
    /** Frames. */
    static final int PANEL = 0, CARD = 1, CHOSEN = 2, PART = 3, ENEMY = 4, BUTTON = 5, LIT = 6, ON = 7, TITLE = 8, DULL = 9;
    /** Icons; the first seven are the kinds of Battles. */
    static final int CHARGE = 7, HOLD = 8, RETREAT = 9, YES = 10, NO = 11, UNDO = 12, MERGE = 13, SPLIT = 14, RECRUIT = 15, FLAG = 16, EYE = 17, PLAN = 18, QUIET = 19, SKULL = 20, FIGHT = 21, ALL = 22, FRONT = 23;
    static final int CREAM = 0xfff4e6c4, GOLD = 0xfff7d774, RED = 0xffff6a55, BLUE = 0xff9fd0f0, GREY = 0xffb0a698;

    /** Scale of small letters: whole pixels, so that they stay sharp. */
    static double small = .5;

    private Art() { }

    static void bind() { Minecraft.getMinecraft().getTextureManager().bindTexture(ATLAS); GlStateManager.enableBlend(); GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0); GlStateManager.disableLighting(); GlStateManager.enableTexture2D(); }

    static void tint(int c) { GlStateManager.color((c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F, (c >>> 24) / 255F); }

    static void part(double x, double y, double w, double h, double u, double v, double uw, double vh) {
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        quad(b, x, y, w, h, u, v, uw, vh);
        Tessellator.getInstance().draw();
    }
    private static void quad(BufferBuilder b, double x, double y, double w, double h, double u, double v, double uw, double vh) {
        b.pos(x, y + h, 0).tex(u / 256, (v + vh) / 256).endVertex(); b.pos(x + w, y + h, 0).tex((u + uw) / 256, (v + vh) / 256).endVertex(); b.pos(x + w, y, 0).tex((u + uw) / 256, v / 256).endVertex(); b.pos(x, y, 0).tex(u / 256, v / 256).endVertex();
    }

    /** A framed field of any size; its stones keep theirs. */
    static void frame(int kind, double x, double y, double w, double h) {
        bind(); GlStateManager.color(1, 1, 1, 1);
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        double u = kind * 24, e = 4, m = 16;
        for (double q = e; q < h - e; q += m) { double a = Math.min(m, h - e - q); quad(b, x, y + q, e, a, u, e, e, a); quad(b, x + w - e, y + q, e, a, u + 20, e, e, a); for (double r = e; r < w - e; r += m) { double c = Math.min(m, w - e - r); quad(b, x + r, y + q, c, a, u + e, e, c, a); } }
        for (double r = e; r < w - e; r += m) { double c = Math.min(m, w - e - r); quad(b, x + r, y, c, e, u + e, 0, c, e); quad(b, x + r, y + h - e, c, e, u + e, 20, c, e); }
        quad(b, x, y, e, e, u, 0, e, e); quad(b, x + w - e, y, e, e, u + 20, 0, e, e); quad(b, x, y + h - e, e, e, u, 20, e, e); quad(b, x + w - e, y + h - e, e, e, u + 20, 20, e, e);
        Tessellator.getInstance().draw();
    }

    static void icon(int i, double x, double y, double size, int color) { bind(); tint(color); part(x, y, size, size, i % 14 * 18, 26 + i / 14 * 18, 18, 18); GlStateManager.color(1, 1, 1, 1); }

    /** 0 ours, 1 theirs, 2 nobody's. */
    static void flag(int whose, double x, double y, double k) { bind(); GlStateManager.color(1, 1, 1, 1); part(x, y, 26 * k, 34 * k, whose * 28, 84, 26, 34); }

    static void fill(double x, double y, double w, double h, int c) {
        GlStateManager.disableTexture2D(); GlStateManager.enableBlend(); GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0); tint(c);
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
        b.pos(x, y + h, 0).endVertex(); b.pos(x + w, y + h, 0).endVertex(); b.pos(x + w, y, 0).endVertex(); b.pos(x, y, 0).endVertex();
        Tessellator.getInstance().draw();
        GlStateManager.enableTexture2D(); GlStateManager.color(1, 1, 1, 1);
    }

    static double width(String s, double k) { return Minecraft.getMinecraft().fontRenderer.getStringWidth(s) * k; }

    /** @param at 0 from the left, 0.5 middle, 1 to the right */
    static void text(String s, double x, double y, double k, double at, int c) {
        FontRenderer f = Minecraft.getMinecraft().fontRenderer;
        GlStateManager.enableTexture2D(); GlStateManager.enableBlend(); GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.pushMatrix(); GlStateManager.translate(x - f.getStringWidth(s) * k * at, y, 0); GlStateManager.scale(k, k, 1);
        f.drawStringWithShadow(s, 0, 0, c);
        GlStateManager.popMatrix(); GlStateManager.color(1, 1, 1, 1);
    }

    private static final String[] TENS = {"", "X", "XX", "XXX", "XL", "L", "LX", "LXX", "LXXX", "XC"}, ONES = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX"};
    static String roman(int n) { return n < 1 || n > 99 ? "" + n : TENS[n / 10] + ONES[n % 10]; }
}
