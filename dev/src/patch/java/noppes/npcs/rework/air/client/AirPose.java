package noppes.npcs.rework.air.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.EnumSkyBlock;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.air.Flyer;
import noppes.npcs.rework.dragon.client.DragonClient;
import org.lwjgl.opengl.GL11;

/** Client: how a man lies on the air, and his wings. All wings of the world are one draw. */
public final class AirPose {
    private static final ResourceLocation WINGS = new ResourceLocation("rwdragon", "textures/wings.png");

    /** What a client remembers of a flying man: how far his wings are open, how he leans, the beat of his wings. */
    public static final class Look { float open, was, lie, lieWas, pitch, pitchWas, roll, rollWas, beat, beatWas, yaw, aim, aimWas; }

    private AirPose() { }
    public static void install() { MinecraftForge.EVENT_BUS.register(new AirPose()); }

    static Look of(EntityNPCInterface n) { if (!(n.rwAirLook instanceof Look)) { n.rwAirLook = new Look(); ((Look) n.rwAirLook).yaw = n.rotationYaw; } return (Look) n.rwAirLook; }
    private static float to(float a, float b, float most) { return a + MathHelper.clamp(b - a, -most, most); }
    private static float mix(float a, float b, float t) { return a + (b - a) * t; }

    private static boolean flies(EntityNPCInterface n) { return (n.rwAir() & 7) != 0 && n.rwCorpseLook == null && n.deathTime == 0; }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (e.phase != TickEvent.Phase.END || mc.world == null || mc.isGamePaused()) { return; }
        for (Entity o : mc.world.loadedEntityList) {
            if (!(o instanceof EntityNPCInterface) || ((EntityNPCInterface) o).rwAir() == 0) { continue; }
            EntityNPCInterface n = (EntityNPCInterface) o;
            int kind = n.rwAir() >> 4, s = n.rwAir() & 7;
            Look l = of(n);
            l.was = l.open; l.lieWas = l.lie; l.pitchWas = l.pitch; l.rollWas = l.roll; l.beatWas = l.beat; l.aimWas = l.aim;
            boolean suit = kind == Flyer.WINGSUIT;
            l.open = to(l.open, s == 0 ? 0 : s == Flyer.RISES && suit ? .15F : s == Flyer.DIVES ? .55F : 1, .16F);
            l.lie = to(l.lie, s == 0 ? 0 : s == Flyer.DIVES ? suit ? .1F : .8F : s == Flyer.LANDS ? .25F : s == Flyer.RISES ? suit ? .05F : .15F : s == Flyer.AIMS ? .4F : suit ? 1 : .45F, .1F);
            l.aim = to(l.aim, s == Flyer.AIMS ? 1 : 0, .2F);
            l.pitch = to(l.pitch, s == Flyer.AIMS ? 8 : s == Flyer.GLIDES || s == Flyer.DIVES && !suit ? n.rotationPitch : 0, 6);
            float turn = MathHelper.wrapDegrees(n.rotationYaw - l.yaw); l.yaw = n.rotationYaw;
            l.roll = to(l.roll, s == 0 ? 0 : MathHelper.clamp(turn * 7, -48, 48), 5);
            l.beat += suit ? 0 : s == Flyer.RISES ? .75F : s == Flyer.FLIES || s == Flyer.LANDS ? .5F : .08F;
            if (noppes.npcs.CustomNpcs.RwAnimCore != 1) { if (suit && s == Flyer.RISES) { n.world.spawnParticle(net.minecraft.util.EnumParticleTypes.CLOUD, n.posX, n.posY, n.posZ, 0, -.2, 0); } }
            else if (suit && s == Flyer.RISES) { for (int i = 0; i < 5; i++) { DragonClient.jet(n.posX, n.posY, n.posZ, .1F); } }
            else if (suit && (s == Flyer.GLIDES || s == Flyer.AIMS) && n.ticksExisted % 2 == 0) { DragonClient.thread(n.posX, n.posY + .2, n.posZ); }
        }
    }

    /** At the end of every ModelBiped.setRotationAngles. */
    public static void limbs(ModelBiped m, EntityNPCInterface n) {
        if (n.rwAir() == 0 || !(n.rwAirLook instanceof Look) || !flies(n)) { return; }
        Look l = of(n);
        float pt = Minecraft.getMinecraft().getRenderPartialTicks(), open = mix(l.was, l.open, pt), age = n.ticksExisted + pt, w = MathHelper.sin(age * .5F + n.getEntityId()) * .04F;
        int s = n.rwAir() & 7;
        if (n.rwAir() >> 4 == Flyer.WINGSUIT) {
            boolean kick = s == Flyer.DIVES;
            m.bipedRightArm.rotateAngleX = m.bipedLeftArm.rotateAngleX = kick ? .5F : 0; m.bipedRightArm.rotateAngleY = m.bipedLeftArm.rotateAngleY = 0;
            m.bipedRightArm.rotateAngleZ = .15F + 1.15F * open + w; m.bipedLeftArm.rotateAngleZ = -.15F - 1.15F * open - w;
            m.bipedRightLeg.rotateAngleX = kick ? -1.25F : .06F + w; m.bipedLeftLeg.rotateAngleX = kick ? -.95F : .06F - w;
            m.bipedRightLeg.rotateAngleZ = kick ? 0 : .26F * open; m.bipedLeftLeg.rotateAngleZ = kick ? 0 : -.26F * open;
            m.bipedRightLeg.rotateAngleY = m.bipedLeftLeg.rotateAngleY = 0;
        } else {
            m.bipedRightLeg.rotateAngleX = .3F + w * 2; m.bipedLeftLeg.rotateAngleX = .12F - w * 2; m.bipedRightLeg.rotateAngleZ = .05F; m.bipedLeftLeg.rotateAngleZ = -.05F;
            if (s == Flyer.DIVES) { m.bipedRightArm.rotateAngleX = -2.6F; m.bipedRightArm.rotateAngleZ = 0; }
            else if (n.swingProgress <= 0) { m.bipedRightArm.rotateAngleX = -.35F + w; m.bipedLeftArm.rotateAngleX = -.2F - w; m.bipedRightArm.rotateAngleZ = .2F; m.bipedLeftArm.rotateAngleZ = -.2F; }
        }
        // Lying on the air he looks ahead, not at the ground.
        m.bipedHead.rotateAngleX = -1.05F * mix(l.lieWas, l.lie, pt); m.bipedHead.rotateAngleY = 0;
        float aim = mix(l.aimWas, l.aim, pt);
        if (aim > .001F) { bow(m, n, l, pt, aim); }
        ModelBiped.copyModelAngles(m.bipedHead, m.bipedHeadwear);
    }

    /** M32: arms and head towards what he aims at, however his body leans just now. */
    private static void bow(ModelBiped m, EntityNPCInterface n, Look l, float pt, float aim) {
        double a = Math.toRadians(MathHelper.wrapDegrees(n.rotationYawHead - n.renderYawOffset)), p = Math.toRadians(n.rotationPitch), lie = mix(l.lieWas, l.lie, pt);
        double[] d = inBody(a, p, Math.toRadians(mix(l.rollWas, l.roll, pt)), Math.toRadians(-(lie * 78 + mix(l.pitchWas, l.pitch, pt) * lie)));
        float yaw = (float) d[0], up = (float) d[1] - 1.5708F;
        m.bipedRightArm.rotateAngleX = mix(m.bipedRightArm.rotateAngleX, up, aim); m.bipedLeftArm.rotateAngleX = mix(m.bipedLeftArm.rotateAngleX, up, aim);
        m.bipedRightArm.rotateAngleY = mix(m.bipedRightArm.rotateAngleY, yaw - .1F, aim); m.bipedLeftArm.rotateAngleY = mix(m.bipedLeftArm.rotateAngleY, yaw + .5F, aim);
        m.bipedRightArm.rotateAngleZ *= 1 - aim; m.bipedLeftArm.rotateAngleZ *= 1 - aim;
        m.bipedHead.rotateAngleX = mix(m.bipedHead.rotateAngleX, (float) d[1], aim); m.bipedHead.rotateAngleY = MathHelper.clamp(yaw, -1.4F, 1.4F) * aim;
    }
    /** A direction (to the right of his flight, downwards) as yaw and pitch of a body that is rolled and leans; radians. */
    static double[] inBody(double right, double down, double roll, double lean) {
        double x = Math.sin(right) * Math.cos(down), y = -Math.sin(down), z = -Math.cos(right) * Math.cos(down);
        double k = x * Math.cos(roll) + y * Math.sin(roll); y = y * Math.cos(roll) - x * Math.sin(roll); x = k;
        k = y * Math.cos(lean) + z * Math.sin(lean); z = z * Math.cos(lean) - y * Math.sin(lean); y = k;
        return new double[] {Math.atan2(x, -z), Math.asin(MathHelper.clamp(-y, -1, 1))};
    }

    /** The whole body, after it was turned to its yaw. */
    public static void root(EntityNPCInterface n) {
        if (n.rwAir() == 0 || !(n.rwAirLook instanceof Look) || n.rwCorpseLook != null) { return; }
        Look l = of(n);
        float pt = Minecraft.getMinecraft().getRenderPartialTicks(), lie = mix(l.lieWas, l.lie, pt), h = n.height * .55F;
        if (lie < .001F && l.roll == 0) { return; }
        GlStateManager.translate(0, h, 0);
        GlStateManager.rotate(mix(l.rollWas, l.roll, pt), 0, 0, 1);
        GlStateManager.rotate(-(lie * 78 + mix(l.pitchWas, l.pitch, pt) * lie), 1, 0, 0);
        GlStateManager.translate(0, -h, 0);
    }

    // ---- wings

    private static final List<EntityNPCInterface> DRAWN = new ArrayList<EntityNPCInterface>();
    @SubscribeEvent public void draw(RenderWorldLastEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) { return; }
        DRAWN.clear();
        Entity v = mc.getRenderViewEntity();
        for (Entity o : mc.world.loadedEntityList) {
            if (o instanceof EntityNPCInterface && ((EntityNPCInterface) o).rwAir() >> 4 != 0 && ((EntityNPCInterface) o).rwAir() >> 4 != Flyer.WYVERN && !o.isInvisible() && ((EntityNPCInterface) o).deathTime == 0 && !((EntityNPCInterface) o).isKilled() && o.getDistanceSq(v) < 160 * 160) { DRAWN.add((EntityNPCInterface) o); }
        }
        if (DRAWN.isEmpty()) { return; }
        float t = e.getPartialTicks(), bx = OpenGlHelper.lastBrightnessX, by = OpenGlHelper.lastBrightnessY;
        double cx = v.lastTickPosX + (v.posX - v.lastTickPosX) * t, cy = v.lastTickPosY + (v.posY - v.lastTickPosY) * t, cz = v.lastTickPosZ + (v.posZ - v.lastTickPosZ) * t;
        Tessellator ts = Tessellator.getInstance();
        BufferBuilder b = ts.getBuffer();
        GlStateManager.pushMatrix();
        GlStateManager.disableLighting(); GlStateManager.disableCull(); GlStateManager.enableBlend(); GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0); GlStateManager.alphaFunc(GL11.GL_GREATER, .3F); GlStateManager.enableAlpha();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
        mc.getTextureManager().bindTexture(WINGS);
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        for (EntityNPCInterface n : DRAWN) { wings(b, n, t, n.lastTickPosX + (n.posX - n.lastTickPosX) * t - cx, n.lastTickPosY + (n.posY - n.lastTickPosY) * t - cy, n.lastTickPosZ + (n.posZ - n.lastTickPosZ) * t - cz); }
        ts.draw();
        GlStateManager.alphaFunc(GL11.GL_GREATER, .1F); GlStateManager.disableBlend(); GlStateManager.enableCull(); GlStateManager.color(1, 1, 1, 1);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
        GlStateManager.popMatrix();
    }

    // The way from the model of a man (pixels, y down, looks to -z) into the world, as the game goes it.
    private static double ox, oy, oz, sr, cr, sp, cp, sy, cy, scale, half;
    private static float lr, lg, lb;
    private static BufferBuilder put(BufferBuilder b, double x, double y, double z) {
        x = -x * scale; y = (24.016 - y) * scale; z *= scale;
        y -= half;
        double k = y * cp - z * sp; z = y * sp + z * cp; y = k;
        k = x * cr - y * sr; y = x * sr + y * cr; x = k;
        y += half;
        return b.pos(ox + x * cy + z * sy, oy + y, oz - x * sy + z * cy);
    }
    private static void quad(BufferBuilder b, double[] p, double u0, double v0, double u1, double v1, float shade) {
        for (int i = 0; i < 4; i++) { put(b, p[i * 3], p[i * 3 + 1], p[i * 3 + 2]).tex(i == 0 || i == 3 ? u0 : u1, i < 2 ? v0 : v1).color(lr * shade, lg * shade, lb * shade, 1).endVertex(); }
    }

    private static void wings(BufferBuilder b, EntityNPCInterface n, float t, double x, double y, double z) {
        Look l = of(n);
        float lie = mix(l.lieWas, l.lie, t), open = mix(l.was, l.open, t), beat = mix(l.beatWas, l.beat, t);
        double yaw = Math.toRadians(180 - (n.prevRenderYawOffset + MathHelper.wrapDegrees(n.renderYawOffset - n.prevRenderYawOffset) * t)), roll = Math.toRadians(mix(l.rollWas, l.roll, t)), pitch = Math.toRadians(-(lie * 78 + mix(l.pitchWas, l.pitch, t) * lie));
        ox = x; oy = y; oz = z; sy = Math.sin(yaw); cy = Math.cos(yaw); sr = Math.sin(roll); cr = Math.cos(roll); sp = Math.sin(pitch); cp = Math.cos(pitch);
        scale = n.display.getSize() / 5.0 * .9375 / 16; half = n.height * .55;
        BlockPos p = new BlockPos(n.posX, n.posY + 1, n.posZ);
        float sky = n.world.getLightFor(EnumSkyBlock.SKY, p) / 15F * n.world.getSunBrightness(t), block = n.world.getLightFor(EnumSkyBlock.BLOCK, p) / 15F, light = .2F + .8F * Math.max(sky, block);
        int c = n.getFaction() == null ? 0xFFFFFF : n.getFaction().color;
        boolean suit = n.rwAir() >> 4 == Flyer.WINGSUIT;
        float much = suit ? .35F : .12F;
        lr = light * mix(1, (c >> 16 & 255) / 255F, much); lg = light * mix(1, (c >> 8 & 255) / 255F, much); lb = light * mix(1, (c & 255) / 255F, much);
        if (n.hurtTime > 0) { lg *= .5F; lb *= .5F; }
        if (suit) { suit(b, open); } else { feathers(b, open, beat, n.rwAir() & 7); }
    }

    /** Cloth between arms, body and legs, with a frame that reaches further than his hands. */
    private static void suit(BufferBuilder b, float open) {
        for (int s = -1; s <= 1; s += 2) {
            double a = .15 + 1.15 * open, hx = s * (5 + Math.sin(a) * 11), hy = 2 + Math.cos(a) * 11, tip = s * (5 + 22 * open), ty = 3 + 7 * (1 - open);
            double leg = .26 * open, fx = s * (2 + Math.sin(leg) * 12), fy = 12 + Math.cos(leg) * 11.5;
            // arm to body to foot, and the outer half to the end of the frame
            quad(b, new double[] {s * 3.6, .5, 2.1, hx, hy - 1.5, 1.2, hx * .8, hy + 11 * open + 2, 2.6, fx, fy, 1.6}, .5, 0, .25, .5, 1);
            quad(b, new double[] {hx, hy - 1.5, 1.2, tip, ty, .6, tip * .92, ty + 8.5 * open + 1, 2.2, hx * .8, hy + 11 * open + 2, 2.6}, .25, 0, 0, .5, .94F);
            // the frame
            quad(b, new double[] {s * 3.6, -.4, 2.3, tip, ty - .9, .7, tip, ty + .3, .5, s * 3.6, 1, 2.1}, .5, .5, .75, .56, 1);
        }
        double leg = .26 * open, fx = 2 + Math.sin(leg) * 12, fy = 12 + Math.cos(leg) * 11.5;
        quad(b, new double[] {-1.6, 11, 1.9, 1.6, 11, 1.9, fx, fy, 1.6, -fx, fy, 1.6}, .5, 0, .75, .5, 1.05F);
        // the charge on his back
        quad(b, new double[] {-1.8, 2, 3.6, 1.8, 2, 3.6, 1.8, 8, 3.6, -1.8, 8, 3.6}, .75, .5, .875, .75, 1);
        quad(b, new double[] {-1.8, 2, 2, -1.8, 2, 3.6, -1.8, 8, 3.6, -1.8, 8, 2}, .875, .5, 1, .75, .8F); quad(b, new double[] {1.8, 2, 2, 1.8, 2, 3.6, 1.8, 8, 3.6, 1.8, 8, 2}, .875, .5, 1, .75, .8F);
        quad(b, new double[] {-1.8, 2, 2, 1.8, 2, 2, 1.8, 2, 3.6, -1.8, 2, 3.6}, .875, .75, 1, .8, 1.1F);
    }

    /** Two joints; folded they hang behind him like a cloak. */
    private static void feathers(BufferBuilder b, float open, float beat, int state) {
        double flap = Math.sin(beat) * (state == Flyer.DIVES || state == 0 ? .05 : .62) * open, late = Math.sin(beat - .9) * (state == Flyer.DIVES || state == 0 ? .05 : .5) * open;
        for (int s = -1; s <= 1; s += 2) {
            // out to the side when open, back and together when folded; up and down with the beat
            double out = .25 + 1.05 * open, up = .35 * open + flap, up2 = .1 * open + late;
            double ux = Math.sin(out) * Math.cos(up), uy = -Math.sin(up), uz = Math.cos(out) * .8, wx = Math.sin(out * (state == Flyer.DIVES ? .55 : 1) - (1 - open) * .2) * Math.cos(up2), wy = -Math.sin(up2) + (1 - open) * .75, wz = Math.cos(out) * .9 * open + .05;
            double r = 14, q = 19, x0 = s * 1.5, y0 = 2, z0 = 2.2, x1 = x0 + s * ux * r, y1 = y0 + uy * r, z1 = z0 + uz * r * (.4 + .6 * open), x2 = x1 + s * wx * q, y2 = y1 + wy * q, z2 = z1 + wz * q * .5;
            double drop = 13, lean = 3 * open;
            quad(b, new double[] {x0, y0, z0, x1, y1, z1, x1 + s * (1 - open) * -2, y1 + drop + 2, z1 + lean, x0, y0 + drop, z0 + lean * .6}, 0, .5, .25, 1, 1);
            quad(b, new double[] {x1, y1, z1, x2, y2, z2, x2 - s * 2 * open, y2 + drop * (.35 + .4 * (1 - open)), z2 + lean, x1 + s * (1 - open) * -2, y1 + drop + 2, z1 + lean}, .25, .5, .5, 1, .97F);
        }
    }
}
