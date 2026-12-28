package noppes.npcs.rework.staffs.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFlower;
import net.minecraft.block.BlockTallGrass;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeColorHelper;
import noppes.npcs.rework.staffs.Casts;
import noppes.npcs.rework.staffs.Spell;
import noppes.npcs.rework.staffs.Staffs;

/** Wood and stone: what comes out of the ground. */
final class Earth {
    private Earth() { }

    // ---- wood

    static final class Roots extends Show {
        private static final class Arch { Vec3d a, b, side; double high, r, sway, weave = 9; int born, stay, seed, leaf; }
        private static final class Snare { Entity e; int born, ticks, leaf; Mark mark; }
        private static final class Flower { BlockPos at; IBlockState s; double x, z, y, size; int born, stay; }
        private static final IBlockState[] FLOWERS = {
            Blocks.RED_FLOWER.getDefaultState().withProperty(Blocks.RED_FLOWER.getTypeProperty(), BlockFlower.EnumFlowerType.POPPY), Blocks.YELLOW_FLOWER.getDefaultState(),
            Blocks.RED_FLOWER.getDefaultState().withProperty(Blocks.RED_FLOWER.getTypeProperty(), BlockFlower.EnumFlowerType.OXEYE_DAISY), Blocks.RED_FLOWER.getDefaultState().withProperty(Blocks.RED_FLOWER.getTypeProperty(), BlockFlower.EnumFlowerType.BLUE_ORCHID),
            Blocks.RED_FLOWER.getDefaultState().withProperty(Blocks.RED_FLOWER.getTypeProperty(), BlockFlower.EnumFlowerType.ALLIUM), Blocks.TALLGRASS.getDefaultState().withProperty(BlockTallGrass.TYPE, BlockTallGrass.EnumType.GRASS)};
        private final List<Arch> arches = new ArrayList<Arch>();
        private final List<Snare> snares = new ArrayList<Snare>();
        private final List<Flower> flowers = new ArrayList<Flower>();
        private Vec3d last;
        private int steps;

        Roots(int id, Entity by, PacketBuffer b) {
            super(id, Spell.WOOD, by);
            last = read(b);
            Vec3d d = way(b);
            // The first ones break out at his feet.
            for (int i = 0; i < 3; i++) { arch(last.subtract(d.scale(0.4)), last.add(d.scale(0.5)), (i - 1) * 0.4, 0.4, 0.09, i); }
            torn(last, 8);
        }
        private void arch(Vec3d a, Vec3d b, double off, double high, double r, int late) {
            Vec3d d = b.subtract(a), side = new Vec3d(-d.z, 0, d.x);
            side = side.lengthSquared() < 1e-6 ? new Vec3d(1, 0, 0) : side.normalize();
            Arch c = new Arch();
            c.a = a.add(side.scale(off + Motes.rnd(0.12))); c.b = b.add(side.scale(off + Motes.rnd(0.2))); c.side = side; c.high = high * (0.8 + Motes.R.nextDouble() * 0.5); c.r = r; c.sway = Motes.rnd(0.22);
            c.born = age + late; c.stay = 26 + Motes.R.nextInt(10); c.seed = Motes.R.nextInt(9999); c.leaf = leaf(b);
            arches.add(c);
        }
        /** Two strands wind about each other from one step to the next without a gap. */
        private void weave(Vec3d a, Vec3d b) {
            Vec3d d = b.subtract(a), side = new Vec3d(-d.z, 0, d.x);
            if (side.lengthSquared() < 1e-6) { return; }
            for (int i = 0; i < 2; i++) {
                Arch c = new Arch();
                c.a = a; c.b = b; c.side = side.normalize(); c.high = 0.16; c.r = i == 0 ? 0.105 : 0.075; c.weave = (steps + i) * Math.PI;
                c.born = age; c.stay = 30; c.seed = Motes.R.nextInt(9999); c.leaf = leaf(b);
                arches.add(c);
            }
        }
        private int leaf(Vec3d at) { return BiomeColorHelper.getFoliageColorAtPos(w, new BlockPos(at)); }
        private void torn(Vec3d at, int n) {
            IBlockState s = w.getBlockState(Motes.under(at));
            if (s.getMaterial() == Material.AIR) { return; }
            TextureAtlasSprite t = mc.getBlockRendererDispatcher().getBlockModelShapes().getTexture(s);
            int tint = s.getMaterial() == Material.GRASS ? 0xB0A080 : 0xFFFFFF;
            for (int i = 0; i < n; i++) { mote(Motes.CUBE, 0, at.addVector(Motes.rnd(0.5), 0.05, Motes.rnd(0.5))).skin(s.getMaterial() == Material.GRASS ? mc.getTextureMapBlocks().getAtlasSprite("minecraft:blocks/dirt") : t).size(0.035 + Motes.R.nextDouble() * 0.05, -1).speed(Motes.rnd(0.07), 0.12 + Motes.R.nextDouble() * 0.16, Motes.rnd(0.07)).fall(0.035, true).spin(30).live(16, 16).color(0xFFFFFF, -1); }
        }

