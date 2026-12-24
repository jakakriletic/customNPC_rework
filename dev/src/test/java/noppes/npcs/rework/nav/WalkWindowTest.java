package noppes.npcs.rework.nav;

import static org.junit.Assert.*;
import java.lang.reflect.Field;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockSnow;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.pathfinding.PathNavigateGround;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import org.junit.BeforeClass;
import org.junit.Test;

/** M18: {@link WalkWindow} against the real {@code PathNavigateGround} over real block states. */
public class WalkWindowTest {

    private static <T> T shell(Class<T> type) throws Exception {
        Class<?> u = Class.forName("sun.misc.Unsafe");
        Field f = u.getDeclaredField("theUnsafe"); f.setAccessible(true);
        return type.cast(u.getMethod("allocateInstance", Class.class).invoke(f.get(null), type));
    }
    private static void set(Class<?> c, Object o, String name, Object v) throws Exception {
        Field f = c.getDeclaredField(name); f.setAccessible(true); f.set(o, v);
    }
    private static final class Scene extends World {
        Map<BlockPos, IBlockState> blocks;
        Map<Long, Column> columns;
        int reads;
        long time;
        java.util.Set<Long> touched;
        @Override public long getTotalWorldTime() { return time; }
        private Scene() { super(null, null, null, null, false); }
        @Override protected IChunkProvider createChunkProvider() { return null; }
        @Override protected boolean isChunkLoaded(int x, int z, boolean empty) { return true; }
        @Override public IBlockState getBlockState(BlockPos p) {
            if (p.getY() < 0 || p.getY() >= 256) { return Blocks.AIR.getDefaultState(); }
            touched.add((long) (p.getX() >> 4) << 32 | p.getZ() >> 4 & 0xFFFFFFFFL);
            return at(p.getX(), p.getY(), p.getZ());
        }
        IBlockState at(int x, int y, int z) {
            ++reads;
            IBlockState state = blocks.get(new BlockPos(x, y, z));
            return state != null ? state : (y < 4 ? Blocks.STONE : Blocks.AIR).getDefaultState();
        }
        @Override public Chunk getChunkFromChunkCoords(int x, int z) {
            long key = (long) x << 32 | z & 0xFFFFFFFFL;
            touched.add(key);
            Column c = columns.get(key);
            if (c == null) {
                try {
                    c = shell(Column.class); set(Chunk.class, c, "x", x); set(Chunk.class, c, "z", z); c.scene = this;
                } catch (Exception e) { throw new AssertionError(e); }
                columns.put(key, c);
            }
            return c;
        }
    }
    private static final class Column extends Chunk {
        Scene scene;
        private Column() { super(null, 0, 0); }
        @Override public IBlockState getBlockState(int x, int y, int z) {
            assertEquals(this.x, x >> 4); assertEquals(this.z, z >> 4);
            return scene.at(x, y, z);
        }
    }
    private static final class Mob extends EntityLiving {
        Map<PathNodeType, Float> priorities;
        private Mob() { super(null); }
        @Override public float getPathPriority(PathNodeType t) {
            return priorities.containsKey(t) ? priorities.get(t) : t.getPriority();
        }
    }
    private static final class Original extends PathNavigateGround {
        Original(Mob m, World w) { super(m, w); }
        boolean ask(Vec3d a, Vec3d b, int x, int y, int z) { return isDirectPathBetweenPoints(a, b, x, y, z); }
    }
    private static Scene scene() throws Exception {
        Scene s = shell(Scene.class); s.blocks = new HashMap<BlockPos, IBlockState>(); s.columns = new HashMap<Long, Column>();
        set(Scene.class, s, "touched", new java.util.HashSet<Long>());
        return s;
    }
    private static Mob mob(Scene s) throws Exception {
        Mob m = shell(Mob.class); m.priorities = new EnumMap<PathNodeType, Float>(PathNodeType.class);
        m.world = s; m.width = 0.6F; m.height = 1.8F;
        return m;
    }

    private static Block HOOK, BURNING, PASSABLE;

    @BeforeClass public static void blocks() {
        Bootstrap.register();
        HOOK = new Block(Material.ROCK) {
        @Override public PathNodeType getAiPathNodeType(IBlockState state, IBlockAccess w, BlockPos pos, EntityLiving e) {
            assertNotNull(w); assertNotNull(e);
            return (pos.getX() & 1) == 0 ? PathNodeType.DAMAGE_OTHER : null;
        }
    };
        BURNING = new Block(Material.ROCK) {
        @Override public boolean isBurning(IBlockAccess w, BlockPos pos) { return true; }
    };
        PASSABLE = new Block(Material.ROCK) {
        @Override public boolean isPassable(IBlockAccess w, BlockPos pos) { return (pos.getZ() & 1) == 0; }
        };
    }

