package noppes.npcs.rework.staffs.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import noppes.npcs.rework.staffs.Casts;
import noppes.npcs.rework.staffs.Spell;
import noppes.npcs.rework.staffs.Staff;
import noppes.npcs.rework.staffs.Staffs;
import org.lwjgl.opengl.GL11;

/** Diamond, emerald and mithril: a ray, an image, a ward. */
final class Light {
    static final int[] RAINBOW = {0xFF5A66, 0xFFA04A, 0xFFE85A, 0x6BFF8A, 0x5AD7FF, 0x7A8BFF, 0xE07BFF};
    private Light() { }

    // ---- diamond

    /** The ray of one who holds it, as long as he does. */
    static final class Ray {
        private final EntityLivingBase by;
        int[] split = {};
        private Vec3d end, was, normal = new Vec3d(0, 1, 0);
        private int age;
        boolean over;

        Ray(EntityLivingBase by) { this.by = by; }
        private static final double REACH = 24;

        private Vec3d trace(float t) {
            Vec3d eye = Show.pos(by, t).addVector(0, by.getEyeHeight(), 0), to = eye.add(by.getLook(t).scale(REACH));
            RayTraceResult r = Staffs.wall(by.world, eye, to);
            normal = by.getLook(t).scale(-1);
            if (r != null) { to = r.hitVec; normal = new Vec3d(r.sideHit.getDirectionVec()); }
            double best = eye.squareDistanceTo(to);
            for (Entity e : by.world.getEntitiesWithinAABBExcludingEntity(by, new AxisAlignedBB(eye.x, eye.y, eye.z, to.x, to.y, to.z).grow(1))) {
                if (!(e instanceof EntityLivingBase) || !e.isEntityAlive() || !e.canBeCollidedWith() || e.isRidingSameEntity(by)) { continue; }
                RayTraceResult h = e.getEntityBoundingBox().grow(0.2).calculateIntercept(eye, to);
                if (h != null && h.hitVec.squareDistanceTo(eye) < best) { best = h.hitVec.squareDistanceTo(eye); to = h.hitVec; normal = by.getLook(t).scale(-1); }
            }
            return to;
        }
        void tick() {
            age++;
            was = end; end = trace(1);
            if (was == null) { was = end; }
            for (int i = 0; i < 3; i++) { mote(Motes.TWINKLE, i == 0 ? Paint.STAR : Paint.SPECK, end).color(0xFFFFFF, RAINBOW[Motes.R.nextInt(7)]).size(i == 0 ? 0.13 : 0.07, 0.02).speed(normal.scale(0.05 + Motes.R.nextDouble() * 0.06)).spread(0.045).fall(0.006, false).drag(0.92).live(9, 10); }
            if (age % 2 == 0) { mote(Motes.SHARD, 0, end).color(0xE6FBFF, 0x58A6FF).size(0.03, 0.02).speed(normal.scale(0.09)).spread(0.06).fall(0.03, true).spin(40).live(14, 10); }
            Vec3d g = StaffClient.gem(by, 1);
            mote(Motes.TWINKLE, Paint.SPECK, Show.mix(g, end, Motes.R.nextDouble())).color(0xFFFFFF, 0x7FC4FF).size(0.06, 0.02).spread(0.012).live(8, 8);
            for (int i = 1; i < split.length; i++) { Entity e = by.world.getEntityByID(split[i]); if (e != null) { mote(Motes.TWINKLE, Paint.STAR, Show.mid(e, 1).add(Motes.ball(0.25))).color(0xFFFFFF, RAINBOW[i * 2 % 7]).size(0.12, 0.02).spread(0.04).live(6, 6); } }
        }
        private static Motes.Mote mote(int a, int b, Vec3d c) { return StaffClient.it.motes.add(a, b, c); }

