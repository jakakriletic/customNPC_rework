package noppes.npcs.rework.staffs.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.entity.Entity;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.Vec3d;
import noppes.npcs.rework.staffs.Act;
import noppes.npcs.rework.staffs.JadeSpells;
import noppes.npcs.rework.staffs.Spell;

/** M44: jade, coins, images and a dragon. */
final class JadeShow {
    private JadeShow() { }
    private static final int PALE = 0xEAFFD8, JADE = 0x4FE08A, DEEP = 0x17A854, GOLD = 0xF2C84B, VIOLET = 0xD98BFF;

    static void coin(Paint p, Frame f, double r, int light) {
        p.skin(Paint.WHITE);
        double t = r * 0.16, c = r * 0.42;
        p.box(Paint.BODY, f, -c, -t, -r, c, t, r, GOLD, 1, light); p.box(Paint.BODY, f, -r, -t * 0.98, -c, r, t * 0.98, c, GOLD, 1, light); p.box(Paint.BODY, f, -r * 0.75, -t * 0.96, -r * 0.75, r * 0.75, t * 0.96, r * 0.75, 0xD9A52E, 1, light);
        p.box(Paint.BODY, f, -r * 0.3, -t * 1.5, -r * 0.3, r * 0.3, t * 1.5, r * 0.3, JADE, 1, Paint.FULL);
    }

