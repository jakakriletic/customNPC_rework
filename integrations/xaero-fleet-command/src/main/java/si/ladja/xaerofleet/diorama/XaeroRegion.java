package si.ladja.xaerofleet.diorama;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.zip.ZipInputStream;

/**
 * Reads what Xaero's map remembers of a region (its {@code x_z.zip}, save versions up to 8) and makes columns of
 * it. Xaero keeps only the top block, so what is below is assumed: earth under grass, walls of the same stuff as
 * the roof, a crown a few blocks thick for leaves. Read only; Xaero's files are never changed.
 */
final class XaeroRegion {
    private static final int SIDE = 512;
    private static final int NONE = -1;
    private static final int GRASS = 2, WATER = 9;

    /** Column {@code z << 9 | x}: ground or canopy state, NONE where nothing is known. */
    private final int[] state = new int[SIDE * SIDE];
    private final short[] height = new short[SIDE * SIDE];
    private final short[] biome = new short[SIDE * SIDE];
    /** Top of the see-through blocks above, or -1. */
    private final short[] overTop = new short[SIDE * SIDE];
    private final int[] over = new int[SIDE * SIDE];
    /** Snow, plants and carpets Xaero took for the surface; {@link #state} is then what they likely lie on. */
    private final int[] cover = new int[SIDE * SIDE];
    private final boolean[] known = new boolean[1024];

    private XaeroRegion() { }

    static ColumnChunk[] read(File zip, LookSource looks) throws IOException {
        XaeroRegion r = new XaeroRegion();
        try (ZipInputStream z = new ZipInputStream(new BufferedInputStream(new FileInputStream(zip), 1 << 16))) {
            if (z.getNextEntry() == null) return new ColumnChunk[1024];
            r.parse(new DataInputStream(new BufferedInputStream(z, 1 << 16)));
        }
        return r.columns(looks);
    }

