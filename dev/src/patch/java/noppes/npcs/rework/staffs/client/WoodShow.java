package noppes.npcs.rework.staffs.client;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.block.BlockLog;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.biome.BiomeColorHelper;
import noppes.npcs.rework.staffs.Act;
import noppes.npcs.rework.staffs.Spell;
import noppes.npcs.rework.staffs.WoodSpells;

/** M44: thorns, hornets, a flower, a fist and a tree. */
final class WoodShow {
    private WoodShow() { }
    private static final int LEAF = 0x7FD04A;

    static final class Splinters extends Play.Flight {
        Splinters(int id, Entity by, PacketBuffer b) { super(id, Spell.SPLINTERS, by, b); fall = 0.012; stays = 16; wait = 8; }
        @Override void hit(Shot s, Vec3d q, Entity e, boolean over) { for (int i = 0; i < 5; i++) { mote(Motes.CUBE, 0, q).skin(w == null ? null : mc.getTextureMapBlocks().getAtlasSprite("minecraft:blocks/log_oak")).size(0.03, -1).speed(s.v.scale(-0.05)).spread(0.05).fall(0.03, true).spin(30).live(10, 10); } }
        @Override void flies(Shot s) { if (s.age % 2 == 0) { mote(Motes.FLAT, Paint.LEAF, s.at).color(LEAF, -1).shaded(6).size(0.07, 0.04).spread(0.02).drag(0.9).fall(0.004, true).spin(14).live(14, 8); } }
        @Override void draw(Paint p, Shot s, Vec3d q, Vec3d n, double a) {
            double k = s.stuck < 0 ? 1 : 1 - clamp((s.stuck + p.t - 8) / 8);
            stake(p, Frame.along(q.subtract(n.scale(s.stuck < 0 ? 0.3 : 0.38)), n, s.seed), 0.055 * k, 0.62, light(p, q, 7));
            trail(p, s, q, 0.09, 0xE8FFC8, 0x5FBF3A, 0.55);
        }
        private static void stake(Paint p, Frame f, double r, double len, int light) {
            TextureAtlasSprite log = p.block("log_oak");
            p.skin(log, 3, 0, 6, 12);
            p.bar(Paint.BLOCKS, f, -r * 0.6, -r * 0.6, r * 0.6, r * 0.6, -r, -r, r, r, 0, len * 0.45, 0xF4E6CF, 1, light, true, false);
            p.bar(Paint.BLOCKS, f, -r, -r, r, r, 0, 0, 0, 0, len * 0.45, len, 0xFFF4DC, 1, light, false, false);
            p.skin(Paint.LEAF);
            for (int i = 0; i < 2; i++) { p.plate(Paint.BODY, f.copy().move(0, 0.05, 0).turn(i * 180 + 40, 1).turn(115, 0).move(0, 0, 0.08), 0.09, LEAF, 1, light); }
        }
    }

    static final class Hornets extends Play {
        private Vec3d q, was;
        private Vec3d go;
        private Entity goal;
        private final int[] dart = new int[WoodSpells.Hornets.MANY];
        private final Entity[] prey = new Entity[dart.length];

