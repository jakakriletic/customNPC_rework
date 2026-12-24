package si.ladja.xaerofleet.diorama;

import java.util.Arrays;

/** The blocks of one chunk, wherever they come from, and how to make columns of them. */
abstract class VoxelChunk {
    /** No block is above this height. */
    abstract int height();
    /** State id at x, z 0..15. */
    abstract int state(int x, int y, int z);
    abstract int biome(int x, int z);

    /** How far below the lowest nearby ground a column is still looked into, for cliffs, arches and overhangs. */
    private static final int BELOW = 4;
    /** Near the chunk's edge what lies next to a column is not all known: only this much solid ground ends it there. */
    private static final int BELOW_EDGE = 16;

    /** @return the columns, or null when a look was missing: call {@link LookSource#resolve()} and try again */
    ColumnChunk columns(LookSource looks) {
        boolean pending = false;
        int height = Math.min(255, height());
        int[] ground = new int[256];
        for (int i = 0; i < 256; i++) {
            int biome = biome(i & 15, i >> 4);
            int y = height;
            for (; y >= 0; y--) {
                int s = state(i & 15, y, i >> 4);
                if (s == 0) continue;
                long l = looks.look(s, biome);
                if (l == LookSource.PENDING) { pending = true; continue; }
                int kind = Look.kind(l);
                if (kind == Look.SOLID || kind == Look.LAVA) break;
            }
            ground[i] = y;
        }
        if (pending) return null;
        ColumnChunk.Builder out = new ColumnChunk.Builder();
        for (int i = 0; i < 256; i++) {
            int x = i & 15, z = i >> 4, biome = biome(x, z);
            // Under a roof or an arch one can look in from the south, so the ground there counts further away.
            int low = 255;
            for (int dz = -2; dz <= 8; dz++) for (int dx = -2; dx <= 2; dx++) {
                if (x + dx < 0 || x + dx > 15 || z + dz < 0 || z + dz > 15) continue;
                low = Math.min(low, ground[(z + dz) << 4 | x + dx]);
            }
            boolean inside = x > 1 && x < 14 && z > 1 && z < 8;
            int thick = 0, enough = inside ? BELOW : BELOW_EDGE;
            long cover = 0;
            for (int y = height; y >= 0; y--) {
                int s = state(x, y, z);
                long l = s == 0 ? 0 : looks.look(s, biome);
                if (l == LookSource.PENDING) { pending = true; continue; }
                int kind = Look.kind(l);
                thick = kind == Look.SOLID && y < low ? thick + 1 : 0;
                if (kind == Look.AIR) { cover = 0; continue; }
                if (kind == Look.COVER) {
                    if (cover == 0 || Look.level(l) > Look.level(cover)) cover = l;
                    continue;
                }
                if (cover != 0 && Look.solid(kind)) {
                    out.run(y, y, Look.covered(l, cover));
                } else {
                    out.run(y, y, l);
                }
                cover = 0;
                if (thick >= enough) { out.toBottom(); break; }
            }
            out.endColumn();
        }
        return pending ? null : out.build();
    }

    /** {@link #columns} until every look is known. */
    ColumnChunk build(LookSource looks) {
        for (int i = 0; i < 8; i++) {
            ColumnChunk c = columns(looks);
            if (c != null) return c;
            if (!looks.resolve()) return null;
        }
        return null;
    }
}
