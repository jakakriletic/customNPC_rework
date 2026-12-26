package noppes.npcs.rework.soul;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;

/**
 * A copy of a piece of the world for an architect. It is taken chunk by chunk on the server thread and read by others afterwards, so nobody waits for him.
 * Coordinates are his own: x to the east, z to the south, 0 0 in the middle; y 0 is where the feet stand in the middle.
 */
final class Land {
    static final int DEEP = 16;
    final int cx, cy, cz, r, dim;
    private final int w, y0;
    private int high;
    private final IBlockState[][] cols;
    /** Feet level of the natural ground, and what lies on top of it; whether people built there. */
    final int[][] g;
    final boolean[][] wet, built;
    final byte[][] tree;
    private final ArrayDeque<int[]> todo = new ArrayDeque<int[]>();
    /** What people have built, as boxes: x0 z0 x1 z1 low high blocks. */
    final List<int[]> houses = new ArrayList<int[]>();
    volatile boolean ready;

    Land(WorldServer world, BlockPos c, int radius) {
        cx = c.getX(); cz = c.getZ(); r = radius; dim = world.provider.getDimension();
        w = 2 * r + 1;
        cols = new IBlockState[w * w][];
        g = new int[w][w]; wet = new boolean[w][w]; built = new boolean[w][w]; tree = new byte[w][w];
        cy = noppes.npcs.rework.slave.Foreman.ground(world, cx, cz);
        y0 = Math.max(1, cy - 40);
        for (int x = cx - r >> 4; x <= cx + r >> 4; x++) { for (int z = cz - r >> 4; z <= cz + r >> 4; z++) { todo.add(new int[] {x, z}); } }
    }

    /** Flat grass without a world, for tests. */
    Land(int radius) {
        cx = cz = dim = 0; cy = 64; r = radius; w = 2 * r + 1; y0 = 24;
        cols = new IBlockState[w * w][];
        g = new int[w][w]; wet = new boolean[w][w]; built = new boolean[w][w]; tree = new byte[w][w];
        IBlockState[] c = new IBlockState[40];
        for (int i = 0; i < 40; i++) { c[i] = i == 39 ? Blocks.GRASS.getDefaultState() : i > 35 ? Blocks.DIRT.getDefaultState() : Blocks.STONE.getDefaultState(); }
        java.util.Arrays.fill(cols, c);
        high = -1; ready = true;
    }

    /** For tests: these blocks stand in it. */
    void stand(List<java.util.Map.Entry<BlockPos, IBlockState>> cells) {
        for (java.util.Map.Entry<BlockPos, IBlockState> e : cells) {
            int x = e.getKey().getX() - cx, k = e.getKey().getY() - y0, z = e.getKey().getZ() - cz, i = (x + r) * w + z + r;
            IBlockState[] c = java.util.Arrays.copyOf(cols[i], Math.max(cols[i].length, k + 1));
            for (int j = cols[i].length; j < c.length; j++) { if (c[j] == null) { c[j] = Blocks.AIR.getDefaultState(); } }
            c[k] = e.getValue();
            cols[i] = c;
            built[x + r][z + r] |= manmade(e.getValue());
        }
    }

