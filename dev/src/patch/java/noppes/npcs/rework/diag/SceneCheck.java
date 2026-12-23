package noppes.npcs.rework.diag;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.corpse.EntityRwCorpse;
import noppes.npcs.rework.render.scene.NpcScene;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/**
 * M17: the same NPCs drawn by the original renderer (A), by the NPC scene (B) and again by the original (A2)
 * into one framebuffer of the window size; colour and depth of every pixel are compared. Runs without names, with
 * names, with every NPC hurt (red tint), then for single NPCs.
 *
 * <p>The CPU and the driver round matrices differently in the last bit, so a pixel exactly on the border of two
 * texels may take the other one. The yardstick for that is the original renderer itself with the army moved by one
 * or two hundredths of a millimetre ({@link #noise}): the scene may differ from the original by no more than that. A
 * control moved by two centimetres must be rejected.
 *
 * <p>Titles are left out of the strict comparison: the original draws them without writing depth, so any NPC
 * drawn later erases them even when it stands behind. The scene draws names last and titles stay; their pixels
 * are only counted ({@link #titles}).
 */
@SideOnly(Side.CLIENT)
public final class SceneCheck {
    private static final float NOISE = 1.0e-5f;

    public int npcs, singles, singlesEqual, glError = -1;
    public NpcBatchCheck.Cmp plain, names, bubbles, titles, hurt, noise, control;
    public String noises = "", worst = "", images = "", error = "";
    public long captured, live;
    /** Ground pixels darkened by shadows in the first series. */
    public int shadows;
    /** Somebody carries enchanted gear. */
    public boolean glint;
    private int shadowed;
    private int width;
    private static float shift;

    public boolean ok() {
        return this.error.isEmpty() && this.npcs > 0 && this.equal(this.plain) && this.equal(this.hurt)
                && this.equalText(this.names) && this.equalText(this.bubbles)
                && this.singlesEqual == this.singles && this.captured > 0 && this.control != null && !this.equal(this.control)
                && this.glError == 0;
    }

    /** No more different pixels than the original has against itself after such a move. */
    boolean equal(NpcBatchCheck.Cmp c) {
        return equal(c, this.noise, this.glint);
    }

    /**
     * Labels blend, and GlStateManager.blendFunc does not note that it changes the alpha factors too: the next
     * tryBlendFuncSeparate may be skipped, so the framebuffer alpha under a label depends on what was drawn before it
     * in the original as well. The screen copy ignores that alpha; colours, mask and depth still have to agree.
     */
    private boolean equalText(NpcBatchCheck.Cmp c) {
        if (c == null) {
            return false;
        }
        long alpha = c.alphaDiff;
        c.alphaDiff = 0;
        boolean ok = this.equal(c);
        c.alphaDiff = alpha;
        return ok;
    }

    /**
     * The glint adds two layers, and the driver cuts off each sum for the fixed-function draw but rounds it for a
     * program: up to one step of 255 per layer everywhere on enchanted gear. There the limit is 8 steps, not 2, and the
     * framebuffer alpha does not count, for the reason given at {@link #equalText}.
     */
    static boolean equal(NpcBatchCheck.Cmp c, NpcBatchCheck.Cmp noise, boolean glint) {
        if (c == null || c.union == 0 || noise == null || noise.union == 0) {
            return false;
        }
        long allowed = Math.max(3, (glint ? noise.over8 : noise.union - noise.within2) * c.union / noise.union);
        return (glint ? c.over8 : c.union - c.within2) <= allowed && c.maskDiff <= 3 && (glint || c.alphaDiff <= 3) && c.depthOver <= allowed
                && c.outsideDiff == 0 && c.repeatDiff <= 0;
    }

