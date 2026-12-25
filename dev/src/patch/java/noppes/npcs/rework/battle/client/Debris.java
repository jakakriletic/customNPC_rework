package noppes.npcs.rework.battle.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.battle.BattleNet;
import org.lwjgl.opengl.GL11;

/**
 * Pieces of armour, splinters, sparks, dust, and the helmets and weapons of the fallen. No entities and no particles of the
 * game: plain numbers, moved once a tick and drawn in three draw calls (whole items apart, few and near).
 */
final class Debris {
    private static final int PLATE = 0, DROP = 1, SPARK = 2, DUST = 3, ITEM = 4;
    private static final class Piece {
        int kind, age, life, color;
        double x, y, z, px, py, pz, vx, vy, vz;
        float w, h, d, ax, ay, az, sx, sy, sz, light = 1;
        boolean lies;
        ItemStack stack;
    }
    private static final List<Piece> ALL = new ArrayList<Piece>();
    private static final Random R = new Random();
    private static final Map<Item, Integer> COLORS = new HashMap<Item, Integer>();
    private static int items, dusts;
    private static DynamicTexture soft;

    private Debris() { }

    static boolean empty() { return ALL.isEmpty(); }
    static int count() { return ALL.size(); }
    static void clear() { ALL.clear(); items = 0; }

    // ---- where they come from

    private static double away(Entity e) { Entity me = Minecraft.getMinecraft().getRenderViewEntity(); return me == null ? 1e9 : e.getDistance(me); }
    private static double r(double by) { return (R.nextDouble() - 0.5) * 2 * by; }

    private static Piece make(int kind, double x, double y, double z, int life) {
        int most = CustomNpcs.RwBattleDebris;
        if (most <= 0) { return null; }
        if (ALL.size() >= most) {
            // The oldest that lies about makes room.
            Piece old = ALL.remove(0);
            if (old.kind == ITEM) { items--; }
        }
        Piece p = new Piece();
        p.kind = kind; p.x = p.px = x; p.y = p.py = y; p.z = p.pz = z; p.life = life;
        ALL.add(p);
        return p;
    }

    static void happened(Entity e, int code) {
        double d = away(e);
        if (d > 48 || CustomNpcs.RwBattleDebris <= 0) { return; }
        boolean close = d < 24;
        double h = e.height;
        if (code == BattleNet.WARDED) {
            double[] f = ahead(e, 0.55);
            int n = close ? 9 : 4;
            for (int i = 0; i < n; i++) { spark(f[0], e.posY + h * 0.72, f[1]); }
            if (R.nextInt(3) == 0) { shards(e, 2, EntityEquipmentSlot.OFFHAND, 0.75); }
        } else if (code == BattleNet.HIT) {
            if (close) { drops(e, 2 + R.nextInt(2)); }
            if (R.nextInt(3) == 0) { shards(e, 1 + R.nextInt(2), EntityEquipmentSlot.CHEST, 0.7); }
        } else if (code == BattleNet.HIT_HARD) {
            if (close) { drops(e, 4); }
            shards(e, 2 + R.nextInt(3), EntityEquipmentSlot.CHEST, 0.75);
            if (close) { dust(e.posX, e.posY, e.posZ, 1); }
        } else if (code >= BattleNet.FELL && e instanceof EntityNPCInterface) {
            EntityNPCInterface npc = (EntityNPCInterface) e;
            int lost = code - BattleNet.FELL;
            shards(e, 3 + R.nextInt(4), EntityEquipmentSlot.CHEST, 0.7);
            if (close) { drops(e, 5); }
            if ((lost & 1) != 0 && !npc.rwPike) { item(npc.getHeldItemMainhand(), e, 0.9); }
            if ((lost & 2) != 0) { item(npc.getItemStackFromSlot(EntityEquipmentSlot.HEAD), e, 1.6); }
            if ((lost & 4) != 0) { item(npc.getHeldItemOffhand(), e, 0.9); }
            dust(e.posX, e.posY, e.posZ, close ? 4 : 2);
        }
    }

    private static double[] ahead(Entity e, double by) {
        double a = Math.toRadians(e.rotationYaw);
        return new double[] {e.posX - Math.sin(a) * by + r(0.15), e.posZ + Math.cos(a) * by + r(0.15)};
    }

