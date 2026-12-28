package noppes.npcs.rework.guns.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import noppes.npcs.rework.guns.GunSpec;
import noppes.npcs.rework.guns.Guns;
import org.lwjgl.opengl.GL11;

/** What a shot leaves in the world for a moment: streaks and beams, cases on the ground, holes, dust, the flash of others' guns, explosions. */
final class GunFx {
    static final ResourceLocation FLASH = new ResourceLocation("rwguns", "textures/fx/flash.png"), GLOW = new ResourceLocation("rwguns", "textures/fx/glow.png"), HOLE = new ResourceLocation("rwguns", "textures/fx/hole.png"), SMOKE = new ResourceLocation("rwguns", "textures/fx/smoke.png");
    private static final Random R = new Random();

    /** kind 0 a bullet's streak, 1 a bolt of light, 2 a beam that stays a while. */
    private static final class Line { Vec3d a, b; int in, out, kind; float width, life, age, speed; double length; }
    private static final class Case { double x, y, z, px, py, pz, mx, my, mz; float turn, pturn, spin; int age; String model; boolean lies; }
    private static final class Hole { Vec3d at; EnumFacing side; int age; BlockPos pos; IBlockState block; float size; boolean glow; int color; }
    private static final class Puff { double x, y, z, px, py, pz, mx, my, mz; float size, grow; int age, life, look, color; boolean light; }

    private final List<Line> lines = new ArrayList<Line>();
    private final List<Case> cases = new ArrayList<Case>();
    private final List<Hole> holes = new ArrayList<Hole>();
    private final List<Puff> puffs = new ArrayList<Puff>();
    /** The camera shakes from what is near and loud. */
    float shake;
    private World world;

    // ---- made

    /** The way of one pellet, from where the muzzle is seen to where it ended. */
    void way(GunSpec g, Vec3d a, Vec3d b, boolean mine) {
        Line l = new Line();
        l.a = a; l.b = b; l.length = a.distanceTo(b);
        if (l.length < 0.8 && g.beam == null) { return; }
        if (g.beam != null) { l.kind = 2; l.in = g.beam[0]; l.out = g.beam[1]; l.width = g.beamWidth; l.life = g.beamLife; }
        else if (g.shot != null) { l.kind = 1; l.in = 0xFFFFFF; l.out = g.shot.color; l.width = 0.045F; l.speed = 7; l.life = 60; }
        else { l.kind = 0; l.in = 0xFFF4D0; l.out = g.flash; l.width = g.type.equals("sniper") ? 0.018F : 0.011F; l.speed = 17; l.life = 40; if (mine) { l.age = 0.12F; } }
        if (lines.size() < 400) { lines.add(l); }
    }

    /** Where it struck: dust of the block and a hole, or a little red. */
    void struck(GunSpec g, Vec3d from, Vec3d at, int what) {
        World w = Minecraft.getMinecraft().world;
        Vec3d d = at.subtract(from).normalize();
        if (what == 2) {
            for (int i = 0; i < 5; i++) { w.spawnParticle(EnumParticleTypes.BLOCK_CRACK, at.x, at.y, at.z, -d.x * 0.12 + R.nextGaussian() * 0.07, 0.08 + R.nextDouble() * 0.08, -d.z * 0.12 + R.nextGaussian() * 0.07, Block.getStateId(Blocks.REDSTONE_BLOCK.getDefaultState())); }
            return;
        }
        if (what != 1) { return; }
        RayTraceResult r = Guns.block(w, at.subtract(d.scale(0.3)), at.add(d.scale(0.3)));
        if (r == null || r.typeOfHit != RayTraceResult.Type.BLOCK) { return; }
        IBlockState s = w.getBlockState(r.getBlockPos());
        Vec3d n = new Vec3d(r.sideHit.getDirectionVec());
        boolean hot = g.beam != null || g.shot != null;
        int id = Block.getStateId(s);
        for (int i = 0, k = g.pellets > 1 ? 3 : g.ray ? 1 : 7; i < k; i++) { w.spawnParticle(EnumParticleTypes.BLOCK_CRACK, at.x + n.x * 0.05, at.y + n.y * 0.05, at.z + n.z * 0.05, n.x * 0.16 + R.nextGaussian() * 0.06, n.y * 0.16 + 0.06 + R.nextGaussian() * 0.05, n.z * 0.16 + R.nextGaussian() * 0.06, id); }
        puff(at.add(n.scale(0.08)), n.scale(0.03), 0.09F, 0.05F, 9, hot ? g.flash : 0xB8B0A4, false);
        if (hot || s.getMaterial() == Material.IRON) { puff(at.add(n.scale(0.04)), Vec3d.ZERO, 0.22F, -0.05F, 4, hot ? g.flash : 0xFFD080, true); }
        if (g.ray && R.nextInt(6) != 0) { return; }
        Hole h = new Hole();
        h.at = r.hitVec; h.side = r.sideHit; h.pos = r.getBlockPos(); h.block = s; h.size = (g.type.equals("sniper") ? 0.075F : g.pellets > 1 ? 0.04F : 0.055F); h.glow = hot; h.color = g.flash;
        holes.add(h);
        if (holes.size() > 200) { holes.remove(0); }
        net.minecraft.block.SoundType t = s.getBlock().getSoundType(s, w, r.getBlockPos(), null);
        if (!g.ray) { w.playSound(at.x, at.y, at.z, t.getBreakSound(), net.minecraft.util.SoundCategory.BLOCKS, (g.pellets > 1 ? 0.18F : 0.45F) * t.getVolume(), t.getPitch() * (1.3F + R.nextFloat() * 0.3F), false); }
    }

