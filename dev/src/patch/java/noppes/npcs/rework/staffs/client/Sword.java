package noppes.npcs.rework.staffs.client;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResource;
import net.minecraft.util.ResourceLocation;

/** The iron sword of the game, pixel by pixel, so that it can be forged and fall apart. */
final class Sword {
    private static final class Pixel { double x, y; int rgb; boolean l, r, u, d; double order; }
    private static List<Pixel> pixels;
    private static double unit = 1 / 16.0;

    private Sword() { }
    static void forget() { pixels = null; }

    private static List<Pixel> pixels() {
        if (pixels != null) { return pixels; }
        List<Pixel> l = new ArrayList<Pixel>();
        try {
            IResource r = Minecraft.getMinecraft().getResourceManager().getResource(new ResourceLocation("textures/items/iron_sword.png"));
            BufferedImage im;
            try { im = javax.imageio.ImageIO.read(r.getInputStream()); } finally { r.close(); }
            int n = im.getWidth(), step = Math.max(1, n / 16);
            boolean[][] on = new boolean[18][18];
            for (int x = 0; x < 16; x++) { for (int y = 0; y < 16; y++) { on[x + 1][y + 1] = (im.getRGB(Math.min(n - 1, x * step), Math.min(n - 1, y * step)) >>> 24) > 100; } }
            for (int x = 0; x < 16; x++) {
                for (int y = 0; y < 16; y++) {
                    if (!on[x + 1][y + 1]) { continue; }
                    Pixel p = new Pixel();
                    p.x = x / 16.0 - 0.5; p.y = (15 - y) / 16.0 - 0.5; p.rgb = im.getRGB(Math.min(n - 1, x * step), Math.min(n - 1, y * step)) & 0xFFFFFF;
                    p.l = !on[x][y + 1]; p.r = !on[x + 2][y + 1]; p.u = !on[x + 1][y]; p.d = !on[x + 1][y + 2];
                    p.order = (x + 15 - y) / 30.0 + (Show.noise(x * 31 + y) - 0.5) * 0.08;
                    l.add(p);
                }
            }
        } catch (java.io.IOException e) { noppes.npcs.LogWriter.error("RWSTAFFS iron_sword.png", e); }
        return pixels = l;
    }

    /** @param f its point is towards Y  @param made how much of it is forged  @param hot whole blade glows  @param left what has not fallen off yet */
    static void draw(Paint p, Frame f, double made, double hot, double left, int light) {
        f = f.copy().turn(45, 2);
        double z = unit / 2;
        p.skin(Paint.WHITE); p.relief = 0.75F;
        for (Pixel q : pixels()) {
            if (q.order > made * 1.15 || left < 1 && Show.noise((int) (q.x * 160 + q.y * 7919)) > left) { continue; }
            // What was forged last still glows.
            double heat = Math.max(hot, made >= 1.5 ? 0 : Show.clamp(1 - (made * 1.15 - q.order) * 3.2));
            int rgb = heat <= 0 ? q.rgb : heat > 0.6 ? Motes.mix(0xFF9A2E, 0xFFF6D0, (heat - 0.6) * 2.5) : Motes.mix(q.rgb, 0xFF9A2E, heat / 0.6), l = heat > 0.25 ? Paint.FULL : light;
            p.pixel(f, q.x, q.y, z, unit, rgb, l, q.l, q.r, q.u, q.d);
        }
        p.relief = 1;
    }
}