        @Override void event(int kind, PacketBuffer b) {
            if (kind == Casts.STEP) {
                Vec3d at = read(b);
                steps++;
                Vec3d d = at.subtract(last);
                weave(last, at);
                arch(last.subtract(d.scale(0.25)), at.add(d.scale(0.2)), 0, 0.62, 0.095, 0);
                if (steps % 2 == 0) { arch(last, at.add(d.scale(0.7)), steps % 4 == 0 ? 0.42 : -0.42, 0.42, 0.06, 1); }
                if (steps % 3 == 0) { arch(last, at.add(d.scale(0.4)), steps % 2 == 0 ? -0.62 : 0.62, 0.28, 0.045, 2); }
                torn(at, 5);
                for (int i = 0; i < 2; i++) { mote(Motes.FLAT, Paint.LEAF, at.addVector(Motes.rnd(0.4), 0.3, Motes.rnd(0.4))).color(leaf(at), -1).shaded(5).size(0.09, 0.06).speed(Motes.rnd(0.05), 0.1 + Motes.R.nextDouble() * 0.08, Motes.rnd(0.05)).fall(0.008, true).drag(0.92).spin(14).sway().live(28, 20); }
                for (int i = 0; i < 2; i++) { flower(at); }
                last = at;
            } else if (kind == Casts.SNARE) {
                Entity e = w.getEntityByID(b.readVarInt());
                int ticks = b.readShort();
                if (e == null) { return; }
                Snare s = new Snare();
                s.e = e; s.born = age; s.ticks = ticks; s.leaf = leaf(e.getPositionVector()); s.mark = new Mark(w, "briar", e.posX, e.getEntityBoundingBox().minY, e.posZ, Math.min(3, e.width / 2 + 0.85));
                s.mark.bright = false;
                snares.add(s);
                torn(e.getPositionVector(), 14);
                for (int i = 0; i < 12; i++) { mote(Motes.FLAT, Paint.LEAF, mid(e, 1).add(Motes.ball(0.5))).color(s.leaf, -1).shaded(5).size(0.1, 0.06).speed(Motes.ball(0.12)).fall(0.008, true).drag(0.9).spin(16).sway().live(30, 25); }
            }
        }
        private void flower(Vec3d at) {
            if (Motes.R.nextInt(3) == 0) { return; }
            double x = at.x + Motes.rnd(0.95), z = at.z + Motes.rnd(0.95), y = Mark.top(w, MathHelper.floor(x), at.y, MathHelper.floor(z));
            if (Double.isNaN(y)) { return; }
            BlockPos p = new BlockPos(x, y + 0.1, z);
            Material m = w.getBlockState(p.down()).getMaterial();
            if (m != Material.GRASS && m != Material.GROUND || !w.isAirBlock(p) || flowers.size() > 40) { return; }
            Flower f = new Flower();
            f.at = p; f.x = x; f.y = y; f.z = z; f.s = FLOWERS[Motes.R.nextInt(5) < 2 ? Motes.R.nextInt(5) : 5]; f.size = 0.42 + Motes.R.nextDouble() * 0.26; f.born = age + 3 + Motes.R.nextInt(8); f.stay = 100 + Motes.R.nextInt(60);
            flowers.add(f);
        }

