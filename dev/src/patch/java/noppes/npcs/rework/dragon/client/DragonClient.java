package noppes.npcs.rework.dragon.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import noppes.npcs.rework.dragon.DragonNet;
import noppes.npcs.rework.dragon.EntityIceDragon;
import org.lwjgl.opengl.GL11;

/** What is seen of the cold: the stream of his breath, crystals that grow where it strikes, rime on the ground, men in ice. Each kind is one draw. */
@SideOnly(Side.CLIENT)
public final class DragonClient {
    private static final ResourceLocation FROST = new ResourceLocation("rwdragon", "textures/frost.png");
    private static final int MOST = 3600;
    private static final Random RND = new Random();

    private static final class Puff { double x, y, z, px, py, pz, vx, vy, vz; float from, to, spin, turn, alpha; int age, life, kind; boolean light; int color; }
    private static final class Spike { double x, y, z; float high, wide, yaw, lean; int age, life; }
    private static final class Rime { double x, y, z; float size, turn; int age, life; }
    private static final List<Puff> PUFFS = new ArrayList<Puff>();
    private static final List<Spike> SPIKES = new ArrayList<Spike>();
    private static final List<Rime> RIMES = new ArrayList<Rime>();
    private static final Map<Integer, Integer> ICE = new HashMap<Integer, Integer>();
    private static World world;
    private static int view = -1;
    private static float shake;

    private DragonClient() { }

    public static void install() {
        MinecraftForge.EVENT_BUS.register(new DragonClient());
        DragonNet.client = new DragonNet.Ear() {
            @Override public void hear(final PacketBuffer b) { Minecraft.getMinecraft().addScheduledTask(new Runnable() { @Override public void run() { try { take(b); } finally { b.release(); } } }); }
        };
    }

    private static void take(PacketBuffer b) {
        World w = Minecraft.getMinecraft().world;
        if (w == null) { return; }
        switch (b.readByte()) {
            case DragonNet.FROZEN: {
                int id = b.readVarInt(), t = b.readShort();
                Entity e = w.getEntityByID(id);
                if (t > 0) { ICE.put(id, t); }
                else { ICE.remove(id); if (e != null && t < 0) { shatter(e); } }
                break;
            }
            case DragonNet.SPIKES: { double x = b.readFloat(), y = b.readFloat(), z = b.readFloat(); float r = b.readFloat(); int n = b.readByte(); for (int i = 0; i < n; i++) { spike(w, x, y, z, r, 1); } break; }
            case DragonNet.BURST: { double x = b.readFloat(), y = b.readFloat(), z = b.readFloat(); burst(w, x, y, z, b.readFloat()); break; }
            case DragonNet.HELD: { int d = b.readVarInt(), e = b.readVarInt(); if (e == 0) { DragonNet.HOLDS.remove(d); } else { DragonNet.HOLDS.put(d, e - 1); } break; }
            default:
        }
    }

    // ---- making it

    private static Puff puff(double x, double y, double z, double vx, double vy, double vz, float from, float to, int life, int kind, boolean light, int color, float alpha) {
        Puff p = new Puff();
        p.x = p.px = x; p.y = p.py = y; p.z = p.pz = z; p.vx = vx; p.vy = vy; p.vz = vz; p.from = from; p.to = to; p.life = life; p.kind = kind; p.light = light; p.color = color; p.alpha = alpha;
        p.turn = RND.nextFloat() * 6.28F; p.spin = (RND.nextFloat() - .5F) * .16F;
        if (PUFFS.size() < MOST) { PUFFS.add(p); }
        return p;
    }
    private static double g() { return RND.nextGaussian(); }

