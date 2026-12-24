package noppes.npcs.rework.nav;

import java.lang.ref.WeakReference;
import java.util.Arrays;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockRailBase;
import net.minecraft.block.BlockWall;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.init.Blocks;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import noppes.npcs.rework.core.BlockChanges;

/**
 * M18: {@code PathNavigateGround.isDirectPathBetweenPoints} for all candidates of one {@code pathFollow}. The
 * original asks for the same blocks again for every candidate, every volume and every neighbour; here what a block
 * is for a path is worked out once and shared by all NPCs of the world.
 *
 * <p>Same result: the steps, the order and the arithmetic are those of {@code PathNavigateGround} and
 * {@code WalkNodeProcessor} (Forge 14.23.5.2847), with doors opened and entered as {@code isSafeToStandAt} asks.
 * What is known about blocks is forgotten when any block changes ({@link BlockChanges}), in another world and after
 * {@value #KEEP} ticks, should another mod write blocks past the game's own method; without the patch that counts
 * changes, after every {@code pathFollow}. Reading a block also keeps its chunk loaded, so every window still asks for
 * each chunk the original would read. What depends on the NPC
 * (volumes, rails) is kept only within one {@code pathFollow}, where neither the world nor the NPC changes. A block
 * of another mod with its own {@code getAiPathNodeType}, {@code isBurning} or {@code isPassable} may look at the
 * NPC, so after it everything is forgotten too.
 */
final class WalkWindow {
    // One cell, what is known about one block; 0 = not read yet.
    private static final int RAW = 0;
    private static final int NEAR = 5;
    private static final int PASS = 1 << 7;
    private static final int MAGMA = 1 << 8;
    private static final int TYPE = 9;
    private static final int BITS = 31;
    private static final int KEEP = 10;
    private static final int NEAR_CACTUS = 1;
    private static final int NEAR_FIRE = 2;
    private static final int NEAR_OTHER = 3;

    private static final PathNodeType[] TYPES = PathNodeType.values();
    private static final int BLOCKED = PathNodeType.BLOCKED.ordinal();
    private static final int OPEN = PathNodeType.OPEN.ordinal();
    private static final int WALKABLE = PathNodeType.WALKABLE.ordinal();
    private static final int WATER = PathNodeType.WATER.ordinal();
    private static final int LAVA = PathNodeType.LAVA.ordinal();
    private static final int RAIL = PathNodeType.RAIL.ordinal();
    private static final int FENCE = PathNodeType.FENCE.ordinal();
    private static final int WOOD_DOOR = PathNodeType.DOOR_WOOD_CLOSED.ordinal();
    private static final int DAMAGE_FIRE = PathNodeType.DAMAGE_FIRE.ordinal();
    private static final int DAMAGE_CACTUS = PathNodeType.DAMAGE_CACTUS.ordinal();
    private static final int DAMAGE_OTHER = PathNodeType.DAMAGE_OTHER.ordinal();
    private static final int DANGER_FIRE = PathNodeType.DANGER_FIRE.ordinal();
    private static final int DANGER_CACTUS = PathNodeType.DANGER_CACTUS.ordinal();
    private static final int DANGER_OTHER = PathNodeType.DANGER_OTHER.ordinal();

    /** The server thread has one window; a second thread or a nested call uses the original. */
    private static final WalkWindow SHARED = new WalkWindow();

    private static long opened;
    private static long forgotten;
    private static long read;

    private Thread owner;
    private boolean busy;
    /** True when block changes are counted, so cells may stay after a {@code pathFollow}. */
    private boolean shared;

    private final Part[] parts = new Part[256];
    private Part last = NONE;
    private int generation = 1;
    private int changes;
    private long tick;
    private WeakReference<World> place = new WeakReference<World>(null);
    /** A block was asked with the NPC: the cells are not good for another one. */
    private boolean personal;

    private World world;
    private EntityLiving entity;
    private int x0, y0, z0;
    private int sizeX, sizeY, sizeZ;
    private boolean ready;
    /** 0 unknown, 1 on a rail, 2 not. */
    private int onRail;
    /** Types of the volumes around the start, which every candidate asks for; 0 = unknown. */
    private byte[] wide = new byte[18];
    private Chunk chunk;
    /** Chunks this window has asked for, 8 x 8 around the start. */
    private long touched;
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

