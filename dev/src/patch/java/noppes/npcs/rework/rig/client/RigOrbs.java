package noppes.npcs.rework.rig.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import noppes.npcs.rework.rig.EntitySiegius;
import noppes.npcs.rework.rig.MagicOrb;
import org.lwjgl.opengl.GL11;

/**
 * Draws the magic balls of {@link MagicOrb}: a bright turning core in two glowing shells, a tail of light
 * and a burst with a ring where it lands. Each client flies its copy by the server's own rule, so one
 * message per ball is enough; what is hurt is decided by the server alone.
 */
@SideOnly(Side.CLIENT)
public final class RigOrbs {
    private static final int TAIL = 9, BURST = 9, MAX = 256;
    private static final List<Flight> FLIGHTS = new ArrayList<Flight>();
    private static World world;

    private RigOrbs() {
    }

    static void install() {
        MinecraftForge.EVENT_BUS.register(new Listener());
    }

    /** Balls in the air or bursting (diagnostics). */
    public static int active() { return FLIGHTS.size(); }

    static void accept(World in, String message) {
        double[] m = MagicOrb.decode(message);
        if (m == null || FLIGHTS.size() >= MAX) { return; }
        if (world != in) { FLIGHTS.clear(); world = in; }
        Entity target = in.getEntityByID((int) m[1]), caster = in.getEntityByID((int) m[0]);
        if (!(target instanceof EntityLivingBase)) { return; }
        // from the crystal as this client draws it; the server's point is up to a turn of the body away
        double[] tip = caster instanceof EntitySiegius ? ((EntitySiegius) caster).crystal(1) : null;
        FLIGHTS.add(tip == null ? new Flight(m[2], m[3], m[4], (EntityLivingBase) target)
                : new Flight(tip[0], tip[1], tip[2], (EntityLivingBase) target));
    }

    private static final class Flight {
        final MagicOrb orb;
        final EntityLivingBase target;
        /** Past places, newest first. */
        final double[][] tail = new double[TAIL + 1][];
        int age, burst = -1;

        Flight(double x, double y, double z, EntityLivingBase target) {
            orb = new MagicOrb(x, y, z, target, 0);
            this.target = target;
            for (int i = 0; i <= TAIL; i++) { tail[i] = new double[]{x, y, z}; }
        }

        boolean tick(World world) {
            if (burst >= 0) { return ++burst < BURST; }
            if (++age > MagicOrb.MAX_TICKS || target.isDead || target.world != world) { return false; }
            double x = orb.x, y = orb.y, z = orb.z;
            boolean arrived = orb.step(target.posX, target.posY + target.height * .5, target.posZ);
            Vec3d wall = MagicOrb.wall(world, x, y, z, orb.x, orb.y, orb.z);
            if (wall != null) { orb.x = wall.x; orb.y = wall.y; orb.z = wall.z; }
            System.arraycopy(tail, 0, tail, 1, TAIL);
            tail[0] = new double[]{orb.x, orb.y, orb.z};
            Random r = world.rand;
            if (arrived || wall != null) {
                burst = 0;
                for (int i = 0; i < 26; i++) {
                    spark(world, orb.x, orb.y, orb.z, r, .25);
                    if (i % 3 == 0) {
                        world.spawnParticle(EnumParticleTypes.END_ROD, orb.x, orb.y, orb.z, r.nextGaussian() * .11,
                                r.nextGaussian() * .11, r.nextGaussian() * .11);
                    }
                }
            } else {
                spark(world, orb.x, orb.y, orb.z, r, .12);
                spark(world, orb.x, orb.y, orb.z, r, .12);
            }
            return true;
        }

        double[] at(float partial) {
            double[] a = tail[1], b = tail[0];
            if (burst >= 0) { return b; }
            return new double[]{a[0] + (b[0] - a[0]) * partial, a[1] + (b[1] - a[1]) * partial, a[2] + (b[2] - a[2]) * partial};
        }
    }

    /** A blue mote of coloured dust (its three numbers are the colour). */
    static void spark(World world, double x, double y, double z, Random r, double spread) {
        boolean bright = r.nextInt(3) == 0;
        world.spawnParticle(EnumParticleTypes.REDSTONE, x + r.nextGaussian() * spread, y + r.nextGaussian() * spread,
                z + r.nextGaussian() * spread, bright ? .45 : .02, bright ? 1 : .72, bright ? 1 : .85);
    }

    public static final class Listener {
        @SubscribeEvent
        public void onTick(TickEvent.ClientTickEvent event) {
            Minecraft mc = Minecraft.getMinecraft();
            if (event.phase != TickEvent.Phase.END || FLIGHTS.isEmpty() || mc.isGamePaused()) { return; }
            if (mc.world == null || mc.world != world) { FLIGHTS.clear(); world = null; return; }
            for (Iterator<Flight> it = FLIGHTS.iterator(); it.hasNext(); ) {
                if (!it.next().tick(mc.world)) { it.remove(); }
            }
        }