    void puff(Vec3d at, Vec3d v, float size, float grow, int life, int color, boolean light) {
        if (puffs.size() > 600) { return; }
        Puff p = new Puff();
        p.x = p.px = at.x; p.y = p.py = at.y; p.z = p.pz = at.z; p.mx = v.x; p.my = v.y; p.mz = v.z; p.size = size; p.grow = grow; p.life = life; p.color = color; p.light = light; p.look = R.nextInt(4);
        puffs.add(p);
    }

    void casing(GunSpec g, Vec3d at, Vec3d right, Vec3d up, Vec3d move) {
        if (g.ammo.equals("cell") || g.shot != null || g.anim.equals("revolver")) { return; }
        Case c = new Case();
        c.model = g.ammo.equals("shell") ? "shell" : "casing";
        double k = 0.13 + R.nextDouble() * 0.05;
        c.x = c.px = at.x; c.y = c.py = at.y; c.z = c.pz = at.z;
        c.mx = right.x * k + up.x * 0.1 + move.x + R.nextGaussian() * 0.01; c.my = right.y * k + 0.11 + R.nextDouble() * 0.04; c.mz = right.z * k + up.z * 0.1 + move.z + R.nextGaussian() * 0.01;
        c.turn = c.pturn = R.nextInt(360); c.spin = 25 + R.nextInt(40);
        cases.add(c);
        if (cases.size() > 120) { cases.remove(0); }
    }

    /** Smoke and light at a muzzle in the world. */
    void muzzle(GunSpec g, Vec3d at, Vec3d dir, boolean seen) {
        if (seen) { puff(at.add(dir.scale(0.1)), dir.scale(0.1), g.pellets > 1 || g.type.equals("sniper") ? 0.42F : 0.3F, 0.02F, 2, g.flash, true); }
        if (g.beam == null && g.shot == null || g.shot != null && g.shot.blast > 0) { for (int i = 0, n = g.auto ? 1 : 3; i < n; i++) { puff(at.add(dir.scale(0.15 * i)), dir.scale(0.05 + 0.03 * i).addVector(0, 0.008, 0), 0.05F, 0.018F, 9 + R.nextInt(5), 0xA8A8A8, false); } }
    }

    void blast(Vec3d at, float radius) {
        World w = Minecraft.getMinecraft().world;
        Entity me = Minecraft.getMinecraft().getRenderViewEntity();
        if (me == null) { return; }
        shake = Math.max(shake, (float) Math.min(1.6, 9 / Math.max(3, me.getDistance(at.x, at.y, at.z))));
        puff(at, Vec3d.ZERO, radius * 0.55F, radius * 0.16F, 4, 0xFFF2C0, true);
        for (int i = 0; i < 26; i++) { Vec3d d = new Vec3d(R.nextGaussian(), R.nextGaussian() * 0.8 + 0.25, R.nextGaussian()).normalize(); double v = 0.12 + R.nextDouble() * 0.3; puff(at.add(d.scale(0.4)), d.scale(v), 0.45F + R.nextFloat() * 0.4F, 0.03F, 5 + R.nextInt(7), i % 3 == 0 ? 0xFFD070 : 0xFF8A2A, true); }
        for (int i = 0; i < 34; i++) { Vec3d d = new Vec3d(R.nextGaussian(), Math.abs(R.nextGaussian()) * 0.7, R.nextGaussian()).normalize(); double v = 0.04 + R.nextDouble() * 0.16; int c = 40 + R.nextInt(70); puff(at.add(d.scale(0.5 + R.nextDouble() * radius * 0.3)), d.scale(v).addVector(0, 0.02, 0), 0.4F + R.nextFloat() * 0.5F, 0.045F, 22 + R.nextInt(26), c << 16 | c << 8 | c, false); }
        BlockPos under = new BlockPos(at.x, at.y - 0.6, at.z);
        IBlockState s = w.getBlockState(under);
        if (s.getMaterial() != Material.AIR) { for (int i = 0; i < 40; i++) { w.spawnParticle(EnumParticleTypes.BLOCK_CRACK, true, at.x + R.nextGaussian() * 0.7, at.y + 0.1, at.z + R.nextGaussian() * 0.7, R.nextGaussian() * 0.25, 0.2 + R.nextDouble() * 0.45, R.nextGaussian() * 0.25, Block.getStateId(s)); } }
        for (int i = 0; i < 14; i++) { w.spawnParticle(EnumParticleTypes.FLAME, true, at.x, at.y + 0.2, at.z, R.nextGaussian() * 0.16, R.nextDouble() * 0.25, R.nextGaussian() * 0.16); }
        GunSound.blast(at);
    }

