package noppes.npcs.rework.staffs.client;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.RenderSpecificHandEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import noppes.npcs.rework.staffs.Casts;
import noppes.npcs.rework.staffs.Spell;
import noppes.npcs.rework.staffs.Staff;
import noppes.npcs.rework.staffs.Staffs;
import noppes.npcs.rework.staffs.Wizard;
import org.lwjgl.opengl.GL11;

/** M41, the player's side: what he and others see of the staffs. The server says what happens; everything here is only looks. */
public final class StaffClient {
    static StaffClient it;
    private static final FloatBuffer M = GLAllocation.createDirectFloatBuffer(16);
    /** The stone in the head of each staff, in pixels of its picture. */
    private static final double[][] GEM = {{12, 4}, {12, 4}, {11, 5}, {12, 4}, {11, 5}, {11, 5}, {11, 5}, {13.5, 2.5}, {13, 3}, {12, 4}};
    /** How the staff is held in one's own eyes while the spell gathers, and when it leaves: right, up, back, and turns about these. */
    private static final double[][] GATHER = {{-0.10, 0.03, -0.25, -13, 0, 0}, {-0.12, 0.08, -0.28, -6, 0, -5}, {-0.04, -0.03, -0.14, -9, 0, 0}, {0.02, -0.02, -0.25, -12, 0, 0}, {-0.14, 0, -0.28, -12, 0, 0}, {-0.12, 0.05, -0.18, -36, 8, 0}, {-0.14, 0, -0.22, -14, 0, 8}, {-0.04, -0.03, -0.14, -9, 0, 0}, {-0.22, 0.03, -0.30, -10, 0, 6}, {0.10, -0.02, -0.14, -9, -18, -22}, {-0.18, 0.17, -0.34, 6, 0, 4}};
    private static final double[][] STRIKE = {{0, -0.30, -0.12, -22, 0, 0}, {0, -0.08, -0.30, -52, 0, 6}, {-0.10, 0.04, -0.34, -44, 6, 0}, {-0.16, 0.06, -0.30, -46, 0, -8}, {-0.16, 0.30, -0.06, -8, 0, 0}, {-0.12, 0.05, -0.18, -36, 8, 0}, {-0.16, 0.16, -0.10, -14, 0, 0}, {-0.12, 0.02, -0.36, -48, 6, 0}, {-0.20, -0.26, -0.10, -6, 0, 6}, {-0.62, -0.02, -0.22, -40, 30, 58}, {-0.20, -0.30, -0.16, -20, 0, 4}};

    private final Minecraft mc = Minecraft.getMinecraft();
    final Motes motes = new Motes();
    private final Paint paint = new Paint();
    private final List<Show> shows = new ArrayList<Show>();
    private final Map<EntityLivingBase, Hold> holds = new WeakHashMap<EntityLivingBase, Hold>();
    private World world;
    private float shake, handScale = 1, worldScale = 1;
    private boolean layers, drawing;
    private float[] view;

    public static void install() {
        it = new StaffClient();
        Staffs.eyes = new Staffs.Eyes() { @Override public boolean me(EntityPlayer p) { return p == Minecraft.getMinecraft().player; } };
        MinecraftForge.EVENT_BUS.register(new WizardHud());
        MinecraftForge.EVENT_BUS.register(it);
        Staffs.channel.register(it);
    }

    // ---- who holds what

    static boolean own(Entity e) { Minecraft m = Minecraft.getMinecraft(); return e == m.getRenderViewEntity() && m.gameSettings.thirdPersonView == 0; }
    /** Who has died comes back in a new body with the same number: the hold of the old one is not his. */
    Hold hold(EntityLivingBase e) { Hold h = holds.get(e); if (h == null || h.e != e) { holds.remove(e); holds.put(e, h = new Hold(e)); } return h; }
    Hold held(Entity e) { return holds.get(e); }
    void add(Show s) { shows.add(s); }
    List<Show> shows() { return shows; }

