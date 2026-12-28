package noppes.npcs.rework.staffs.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.Vec3d;
import noppes.npcs.rework.staffs.Act;
import noppes.npcs.rework.staffs.Spell;
import noppes.npcs.rework.staffs.StormSpells;

/** M44: what the bronze staff calls down. */
final class StormShow {
    private StormShow() { }
    private static final int CORE = Metal.Lightning.CORE, RIM = Metal.Lightning.RIM;
    private static final double[] STRONG = {1, 1, 0.7, 0.35, 0.9, 0.6, 0.3, 0.12};
    private static double strong(double a) { return a < 0 || a >= STRONG.length ? 0 : STRONG[(int) a]; }

    static final class Spark extends Play {
        Spark(int id, Entity by, PacketBuffer b) { super(id, Spell.SPARK, by, b); sparks(to, on.isEmpty() ? 6 : 12, 0xFFFFFF, 0x2FC4C8, 0.028, 0.12, 0.05); }
        @Override boolean tick() { return age < 5; }
        @Override void draw(Paint p) {
            double a = age + p.t, s = 1 - a / 5;
            Vec3d from = by == null ? at : StaffClient.gem(by, p.t), end = on.isEmpty() || on.get(0).isDead ? to : mid(on.get(0), p.t);
            Bolt.strike(p, from, end, id * 13 + age / 2 * 71, 0.026 * (0.5 + 0.5 * s), CORE, RIM, s);
            if (a < 3) { star(p, end, 0.55 - a * 0.12, 30 * a, CORE, 1); glow(p, end, 0.9, RIM, 0.8); }
        }
    }

    static final class Clap extends Play {
        private final Quake quake;
        Clap(int id, Entity by, PacketBuffer b) {
            super(id, Spell.CLAP, by, b);
            quake = new Quake(w, at, 5, 0.42);
            dust(at, 26, 0xD8E8EC, 0.3, 0.8, 0.5);
            for (int i = 0; i < 30; i++) { double u = i * 0.21; mote(Motes.CUBE, 0, at.addVector(0, 1, 0)).color(0xFFFFFF, 0x2FC4C8).size(0.04, 0.015).speed(Math.cos(u) * 0.45, 0.05 + Motes.rnd(0.08), Math.sin(u) * 0.45).drag(0.9).fall(0.012, true).spin(30).live(12, 10); }
            StaffClient.it.shake(at, 1);
            StaffClient.it.flash(at.addVector(0, 1, 0), 1.4);
        }
        @Override boolean tick() { return age < 16; }
        @Override void draw(Paint p) {
            double a = age + p.t, k = clamp(a / 10), r = 0.8 + out(k) * StormSpells.Clap.R;
            quake.draw(p, a);
            shock(p, at, r, 0xE8FFFF, 1 - k); shock(p, at.addVector(0, 1, 0), r * 0.92, 0x7FF5EA, 0.7 * (1 - k));
            // A wall of pressed air, and lightning that runs out with it.
            p.skin(Paint.FADE);
            for (int i = 0; i < 24; i++) { double u = i * 0.2618, v = u + 0.2618, h = 1.7 * (1 - k); Vec3d q = at.addVector(Math.cos(u) * r, 0.05, Math.sin(u) * r), o = at.addVector(Math.cos(v) * r, 0.05, Math.sin(v) * r); p.quad(Paint.INK, q, o, o.addVector(0, h, 0), q.addVector(0, h, 0), 0xD8FFFF, 0x7FF5EA, (float) (0.5 * (1 - k)), 0, Paint.FULL); }
            if (a < 7) { for (int i = 0; i < 9; i++) { double u = i * 0.698 + noise(id + i); Vec3d q = at.addVector(Math.cos(u) * 0.5, 1, Math.sin(u) * 0.5), o = at.addVector(Math.cos(u) * r, 0.2 + noise(i * 3 + id) * 1.4, Math.sin(u) * r); Bolt.draw(p, Bolt.way(q, o, id + i * 7 + age / 2 * 31, 1.5), 0.022, CORE, RIM, 1 - a / 7); } }
        }
    }

