package noppes.npcs.rework.battle.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;
import org.lwjgl.opengl.GL11;

/**
 * The colours of an army: every so many men one carries a banner on his back, in the colour of his faction and with its
 * arms. It waves, streams as he runs, leans as he leans, and falls with him and lies on the field. All banners together are
 * one draw call, so they stand above the crowd as far as one sees it.
 */
final class Banners {
    private static final double FAR = 176;
    private static final int COLS = 5, ROWS = 7;
    private static final double WIDE = 1.02, LONG = 1.62, TOP = 4.02;
    /** Second colours, by faction. */
    private static final int[] METAL = {0xE9C64A, 0xEDEDED, 0xE4E6EC, 0x1E1E22, 0xE9C64A};

    private static final class Held { EntityNPCInterface npc; float light = 1; }
    private static final class Fallen { double x, y, z; float yaw, light, size, side; int color, arms, at; }
    private static final List<Held> HELD = new ArrayList<Held>();
    private static final List<Fallen> FALLEN = new ArrayList<Fallen>();

    private Banners() { }

    static void clear() { HELD.clear(); FALLEN.clear(); }

    /** Every tick, also without a battle: a marching army has its banners too. */
    static void tick(World w) {
        if (BattleClient.ticks % 10 == 0) {
            HELD.clear();
            if (CustomNpcs.RwBattleBanners > 0) {
                for (Entity e : w.loadedEntityList) {
                    if (!(e instanceof EntityNPCInterface) || !((EntityNPCInterface) e).rwBanner || !e.isEntityAlive()) { continue; }
                    Held h = new Held();
                    h.npc = (EntityNPCInterface) e; h.light = light(w, e.posX, e.posY + 2.5, e.posZ);
                    HELD.add(h);
                }
            }
        }
        if (!FALLEN.isEmpty() && BattleClient.ticks - FALLEN.get(0).at > 1800) { FALLEN.remove(0); }
    }

    static float light(World w, double x, double y, double z) {
        BlockPos at = new BlockPos(x, y, z);
        return 0.25f + 0.75f * Math.max(w.getLightFor(EnumSkyBlock.BLOCK, at) / 15f, w.getLightFor(EnumSkyBlock.SKY, at) / 15f * w.getSunBrightness(1));
    }

    static void fell(EntityNPCInterface npc) {
        Fallen f = new Fallen();
        f.x = npc.posX; f.y = npc.getLowestRidingEntity().posY; f.z = npc.posZ; f.yaw = npc.renderYawOffset; f.at = BattleClient.ticks;
        f.size = size(npc); f.color = npc.getFaction().color; f.arms = npc.getFaction().id; f.light = light(npc.world, f.x, f.y + 0.5, f.z);
        f.side = (npc.getEntityId() & 1) == 0 ? 1 : -1;
        FALLEN.add(f);
        if (FALLEN.size() > 40) { FALLEN.remove(0); }
        for (int i = HELD.size() - 1; i >= 0; i--) { if (HELD.get(i).npc == npc) { HELD.remove(i); } }
    }

    private static float size(EntityNPCInterface npc) { return npc.scaleY / 5.0F * npc.display.getSize(); }

    // ---- one banner: a frame of its own (x to his left, y up, z back), turned by m, at o

    private static final float[] M = new float[9], TILT = new float[9], YAW = new float[9];
    private static double ox, oy, oz;
    private static float size, red, green, blue;
    private static BufferBuilder b;

    private static void at(double x, double y, double z) {
        x *= size; y *= size; z *= size;
        b.pos(ox + M[0] * x + M[1] * y + M[2] * z, oy + M[3] * x + M[4] * y + M[5] * z, oz + M[6] * x + M[7] * y + M[8] * z).color(red, green, blue, 1).endVertex();
    }
    private static void color(int c, float k) { red = Math.min(1, (c >> 16 & 255) / 255f * k); green = Math.min(1, (c >> 8 & 255) / 255f * k); blue = Math.min(1, (c & 255) / 255f * k); }