    /** The head of his staff in the world. */
    static Vec3d gem(EntityLivingBase e, float t) {
        Hold h = it.hold(e);
        Vec3d at = Show.pos(e, t);
        if (own(e) && it.paint.eye != null) {
            Vec3d eye = at.addVector(0, e.getEyeHeight(), 0);
            float[] g = h.mine == null ? new float[] {0.42F, -0.05F, -0.95F} : h.mine;
            double k = it.handScale / it.worldScale;
            return eye.add(it.paint.right.scale(g[0] * k)).add(it.paint.over.scale(g[1] * k)).add(it.paint.look.scale(-g[2]));
        }
        if (h.gem != null && System.nanoTime() - h.seen < 400000000L) { return at.add(h.gem); }
        double y = Math.toRadians(e.rotationYaw);
        return at.addVector(-Math.cos(y) * 0.4 - Math.sin(y) * 0.6, e.height * 0.95, -Math.sin(y) * 0.4 + Math.cos(y) * 0.6);
    }
    /** Where a boulder hangs; for himself where he sees it. */
    static Vec3d hang(EntityLivingBase e, float t) {
        if (!own(e)) { return Casts.overhead(e).subtract(e.getPositionVector()).add(Show.pos(e, t)); }
        Vec3d l = e.getLook(t), r = new Vec3d(-l.z, 0, l.x);
        r = r.lengthSquared() < 1e-6 ? new Vec3d(1, 0, 0) : r.normalize();
        return Show.pos(e, t).addVector(0, e.getEyeHeight(), 0).add(l.scale(2.9)).add(r.scale(1.35)).add(r.crossProduct(l).scale(1.3));
    }
    void shake(Vec3d at, double k) { Entity me = mc.getRenderViewEntity(); if (me != null) { shake = (float) Math.max(shake, k * Math.min(1, 5 / Math.max(5, me.getPositionVector().distanceTo(at)) * 1.0) * (me.getPositionVector().distanceTo(at) > 24 ? 0 : 1)); } }
    void flash(Vec3d at, double k) { motes.add(Motes.FLAT, Paint.SOFT, at).color(0xFFFFFF, 0x7FE8E4).layer(Paint.GLOW).size(1.5 * k, 0.4 * k).live(5, 0); }