    private final StateCells states = new StateCells();

    /** 16 x 4 x 16 blocks. */
    private static final class Part {
        private int x = Integer.MIN_VALUE;
        private int y;
        private int z;
        private int generation;
        private final short[] cells = new short[1024];
    }

    private static final Part NONE = new Part();

    private WalkWindow() {
    }

    static void reset() {
        opened = 0;
        forgotten = 0;
        read = 0;
    }

    /** Windows, how often the shared cells were forgotten, and blocks read from the world. */
    static String counters() {
        return "oken=" + opened + " oknoPozabljeno=" + forgotten + " oknoBranj=" + read;
    }

    /** Opens the window for one {@code pathFollow}; null when it is taken. */
    static WalkWindow open(World world, EntityLiving entity) {
        WalkWindow w = SHARED;
        Thread t = Thread.currentThread();
        if (w.owner != t) {
            // An integrated server starts a new thread per world; two at once do not happen in one game.
            if (w.owner != null && w.owner.isAlive() || world.isRemote) {
                return null;
            }
            w.owner = t;
            w.busy = false;
            w.share(BlockChanges.patched());
        }
        if (w.busy || TYPES.length > BITS - 1) {
            return null;
        }
        ++opened;
        w.last = NONE;
        w.touched = 0L;
        w.busy = true;
        w.ready = false;
        w.world = world;
        w.entity = entity;
        long tick = world.getTotalWorldTime();
        int changes = BlockChanges.count();
        if (!w.shared || w.personal || tick < w.tick || tick - w.tick >= KEEP || changes != w.changes || w.place.get() != world) {
            w.forget();
            w.tick = tick;
            w.changes = changes;
            if (w.place.get() != world) {
                w.place = new WeakReference<World>(world);
            }
        }
        return w;
    }

    void close() {
        this.world = null;
        this.entity = null;
        this.chunk = null;
        this.busy = false;
    }

    void share(boolean on) {
        BlockChanges.watch(this.owner);
        this.shared = on;
        this.forget();
    }

    private void forget() {
        ++forgotten;
        this.last = NONE;
        this.personal = false;
        if (++this.generation == 0) {
            Arrays.fill(this.parts, null);
            this.generation = 1;
        }
    }

    private void prepare(Vec3d from, int sx, int sy, int sz) {
        int x = MathHelper.floor(from.x), y = (int) from.y, z = MathHelper.floor(from.z);
        if (x >> 4 != this.x0 >> 4 || z >> 4 != this.z0 >> 4) {
            this.touched = 0L;
        }
        if (this.ready && x == this.x0 && y == this.y0 && z == this.z0 && sx == this.sizeX && sy == this.sizeY && sz == this.sizeZ) {
            return;
        }
        this.ready = true;
        this.x0 = x;
        this.y0 = y;
        this.z0 = z;
        this.sizeX = sx;
        this.sizeY = sy;
        this.sizeZ = sz;
        this.onRail = 0;
        int need = (sx + 2) * (sz + 2) * 2;
        if (need > this.wide.length) {
            this.wide = new byte[need];
        } else {
            Arrays.fill(this.wide, (byte) 0);
        }
    }

