package noppes.npcs.rework.nav;

import net.minecraft.pathfinding.NodeProcessor;
import net.minecraft.pathfinding.PathFinder;

/** M4.11: server-thread switch. An epoch also invalidates an unobserved 0/1/0 transition. */
public final class PathDiagonal {
    private static int mode;
    private static long epoch;
    private static long aiSearches;
    private static long probeSearches;

    private PathDiagonal() { }

    public static void setMode(int value) {
        int next = value == 1 ? 1 : 0;
        if (next != mode) { mode = next; ++epoch; }
    }

    public static int mode() { return mode; }
    public static boolean on() { return mode == 1; }
    public static long epoch() { return epoch; }
    public static void reset() { aiSearches = 0; probeSearches = 0; }
    static void searched(boolean probe) { if (probe) { ++probeSearches; } else { ++aiSearches; } }
    public static String counters() { return "diagAi=" + aiSearches + " diagSonda=" + probeSearches; }

    /** Same selection for AI and independent probes; other navigation stacks stay vanilla. */
    public static PathFinder finder(NodeProcessor processor, boolean probe) {
        return processor instanceof RwWalkNodeProcessor
                ? new GroundPathFinder((RwWalkNodeProcessor) processor, probe) : new PathFinder(processor);
    }
}
