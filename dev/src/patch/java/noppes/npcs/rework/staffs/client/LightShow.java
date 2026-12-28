package noppes.npcs.rework.staffs.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.Vec3d;
import noppes.npcs.rework.staffs.Act;
import noppes.npcs.rework.staffs.LightSpells;
import noppes.npcs.rework.staffs.Spell;

/** M44: diamonds. */
final class LightShow {
    private LightShow() { }
    private static final int[] BOW = Light.RAINBOW;
    private static final int PALE = 0xE8FBFF, BLUE = 0x7FDDF0, DEEP = 0x4FB6E8;

    /** A crystal of light: a clear core and colour about it. */
    static void crystal(Paint p, Frame f, double r, double len, int rgb, double alpha) {
        p.skin(Paint.WHITE); p.relief = 0.55F;
        p.crystal(Paint.BODY, f, r * 0.62, len * 0.9, Motes.mix(rgb, 0xFFFFFF, 0.55), 0xFFFFFF, 1, Paint.FULL);
        p.crystal(Paint.INK, f, r, len, rgb, PALE, (float) (0.55 * alpha), Paint.FULL);
        p.relief = 1;
    }

    static final class Shard extends Play.Flight {
        Shard(int id, Entity by, PacketBuffer b) { super(id, Spell.SHARD, by, b); }
        @Override void hit(Shot s, Vec3d q, Entity e, boolean over) { shards(q, over ? 14 : 8, PALE, BLUE, 0.04, 0.1, 0.14); mote(Motes.TWINKLE, Paint.STAR, q).color(0xFFFFFF, BLUE).size(0.4, 0.05).live(6, 0); }
        @Override void draw(Paint p, Shot s, Vec3d q, Vec3d n, double a) {
            Frame f = Frame.along(q, n, a * 30);
            p.skin(Paint.WHITE); p.relief = 0.5F; p.gem(Paint.BODY, f, 0.085, 0.42, PALE, 1, Paint.FULL); p.gem(Paint.INK, f, 0.13, 0.55, DEEP, 0.5F, Paint.FULL); p.relief = 1;
            // The colours come apart behind it.
            p.skin(Paint.BEAM);
            double l = Math.min(3.6, a * 2);
            for (int i = 0; i < 7; i++) { double u = i * 0.8976 + a * 0.5; Vec3d o = f.of(Math.cos(u) * 0.07, -0.2, Math.sin(u) * 0.07), e = f.of(Math.cos(u) * 0.22, -0.2 - l, Math.sin(u) * 0.22); p.band(Paint.INK, o, e, 0.05, 0.02, BOW[i], BOW[i], 0.8F, 0, Paint.FULL); }
            glow(p, q, 0.6, 0x7FC4FF, 0.6);
        }
    }

