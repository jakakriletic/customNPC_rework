package noppes.npcs.rework.battle.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import noppes.npcs.entity.EntityNPCInterface;
import org.lwjgl.opengl.GL11;

/**
 * Pikes, three times as long as a man, instead of the item in his hands: upright on the march, level in the ranks. A pike
 * goes through his right hand and points where he looks, however his body turns, so those of a block lie side by side. All
 * together are one draw call; those of the dead lie on the field.
 */
final class Pikes {
    private static final double FAR = 176, BACK = 0.8, TIP = 4.35, THICK = 0.031;
    private static final int WOOD = 0x8C6339;

    private static final class Held { EntityNPCInterface npc; float light; int steel, cloth; }
    private static final class Fallen { double x, y, z, dx, dy, dz, tx, tz, floor; float size, light; int steel, cloth, at; }
    private static final List<Held> HELD = new ArrayList<Held>();
    private static final List<Fallen> FALLEN = new ArrayList<Fallen>();

    private Pikes() { }

    static void clear() { HELD.clear(); FALLEN.clear(); }

    static void tick(World w) {
        if (BattleClient.ticks % 10 == 5) {
            HELD.clear();
            for (Entity e : w.loadedEntityList) {
                if (!(e instanceof EntityNPCInterface) || !((EntityNPCInterface) e).rwPike || !e.isEntityAlive()) { continue; }
                Held h = new Held();
                h.npc = (EntityNPCInterface) e; h.light = Banners.light(w, e.posX, e.posY + 1.5, e.posZ);
                h.steel = steel(h.npc); h.cloth = cloth(h.npc);
                HELD.add(h);
            }
        }
        if (!FALLEN.isEmpty() && BattleClient.ticks - FALLEN.get(0).at > 1800) { FALLEN.remove(0); }
    }

    private static int cloth(EntityNPCInterface n) { return Math.floorMod(n.getEntityId(), 4) == 0 ? Banners.blend(n.getFaction().color, 0x2A2420, 0.22f) : -1; }

    private static int steel(EntityNPCInterface n) {
        net.minecraft.util.ResourceLocation id = n.getHeldItemMainhand().getItem().getRegistryName();
        String s = id == null ? "" : id.getResourcePath();
        return s.contains("gold") ? 0xF2CF4E : s.contains("diamond") ? 0x59DCD0 : s.contains("copper") ? 0xC9764B : s.contains("bronze") ? 0xB98B4A : s.contains("stone") ? 0x8B8B8B
                : s.contains("wood") ? 0x9A7646 : s.contains("netherite") ? 0x4A4448 : s.contains("obsidian") ? 0x3B2A52 : 0xD9DDE2;
    }

    static void fell(EntityNPCInterface n) {
        place(n, 1);
        java.util.Random r = n.getRNG();
        Fallen f = new Fallen();
        f.x = x + n.posX; f.y = y + n.posY; f.z = z + n.posZ; f.dx = dx; f.dy = dy; f.dz = dz; f.floor = n.getLowestRidingEntity().posY + 0.045 + r.nextFloat() * 0.03;
        double a = Math.atan2(dz, dx) + (dy > 0.9 ? r.nextDouble() * 6.28 : (r.nextDouble() - 0.5) * 0.9);
        f.tx = Math.cos(a); f.tz = Math.sin(a);
        f.size = size; f.light = Banners.light(n.world, n.posX, n.posY + 0.5, n.posZ); f.steel = steel(n); f.cloth = cloth(n); f.at = BattleClient.ticks;
        FALLEN.add(f);
        if (FALLEN.size() > 160) { FALLEN.remove(0); }
        for (int i = HELD.size() - 1; i >= 0; i--) { if (HELD.get(i).npc == n) { HELD.remove(i); } }
    }

    // ---- where a man holds it: palm from his feet (blocks) and direction

    private static double x, y, z, dx, dy, dz;
    private static float size;
    private static final float[] M = new float[9];