        @Override boolean tick() {
            for (Iterator<Arch> i = arches.iterator(); i.hasNext(); ) { Arch a = i.next(); if (age - a.born > a.stay + 14) { i.remove(); } }
            for (Iterator<Snare> i = snares.iterator(); i.hasNext(); ) {
                Snare s = i.next();
                if (age - s.born > s.ticks + 10 || s.e.isDead) { i.remove(); for (int k = 0; k < 10; k++) { mote(Motes.FLAT, Paint.LEAF, mid(s.e, 1).add(Motes.ball(0.6))).color(0xB08A3A, 0x6E5426).shaded(4).size(0.09, 0.05).fall(0.006, true).drag(0.9).spin(12).sway().live(30, 20); } }
            }
            for (Iterator<Flower> i = flowers.iterator(); i.hasNext(); ) { Flower f = i.next(); if (age - f.born > f.stay + 10 || !w.isAirBlock(f.at)) { i.remove(); } }
            return age < 4 || !arches.isEmpty() || !snares.isEmpty() || !flowers.isEmpty();
        }

        @Override void draw(Paint p) {
            float a = age + p.t;
            TextureAtlasSprite log = p.block("log_oak");
            for (Arch c : arches) {
                double g = Show.out((a - c.born) / 4.5), gone = soft((a - c.born - c.stay) / 14);
                if (g <= 0 || gone >= 1) { continue; }
                Vec3d deep = new Vec3d(0, -gone * (c.high + 0.35), 0), prev = null;
                int n = 12, light = p.light(mix(c.a, c.b, 0.5).addVector(0, 0.4, 0));
                for (int i = 0; i <= n; i++) {
                    double s = Math.min(g, (double) i / n);
                    // A strand of the braid goes over the other one in the middle of its way across.
                    boolean braid = c.weave != 9;
                    double across = braid ? Math.cos(c.weave + s * Math.PI) * 0.27 : Math.sin(s * 5 + c.seed) * c.sway, up = braid ? 0.04 + Math.sin(s * Math.PI) * (c.r > 0.09 ? 0.17 : 0.03) : Math.sin(s * Math.PI) * c.high - 0.16;
                    Vec3d q = mix(c.a, c.b, s).add(c.side.scale(across)).addVector(0, up, 0).add(deep);
                    if (prev != null) {
                        double r0 = braid ? c.r : c.r * (1.15 - 0.55 * (i - 1.0) / n), r1 = braid ? c.r : c.r * (1.15 - 0.55 * s);
                        if (s >= g && g < 1) { r1 *= 0.15; }
                        p.skin(log, 3 + c.seed % 8, i * 4 % 12, 6 + c.seed % 8, i * 4 % 12 + 4);
                        p.rod(Paint.BLOCKS, prev, q, r0, r1, 0xF4E6CF, 1, light);
                        if (i % 2 == 0 && i < n) { thorn(p, q, new Vec3d(noise(c.seed + i, -1, 1), 0.9, noise(c.seed + i * 3, -1, 1)), c.r, light); }
                        if ((i + c.seed) % 3 == 0 && i > 1) { leaf(p, q.addVector(0, c.r, 0), c.seed + i, c.leaf, 0.13 + c.r * 0.5, light); }
                    }
                    if (s >= g) { break; }
                    prev = q;
                }
            }
            for (Snare s : snares) {
                double g = Show.out((a - s.born) / 7), gone = soft((a - s.born - s.ticks) / 10);
                Vec3d at = pos(s.e, p.t);
                s.mark.turn = a * 0.7;
                p.mark(s.mark, (float) (g * (1 - gone)), 1, 0);
                double r = s.e.width / 2 + 0.13, high = s.e.height * 0.82 * (1 - gone * 0.9);
                int light = p.light(at.addVector(0, 0.6, 0));
                for (int v = 0; v < 3; v++) {
                    Vec3d prev = null;
                    int n = 15;
                    for (int i = 0; i <= n; i++) {
                        double k = Math.min(g, (double) i / n), ang = v * 2.094 + k * 7.6 + s.born, rr = r * (1.3 - 0.35 * Math.sin(k * 2.6)) * (1 + 0.25 * gone);
                        Vec3d q = at.addVector(Math.cos(ang) * rr, k * high - 0.12 - gone * 0.3, Math.sin(ang) * rr);
                        if (prev != null) {
                            p.skin(log, 2 + v * 4, i * 4 % 12, 5 + v * 4, i * 4 % 12 + 4);
                            p.rod(Paint.BLOCKS, prev, q, 0.075 * (1.2 - 0.6 * k), k >= g && g < 1 || i == n ? 0.012 : 0.075 * (1.16 - 0.6 * k), 0xEFE0C4, 1, light);
                            if (i % 2 == 1) { thorn(p, q, new Vec3d(Math.cos(ang), 0.35, Math.sin(ang)), 0.07, light); }
                            if (i % 3 == 0) { leaf(p, q, v * 40 + i, s.leaf, 0.14, light); }
                        }
                        if (k >= g) { break; }
                        prev = q;
                    }
                }
            }
            for (Flower f : flowers) {
                double k = back((a - f.born) / 9) * (1 - soft((a - f.born - f.stay) / 10)) * f.size;
                if (k > 0.03) { p.model(f.s, Frame.at(f.x, f.y + k * 0.5, f.z).turn(f.born * 40, 1).size(k), f.at, p.light(f.x, f.y + 0.3, f.z), 1); }
            }
        }
        private static void thorn(Paint p, Vec3d at, Vec3d d, double r, int light) {
            p.skin(Paint.WHITE);
            Frame f = Frame.along(at, d, 0);
            p.bar(Paint.BODY, f, -0.028, -0.028, 0.028, 0.028, 0, 0, 0, 0, r * 0.5, r + 0.15, 0xC9BE8A, 1, light, false, false);
        }
        private static void leaf(Paint p, Vec3d at, int seed, int rgb, double size, int light) {
            p.skin(Paint.LEAF);
            p.plate(Paint.BODY, Frame.at(at).turn(noise(seed) * 360, 1).turn(noise(seed + 1, 15, 70), 0), size, Motes.mix(rgb, 0xFFFFFF, 0.12), 1, light);
        }
    }

