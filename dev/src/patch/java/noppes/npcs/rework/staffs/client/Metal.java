package noppes.npcs.rework.staffs.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.Vec3d;
import noppes.npcs.rework.staffs.Casts;
import noppes.npcs.rework.staffs.Spell;
import noppes.npcs.rework.staffs.Staff;
import noppes.npcs.rework.staffs.Staffs;

/** Bronze, iron and gold: lightning, blades, a sun. */
final class Metal {
    private Metal() { }

    // ---- bronze

    static final class Lightning extends Show {
        static final int CORE = 0xF2FFFF, RIM = 0x54E6E0;
        private static final double[] STRONG = {1, 1, 0.75, 0.35, 1, 0.85, 0.55, 0.3, 0.12};
        private final Vec3d end;
        private final List<Entity> on = new ArrayList<Entity>();
        private final List<Vec3d> at = new ArrayList<Vec3d>();
        private Mark scorch;

        Lightning(int id, Entity by, PacketBuffer b) {
            super(id, Spell.FORK, by);
            end = read(b);
            for (int n = b.readByte(); n > 0; n--) { on.add(w.getEntityByID(b.readVarInt())); at.add(read(b)); }
            if (at.isEmpty()) { sparks(end, 18); double g = Staffs.ground(w, end.x, end.y + 0.3, end.z, 0.8); if (!Double.isNaN(g)) { scorch = new Mark(w, "scorch", end.x, g, end.z, 1.1); } }
            StaffClient.it.flash(end, 1);
        }
        private void sparks(Vec3d v, int n) {
            for (int i = 0; i < n; i++) {
                boolean copper = i % 3 == 0;
                mote(Motes.CUBE, 0, v).color(copper ? 0xFFC078 : 0xFFFFFF, copper ? 0xB4521C : 0x2FC4C8).size(0.022 + Motes.R.nextDouble() * 0.02, -1).speed(Motes.ball(0.1 + Motes.R.nextDouble() * 0.16)).speedUp(0.08).fall(0.03, true).drag(0.95).spin(40).live(10, 16);
            }
        }
        @Override boolean tick() {
            for (int i = 0; i < at.size(); i++) { if (age == i + 1) { sparks(at.get(i), 13); StaffClient.it.flash(at.get(i), 0.6); } }
            for (Entity e : on) { if (e != null && !e.isDead && age < 18 && age % 3 == 0) { mote(Motes.FLAT, Paint.STAR, mid(e, 1).addVector(Motes.rnd(e.width * 0.6), Motes.rnd(e.height * 0.5), Motes.rnd(e.width * 0.6))).color(0xC8FFFA, RIM).size(0.14, 0.02).live(4, 4); } }
            return age < (scorch == null ? 20 : 90);
        }
        @Override void draw(Paint p) {
            float a = age + p.t;
            Vec3d from = by == null ? end : StaffClient.gem(by, p.t);
            int seed = id * 131 + age / 2 * 977;
            for (int i = 0; i < Math.max(1, at.size()); i++) {
                Entity e = on.isEmpty() ? null : on.get(i);
                Vec3d to = at.isEmpty() ? end : e == null || e.isDead ? at.get(i) : mid(e, p.t);
                int k = (int) (a - i * 0.8);
                if (a >= i * 0.8 && k < STRONG.length) { Bolt.strike(p, from, to, seed + i * 53, i == 0 ? 0.036 : 0.027, CORE, RIM, STRONG[k]); if (k < 3) { p.skin(Paint.SOFT); p.sprite(Paint.GLOW, to, 1.1 - k * 0.25, 0, RIM, 0.8F, Paint.FULL); p.skin(Paint.STAR); p.sprite(Paint.INK, to, 0.7 - k * 0.15, 45 * k, CORE, 1, Paint.FULL); } }
                // What is left of it crawls over those it struck.
                if (e != null && !e.isDead && a > i && a < 18 && noise(seed + i * 3) < 0.8 - a * 0.03) {
                    for (int c = 0; c < 2; c++) { double y0 = noise(seed + c + i * 9, 0.05, 0.6), an = noise(seed + c * 5 + i, 0, 6.28), r = e.width * 0.62; Vec3d q = pos(e, p.t); Bolt.draw(p, Bolt.way(q.addVector(Math.cos(an) * r, e.height * y0, Math.sin(an) * r), q.addVector(Math.cos(an + 1.3) * r, e.height * (y0 + 0.35), Math.sin(an + 1.3) * r), seed + c, 1.6), 0.014, CORE, RIM, 1); }
                }
                from = to;
            }
            if (scorch != null) { scorch.bright = a < 14; scorch.tint = a < 14 ? 0xFFFFFF : Motes.mix(0x70A8A8, 0x3A3632, (a - 14) / 12); p.mark(scorch, (float) Math.min(clamp(a / 3), (90 - a) / 25), a < 14 ? 1 : 0.85F, Paint.FULL); }
        }
    }