    /** One tick of the stream, out of his mouth to where he looks. */
    static void breath(EntityIceDragon d) {
        Vec3d a = d.aim();
        float big = (float) Math.min(1.2, .25 + .75 * d.size()); int n = d.lesser() ? 13 : 30;
        for (int i = 0; i < n; i++) {
            float t = i / (float) n;
            Vec3d m = DragonLook.mouth(d, t), v = a.subtract(m);
            double far = Math.max(4, v.lengthVector()), k = 1.35 / far, s = .055;
            boolean core = i % 2 != 0;
            // Each a little further on its way than the next: a stream, not a row of clouds.
            m = m.add(v.scale(k * (1 - t)));
            int life = (int) (far / 1.35) + 3 + RND.nextInt(core ? 4 : 14);
            puff(m.x, m.y, m.z, v.x * k + g() * s, v.y * k + g() * s, v.z * k + g() * s, .28F * big, (core ? 1.5F : 2.8F) * big, life, RND.nextInt(4), core, core ? 0x3FB4FF : 0x9ADDF9, core ? .36F : .5F);
            if (i % 4 == 0) { puff(m.x, m.y, m.z, v.x * k + g() * .1, v.y * k + g() * .1, v.z * k + g() * .1, .14F, .2F, life + 12, 4 + RND.nextInt(2), true, 0xFFFFFF, .95F); }
            if (i % 9 == 0) { puff(m.x, m.y, m.z, v.x * k * .8, v.y * k * .8, v.z * k * .8, .9F * big, 2.2F * big, 8, 6, true, 0x4FC4FF, .5F); }
        }
        // Where it strikes it boils over the ground.
        for (int i = 0; i < 7; i++) { double w = RND.nextDouble() * 6.28, q = .12 + RND.nextDouble() * .25; puff(a.x + Math.cos(w), a.y + .3, a.z + Math.sin(w), Math.cos(w) * q, .03 + RND.nextDouble() * .06, Math.sin(w) * q, .8F, 3.2F, 22 + RND.nextInt(16), RND.nextInt(4), false, 0xE6F8FF, .3F); }
        if (RND.nextInt(2) == 0) { rime(d.world, a.x + g() * 2, a.y, a.z + g() * 2, 1.3F + RND.nextFloat()); }
    }
    /** Every breath of his is seen. */
    static void mist(Vec3d m, EntityIceDragon d) {
        if (d.lesser()) { return; }
        double y = Math.toRadians(d.rotationYaw);
        puff(m.x, m.y, m.z, -Math.sin(y) * .09 + g() * .01, -.012, Math.cos(y) * .09 + g() * .01, .2F, 1F, 26, RND.nextInt(4), false, 0xDFF6FF, .2F);
    }
    /** A charge of cold that throws a man up. */
    public static void jet(double x, double y, double z, float s) {
        puff(x + g() * .15, y + .1, z + g() * .15, g() * .05, -.25 - RND.nextDouble() * .2, g() * .05, .35F, 1.5F, 14 + RND.nextInt(10), RND.nextInt(4), RND.nextBoolean(), 0x8FDCFF, .5F);
        if (RND.nextInt(3) == 0) { puff(x, y, z, g() * .12, -.1, g() * .12, .12F, .1F, 24, 4 + RND.nextInt(2), true, 0xFFFFFF, .9F); }
    }
    /** The thread of rime behind one who glides. */
    public static void thread(double x, double y, double z) { puff(x, y, z, 0, .002, 0, .12F, .55F, 26, RND.nextInt(4), false, 0xE8F8FF, .28F); }
    /** Dust and snow under his wings. */
    static void wind(EntityIceDragon d) {
        BlockPos p = new BlockPos(d.posX, 0, d.posZ);
        int g = d.world.getHeight(p.getX(), p.getZ());
        if (d.posY - g > 16) { return; }
        for (int i = 0; i < (d.lesser() ? 4 : 16); i++) { double w = RND.nextDouble() * 6.28, r = 2 + RND.nextDouble() * 4, q = .28 + RND.nextDouble() * .3; puff(d.posX + Math.cos(w) * r, g + .4, d.posZ + Math.sin(w) * r, Math.cos(w) * q, .02 + RND.nextDouble() * .05, Math.sin(w) * q, .6F, 2.4F, 16 + RND.nextInt(10), RND.nextInt(4), false, 0xF0F8FC, .17F); }
    }
    static void shake(double x, double y, double z, float much, double far) {
        EntityPlayer p = Minecraft.getMinecraft().player;
        if (p == null) { return; }
        double d = p.getDistance(x, y, z);
        if (d < far) { shake = Math.max(shake, much * (float) (1 - d / far)); }
    }