        void draw(Paint p) {
            if (end == null) { return; }
            float a = age + p.t;
            Vec3d from = StaffClient.gem(by, p.t), to = StaffClient.own(by) ? trace(p.t) : Show.mix(was, end, p.t), d = to.subtract(from);
            double l = d.lengthVector(), k = Show.out(a / 5), pulse = 1 + 0.12 * Math.sin(a * 1.9);
            if (l < 0.05) { return; }
            double near = StaffClient.own(by) ? 0.35 : 1;
            p.skin(Paint.WHITE); p.relief = 0.1F;
            p.rod(Paint.BODY, from, to, 0.028 * k * near, 0.034 * k, 0xFFFFFF, 1, Paint.FULL);
            p.rod(Paint.INK, from, to, 0.062 * k * pulse * near, 0.075 * k * pulse, 0x6FC0FF, 0.55F, Paint.FULL);
            p.rod(Paint.INK, from, to, 0.11 * k * pulse * near, 0.14 * k * pulse, 0x3F7CFF, 0.20F, Paint.FULL);
            p.skin(Paint.BEAM); p.band(Paint.GLOW, from, to, 0.25 * near, 0.42, 0x3F8CFF, 0x3F8CFF, 0.45F, 0.45F, Paint.FULL);
            // Small prisms run round it.
            Frame f = Frame.along(from, d, 0);
            p.skin(Paint.WHITE); p.relief = 0.6F;
            for (double s = 0.55 + a * 0.32 % 0.62; s < l - 0.1; s += 0.62) {
                double turn = s * 1.9 - a * 0.42, r = 0.17 * Math.min(1, s / 2);
                for (int i = 0; i < 2; i++) { p.gem(Paint.BODY, f.copy().move(Math.cos(turn + i * Math.PI) * r, s, Math.sin(turn + i * Math.PI) * r).turn(a * 9, 1), 0.026, 0.075, i == 0 ? 0xBDEBFF : 0x7FB6FF, 1, Paint.FULL); }
            }
            // Where it strikes, light breaks.
            Frame n = Frame.along(to, normal, a * 2.4);
            for (int i = 0; i < 7; i++) {
                double an = i * 0.8976, o = 0.62 + 0.25 * Math.sin(a * 0.5 + i * 2);
                p.skin(Paint.BEAM);
                p.band(Paint.INK, to, n.of(Math.cos(an) * o, 0.5 * o, Math.sin(an) * o), 0.035, 0.09, RAINBOW[i], RAINBOW[i], 0.95F, 0, Paint.FULL);
            }
            p.skin(Paint.WHITE);
            for (int i = 0; i < 4; i++) { p.gem(Paint.BODY, n.copy().turn(i * 90, 1).turn(i == 0 ? 0 : 38, 2).turn(a * 5, 1), 0.07 - i * 0.008, 0.2 - i * 0.02, 0xE8FBFF, 1, Paint.FULL); }
            p.relief = 1;
            p.skin(Paint.SOFT); p.sprite(Paint.GLOW, to, 0.75 * pulse, 0, 0x9CD0FF, 0.75F, Paint.FULL);
            // And its colours go on to others.
            Entity first = split.length > 0 ? by.world.getEntityByID(split[0]) : null;
            for (int i = 1; first != null && i < split.length; i++) {
                Entity e = by.world.getEntityByID(split[i]);
                if (e == null || e.isDead) { continue; }
                int c = RAINBOW[i == 1 ? 0 : i == 2 ? 3 : 6];
                Vec3d q = Show.mid(first, p.t), m = Show.mid(e, p.t);
                p.skin(Paint.WHITE); p.relief = 0.1F;
                p.rod(Paint.BODY, q, m, 0.016, 0.016, Motes.mix(c, 0xFFFFFF, 0.6), 1, Paint.FULL); p.rod(Paint.INK, q, m, 0.045 * pulse, 0.045 * pulse, c, 0.6F, Paint.FULL);
                p.relief = 1;
                p.skin(Paint.SOFT); p.sprite(Paint.GLOW, m, 0.5, 0, c, 0.8F, Paint.FULL);
            }
        }
    }

    // ---- emerald

    static final class Mirror extends Show {
        private static final int[] GREEN = {0xEAFFD8, 0x4FE08A, 0x17A854, 0xD98BFF};
        private final Vec3d from, to;
        private final float body, head, pitch, limb, swing;
        private final Mark mark;
        private final double high;