    private static void place(EntityNPCInterface n, float pt) {
        size = n.scaleY / 5.0F * n.display.getSize();
        double s = size / 16;
        float yaw = n.prevRenderYawOffset + MathHelper.wrapDegrees(n.renderYawOffset - n.prevRenderYawOffset) * pt;
        double right = 6.4, up = 12.6, back = -2.5, pitch = 88, side = 0, slide = 0, tilt = 0, roll = 0;
        Posture p = BattlePose.of(n);
        if (p != null && (p.stance & 7) == Posture.PIKE && !n.isRiding()) {
            float[] a = p.angles(), r = p.armR;
            Turn.matrix(r[3], r[4], r[5], M);
            double px = r[0] - M[0] + 9.5 * M[1], py = r[1] - M[3] + 9.5 * M[4], pz = r[2] - M[6] + 9.5 * M[7];
            right = -px; up = 24 - py; back = pz;
            // As BattlePose.root: about x and z, then the turn, then the step.
            tilt = -Math.toRadians(a[0]); roll = -Math.toRadians(a[2]);
            double c = Math.cos(roll), q = Math.sin(roll), h = right * c - up * q; up = right * q + up * c; right = h;
            c = Math.cos(tilt); q = Math.sin(tilt); h = up * c - back * q; back = up * q + back * c; up = h;
            double turn = -Math.toRadians(a[1]); c = Math.cos(turn); q = Math.sin(turn);
            h = right * c + back * q; back = -right * q + back * c; right = h;
            right -= a[Baked.POS]; up += a[Baked.POS + 1] - p.sink; back -= a[Baked.POS + 2];
            pitch = p.pike[0]; side = p.pike[1]; slide = p.pike[2];
        } else {
            float walk = Math.min(1, n.limbSwingAmount);
            pitch = 88 - 5 * walk + 2.5 * walk * Math.sin(n.limbSwing * 0.6662);
            back -= 1.5 * walk;
        }
        double cp = Math.cos(Math.toRadians(pitch)), sp = Math.sin(Math.toRadians(pitch)), ss = Math.sin(Math.toRadians(side)), cs = Math.cos(Math.toRadians(side));
        double lx = ss * cp, ly = sp, lz = -cs * cp, c = Math.cos(roll), q = Math.sin(roll), h = lx * c - ly * q;
        ly = lx * q + ly * c; lx = h;
        c = Math.cos(tilt); q = Math.sin(tilt); h = ly * c - lz * q; lz = ly * q + lz * c; ly = h;
        right = right * s + lx * slide * s; up = up * s + ly * slide * s; back = back * s + lz * slide * s;
        double t = Math.toRadians(180 - yaw), ct = Math.cos(t), st = Math.sin(t);
        x = right * ct + back * st; y = up; z = -right * st + back * ct;
        dx = lx * ct + lz * st; dy = ly; dz = -lx * st + lz * ct;
    }

    // ---- drawing

    private static BufferBuilder b;
    private static double ox, oy, oz, ax, ay, az, bx, by, bz;
    private static float red, green, blue;

    private static void color(int c, float k) { red = Math.min(1, (c >> 16 & 255) / 255f * k); green = Math.min(1, (c >> 8 & 255) / 255f * k); blue = Math.min(1, (c & 255) / 255f * k); }
    /** Along the pike, across it (a), across it the other way (b). */
    private static void at(double l, double a, double c) {
        b.pos(ox + dx * l + ax * a + bx * c, oy + dy * l + ay * a + by * c, oz + dz * l + az * a + bz * c).color(red, green, blue, 1).endVertex();
    }

    private static void rod(double from, double to, double r0, double r1, int c, float light) {
        for (int i = 0; i < 4; i++) {
            // Corners in turn; the sides are +b, -a, -b, +a.
            double a0 = i == 0 || i == 3 ? 1 : -1, c0 = i < 2 ? 1 : -1, a1 = i < 2 ? -1 : 1, c1 = i == 0 || i == 3 ? 1 : -1;
            color(c, light * (i == 0 ? 1f : i == 2 ? 0.6f : 0.8f));
            at(from, a0 * r0, c0 * r0); at(to, a0 * r1, c0 * r1); at(to, a1 * r1, c1 * r1); at(from, a1 * r0, c1 * r0);
        }
    }