    /** Blocks of an earlier drawing that stand in the world already, by their own coordinates x y z: they are no obstacle to its new version. */
    final List<int[]> ours = new ArrayList<int[]>();
    /** The land as it would be without what was built after that drawing. */
    void without(List<java.util.Map.Entry<BlockPos, IBlockState>> cells) {
        java.util.Set<Long> gone = new java.util.HashSet<Long>();
        java.util.Set<Integer> touched = new java.util.HashSet<Integer>();
        for (java.util.Map.Entry<BlockPos, IBlockState> e : cells) {
            int x = e.getKey().getX() - cx, y = e.getKey().getY() - cy, z = e.getKey().getZ() - cz;
            Block b = e.getValue().getBlock();
            // Earth and sand of a footing are ground to him.
            if (!in(x, z) || b == Blocks.AIR || e.getValue().getMaterial() == Material.GROUND || e.getValue().getMaterial() == Material.GRASS || e.getValue().getMaterial() == Material.SAND || at(x, y, z).getBlock() != b) { continue; }
            int i = (x + r) * w + z + r, k = y + cy - y0;
            if (k < 0 || k >= cols[i].length) { continue; }
            if (!touched.contains(i)) { cols[i] = cols[i].clone(); touched.add(i); }
            cols[i][k] = Blocks.AIR.getDefaultState();
            ours.add(new int[] {x, y, z});
            gone.add(e.getKey().toLong());
        }
        // Where it stood in the water, there is water.
        ArrayDeque<int[]> q = new ArrayDeque<int[]>(ours);
        while (!q.isEmpty()) {
            int[] p = q.poll();
            if (at(p[0], p[1], p[2]).getMaterial() != Material.AIR || !gone.contains(new BlockPos(p[0] + cx, p[1] + cy, p[2] + cz).toLong())) { continue; }
            boolean wet = false;
            for (int[] d : new int[][] {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}}) { wet |= in(p[0] + d[0], p[2] + d[2]) && at(p[0] + d[0], p[1] + d[1], p[2] + d[2]).getMaterial() == Material.WATER; }
            if (!wet) { continue; }
            cols[(p[0] + r) * w + p[2] + r][p[1] + cy - y0] = Blocks.WATER.getDefaultState();
            for (int[] d : new int[][] {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, -1, 0}}) { q.add(new int[] {p[0] + d[0], p[1] + d[1], p[2] + d[2]}); }
        }
        for (int i : touched) {
            int a = i / w, b = i % w, x = a - r, z = b - r, y = g[a][b];
            while (y + cy > y0 && (at(x, y - 1, z).getMaterial() == Material.AIR || at(x, y - 1, z).getMaterial() == Material.PLANTS)) { y--; }
            for (int k = y; at(x, k, z).getMaterial().isLiquid(); k++) { y = k + 1; }
            g[a][b] = y;
            wet[a][b] = at(x, y - 1, z).getMaterial().isLiquid();
            boolean made = false, wood = false;
            for (int k = y - 1; k + cy - y0 < cols[i].length; k++) { IBlockState s = at(x, k, z); made |= manmade(s); wood |= s.getBlock() instanceof net.minecraft.block.BlockLog || s.getMaterial() == Material.LEAVES; }
            built[a][b] = made;
            if (!wood) { tree[a][b] = 0; }
        }
        houses.clear();
        houses();
    }

    /** Copies the next chunk. True when all is there. */
    boolean take(WorldServer world) {
        int[] k = todo.poll();
        if (k == null) { if (!ready) { houses(); ready = true; } return true; }
        Chunk c = world.getChunkFromChunkCoords(k[0], k[1]);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int top = Math.min(255, c.getTopFilledSegment() + 16);
        for (int x = Math.max(k[0] << 4, cx - r); x <= Math.min((k[0] << 4) + 15, cx + r); x++) {
            for (int z = Math.max(k[1] << 4, cz - r); z <= Math.min((k[1] << 4) + 15, cz + r); z++) {
                int gy = noppes.npcs.rework.slave.Foreman.ground(world, x, z), i = x - cx + r, j = z - cz + r;
                g[i][j] = gy - cy;
                int from = Math.max(1, Math.min(y0, gy - DEEP)), to = top;
                while (to > from && c.getBlockState(p.setPos(x, to, z)).getMaterial() == Material.AIR) { to--; }
                IBlockState[] col = new IBlockState[to - y0 + 1 > 0 ? to - y0 + 1 : 0];
                int logs = 0;
                boolean made = false;
                for (int y = y0; y <= to; y++) {
                    IBlockState s = c.getBlockState(p.setPos(x, y, z));
                    col[y - y0] = s;
                    if (y >= gy - 1) { if (s.getBlock() instanceof net.minecraft.block.BlockLog || s.getMaterial() == Material.LEAVES) { logs++; } }
                    if (y >= gy - 1 && manmade(s)) { made = true; }
                }
                cols[i * w + j] = col;
                high = Math.max(high, to - cy);
                IBlockState s = world.getBlockState(p.setPos(x, gy - 1, z));
                wet[i][j] = s.getMaterial().isLiquid();
                built[i][j] = made;
                tree[i][j] = (byte) (logs == 0 ? 0 : noppes.npcs.rework.slave.Foreman.trunk(world, x, gy, z) ? 2 : 1);
            }
        }
        return false;
    }

    /** Hardly anything of this grows or lies about by itself. */
    static boolean manmade(IBlockState s) {
        Block b = s.getBlock();
        Material m = s.getMaterial();
        if (m == Material.AIR || m == Material.LEAVES || m == Material.PLANTS || m == Material.VINE || m.isLiquid() || b instanceof net.minecraft.block.BlockLog) { return false; }
        return b instanceof net.minecraft.block.BlockPlanks || b instanceof net.minecraft.block.BlockStairs || b instanceof net.minecraft.block.BlockSlab || b instanceof net.minecraft.block.BlockFence || b instanceof net.minecraft.block.BlockFenceGate || b instanceof net.minecraft.block.BlockWall || b instanceof net.minecraft.block.BlockDoor || b instanceof net.minecraft.block.BlockPane || b instanceof net.minecraft.block.BlockTorch
                || b instanceof net.minecraft.block.BlockContainer || b == Blocks.COBBLESTONE || b == Blocks.STONEBRICK || b == Blocks.BRICK_BLOCK || b == Blocks.NETHER_BRICK || b == Blocks.QUARTZ_BLOCK || b == Blocks.GLASS || b == Blocks.STAINED_GLASS || b == Blocks.GLOWSTONE || b == Blocks.SEA_LANTERN || b == Blocks.GRASS_PATH || b == Blocks.FARMLAND
                || b == Blocks.BOOKSHELF || b == Blocks.CRAFTING_TABLE || b == Blocks.HAY_BLOCK || b == Blocks.CONCRETE || b == Blocks.WOOL || b == Blocks.CARPET || b == Blocks.LADDER || b == Blocks.TRAPDOOR || b == Blocks.IRON_BLOCK || b == Blocks.GOLD_BLOCK || b instanceof net.minecraft.block.BlockRailBase || b instanceof net.minecraft.block.BlockBed;
    }

    boolean in(int x, int z) { return x >= -r && x <= r && z >= -r && z <= r; }
    int g(int x, int z) { return in(x, z) ? g[x + r][z + r] : 0; }
    boolean wet(int x, int z) { return in(x, z) && wet[x + r][z + r]; }
    boolean built(int x, int z) { return in(x, z) && built[x + r][z + r]; }
    int tree(int x, int z) { return in(x, z) ? tree[x + r][z + r] : 0; }
    int high() { return high; }
    int low() { return y0 - cy; }

    IBlockState at(int x, int y, int z) {
        if (!in(x, z)) { return Blocks.AIR.getDefaultState(); }
        IBlockState[] c = cols[(x + r) * w + z + r];
        int k = y + cy - y0;
        return c == null || k >= c.length ? Blocks.AIR.getDefaultState() : k < 0 ? Blocks.STONE.getDefaultState() : c[k];
    }

    /** Columns that are built on and close together are one house. */
    private void houses() {
        boolean[][] seen = new boolean[w][w];
        for (int x = 0; x < w; x++) { for (int z = 0; z < w; z++) {
            if (seen[x][z] || !built[x][z] || path(x, z)) { continue; }
            int[] b = {x, z, x, z, 999, -999, 0};
            ArrayDeque<int[]> q = new ArrayDeque<int[]>();
            q.add(new int[] {x, z});
            seen[x][z] = true;
            while (!q.isEmpty()) {
                int[] p = q.poll();
                b[0] = Math.min(b[0], p[0]); b[1] = Math.min(b[1], p[1]); b[2] = Math.max(b[2], p[0]); b[3] = Math.max(b[3], p[1]); b[6]++;
                b[4] = Math.min(b[4], g[p[0]][p[1]]);
                int t = cols[p[0] * w + p[1]].length + y0 - cy;
                b[5] = Math.max(b[5], t);
                for (int i = -2; i <= 2; i++) { for (int k = -2; k <= 2; k++) { int a = p[0] + i, c = p[1] + k; if (a >= 0 && c >= 0 && a < w && c < w && !seen[a][c] && built[a][c] && !path(a, c)) { seen[a][c] = true; q.add(new int[] {a, c}); } } }
            }
            if (b[6] >= 6) { houses.add(new int[] {b[0] - r, b[1] - r, b[2] - r, b[3] - r, b[4], b[5], b[6]}); }
        } }
        java.util.Collections.sort(houses, new java.util.Comparator<int[]>() { @Override public int compare(int[] a, int[] b) { return b[6] - a[6]; } });
    }
    /** Only a path or a field: nothing stands there. */
    private boolean path(int x, int z) { IBlockState s = at(x - r, g[x][z] - 1, z - r), u = at(x - r, g[x][z], z - r); return (s.getBlock() == Blocks.GRASS_PATH || s.getBlock() == Blocks.FARMLAND || s.getBlock() == Blocks.GRAVEL) && !manmade(u); }

    /** The land as letters, one for every step x step cells: height, water, trees, houses. */
    String map(int x0, int z0, int x1, int z1, int step) {
        StringBuilder b = new StringBuilder();
        b.append("Rows go south, columns go east, one sign per ").append(step).append(step == 1 ? " block" : " blocks").append(". 0-9 = height of the ground above y=0, a-z = below it (a=-1), ~ water, T trunk, * leaves above, # something people built. First column x=").append(x0).append('\n');
        for (int z = z0; z <= z1; z += step) {
            b.append(String.format("%5d ", z));
            for (int x = x0; x <= x1; x += step) {
                char c = '?';
                if (in(x, z)) {
                    int h = g(x, z);
                    c = built(x, z) && !path(x + r, z + r) ? '#' : wet(x, z) ? '~' : tree(x, z) == 2 ? 'T' : h < 0 ? (char) ('a' + Math.min(25, -h - 1)) : h > 9 ? (char) ('A' + Math.min(18, h - 10)) : (char) ('0' + h);
                }
                b.append(c);
            }
            b.append('\n');
        }
        return b.toString();
    }

    /** Leaves near a trunk: a tree, not a beam. */
    boolean leafy(int x, int y, int z) {
        for (int k = 0; k <= 12; k++) { if (at(x, y + k, z).getMaterial() == Material.LEAVES) { return true; } }
        for (int a = -2; a <= 2; a++) { for (int b = -2; b <= 2; b++) { for (int k = 0; k <= 4; k += 2) { if (at(x + a, y + k, z + b).getMaterial() == Material.LEAVES) { return true; } } } }
        return false;
    }

    String about() {
        int lo = 999, hi = -999, water = 0, trees = 0;
        for (int x = 0; x < w; x++) { for (int z = 0; z < w; z++) { lo = Math.min(lo, g[x][z]); hi = Math.max(hi, g[x][z]); if (wet[x][z]) { water++; } if (tree[x][z] == 2) { trees++; } } }
        StringBuilder b = new StringBuilder();
        b.append("Area x and z from ").append(-r).append(" to ").append(r).append("; ground from y=").append(lo).append(" to y=").append(hi).append("; water on ").append(100 * water / (w * w)).append(" %; about ").append(trees).append(" trunks.\n");
        if (houses.isEmpty()) { b.append("Nobody has built anything here.\n"); }
        else {
            int[] all = {999, 999, -999, -999};
            for (int[] h : houses) { all[0] = Math.min(all[0], h[0]); all[1] = Math.min(all[1], h[1]); all[2] = Math.max(all[2], h[2]); all[3] = Math.max(all[3], h[3]); }
            b.append(houses.size()).append(" existing buildings, together within x ").append(all[0]).append("..").append(all[2]).append(", z ").append(all[1]).append("..").append(all[3]).append(":\n");
            int n = 0;
            for (int[] h : houses) { if (n++ >= 24) { b.append("  and more\n"); break; } b.append("  x ").append(h[0]).append("..").append(h[2]).append(" z ").append(h[1]).append("..").append(h[3]).append(", floor y=").append(h[4]).append(", top y=").append(h[5]).append('\n'); }
        }
        return b.toString();
    }
}