    public static SceneCheck run(Minecraft mc, float pt, String imageBase) {
        SceneCheck r = new SceneCheck();
        int scene = CustomNpcs.RwNpcScene, batch = CustomNpcs.RwNpcInstancing, far = CustomNpcs.RwFarView;
        boolean gui = mc.gameSettings.hideGUI;
        List<Entity> list = new ArrayList<Entity>();
        List<EntityCustomNpc> blinked = new ArrayList<EntityCustomNpc>();
        List<Long> blinks = new ArrayList<Long>();
        List<String> titles = new ArrayList<String>();
        List<noppes.npcs.IChatMessages> spoken = new ArrayList<noppes.npcs.IChatMessages>();
        Framebuffer fb = null;
        try {
            if (!OpenGlHelper.isFramebufferEnabled()) {
                r.error = "framebuffer ni na voljo";
                return r;
            }
            for (Entity e : mc.world.loadedEntityList) {
                if ((e instanceof EntityNPCInterface || e instanceof EntityRwCorpse) && !e.isDead) {
                    list.add(e);
                    for (net.minecraft.item.ItemStack s : e.getEquipmentAndArmor()) {
                        r.glint |= s.hasEffect();
                    }
                    if (e instanceof EntityCustomNpc) {
                        blinked.add((EntityCustomNpc) e);
                        blinks.add(((EntityCustomNpc) e).modelData.eyes.blinkStart);
                        ((EntityCustomNpc) e).modelData.eyes.blinkStart = 0L;
                    }
                }
            }
            r.npcs = list.size();
            CustomNpcs.RwNpcInstancing = 0;
            CustomNpcs.RwFarView = 0;
            r.width = mc.displayWidth;
            int n = mc.displayWidth * mc.displayHeight;
            fb = new Framebuffer(mc.displayWidth, mc.displayHeight, true);
            // Not black: shadows only darken.
            fb.setFramebufferColor(0.6f, 0.7f, 0.8f, 0.0f);
            Buffers b = new Buffers(n);
            for (int i = 0; i < 16 && GL11.glGetError() != GL11.GL_NO_ERROR; i++) { }
            // Lazy lists, meshes and text outside the compared passes.
            mc.gameSettings.hideGUI = false;
            for (int i = 0; i < 3; i++) {
                pass(mc, fb, list, pt, 1, null, null);
                pass(mc, fb, list, pt, 0, null, null);
            }
            mc.gameSettings.hideGUI = true;
            long c0 = NpcScene.npcs, l0 = NpcScene.unitsLive;
            r.plain = r.series(mc, fb, list, pt, b, imageBase, "brez-imen");
            r.shadows = r.shadowed;
            r.captured = NpcScene.npcs - c0;
            r.live = NpcScene.unitsLive - l0;
            NpcScene.testShift = 0.02f;
            pass(mc, fb, list, pt, 1, b.cc, b.dc);
            NpcScene.testShift = 0.0f;
            r.control = NpcBatchCheck.compare(b.ca, b.da, b.cc, b.dc, n);
            r.noise = r.noise(mc, fb, list, pt, b);
            mc.gameSettings.hideGUI = false;
            r.titles = r.series(mc, fb, list, pt, b, imageBase, "z-nazivi");
            for (EntityCustomNpc e : blinked) {
                titles.add(e.display.getTitle());
                e.display.setTitle("");
            }
            r.names = r.series(mc, fb, list, pt, b, imageBase, "z-imeni");
            // Speech bubbles are translucent and wait for the end of the scene: one alone, nothing behind it.
            for (EntityCustomNpc e : blinked) {
                spoken.add(e.messages);
            }
            if (!blinked.isEmpty()) {
                EntityCustomNpc e = blinked.get(blinked.size() / 2);
                e.messages = new noppes.npcs.client.RenderChatMessages();
                e.messages.addMessage("Kdo gre tam?", e);
                List<Entity> speaker = new ArrayList<Entity>(1);
                speaker.add(e);
                r.bubbles = r.series(mc, fb, speaker, pt, b, imageBase, "oblacek");
                e.messages = spoken.get(blinked.size() / 2);
            }
            mc.gameSettings.hideGUI = true;
            for (Entity e : list) {
                if (e instanceof EntityNPCInterface) { ((EntityNPCInterface) e).hurtTime = 5; }
            }
            r.hurt = r.series(mc, fb, list, pt, b, imageBase, "ranjeni");
            for (Entity e : list) {
                if (e instanceof EntityNPCInterface) { ((EntityNPCInterface) e).hurtTime = 0; }
            }
            List<Entity> one = new ArrayList<Entity>(1);
            one.add(null);
            long worstOver = -1;
            for (int i = 0; i < list.size() && r.singles < 24; i += Math.max(1, list.size() / 24)) {
                one.set(0, list.get(i));
                NpcBatchCheck.Cmp c = r.series(mc, fb, one, pt, b, "", "");
                if (c.union == 0) { continue; }
                r.singles++;
                // Few pixels: the noise of this very NPC counts, or that of the army where it is larger.
                String all = r.noises;
                NpcBatchCheck.Cmp own = r.noise(mc, fb, one, pt, b);
                r.noises = all;
                if (r.equal(c) || equal(c, own, r.glint)) {
                    r.singlesEqual++;
                } else if (r.singlesEqual == r.singles - 1) {
                    r.series(mc, fb, one, pt, b, imageBase, "posamezen");
                    r.worst = "prvi razlicen " + list.get(i).getEntityId() + ": " + c + " sum " + own;
                    worstOver = Long.MAX_VALUE;
                }
                long over = c.maskDiff + c.over8 + c.depthOver;
                if (over > worstOver) {
                    worstOver = over;
                    r.worst = list.get(i).getEntityId() + ": " + c;
                }
            }
            r.glError = GL11.glGetError();
        } catch (Exception e) {
            e.printStackTrace();
            r.error = String.valueOf(e);
        } finally {
            NpcScene.testShift = shift = 0.0f;
            for (int i = 0; i < titles.size(); i++) {
                blinked.get(i).display.setTitle(titles.get(i));
            }
            for (int i = 0; i < spoken.size(); i++) {
                blinked.get(i).messages = spoken.get(i);
            }
            CustomNpcs.RwNpcScene = scene;
            CustomNpcs.RwNpcInstancing = batch;
            CustomNpcs.RwFarView = far;
            mc.gameSettings.hideGUI = gui;
            for (int i = 0; i < blinked.size(); i++) {
                blinked.get(i).modelData.eyes.blinkStart = blinks.get(i);
            }
            mc.getFramebuffer().bindFramebuffer(true);
            if (fb != null) {
                fb.deleteFramebuffer();
            }
        }
        return r;
    }

