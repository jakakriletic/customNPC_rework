package noppes.npcs.rework.army;

import net.minecraft.world.World;
import noppes.npcs.entity.EntityNPCInterface;

/** The ground of a marching army ({@link MarchTerrain}) for others: block reads once per section, then array reads. */
public final class ArmyGround {
    private final MarchTerrain terrain;

    public ArmyGround(World world) { terrain = new MarchTerrain(new MarchWorld(world)); }

    /** Ages what was read; a chunk is read again after a while. */
    public void time(int tick) { terrain.time(tick); }

    /** From here a man (wide: a horse) can step over there: level, one up, at most two down, dry or shallow, nothing that burns. */
    public boolean step(double x, double y, double z, double toX, double toZ, boolean wide) {
        int px = (int) Math.floor(x), pz = (int) Math.floor(z), nx = (int) Math.floor(toX), nz = (int) Math.floor(toZ);
        if (px == nx && pz == nz) { return true; }
        int at = terrain.floor(x, y, z, wide);
        if (at == MarchTerrain.NONE) { return true; } // in the air or squeezed in: the game's own collision decides
        return terrain.step(px, at, pz, nx, nz, 2, wide) != MarchTerrain.NONE;
    }

    /** Speed argument of the move helper that gives {@code v} blocks per tick. */
    public static double speed(EntityNPCInterface npc, double v) { return ArmyFreeMarch.speedIn(npc, v); }
}