    private static void spark(double x, double y, double z) {
        Piece p = make(SPARK, x, y + r(0.1), z, 5 + R.nextInt(7));
        if (p == null) { return; }
        p.vx = r(0.17); p.vy = 0.02 + R.nextDouble() * 0.17; p.vz = r(0.17);
        p.color = R.nextInt(3) == 0 ? 0xFFFFFF : R.nextInt(2) == 0 ? 0xFFD98A : 0xFFB347;
        p.w = 0.012f + R.nextFloat() * 0.01f;
    }

    private static void drops(Entity e, int n) {
        if (CustomNpcs.RwBattleBlood != 1) { return; }
        for (int i = 0; i < n; i++) {
            Piece p = make(DROP, e.posX + r(0.2), e.posY + e.height * (0.55 + 0.3 * R.nextDouble()), e.posZ + r(0.2), 60 + R.nextInt(60));
            if (p == null) { return; }
            p.vx = r(0.09); p.vy = 0.04 + R.nextDouble() * 0.12; p.vz = r(0.09);
            p.w = p.h = p.d = 0.022f + R.nextFloat() * 0.022f;
            p.color = 0x6E1010 + (R.nextInt(24) << 16);
        }
    }

    private static void shards(Entity e, int n, EntityEquipmentSlot from, double at) {
        if (!(e instanceof EntityNPCInterface)) { return; }
        EntityNPCInterface npc = (EntityNPCInterface) e;
        ItemStack s = npc.getItemStackFromSlot(from);
        if (from == EntityEquipmentSlot.CHEST && (s.isEmpty() || R.nextInt(3) == 0)) {
            ItemStack o = npc.getItemStackFromSlot(R.nextBoolean() ? EntityEquipmentSlot.HEAD : EntityEquipmentSlot.LEGS);
            if (!o.isEmpty()) { s = o; }
        }
        if (s.isEmpty()) { return; }
        int color = color(s);
        for (int i = 0; i < n; i++) {
            Piece p = make(PLATE, e.posX + r(0.25), e.posY + e.height * at + r(0.2), e.posZ + r(0.25), 140 + R.nextInt(160));
            if (p == null) { return; }
            double a = R.nextDouble() * 6.283, v = 0.05 + R.nextDouble() * 0.13;
            p.vx = Math.cos(a) * v; p.vz = Math.sin(a) * v; p.vy = 0.10 + R.nextDouble() * 0.20;
            p.w = 0.05f + R.nextFloat() * 0.09f; p.h = 0.014f + R.nextFloat() * 0.016f; p.d = 0.04f + R.nextFloat() * 0.08f;
            tumble(p, 34);
            int k = 200 + R.nextInt(76); // each a little lighter or darker
            p.color = Math.min(255, (color >> 16 & 255) * k / 240) << 16 | Math.min(255, (color >> 8 & 255) * k / 240) << 8 | Math.min(255, (color & 255) * k / 240);
        }
    }

    private static void tumble(Piece p, float v) {
        p.ax = R.nextFloat() * 360; p.ay = R.nextFloat() * 360; p.az = R.nextFloat() * 360;
        p.sx = (float) r(v); p.sy = (float) r(v); p.sz = (float) r(v);
    }

    /** A whole helmet, weapon or shield flies off and stays on the ground for a while. */
    private static void item(ItemStack s, Entity e, double up) {
        if (s.isEmpty()) { return; }
        if (items >= 70) {
            for (int i = 0; i < ALL.size(); i++) { if (ALL.get(i).kind == ITEM) { ALL.remove(i); items--; break; } }
        }
        Piece p = make(ITEM, e.posX + r(0.2), e.posY + up, e.posZ + r(0.2), 700 + R.nextInt(500));
        if (p == null) { return; }
        items++;
        p.stack = s.copy();
        double a = R.nextDouble() * 6.283, v = 0.07 + R.nextDouble() * 0.14;
        p.vx = Math.cos(a) * v; p.vz = Math.sin(a) * v; p.vy = 0.24 + R.nextDouble() * 0.20;
        tumble(p, 30);
    }