    // ---- stone

    /** The pieces a boulder is made of: middle, half size, turn, which block. */
    private static final double[][] LUMPS = {{0, 0, 0, 0.33, 0, 1}, {0.05, 0.36, 0.02, 0.25, 20, 0}, {0.36, 0.06, 0.1, 0.23, 35, 1}, {-0.36, -0.02, 0.05, 0.24, 12, 2}, {0.02, -0.37, -0.04, 0.23, 50, 2}, {0.06, 0.02, 0.37, 0.22, 65, 1}, {-0.04, 0.05, -0.37, 0.24, 28, 2},
        {0.27, 0.3, -0.24, 0.17, 40, 0}, {-0.28, 0.3, 0.22, 0.18, 10, 0}, {0.29, -0.27, 0.23, 0.16, 70, 2}, {-0.27, -0.28, -0.25, 0.17, 33, 1}, {-0.3, 0.2, -0.28, 0.14, 55, 0}, {0.28, -0.12, -0.33, 0.15, 5, 1}};

    static IBlockState[] states(int[] ids) { IBlockState[] s = new IBlockState[3]; for (int i = 0; i < 3; i++) { s[i] = Block.getStateById(ids[i]); if (s[i] == null || s[i].getRenderType() != EnumBlockRenderType.MODEL) { s[i] = Blocks.STONE.getDefaultState(); } } return s; }

    /** @param made 0 all still in the ground, 1 whole */
    static void boulder(Paint p, Vec3d at, double spin, Vec3d axis, IBlockState[] s, double made, Vec3d feet, double time) {
        Frame whole = Frame.along(at, axis, 0).turn(spin, 1);
        BlockPos tint = new BlockPos(feet);
        for (int i = 0; i < LUMPS.length; i++) {
            double[] l = LUMPS[i];
            double k = Show.soft(made * 1.75 - i * 0.055);
            if (k <= 0) { continue; }
            Frame f = whole.copy().move(l[0], l[1], l[2]);
            if (k < 1) {
                double a = i * 2.4, r = 0.9 + 0.25 * (i % 3);
                Vec3d from = feet.addVector(Math.cos(a) * r, -0.3, Math.sin(a) * r), q = Show.mix(from, f.of(0, 0, 0), k).addVector(Math.cos(a) * Math.sin(k * 3.1) * 0.5, Math.sin(k * 3.1) * 0.35, Math.sin(a) * Math.sin(k * 3.1) * 0.5);
                f.x = q.x; f.y = q.y; f.z = q.z;
            }
            f.turn(l[4] + (1 - k) * 300, i % 3).size(l[3] * 2 * (0.6 + 0.4 * k));
            p.model(s[(int) l[5]], f, tint, p.light(f.x, f.y + 0.3, f.z), 1);
        }
    }