    // ---- time

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END) { return; }
        if (mc.world != world) { world = mc.world; if (world == null) { Wizard.mine = new Wizard(); } shows.clear(); motes.clear(); holds.clear(); shake = 0; }
        if (world == null || mc.isGamePaused()) { return; }
        if (!layers) { layers = true; for (RenderPlayer r : mc.getRenderManager().getSkinMap().values()) { r.addLayer(new Head(r)); } Glaze.install(mc.getRenderManager()); }
        shake *= 0.78F;
        for (EntityPlayer p : world.playerEntities) { if (holds.containsKey(p) || Staff.of(p.getHeldItemMainhand()) != null || Staff.of(p.getHeldItemOffhand()) != null) { hold(p).tick(); } }
        motes.tick(world);
        for (Iterator<Show> i = shows.iterator(); i.hasNext(); ) {
            Show s = i.next();
            boolean on;
            try { on = s.tick(); } catch (RuntimeException e) { noppes.npcs.LogWriter.error("RWSTAFFS " + s.spell, e); on = false; }
            s.age++;
            if (!on) { i.remove(); }
        }
    }

    // ---- told by the server

    @SubscribeEvent public void packet(FMLNetworkEvent.ClientCustomPacketEvent ev) {
        final PacketBuffer b = new PacketBuffer(ev.getPacket().payload().copy());
        mc.addScheduledTask(new Runnable() { @Override public void run() { try { if (mc.world != null && mc.world == world) { read(b); } } catch (RuntimeException e) { noppes.npcs.LogWriter.error("RWSTAFFS packet", e); } finally { b.release(); } } });
    }
    private void read(PacketBuffer b) {
        byte what = b.readByte();
        if (what == Staffs.SELF) { WizardHud.hear(b, world.getTotalWorldTime()); return; }
        int id = b.readVarInt();
        if (what == Staffs.GATHER) { Entity e = world.getEntityByID(id); Spell g = Spell.of(b.readByte()); if (e instanceof EntityLivingBase && g != null) { Hold h = hold((EntityLivingBase) e); h.told = g; if (h.active && h.spell == g.staff()) { h.now = g; } } return; }
        if (what == Staffs.NEWS) { Entity e = world.getEntityByID(id); if (e instanceof EntityLivingBase) { News.tell((EntityLivingBase) e, b.readByte(), b.readByte()); } return; }
        if (what == Staffs.FORGED) { Entity e = world.getEntityByID(id); if (e instanceof EntityLivingBase) { Hold h = hold((EntityLivingBase) e); h.ready = b.readByte(); h.forged = 0; } return; }
        if (what == Staffs.EVENT) {
            int kind = b.readByte();
            if (id < 0) { mine(world.getEntityByID(-id), kind, b); return; }
            for (Show s : shows) { if (s.id == id) { s.event(kind, b); return; } }
            return;
        }
        if (what != Staffs.BEGIN) { return; }
        Spell k = Spell.of(b.readByte());
        Entity e = world.getEntityByID(b.readVarInt());
        Hold h = e instanceof EntityLivingBase ? hold((EntityLivingBase) e) : null;
        if (k == null) { return; }
        int ready = h == null ? 1 : h.ready;
        if (h != null) { h.loose = 0; h.thrown = k.staff(); h.cast = k; }
        Show s = Shows.of(k, id, e, b, ready);
        if (s != null) { shows.add(s); }
    }
    private void mine(Entity e, int kind, PacketBuffer b) {
        if (!(e instanceof EntityLivingBase)) { return; }
        Hold h = hold((EntityLivingBase) e);
        if (kind == Casts.SPLIT) { h.split = new int[b.readByte()]; for (int i = 0; i < h.split.length; i++) { h.split[i] = b.readVarInt(); } if (h.ray != null) { h.ray.split = h.split; } }
        else if (kind == Casts.PARRY) { h.ready = b.readByte(); h.forged = 0; shows.add(new Parry((EntityLivingBase) e, Show.read(b))); }
    }

    /** One blade turns before him so fast that nothing passes. */
    private static final class Parry extends Show {
        private final Vec3d at;
        Parry(EntityLivingBase e, Vec3d at) {
            super(0, Spell.BLADES, e);
            this.at = at;
            for (int i = 0; i < 16; i++) { mote(Motes.CUBE, 0, at).color(0xFFF6D0, 0xE07A20).size(0.02, 0.01).speed(Motes.ball(0.14)).fall(0.03, true).spin(30).live(7, 9); }
            mote(Motes.FLAT, Paint.STAR, at).size(0.5, 0.05).live(5, 0);
        }
        @Override boolean tick() { return age < 9; }
        @Override void draw(Paint p) {
            double a = age + p.t, k = clamp(a / 9);
            Vec3d out = at.subtract(mid(by, p.t)).normalize();
            Frame f = Frame.along(at, out, 0);
            Sword.draw(p, f.copy().turn(90, 0).turn(a * 78, 2).size(Metal.BLADE * (1 - k * k * 0.4)), 2, 0, 1 - soft((k - 0.6) / 0.4), Paint.FULL);
            p.skin(Paint.RING); p.plate(Paint.INK, f, 0.3 + out(k) * 0.7, 0xFFF6D8, (float) (1 - k), Paint.FULL);
        }
    }

    // ---- drawn

    private static float projection() { M.clear(); GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, M); return M.get(5); }
    private static float[] matrix() { M.clear(); GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, M); float[] f = new float[16]; for (int i = 0; i < 16; i++) { f[i] = M.get(i); } return f; }

    @SubscribeEvent public void frame(TickEvent.RenderTickEvent e) { drawing = e.phase == TickEvent.Phase.START; }

    @SubscribeEvent public void world(RenderWorldLastEvent ev) {
        Entity me = mc.getRenderViewEntity();
        if (me == null || world == null || mc.world != world) { return; }
        drawing = false;
        boolean any = !shows.isEmpty() || motes.count() > 0;
        for (Hold h : holds.values()) { any |= h.active || Staff.of(h.e.getHeldItemMainhand()) != null; }
        if (!any) { return; }
        worldScale = projection();
        float t = ev.getPartialTicks();
        paint.begin(me, t, matrix());
        for (Show s : shows) { s.solid(paint); }
        for (Iterator<Show> i = shows.iterator(); i.hasNext(); ) { Show s = i.next(); try { s.draw(paint); } catch (RuntimeException e) { noppes.npcs.LogWriter.error("RWSTAFFS " + s.spell, e); i.remove(); } }
        for (Hold h : new ArrayList<Hold>(holds.values())) { if (h.e.world == world && !h.e.isDead) { h.draw(paint); } }
        motes.draw(paint);
        paint.end();
    }

    @SubscribeEvent public void shaken(EntityViewRenderEvent.CameraSetup e) {
        if (shake < 0.01F) { return; }
        double t = System.nanoTime() * 1e-9;
        e.setPitch(e.getPitch() + (float) Math.sin(t * 67) * shake); e.setYaw(e.getYaw() + (float) Math.sin(t * 53 + 2) * shake * 0.7F); e.setRoll(e.getRoll() + (float) Math.sin(t * 41 + 1) * shake * 1.1F);
    }

    // ---- in one's own eyes

    /** @return the pose at this moment: right, up, back, and turns about these */
    static double[] pose(double[][] gather, double[][] strike, Hold h, Staff k, float t) {
        double[] a = gather[StaffThird.row(h, h.active)], b = strike[StaffThird.row(h, false)], o = new double[a.length];
        double c = h.raised(t), l = h.loose + t, s = h.thrown == k && l < 13 ? l < 2.6 ? Show.out(l / 2.6) : l < 5 ? 1 : 1 - Show.soft((l - 5) / 8) : 0, w = l < 2.6 ? 1 - s : 0;
        for (int i = 0; i < o.length; i++) { o[i] = s > 0 ? b[i] * s + a[i] * w : a[i] * c; }
        return o;
    }

    @SubscribeEvent(priority = EventPriority.HIGH) public void hand(RenderSpecificHandEvent e) {
        ItemStack s = e.getItemStack();
        Staff k = Staff.of(s);
        EntityPlayerSP p = mc.player;
        if (k == null || p == null) { return; }
        e.setCanceled(true);
        Hold h = hold(p);
        boolean right = e.getHand() == EnumHand.MAIN_HAND == (p.getPrimaryHand() == EnumHandSide.RIGHT), used = h.active && p.getActiveHand() == e.getHand();
        int i = right ? 1 : -1;
        float t = e.getPartialTicks(), sw = used ? 0 : e.getSwingProgress(), root = (float) Math.sqrt(sw);
        double[] o = used || !h.active ? pose(GATHER, STRIKE, h, k, t) : new double[6];
        double time = mc.world.getTotalWorldTime() % 100000 + t, tremble = used ? h.far(t) : 0, breath = Math.sin(time * 0.09) * 0.006;
        if (h.cast == Spell.MIRROR && h.thrown == k && h.loose + t < 9) { o[5] += 360 * Show.soft((h.loose + t) / 9); }
        GlStateManager.pushMatrix();
        GlStateManager.translate(i * (0.56 + o[0] - 0.4 * Math.sin(root * Math.PI)) + Math.sin(time * 2.9) * 0.0035 * tremble, -0.52 - e.getEquipProgress() * 0.6 + o[1] + breath + 0.2 * Math.sin(root * Math.PI * 2) + Math.sin(time * 3.7) * 0.0035 * tremble, -0.72 + o[2] - 0.2 * Math.sin(sw * Math.PI));
        GlStateManager.rotate((float) o[3], 1, 0, 0); GlStateManager.rotate((float) (i * o[4]), 0, 1, 0); GlStateManager.rotate((float) (i * -o[5]), 0, 0, 1);
        float f = (float) Math.sin(sw * sw * Math.PI), f1 = (float) Math.sin(root * Math.PI);
        GlStateManager.rotate(i * (45 - f * 20), 0, 1, 0); GlStateManager.rotate(i * f1 * -20, 0, 0, 1); GlStateManager.rotate(f1 * -80, 1, 0, 0); GlStateManager.rotate(i * -45, 0, 1, 0);
        ItemCameraTransforms.TransformType type = right ? ItemCameraTransforms.TransformType.FIRST_PERSON_RIGHT_HAND : ItemCameraTransforms.TransformType.FIRST_PERSON_LEFT_HAND;
        float[] g = head(s, k, p, type, !right);
        if (used || !h.active && e.getHand() == EnumHand.MAIN_HAND) { h.mine = g; handScale = projection(); }
        mc.getItemRenderer().renderItemSide(p, s, type, !right);
        double strong = used ? h.far(t) : h.thrown == k ? Math.max(0, 1 - (h.loose + t) / 10) : 0;
        shine(g, k.color, strong, h.flash + t, time);
        GlStateManager.popMatrix();
    }

    /** Where the head of the staff would be drawn now, as the eye sees it. */
    private float[] head(ItemStack s, Staff k, EntityLivingBase e, ItemCameraTransforms.TransformType type, boolean left) {
        GlStateManager.pushMatrix();
        IBakedModel m = mc.getRenderItem().getItemModelWithOverrides(s, e.world, e);
        ForgeHooksClient.handleCameraTransforms(m, type, left);
        float[] f = matrix();
        GlStateManager.popMatrix();
        double x = GEM[k.ordinal()][0] / 16 - 0.5, y = 0.5 - GEM[k.ordinal()][1] / 16;
        return new float[] {(float) (f[0] * x + f[4] * y + f[12]), (float) (f[1] * x + f[5] * y + f[13]), (float) (f[2] * x + f[6] * y + f[14])};
    }

    /** The stone shines; drawn over the staff in the hand. */
    private void shine(float[] g, int rgb, double strong, double flash, double time) {
        float lx = OpenGlHelper.lastBrightnessX, ly = OpenGlHelper.lastBrightnessY;
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.disableLighting(); GlStateManager.enableBlend(); GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, 1, 0); GlStateManager.depthMask(false); GlStateManager.alphaFunc(GL11.GL_GREATER, 0.004F);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
        mc.getTextureManager().bindTexture(Paint.SHEET);
        card(g, Paint.SOFT, 0.08 + 0.09 * strong, rgb, 0.16 + 0.05 * Math.sin(time * 0.12) + 0.6 * strong);
        if (strong > 0) { card(g, Paint.SOFT, 0.07 * strong, 0xFFFFFF, 0.7 * strong); }
        if (flash < 7) { card(g, Paint.STAR, 0.26 * (1 - flash / 7), 0xFFFFFF, 1); card(g, Paint.RING, 0.05 + 0.03 * flash, rgb, 1 - flash / 7); }
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lx, ly);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F); GlStateManager.depthMask(true); GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0); GlStateManager.disableBlend(); GlStateManager.enableLighting(); GlStateManager.color(1, 1, 1, 1);
        GlStateManager.popMatrix();
    }
    private static void card(float[] g, int cell, double s, int rgb, double a) {
        float u = cell % 8 / 8F, v = cell / 8 / 8F, r = (rgb >> 16 & 255) / 255F, n = (rgb >> 8 & 255) / 255F, l = (rgb & 255) / 255F, o = (float) Math.max(0, Math.min(1, a)), z = g[2] + 0.06F;
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        b.pos(g[0] - s, g[1] - s, z).tex(u, v + 0.125).color(r, n, l, o).endVertex(); b.pos(g[0] + s, g[1] - s, z).tex(u + 0.125, v + 0.125).color(r, n, l, o).endVertex();
        b.pos(g[0] + s, g[1] + s, z).tex(u + 0.125, v).color(r, n, l, o).endVertex(); b.pos(g[0] - s, g[1] + s, z).tex(u, v).color(r, n, l, o).endVertex();
        Tessellator.getInstance().draw();
    }

    // ---- as others see him

    /** Whom the stars hide, nobody draws. */
    @SubscribeEvent(priority = EventPriority.HIGHEST) public void veiled(RenderPlayerEvent.Pre e) { if (drawing && MoonShow.Veil.ON.containsKey(e.getEntityPlayer())) { e.setCanceled(true); } }
    @SubscribeEvent(priority = EventPriority.LOWEST) public void player(RenderPlayerEvent.Pre e) { view = drawing && (Staff.of(e.getEntityPlayer().getHeldItemMainhand()) != null || Staff.of(e.getEntityPlayer().getHeldItemOffhand()) != null) ? matrix() : null; }

    /** Draws nothing: it only looks where the head of the staff is while the body is drawn. */
    private final class Head implements LayerRenderer<AbstractClientPlayer> {
        private final RenderPlayer of;
        Head(RenderPlayer r) { of = r; }
        @Override public void doRenderLayer(AbstractClientPlayer e, float limb, float amount, float t, float age, float yaw, float pitch, float scale) {
            if (view == null || !drawing) { return; }
            EnumHand hand = e.isHandActive() && Staff.of(e.getActiveItemStack()) != null ? e.getActiveHand() : Staff.of(e.getHeldItemMainhand()) != null ? EnumHand.MAIN_HAND : EnumHand.OFF_HAND;
            ItemStack s = e.getHeldItem(hand);
            Staff k = Staff.of(s);
            if (k == null) { return; }
            boolean left = hand == EnumHand.MAIN_HAND == (e.getPrimaryHand() == EnumHandSide.LEFT);
            GlStateManager.pushMatrix();
            if (e.isSneaking()) { GlStateManager.translate(0, 0.2F, 0); }
            ((ModelBiped) of.getMainModel()).postRenderArm(0.0625F, left ? EnumHandSide.LEFT : EnumHandSide.RIGHT);
            GlStateManager.rotate(-90, 1, 0, 0); GlStateManager.rotate(180, 0, 1, 0);
            GlStateManager.translate((left ? -1 : 1) / 16F, 0.125F, -0.625F);
            float[] g = head(s, k, e, left ? ItemCameraTransforms.TransformType.THIRD_PERSON_LEFT_HAND : ItemCameraTransforms.TransformType.THIRD_PERSON_RIGHT_HAND, left);
            GlStateManager.popMatrix();
            // Back out of the eye into the world.
            double x = g[0] - view[12], y = g[1] - view[13], z = g[2] - view[14];
            Vec3d v = new Vec3d(view[0] * x + view[1] * y + view[2] * z, view[4] * x + view[5] * y + view[6] * z, view[8] * x + view[9] * y + view[10] * z).addVector(mc.getRenderManager().viewerPosX, mc.getRenderManager().viewerPosY, mc.getRenderManager().viewerPosZ);
            Hold h = hold(e);
            h.gem = v.subtract(Show.pos(e, t));
            h.seen = System.nanoTime();
        }
        @Override public boolean shouldCombineTextures() { return false; }
    }

    // ---- the rest

    /** Who gathers a spell walks slowly, but he walks: three fifths instead of one. */
    @SubscribeEvent public void walks(InputUpdateEvent e) {
        EntityPlayer p = e.getEntityPlayer();
        if (p.isHandActive() && !p.isRiding() && Staff.of(p.getActiveItemStack()) != null) { e.getMovementInput().moveForward *= 3; e.getMovementInput().moveStrafe *= 3; }
    }

    @SubscribeEvent public void words(ItemTooltipEvent e) {
        Staff k = Staff.of(e.getItemStack());
        if (k == null) { return; }
        List<String> l = WizardHud.words(k, e.getItemStack());
        e.getToolTip().addAll(Math.min(1, e.getToolTip().size()), l);
    }
    @SubscribeEvent public void textures(TextureStitchEvent.Post e) { Sword.forget(); }

    /** For the scripted player of the tests: "pick 3", "left", "right", "book", "heart" (a click on it), "take"; says what the wizard has then. */
    public static String test(String a) {
        Staff k = Staff.of(WizardHud.staff());
        if (a.startsWith("pick ") && k != null) { WizardHud.pick(k, Integer.parseInt(a.substring(5)) - 1); }
        else if (a.equals("left")) { WizardHud.press(-1); } else if (a.equals("right")) { WizardHud.press(1); } else if (a.equals("book")) { WizardHud.press(2); }
        else if (a.equals("heart")) { it.mc.displayGuiScreen(new GuiWizard(it.mc.currentScreen)); } else if (a.equals("take")) { WizardHud.take(); }
        Wizard z = Wizard.mine;
        return "wizard heart " + z.heart + " level " + z.level + " xp " + z.xp + " mana " + z.mana + "/" + z.most() + (k == null ? "" : " spell " + z.chosen(k));
    }
    /** For the scripted player of the tests. */
    public static String state() {
        StringBuilder s = new StringBuilder("shows");
        for (Show k : it.shows) { s.append(' ').append(k.spell).append(':').append(k.age); }
        return s.append(" motes ").append(it.motes.count()).toString();
    }
}
