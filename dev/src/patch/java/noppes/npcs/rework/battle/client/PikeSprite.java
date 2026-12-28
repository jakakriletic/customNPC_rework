package noppes.npcs.rework.battle.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.battle.Shafted;
import org.lwjgl.opengl.GL11;

/**
 * M31: the picture of a pike item (LOTR, Spartan Weaponry, Epic Knights or any mod) as long as the pike of a block. Items are drawn from the lower
 * left to the upper right corner; that line becomes the shaft. Two display lists for an item: raised pixels for near ones, two crossed pictures for far ones.
 */
public final class PikeSprite {
    private static final double R2 = Math.sqrt(2);
    private static final Map<Item, PikeSprite> ALL = new HashMap<Item, PikeSprite>();
    private static List<ItemStack> looks;

    private IBakedModel model;
    private int near = -1, far = -1;

    /** All pikes of the installed mods, the LOTR ones first. */
    public static List<ItemStack> looks() {
        if (looks == null) {
            List<ItemStack> l = new ArrayList<ItemStack>();
            for (Item i : Item.REGISTRY) { ResourceLocation id = i.getRegistryName(); if (id != null && Shafted.pike(id.getResourcePath())) { l.add(new ItemStack(i)); } }
            l.sort((a, b) -> rank(a) != rank(b) ? rank(a) - rank(b) : a.getItem().getRegistryName().toString().compareTo(b.getItem().getRegistryName().toString()));
            looks = l;
        }
        return looks;
    }
    private static int rank(ItemStack s) { String n = s.getItem().getRegistryName().toString(); return n.startsWith("customnpcs:lotr/") ? 0 : n.startsWith("spartan") ? 1 : 2; }

    /** The item somebody chose for his pike; EMPTY = the pike of his army ({@link noppes.npcs.rework.battle.PikeStyle}). */
    public static ItemStack look(EntityNPCInterface n) { return item(n.rwPikeLook); }
    public static ItemStack item(String look) {
        if (look.isEmpty() || look.startsWith(noppes.npcs.rework.battle.PikeStyle.MOD)) { return ItemStack.EMPTY; }
        Item i = Item.getByNameOrId(look);
        return i == null ? ItemStack.EMPTY : new ItemStack(i);
    }

    /** Null when the item has no picture of its own (a model made of boxes by code). */
    static PikeSprite of(ItemStack s) {
        if (s.isEmpty()) { return null; }
        IBakedModel m = Minecraft.getMinecraft().getRenderItem().getItemModelWithOverrides(s, null, null);
        PikeSprite p = ALL.get(s.getItem());
        if (p == null) { ALL.put(s.getItem(), p = new PikeSprite()); }
        // Another model means that the resources were loaded again: the pictures lie elsewhere now.
        if (p.model != m) { p.model = m; p.build(s); }
        return p.near < 0 ? null : p;
    }

    private void build(ItemStack stack) {
        if (near >= 0) { GLAllocation.deleteDisplayLists(near); GLAllocation.deleteDisplayLists(far); near = far = -1; }
        List<BakedQuad> quads = quads(model, true);
        if (quads.isEmpty()) { quads = quads(model, false); }
        if (quads.isEmpty()) { return; }
        // How long the drawn thing is: the edges of its pixels tell, the front is the whole square.
        double lo = 9, hi = -9, sum = 0; int n = 0;
        for (int pass = 0; pass < 2; pass++) {
            for (BakedQuad q : quads) {
                if (flat(q)) { continue; }
                for (int v = 0; v < 4; v++) {
                    double x = at(q, v, 0), y = at(q, v, 1), l = (x + y) / R2;
                    if (pass == 0) { lo = Math.min(lo, l); hi = Math.max(hi, l); }
                    else if (l > lo + (hi - lo) * 0.15 && l < lo + (hi - lo) * 0.55) { sum += (y - x) / R2; n++; }
                }
            }
        }
        if (hi - lo < 0.2) { lo = 0; hi = R2; }
        double k = (Pikes.BACK + Pikes.TIP) / (hi - lo), mid = n == 0 ? 0 : sum / n;
        int pixels = quads.get(0).getSprite() == null ? 16 : quads.get(0).getSprite().getIconWidth();
        double wide = k * (pixels >= 32 ? 0.85 : 0.5), thick = k * 0.36;
        near = GLAllocation.generateDisplayLists(1); far = GLAllocation.generateDisplayLists(1);
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        for (int list = 0; list < 2; list++) {
            GlStateManager.glNewList(list == 0 ? near : far, GL11.GL_COMPILE);
            b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
            for (BakedQuad q : quads) {
                boolean front = flat(q);
                if (list == 1 && q.getFace() != EnumFacing.SOUTH) { continue; }
                EnumFacing f = q.getFace();
                float light = front ? 0.86f : f == EnumFacing.UP || f == EnumFacing.WEST ? 1 : 0.62f;
                for (int turn = 0; turn <= list; turn++) {
                    for (int v = 0; v < 4; v++) {
                        double x = at(q, v, 0), y = at(q, v, 1), z = at(q, v, 2) - 0.5, c = ((y - x) / R2 - mid) * wide;
                        int uv = q.getFormat().getUvOffsetById(0) / 4 + v * q.getFormat().getIntegerSize();
                        float shade = turn == 1 ? 0.95f : light;
                        b.pos(((x + y) / R2 - lo) * k - Pikes.BACK, turn == 1 ? 0 : c, turn == 1 ? c : list == 1 ? 0 : z * thick)
                                .tex(Float.intBitsToFloat(q.getVertexData()[uv]), Float.intBitsToFloat(q.getVertexData()[uv + 1])).color(shade, shade, shade, 1).endVertex();
                    }
                }
            }
            Tessellator.getInstance().draw();
            GlStateManager.glEndList();
        }
    }
    private static boolean flat(BakedQuad q) { return q.getFace() == EnumFacing.SOUTH || q.getFace() == EnumFacing.NORTH; }
    private static double at(BakedQuad q, int v, int c) { return Float.intBitsToFloat(q.getVertexData()[v * q.getFormat().getIntegerSize() + c]); }

    private static List<BakedQuad> quads(IBakedModel m, boolean hand) {
        // In the hand many mods have a larger picture than in the inventory.
        if (hand) { m = m.handlePerspective(ItemCameraTransforms.TransformType.THIRD_PERSON_RIGHT_HAND).getLeft(); }
        List<BakedQuad> l = new ArrayList<BakedQuad>();
        if (m == null || m.isBuiltInRenderer()) { return l; }
        l.addAll(m.getQuads(null, null, 0));
        for (EnumFacing f : EnumFacing.VALUES) { l.addAll(m.getQuads(null, f, 0)); }
        return l;
    }

    void draw(boolean close) { GlStateManager.callList(close ? near : far); }
}
