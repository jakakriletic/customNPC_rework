package noppes.npcs.rework.core;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.Arrays;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldServerMulti;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.ChunkProviderServer;
import noppes.npcs.LogWriter;

/**
 * M18: the loaded chunks of a server world ({@code ChunkProviderServer.id2ChunkMap}), with the chunks just asked for
 * at hand. Every block read asks for its chunk, and an NPC reads more than a hundred blocks a tick from one or two
 * chunks. Every change of the map forgets them; only the world's thread uses them.
 */
public final class ChunkMap extends Long2ObjectOpenHashMap<Chunk> {
    public static final int ORIGINAL = 0;
    public static final int ON = 1;
    public static final int VERIFY = 2;

    private static final long serialVersionUID = 1L;

    private static int mode = ORIGINAL;
    static long compared;
    static long mismatches;

    private final transient Thread owner = Thread.currentThread();
    private final transient Chunk[] recent = new Chunk[64];
    private transient int known;

    /** The constructor {@code ChunkProviderServer} calls. */
    public ChunkMap(int expected) {
        super(expected);
    }

    public static void setMode(int m) {
        mode = m >= ORIGINAL && m <= VERIFY ? m : ORIGINAL;
    }

    public static int mode() {
        return mode;
    }

    public static void reset() {
        compared = 0;
        mismatches = 0;
    }

    public static long compared() {
        return compared;
    }

    public static long mismatches() {
        return mismatches;
    }

    static void differs(String what, boolean different) {
        ++compared;
        if (different && ++mismatches <= 5) {
            LogWriter.info("RWFAST blocks mismatch: " + what);
        }
    }

    /** From the start of {@code World.getChunkFromChunkCoords}: a loaded chunk, or null for the original way. */
    public static Chunk near(IChunkProvider provider, int x, int z) {
        if (mode == ORIGINAL || provider == null || provider.getClass() != ChunkProviderServer.class) {
            return null;
        }
        Object map = ((ChunkProviderServer) provider).id2ChunkMap;
        if (!(map instanceof ChunkMap) || ((ChunkMap) map).owner != Thread.currentThread()) {
            return null;
        }
        Chunk chunk = ((ChunkMap) map).find(x, z);
        if (chunk != null) {
            // as ChunkProviderServer.getLoadedChunk
            chunk.unloadQueued = false;
        }
        return chunk;
    }

    /** The map of a world whose chunks are found the vanilla way, on that world's thread; otherwise null. */
    static ChunkMap of(World world) {
        if (world.getClass() != WorldServer.class && world.getClass() != WorldServerMulti.class) {
            return null;
        }
        IChunkProvider provider = world.getChunkProvider();
        if (provider == null || provider.getClass() != ChunkProviderServer.class) {
            return null;
        }
        Object map = ((ChunkProviderServer) provider).id2ChunkMap;
        return map instanceof ChunkMap && ((ChunkMap) map).owner == Thread.currentThread() ? (ChunkMap) map : null;
    }

    /** {@code get} for the world's thread. */
    Chunk find(int x, int z) {
        if (this.size != this.known) {
            // An iterator removes without calling remove().
            this.forget();
        }
        int slot = x & 7 | (z & 7) << 3;
        Chunk chunk = this.recent[slot];
        if (chunk == null || chunk.x != x || chunk.z != z) {
            chunk = super.get(ChunkPos.asLong(x, z));
            if (chunk != null && chunk.x == x && chunk.z == z) {
                this.recent[slot] = chunk;
            }
        } else if (mode == VERIFY) {
            differs("chunk " + x + "," + z, chunk != super.get(ChunkPos.asLong(x, z)));
        }
        return chunk;
    }

    private void forget() {
        BlockChanges.changed();
        Arrays.fill(this.recent, null);
        this.known = this.size;
    }

    @Override
    public boolean containsKey(long key) {
        return mode == ON && this.owner == Thread.currentThread() && this.find((int) key, (int) (key >>> 32)) != null
                || super.containsKey(key);
    }

    @Override
    public Chunk put(long key, Chunk chunk) {
        Chunk before = super.put(key, chunk);
        this.forget();
        return before;
    }

    @Override
    @Deprecated
    public Chunk put(Long key, Chunk chunk) {
        return this.put(key.longValue(), chunk);
    }

    @Override
    public Chunk remove(long key) {
        Chunk before = super.remove(key);
        this.forget();
        return before;
    }

    @Override
    @Deprecated
    public Chunk remove(Object key) {
        return this.remove(((Long) key).longValue());
    }

    @Override
    public void clear() {
        super.clear();
        this.forget();
    }
}