    private void parse(DataInputStream in) throws IOException {
        int version = 0;
        int first = in.read();
        if (first == 255) {
            version = in.readInt();
            if (version > 8) throw new IOException("map save version " + version + " is newer than this reader");
            first = -1;
        }
        while (true) {
            int at = first == -1 ? in.read() : first;
            first = -1;
            if (at == -1) return;
            int o = at >> 4, p = at & 15;
            if (o > 7 || p > 7) throw new IOException("broken map region");
            for (int i = 0; i < 4; i++) for (int j = 0; j < 4; j++) {
                int params = in.readInt();
                if (params == -1) continue;
                int cx = o * 4 + i, cz = p * 4 + j;
                for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                    pixel(in, x == 0 && z == 0 ? params : in.readInt(), version, (cz * 16 + z) * SIDE + cx * 16 + x);
                }
                if (version >= 4) in.readByte();
                if (version >= 6) in.readInt();
                if (version >= 7) in.readByte();
                known[cz << 5 | cx] = true;
            }
        }
    }

    private void pixel(DataInputStream in, int params, int version, int i) throws IOException {
        state[i] = (params & 1) != 0 ? in.readInt() : GRASS;
        int h = (params & 64) != 0 ? in.readUnsignedByte() : params >> 12 & 255;
        height[i] = (short) h;
        int top = version >= 4 && (params & 16777216) != 0 ? in.readUnsignedByte() : h;
        overTop[i] = -1;
        if ((params & 2) != 0) {
            int count = in.readUnsignedByte();
            for (int k = 0; k < count; k++) {
                int o = in.readInt();
                int s = (o & 1) != 0 ? in.readInt() : WATER;
                if (version < 1 && (o & 2) != 0) in.readInt();
                if ((o >> 8 & 3) == 2 || (o & 4) != 0) in.readInt();
                if (version < 8 && (o & 8) != 0) in.readInt();
                if (k == 0 || s == WATER || s == WATER - 1) over[i] = s;
            }
            // Old saves do not say how high the water stands: the sea is the best guess, one block otherwise.
            overTop[i] = (short) Math.max(top, version >= 4 ? h : h < 62 ? 62 : h + 1);
        }
        int colour = params >> 2 & 3;
        if (colour == 3) in.readInt();
        if (colour != 0 && colour != 3 || (params & 1048576) != 0) {
            int b = in.readUnsignedByte();
            if (version >= 3 && b == 255) b = in.readInt();
            biome[i] = (short) b;
        }
    }

    private ColumnChunk[] columns(LookSource looks) {
        ColumnChunk[] out = new ColumnChunk[1024];
        boolean[] leaves = null;
        for (int round = 0; round < 8; round++) {
            leaves = sort(looks);
            if (leaves != null || !looks.resolve()) break;
        }
        if (leaves == null) return out;
        int[] nearest = groundUnder(leaves);
        for (int c = 0; c < 1024; c++) {
            if (!known[c]) continue;
            for (int round = 0; round < 8; round++) {
                out[c] = chunk(c & 31, c >> 5, looks, leaves, nearest);
                if (out[c] != null || !looks.resolve()) break;
            }
        }
        return out;
    }

    private boolean known(int i) { return known[i >> 13 << 5 | (i & 511) >> 4]; }

    /** Takes covers off what they lie on and tells which columns are tree crowns; null when a look was missing. */
    private boolean[] sort(LookSource looks) {
        byte[] kinds = new byte[SIDE * SIDE];
        boolean pending = false;
        for (int i = 0; i < kinds.length; i++) {
            if (!known(i) || state[i] == 0) continue;
            long l = looks.look(state[i], biome[i]);
            if (l == LookSource.PENDING) pending = true;
            else kinds[i] = (byte) Look.kind(l);
        }
        if (pending) return null;
        int[] base = state.clone();
        for (int i = 0; i < kinds.length; i++) {
            if (kinds[i] != Look.COVER) continue;
            cover[i] = state[i];
            base[i] = below(i, kinds);
        }
        boolean[] leaves = new boolean[SIDE * SIDE];
        for (int i = 0; i < kinds.length; i++) {
            if (cover[i] != 0) {
                state[i] = base[i] < 0 ? GRASS : state[base[i]];
                height[i] = (short) Math.max(0, height[i] - 1);
                leaves[i] = base[i] >= 0 && kinds[base[i]] == Look.LEAVES;
            } else {
                leaves[i] = kinds[i] == Look.LEAVES;
            }
        }
        return leaves;
    }

    /** Snow hides what it lies on, but a bare block close by at about the same height tells: grass, rock, a tree. */
    private int below(int i, byte[] kinds) {
        int x = i & 511, z = i >> 9;
        for (int d = 1; d <= 3; d++) for (int dz = -d; dz <= d; dz++) for (int dx = -d; dx <= d; dx++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != d || x + dx < 0 || x + dx > 511 || z + dz < 0 || z + dz > 511) continue;
            int j = (z + dz) << 9 | x + dx;
            int kind = kinds[j];
            if ((kind == Look.SOLID || kind == Look.LEAVES) && overTop[j] < height[j] && Math.abs(height[j] + 1 - height[i]) <= 2) return j;
        }
        return -1;
    }

    /** For each column of leaves, the closest column of open ground (NONE if there is none near). */
    private int[] groundUnder(boolean[] leaves) {
        int[] from = new int[SIDE * SIDE];
        java.util.Arrays.fill(from, NONE);
        int[] queue = new int[SIDE * SIDE];
        int head = 0, tail = 0;
        for (int i = 0; i < from.length; i++) {
            if (known(i) && !leaves[i]) { from[i] = i; queue[tail++] = i; }
        }
        while (head < tail) {
            int i = queue[head++], x = i & 511;
            for (int d = 0; d < 4; d++) {
                int j = d == 0 ? i - SIDE : d == 1 ? i + SIDE : d == 2 ? i - 1 : i + 1;
                if (d == 2 && x == 0 || d == 3 && x == 511 || j < 0 || j >= from.length || from[j] != NONE || !leaves[j]) continue;
                int s = from[i];
                if (Math.abs((s & 511) - (j & 511)) + Math.abs((s >> 9) - (j >> 9)) > 40) continue;
                from[j] = s;
                queue[tail++] = j;
            }
        }
        return from;
    }

    private ColumnChunk chunk(int cx, int cz, LookSource looks, boolean[] leaves, int[] nearest) {
        ColumnChunk.Builder out = new ColumnChunk.Builder();
        boolean pending = false;
        for (int c = 0; c < 256; c++) {
            int i = (cz * 16 + (c >> 4)) * SIDE + cx * 16 + (c & 15);
            int h = height[i], b = biome[i], s = state[i];
            if (overTop[i] > h) {
                long l = looks.look(over[i], b);
                if (l == LookSource.PENDING) pending = true;
                // Glass or ice over a gap is a sheet, water reaches down to the floor.
                else if (Look.kind(l) == Look.WATER) out.run(overTop[i], h + 1, l);
                else if (Look.kind(l) != Look.AIR && Look.kind(l) != Look.COVER) out.run(overTop[i], overTop[i], l);
            }
            if (s == 0) { out.endColumn(); continue; }
            long top = cover[i] == 0 ? 0 : looks.look(cover[i], b);
            if (top == LookSource.PENDING) { pending = true; top = 0; }
            if (leaves[i]) {
                int g = nearest[i];
                int floor = g == NONE ? h - 6 : Math.min(h - 3, height[g]);
                int crown = Math.max(floor + 2, h - 3);
                long l = looks.look(s, b);
                if (l == LookSource.PENDING) pending = true;
                else {
                    out.run(h, h, top == 0 ? l : Look.covered(l, top));
                    if (crown < h) out.run(h - 1, crown, l);
                    top = 0;
                }
                s = g == NONE ? GRASS : state[g];
                b = g == NONE ? b : biome[g];
                h = Math.max(0, floor);
                if (s == 0) s = GRASS;
            }
            pending |= !ground(out, s, b, h, top, looks);
            out.endColumn();
        }
        return pending ? null : out.build();
    }

    /** The surface block and what is likely under it, down to the bottom. */
    private static boolean ground(ColumnChunk.Builder out, int s, int biome, int h, long cover, LookSource looks) {
        boolean known = true;
        for (int depth = 0; depth <= 5 && h - depth >= 0; depth++) {
            int u = depth == 0 ? s : looks.under(s, depth);
            long l = looks.look(u, biome);
            if (l == LookSource.PENDING) { known = false; continue; }
            if (Look.kind(l) == Look.AIR) continue;
            out.run(h - depth, h - depth, cover != 0 ? Look.covered(l, cover) : l);
            cover = 0;
        }
        out.toBottom();
        return known;
    }
}