        Mirror(int id, Entity by, PacketBuffer b) {
            super(id, Spell.MIRROR, by);
            from = read(b); to = read(b);
            body = b.readFloat(); head = b.readFloat(); pitch = b.readFloat(); limb = b.readFloat(); swing = b.readFloat();
            high = by == null ? 1.8 : by.height;
            mark = new Mark(w, "mirror", from.x, from.y, from.z, 1.25);
            for (int i = 0; i < 26; i++) { double k = i / 26.0; mote(Motes.TWINKLE, Paint.SPECK, mix(from, to, k).addVector(Motes.rnd(0.15), high * 0.5 + Motes.rnd(0.4), Motes.rnd(0.15))).color(0xDFFFE8, k < 0.5 ? 0x2FCF74 : 0xC46BFF).size(0.09, 0.02).speed(to.subtract(from).normalize().scale(0.04)).spread(0.01).live(6 + (int) (k * 10), 8); }
            // He is put together from splinters where he arrives.
            for (int i = 0; i < 34; i++) { double a = i * 0.6, y = i / 34.0 * high; Vec3d q = to.addVector(0, y, 0); mote(Motes.SHARD, 0, q.addVector(Math.cos(a) * 0.95, 0.1, Math.sin(a) * 0.95)).color(GREEN[i % 4], -1).size(0.05, 0.02).to(q, 0.035).drag(0.86).spin(24).live(9, 7); }
        }
        @Override boolean tick() {
            if (age < Casts.IMAGE) { if (age % 2 == 0) { mote(Motes.TWINKLE, Paint.SPECK, from.addVector(Motes.rnd(0.45), Motes.R.nextDouble() * high, Motes.rnd(0.45))).color(0xEAFFD8, 0x2FCF74).size(0.09, 0.02).speed(0, 0.015, 0).live(8, 6); } }
            if (age == Casts.IMAGE) {
                double y = Math.toRadians(body);
                for (int i = 0; i < 88; i++) {
                    double s = Motes.rnd(0.42), h = Motes.R.nextDouble() * high, f = Motes.rnd(0.14);
                    Vec3d q = from.addVector(-Math.cos(y) * s - Math.sin(y) * f, h, -Math.sin(y) * s + Math.cos(y) * f), d = q.subtract(from.addVector(0, high * 0.5, 0)).normalize();
                    mote(Motes.SHARD, 0, q).color(GREEN[Motes.R.nextInt(8) == 0 ? 3 : Motes.R.nextInt(3)], -1).size(0.035 + Motes.R.nextDouble() * 0.055, -1).speed(d.scale(0.1 + Motes.R.nextDouble() * 0.2)).speedUp(0.07).fall(0.035, true).drag(0.96).spin(34).live(22, 26);
                }
                for (int i = 0; i < 10; i++) { mote(Motes.TWINKLE, Paint.STAR, from.addVector(Motes.rnd(0.6), Motes.R.nextDouble() * high, Motes.rnd(0.6))).color(0xFFFFFF, 0x4FE08A).size(0.26, 0.04).live(5, 7); }
            }
            return age < Casts.IMAGE + 9;
        }
        @Override void draw(Paint p) {
            float a = age + p.t;
            double fall = clamp((a - Casts.IMAGE) / 8);
            mark.turn = a * 1.2;
            p.mark(mark, (float) Math.min(clamp(a / 9), 1 - fall), 1, Paint.FULL);
            if (a >= Casts.IMAGE) { p.skin(Paint.RING); p.plate(Paint.INK, Frame.at(from.addVector(0, 0.5, 0)), 0.6 + out(fall) * 2.9, 0x7FFFB0, (float) (1 - fall), Paint.FULL); p.skin(Paint.SOFT); p.sprite(Paint.GLOW, from.addVector(0, high / 2, 0), 1.9 * (1 - fall), 0, 0x3FE08A, 0.8F, Paint.FULL); }
            else { p.skin(Paint.SOFT); p.sprite(Paint.GLOW, from.addVector(0, high / 2, 0), 1.3 + 0.2 * Math.sin(a), 0, 0x2FCF74, 0.35F, Paint.FULL); }
        }
        /** The image itself: his own shape in glass. */
        @Override void solid(Paint p) {
            float a = age + p.t;
            if (age < Casts.IMAGE) { image(p, by, from, body, MathHelper.wrapDegrees(head - body), pitch, limb, swing, a > Casts.IMAGE - 5 ? (a - Casts.IMAGE + 5) * 0.012F : 0, 0x6BFF9E, 0.82F, 0x40F280, 0.30F + 0.18F * (float) Math.sin(a * 0.9)); }
        }
    }

