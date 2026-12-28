package noppes.npcs.rework.staffs.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.entity.Entity;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.Vec3d;
import noppes.npcs.rework.staffs.Casts;
import noppes.npcs.rework.staffs.Spell;
import noppes.npcs.rework.staffs.Staff;

/** Frost and the demons. */
final class Dark {
    private Dark() { }

    // ---- frost

    static final class Lance extends Show {
        private static final class Spike { Vec3d foot, dir; double r, len, roll; int late, tint; }
        private Vec3d at, was, v, spot;
        private int since;
        private Vec3d normal;
        private boolean air;
        private Mark mark;
        private final List<Spike> spikes = new ArrayList<Spike>();

        Lance(int id, Entity by, PacketBuffer b) { super(id, Spell.LANCE, by); at = was = read(b); v = way(b); }
        @Override void event(int kind, PacketBuffer b) {
            if (kind != Casts.BLOOM || spot != null) { return; }
            EnumFacing side = EnumFacing.getFront(b.readByte());
            air = b.readBoolean();
            spot = read(b); normal = new Vec3d(side.getDirectionVec());
            if (side == EnumFacing.UP && !air) { mark = new Mark(w, "frost", spot.x, spot.y, spot.z, 3.1); }
            Frame f = Frame.along(spot, normal, Motes.R.nextInt(360));
            int n = air ? 13 : 24;
            for (int i = 0; i < n; i++) {
                Spike s = new Spike();
                double k = Math.sqrt((i + 0.4) / n), a = i * 2.39996 + Motes.rnd(0.25), r = k * 1.75;
                if (air) { s.foot = spot; s.dir = Motes.ball(1); r = 0.7; k = 0.5; }
                else {
                    s.foot = f.of(Math.cos(a) * r, -0.12, Math.sin(a) * r);
                    if (side == EnumFacing.UP) { double g = noppes.npcs.rework.staffs.Staffs.ground(w, s.foot.x, spot.y + 1.2, s.foot.z, 2.8); if (Double.isNaN(g)) { continue; } s.foot = new Vec3d(s.foot.x, g - 0.12, s.foot.z); }
                    s.dir = f.of(Math.cos(a) * k * 1.15, 1, Math.sin(a) * k * 1.15).subtract(spot).normalize();
                }
                s.len = (1.75 - k * 1.15) * (0.75 + Motes.R.nextDouble() * 0.5) * (air ? 0.7 : 1); s.r = 0.075 + 0.1 * (1 - k) + Motes.R.nextDouble() * 0.035; s.roll = Motes.R.nextInt(90); s.late = (int) (k * 4); s.tint = Motes.mix(0xFFFFFF, 0xBFE2FF, Motes.R.nextDouble());
                spikes.add(s);
            }
            Vec3d m = spot.add(normal.scale(0.5));
            for (int i = 0; i < 46; i++) { mote(Motes.TWINKLE, i % 3 == 0 ? Paint.FLAKE : Paint.SPECK, m).color(0xFFFFFF, 0xCFEAFF).size(0.09 + Motes.R.nextDouble() * 0.08, 0.05).speed(Motes.ball(0.1 + Motes.R.nextDouble() * 0.2).add(normal.scale(0.09))).drag(0.88).fall(0.004, true).sway().live(30, 34); }
            for (int i = 0; i < 24; i++) { mote(Motes.SHARD, 0, m).color(0xF4FCFF, 0x9FD4FF).size(0.04 + Motes.R.nextDouble() * 0.03, -1).speed(Motes.ball(0.12 + Motes.R.nextDouble() * 0.16).add(normal.scale(0.15))).fall(0.04, true).spin(35).live(14, 16); }
            for (int i = 0; i < 16; i++) { double a = i * 0.3927; Vec3d d = f.of(Math.cos(a), 0.1, Math.sin(a)).subtract(spot); mote(Motes.FLAT, Paint.DUST, spot.add(d.scale(0.4))).color(0xF4FBFF, 0xD2E8F8).shaded(8).size(0.32, 0.7).alpha(0.4).speed(d.scale(0.16)).drag(0.88).spin(3).live(18, 14); }
            StaffClient.it.flash(m, 0.5);
        }
        @Override boolean tick() {
            was = at;
            if (spot == null) {
                v = v.addVector(0, -Casts.LANCE_FALL, 0); at = at.add(v);
                for (int i = 0; i < 6; i++) { mote(Motes.TWINKLE, i % 3 == 0 ? Paint.FLAKE : Paint.SPECK, mix(was, at, i / 6.0).add(Motes.ball(0.08))).color(0xFFFFFF, 0xA9DCFF).size(i % 3 == 0 ? 0.12 : 0.08, 0.03).speed(v.scale(0.05)).spread(0.02).drag(0.9).fall(0.002, false).sway().live(14, 14); }
                return age < 70;
            }
            since++;
            int stay = air ? 16 : 52;
            if (since < stay && since % 3 == 0) { mote(Motes.TWINKLE, Paint.SPECK, spot.add(normal.scale(0.4)).add(Motes.ball(1.2))).color(0xFFFFFF, 0xBFE2FF).size(0.08, 0.03).speed(0, 0.008, 0).sway().live(16, 14); }
            if (since == stay + 2) { for (Spike s : spikes) { for (int i = 0; i < 3; i++) { mote(Motes.SHARD, 0, s.foot.add(s.dir.scale(s.len * Motes.R.nextDouble() * 0.8))).color(0xEAF8FF, 0x9FD4FF).size(0.035 + Motes.R.nextDouble() * 0.03, -1).spread(0.03).fall(0.035, true).spin(25).live(14, 14); } } w.playSound(spot.x, spot.y, spot.z, net.minecraft.init.SoundEvents.BLOCK_GLASS_BREAK, net.minecraft.util.SoundCategory.PLAYERS, 0.45F, 1.6F, false); }
            return since < stay + 40;
        }
        @Override void draw(Paint p) {
            TextureAtlasSprite ice = p.block("ice_packed");
            if (spot == null) {
                Vec3d q = mix(was, at, p.t), n = v.normalize();
                lance(p, q, n, (age + p.t) * 24, clamp((age + p.t) / 2) * 0.5 + 0.5);
                p.skin(Paint.BEAM); p.band(Paint.INK, q.subtract(n.scale(0.3)), q.subtract(n.scale(Math.min(3.4, 0.5 + age * 1.6))), 0.2, 0.03, 0xE6F7FF, 0x9FD4FF, 0.6F, 0, Paint.FULL);
                return;
            }
            float a = since + p.t;
            int stay = air ? 16 : 52;
            if (mark != null) { p.mark(mark, (float) Math.min(clamp(a / 7), clamp((stay + 38 - a) / 26)), 0.86F, Paint.lift(p.light(spot.addVector(0, 0.5, 0)), 9)); }
            int light = Paint.lift(p.light(spot.add(normal.scale(0.6))), 9);
            for (Spike s : spikes) {
                double k = back((a - s.late) / 5) * (1 - soft((a - stay) / 4));
                if (k <= 0.02) { continue; }
                spike(p, ice, Frame.along(s.foot, s.dir, s.roll), s.r * Math.min(1, k * 1.3), s.len * k, s.tint, light);
            }
            if (a < 7) { p.skin(Paint.SOFT); p.sprite(Paint.GLOW, spot.add(normal.scale(0.5)), 1.6 + a * 0.2, 0, 0x9FD4FF, (float) (0.8 * (1 - a / 7)), Paint.FULL); p.skin(Paint.RING); p.plate(Paint.INK, Frame.along(spot.add(normal.scale(0.08)), normal, 0), 0.4 + out(a / 7) * 2.6, 0xF4FCFF, 0.8F * (1 - a / 7), Paint.FULL); }
        }
        static void spike(Paint p, TextureAtlasSprite ice, Frame f, double r, double len, int tint, int light) {
            p.skin(ice, 2, 2, 2 + Math.max(2, r * 32), Math.min(16, 2 + len * 9));
            p.crystal(Paint.BLOCKS, f, r, len, tint, 0xFFFFFF, 1, light);
        }
        static void lance(Paint p, Vec3d q, Vec3d n, double roll, double k) {
            TextureAtlasSprite ice = p.block("ice_packed");
            spike(p, ice, Frame.along(q.subtract(n.scale(0.35 * k)), n, roll), 0.1 * k, 1.05 * k, 0xF4FCFF, Paint.FULL);
            spike(p, ice, Frame.along(q.subtract(n.scale(0.35 * k)), n.scale(-1), roll), 0.1 * k, 0.45 * k, 0xCFEAFF, Paint.FULL);
            for (int i = 0; i < 4; i++) { Frame f = Frame.along(q.subtract(n.scale(0.2 * k)), n, roll + i * 90); spike(p, ice, Frame.along(f.of(0.05, 0, 0), f.of(0.6, 0.75, 0).subtract(f.of(0, 0, 0)), 0), 0.045 * k, 0.36 * k, 0xDDF3FF, Paint.FULL); }
            p.skin(Paint.SOFT); p.sprite(Paint.GLOW, q, 0.75 * k, 0, 0x8FCBFF, 0.55F, Paint.FULL);
        }
    }