    private static void bar(double x0, double y0, double z0, double x1, double y1, double z1, int c, float light) {
        color(c, light * 0.72f);
        at(x0, y0, z0); at(x0, y1, z0); at(x0, y1, z1); at(x0, y0, z1);
        at(x1, y0, z0); at(x1, y1, z0); at(x1, y1, z1); at(x1, y0, z1);
        color(c, light * 0.9f);
        at(x0, y0, z0); at(x1, y0, z0); at(x1, y1, z0); at(x0, y1, z0);
        at(x0, y0, z1); at(x1, y0, z1); at(x1, y1, z1); at(x0, y1, z1);
        color(c, light);
        at(x0, y1, z0); at(x1, y1, z0); at(x1, y1, z1); at(x0, y1, z1);
    }

    /** Is this field of the cloth in the second colour? */
    private static boolean charge(int arms, int c, int r) {
        switch (Math.floorMod(arms, 6)) {
            case 0: return c == 2 || r == 2;                              // cross
            case 1: return r == 1 || r == 3 || r == 5;                    // bars
            case 2: return Math.abs(c - 2) == (r + 1) / 2 - 1 || Math.abs(c - 2) == (r + 1) / 2 - 2; // chevron
            case 3: return c == 1 || c == 3;                              // pales
            case 4: return (c + r) % 4 < 2;                               // bend
            default: return (c < 2) == (r < 3) && c != 2;                 // quarters
        }
    }

