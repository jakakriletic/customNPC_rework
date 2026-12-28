package noppes.npcs.rework.staffs.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.Vec3d;
import noppes.npcs.rework.staffs.Act;
import noppes.npcs.rework.staffs.Spell;
import noppes.npcs.rework.staffs.SunSpells;

/** M44: gold and fire. */
final class SunShow {
    private SunShow() { }
    private static final int[] HOT = {0xFFFBE0, 0xFFE27A, 0xFFB52E, 0xFF7A1A};

    static final class Sunburst extends Play {
        Sunburst(int id, Entity by, PacketBuffer b) {
            super(id, Spell.SUNBURST, by, b);
            Vec3d g = by == null ? at : StaffClient.gem(this.by, 1);
            for (int i = 0; i < 46; i++) { Vec3d d = to.add(Motes.ball(0.45 * Math.sqrt(Motes.R.nextDouble()))).normalize(); mote(i % 3 == 0 ? Motes.CUBE : Motes.TWINKLE, Paint.SPARK, g.add(d.scale(0.3))).color(0xFFF6C8, HOT[2 + i % 2]).size(i % 3 == 0 ? 0.045 : 0.13, 0.02).speed(d.scale(0.45 + Motes.R.nextDouble() * 0.5)).drag(0.88).spin(18).live(9, 9); }
        }
        @Override boolean tick() { return age < 9; }
        @Override void draw(Paint p) {
            double a = age + p.t, k = clamp(a / 9), l = 1 + out(a / 4) * (SunSpells.Sunburst.FAR - 1);
            Vec3d g = by == null ? at : StaffClient.gem(by, p.t);
            Frame f = Frame.along(g, to, a * 3);
            p.skin(Paint.BEAM);
            for (int i = 0; i < 17; i++) { double u = i * 2.39996, r = Math.sqrt((i + 0.5) / 17) * 0.62, s = l * (0.75 + 0.25 * noise(i * 7 + id)); Vec3d q = f.of(Math.cos(u) * r * s, s, Math.sin(u) * r * s); p.band(Paint.INK, mix(g, q, 0.08 + 0.5 * k), q, 0.05, 0.30, HOT[i % 3], HOT[2], (float) (0.75 * (1 - k)), 0, Paint.FULL); p.band(Paint.GLOW, g, q, 0.1, 0.5, 0xFFB52E, 0xFF7A1A, (float) (0.35 * (1 - k)), 0, Paint.FULL); }
            if (a < 6) { Metal.Sun.star(p, g.add(to.scale(0.25)), (StaffClient.own(by) ? 0.16 : 0.4) * (1 - a / 6), a * 3, 1); }
        }
    }