        Hornets(int id, Entity by, PacketBuffer b) {
            super(id, Spell.HORNETS, by, b);
            q = was = go = at;
            java.util.Arrays.fill(dart, 99);
            for (int i = 0; i < 18; i++) { mote(Motes.CUBE, 0, at).color(i % 2 == 0 ? 0xC79A54 : 0x8A6530, -1).shaded(5).size(0.05, -1).speed(Motes.ball(0.13)).fall(0.035, true).spin(25).live(16, 12); }
        }
        @Override void happens(int kind, Vec3d v, Vec3d d, Entity e, int n) {
            if (kind == Act.MOVE) { go = v; goal = e; }
            else if (kind == Act.HIT && e != null) { dart[n % dart.length] = 0; prey[n % dart.length] = e; for (int i = 0; i < 6; i++) { mote(Motes.CUBE, 0, v.add(Motes.ball(0.2))).color(0xB6E04A, 0x4E7A1A).size(0.03, 0.01).speed(Motes.ball(0.05)).fall(0.02, true).live(10, 8); } }
        }
        @Override boolean tick() { was = q; q = mix(q, go, 0.42); for (int i = 0; i < dart.length; i++) { dart[i]++; } return age < num + 10; }
        @Override void draw(Paint p) {
            double a = age + p.t, gone = clamp((a - num) / 10);
            Vec3d c = mix(was, q, p.t);
            for (int i = 0; i < dart.length; i++) {
                double s = back((a - i * 0.7) / 6) * (1 - gone);
                if (s <= 0.02) { continue; }
                Vec3d o = place(c, i, a), n = place(c, i, a + 0.5).subtract(o);
                double d = dart[i] + p.t;
                if (d < 9 && prey[i] != null && !prey[i].isDead) { Vec3d m = mid(prey[i], p.t); double k = Math.sin(d / 9 * Math.PI); n = d < 4.5 ? m.subtract(o) : o.subtract(m); o = mix(o, m, k); }
                hornet(p, Frame.toward(o, new Vec3d(n.x, n.y * 0.4, n.z)).turn(Math.sin(a * 0.3 + i) * 14, 2).size(s * 1.15), a * 2.3 + i, light(p, o, 7));
            }
        }
        private static Vec3d place(Vec3d c, int i, double a) {
            double u = a * (0.21 + 0.03 * (i % 4)) * (i % 2 == 0 ? 1 : -1) + i * 2.4, r = 0.75 + 0.45 * Math.sin(a * 0.13 + i * 1.7);
            return c.addVector(Math.cos(u) * r, Math.sin(a * 0.19 + i * 2.1) * 0.55, Math.sin(u) * r);
        }
        private static void hornet(Paint p, Frame f, double a, int l) {
            p.skin(Paint.WHITE);
            int y = 0xF4B81F, k = 0x2A1A10;
            p.box(Paint.BODY, f, -0.07, -0.06, 0.04, 0.07, 0.07, 0.16, y, 1, l);
            p.box(Paint.BODY, f, -0.055, -0.05, 0.16, 0.055, 0.05, 0.24, k, 1, l);
            p.box(Paint.BODY, f, -0.062, 0.0, 0.2, -0.03, 0.035, 0.25, 0xFF5A2A, 1, Paint.FULL); p.box(Paint.BODY, f, 0.03, 0.0, 0.2, 0.062, 0.035, 0.25, 0xFF5A2A, 1, Paint.FULL);
            for (int i = 0; i < 4; i++) { double r = 0.085 - i * 0.012, z = 0.03 - i * 0.075; p.box(Paint.BODY, f, -r, -r - i * 0.012, z - 0.075, r, r - i * 0.012, z, i % 2 == 0 ? k : y, 1, l); }
            p.box(Paint.BODY, f, -0.012, -0.07, -0.36, 0.012, -0.045, -0.27, 0xF4F0E0, 1, l);
            double flap = Math.sin(a * 2.6) * 38 + 22;
            for (int i = -1; i <= 1; i += 2) { Frame g = f.copy().move(i * 0.04, 0.07, 0.05).turn(i * flap, 2).turn(i * 25, 1); p.box(Paint.INK, g, i < 0 ? -0.27 : 0, -0.004, -0.11, i < 0 ? 0 : 0.27, 0.004, 0.02, 0xE6F6FF, 0.55F, Paint.FULL); }
        }
    }