        @SubscribeEvent
        public void onRender(RenderWorldLastEvent event) {
            Minecraft mc = Minecraft.getMinecraft();
            Entity view = mc.getRenderViewEntity();
            if (FLIGHTS.isEmpty() || view == null || mc.world != world) { return; }
            float partial = event.getPartialTicks();
            double cx = view.lastTickPosX + (view.posX - view.lastTickPosX) * partial;
            double cy = view.lastTickPosY + (view.posY - view.lastTickPosY) * partial;
            double cz = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * partial;
            float lx = OpenGlHelper.lastBrightnessX, ly = OpenGlHelper.lastBrightnessY;
            GlStateManager.pushMatrix();
            GlStateManager.disableTexture2D();
            GlStateManager.disableLighting();
            GlStateManager.disableCull();
            GlStateManager.enableBlend();
            GlStateManager.depthMask(false);
            GlStateManager.disableAlpha();
            GlStateManager.shadeModel(GL11.GL_SMOOTH);
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ZERO);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
            for (Flight f : FLIGHTS) { draw(f, partial, cx, cy, cz, mc.getRenderManager().playerViewX, mc.getRenderManager().playerViewY); }
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lx, ly);
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.shadeModel(GL11.GL_FLAT);
            GlStateManager.enableAlpha();
            GlStateManager.depthMask(true);
            GlStateManager.disableBlend();
            GlStateManager.enableCull();
            GlStateManager.enableTexture2D();
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.popMatrix();
        }
    }

    private static void draw(Flight f, float partial, double cx, double cy, double cz, float viewX, float viewY) {
        double[] at = f.at(partial);
        if (f.burst < 0) { tail(f, at, partial, cx, cy, cz); }
        GlStateManager.pushMatrix();
        GlStateManager.translate(at[0] - cx, at[1] - cy, at[2] - cz);
        float time = f.age + partial;
        if (f.burst >= 0) {
            float k = Math.min(1, (f.burst + partial) / BURST), left = 1 - k;
            GlStateManager.pushMatrix();
            GlStateManager.rotate(-viewY, 0, 1, 0);
            GlStateManager.rotate(viewX, 1, 0, 0);
            glow(.6F + 1.9F * k, 0x18B8D8, .75F * left);
            ring(.4F + 2.0F * k, .38F * left, 0x7DFCF4, left);
            GlStateManager.popMatrix();
            GlStateManager.rotate(k * 120, .3F, 1, .2F);
            cube(.28F + .75F * k, 0x25E6E6, .5F * left * left);
            GlStateManager.popMatrix();
            return;
        }
        float beat = 1 + .10F * (float) Math.sin(time * 1.3F), grow = Math.min(1, .45F + time * .18F);
        GlStateManager.pushMatrix();
        GlStateManager.rotate(-viewY, 0, 1, 0);
        GlStateManager.rotate(viewX, 1, 0, 0);
        glow(1.05F * beat * grow, 0x1590C8, .8F);
        glow(.5F * beat * grow, 0x9DFBFF, .8F);
        GlStateManager.popMatrix();
        GlStateManager.rotate(time * 23, .4F, 1, .3F);
        cube(.30F * beat * grow, 0x1FA8E0, .45F);
        GlStateManager.rotate(time * -41, 1, .3F, .6F);
        cube(.21F * grow, 0x35DCEB, .65F);
        GlStateManager.rotate(45, 1, 1, 0);
        cube(.13F * grow, 0xFFFFFF, 1);
        GlStateManager.popMatrix();
    }

    private static BufferBuilder point(BufferBuilder b, double x, double y, double z, int rgb, float alpha) {
        b.pos(x, y, z).color((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F, Math.max(0, Math.min(1, alpha))).endVertex();
        return b;
    }

    /** Two crossed ribbons along the last places, narrowing and fading to the end. */
    private static void tail(Flight f, double[] head, float partial, double cx, double cy, double cz) {
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        for (int side = 0; side < 2; side++) {
            b.begin(GL11.GL_QUAD_STRIP, DefaultVertexFormats.POSITION_COLOR);
            double[] last = head;
            double ox = 0, oy = 1, oz = 0;
            for (int i = 0; i <= TAIL; i++) {
                double[] p = i == 0 ? head : f.tail[i];
                double dx = last[0] - p[0], dz = last[2] - p[2], n = Math.sqrt(dx * dx + dz * dz);
                if (side == 1 && n > 1e-4) { ox = -dz / n; oy = 0; oz = dx / n; }
                float left = 1 - (i + (i == 0 ? 0 : partial)) / (TAIL + 1);
                double w = .26 * left;
                int rgb = i < 2 ? 0x8FF6FF : 0x189FD0;
                point(b, p[0] - cx + ox * w, p[1] - cy + oy * w, p[2] - cz + oz * w, rgb, .55F * left);
                point(b, p[0] - cx - ox * w, p[1] - cy - oy * w, p[2] - cz - oz * w, rgb, .55F * left);
                last = p;
            }
            Tessellator.getInstance().draw();
        }
    }

    /** A soft disc turned to the camera: bright in the middle, gone at the edge. */
    private static void glow(float radius, int rgb, float alpha) {
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_TRIANGLE_FAN, DefaultVertexFormats.POSITION_COLOR);
        point(b, 0, 0, 0, rgb, alpha);
        for (int i = 0; i <= 16; i++) {
            double a = i * Math.PI / 8;
            point(b, Math.cos(a) * radius, Math.sin(a) * radius, 0, rgb, 0);
        }
        Tessellator.getInstance().draw();
    }

    private static void ring(float radius, float width, int rgb, float alpha) {
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUAD_STRIP, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i <= 24; i++) {
            double a = i * Math.PI / 12;
            point(b, Math.cos(a) * radius, Math.sin(a) * radius, 0, rgb, alpha);
            point(b, Math.cos(a) * (radius - width), Math.sin(a) * (radius - width), 0, rgb, 0);
        }
        Tessellator.getInstance().draw();
    }

    private static void cube(float h, int rgb, float alpha) {
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (int axis = 0; axis < 3; axis++) {
            for (int s = -1; s <= 1; s += 2) {
                for (int k = 0; k < 4; k++) {
                    float u = k == 0 || k == 3 ? -h : h, v = k < 2 ? -h : h, w = s * h;
                    point(b, axis == 0 ? w : u, axis == 1 ? w : axis == 0 ? u : v, axis == 2 ? w : v, rgb, alpha);
                }
            }
        }
        Tessellator.getInstance().draw();
    }
}
