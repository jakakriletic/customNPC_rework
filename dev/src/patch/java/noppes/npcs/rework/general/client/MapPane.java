package noppes.npcs.rework.general.client;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** M29: a small map of the field, north up, painted a few rows a frame from the chunks the client has. */
final class MapPane {
    private static final int N = 128;
    /** Blocks of the world to one point. */
    static final double STEP = 2.5;
    private static DynamicTexture tex;
    private static ResourceLocation name;
    private int row;
    private double mx, mz;
    private boolean first = true;
    double x, y, size;

    void frame() {
        Minecraft mc = Minecraft.getMinecraft();
        World w = mc.world;
        if (tex == null) { tex = new DynamicTexture(N, N); name = mc.getTextureManager().getDynamicTextureLocation("rwgeneral_map", tex); }
        if (first || Math.hypot(mc.player.posX - mx, mc.player.posZ - mz) > 24) { mx = Math.floor(mc.player.posX); mz = Math.floor(mc.player.posZ); row = 0; if (first) { java.util.Arrays.fill(tex.getTextureData(), 0xff1c1410); } }
        int[] data = tex.getTextureData();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int k = first ? N : 2; k > 0; k--) {
            int j = row; row = (row + 1) % N;
            for (int i = 0; i < N; i++) {
                int bx = (int) Math.floor(mx + (i - N / 2) * STEP), bz = (int) Math.floor(mz + (j - N / 2) * STEP);
                p.setPos(bx, 64, bz);
                if (!w.isBlockLoaded(p, false)) { data[j * N + i] = 0xff1c1410; continue; }
                int h = w.getHeight(bx, bz), y = h;
                MapColor c = MapColor.AIR;
                IBlockState s = null;
                for (; y > 16 * noppes.npcs.rework.core.Floor.section() && y > h - 12 && c == MapColor.AIR; y--) { p.setPos(bx, y, bz); s = w.getBlockState(p); c = s.getMapColor(w, p); }
                int north = w.getHeight(bx, bz - 2), col = c.colorValue;
                double light = s != null && s.getMaterial().isLiquid() ? .72 : h > north ? 1 : h < north ? .68 : .85;
                // old paper and pigment instead of the bright colours of a map
                int r = (int) ((col >> 16 & 255) * light * .78 + 30), g = (int) ((col >> 8 & 255) * light * .72 + 22), b = (int) ((col & 255) * light * .62 + 14);
                data[j * N + i] = 0xff000000 | Math.min(255, r) << 16 | Math.min(255, g) << 8 | Math.min(255, b);
            }
        }
        tex.updateDynamicTexture();
        first = false;
    }

    void draw(double left, double top, double wide, War war, Eye eye) {
        x = left; y = top; size = wide;
        Art.frame(Art.PANEL, x - 4, y - 4, size + 8, size + 8);
        if (name == null) { return; }
        Minecraft.getMinecraft().getTextureManager().bindTexture(name);
        GlStateManager.color(1, 1, 1, 1); Art.part(x, y, size, size, 0, 0, 256, 256);
        for (War.Soldier s : war.men.values()) {
            boolean foe = war.hostile(s.m.side), own = !foe && s.m.unit >= 0 && war.pic.units.get(s.m.unit).mine;
            if (!foe && !own) { continue; }
            double[] q = at(s.x, s.z);
            if (q != null) { Art.fill(q[0] - .5, q[1] - .5, 1.4, 1.4, war.chosen.contains(s.m.id) ? 0xffffe27a : foe ? 0xff62bdf5 : 0xffff5a48); }
        }
        double[] q = at(Minecraft.getMinecraft().player.posX, Minecraft.getMinecraft().player.posZ);
        if (q != null) { Art.fill(q[0] - 1.5, q[1] - .5, 3, 1, 0xffffffff); Art.fill(q[0] - .5, q[1] - 1.5, 1, 3, 0xffffffff); }
        // what the eagle looks at
        double k = size / (N * STEP), h = Math.max(4, eye.dist * .62 * k), a = Math.toRadians(eye.yaw);
        double[] c = at(eye.fx, eye.fz);
        if (c != null) {
            GlStateManager.pushMatrix(); GlStateManager.translate(c[0], c[1], 0); GlStateManager.rotate((float) Math.toDegrees(a) + 180, 0, 0, 1);
            for (double[] l : new double[][] {{-h, -h * .7, 2 * h, .7}, {-h * .75, h * .7, 1.5 * h, .7}}) { Art.fill(l[0], l[1], l[2], l[3], 0xe0f7d774); }
            GlStateManager.popMatrix();
        }
    }
    private double[] at(double wx, double wz) { double u = (wx - mx) / (N * STEP) + .5, v = (wz - mz) / (N * STEP) + .5; return u < 0 || v < 0 || u > 1 || v > 1 ? null : new double[] {x + u * size, y + v * size}; }
    boolean over(double px, double py) { return px >= x && py >= y && px < x + size && py < y + size; }
    double[] world(double px, double py) { return new double[] {mx + ((px - x) / size - .5) * N * STEP, mz + ((py - y) / size - .5) * N * STEP}; }
}