    static final class Rod extends Play {
        private static final class Arc { Entity e; Vec3d at; int born, seed; }
        private final List<Arc> arcs = new ArrayList<Arc>();
        private final Vec3d tip = at.addVector(0, StormSpells.Rod.HIGH, 0);
        private final Mark mark = new Mark(w, "circle", at.x, at.y, at.z, StormSpells.Rod.R);
        private int life = num;
        Rod(int id, Entity by, PacketBuffer b) { super(id, Spell.ROD, by, b); mark.tint = 0x7FF5EA; }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) {
            if (kind == Act.END) { life = Math.min(life, age + 8); }
            else if (kind == Act.HIT) { Arc a = new Arc(); a.e = e; a.at = q; a.born = age; a.seed = Motes.R.nextInt(9999); arcs.add(a); sparks(q, 10, 0xFFFFFF, 0x2FC4C8, 0.03, 0.11, 0.06); }
        }
        @Override boolean tick() {
            if (age == 5) { chips(at, 14, 0.3, 0.14, 0.28); dust(at, 12, 0xC8C0B0, 0.2, 0.3, 0.2); StaffClient.it.flash(tip, 1.2); StaffClient.it.shake(at, 0.5); }
            for (Iterator<Arc> i = arcs.iterator(); i.hasNext(); ) { if (age - i.next().born > 8) { i.remove(); } }
            if (age > 8 && age % 5 == 0) { mote(Motes.CUBE, 0, tip).color(0xFFFFFF, age % 2 == 0 ? 0xE08A3A : 0x2FC4C8).size(0.03, 0.01).speed(Motes.ball(0.06)).fall(0.02, true).spin(30).live(10, 8); }
            return age < life + 8;
        }
        @Override void draw(Paint p) {
            double a = age + p.t, drop = a < 5 ? 14 * (1 - a / 5) * (1 - a / 5) : 0, gone = soft((a - life) / 8);
            mark.turn = a * 0.5;
            p.mark(mark, (float) (clamp((a - 6) / 14) * (1 - gone)), 0.55F, Paint.FULL);
            Vec3d q = at.addVector(0, drop - gone * 2.9, 0), t = tip.addVector(0, drop - gone * 2.9, 0);
            int l = light(p, q.addVector(0, 1.5, 0), 7);
            Frame f = Frame.at(q).turn(20, 1);
            p.skin(Paint.WHITE);
            // Bronze, wound with copper, a crown of points round a stone.
            p.bar(Paint.BODY, f, -0.17, -0.17, 0.17, 0.17, -0.12, -0.12, 0.12, 0.12, -0.3, 0.22, 0x7A4A22, 1, l, false, true);
            p.bar(Paint.BODY, f, -0.075, -0.075, 0.075, 0.075, -0.05, -0.05, 0.05, 0.05, 0.2, 2.25, 0xB4752E, 1, l, false, true);
            for (int i = 0; i < 9; i++) { double y = 0.42 + i * 0.17, r = 0.105 - i * 0.003; p.box(Paint.BODY, f.copy().turn(i * 22 + a * 1.5, 1), -r, y, -r, r, y + 0.07, r, i % 2 == 0 ? 0xE39A4E : 0xC47A34, 1, l); }
            p.box(Paint.BODY, f, -0.15, 2.12, -0.15, 0.15, 2.2, 0.15, 0xE8B060, 1, l);
            for (int i = 0; i < 4; i++) { Frame g = f.copy().move(0, 2.2, 0).turn(i * 90 + 45 + a * 1.5, 1).turn(28, 0); p.bar(Paint.BODY, g, -0.035, -0.035, 0.035, 0.035, -0.01, -0.01, 0.01, 0.01, 0, 0.5, 0xF2C078, 1, l, false, false); }
            p.gem(Paint.BODY, Frame.at(t).turn(a * 8, 1), 0.1, 0.17, 0xD8FFFF, 1, Paint.FULL);
            glow(p, t, 0.7 + 0.1 * Math.sin(a * 0.7), RIM, 0.8 * (1 - gone));
            if (gone < 0.5 && drop == 0) { for (int i = 0; i < 2; i++) { int s = id + age / 2 * 37 + i * 11; double u = noise(s) * 6.283; Bolt.draw(p, Bolt.way(t, t.addVector(Math.cos(u) * 0.45, noise(s + 1, -0.5, 0.25), Math.sin(u) * 0.45), s, 1.6), 0.014, CORE, RIM, 1); } }
            if (a > 4 && a < 10) { Bolt.strike(p, t.addVector(noise(id) * 3, 16, noise(id + 1) * 3), t, id + age / 2 * 91, 0.05, CORE, RIM, strong(a - 4)); }
            for (Arc c : arcs) { double s = strong(a - c.born); Vec3d m = c.e == null || c.e.isDead ? c.at : mid(c.e, p.t); Bolt.strike(p, t, m, c.seed + age / 2 * 53, 0.03, CORE, RIM, s); if (a - c.born < 3) { star(p, m, 0.6, 20 * a, CORE, 1); glow(p, m, 1, RIM, 0.8); } }
        }
    }

    static final class Stride extends Play {
        private final List<Mark> burnt = new ArrayList<Mark>();
        private final float yaw, pitch;
        Stride(int id, Entity by, PacketBuffer b) {
            super(id, Spell.STRIDE, by, b);
            yaw = (float) Math.toDegrees(Math.atan2(-(to.x - at.x), to.z - at.z)); pitch = 0;
            double l = at.distanceTo(to);
            for (double s = 1; s < l; s += 2.2) { Vec3d q = mix(at, to, s / l); double g = noppes.npcs.rework.staffs.Staffs.ground(w, q.x, q.y + 0.6, q.z, 2.5); if (!Double.isNaN(g)) { burnt.add(new Mark(w, "scorch", q.x, g, q.z, 0.9)); chips(new Vec3d(q.x, g, q.z), 5, 0.3, 0.1, 0.22); } }
            for (Entity e : on) { sparks(mid(e, 1), 14, 0xFFFFFF, 0x2FC4C8, 0.035, 0.16, 0.08); }
            for (int i = 0; i < 26; i++) { mote(Motes.TWINKLE, Paint.SPECK, mix(at, to, i / 26.0).addVector(Motes.rnd(0.4), 1 + Motes.rnd(0.7), Motes.rnd(0.4))).color(0xFFFFFF, RIM).size(0.12, 0.02).spread(0.04).drag(0.9).live(10, 12); }
            dust(to, 14, 0xD0E8EA, 0.28, 0.4, 0.34);
            StaffClient.it.flash(to.addVector(0, 1, 0), 1.6); StaffClient.it.flash(at.addVector(0, 1, 0), 1);
            StaffClient.it.shake(to, 1);
        }
        @Override void solid(Paint p) { double a = age + p.t; for (int i = 0; i < 4; i++) { double k = 1 - (a - i * 1.4) / 10; if (k > 0 && k <= 1) { Light.image(p, by, mix(at, to, i * 0.24), yaw, 0, 8, i * 1.6F, 1, 0.02F, 0x9FFFF6, (float) (0.65 * k), 0x7FF5EA, (float) (0.5 * k)); } } }
        @Override boolean tick() { return age < 46; }
        @Override void draw(Paint p) {
            double a = age + p.t, s = strong(a);
            Vec3d u = new Vec3d(0, 1, 0);
            if (s > 0) { for (int i = 0; i < 3; i++) { Bolt.strike(p, at.add(u), to.add(u), id + i * 37 + age / 2 * 71, i == 0 ? 0.07 : 0.03, CORE, i == 2 ? 0xE08A3A : RIM, s); } for (Entity e : on) { if (!e.isDead) { star(p, mid(e, p.t), 0.8, a * 25, CORE, s); } } }
            for (int i = 0; i < 2; i++) { shock(p, i == 0 ? to : at, 0.4 + out(a / 9) * (i == 0 ? 3.4 : 2.2), 0xD8FFFF, 0.9 * (1 - a / 9)); }
            for (Mark m : burnt) { m.bright = a < 14; m.tint = a < 14 ? 0xFFFFFF : 0x3A3632; p.mark(m, (float) Math.min(clamp(a / 3), (46 - a) / 14), a < 14 ? 1 : 0.85F, Paint.FULL); }
        }
    }

    static final class Cloud extends Play {
        private static final class Lump { double u, r, y, sx, sy, sz; int rgb; double late; }
        private static final class Strike { Vec3d at, from; int born, seed; boolean great; Mark mark; }
        private final List<Lump> lumps = new ArrayList<Lump>();
        private final List<Strike> strikes = new ArrayList<Strike>();
        private Quake quake;
        private int quaked;
        private double lit;
        Cloud(int id, Entity by, PacketBuffer b) {
            super(id, Spell.CLOUD, by, b);
            for (int i = 0; i < 74; i++) {
                Lump c = new Lump();
                double k = Math.sqrt((i + 0.5) / 74);
                c.u = i * 2.39996; c.r = k * StormSpells.Cloud.R * 0.95; c.y = Motes.rnd(0.5) + (1 - k) * 1.1; c.sx = 1 + Motes.R.nextDouble() * 1.1; c.sz = 1 + Motes.R.nextDouble() * 1.1; c.sy = 0.45 + 0.55 * (1 - k) + Motes.R.nextDouble() * 0.35; c.rgb = Motes.mix(0x2E343E, 0x6A7280, Motes.R.nextDouble() * 0.75 + 0.25 * k); c.late = Motes.R.nextDouble() * 10;
                lumps.add(c);
            }
        }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) {
            if (kind != Act.HIT) { return; }
            Strike s = new Strike();
            s.at = q; s.born = age; s.seed = Motes.R.nextInt(9999); s.great = n > 0; s.from = new Vec3d(q.x + (to.x - q.x) * 0.3 + Motes.rnd(1), to.y - 0.3, q.z + (to.z - q.z) * 0.3 + Motes.rnd(1)); s.mark = new Mark(w, "scorch", q.x, q.y, q.z, s.great ? 3 : 1.2);
            strikes.add(s);
            lit = s.great ? 1.6 : 1;
            sparks(q.addVector(0, 0.2, 0), s.great ? 60 : 20, 0xFFFFFF, 0x2FC4C8, 0.04, s.great ? 0.34 : 0.18, 0.12); chips(q, s.great ? 40 : 10, s.great ? 1 : 0.3, s.great ? 0.3 : 0.12, s.great ? 0.5 : 0.28);
            StaffClient.it.flash(q.addVector(0, 0.6, 0), s.great ? 3 : 1.3); StaffClient.it.shake(q, s.great ? 2.2 : 0.45);
            if (s.great) { quake = new Quake(w, q, 6, 1); quaked = age; dust(q, 26, 0xC8D4D8, 0.45, 1, 0.45); }
        }
        @Override boolean tick() {
            lit *= 0.72;
            if (age > 14 && age < num && age % 9 == 0) { lit = Math.max(lit, 0.35 + Motes.R.nextDouble() * 0.3); }
            if (age > 24 && age < num) { for (int i = 0; i < 3; i++) { double u = Motes.R.nextDouble() * 6.283, r = Math.sqrt(Motes.R.nextDouble()) * 8.5; Vec3d q = down(at.x + Math.cos(u) * r, at.y, at.z + Math.sin(u) * r); mote(Motes.CUBE, 0, q.addVector(0, 0.06, 0)).color(0xBFE0F0, 0x6FA8C8).size(0.025, 0.01).speed(Motes.rnd(0.04), 0.07, Motes.rnd(0.04)).fall(0.02, true).live(6, 5); } }
            for (Iterator<Strike> i = strikes.iterator(); i.hasNext(); ) { if (age - i.next().born > 60) { i.remove(); } }
            return age < num + 24;
        }
        @Override void draw(Paint p) {
            double a = age + p.t, gone = soft((a - num) / 22);
            p.relief = 0.55F;
            for (Lump c : lumps) {
                double k = soft((a - c.late) / 15) * (1 - gone);
                if (k <= 0.02) { continue; }
                double u = c.u + a * 0.006 + (1 - k) * 0.7, r = c.r + (1 - soft((a - c.late) / 15)) * 11 + gone * 4;
                Vec3d q = to.addVector(Math.cos(u) * r, c.y + 0.12 * Math.sin(a * 0.07 + c.late), Math.sin(u) * r);
                double l = clamp(lit * (1.15 - c.r / 10));
                p.skin(Paint.WHITE);
                p.box(Paint.BODY, Frame.at(q).size(0.55 + 0.45 * k), -c.sx, -c.sy, -c.sz, c.sx, c.sy, c.sz, Motes.mix(c.rgb, 0xD4F4F8, l * 0.75), 1, Paint.lift(p.light(q), 9 + (int) (6 * l)));
            }
            p.relief = 1;
            glow(p, to.addVector(0, -0.6, 0), 9, RIM, 0.12 + 0.7 * clamp(lit) * (1 - gone));
            if (a > 18 && gone < 1) {
                // Rain, a new curtain of it every other tick.
                p.skin(Paint.WHITE);
                float al = (float) (0.42 * Math.min(clamp((a - 18) / 10), 1 - gone));
                for (int i = 0; i < 90; i++) { double u = noise(i * 7) * 6.283, r = Math.sqrt(noise(i * 11 + 3)) * 8.6, h = to.y - at.y, f = (noise(i * 5) + a * 0.075) % 1; Vec3d q = new Vec3d(at.x + Math.cos(u) * r, to.y - 0.4 - f * h, at.z + Math.sin(u) * r); if (q.y - 0.7 < at.y) { continue; } p.band(Paint.INK, q, q.addVector(0.05, -0.75, 0.05), 0.016, 0.012, 0xCFE6F4, 0x8FB8D4, al, al * 0.5F, Paint.FULL); }
            }
            for (Strike s : strikes) {
                double b = a - s.born, k = strong(b);
                if (k > 0) { Bolt.strike(p, s.from, s.at, s.seed + (age - s.born) / 2 * 71, s.great ? 0.13 : 0.06, CORE, RIM, k); if (s.great) { Bolt.strike(p, s.from.addVector(0.6, 0, 0.4), s.at, s.seed + 5 + (age - s.born) / 2 * 31, 0.06, CORE, RIM, k); } if (b < 4) { star(p, s.at.addVector(0, 0.4, 0), s.great ? 2.4 : 1, b * 20, CORE, 1 - b / 4); } }
                if (b < 12) { shock(p, s.at, 0.3 + out(b / 12) * (s.great ? 6 : 1.9), 0xD8FFFF, 0.9 * (1 - b / 12)); }
                s.mark.bright = b < 12; s.mark.tint = b < 12 ? 0xFFFFFF : 0x3A3632; p.mark(s.mark, (float) Math.min(clamp(b / 3), (60 - b) / 18), b < 12 ? 1 : 0.85F, Paint.FULL);
            }
            if (quake != null) { quake.draw(p, a - quaked); }
        }
    }
}
