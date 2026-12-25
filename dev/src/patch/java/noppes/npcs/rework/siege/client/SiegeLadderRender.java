package noppes.npcs.rework.siege.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.siege.EntitySiegeLadder;
import org.lwjgl.opengl.GL11;

/** M20, client: siege ladders at the walls and on the shoulders of their bearers, all in one draw call; and the player on one. */
public final class SiegeLadderRender extends Render<EntitySiegeLadder> {
    private static final double FAR = 176, WIDE = 0.31, RUNG = 0.46, CARRIED = 5.2;

    private static final class Leaned { EntitySiegeLadder l; float light; }
    private static final class Carried { EntityNPCInterface npc; float light; }
    private static final List<Leaned> LEANED = new ArrayList<Leaned>();
    private static final List<Carried> CARRIED_BY = new ArrayList<Carried>();
    private static World world;
    private static int ticks;

    private SiegeLadderRender(RenderManager m) { super(m); shadowSize = 0; }
    @Override protected ResourceLocation getEntityTexture(EntitySiegeLadder e) { return TextureMap.LOCATION_BLOCKS_TEXTURE; }
    @Override public void doRender(EntitySiegeLadder e, double x, double y, double z, float yaw, float pt) { }

    public static void install() {
        RenderingRegistry.registerEntityRenderingHandler(EntitySiegeLadder.class, SiegeLadderRender::new);
        EntitySiegeLadder.client = SiegeLadderRender::update;
        MinecraftForge.EVENT_BUS.register(new Events());
    }

    /** Every tick for each ladder: the player who walks against the rungs goes up; the man who raises it pushes. */
    private static void update(EntitySiegeLadder l) {
        if (l.state() == EntitySiegeLadder.RAISING) {
            if (l.ticksExisted % 5 != 1) { return; }
            EntityNPCInterface who = null;
            double best = 2.4 * 2.4;
            for (EntityNPCInterface n : l.world.getEntitiesWithinAABB(EntityNPCInterface.class, new net.minecraft.util.math.AxisAlignedBB(l.posX - 2, l.posY - 1, l.posZ - 2, l.posX + 2, l.posY + 2, l.posZ + 2))) {
                double d = n.getDistanceSq(l);
                if (n.rwLadder == 2 && d < best) { best = d; who = n; }
            }
            if (who != null) { who.rwPush = who.ticksExisted + 7; }
            return;
        }
        EntityPlayerSP p = Minecraft.getMinecraft().player;
        if (l.state() != EntitySiegeLadder.UP || p == null || p.world != l.world || p.capabilities.isFlying || p.isSpectator() || !l.holds(p)) { return; }
        boolean at = p.moveForward > 0 && Math.abs(MathHelper.wrapDegrees(p.rotationYaw - l.wall())) < 80;
        p.fallDistance = 0;
        if (at) { p.motionY = p.getEntityBoundingBox().minY - l.posY > l.dy - 0.15 ? Math.max(p.motionY, 0.22) : 0.17; }
        else if (!p.onGround) { p.motionY = p.isSneaking() ? Math.max(p.motionY, 0) : Math.max(p.motionY, -0.15); }
        p.motionX = MathHelper.clamp(p.motionX, -0.12, 0.12); p.motionZ = MathHelper.clamp(p.motionZ, -0.12, 0.12);
    }

    public static final class Events {
        @SubscribeEvent public void tick(TickEvent.ClientTickEvent e) {
            Minecraft mc = Minecraft.getMinecraft();
            if (e.phase != TickEvent.Phase.END || mc.isGamePaused()) { return; }
            if (mc.world != world) { world = mc.world; LEANED.clear(); CARRIED_BY.clear(); }
            if (world == null || ++ticks % 8 != 0) { return; }
            LEANED.clear(); CARRIED_BY.clear();
            for (Entity en : world.loadedEntityList) {
                if (en instanceof EntitySiegeLadder) {
                    Leaned l = new Leaned();
                    l.l = (EntitySiegeLadder) en; l.light = light(en.posX, en.posY + 1.5, en.posZ);
                    LEANED.add(l);
                } else if (en instanceof EntityNPCInterface && ((EntityNPCInterface) en).rwLadder == 1 && en.isEntityAlive()) {
                    Carried c = new Carried();
                    c.npc = (EntityNPCInterface) en; c.light = light(en.posX, en.posY + 1.5, en.posZ);
                    CARRIED_BY.add(c);
                }
            }
        }
        @SubscribeEvent public void last(RenderWorldLastEvent e) { draw(e.getPartialTicks()); }
    }

    private static float light(double x, double y, double z) {
        BlockPos at = new BlockPos(x, y, z);
        return 0.25f + 0.75f * Math.max(world.getLightFor(EnumSkyBlock.BLOCK, at) / 15f, world.getLightFor(EnumSkyBlock.SKY, at) / 15f * world.getSunBrightness(1));
    }

    // ---- drawing: the ladder's own directions: a along it, s from rail to rail, n square to both

