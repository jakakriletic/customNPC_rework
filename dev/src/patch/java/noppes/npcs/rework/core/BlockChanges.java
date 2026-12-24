package noppes.npcs.rework.core;

/**
 * M18: counts block changes on the server thread, so that what is known about blocks can be kept until one changes.
 * {@link BlockReadsPatch} calls it from {@code BlockStateContainer.set}, through which every block is written;
 * {@link ChunkMap} when a chunk comes or goes.
 */
public final class BlockChanges {
    /** Only this thread counts: two threads adding to one number could lose a change. */
    private static Thread thread;
    private static int count;

    private BlockChanges() {
    }

    public static void changed() {
        if (Thread.currentThread() == thread) {
            ++count;
        }
    }

    public static void watch(Thread t) {
        thread = t;
    }

    /** For the watched thread. */
    public static int count() {
        return count;
    }

    /** Without the patch nothing is counted and nothing may be kept. */
    public static boolean patched() {
        return "1".equals(System.getProperty(BlockReadsPatch.PROP_PATCH + BlockReadsPatch.BLOCKS));
    }
}
