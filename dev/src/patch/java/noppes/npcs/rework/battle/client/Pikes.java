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
import noppes.npcs.rework.battle.PikeStyle;
import org.lwjgl.opengl.GL11;

/**
 * Pikes, three times as long as a man, instead of the item in his hands: upright on the march, level in the ranks. A pike
 * goes through his right hand and points where he looks, however his body turns, so those of a block lie side by side. It looks
 * like those of his army ({@link PikeStyle}) or like the item chosen for him ({@link PikeSprite}). Those of the dead lie on the field.
 */
final class Pikes {
    private static final double FAR = 176, THICK = 0.031;
    static final double BACK = 0.8, TIP = 4.35;
    private static final int WOOD = 0x8C6339;

    private static final class Held { EntityNPCInterface npc; float light; int steel, cloth, lit; PikeSprite sprite; }
    private static final class Fallen { double x, y, z, dx, dy, dz, rx, rz, tx, tz, floor; float size, light; int steel, cloth, at, lit, who; PikeStyle style; net.minecraft.item.ItemStack look; }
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
                h.lit = lit(w, e.posX, e.posY + 1.5, e.posZ); h.sprite = PikeSprite.of(PikeSprite.look(h.npc));
                HELD.add(h);
            }
        }
        if (!FALLEN.isEmpty() && BattleClient.ticks - FALLEN.get(0).at > 1800) { FALLEN.remove(0); }
    }

    private static int lit(World w, double x, double y, double z) { return w.getCombinedLight(new net.minecraft.util.math.BlockPos(x, y, z), 0); }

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
        f.x = x + n.posX; f.y = y + n.posY; f.z = z + n.posZ; f.dx = dx; f.dy = dy; f.dz = dz; f.rx = rx; f.rz = rz; f.look = PikeSprite.look(n); f.style = n.rwPikeStyle; f.who = n.getEntityId(); f.lit = lit(n.world, n.posX, n.posY + 0.5, n.posZ); f.floor = n.getLowestRidingEntity().posY + 0.045 + r.nextFloat() * 0.03;
        double a = Math.atan2(dz, dx) + (dy > 0.9 ? r.nextDouble() * 6.28 : (r.nextDouble() - 0.5) * 0.9);
        f.tx = Math.cos(a); f.tz = Math.sin(a);
        f.size = size; f.light = Banners.light(n.world, n.posX, n.posY + 0.5, n.posZ); f.steel = steel(n); f.cloth = cloth(n); f.at = BattleClient.ticks;
        FALLEN.add(f);
        if (FALLEN.size() > 160) { FALLEN.remove(0); }
        for (int i = HELD.size() - 1; i >= 0; i--) { if (HELD.get(i).npc == n) { HELD.remove(i); } }
    }

    // ---- where a man holds it: palm from his feet (blocks) and direction

    private static double x, y, z, dx, dy, dz;
    /** To his right, level: a pike with a hook has an upper side. */
    private static double rx, ry, rz;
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
        rx = ct; ry = 0; rz = -st;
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

    /** a: level, to his right; b: up in the head. Turned with the man, so that nothing flips when the pike is upright. */
    private static void axes() {
        double s = rx * dx + ry * dy + rz * dz;
        ax = rx - dx * s; ay = ry - dy * s; az = rz - dz * s;
        double l = Math.sqrt(ax * ax + ay * ay + az * az);
        if (l < 1e-4) { ax = 1; ay = az = 0; l = 1; }
        ax /= l; ay /= l; az /= l;
        bx = ay * dz - az * dy; by = az * dx - ax * dz; bz = ax * dy - ay * dx;
    }

    /** Two blades crossed: widest at m; w up and down, v to the sides. */
    private static void point(double from, double m, double to, double w, double v, int c, float light) {
        color(c, light); at(from, 0, 0); at(m, 0, w); at(to, 0, 0); at(m, 0, -w);
        color(c, light * 0.78f); at(from, 0, 0); at(m, v, 0); at(to, 0, 0); at(m, -v, 0);
    }
    /** A thorn from the shaft: root from..to, its end at l and c up (negative: down); side = level instead. */
    private static void thorn(double from, double to, double l, double c, boolean side, int col, float light) {
        color(col, light);
        for (int i = -1; i < 2; i += 2) {
            double t = i * 0.016 * size;
            if (side) { at(from, 0, t); at(to, 0, t); at(l, c, 0); at(l, c, 0); } else { at(from, t, 0); at(to, t, 0); at(l, 0, c); at(l, 0, c); }
        }
    }
    private static void ring(double l, double wide, double t, int c, float light) { rod(l - wide / 2, l + wide / 2, t, t, c, light); }

    private static void pike(PikeStyle style, int who, double away, float light, int steel, int cloth, double time, double k) {
        axes(); size = (float) k;
        double t = THICK * k, tip = TIP * k, neck = tip - 0.5 * k, end = -BACK * k;
        if (away > 72 * 72) { t *= 1.35; }
        boolean near = away < 56 * 56;
        // No two alike: each a little darker or lighter.
        float own = 0.9f + 0.2f * Math.floorMod(who * 37, 16) / 15f, sh = light * own;
        switch (style) {
            case ICE: {
                float glow = Math.max(light, 0.62f);
                rod(end, neck, t * 1.15, t * 0.95, 0x7FA9C6, Math.max(sh, 0.45f));
                point(neck - 0.12 * k, neck + 0.10 * k, tip + 0.12 * k, 0.085 * k, 0.05 * k, 0xDDF6FF, glow);
                if (!near) { return; }
                rod(neck - 0.02 * k, tip - 0.08 * k, t * 0.9, t * 0.15, 0x8FD8FF, glow);
                thorn(neck - 0.10 * k, neck + 0.04 * k, neck + 0.24 * k, 0.17 * k, false, 0xB9E9FF, glow); thorn(neck - 0.10 * k, neck + 0.04 * k, neck + 0.20 * k, -0.15 * k, false, 0xA6DDFA, glow);
                thorn(neck - 0.12 * k, neck, neck + 0.14 * k, 0.13 * k, true, 0xC8F0FF, glow); thorn(neck - 0.12 * k, neck, neck + 0.16 * k, -0.12 * k, true, 0xC8F0FF, glow);
                // Ice has run down the shaft and hangs from it.
                rod(neck - 0.62 * k, neck - 0.08 * k, t * 1.05, t * 1.75, 0xBFE6F7, glow * 0.95f);
                for (int i = 0; i < 5; i++) { double l = neck - (0.2 + i * 0.13 + 0.02 * Math.floorMod(who + i, 3)) * k; thorn(l, l + 0.05 * k, l + 0.02 * k, -(0.16 - i * 0.02) * k, false, 0xE6FAFF, glow); }
                for (int i = 0; i < 3; i++) { ring((0.75 + i * 0.85) * k, 0.10 * k, t * 1.4, 0xD2EFFA, glow * 0.95f); }
                break;
            }
            case IRON: {
                rod(end, neck, t * 1.2, t, 0x5B636C, sh);
                point(neck - 0.06 * k, neck + 0.13 * k, tip + 0.06 * k, 0.115 * k, 0.03 * k, 0xE3E8EE, light);
                if (!near) { return; }
                // Bands, long straps and two wings that stop who runs up the shaft.
                for (int i = 0; i < 5; i++) { ring((-0.35 + i * 0.85) * k, 0.07 * k, t * 1.6, 0xA9B1BA, light * 0.95f); }
                rod(neck - 0.75 * k, neck + 0.04 * k, t * 1.35, t * 1.45, 0xB4BCC5, light * 0.9f);
                thorn(neck - 0.16 * k, neck - 0.04 * k, neck + 0.02 * k, 0.19 * k, false, 0xCBD2D9, light); thorn(neck - 0.16 * k, neck - 0.04 * k, neck + 0.02 * k, -0.19 * k, false, 0xCBD2D9, light);
                point(end + 0.04 * k, end - 0.03 * k, end - 0.26 * k, 0.035 * k, 0.035 * k, 0xB4BCC5, light);
                break;
            }
            case WOOD: {
                // A young tree: thick below, the bark still on it, the end sharpened and hardened in fire.
                rod(end, 1.2 * k, t * 1.55, t * 1.4, 0x6B4A2B, sh); rod(1.2 * k, neck - 0.1 * k, t * 1.4, t * 1.2, 0xA9814E, sh);
                rod(neck - 0.1 * k, neck + 0.16 * k, t * 1.2, t * 0.85, 0xD9B982, light); rod(neck + 0.16 * k, tip - 0.06 * k, t * 0.85, t * 0.06, 0x33261C, light);
                if (!near) { return; }
                for (int i = 0; i < 4; i++) { ring((-0.16 + i * 0.09) * k, 0.055 * k, t * 1.85, i % 2 == 0 ? 0xCDB887 : 0xB49C6A, light); }
                for (int i = 0; i < 3; i++) { double l = (1.0 + i * 0.75 + 0.05 * Math.floorMod(who + i, 5)) * k; thorn(l, l + 0.06 * k, l + 0.13 * k, (i % 2 == 0 ? 0.1 : -0.09) * k, Math.floorMod(who + i, 2) == 0, 0x7E5A35, light); }
                ring(neck - 0.13 * k, 0.09 * k, t * 1.6, 0xCDB887, light);
                break;
            }
            case ROYAL: {
                rod(end, neck, t * 1.15, t * 0.95, 0x6A1F22, sh);
                point(neck - 0.05 * k, neck + 0.12 * k, tip + 0.08 * k, 0.10 * k, 0.035 * k, 0xFFDC63, light);
                if (!near) { return; }
                for (int i = 0; i < 6; i++) { ring((-0.4 + i * 0.7) * k, 0.045 * k, t * 1.5, 0xF2C94E, light); }
                thorn(neck - 0.08 * k, neck + 0.06 * k, neck + 0.22 * k, 0.17 * k, false, 0xF2C94E, light); thorn(neck - 0.08 * k, neck + 0.06 * k, neck + 0.22 * k, -0.17 * k, false, 0xF2C94E, light);
                rod(neck - 0.2 * k, neck + 0.04 * k, t * 1.7, t * 1.1, 0xF7D774, light);
                break;
            }
            case BLACK: {
                rod(end, neck, t * 1.15, t, 0x25222A, sh);
                point(neck - 0.05 * k, neck + 0.10 * k, tip + 0.10 * k, 0.08 * k, 0.04 * k, 0x565064, light);
                if (!near) { return; }
                // Barbs that look back.
                for (int i = 0; i < 3; i++) { double l = neck + (0.10 - i * 0.12) * k, h = (0.17 - i * 0.02) * k; thorn(l, l + 0.07 * k, l - 0.10 * k, h, false, 0x7A2A2E, light); thorn(l, l + 0.07 * k, l - 0.10 * k, -h, false, 0x494456, light); }
                for (int i = 0; i < 4; i++) { ring((-0.2 + i * 0.95) * k, 0.12 * k, t * 1.45, 0x4B1D21, light); }
                break;
            }
            case BRONZE: {
                rod(end, neck, t * 1.05, t * 0.9, 0x7A5230, sh);
                point(neck - 0.04 * k, neck + 0.2 * k, tip + 0.05 * k, 0.09 * k, 0.03 * k, 0xD9A055, light);
                point(end + 0.05 * k, end - 0.10 * k, end - 0.34 * k, 0.05 * k, 0.05 * k, 0xB98B4A, light);
                if (!near) { return; }
                rod(neck - 0.3 * k, neck + 0.06 * k, t * 1.5, t * 1.15, 0xB98B4A, light); ring(1.75 * k, 0.26 * k, t * 1.5, 0xC2914C, light);
                break;
            }
            case BONE: {
                rod(end, neck, t * 1.35, t * 1.1, 0x5C4632, sh);
                point(neck - 0.08 * k, neck + 0.08 * k, tip, 0.075 * k, 0.05 * k, 0xEFE6CC, light);
                if (!near) { return; }
                for (int i = 0; i < 4; i++) { double l = neck + (0.04 + i * 0.09) * k; thorn(l, l + 0.06 * k, l - 0.03 * k, (i % 2 == 0 ? 0.12 : -0.12) * k, false, 0xDCD0AE, light); }
                for (int i = 0; i < 4; i++) { ring(neck - (0.08 + i * 0.07) * k, 0.045 * k, t * 1.75, i % 2 == 0 ? 0x8A5A3A : 0xB08A5E, light); }
                break;
            }
            case HOOK: {
                rod(end, neck, t * 1.15, t * 0.95, WOOD, sh);
                point(neck, neck + 0.18 * k, tip + 0.08 * k, 0.05 * k, 0.03 * k, steel, light);
                // The blade above, the hook below.
                color(steel, light); at(neck - 0.22 * k, 0, 0.02 * k); at(neck - 0.30 * k, 0, 0.26 * k); at(neck + 0.16 * k, 0, 0.22 * k); at(neck + 0.08 * k, 0, 0.02 * k);
                if (!near) { return; }
                thorn(neck - 0.04 * k, neck + 0.08 * k, neck - 0.12 * k, -0.22 * k, false, steel, light); rod(neck - 0.5 * k, neck + 0.05 * k, t * 1.3, t * 1.2, steel, light * 0.85f);
                break;
            }
            default: {
                rod(end, neck, t * 1.1, t * 0.85, WOOD, sh);
                // Leaf-shaped point, two blades crossed.
                point(neck - 0.04 * k, neck + 0.17 * k, tip, 0.032 * k, 0.075 * k, steel, light);
                if (!near) { return; }
                rod(neck - 0.16 * k, neck + 0.05 * k, t * 1.35, t * 1.1, steel, light * 0.85f);
            }
        }
        if (cloth >= 0) { pennon(neck - (style == PikeStyle.ICE || style == PikeStyle.IRON || style == PikeStyle.BLACK ? 0.72 : 0.3) * k, light, cloth, time, k); }
    }

    private static final java.nio.FloatBuffer MATRIX = net.minecraft.client.renderer.GLAllocation.createDirectFloatBuffer(16);
    /** The picture of an item as his pike. */
    private static void picture(PikeSprite p, double away, int lit, float light, int cloth, double time, double k) {
        axes();
        double t = k * (away > 72 * 72 ? 1.5 : 1);
        MATRIX.clear();
        MATRIX.put((float) (dx * k)).put((float) (dy * k)).put((float) (dz * k)).put(0).put((float) (bx * t)).put((float) (by * t)).put((float) (bz * t)).put(0)
                .put((float) (ax * t)).put((float) (ay * t)).put((float) (az * t)).put(0).put((float) ox).put((float) oy).put((float) oz).put(1).flip();
        net.minecraft.client.renderer.OpenGlHelper.setLightmapTextureCoords(net.minecraft.client.renderer.OpenGlHelper.lightmapTexUnit, lit & 0xffff, lit >> 16);
        GlStateManager.pushMatrix(); GlStateManager.multMatrix(MATRIX);
        p.draw(away < 40 * 40);
        GlStateManager.popMatrix();
        if (cloth >= 0 && away < 56 * 56) { pennon((TIP - 1.15) * k, light, cloth, time, k); }
    }

    private static void pennon(double from, float light, int cloth, double time, double k) {
        // A pennon: hangs from a level pike, flies from an upright one.
        double wind = Math.abs(dy), wx = 0.86 * wind, wy = -(1 - wind) - 0.18, wz = 0.5 * wind, wl = Math.sqrt(wx * wx + wy * wy + wz * wz), len = 0.62 * k, wide = 0.34 * k;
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

    /** On a screen: level, the head to the right, its upper side up. */
    static void show(String look, PikeStyle own, double left, double top, double length) {
        double k = length / (BACK + TIP + 0.4);
        PikeSprite p = PikeSprite.of(PikeSprite.item(look));
        PikeStyle style = PikeStyle.of(look);
        GlStateManager.pushMatrix(); GlStateManager.translate(left + (BACK + 0.35) * k, top, 100); GlStateManager.scale(1, -1, 1);
        GlStateManager.disableLighting(); GlStateManager.disableCull(); GlStateManager.disableBlend(); GlStateManager.enableAlpha(); GlStateManager.enableDepth(); GlStateManager.shadeModel(GL11.GL_SMOOTH); GlStateManager.color(1, 1, 1, 1);
        dx = 1; dy = dz = 0; rx = ry = 0; rz = 1; ox = oy = oz = 0;
        if (p != null) {
            GlStateManager.enableTexture2D(); Minecraft.getMinecraft().getTextureManager().bindTexture(net.minecraft.client.renderer.texture.TextureMap.LOCATION_BLOCKS_TEXTURE);
            GlStateManager.scale(k, k, k); p.draw(true);
        } else {
            GlStateManager.disableTexture2D();
            b = Tessellator.getInstance().getBuffer(); b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
            pike(style == null ? own : style, 0, 0, 1, 0xD9DDE2, -1, 0, k);
            Tessellator.getInstance().draw();
            GlStateManager.enableTexture2D();
        }
        GlStateManager.shadeModel(GL11.GL_FLAT); GlStateManager.disableDepth(); GlStateManager.color(1, 1, 1, 1);
        GlStateManager.popMatrix();
    }

    static void draw(float pt) {
        if (HELD.isEmpty() && FALLEN.isEmpty()) { return; }
        Minecraft mc = Minecraft.getMinecraft();
        Entity cam = mc.getRenderViewEntity();
        if (cam == null) { return; }
        double cx = cam.lastTickPosX + (cam.posX - cam.lastTickPosX) * pt, cy = cam.lastTickPosY + (cam.posY - cam.lastTickPosY) * pt, cz = cam.lastTickPosZ + (cam.posZ - cam.lastTickPosZ) * pt;
        float time = BattleClient.time();
        GlStateManager.disableLighting(); GlStateManager.disableCull(); GlStateManager.disableBlend(); GlStateManager.enableDepth(); GlStateManager.depthMask(true);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        // Pictures are drawn at once, one list for each; rods and pennons are gathered and come after them.
        mc.entityRenderer.enableLightmap(); GlStateManager.enableTexture2D(); GlStateManager.enableAlpha(); GlStateManager.alphaFunc(516, 0.1f);
        net.minecraft.util.ResourceLocation atlas = net.minecraft.client.renderer.texture.TextureMap.LOCATION_BLOCKS_TEXTURE;
        mc.getTextureManager().bindTexture(atlas); mc.getTextureManager().getTexture(atlas).setBlurMipmap(false, false);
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
            if (h.sprite != null) { picture(h.sprite, away, h.lit, h.light, h.cloth, time + n.getEntityId() * 7 % 61, size); }
            else { pike(n.rwPikeStyle, n.getEntityId(), away, h.light, h.steel, h.cloth, time + n.getEntityId() * 7 % 61, size); }
        }
        for (Fallen f : FALLEN) {
            double t = Math.min(1, (time - f.at) / 13), k = t * t;
            dx = f.dx * (1 - k) + f.tx * k; dy = f.dy * (1 - k); dz = f.dz * (1 - k) + f.tz * k;
            double l = Math.sqrt(dx * dx + dy * dy + dz * dz);
            dx /= l; dy /= l; dz /= l;
            ox = f.x - cx; oy = f.y + (f.floor - f.y) * k - cy; oz = f.z - cz;
            double away = ox * ox + oy * oy + oz * oz;
            if (away > FAR * FAR) { continue; }
            PikeSprite p = f.look.isEmpty() ? null : PikeSprite.of(f.look);
            rx = f.rx * (1 - k); ry = k; rz = f.rz * (1 - k); // it comes to lie flat
            if (p != null) { picture(p, away, f.lit, f.light * 0.92f, t < 1 ? f.cloth : -1, time, f.size); }
            else { pike(f.style, f.who, away, f.light * 0.92f, f.steel, t < 1 ? f.cloth : -1, time, f.size); }
        }
        mc.getTextureManager().bindTexture(atlas); mc.getTextureManager().getTexture(atlas).restoreLastBlurMipmap();
        mc.entityRenderer.disableLightmap(); GlStateManager.color(1, 1, 1, 1); GlStateManager.disableTexture2D();
        Tessellator.getInstance().draw();
        GlStateManager.shadeModel(GL11.GL_FLAT); GlStateManager.enableCull(); GlStateManager.enableTexture2D(); GlStateManager.color(1, 1, 1, 1);
    }

    static int count() { return HELD.size(); }
}