    // ---- iron

    /** How a blade that waits is held up: a fan over the shoulders, for himself where he can see it. */
    static Frame slot(EntityLivingBase e, int i, int of, float t, double time) {
        double a = Math.toRadians((i - (of - 1) / 2.0) * 34), bob = Math.sin(time * 0.11 + i * 1.3) * 0.045;
        if (StaffClient.own(e)) {
            Vec3d eye = Show.pos(e, t).addVector(0, e.getEyeHeight(), 0), l = e.getLook(t), r = new Vec3d(-l.z, 0, l.x).lengthSquared() < 1e-6 ? new Vec3d(1, 0, 0) : new Vec3d(-l.z, 0, l.x).normalize(), u = r.crossProduct(l);
            Vec3d at = eye.add(l.scale(1.75)).add(r.scale(Math.sin(a) * 1.75)).add(u.scale(0.42 + Math.cos(a) * 0.62 + bob));
            return flat(at, l.scale(0.5).add(u.scale(0.8)).add(r.scale(Math.sin(a) * 0.6)), l.scale(-1).add(r.scale(0.25 - Math.sin(a) * 0.3)));
        }
        double y = Math.toRadians(e.prevRotationYaw + net.minecraft.util.math.MathHelper.wrapDegrees(e.rotationYaw - e.prevRotationYaw) * t), side = Math.sin(a) * 1.25, back = -0.35;
        Vec3d q = Show.pos(e, t), at = q.addVector(-Math.cos(y) * side - Math.sin(y) * back, e.height * 0.8 + Math.cos(a) * 1.05 + bob, -Math.sin(y) * side + Math.cos(y) * back), out = new Vec3d(-Math.cos(y) * Math.sin(a), Math.cos(a), -Math.sin(y) * Math.sin(a));
        // The flat of the blade is towards the one who looks at him from the front or from behind.
        return flat(at, out, new Vec3d(-Math.sin(y), 0, Math.cos(y)));
    }
    /** Points along dir and shows its flat side as much as it can towards that. */
    private static Frame flat(Vec3d at, Vec3d dir, Vec3d side) {
        Frame f = Frame.at(at);
        Vec3d out = dir.normalize(), c = side.subtract(out.scale(side.dotProduct(out))).normalize(), s = out.crossProduct(c);
        f.ax = s.x; f.ay = s.y; f.az = s.z; f.bx = out.x; f.by = out.y; f.bz = out.z; f.cx = c.x; f.cy = c.y; f.cz = c.z;
        return f;
    }
    static final double BLADE = 0.92;

    static final class Blades extends Show {
        private static final class Blade { Vec3d at, was, v, shown; Entity goal, in; Vec3d off; int age, stuck = -1; boolean gone; }
        private final Blade[] all = new Blade[Casts.BLADES];
        private final int ready;

