package si.ladja.xaerofleet.diorama;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Biomes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

/**
 * Notes the columns of the chunks around the player: each soon after it arrives, and then again and again, near
 * ones more often, so that what is built or blown up shows on the map. A little every tick, never a lot at once.
 */
final class ChunkWatcher {
    private static final long BUDGET_NANOS = 900_000;
    /** Ticks before a new chunk is noted: the ones around it, and late block updates, come first. */
    private static final int SETTLE = 30;

    private final BlockLooks looks;
    private final Map<Long, Integer> fresh = new LinkedHashMap<>();
    private final Map<Long, Integer> hashes = new LinkedHashMap<>();
    private final ArrayDeque<int[]> round = new ArrayDeque<>();
    private int ticks, nearIndex;
    private long noted, nanos, longest;

    ChunkWatcher(BlockLooks looks) { this.looks = looks; }

    void loaded(int cx, int cz) { fresh.put(MapSpace.pack(cx, cz), ticks + SETTLE); }

    void clear() {
        fresh.clear();
        hashes.clear();
        round.clear();
    }

    void tick(World world, MapSpace space) {
        ticks++;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null) return;
        long until = System.nanoTime() + BUDGET_NANOS;
        int px = mc.player.chunkCoordX, pz = mc.player.chunkCoordZ;
        while (!fresh.isEmpty() && System.nanoTime() < until) {
            Map.Entry<Long, Integer> first = fresh.entrySet().iterator().next();
            if (first.getValue() > ticks) break;
            long k = first.getKey();
            fresh.remove(k);
            note(world, space, (int) (k >> 32), (int) k);
        }
        if (ticks % 4 == 0 && System.nanoTime() < until) {
            nearIndex = (nearIndex + 1) % 25;
            note(world, space, px + nearIndex % 5 - 2, pz + nearIndex / 5 - 2);
        }
        if (round.isEmpty()) {
            int r = Math.min(16, mc.gameSettings.renderDistanceChunks);
            for (int z = -r; z <= r; z++) for (int x = -r; x <= r; x++) round.add(new int[] {px + x, pz + z});
        }
        if (ticks % 2 == 0 && System.nanoTime() < until) {
            int[] c = round.poll();
            if (c != null) note(world, space, c[0], c[1]);
        }
        if (hashes.size() > 8192) hashes.clear();
    }

    private void note(World world, MapSpace space, int cx, int cz) {
        Chunk chunk = world.getChunkProvider().getLoadedChunk(cx, cz);
        if (chunk == null || chunk.isEmpty()) return;
        long from = System.nanoTime();
        ColumnChunk c = new Live(chunk).build(looks);
        long took = System.nanoTime() - from;
        noted++;
        nanos += took;
        longest = Math.max(longest, took);
        if (c == null || c.maxTop < 0) return;
        Integer last = hashes.put(MapSpace.pack(cx, cz), c.hash);
        if (last == null || last != c.hash) space.offer(cx, cz, c);
    }

    /** What this has cost so far, in words. */
    String cost() {
        return String.format("%d chunks noted, %.0f us each, longest %.1f ms", noted, noted == 0 ? 0 : nanos / 1e3 / noted, longest / 1e6);
    }

    private static final class Live extends VoxelChunk {
        private final ExtendedBlockStorage[] storage;
        private final byte[] biomes;
        private final Chunk chunk;
        private final int height;
        private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        private IBlockState last;
        private int lastId;

        Live(Chunk chunk) {
            this.chunk = chunk;
            storage = chunk.getBlockStorageArray();
            biomes = chunk.getBiomeArray();
            int h = -1;
            for (int i = 0; i < storage.length; i++) if (storage[i] != Chunk.NULL_BLOCK_STORAGE && !storage[i].isEmpty()) h = i * 16 + 15;
            height = h;
        }
        @Override int height() { return height; }
        @Override int state(int x, int y, int z) {
            ExtendedBlockStorage s = storage[y >> 4];
            if (s == Chunk.NULL_BLOCK_STORAGE) return 0;
            IBlockState state = s.get(x, y & 15, z);
            if (state == last) return lastId;
            last = state;
            return lastId = Block.getStateId(state);
        }
        @Override int biome(int x, int z) {
            int b = biomes.length == 256 ? biomes[z << 4 | x] & 255 : 255;
            if (b != 255) return b;
            pos.setPos(chunk.x * 16 + x, 64, chunk.z * 16 + z);
            return Biome.getIdForBiome(chunk.getWorld() == null ? Biomes.PLAINS : chunk.getWorld().getBiome(pos));
        }
    }
}