    static void dust(double x, double y, double z, int n) {
        for (int i = 0; i < n; i++) {
            Piece p = make(DUST, x + r(0.35), y + 0.08 + R.nextDouble() * 0.15, z + r(0.35), 26 + R.nextInt(34));
            if (p == null) { return; }
            p.vx = r(0.025); p.vz = r(0.025); p.vy = 0.008 + R.nextDouble() * 0.016;
            p.w = 0.34f + R.nextFloat() * 0.5f;
            int g = ground(x, y, z);
            p.color = g;
        }
    }

    /** Dust has the colour of the ground, paler. */
    private static int ground(double x, double y, double z) {
        BlockPos at = new BlockPos(x, y - 0.3, z);
        IBlockState s = BattleClient.world.getBlockState(at);
        if (s.getMaterial() == Material.GRASS || s.getMaterial() == Material.GROUND) { return 0x9C8B6C; }
        int c = s.getMapColor(BattleClient.world, at).colorValue;
        return c == 0 ? 0x9C8B6C : ((c >> 16 & 255) + 160) / 2 << 16 | ((c >> 8 & 255) + 150) / 2 << 8 | ((c & 255) + 130) / 2;
    }

    /** Middle colour of the picture of an item; the dye of leather. */
    private static int color(ItemStack s) {
        if (s.getItem() instanceof ItemArmor && ((ItemArmor) s.getItem()).hasColor(s)) { return ((ItemArmor) s.getItem()).getColor(s); }
        Integer known = COLORS.get(s.getItem());
        if (known != null) { return known; }
        int out = 0xB4B4B8;
        try {
            TextureAtlasSprite t = Minecraft.getMinecraft().getRenderItem().getItemModelWithOverrides(s, null, null).getParticleTexture();
            if (t != null && t.getFrameCount() > 0) {
                long red = 0, green = 0, blue = 0, n = 0;
                for (int c : t.getFrameTextureData(0)[0]) { if (c >>> 24 > 128) { red += c >> 16 & 255; green += c >> 8 & 255; blue += c & 255; n++; } }
                if (n > 8) { out = (int) (red / n) << 16 | (int) (green / n) << 8 | (int) (blue / n); }
            }
        } catch (RuntimeException e) { out = 0xB4B4B8; }
        COLORS.put(s.getItem(), out);
        return out;
    }

    // ---- every tick

    static void tick() {
        Entity me = Minecraft.getMinecraft().getRenderViewEntity();
        if (me != null && CustomNpcs.RwBattleDebris > 0) {
            for (Posture p : BattleClient.MEN.values()) { // running men and horses raise dust
                int kind = BattleNet.kind(p.stance);
                boolean fights = kind == BattleNet.GUARD && p.move != null; // feet that shuffle in the dirt
                if (kind != BattleNet.RUN && kind != BattleNet.RIDE && !fights || R.nextInt(kind == BattleNet.RIDE ? 3 : fights ? 24 : 7) != 0) { continue; }
                Entity e = BattleClient.world.getEntityByID(p.id);
                if (e == null || e.getDistanceSq(me) > 44 * 44) { continue; }
                if (dusts > 260) { break; }
                Entity on = e.getLowestRidingEntity();
                if (fights) { dust(on.posX, on.posY, on.posZ, 1); continue; }
                if (Math.abs(on.posX - on.prevPosX) + Math.abs(on.posZ - on.prevPosZ) > 0.12 && on.onGround) { dust(on.posX, on.posY, on.posZ, kind == BattleNet.RIDE ? 2 : 1); }
            }
        }
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        dusts = 0;
        int keep = 0;
        for (int i = 0; i < ALL.size(); i++) {
            Piece p = ALL.get(i);
            p.px = p.x; p.py = p.y; p.pz = p.z;
            if (++p.age >= p.life || p.y < -20) { if (p.kind == ITEM) { items--; } continue; }
            if (!p.lies) {
                if (p.kind == DUST) { dusts++; p.vx *= 0.94; p.vz *= 0.94; p.vy *= 0.97; p.x += p.vx; p.y += p.vy; p.z += p.vz; }
                else {
                    p.vy -= p.kind == SPARK ? 0.012 : 0.038;
                    p.vx *= 0.985; p.vz *= 0.985;
                    p.x += p.vx; p.y += p.vy; p.z += p.vz;
                    p.ax += p.sx; p.ay += p.sy; p.az += p.sz;
                    if (p.vy < 0) { land(p, at); }
                }
            }
            if ((p.age & 15) == 1) { at.setPos(p.x, p.y + 0.3, p.z); p.light = light(at); }
            ALL.set(keep++, p);
        }
        while (ALL.size() > keep) { ALL.remove(ALL.size() - 1); }
    }