    private static IBlockState[] palette() {
        IBlockState door = Blocks.OAK_DOOR.getDefaultState(), iron = Blocks.IRON_DOOR.getDefaultState();
        IBlockState gate = Blocks.OAK_FENCE_GATE.getDefaultState();
        return new IBlockState[] { Blocks.AIR.getDefaultState(), Blocks.STONE.getDefaultState(), Blocks.GRASS.getDefaultState(),
                Blocks.WATER.getDefaultState(), Blocks.LAVA.getDefaultState(), Blocks.FIRE.getDefaultState(),
                Blocks.CACTUS.getDefaultState(), Blocks.MAGMA.getDefaultState(), Blocks.OAK_FENCE.getDefaultState(),
                Blocks.COBBLESTONE_WALL.getDefaultState(), gate, gate.withProperty(BlockFenceGate.OPEN, true), door,
                door.withProperty(BlockDoor.OPEN, true), iron, iron.withProperty(BlockDoor.OPEN, true),
                Blocks.RAIL.getDefaultState(), Blocks.TRAPDOOR.getDefaultState(),
                Blocks.IRON_TRAPDOOR.getDefaultState().withProperty(BlockTrapDoor.OPEN, true), Blocks.WATERLILY.getDefaultState(),
                Blocks.SNOW_LAYER.getDefaultState(), Blocks.SNOW_LAYER.getDefaultState().withProperty(BlockSnow.LAYERS, 7),
                Blocks.TALLGRASS.getDefaultState(), Blocks.CARPET.getDefaultState(), Blocks.STONE_SLAB.getDefaultState(),
                Blocks.LIT_FURNACE.getDefaultState(), Blocks.SOUL_SAND.getDefaultState(), Blocks.WEB.getDefaultState(),
                HOOK.getDefaultState(), BURNING.getDefaultState(), PASSABLE.getDefaultState() };
    }

    @Test public void randomTerrainAnswersLikeTheOriginal() throws Exception {
        IBlockState[] palette = palette();
        int free = 0, blocked = 0, places = 0;
        for (int seed = 0; seed < 1500; ++seed) {
            Random r = new Random(seed);
            Scene s = scene(); Mob m = mob(s);
            // Some worlds near the bottom and the top of the world, most on the ground.
            int y = seed % 25 == 0 ? r.nextInt(3) - 1 : seed % 25 == 1 ? 254 + r.nextInt(3) : 4;
            int cx = r.nextInt(64) - 32, cz = r.nextInt(64) - 32;
            int kinds = 1 + r.nextInt(4), density = 2 + r.nextInt(40);
            IBlockState[] use = new IBlockState[kinds];
            for (int i = 0; i < kinds; ++i) { use[i] = palette[r.nextInt(palette.length)]; }
            for (int x = -12; x <= 12; ++x) { for (int z = -12; z <= 12; ++z) {
                if (y != 4) { s.blocks.put(new BlockPos(cx + x, y - 1, cz + z), Blocks.STONE.getDefaultState()); }
                for (int h = -2; h <= 3; ++h) {
                    if (r.nextInt(density + (h < 0 ? 30 : 0)) == 0) { s.blocks.put(new BlockPos(cx + x, y + h, cz + z), use[r.nextInt(kinds)]); }
                }
            } }
            if (r.nextInt(3) == 0) { m.priorities.put(PathNodeType.WATER, 0.0F); }
            if (r.nextInt(5) == 0) { m.priorities.put(PathNodeType.DAMAGE_CACTUS, 8.0F); m.priorities.put(PathNodeType.FENCE, 2.0F); }
            if (r.nextInt(7) == 0) { m.priorities.put(PathNodeType.BLOCKED, 0.0F); }
            Vec3d from = new Vec3d(cx + r.nextDouble(), y + (r.nextBoolean() ? 0.0D : r.nextDouble()), cz + r.nextDouble());
            m.posX = from.x; m.posY = from.y; m.posZ = from.z;
            Original original = new Original(m, s);
            int sx = 1 + r.nextInt(3), sy = 1 + r.nextInt(4);
            WalkWindow w = WalkWindow.open(s, m);
            assertNotNull(w);
            try {
                for (int c = 0; c < 12; ++c) {
                    Vec3d to = c == 0 ? from : new Vec3d(cx + r.nextInt(23) - 11 + 0.5D, y, cz + r.nextInt(23) - 11 + 0.5D);
                    if (c == 1) { to = new Vec3d(from.x + 5, y, from.z); }
                    if (c == 2) { to = new Vec3d(from.x, y, from.z - 5); }
                    boolean expected = original.ask(from, to, sx, sy, sx);
                    assertEquals("seed " + seed + " candidate " + c, expected, w.direct(from, to, sx, sy, sx));
                    if (expected) { ++free; } else { ++blocked; }
                    ++places;
                }
            } finally { w.close(); }
        }
        assertTrue(free + " free, " + blocked + " blocked", free > 2000 && blocked > 2000 && places == 18000);
    }