    private static BufferBuilder b;
    private static double ox, oy, oz, ax, ay, az, sx, sy, sz, nx, ny, nz;
    private static float u0, u1, v0, v1;

    private static void at(double a, double s, double n, double u, double v, float c) {
        c = Math.min(1, c);
        b.pos(ox + ax * a + sx * s + nx * n, oy + ay * a + sy * s + ny * n, oz + az * a + sz * s + nz * n)
                .tex(u0 + (u1 - u0) * u, v0 + (v1 - v0) * v).color(c, c * 0.93f, c * 0.84f, 1).endVertex();
    }

    /** Light on the side towards n and on the one away from it: brighter where it looks up. */
    private static float fore() { return 0.88f + 0.12f * (float) ny; }
    private static float rear() { return 0.88f - 0.12f * (float) ny; }

    /** A beam along the ladder between a0 and a1, cut into pieces of a block for the grain. */
    private static void rail(double a0, double a1, double s, double w, double t, float c, boolean fine) {
        float all = c, back = c * rear();
        for (double a = a0; a < a1; a += 1) {
            double e = Math.min(a + 1, a1), k = e - a;
            c = all * fore();
            at(a, s - w, t, 0, 0, c); at(e, s - w, t, k, 0, c); at(e, s + w, t, k, 0.2, c); at(a, s + w, t, 0, 0.2, c);
            at(a, s + w, -t, 0, 0, back); at(e, s + w, -t, k, 0, back); at(e, s - w, -t, k, 0.2, back); at(a, s - w, -t, 0, 0.2, back);
            if (!fine) { continue; }
            c = all;
            at(a, s + w, t, 0, 0.3, c * 0.85f); at(e, s + w, t, k, 0.3, c * 0.85f); at(e, s + w, -t, k, 0.5, c * 0.85f); at(a, s + w, -t, 0, 0.5, c * 0.85f);
            at(a, s - w, -t, 0, 0.3, c * 0.85f); at(e, s - w, -t, k, 0.3, c * 0.85f); at(e, s - w, t, k, 0.5, c * 0.85f); at(a, s - w, t, 0, 0.5, c * 0.85f);
        }
        if (!fine) { return; }
        at(a1, s - w, t, 0, 0, c); at(a1, s - w, -t, 0.2, 0, c); at(a1, s + w, -t, 0.2, 0.2, c); at(a1, s + w, t, 0, 0.2, c);
    }

    private static void rung(double a, double w, float c, boolean fine) {
        double h = 0.032, t = 0.03;
        float all = c, back = c * rear();
        c = all * fore();
        at(a - h, -w, t, 0, 0.5, c); at(a - h, w, t, 0.6, 0.5, c); at(a + h, w, t, 0.6, 0.62, c); at(a + h, -w, t, 0, 0.62, c);
        at(a - h, w, -t, 0, 0.5, back); at(a - h, -w, -t, 0.6, 0.5, back); at(a + h, -w, -t, 0.6, 0.62, back); at(a + h, w, -t, 0, 0.62, back);
        if (!fine) { return; }
        c = all;
        at(a + h, -w, t, 0, 0.7, c * 1.05f); at(a + h, w, t, 0.6, 0.7, c * 1.05f); at(a + h, w, -t, 0.6, 0.8, c * 1.05f); at(a + h, -w, -t, 0, 0.8, c * 1.05f);
        at(a - h, w, t, 0, 0.7, c * 0.55f); at(a - h, -w, t, 0.6, 0.7, c * 0.55f); at(a - h, -w, -t, 0.6, 0.8, c * 0.55f); at(a - h, w, -t, 0, 0.8, c * 0.55f);
    }

    private static void ladder(double long_, double from, double k, float c, double away) {
        boolean fine = away < 40 * 40;
        rail(from, from + long_, -WIDE * k, 0.045 * k, 0.05 * k, c * 0.92f, fine);
        rail(from, from + long_, WIDE * k, 0.045 * k, 0.05 * k, c * 0.92f, fine);
        for (double a = from + 0.32 * k; a < from + long_ - 0.1; a += RUNG * k) { rung(a, WIDE * k, c, fine); }
    }

    /** Degrees from lying on the ground away from the wall, over upright, to leaning on it. */
    private static double angle(EntitySiegeLadder l, double t) {
        double end = 90 + Math.toDegrees(Math.atan2(Math.hypot(l.dx, l.dz), l.dy)), down = 1.5;
        switch (l.state()) {
            case EntitySiegeLadder.RAISING: {
                double k = Math.max(0, Math.min(1, t / EntitySiegeLadder.RAISE));
                return down + (end - down) * (0.35 * k + 0.65 * k * k);
            }
            case EntitySiegeLadder.FALLING: {
                double k = Math.max(0, Math.min(1, t / EntitySiegeLadder.FALL));
                return end - (end - down) * k * k * (k < 1 ? 1 : 1 - 0.0) + (t > EntitySiegeLadder.FALL && t < EntitySiegeLadder.FALL + 8 ? 2.2 * Math.abs(Math.sin((t - EntitySiegeLadder.FALL) * 0.8)) : 0);
            }
            default: return t < 12 ? end - 3.2 * Math.exp(-t / 3) * Math.abs(Math.sin(t * 0.9)) : end;
        }
    }