    boolean direct(Vec3d from, Vec3d to, int sx, int sy, int sz) {
        int x = MathHelper.floor(from.x);
        int z = MathHelper.floor(from.z);
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        double length = dx * dx + dz * dz;
        if (length < 1.0E-8D) {
            return false;
        }
        this.prepare(from, sx, sy, sz);
        double scale = 1.0D / Math.sqrt(length);
        dx = dx * scale;
        dz = dz * scale;
        int y = (int) from.y;
        if (!this.safe(x, y, z, true, from, dx, dz)) {
            return false;
        }
        double stepX = 1.0D / Math.abs(dx);
        double stepZ = 1.0D / Math.abs(dz);
        double nextX = (double) x - from.x;
        double nextZ = (double) z - from.z;
        if (dx >= 0.0D) {
            ++nextX;
        }
        if (dz >= 0.0D) {
            ++nextZ;
        }
        nextX = nextX / dx;
        nextZ = nextZ / dz;
        int signX = dx < 0.0D ? -1 : 1;
        int signZ = dz < 0.0D ? -1 : 1;
        int endX = MathHelper.floor(to.x);
        int endZ = MathHelper.floor(to.z);
        int leftX = endX - x;
        int leftZ = endZ - z;
        while (leftX * signX > 0 || leftZ * signZ > 0) {
            if (nextX < nextZ) {
                nextX += stepX;
                x += signX;
                leftX = endX - x;
            } else {
                nextZ += stepZ;
                z += signZ;
                leftZ = endZ - z;
            }
            if (!this.safe(x, y, z, false, from, dx, dz)) {
                return false;
            }
        }
        return true;
    }

