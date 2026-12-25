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

    /** A man can stand here, within two blocks of this height: that height, else NaN. */
    public double stand(double x, double y, double z) {
        int at = terrain.near((int) Math.floor(x), (int) Math.floor(y + 0.05), (int) Math.floor(z), 2, false);
        return at == MarchTerrain.NONE ? Double.NaN : at;
    }

    /** Speed argument of the move helper that gives {@code v} blocks per tick. */
    public static double speed(EntityNPCInterface npc, double v) { return ArmyFreeMarch.speedIn(npc, v); }
}
