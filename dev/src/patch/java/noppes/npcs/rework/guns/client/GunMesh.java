package noppes.npcs.rework.guns.client;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** A model written by tools/orozje: named parts, four corners a face, one texture. */
final class GunMesh {
    private static final Map<String, GunMesh> ALL = new HashMap<String, GunMesh>();

    final ResourceLocation texture;
    /** For every face the normal and four times x, y, z (forward is -z), u, v. */
    final Map<String, float[][]> parts = new LinkedHashMap<String, float[][]>();
    private Map<String, Integer> lists;

    static GunMesh of(String id) { GunMesh m = ALL.get(id); if (m == null) { ALL.put(id, m = new GunMesh(id)); } return m; }

    private GunMesh(String id) {
        texture = new ResourceLocation("rwguns", "textures/guns/" + id + ".png");
        try (InputStream raw = GunMesh.class.getResourceAsStream("/assets/rwguns/meshes/" + id + ".mesh"); DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(raw))) {
            if (in.readInt() != 0x52574731) { throw new IOException("not a mesh"); }
            for (int n = in.readByte(); n > 0; n--) {
                byte[] name = new byte[in.readByte()];
                in.readFully(name);
                float[][] q = new float[in.readUnsignedShort()][23];
                for (float[] f : q) {
                    f[0] = in.readByte() / 127F; f[1] = in.readByte() / 127F; f[2] = -in.readByte() / 127F;
                    for (int c = 0; c < 4; c++) { int o = 3 + c * 5; f[o] = in.readShort() / 256F; f[o + 1] = in.readShort() / 256F; f[o + 2] = -in.readShort() / 256F; f[o + 3] = in.readUnsignedShort() / 65535F; f[o + 4] = in.readUnsignedShort() / 65535F; }
                }
                parts.put(new String(name, "US-ASCII"), q);
            }
        } catch (IOException e) { throw new IllegalStateException("rwguns mesh " + id, e); }
    }

    private void compile() {
        lists = new HashMap<String, Integer>();
        for (Map.Entry<String, float[][]> p : parts.entrySet()) {
            int l = GLAllocation.generateDisplayLists(1);
            GlStateManager.glNewList(l, GL11.GL_COMPILE);
            BufferBuilder b = Tessellator.getInstance().getBuffer();
            b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_NORMAL);
            for (float[] f : p.getValue()) { for (int c = 0; c < 4; c++) { int o = 3 + c * 5; b.pos(f[o], f[o + 1], f[o + 2]).tex(f[o + 3], f[o + 4]).normal(f[0], f[1], f[2]).endVertex(); } }
            Tessellator.getInstance().draw();
            GlStateManager.glEndList();
            lists.put(p.getKey(), l);
        }
    }

    /** Every part where it is; a part whose place is null is not there. Glass comes last and lets the world through. */
    void draw(Map<String, float[]> at, float glass) {
        if (lists == null) { compile(); }
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        for (Map.Entry<String, Integer> p : lists.entrySet()) { if (!p.getKey().equals("lens")) { part(p.getKey(), p.getValue(), at); } }
        Integer l = lists.get("lens");
        if (l != null) {
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GlStateManager.disableAlpha();
            GlStateManager.color(1, 1, 1, glass);
            part("lens", l, at);
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.enableAlpha();
        }
    }
    private static void part(String n, int list, Map<String, float[]> at) {
        if (at != null && at.containsKey(n)) {
            float[] m = at.get(n);
            if (m == null) { return; }
            GlStateManager.pushMatrix(); Mat.gl(m); GlStateManager.callList(list); GlStateManager.popMatrix();
        } else { GlStateManager.callList(list); }
    }
}