    /** {@code isSafeToStandAt}; the first place is checked one block wider on every side. */
    private boolean safe(int x, int y, int z, boolean wide, Vec3d from, double dx, double dz) {
        int sx = wide ? this.sizeX + 2 : this.sizeX;
        int sz = wide ? this.sizeZ + 2 : this.sizeZ;
        int sy = this.sizeY;
        int x1 = x - sx / 2;
        int z1 = z - sz / 2;
        // isPositionClear, in the order of BlockPos.getAllInBox
        for (int bz = z1; bz < z1 + sz; ++bz) {
            for (int by = y; by < y + sy; ++by) {
                for (int bx = x1; bx < x1 + sx; ++bx) {
                    double ax = (double) bx + 0.5D - from.x;
                    double az = (double) bz + 0.5D - from.z;
                    if (ax * dx + az * dz >= 0.0D && (this.cell(bx, by, bz) & PASS) == 0) {
                        return false;
                    }
                }
            }
        }
        for (int bx = x1; bx < x1 + sx; ++bx) {
            for (int bz = z1; bz < z1 + sz; ++bz) {
                double ax = (double) bx + 0.5D - from.x;
                double az = (double) bz + 0.5D - from.z;
                if (ax * dx + az * dz >= 0.0D) {
                    int at = wide ? ((bx - x1) * sz + bz - z1) * 2 : -1;
                    int type = this.volume(at, bx, y - 1, bz, sx, sy, sz);
                    if (type == WATER || type == LAVA || type == OPEN) {
                        return false;
                    }
                    type = this.volume(wide ? at + 1 : -1, bx, y, bz, sx, sy, sz);
                    float f = this.entity.getPathPriority(TYPES[type]);
                    if (f < 0.0F || f >= 8.0F) {
                        return false;
                    }
                    if (type == DAMAGE_FIRE || type == DANGER_FIRE || type == DAMAGE_OTHER) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** {@code getPathNodeType(world, x, y, z, entity, sx, sy, sz, true, true)}. */
    private int volume(int at, int x, int y, int z, int sx, int sy, int sz) {
        if (at >= 0 && this.wide[at] != 0) {
            return this.wide[at] - 1;
        }
        long mask = 0L;
        int first = BLOCKED;
        for (int i = 0; i < sx; ++i) {
            for (int j = 0; j < sy; ++j) {
                for (int k = 0; k < sz; ++k) {
                    int type = this.type(x + i, y + j, z + k);
                    if (type == WOOD_DOOR) {
                        type = WALKABLE;
                    } else if (type == RAIL && !this.onRail()) {
                        type = FENCE;
                    }
                    if (i == 0 && j == 0 && k == 0) {
                        first = type;
                    }
                    mask |= 1L << type;
                }
            }
        }
        int result = this.choose(mask, first);
        if (at >= 0) {
            this.wide[at] = (byte) (result + 1);
        }
        return result;
    }

    private int choose(long mask, int first) {
        if ((mask & 1L << FENCE) != 0L) {
            return FENCE;
        }
        int best = BLOCKED;
        for (long left = mask; left != 0L; left &= left - 1L) {
            int type = Long.numberOfTrailingZeros(left);
            float priority = this.entity.getPathPriority(TYPES[type]);
            if (priority < 0.0F) {
                return type;
            }
            if (priority >= this.entity.getPathPriority(TYPES[best])) {
                best = type;
            }
        }
        return first == OPEN && this.entity.getPathPriority(TYPES[best]) == 0.0F ? OPEN : best;
    }

    private boolean onRail() {
        if (this.onRail == 0) {
            BlockPos at = new BlockPos(this.entity);
            this.onRail = this.world.getBlockState(at).getBlock() instanceof BlockRailBase
                    || this.world.getBlockState(at.down()).getBlock() instanceof BlockRailBase ? 1 : 2;
        }
        return this.onRail == 1;
    }

    /** {@code getPathNodeType(world, x, y, z)}. */
    private int type(int x, int y, int z) {
        int cell = this.cell(x, y, z);
        int known = cell >>> TYPE;
        if (known != 0) {
            if (known == WALKABLE + 1 || known == DANGER_CACTUS + 1 || known == DANGER_FIRE + 1 || known == DANGER_OTHER + 1) {
                this.around(x, y, z);
            }
            return known - 1;
        }
        int type = (cell >>> RAW & BITS) - 1;
        if (type == OPEN && y >= 1) {
            int below = this.cell(x, y - 1, z);
            int raw = (below >>> RAW & BITS) - 1;
            type = raw != WALKABLE && raw != OPEN && raw != WATER && raw != LAVA ? WALKABLE : OPEN;
            if (raw == DAMAGE_FIRE || (below & MAGMA) != 0) {
                type = DAMAGE_FIRE;
            }
            if (raw == DAMAGE_CACTUS) {
                type = DAMAGE_CACTUS;
            }
            if (raw == DAMAGE_OTHER) {
                type = DAMAGE_OTHER;
            }
        }
        if (type == WALKABLE) {
            type = this.neighbours(x, y, z);
        }
        // The neighbours may have moved `last` to another part, or even taken the place of this one.
        this.cell(x, y, z);
        this.last.cells[at(x, y, z)] = (short) (cell | type + 1 << TYPE);
        return type;
    }

    /** The chunks of the neighbours the original would read again. */
    private void around(int x, int y, int z) {
        int x0 = x - 1 >> 4, x1 = x + 1 >> 4, z0 = z - 1 >> 4, z1 = z + 1 >> 4;
        if ((x0 != x1 || z0 != z1) && y >= 0 && y < 256) {
            this.touch(x0, z0);
            this.touch(x0, z1);
            this.touch(x1, z0);
            this.touch(x1, z1);
        }
    }

    private void touch(int cx, int cz) {
        int dx = cx - (this.x0 >> 4) + 4, dz = cz - (this.z0 >> 4) + 4;
        if ((dx | dz) >>> 3 == 0) {
            long bit = 1L << (dx << 3 | dz);
            if ((this.touched & bit) != 0L) {
                return;
            }
            this.touched |= bit;
        }
        this.chunk(cx, cz);
    }

    /** {@code checkNeighborBlocks} of a walkable block; the last dangerous neighbour decides. */
    private int neighbours(int x, int y, int z) {
        int danger = 0;
        for (int i = -1; i <= 1; ++i) {
            for (int j = -1; j <= 1; ++j) {
                if (i != 0 || j != 0) {
                    int near = this.cell(x + i, y, z + j) >>> NEAR & 3;
                    if (near != 0) {
                        danger = near;
                    }
                }
            }
        }
        switch (danger) {
            case NEAR_CACTUS:
                return DANGER_CACTUS;
            case NEAR_FIRE:
                return DANGER_FIRE;
            case NEAR_OTHER:
                return DANGER_OTHER;
            default:
                return WALKABLE;
        }
    }

    private static int at(int x, int y, int z) {
        return (y & 3) << 8 | (z & 15) << 4 | x & 15;
    }

    private int cell(int x, int y, int z) {
        Part p = this.last;
        if (p.x != x >> 4 || p.z != z >> 4 || p.y != y >> 2) {
            p = this.part(x >> 4, y >> 2, z >> 4);
        }
        int at = at(x, y, z);
        int cell = p.cells[at];
        if (cell == 0) {
            p.cells[at] = (short) (cell = this.read(x, y, z));
        }
        return cell;
    }

    private Part part(int px, int py, int pz) {
        if (py >= 0 && py < 64) {
            this.touch(px, pz);
        }
        int slot = px & 7 | (pz & 7) << 3 | (py & 3) << 6;
        Part p = this.parts[slot];
        if (p == null) {
            this.parts[slot] = p = new Part();
        }
        if (p.generation != this.generation || p.x != px || p.y != py || p.z != pz) {
            Arrays.fill(p.cells, (short) 0);
            p.generation = this.generation;
            p.x = px;
            p.y = py;
            p.z = pz;
        }
        return this.last = p;
    }

    private int read(int x, int y, int z) {
        ++read;
        BlockPos.MutableBlockPos p = this.pos.setPos(x, y, z);
        IBlockState state = this.world.isOutsideBuildHeight(p) ? Blocks.AIR.getDefaultState()
                : this.chunk(x >> 4, z >> 4).getBlockState(x, y, z);
        int cell = this.states.get(state);
        if (cell > 0) {
            return cell;
        }
        this.personal |= cell == StateCells.ASK_FOR_NPC;
        return ask(state, this.world, new BlockPos(x, y, z), this.entity);
    }

    /** Also marks the chunk as in use, as every block read does. */
    private Chunk chunk(int cx, int cz) {
        Chunk c = this.chunk;
        if (c == null || c.x != cx || c.z != cz) {
            this.chunk = c = this.world.getChunkFromChunkCoords(cx, cz);
        }
        return c;
    }

    /** What a cell keeps of one block: {@code getPathNodeTypeRaw}, the test of a neighbour, {@code isPassable}. */
    static int ask(IBlockState state, IBlockAccess world, BlockPos pos, EntityLiving entity) {
        Block block = state.getBlock();
        PathNodeType own = block.getAiPathNodeType(state, world, pos, entity);
        boolean pass = block.isPassable(world, pos);
        int near = block == Blocks.CACTUS || own == PathNodeType.DAMAGE_CACTUS ? NEAR_CACTUS
                : block == Blocks.FIRE || own == PathNodeType.DAMAGE_FIRE ? NEAR_FIRE
                : own == PathNodeType.DAMAGE_OTHER ? NEAR_OTHER : 0;
        PathNodeType raw = own != null ? own : raw(state, block, pass);
        return raw.ordinal() + 1 << RAW | near << NEAR | (pass ? PASS : 0) | (block == Blocks.MAGMA ? MAGMA : 0);
    }

    private static PathNodeType raw(IBlockState state, Block block, boolean pass) {
        Material material = state.getMaterial();
        if (material == Material.AIR) {
            return PathNodeType.OPEN;
        }
        if (block == Blocks.TRAPDOOR || block == Blocks.IRON_TRAPDOOR || block == Blocks.WATERLILY) {
            return PathNodeType.TRAPDOOR;
        }
        if (block == Blocks.FIRE) {
            return PathNodeType.DAMAGE_FIRE;
        }
        if (block == Blocks.CACTUS) {
            return PathNodeType.DAMAGE_CACTUS;
        }
        if (block instanceof BlockDoor) {
            boolean open = state.getValue(BlockDoor.OPEN);
            if (material == Material.WOOD && !open) {
                return PathNodeType.DOOR_WOOD_CLOSED;
            }
            if (material == Material.IRON && !open) {
                return PathNodeType.DOOR_IRON_CLOSED;
            }
            if (open) {
                return PathNodeType.DOOR_OPEN;
            }
        }
        if (block instanceof BlockRailBase) {
            return PathNodeType.RAIL;
        }
        if (block instanceof BlockFence || block instanceof BlockWall
                || block instanceof BlockFenceGate && !state.getValue(BlockFenceGate.OPEN)) {
            return PathNodeType.FENCE;
        }
        if (material == Material.WATER) {
            return PathNodeType.WATER;
        }
        if (material == Material.LAVA) {
            return PathNodeType.LAVA;
        }
        return pass ? PathNodeType.OPEN : PathNodeType.BLOCKED;
    }

    /** Block state to cell, for blocks whose answers come from the state alone; otherwise how the block is asked. */
    static final class StateCells {
        /** The block may look at the NPC or anything else. */
        static final int ASK_FOR_NPC = 0;
        /** One of the game's own blocks that looks at block states: doors, gates, trapdoors, snow. */
        static final int ASK_FOR_PLACE = -1;
        private static final int MAX = 1 << 14;
        private IBlockState[] keys = new IBlockState[256];
        private int[] values = new int[256];
        private int size;
        private IBlockState last;
        private IBlockState before;
        private int lastValue;
        private int beforeValue;

        /** Mostly the air and the ground of the place, in turn. */
        int get(IBlockState state) {
            if (state == this.last) {
                return this.lastValue;
            }
            if (state == this.before) {
                return this.beforeValue;
            }
            this.before = this.last;
            this.beforeValue = this.lastValue;
            this.lastValue = this.find(state);
            this.last = state;
            return this.lastValue;
        }

        private int find(IBlockState state) {
            int mask = this.keys.length - 1;
            int i = slot(state, mask);
            while (this.keys[i] != null) {
                if (this.keys[i] == state) {
                    return this.values[i];
                }
                i = i + 1 & mask;
            }
            Class<?> block = state.getBlock().getClass();
            int value = ofPlace(block) ? ASK_FOR_PLACE : ASK_FOR_NPC;
            if (fixed(block)) {
                try {
                    value = ask(state, null, BlockPos.ORIGIN, null);
                } catch (RuntimeException e) {
                    // Another mod changed Block itself: this block is asked every time.
                }
            }
            if (this.size < MAX) {
                if (++this.size * 2 > this.keys.length) {
                    this.grow();
                }
                this.put(state, value);
            }
            return value;
        }

        private void put(IBlockState state, int value) {
            int mask = this.keys.length - 1;
            int i = slot(state, mask);
            while (this.keys[i] != null) {
                i = i + 1 & mask;
            }
            this.keys[i] = state;
            this.values[i] = value;
        }

        private void grow() {
            IBlockState[] k = this.keys;
            int[] v = this.values;
            this.keys = new IBlockState[k.length * 2];
            this.values = new int[k.length * 2];
            for (int i = 0; i < k.length; ++i) {
                if (k[i] != null) {
                    this.put(k[i], v[i]);
                }
            }
        }

        private static int slot(IBlockState state, int mask) {
            int h = System.identityHashCode(state);
            return (h ^ h >>> 12) & mask;
        }

        /** True when the class keeps {@code Block}'s own methods, which look at nothing but the block. */
        static boolean fixed(Class<?> c) {
            try {
                return plain(c) && passable(c) == Block.class;
            } catch (LinkageError e) {
                return false;
            }
        }

        /** True when only {@code isPassable} differs and it is the game's own: those look at block states. */
        static boolean ofPlace(Class<?> c) {
            try {
                return plain(c) && passable(c).getName().startsWith("net.minecraft.block.");
            } catch (LinkageError e) {
                return false;
            }
        }

        private static boolean plain(Class<?> c) {
            return maker(c, "getAiPathNodeType", IBlockState.class, IBlockAccess.class, BlockPos.class) == Block.class
                    && maker(c, "getAiPathNodeType", IBlockState.class, IBlockAccess.class, BlockPos.class, EntityLiving.class) == Block.class
                    && maker(c, "isBurning", IBlockAccess.class, BlockPos.class) == Block.class;
        }

        private static Class<?> passable(Class<?> c) {
            Class<?> named = maker(c, "isPassable", IBlockAccess.class, BlockPos.class);
            return named != Block.class ? named : maker(c, "func_176205_b", IBlockAccess.class, BlockPos.class);
        }

        /** The class whose method is used; {@code Block} when none below it has its own. */
        private static Class<?> maker(Class<?> c, String name, Class<?>... args) {
            for (Class<?> k = c; k != null && k != Block.class; k = k.getSuperclass()) {
                try {
                    k.getDeclaredMethod(name, args);
                    return k;
                } catch (NoSuchMethodException e) {
                    // not declared here
                }
            }
            return Block.class;
        }
    }
}