    static final class Coin extends Play.Flight {
        Coin(int id, Entity by, PacketBuffer b) { super(id, Spell.COIN, by, b); fall = 0.01; bend = 0.25; }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) {
            super.happens(kind, q, v, e, n);
            if (kind == Act.MORE) { for (int i = 0; i < 22; i++) { mote(i % 3 == 0 ? Motes.TWINKLE : Motes.SHARD, Paint.STAR, q).color(i % 2 == 0 ? 0xFFF3C4 : GOLD, i % 2 == 0 ? GOLD : JADE).size(i % 3 == 0 ? 0.28 : 0.06, 0.03).speed(Motes.ball(0.16)).speedUp(0.12).fall(0.026, true).spin(30).live(16, 14); } }
        }
        @Override void hit(Shot s, Vec3d q, Entity e, boolean over) {
            sparks(q, 8, 0xFFF3C4, GOLD, 0.03, 0.12, 0.05);
            if (!over) { Entity best = null; double d = 81; for (Entity o : w.getEntitiesWithinAABBExcludingEntity(by, new net.minecraft.util.math.AxisAlignedBB(q.x, q.y, q.z, q.x, q.y, q.z).grow(9))) { double k = s.v.normalize().dotProduct(mid(o, 1).subtract(q).normalize()); if (o != e && o instanceof net.minecraft.entity.EntityLivingBase && k > 0.96 && o.getDistanceSq(q.x, q.y, q.z) < d) { d = o.getDistanceSq(q.x, q.y, q.z); best = o; } } s.goal = best; s.age = 5; }
        }
        @Override void draw(Paint p, Shot s, Vec3d q, Vec3d n, double a) { coin(p, Frame.toward(q, n).turn(a * 41, 0), 0.19, light(p, q, 12)); trail(p, s, q, 0.13, 0xFFF3C4, GOLD, 0.7); glow(p, q, 0.45, GOLD, 0.5); if (s.age % 4 < 2) { star(p, q, 0.22, 0, 0xFFFFFF, 0.8); } }
    }

    static final class Trade extends Play {
        Trade(int id, Entity by, PacketBuffer b) {
            super(id, Spell.TRADE, by, b);
            for (int c = 0; c < 2; c++) { Vec3d q = c == 0 ? at : to; for (int i = 0; i < 40; i++) { double u = i * 0.55, y = i / 40.0 * 2; mote(i % 4 == 0 ? Motes.TWINKLE : Motes.SHARD, Paint.STAR, q.addVector(Math.cos(u) * 0.8, y, Math.sin(u) * 0.8)).color(c == 0 ? JADE : VIOLET, PALE).size(i % 4 == 0 ? 0.2 : 0.055, 0.02).speed(-Math.sin(u) * 0.09, 0.03, Math.cos(u) * 0.09).drag(0.92).spin(24).live(12, 10); } }
        }
        @Override boolean tick() { return age < num && !on.isEmpty() && !on.get(0).isDead; }
        @Override void draw(Paint p) {
            double a = age + p.t;
            if (a < 13) {
                // Two ribbons that pass each other.
                p.skin(Paint.BEAM);
                Vec3d d = to.subtract(at), s = new Vec3d(-d.z, 0, d.x).normalize();
                for (int c = 0; c < 2; c++) { Vec3d last = null; for (int i = 0; i <= 16; i++) { double k = i / 16.0, h = clamp(1 - Math.abs(k - (c == 0 ? a / 9 : 1 - a / 9)) * 2.4); Vec3d q = mix(at, to, k).add(s.scale(Math.sin(k * Math.PI) * (c == 0 ? 1.3 : -1.3))).addVector(0, 1 + Math.sin(k * Math.PI) * 0.7, 0); if (last != null) { p.band(Paint.INK, last, q, 0.26 * h, 0.26 * h, c == 0 ? JADE : VIOLET, c == 0 ? PALE : VIOLET, (float) h, (float) h, Paint.FULL); } last = q; } }
                for (int c = 0; c < 2; c++) { pillar(p, c == 0 ? at : to, 2.6, 0.55 * (1 - a / 13), a * 9, PALE, c == 0 ? JADE : VIOLET, 1 - a / 13); }
            }
            Entity e = on.isEmpty() ? null : on.get(0);
            if (e == null) { return; }
            // He does not know what happened to him.
            Vec3d h = pos(e, p.t).addVector(0, e.height + 0.35, 0);
            for (int i = 0; i < 5; i++) { double u = i * 1.2566 + a * 0.22; Vec3d q = h.addVector(Math.cos(u) * (e.width * 0.5 + 0.12), 0.05 * Math.sin(a * 0.4 + i), Math.sin(u) * (e.width * 0.5 + 0.12)); if (i % 2 == 0) { star(p, q, 0.17, a * 9, 0xFFF3A0, 1); } else { p.skin(Paint.WHITE); p.gem(Paint.BODY, Frame.at(q).turn(a * 12, 1), 0.05, 0.1, i == 1 ? JADE : VIOLET, 1, Paint.FULL); } }
        }
    }

    static final class Whirl extends Play {
        private static final double HIGH = 5.2;
        private Vec3d q, was;
        Whirl(int id, Entity by, PacketBuffer b) { super(id, Spell.WHIRL, by, b); q = was = at; }
        @Override void happens(int kind, Vec3d o, Vec3d d, Entity e, int n) { if (kind == Act.MOVE) { was = q; q = o; } }
        private static double wide(double y) { return 0.45 + y * 0.26 + y * y * 0.045; }
        @Override boolean tick() {
            chips(q, 3, 0.7, 0.2, 0.3);
            for (int i = 0; i < 4; i++) { double y = Motes.R.nextDouble() * HIGH, u = Motes.R.nextDouble() * 6.283, r = wide(y); mote(i == 0 ? Motes.FLAT : i == 1 ? Motes.SHARD : Motes.TWINKLE, i == 0 ? Paint.LEAF : Paint.SPECK, q.addVector(Math.cos(u) * r, y, Math.sin(u) * r)).color(i == 1 ? JADE : PALE, i == 0 ? 0x7FD04A : JADE).size(0.1, 0.04).speed(-Math.sin(u) * 0.42, 0.09, Math.cos(u) * 0.42).to(q.addVector(0, y + 1, 0), 0.05).drag(0.95).spin(26).live(12, 10); }
            if (age % 3 == 0) { dust(q, 5, 0xBFD8C4, 0.22, 0.6, 0.14); }
            if (age == num - 1) { shards(q.addVector(0, 2, 0), 50, JADE, PALE, 0.08, 1.6, 0.3); }
            return age < num + 8;
        }
        @Override void draw(Paint p) {
            double a = age + p.t, k = out(a / 10) * (1 - soft((a - num) / 8));
            if (k <= 0.02) { return; }
            Vec3d c = mix(was, q, p.t);
            int rows = 15, n = 14;
            p.skin(Paint.WHITE);
            for (int j = 0; j < rows; j++) {
                double y0 = j * HIGH / rows * k, y1 = (j + 1) * HIGH / rows * k, r0 = wide(y0), r1 = wide(y1), sx0 = Math.sin(a * 0.17 + y0 * 0.9) * 0.16 * y0 * 0.6, sz0 = Math.cos(a * 0.14 + y0 * 0.8) * 0.16 * y0 * 0.6, sx1 = Math.sin(a * 0.17 + y1 * 0.9) * 0.16 * y1 * 0.6, sz1 = Math.cos(a * 0.14 + y1 * 0.8) * 0.16 * y1 * 0.6;
                for (int i = 0; i < n; i++) {
                    double u = i * 6.283 / n, v = (i + 1) * 6.283 / n, s = Math.sin(u * 3 + y0 * 1.7 - a * 0.75);
                    if (s < -0.25) { continue; }
                    float al = (float) ((0.18 + 0.42 * Math.max(0, s)) * k * (1 - 0.35 * j / rows));
                    int c0 = Motes.mix(DEEP, PALE, clamp(s)), c1 = Motes.mix(JADE, PALE, clamp(s) * 0.8);
                    p.quad(Paint.INK, c.addVector(Math.cos(u) * r0 + sx0, y0, Math.sin(u) * r0 + sz0), c.addVector(Math.cos(v) * r0 + sx0, y0, Math.sin(v) * r0 + sz0), c.addVector(Math.cos(v) * r1 + sx1, y1, Math.sin(v) * r1 + sz1), c.addVector(Math.cos(u) * r1 + sx1, y1, Math.sin(u) * r1 + sz1), c0, c1, al, al, Paint.FULL);
                }
            }
            // Splinters of jade go round in it.
            p.relief = 0.6F;
            for (int i = 0; i < 22; i++) { double y = (noise(i * 3) * HIGH + a * 0.05) % HIGH * k, u = i * 2.4 + a * (0.5 - y * 0.035), r = wide(y) * 1.02; Vec3d o = c.addVector(Math.cos(u) * r, y, Math.sin(u) * r); p.box(Paint.BODY, Frame.toward(o, new Vec3d(-Math.sin(u), 0.2, Math.cos(u))).turn(i * 40 + a * 13, 2), -0.05, -0.02, -0.16, 0.05, 0.02, 0.16, i % 4 == 0 ? GOLD : i % 2 == 0 ? JADE : DEEP, 1, Paint.FULL); }
            p.relief = 1;
            glow(p, c.addVector(0, 1.4, 0), 2.6, DEEP, 0.4 * k);
        }
    }

    static final class Troupe extends Play.Flight {
        private static final class Image { Vec3d at; float yaw; int born, broke = -1, shot = 99; Mark mark; }
        private final Image[] all4 = new Image[JadeSpells.Troupe.MANY];
        Troupe(int id, Entity by, PacketBuffer b) { super(id, Spell.TROUPE, by, b); bend = 0.12; ownHand = false; wait = num + 14; }
        private static float yaw(Vec3d d) { return (float) Math.toDegrees(Math.atan2(-d.x, d.z)); }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) {
            if (kind == Act.MORE && n < all4.length) { Image m = new Image(); m.at = q; m.yaw = yaw(v); m.born = age; m.mark = new Mark(w, "mirror", q.x, q.y, q.z, 0.8); all4[n] = m; shards(q.addVector(0, 1, 0), 18, JADE, PALE, 0.05, 0.8, 0.05); }
            else if (kind == Act.HIT && n < all4.length && all4[n] != null) { all4[n].yaw = yaw(v); all4[n].shot = 0; }
            else if (kind == Act.END && n >= 1000) { Image m = n - 1000 < all4.length ? all4[n - 1000] : null; if (m != null) { m.broke = age; for (int i = 0; i < 46; i++) { mote(Motes.SHARD, 0, m.at.addVector(Motes.rnd(0.4), Motes.R.nextDouble() * 1.8, Motes.rnd(0.3))).color(i % 7 == 0 ? VIOLET : i % 2 == 0 ? JADE : PALE, -1).size(0.06, -1).speed(Motes.ball(0.14)).speedUp(0.08).fall(0.035, true).spin(32).live(20, 20); } } }
            else { super.happens(kind, q, v, e, n); }
        }
        @Override void hit(Shot s, Vec3d q, Entity e, boolean over) { shards(q, 7, JADE, PALE, 0.04, 0.1, 0.1); }
        @Override boolean tick() { boolean any = fly(); for (Image m : all4) { if (m != null) { m.shot++; if (m.broke < 0 && age % 4 == 0) { mote(Motes.TWINKLE, Paint.SPECK, m.at.addVector(Motes.rnd(0.4), Motes.R.nextDouble() * 1.8, Motes.rnd(0.4))).color(PALE, JADE).size(0.09, 0.02).speed(0, 0.015, 0).live(8, 6); } } } return any || age < num + 8; }
        @Override void solid(Paint p) {
            double a = age + p.t;
            if (by == null) { return; }
            for (int i = 0; i < all4.length; i++) { Image m = all4[i]; if (m == null || m.broke >= 0) { continue; } float k = (float) clamp((a - m.born) / 6); Light.image(p, by, m.at, m.yaw, 0, 0, (float) (a * 0.15 + i), 0.12F, m.shot < 3 ? 0.03F : 0, i % 2 == 0 ? 0x7BFFAE : 0x8BF0D0, 0.85F * k, 0x40F280, 0.25F * k + 0.12F * (float) Math.sin(a * 0.5 + i)); }
        }
        @Override void draw(Paint p) {
            super.draw(p);
            double a = age + p.t;
            for (Image m : all4) { if (m == null) { continue; } double g = m.broke < 0 ? 0 : clamp((a - m.broke) / 8); m.mark.turn = a * 2; p.mark(m.mark, (float) (clamp((a - m.born) / 8) * (1 - g)), 0.9F, Paint.FULL); if (m.broke < 0 && m.shot < 6) { double s = 1 - (m.shot + p.t) / 7; star(p, m.at.addVector(-Math.sin(Math.toRadians(m.yaw)) * 0.6, 1.45, Math.cos(Math.toRadians(m.yaw)) * 0.6), 0.5 * s, a * 14, PALE, s); } }
        }
        @Override void draw(Paint p, Shot s, Vec3d q, Vec3d n, double a) { p.skin(Paint.WHITE); p.relief = 0.5F; p.gem(Paint.BODY, Frame.along(q, n, a * 25), 0.08, 0.3, s.no % 4 == 0 ? VIOLET : JADE, 1, Paint.FULL); p.relief = 1; trail(p, s, q, 0.13, PALE, JADE, 0.7); glow(p, q, 0.45, JADE, 0.5); }
    }

    /** The long dragon of the east: he swims through the air. */
    static final class Dragon extends Play {
        private static final int BODY = 34;
        private static final double STEP = 0.42;
        private Vec3d q, was, v;
        private final List<Vec3d> way = new ArrayList<Vec3d>();
        private int bite = 99;
        private boolean out;
        Dragon(int id, Entity by, PacketBuffer b) { super(id, Spell.DRAGON, by, b); q = was = at; v = to; }
        @Override void happens(int kind, Vec3d o, Vec3d d, Entity e, int n) {
            if (kind == Act.MOVE) { out = true; was = q; way.add(0, q); if (way.size() > 40) { way.remove(40); } q = o; v = d; }
            else if (kind == Act.HIT) { bite = 0; shards(o, 18, JADE, PALE, 0.05, 0.3, 0.16); sparks(o, 12, 0xFFF3C4, GOLD, 0.04, 0.16, 0.08); }
        }
        @Override boolean tick() {
            bite++;
            if (!out) { for (int i = 0; i < 5; i++) { double u = Motes.R.nextDouble() * 6.283; Frame f = Frame.toward(at, to); Vec3d o = f.of(Math.cos(u) * 1.9, Math.sin(u) * 1.9, 0); mote(Motes.TWINKLE, i == 0 ? Paint.STAR : Paint.SPECK, o).color(PALE, i % 2 == 0 ? JADE : GOLD).size(0.16, 0.03).to(at, 0.012).drag(0.93).live(14, 8); } }
            else { for (int i = 0; i < 3; i++) { mote(Motes.TWINKLE, Paint.SPECK, place(Motes.R.nextDouble() * BODY * STEP, 1).add(Motes.ball(0.5))).color(PALE, i == 0 ? GOLD : JADE).size(0.11, 0.02).speed(0, 0.01, 0).live(14, 12); } }
            if (age > num - 4 && age < num + 10) { for (int i = 0; i < 14; i++) { Vec3d o = place(Motes.R.nextDouble() * BODY * STEP, 1); mote(i % 2 == 0 ? Motes.SHARD : Motes.TWINKLE, Paint.STAR, o.add(Motes.ball(0.3))).color(i % 3 == 0 ? GOLD : JADE, PALE).size(0.12, 0.03).speed(0, 0.05, 0).spread(0.04).spin(20).live(18, 16); } }
            return age < num + 10;
        }
        /** So far behind his head, along the way he came. */
        private Vec3d place(double far, float t) {
            Vec3d a = mix(was, q, t);
            for (Vec3d o : way) { double l = a.distanceTo(o); if (l >= far && l > 1e-4) { return mix(a, o, far / l); } far -= l; a = o; }
            return a;
        }
        @Override void draw(Paint p) {
            double a = age + p.t, end = clamp((a - num) / 10);
            gate(p, a);
            if (!out || end >= 1) { return; }
            TextureAtlasSprite jade = p.block("emerald_block");
            Vec3d h = mix(was, q, p.t), ahead = h;
            double born = way.size() * 0.72;
            for (int i = 1; i <= BODY; i++) {
                double far = i * STEP;
                if (far > born + 0.4) { break; }
                Vec3d c = place(far, p.t), d = ahead.subtract(c);
                double wave = Math.sin(a * 0.28 - i * 0.42) * 0.16 * Math.min(1, i / 5.0), k = (double) i / BODY, r = (0.40 * (1 - Math.pow(k, 1.8)) + 0.05) * (1 - end);
                if (d.lengthSquared() < 1e-5) { d = v; }
                Frame f = Frame.toward(c, d).move(wave, 0, 0);
                int l = light(p, c, 11);
                p.skin(jade); p.box(Paint.BLOCKS, f, -r, -r * 0.8, -STEP * 0.62, r, r * 0.95, STEP * 0.62, i % 2 == 0 ? 0xF0FFF4 : 0xC8F0D4, 1, l);
                p.skin(Paint.WHITE);
                p.box(Paint.BODY, f, -r * 0.7, -r * 0.95, -STEP * 0.5, r * 0.7, -r * 0.7, STEP * 0.5, 0xF4E8B8, 1, l);
                // A comb of gold.
                p.bar(Paint.BODY, f.copy().move(0, r * 0.9, 0).turn(-32, 0), -0.05, -0.12, 0.05, 0.12, -0.01, -0.02, 0.01, 0.02, 0, 0.22 + r * 0.65, i % 2 == 0 ? GOLD : 0xE09A2E, 1, l, false, false);
                if (i == 8 || i == 22) { for (int s = -1; s <= 1; s += 2) { Frame g = f.copy().move(s * r, -r * 0.4, 0).turn(s * 38, 2).turn(Math.sin(a * 0.3 + i + s) * 24 + 24, 0); p.box(Paint.BODY, g, -0.09, -0.5, -0.09, 0.09, 0.05, 0.09, DEEP, 1, l); Frame o = g.copy().move(0, -0.5, 0).turn(-52, 0); p.box(Paint.BODY, o, -0.075, -0.4, -0.075, 0.075, 0, 0.075, JADE, 1, l); for (int c1 = -1; c1 <= 1; c1++) { p.bar(Paint.BODY, o.copy().move(c1 * 0.06, -0.38, 0).turn(150 + c1 * 8, 0), -0.03, -0.03, 0.03, 0.03, 0, 0, 0, 0, 0, 0.24, GOLD, 1, l, false, false); } } }
                if (i == BODY) { for (int s = -2; s <= 2; s++) { p.bar(Paint.BODY, f.copy().turn(180 + s * 22, 1).turn(90, 0), -0.05, -0.02, 0.05, 0.02, 0, 0, 0, 0, 0, 0.75 - Math.abs(s) * 0.12, s % 2 == 0 ? GOLD : JADE, 1, l, false, false); } }
                ahead = c;
            }
            head(p, Frame.toward(h, v).size(1 - end), a, light(p, h, 12));
            glow(p, h, 1.8, JADE, 0.5 * (1 - end));
        }
        private void head(Paint p, Frame f, double a, int l) {
            double open = bite < 9 ? 6 + 30 * (bite < 2 ? 1 : 0) : 13 + 9 * Math.sin(a * 0.22);
            p.skin(p.block("emerald_block"));
            p.box(Paint.BLOCKS, f, -0.42, -0.3, -0.35, 0.42, 0.42, 0.42, 0xFFFFFF, 1, l); p.box(Paint.BLOCKS, f, -0.30, -0.08, 0.42, 0.30, 0.26, 1.12, 0xE4FFEC, 1, l);
            p.skin(Paint.WHITE);
            p.box(Paint.BODY, f, -0.34, 0.16, 0.9, 0.34, 0.36, 1.16, JADE, 1, l);
            Frame j = f.copy().move(0, -0.14, 0.2).turn(open, 0);
            p.box(Paint.BODY, j, -0.27, -0.16, 0, 0.27, 0, 0.85, 0x2FBF6A, 1, l); p.box(Paint.BODY, j, -0.2, 0, 0.05, 0.2, 0.03, 0.8, 0xB8303A, 1, l);
            for (int s = -1; s <= 1; s += 2) {
                for (int i = 0; i < 4; i++) { p.bar(Paint.BODY, f.copy().move(s * 0.25, -0.06, 0.56 + i * 0.16).turn(180, 0), -0.04, -0.04, 0.04, 0.04, 0, 0, 0, 0, 0, i == 3 ? 0.26 : 0.15, 0xFFFDF0, 1, l, false, false); p.bar(Paint.BODY, j.copy().move(s * 0.22, 0, 0.3 + i * 0.15), -0.035, -0.035, 0.035, 0.035, 0, 0, 0, 0, 0, i == 3 ? 0.2 : 0.12, 0xFFFDF0, 1, l, false, false); }
                p.box(Paint.BODY, f, s * 0.36 - 0.09, 0.2, 0.28, s * 0.36 + 0.09, 0.36, 0.46, 0xFFE98A, 1, Paint.FULL); p.box(Paint.BODY, f, s * 0.38 - 0.04, 0.22, 0.44, s * 0.38 + 0.04, 0.34, 0.475, 0x3A0A0A, 1, Paint.FULL);
                p.box(Paint.BODY, f, s * 0.36 - 0.14, 0.36, 0.2, s * 0.36 + 0.14, 0.44, 0.5, GOLD, 1, l);
                // Horns that branch like those of a stag.
                Frame h = f.copy().move(s * 0.24, 0.4, -0.05).turn(-52, 0).turn(-s * 16, 2); p.bar(Paint.BODY, h, -0.07, -0.07, 0.07, 0.07, -0.05, -0.05, 0.05, 0.05, 0, 0.55, GOLD, 1, l, false, false); p.bar(Paint.BODY, h.copy().move(0, 0.55, 0).turn(-22, 0), -0.05, -0.05, 0.05, 0.05, 0, 0, 0, 0, 0, 0.45, 0xFFE9A8, 1, l, false, false); p.bar(Paint.BODY, h.copy().move(0, 0.4, 0).turn(46, 0), -0.04, -0.04, 0.04, 0.04, 0, 0, 0, 0, 0, 0.32, 0xFFE9A8, 1, l, false, false);
                // Whiskers.
                p.skin(Paint.BEAM); Vec3d o = f.of(s * 0.3, 0.2, 1.05); for (int i = 1; i <= 6; i++) { Vec3d n = f.of(s * (0.3 + i * 0.13), 0.22 + 0.16 * Math.sin(a * 0.3 - i * 0.8), 1.05 - i * i * 0.055); p.band(Paint.INK, o, n, 0.055 - i * 0.006, 0.05 - i * 0.006, 0xFFE9A8, GOLD, 0.95F, 0.95F, l); o = n; } p.skin(Paint.WHITE);
                for (int i = 0; i < 4; i++) { p.bar(Paint.BODY, f.copy().move(s * 0.4, 0.22 - i * 0.14, -0.2).turn(s * -(34 + i * 6), 1).turn(-90 + 8 * Math.sin(a * 0.3 + i), 0), -0.09, -0.03, 0.09, 0.03, 0, 0, 0, 0, 0, 0.7 - i * 0.07, i % 2 == 0 ? 0xBFF7D0 : 0xF4FFE0, 1, l, false, false); }
            }
        }
        private void gate(Paint p, double a) {
            double k = back(a / 12) * (1 - soft((a - 52) / 10));
            if (k <= 0.02) { return; }
            Frame f = Frame.toward(at, to);
            int l = light(p, at, 11);
            for (int i = 0; i < 20; i++) { double u = i * 0.31416 + a * 0.02; Frame g = f.copy().move(Math.cos(u) * 2.05 * k, Math.sin(u) * 2.05 * k, 0).turn(Math.toDegrees(u), 2); p.skin(p.block("emerald_block")); p.box(Paint.BLOCKS, g, -0.2, -0.34 * k, -0.2, 0.2, 0.34 * k, 0.2, i % 2 == 0 ? 0xFFFFFF : 0xB0E8C0, 1, l); if (i % 5 == 0) { p.skin(p.block("gold_block")); p.box(Paint.BLOCKS, g, -0.28, -0.2, -0.28, 0.32, 0.2, 0.28, 0xFFFFFF, 1, l); } }
            p.skin(Paint.WHITE); p.relief = 0;
            for (int i = 0; i < 5; i++) { double r = (1.85 - i * 0.34) * k; p.box(Paint.INK, f.copy().turn(a * (6 + i * 3) * (i % 2 == 0 ? 1 : -1), 2), -r * 0.74, -r * 0.74, -0.02 - i * 0.01, r * 0.74, r * 0.74, 0.02 + i * 0.01, i % 2 == 0 ? DEEP : PALE, 0.32F, Paint.FULL); }
            p.relief = 1;
            glow(p, at, 3 * k, JADE, 0.7);
        }
    }
}
