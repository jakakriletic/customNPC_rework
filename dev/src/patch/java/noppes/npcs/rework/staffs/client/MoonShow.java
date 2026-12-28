package noppes.npcs.rework.staffs.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.entity.Entity;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.Vec3d;
import noppes.npcs.rework.staffs.Act;
import noppes.npcs.rework.staffs.MoonSpells;
import noppes.npcs.rework.staffs.Spell;

/** M44: moon and stars. */
final class MoonShow {
    private MoonShow() { }
    private static final int PALE = 0xF4FAFF, SILVER = 0xBFD8F4, SKY = 0x8FBFFF, LILAC = 0xC5B2FF;

    static final class Arrow extends Play.Flight {
        Arrow(int id, Entity by, PacketBuffer b) { super(id, Spell.ARROW, by, b); }
        @Override void hit(Shot s, Vec3d q, Entity e, boolean over) { twinkles(q, 14, Paint.STAR, 0xFFFFFF, SKY, 0.2, 0.5, 0.02); mote(Motes.FLAT, Paint.RING, q).color(0xFFFFFF, SKY).size(0.1, 0.9).live(8, 0); }
        @Override void flies(Shot s) { for (int i = 0; i < 4; i++) { mote(Motes.TWINKLE, i == 0 ? Paint.STAR : Paint.SPECK, mix(s.was, s.at, i / 4.0)).color(0xFFFFFF, i % 2 == 0 ? SKY : LILAC).size(i == 0 ? 0.16 : 0.09, 0.02).spread(0.012).live(14, 12); } }
        @Override void draw(Paint p, Shot s, Vec3d q, Vec3d n, double a) {
            Frame f = Frame.along(q.subtract(n.scale(0.5)), n, a * 20);
            p.skin(Paint.WHITE); p.relief = 0.4F;
            p.box(Paint.BODY, f, -0.022, 0, -0.022, 0.022, 0.85, 0.022, PALE, 1, Paint.FULL);
            p.bar(Paint.BODY, f, -0.09, -0.03, 0.09, 0.03, 0, 0, 0, 0, 0.82, 1.15, 0xFFFFFF, 1, Paint.FULL, true, false); p.bar(Paint.BODY, f, -0.03, -0.09, 0.03, 0.09, 0, 0, 0, 0, 0.82, 1.15, 0xFFFFFF, 1, Paint.FULL, true, false);
            for (int i = 0; i < 2; i++) { p.box(Paint.INK, f.copy().turn(i * 90, 1), -0.09, 0.02, -0.006, 0.09, 0.26, 0.006, SKY, 0.8F, Paint.FULL); }
            p.relief = 1;
            trail(p, s, q, 0.17, 0xFFFFFF, LILAC, 0.75);
            glow(p, q, 0.6, SKY, 0.6);
        }
    }

