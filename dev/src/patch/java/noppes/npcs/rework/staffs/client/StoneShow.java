package noppes.npcs.rework.staffs.client;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.block.BlockStoneBrick;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import noppes.npcs.rework.staffs.Act;
import noppes.npcs.rework.staffs.Spell;
import noppes.npcs.rework.staffs.StoneSpells;

/** M44: what stone does when it is asked. */
final class StoneShow {
    private StoneShow() { }
    private static final int DUST = 0xC4BCB0;

    static final class Skip extends Play.Flight {
        private final IBlockState stuff;
        Skip(int id, Entity by, PacketBuffer b) { super(id, Spell.SKIP, by, b); fall = 0.05; IBlockState s = stuff(by == null ? at : by.getPositionVector()); stuff = s.getMaterial() == Material.GROUND || s.getMaterial() == Material.SAND ? Blocks.COBBLESTONE.getDefaultState() : s; }
        @Override void hit(Shot s, Vec3d q, Entity e, boolean over) {
            dust(q, 9, DUST, 0.14, 0.15, 0.13);
            chips(q, over ? 16 : 6, 0.15, 0.1, 0.16);
            if (e != null) { sparks(q, 8, 0xFFF0C0, 0x8A7A68, 0.03, 0.12, 0.04); }
        }
        @Override void draw(Paint p, Shot s, Vec3d q, Vec3d n, double a) {
            Frame f = Frame.toward(q, new Vec3d(n.x, 0, n.z)).turn(n.y * -25, 0).turn(12, 2).turn(a * 47, 1);
            p.model(stuff, f.size(0.5, 0.17, 0.5), new BlockPos(q), p.light(q), 1);
            trail(p, s, q, 0.16, 0xF4F0E8, 0xA98FC0, 0.4);
        }
    }

