package noppes.npcs.rework.staffs.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.WorldVertexBufferUploader;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;

/**
 * M41: all that magic shows goes through here and is drawn in five strokes, however much there is of it: marks on the ground, pieces of blocks, solid shapes of
 * light, thin colour, and glow. Shapes are boxes with the shades of the game and pixels of its size, so that they belong to its world by day too.
 */
final class Paint {
    /** BLOCKS from the textures of blocks; BODY hard shapes; INK colour one sees through; GLOW only adds light. */
    static final int BLOCKS = 0, BODY = 1, INK = 2, GLOW = 3;
    static final int FULL = 15728880;
    // the sheet
    static final int WHITE = 0, SOFT = 1, DUST = 2, LEAF = 3, PETAL = 4, FLAKE = 5, SPECK = 6, STAR = 7, SOUL = 8, SPARK = 10, CHIP = 11, RING = 12, GEM = 13, FADE = 14, CURTAIN = 15, RUNE = 16, BEAM = 26, DOTS = 27;
    static final ResourceLocation SHEET = new ResourceLocation("rwstaffs", "textures/fx/sheet.png");

    private final BufferBuilder[] all = new BufferBuilder[4];
    private final WorldVertexBufferUploader up = new WorldVertexBufferUploader();
    private final List<Mark> marks = new ArrayList<Mark>();
    private final Minecraft mc = Minecraft.getMinecraft();
    /** Of this frame. */
    float t;
    Vec3d eye, look, right, over;
    private double ox, oy, oz;
    private float u0, v0, u1, v1;
    /** How much the sides of a shape differ, 1 as blocks do. */
    float relief = 1;
    /** By day light that is only added turns everything white: there is less of it. */
    private float glow = 1;

    /** @param m the matrix of the camera, as GL gives it */
    void begin(Entity me, float t, float[] m) {
        this.t = t;
        ox = me.lastTickPosX + (me.posX - me.lastTickPosX) * t; oy = me.lastTickPosY + (me.posY - me.lastTickPosY) * t; oz = me.lastTickPosZ + (me.posZ - me.lastTickPosZ) * t;
        // The camera itself, wherever it is: behind the player, on a dragon, or shaken.
        right = new Vec3d(m[0], m[4], m[8]).normalize(); over = new Vec3d(m[1], m[5], m[9]).normalize(); look = new Vec3d(-m[2], -m[6], -m[10]).normalize();
        eye = new Vec3d(ox, oy, oz).subtract(right.scale(m[12])).subtract(over.scale(m[13])).add(look.scale(m[14]));
        for (int i = 0; i < 4; i++) {
            if (all[i] == null) { all[i] = new BufferBuilder(i == GLOW ? 1 << 15 : 1 << 17); }
            all[i].begin(GL11.GL_QUADS, DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP);
            all[i].setTranslation(-ox, -oy, -oz);
        }
        marks.clear();
        relief = 1;
        glow = 1 - 0.6F * Math.max(0, mc.world.getSunBrightness(t) - 0.2F) / 0.8F * (mc.world.getLightFor(net.minecraft.world.EnumSkyBlock.SKY, new BlockPos(eye)) / 15F);
    }

