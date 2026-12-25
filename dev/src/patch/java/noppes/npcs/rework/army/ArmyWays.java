package noppes.npcs.rework.army;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Arrays;
import java.util.List;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.climb.Climbs;

/**
 * M20: how one side of a battle gets to its enemies where the ground is not open: one {@link MarchField} from all enemies
 * at once, shared by the whole side and made anew every two seconds in small slices, instead of a path search for every
 * man. Round trees and houses, through a gate, up a stair or a ladder. Nothing is made while nobody asks.
 */
public final class ArmyWays {
    /** What a man who asks for the way gets: nothing known yet; a direction; there is no way; he has taken hold of a ladder; he waits at one. */
    public static final int UNKNOWN = 0, LED = 1, CUT = 2, CLIMBS = 3, WAITS = 4;
    private static final int EVERY = 40, MOST = 45000;

    private final World world;
    private final MarchTerrain terrain;
    private final MarchSteer steer;
    /** For men and for horses: in use, and being made. */
    private final MarchField[] now = new MarchField[2], next = new MarchField[2];
    private LongOpenHashSet chunks = new LongOpenHashSet(), nextChunks;
    private int builtAt = -1000, version, askedAt = -1000;
    /** Direction and blocks of walking left of the last answer. */
    public double x, z, left;

    /** What a man keeps for himself between two questions. */
    public static final class Own { final MarchSteer.Body body = new MarchSteer.Body(); }

    public ArmyWays(World world) { this.world = world; terrain = ArmyGround.of(world); steer = new MarchSteer(terrain); }

    public boolean asked(int tick) { return tick - askedAt < 100; }
    public boolean due(int tick) { return next[0] == null && next[1] == null && asked(tick) && (now[0] == null && now[1] == null || tick - builtAt >= EVERY || version != terrain.version && tick - builtAt >= 8); }

    /** Starts new fields: places (x, y, z) of the men on foot, of the riders, and of their enemies. */
    public void begin(int tick, double[] foot, int feet, double[] riders, int horses, double[] foes, int enemies) {
        builtAt = tick; version = terrain.version;
        int[] ends = cells(foes, enemies, false);
        if (ends.length == 0) { return; }
        ArmyGround.crowds(world, terrain);
        nextChunks = new LongOpenHashSet();
        double x0 = 1e9, x1 = -1e9, z0 = 1e9, z1 = -1e9;
        for (int k = 0; k < 3; k++) {
            double[] of = k == 0 ? foot : k == 1 ? riders : foes;
            int n = k == 0 ? feet : k == 1 ? horses : enemies;
            for (int i = 0; i < n; i++) {
                x0 = Math.min(x0, of[i * 3]); x1 = Math.max(x1, of[i * 3]); z0 = Math.min(z0, of[i * 3 + 2]); z1 = Math.max(z1, of[i * 3 + 2]);
            }
        }
        for (int cx = ((int) Math.floor(x0) >> 4) - 2; cx <= ((int) Math.floor(x1) >> 4) + 2; cx++) {
            for (int cz = ((int) Math.floor(z0) >> 4) - 2; cz <= ((int) Math.floor(z1) >> 4) + 2 && nextChunks.size() < 420; cz++) {
                if (terrain.tile(cx, cz) != null) { nextChunks.add(MarchTerrain.key(cx, cz)); }
            }
        }
        if (feet > 0) { next[0] = MarchField.toNearest(terrain, false, ends, nextChunks, cells(foot, feet, false), 60, MOST); }
        if (horses > 0) { next[1] = MarchField.toNearest(terrain, true, ends, nextChunks, cells(riders, horses, true), 60, MOST); }
    }

    private int[] cells(double[] of, int n, boolean wide) {
        int[] out = new int[n * 3];
        int k = 0;
        for (int i = 0; i < n; i++) {
            int y = terrain.floor(of[i * 3], of[i * 3 + 1], of[i * 3 + 2], wide);
            if (y == MarchTerrain.NONE) { continue; }
            out[k++] = (int) Math.floor(of[i * 3]); out[k++] = y; out[k++] = (int) Math.floor(of[i * 3 + 2]);
        }
        return Arrays.copyOf(out, k);
    }

    /** One slice of the work. */
    public void work(long until) {
        if (next[0] == null && next[1] == null) { return; }
        for (MarchField f : next) { if (f != null && !f.step(until)) { return; } }
        for (int k = 0; k < 2; k++) {
            if (now[k] != null) { now[k].recycle(); }
            now[k] = next[k]; next[k] = null;
        }
        chunks = nextChunks;
    }

    public boolean ready() { return now[0] != null; }

