package noppes.npcs.rework.army;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Arrays;

/**
 * The way out for a member who is cut off from everybody else (he fell into a pit or a cave shaft): the shortest way to
 * ground the army's field knows, on which he may climb ledges a marching man would walk round. Only low ones, so a
 * proper wall still keeps him in or out.
 */
final class MarchRescue {
    /** Highest ledge he pulls himself up, deepest drop he lets himself down, and cells looked at. */
    static final int CLIMB = 3, FALL = 4, MOST = 6000, REACH = 40;

    private MarchRescue() { }

    /** Cells of the way as x, y, z triples (first step first), or null when there is none. */
    static int[] way(MarchTerrain t, MarchField field, int x, int y, int z, boolean wide) {
        int[] cell = new int[MOST * 3], from = new int[MOST];
        LongOpenHashSet seen = new LongOpenHashSet();
        int size = 1;
        cell[0] = x; cell[1] = y; cell[2] = z; from[0] = -1;
        seen.add(key(x, y, z));
        for (int i = 0; i < size; i++) {
            int cx = cell[i * 3], cy = cell[i * 3 + 1], cz = cell[i * 3 + 2];
            if (i > 0 && field.cost(cx, cy, cz) != MarchField.INF) { return back(cell, from, i); }
            for (int d = 0; d < 4 && size < MOST; d++) {
                int nx = cx + MarchField.DX[d], nz = cz + MarchField.DZ[d];
                if (Math.abs(nx - x) > REACH || Math.abs(nz - z) > REACH) { continue; }
                // Up: his own column must be free to the height of the ledge, plus his body.
                for (int up = 0; up <= CLIMB; up++) {
                    if (up > 0 && !MarchTerrain.pass(t.cls(cx, cy + up + 1, cz))) { break; }
                    if (t.node(nx, cy + up, nz, wide) != 0) { size = add(cell, from, seen, size, i, nx, cy + up, nz); }
                }
                for (int down = 0; down <= FALL; down++) {
                    if (!MarchTerrain.pass(t.cls(nx, cy - down, nz)) || down == 0 && !MarchTerrain.pass(t.cls(nx, cy + 1, nz))) { break; }
                    if (down > 0 && t.node(nx, cy - down, nz, wide) != 0) { size = add(cell, from, seen, size, i, nx, cy - down, nz); break; }
                }
            }
        }
        return null;
    }

    private static int add(int[] cell, int[] from, LongOpenHashSet seen, int size, int by, int x, int y, int z) {
        if (size >= MOST || !seen.add(key(x, y, z))) { return size; }
        cell[size * 3] = x; cell[size * 3 + 1] = y; cell[size * 3 + 2] = z; from[size] = by;
        return size + 1;
    }

    private static int[] back(int[] cell, int[] from, int i) {
        int n = 0;
        for (int k = i; from[k] >= 0; k = from[k]) { n++; }
        int[] out = new int[n * 3];
        for (int k = i; from[k] >= 0; k = from[k]) { n--; System.arraycopy(cell, k * 3, out, n * 3, 3); }
        return out;
    }

    private static long key(int x, int y, int z) { return (long) (x & 0x3ffffff) << 34 | (long) (z & 0x3ffffff) << 8 | y & 255; }

    static String text(int[] way) { return way == null ? "none" : Arrays.toString(way); }
}