    private static float light(BlockPos at) {
        int block = BattleClient.world.getLightFor(net.minecraft.world.EnumSkyBlock.BLOCK, at), sky = BattleClient.world.getLightFor(net.minecraft.world.EnumSkyBlock.SKY, at);
        float sun = BattleClient.world.getSunBrightness(1), l = Math.max(block / 15f, sky / 15f * sun);
        return 0.25f + 0.75f * l;
    }

    private static void land(Piece p, BlockPos.MutableBlockPos at) {
        at.setPos(Math.floor(p.x), Math.floor(p.y), Math.floor(p.z));
        IBlockState s = BattleClient.world.getBlockState(at);
        if (!s.getMaterial().blocksMovement()) { return; }
        net.minecraft.util.math.AxisAlignedBB box = s.getCollisionBoundingBox(BattleClient.world, at);
        double top = at.getY() + (box == null ? 1 : box.maxY);
        if (p.y > top) { return; }
        if (p.py < top - 0.35) { p.vx = -p.vx * 0.3; p.vz = -p.vz * 0.3; p.x = p.px; p.z = p.pz; return; } // a wall
        p.y = top + 0.012;
        if (p.vy < -0.16 && p.kind != DROP) {
            if (p.kind == ITEM) { BattleSounds.dropped(p.x, p.y, p.z); }
            p.vy = -p.vy * 0.32; p.vx *= 0.55; p.vz *= 0.55; p.sx *= 0.5f; p.sy *= 0.5f; p.sz *= 0.5f;
            return;
        }
        p.lies = true; p.vx = p.vy = p.vz = 0;
        if (p.kind == PLATE) { p.ax = 0; p.az = 0; }
        if (p.kind == DROP) { p.h = 0.004f; p.w *= 1.9f; p.d *= 1.7f; p.ax = p.az = 0; }
        if (p.kind == ITEM) { p.ax = 90; p.az = R.nextFloat() * 360; p.ay = 0; p.y = top + 0.04; }
    }

    // ---- every frame

    static void draw(float pt) {
        if (ALL.isEmpty()) { return; }
        Minecraft mc = Minecraft.getMinecraft();
        Entity cam = mc.getRenderViewEntity();
        if (cam == null) { return; }
        double cx = cam.lastTickPosX + (cam.posX - cam.lastTickPosX) * pt, cy = cam.lastTickPosY + (cam.posY - cam.lastTickPosY) * pt, cz = cam.lastTickPosZ + (cam.posZ - cam.lastTickPosZ) * pt;
        Tessellator tes = Tessellator.getInstance();
        BufferBuilder b = tes.getBuffer();
        GlStateManager.pushMatrix();
        mc.entityRenderer.enableLightmap();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
        mc.entityRenderer.disableLightmap();
        GlStateManager.disableTexture2D(); GlStateManager.disableLighting(); GlStateManager.disableCull(); GlStateManager.disableBlend(); GlStateManager.enableDepth(); GlStateManager.depthMask(true);
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        boolean dust = false, whole = false;
        net.minecraft.util.math.Vec3d at = net.minecraft.client.renderer.ActiveRenderInfo.getCameraPosition(); // of the eye, from his feet
        ex = at.x; ey = at.y; ez = at.z;
        for (Piece p : ALL) {
            if (p.kind == DUST) { dust = true; continue; }
            if (p.kind == ITEM) { whole = true; continue; }
            double x = p.px + (p.x - p.px) * pt - cx, y = p.py + (p.y - p.py) * pt - cy, z = p.pz + (p.z - p.pz) * pt - cz;
            if (p.kind == SPARK) { streak(b, p, x, y, z); continue; }
            double far = p.kind == DROP ? 26 : 60; // smaller than a point of the screen from there on
            if (x * x + y * y + z * z < far * far) { box(b, p, x, y, z, p.lies ? 0 : pt); }
        }
        tes.draw();
        GlStateManager.enableTexture2D();
        if (whole) { items(mc, pt, cx, cy, cz); }
        if (dust) { dust(mc, tes, b, pt, cx, cy, cz); }
        GlStateManager.enableCull(); GlStateManager.color(1, 1, 1, 1);
        GlStateManager.popMatrix();
    }