    // ---- lived

    void tick() {
        World w = Minecraft.getMinecraft().world;
        if (w != world) { world = w; lines.clear(); cases.clear(); holes.clear(); puffs.clear(); }
        if (w == null) { return; }
        shake *= 0.82F;
        for (Iterator<Puff> i = puffs.iterator(); i.hasNext();) { Puff p = i.next(); if (++p.age >= p.life) { i.remove(); continue; } p.px = p.x; p.py = p.y; p.pz = p.z; p.x += p.mx; p.y += p.my; p.z += p.mz; double k = p.light ? 0.75 : 0.88; p.mx *= k; p.my = p.my * k + (p.light ? 0 : 0.002); p.mz *= k; p.size = Math.max(0.01F, p.size + p.grow); }
        for (Iterator<Hole> i = holes.iterator(); i.hasNext();) { Hole h = i.next(); if (++h.age > 300 || h.age % 10 == 0 && w.getBlockState(h.pos) != h.block) { i.remove(); } }
        for (Iterator<Case> i = cases.iterator(); i.hasNext();) {
            Case c = i.next();
            if (++c.age > 160) { i.remove(); continue; }
            c.px = c.x; c.py = c.y; c.pz = c.z; c.pturn = c.turn;
            if (c.lies) { continue; }
            c.my -= 0.04; c.turn += c.spin;
            Vec3d a = new Vec3d(c.x, c.y, c.z), b = a.addVector(c.mx, c.my, c.mz);
            RayTraceResult r = Guns.block(w, a, b);
            if (r == null) { c.x = b.x; c.y = b.y; c.z = b.z; continue; }
            c.x = r.hitVec.x + r.sideHit.getFrontOffsetX() * 0.02; c.y = r.hitVec.y + r.sideHit.getFrontOffsetY() * 0.02; c.z = r.hitVec.z + r.sideHit.getFrontOffsetZ() * 0.02;
            if (r.sideHit.getAxis() == EnumFacing.Axis.Y) {
                if (Math.abs(c.my) < 0.09) { c.lies = true; c.turn = c.pturn = Math.round(c.turn / 180) * 180; }
                else if (c.my < -0.12) { GunSound.at("casing", new Vec3d(c.x, c.y, c.z), 0.28F, 0.9F + R.nextFloat() * 0.2F, 0); }
                c.my *= -0.38; c.mx *= 0.6; c.mz *= 0.6; c.spin *= 0.6F;
            } else if (r.sideHit.getAxis() == EnumFacing.Axis.X) { c.mx *= -0.4; } else { c.mz *= -0.4; }
        }
        for (Iterator<Line> i = lines.iterator(); i.hasNext();) { Line l = i.next(); l.age++; if (l.age >= l.life || l.kind < 2 && l.age * l.speed > l.length + 6) { i.remove(); } }
    }

    // ---- drawn