    static final class Facets extends Play {
        private int left = LightSpells.Facets.MANY, over = -1;
        Facets(int id, Entity by, PacketBuffer b) { super(id, Spell.FACETS, by, b); }
        private Vec3d place(int i, double a, float t) { double u = i * 1.5708 + a * 0.085, r = 1.15; return pos(by, t).addVector(Math.cos(u) * r, (StaffClient.own(by) ? 0.85 : 1.05) + 0.12 * Math.sin(a * 0.09 + i * 1.6), Math.sin(u) * r); }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) {
            if (kind == Act.END) { over = age; return; }
            if (kind != Act.HIT || by == null) { return; }
            left = n;
            Vec3d m = mid(by, 1).add(q.subtract(mid(by, 1)).normalize().scale(0.9));
            shards(m, 34, PALE, BLUE, 0.06, 0.25, 0.17); twinkles(m, 10, Paint.STAR, 0xFFFFFF, BLUE, 0.24, 0.5, 0);
            mote(Motes.FLAT, Paint.RING, m).color(0xFFFFFF, BLUE).size(0.2, 1.4).live(8, 0);
        }
        @Override boolean tick() { return by != null && !by.isDead && left > 0 && over < 0 && age < num; }
        @Override void draw(Paint p) {
            double a = age + p.t, k = back(a / 8) * soft((num - a) / 8);
            if (by == null || k <= 0.02) { return; }
            for (int i = 0; i < left; i++) {
                Vec3d q = place(i, a, p.t);
                Frame f = Frame.at(q).turn(a * 5 + i * 30, 1).turn(9, 0).size(k * (StaffClient.own(by) ? 0.8 : 1));
                p.skin(p.block("diamond_block")); p.bar(Paint.BLOCKS, f, -0.17, -0.17, 0.17, 0.17, -0.09, -0.09, 0.09, 0.09, 0, 0.14, 0xFFFFFF, 1, Paint.FULL, false, true); p.bar(Paint.BLOCKS, f, 0, 0, 0, 0, -0.17, -0.17, 0.17, 0.17, -0.3, 0, 0xE0F8FF, 1, Paint.FULL, false, false);
                p.skin(Paint.WHITE); p.gem(Paint.INK, f, 0.24, 0.36, BLUE, 0.28F, Paint.FULL);
                if ((age + i * 9) % 26 < 5) { star(p, q.addVector(0, 0.1, 0), 0.3, 0, 0xFFFFFF, 0.9); }
                glow(p, q, 0.55 * k, 0x5AD7FF, 0.4);
            }
        }
    }

    static final class Garden extends Play {
        private static final class Stem { Vec3d at, d; double r, len, late; int rgb, seed; }
        private final List<Stem> all = new ArrayList<Stem>();
        Garden(int id, Entity by, PacketBuffer b) {
            super(id, Spell.GARDEN, by, b);
            for (int i = 0; i < 34; i++) {
                double k = Math.sqrt((i + 0.3) / 34), u = i * 2.39996 + Motes.rnd(0.3), r = k * LightSpells.Garden.R;
                Stem s = new Stem();
                s.at = down(at.x + Math.cos(u) * r, at.y, at.z + Math.sin(u) * r).addVector(0, -0.15, 0); s.d = new Vec3d(Math.cos(u) * k * 0.7 + Motes.rnd(0.25), 1, Math.sin(u) * k * 0.7 + Motes.rnd(0.25)); s.len = (2.7 - 1.5 * k) * (0.7 + 0.5 * Motes.R.nextDouble()); s.r = 0.12 + 0.13 * (1 - k) + 0.04 * Motes.R.nextDouble(); s.late = k * 5; s.rgb = i % 7 == 3 ? 0xC9A8FF : i % 7 == 5 ? 0xFFB4E0 : i % 2 == 0 ? BLUE : DEEP; s.seed = Motes.R.nextInt(90);
                all.add(s);
            }
            chips(at, 24, 2, 0.12, 0.28); shards(at.addVector(0, 0.4, 0), 24, PALE, BLUE, 0.06, 1.6, 0.16);
            StaffClient.it.shake(at, 0.6);
        }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) { if (kind == Act.HIT) { shards(q, 8, PALE, BLUE, 0.035, 0.3, 0.09); } }
        @Override boolean tick() {
            if (age < num - 8 && age % 2 == 0) { Stem s = all.get(Motes.R.nextInt(all.size())); mote(Motes.TWINKLE, Motes.R.nextInt(3) == 0 ? Paint.STAR : Paint.SPECK, s.at.add(s.d.normalize().scale(s.len * Motes.R.nextDouble()))).color(0xFFFFFF, BOW[Motes.R.nextInt(7)]).size(0.17, 0.03).live(9, 8); }
            if (age == num - 8) { for (Stem s : all) { for (int i = 0; i < 5; i++) { mote(Motes.SHARD, 0, s.at.add(s.d.normalize().scale(s.len * Motes.R.nextDouble()))).color(i % 2 == 0 ? PALE : s.rgb, -1).size(0.06, -1).spread(0.05).speedUp(0.05).fall(0.034, true).spin(28).live(18, 18); } } }
            return age < num;
        }
        @Override void draw(Paint p) {
            double a = age + p.t;
            for (Stem s : all) { double k = back((a - s.late) / 5); if (k > 0.02 && a < num - 7) { crystal(p, Frame.along(s.at, s.d, s.seed), s.r * Math.min(1, k * 1.2), s.len * k, s.rgb, 1); } }
            if (a < num - 7) { p.skin(Paint.SOFT); p.plate(Paint.GLOW, Frame.at(at.addVector(0, 0.06, 0)), 4.6, 0x5AD7FF, (float) (0.4 * clamp(a / 8)), Paint.FULL); }
            shock(p, at, 0.5 + out(a / 10) * 4, PALE, 0.9 * (1 - a / 10));
        }
    }

    static final class Lattice extends Play {
        private final Vec3d[] foot = new Vec3d[5];
        private final Mark mark = new Mark(w, "circle", at.x, at.y, at.z, LightSpells.Lattice.R);
        private int pulse = 99;
        private int which;
        private final List<Entity> struck = new ArrayList<Entity>();
        Lattice(int id, Entity by, PacketBuffer b) { super(id, Spell.LATTICE, by, b); mark.tint = 0x9FD8FF; for (int i = 0; i < 5; i++) { double u = i * 1.2566 - 1.5708; foot[i] = down(at.x + Math.cos(u) * LightSpells.Lattice.R, at.y, at.z + Math.sin(u) * LightSpells.Lattice.R); } }
        private Vec3d tip(int i, double a) { return foot[i % 5].addVector(0, 1.35 + 0.09 * Math.sin(a * 0.1 + i * 1.3), 0); }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) {
            if (kind == Act.MORE) { pulse = 0; which = n; struck.clear(); StaffClient.it.shake(at, 0.4); } else if (kind == Act.HIT && e != null) { struck.add(e); shards(q, 6, PALE, BOW[n % 7], 0.035, 0.2, 0.1); }
        }
        @Override boolean tick() {
            pulse++;
            for (int i = 0; i < 5; i++) { if (age == i * 4) { chips(foot[i], 8, 0.3, 0.1, 0.2); twinkles(foot[i].addVector(0, 1, 0), 10, Paint.STAR, 0xFFFFFF, BOW[i], 0.2, 0.6, 0.04); } }
            if (age > 20 && age < num - 8) { for (int k = 0; k < 2; k++) { int i = Motes.R.nextInt(5); mote(Motes.TWINKLE, Paint.SPECK, mix(tip(i, age), tip(i + 2, age), Motes.R.nextDouble())).color(0xFFFFFF, BOW[i]).size(0.12, 0.02).spread(0.02).live(8, 8); } }
            if (age == num - 8) { for (int i = 0; i < 5; i++) { shards(tip(i, age), 22, PALE, BOW[i], 0.07, 0.7, 0.13); } }
            return age < num;
        }
        @Override void draw(Paint p) {
            double a = age + p.t, end = clamp((a - num + 8) / 6), flash = clamp(1 - (pulse + p.t) / 7);
            mark.turn = a * 0.5;
            p.mark(mark, (float) (clamp(a / 18) * (1 - end)), 0.9F, Paint.FULL);
            if (end >= 0.2) { return; }
            for (int i = 0; i < 5; i++) {
                double k = back((a - i * 4) / 6);
                if (k <= 0.02) { continue; }
                Vec3d t = tip(i, a);
                Frame f = Frame.at(t).turn(a * 2.4 + i * 20, 1).size(k);
                p.skin(Paint.WHITE); p.relief = 0.55F; p.gem(Paint.BODY, f, 0.2, 0.95, Motes.mix(BOW[i], 0xFFFFFF, 0.62), 1, Paint.FULL); p.gem(Paint.INK, f, 0.32, 1.2, BOW[i], 0.42F, Paint.FULL); p.relief = 1;
                glow(p, t, 1.1 + flash, BOW[i], 0.5 + 0.4 * flash);
                // Light goes from each to the next but one: a star, and the frame about it.
                for (int c = 1; c <= 2; c++) {
                    double g = clamp((a - 18 - i * 0.7 - (2 - c) * 2) / 4);
                    if (g <= 0) { continue; }
                    Vec3d o = tip(i + c, a), e = mix(t, o, g);
                    double r = (c == 2 ? 0.035 : 0.022) * (1 + 1.6 * flash);
                    p.skin(Paint.WHITE); p.relief = 0; p.rod(Paint.BODY, t, e, r, r, 0xFFFFFF, 1, Paint.FULL); p.rod(Paint.INK, t, e, r * 2.8, r * 2.8, c == 2 ? BOW[i] : BLUE, 0.5F, Paint.FULL); p.relief = 1;
                    // Below the beam a veil hangs down to the ground.
                    if (c == 1) { p.skin(Paint.CURTAIN); p.quad(Paint.INK, foot[i], mix(foot[i], foot[(i + 1) % 5], g), e, t, BOW[i], BOW[(i + 1) % 5], 0.28F, 0.16F + 0.3F * (float) flash, Paint.FULL); }
                }
            }
            if (flash > 0) { p.skin(Paint.WHITE); int[] o = {0, 2, 4, 1, 3}; for (int i = 0; i < 5; i++) { Vec3d c = at.addVector(0, 1.35, 0); p.quad(Paint.INK, c, tip(o[i], a), tip(o[(i + 1) % 5], a), c, BOW[(i + which) % 7], 0xFFFFFF, (float) (0.16 * flash), (float) (0.42 * flash), Paint.FULL); } for (Entity e : struck) { if (!e.isDead) { for (int i = 0; i < 5; i += 2) { p.skin(Paint.BEAM); p.band(Paint.INK, tip((i + which) % 5, a), mid(e, p.t), 0.1 * flash, 0.16 * flash, 0xFFFFFF, BOW[(i + which) % 7], 0.9F, 0.9F, Paint.FULL); } star(p, mid(e, p.t), 0.9 * flash, a * 12, 0xFFFFFF, 1); } } }
        }
    }

    static final class Brilliant extends Play.Flight {
        private int broke = -1;
        Brilliant(int id, Entity by, PacketBuffer b) { super(id, Spell.BRILLIANT, by, b); bend = LightSpells.Brilliant.BEND; ownHand = false; wait = num + 20; }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) {
            super.happens(kind, q, v, e, n);
            if (kind == Act.MORE) { broke = age; shards(at, 130, PALE, BLUE, 0.13, 1.3, 0.34); twinkles(at, 40, Paint.STAR, 0xFFFFFF, BLUE, 0.45, 2.4, 0); StaffClient.it.shake(at, 1.8); StaffClient.it.flash(at, 4); }
        }
        @Override void hit(Shot s, Vec3d q, Entity e, boolean over) { shards(q, 12, PALE, BOW[s.no % 7], 0.05, 0.2, 0.14); mote(Motes.TWINKLE, Paint.STAR, q).color(0xFFFFFF, BOW[s.no % 7]).size(0.6, 0.05).live(7, 0); }
        @Override void faded(Shot s) { shards(s.at, 5, PALE, BOW[s.no % 7], 0.04, 0.1, 0.08); }
        @Override boolean tick() {
            if (broke < 0 && age < num + 4) { for (int i = 0; i < 6; i++) { Vec3d d = Motes.ball(2.6 + Motes.R.nextDouble() * 2.4); mote(i % 2 == 0 ? Motes.SHARD : Motes.TWINKLE, Paint.STAR, at.add(d)).color(i % 2 == 0 ? PALE : 0xFFFFFF, BOW[Motes.R.nextInt(7)]).size(i % 2 == 0 ? 0.07 : 0.2, 0.03).to(at, 0.02).speed(new Vec3d(-d.z, 0, d.x).scale(0.06)).drag(0.88).spin(24).live(13, 4); } }
            boolean any = fly();
            return any || broke < 0 && age < num + 20 || broke >= 0 && age - broke < 20;
        }
        @Override void draw(Paint p) {
            super.draw(p);
            double a = age + p.t;
            if (broke >= 0) { double k = clamp((a - broke) / 12); for (int i = 0; i < 2; i++) { p.skin(Paint.RING); p.plate(Paint.INK, Frame.at(at).turn(i * 35, 0), 1 + out(k) * 9, i == 0 ? PALE : BLUE, (float) (1 - k), Paint.FULL); } return; }
            double k = out(a / (num * 0.75)), s = 1.55 * k * (1 + 0.03 * Math.sin(a * 0.9)), shake = a > num - 8 ? 0.05 : 0;
            Vec3d q = at.addVector(Motes.rnd(shake), 0.1 * Math.sin(a * 0.1), Motes.rnd(shake));
            Frame f = Frame.at(q).turn(a * 3.2, 1).turn(7, 0).size(s);
            // Cut as jewellers do: a table, a crown and a long pavilion, twice over.
            p.relief = 0.75F;
            for (int i = 0; i < 2; i++) {
                Frame g = f.copy().turn(i * 45, 1);
                p.skin(p.block("diamond_block")); p.bar(Paint.BLOCKS, g, -1, -1, 1, 1, -0.62, -0.62, 0.62, 0.62, 0, 0.45, 0xFFFFFF, 1, Paint.FULL, false, true); p.bar(Paint.BLOCKS, g, -0.03, -0.03, 0.03, 0.03, -1, -1, 1, 1, -1.25, 0, i == 0 ? 0xDDF6FF : 0xFFFFFF, 1, Paint.FULL, false, false);
                p.skin(Paint.WHITE); p.bar(Paint.INK, g, 0, 0, 0, 0, -1.12, -1.12, 1.12, 1.12, -1.42, 0.02, BOW[(int) (a / 5 + i * 3) % 7], 0.16F, Paint.FULL, false, false);
            }
            p.relief = 1;
            p.skin(Paint.BEAM);
            for (int i = 0; i < 14; i++) { double u = i * 0.4488 + a * 0.021, y = Math.sin(i * 2.4 + a * 0.02) * 0.7, l = (2.4 + 2 * noise(i * 7)) * s; p.band(Paint.INK, q, q.addVector(Math.cos(u) * l, y * l, Math.sin(u) * l), 0.1, 0.42, 0xFFFFFF, BOW[i % 7], (float) (0.5 * k), 0, Paint.FULL); }
            glow(p, q, 4.2 * k, 0x7FC4FF, 0.75);
            if (age % 12 < 5) { star(p, q.add(p.right.scale(0.5 * s)).add(p.over.scale(0.4 * s)).subtract(p.look.scale(1.4 * s)), 0.8, 0, 0xFFFFFF, 1); }
            shadowRay(p, a);
        }
        private void shadowRay(Paint p, double a) { p.skin(Paint.RING); p.plate(Paint.INK, Frame.at(to.addVector(0, 0.1, 0)).turn(a * 3, 1), LightSpells.Brilliant.R * 0.5 * clamp(a / num), BLUE, 0.4F, Paint.FULL); }
        @Override void draw(Paint p, Shot s, Vec3d q, Vec3d n, double a) {
            int c = BOW[s.no % 7];
            p.skin(Paint.WHITE); p.relief = 0.5F; p.gem(Paint.BODY, Frame.along(q, n, a * 28), 0.12, 0.5, Motes.mix(c, 0xFFFFFF, 0.6), 1, Paint.FULL); p.gem(Paint.INK, Frame.along(q, n, a * 28), 0.18, 0.64, c, 0.45F, Paint.FULL); p.relief = 1;
            trail(p, s, q, 0.2, 0xFFFFFF, c, 0.8);
            glow(p, q, 0.6, c, 0.5);
        }
    }
}