    static final class Halo extends Play {
        private static final class Lick { Entity e; Vec3d at; int born; }
        private final List<Lick> licks = new ArrayList<Lick>();
        private int over = -1;
        Halo(int id, Entity by, PacketBuffer b) {
            super(id, Spell.HALO, by, b);
            for (Show s : StaffClient.it.shows()) { if (s instanceof Halo && s.by == this.by) { ((Halo) s).over = Math.max(0, s.age); } }
            if (by != null) { twinkles(mid(by, 1), 26, Paint.SPARK, 0xFFF6C8, 0xFFB52E, 0.12, 0.9, 0.06); }
        }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) { if (kind == Act.HIT) { Lick l = new Lick(); l.e = e; l.at = q; l.born = age; licks.add(l); sparks(q, 14, 0xFFE27A, 0xE0400A, 0.05, 0.12, 0.08); } }
        @Override boolean tick() {
            if (by == null || by.isDead) { return false; }
            if (age % 4 == 0 && !StaffClient.own(by)) { mote(Motes.TWINKLE, Paint.SPARK, head(1).add(Motes.ball(0.4))).color(0xFFF6C8, 0xFFB52E).size(0.08, 0.02).speed(0, -0.02, 0).live(14, 10); }
            return age < num && (over < 0 || age < over + 6);
        }
        private Vec3d head(float t) { return pos(by, t).addVector(0, by.height + (by.isSneaking() ? 0.15 : 0.42), 0); }
        @Override void draw(Paint p) {
            double a = age + p.t, end = over < 0 ? num : over + 6, k = back(a / 10) * soft((end - a) / 8);
            if (by == null || k <= 0.02) { return; }
            if (StaffClient.own(by)) { p.skin(Paint.RING); p.plate(Paint.GLOW, Frame.at(pos(by, p.t).addVector(0, 0.1, 0)).turn(a * 2, 1), 0.95 * k, 0xFFB52E, 0.55F, Paint.FULL); }
            else {
                Vec3d h = head(p.t).addVector(0, 0.04 * Math.sin(a * 0.12), 0);
                float yaw = by.prevRotationYawHead + (by.rotationYawHead - by.prevRotationYawHead) * p.t;
                Frame f = Frame.at(h).turn(-yaw, 1).turn(-8, 0).size(k);
                p.skin(Paint.WHITE); p.relief = 0.35F;
                for (int i = 0; i < 16; i++) { Frame g = f.copy().turn(i * 22.5 + a * 1.6, 1).move(0, 0, 0.36); p.box(Paint.BODY, g, -0.075, -0.035, -0.035, 0.075, 0.035, 0.035, i % 4 == 0 ? HOT[0] : i % 2 == 0 ? HOT[1] : HOT[2], 1, Paint.FULL); if (i % 4 == 0) { p.bar(Paint.BODY, g.copy().turn(90, 0), -0.035, -0.03, 0.035, 0.03, 0, 0, 0, 0, 0.03, 0.2 + 0.04 * Math.sin(a * 0.2 + i), HOT[1], 1, Paint.FULL, false, false); } }
                p.relief = 1;
                glow(p, h, 0.95 * k, 0xFFA030, 0.55);
            }
            for (Lick l : licks) {
                double s = 1 - (a - l.born) / 7;
                if (s <= 0) { continue; }
                Vec3d m = l.e == null || l.e.isDead ? l.at : mid(l.e, p.t), from = StaffClient.own(by) ? mid(by, p.t) : head(p.t);
                p.skin(Paint.WHITE); p.relief = 0; p.rod(Paint.BODY, from, m, 0.03 * s, 0.05 * s, HOT[0], 1, Paint.FULL); p.rod(Paint.INK, from, m, 0.08 * s, 0.15 * s, HOT[2], (float) (0.6 * s), Paint.FULL); p.relief = 1;
                glow(p, m, 1.1 * s, 0xFFA030, 0.8);
            }
        }
    }

    static final class Midas extends Play {
        private final Mark mark = new Mark(w, "sun", at.x, at.y, at.z, 3.3);
        Midas(int id, Entity by, PacketBuffer b) {
            super(id, Spell.MIDAS, by, b);
            for (Entity e : on) { Glaze.on(e, Glaze.GOLD, num); twinkles(mid(e, 1), 16, Paint.STAR, 0xFFFFFF, 0xFFD45E, 0.16, 0.8, 0.03); }
            for (int i = 0; i < 40; i++) { double u = i * 0.157; mote(Motes.CUBE, 0, at.addVector(0, 0.2, 0)).color(HOT[i % 3], HOT[2]).size(0.04, 0.02).speed(Math.cos(u) * 0.24, 0.07 + Motes.R.nextDouble() * 0.1, Math.sin(u) * 0.24).fall(0.018, true).drag(0.93).spin(24).live(18, 14); }
        }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) {
            if (kind != Act.END || e == null) { return; }
            Glaze.off(e);
            Vec3d m = mid(e, 1);
            for (int i = 0; i < 44; i++) { Vec3d d = Motes.ball(1); mote(i % 3 == 0 ? Motes.CUBE : Motes.SHARD, 0, m.addVector(d.x * e.width * 0.5, d.y * e.height * 0.45, d.z * e.width * 0.5)).color(HOT[i % 3], i % 2 == 0 ? 0xF7A51E : 0xD88A10).size(0.07, -1).speed(d.scale(0.17)).speedUp(0.1).fall(0.038, true).spin(30).live(26, 24); }
            // Some of it falls down as coins.
            for (int i = 0; i < 8; i++) { mote(Motes.TWINKLE, Paint.STAR, m.add(Motes.ball(0.6))).color(0xFFFFFF, 0xFFD45E).size(0.24, 0.04).live(8, 10); }
        }
        @Override boolean tick() {
            for (Entity e : on) { if (age < num && age % 3 == 0 && !e.isDead) { mote(Motes.TWINKLE, Paint.STAR, mid(e, 1).add(new Vec3d(Motes.rnd(e.width * 0.6), Motes.rnd(e.height * 0.5), Motes.rnd(e.width * 0.6)))).color(0xFFFFFF, 0xFFE27A).size(0.13, 0.03).live(7, 6); } }
            return age < num + 6;
        }
        @Override void draw(Paint p) {
            double a = age + p.t, end = clamp((a - num + 8) / 10);
            mark.turn = a * 0.4;
            p.mark(mark, (float) (clamp(a / 6) * (1 - end)), 1, Paint.FULL);
            if (a < 10) { shock(p, at, 0.4 + out(a / 10) * 3.4, HOT[1], 1 - a / 10); if (by != null) { Vec3d g = StaffClient.gem(by, p.t); p.skin(Paint.BEAM); p.band(Paint.INK, g, at.addVector(0, 0.8, 0), 0.05, 0.3, HOT[0], HOT[2], (float) (0.8 * (1 - a / 10)), (float) (0.8 * (1 - a / 10)), Paint.FULL); } }
            // Those whose body cannot be painted at least stand in gold.
            for (Entity e : on) { if (e.isDead || a > num) { continue; } Vec3d q = pos(e, p.t); double r = e.width * 0.5 + 0.25, g = out(a / 6); p.skin(p.block("gold_block")); p.box(Paint.BLOCKS, Frame.at(q), -r * g, -0.05, -r * g, r * g, 0.14 * g, r * g, 0xFFFFFF, 1, light(p, q.addVector(0, 0.4, 0), 10)); glow(p, mid(e, p.t), e.height * 0.7, 0xFFB52E, 0.25 + (a > num - 14 ? 0.3 * Math.sin(a * 1.4) : 0)); }
        }
    }

    static final class Phoenix extends Play {
        private Vec3d q, was, v;
        private int ended = -1;
        private boolean home;
        private final List<Vec3d> trail = new ArrayList<Vec3d>();
        Phoenix(int id, Entity by, PacketBuffer b) { super(id, Spell.PHOENIX, by, b); q = was = at; v = to; for (int i = 0; i < 40; i++) { mote(i % 2 == 0 ? Motes.FLAT : Motes.CUBE, Paint.SPARK, at).color(HOT[1], 0xD8380A).size(0.12, 0.03).speed(Motes.ball(0.2)).drag(0.9).spin(14).live(14, 14); } }
        @Override void happens(int kind, Vec3d o, Vec3d d, Entity e, int n) {
            if (kind == Act.MOVE) { was = q; q = o; v = d; trail.add(0, o); if (trail.size() > 12) { trail.remove(12); } }
            else if (kind == Act.END) { ended = age; home = n == 1; for (int i = 0; i < 50; i++) { mote(i % 2 == 0 ? Motes.FLAT : Motes.TWINKLE, Paint.SPARK, o.add(Motes.ball(0.5))).color(HOT[1], 0xE0400A).size(0.14, 0.03).speed(Motes.ball(0.14)).speedUp(0.05).drag(0.9).spin(12).live(16, 14); } if (home && e != null) { mends(e, 0xFFF6C8, 0xFFB52E); } }
        }
        @Override boolean tick() {
            if (ended < 0) { for (int i = 0; i < 5; i++) { mote(i % 2 == 0 ? Motes.FLAT : Motes.CUBE, Paint.SPARK, q.add(Motes.ball(0.9)).subtract(v.scale(0.8))).color(i == 0 ? 0xFFF6C8 : HOT[2], 0xB82A08).size(0.13, 0.02).speed(v.scale(-0.05)).speedUp(-0.01).spread(0.03).drag(0.95).spin(12).live(14, 18); } }
            return ended < 0 ? age < 200 : age - ended < 4;
        }
        @Override void draw(Paint p) {
            if (ended >= 0) { return; }
            double a = age + p.t, s = 1.25 * back(a / 6);
            Vec3d c = mix(was, q, p.t);
            bird(p, Frame.toward(c, v).size(s), a);
            glow(p, c, 2.6, 0xFF8A1E, 0.75);
            Vec3d last = c;
            p.skin(Paint.BEAM);
            for (int i = 1; i < trail.size(); i++) { Vec3d o = mix(trail.get(i), trail.get(i - 1), p.t); double k0 = (i - 1.0) / 12, k1 = i / 12.0; p.band(Paint.INK, last, o, 0.75 * (1 - k0), 0.75 * (1 - k1), Motes.mix(HOT[1], 0xD8380A, k0), Motes.mix(HOT[1], 0xD8380A, k1), (float) (0.5 * (1 - k0)), (float) (0.5 * (1 - k1)), Paint.FULL); last = o; }
        }
        static void bird(Paint p, Frame f, double a) {
            p.skin(Paint.WHITE); p.relief = 0.4F;
            int l = Paint.FULL;
            p.box(Paint.BODY, f, -0.2, -0.17, -0.45, 0.2, 0.2, 0.35, HOT[3], 1, l); p.box(Paint.BODY, f, -0.16, -0.23, -0.2, 0.16, -0.1, 0.38, HOT[1], 1, l);
            Frame n = f.copy().move(0, 0.12, 0.33).turn(-28, 0);
            p.box(Paint.BODY, n, -0.12, -0.12, 0, 0.12, 0.12, 0.4, HOT[2], 1, l);
            Frame h = n.copy().move(0, 0.03, 0.42).turn(34, 0);
            p.box(Paint.BODY, h, -0.14, -0.13, -0.06, 0.14, 0.15, 0.24, HOT[1], 1, l);
            p.bar(Paint.BODY, h.copy().move(0, 0, 0.24).turn(90, 0), -0.07, -0.06, 0.07, 0.06, -0.01, -0.01, 0.01, 0.01, 0, 0.24, 0x9A3A10, 1, l, false, false);
            for (int i = -1; i <= 1; i += 2) { p.box(Paint.BODY, h, i * 0.142 - 0.01, 0.02, 0.1, i * 0.142 + 0.01, 0.08, 0.17, 0x3A0A04, 1, l); }
            for (int i = 0; i < 3; i++) { p.bar(Paint.BODY, h.copy().move(0, 0.13, 0.12 - i * 0.1).turn(-38 - i * 16, 0), -0.035, -0.03, 0.035, 0.03, -0.01, -0.01, 0.01, 0.01, 0, 0.36 - i * 0.05, HOT[i], 1, l, false, false); }
            double flap = Math.sin(a * 0.62) * 34 + 8, bend = Math.sin(a * 0.62 - 0.9) * 26 - 6;
            for (int i = -1; i <= 1; i += 2) {
                Frame w1 = f.copy().move(i * 0.17, 0.12, 0.05).turn(i * flap, 2), w2 = w1.copy().move(i * 0.8, 0, 0).turn(i * bend, 2);
                p.box(Paint.BODY, w1, i < 0 ? -0.8 : 0, -0.05, -0.12, i < 0 ? 0 : 0.8, 0.05, 0.2, HOT[3], 1, l); p.box(Paint.BODY, w2, i < 0 ? -0.75 : 0, -0.04, -0.06, i < 0 ? 0 : 0.75, 0.04, 0.17, HOT[2], 1, l);
                // Feathers of flame.
                for (int k = 0; k < 9; k++) { boolean in = k < 4; double x = in ? 0.1 + k * 0.2 : (k - 4) * 0.17 + 0.03, len = 0.42 + (in ? k * 0.07 : 0.3 - Math.abs(k - 6) * 0.05) + 0.05 * Math.sin(a * 0.8 + k); Frame g = (in ? w1 : w2).copy().move(i * x, 0, -0.06).turn(i * (in ? 0 : (k - 4) * 11), 1); p.box(Paint.BODY, g, -0.075, -0.022, -len, 0.075, 0.022, 0, k % 2 == 0 ? HOT[2] : HOT[1], 1, l); p.box(Paint.INK, g, -0.06, -0.015, -len - 0.24, 0.06, 0.015, -len, HOT[3], 0.65F, l); }
            }
            for (int i = -1; i <= 1; i++) { Frame t = f.copy().move(i * 0.1, 0, -0.42); for (int k = 0; k < 6; k++) { t.turn(Math.sin(a * 0.3 - k * 0.7 + i) * 7, 1).turn(4 - 2 * Math.sin(a * 0.22 - k * 0.6), 0); double r = k == 4 ? 0.12 : 0.055; p.box(Paint.BODY, t, -r, -0.025, -0.32, r, 0.025, 0, k == 4 ? HOT[0] : HOT[1 + (k + i + 3) % 3], 1, l); t.move(0, 0, -0.32); } }
            p.relief = 1;
        }
    }

    static final class Noon extends Play {
        private Vec3d q, was, next;
        private final List<Object[]> burnt = new ArrayList<Object[]>();
        private Mark mark;
        Noon(int id, Entity by, PacketBuffer b) { super(id, Spell.NOON, by, b); q = was = next = at; }
        @Override void happens(int kind, Vec3d o, Vec3d d, Entity e, int n) { if (kind == Act.MOVE) { next = o; } }
        @Override boolean tick() {
            was = q; q = mix(q, next, 0.55);
            mark = new Mark(w, "sun", q.x, q.y, q.z, SunSpells.Noon.R * 1.25);
            if (age >= SunSpells.Noon.COMES && age < num) {
                for (int i = 0; i < 6; i++) { double u = Motes.R.nextDouble() * 6.283, r = Math.sqrt(Motes.R.nextDouble()) * SunSpells.Noon.R; mote(i % 2 == 0 ? Motes.CUBE : Motes.FLAT, Paint.SPARK, q.addVector(Math.cos(u) * r, 0.1, Math.sin(u) * r)).color(HOT[1], 0xD8380A).size(0.1, 0.02).speed(Math.cos(u) * 0.03, 0.12 + Motes.R.nextDouble() * 0.2, Math.sin(u) * 0.03).drag(0.95).spin(14).live(14, 14); }
                if (age % 3 == 0) { chips(q, 3, 1.6, 0.14, 0.24); burnt.add(new Object[] {new Mark(w, "scorch", q.x + Motes.rnd(0.8), q.y, q.z + Motes.rnd(0.8), 1.5), age}); }
                StaffClient.it.shake(q, 0.35);
            }
            if (age == SunSpells.Noon.COMES) { dust(q, 26, 0xFFE8C0, 0.4, 1, 0.42); StaffClient.it.shake(q, 1.6); StaffClient.it.flash(q.addVector(0, 1, 0), 3); }
            for (java.util.Iterator<Object[]> i = burnt.iterator(); i.hasNext(); ) { if (age - (Integer) i.next()[1] > 50) { i.remove(); } }
            return age < num + 34;
        }
        @Override void draw(Paint p) {
            double a = age + p.t, on = soft((a - SunSpells.Noon.COMES + 3) / 4) * (1 - soft((a - num) / 7)), sun = back(a / 14) * (1 - soft((a - num) / 10));
            Vec3d o = mix(was, q, p.t), s = o.addVector(0, 19, 0);
            for (Object[] b : burnt) { double k = a - (Integer) b[1]; Mark m = (Mark) b[0]; m.bright = false; m.tint = 0x5A4032; p.mark(m, (float) Math.min(clamp(k / 4), (50 - k) / 18), 0.8F, 0); }
            if (mark != null && sun > 0) { mark.turn = a * 0.8; p.mark(mark, (float) (clamp(a / 16) * sun), 1, Paint.FULL); }
            if (sun <= 0.02) { return; }
            Metal.Sun.star(p, s, 3.4 * sun, a * 0.7, 1);
            p.skin(Paint.RING); for (int i = 0; i < 3; i++) { p.plate(Paint.INK, Frame.at(s.addVector(0, -2.4 - i * 1.3, 0)).turn(a * (i % 2 == 0 ? 3 : -4), 1), (4 - i * 0.7) * sun, HOT[i], 0.75F, Paint.FULL); }
            // A thin ray shows where it will be.
            if (on < 0.05) { p.skin(Paint.BEAM); p.band(Paint.INK, o, s, 0.1, 0.1, HOT[0], HOT[2], 0.6F, 0.6F, Paint.FULL); return; }
            double r = SunSpells.Noon.R * on * (1 + 0.05 * Math.sin(a * 1.3));
            pillar(p, o, 19, r, a * 3, HOT[0], HOT[2], 0.95);
            for (int i = 0; i < 7; i++) { double y = 18 - (a * 1.4 + i * 2.6) % 18; p.skin(Paint.RING); p.plate(Paint.INK, Frame.at(o.addVector(0, y, 0)), r * 1.15, HOT[1], (float) (0.5 * on), Paint.FULL); }
            for (int i = 0; i < 12; i++) { double u = i * 0.5236 + a * 0.09, h = 0.9 + 0.6 * Math.sin(a * 0.8 + i * 2.2), d = r * 0.95; p.skin(Paint.WHITE); p.bar(Paint.INK, Frame.at(o.addVector(Math.cos(u) * d, 0, Math.sin(u) * d)).turn(-Math.toDegrees(u) + a * 6, 1), -0.22, -0.22, 0.22, 0.22, 0, 0, 0, 0, 0, h * on, i % 2 == 0 ? HOT[2] : HOT[3], 0.75F, Paint.FULL, false, false); }
            glow(p, o.addVector(0, 0.6, 0), 4.6 * on, 0xFFA030, 0.85);
        }
    }
}
