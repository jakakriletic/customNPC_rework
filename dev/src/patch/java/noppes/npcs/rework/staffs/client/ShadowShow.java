package noppes.npcs.rework.staffs.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.Vec3d;
import noppes.npcs.rework.staffs.Act;
import noppes.npcs.rework.staffs.ShadowSpells;
import noppes.npcs.rework.staffs.Spell;

/** M44: bones, chains, a mouth, and he himself. */
final class ShadowShow {
    private ShadowShow() { }
    private static final int INK = 0x1A070E, BLOOD = 0x5A0F1C, RED = 0xFF2E22, HOT = 0xFFB088, BONE = 0xE8DCC8;

    static final class Skull extends Play.Flight {
        Skull(int id, Entity by, PacketBuffer b) { super(id, Spell.SKULL, by, b); bend = 0.16; }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) { if (kind == Act.MORE) { Shot s = shot(n); if (s != null) { s.goal = e; } } else { super.happens(kind, q, v, e, n); } }
        @Override void hit(Shot s, Vec3d q, Entity e, boolean over) { for (int i = 0; i < 16; i++) { mote(Motes.CUBE, 0, q).color(i % 3 == 0 ? RED : BONE, i % 3 == 0 ? INK : 0x9A8E7A).size(0.05, -1).speed(Motes.ball(0.12)).speedUp(0.06).fall(0.034, true).spin(30).live(14, 14); } puff(q, 5, 0x3A101A, 0.25, 0.3); }
        @Override void flies(Shot s) { for (int i = 0; i < 3; i++) { mote(Motes.FLAT, i == 0 ? Paint.SPARK : Paint.DUST, s.at.add(Motes.ball(0.18))).color(i == 0 ? RED : 0x32101A, INK).size(i == 0 ? 0.08 : 0.2, i == 0 ? 0.02 : 0.34).alpha(i == 0 ? 1 : 0.5).speed(0, 0.02, 0).spread(0.012).drag(0.93).spin(6).live(12, 10); } }
        @Override void draw(Paint p, Shot s, Vec3d q, Vec3d n, double a) { skull(p, Frame.toward(q, n).turn(Math.sin(a * 0.35) * 9, 2).size(0.95), 9 + 13 * Math.abs(Math.sin(a * 0.55)), light(p, q, 11)); trail(p, s, q, 0.3, RED, BLOOD, 0.45); glow(p, q, 0.85, RED, 0.5); }
        static void skull(Paint p, Frame f, double open, int l) {
            p.skin(Paint.WHITE);
            p.box(Paint.BODY, f, -0.25, -0.05, -0.26, 0.25, 0.35, 0.22, BONE, 1, l); p.box(Paint.BODY, f, -0.18, -0.14, 0.0, 0.18, 0.0, 0.24, 0xD8CAB2, 1, l);
            for (int s = -1; s <= 1; s += 2) { p.box(Paint.BODY, f, s * 0.12 - 0.07, 0.05, 0.2, s * 0.12 + 0.07, 0.18, 0.235, 0x14060A, 1, l); p.box(Paint.BODY, f, s * 0.12 - 0.035, 0.08, 0.22, s * 0.12 + 0.035, 0.15, 0.25, RED, 1, Paint.FULL); }
            p.box(Paint.BODY, f, -0.03, -0.02, 0.2, 0.03, 0.05, 0.25, 0x14060A, 1, l);
            for (int i = 0; i < 4; i++) { p.box(Paint.BODY, f, -0.15 + i * 0.08, -0.2, 0.18, -0.09 + i * 0.08, -0.13, 0.24, 0xFFF8E8, 1, l); }
            Frame j = f.copy().move(0, -0.12, -0.02).turn(open, 0);
            p.box(Paint.BODY, j, -0.17, -0.16, 0.02, 0.17, -0.07, 0.24, 0xD0C0A6, 1, l); for (int i = 0; i < 4; i++) { p.box(Paint.BODY, j, -0.15 + i * 0.08, -0.08, 0.19, -0.09 + i * 0.08, -0.02, 0.24, 0xFFF8E8, 1, l); }
        }
    }

    /** An arm that comes out of the ground and closes its fingers. */
    static void arm(Paint p, Frame f, double high, double grip, int skin, int nail, int l) {
        p.skin(Paint.WHITE); p.relief = 0.8F;
        p.box(Paint.BODY, f, -0.075, -0.3, -0.06, -0.01, high * 0.8, 0.06, skin, 1, l); p.box(Paint.BODY, f, 0.015, -0.3, -0.055, 0.075, high * 0.8, 0.05, skin, 1, l);
        Frame h = f.copy().move(0, high * 0.8, 0).turn(16 * grip, 0);
        p.box(Paint.BODY, h, -0.13, 0, -0.05, 0.13, 0.24, 0.05, skin, 1, l);
        for (int i = 0; i < 4; i++) { Frame g = h.copy().move(-0.105 + i * 0.07, 0.22, 0).turn(12 + 62 * grip, 0); p.box(Paint.BODY, g, -0.026, 0, -0.03, 0.026, 0.17, 0.03, skin, 1, l); Frame o = g.move(0, 0.16, 0).turn(10 + 58 * grip, 0); p.box(Paint.BODY, o, -0.022, 0, -0.025, 0.022, 0.13, 0.025, skin, 1, l); p.bar(Paint.BODY, o.move(0, 0.13, 0), -0.02, -0.02, 0.02, 0.02, 0, 0, 0, 0, 0, 0.09, nail, 1, l, false, false); }
        Frame t = h.copy().move(0.13, 0.08, 0).turn(-48 + 40 * grip, 2).turn(40 * grip, 0); p.box(Paint.BODY, t, -0.025, 0, -0.03, 0.03, 0.2, 0.03, skin, 1, l);
        p.relief = 1;
    }
    /** A dark hole in the ground, embers at its edge. */
    static void pool(Paint p, Vec3d q, double r, double a, double alpha) {
        p.skin(Paint.SOFT); p.plate(Paint.INK, Frame.at(q.addVector(0, 0.05, 0)), r * 1.25, 0x000000, (float) alpha, Paint.FULL); p.plate(Paint.INK, Frame.at(q.addVector(0, 0.06, 0)).turn(45, 1), r * 1.1, 0x120308, (float) alpha, Paint.FULL);
        p.skin(Paint.RING); p.plate(Paint.INK, Frame.at(q.addVector(0, 0.08, 0)).turn(a * 2, 1), r, 0xB3161A, (float) (0.8 * alpha), Paint.FULL); p.plate(Paint.INK, Frame.at(q.addVector(0, 0.09, 0)).turn(-a * 3, 1), r * 0.8, BLOOD, (float) (0.7 * alpha), Paint.FULL);
    }

    static final class Hands extends Play {
        private static final class Hand { Vec3d at, d; double high, late; int seed; }
        private final List<Hand> all = new ArrayList<Hand>();
        private final Mark mark = new Mark(w, "crack", at.x, at.y, at.z, ShadowSpells.Hands.R * 1.2);
        Hands(int id, Entity by, PacketBuffer b) {
            super(id, Spell.HANDS, by, b);
            for (int i = 0; i < 16; i++) { double u = i * 2.4, r = Math.sqrt((i + 0.6) / 16) * ShadowSpells.Hands.R; hand(down(at.x + Math.cos(u) * r, at.y, at.z + Math.sin(u) * r), new Vec3d(Motes.rnd(0.35), 1, Motes.rnd(0.35)), 0.6 + Motes.R.nextDouble() * 0.6, r); }
            for (Entity e : on) { Vec3d q = e.getPositionVector(); for (int i = 0; i < 4; i++) { double u = i * 1.57 + 0.5, r = e.width * 0.5 + 0.45; hand(down(q.x + Math.cos(u) * r, q.y, q.z + Math.sin(u) * r), new Vec3d(-Math.cos(u) * 0.42, 1, -Math.sin(u) * 0.42), e.height * (0.45 + 0.16 * (i % 2)), 0.5); } }
            chips(at, 22, 2.4, 0.1, 0.24);
        }
        private void hand(Vec3d q, Vec3d d, double high, double r) { Hand h = new Hand(); h.at = q; h.d = d; h.high = high; h.late = r * 1.3; h.seed = Motes.R.nextInt(999); all.add(h); }
        @Override boolean tick() { if (age < num) { double u = Motes.R.nextDouble() * 6.283, r = Motes.R.nextDouble() * 3.3; mote(Motes.FLAT, age % 2 == 0 ? Paint.DUST : Paint.SPARK, at.addVector(Math.cos(u) * r, 0.1, Math.sin(u) * r)).color(age % 2 == 0 ? 0x32101A : RED, INK).size(age % 2 == 0 ? 0.3 : 0.08, age % 2 == 0 ? 0.5 : 0.02).alpha(age % 2 == 0 ? 0.5 : 1).speed(0, 0.04, 0).spin(5).live(18, 12); } return age < num + 12; }
        @Override void draw(Paint p) {
            double a = age + p.t, gone = soft((a - num) / 10);
            pool(p, at, ShadowSpells.Hands.R * out(a / 7), a, 0.85 * (1 - gone));
            mark.tint = Motes.mix(0xFFFFFF, 0x8A3A3A, gone); p.mark(mark, (float) (clamp(a / 6) * (1 - gone)), 0.95F, Paint.FULL);
            for (Hand h : all) {
                double k = back((a - h.late) / 5) * (1 - gone);
                if (k <= 0.02) { continue; }
                double sway = Math.sin(a * 0.25 + h.seed) * 8;
                Frame f = Frame.along(h.at.addVector(0, (k - 1) * (h.high + 0.6), 0), h.d, 0);
                // The palm is turned to where it leans.
                Vec3d in = new Vec3d(h.d.x, 0, h.d.z);
                if (in.lengthSquared() > 0.01) { Vec3d c = in.subtract(new Vec3d(f.bx, f.by, f.bz).scale(in.dotProduct(new Vec3d(f.bx, f.by, f.bz)))).normalize(), s = new Vec3d(f.bx, f.by, f.bz).crossProduct(c); f.ax = s.x; f.ay = s.y; f.az = s.z; f.cx = c.x; f.cy = c.y; f.cz = c.z; }
                arm(p, f.turn(sway * 0.5, 2).size(1.35), h.high / 1.35, 0.35 + 0.45 * soft((a - h.late - 4) / 4) + 0.12 * Math.sin(a * 0.4 + h.seed), h.seed % 3 == 0 ? BONE : 0x3A1620, h.seed % 3 == 0 ? 0xC8B89A : RED, light(p, h.at.addVector(0, 0.5, 0), 8));
            }
        }
    }

    static final class Leash extends Play {
        private final List<Entity> lost = new ArrayList<Entity>();
        Leash(int id, Entity by, PacketBuffer b) { super(id, Spell.LEASH, by, b); for (Entity e : on) { puff(mid(e, 1), 5, 0x3A101A, 0.25, 0.5); } }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) {
            if (kind == Act.END && e != null) { on.remove(e); snap(e); }
            else if (kind == Act.MORE && by != null) { twinkles(mid(by, 1), 8, Paint.SPARK, 0xFFD8CC, RED, 0.12, 0.6, 0.05); }
        }
        private void snap(Entity e) { if (by == null) { return; } for (int i = 0; i < 16; i++) { mote(Motes.SHARD, 0, mix(mid(by, 1), mid(e, 1), Motes.R.nextDouble())).color(i % 2 == 0 ? BLOOD : INK, -1).shaded(8).size(0.06, -1).spread(0.07).fall(0.034, true).spin(26).live(14, 14); } }
        @Override boolean tick() {
            if (age == num || by == null || by.isDead) { for (Entity e : on) { snap(e); } return false; }
            for (Entity e : on) { if (age % 3 == 0 && !e.isDead) { mote(Motes.FLAT, Paint.SPARK, mid(e, 1).add(Motes.ball(0.4))).color(0xFFB0A0, 0x8E1420).size(0.12, 0.03).to(mid(by, 1), 0.012).drag(0.88).live(18, 6); } }
            return !on.isEmpty();
        }
        @Override void draw(Paint p) {
            double a = age + p.t, g = out(a / 6);
            if (by == null) { return; }
            Vec3d c = StaffClient.own(by) ? pos(by, p.t).addVector(0, by.height * 0.5, 0) : mid(by, p.t);
            for (int i = 0; i < on.size(); i++) {
                Entity e = on.get(i);
                if (e.isDead) { continue; }
                Vec3d m = mid(e, p.t), end = mix(c, m, g);
                int l = light(p, m, 10);
                chain(p, c, end, 0.13, 0.25 + 0.1 * Math.sin(a * 0.3 + i), i % 2 == 0 ? 0x7A1420 : 0x5A1020, l);
                p.skin(Paint.BEAM); p.band(Paint.INK, c, end, 0.12, 0.2, RED, RED, 0.28F, 0.4F, Paint.FULL);
                // His life runs along it.
                for (int k = 0; k < 4; k++) { double s = 1 - (a * 0.045 + k * 0.25 + i * 0.1) % 1; Vec3d q = mix(c, end, s).addVector(0, -Math.sin(s * Math.PI) * 0.25, 0); p.skin(Paint.WHITE); p.cube(Paint.BODY, Frame.at(q).turn(a * 9 + k * 40, 1).turn(a * 7, 0), 0.055 + 0.03 * s, HOT, 1, Paint.FULL); glow(p, q, 0.4, RED, 0.8); }
                p.skin(Paint.WHITE); double r = e.width * 0.5 + 0.08; Vec3d q = pos(e, p.t).addVector(0, e.height * 0.72, 0); for (int s = 0; s < 4; s++) { Frame f = Frame.at(q).turn(s * 90 + a * 1.5, 1); p.box(Paint.BODY, f, -r, -0.055, r - 0.04, r, 0.055, r + 0.04, 0x4A0E18, 1, l); p.bar(Paint.BODY, f.copy().move(0, 0, r + 0.03).turn(90, 0), -0.05, -0.05, 0.05, 0.05, 0, 0, 0, 0, 0, 0.2, 0x8E1420, 1, l, false, false); }
            }
        }
    }

    static final class Maw extends Play {
        private int since = -1;
        private Quake quake;
        Maw(int id, Entity by, PacketBuffer b) { super(id, Spell.MAW, by, b); chips(at, 26, 2.4, 0.1, 0.26); }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) {
            if (kind != Act.END || since >= 0) { return; }
            since = 0; quake = new Quake(w, at, 5, 0.8);
            for (int i = 0; i < 50; i++) { mote(i % 2 == 0 ? Motes.CUBE : Motes.FLAT, i % 2 == 0 ? 0 : Paint.DUST, at.addVector(Motes.rnd(1.2), 1 + Motes.R.nextDouble() * 1.6, Motes.rnd(1.2))).color(i % 3 == 0 ? RED : BLOOD, INK).size(i % 2 == 0 ? 0.07 : 0.4, i % 2 == 0 ? 0.03 : 0.8).alpha(i % 2 == 0 ? 1 : 0.5).speed(Motes.ball(0.22)).speedUp(0.08).fall(0.02, true).drag(0.92).spin(20).live(18, 16); }
            StaffClient.it.shake(at, 1.8);
        }
        @Override boolean tick() {
            if (since < 0) { for (int i = 0; i < 6; i++) { double u = Motes.R.nextDouble() * 6.283, r = 2.6 + Motes.R.nextDouble() * 1.6; mote(Motes.FLAT, i % 2 == 0 ? Paint.DUST : Paint.SPARK, at.addVector(Math.cos(u) * r, 0.2 + Motes.R.nextDouble(), Math.sin(u) * r)).color(i % 2 == 0 ? 0x32101A : RED, INK).size(i % 2 == 0 ? 0.3 : 0.09, 0.05).alpha(i % 2 == 0 ? 0.55 : 1).to(at.addVector(0, -0.4, 0), 0.02).drag(0.88).spin(6).live(12, 6); } return age < num + 20; }
            return ++since < 34;
        }
        @Override void draw(Paint p) {
            double a = age + p.t, s = since < 0 ? 0 : since + p.t, gone = soft((s - 14) / 14), r = ShadowSpells.Maw.R * out(a / 10) * 1.05;
            if (quake != null) { quake.draw(p, s); }
            pool(p, at, r * (1 - gone), a, 0.95 * (1 - gone));
            p.skin(Paint.SOFT); p.plate(Paint.GLOW, Frame.at(at.addVector(0, 0.12, 0)), r * 1.1, RED, (float) (0.35 * (1 - gone) + 0.15 * Math.sin(a * 0.5)), Paint.FULL);
            if (r < 0.2) { return; }
            // Two jaws, hinged at their sides: first they yawn, then they are shut.
            double yawn = since < 0 ? 64 + 14 * out((a - 4) / 14) + 3 * Math.sin(a * 0.35) : Math.max(4, 80 - 80 * Math.min(1, s / 1.8)), sink = since < 0 ? (1 - out((a - 2) / 10)) * 2.4 : gone * 3.4;
            double face = by == null ? 0 : Math.toDegrees(Math.atan2(to.x - at.x, to.z - at.z));
            int l = light(p, at.addVector(0, 1, 0), 9);
            for (int jaw = -1; jaw <= 1; jaw += 2) {
                Frame b = Frame.at(at.addVector(0, 0.15 - sink, 0)).turn(-face, 1).turn(jaw * yawn, 0);
                p.skin(Paint.WHITE); p.relief = 0.75F;
                int n = 11;
                for (int i = 0; i <= n; i++) {
                    double u = Math.PI * i / n, x = Math.cos(u) * r, y = Math.sin(u) * r * 0.92;
                    // Gums, a rim that glows, and the teeth.
                    Frame g = b.copy().move(x, y, jaw * 0.0).turn(Math.toDegrees(u) - 90, 2);
                    p.box(Paint.BODY, g, -0.52, -0.5, -0.22, 0.52, 0.32, 0.22, i % 2 == 0 ? 0x2A0A14 : 0x380D1A, 1, l);
                    p.box(Paint.BODY, g, -0.5, -0.62, -0.14, 0.5, -0.48, 0.14, 0x8E1420, 1, Paint.FULL);
                    p.bar(Paint.BODY, g.copy().move(0, -0.55, 0).turn(180 + jaw * 14, 0), -0.17, -0.12, 0.17, 0.12, -0.01, -0.01, 0.01, 0.01, 0, (i % 2 == 0 ? 1.25 : 0.8) * r / 3.4, i % 2 == 0 ? 0xF4E9D4 : 0xDCCBAE, 1, l, false, false);
                    if (i % 3 == 1) { p.bar(Paint.BODY, g.copy().move(0, 0.3, 0), -0.16, -0.12, 0.16, 0.12, 0, 0, 0, 0, 0, 0.55, INK, 1, l, false, false); }
                }
                // What is stretched between the rim and the hinge.
                p.skin(Paint.WHITE);
                for (int i = 0; i < n; i++) { double u = Math.PI * i / n, v = Math.PI * (i + 1) / n; p.quad(Paint.BODY, b.of(Math.cos(u) * r, Math.sin(u) * r * 0.92, 0), b.of(Math.cos(v) * r, Math.sin(v) * r * 0.92, 0), b.of(0, 0.05, jaw * -0.1), b.of(0, 0.05, jaw * -0.1), 0x4A0E1A, 0x14040A, 1, 1, l); }
                p.relief = 1;
            }
            if (since >= 0 && s < 10) { shock(p, at, 0.5 + out(s / 10) * 5, RED, 1 - s / 10); star(p, at.addVector(0, 1.8, 0), 2.2 * (1 - s / 10), 20, HOT, 1 - s / 10); }
        }
    }

    /** He is as tall as a house, and only his upper half has come. */
    static final class Horned extends Play {
        private Vec3d spot, by0;
        private int slam = -1;
        private Quake quake;
        private Mark mark;
        private final Vec3d side = new Vec3d(to.z, 0, -to.x);
        private final List<Vec3d> cut = new ArrayList<Vec3d>();
        Horned(int id, Entity by, PacketBuffer b) { super(id, Spell.HORNED, by, b); by0 = at.add(to.scale(2.6)); spot = by0.add(to.scale(6)); mark = new Mark(w, "sigil", at.x, at.y, at.z, 3.4); mark.tint = 0xFF4A3A; chips(at, 40, 2, 0.2, 0.4); StaffClient.it.shake(at, 1.2); }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) {
            if (kind == Act.MOVE) { spot = q; }
            else if (kind == Act.HIT) { sparks(q, 14, HOT, RED, 0.06, 0.2, 0.12); puff(q, 2, 0x3A101A, 0.4, 0.4); }
            else if (kind == Act.END) { spot = q; slam = age; quake = new Quake(w, q, 7, 1.15); chips(q, 60, 1.8, 0.3, 0.55); dust(q, 34, 0x6A5A58, 0.6, 1.4, 0.55); sparks(q.addVector(0, 0.4, 0), 50, HOT, RED, 0.08, 0.36, 0.2); StaffClient.it.shake(q, 2.8); }
        }
        @Override boolean tick() {
            double up = Math.min(1, age / 14.0);
            if (age < num - 4) { for (int i = 0; i < 7; i++) { double u = Motes.R.nextDouble() * 6.283, r = 1 + Motes.R.nextDouble() * 1.6; mote(Motes.FLAT, i % 3 == 0 ? Paint.SPARK : Paint.DUST, at.addVector(Math.cos(u) * r, Motes.R.nextDouble() * 6 * up, Math.sin(u) * r)).color(i % 3 == 0 ? RED : 0x2A0C14, INK).size(i % 3 == 0 ? 0.14 : 0.55, i % 3 == 0 ? 0.03 : 1.1).alpha(i % 3 == 0 ? 1 : 0.42).speed(0, 0.07, 0).drag(0.96).spin(5).live(20, 14); } }
            if (age == num - 8) { for (int i = 0; i < 110; i++) { mote(i % 2 == 0 ? Motes.CUBE : Motes.FLAT, i % 2 == 0 ? 0 : Paint.DUST, at.addVector(Motes.rnd(2.4), 1 + Motes.R.nextDouble() * 6, Motes.rnd(1))).color(i % 6 == 0 ? RED : 0x2A0C14, INK).size(i % 2 == 0 ? 0.14 : 0.6, i % 2 == 0 ? 0.04 : 1.1).alpha(i % 2 == 0 ? 1 : 0.45).speed(Motes.ball(0.1)).speedUp(0.06).drag(0.94).spin(12).live(22, 18); } }
            return age < num + 10;
        }
        /** Where his hand is; which: 1 his right as he looks, -1 his left. */
        private Vec3d fist(int which, double a) {
            Vec3d rest = at.add(side.scale(-which * 3.3)).add(to.scale(1.2)).addVector(0, 1.7 + 0.15 * Math.sin(a * 0.2 + which), 0);
            int sweep = ShadowSpells.Horned.SWEEP, down = ShadowSpells.Horned.SLAM;
            Vec3d high = at.add(side.scale(-which * 1.5)).add(to.scale(1)).addVector(0, 9, 0), end = spot.add(side.scale(-which * 0.75)).addVector(0, 0.55, 0);
            if (a < sweep - 11 || which < 0 && a < down - 16) { return rest; }
            if (which > 0 && a < sweep + 8) {
                double back = soft((a - sweep + 11) / 8), go = soft((a - sweep + 2) / 6), u = Math.toRadians(-105 * back + 200 * go);
                Vec3d dir = to.scale(Math.cos(u)).add(side.scale(Math.sin(u)));
                return mix(rest, by0.add(dir.scale(5 + 3 * Math.sin(go * Math.PI))).addVector(0, 2.6 - 1.5 * Math.sin(go * Math.PI) + (1 - go) * back, 0), back);
            }
            if (a < down - 14) { Vec3d o = by0.add(to.scale(Math.cos(1.658) * 5)).add(side.scale(Math.sin(1.658) * 5)).addVector(0, 2.6, 0); return mix(o, rest, soft((a - sweep - 8) / 6)); }
            if (a < down - 3) { return mix(rest, high, soft((a - down + 14) / 9)); }
            if (a < down) { double k = (a - down + 3) / 3; return mix(high, end, k * k); }
            return mix(end, rest, soft((a - down - 12) / 12));
        }
        @Override void draw(Paint p) {
            double a = age + p.t, up = out(a / 15), gone = soft((a - num + 8) / 10), y = -7.5 * (1 - up) - 2.5 * gone, s = 1 - 0.7 * gone;
            mark.turn = a * 0.9; p.mark(mark, (float) (clamp(a / 10) * (1 - gone)), 1, Paint.FULL);
            pool(p, at, 2.6 * up * (1 - gone), a, 0.9 * (1 - gone));
            if (quake != null) { double b = a - slam; quake.draw(p, b); for (int i = 0; i < 2; i++) { double k = clamp((b - i * 3) / 13); shock(p, spot.addVector(0, i * 0.15, 0), 0.8 + out(k) * 7, i == 0 ? HOT : RED, 1 - k); } }
            if (gone > 0.9) { return; }
            Vec3d base = at.addVector(0, y, 0);
            double lean = 9 + 13 * soft((a - ShadowSpells.Horned.SLAM + 5) / 4) * (1 - soft((a - ShadowSpells.Horned.SLAM - 8) / 12)), turn = a > ShadowSpells.Horned.SWEEP - 11 && a < ShadowSpells.Horned.SWEEP + 14 ? -18 * soft((a - ShadowSpells.Horned.SWEEP + 11) / 8) + 40 * soft((a - ShadowSpells.Horned.SWEEP + 2) / 6) - 22 * soft((a - ShadowSpells.Horned.SWEEP - 6) / 7) : 0;
            Frame f = Frame.toward(base, to).turn(turn, 1).turn(lean, 0).size(s);
            int l = light(p, base.addVector(0, 5, 0), 9);
            p.skin(Paint.WHITE); p.relief = 0.85F;
            // A body of shadow that gets thinner downwards.
            p.bar(Paint.BODY, f, -0.7, -0.45, 0.7, 0.45, -1.05, -0.6, 1.05, 0.6, -0.5, 1.9, 0x16060C, 1, l, false, false);
            p.bar(Paint.BODY, f, -1.05, -0.6, 1.05, 0.6, -1.75, -0.85, 1.75, 0.8, 1.9, 3.7, 0x200912, 1, l, false, true);
            p.box(Paint.BODY, f, -1.95, 3.5, -0.75, 1.95, 4.35, 0.7, 0x260B15, 1, l);
            for (int i = 0; i < 3; i++) { for (int c = -1; c <= 1; c += 2) { p.box(Paint.BODY, f, c * 0.75 - 0.62, 2.15 + i * 0.5, 0.66 + i * 0.05, c * 0.75 + 0.62, 2.45 + i * 0.5, 0.86 + i * 0.05, 0x34101C, 1, l); } }
            // Embers where a heart would be.
            double beat = 0.7 + 0.3 * Math.sin(a * 0.45);
            p.box(Paint.BODY, f, -0.09, 2.0, 0.86, 0.09, 3.6, 0.97, Motes.mix(BLOOD, RED, beat), 1, Paint.FULL); for (int c = -1; c <= 1; c += 2) { for (int i = 0; i < 3; i++) { p.box(Paint.BODY, f.copy().move(c * 0.1, 2.3 + i * 0.45, 0.92).turn(c * 24, 2), c < 0 ? -0.75 : 0, -0.04, -0.03, c < 0 ? 0 : 0.75, 0.04, 0.06, Motes.mix(BLOOD, RED, beat), 1, Paint.FULL); } }
            Frame h = f.copy().move(0, 4.35, 0.25).turn(-turn * 0.6, 1).turn(-lean * 0.5 + 4 * Math.sin(a * 0.12), 0);
            p.box(Paint.BODY, h, -0.42, -0.2, -0.4, 0.42, 0.3, 0.35, 0x200912, 1, l);
            p.box(Paint.BODY, h, -0.72, 0.25, -0.6, 0.72, 1.45, 0.6, 0x2A0C17, 1, l); p.box(Paint.BODY, h, -0.5, 0.1, 0.3, 0.5, 0.75, 0.98, 0x34101C, 1, l);
            double jaw = (a > 12 && a < 24 || a > ShadowSpells.Horned.SLAM - 6 && a < ShadowSpells.Horned.SLAM + 10 ? 34 : 9) + 3 * Math.sin(a * 0.5);
            Frame j = h.copy().move(0, 0.2, 0.1).turn(jaw, 0); p.box(Paint.BODY, j, -0.46, -0.3, 0, 0.46, -0.02, 0.85, 0x240A14, 1, l); p.box(Paint.BODY, j, -0.36, -0.02, 0.1, 0.36, 0.02, 0.8, RED, 1, Paint.FULL);
            for (int c = -1; c <= 1; c += 2) {
                p.box(Paint.BODY, h, c * 0.36 - 0.2, 0.86, 0.58, c * 0.36 + 0.2, 1.06, 0.64, HOT, 1, Paint.FULL); p.box(Paint.BODY, h.copy().move(c * 0.36, 1.1, 0.6).turn(c * 16, 2), -0.3, -0.03, -0.05, 0.3, 0.12, 0.12, 0x14050B, 1, l);
                glow(p, h.of(c * 0.36, 0.96, 0.75), 0.75 * s, RED, 0.9); p.skin(Paint.WHITE);
                for (int i = 0; i < 3; i++) { p.bar(Paint.BODY, h.copy().move(c * (0.12 + i * 0.14), 0.12, 0.93 - i * 0.06).turn(180, 0), -0.05, -0.05, 0.05, 0.05, 0, 0, 0, 0, 0, i == 1 ? 0.42 : 0.24, BONE, 1, l, false, false); p.bar(Paint.BODY, j.copy().move(c * (0.14 + i * 0.13), -0.02, 0.78), -0.05, -0.05, 0.05, 0.05, 0, 0, 0, 0, 0, i == 1 ? 0.36 : 0.2, BONE, 1, l, false, false); }
                // Horns: out, up, and in again.
                Frame g = h.copy().move(c * 0.62, 1.2, -0.05).turn(-c * 74, 2);
                for (int i = 0; i < 6; i++) { double r0 = 0.27 - i * 0.042, r1 = 0.27 - (i + 1) * 0.042; p.bar(Paint.BODY, g, -r0, -r0, r0, r0, -r1, -r1, r1, r1, 0, 0.52, i % 2 == 0 ? 0x5A4438 : 0x73594A, 1, l, false, i == 5); g.move(0, 0.5, 0).turn(c * 21, 2).turn(5, 0); }
                // Spikes on the shoulder.
                for (int i = 0; i < 3; i++) { p.bar(Paint.BODY, f.copy().move(c * (1.2 + i * 0.32), 4.3, -0.1).turn(-c * (8 + i * 14), 2), -0.16, -0.16, 0.16, 0.16, 0, 0, 0, 0, 0, 0.85 - i * 0.12, 0x5A4438, 1, l, false, false); }
            }
            for (int c = -1; c <= 1; c += 2) {
                Vec3d sh = f.of(-c * 1.85, 3.9, 0), hand = fist(c, a).addVector(0, y * 0.6, 0), mid = mix(sh, hand, 0.5).add(side.scale(-c * 0.9)).addVector(0, 0.45, 0).subtract(to.scale(0.4)), d = hand.subtract(mid).normalize();
                p.skin(Paint.WHITE); p.relief = 0.85F;
                p.rod(Paint.BODY, sh, mid, 0.5 * s, 0.38 * s, 0x240A14, 1, l); p.rod(Paint.BODY, mid, hand, 0.4 * s, 0.33 * s, 0x2E0E19, 1, l); p.rod(Paint.BODY, mix(mid, hand, 0.55), mix(mid, hand, 0.8), 0.44 * s, 0.44 * s, 0x5A4438, 1, l);
                Frame g = Frame.along(hand, d, 0).size(s);
                p.box(Paint.BODY, g, -0.45, -0.1, -0.32, 0.45, 0.6, 0.32, 0x34101C, 1, l);
                for (int i = 0; i < 4; i++) { Frame o = g.copy().move(-0.34 + i * 0.23, 0.55, 0.12).turn(26, 0); p.box(Paint.BODY, o, -0.095, 0, -0.11, 0.095, 0.4, 0.11, 0x2A0C17, 1, l); p.bar(Paint.BODY, o.move(0, 0.4, 0).turn(24, 0), -0.08, -0.08, 0.08, 0.08, 0, 0, 0, 0, 0, 0.5, i % 2 == 0 ? RED : 0xFF6A4A, 1, Paint.FULL, false, false); }
                glow(p, hand, 1.2 * s, RED, 0.4);
                // The four cuts his claws leave in the air.
                if (c > 0 && a > ShadowSpells.Horned.SWEEP - 2 && a < ShadowSpells.Horned.SWEEP + 9) {
                    p.skin(Paint.BEAM);
                    double now = Math.min(a, ShadowSpells.Horned.SWEEP + 4), old = Math.max(ShadowSpells.Horned.SWEEP - 2, now - 3.2);
                    float al = (float) clamp(1 - (a - ShadowSpells.Horned.SWEEP - 3) / 6);
                    for (int i = 0; i < 4; i++) {
                        Vec3d was = null;
                        for (int n = 0; n <= 18; n++) {
                            double k = n / 18.0;
                            Vec3d o = fist(1, old + (now - old) * k).addVector(0, i * 0.34 - 0.5, 0);
                            if (was != null) { p.band(Paint.INK, was, o, 0.15 * (k - 1 / 18.0), 0.15 * k, Motes.mix(BLOOD, RED, k), Motes.mix(RED, HOT, k), al * (float) k, al * (float) k, Paint.FULL); }
                            was = o;
                        }
                    }
                }
            }
            p.relief = 1;
            glow(p, base.addVector(0, 3.4, 0), 5, 0xB3161A, 0.4 * (1 - gone));
        }
    }
}
