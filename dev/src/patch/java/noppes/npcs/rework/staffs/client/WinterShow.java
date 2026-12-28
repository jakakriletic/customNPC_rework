package noppes.npcs.rework.staffs.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.entity.Entity;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.Vec3d;
import noppes.npcs.rework.staffs.Act;
import noppes.npcs.rework.staffs.Spell;
import noppes.npcs.rework.staffs.WinterSpells;

/** M44: ice and snow. */
final class WinterShow {
    private WinterShow() { }
    private static final int SNOW = 0xF4FBFF, ICE = 0x9FD4FF;

    static final class Icicles extends Play.Flight {
        Icicles(int id, Entity by, PacketBuffer b) { super(id, Spell.ICICLES, by, b); fall = 0.018; stays = 14; }
        @Override void hit(Shot s, Vec3d q, Entity e, boolean over) { shards(q, 6, SNOW, ICE, 0.035, 0.08, 0.09); twinkles(q, 3, Paint.FLAKE, 0xFFFFFF, ICE, 0.12, 0.2, 0.02); }
        @Override void flies(Shot s) { mote(Motes.TWINKLE, Paint.SPECK, s.at).color(0xFFFFFF, ICE).size(0.08, 0.02).spread(0.015).live(9, 8); }
        @Override void draw(Paint p, Shot s, Vec3d q, Vec3d n, double a) {
            double k = s.stuck < 0 ? 1 : 1 - clamp((s.stuck + p.t - 8) / 6);
            Dark.Lance.spike(p, p.block("ice_packed"), Frame.along(q.subtract(n.scale(0.3)), n, s.seed), 0.06 * k, 0.62 * k, 0xE6F6FF, light(p, q, 11));
            trail(p, s, q, 0.08, 0xFFFFFF, ICE, 0.5);
        }
    }