        Blades(int id, Entity by, int ready) { super(id, Spell.BLADES, by); this.ready = Math.max(1, ready); }
        @Override void event(int kind, PacketBuffer b) {
            int i = b.readByte();
            if (i < 0 || i >= all.length) { return; }
            if (kind == Casts.LAUNCH) {
                int of = b.readByte();
                Blade c = all[i] = new Blade();
                c.goal = w.getEntityByID(b.readVarInt()); c.at = c.was = read(b); c.v = way(b);
                c.shown = by == null ? Vec3d.ZERO : slot(by, i, of, 1, age).of(0, 0, 0).subtract(c.at);
            } else if (kind == Casts.STUCK && all[i] != null) {
                Blade c = all[i];
                Entity e = w.getEntityByID(b.readVarInt());
                boolean hit = b.readBoolean();
                c.was = c.at = read(b); c.v = way(b).normalize().scale(Casts.BLADE_SPEED);
                c.stuck = 0; c.gone = !hit;
                if (e != null) { c.in = e; c.off = c.at.subtract(e.getPositionVector()); }
                if (hit) { for (int k = 0; k < 8; k++) { mote(Motes.CUBE, 0, c.at).color(0xFFF2C0, 0xE07A20).size(0.02, -1).speed(c.v.scale(-0.05)).spread(0.08).fall(0.035, true).spin(40).live(8, 10); } }
            }
        }
        @Override boolean tick() {
            boolean any = false;
            for (int i = 0; i < all.length; i++) {
                Blade c = all[i];
                if (c == null) { any |= i < ready && age < 14; continue; }
                c.age++;
                if (c.stuck >= 0) {
                    c.stuck++;
                    if (!c.gone && c.stuck > 14 && c.stuck < 30) { Vec3d q = c.in != null ? c.in.getPositionVector().add(c.off) : c.at; for (int k = 0; k < 2; k++) { mote(Motes.CUBE, 0, q.subtract(c.v.scale(Motes.R.nextDouble() * 0.4)).add(Motes.ball(0.08))).color(0xF2F2F2, 0x8E9AA6).size(0.03, 0.01).shaded(6).speed(0, 0.02 + Motes.R.nextDouble() * 0.03, 0).spin(8).live(12, 12); } }
                    if (c.stuck > 30 || c.in != null && c.in.isDead) { c.gone = true; }
                } else { c.was = c.at; c.v = Casts.turn(c.at, c.v, c.goal != null && c.goal.isEntityAlive() ? Staffs.middle(c.goal) : null, c.age - 1); c.at = c.at.add(c.v); if (c.age > 50) { c.gone = true; } }
                any |= !c.gone;
            }
            return any;
        }
        @Override void draw(Paint p) {
            for (int i = 0; i < all.length; i++) {
                Blade c = all[i];
                if (c == null) { if (i < ready && by != null && age < 14) { Frame f = slot(by, i, ready, p.t, age + p.t); Sword.draw(p, f.size(BLADE), 2, 0, 1, Paint.lift(p.light(f.x, f.y, f.z), 9)); } continue; }
                if (c.gone) { continue; }
                if (c.stuck >= 0) {
                    Vec3d q = c.in != null ? pos(c.in, p.t).add(c.off) : c.at;
                    double k = c.stuck + p.t, shiver = c.stuck < 7 ? Math.sin(k * 5) * (7 - k) * 1.6 : 0;
                    Sword.draw(p, Frame.along(q.subtract(c.v.normalize().scale(0.34)), c.v, i * 40).turn(shiver, 0).size(BLADE), 2, 0, 1 - clamp((k - 14) / 16), Paint.lift(p.light(q), 6));
                    continue;
                }
                double k = c.age + p.t;
                Vec3d q = mix(c.was, c.at, p.t).add(c.shown.scale(1 - soft(k / 4)));
                Sword.draw(p, Frame.along(q, c.v, i * 40 + k * 22).size(BLADE), 2, 0, 1, Paint.lift(p.light(q), 10));
                Vec3d n = c.v.normalize();
                double l = Math.min(2.6, k * 1.5);
                p.skin(Paint.BEAM);
                p.band(Paint.INK, q.subtract(n.scale(0.5)), q.subtract(n.scale(0.5 + l)), 0.16, 0.02, 0xFFFFFF, 0xBFD0DE, 0.6F, 0, Paint.FULL);
            }
        }
    }

    // ---- gold

    static final class Sun extends Show {
        private static final int[] HOT = {0xFFFBE0, 0xFFE27A, 0xFFB52E, 0xFF7A1A};
        private final Vec3d at, from;
        private final double ground;
        private final Mark mark;
        private final List<Entity> burnt = new ArrayList<Entity>();
        private int rays = 99;