    static final class Fangs extends Play {
        private static final class Fang { Vec3d at, d; int born; double size; int seed; }
        private final List<Fang> all = new ArrayList<Fang>();
        Fangs(int id, Entity by, PacketBuffer b) { super(id, Spell.FANGS, by, b); }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) {
            if (kind != Act.MOVE) { return; }
            Vec3d s = new Vec3d(-v.z, 0, v.x);
            for (int i = -1; i <= 1; i++) { Fang f = new Fang(); f.at = down(q.x + s.x * i * 0.55 - v.x * Math.abs(i) * 0.3, q.y, q.z + s.z * i * 0.55 - v.z * Math.abs(i) * 0.3); f.d = new Vec3d(v.x * 0.45 + s.x * i * 0.22 + Motes.rnd(0.08), 1, v.z * 0.45 + s.z * i * 0.22 + Motes.rnd(0.08)); f.born = age + Math.abs(i); f.size = (i == 0 ? 1.7 : 1.05) * (0.9 + 0.25 * Motes.R.nextDouble()) * (1 + n * 0.03); f.seed = Motes.R.nextInt(99); all.add(f); }
            chips(q, 9, 0.5, 0.12, 0.24);
            if (n % 2 == 0) { dust(q, 6, DUST, 0.2, 0.4, 0.12); }
        }
        @Override boolean tick() { return age < 44; }
        @Override void draw(Paint p) {
            double a = age + p.t;
            TextureAtlasSprite t = p.block("stone"), m = p.block("cobblestone_mossy");
            for (Fang f : all) {
                double k = back((a - f.born) / 3.2) * (1 - soft((a - f.born - 16) / 9));
                if (k <= 0.02) { continue; }
                int l = p.light(f.at.addVector(0, 0.7, 0));
                Frame g = Frame.along(f.at.addVector(0, -0.3, 0), f.d, f.seed * 11);
                double r = 0.24 * f.size, h = f.size * 1.25 * k;
                p.skin(m, 0, 0, 10, 10); p.bar(Paint.BLOCKS, g, -r, -r, r, r, -r * 0.8, -r * 0.8, r * 0.8, r * 0.8, 0, h * 0.35, 0xFFFFFF, 1, l, false, false);
                p.skin(t, 0, 0, 9, 14); p.bar(Paint.BLOCKS, g, -r * 0.8, -r * 0.8, r * 0.8, r * 0.8, -r * 0.5, -r * 0.5, r * 0.5, r * 0.5, h * 0.35, h * 0.7, 0xF2F0F4, 1, l, false, false);
                p.skin(t, 4, 2, 9, 9); p.bar(Paint.BLOCKS, g, -r * 0.5, -r * 0.5, r * 0.5, r * 0.5, -0.01, -0.01, 0.01, 0.01, h * 0.7, h, 0xFFFFFF, 1, Paint.lift(l, 8), false, false);
            }
        }
    }

    static final class Bastion extends Play {
        private static final class Stone { int u, row; double dy, late; IBlockState s; }
        private static final class Ring { Vec3d at; int born; }
        private final List<Stone> all = new ArrayList<Stone>();
        private final List<Ring> rings = new ArrayList<Ring>();
        private final Rubble rubble = new Rubble();
        private Quake quake;
        private int fell = -1;
        private final Vec3d side;
        Bastion(int id, Entity by, PacketBuffer b) {
            super(id, Spell.BASTION, by, b);
            side = new Vec3d(-to.z, 0, to.x);
            for (int u = -4; u <= 4; u++) {
                Vec3d q = foot(u);
                double g = top(q.x, at.y, q.z);
                for (int row = 0; row < (u % 2 == 0 ? 3 : 2); row++) { Stone s = new Stone(); s.u = u; s.row = row; s.dy = Math.max(-2, Math.min(1.2, g - at.y)) - 0.5; s.late = Math.abs(u) * 0.6 + row * 0.5; int k = Motes.R.nextInt(7); s.s = Blocks.STONEBRICK.getDefaultState().withProperty(BlockStoneBrick.VARIANT, k == 0 ? BlockStoneBrick.EnumType.CRACKED : k < 3 ? BlockStoneBrick.EnumType.MOSSY : k == 3 && row == 1 ? BlockStoneBrick.EnumType.CHISELED : BlockStoneBrick.EnumType.DEFAULT); all.add(s); }
                chips(q, 5, 0.4, 0.1, 0.22);
            }
            StaffClient.it.shake(at, 0.6);
        }
        private Vec3d foot(double u) { return at.add(side.scale(u)).subtract(to.scale(u * u * 0.07)); }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) {
            if (kind == Act.END) { fell = 0; }
            else if (kind == Act.HIT) { Ring r = new Ring(); r.at = q; r.born = age; rings.add(r); chips(q, 0, 0, 0, 0); sparks(q, 9, 0xFFF4D0, 0x8A8078, 0.03, 0.1, 0.05); puff(q, 2, DUST, 0.12, 0.1); }
        }
        @Override boolean tick() {
            if (fell >= 0) {
                fell++;
                if (fell == StoneSpells.Bastion.FALLS) {
                    for (Stone s : all) { Vec3d q = at.add(side.scale(s.u)).add(to.scale(0.5 + s.row)).addVector(0, 0.5 + s.dy, 0); if (Motes.R.nextInt(3) > 0) { rubble.add(q, new Vec3d(Motes.rnd(0.1) + to.x * 0.06, 0.12 + Motes.R.nextDouble() * 0.22, Motes.rnd(0.1) + to.z * 0.06), 0.2 + Motes.R.nextDouble() * 0.22, s.s, 30 + Motes.R.nextInt(24)); } if (s.row % 2 == 0) { puff(q, 1, DUST, 0.5, 0.4); } }
                    Vec3d m = at.add(to.scale(2));
                    quake = new Quake(w, down(m.x, m.y, m.z), 5, 0.7);
                    dust(m, 26, DUST, 0.45, 2.4, 0.34);
                    StaffClient.it.shake(m, 1.4);
                }
                rubble.tick(w);
                return fell < 60;
            }
            return age < num + 20;
        }
        @Override void draw(Paint p) {
            double a = age + p.t, t = fell < 0 ? 0 : Math.min(1, (fell - 1 + p.t) / StoneSpells.Bastion.FALLS), tilt = t * t * 88;
            if (fell < StoneSpells.Bastion.FALLS) {
                Frame b = Frame.toward(at, to);
                for (Stone s : all) {
                    double k = back((a - s.late) / 5);
                    if (k <= 0.02) { continue; }
                    // Seen from behind the wall its left is where X grows.
                    Frame f = b.copy().move(0, s.dy * (1 - t), 0).turn(tilt, 0).move(-s.u, s.row + 0.5 - (1 - k) * 3.4, -s.u * s.u * 0.07).turn(-s.u * 8, 1);
                    p.model(s.s, f.size(0.995), new BlockPos(at), p.light(f.x, f.y + 0.2, f.z), 1);
                }
            }
            for (Ring r : rings) { double k = (a - r.born) / 9; if (k < 1) { p.skin(Paint.RING); p.plate(Paint.INK, Frame.along(r.at.add(to.scale(0.45)), to, 0), 0.15 + out(k) * 0.7, 0xE8DDF6, (float) (1 - k), Paint.FULL); } }
            if (quake != null) { quake.draw(p, fell - StoneSpells.Bastion.FALLS + p.t); }
            rubble.draw(p);
        }
    }

    static final class Fault extends Play {
        private static final int N = 38;
        private final double[] ground = new double[N], wide = new double[N], off = new double[N];
        private final IBlockState[] stuff = new IBlockState[N];
        private final double step = StoneSpells.Fault.LONG / N;
        private final Vec3d side;
        Fault(int id, Entity by, PacketBuffer b) {
            super(id, Spell.FAULT, by, b);
            side = new Vec3d(-to.z, 0, to.x);
            double g = at.y;
            for (int i = 0; i < N; i++) { double f = (i + 0.5) * step; off[i] = Math.sin(i * 0.55) * 0.28 + noise(i * 17 + id, -0.16, 0.16); Vec3d q = at.add(to.scale(f)); g = top(q.x, g, q.z); ground[i] = g; double t = f / StoneSpells.Fault.LONG; wide[i] = StoneSpells.Fault.WIDE * (0.75 + 0.35 * noise(i * 7 + id)) * Math.min(1, Math.min(t * 5 + 0.25, (1 - t) * 4)); IBlockState s = w.getBlockState(new BlockPos(q.x, g - 0.05, q.z)); stuff[i] = s.isFullCube() && s.getMaterial() != Material.AIR ? s : Blocks.DIRT.getDefaultState(); }
            StaffClient.it.shake(at, 1.2);
        }
        private Vec3d q(int i) { return at.add(to.scale((i + 0.5) * step)).add(side.scale(off[i])); }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) { if (kind == Act.HIT) { sparks(q, 14, 0xFFE08A, 0xE0400A, 0.05, 0.12, 0.14); } }
        private double open(int i, double a) { double o = out((a - i * step / 2.1) / 5), c = soft((a - num + 1) / 3); return o * (1 - c); }
        @Override boolean tick() {
            if (age < 10) { int i = Math.min(N - 1, (int) (age * 2.1 / step)); Vec3d q = q(i); q = new Vec3d(q.x, ground[i], q.z); chips(q, 14, 1, 0.16, 0.34); dust(q, 5, DUST, 0.3, 0.8, 0.16); }
            if (age > 5 && age < num) { for (int k = 0; k < 4; k++) { int i = Motes.R.nextInt(N); Vec3d q = q(i); mote(k % 2 == 0 ? Motes.CUBE : Motes.FLAT, Paint.SPARK, new Vec3d(q.x + Motes.rnd(0.3), ground[i] + 0.05, q.z + Motes.rnd(0.3))).color(0xFFE27A, 0xC8300A).size(0.05, 0.015).speed(Motes.rnd(0.02), 0.07 + Motes.R.nextDouble() * 0.09, Motes.rnd(0.02)).drag(0.96).spin(12).live(14, 14); } if (age % 4 == 0) { int i = Motes.R.nextInt(N); Vec3d q = q(i); puff(new Vec3d(q.x, ground[i] + 0.4, q.z), 1, 0x4A3A34, 0.3, 0.2); } }
            if (age == num) { StaffClient.it.shake(q(N / 2), 1.5); for (int i = 0; i < N; i += 2) { Vec3d q = q(i); q = new Vec3d(q.x, ground[i], q.z); chips(q, 7, 0.4, 0.18, 0.42); dust(q, 3, DUST, 0.3, 0.3, 0.2); } }
            return age < num + 26;
        }
        @Override void draw(Paint p) {
            double a = age + p.t;
            TextureAtlasSprite lava = p.block("lava_still");
            for (int i = 0; i < N; i++) {
                double o = open(i, a);
                if (o <= 0.02) { continue; }
                Vec3d q = q(i);
                double w0 = wide[i] * o, y = ground[i];
                Frame f = Frame.toward(new Vec3d(q.x, y, q.z), to);
                int j = Math.min(N - 1, i + 1);
                double w1 = wide[j] * open(j, a);
                Vec3d n = q(j), l0 = new Vec3d(q.x, y + 0.035, q.z).add(side.scale(-w0 * 0.72)), r0 = new Vec3d(q.x, y + 0.035, q.z).add(side.scale(w0 * 0.72)), l1 = new Vec3d(n.x, ground[j] + 0.035, n.z).add(side.scale(-w1 * 0.72)), r1 = new Vec3d(n.x, ground[j] + 0.035, n.z).add(side.scale(w1 * 0.72)), up = new Vec3d(0, 0.02, 0);
                p.skin(Paint.WHITE); p.quad(Paint.BODY, l0, r0, r1, l1, 0x160B0A, 1, Paint.FULL);
                double k = 0.52 + 0.08 * Math.sin(a * 0.3 + i);
                p.skin(lava, i % 3 * 4, 0, i % 3 * 4 + 4, 4); p.quad(Paint.BLOCKS, mix(l0, r0, 0.5 - k / 2).add(up), mix(l0, r0, 0.5 + k / 2).add(up), mix(l1, r1, 0.5 + k / 2).add(up), mix(l1, r1, 0.5 - k / 2).add(up), 0xFFFFFF, 1, Paint.FULL);
                p.skin(Paint.FADE); double h = (1.0 + 0.5 * Math.sin(a * 0.25 + i * 1.3)) * o; Vec3d c0 = mix(l0, r0, 0.5), c1 = mix(l1, r1, 0.5); p.quad(Paint.GLOW, c0, c1, c1.addVector(0, h, 0), c0.addVector(0, h, 0), 0xFF7A1A, 0xFF4A0A, 0.75F, 0.1F, Paint.FULL);
                // Its lips are lifted off, piece by piece.
                if (i % 2 == 0) {
                    BlockPos t = new BlockPos(q.x, y, q.z);
                    for (int s = -1; s <= 1; s += 2) { double u = 0.72 * w0 + 0.32, r = noise(i * 5 + s); Frame g = f.copy().move(-s * u, 0.02 + 0.12 * o * r, 0).turn(s * (26 + 16 * r) * o, 2).turn(r * 30 - 15, 1); p.model(stuff[i], g.move(0, -0.12, 0).size(0.62 + 0.2 * r, 0.42, step * 2.2), t, p.light(q.x, y + 0.6, q.z), 1); }
                }
            }
        }
    }

    /** An island of the land it fell on, upside down, with a tree on it. */
    static final class Mountain extends Play {
        private static final class Cube { double x, y, z; IBlockState s; }
        private final List<Cube> cubes = new ArrayList<Cube>();
        private final Rubble rubble = new Rubble();
        private Quake quake;
        private int since = -1;
        private Vec3d drift;
        /** It comes slanting from behind them, so that he sees it on its way. */
        private static final double FAR = 1.3;
        Mountain(int id, Entity by, PacketBuffer b) {
            super(id, Spell.MOUNTAIN, by, b);
            IBlockState[] s = Earth.states(new int[] {(int) to.x, (int) to.y, (int) to.z});
            IBlockState rock = s[2].getMaterial() == Material.GROUND || s[2].getMaterial() == Material.SAND ? Blocks.STONE.getDefaultState() : s[2];
            Set<BlockPos> in = new HashSet<BlockPos>();
            for (int y = 0; y < 7; y++) { double r = 0.8 + y * 0.62 + (y == 6 ? 0.2 : 0); for (int x = -5; x <= 5; x++) { for (int z = -5; z <= 5; z++) { if (Math.sqrt(x * x + z * z) + noise(x * 13 + z * 71 + y / 2 * 7) * 1.1 - 0.4 < r) { in.add(new BlockPos(x, y, z)); } } } }
            for (BlockPos q : in) {
                boolean deep = in.contains(q.up()) && in.contains(q.down()) && in.contains(q.east()) && in.contains(q.west()) && in.contains(q.north()) && in.contains(q.south());
                if (deep) { continue; }
                double n = noise(q.getX() * 31 + q.getY() * 17 + q.getZ() * 7);
                cube(q.getX(), q.getY(), q.getZ(), !in.contains(q.up()) && q.getY() > 3 ? s[0] : q.getY() > 4 ? s[1] : n < 0.06 ? Blocks.IRON_ORE.getDefaultState() : n > 0.96 ? Blocks.GOLD_ORE.getDefaultState() : n > 0.7 ? Blocks.COBBLESTONE.getDefaultState() : rock);
            }
            for (int y = 7; y < 10; y++) { cube(1, y, 0, Blocks.LOG.getDefaultState()); }
            for (int x = -1; x <= 3; x++) { for (int z = -2; z <= 2; z++) { for (int y = 9; y < 12; y++) { int d = Math.abs(x - 1) + Math.abs(z); if (d < (y == 9 ? 3 : y == 10 ? 3 : 2) && (d > 0 || y > 9)) { cube(x, y, z, Blocks.LEAVES.getDefaultState()); } } } }
            drift = by == null ? new Vec3d(1, 0, 0) : new Vec3d(at.x - by.posX, 0, at.z - by.posZ).normalize();
        }
        private void cube(int x, int y, int z, IBlockState s) { Cube c = new Cube(); c.x = x; c.y = y; c.z = z; c.s = s; cubes.add(c); }
        private Vec3d place(double a) { double k = clamp(a / num), h = 46 * (1 - k * k); return at.addVector(drift.x * h * FAR, h - 1.2, drift.z * h * FAR); }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) {
            if (kind != Act.END || since >= 0) { return; }
            since = 0;
            quake = new Quake(w, at, 9, 1.25);
            for (Cube c : cubes) { if (Motes.R.nextInt(5) < 2) { Vec3d o = new Vec3d(c.x, c.y * 0.6, c.z), d = o.normalize(); rubble.add(at.add(o).addVector(0, 0.6, 0), new Vec3d(d.x * (0.12 + Motes.R.nextDouble() * 0.3), 0.25 + Motes.R.nextDouble() * 0.5, d.z * (0.12 + Motes.R.nextDouble() * 0.3)), 0.22 + Motes.R.nextDouble() * 0.27, c.s, 50 + Motes.R.nextInt(44)); } }
            chips(at, 90, 2.4, 0.4, 0.6);
            dust(at, 40, DUST, 0.7, 2, 0.62); dust(at.addVector(0, 0.6, 0), 24, DUST, 0.6, 1.4, 0.36);
            for (int i = 0; i < 26; i++) { mote(Motes.FLAT, Paint.DUST, at.addVector(Motes.rnd(1.6), Motes.R.nextDouble() * 2, Motes.rnd(1.6))).color(0xA89C90, -1).shaded(0).size(0.8, 2.1).alpha(0.4).speed(Motes.rnd(0.06), 0.12 + Motes.R.nextDouble() * 0.2, Motes.rnd(0.06)).drag(0.93).spin(3).live(34, 26); }
            sparks(at.addVector(0, 1, 0), 50, 0xFFE08A, 0xD8400A, 0.08, 0.4, 0.2);
            StaffClient.it.shake(at, 3.2);
        }
        @Override boolean tick() {
            if (since >= 0) { since++; return rubble.tick(w) || since < 40; }
            Vec3d q = place(age);
            for (int i = 0; i < 8; i++) { double u = Motes.R.nextDouble() * 6.283, r = Motes.R.nextDouble() * 3; mote(i % 2 == 0 ? Motes.FLAT : Motes.CUBE, i % 4 == 0 ? Paint.DUST : Paint.SPARK, q.addVector(Math.cos(u) * r, r * 1.2 - 0.3, Math.sin(u) * r)).color(i % 4 == 0 ? 0x5A4A42 : 0xFFD06A, i % 4 == 0 ? 0x2A2422 : 0xD8380A).size(i % 4 == 0 ? 0.6 : 0.16, i % 4 == 0 ? 1 : 0.04).alpha(i % 4 == 0 ? 0.5 : 1).speed(drift.scale(0.1)).speedUp(0.3).spread(0.05).drag(0.95).spin(9).live(18, 16); }
            StaffClient.it.shake(at, 0.15 + 0.6 * age / num);
            return age < num + 20;
        }
        @Override void draw(Paint p) {
            double a = age + p.t;
            if (since < 0) {
                double k = clamp(a / num);
                Vec3d q = place(a);
                shadow(p, at, 2 + 5 * k, 0.25 + 0.5 * k);
                Frame b = Frame.at(q).turn(20 + a * 1.4, 1).turn(9 * (1 - k), 0);
                BlockPos t = new BlockPos(at);
                for (Cube c : cubes) { Frame f = b.copy().move(c.x, c.y + 0.5, c.z); p.model(c.s, f, t, Paint.lift(p.light(f.x, f.y, f.z), 9), 1); }
                // Fire before it: it has come a long way.
                p.skin(Paint.WHITE); p.relief = 0;
                for (int i = 0; i < 3; i++) { double r = 1 + i * 1.15, h = 0.4 + i * 1.5 + 0.2 * Math.sin(a * 1.7 + i); p.bar(Paint.INK, Frame.at(q).turn(a * 9 + i * 30, 1), -0.2, -0.2, 0.2, 0.2, -r, -r, r, r, -1.3 + i * 0.3, h, i == 0 ? 0xFFF0B0 : i == 1 ? 0xFFA02E : 0xE0440E, 0.34F - i * 0.08F, Paint.FULL, true, false); }
                p.relief = 1;
                p.skin(Paint.BEAM); for (int i = 0; i < 6; i++) { double u = i * 1.047 + a * 0.1; Vec3d o = q.addVector(Math.cos(u) * 3, 3, Math.sin(u) * 3); p.band(Paint.INK, o, o.add(drift.scale(9)).addVector(0, 8, 0), 0.8, 0.1, 0xFFB03A, 0x8A2A10, 0.5F, 0, Paint.FULL); }
                glow(p, q.addVector(0, 0.5, 0), 7, 0xFF7A1A, 0.8);
                return;
            }
            double s = since + p.t;
            quake.draw(p, s);
            rubble.draw(p);
            for (int i = 0; i < 3; i++) { double k = clamp((s - i * 3) / 14); if (k > 0) { shock(p, at.addVector(0, i * 0.12, 0), 1 + out(k) * (11 - i * 2), i == 0 ? 0xFFF0D0 : 0xE8D8C0, 0.9 * (1 - k)); } }
            if (s < 8) { glow(p, at.addVector(0, 1.5, 0), 12 - s, 0xFFB060, 1 - s / 8); }
        }
    }
}