    private static final float[] M = new float[9];
    private static double ex, ey, ez;

    private static void box(BufferBuilder b, Piece p, double x, double y, double z, float pt) {
        float rad = 0.017453292f, k = p.life - p.age < 20 ? (p.life - p.age) / 20f : 1;
        float[] m = Turn.matrix((p.ax + p.sx * pt) * rad, (p.ay + p.sy * pt) * rad, (p.az + p.sz * pt) * rad, M);
        float w = p.w / 2 * k, h = p.h / 2 * k, d = p.d / 2 * k, red = (p.color >> 16 & 255) / 255f * p.light, green = (p.color >> 8 & 255) / 255f * p.light, blue = (p.color & 255) / 255f * p.light;
        face(b, m, x, y, z, w, h, d, 1, 1, red, green, blue, 1); face(b, m, x, y, z, w, h, d, 1, -1, red, green, blue, 0.55f);
        face(b, m, x, y, z, w, h, d, 0, 1, red, green, blue, 0.7f); face(b, m, x, y, z, w, h, d, 0, -1, red, green, blue, 0.7f);
        face(b, m, x, y, z, w, h, d, 2, 1, red, green, blue, 0.85f); face(b, m, x, y, z, w, h, d, 2, -1, red, green, blue, 0.85f);
    }

    private static void face(BufferBuilder b, float[] m, double x, double y, double z, float w, float h, float d, int axis, int side, float r, float g, float bl, float shade) {
        // The far side of a closed box is never seen.
        if (side * ((ex - x) * m[axis] + (ey - y) * m[axis + 3] + (ez - z) * m[axis + 6]) <= (axis == 0 ? w : axis == 1 ? h : d)) { return; }
        for (int i = 0; i < 4; i++) {
            float u = i == 0 || i == 3 ? -1 : 1, v = i < 2 ? -1 : 1, lx, ly, lz;
            if (axis == 0) { lx = side * w; ly = u * h; lz = v * d; } else if (axis == 1) { ly = side * h; lx = u * w; lz = v * d; } else { lz = side * d; lx = u * w; ly = v * h; }
            b.pos(x + m[0] * lx + m[1] * ly + m[2] * lz, y + m[3] * lx + m[4] * ly + m[5] * lz, z + m[6] * lx + m[7] * ly + m[8] * lz).color(r * shade, g * shade, bl * shade, 1).endVertex();
        }
    }

    /** A spark is a short glowing line along its flight, always turned to the eye. */
    private static void streak(BufferBuilder b, Piece p, double x, double y, double z) {
        double lx = p.vx * 1.3, ly = p.vy * 1.3, lz = p.vz * 1.3, l = Math.sqrt(x * x + y * y + z * z);
        double sx = ly * z - lz * y, sy = lz * x - lx * z, sz = lx * y - ly * x, sl = Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (sl < 1e-6 || l < 0.05) { return; }
        double w = p.w * (1 - p.age / (double) p.life) / sl;
        sx *= w; sy *= w; sz *= w;
        int r = p.color >> 16 & 255, g = p.color >> 8 & 255, bl = p.color & 255;
        b.pos(x - sx, y - sy, z - sz).color(r, g, bl, 255).endVertex(); b.pos(x + sx, y + sy, z + sz).color(r, g, bl, 255).endVertex();
        b.pos(x - lx + sx * 0.2, y - ly + sy * 0.2, z - lz + sz * 0.2).color(r, g / 2, 20, 255).endVertex(); b.pos(x - lx - sx * 0.2, y - ly - sy * 0.2, z - lz - sz * 0.2).color(r, g / 2, 20, 255).endVertex();
    }