        Sun(int id, Entity by, PacketBuffer b) {
            super(id, Spell.SUN, by);
            at = read(b); ground = b.readDouble();
            from = this.by == null ? at : StaffClient.gem(this.by, 1);
            mark = new Mark(w, "sun", at.x, ground, at.z, Casts.SUN * 48 / 46);
        }
        @Override void event(int kind, PacketBuffer b) { if (kind == Casts.RAYS) { burnt.clear(); for (int n = b.readByte(); n > 0; n--) { Entity e = w.getEntityByID(b.readVarInt()); if (e != null) { burnt.add(e); } } rays = 0; } }
        private Vec3d rise(double k) { k = clamp(k); return mix(from, at, soft(k)).addVector(0, Math.sin(k * Math.PI) * 1.1, 0); }
        @Override boolean tick() {
            rays++;
            if (age <= 10) { for (int i = 0; i < 5; i++) { mote(Motes.TWINKLE, Paint.SPARK, rise((age + i * 0.2) / 10.0).add(Motes.ball(0.07))).color(0xFFF6C8, 0xFF9A1E).size(0.1, 0.02).spread(0.012).live(10, 12); } }
            if (age == 11) { for (int i = 0; i < 40; i++) { Vec3d d = Motes.ball(1); mote(i % 2 == 0 ? Motes.CUBE : Motes.FLAT, Paint.SPARK, at.add(d.scale(0.3))).color(0xFFF0B0, 0xFF7A1A).size(0.05, 0.02).speed(d.scale(0.12 + Motes.R.nextDouble() * 0.12)).drag(0.88).spin(20).live(14, 12); } }
            int end = Casts.SUN_RISE + Casts.SUN_SHINE;
            if (age > 12 && age < end) {
                // Tongues that rise from it and fall back.
                for (int i = 0; i < 2; i++) { Vec3d d = Motes.ball(1), s = d.crossProduct(Motes.ball(1)).normalize(); mote(Motes.CUBE, 0, at.add(d.scale(0.5))).color(0xFFE27A, 0xFF5A10).size(0.055, 0.02).speed(d.scale(0.06).add(s.scale(0.05))).to(at, 0.012).drag(0.97).spin(16).live(14, 10); }
                if (age % 3 == 0) { double a = Motes.R.nextDouble() * 6.28, r = Math.sqrt(Motes.R.nextDouble()) * Casts.SUN; mote(Motes.TWINKLE, Paint.SPECK, new Vec3d(at.x + Math.cos(a) * r, ground + 0.1, at.z + Math.sin(a) * r)).color(0xFFE79A, 0xFFB52E).size(0.07, 0.03).speed(0, 0.02 + Motes.R.nextDouble() * 0.02, 0).sway().live(26, 20); }
                if (age % 22 == 0) { w.playSound(at.x, at.y, at.z, SoundEvents.BLOCK_FIRE_AMBIENT, SoundCategory.PLAYERS, 0.8F, 0.6F, false); }
                for (Entity e : burnt) { if (rays < 9 && !e.isDead) { mote(Motes.FLAT, Paint.SPARK, mid(e, 1).addVector(Motes.rnd(e.width * 0.5), Motes.rnd(e.height * 0.45), Motes.rnd(e.width * 0.5))).color(0xFFD060, 0xD8400A).size(0.09, 0.03).speed(0, 0.05, 0).spread(0.015).live(8, 10); } }
            }
            if (age == end + 9) { for (int i = 0; i < 26; i++) { mote(Motes.CUBE, 0, at.addVector(0, -0.35, 0).add(Motes.ball(0.2))).color(0xFF9A2E, 0x5A1408).size(0.045, 0.02).speed(Motes.ball(0.07)).fall(0.012, true).drag(0.94).spin(14).live(26, 24); } }
            return age < end + 14;
        }
        @Override void draw(Paint p) {
            float a = age + p.t;
            int end = Casts.SUN_RISE + Casts.SUN_SHINE;
            if (a < 11) { star(p, rise(a / 10), 0.16 + 0.05 * Math.sin(a * 1.3), a, 1); return; }
            double k = back((a - 10) / 8), set = soft((a - end) / 10), size = k * (1 - set);
            Vec3d q = at.addVector(0, Math.sin(a * 0.09) * 0.07 - set * 0.5, 0);
            mark.turn = a * 0.45;
            p.mark(mark, (float) (out((a - 10) / 12) * (1 - set)), 1, Paint.FULL);
            if (size <= 0.02) { return; }
            star(p, q, size, a, 1 - set);
            // Its light on the ground, and shafts of it in the air.
            p.skin(Paint.SOFT);
            p.plate(Paint.GLOW, Frame.at(at.x, ground + 0.05, at.z), 5.4, 0xFFAA3C, (float) (0.34 * size), Paint.FULL);
            p.skin(Paint.BEAM);
            for (int i = 0; i < 7; i++) {
                double an = i * 0.8976 + a * 0.013, r = 2.4 + 1.5 * noise(i * 7 + id), f = 0.55 + 0.45 * Math.sin(a * 0.07 + i * 2.1);
                p.band(Paint.INK, q, new Vec3d(at.x + Math.cos(an) * r, ground, at.z + Math.sin(an) * r), 0.12, 0.62, 0xFFF0B8, 0xFFC860, (float) (0.26 * f * size), 0, Paint.FULL);
            }
            if (rays < 7) {
                float s = (float) Math.sin(Math.min(1, (rays + p.t) / 7) * Math.PI);
                for (Entity e : burnt) {
                    if (e.isDead) { continue; }
                    Vec3d m = mid(e, p.t);
                    p.skin(Paint.WHITE); p.relief = 0.1F;
                    p.rod(Paint.BODY, q, m, 0.03 * s, 0.045 * s, 0xFFFBE4, 1, Paint.FULL);
                    p.rod(Paint.INK, q, m, 0.07 * s, 0.13 * s, 0xFFB52E, 0.5F * s, Paint.FULL);
                    p.relief = 1;
                    p.skin(Paint.SOFT); p.sprite(Paint.GLOW, m, 0.9 * s, 0, 0xFFA030, 0.7F, Paint.FULL);
                }
            }
        }
        /** A sun of the size s: cubes within cubes, and more of them round it. */
        static void star(Paint p, Vec3d q, double s, double a, double warm) {
            p.relief = 0.22F;
            p.skin(Paint.SOFT);
            p.sprite(Paint.INK, q, 1.9 * s, 0, 0xFFB030, 0.5F, Paint.FULL);
            p.sprite(Paint.GLOW, q, 3.1 * s, 0, 0xFF9A2A, 0.55F, Paint.FULL);
            p.skin(Paint.WHITE);
            p.cube(Paint.BODY, Frame.at(q).turn(a * 2.1, 1).turn(30 + a * 1.3, 0).size(s), 0.36, Motes.mix(0xFF9A3A, HOT[0], warm), 1, Paint.FULL);
            p.cube(Paint.INK, Frame.at(q).turn(-a * 1.7, 1).turn(a * 2.3 + 40, 2).size(s), 0.47, HOT[1], 0.6F, Paint.FULL);
            p.cube(Paint.INK, Frame.at(q).turn(a * 1.1, 0).turn(a * 1.9, 1).size(s), 0.58, HOT[2], 0.34F, Paint.FULL);
            for (int i = 0; i < 22; i++) {
                double y = 1 - (i + 0.5) / 11, r = Math.sqrt(1 - y * y), an = i * 2.39996 + a * 0.035, d = 0.72 + 0.13 * Math.sin(a * 0.21 + i * 1.7), c = 0.045 + 0.05 * noise(i * 11);
                p.cube(Paint.BODY, Frame.at(q.addVector(Math.cos(an) * r * d * s, y * d * s, Math.sin(an) * r * d * s)).turn(a * 5 + i * 40, 1).turn(a * 4, 0).size(s), c, HOT[1 + i % 3], 1, Paint.FULL);
            }
            p.relief = 1;
        }
    }
}