    private static void draw(float pt) {
        if (LEANED.isEmpty() && CARRIED_BY.isEmpty()) { return; }
        Minecraft mc = Minecraft.getMinecraft();
        Entity cam = mc.getRenderViewEntity();
        if (cam == null) { return; }
        double cx = cam.lastTickPosX + (cam.posX - cam.lastTickPosX) * pt, cy = cam.lastTickPosY + (cam.posY - cam.lastTickPosY) * pt, cz = cam.lastTickPosZ + (cam.posZ - cam.lastTickPosZ) * pt;
        TextureAtlasSprite wood = mc.getTextureMapBlocks().getAtlasSprite("minecraft:blocks/planks_oak");
        u0 = wood.getMinU(); u1 = wood.getMaxU(); v0 = wood.getMinV(); v1 = wood.getMaxV();
        mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        GlStateManager.enableTexture2D(); GlStateManager.disableLighting(); GlStateManager.disableCull(); GlStateManager.disableBlend(); GlStateManager.enableDepth(); GlStateManager.depthMask(true);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        for (Leaned h : LEANED) {
            EntitySiegeLadder l = h.l;
            if (l.isDead) { continue; }
            double lean = Math.hypot(l.dx, l.dz), ux = l.dx / Math.max(1e-6, lean), uz = l.dz / Math.max(1e-6, lean);
            // The rungs stand a hand before the line of the climber's feet, towards the wall.
            ox = l.posX + ux * 0.27 - cx; oy = l.posY + 0.04 - cy; oz = l.posZ + uz * 0.27 - cz;
            double away = ox * ox + oy * oy + oz * oz;
            if (away > FAR * FAR) { continue; }
            double t = l.since < 0 ? 1000 : l.ticksExisted - l.since + pt, f = Math.toRadians(angle(l, t)), c = Math.cos(f), s = Math.sin(f);
            ax = -ux * c; ay = s; az = -uz * c;
            sx = -uz; sy = 0; sz = ux;
            nx = -ux * s; ny = -c; nz = -uz * s;
            ladder(Math.sqrt(lean * lean + l.dy * l.dy) + 0.85, 0, 1, h.light, away);
        }
        for (Carried h : CARRIED_BY) {
            EntityNPCInterface n = h.npc;
            if (!n.isEntityAlive() || n.isKilled() || !n.addedToChunk || n.rwLadder != 1 || n.isInvisibleToPlayer(mc.player) || n.display.getVisible() == 1) { continue; }
            double x = n.lastTickPosX + (n.posX - n.lastTickPosX) * pt - cx, y = n.lastTickPosY + (n.posY - n.lastTickPosY) * pt - cy, z = n.lastTickPosZ + (n.posZ - n.lastTickPosZ) * pt - cz;
            double away = x * x + y * y + z * z, k = n.scaleY / 5.0 * n.display.getSize() / 5;
            if (away > FAR * FAR) { continue; }
            boolean climbs = n.rwClimbs();
            float yaw = climbs ? n.rotationYaw : n.prevRenderYawOffset + MathHelper.wrapDegrees(n.renderYawOffset - n.prevRenderYawOffset) * pt;
            double r = Math.toRadians(yaw), fx = -Math.sin(r), fz = Math.cos(r), walk = Math.min(1, n.limbSwingAmount);
            double p = climbs ? Math.toRadians(80) : Math.toRadians(5 + 2.4 * walk * Math.sin(n.limbSwing * 0.6662)), c = Math.cos(p), s = Math.sin(p);
            ax = fx * c; ay = s; az = fz * c;
            // On edge: the rungs one above the other, the man's head between him and the rails.
            sx = -fx * s; sy = c; sz = -fz * s;
            nx = -fz; ny = 0; nz = fx;
            double right = climbs ? 0 : 0.40 * k, up = climbs ? 0.2 : (1.36 + WIDE * 0.7 + 0.03 * walk * Math.abs(Math.cos(n.limbSwing * 0.6662))) * k, back = climbs ? 0.32 * k : 0;
            ox = x - fz * right - fx * back; oy = y + up; oz = z + fx * right - fz * back;
            ladder(climbs ? 2.6 : CARRIED, climbs ? 0 : -CARRIED * 0.46, 0.9, h.light, away);
        }
        Tessellator.getInstance().draw();
        GlStateManager.shadeModel(GL11.GL_FLAT); GlStateManager.enableCull(); GlStateManager.color(1, 1, 1, 1);
    }

    /** For diagnostics. */
    public static String status() { return "ladders=" + LEANED.size() + " carried=" + CARRIED_BY.size(); }
}