    private static final class Buffers {
        final ByteBuffer ca, cb, cc;
        final FloatBuffer da, db, dc;
        final int n;

        Buffers(int n) {
            this.n = n;
            this.ca = BufferUtils.createByteBuffer(4 * n);
            this.cb = BufferUtils.createByteBuffer(4 * n);
            this.cc = BufferUtils.createByteBuffer(4 * n);
            this.da = BufferUtils.createFloatBuffer(n);
            this.db = BufferUtils.createFloatBuffer(n);
            this.dc = BufferUtils.createFloatBuffer(n);
        }
    }

    /** The original against itself, moved in four directions: one of them may happen to round like the original position. */
    private NpcBatchCheck.Cmp noise(Minecraft mc, Framebuffer fb, List<Entity> list, float pt, Buffers b) {
        NpcBatchCheck.Cmp worst = null;
        this.noises = "";
        for (int i = 0; i < 4; i++) {
            shift = i % 2 == 0 ? NOISE * (1 + i / 2) : -NOISE * (1 + i / 2);
            pass(mc, fb, list, pt, 0, b.cc, b.dc);
            NpcBatchCheck.Cmp c = NpcBatchCheck.compare(b.ca, b.da, b.cc, b.dc, b.n);
            this.noises += " " + (c.union - c.within2);
            if (worst == null || c.within2 < worst.within2) {
                worst = c;
            }
        }
        shift = 0.0f;
        return worst;
    }

