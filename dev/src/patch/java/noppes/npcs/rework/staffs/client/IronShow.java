package noppes.npcs.rework.staffs.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.Vec3d;
import noppes.npcs.rework.staffs.Act;
import noppes.npcs.rework.staffs.IronSpells;
import noppes.npcs.rework.staffs.Spell;

/** M44: swords and chains. */
final class IronShow {
    private IronShow() { }
    private static final int IRON = 0xC8CCD2, DARK = 0x6A7078;

    /** Turns flat round itself, out and back again. */
    static final class Return extends Play {
        private Vec3d q, was, v = Vec3d.ZERO, shown = Vec3d.ZERO;
        private boolean back, over;
        private int ended;
        private final List<Vec3d> trail = new ArrayList<Vec3d>();
        Return(int id, Entity by, PacketBuffer b) { super(id, Spell.RETURN, by, b); q = was = at; }
        @Override void happens(int kind, Vec3d o, Vec3d d, Entity e, int n) {
            if (kind == Act.LAUNCH) { q = was = o; v = d; if (by != null) { shown = StaffClient.gem(by, 1).subtract(o); } }
            else if (kind == Act.MORE) { q = o; v = d; back = true; }
            else if (kind == Act.STRUCK) { sparks(o, 9, 0xFFF6D0, 0xE07A20, 0.026, 0.12, 0.03); if (!back && (n & 1) == 1) { v = Vec3d.ZERO; } }
            else if (kind == Act.END) { over = true; ended = age; sparks(o, 6, 0xFFFFFF, IRON, 0.03, 0.06, 0.04); }
        }
        @Override boolean tick() {
            if (over) { return age - ended < 5; }
            was = q;
            if (back && by != null) { Vec3d d = noppes.npcs.rework.staffs.Staffs.middle(by).subtract(q); v = d.lengthVector() < 0.5 ? Vec3d.ZERO : d.normalize().scale(1.35); }
            q = q.add(v);
            trail.add(0, was); if (trail.size() > 6) { trail.remove(6); }
            return age < 90;
        }
        @Override void draw(Paint p) {
            double a = age + p.t, k = over ? 1 - (a - ended) / 5 : 1;
            Vec3d o = over ? q : mix(was, q, p.t).add(shown.scale(1 - soft(a / 5)));
            Frame f = Frame.toward(o, v.lengthSquared() < 0.01 ? new Vec3d(0, 0, 1) : v).turn(14, 2).turn(a * 52, 1).turn(90, 0);
            Sword.draw(p, f.size(1.05 * k), 2, 0, 1, light(p, o, 10));
            // The circle it cuts.
            p.skin(Paint.RING);
            for (int i = 0; i < 3 && i < trail.size() && !over; i++) { p.plate(Paint.INK, Frame.toward(mix(trail.get(i), i == 0 ? q : trail.get(i - 1), p.t).add(shown.scale(1 - soft(a / 5))), v.lengthSquared() < 0.01 ? new Vec3d(0, 0, 1) : v).turn(14, 2), 0.78 - i * 0.1, 0xF4FAFF, 0.5F - i * 0.14F, Paint.FULL); }
        }
    }

