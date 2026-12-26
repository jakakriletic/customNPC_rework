package noppes.npcs.rework.slave;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.block.*;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** A picture of a plan on its land, seen from above at a slant, so that whoever has no game open can judge it too. */
final class Picture {
    private Picture() { }

    static void write(World w, Plan p, boolean world, int turns, File f) {
        Map<Long, IBlockState> cells = new HashMap<Long, IBlockState>();
        if (!world) { for (int i = 0; i < p.what.length; i++) { cells.put(p.at[i], p.state(i)); } }
        int x0 = p.x0 - 6, x1 = p.x1 + 6, z0 = p.z0 - 6, z1 = p.z1 + 6, lots = Integer.MAX_VALUE;
        for (Plan.Lot l : p.lots) { if (l.feet > 0) { lots = Math.min(lots, l.feet); } }
        int y0 = Math.max(1, lots - 6), y1 = Math.min(255, p.y1 + 3);
        Rotation r = Rotation.values()[turns & 3];
        int nx = x1 - x0 + 1, nz = z1 - z0 + 1, ax = (turns & 1) == 0 ? nx : nz, az = (turns & 1) == 0 ? nz : nx;
        double s = Math.max(3, Math.min(9, 2400.0 / (ax + az)));
        int W = (int) ((ax + az) * s) + 20, H = (int) ((ax + az) * s * 0.5 + (y1 - y0 + 2) * s * 1.1) + 20;
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(150, 185, 220));
        g.fillRect(0, 0, W, H);
        for (int a = 0; a < ax; a++) { for (int b = 0; b < az; b++) { for (int y = y0; y <= y1; y++) {
            int x, z;
            switch (r) { case NONE: x = x0 + a; z = z0 + b; break; case CLOCKWISE_90: x = x0 + b; z = z1 - a; break; case CLOCKWISE_180: x = x1 - a; z = z1 - b; break; default: x = x1 - b; z = z0 + a; }
            BlockPos q = new BlockPos(x, y, z);
            IBlockState t = at(w, cells, q);
            if (t.getMaterial() == Material.AIR) { continue; }
            // Only what can be seen from the front.
            if (y < y1 && full(at(w, cells, q.up())) && full(at(w, cells, step(q, r, 1, 0))) && full(at(w, cells, step(q, r, 0, 1)))) { continue; }
            cube(g, w, q, t, r, az * s + 10 + (a - b) * s, 10 + (a + b) * s * 0.5 + (y1 - y) * s * 1.1, s);
        } } }
        g.dispose();
        try { javax.imageio.ImageIO.write(img, "png", f); } catch (IOException e) { throw new IllegalStateException(e); }
    }
    private static BlockPos step(BlockPos q, Rotation r, int a, int b) { switch (r) { case NONE: return q.add(a, 0, b); case CLOCKWISE_90: return q.add(b, 0, -a); case CLOCKWISE_180: return q.add(-a, 0, -b); default: return q.add(-b, 0, a); } }
    private static IBlockState at(World w, Map<Long, IBlockState> cells, BlockPos p) { IBlockState s = cells.get(p.toLong()); return s != null ? s : w.isBlockLoaded(p) ? w.getBlockState(p) : net.minecraft.init.Blocks.AIR.getDefaultState(); }
    private static boolean full(IBlockState s) { return s.isFullCube() && s.getMaterial().blocksMovement() && s.getMaterial() != Material.GLASS; }

    private static void cube(Graphics2D g, World w, BlockPos p, IBlockState t, Rotation r, double sx, double sy, double s) {
        int rgb;
        try { rgb = t.getMapColor(w, p).colorValue; } catch (RuntimeException odd) { rgb = 0x808080; }
        Block b = t.getBlock();
        if (b == net.minecraft.init.Blocks.GLOWSTONE) { rgb = 0xFFE070; } else if (b instanceof BlockTorch) { rgb = 0xFFC040; } else if (rgb == 0) { rgb = t.getMaterial() == Material.GLASS || b instanceof BlockPane ? 0xBFE3F0 : 0x909090; }
        AxisAlignedBB[] boxes;
        if (b instanceof BlockStairs) {
            boolean top = t.getValue(BlockStairs.HALF) == BlockStairs.EnumHalf.TOP;
            EnumFacing f = t.getValue(BlockStairs.FACING);
            AxisAlignedBB back = f == EnumFacing.EAST ? new AxisAlignedBB(0.5, 0, 0, 1, 1, 1) : f == EnumFacing.WEST ? new AxisAlignedBB(0, 0, 0, 0.5, 1, 1) : f == EnumFacing.SOUTH ? new AxisAlignedBB(0, 0, 0.5, 1, 1, 1) : new AxisAlignedBB(0, 0, 0, 1, 1, 0.5);
            boxes = new AxisAlignedBB[] {top ? new AxisAlignedBB(0, 0.5, 0, 1, 1, 1) : new AxisAlignedBB(0, 0, 0, 1, 0.5, 1), back};
        } else if (t.getMaterial().isLiquid()) { boxes = new AxisAlignedBB[] {new AxisAlignedBB(0, 0, 0, 1, 0.9, 1)}; }
        else if (b instanceof BlockFence || b instanceof BlockWall) { boxes = new AxisAlignedBB[] {new AxisAlignedBB(0.35, 0, 0.35, 0.65, 1, 0.65)}; }
        else { AxisAlignedBB q; try { q = t.getBoundingBox(w, p); } catch (RuntimeException odd) { q = Block.FULL_BLOCK_AABB; } boxes = new AxisAlignedBB[] {q}; }
        for (AxisAlignedBB q : boxes) {
            double a0, a1, b0, b1;
            switch (r) { case NONE: a0 = q.minX; a1 = q.maxX; b0 = q.minZ; b1 = q.maxZ; break; case CLOCKWISE_90: a0 = 1 - q.maxZ; a1 = 1 - q.minZ; b0 = q.minX; b1 = q.maxX; break; case CLOCKWISE_180: a0 = 1 - q.maxX; a1 = 1 - q.minX; b0 = 1 - q.maxZ; b1 = 1 - q.minZ; break; default: a0 = q.minZ; a1 = q.maxZ; b0 = 1 - q.maxX; b1 = 1 - q.minX; }
            double lo = (1 - q.minY) * s * 1.1, hi = (1 - q.maxY) * s * 1.1;
            face(g, rgb, 1.0, sx, sy, s, a0, b0, hi, a1, b0, hi, a1, b1, hi, a0, b1, hi);
            face(g, rgb, 0.72, sx, sy, s, a0, b1, hi, a1, b1, hi, a1, b1, lo, a0, b1, lo);
            face(g, rgb, 0.55, sx, sy, s, a1, b0, hi, a1, b1, hi, a1, b1, lo, a1, b0, lo);
        }
    }
    private static void face(Graphics2D g, int rgb, double k, double sx, double sy, double s, double... v) {
        Polygon p = new Polygon();
        for (int i = 0; i < v.length; i += 3) { p.addPoint((int) Math.round(sx + (v[i] - v[i + 1]) * s), (int) Math.round(sy + (v[i] + v[i + 1]) * s * 0.5 + v[i + 2])); }
        g.setColor(new Color((int) ((rgb >> 16 & 255) * k), (int) ((rgb >> 8 & 255) * k), (int) ((rgb & 255) * k)));
        g.fillPolygon(p);
    }
}