    static final class Veil extends Play {
        /** Whom nobody sees now. */
        static final Map<Entity, Veil> ON = new WeakHashMap<Entity, Veil>();
        private boolean over;
        private float yaw, was;
        Veil(int id, Entity by, PacketBuffer b) { super(id, Spell.VEIL, by, b); if (this.by != null) { ON.put(this.by, this); burst(at.addVector(0, 0.9, 0)); } }
        private void burst(Vec3d q) { twinkles(q, 44, Paint.STAR, 0xFFFFFF, SKY, 0.22, 1.1, 0.05); twinkles(q, 30, Paint.SPECK, 0xFFFFFF, LILAC, 0.14, 1.3, 0.03); }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) { if (kind == Act.END) { over = true; burst(q.addVector(0, 0.9, 0)); if (n == 1) { mote(Motes.FLAT, Paint.RING, q.addVector(0, 1, 0)).color(0xFFFFFF, SKY).size(0.3, 2.6).live(9, 0); } } }
        @Override boolean tick() {
            boolean on = by != null && !by.isDead && !over && age < num + 10;
            if (!on) { if (ON.get(by) == this) { ON.remove(by); } return false; }
            // Only a few stars show where he goes.
            boolean own = by == mc.player;
            if (age % (own ? 2 : 7) == 0) { mote(Motes.TWINKLE, Paint.SPECK, by.getPositionVector().addVector(Motes.rnd(0.35), Motes.R.nextDouble() * by.height, Motes.rnd(0.35))).color(0xFFFFFF, SKY).size(own ? 0.07 : 0.06, 0.02).live(12, 12); }
            return true;
        }
        /** For himself, from outside: a man of glass and night. */
        @Override void solid(Paint p) {
            if (by != mc.player || mc.gameSettings.thirdPersonView == 0 || over) { return; }
            float t = p.t, body = by.prevRenderYawOffset + net.minecraft.util.math.MathHelper.wrapDegrees(by.renderYawOffset - by.prevRenderYawOffset) * t, head = by.prevRotationYawHead + net.minecraft.util.math.MathHelper.wrapDegrees(by.rotationYawHead - by.prevRotationYawHead) * t, amount = by.prevLimbSwingAmount + (by.limbSwingAmount - by.prevLimbSwingAmount) * t;
            Light.image(p, by, pos(by, t), body, net.minecraft.util.math.MathHelper.wrapDegrees(head - body), by.rotationPitch, by.limbSwing - by.limbSwingAmount * (1 - t), Math.min(1, amount), 0, 0x6F86C8, 0.42F, 0x9FC4FF, 0.14F + 0.06F * (float) Math.sin((age + t) * 0.2));
        }
        @Override void draw(Paint p) { }
    }

    static final class Stars extends Play {
        private static final class Fall { Vec3d to, from; int born, no; double roll; }
        private final List<Fall> all = new ArrayList<Fall>();
        private final Mark mark = new Mark(w, "ward", at.x, at.y, at.z, MoonSpells.Stars.R * 1.05);
        private int last;
        Stars(int id, Entity by, PacketBuffer b) { super(id, Spell.STARS, by, b); }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) { if (kind == Act.LAUNCH) { Fall f = new Fall(); f.to = q; double u = 0.7 + Motes.rnd(0.25); f.from = q.addVector(Math.cos(u) * 7, 15, Math.sin(u) * 7); f.born = age; f.no = n; f.roll = Motes.R.nextInt(360); all.add(f); last = age; } }
        @Override boolean tick() {
            for (Fall f : all) {
                int b = age - f.born;
                if (b < MoonSpells.Stars.FALLS) { Vec3d q = mix(f.from, f.to, (double) b / MoonSpells.Stars.FALLS); for (int i = 0; i < 3; i++) { mote(Motes.TWINKLE, i == 0 ? Paint.STAR : Paint.SPECK, q.add(Motes.ball(0.2))).color(0xFFFFFF, i == 1 ? LILAC : SKY).size(i == 0 ? 0.2 : 0.12, 0.02).spread(0.02).live(9, 9); } }
                else if (b == MoonSpells.Stars.FALLS) { twinkles(f.to.addVector(0, 0.4, 0), 10, Paint.STAR, 0xFFFFFF, SKY, 0.24, 0.8, 0.05); sparks(f.to.addVector(0, 0.2, 0), 14, 0xFFFFFF, f.no % 2 == 0 ? SKY : LILAC, 0.045, 0.2, 0.12); chips(f.to, 4, 0.3, 0.1, 0.2); StaffClient.it.shake(f.to, 0.3); }
            }
            return age < 14 || age - last < 26;
        }
        @Override void draw(Paint p) {
            double a = age + p.t, gone = clamp((a - last - 12) / 12);
            mark.turn = a * 0.3;
            p.mark(mark, (float) (clamp(a / 12) * (a < 14 ? 1 : 1 - gone)), 0.85F, Paint.FULL);
            for (Fall f : all) {
                double b = a - f.born, k = b / MoonSpells.Stars.FALLS;
                if (k < 1) {
                    Vec3d q = mix(f.from, f.to, k), d = f.to.subtract(f.from).normalize();
                    body(p, Frame.along(q, d, f.roll).turn(b * 24, 2).size(0.42), f.no % 3 == 0 ? 0xFFF6D0 : PALE);
                    p.skin(Paint.BEAM); p.band(Paint.INK, q, q.subtract(d.scale(Math.min(5, b * 1.9))), 0.36, 0.03, 0xFFFFFF, f.no % 2 == 0 ? SKY : LILAC, 0.8F, 0, Paint.FULL);
                    glow(p, q, 1.2, SKY, 0.75);
                    p.skin(Paint.RING); p.plate(Paint.INK, Frame.at(f.to.addVector(0, 0.1, 0)), 1.8 * (1.4 - k), SKY, (float) (0.45 * k), Paint.FULL);
                } else if (b < MoonSpells.Stars.FALLS + 10) { double g = (b - MoonSpells.Stars.FALLS) / 10; shock(p, f.to, 0.3 + out(g) * 1.8, PALE, 1 - g); star(p, f.to.addVector(0, 0.5, 0), 1.1 * (1 - g), 0, 0xFFFFFF, 1 - g); glow(p, f.to.addVector(0, 0.4, 0), 1.7 * (1 - g), SKY, 0.8); }
            }
        }
        /** Five points and a thick middle, as a child would build it. */
        static void body(Paint p, Frame f, int rgb) {
            p.skin(Paint.WHITE); p.relief = 0.5F;
            for (int i = 0; i < 5; i++) { p.bar(Paint.BODY, f.copy().turn(i * 72, 2), -0.36, -0.2, 0.36, 0.2, -0.04, -0.04, 0.04, 0.04, 0.1, 1.15, rgb, 1, Paint.FULL, false, true); }
            p.box(Paint.BODY, f, -0.34, -0.34, -0.24, 0.34, 0.34, 0.24, 0xFFFFFF, 1, Paint.FULL);
            p.relief = 1;
        }
    }

    static final class Stag extends Play {
        private Vec3d q, was, d;
        private int ended = -1;
        private final List<Object[]> prints = new ArrayList<Object[]>();
        Stag(int id, Entity by, PacketBuffer b) { super(id, Spell.STAG, by, b); q = was = at; d = to; twinkles(at.addVector(0, 1.3, 0), 60, Paint.STAR, 0xFFFFFF, SKY, 0.22, 1.6, 0.02); }
        @Override void happens(int kind, Vec3d o, Vec3d v, Entity e, int n) {
            if (kind == Act.MOVE) { was = q; q = o; d = v; if (age % 3 == 0) { prints.add(new Object[] {o.add(new Vec3d(-v.z, 0, v.x).scale(age % 6 == 0 ? 0.35 : -0.35)), age}); } }
            else if (kind == Act.HIT) { sparks(o, 20, 0xFFFFFF, SKY, 0.05, 0.22, 0.12); mote(Motes.FLAT, Paint.RING, o).color(0xFFFFFF, SKY).size(0.3, 1.7).live(8, 0); StaffClient.it.shake(o, 0.5); }
            else if (kind == Act.MORE && e != null) { mends(e, 0xFFFFFF, 0xA9F2DC); }
            else if (kind == Act.END) { ended = age; for (int i = 0; i < 90; i++) { mote(Motes.TWINKLE, i % 3 == 0 ? Paint.STAR : Paint.SPECK, o.addVector(Motes.rnd(1), 0.4 + Motes.R.nextDouble() * 2.2, Motes.rnd(1))).color(0xFFFFFF, i % 2 == 0 ? SKY : LILAC).size(0.2, 0.03).speed(d.scale(0.18 * Motes.R.nextDouble())).speedUp(0.05).drag(0.94).live(18, 20); } }
        }
        @Override boolean tick() {
            if (ended < 0) { for (int i = 0; i < 5; i++) { mote(Motes.TWINKLE, i == 0 ? Paint.STAR : Paint.SPECK, q.addVector(Motes.rnd(0.5), 0.3 + Motes.R.nextDouble() * 2, Motes.rnd(0.5)).subtract(d.scale(0.9))).color(0xFFFFFF, i % 2 == 0 ? SKY : LILAC).size(0.14, 0.02).speed(0, 0.01, 0).live(18, 16); } }
            for (Iterator<Object[]> i = prints.iterator(); i.hasNext(); ) { if (age - (Integer) i.next()[1] > 40) { i.remove(); } }
            return ended < 0 ? age < 90 : !prints.isEmpty();
        }
        @Override void draw(Paint p) {
            double a = age + p.t;
            // Where it stepped, light stays for a while.
            for (Object[] o : prints) { double k = 1 - (a - (Integer) o[1]) / 40; if (k > 0) { p.skin(Paint.FLAKE); p.plate(Paint.INK, Frame.at(((Vec3d) o[0]).addVector(0, 0.05, 0)).turn((Integer) o[1] * 31, 1), 0.42, PALE, (float) k, Paint.FULL); } }
            if (ended >= 0) { return; }
            Vec3d c = mix(was, q, p.t);
            double run = a * 0.62, k = Math.min(1, 0.2 + a / 6);
            deer(p, Frame.toward(c.addVector(0, 0.16 * Math.abs(Math.sin(run)), 0), d).turn(Math.sin(run) * -7, 0).size(1.3 * k), run, a < 6 ? 0 : 1);
            glow(p, c.addVector(0, 1.7, 0), 2.6, SKY, 0.6);
        }
        static void deer(Paint p, Frame f, double run, double go) {
            p.skin(Paint.WHITE); p.relief = 0.8F;
            int l = Paint.FULL, w1 = 0xF6FBFF, w2 = 0xD8E8FA;
            p.box(Paint.BODY, f, -0.27, 0.95, -0.7, 0.27, 1.48, 0.1, w1, 1, l); p.box(Paint.BODY, f, -0.3, 0.92, 0.05, 0.3, 1.56, 0.68, 0xFFFFFF, 1, l); p.box(Paint.BODY, f, -0.22, 0.88, -0.6, 0.22, 0.96, 0.55, w2, 1, l);
            Frame t = f.copy().move(0, 1.42, -0.7).turn(-35, 0); p.box(Paint.BODY, t, -0.08, -0.05, -0.25, 0.08, 0.1, 0.02, 0xFFFFFF, 1, l);
            Frame n = f.copy().move(0, 1.42, 0.55).turn(-44 + 6 * Math.sin(run) * go, 0);
            p.box(Paint.BODY, n, -0.17, -0.17, 0, 0.17, 0.17, 0.72, w1, 1, l);
            Frame h = n.copy().move(0, 0.02, 0.68).turn(56, 0);
            p.box(Paint.BODY, h, -0.16, -0.15, -0.12, 0.16, 0.17, 0.26, 0xFFFFFF, 1, l); p.box(Paint.BODY, h, -0.1, -0.14, 0.26, 0.1, 0.05, 0.54, w2, 1, l); p.box(Paint.BODY, h, -0.06, -0.04, 0.54, 0.06, 0.05, 0.57, 0x4A5A78, 1, l);
            for (int s = -1; s <= 1; s += 2) {
                p.box(Paint.BODY, h, s * 0.162 - 0.008, 0.0, 0.08, s * 0.162 + 0.008, 0.07, 0.15, 0x2A4A9A, 1, l);
                p.bar(Paint.BODY, h.copy().move(s * 0.14, 0.12, -0.05).turn(-s * 62, 2), -0.05, -0.02, 0.05, 0.02, -0.02, -0.01, 0.02, 0.01, 0, 0.24, w2, 1, l, false, true);
                // Antlers.
                Frame g = h.copy().move(s * 0.09, 0.16, 0).turn(-s * 28, 2).turn(-24, 0);
                for (int i = 0; i < 4; i++) { double r = 0.045 - i * 0.008, len = 0.36 - i * 0.03; p.box(Paint.BODY, g, -r, 0, -r, r, len, r, i % 2 == 0 ? 0xCFE8FF : 0xEAF6FF, 1, l); if (i < 3) { p.bar(Paint.BODY, g.copy().move(0, len * 0.8, 0).turn(48, 0), -0.03, -0.03, 0.03, 0.03, 0, 0, 0, 0, 0, 0.36 - i * 0.05, 0xFFFFFF, 1, l, false, false); } g.move(0, len, 0).turn(-s * (i == 0 ? 8 : -20), 2).turn(-9, 0); }
            }
            for (int i = 0; i < 4; i++) {
                boolean front = i < 2;
                double s = i % 2 == 0 ? 1 : -1, ph = run + (front ? 0 : 2.4) + (i % 2) * 0.5, up = Math.sin(ph) * 46 * go, knee = Math.max(0, Math.cos(ph)) * 62 * go;
                Frame g = f.copy().move(s * 0.18, 1.0, front ? 0.46 : -0.5).turn(180 + up, 0);
                p.box(Paint.BODY, g, -0.085, -0.05, -0.1, 0.085, 0.5, 0.1, w1, 1, l);
                Frame o = g.copy().move(0, 0.48, 0).turn(front ? knee : -knee, 0);
                p.box(Paint.BODY, o, -0.055, 0, -0.055, 0.055, 0.48, 0.055, w2, 1, l); p.box(Paint.BODY, o, -0.07, 0.46, -0.07, 0.07, 0.56, 0.08, 0x8FA8D8, 1, l);
            }
            p.relief = 1;
        }
    }

    static final class Moon extends Play {
        private static final double CELL = 0.5, R = 3.4;
        private static final List<double[]> CELLS = new ArrayList<double[]>();
        static {
            double[][] craters = {{0.5, -0.6, 0.6, 0.42}, {-0.7, -0.3, 0.5, 0.36}, {0.1, -0.9, -0.3, 0.44}, {0.8, 0.1, -0.5, 0.4}, {-0.5, -0.7, -0.5, 0.34}, {-0.2, -0.5, 0.85, 0.28}, {0.9, -0.35, 0.1, 0.25}, {-0.95, 0.1, -0.2, 0.33}, {0.2, 0.5, 0.8, 0.36}, {-0.3, -0.95, 0.15, 0.22}};
            int n = (int) Math.ceil(R / CELL);
            for (int x = -n; x <= n; x++) { for (int y = -n; y <= n; y++) { for (int z = -n; z <= n; z++) {
                double r = Math.sqrt(x * x + y * y + z * z) * CELL;
                if (r > R || in(x + 1, y, z) && in(x - 1, y, z) && in(x, y + 1, z) && in(x, y - 1, z) && in(x, y, z + 1) && in(x, y, z - 1)) { continue; }
                double dark = 0;
                for (double[] c : craters) { double l = Math.sqrt(c[0] * c[0] + c[1] * c[1] + c[2] * c[2]), d = Math.sqrt(sq(x * CELL / r - c[0] / l) + sq(y * CELL / r - c[1] / l) + sq(z * CELL / r - c[2] / l)); if (d < c[3]) { dark = Math.max(dark, d > c[3] * 0.75 ? -0.35 : 1 - d / c[3] * 0.4); } }
                CELLS.add(new double[] {x * CELL, y * CELL, z * CELL, Motes.mix(dark < 0 ? 0xFFFFFF : 0xDCE4F0, 0x74829E, Math.max(0, dark) * 0.95 + Show.noise(x * 31 + y * 7 + z * 131) * 0.16)});
            } } }
        }
        private static double sq(double a) { return a * a; }
        private static boolean in(int x, int y, int z) { return Math.sqrt(x * x + y * y + z * z) * CELL <= R; }
        private final Mark mark = new Mark(w, "sigil", at.x, at.y, at.z, MoonSpells.Moon.R);
        private int since = -1;
        private Quake quake;
        /** She hangs a little behind them, so that he sees all of her. */
        private final Vec3d away;
        private final double high;
        Moon(int id, Entity by, PacketBuffer b) { super(id, Spell.MOON, by, b); mark.tint = 0xC8DCFF; high = Math.min(8.2, to.y - at.y + 2); Vec3d d = by == null ? Vec3d.ZERO : new Vec3d(at.x - by.posX, 0, at.z - by.posZ); away = d.lengthVector() < 1 ? Vec3d.ZERO : d.normalize(); }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) {
            if (kind != Act.END || since >= 0) { return; }
            since = 0;
            quake = new Quake(w, at, 9, 1.15);
            twinkles(at.addVector(0, 1, 0), 90, Paint.STAR, 0xFFFFFF, SKY, 0.4, 7, 0.1); dust(at, 40, 0xDCE8F8, 0.6, 2, 0.6); chips(at, 60, 5, 0.2, 0.5);
            StaffClient.it.shake(at, 2.8); StaffClient.it.flash(at.addVector(0, 1.5, 0), 5);
        }
        @Override boolean tick() {
            if (since >= 0) { since++; return since < 44; }
            if (age > 18) { for (int i = 0; i < 5; i++) { double u = Motes.R.nextDouble() * 6.283, r = Math.sqrt(Motes.R.nextDouble()) * MoonSpells.Moon.R; mote(i % 2 == 0 ? Motes.TWINKLE : Motes.CUBE, i == 0 ? Paint.STAR : Paint.SPECK, down(at.x + Math.cos(u) * r, at.y, at.z + Math.sin(u) * r).addVector(0, 0.1, 0)).color(0xFFFFFF, i % 2 == 0 ? SKY : LILAC).size(i % 2 == 0 ? 0.15 : 0.04, 0.02).speed(0, 0.08 + Motes.R.nextDouble() * 0.08, 0).drag(0.995).live(34, 24); } }
            return age < num + 20;
        }
        @Override void draw(Paint p) {
            double a = age + p.t, come = out(a / 26), s = since < 0 ? 0 : since + p.t, gone = since < 0 ? 0 : soft((s - 14) / 26);
            double low = since < 0 ? 0 : s < 4 ? -1.6 * soft(s / 4) : -1.6 + 1.6 * soft((s - 4) / 10);
            Vec3d q = at.add(away.scale(high * 0.65 + (1 - come) * 34 + gone * 28)).addVector(0, high + (1 - come) * 22 + low + gone * 18 + 0.15 * Math.sin(a * 0.07), 0);
            mark.turn = a * 0.35;
            p.mark(mark, (float) (clamp((a - 8) / 20) * (1 - clamp(s / 20))), 1, Paint.FULL);
            double size = 1 - gone * 0.4;
            Frame f = Frame.at(q).turn(a * 0.5, 1).turn(18, 2).size(size);
            float al = (float) (1 - gone);
            p.skin(Paint.WHITE); p.relief = 0.75F;
            if (gone < 0.98) { double h = CELL * 0.5; for (double[] c : CELLS) { p.box(gone > 0 ? Paint.INK : Paint.BODY, f, c[0] - h, c[1] - h, c[2] - h, c[0] + h, c[1] + h, c[2] + h, (int) c[3], al, Paint.FULL); } }
            p.relief = 1;
            glow(p, q.add(away.scale(3)), 9, SKY, 0.6 * al); glow(p, q.add(away.scale(3)), 13, LILAC, 0.3 * al);
            // Her light comes down in a wide shaft.
            if (come > 0.3 && gone < 0.5) { double k = clamp((a - 14) / 14) * (1 - gone * 2); pillar(p, at, q.y - at.y, MoonSpells.Moon.R * 0.55, a * 0.6, 0xDCE8FF, SKY, 0.2 * k); p.skin(Paint.RING); for (int i = 0; i < 4 && since < 0; i++) { double y = (a * 0.09 + i * 2) % 8; p.plate(Paint.INK, Frame.at(at.addVector(0, y, 0)).turn(a * 2, 1), MoonSpells.Moon.R * (0.95 - y * 0.05), i % 2 == 0 ? SKY : LILAC, (float) (0.42 * k * (1 - y / 8)), Paint.FULL); } }
            if (since >= 0) { quake.draw(p, s); for (int i = 0; i < 3; i++) { double k = clamp((s - i * 2.5) / 14); shock(p, at.addVector(0, 0.1 + i * 0.15, 0), 1 + out(k) * (12 - i * 2), i == 1 ? LILAC : 0xFFFFFF, 1 - k); } }
        }
    }
}