    @Test public void farBeyondTheGridAndLargeNpcsStillAnswer() throws Exception {
        for (int wall = 0; wall < 2; ++wall) {
            Scene s = scene(); Mob m = mob(s);
            if (wall == 1) { s.blocks.put(new BlockPos(90, 5, 0), Blocks.STONE.getDefaultState()); }
            Vec3d from = new Vec3d(0.5D, 4, 0.5D), to = new Vec3d(100.5D, 4, 0.5D);
            WalkWindow w = WalkWindow.open(s, m);
            try {
                assertEquals(wall == 0, new Original(m, s).ask(from, to, 1, 2, 1));
                assertEquals(wall == 0, w.direct(from, to, 1, 2, 1));
                // Sizes change within one window, and one taller than the rows of the grid.
                assertEquals(wall == 0, w.direct(from, to, 1, 40, 1));
                assertEquals(wall == 0, w.direct(from, to, 3, 2, 3));
            } finally { w.close(); }
        }
    }

    @Test public void eachBlockIsReadOnceAndNothingStaysForTheNextTime() throws Exception {
        Scene s = scene(); Mob m = mob(s);
        Vec3d from = new Vec3d(0.5D, 4, 0.5D);
        WalkWindow w = WalkWindow.open(s, m);
        assertNull("a nested call has no window", WalkWindow.open(s, m));
        s.reads = 0;
        assertTrue(w.direct(from, new Vec3d(8.5D, 4, 0.5D), 1, 2, 1));
        int first = s.reads;
        assertTrue(w.direct(from, new Vec3d(8.5D, 4, 0.5D), 1, 2, 1));
        assertEquals(first, s.reads);
        w.close();
        s.reads = 0;
        assertTrue(new Original(m, s).ask(from, new Vec3d(8.5D, 4, 0.5D), 1, 2, 1));
        assertTrue(first + " instead of " + s.reads, first * 5 < s.reads);
        s.blocks.put(new BlockPos(5, 4, 0), Blocks.STONE.getDefaultState());
        w = WalkWindow.open(s, m);
        assertFalse(w.direct(from, new Vec3d(8.5D, 4, 0.5D), 1, 2, 1));
        w.close();
    }

