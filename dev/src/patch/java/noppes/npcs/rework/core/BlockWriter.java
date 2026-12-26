package noppes.npcs.rework.core;

import java.util.Arrays;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.BitArray;
import net.minecraft.world.chunk.IBlockStatePalette;
import net.minecraft.world.chunk.NibbleArray;

/**
 * M23: the blocks of a chunk section for the save file ({@code BlockStateContainer.getDataForNBT}). The game looks up the number of
 * every one of the 4096 blocks; that was most of the hitch at every autosave. Here the number is looked up once for every kind of
 * block in the section. The bytes are the same. Part of {@link ChunkMap}'s switch (RwBlockReads).
 */
public final class BlockWriter {
    /** The answer that means: the original has to run. */
    public static final NibbleArray ORIGINAL = new NibbleArray();
    private static final int UNKNOWN = Integer.MIN_VALUE;

    private BlockWriter() {
    }

    /** From the start of the method; returns what it returns, the high bits of the numbers or null. */
    public static NibbleArray write(BitArray storage, IBlockStatePalette palette, byte[] blocks, NibbleArray data) {
        int mode = ChunkMap.mode();
        if (mode == ChunkMap.ORIGINAL || storage == null || palette == null || blocks.length != 4096 || data.getData().length != 2048) {
            return ORIGINAL;
        }
        if (mode == ChunkMap.VERIFY) {
            byte[] fast = new byte[4096], slow = new byte[4096];
            NibbleArray fastLow = new NibbleArray(), slowLow = new NibbleArray();
            NibbleArray high = fast(storage, palette, fast, fastLow.getData());
            if (high != ORIGINAL) {
                NibbleArray expected = slow(storage, palette, slow, slowLow);
                ChunkMap.differs("saved blocks", !Arrays.equals(fast, slow) || !Arrays.equals(fastLow.getData(), slowLow.getData())
                        || (high == null) != (expected == null) || high != null && !Arrays.equals(high.getData(), expected.getData()));
            }
            return ORIGINAL;
        }
        return fast(storage, palette, blocks, data.getData());
    }

    private static int number(IBlockStatePalette palette, int entry) {
        IBlockState state = palette.getBlockState(entry);
        return Block.BLOCK_STATE_IDS.get(state == null ? Blocks.AIR.getDefaultState() : state);
    }

    /** {@link #number} through the last numbers seen; the table of the game itself says whether a remembered one still holds. */
    private static int known(IBlockStatePalette palette, int entry) {
        IBlockState state = palette.getBlockState(entry);
        if (state == null) {
            state = Blocks.AIR.getDefaultState();
        }
        int[] seen = SEEN.get();
        int slot = System.identityHashCode(state) & seen.length - 1, n = seen[slot];
        if (n < 0 || Block.BLOCK_STATE_IDS.getByValue(n) != state) {
            seen[slot] = n = Block.BLOCK_STATE_IDS.get(state);
        }
        return n;
    }

    private static final ThreadLocal<int[]> SEEN = new ThreadLocal<int[]>() {
        @Override
        protected int[] initialValue() {
            int[] none = new int[1024];
            Arrays.fill(none, -1);
            return none;
        }
    };

    private static NibbleArray fast(BitArray storage, IBlockStatePalette palette, byte[] blocks, byte[] low) {
        long[] a = storage.getBackingLongArray();
        int bits = a.length >> 6;
        // More kinds than 256: the numbers themselves are stored, and a table would cost more than it saves.
        if (storage.size() != 4096 || bits < 1 || bits > 8 || a.length != bits << 6) {
            return ORIGINAL;
        }
        int[] number = new int[1 << bits];
        Arrays.fill(number, UNKNOWN);
        int mask = (1 << bits) - 1;
        byte[] high = null;
        for (int i = 0, bit = 0; i < 4096; ++i, bit += bits) {
            int word = bit >> 6, shift = bit & 63;
            int entry = (int) (a[word] >>> shift);
            if (shift + bits > 64) {
                entry |= (int) (a[word + 1] << 64 - shift);
            }
            entry &= mask;
            int n = number[entry];
            if (n == UNKNOWN) {
                number[entry] = n = known(palette, entry);
            }
            int half = (i & 1) << 2;
            if ((n >> 12 & 15) != 0) {
                if (high == null) {
                    high = new byte[2048];
                }
                high[i >> 1] |= (n >> 12 & 15) << half;
            }
            blocks[i] = (byte) (n >> 4);
            low[i >> 1] = (byte) (low[i >> 1] & 240 >> half | (n & 15) << half);
        }
        return high == null ? null : new NibbleArray(high);
    }

    /** The loop of the game, for {@link ChunkMap#VERIFY} and the tests. */
    static NibbleArray slow(BitArray storage, IBlockStatePalette palette, byte[] blocks, NibbleArray data) {
        NibbleArray high = null;
        for (int i = 0; i < 4096; ++i) {
            int n = number(palette, storage.getAt(i));
            int x = i & 15, y = i >> 8 & 15, z = i >> 4 & 15;
            if ((n >> 12 & 15) != 0) {
                if (high == null) {
                    high = new NibbleArray();
                }
                high.set(x, y, z, n >> 12 & 15);
            }
            blocks[i] = (byte) (n >> 4 & 255);
            data.set(x, y, z, n & 15);
        }
        return high;
    }
}