    static final class Lodestone extends Play {
        Lodestone(int id, Entity by, PacketBuffer b) { super(id, Spell.LODESTONE, by, b); }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) { if (kind == Act.HIT) { sparks(q, 10, 0xFFF6D0, 0xE07A20, 0.03, 0.12, 0.05); } }
        @Override boolean tick() {
            if (age < num - 6) { for (int i = 0; i < 7; i++) { Vec3d d = Motes.ball(2.5 + Motes.R.nextDouble() * 3.5); mote(Motes.CUBE, 0, at.addVector(d.x, Math.max(-1, d.y * 0.6), d.z)).color(i % 3 == 0 ? 0xF4F6F8 : 0x8E96A0, DARK).shaded(8).size(0.035, 0.025).to(at, 0.018).drag(0.88).spin(28).live(14, 4); } }
            if (age == num - 5) { shards(at, 26, 0x5A6068, IRON, 0.07, 0.4, 0.2); }
            return age < num + 4;
        }
        @Override void draw(Paint p) {
            double a = age + p.t, k = back(a / 7) * (1 - soft((a - num + 6) / 3));
            if (k > 0.02) {
                int l = light(p, at, 9);
                Frame f = Frame.at(at).turn(a * 7, 1).turn(a * 4, 0).size(k);
                p.skin(p.block("iron_block")); p.cube(Paint.BLOCKS, f, 0.27, 0x9AA2AC, 1, l);
                p.skin(Paint.WHITE);
                // One end red, the other blue, and splinters of iron all round.
                p.box(Paint.BODY, f, -0.2, 0.24, -0.2, 0.2, 0.42, 0.2, 0xD8403A, 1, Paint.FULL); p.box(Paint.BODY, f, -0.2, -0.42, -0.2, 0.2, -0.24, 0.2, 0x3A6AE0, 1, Paint.FULL);
                for (int i = 0; i < 14; i++) { double y = noise(i * 3, -1, 1), u = i * 2.4 + a * 0.12, r = Math.sqrt(1 - y * y), d = 0.62 + 0.12 * Math.sin(a * 0.4 + i); Frame g = Frame.along(at.addVector(Math.cos(u) * r * d, y * d, Math.sin(u) * r * d), new Vec3d(Math.cos(u) * r, y, Math.sin(u) * r), 0).size(k); p.bar(Paint.BODY, g, -0.035, -0.035, 0.035, 0.035, 0, 0, 0, 0, 0, 0.26, i % 2 == 0 ? IRON : 0x8E96A0, 1, l, true, false); }
                // The lines of its force, falling in.
                p.skin(Paint.RING);
                for (int i = 0; i < 4; i++) { double s = 1 - (a * 0.075 + i * 0.25) % 1; Frame g = Frame.at(at).turn(i * 45 + a, 1).turn(90, 0); p.plate(Paint.INK, i % 2 == 0 ? g : Frame.at(at), 0.5 + s * 5, i % 2 == 0 ? 0xF08A84 : 0x8AAAF4, (float) (0.5 * (1 - s) * k), Paint.FULL); }
                glow(p, at, 1.4 * k, 0xBFD0FF, 0.5);
            }
        }
    }

    static final class Shackles extends Play {
        private int ended = -1;
        private final Mark mark = new Mark(w, "circle", at.x, at.y, at.z, IronSpells.Shackles.R);
        Shackles(int id, Entity by, PacketBuffer b) {
            super(id, Spell.SHACKLES, by, b);
            mark.tint = 0xD8DCE2;
            for (Entity e : on) { chips(e.getPositionVector(), 8, 0.5, 0.12, 0.24); }
            chips(at, 14, 0.5, 0.14, 0.3); dust(at, 12, 0xC4BCB0, 0.25, 0.4, 0.22);
            StaffClient.it.shake(at, 0.5);
        }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) { if (kind == Act.END) { ended = age; for (Entity o : on) { Vec3d m = mid(o, 1); for (int i = 0; i < 12; i++) { mote(Motes.SHARD, 0, mix(m, at, Motes.R.nextDouble())).color(i % 2 == 0 ? IRON : DARK, -1).shaded(7).size(0.06, -1).spread(0.09).speedUp(0.1).fall(0.036, true).spin(30).live(18, 16); } } } }
        @Override boolean tick() { return ended < 0 ? age < num + 30 : age - ended < 8; }
        @Override void draw(Paint p) {
            double a = age + p.t, end = ended < 0 ? 0 : clamp((a - ended) / 4);
            mark.turn = a * 0.4;
            p.mark(mark, (float) (clamp(a / 10) * (1 - end)), 0.8F, Paint.FULL);
            Vec3d ring = at.addVector(0, 0.25 - 0.6 * end, 0);
            int l = light(p, ring, 7);
            // An iron post they all hang on.
            p.skin(p.block("iron_block")); p.box(Paint.BLOCKS, Frame.at(ring).turn(45, 1).size(back(a / 5) * (1 - end)), -0.26, -0.5, -0.26, 0.26, 0.32, 0.26, 0x8E949C, 1, l);
            p.skin(Paint.WHITE); p.box(Paint.BODY, Frame.at(ring), -0.34, 0.05, -0.34, 0.34, 0.16, 0.34, DARK, 1, l);
            if (end >= 1) { return; }
            for (int i = 0; i < on.size(); i++) {
                Entity e = on.get(i);
                if (e.isDead) { continue; }
                Vec3d q = pos(e, p.t), m = q.addVector(0, e.height * 0.55, 0);
                double g = out(a / 5), tug = Math.sin(a * 0.9 + i) * 0.05;
                chain(p, ring, mix(ring, m, g), 0.15, 0.35 * (1 - end) + tug, IRON, l);
                for (int c = 0; c < 3; c++) {
                    double u = c * 2.094 + i, r = e.width * 0.5 + 1.1;
                    Vec3d f = down(q.x + Math.cos(u) * r, q.y, q.z + Math.sin(u) * r);
                    chain(p, f.addVector(0, 0.1, 0), mix(f, q.addVector(Math.cos(u) * e.width * 0.45, e.height * (0.35 + 0.2 * c), Math.sin(u) * e.width * 0.45), g), 0.11, 0.08, 0xAEB4BC, l);
                    p.skin(Paint.WHITE); p.bar(Paint.BODY, Frame.along(f.addVector(0, -0.1, 0), new Vec3d(Math.cos(u) * 0.4, 1, Math.sin(u) * 0.4), 0), -0.07, -0.07, 0.07, 0.07, -0.03, -0.03, 0.03, 0.03, 0, 0.38, DARK, 1, l, false, true);
                }
                // Two iron bands about the body.
                p.skin(Paint.WHITE);
                for (int c = 0; c < 2; c++) { double y = e.height * (0.38 + 0.3 * c), r = e.width * 0.5 + 0.06; Frame b = Frame.at(q.addVector(0, y, 0)).turn(a * 0.2 + i * 40, 1); for (int s = 0; s < 4; s++) { p.box(Paint.BODY, b.copy().turn(s * 90, 1), -r, -0.06, r - 0.05, r, 0.06, r + 0.03, s % 2 == 0 ? IRON : 0x9AA2AC, 1, l); } }
            }
        }
    }

    static final class Wheel extends Play {
        private static final int N = 10;
        Wheel(int id, Entity by, PacketBuffer b) { super(id, Spell.WHEEL, by, b); }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) { sparks(q, kind == Act.MORE ? 14 : 9, 0xFFF6D0, 0xE07A20, 0.03, 0.14, 0.04); if (kind == Act.MORE) { mote(Motes.FLAT, Paint.STAR, q).size(0.5, 0.05).live(5, 0); } }
        @Override boolean tick() { return by != null && !by.isDead && age < num + 6; }
        @Override void draw(Paint p) {
            double a = age + p.t, k = back(a / 9) * (1 - soft((a - num) / 6));
            if (by == null || k <= 0.02) { return; }
            boolean own = StaffClient.own(by);
            Vec3d c = pos(by, p.t);
            double r = IronSpells.Wheel.R * Math.min(1, k), speed = 0.30;
            for (int i = 0; i < N; i++) {
                double u = i * 6.283 / N + a * speed, y = (own ? 0.75 : 1.05) + 0.16 * Math.sin(a * 0.12 + i * 1.9);
                Vec3d q = c.addVector(Math.cos(u) * r, y, Math.sin(u) * r), t = new Vec3d(-Math.sin(u), 0, Math.cos(u)), o = new Vec3d(Math.cos(u), 0, Math.sin(u));
                // Point forward and a little outwards, flat to the ground.
                Frame f = Frame.toward(q, t.scale(1).add(o.scale(0.35))).turn(90, 0).turn(90, 1).turn(18 * Math.sin(a * 0.1 + i), 1);
                Sword.draw(p, f.size(1.25 * k), 2, a < 9 ? 1 - a / 9 : 0, 1, light(p, q, 10));
                p.skin(Paint.BEAM);
                Vec3d last = q;
                for (int s = 1; s <= 4; s++) { double v = u - s * 0.13; Vec3d n = c.addVector(Math.cos(v) * r, y, Math.sin(v) * r); p.band(Paint.INK, last, n, 0.24 * (1 - (s - 1) / 4.0), 0.24 * (1 - s / 4.0), 0xF4FAFF, 0xBFD0DE, (float) (0.42 * (1 - (s - 1) / 4.0)), (float) (0.42 * (1 - s / 4.0)), Paint.FULL); last = n; }
            }
            p.skin(Paint.RING); p.plate(Paint.INK, Frame.at(c.addVector(0, 0.08, 0)).turn(a * 6, 1), r * 1.12, 0xE8F0F6, 0.4F, Paint.FULL);
        }
    }

    static final class Giant extends Play {
        private static final double SIZE = 9;
        private int since = -1;
        private Quake quake;
        private final Rubble rubble = new Rubble();
        private final Vec3d way;
        private final double roll;
        Giant(int id, Entity by, PacketBuffer b) {
            super(id, Spell.GIANT, by, b);
            Vec3d d = new Vec3d(at.x - to.x, 0, at.z - to.z);
            d = d.lengthVector() < 0.5 ? new Vec3d(0, 0, 1) : d.normalize();
            way = new Vec3d(d.x * 0.16, -1, d.z * 0.16).normalize(); roll = Math.toDegrees(Math.atan2(d.z, d.x)) + Motes.R.nextInt(24) - 12; // its flat side to him
        }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) {
            if (kind != Act.END || since >= 0) { return; }
            since = 0;
            quake = new Quake(w, at, 8, 1.1);
            for (int i = 0; i < 26; i++) { double u = i * 0.2417, s = 0.12 + Motes.R.nextDouble() * 0.2; rubble.add(at.addVector(Math.cos(u) * 1.3, 0.4, Math.sin(u) * 1.3), new Vec3d(Math.cos(u) * s, 0.3 + Motes.R.nextDouble() * 0.4, Math.sin(u) * s), 0.16 + Motes.R.nextDouble() * 0.2, stuff(at), 40 + Motes.R.nextInt(30)); }
            chips(at, 60, 1.4, 0.34, 0.55); dust(at, 34, 0xC4BCB0, 0.55, 1.2, 0.52); sparks(at.addVector(0, 0.4, 0), 60, 0xFFF6D0, 0xE07A20, 0.05, 0.36, 0.2);
            StaffClient.it.shake(at, 2.8); StaffClient.it.flash(at.addVector(0, 1, 0), 3);
        }
        @Override boolean tick() {
            if (since < 0) { if (age > 8) { Vec3d q = tip(age); for (int i = 0; i < 4; i++) { mote(Motes.TWINKLE, Paint.SPECK, q.subtract(way.scale(Motes.R.nextDouble() * 9)).add(Motes.ball(0.8))).color(0xFFFFFF, 0xBFD0DE).size(0.16, 0.04).live(10, 8); } } return age < num + 20; }
            since++;
            if (since > 66 && since < 96) { for (int i = 0; i < 8; i++) { Vec3d q = at.subtract(way.scale(Motes.R.nextDouble() * 11 - 1)).add(Motes.ball(0.9)); mote(Motes.CUBE, 0, q).color(0xF2F2F2, 0x8E9AA6).shaded(8).size(0.09, 0.02).speed(0, 0.03 + Motes.R.nextDouble() * 0.06, 0).spread(0.02).spin(10).live(18, 14); } }
            rubble.tick(w);
            return since < 98;
        }
        /** Where its point is. */
        private Vec3d tip(double a) { double k = clamp((a - 6) / (num - 6)); return at.addVector(0, -1.6, 0).subtract(way.scale(34 * (1 - k * k))); }
        @Override void draw(Paint p) {
            double a = age + p.t;
            if (since < 0) {
                // A gate in the sky first.
                double g = back(a / 7) * (1 - soft((a - num + 3) / 6));
                Vec3d c = at.subtract(way.scale(26));
                p.skin(Paint.RING);
                for (int i = 0; i < 3; i++) { p.plate(Paint.INK, Frame.along(c.add(way.scale(i * 1.2)), way, a * (i % 2 == 0 ? 4 : -5)), (4.6 - i * 0.8) * g, i == 1 ? 0xF2F6C0 : 0xFFFFFF, 0.8F, Paint.FULL); }
                glow(p, c, 7 * g, 0xE8ECC8, 0.7);
                shadow(p, at, 1.5 + 3 * clamp(a / num), 0.2 + 0.5 * clamp(a / num));
                if (a > 5) { Vec3d t = tip(a); blade(p, t, 1, 0); p.skin(Paint.BEAM); for (int i = 0; i < 3; i++) { Vec3d o = t.subtract(way.scale(5)).addVector((i - 1) * 1.4, 0, (i - 1) * 0.6); p.band(Paint.INK, o, o.subtract(way.scale(12)), 0.5, 0.05, 0xFFFFFF, 0xBFD0DE, 0.5F, 0, Paint.FULL); } }
                return;
            }
            double s = since + p.t, shiver = s < 14 ? Math.sin(s * 3.1) * (14 - s) * 0.11 : 0;
            blade(p, at.addVector(0, -1.6, 0), 1 - clamp((s - 64) / 32), shiver);
            quake.draw(p, s);
            rubble.draw(p);
            for (int i = 0; i < 2; i++) { double k = clamp((s - i * 3) / 13); shock(p, at.addVector(0, i * 0.15, 0), 1 + out(k) * (10 - i * 3), 0xFFFFFF, 0.9 * (1 - k)); }
        }
        private void blade(Paint p, Vec3d tip, double left, double shiver) {
            Vec3d c = tip.subtract(way.scale(SIZE * 0.66));
            Sword.draw(p, Frame.along(c, way, roll).turn(shiver, 0).size(SIZE), 2, 0, left, light(p, tip.addVector(0, 4, 0), 10));
        }
    }
}