    private static double floor(World w, double x, double y, double z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 3; i >= -5; i--) {
            p.setPos(x, y + i, z);
            if (w.getBlockState(p).getMaterial() == net.minecraft.block.material.Material.WATER) { return p.getY() + .9; }
            AxisAlignedBB b = w.getBlockState(p).getCollisionBoundingBox(w, p);
            if (b != null) { return p.getY() + b.maxY; }
        }
        return Double.NaN;
    }
    private static boolean solid(World w, Puff p) { net.minecraft.block.material.Material m = w.getBlockState(new BlockPos(p.x + p.vx, p.y + p.vy, p.z + p.vz)).getMaterial(); return m.blocksMovement() || m.isLiquid(); }
    private static void spike(World w, double x, double y, double z, float r, float big) {
        double a = RND.nextDouble() * 6.28, q = r * Math.sqrt(RND.nextDouble()), sx = x + Math.cos(a) * q, sz = z + Math.sin(a) * q, g = floor(w, sx, y, sz);
        if (Double.isNaN(g) || SPIKES.size() > 420) { return; }
        int many = 1 + RND.nextInt(3);
        for (int i = 0; i < many; i++) {
            Spike s = new Spike();
            s.x = sx + g() * .22; s.z = sz + g() * .22; s.y = g - .1; s.high = big * (i == 0 ? .9F + RND.nextFloat() * 1.5F : .4F + RND.nextFloat() * .7F); s.wide = .13F + s.high * .1F; s.yaw = RND.nextFloat() * 6.28F; s.lean = (i == 0 ? .12F : .5F) * RND.nextFloat(); s.life = 130 + RND.nextInt(110);
            SPIKES.add(s);
        }
        if (RND.nextInt(3) == 0) { rime(w, sx, g, sz, 1 + RND.nextFloat()); }
    }
    private static void rime(World w, double x, double y, double z, float size) {
        double g = floor(w, x, y, z);
        if (Double.isNaN(g) || RIMES.size() > 260) { return; }
        Rime r = new Rime(); r.x = x; r.y = g + .015 + RND.nextFloat() * .02; r.z = z; r.size = size; r.turn = RND.nextFloat() * 6.28F; r.life = 260 + RND.nextInt(160);
        RIMES.add(r);
    }
    private static void burst(World w, double x, double y, double z, float r) {
        for (int i = 0; i < 150; i++) { double a = RND.nextDouble() * 6.28, q = r * (.05 + .05 * RND.nextDouble()); puff(x + Math.cos(a), y + .4, z + Math.sin(a), Math.cos(a) * q, .02 + RND.nextDouble() * .16, Math.sin(a) * q, .8F, 3.6F, 18 + RND.nextInt(18), RND.nextInt(4), i % 3 == 0, 0xBFEFFF, .4F); }
        for (int i = 0; i < 60; i++) { double a = RND.nextDouble() * 6.28, q = r * .055; puff(x, y + .6, z, Math.cos(a) * q + g() * .05, .15 + RND.nextDouble() * .5, Math.sin(a) * q + g() * .05, .22F, .22F, 34, 7, true, 0xDFF9FF, 1); }
        for (int i = 0; i < r * 5; i++) { double a = RND.nextDouble() * 6.28; spike(w, x + Math.cos(a) * r * .72, y, z + Math.sin(a) * r * .72, r * .18F, 1.3F); }
        for (int i = 0; i < r * 1.5; i++) { double a = RND.nextDouble() * 6.28, q = r * Math.sqrt(RND.nextDouble()); rime(w, x + Math.cos(a) * q, y, z + Math.sin(a) * q, 1.6F + RND.nextFloat()); }
        shake(x, y, z, 1.6F, 46);
    }
    private static void shatter(Entity e) {
        for (int i = 0; i < 26; i++) { puff(e.posX + g() * .3, e.posY + RND.nextDouble() * e.height, e.posZ + g() * .3, g() * .14, .1 + RND.nextDouble() * .22, g() * .14, .2F, .16F, 26, 7, true, 0xDFF9FF, 1); }
    }

    // ---- its time

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent t) {
        Minecraft mc = Minecraft.getMinecraft();
        if (t.phase != TickEvent.Phase.END || mc.isGamePaused()) { return; }
        if (world != mc.world) { world = mc.world; PUFFS.clear(); SPIKES.clear(); RIMES.clear(); ICE.clear(); DragonNet.HOLDS.clear(); }
        if (world == null) { return; }
        shake *= .86F;
        for (Entity e : new ArrayList<Entity>(world.loadedEntityList)) { if (e instanceof EntityIceDragon && !e.isDead) { DragonLook.of((EntityIceDragon) e).tick(); } }
        int n = 0;
        for (int i = 0; i < PUFFS.size(); i++) { // in place: no list is moved for every spark that goes out
            Puff p = PUFFS.get(i);
            if (++p.age >= p.life) { continue; }
            p.px = p.x; p.py = p.y; p.pz = p.z;
            if (p.kind == 7) { p.vy -= .03; }
            if (p.age > 3 && (p.age & 3) == 0 && p.life > 10 && solid(world, p)) { p.vx = p.vx * .25 + g() * .1; p.vy = .04 + RND.nextDouble() * .05; p.vz = p.vz * .25 + g() * .1; p.life = Math.min(p.life, p.age + 16); }
            p.x += p.vx; p.y += p.vy; p.z += p.vz; p.turn += p.spin;
            if (p.kind != 7) { p.vx *= .985; p.vy *= .985; p.vz *= .985; }
            PUFFS.set(n++, p);
        }
        while (PUFFS.size() > n) { PUFFS.remove(PUFFS.size() - 1); }
        for (Iterator<Spike> i = SPIKES.iterator(); i.hasNext(); ) { Spike s = i.next(); if (++s.age > s.life) { i.remove(); } }
        for (Iterator<Rime> i = RIMES.iterator(); i.hasNext(); ) { Rime s = i.next(); if (++s.age > s.life) { i.remove(); } }
        for (Iterator<Map.Entry<Integer, Integer>> i = ICE.entrySet().iterator(); i.hasNext(); ) { Map.Entry<Integer, Integer> x = i.next(); x.setValue(x.getValue() - 1); if (x.getValue() < -20) { i.remove(); } }
        // On his back one sees more from behind.
        boolean rides = mc.player != null && mc.player.getRidingEntity() instanceof EntityIceDragon && !((EntityIceDragon) mc.player.getRidingEntity()).held(mc.player);
        if (rides && view < 0) { view = mc.gameSettings.thirdPersonView; mc.gameSettings.thirdPersonView = 1; } else if (!rides && view >= 0) { mc.gameSettings.thirdPersonView = view; view = -1; }
    }

    @SubscribeEvent public void camera(EntityViewRenderEvent.CameraSetup e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player != null && mc.gameSettings.thirdPersonView == 1 && mc.player.getRidingEntity() instanceof EntityIceDragon) { GlStateManager.translate(0, -2.2F, -9); }
        if (shake > .02F) { float t = mc.player.ticksExisted + (float) e.getRenderPartialTicks(); e.setPitch(e.getPitch() + shake * MathHelper.sin(t * 2.9F)); e.setRoll(e.getRoll() + shake * MathHelper.sin(t * 2.3F + 1)); }
    }

    // ---- drawing it

    @SubscribeEvent public void draw(RenderWorldLastEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || PUFFS.isEmpty() && SPIKES.isEmpty() && RIMES.isEmpty() && ICE.isEmpty()) { return; }
        float t = e.getPartialTicks();
        Entity v = mc.getRenderViewEntity();
        double cx = v.lastTickPosX + (v.posX - v.lastTickPosX) * t, cy = v.lastTickPosY + (v.posY - v.lastTickPosY) * t, cz = v.lastTickPosZ + (v.posZ - v.lastTickPosZ) * t;
        float bx = OpenGlHelper.lastBrightnessX, by = OpenGlHelper.lastBrightnessY;
        Tessellator ts = Tessellator.getInstance();
        BufferBuilder b = ts.getBuffer();
        GlStateManager.pushMatrix();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.alphaFunc(GL11.GL_GREATER, .004F);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        float day = .35F + .65F * mc.world.getSunBrightness(t);
        b.setTranslation(-cx, -cy, -cz);
        if (!RIMES.isEmpty()) {
            GlStateManager.depthMask(false);
            GlStateManager.enablePolygonOffset(); GlStateManager.doPolygonOffset(-1, -4);
            mc.getTextureManager().bindTexture(FROST);
            b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
            for (Rime r : RIMES) {
                float a = Math.min(1, r.age / 10F) * Math.min(1, (r.life - r.age) / 60F) * .75F, s = r.size, c = MathHelper.cos(r.turn) * s, q = MathHelper.sin(r.turn) * s;
                b.pos(r.x - c + q, r.y, r.z - q - c).tex(0, .5).color(day * .88F, day * .97F, day, a).endVertex(); b.pos(r.x - c - q, r.y, r.z - q + c).tex(0, 1).color(day * .88F, day * .97F, day, a).endVertex();
                b.pos(r.x + c - q, r.y, r.z + q + c).tex(.125, 1).color(day * .88F, day * .97F, day, a).endVertex(); b.pos(r.x + c + q, r.y, r.z + q - c).tex(.125, .5).color(day * .88F, day * .97F, day, a).endVertex();
            }
            ts.draw();
            GlStateManager.doPolygonOffset(0, 0); GlStateManager.disablePolygonOffset();
            GlStateManager.depthMask(true);
        }
        if (!SPIKES.isEmpty()) {
            GlStateManager.disableTexture2D();
            GlStateManager.shadeModel(GL11.GL_SMOOTH);
            b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
            for (Spike s : SPIKES) { spike(b, s, t, .45F + .55F * day); }
            ts.draw();
            GlStateManager.shadeModel(GL11.GL_FLAT);
            GlStateManager.enableTexture2D();
        }
        if (!ICE.isEmpty()) {
            mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
            TextureAtlasSprite s = mc.getTextureMapBlocks().getAtlasSprite("minecraft:blocks/ice");
            b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
            for (Map.Entry<Integer, Integer> x : ICE.entrySet()) {
                Entity m = x.getValue() < 0 ? null : mc.world.getEntityByID(x.getKey());
                if (m == null || m.isDead || m == v && mc.gameSettings.thirdPersonView == 0) { continue; }
                double px = m.lastTickPosX + (m.posX - m.lastTickPosX) * t, py = m.lastTickPosY + (m.posY - m.lastTickPosY) * t, pz = m.lastTickPosZ + (m.posZ - m.lastTickPosZ) * t, w = m.width / 2 + .16;
                box(b, px - w, py, pz - w, px + w, py + m.height + .12, pz + w, s, day, .72F);
            }
            ts.draw();
        }
        if (!PUFFS.isEmpty()) {
            mc.getTextureManager().bindTexture(FROST);
            GlStateManager.depthMask(false);
            float ry = (float) Math.toRadians(mc.getRenderManager().playerViewY), rx = (float) Math.toRadians(mc.getRenderManager().playerViewX * (mc.gameSettings.thirdPersonView == 2 ? -1 : 1));
            double ax = Math.cos(ry), az = Math.sin(ry), ux = Math.sin(ry) * Math.sin(rx), uy = Math.cos(rx), uz = -Math.cos(ry) * Math.sin(rx);
            for (int pass = 0; pass < 2; pass++) {
                GlStateManager.tryBlendFuncSeparate(770, pass == 0 ? 771 : 1, 1, 0);
                b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
                for (Puff p : PUFFS) {
                    if (p.light != (pass == 1)) { continue; }
                    float k = (p.age + t) / p.life, s = p.from + (p.to - p.from) * (float) Math.sqrt(k), f = Math.min(1, (p.age + t) / 2) * (k < .55F ? 1 : (1 - k) / .45F) * p.alpha, l = p.light ? 1 : day;
                    double x = p.px + (p.x - p.px) * t, y = p.py + (p.y - p.py) * t, z = p.pz + (p.z - p.pz) * t;
                    float c = MathHelper.cos(p.turn + p.spin * t) * s, q = MathHelper.sin(p.turn + p.spin * t) * s;
                    float r = (p.color >> 16 & 255) / 255F * l, g = (p.color >> 8 & 255) / 255F * l, bl = (p.color & 255) / 255F * l;
                    double u0 = (p.kind & 7) * .125, u1 = u0 + .125, v0 = (p.kind >> 3) * .5, v1 = v0 + .5;
                    corner(b, x, y, z, ax, az, ux, uy, uz, -c + q, -q - c).tex(u0, v1).color(r, g, bl, f).endVertex(); corner(b, x, y, z, ax, az, ux, uy, uz, -c - q, -q + c).tex(u0, v0).color(r, g, bl, f).endVertex();
                    corner(b, x, y, z, ax, az, ux, uy, uz, c - q, q + c).tex(u1, v0).color(r, g, bl, f).endVertex(); corner(b, x, y, z, ax, az, ux, uy, uz, c + q, q - c).tex(u1, v1).color(r, g, bl, f).endVertex();
                }
                ts.draw();
            }
            GlStateManager.depthMask(true);
        }
        b.setTranslation(0, 0, 0);
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableBlend();
        GlStateManager.alphaFunc(GL11.GL_GREATER, .1F);
        GlStateManager.enableCull();
        GlStateManager.color(1, 1, 1, 1);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
        GlStateManager.popMatrix();
    }
    private static BufferBuilder corner(BufferBuilder b, double x, double y, double z, double ax, double az, double ux, double uy, double uz, double i, double j) { return b.pos(x + ax * i + ux * j, y + uy * j, z + az * i + uz * j); }

    /** A crystal of four sides that comes out of the ground at once and sinks back slowly. */
    private static void spike(BufferBuilder b, Spike s, float t, float day) {
        float a = s.age + t, up = a < 5 ? 1.12F * (float) Math.sin(a / 5 * 1.7) : 1, left = s.life - a;
        if (left < 50) { up *= Math.max(0, left / 50); }
        float h = s.high * up, w = s.wide * Math.min(1, up + .2F);
        double tx = s.x + Math.cos(s.yaw) * s.lean * h, tz = s.z + Math.sin(s.yaw) * s.lean * h, mid = .62;
        double[] ox = new double[4], oz = new double[4];
        for (int i = 0; i < 4; i++) { ox[i] = Math.cos(s.yaw + i * Math.PI / 2) * w; oz[i] = Math.sin(s.yaw + i * Math.PI / 2) * w; }
        for (int i = 0; i < 4; i++) {
            int j = i + 1 & 3; float l = (i == 0 ? 1 : i == 1 ? .82F : i == 2 ? .7F : .9F) * day;
            double mx = s.x + (tx - s.x) * mid, mz = s.z + (tz - s.z) * mid, my = s.y + h * mid;
            b.pos(s.x + ox[i], s.y, s.z + oz[i]).color(.20F * l, .52F * l, .78F * l, .82F).endVertex(); b.pos(s.x + ox[j], s.y, s.z + oz[j]).color(.20F * l, .52F * l, .78F * l, .82F).endVertex();
            b.pos(mx + ox[j] * .72, my, mz + oz[j] * .72).color(.55F * l, .86F * l, l, .85F).endVertex(); b.pos(mx + ox[i] * .72, my, mz + oz[i] * .72).color(.62F * l, .9F * l, l, .85F).endVertex();
            b.pos(mx + ox[i] * .72, my, mz + oz[i] * .72).color(.62F * l, .9F * l, l, .85F).endVertex(); b.pos(mx + ox[j] * .72, my, mz + oz[j] * .72).color(.55F * l, .86F * l, l, .85F).endVertex();
            b.pos(tx, s.y + h, tz).color(.95F * l, l, l, .95F).endVertex(); b.pos(tx, s.y + h, tz).color(.95F * l, l, l, .95F).endVertex();
        }
    }
    private static void box(BufferBuilder b, double x0, double y0, double z0, double x1, double y1, double z1, TextureAtlasSprite s, float l, float a) {
        double u0 = s.getMinU(), u1 = s.getMaxU(), v0 = s.getMinV(), v1 = s.getMaxV();
        double[][] q = {{x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0}, {x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1}, {x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1}, {x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0}, {x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1}};
        for (int i = 0; i < 5; i++) {
            float k = (i < 2 ? .85F : i < 4 ? .72F : 1) * l;
            for (int c = 0; c < 4; c++) { b.pos(q[i][c * 3], q[i][c * 3 + 1], q[i][c * 3 + 2]).tex(c == 0 || c == 3 ? u0 : u1, c < 2 ? v1 : v0).color(k * .9F, k, k, a).endVertex(); }
        }
    }
}