    /** His own shape in coloured glass, somewhere else: the skin tinted, and a shine over it. */
    static void image(Paint p, EntityLivingBase by, Vec3d from, float body, float turn, float pitch, float limb, float swing, float shake, int tint, float alpha, int shine, float strong) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!(by instanceof AbstractClientPlayer)) { return; }
        net.minecraft.client.renderer.entity.Render<?> r = mc.getRenderManager().getEntityRenderObject(by);
        if (!(r instanceof RenderLivingBase) || !(((RenderLivingBase<?>) r).getMainModel() instanceof ModelBiped)) { return; }
        ModelBiped m = (ModelBiped) ((RenderLivingBase<?>) r).getMainModel();
        Vec3d v = Show.pos(mc.getRenderViewEntity(), p.t);
        float swung = m.swingProgress; boolean sneaks = m.isSneak, child = m.isChild, rides = m.isRiding;
        GlStateManager.pushMatrix();
        GlStateManager.translate(from.x - v.x + Motes.rnd(shake), from.y - v.y, from.z - v.z + Motes.rnd(shake));
        GlStateManager.rotate(180 - body, 0, 1, 0);
        GlStateManager.enableRescaleNormal();
        GlStateManager.scale(-0.9375F, -0.9375F, 0.9375F);
        GlStateManager.translate(0, -1.501F, 0);
        GlStateManager.disableCull();
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
        try {
            m.swingProgress = 0; m.isSneak = false; m.isChild = false; m.isRiding = false;
            mc.getTextureManager().bindTexture(((AbstractClientPlayer) by).getLocationSkin());
            color(tint, alpha);
            m.render(by, limb, swing, 0, turn, pitch, 0.0625F);
            GlStateManager.disableTexture2D();
            GlStateManager.depthFunc(GL11.GL_EQUAL);
            color(shine, strong);
            m.render(by, limb, swing, 0, turn, pitch, 0.0625F);
        } catch (RuntimeException e) { noppes.npcs.LogWriter.error("RWSTAFFS image", e); }
        finally {
            GlStateManager.depthFunc(GL11.GL_LEQUAL);
            GlStateManager.enableTexture2D();
            m.swingProgress = swung; m.isSneak = sneaks; m.isChild = child; m.isRiding = rides;
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.disableBlend();
            GlStateManager.enableCull();
            GlStateManager.disableRescaleNormal();
            GlStateManager.popMatrix();
        }
    }
    private static void color(int rgb, float a) { GlStateManager.color((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F, a); }

    // ---- mithril

    static final class Ward extends Show {
        private static final int RINGS = 60;
        private static final int[] SKY = {0x9FD4FF, 0xC5B2FF, 0x8FF2DA, 0xD6ECFF};
        private final Vec3d at;
        private int life;
        private final boolean night;
        private final Mark mark;
        private final double[] feet = new double[RINGS];
        private final List<double[]> ripples = new ArrayList<double[]>();

        Ward(int id, Entity by, PacketBuffer b) {
            super(id, Spell.WARD, by);
            at = read(b); life = b.readShort(); night = life > 200;
            mark = new Mark(w, "ward", at.x, at.y, at.z, Casts.WARD * 64 / 62);
            for (int i = 0; i < RINGS; i++) { double a = i * 2 * Math.PI / RINGS, g = Staffs.ground(w, at.x + Math.cos(a) * Casts.WARD, at.y + 1.4, at.z + Math.sin(a) * Casts.WARD, 3.4); feet[i] = Double.isNaN(g) ? at.y : g; }
            for (int i = 0; i < 30; i++) { double a = i * 0.2094; mote(Motes.TWINKLE, Paint.STAR, at.addVector(0, 0.15, 0)).color(0xFFFFFF, 0x9FD4FF).size(0.16, 0.03).speed(Math.cos(a) * 0.42, 0.01, Math.sin(a) * 0.42).drag(0.9).live(12, 8); }
        }
        @Override void event(int kind, PacketBuffer b) {
            if (kind == Casts.END) { life = Math.min(life, age + 14); }
            else if (kind == Casts.STOP) {
                Vec3d q = read(b), d = new Vec3d(q.x - at.x, 0, q.z - at.z).normalize();
                ripples.add(new double[] {at.x + d.x * Casts.WARD, q.y, at.z + d.z * Casts.WARD, d.x, d.z, age});
                for (int i = 0; i < 14; i++) { mote(Motes.TWINKLE, i % 4 == 0 ? Paint.STAR : Paint.SPECK, q).color(0xFFFFFF, 0x8FBFFF).size(0.12, 0.02).speed(d.scale(0.05)).spread(0.07).drag(0.9).live(8, 10); }
            } else if (kind == Casts.SOUL) {
                Entity e = w.getEntityByID(b.readVarInt());
                if (e == null) { return; }
                for (int i = 0; i < 16; i++) { double a = i * 0.785; mote(Motes.TWINKLE, i % 5 == 0 ? Paint.STAR : Paint.SPECK, e.getPositionVector().addVector(Math.cos(a) * (e.width * 0.5 + 0.25), 0.1 + i * e.height * 0.045, Math.sin(a) * (e.width * 0.5 + 0.25))).color(0xFFFFFF, 0xA9F2DC).size(0.1, 0.03).speed(-Math.sin(a) * 0.03, 0.045, Math.cos(a) * 0.03).live(14, 10); }
            }
        }
        @Override boolean tick() {
            for (Iterator<double[]> i = ripples.iterator(); i.hasNext(); ) { if (age - i.next()[5] > 14) { i.remove(); } }
            if (age > 12 && age < life - 14 && age % 3 == 0) {
                double a = Motes.R.nextDouble() * 6.283;
                mote(Motes.FLAT, Paint.RUNE + Motes.R.nextInt(10), at.addVector(Math.cos(a) * (Casts.WARD - 0.12), 0.25, Math.sin(a) * (Casts.WARD - 0.12))).color(0xF2FAFF, SKY[Motes.R.nextInt(3)]).size(0.17, 0.13).speed(-Math.sin(a) * 0.012, 0.028, Math.cos(a) * 0.012).drag(0.995).live(44, 24);
            }
            if (age > 12 && age % 4 == 0 && age < life - 10) { double a = Motes.R.nextDouble() * 6.283, r = Math.sqrt(Motes.R.nextDouble()) * Casts.WARD; mote(Motes.TWINKLE, Paint.SPECK, at.addVector(Math.cos(a) * r, 0.1, Math.sin(a) * r)).color(0xFFFFFF, 0x9FD4FF).size(0.06, 0.02).speed(0, 0.02, 0).sway().live(30, 20); }
            return age < life;
        }
        @Override void draw(Paint p) {
            float a = age + p.t;
            double on = Math.min(clamp(a / 20), clamp((life - a) / 16)), up = Math.min(out((a - 5) / 14), soft((life - a) / 12));
            mark.turn = a * 0.12;
            p.mark(mark, (float) on, 1, Paint.FULL);
            if (up <= 0) { return; }
            // Northern lights stand on the ring.
            for (int i = 0; i < RINGS; i++) {
                int j = (i + 1) % RINGS;
                double u = i * 2 * Math.PI / RINGS, v = (i + 1) * 2 * Math.PI / RINGS, h0 = high(i, a) * up, h1 = high(j, a) * up;
                double w0 = 0.12 * Math.sin(u * 9 + a * 0.05), w1 = 0.12 * Math.sin(v * 9 + a * 0.05);
                Vec3d q = new Vec3d(at.x + Math.cos(u) * (Casts.WARD + w0), feet[i], at.z + Math.sin(u) * (Casts.WARD + w0)), r = new Vec3d(at.x + Math.cos(v) * (Casts.WARD + w1), feet[j], at.z + Math.sin(v) * (Casts.WARD + w1));
                Vec3d s = r.addVector(-Math.cos(v) * 0.18, h1, -Math.sin(v) * 0.18), o = q.addVector(-Math.cos(u) * 0.18, h0, -Math.sin(u) * 0.18);
                double c = (Math.sin(u * 3 + a * 0.03) + 1) * 1.5;
                int low = Motes.mix(SKY[(int) c % 3], SKY[((int) c + 1) % 3], c - (int) c);
                p.skin(Paint.CURTAIN, i * 7 % 11, 0, i * 7 % 11 + 5, 16);
                p.quad(Paint.INK, q, r, s, o, low, 0xF0FAFF, night ? 0.62F : 0.5F, 0.35F, Paint.FULL);
                p.quad(Paint.GLOW, q, r, s, o, low, low, night ? 0.4F : 0.22F, 0.1F, Paint.FULL);
            }
            if (night) { p.skin(Paint.BEAM); p.band(Paint.GLOW, at, at.addVector(0, 22, 0), 2.6 * up, 1.2 * up, 0xA9C8FF, 0xA9C8FF, 0.30F, 0, Paint.FULL); }
            for (double[] r : ripples) {
                double k = (a - r[5]) / 14;
                Vec3d d = new Vec3d(r[3], 0, r[4]);
                p.skin(Paint.RING);
                for (int i = 0; i < 2; i++) { double q = clamp(k * 1.5 - i * 0.35); if (q > 0 && q < 1) { p.plate(Paint.INK, Frame.along(new Vec3d(r[0], r[1], r[2]), d, 0), 0.15 + out(q) * 0.95, 0xF4FBFF, (float) (1 - q), Paint.FULL); } }
            }
        }
        private static double high(int i, double a) { double u = i * 2 * Math.PI / RINGS; return 1.55 + 0.45 * Math.sin(u * 4 + a * 0.045) + 0.3 * Math.sin(u * 7 - a * 0.07); }
    }

    static void bell(Vec3d at, float volume, float pitch) { net.minecraft.client.Minecraft.getMinecraft().world.playSound(at.x, at.y, at.z, SoundEvents.BLOCK_NOTE_CHIME, SoundCategory.PLAYERS, volume, pitch, false); }
}