    /** Two worlds, two NPCs with other priorities, blocks changing all the time. */
    @Test public void sharedCellsFollowEveryChange() throws Exception {
        IBlockState[] palette = palette();
        Random r = new Random(11);
        Scene[] scenes = { scene(), scene() };
        Mob[] mobs = new Mob[4];
        for (int i = 0; i < 4; ++i) { mobs[i] = mob(scenes[i / 2]); }
        mobs[1].priorities.put(PathNodeType.WATER, 0.0F);
        mobs[1].priorities.put(PathNodeType.DANGER_FIRE, 0.0F);
        mobs[2].priorities.put(PathNodeType.WALKABLE, 1.0F);
        int free = 0, windowReads = 0, originalReads = 0;
        Mob m = mobs[0];
        try {
            WalkWindow.open(scenes[0], m).close();
            WalkWindow w = WalkWindow.open(scenes[0], m);
            w.share(true);
            w.close();
            for (int step = 0; step < 12000; ++step) {
                Scene s = scenes[step / 50 % 2];
                m = mobs[(step / 50 % 2) * 2 + r.nextInt(2)];
                if (r.nextInt(4) == 0) {
                    // Across chunk borders and the borders of the parts; sometimes the block goes away again.
                    BlockPos at = new BlockPos(r.nextInt(18) - 9, 2 + r.nextInt(5), r.nextInt(18) - 9);
                    if (r.nextInt(3) == 0) { s.blocks.remove(at); }
                    // Blocks that look at the NPC only now and then: they end the sharing.
                    else { s.blocks.put(at, palette[r.nextInt(palette.length - (r.nextInt(20) == 0 ? 0 : 3))]); }
                    noppes.npcs.rework.core.BlockChanges.changed();
                }
                if (r.nextInt(40) == 0) { ++s.time; }
                if (r.nextInt(400) == 0) { s.blocks.clear(); s.time += 10; }
                Vec3d from = new Vec3d(r.nextDouble() * 12 - 6, 4, r.nextDouble() * 12 - 6);
                m.posX = from.x; m.posY = from.y; m.posZ = from.z;
                Original original = new Original(m, s);
                int sx = 1 + r.nextInt(2);
                w = WalkWindow.open(s, m);
                // Reading a block keeps its chunk loaded: the same chunks have to be asked for.
                java.util.Set<Long> originalChunks = new java.util.HashSet<Long>(), windowChunks = new java.util.HashSet<Long>();
                try {
                    for (int c = 0; c < 3; ++c) {
                        Vec3d to = new Vec3d(from.x + r.nextInt(9) - 4, 4, from.z + r.nextInt(9) - 4);
                        s.reads = 0;
                        s.touched.clear();
                        boolean expected = original.ask(from, to, sx, 2, sx);
                        originalReads += s.reads;
                        originalChunks.addAll(s.touched);
                        s.reads = 0;
                        s.touched.clear();
                        assertEquals("step " + step + " candidate " + c, expected, w.direct(from, to, sx, 2, sx));
                        windowReads += s.reads;
                        windowChunks.addAll(s.touched);
                        assertEquals("step " + step + " chunks", originalChunks, windowChunks);
                        if (expected) { ++free; }
                    }
                } finally { w.close(); }
            }
        } finally {
            WalkWindow w = WalkWindow.open(scenes[0], mobs[0]);
            w.share(false);
            w.close();
        }
        assertTrue("free " + free, free > 5000 && free < 34000);
        assertTrue(windowReads + " of " + originalReads, windowReads * 10 < originalReads);
    }

    @Test public void anotherNpcReadsNothingUntilABlockChanges() throws Exception {
        Scene s = scene(); Mob a = mob(s), b = mob(s);
        Vec3d from = new Vec3d(0.5D, 4, 0.5D), to = new Vec3d(8.5D, 4, 0.5D);
        WalkWindow w = WalkWindow.open(s, a);
        w.share(true);
        try {
            assertTrue(w.direct(from, to, 1, 2, 1));
            w.close();
            s.reads = 0;
            w = WalkWindow.open(s, b);
            assertTrue(w.direct(from, to, 1, 2, 1));
            w.close();
            assertEquals(0, s.reads);
            s.blocks.put(new BlockPos(5, 4, 0), Blocks.STONE.getDefaultState());
            noppes.npcs.rework.core.BlockChanges.changed();
            w = WalkWindow.open(s, b);
            assertFalse(w.direct(from, to, 1, 2, 1));
            w.close();
            // Written past the game's own method: seen after ten ticks at the latest.
            s.blocks.clear();
            s.time += 10;
            w = WalkWindow.open(s, a);
            assertTrue(w.direct(from, to, 1, 2, 1));
        } finally {
            w.share(false);
            w.close();
        }
    }

    @Test public void onlyBlocksWithoutOwnAnswersAreKeptPerState() {
        assertTrue(WalkWindow.StateCells.fixed(Blocks.STONE.getClass()));
        assertTrue(WalkWindow.StateCells.fixed(Blocks.AIR.getClass()));
        assertFalse(WalkWindow.StateCells.fixed(Blocks.SNOW_LAYER.getClass()));
        assertFalse(WalkWindow.StateCells.fixed(Blocks.OAK_DOOR.getClass()));
        assertFalse(WalkWindow.StateCells.fixed(HOOK.getClass()));
        assertFalse(WalkWindow.StateCells.fixed(BURNING.getClass()));
        assertFalse(WalkWindow.StateCells.fixed(PASSABLE.getClass()));
        assertTrue(WalkWindow.StateCells.ofPlace(Blocks.SNOW_LAYER.getClass()));
        assertTrue(WalkWindow.StateCells.ofPlace(Blocks.OAK_DOOR.getClass()));
        assertTrue(WalkWindow.StateCells.ofPlace(Blocks.WATER.getClass()));
        assertFalse(WalkWindow.StateCells.ofPlace(HOOK.getClass()));
        assertFalse(WalkWindow.StateCells.ofPlace(BURNING.getClass()));
        assertFalse(WalkWindow.StateCells.ofPlace(PASSABLE.getClass()));
    }
}