    private static void banner(int color, int arms, float light, double time, double stream, double calm) {
        int second = METAL[Math.floorMod(arms, METAL.length)];
        // far too bright colours of the faction list look like plastic
        color = blend(color, 0x2A2420, 0.22f);
        double top = TOP + 0.02, back = 0.21;
        bar(-0.035, 0.75, back - 0.035, 0.035, TOP + 0.22, back + 0.035, 0x6B4A2B, light);
        bar(-WIDE / 2 - 0.05, top - 0.03, back + 0.03, WIDE / 2 + 0.05, top + 0.03, back + 0.09, 0x7A5632, light);
        bar(-0.055, TOP + 0.22, back - 0.055, 0.055, TOP + 0.36, back + 0.055, 0xD9B545, light);
        double z0 = back + 0.06;
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                if (r == ROWS - 1 && c == 2) { continue; } // forked end
                double u0 = c / (double) COLS, u1 = (c + 1) / (double) COLS, v0 = r / (double) ROWS, v1 = (r + 1) / (double) ROWS;
                double low = r == ROWS - 1 ? (c == 0 || c == 4 ? 0 : -0.45 / ROWS) : 0;
                double a = wave(u0, v0, time, stream, calm), d = wave(u0, v1, time, stream, calm);
                float shade = (float) (0.92 + Math.max(-0.22, Math.min(0.2, (d - a) * 1.6 - stream * 0.15)));
                color(charge(arms, c, r) ? second : color, light * shade);
                corner(u0, v0, z0, time, stream, calm); corner(u1, v0, z0, time, stream, calm); corner(u1, v1 + low, z0, time, stream, calm); corner(u0, v1 + (c == 2 ? 0 : low), z0, time, stream, calm);
            }
        }
    }

    private static void corner(double u, double v, double z0, double time, double stream, double calm) {
        // Blown back it also rises: the cloth keeps its length.
        double out = wave(u, v, time, stream, calm), up = Math.min(0.75, Math.abs(stream) * 0.45) * v * v;
        at((u - 0.5) * WIDE, TOP - v * LONG + up * LONG * 0.55, z0 + out);
    }

    private static double wave(double u, double v, double time, double stream, double calm) {
        return v * (0.03 + stream * 0.75) + calm * v * (Math.sin(time * 0.21 + v * 4.2 + u * 1.7) * 0.085 + Math.sin(time * 0.37 + v * 7.1 - u * 2.3) * 0.035 * (1 + stream * 2));
    }

    static int blend(int a, int c, float k) {
        int r = (int) ((a >> 16 & 255) * (1 - k) + (c >> 16 & 255) * k), g = (int) ((a >> 8 & 255) * (1 - k) + (c >> 8 & 255) * k), bl = (int) ((a & 255) * (1 - k) + (c & 255) * k);
        return r << 16 | g << 8 | bl;
    }

    /** Frame of a figure that looks to yaw, leaning forward and to the side (degrees). */
    private static void frame(float yaw, float lean, float side) {
        float a = (float) Math.toRadians(-yaw);
        Turn.matrix(0, a, 0, YAW);
        Turn.matrix((float) Math.toRadians(lean), 0, (float) Math.toRadians(side), TILT);
        // his back is -z in the world when he looks to +z
        for (int r = 0; r < 3; r++) { TILT[r * 3 + 2] = -TILT[r * 3 + 2]; }
        Turn.times(YAW, TILT, M);
    }

    static void draw(float pt) {
        if (HELD.isEmpty() && FALLEN.isEmpty()) { return; }
        Minecraft mc = Minecraft.getMinecraft();
        Entity cam = mc.getRenderViewEntity();
        if (cam == null) { return; }
        double cx = cam.lastTickPosX + (cam.posX - cam.lastTickPosX) * pt, cy = cam.lastTickPosY + (cam.posY - cam.lastTickPosY) * pt, cz = cam.lastTickPosZ + (cam.posZ - cam.lastTickPosZ) * pt;
        float time = BattleClient.time();
        GlStateManager.pushMatrix();
        GlStateManager.disableTexture2D(); GlStateManager.disableLighting(); GlStateManager.disableCull(); GlStateManager.disableBlend(); GlStateManager.enableDepth(); GlStateManager.depthMask(true);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (Held h : HELD) {
            EntityNPCInterface n = h.npc;
            if (!n.isEntityAlive() || n.isKilled() || n.isInvisibleToPlayer(mc.player) || n.display.getVisible() == 1 || !n.addedToChunk) { continue; }
            double x = n.lastTickPosX + (n.posX - n.lastTickPosX) * pt - cx, y = n.lastTickPosY + (n.posY - n.lastTickPosY) * pt - cy, z = n.lastTickPosZ + (n.posZ - n.lastTickPosZ) * pt - cz;
            if (x * x + y * y + z * z > FAR * FAR) { continue; }
            float yaw = n.prevRenderYawOffset + MathHelper.wrapDegrees(n.renderYawOffset - n.prevRenderYawOffset) * pt, lean = 0, side = 0;
            double by = 0;
            Posture p = BattlePose.of(n);
            if (p != null) {
                float[] a = p.angles();
                lean = a[3] * 0.3f + a[0]; side = -a[5] * 0.25f - a[2];
                if (!n.isRiding()) { by = (a[Baked.POS + 1] - p.sink) / 16.0; yaw += a[1] * 0.6f; }
            }
            Entity on = n.getLowestRidingEntity();
            double v = MathHelper.sqrt((on.posX - on.lastTickPosX) * (on.posX - on.lastTickPosX) + (on.posZ - on.lastTickPosZ) * (on.posZ - on.lastTickPosZ));
            size = size(n);
            // Over his own shoulders, leaning about his hips.
            float[] none = M;
            frame(yaw, lean, side);
            double hip = 0.75 * size + (n.isRiding() ? -0.1 : by);
            ox = x - none[1] * 0.75 * size; oy = y + hip - none[4] * 0.75 * size + (n.isRiding() ? 0.1 : 0); oz = z - none[7] * 0.75 * size;
            banner(n.getFaction().color, n.getFaction().id, h.light, time + n.getEntityId() * 13 % 97, Math.min(1, v * 2.4), 1);
        }
        for (Fallen f : FALLEN) {
            double x = f.x - cx, y = f.y - cy, z = f.z - cz;
            if (x * x + y * y + z * z > FAR * FAR) { continue; }
            double t = Math.min(1, (time - f.at) / 17), fall = t * t;
            if (time - f.at > 17 && time - f.at < 24) { fall = 1 - 0.05 * Math.sin((time - f.at - 17) / 7 * Math.PI); }
            size = f.size;
            frame(f.yaw, (float) (-87 * fall), (float) (f.side * 14 * fall));
            // The foot of the pole slides down from his back to the ground.
            ox = x - M[1] * 0.75 * size * (1 - fall); oy = y + 0.75 * size * (1 - fall) - M[4] * 0.75 * size + 0.05 + 0.18 * fall; oz = z - M[7] * 0.75 * size * (1 - fall);
            banner(f.color, f.arms, f.light, 0, 0, 1 - fall * 0.8);
        }
        Tessellator.getInstance().draw();
        GlStateManager.shadeModel(GL11.GL_FLAT); GlStateManager.enableCull(); GlStateManager.enableTexture2D(); GlStateManager.color(1, 1, 1, 1);
        GlStateManager.popMatrix();
    }
}