    private static void pike(double away, float light, int steel, int cloth, double time, double k) {
        // Two directions square to it; b is up as far as it can be.
        double h = Math.sqrt(dx * dx + dz * dz);
        if (h < 1e-3) { ax = 1; ay = 0; az = 0; } else { ax = -dz / h; ay = 0; az = dx / h; }
        bx = ay * dz - az * dy; by = az * dx - ax * dz; bz = ax * dy - ay * dx;
        if (by < 0) { bx = -bx; by = -by; bz = -bz; }
        double t = THICK * k, tip = TIP * k, neck = tip - 0.5 * k;
        if (away > 72 * 72) { t *= 1.35; }
        rod(-BACK * k, neck, t * 1.1, t * 0.85, WOOD, light);
        color(steel, light); // leaf-shaped point, two blades crossed
        for (int i = 0; i < 2; i++) {
            double w = (i == 0 ? 0.075 : 0.032) * k, m = neck + 0.17 * k;
            if (i == 1) { color(steel, light * 0.78f); }
            at(neck - 0.04 * k, 0, 0); at(m, i == 0 ? w : 0, i == 0 ? 0 : w); at(tip, 0, 0); at(m, i == 0 ? -w : 0, i == 0 ? 0 : -w);
        }
        if (away > 56 * 56) { return; }
        rod(neck - 0.16 * k, neck + 0.05 * k, t * 1.35, t * 1.1, steel, light * 0.85f);
        if (cloth < 0) { return; }
        // A pennon: hangs from a level pike, flies from an upright one.
        double wind = Math.abs(dy), wx = 0.86 * wind, wy = -(1 - wind) - 0.18, wz = 0.5 * wind, wl = Math.sqrt(wx * wx + wy * wy + wz * wz), len = 0.62 * k, wide = 0.34 * k, from = neck - 0.2 * k;
        wx /= wl; wy /= wl; wz /= wl;
        double lx = 0, ly = 0, lz = 0;
        int parts = 3;
        for (int i = 0; i < parts; i++) {
            double u0 = i / (double) parts, u1 = (i + 1) / (double) parts, s1 = Math.sin(time * 0.33 - u1 * 4.5) * 0.10 * u1 * k;
            double nx = wx * len * u1 + ax * s1, ny = wy * len * u1, nz = wz * len * u1 + az * s1;
            color(cloth, light * (0.86f + 0.14f * (float) Math.sin(time * 0.33 - u1 * 4.5)));
            double w0 = wide * (1 - u0), w1 = wide * (1 - u1), m = from - wide / 2;
            put(m + w0 / 2, lx, ly, lz); put(m + w1 / 2, nx, ny, nz); put(m - w1 / 2, nx, ny, nz); put(m - w0 / 2, lx, ly, lz);
            lx = nx; ly = ny; lz = nz;
        }
    }
    private static void put(double l, double px, double py, double pz) { b.pos(ox + dx * l + px, oy + dy * l + py, oz + dz * l + pz).color(red, green, blue, 1).endVertex(); }

    static void draw(float pt) {
        if (HELD.isEmpty() && FALLEN.isEmpty()) { return; }
        Minecraft mc = Minecraft.getMinecraft();
        Entity cam = mc.getRenderViewEntity();
        if (cam == null) { return; }
        double cx = cam.lastTickPosX + (cam.posX - cam.lastTickPosX) * pt, cy = cam.lastTickPosY + (cam.posY - cam.lastTickPosY) * pt, cz = cam.lastTickPosZ + (cam.posZ - cam.lastTickPosZ) * pt;
        float time = BattleClient.time();
        GlStateManager.disableTexture2D(); GlStateManager.disableLighting(); GlStateManager.disableCull(); GlStateManager.disableBlend(); GlStateManager.enableDepth(); GlStateManager.depthMask(true);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        b = Tessellator.getInstance().getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (Held h : HELD) {
            EntityNPCInterface n = h.npc;
            if (!n.isEntityAlive() || n.isKilled() || n.isInvisibleToPlayer(mc.player) || n.display.getVisible() == 1 || !n.addedToChunk) { continue; }
            double nx = n.lastTickPosX + (n.posX - n.lastTickPosX) * pt - cx, ny = n.lastTickPosY + (n.posY - n.lastTickPosY) * pt - cy, nz = n.lastTickPosZ + (n.posZ - n.lastTickPosZ) * pt - cz;
            double away = nx * nx + ny * ny + nz * nz;
            if (away > FAR * FAR) { continue; }
            place(n, pt);
            ox = nx + x; oy = ny + y; oz = nz + z;
            pike(away, h.light, h.steel, h.cloth, time + n.getEntityId() * 7 % 61, size);
        }
        for (Fallen f : FALLEN) {
            double t = Math.min(1, (time - f.at) / 13), k = t * t;
            dx = f.dx * (1 - k) + f.tx * k; dy = f.dy * (1 - k); dz = f.dz * (1 - k) + f.tz * k;
            double l = Math.sqrt(dx * dx + dy * dy + dz * dz);
            dx /= l; dy /= l; dz /= l;
            ox = f.x - cx; oy = f.y + (f.floor - f.y) * k - cy; oz = f.z - cz;
            double away = ox * ox + oy * oy + oz * oz;
            if (away > FAR * FAR) { continue; }
            pike(away, f.light * 0.92f, f.steel, t < 1 ? f.cloth : -1, time, f.size);
        }
        Tessellator.getInstance().draw();
        GlStateManager.shadeModel(GL11.GL_FLAT); GlStateManager.enableCull(); GlStateManager.enableTexture2D(); GlStateManager.color(1, 1, 1, 1);
    }

    static int count() { return HELD.size(); }
}