    static final class Road extends Play {
        private static final class Step { Vec3d at; double yaw; int born, seed; Mark mark; }
        private final List<Step> way = new ArrayList<Step>();
        private int lies = 110;
        Road(int id, Entity by, PacketBuffer b) { super(id, Spell.ROAD, by, b); }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) {
            if (kind != Act.MOVE) { return; }
            lies = n;
            Step s = new Step(); s.at = q; s.born = age; s.yaw = Math.toDegrees(Math.atan2(v.x, v.z)); s.seed = Motes.R.nextInt(999); s.mark = new Mark(w, "frost", q.x, q.y, q.z, 1.25); s.mark.turn = s.seed; way.add(s);
            for (int i = 0; i < 5; i++) { mote(Motes.TWINKLE, i % 2 == 0 ? Paint.FLAKE : Paint.SPECK, q.addVector(Motes.rnd(0.6), 0.1, Motes.rnd(0.6))).color(0xFFFFFF, ICE).size(0.13, 0.04).speed(Motes.rnd(0.03), 0.05 + Motes.R.nextDouble() * 0.05, Motes.rnd(0.03)).drag(0.94).sway().live(18, 16); }
        }
        @Override boolean tick() { for (Iterator<Step> i = way.iterator(); i.hasNext(); ) { if (age - i.next().born > lies) { i.remove(); } } if (by != null && age < num && age % 2 == 0) { mote(Motes.FLAT, Paint.DUST, by.getPositionVector().addVector(Motes.rnd(0.3), 0.15, Motes.rnd(0.3))).color(SNOW, -1).shaded(9).size(0.2, 0.42).alpha(0.4).speed(Motes.rnd(0.03), 0.02, Motes.rnd(0.03)).drag(0.9).spin(3).live(12, 10); } return age < num || !way.isEmpty(); }
        @Override void draw(Paint p) {
            double a = age + p.t;
            TextureAtlasSprite ice = p.block("ice_packed");
            for (Step s : way) {
                double b = a - s.born, k = Math.min(clamp(b / 5), clamp((lies - b) / 22));
                int l = light(p, s.at.addVector(0, 0.4, 0), 9);
                p.mark(s.mark, (float) k, 0.9F, l);
                // Little teeth of ice along both sides.
                for (int i = -1; i <= 1; i += 2) { double h = back((b - 1) / 6) * soft((lies - b) / 14) * (0.35 + 0.4 * noise(s.seed + i)); if (h > 0.03) { Frame f = Frame.at(s.at).turn(-s.yaw, 1).move(i * (0.72 + 0.2 * noise(s.seed + i * 3)), -0.05, noise(s.seed + i * 5, -0.3, 0.3)); Dark.Lance.spike(p, ice, Frame.along(f.of(0, 0, 0), f.of(i * 0.35, 1, 0.15).subtract(f.of(0, 0, 0)), s.seed), 0.075, h, 0xE6F6FF, l); } }
            }
        }
    }

    static final class Avalanche extends Play {
        private static final class Left { Vec3d at; int born; double size, turn; }
        private Vec3d q, was;
        private boolean over;
        private int ended;
        private final List<Left> left = new ArrayList<Left>();
        private final Vec3d side = new Vec3d(-to.z, 0, to.x);
        Avalanche(int id, Entity by, PacketBuffer b) { super(id, Spell.AVALANCHE, by, b); q = was = at; }
        @Override void happens(int kind, Vec3d o, Vec3d d, Entity e, int n) {
            if (kind == Act.MOVE) {
                was = q; q = o;
                for (int i = 0; i < 4; i++) { Vec3d c = q.add(side.scale(Motes.rnd(WinterSpells.Avalanche.HALF))).subtract(to.scale(1 + Motes.R.nextDouble())); Left l = new Left(); l.at = down(c.x, c.y, c.z); l.born = age; l.size = 0.35 + Motes.R.nextDouble() * 0.5; l.turn = Motes.R.nextInt(90); left.add(l); }
            } else if (kind == Act.END && !over) { over = true; ended = age; for (int i = 0; i < 46; i++) { Vec3d c = q.add(side.scale(Motes.rnd(2.8))); mote(i % 2 == 0 ? Motes.CUBE : Motes.FLAT, Paint.DUST, c.addVector(0, 0.4 + Motes.R.nextDouble(), 0)).color(SNOW, 0xD2E8F8).shaded(9).size(i % 2 == 0 ? 0.1 : 0.5, i % 2 == 0 ? 0.06 : 1).alpha(i % 2 == 0 ? 1 : 0.45).speed(to.scale(0.2 + Motes.R.nextDouble() * 0.2)).speedUp(0.1).spread(0.05).fall(i % 2 == 0 ? 0.03 : 0.003, true).drag(0.92).spin(14).live(20, 18); } }
        }
        @Override boolean tick() {
            if (!over) {
                for (int i = 0; i < 12; i++) { Vec3d c = q.add(side.scale(Motes.rnd(2.9))).add(to.scale(Motes.rnd(0.6))); mote(i % 3 == 0 ? Motes.CUBE : Motes.FLAT, i % 3 == 1 ? Paint.FLAKE : Paint.DUST, c.addVector(0, 0.3 + Motes.R.nextDouble() * 1.7, 0)).color(SNOW, 0xD2E8F8).shaded(9).size(i % 3 == 0 ? 0.08 : i % 3 == 1 ? 0.14 : 0.45, i % 3 == 2 ? 0.95 : 0.06).alpha(i % 3 == 2 ? 0.42 : 1).speed(to.scale(0.3 + Motes.R.nextDouble() * 0.4)).speedUp(0.12).spread(0.05).fall(i % 3 == 0 ? 0.035 : 0.008, true).drag(0.92).spin(18).live(14, 14); }
                StaffClient.it.shake(q, 0.5);
            }
            for (Iterator<Left> i = left.iterator(); i.hasNext(); ) { if (age - i.next().born > 80) { i.remove(); } }
            return !over && age < 60 || !left.isEmpty();
        }
        @Override void draw(Paint p) {
            double a = age + p.t;
            TextureAtlasSprite snow = p.block("snow"), ice = p.block("ice_packed");
            for (Left l : left) { double b = a - l.born, k = Math.min(clamp(b / 3), clamp((80 - b) / 30)) * l.size; p.skin(snow, 0, 0, 12, 12); p.box(Paint.BLOCKS, Frame.at(l.at).turn(l.turn, 1), -k, -0.05, -k, k, 0.05 + 0.16 * k, k, 0xFFFFFF, 1, p.light(l.at.addVector(0, 0.4, 0))); }
            if (over && a - ended > 4) { return; }
            Vec3d c = over ? q : mix(was, q, p.t);
            double grow = Math.min(1, 0.35 + a / 7) * (over ? 1 - (a - ended) / 4 : 1);
            // A roller of snow, block upon block.
            for (int i = 0; i < 44; i++) {
                double x = noise(i * 3, -1, 1) * WinterSpells.Avalanche.HALF, u = i * 2.4 - a * 0.42, r = (0.45 + 0.75 * noise(i * 5)) * grow * (1.15 - 0.35 * Math.abs(x) / 2.8), s = (0.26 + 0.3 * noise(i * 7)) * grow;
                Vec3d o = c.add(side.scale(x)).add(to.scale(Math.cos(u) * r * 0.9)).addVector(0, 0.75 * grow + Math.sin(u) * r, 0);
                boolean hard = i % 6 == 0;
                p.skin(hard ? ice : snow, 0, 0, 10, 10); p.cube(Paint.BLOCKS, Frame.toward(o, to).turn(a * 22 + i * 37, 0).turn(i * 23, 2), s * (hard ? 0.7 : 1), 0xFFFFFF, 1, light(p, o, 6));
            }
        }
    }

    static final class Crown extends Play {
        private static final class Spike { Vec3d foot, d; double r, len, roll; int late; int tint; }
        private final List<Spike> all = new ArrayList<Spike>();
        private final Mark mark = new Mark(w, "frost", at.x, at.y, at.z, WinterSpells.Crown.RINGS[0] * 1.15);
        private static final int STAYS = 46;
        Crown(int id, Entity by, PacketBuffer b) {
            super(id, Spell.CROWN, by, b);
            for (int k = 0; k < 3; k++) { double r = WinterSpells.Crown.RINGS[k]; int n = (int) (6.283 * r / 0.62); for (int i = 0; i < n; i++) { double u = i * 6.283 / n + Motes.rnd(0.05); boolean big = i % 3 == 0; spike(r + (big ? 0 : 0.25), u, 0.30 + 0.1 * k, (big ? 2.1 : 1.15) * (0.85 + 0.3 * Motes.R.nextDouble()), big ? 0.17 : 0.11, k * num); } }
            for (int i = 0; i < 16; i++) { double r = Math.sqrt(i / 16.0) * 1.3; spike(r, i * 2.4, -r * 0.3, 3.5 - r * 1.3, 0.24 - r * 0.07, 3 * num); }
        }
        private void spike(double r, double u, double lean, double len, double wide, int late) { Spike s = new Spike(); s.foot = down(at.x + Math.cos(u) * r, at.y, at.z + Math.sin(u) * r).addVector(0, -0.2, 0); s.d = new Vec3d(-Math.cos(u) * lean + Motes.rnd(0.1), 1, -Math.sin(u) * lean + Motes.rnd(0.1)); s.len = len; s.r = wide; s.roll = Motes.R.nextInt(90); s.late = late; s.tint = Motes.mix(0xFFFFFF, 0xBFE2FF, Motes.R.nextDouble()); all.add(s); }
        @Override boolean tick() {
            if (age % num == 0 && age / num < 4) { int k = age / num; for (Spike s : all) { if (s.late == age && Motes.R.nextInt(2) == 0) { shards(s.foot.addVector(0, 0.3, 0), 2, SNOW, ICE, 0.05, 0.2, 0.12); mote(Motes.FLAT, Paint.DUST, s.foot.addVector(0, 0.3, 0)).color(SNOW, -1).shaded(9).size(0.3, 0.7).alpha(0.4).speed(0, 0.05, 0).spin(3).live(12, 10); } } StaffClient.it.shake(at, k == 3 ? 1.5 : 0.5); if (k == 3) { twinkles(at.addVector(0, 1.5, 0), 50, Paint.FLAKE, 0xFFFFFF, ICE, 0.2, 3, 0.05); StaffClient.it.flash(at.addVector(0, 1.5, 0), 2); } }
            int end = 3 * num + STAYS;
            if (age == end) { for (Spike s : all) { for (int i = 0; i < 2; i++) { mote(Motes.SHARD, 0, s.foot.add(s.d.normalize().scale(s.len * Motes.R.nextDouble()))).color(SNOW, ICE).size(0.07, -1).spread(0.06).speedUp(0.05).fall(0.035, true).spin(26).live(18, 18); } } play(at, SoundEvents.BLOCK_GLASS_BREAK, 1.5, 0.8); }
            return age < end + 24;
        }
        @Override void draw(Paint p) {
            double a = age + p.t, end = 3 * num + STAYS;
            TextureAtlasSprite ice = p.block("ice_packed");
            int l = light(p, at.addVector(0, 1, 0), 10);
            p.mark(mark, (float) Math.min(clamp(a / 10), clamp((end + 22 - a) / 20)), 0.9F, l);
            for (Spike s : all) { double k = back((a - s.late) / 4) * (1 - soft((a - end) / 3)); if (k > 0.02) { Dark.Lance.spike(p, ice, Frame.along(s.foot, s.d, s.roll), s.r * Math.min(1, k * 1.3), s.len * k, s.tint, l); } }
            for (int k = 0; k < 3; k++) { double b = (a - k * num) / 6; if (b > 0 && b < 1) { shock(p, at, WinterSpells.Crown.RINGS[k] * (1.1 - 0.35 * b), SNOW, 1 - b); } }
        }
    }

    static final class Zero extends Play {
        private static final class Spike { Vec3d foot, d; double r, len, roll, far; }
        private final List<Spike> all = new ArrayList<Spike>();
        private final Mark frost = new Mark(w, "frost", at.x, at.y, at.z, WinterSpells.Zero.R * 1.05), sigil = new Mark(w, "sigil", at.x, at.y, at.z, WinterSpells.Zero.R * 0.8);
        private boolean broke;
        Zero(int id, Entity by, PacketBuffer b) {
            super(id, Spell.ZERO, by, b);
            sigil.tint = 0xDDF2FF;
            for (int i = 0; i < 60; i++) { double k = Math.sqrt((i + 3.0) / 63), u = i * 2.39996, r = k * WinterSpells.Zero.R; Spike s = new Spike(); s.foot = down(at.x + Math.cos(u) * r, at.y, at.z + Math.sin(u) * r).addVector(0, -0.15, 0); s.d = new Vec3d(Math.cos(u) * 0.4 + Motes.rnd(0.3), 1, Math.sin(u) * 0.4 + Motes.rnd(0.3)); s.len = 0.6 + Motes.R.nextDouble() * 1.1 + 0.8 * k * Motes.R.nextDouble(); s.r = 0.07 + 0.08 * Motes.R.nextDouble(); s.roll = Motes.R.nextInt(90); s.far = r; if (r > 2.2) { all.add(s); } }
            // Snow that hangs in the air and does not fall any more.
            for (int i = 0; i < 130; i++) { double u = Motes.R.nextDouble() * 6.283, r = Math.sqrt(Motes.R.nextDouble()) * WinterSpells.Zero.R; mote(Motes.FLAT, i % 3 == 0 ? Paint.FLAKE : Paint.SPECK, at.addVector(Math.cos(u) * r, 0.2 + Motes.R.nextDouble() * 4.5, Math.sin(u) * r)).color(0xFFFFFF, 0xCFEAFF).size(0.1 + 0.1 * Motes.R.nextDouble(), -1).live(num - 4, 6); }
            StaffClient.it.shake(at, 0.8); StaffClient.it.flash(at.addVector(0, 1, 0), 3);
        }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) {
            if (kind == Act.END) { broke = true; StaffClient.it.shake(at, 2.6); StaffClient.it.flash(at.addVector(0, 1.5, 0), 5); for (Spike s : all) { shards(s.foot.addVector(0, s.len * 0.5, 0), 4, SNOW, ICE, 0.08, 0.4, 0.22); } dust(at, 40, 0xEAF6FF, 0.6, 1.5, 0.6); }
            else if (kind == Act.HIT && e != null) { Glaze.off(e); shards(mid(e, 1), 40, SNOW, ICE, 0.09, e.width * 0.7, 0.24); twinkles(mid(e, 1), 8, Paint.STAR, 0xFFFFFF, ICE, 0.35, 0.8, 0); }
        }
        @Override boolean tick() {
            if (age < 16) { double r = Math.min(WinterSpells.Zero.R, 1.5 + age * 0.75); for (Entity e : w.getEntitiesWithinAABBExcludingEntity(by, new net.minecraft.util.math.AxisAlignedBB(at.x, at.y, at.z, at.x, at.y + 2, at.z).grow(r, 1, r))) { if (e instanceof net.minecraft.entity.EntityLivingBase && !on.contains(e) && e.motionX * e.motionX < 1 && age > 1 && Math.hypot(e.posX - at.x, e.posZ - at.z) < r && ((net.minecraft.entity.EntityLivingBase) e).isPotionActive(net.minecraft.init.MobEffects.SLOWNESS)) { on.add(e); Glaze.on(e, Glaze.ICE, num - age + 2); } } }
            for (int i = 0; i < 14 && age < 14; i++) { double u = Motes.R.nextDouble() * 6.283, r = 1.5 + age * 0.75; mote(Motes.FLAT, Paint.DUST, at.addVector(Math.cos(u) * r, 0.3, Math.sin(u) * r)).color(SNOW, -1).shaded(9).size(0.4, 0.9).alpha(0.4).speed(Math.cos(u) * 0.12, 0.05, Math.sin(u) * 0.12).drag(0.9).spin(3).live(14, 10); }
            return age < num + 26;
        }
        @Override void draw(Paint p) {
            double a = age + p.t, gone = clamp((a - num) / 22);
            int l = light(p, at.addVector(0, 1, 0), 11);
            TextureAtlasSprite ice = p.block("ice_packed");
            p.mark(frost, (float) (clamp(a / 13) * (1 - gone)), 0.95F, l);
            sigil.turn = 0; p.mark(sigil, (float) (clamp(a / 13) * (1 - gone * 2)), 0.9F, Paint.FULL);
            if (!broke) { for (Spike s : all) { double k = back((a - s.far * 1.33) / 4); if (k > 0.02) { Dark.Lance.spike(p, ice, Frame.along(s.foot, s.d, s.roll), s.r * Math.min(1, k * 1.3), s.len * k, 0xEAF7FF, l); } } }
            if (a < 16) { double r = 1.5 + a * 0.75; shock(p, at, r * 1.05, 0xFFFFFF, 1 - a / 18); p.skin(Paint.FADE); for (int i = 0; i < 30; i++) { double u = i * 0.20944, v = u + 0.20944; Vec3d q = at.addVector(Math.cos(u) * r, 0.02, Math.sin(u) * r), o = at.addVector(Math.cos(v) * r, 0.02, Math.sin(v) * r); p.quad(Paint.INK, q, o, o.addVector(0, 2.2, 0), q.addVector(0, 2.2, 0), 0xFFFFFF, ICE, (float) (0.6 * (1 - a / 18)), 0, Paint.FULL); } }
            // Just before the end cracks of light run through everything.
            if (a > num - 16 && !broke) { double k = (a - num + 16) / 16; for (int i = 0; i < 11; i++) { double u = i * 0.5712 + noise(id + i); Vec3d q = at.addVector(0, 0.12, 0), o = down(at.x + Math.cos(u) * WinterSpells.Zero.R * k, at.y, at.z + Math.sin(u) * WinterSpells.Zero.R * k).addVector(0, 0.12, 0); Bolt.draw(p, Bolt.way(q, o, id + i * 7, 1.1), 0.02 + 0.03 * k, 0xFFFFFF, ICE, 1); } }
            if (broke && a - num < 14) { double k = clamp((a - num) / 14); for (int i = 0; i < 2; i++) { shock(p, at.addVector(0, 0.3 + i, 0), 1 + out(k) * 13, i == 0 ? 0xFFFFFF : ICE, 1 - k); } }
        }
    }
}
