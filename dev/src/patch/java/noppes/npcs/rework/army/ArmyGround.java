package noppes.npcs.rework.army;

import net.minecraft.world.World;
import noppes.npcs.entity.EntityNPCInterface;

/** The ground of a marching army ({@link MarchTerrain}) for others: block reads once per section, then array reads. */
public final class ArmyGround {
    private static final java.util.Map<World, MarchTerrain> TERRAIN = new java.util.WeakHashMap<World, MarchTerrain>();
    private static final java.util.Map<World, MarchWatch> WATCH = new java.util.WeakHashMap<World, MarchWatch>();

    /** One terrain per world, for marches, battles and sieges. */
    static MarchTerrain of(World world) {
        MarchTerrain t = TERRAIN.get(world);
        if (t == null) {
            TERRAIN.put(world, t = new MarchTerrain(new MarchWorld(world)));
            MarchWatch w = new MarchWatch(t);
            WATCH.put(world, w);
            world.addEventListener(w);
        }
        return t;
    }

    static void clear() {
        for (java.util.Map.Entry<World, MarchWatch> e : WATCH.entrySet()) { e.getKey().removeEventListener(e.getValue()); }
        WATCH.clear(); TERRAIN.clear();
    }

    /** Before a new way is made: how many wait at each ladder now. */
    static void crowds(World world, MarchTerrain t) {
        t.noCrowds();
        if (!t.climbable()) { return; }
        noppes.npcs.rework.climb.Climbs.crowds(world, (x, y, z, n) -> t.crowd(x, z, Math.min(400, n * WAITS)));
        for (MarchTerrain.Link l : t.links()) { l.cost = MarchField.UP * (l.ty - l.fy) + MarchField.GRAB + t.crowd(l.fx, l.fz); }
    }
    /** What one man waiting at a ladder adds to the way over it (tenths): he takes about as long as this walk. */
    private static final int WAITS = 26;

    private final World world;
    private final MarchTerrain terrain;

    public ArmyGround(World world) { this.world = world; terrain = of(world); }

    /** Ages what was read; a chunk is read again after a while. */
    public void time() { terrain.time((int) world.getTotalWorldTime()); }

    /** From here a man (wide: a horse) can step over there: level, one up, at most so many down, dry or shallow, nothing that burns. */
    public boolean step(double x, double y, double z, double toX, double toZ, int down, boolean wide) {
        int px = (int) Math.floor(x), pz = (int) Math.floor(z), nx = (int) Math.floor(toX), nz = (int) Math.floor(toZ);
        if (px == nx && pz == nz) { return true; }
        int at = terrain.floor(x, y, z, wide);
        if (at == MarchTerrain.NONE) { return true; } // in the air or squeezed in: the game's own collision decides
        return terrain.step(px, at, pz, nx, nz, down, wide) != MarchTerrain.NONE;
    }

    /**
     * How far one can go straight on from here, up to {@code most} blocks: step by step over the ground, one up or so many down at a time.
     * Squeezed in where he could not stand (pushed against a wall) the first block does not count.
     */
    public double clear(double x, double y, double z, double dx, double dz, double most, int down, boolean wide) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z), by = (int) Math.floor(y + 0.05), at = MarchTerrain.NONE;
        for (int d : LEVELS) { if (terrain.node(bx, by + d, bz, wide) != 0) { at = by + d; break; } }
        for (double t = 0.4; t <= most; t += 0.4) {
            int nx = (int) Math.floor(x + dx * t), nz = (int) Math.floor(z + dz * t);
            if (nx == bx && nz == bz) { continue; }
            if (at == MarchTerrain.NONE) {
                for (int d : LEVELS) { if (terrain.node(nx, by + d, nz, wide) != 0) { at = by + d; break; } }
                if (at == MarchTerrain.NONE && t > 1.3) { return 0; }
            } else {
                at = terrain.step(bx, at, bz, nx, nz, down, wide);
                if (at == MarchTerrain.NONE) { return t - 0.4; }
            }
            bx = nx; bz = nz;
        }
        return at == MarchTerrain.NONE ? 0 : most;
    }
    private static final int[] LEVELS = {0, 1, -1, -2};

    /** A man can stand here, within two blocks of this height: that height, else NaN. */
    public double stand(double x, double y, double z) {
        int at = terrain.near((int) Math.floor(x), (int) Math.floor(y + 0.05), (int) Math.floor(z), 2, false);
        return at == MarchTerrain.NONE ? Double.NaN : at;
    }

    /** Speed argument of the move helper that gives {@code v} blocks per tick. */
    public static double speed(EntityNPCInterface npc, double v) { return ArmyFreeMarch.speedIn(npc, v); }
}
