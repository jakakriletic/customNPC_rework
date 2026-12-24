package noppes.npcs.rework.army;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

/** Ground made of a height and a class per column, for the march tests; no Minecraft world. */
abstract class FakeGround implements MarchTerrain.Source {
    /** Chunks loaded around the origin, in each direction. */
    int reach = 12;
    /** Height of the top solid block. */
    abstract int top(int x, int z);
    /** Class of the block at this height above the ground (1 = where the feet are). */
    byte above(int x, int z, int h) { return MarchTerrain.AIR; }

    @Override public boolean loaded(int cx, int cz) { return Math.abs(cx) <= reach && Math.abs(cz) <= reach; }
    @Override public int height(int x, int z) {
        int t = top(x, z);
        for (int h = 12; h > 0; h--) { if (above(x, z, h) != MarchTerrain.AIR) { return t + h + 1; } }
        return t + 1;
    }
    @Override public boolean section(int cx, int cy, int cz, byte[] out) {
        boolean any = false;
        for (int i = 0; i < 4096; i++) {
            int x = (cx << 4) + (i & 15), y = (cy << 4) + (i >> 8), z = (cz << 4) + (i >> 4 & 15), t = top(x, z);
            out[i] = y <= t ? MarchTerrain.SOLID : y - t <= 12 ? above(x, z, y - t) : MarchTerrain.AIR;
            any |= out[i] != MarchTerrain.AIR;
        }
        return any;
    }

    /** A finished field from everything loaded. */
    MarchField field(MarchTerrain t, double gx, int gy, double gz, int... members) {
        LongOpenHashSet chunks = new LongOpenHashSet();
        for (int x = -reach; x <= reach; x++) { for (int z = -reach; z <= reach; z++) { chunks.add(MarchTerrain.key(x, z)); } }
        MarchField f = new MarchField(t, false, gx, gy, gz, chunks, members, null);
        while (!f.step(System.nanoTime() + 1000000L)) { }
        return f;
    }
}
