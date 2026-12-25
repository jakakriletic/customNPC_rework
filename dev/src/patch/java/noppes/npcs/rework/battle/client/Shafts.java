package noppes.npcs.rework.battle.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import noppes.npcs.CustomNpcs;
import org.lwjgl.opengl.GL11;

/**
 * Arrows of a battle that stick in the ground. They are no entities any more: the server takes such an arrow away and
 * tells where it hit; here they stand in sheaves of {@value #SHEAF}, each one display list that is written once.
 */
final class Shafts {
    private static final int SHEAF = 64, LIFE = 2400;
    private static final double FAR = 96, UNIT = 0.05625;
    private static final ResourceLocation ARROW = new ResourceLocation("textures/entity/arrow.png");

    private static final class Sheaf {
        final double ox, oy, oz; int list = -1, last; boolean dirty; final List<float[]> arrows = new ArrayList<float[]>(SHEAF);
        Sheaf(double x, double y, double z) { ox = x; oy = y; oz = z; }
        void free() { if (list >= 0) { GLAllocation.deleteDisplayLists(list); list = -1; } }
    }
    private static final ArrayDeque<Sheaf> ALL = new ArrayDeque<Sheaf>();

    private Shafts() { }

    static void clear() { for (Sheaf s : ALL) { s.free(); } ALL.clear(); }

    /** An arrow that flew in direction (dx, dy, dz) hit the ground here. */
    static void stick(World w, double x, double y, double z, float dx, float dy, float dz) {
        int most = CustomNpcs.RwBattleArrows / SHEAF;
        if (most <= 0) { return; }
        Sheaf s = ALL.peekLast();
        // Near each other: single precision within a sheaf, and one distance for all of it.
        if (s == null || s.arrows.size() >= SHEAF || Math.abs(s.ox - x) > 64 || Math.abs(s.oz - z) > 64) {
            ALL.add(s = new Sheaf(x, y, z));
            while (ALL.size() > most) { ALL.poll().free(); }
        }
        BlockPos at = new BlockPos(x - dx * 0.3, y - dy * 0.3, z - dz * 0.3);
        float light = 0.22f + 0.62f * Math.max(w.getLightFor(EnumSkyBlock.BLOCK, at) / 15f, w.getLightFor(EnumSkyBlock.SKY, at) / 15f * w.getSunBrightness(1));
        s.arrows.add(new float[] {(float) (x - s.ox), (float) (y - s.oy), (float) (z - s.oz), dx, dy, dz, light});
        s.last = BattleClient.ticks; s.dirty = true;
    }

    static void tick() {
        if (BattleClient.ticks % 20 != 0) { return; }
        for (Iterator<Sheaf> it = ALL.iterator(); it.hasNext();) { Sheaf s = it.next(); if (BattleClient.ticks - s.last > LIFE) { s.free(); it.remove(); } }
        if (BattleClient.world == null) { return; }
        int i = BattleClient.ticks / 20;
        for (Sheaf s : ALL) { if (i++ % 3 == 0 && s.arrows.removeIf(a -> loose(BattleClient.world, s, a))) { s.dirty = true; } }
    }

    /** What it stuck in is gone. */
    private static boolean loose(World w, Sheaf s, float[] a) {
        double x = s.ox + a[0], y = s.oy + a[1], z = s.oz + a[2];
        BlockPos at = new BlockPos(x + a[3] * 0.2, y + a[4] * 0.2, z + a[5] * 0.2);
        return w.isBlockLoaded(at, false) && w.isAirBlock(at) && w.isAirBlock(new BlockPos(x, y, z));
    }

    static int count() { int n = 0; for (Sheaf s : ALL) { n += s.arrows.size(); } return n; }

    static void draw(float pt) {
        if (ALL.isEmpty()) { return; }
        Minecraft mc = Minecraft.getMinecraft();
        Entity cam = mc.getRenderViewEntity();
        if (cam == null) { return; }
        double cx = cam.lastTickPosX + (cam.posX - cam.lastTickPosX) * pt, cy = cam.lastTickPosY + (cam.posY - cam.lastTickPosY) * pt, cz = cam.lastTickPosZ + (cam.posZ - cam.lastTickPosZ) * pt;
        mc.getTextureManager().bindTexture(ARROW);
        GlStateManager.enableTexture2D(); GlStateManager.disableLighting(); GlStateManager.disableCull(); GlStateManager.disableBlend(); GlStateManager.enableAlpha(); GlStateManager.enableDepth(); GlStateManager.depthMask(true);
        for (Sheaf s : ALL) {
            double x = s.ox - cx, y = s.oy - cy, z = s.oz - cz;
            if (x * x + z * z > FAR * FAR) { continue; }
            if (s.dirty) { write(s); }
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, z);
            GlStateManager.callList(s.list);
            GlStateManager.popMatrix();
        }
        GlStateManager.resetColor(); GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableCull();
    }

    private static void write(Sheaf s) {
        if (s.list < 0) { s.list = GLAllocation.generateDisplayLists(1); }
        s.dirty = false;
        GlStateManager.glNewList(s.list, GL11.GL_COMPILE);
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        for (float[] a : s.arrows) { arrow(b, a); }
        t.draw();
        GlStateManager.glEndList();
    }

    /** The arrow of the game: shaft of two crossed pictures, feathers of one; 16 long, the point 4 beyond the place. */
    private static void arrow(BufferBuilder b, float[] a) {
        float dx = a[3], dy = a[4], dz = a[5];
        // Two directions square to the flight, turned by 45 degrees.
        double h = Math.sqrt(dx * dx + dz * dz), sx = h < 1e-3 ? 1 : -dz / h, sz = h < 1e-3 ? 0 : dx / h;
        double ux = -sz * dy, uy = sz * dx - sx * dz, uz = sx * dy, k = 2 * UNIT * Math.sqrt(0.5);
        double px = (sx + ux) * k, py = uy * k, pz = (sz + uz) * k, qx = (sx - ux) * k, qy = -uy * k, qz = (sz - uz) * k;
        shaft(b, a, dx, dy, dz, px, py, pz);
        shaft(b, a, dx, dy, dz, qx, qy, qz);
        double t = -11 * UNIT, v0 = 5 / 32.0, v1 = 10 / 32.0, x = a[0] + dx * t, y = a[1] + dy * t, z = a[2] + dz * t;
        put(b, x - px, y - py, z - pz, 0, v0, a[6]); put(b, x + qx, y + qy, z + qz, 5 / 32.0, v0, a[6]);
        put(b, x + px, y + py, z + pz, 5 / 32.0, v1, a[6]); put(b, x - qx, y - qy, z - qz, 0, v1, a[6]);
    }

    private static void shaft(BufferBuilder b, float[] a, double dx, double dy, double dz, double px, double py, double pz) {
        double from = -12 * UNIT, to = 4 * UNIT, v1 = 5 / 32.0;
        put(b, a[0] + dx * from - px, a[1] + dy * from - py, a[2] + dz * from - pz, 0, 0, a[6]);
        put(b, a[0] + dx * to - px, a[1] + dy * to - py, a[2] + dz * to - pz, 0.5, 0, a[6]);
        put(b, a[0] + dx * to + px, a[1] + dy * to + py, a[2] + dz * to + pz, 0.5, v1, a[6]);
        put(b, a[0] + dx * from + px, a[1] + dy * from + py, a[2] + dz * from + pz, 0, v1, a[6]);
    }

    private static void put(BufferBuilder b, double x, double y, double z, double u, double v, float l) { b.pos(x, y, z).tex(u, v).color(l, l, l, 1).endVertex(); }
}