    /** Draws everything and leaves the state of GL as it was found. */
    void end() {
        mc.entityRenderer.enableLightmap();
        GlStateManager.disableLighting();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableTexture2D();
        GlStateManager.disableCull();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        if (!marks.isEmpty()) {
            GlStateManager.depthMask(false);
            GlStateManager.enablePolygonOffset();
            GlStateManager.doPolygonOffset(-1.5F, -3);
            for (Mark m : marks) { m.show(up); }
            GlStateManager.disablePolygonOffset();
            GlStateManager.doPolygonOffset(0, 0);
        }
        GlStateManager.depthMask(true);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        mc.getTextureManager().getTexture(TextureMap.LOCATION_BLOCKS_TEXTURE).setBlurMipmap(false, false);
        flush(BLOCKS);
        mc.getTextureManager().getTexture(TextureMap.LOCATION_BLOCKS_TEXTURE).restoreLastBlurMipmap();
        mc.getTextureManager().bindTexture(SHEET);
        flush(BODY);
        GlStateManager.depthMask(false);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.004F);
        flush(INK);
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, 1, 0);
        flush(GLOW);
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableCull();
        mc.entityRenderer.disableLightmap();
    }
    private void flush(int layer) { all[layer].setTranslation(0, 0, 0); all[layer].finishDrawing(); up.draw(all[layer]); }

    int light(double x, double y, double z) { return mc.world.getCombinedLight(new BlockPos(x, y, z), 0); }
    int light(Vec3d v) { return light(v.x, v.y, v.z); }
    /** At least so bright, for what shines a little by itself. */
    static int lift(int light, int least) { return Math.max(light >> 16, least << 4) << 16 | Math.max(light & 65535, least << 4); }

    // ---- what the next shape is covered with

    Paint skin(int cell) { float e = 0.02F / 128; u0 = cell % 8 / 8F + e; v0 = cell / 8 / 8F + e; u1 = u0 + 0.125F - 2 * e; v1 = v0 + 0.125F - 2 * e; return this; }
    /** Only these pixels of the cell. */
    Paint skin(int cell, double a, double b, double c, double d) { float x = cell % 8 * 16, y = cell / 8 * 16; u0 = (float) (x + a + 0.02) / 128; v0 = (float) (y + b + 0.02) / 128; u1 = (float) (x + c - 0.02) / 128; v1 = (float) (y + d - 0.02) / 128; return this; }
    Paint skin(TextureAtlasSprite s) { return skin(s, 0, 0, 16, 16); }
    Paint skin(TextureAtlasSprite s, double a, double b, double c, double d) { u0 = s.getInterpolatedU(a); v0 = s.getInterpolatedV(b); u1 = s.getInterpolatedU(c); v1 = s.getInterpolatedV(d); return this; }
    TextureAtlasSprite block(String name) { return mc.getTextureMapBlocks().getAtlasSprite("minecraft:blocks/" + name); }

    // ---- shapes

    private void v(BufferBuilder b, double x, double y, double z, float u, float v, int rgb, float shade, float a, int light) {
        if (b == all[GLOW]) { a *= glow; }
        b.pos(x, y, z).tex(u, v).color((int) ((rgb >> 16 & 255) * shade), (int) ((rgb >> 8 & 255) * shade), (int) ((rgb & 255) * shade), (int) (Math.max(0, Math.min(1, a)) * 255)).lightmap(light >> 16 & 65535, light & 65535).endVertex();
    }
    /** The shade the game gives to a side that looks this way. */
    private float shade(double x, double y, double z) {
        double l = x * x + y * y + z * z;
        if (l < 1e-12) { return 1; }
        float s = (float) ((x * x * 0.6 + z * z * 0.8 + y * y * (y > 0 ? 1 : 0.5)) / l);
        return 1 - (1 - s) * relief;
    }
    /** Four corners in the order of a circle. */
    void quad(int layer, Vec3d a, Vec3d b, Vec3d c, Vec3d d, int rgb, float alpha, int light) { quad(layer, a, b, c, d, rgb, rgb, alpha, alpha, light); }
    /** a and b have the first colour, c and d the second. */
    void quad(int layer, Vec3d a, Vec3d b, Vec3d c, Vec3d d, int first, int second, float a0, float a1, int light) {
        BufferBuilder q = all[layer];
        v(q, a.x, a.y, a.z, u0, v1, first, 1, a0, light); v(q, b.x, b.y, b.z, u1, v1, first, 1, a0, light); v(q, c.x, c.y, c.z, u1, v0, second, 1, a1, light); v(q, d.x, d.y, d.z, u0, v0, second, 1, a1, light);
    }
    private void side(int layer, Frame f, double[] p, int i, int j, int k, int l, int rgb, float alpha, int light, float ua, float va, float ub, float vb) {
        double nx, ny, nz, ax = p[j * 3] - p[i * 3], ay = p[j * 3 + 1] - p[i * 3 + 1], az = p[j * 3 + 2] - p[i * 3 + 2], bx = p[l * 3] - p[i * 3], by = p[l * 3 + 1] - p[i * 3 + 1], bz = p[l * 3 + 2] - p[i * 3 + 2];
        nx = ay * bz - az * by; ny = az * bx - ax * bz; nz = ax * by - ay * bx;
        float s = shade(nx, ny, nz);
        BufferBuilder q = all[layer];
        v(q, p[i * 3], p[i * 3 + 1], p[i * 3 + 2], ua, vb, rgb, s, alpha, light); v(q, p[j * 3], p[j * 3 + 1], p[j * 3 + 2], ub, vb, rgb, s, alpha, light);
        v(q, p[k * 3], p[k * 3 + 1], p[k * 3 + 2], ub, va, rgb, s, alpha, light); v(q, p[l * 3], p[l * 3 + 1], p[l * 3 + 2], ua, va, rgb, s, alpha, light);
    }
    private static void put(double[] p, int i, Frame f, double x, double y, double z) { p[i * 3] = f.px(x, y, z); p[i * 3 + 1] = f.py(x, y, z); p[i * 3 + 2] = f.pz(x, y, z); }

    void box(int layer, Frame f, double x0, double y0, double z0, double x1, double y1, double z1, int rgb, float alpha, int light) { bar(layer, f, x0, z0, x1, z1, x0, z0, x1, z1, y0, y1, rgb, alpha, light, true, true); }
    void cube(int layer, Frame f, double half, int rgb, float alpha, int light) { box(layer, f, -half, -half, -half, half, half, half, rgb, alpha, light); }
    /** Like a box along Y, whose upper end may be of another size than the lower. */
    void bar(int layer, Frame f, double x0, double z0, double x1, double z1, double X0, double Z0, double X1, double Z1, double y0, double y1, int rgb, float alpha, int light, boolean foot, boolean head) {
        double[] p = new double[24];
        put(p, 0, f, x0, y0, z0); put(p, 1, f, x1, y0, z0); put(p, 2, f, x1, y0, z1); put(p, 3, f, x0, y0, z1);
        put(p, 4, f, X0, y1, Z0); put(p, 5, f, X1, y1, Z0); put(p, 6, f, X1, y1, Z1); put(p, 7, f, X0, y1, Z1);
        side(layer, f, p, 1, 0, 4, 5, rgb, alpha, light, u0, v0, u1, v1); side(layer, f, p, 3, 2, 6, 7, rgb, alpha, light, u0, v0, u1, v1);
        side(layer, f, p, 0, 3, 7, 4, rgb, alpha, light, u0, v0, u1, v1); side(layer, f, p, 2, 1, 5, 6, rgb, alpha, light, u0, v0, u1, v1);
        if (foot) { side(layer, f, p, 0, 1, 2, 3, rgb, alpha, light, u0, v0, u1, v1); }
        if (head) { side(layer, f, p, 7, 6, 5, 4, rgb, alpha, light, u0, v0, u1, v1); }
    }
    /** A square rod from a to b. */
    void rod(int layer, Vec3d a, Vec3d b, double r0, double r1, int rgb, float alpha, int light) {
        Vec3d d = b.subtract(a);
        double l = d.lengthVector();
        if (l < 1e-4) { return; }
        bar(layer, Frame.along(a, d, 0), -r0, -r0, r0, r0, -r1, -r1, r1, r1, 0, l, rgb, alpha, light, true, true);
    }
    /** A crystal that stands on the origin and points along Y. */
    void crystal(int layer, Frame f, double r, double len, int rgb, int tip, float alpha, int light) {
        double m = len * 0.68, w = r * 0.72;
        bar(layer, f, -w, -w, w, w, -r, -r, r, r, 0, m, rgb, alpha, light, true, false);
        bar(layer, f, -r, -r, r, r, -r * 0.06, -r * 0.06, r * 0.06, r * 0.06, m, len, tip, alpha, light, false, false);
    }
    /** Pointed at both ends, its middle in the origin. */
    void gem(int layer, Frame f, double r, double len, int rgb, float alpha, int light) {
        bar(layer, f, 0, 0, 0, 0, -r, -r, r, r, -len, 0, rgb, alpha, light, false, false);
        bar(layer, f, -r, -r, r, r, 0, 0, 0, 0, 0, len, rgb, alpha, light, false, false);
    }
    /** One pixel of a thing as thick as an item: both faces and the edges that are free. */
    void pixel(Frame f, double x, double y, double z, double u, int rgb, int light, boolean l, boolean r, boolean o, boolean d) {
        double[] p = new double[24];
        put(p, 0, f, x, y, -z); put(p, 1, f, x + u, y, -z); put(p, 2, f, x + u, y, z); put(p, 3, f, x, y, z);
        put(p, 4, f, x, y + u, -z); put(p, 5, f, x + u, y + u, -z); put(p, 6, f, x + u, y + u, z); put(p, 7, f, x, y + u, z);
        side(BODY, f, p, 1, 0, 4, 5, rgb, 1, light, u0, v0, u1, v1); side(BODY, f, p, 3, 2, 6, 7, rgb, 1, light, u0, v0, u1, v1);
        if (l) { side(BODY, f, p, 0, 3, 7, 4, rgb, 1, light, u0, v0, u1, v1); }
        if (r) { side(BODY, f, p, 2, 1, 5, 6, rgb, 1, light, u0, v0, u1, v1); }
        if (d) { side(BODY, f, p, 0, 1, 2, 3, rgb, 1, light, u0, v0, u1, v1); }
        if (o) { side(BODY, f, p, 7, 6, 5, 4, rgb, 1, light, u0, v0, u1, v1); }
    }
    /** Always turned to the one who looks. */
    void sprite(int layer, Vec3d at, double size, double roll, int rgb, float alpha, int light) {
        double r = Math.toRadians(roll), s = Math.sin(r) * size, c = Math.cos(r) * size;
        Vec3d a = right.scale(c).add(over.scale(s)), b = over.scale(c).subtract(right.scale(s));
        BufferBuilder q = all[layer];
        v(q, at.x - a.x - b.x, at.y - a.y - b.y, at.z - a.z - b.z, u0, v1, rgb, 1, alpha, light); v(q, at.x + a.x - b.x, at.y + a.y - b.y, at.z + a.z - b.z, u1, v1, rgb, 1, alpha, light);
        v(q, at.x + a.x + b.x, at.y + a.y + b.y, at.z + a.z + b.z, u1, v0, rgb, 1, alpha, light); v(q, at.x - a.x + b.x, at.y - a.y + b.y, at.z - a.z + b.z, u0, v0, rgb, 1, alpha, light);
    }
    /** Flat in the XZ of a frame. */
    void plate(int layer, Frame f, double half, int rgb, float alpha, int light) { quad(layer, f.of(-half, 0, half), f.of(half, 0, half), f.of(half, 0, -half), f.of(-half, 0, -half), rgb, alpha, light); }
    /** A band along the line that shows its broad side. */
    void band(int layer, Vec3d a, Vec3d b, double w0, double w1, int c0, int c1, float a0, float a1, int light) {
        Vec3d s = b.subtract(a).crossProduct(eye.subtract(a));
        if (s.lengthSquared() < 1e-10) { return; }
        s = s.normalize();
        Vec3d p = s.scale(w0), q = s.scale(w1);
        BufferBuilder g = all[layer];
        v(g, a.x - p.x, a.y - p.y, a.z - p.z, u0, v0, c0, 1, a0, light); v(g, b.x - q.x, b.y - q.y, b.z - q.z, u1, v0, c1, 1, a1, light); v(g, b.x + q.x, b.y + q.y, b.z + q.z, u1, v1, c1, 1, a1, light); v(g, a.x + p.x, a.y + p.y, a.z + p.z, u0, v1, c0, 1, a0, light);
    }

    /** A whole block as it is in the world, its middle in the origin. */
    void model(IBlockState s, Frame f, BlockPos tint, int light, float alpha) {
        try {
            IBakedModel m = mc.getBlockRendererDispatcher().getBlockModelShapes().getModelForState(s);
            quads(m.getQuads(s, null, 0), s, f, tint, light, alpha);
            for (EnumFacing e : EnumFacing.VALUES) { quads(m.getQuads(s, e, 0), s, f, tint, light, alpha); }
        } catch (RuntimeException e) { skin(mc.getBlockRendererDispatcher().getBlockModelShapes().getTexture(s)); cube(BLOCKS, f, 0.5, 0xFFFFFF, alpha, light); }
    }
    private void quads(List<BakedQuad> l, IBlockState s, Frame f, BlockPos tint, int light, float alpha) {
        BufferBuilder b = all[BLOCKS];
        for (BakedQuad q : l) {
            int[] d = q.getVertexData();
            int n = q.getFormat().getIntegerSize(), uv = q.getFormat().getUvOffsetById(0) / 4, rgb = q.hasTintIndex() ? mc.getBlockColors().colorMultiplier(s, mc.world, tint, q.getTintIndex()) & 0xFFFFFF : 0xFFFFFF;
            double[] p = new double[12];
            for (int i = 0; i < 4; i++) { put(p, i, f, Float.intBitsToFloat(d[i * n]) - 0.5, Float.intBitsToFloat(d[i * n + 1]) - 0.5, Float.intBitsToFloat(d[i * n + 2]) - 0.5); }
            double ax = p[3] - p[0], ay = p[4] - p[1], az = p[5] - p[2], bx = p[9] - p[0], by = p[10] - p[1], bz = p[11] - p[2];
            float sh = q.shouldApplyDiffuseLighting() ? shade(ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx) : 1;
            for (int i = 0; i < 4; i++) { v(b, p[i * 3], p[i * 3 + 1], p[i * 3 + 2], Float.intBitsToFloat(d[i * n + uv]), Float.intBitsToFloat(d[i * n + uv + 1]), rgb, sh, alpha, light); }
        }
    }

    // ---- marks on the ground

    /** @param shown 0 nothing of it, 1 all; it writes itself in the order that is hidden in the picture */
    void mark(Mark m, float shown, float alpha, int light) { if (shown > 0 && alpha > 0.01F) { m.shown = Math.min(1, shown); m.alpha = alpha; m.light = light; m.ox = ox; m.oy = oy; m.oz = oz; marks.add(m); } }
}