    static final class Boulder extends Show {
        private static final class Piece { double x, y, z, px, py, pz, mx, my, mz, size, turn, spin; int life; IBlockState s; boolean lies; }
        private static final class Wave { BlockPos p; IBlockState s; double far; }
        private Vec3d at, was, v, shown;
        private final Vec3d axis, feet;
        private final IBlockState[] stuff;
        private boolean burst;
        private int since;
        private Vec3d spot;
        private final List<Piece> pieces = new ArrayList<Piece>();
        private final List<Wave> wave = new ArrayList<Wave>();

        Boulder(int id, Entity by, PacketBuffer b) {
            super(id, Spell.STONE, by);
            at = was = read(b); v = way(b);
            stuff = states(new int[] {b.readVarInt(), b.readVarInt(), b.readVarInt()});
            axis = new Vec3d(v.z, 0, -v.x).lengthSquared() < 1e-6 ? new Vec3d(1, 0, 0) : new Vec3d(v.z, 0, -v.x).normalize();
            feet = by == null ? at : by.getPositionVector();
            // In his own eyes it hung somewhere he could see it; from there it flies into its real way.
            shown = by == null ? Vec3d.ZERO : StaffClient.hang(this.by, 1).subtract(at);
        }
        @Override boolean tick() {
            was = at;
            if (!burst) {
                v = v.addVector(0, -Casts.BOULDER_FALL, 0);
                at = at.add(v);
                for (int i = 0; i < 3; i++) { mote(Motes.CUBE, 0, at.add(Motes.ball(0.45))).skin(tex(i % 3)).size(0.03 + Motes.R.nextDouble() * 0.05, -1).speed(v.scale(0.25)).spread(0.03).fall(0.03, true).spin(25).live(14, 14); }
                mote(Motes.FLAT, Paint.DUST, at.add(Motes.ball(0.3))).color(dust(), -1).shaded(0).size(0.3, 0.55).alpha(0.45).spin(4).live(12, 8);
                return age < 100;
            }
            since++;
            for (Iterator<Piece> i = pieces.iterator(); i.hasNext(); ) {
                Piece q = i.next();
                if (--q.life <= 0) { i.remove(); continue; }
                q.px = q.x; q.py = q.y; q.pz = q.z;
                if (q.lies) { continue; }
                q.my -= 0.045; q.turn += q.spin;
                if (q.my < 0) {
                    double g = Staffs.ground(w, q.x + q.mx, q.y + 0.2, q.z + q.mz, 0.2 - q.my + q.size);
                    if (!Double.isNaN(g)) { q.y = g + q.size * 0.9; if (q.my > -0.13) { q.lies = true; continue; } q.my *= -0.38; q.mx *= 0.55; q.mz *= 0.55; q.spin *= 0.5; }
                }
                if (Staffs.wall(w, new Vec3d(q.x, q.y, q.z), new Vec3d(q.x + q.mx, q.y, q.z + q.mz)) != null) { q.mx *= -0.3; q.mz *= -0.3; }
                q.x += q.mx; q.y += q.my; q.z += q.mz;
            }
            return since < 12 || !pieces.isEmpty();
        }
        private TextureAtlasSprite tex(int i) { return stuff[i].getMaterial() == Material.GRASS ? mc.getTextureMapBlocks().getAtlasSprite("minecraft:blocks/dirt") : mc.getBlockRendererDispatcher().getBlockModelShapes().getTexture(stuff[i]); }
        private int dust() { int c = (stuff[1].getMaterial() == Material.GRASS ? Blocks.DIRT.getDefaultState() : stuff[1]).getMapColor(w, new BlockPos(at)).colorValue; return Motes.mix(c, 0xE8E0D4, 0.45); }