    private NpcBatchCheck.Cmp series(Minecraft mc, Framebuffer fb, List<Entity> list, float pt, Buffers b, String base, String name) {
        pass(mc, fb, list, pt, 0, b.ca, b.da);
        pass(mc, fb, list, pt, 1, b.cb, b.db);
        pass(mc, fb, list, pt, 0, b.cc, b.dc);
        NpcBatchCheck.Cmp c = NpcBatchCheck.compare(b.ca, b.da, b.cb, b.db, b.n);
        // Outside the NPCs only shadows change the picture. Blended in another order they may round by a step or
        // two and leave another framebuffer alpha, which nobody sees.
        c.outsideDiff = 0;
        this.shadowed = 0;
        for (int i = 0; i < b.n; i++) {
            if (b.da.get(i) >= 1.0f && b.db.get(i) >= 1.0f) {
                int d = 0, dark = 0;
                for (int k = 0; k < 3; k++) {
                    d = Math.max(d, Math.abs((b.ca.get(4 * i + k) & 255) - (b.cb.get(4 * i + k) & 255)));
                    dark = Math.max(dark, Math.abs((b.ca.get(4 * i + k) & 255) - (b.ca.get(k) & 255)));
                }
                c.outsideDiff += d > 2 ? 1 : 0;
                this.shadowed += dark > 2 ? 1 : 0;
            }
        }
        // Alpha of the framebuffer: a step of rounding (0.3 is 76 or 77) is no difference.
        c.alphaDiff = 0;
        for (int i = 0; i < b.n; i++) {
            if (b.da.get(i) < 1.0f && b.db.get(i) < 1.0f
                    && Math.abs((b.ca.get(4 * i + 3) & 255) - (b.cb.get(4 * i + 3) & 255)) > 2) {
                c.alphaDiff++;
            }
        }
        long repeat = 0;
        for (int i = 0; i < b.n; i++) {
            if (b.ca.getInt(4 * i) != b.cc.getInt(4 * i) || Float.floatToRawIntBits(b.da.get(i)) != Float.floatToRawIntBits(b.dc.get(i))) {
                repeat++;
            }
        }
        c.repeatDiff = repeat;
        if (!base.isEmpty()) {
            int h = b.n / this.width;
            this.images += (this.images.isEmpty() ? "" : ",") + NpcBatchCheck.png(b.ca, this.width, h, base + "-" + name + "-A.png", null)
                    + "," + NpcBatchCheck.png(b.cb, this.width, h, base + "-" + name + "-B.png", null)
                    + "," + NpcBatchCheck.png(b.ca, this.width, h, base + "-" + name + "-razlika.png", b.cb);
        }
        return c;
    }

    private static void pass(Minecraft mc, Framebuffer fb, List<Entity> list, float pt, int mode, ByteBuffer color, FloatBuffer depth) {
        CustomNpcs.RwNpcScene = mode;
        fb.framebufferClear();
        fb.bindFramebuffer(true);
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        RenderHelper.enableStandardItemLighting();
        mc.entityRenderer.enableLightmap();
        if (mode == 1) {
            NpcScene.open();
        }
        if (shift != 0.0f) {
            // Added to the camera translation the way NpcScene adds testShift.
            java.nio.FloatBuffer m = BufferUtils.createFloatBuffer(16);
            GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, m);
            for (int i = 12; i < 15; i++) {
                m.put(i, m.get(i) + shift);
            }
            GL11.glPushMatrix();
            GL11.glLoadMatrix(m);
        }
        for (Entity e : list) {
            mc.getRenderManager().renderEntityStatic(e, pt, false);
        }
        if (mode == 1) {
            NpcScene.flush();
        }
        if (shift != 0.0f) {
            GL11.glPopMatrix();
        }
        mc.entityRenderer.disableLightmap();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        if (color != null) {
            color.clear();
            depth.clear();
            GL11.glReadPixels(0, 0, fb.framebufferWidth, fb.framebufferHeight, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, color);
            GL11.glReadPixels(0, 0, fb.framebufferWidth, fb.framebufferHeight, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, depth);
        }
    }
}