    static final class Blossom extends Play {
        private final Mark mark;
        private final List<Vec3d> buds = new ArrayList<Vec3d>();
        Blossom(int id, Entity by, PacketBuffer b) {
            super(id, Spell.BLOSSOM, by, b);
            mark = new Mark(w, "circle", at.x, at.y, at.z, WoodSpells.Blossom.R);
            mark.tint = 0xF6B8DC;
            for (int i = 0; i < 22; i++) { double u = i * 2.4, r = 1 + Math.sqrt(i / 22.0) * (WoodSpells.Blossom.R - 1.2); Vec3d q = down(at.x + Math.cos(u) * r, at.y, at.z + Math.sin(u) * r); if (Math.abs(q.y - at.y) < 2.5) { buds.add(q); } }
            chips(at, 16, 0.5, 0.1, 0.2);
        }
        private Vec3d head(double a) { return at.addVector(Math.sin(a * 0.05) * 0.12, 2.35 * out(a / 14) + 0.05 * Math.sin(a * 0.09), Math.cos(a * 0.043) * 0.12); }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) {
            if (kind != Act.HIT || e == null) { return; }
            Vec3d h = head(age);
            for (int i = 0; i < 8; i++) { mote(Motes.FLAT, Paint.PETAL, h.add(Motes.ball(0.7))).color(0xFFE2F2, 0xF58CC4).size(0.13, 0.07).speed(0, 0.06, 0).spread(0.05).to(mid(e, 1), 0.018).drag(0.88).spin(14).live(22, 6); }
            mends(e, 0xFFFFFF, 0xF59ACB);
        }
        @Override boolean tick() {
            if (age > 16 && age < num - 6) {
                double u = Motes.R.nextDouble() * 6.283, r = Math.sqrt(Motes.R.nextDouble()) * WoodSpells.Blossom.R;
                mote(Motes.TWINKLE, Paint.SPARK, at.addVector(Math.cos(u) * r, 0.2 + Motes.R.nextDouble() * 2, Math.sin(u) * r)).color(0xFFE88A, 0xFFC23A).size(0.09, 0.04).speed(0, 0.008, 0).sway().live(36, 20);
                if (age % 3 == 0) { mote(Motes.TWINKLE, Paint.SPARK, head(age).add(Motes.ball(0.4))).color(0xFFF3B0, 0xFFC23A).size(0.1, 0.05).speed(Motes.rnd(0.09), 0.05, Motes.rnd(0.09)).drag(0.96).sway().live(40, 20); }
                if (age % 5 == 0) { mote(Motes.FLAT, Paint.PETAL, head(age).add(Motes.ball(1.2))).color(0xFFD3EA, 0xF58CC4).shaded(9).size(0.11, 0.09).fall(0.0035, true).drag(0.94).spin(10).sway().live(44, 20); }
            }
            if (age == num - 8) { for (int i = 0; i < 60; i++) { mote(Motes.FLAT, Paint.PETAL, head(age).add(Motes.ball(1.3 * Motes.R.nextDouble()))).color(i % 3 == 0 ? 0xFFFFFF : 0xFFC4E2, 0xF07AB8).shaded(8).size(0.17, 0.09).speed(Motes.ball(0.07)).fall(0.005, true).drag(0.93).spin(16).sway().live(34, 26); } }
            return age < num + 6;
        }
        @Override void draw(Paint p) {
            double a = age + p.t, gone = soft((a - num + 8) / 10), g = out(a / 14) * (1 - gone), open = back((a - 13) / 11) + 0.05 * Math.sin(a * 0.09);
            mark.turn = -a * 0.35;
            p.mark(mark, (float) (clamp((a - 10) / 18) * (1 - gone)), 0.9F, Paint.FULL);
            if (g <= 0.02) { return; }
            Vec3d h = head(a);
            if (gone > 0) { h = mix(h, at, gone); }
            int l = light(p, h, 11);
            // The stem and its leaves.
            p.skin(Paint.WHITE);
            Vec3d last = at.addVector(0, -0.2, 0);
            for (int i = 1; i <= 5; i++) { double k = i / 5.0; Vec3d q = mix(at, h, k).addVector(Math.sin(k * 3.1) * 0.22, 0, Math.sin(k * 3.1) * 0.12); p.rod(Paint.BODY, last, q, 0.15 - 0.015 * i, 0.135 - 0.015 * i, i % 2 == 0 ? 0x4C9A3A : 0x57AB42, 1, l); last = q; }
            for (int i = 0; i < 6; i++) {
                double s = back((a - 6 - i) / 9) * (1 - gone);
                if (s <= 0) { continue; }
                Frame f = Frame.at(at.addVector(0, 0.12, 0)).turn(i * 60 + 15, 1).turn(58 + 5 * Math.sin(a * 0.06 + i), 0).size(s);
                p.bar(Paint.BODY, f, -0.05, -0.03, 0.05, 0.03, -0.34, -0.02, 0.34, 0.02, 0, 0.75, 0x4FA53C, 1, l, false, false); p.bar(Paint.BODY, f.copy().move(0, 0.75, 0).turn(34, 0), -0.34, -0.02, 0.34, 0.02, -0.02, -0.01, 0.02, 0.01, 0, 0.8, 0x74C552, 1, l, false, false);
            }
            // Three rings of petals.
            Frame top = Frame.at(h).turn(4 * Math.sin(a * 0.05), 0).size(1.12 * (1 - gone));
            for (int r = 0; r < 3; r++) {
                int n = r == 0 ? 9 : r == 1 ? 7 : 5;
                double len = 1.25 - r * 0.28, tilt = 8 + (r == 0 ? 74 : r == 1 ? 52 : 28) * open;
                for (int i = 0; i < n; i++) {
                    Frame f = top.copy().turn(i * 360.0 / n + r * 23, 1).turn(tilt + 3 * Math.sin(a * 0.07 + i * 2 + r), 0).size(Math.min(1, g * 1.1));
                    int c0 = r == 0 ? 0xF07AB8 : r == 1 ? 0xF9A4D0 : 0xFFD0E8, c1 = r == 0 ? 0xF9A9D2 : r == 1 ? 0xFFD0E8 : 0xFFF2FA;
                    p.bar(Paint.BODY, f, -0.07, -0.025, 0.07, 0.025, -0.27, -0.025, 0.27, 0.025, 0.08, len * 0.6, c0, 1, l, false, false);
                    p.bar(Paint.BODY, f.move(0, len * 0.6, 0).turn(20 * open, 0), -0.27, -0.025, 0.27, 0.025, -0.09, -0.02, 0.09, 0.02, 0, len * 0.45, c1, 1, l, false, true);
                }
            }
            for (int i = 0; i < 13; i++) { double u = i * 2.4, r = Math.sqrt(i / 13.0) * 0.26; p.box(Paint.BODY, top.copy().move(Math.cos(u) * r, 0.08, Math.sin(u) * r), -0.05, 0, -0.05, 0.05, 0.14 + 0.05 * noise(i), 0.05, i % 2 == 0 ? 0xFFD54A : 0xFFB32E, 1, Paint.FULL); }
            glow(p, h.addVector(0, 0.3, 0), 1.9 * open, 0xFFB8DC, 0.4 * (1 - gone));
            for (int i = 0; i < buds.size(); i++) { Vec3d q = buds.get(i); double s = back((a - 16 - i * 0.8) / 8) * (1 - gone) * 0.55; if (s > 0.03) { p.model(FLOWERS[i % FLOWERS.length], Frame.at(q.addVector(0, s * 0.5, 0)).turn(i * 50, 1).size(s), new BlockPos(q), p.light(q.addVector(0, 0.4, 0)), 1); } }
        }
        private static final IBlockState[] FLOWERS = {Blocks.RED_FLOWER.getDefaultState().withProperty(Blocks.RED_FLOWER.getTypeProperty(), net.minecraft.block.BlockFlower.EnumFlowerType.PINK_TULIP), Blocks.RED_FLOWER.getDefaultState().withProperty(Blocks.RED_FLOWER.getTypeProperty(), net.minecraft.block.BlockFlower.EnumFlowerType.OXEYE_DAISY), Blocks.RED_FLOWER.getDefaultState().withProperty(Blocks.RED_FLOWER.getTypeProperty(), net.minecraft.block.BlockFlower.EnumFlowerType.ALLIUM)};
    }

    static final class Fist extends Play {
        private Vec3d q;
        private int since = -1;
        private Quake quake;
        private final Rubble rubble = new Rubble();
        private double yaw;
        private int leaf;
        Fist(int id, Entity by, PacketBuffer b) { super(id, Spell.FIST, by, b); q = at; yaw = Math.toDegrees(Math.atan2(to.x - at.x, to.z - at.z)); leaf = BiomeColorHelper.getFoliageColorAtPos(w, new BlockPos(at)); }
        @Override void happens(int kind, Vec3d v, Vec3d d, Entity e, int n) {
            if (kind == Act.MOVE) { q = v; }
            else if (kind == Act.END) {
                q = v; since = 0;
                quake = new Quake(w, q, 4, 0.9);
                IBlockState s = stuff(q);
                for (int i = 0; i < 14; i++) { double u = i * 0.45; rubble.add(q.addVector(Math.cos(u) * 0.8, 0.3, Math.sin(u) * 0.8), new Vec3d(Math.cos(u) * (0.1 + Motes.rnd(0.06)), 0.3 + Motes.R.nextDouble() * 0.28, Math.sin(u) * (0.1 + Motes.rnd(0.06))), 0.13 + Motes.R.nextDouble() * 0.12, s, 36 + Motes.R.nextInt(20)); }
                chips(q, 34, 0.8, 0.22, 0.4); dust(q, 16, 0xB8A488, 0.3, 0.8, 0.3);
                StaffClient.it.shake(q, 1.2);
            }
        }
        @Override boolean tick() {
            if (since < 0) { chips(q, 5, 0.9, 0.06, 0.13); if (own() < 9) { StaffClient.it.shake(q, 0.25); } return age < 40; }
            if (since < 14 && since % 2 == 0) { mote(Motes.FLAT, Paint.LEAF, q.addVector(Motes.rnd(1), 2 + Motes.R.nextDouble() * 2, Motes.rnd(1))).color(leaf, -1).shaded(6).size(0.11, 0.07).fall(0.006, true).drag(0.93).spin(12).sway().live(30, 20); }
            since++;
            return rubble.tick(w) || since < 34;
        }
        private double own() { return mc.player == null ? 99 : mc.player.getPositionVector().distanceTo(q); }
        @Override void draw(Paint p) {
            if (since < 0) { return; }
            double a = since + p.t, up = Math.min(1, a / 2.6), gone = soft((a - 17) / 11), y = -4.6 + 4.6 * back(up * 0.85 + 0.15) * (up < 0.05 ? 0 : 1) - 5 * gone;
            quake.draw(p, a);
            rubble.draw(p);
            Frame f = Frame.at(q.addVector(0, y, 0)).turn(-yaw, 1).turn(5 * Math.sin(a * 0.9) * Math.max(0, 1 - a / 9), 2);
            f = Frame.at(q.addVector(0, y, 0)).turn(-yaw, 1).turn(Math.sin(a * 0.9) * 5 * Math.max(0, 1 - a / 9), 2).size(1.12);
            int l = p.light(q.addVector(0, 2.5, 0));
            TextureAtlasSprite log = p.block("log_oak"), top = p.block("log_oak_top"), leaves = p.block("leaves_oak");
            p.skin(log);
            p.bar(Paint.BLOCKS, f, -0.72, -0.72, 0.72, 0.72, -0.5, -0.5, 0.5, 0.5, -0.4, 1.3, 0xFFFFFF, 1, l, false, false);
            p.bar(Paint.BLOCKS, f, -0.5, -0.5, 0.5, 0.5, -0.46, -0.46, 0.46, 0.46, 1.3, 2.7, 0xF0E8DC, 1, l, false, false);
            // Bracelets of leaves and a palm.
            p.skin(leaves); p.box(Paint.BLOCKS, f, -0.62, 2.05, -0.62, 0.62, 2.4, 0.62, leaf, 1, l); p.box(Paint.BLOCKS, f, -0.68, 0.7, -0.68, 0.68, 0.95, 0.68, leaf, 1, l);
            p.skin(log); p.box(Paint.BLOCKS, f, -0.78, 2.7, -0.5, 0.78, 3.9, 0.45, 0xFFFFFF, 1, l);
            for (int i = 0; i < 4; i++) {
                double x = -0.78 + i * 0.4, h = i == 1 || i == 2 ? 0.08 : 0;
                p.skin(top); p.box(Paint.BLOCKS, f, x + 0.02, 3.55 + h, -0.35, x + 0.37, 4.2 + h, 0.62, 0xFFFFFF, 1, l);
                p.skin(log); p.box(Paint.BLOCKS, f, x + 0.03, 2.95, 0.42, x + 0.36, 3.7 + h, 0.95, 0xF4EADB, 1, l); p.box(Paint.BLOCKS, f, x + 0.04, 2.78, 0.4, x + 0.35, 3.05, 0.72, 0xE6D8C2, 1, l);
            }
            p.box(Paint.BLOCKS, f, 0.5, 2.8, 0.4, 0.98, 3.2, 1.1, 0xFFF6E6, 1, l); p.box(Paint.BLOCKS, f, -0.1, 3.02, 0.92, 0.72, 3.38, 1.2, 0xFFF6E6, 1, l);
            shock(p, q, 0.6 + out(a / 9) * 3.6, 0xE8D8B0, 0.8 * (1 - a / 9));
        }
    }

    /** Built of the blocks of the game, one after the other. */
    static final class Tree extends Play {
        private static final class Cube { int x, y, z; double late, die; IBlockState s; }
        private static final class Limb { double yaw, len, high, r; int seed; }
        private static final class Snare { Entity e; int born, ticks; }
        private static final class Whip { Entity e; int born; Vec3d from; }
        private final List<Cube> cubes = new ArrayList<Cube>();
        private final List<Limb> roots = new ArrayList<Limb>();
        private final List<Snare> snares = new ArrayList<Snare>();
        private final List<Whip> whips = new ArrayList<Whip>();
        private final BlockPos base;
        private final Mark mark;
        private final int leaf;
        private Quake quake;
        private static final int HIGH = 9;

        Tree(int id, Entity by, PacketBuffer b) {
            super(id, Spell.TREE, by, b);
            base = new BlockPos(at);
            leaf = BiomeColorHelper.getFoliageColorAtPos(w, base);
            mark = new Mark(w, "sigil", at.x, at.y, at.z, WoodSpells.Tree.R); mark.tint = 0x8BE05A;
            IBlockState up = Blocks.LOG.getDefaultState(), ew = up.withProperty(BlockLog.LOG_AXIS, BlockLog.EnumAxis.X), ns = up.withProperty(BlockLog.LOG_AXIS, BlockLog.EnumAxis.Z), bark = up.withProperty(BlockLog.LOG_AXIS, BlockLog.EnumAxis.NONE), green = Blocks.LEAVES.getDefaultState();
            Set<BlockPos> used = new HashSet<BlockPos>();
            for (int y = -1; y < HIGH; y++) { for (int x = -2; x <= 2; x++) { for (int z = -2; z <= 2; z++) { int d = Math.abs(x) + Math.abs(z); if (d <= (y < 1 ? 2 : y < 6 ? 1 : 0) && Math.max(Math.abs(x), Math.abs(z)) < 2 || y < 0 && d == 2) { put(used, x, y, z, y < 1 && d > 1 ? bark : up, 2 + y * 1.35 + d); } } } }
            int[][] ends = {{4, 6, 1}, {-4, 7, -1}, {1, 7, 4}, {-1, 6, -4}, {3, 8, -3}, {-3, 8, 3}};
            for (int[] e : ends) { int n = Math.max(Math.abs(e[0]), Math.abs(e[2])); for (int i = 1; i <= n; i++) { put(used, Math.round(e[0] * i / (float) n), e[1] - 2 + Math.round(2 * i / (float) n), Math.round(e[2] * i / (float) n), Math.abs(e[0]) > Math.abs(e[2]) ? ew : ns, 11 + i * 1.2); } }
            Set<BlockPos> crown = new HashSet<BlockPos>();
            blob(crown, 0, HIGH + 1, 0, 3.6, 2.5);
            for (int[] e : ends) { blob(crown, e[0], e[1] + 1, e[2], 2.5, 1.7); }
            for (BlockPos q : crown) {
                if (used.contains(q) || crown.contains(q.up()) && crown.contains(q.down()) && crown.contains(q.east()) && crown.contains(q.west()) && crown.contains(q.north()) && crown.contains(q.south())) { continue; }
                if (noise(q.getX() * 31 + q.getY() * 7 + q.getZ() * 131) < 0.06) { continue; }
                put(used, q.getX(), q.getY(), q.getZ(), green, 14 + Math.sqrt(q.getX() * q.getX() + q.getZ() * q.getZ()) * 1.1 + noise(q.hashCode()) * 3);
            }
            for (int i = 0; i < 10; i++) { Limb r = new Limb(); r.yaw = i * 36 + Motes.rnd(12); r.len = 4.2 + Motes.R.nextDouble() * 3.2; r.high = 0.5 + Motes.R.nextDouble() * 0.7; r.r = 0.26 + Motes.R.nextDouble() * 0.12; r.seed = Motes.R.nextInt(999); roots.add(r); }
            chips(at, 40, 1.4, 0.2, 0.36); dust(at, 20, 0xB8A488, 0.4, 1, 0.34);
        }
        private static void blob(Set<BlockPos> s, int cx, int cy, int cz, double r, double h) { for (int x = -4; x <= 4; x++) { for (int y = -3; y <= 3; y++) { for (int z = -4; z <= 4; z++) { if (x * x / (r * r) + y * y / (h * h) + z * z / (r * r) <= 1) { s.add(new BlockPos(cx + x, cy + y, cz + z)); } } } } }
        private void put(Set<BlockPos> used, int x, int y, int z, IBlockState s, double late) { if (!used.add(new BlockPos(x, y, z))) { return; } Cube c = new Cube(); c.x = x; c.y = y; c.z = z; c.s = s; c.late = late; c.die = Motes.R.nextDouble() * 6 + (HIGH + 3 - y) * 0.8; cubes.add(c); }
        @Override void happens(int kind, Vec3d q, Vec3d v, Entity e, int n) {
            if (e == null) { return; }
            if (kind == Act.HIT) { Snare s = new Snare(); s.e = e; s.born = age; s.ticks = n; snares.add(s); chips(q, 8, 0.4, 0.1, 0.2); }
            else if (kind == Act.MORE) { Whip s = new Whip(); s.e = e; s.born = age; Vec3d d = q.subtract(at).normalize(); s.from = down(q.x - d.x * 1.2 + d.z * 0.7, q.y, q.z - d.z * 1.2 - d.x * 0.7); whips.add(s); chips(s.from, 4, 0.2, 0.08, 0.16); }
            else if (kind == Act.LAUNCH) { mends(e, 0xF4FFD8, 0x7FE04A); for (int i = 0; i < 4; i++) { mote(Motes.FLAT, Paint.LEAF, mid(e, 1).addVector(Motes.rnd(0.6), 2.5, Motes.rnd(0.6))).color(0xC8FF8A, 0x7FD04A).size(0.12, 0.08).to(mid(e, 1), 0.006).drag(0.9).spin(9).live(20, 8); } }
        }
        @Override boolean tick() {
            if (age == 13) { quake = new Quake(w, at, 8, 0.7); StaffClient.it.shake(at, 1.3); dust(at, 26, 0xB8A488, 0.45, 2, 0.4); }
            if (age < 24 && age % 2 == 0) { chips(at, 6, 1.6, 0.1, 0.22); }
            if (age > 24 && age < num - 6) {
                double u = Motes.R.nextDouble() * 6.283, r = Math.sqrt(Motes.R.nextDouble()) * 6.5;
                mote(Motes.FLAT, Paint.LEAF, at.addVector(Math.cos(u) * r, 6.5 + Motes.rnd(1), Math.sin(u) * r)).color(leaf, Motes.mix(leaf, 0xE8FFB0, 0.4)).shaded(7).size(0.12, 0.1).fall(0.0032, true).drag(0.95).spin(9).sway().live(70, 40);
                if (age % 2 == 0) { u = Motes.R.nextDouble() * 6.283; r = Math.sqrt(Motes.R.nextDouble()) * WoodSpells.Tree.R; mote(Motes.TWINKLE, Paint.SPECK, at.addVector(Math.cos(u) * r, 0.2, Math.sin(u) * r)).color(0xE8FFB0, 0x7FE04A).size(0.09, 0.03).speed(0, 0.025, 0).sway().live(40, 24); }
            }
            if (age > num - 18 && age < num) { for (int i = 0; i < 9; i++) { double u = Motes.R.nextDouble() * 6.283, r = Math.sqrt(Motes.R.nextDouble()) * 5.5; mote(Motes.FLAT, Paint.LEAF, at.addVector(Math.cos(u) * r, 5 + Motes.R.nextDouble() * 5, Math.sin(u) * r)).color(i % 3 == 0 ? 0xE0A83A : leaf, 0x9A6A2A).shaded(6).size(0.15, 0.1).fall(0.007, true).drag(0.94).spin(14).sway().live(40, 30); } }
            for (java.util.Iterator<Snare> i = snares.iterator(); i.hasNext(); ) { Snare s = i.next(); if (age - s.born > s.ticks + 8 || s.e.isDead) { i.remove(); } }
            for (java.util.Iterator<Whip> i = whips.iterator(); i.hasNext(); ) { if (age - i.next().born > 12) { i.remove(); } }
            return age < num + 8;
        }
        @Override void draw(Paint p) {
            double a = age + p.t, end = a - (num - 20), gone = soft((end - 6) / 18);
            mark.turn = a * 0.2;
            p.mark(mark, (float) (clamp(a / 22) * (1 - gone)), 0.85F, Paint.FULL);
            if (quake != null) { quake.draw(p, a - 13); }
            Vec3d c = new Vec3d(base.getX() + 0.5, at.y, base.getZ() + 0.5);
            for (Cube q : cubes) {
                double k = back((a - q.late) / 4) * (1 - soft((end - q.die) / 6));
                if (k <= 0.03) { continue; }
                Frame f = Frame.at(c.x + q.x, c.y + q.y + 0.5 - (1 - Math.min(1, k)) * 0.5, c.z + q.z).size(k >= 0.999 && k <= 1.001 ? 1 : k);
                p.model(q.s, f, base, p.light(f.x, f.y, f.z), 1);
            }
            TextureAtlasSprite log = p.block("log_oak");
            for (Limb r : roots) {
                double g = out((a - 3 - r.seed % 4) / 12), u = Math.toRadians(r.yaw);
                if (g <= 0) { continue; }
                Vec3d prev = null;
                for (int i = 0; i <= 14; i++) {
                    double s = Math.min(g, i / 14.0), d = 0.6 + s * r.len, bend = Math.sin(s * 5 + r.seed) * 0.35;
                    double x = at.x + Math.cos(u) * d - Math.sin(u) * bend, z = at.z + Math.sin(u) * d + Math.cos(u) * bend;
                    Vec3d q = new Vec3d(x, top(x, at.y + 0.4, z) + Math.abs(Math.sin(s * 7 + r.seed)) * r.high * (1 - s * 0.7) - 0.12 - gone * 1.2, z);
                    if (prev != null) { p.skin(log, 2, i * 4 % 12, 8, i * 4 % 12 + 4); p.rod(Paint.BLOCKS, prev, q, r.r * (1.15 - 0.95 * (i - 1) / 14), s >= g && g < 1 ? 0.02 : r.r * (1.15 - 0.95 * s), 0xF4E6CF, 1, p.light(q.addVector(0, 0.4, 0))); }
                    if (s >= g) { break; }
                    prev = q;
                }
            }
            for (Snare s : snares) { coil(p, log, s.e, out((a - s.born) / 6), soft((a - s.born - s.ticks) / 8)); }
            for (Whip s : whips) {
                double k = (a - s.born) / 11;
                if (k >= 1 || s.e.isDead) { continue; }
                Vec3d m = mid(s.e, p.t), prev = s.from.addVector(0, -0.2, 0);
                double g = k < 0.35 ? out(k / 0.35) : 1 - soft((k - 0.5) / 0.5);
                for (int i = 1; i <= 7; i++) { double t = i / 7.0 * g; Vec3d q = mix(s.from, m, t).addVector(0, Math.sin(t * Math.PI) * 1.1, 0); p.skin(log, 3, i % 3 * 4, 7, i % 3 * 4 + 4); p.rod(Paint.BLOCKS, prev, q, 0.13 * (1.1 - i / 8.0), 0.13 * (1.1 - (i + 1) / 8.0), 0xF4E6CF, 1, p.light(q)); prev = q; }
            }
            if (a > 20 && gone < 1) { glow(p, at.addVector(0, HIGH + 1, 0), 6, 0x9CF05A, 0.22 * (1 - gone)); }
        }
        static void coil(Paint p, TextureAtlasSprite log, Entity e, double g, double gone) {
            Vec3d q0 = pos(e, p.t);
            int l = p.light(q0.addVector(0, 0.6, 0));
            double r = e.width / 2 + 0.15, high = e.height * 0.8 * (1 - gone * 0.9);
            for (int v = 0; v < 3; v++) {
                Vec3d prev = null;
                for (int i = 0; i <= 13; i++) {
                    double k = Math.min(g, i / 13.0), u = v * 2.094 + k * 7.2, rr = r * (1.35 - 0.35 * Math.sin(k * 2.6));
                    Vec3d q = q0.addVector(Math.cos(u) * rr, k * high - 0.12 - gone * 0.4, Math.sin(u) * rr);
                    if (prev != null) { p.skin(log, 2 + v * 4, i * 4 % 12, 5 + v * 4, i * 4 % 12 + 4); p.rod(Paint.BLOCKS, prev, q, 0.095 * (1.2 - 0.7 * k), 0.095 * (1.12 - 0.7 * k), 0xEFE0C4, 1, l); }
                    if (k >= g) { break; }
                    prev = q;
                }
            }
        }
    }
}