    void draw(float t) {
        if (lines.isEmpty() && cases.isEmpty() && holes.isEmpty() && puffs.isEmpty()) { return; }
        Minecraft mc = Minecraft.getMinecraft();
        Entity me = mc.getRenderViewEntity();
        double ox = me.lastTickPosX + (me.posX - me.lastTickPosX) * t, oy = me.lastTickPosY + (me.posY - me.lastTickPosY) * t, oz = me.lastTickPosZ + (me.posZ - me.lastTickPosZ) * t;
        Vec3d eye = net.minecraft.client.renderer.ActiveRenderInfo.projectViewFromEntity(me, t);
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        GlStateManager.pushMatrix();
        GlStateManager.translate(-ox, -oy, -oz);
        mc.entityRenderer.enableLightmap();
        if (!cases.isEmpty()) {
            GlStateManager.enableRescaleNormal();
            net.minecraft.client.renderer.RenderHelper.enableStandardItemLighting();
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.disableCull();
            for (Case c : cases) {
                double x = c.px + (c.x - c.px) * t, y = c.py + (c.y - c.py) * t, z = c.pz + (c.z - c.pz) * t;
                light(x, y, z);
                GlStateManager.pushMatrix();
                GlStateManager.translate(x, y + 0.012, z);
                GlStateManager.rotate(c.turn * 0.37F, 0, 1, 0);
                GlStateManager.rotate(c.lies ? 0 : c.pturn + (c.turn - c.pturn) * t, 1, 0, 0);
                float s = c.model.equals("shell") ? 0.0125F : 0.0135F;
                GlStateManager.scale(s, s, s);
                GunMesh.of(c.model).draw(null, 1);
                GlStateManager.popMatrix();
            }
            GlStateManager.enableCull();
            net.minecraft.client.renderer.RenderHelper.disableStandardItemLighting();
            GlStateManager.disableRescaleNormal();
        }
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.depthMask(false);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.004F);
        GlStateManager.disableCull();
        if (!holes.isEmpty()) {
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GlStateManager.enablePolygonOffset();
            GlStateManager.doPolygonOffset(-2, -2);
            mc.getTextureManager().bindTexture(HOLE);
            for (Hole h : holes) {
                light(h.at.x + h.side.getFrontOffsetX() * 0.3, h.at.y + h.side.getFrontOffsetY() * 0.3, h.at.z + h.side.getFrontOffsetZ() * 0.3);
                Vec3d n = new Vec3d(h.side.getDirectionVec()), u = Math.abs(n.y) > 0.5 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0), v = n.crossProduct(u), at = h.at.add(n.scale(0.004));
                b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
                quad(b, at, u.scale(h.size), v.scale(h.size), 0xFFFFFF, Math.min(1, (300 - h.age) / 60F), 0, 1);
                Tessellator.getInstance().draw();
            }
            GlStateManager.disablePolygonOffset();
        }
        Vec3d look = me.getLook(t), side = look.crossProduct(new Vec3d(0, 1, 0));
        if (side.lengthVector() < 0.01) { side = new Vec3d(1, 0, 0); }
        side = side.normalize();
        Vec3d up = side.crossProduct(look);
        for (int pass = 0; pass < 2; pass++) {
            boolean light = pass == 1, any = false;
            for (Puff p : puffs) { any |= p.light == light; }
            if (!any) { continue; }
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, light ? GL11.GL_ONE : GL11.GL_ONE_MINUS_SRC_ALPHA);
            mc.getTextureManager().bindTexture(light ? GLOW : SMOKE);
            if (light) { OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240); }
            for (Puff p : puffs) {
                if (p.light != light) { continue; }
                double x = p.px + (p.x - p.px) * t, y = p.py + (p.y - p.py) * t, z = p.pz + (p.z - p.pz) * t;
                if (!light) { light(x, y, z); }
                float a = 1 - (p.age + t) / p.life, s = p.size + p.grow * t;
                // Nobody looks through a cloud in his own eyes.
                if (!light) { a *= (float) Math.max(0, Math.min(1, (eye.distanceTo(new Vec3d(x, y, z)) - s * 1.2 - 0.3) / 2.5)); if (a <= 0) { continue; } }
                b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
                quad(b, new Vec3d(x, y, z), up.scale(s), side.scale(s), p.color, light ? Math.min(1, a * 1.4F) : a * 0.62F, light ? 0 : p.look * 0.25F, light ? 1 : p.look * 0.25F + 0.25F);
                Tessellator.getInstance().draw();
            }
        }
        if (!lines.isEmpty()) {
            GlStateManager.disableTexture2D();
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
            GlStateManager.shadeModel(GL11.GL_SMOOTH);
            for (Line l : lines) {
                float age = l.age + t;
                Vec3d d = l.b.subtract(l.a).scale(1 / Math.max(0.01, l.length));
                if (l.kind == 2) {
                    // It hangs in the air as bright as it was shot, and then it is gone: no fading.
                    ribbon(b, eye, l.a, l.b, l.width * 3, l.out, 0.3F, 0.3F);
                    GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                    band(b, eye, l.a, l.b, l.width, l.out, 0.92F);
                    band(b, eye, l.a, l.b, l.width * 0.42F, l.in, 1);
                    GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
                } else {
                    double e = Math.min(l.length, age * l.speed), s = Math.max(0, age * l.speed - (l.kind == 1 ? 1.1 : 7));
                    if (s >= l.length) { continue; }
                    Vec3d p = l.a.add(d.scale(s)), q = l.a.add(d.scale(e));
                    // As thin as a line far off, but never thinner than one can see.
                    float w = l.width * (float) Math.max(1, eye.distanceTo(q) * 0.055);
                    ribbon(b, eye, p, q, w * (l.kind == 1 ? 2.4F : 2), l.out, l.kind == 1 ? 0.35F : 0, 0.45F);
                    ribbon(b, eye, p, q, w * 0.8F, l.in, l.kind == 1 ? 0.9F : 0, 0.9F);
                }
            }
            GlStateManager.shadeModel(GL11.GL_FLAT);
            GlStateManager.enableTexture2D();
        }
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.enableCull();
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        mc.entityRenderer.disableLightmap();
        GlStateManager.popMatrix();
    }

    private static void light(double x, double y, double z) { int l = Minecraft.getMinecraft().world.getCombinedLight(new BlockPos(x, y, z), 0); OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, l & 65535, l >> 16); }

    private static void quad(BufferBuilder b, Vec3d c, Vec3d u, Vec3d v, int rgb, float a, float u0, float u1) {
        float r = (rgb >> 16 & 255) / 255F, g = (rgb >> 8 & 255) / 255F, l = (rgb & 255) / 255F;
        b.pos(c.x - u.x - v.x, c.y - u.y - v.y, c.z - u.z - v.z).tex(u0, 1).color(r, g, l, a).endVertex();
        b.pos(c.x - u.x + v.x, c.y - u.y + v.y, c.z - u.z + v.z).tex(u1, 1).color(r, g, l, a).endVertex();
        b.pos(c.x + u.x + v.x, c.y + u.y + v.y, c.z + u.z + v.z).tex(u1, 0).color(r, g, l, a).endVertex();
        b.pos(c.x + u.x - v.x, c.y + u.y - v.y, c.z + u.z - v.z).tex(u0, 0).color(r, g, l, a).endVertex();
    }

    /** A flat band that always shows its broad side, soft at the edges. */
    private static void ribbon(BufferBuilder b, Vec3d eye, Vec3d p, Vec3d q, float w, int rgb, float a0, float a1) {
        Vec3d d = q.subtract(p), s = d.crossProduct(eye.subtract(p));
        if (s.lengthSquared() < 1e-8) { return; }
        s = s.normalize().scale(w);
        float r = (rgb >> 16 & 255) / 255F, g = (rgb >> 8 & 255) / 255F, l = (rgb & 255) / 255F;
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (int i = -1; i < 2; i += 2) {
            b.pos(p.x, p.y, p.z).color(r, g, l, a0).endVertex(); b.pos(q.x, q.y, q.z).color(r, g, l, a1).endVertex();
            b.pos(q.x + s.x * i, q.y + s.y * i, q.z + s.z * i).color(r, g, l, 0).endVertex(); b.pos(p.x + s.x * i, p.y + s.y * i, p.z + s.z * i).color(r, g, l, 0).endVertex();
        }
        Tessellator.getInstance().draw();
    }

    /** A straight band with hard edges, as a laser of Pixel Gun is: nowhere thinner than one can see. */
    private static void band(BufferBuilder b, Vec3d eye, Vec3d p, Vec3d q, float w, int rgb, float a) {
        Vec3d s = q.subtract(p).crossProduct(eye.subtract(p));
        if (s.lengthSquared() < 1e-8) { return; }
        s = s.normalize();
        Vec3d u = s.scale(w * Math.max(1, eye.distanceTo(p) * 0.045)), v = s.scale(w * Math.max(1, eye.distanceTo(q) * 0.045));
        float r = (rgb >> 16 & 255) / 255F, g = (rgb >> 8 & 255) / 255F, l = (rgb & 255) / 255F;
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        b.pos(p.x - u.x, p.y - u.y, p.z - u.z).color(r, g, l, a).endVertex(); b.pos(q.x - v.x, q.y - v.y, q.z - v.z).color(r, g, l, a).endVertex();
        b.pos(q.x + v.x, q.y + v.y, q.z + v.z).color(r, g, l, a).endVertex(); b.pos(p.x + u.x, p.y + u.y, p.z + u.z).color(r, g, l, a).endVertex();
        Tessellator.getInstance().draw();
    }
}