    // ---- demons

    static final class Reaping extends Show {
        private static final int INK = 0x1A070E, RED = 0xFF2E22, HOT = 0xFFB088;
        private static final class Soul { Vec3d from, side; int born, ticks; }
        private Vec3d at, was, d;
        private boolean over;
        private int ended;
        private final List<Vec3d[]> trail = new ArrayList<Vec3d[]>();
        private final List<Soul> souls = new ArrayList<Soul>();
        private final List<Object[]> cracks = new ArrayList<Object[]>();

        Reaping(int id, Entity by, PacketBuffer b) { super(id, Spell.REAPING, by); at = was = read(b); d = way(b); }
        @Override void event(int kind, PacketBuffer b) {
            if (kind == Casts.STEP) { at = read(b); d = way(b); }
            else if (kind == Casts.END) { at = read(b); end(); }
            else if (kind == Casts.SOUL) {
                Soul s = new Soul();
                s.ticks = b.readByte(); s.from = read(b); s.born = age; s.side = Motes.ball(1);
                souls.add(s);
                for (int i = 0; i < 16; i++) { mote(Motes.CUBE, 0, s.from).color(i % 3 == 0 ? HOT : RED, INK).size(0.035, 0.015).speed(d.scale(0.16)).spread(0.09).fall(0.025, true).spin(30).live(12, 12); }
                for (int i = 0; i < 6; i++) { mote(Motes.FLAT, Paint.DUST, s.from.add(Motes.ball(0.3))).color(0x4A1420, 0x12060A).size(0.25, 0.45).alpha(0.55).speed(0, 0.04, 0).spin(5).live(14, 10); }
            }
        }
        private void end() {
            if (over) { return; }
            over = true; ended = age;
            for (int i = 0; i < 30; i++) { mote(i % 2 == 0 ? Motes.CUBE : Motes.FLAT, i % 2 == 0 ? 0 : Paint.DUST, at.add(Motes.ball(0.3))).color(i % 5 == 0 ? RED : 0x3A101A, INK).size(i % 2 == 0 ? 0.04 : 0.3, i % 2 == 0 ? 0.02 : 0.6).alpha(i % 2 == 0 ? 1 : 0.55).speed(Motes.ball(0.12)).speedUp(0.05).drag(0.9).spin(14).live(14, 14); }
        }
        @Override boolean tick() {
            was = at;
            if (!over) {
                trail.add(0, new Vec3d[] {at, d});
                if (trail.size() > 5) { trail.remove(5); }
                at = at.add(d.scale(Casts.REAP_SPEED));
                double half = Casts.wide(age);
                Vec3d s = new Vec3d(-d.z, 0, d.x).normalize();
                for (int i = 0; i < 5; i++) { double u = Motes.rnd(1), f = Math.sqrt(1 - u * u) * half * 0.6; mote(Motes.FLAT, i < 3 ? Paint.DUST : Paint.SPARK, at.add(s.scale(u * half)).add(d.scale(f - 0.5))).color(i < 3 ? 0x32101A : RED, INK).size(i < 3 ? 0.17 : 0.07, i < 3 ? 0.27 : 0.02).alpha(i < 3 ? 0.45 : 1).speed(0, 0.02 + Motes.R.nextDouble() * 0.03, 0).spread(0.015).spin(6).live(12, 14); }
                if (age % 2 == 0 && cracks.size() < 10) { double g = noppes.npcs.rework.staffs.Staffs.ground(w, at.x, at.y + 0.2, at.z, 1.9); if (!Double.isNaN(g)) { Mark m = new Mark(w, "crack", at.x + Motes.rnd(0.3), g, at.z + Motes.rnd(0.3), 0.75 + Motes.R.nextDouble() * 0.35); m.turn = Motes.R.nextInt(4) * 90 + Motes.R.nextInt(40); cracks.add(new Object[] {m, age}); } }
                if (age >= Casts.REAP_LIFE) { end(); }
            }
            for (Iterator<Soul> i = souls.iterator(); i.hasNext(); ) {
                Soul s = i.next();
                Vec3d q = way(s, 1);
                mote(Motes.FLAT, Paint.SOFT, q.add(Motes.ball(0.08))).color(0xFFD8CC, 0x8E1420).size(0.13, 0.03).alpha(0.75).spread(0.01).live(10, 8);
                if (age - s.born >= s.ticks) { i.remove(); if (by != null) { for (int k = 0; k < 14; k++) { mote(Motes.TWINKLE, k % 4 == 0 ? Paint.STAR : Paint.SPARK, mid(by, 1)).color(0xFFE6DC, RED).size(0.1, 0.02).speed(Motes.ball(0.09)).drag(0.9).live(8, 8); } } }
            }
            for (Iterator<Object[]> i = cracks.iterator(); i.hasNext(); ) { if (age - (Integer) i.next()[1] > 48) { i.remove(); } }
            return !over || age - ended < 8 || !souls.isEmpty() || !cracks.isEmpty();
        }
        /** Up out of the body first, then on a bend to him who freed it. */
        private Vec3d way(Soul s, float t) {
            double a = age - s.born + t, k = clamp(a / s.ticks), go = k < 0.35 ? 0 : Math.pow((k - 0.35) / 0.65, 1.7);
            Vec3d up = s.from.addVector(s.side.x * 0.35 * Math.sin(a * 0.35), out(k / 0.4) * 1.15, s.side.z * 0.35 * Math.cos(a * 0.3)), to = by == null ? up : mid(by, t).addVector(0, 0.15, 0);
            return mix(up, to, go).add(s.side.scale(Math.sin(go * Math.PI) * 0.9));
        }
        @Override void draw(Paint p) {
            float a = age + p.t;
            for (Object[] c : cracks) { double k = a - (Integer) c[1]; Mark m = (Mark) c[0]; m.bright = true; m.tint = Motes.mix(0xFFFFFF, 0x5A2A2A, (k - 10) / 25); p.mark(m, (float) Math.min(clamp(k / 4), clamp((48 - k) / 14)), 0.95F, Paint.FULL); }
            if (!over || a - ended < 3) {
                double fade = over ? 1 - (a - ended) / 3 : 1;
                for (int i = Math.min(trail.size(), 4) - 1; i >= 1; i--) { Vec3d[] o = trail.get(i); shade(p, o[0], o[1], Casts.wide(Math.max(0, age - i)), i == 1 ? 0x7A1420 : 0x3A0C16, (float) (fade * (0.42 - i * 0.09))); }
                scythe(p, over ? at : mix(was, at, p.t), d, Casts.wide(a) * fade, 1);
            }
            for (Soul s : souls) {
                Vec3d q = way(s, p.t), o = way(s, p.t - 1.6F), u = way(s, p.t - 3.4F);
                double k = clamp((a - s.born) / 6);
                p.skin(Paint.BEAM); p.band(Paint.INK, q, o, 0.17 * k, 0.1 * k, 0xF6E0D8, 0xC06060, 0.6F, 0.4F, Paint.FULL); p.band(Paint.INK, o, u, 0.1 * k, 0.01, 0xC06060, 0x7A1420, 0.4F, 0, Paint.FULL);
                p.skin(Paint.SOUL + ((age - s.born) / 5 & 1)); p.sprite(Paint.INK, q, 0.36 * k, Math.sin(a * 0.3) * 9, 0xFFFFFF, 0.96F, Paint.FULL);
                p.skin(Paint.SOFT); p.sprite(Paint.GLOW, q, 0.62 * k, 0, 0xFF3A2A, 0.45F, Paint.FULL);
            }
        }
        private static Frame plane(Vec3d at, Vec3d d) {
            Vec3d s = new Vec3d(-d.z, 0, d.x);
            s = s.lengthSquared() < 1e-6 ? new Vec3d(1, 0, 0) : s.normalize();
            Vec3d u = s.crossProduct(d);
            Frame f = Frame.at(at);
            f.ax = s.x; f.ay = s.y; f.az = s.z; f.bx = u.x; f.by = u.y; f.bz = u.z; f.cx = d.x; f.cy = d.y; f.cz = d.z;
            return f.turn(9, 2);
        }
        private static final double CELL = 0.1;
        /** The blade of the scythe, in rows of pixels: dark, its edge red hot. */
        static void scythe(Paint p, Vec3d at, Vec3d d, double half, double k) {
            Frame f = plane(at, d);
            p.skin(Paint.WHITE); p.relief = 0.35F;
            int n = (int) (half / CELL);
            for (int i = -n; i <= n; i++) {
                double u = (double) i / (n + 0.5), front = Math.floor(Math.sqrt(1 - u * u) * half * 0.72 / CELL) * CELL, th = Math.max(CELL, Math.floor((1 - u * u) * half * 0.42 / CELL) * CELL), x = i * CELL, h = 0.035 + 0.03 * (1 - u * u);
                p.box(Paint.BODY, f, x, -h, front - th, x + CELL, h, front - CELL, i % 3 == 0 ? 0x2A0A14 : INK, 1, Paint.FULL);
                p.box(Paint.BODY, f, x, -h * 0.7, front - CELL, x + CELL, h * 0.7, front, RED, 1, Paint.FULL);
                p.box(Paint.BODY, f, x, -h * 0.4, front, x + CELL, h * 0.4, front + CELL * 0.6, HOT, 1, Paint.FULL);
                p.box(Paint.INK, f, x, -h * 0.5, front - th - 0.3 - 0.25 * Show.noise(i + 50), x + CELL, h * 0.5, front - th, 0x5A0F1C, 0.5F, Paint.FULL);
            }
            p.relief = 1;
            p.skin(Paint.SOFT); p.sprite(Paint.GLOW, f.of(0, 0, half * 0.5), half * 0.95, 0, 0xFF2A1A, 0.4F, Paint.FULL);
        }
        private static void shade(Paint p, Vec3d at, Vec3d d, double half, int rgb, float alpha) {
            if (alpha <= 0.02) { return; }
            Frame f = plane(at, d);
            p.skin(Paint.WHITE);
            int n = (int) (half / (CELL * 2));
            for (int i = -n; i <= n; i++) { double u = (double) i / (n + 0.5), front = Math.sqrt(1 - u * u) * half * 0.72, th = Math.max(CELL, (1 - u * u) * half * 0.42); p.box(Paint.INK, f, i * CELL * 2, -0.02, front - th, (i + 1) * CELL * 2, 0.02, front, rgb, alpha, Paint.FULL); }
        }
    }
}
