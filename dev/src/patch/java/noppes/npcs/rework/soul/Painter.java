package noppes.npcs.rework.soul;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.block.*;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;

/** What an architect sees of his drawing: the land and the new blocks from a corner at a slant, or from above, with coordinates at the edges. */
final class Painter implements IBlockAccess {
    private final Board b;
    private final Land l;
    private final int cut;

    private Painter(Board b, int cut) { this.b = b; this.l = b.land; this.cut = cut; }

    /** box: x0 z0 x1 z1 of what to show. cut: nothing above this height is shown, to look into rooms. */
    static byte[] png(Board b, String from, int[] box, int cut) {
        Painter p = new Painter(b, cut);
        BufferedImage i = from.equals("top") ? p.top(box) : p.slant(from, box);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        try { javax.imageio.ImageIO.write(i, "png", o); } catch (IOException never) { throw new IllegalStateException(never); }
        return o.toByteArray();
    }

    private IBlockState at(int x, int y, int z) { return y > cut ? Blocks.AIR.getDefaultState() : b.at(x, y, z); }
    private static boolean full(IBlockState s) { return s.isFullCube() && s.getMaterial().blocksMovement() && s.getMaterial() != Material.GLASS; }

    private BufferedImage slant(String from, int[] box) {
        int turn = from.equals("sw") ? 1 : from.equals("nw") ? 2 : from.equals("ne") ? 3 : 0;
        int x0 = Math.max(-l.r, box[0]), z0 = Math.max(-l.r, box[1]), x1 = Math.min(l.r, box[2]), z1 = Math.min(l.r, box[3]), nx = x1 - x0 + 1, nz = z1 - z0 + 1;
        int na = (turn & 1) == 0 ? nx : nz, nb = (turn & 1) == 0 ? nz : nx;
        int lo = 999, hi = -999;
        for (int x = x0; x <= x1; x += 2) { for (int z = z0; z <= z1; z += 2) { lo = Math.min(lo, l.g(x, z)); hi = Math.max(hi, l.g(x, z) + 2); } }
        lo -= 2;
        for (int x = x0; x <= x1; x++) { for (int z = z0; z <= z1; z++) { for (int y = hi + 1; y <= Math.min(cut, hi + 90); y++) { if (b.drawn(x, y, z) != null && b.drawn(x, y, z).getMaterial() != Material.AIR || l.built(x, z) && l.at(x, y, z).getMaterial() != Material.AIR) { hi = y; } } } }
        double s = Math.max(2.5, Math.min(14, Math.min(1300.0 / (na + nb), 950.0 / ((na + nb) * 0.5 + (hi - lo) * 1.1))));
        int W = (int) ((na + nb) * s) + 60, H = (int) ((na + nb) * s * 0.5 + (hi - lo + 2) * s * 1.1) + 60;
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        if (s > 4) { g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON); }
        g.setColor(new Color(168, 198, 226));
        g.fillRect(0, 0, W, H);
        double ox = nb * s + 30, oy = 30;
        for (int a = 0; a < na; a++) { for (int c = 0; c < nb; c++) {
            int x = turn == 0 ? x0 + a : turn == 1 ? x1 - c : turn == 2 ? x1 - a : x0 + c, z = turn == 0 ? z0 + c : turn == 1 ? z0 + a : turn == 2 ? z1 - c : z1 - a;
            for (int y = lo; y <= hi; y++) {
                IBlockState t = at(x, y, z);
                if (t.getMaterial() == Material.AIR) { continue; }
                int[] pa = step(turn, 1, 0), pb = step(turn, 0, 1);
                if (y < hi && a < na - 1 && c < nb - 1 && full(at(x, y + 1, z)) && full(at(x + pa[0], y, z + pa[1])) && full(at(x + pb[0], y, z + pb[1]))) { continue; }
                IBlockState d = b.drawn(x, y, z);
                cube(g, x, y, z, t, turn, ox + (a - c) * s, oy + (a + c) * s * 0.5 + (hi - y) * s * 1.1, s, d != null && d.getMaterial() != Material.AIR, shade(x, y, z));
            }
        } }
        // Numbers along the two near edges.
        g.setFont(new Font("SansSerif", Font.BOLD, 13));
        int every = na + nb > 160 ? 20 : 10;
        for (int a = 0; a < na; a++) { boolean ns = (turn & 1) == 1; int v = turn == 0 ? x0 + a : turn == 1 ? z0 + a : turn == 2 ? x1 - a : z1 - a; if (Math.floorMod(v, every) == 0) { mark(g, (ns ? "z" : "x") + v, ox + (a - nb) * s, oy + (a + nb) * s * 0.5 + (hi - lo) * s * 1.1); } }
        for (int c = 0; c < nb; c++) { boolean ns = (turn & 1) == 0; int v = turn == 0 ? z0 + c : turn == 1 ? x1 - c : turn == 2 ? z1 - c : x0 + c; if (Math.floorMod(v, every) == 0) { mark(g, (ns ? "z" : "x") + v, ox + (na - c) * s, oy + (na + c) * s * 0.5 + (hi - lo) * s * 1.1); } }
        g.drawString("seen from the " + (turn == 0 ? "south-east (right face looks east, left face south)" : turn == 1 ? "south-west (right face looks south, left face west)" : turn == 2 ? "north-west (right face looks west, left face north)" : "north-east (right face looks north, left face east)"), 12, 18);
        g.dispose();
        return img;
    }
    private static int[] step(int turn, int a, int c) { return turn == 0 ? new int[] {a, c} : turn == 1 ? new int[] {-c, a} : turn == 2 ? new int[] {-a, -c} : new int[] {c, -a}; }
    private static void mark(Graphics2D g, String t, double x, double y) { g.setColor(new Color(30, 30, 40)); g.drawString(t, (int) x - 12, (int) Math.min(y + 14, 4000)); }

    /** Under a roof or a tree it is darker. */
    private double shade(int x, int y, int z) { for (int k = 1; k <= 7; k++) { IBlockState t = at(x, y + k, z); if (full(t) || t.getMaterial() == Material.LEAVES) { return k < 3 ? 0.78 : 0.88; } } return 1; }

    private static Color c(int rgb, double k) { return new Color((int) Math.min(255, (rgb >> 16 & 255) * k), (int) Math.min(255, (rgb >> 8 & 255) * k), (int) Math.min(255, (rgb & 255) * k)); }

    private void cube(Graphics2D g, int x, int y, int z, IBlockState t, int turn, double sx, double sy, double s, boolean ours, double shade) {
        int rgb = colour(t);
        if (!ours) { int m = ((rgb >> 16 & 255) + (rgb >> 8 & 255) + (rgb & 255)) / 3; rgb = mixed(rgb, m, 0.3); }
        // Every block a little different, or a wall is one flat patch.
        double k = shade * (0.95 + 0.1 * ((x * 73856093 ^ y * 19349663 ^ z * 83492791) >>> 5 & 15) / 15.0);
        Block bl = t.getBlock();
        AxisAlignedBB[] boxes;
        if (bl instanceof BlockStairs) {
            boolean top = t.getValue(BlockStairs.HALF) == BlockStairs.EnumHalf.TOP;
            EnumFacing f = t.getValue(BlockStairs.FACING);
            AxisAlignedBB back = f == EnumFacing.EAST ? new AxisAlignedBB(0.5, 0, 0, 1, 1, 1) : f == EnumFacing.WEST ? new AxisAlignedBB(0, 0, 0, 0.5, 1, 1) : f == EnumFacing.SOUTH ? new AxisAlignedBB(0, 0, 0.5, 1, 1, 1) : new AxisAlignedBB(0, 0, 0, 1, 1, 0.5);
            boxes = new AxisAlignedBB[] {top ? new AxisAlignedBB(0, 0.5, 0, 1, 1, 1) : new AxisAlignedBB(0, 0, 0, 1, 0.5, 1), back};
        } else if (t.getMaterial().isLiquid()) { boxes = new AxisAlignedBB[] {new AxisAlignedBB(0, 0, 0, 1, 0.9, 1)}; }
        else if (bl instanceof BlockFence || bl instanceof BlockWall) { double w = bl instanceof BlockWall ? 0.27 : 0.36; boxes = new AxisAlignedBB[] {new AxisAlignedBB(w, 0, w, 1 - w, 1, 1 - w)}; if (s >= 5) { boxes = joined(boxes[0], x, y, z, bl); } }
        else if (bl instanceof BlockTorch) { boxes = new AxisAlignedBB[] {new AxisAlignedBB(0.35, 0.1, 0.35, 0.65, 0.75, 0.65)}; }
        else if (bl instanceof BlockBush) { boxes = new AxisAlignedBB[] {new AxisAlignedBB(0.25, 0, 0.25, 0.75, 0.6, 0.75)}; }
        else { AxisAlignedBB q; try { q = t.getBoundingBox(this, new BlockPos(x, y, z)); } catch (RuntimeException odd) { q = Block.FULL_BLOCK_AABB; } boxes = new AxisAlignedBB[] {q}; }
        for (AxisAlignedBB q : boxes) {
            double a0, a1, b0, b1;
            switch (turn) { case 0: a0 = q.minX; a1 = q.maxX; b0 = q.minZ; b1 = q.maxZ; break; case 1: a0 = q.minZ; a1 = q.maxZ; b0 = 1 - q.maxX; b1 = 1 - q.minX; break; case 2: a0 = 1 - q.maxX; a1 = 1 - q.minX; b0 = 1 - q.maxZ; b1 = 1 - q.minZ; break; default: a0 = 1 - q.maxZ; a1 = 1 - q.minZ; b0 = q.minX; b1 = q.maxX; }
            double lo = (1 - q.minY) * s * 1.1, hi = (1 - q.maxY) * s * 1.1;
            boolean lines = s >= 6 && bl instanceof BlockPlanks;
            face(g, c(rgb, k), sx, sy, s, false, a0, b0, hi, a1, b0, hi, a1, b1, hi, a0, b1, hi);
            face(g, c(rgb, k * 0.76), sx, sy, s, lines, a0, b1, hi, a1, b1, hi, a1, b1, lo, a0, b1, lo);
            face(g, c(rgb, k * 0.58), sx, sy, s, lines, a1, b0, hi, a1, b1, hi, a1, b1, lo, a1, b0, lo);
        }
    }
    private AxisAlignedBB[] joined(AxisAlignedBB post, int x, int y, int z, Block bl) {
        AxisAlignedBB q = post;
        java.util.List<AxisAlignedBB> r = new java.util.ArrayList<AxisAlignedBB>();
        if (link(x - 1, y, z, bl)) { r.add(new AxisAlignedBB(0, 0.4, 0.42, 0.5, 0.9, 0.58)); }
        if (link(x, y, z - 1, bl)) { r.add(new AxisAlignedBB(0.42, 0.4, 0, 0.58, 0.9, 0.5)); }
        r.add(q);
        if (link(x + 1, y, z, bl)) { r.add(new AxisAlignedBB(0.5, 0.4, 0.42, 1, 0.9, 0.58)); }
        if (link(x, y, z + 1, bl)) { r.add(new AxisAlignedBB(0.42, 0.4, 0.5, 0.58, 0.9, 1)); }
        return r.toArray(new AxisAlignedBB[0]);
    }
    private boolean link(int x, int y, int z, Block bl) { IBlockState t = at(x, y, z); return t.getBlock().getClass() == bl.getClass() || full(t); }

    private static void face(Graphics2D g, Color c, double sx, double sy, double s, boolean lines, double... v) {
        Polygon p = new Polygon();
        for (int i = 0; i < v.length; i += 3) { p.addPoint((int) Math.round(sx + (v[i] - v[i + 1]) * s), (int) Math.round(sy + (v[i] + v[i + 1]) * s * 0.5 + v[i + 2])); }
        g.setColor(c);
        g.fillPolygon(p);
        if (s >= 7) { g.setStroke(new BasicStroke(0.6F)); g.setColor(c.darker()); g.drawLine(p.xpoints[3], p.ypoints[3], p.xpoints[2], p.ypoints[2]); if (lines) { g.drawLine((p.xpoints[0] + p.xpoints[3]) / 2, (p.ypoints[0] + p.ypoints[3]) / 2, (p.xpoints[1] + p.xpoints[2]) / 2, (p.ypoints[1] + p.ypoints[2]) / 2); } }
    }

    private BufferedImage top(int[] box) {
        int x0 = Math.max(-l.r, box[0]), z0 = Math.max(-l.r, box[1]), x1 = Math.min(l.r, box[2]), z1 = Math.min(l.r, box[3]);
        int s = Math.max(4, Math.min(16, 1000 / Math.max(x1 - x0 + 1, z1 - z0 + 1))), W = (x1 - x0 + 1) * s + 50, H = (z1 - z0 + 1) * s + 40;
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(235, 232, 222));
        g.fillRect(0, 0, W, H);
        int[][] h = new int[x1 - x0 + 2][z1 - z0 + 2];
        for (int z = z0; z <= z1; z++) { for (int x = x0; x <= x1; x++) {
            int y = Math.min(cut, Math.max(l.high(), 120));
            while (y > l.low() && at(x, y, z).getMaterial() == Material.AIR) { y--; }
            IBlockState t = at(x, y, z);
            int rgb = colour(t);
            boolean ours = false;
            for (int k = 0; k < 4 && !ours; k++) { IBlockState d = b.drawn(x, y - k, z); ours = d != null && d.getMaterial() != Material.AIR; }
            if (!ours) { int m = ((rgb >> 16 & 255) + (rgb >> 8 & 255) + (rgb & 255)) / 3; rgb = mixed(rgb, m, 0.35); }
            h[x - x0 + 1][z - z0 + 1] = y;
            double k = 1;
            if (x > x0) { k += Math.max(-0.25, Math.min(0.2, (y - h[x - x0][z - z0 + 1]) * 0.06)); }
            if (z > z0) { k += Math.max(-0.25, Math.min(0.2, (y - h[x - x0 + 1][z - z0]) * 0.06)); }
            g.setColor(c(rgb, k));
            g.fillRect(45 + (x - x0) * s, 25 + (z - z0) * s, s, s);
        } }
        g.setFont(new Font("SansSerif", Font.BOLD, 12));
        for (int x = x0; x <= x1; x++) { if (Math.floorMod(x, 10) == 0) { g.setColor(new Color(0, 0, 0, 60)); g.drawLine(45 + (x - x0) * s, 25, 45 + (x - x0) * s, H - 15); g.setColor(Color.BLACK); g.drawString("x" + x, 45 + (x - x0) * s - 8, 18); } }
        for (int z = z0; z <= z1; z++) { if (Math.floorMod(z, 10) == 0) { g.setColor(new Color(0, 0, 0, 60)); g.drawLine(45, 25 + (z - z0) * s, W - 5, 25 + (z - z0) * s); g.setColor(Color.BLACK); g.drawString("z" + z, 6, 25 + (z - z0) * s + 5); } }
        g.dispose();
        return img;
    }

    // ---- colours: what the textures look like from afar

    private static final Map<String, Integer> NAMED = new HashMap<String, Integer>();
    private static void n(int rgb, String... names) { for (String s : names) { NAMED.put(s, rgb); } }
    static {
        n(0x7DA74E, "grass", "tallgrass", "double_plant"); n(0x866043, "dirt", "farmland"); n(0x947A45, "grass_path"); n(0x7D7D7D, "stone"); n(0x7F7C7A, "cobblestone", "stone_stairs", "cobblestone_wall"); n(0x67795F, "mossy_cobblestone"); n(0x7A7979, "stonebrick", "stone_brick_stairs");
        n(0x837F7E, "gravel"); n(0xDBD3A0, "sand", "sandstone", "sandstone_stairs"); n(0xA55A2A, "red_sandstone", "red_sandstone_stairs"); n(0x976251, "brick_block", "brick_stairs"); n(0x2C161A, "nether_brick", "nether_brick_stairs", "nether_brick_fence"); n(0xECE9E2, "quartz_block", "quartz_stairs");
        n(0xA2824E, "oak_stairs", "fence", "fence_gate", "wooden_door"); n(0x72543A, "spruce_stairs", "spruce_fence", "spruce_fence_gate", "spruce_door"); n(0xC0AF79, "birch_stairs", "birch_fence", "birch_fence_gate", "birch_door"); n(0xA07351, "jungle_stairs", "jungle_fence", "jungle_fence_gate", "jungle_door"); n(0xA85A32, "acacia_stairs", "acacia_fence", "acacia_fence_gate", "acacia_door"); n(0x422B14, "dark_oak_stairs", "dark_oak_fence", "dark_oak_fence_gate", "dark_oak_door");
        n(0xFFE070, "glowstone", "sea_lantern", "lit_redstone_lamp"); n(0xFFB030, "torch", "lit_pumpkin"); n(0xBFE3F0, "glass", "glass_pane"); n(0x3F62C8, "water", "flowing_water"); n(0x86663A, "trapdoor", "ladder", "chest", "crafting_table", "bookshelf"); n(0xB59A1F, "hay_block"); n(0xF0FAFA, "snow", "snow_layer"); n(0xDCDCDC, "iron_block", "iron_bars"); n(0x606060, "furnace", "anvil"); n(0x4F7F35, "vine", "waterlily"); n(0xA02020, "bed", "red_flower"); n(0xE0D030, "yellow_flower"); n(0x956B49, "hardened_clay");
    }
    private static final int[] WOOD = {0xA2824E, 0x72543A, 0xC0AF79, 0xA07351, 0xA85A32, 0x422B14}, BARK = {0x6B5434, 0x3B2612, 0xD5D3CB, 0x57441A, 0x686159, 0x3C2E1A}, LEAVES = {0x4E7F2C, 0x3D6142, 0x6A8C4B, 0x3F8A1E, 0x5F8F22, 0x3F6A20};
    private static final int[] DYES = {0xE9ECEC, 0xF07613, 0xBD44B3, 0x3AAFD9, 0xF8C627, 0x70B919, 0xED8DAC, 0x3E4447, 0x8E8E86, 0x158991, 0x792AAC, 0x35399D, 0x724728, 0x546D1B, 0xA12722, 0x141519};
    private static final int[] CLAYS = {0xD1B1A1, 0xA15325, 0x95576C, 0x706C8A, 0xBA8524, 0x677535, 0xA14D4E, 0x392A23, 0x876A61, 0x565A5B, 0x764656, 0x4A3B5B, 0x4D3323, 0x4C532A, 0x8E3C2E, 0x251610};
    private static final Map<IBlockState, Integer> KNOWN = new IdentityHashMap<IBlockState, Integer>();

    private static int mixed(int a, int grey, double k) { int r = (int) ((a >> 16 & 255) * (1 - k) + grey * k), g = (int) ((a >> 8 & 255) * (1 - k) + grey * k), b = (int) ((a & 255) * (1 - k) + grey * k); return r << 16 | g << 8 | b; }

    @SuppressWarnings("deprecation")
    static synchronized int colour(IBlockState s) {
        Integer k = KNOWN.get(s);
        if (k != null) { return k; }
        Block b = s.getBlock();
        String n = Block.REGISTRY.getNameForObject(b).getResourcePath();
        int m;
        try { m = b.getMetaFromState(s); } catch (RuntimeException odd) { m = 0; }
        Integer c = NAMED.get(n);
        if (b instanceof BlockPlanks || b instanceof BlockWoodSlab) { c = WOOD[Math.min(5, m & 7)]; }
        else if (b == Blocks.LOG || b == Blocks.LOG2) { c = BARK[(b == Blocks.LOG2 ? 4 : 0) + (m & 3)]; }
        else if (b == Blocks.LEAVES || b == Blocks.LEAVES2) { c = LEAVES[(b == Blocks.LEAVES2 ? 4 : 0) + (m & 3) & 7]; }
        else if (b == Blocks.STAINED_HARDENED_CLAY) { c = CLAYS[m & 15]; }
        else if (b instanceof BlockColored || b == Blocks.CARPET || b == Blocks.STAINED_GLASS || b == Blocks.STAINED_GLASS_PANE || b == Blocks.CONCRETE_POWDER) { c = DYES[m & 15]; }
        else if (b == Blocks.STONE) { c = new int[] {0x7D7D7D, 0x99705D, 0x9F6B58, 0xB4B4B6, 0xB7B7B9, 0x828283, 0x848586, 0x7D7D7D}[m & 7]; }
        else if (b == Blocks.STONEBRICK) { c = m == 1 ? 0x72786A : 0x7A7979; }
        else if (b instanceof BlockStoneSlab) { c = new int[] {0x9F9F9F, 0xD8CB9B, 0x9A7D4D, 0x7F7C7A, 0x976251, 0x7A7979, 0x2C161A, 0xECE9E2}[m & 7]; }
        if (c == null) { try { c = s.getMaterial().getMaterialMapColor().colorValue; } catch (RuntimeException odd) { c = 0; } if (c == 0) { c = 0x909090; } }
        KNOWN.put(s, c);
        return c;
    }

    // ---- the land as the blocks see it
    @Override public TileEntity getTileEntity(BlockPos p) { return null; }
    @Override public int getCombinedLight(BlockPos p, int l) { return 15 << 20; }
    @Override public IBlockState getBlockState(BlockPos p) { return b.at(p.getX(), p.getY(), p.getZ()); }
    @Override public boolean isAirBlock(BlockPos p) { return getBlockState(p).getMaterial() == Material.AIR; }
    @Override public Biome getBiome(BlockPos p) { return Biomes.PLAINS; }
    @Override public int getStrongPower(BlockPos p, EnumFacing f) { return 0; }
    @Override public WorldType getWorldType() { return WorldType.DEFAULT; }
    @Override public boolean isSideSolid(BlockPos p, EnumFacing side, boolean other) { return getBlockState(p).isFullCube(); }
}