    /** The way on for this man from where he stands; also takes him up a ladder when he has come to one. @param keeps he does not leave the wall by it */
    public int way(int tick, EntityNPCInterface npc, double y, boolean wide, boolean keeps, Own own, boolean bumped) {
        askedAt = tick;
        MarchField f = now[wide ? 1 : 0];
        if (f == null) { return UNKNOWN; }
        int by = terrain.floor(npc.posX, y, npc.posZ, wide);
        if (by == MarchTerrain.NONE) { return UNKNOWN; }
        int far = steer.left(f, npc.posX, y, npc.posZ, wide);
        if (far == MarchField.INF) { return CUT; }
        left = far / 10.0;
        if (!wide && Climbs.on() && terrain.climbable()) {
            MarchClimb c = MarchClimb.ahead(terrain, f, (int) Math.floor(npc.posX), by, (int) Math.floor(npc.posZ));
            if (c != null) {
                if (c.gone) { return WAITS; }
                x = c.sx() - npc.posX; z = c.sz() - npc.posZ;
                double d = Math.hypot(x, z);
                // From the foot he reaches for it over the others' shoulders.
                if (c.ey > by && d <= 1.4 && c.mount(npc)) { return CLIMBS; }
                if (d > 0.8 && !c.early(npc, d)) { x /= d; z /= d; return LED; }
                if (d > 0.8) { return WAITS; }
                if (keeps && c.ey < by) { return WAITS; } // down to the enemy outside: that is what the wall is for
                return c.mount(npc) ? CLIMBS : WAITS;
            }
        }
        MarchSteer.Body b = own.body;
        b.x = npc.posX; b.y = y; b.z = npc.posZ; b.wide = wide;
        b.berth = wide ? 0 : (npc.getEntityId() % 7 - 3) * 0.9;
        if (bumped) { b.pressed = 2; }
        if (!steer.along(b, f)) { return UNKNOWN; }
        x = steer.ux; z = steer.uz;
        return LED;
    }

    /** They cannot get at the enemy, or only by a long way: ladders to the walls ({@link Siege}). */
    public void siege(int faction, List<EntityNPCInterface> men) {
        if (now[0] == null || !Siege.has(men) && Siege.of(world, faction, false) == null) { return; }
        now[0].keep();
        Siege.of(world, faction, true).want(men, now[0], chunks);
    }

    /** Nothing in his way straight to that point, or at least over the next ten blocks; and what comes after is no wall. */
    public boolean open(int tick, double px, double py, double pz, double tx, double ty, double tz, boolean wide) {
        double dx = tx - px, dz = tz - pz, d = Math.hypot(dx, dz), to = Math.min(10, d - 0.6);
        if (d > 10.6 && Math.abs(ty - py) > 2.6) {
            // High above or deep below: the field knows whether that is a slope or a wall.
            askedAt = tick;
            MarchField f = now[wide ? 1 : 0];
            if (f != null && terrain.floor(px, py, pz, wide) != MarchTerrain.NONE && steer.left(f, px, py, pz, wide) / 10.0 > d * 1.35 + 5) { return false; }
        }
        int bx = (int) Math.floor(px), bz = (int) Math.floor(pz), y = terrain.floor(px, py, pz, wide);
        if (y == MarchTerrain.NONE) { return true; }
        for (double t = 0.5; t <= to; t += 0.5) {
            int nx = (int) Math.floor(px + dx / d * t), nz = (int) Math.floor(pz + dz / d * t);
            if (nx == bx && nz == bz) { continue; }
            y = terrain.step(bx, y, bz, nx, nz, 2, wide);
            if (y == MarchTerrain.NONE) { return false; }
            bx = nx; bz = nz;
        }
        return d > 10.6 || Math.abs(y - ty) <= 1.6;
    }

    /** 1 on open ground, down to 0.4 where walls stand close about him. */
    public double space(double px, double py, double pz) {
        int bx = (int) Math.floor(px), bz = (int) Math.floor(pz), y = terrain.floor(px, py, pz, false), n = 0;
        if (y == MarchTerrain.NONE) { return 1; }
        for (int d = 0; d < 4; d++) {
            int y1 = terrain.step(bx, y, bz, bx + MarchField.DX[d], bz + MarchField.DZ[d], 2, false);
            if (y1 == MarchTerrain.NONE) { continue; }
            n++;
            if (terrain.step(bx + MarchField.DX[d], y1, bz + MarchField.DZ[d], bx + 2 * MarchField.DX[d], bz + 2 * MarchField.DZ[d], 2, false) != MarchTerrain.NONE) { n++; }
        }
        return n >= 7 ? 1 : 0.4 + 0.6 * n / 7;
    }

    /** One step that way the ground is gone. */
    public boolean brink(double px, double py, double pz, double dx, double dz) {
        int y = terrain.floor(px, py, pz, false);
        if (y == MarchTerrain.NONE) { return false; }
        int nx = (int) Math.floor(px + dx * 0.9), nz = (int) Math.floor(pz + dz * 0.9);
        for (int d = -1; d <= 3; d++) { if (!MarchTerrain.pass(terrain.cls(nx, y - d, nz))) { return false; } }
        return true;
    }

    /** A closed wooden door before him: opened by one who may use doors. */
    public static void door(EntityNPCInterface npc, double dx, double dz) {
        if (npc.ais.doorInteract == 2) { return; }
        BlockPos p = new BlockPos(npc.posX + dx * 0.8, npc.posY + 0.1, npc.posZ + dz * 0.8);
        IBlockState s = npc.world.getBlockState(p);
        if (s.getBlock() instanceof BlockDoor && s.getMaterial() == Material.WOOD && !BlockDoor.isOpen(npc.world, p)) { ((BlockDoor) s.getBlock()).toggleDoor(npc.world, p, true); }
    }

    public String status() { return now[0] == null ? "-" : now[0].visited() + "/" + now[0].chunks(); }
}
