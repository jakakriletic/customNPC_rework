package si.ladja.xaerofleet.diorama;

/** A square of the drawn map: level 0 has 8 pixels per block, each next one half as many. */
final class TileKey {
    final int level, x, v;

    TileKey(int level, int x, int v) { this.level = level; this.x = x; this.v = v; }

    int minX() { return x * Projection.blocks(level); }
    int minV() { return v * Projection.blocks(level); }
    TileKey parent() { return new TileKey(level + 1, x >> 1, v >> 1); }
    TileKey child(int i) { return new TileKey(level - 1, x * 2 + (i & 1), v * 2 + (i >> 1)); }

    @Override public boolean equals(Object o) {
        return o instanceof TileKey && ((TileKey) o).level == level && ((TileKey) o).x == x && ((TileKey) o).v == v;
    }
    @Override public int hashCode() { return (x * 31 + v) * 31 + level; }
    @Override public String toString() { return level + "/" + x + "_" + v; }
}