        @Override void event(int kind, PacketBuffer b) {
            if (kind != Casts.BURST || burst) { return; }
            burst = true;
            spot = read(b);
            Vec3d d = v.normalize();
            for (int i = 0; i < 17; i++) {
                Piece q = new Piece();
                Vec3d o = Motes.ball(0.35);
                q.x = q.px = spot.x + o.x; q.y = q.py = spot.y + 0.25 + Math.abs(o.y); q.z = q.pz = spot.z + o.z;
                q.mx = o.x * 0.5 + d.x * 0.08 + Motes.rnd(0.06); q.my = 0.2 + Motes.R.nextDouble() * 0.26; q.mz = o.z * 0.5 + d.z * 0.08 + Motes.rnd(0.06);
                q.size = i < 13 ? LUMPS[i][3] * 0.8 : 0.1; q.s = stuff[i < 13 ? (int) LUMPS[i][5] : 1]; q.spin = 14 + Motes.R.nextInt(22); q.turn = Motes.R.nextInt(360); q.life = 34 + Motes.R.nextInt(26);
                pieces.add(q);
            }
            for (int i = 0; i < 34; i++) { mote(Motes.CUBE, 0, spot.add(Motes.ball(0.4))).skin(tex(i % 3)).size(0.03 + Motes.R.nextDouble() * 0.07, -1).speed(Motes.rnd(0.24), 0.12 + Motes.R.nextDouble() * 0.36, Motes.rnd(0.24)).fall(0.04, true).spin(35).live(22, 26); }
            // A ring of dust along the ground, and a cloud.
            for (int i = 0; i < 16; i++) { double a = i * 0.3927; mote(Motes.FLAT, Paint.DUST, spot.addVector(Math.cos(a) * 0.5, 0.15, Math.sin(a) * 0.5)).color(dust(), -1).shaded(0).size(0.22, 0.6).alpha(0.4).speed(Math.cos(a) * 0.27, 0.015, Math.sin(a) * 0.27).drag(0.86).spin(5).live(14, 10); }
            for (int i = 0; i < 5; i++) { mote(Motes.FLAT, Paint.DUST, spot.add(Motes.ball(0.5)).addVector(0, 0.4, 0)).color(dust(), -1).shaded(0).size(0.4, 0.8).alpha(0.38).speed(Motes.rnd(0.04), 0.04 + Motes.R.nextDouble() * 0.04, Motes.rnd(0.04)).drag(0.92).spin(3).live(18, 14); }
            int r = 4;
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    double far = Math.sqrt(x * x + z * z);
                    if (far > r + 0.3) { continue; }
                    double g = Staffs.ground(w, Math.floor(spot.x) + x + 0.5, spot.y + 1.2, Math.floor(spot.z) + z + 0.5, 4.4);
                    if (Double.isNaN(g)) { continue; }
                    BlockPos q = new BlockPos(Math.floor(spot.x) + x + 0.5, g - 0.05, Math.floor(spot.z) + z + 0.5);
                    IBlockState s = w.getBlockState(q);
                    if (!s.isFullCube() || s.getRenderType() != EnumBlockRenderType.MODEL || !w.isAirBlock(q.up()) && w.getBlockState(q.up()).isFullCube()) { continue; }
                    Wave c = new Wave();
                    c.p = q; c.s = s.getActualState(w, q); c.far = far;
                    wave.add(c);
                }
            }
            StaffClient.it.shake(spot, 1.1);
        }

        @Override void draw(Paint p) {
            if (!burst) {
                Vec3d q = mix(was, at, p.t).add(shown.scale(1 - soft((age + p.t) / 5)));
                boulder(p, q, (age + p.t) * 17, axis, stuff, 1.4, feet, 0);
                return;
            }
            float a = since + p.t;
            for (Wave c : wave) {
                double k = (a - c.far * 1.35) / 6;
                if (k <= 0 || k >= 1) { continue; }
                double up = Math.sin(k * Math.PI) * (0.8 - c.far * 0.13), lean = Math.sin(k * Math.PI) * 13 / Math.max(1, c.far);
                p.model(c.s, Frame.at(c.p.getX() + 0.5, c.p.getY() + 0.5 + up, c.p.getZ() + 0.5).turn((c.p.getZ() + 0.5 - spot.z) * lean, 0).turn((spot.x - c.p.getX() - 0.5) * lean, 2).size(0.999), c.p, p.light(c.p.getX() + 0.5, c.p.getY() + 1.2, c.p.getZ() + 0.5), 1);
            }
            for (Piece q : pieces) {
                double k = Math.min(1, q.life / 9.0) * q.size * 2;
                double t = q.lies ? 1 : p.t;
                Frame f = Frame.at(q.px + (q.x - q.px) * t, q.py + (q.y - q.py) * t, q.pz + (q.z - q.pz) * t).turn(q.turn * 0.6, 1).turn(q.lies ? Math.round(q.turn / 90) * 90 : q.turn + q.spin * t, 0).size(k);
                p.model(q.s, f, new BlockPos(spot), p.light(f.x, f.y + 0.3, f.z), 1);
            }
        }
    }
}