    private static void items(Minecraft mc, float pt, double cx, double cy, double cz) {
        RenderHelper.enableStandardItemLighting();
        mc.entityRenderer.enableLightmap();
        GlStateManager.enableRescaleNormal();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (Piece p : ALL) {
            if (p.kind != ITEM) { continue; }
            double x = p.px + (p.x - p.px) * pt - cx, y = p.py + (p.y - p.py) * pt - cy, z = p.pz + (p.z - p.pz) * pt - cz;
            if (x * x + y * y + z * z > 40 * 40) { continue; }
            int l = BattleClient.world.getCombinedLight(at.setPos(p.x, p.y + 0.3, p.z), 0);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, l & 0xffff, l >> 16);
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, z);
            float t = p.lies ? 0 : pt;
            GlStateManager.rotate(p.ax + p.sx * t, 1, 0, 0); GlStateManager.rotate(p.ay + p.sy * t, 0, 1, 0); GlStateManager.rotate(p.az + p.sz * t, 0, 0, 1);
            float s = p.life - p.age < 20 ? (p.life - p.age) / 20f : 1;
            GlStateManager.scale(s * 0.75f, s * 0.75f, s * 0.75f);
            GlStateManager.color(1, 1, 1, 1);
            mc.getRenderItem().renderItem(p.stack, ItemCameraTransforms.TransformType.FIXED);
            GlStateManager.popMatrix();
        }
        mc.entityRenderer.disableLightmap();
        GlStateManager.disableRescaleNormal();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableCull();
    }

    private static void dust(Minecraft mc, Tessellator tes, BufferBuilder b, float pt, double cx, double cy, double cz) {
        if (soft == null) {
            soft = new DynamicTexture(32, 32);
            int[] px = soft.getTextureData();
            Random n = new Random(5);
            for (int i = 0; i < px.length; i++) {
                double x = (i % 32 - 15.5) / 15.5, y = (i / 32 - 15.5) / 15.5, v = Math.max(0, 1 - Math.sqrt(x * x + y * y));
                px[i] = (int) (255 * Math.min(1, v * v * 1.7) * (0.75 + 0.25 * n.nextDouble())) << 24 | 0xFFFFFF;
            }
            soft.updateDynamicTexture();
        }
        GlStateManager.bindTexture(soft.getGlTextureId());
        GlStateManager.enableBlend(); GlStateManager.depthMask(false); GlStateManager.alphaFunc(GL11.GL_GREATER, 0.004f);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        float yaw = mc.getRenderManager().playerViewY * 0.017453292f, pitch = mc.getRenderManager().playerViewX * 0.017453292f;
        double rx = Math.cos(yaw), rz = Math.sin(yaw), ux = Math.sin(pitch) * Math.sin(yaw), uy = Math.cos(pitch), uz = -Math.sin(pitch) * Math.cos(yaw);
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        for (Piece p : ALL) {
            if (p.kind != DUST) { continue; }
            float t = (p.age + pt) / p.life;
            double s = p.w * (0.6 + 1.5 * t), x = p.px + (p.x - p.px) * pt - cx, y = p.py + (p.y - p.py) * pt - cy, z = p.pz + (p.z - p.pz) * pt - cz;
            float a = 0.42f * Math.min(1, t * 6) * (1 - t), r = (p.color >> 16 & 255) / 255f * p.light, g = (p.color >> 8 & 255) / 255f * p.light, bl = (p.color & 255) / 255f * p.light;
            b.pos(x + (-rx - ux) * s, y - uy * s, z + (-rz - uz) * s).tex(0, 1).color(r, g, bl, a).endVertex();
            b.pos(x + (-rx + ux) * s, y + uy * s, z + (-rz + uz) * s).tex(0, 0).color(r, g, bl, a).endVertex();
            b.pos(x + (rx + ux) * s, y + uy * s, z + (rz + uz) * s).tex(1, 0).color(r, g, bl, a).endVertex();
            b.pos(x + (rx - ux) * s, y - uy * s, z + (rz - uz) * s).tex(1, 1).color(r, g, bl, a).endVertex();
        }
        tes.draw();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f); GlStateManager.depthMask(true); GlStateManager.disableBlend();
    }
}
