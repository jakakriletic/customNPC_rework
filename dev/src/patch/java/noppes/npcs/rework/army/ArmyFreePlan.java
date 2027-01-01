package noppes.npcs.rework.army;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import noppes.npcs.rework.formation.FormationMath;
import noppes.npcs.rework.formation.FormationShape;
import noppes.npcs.rework.formation.Slot;
import noppes.npcs.rework.formation.SlotAssigner;
import noppes.npcs.rework.formation.SquadOrder;

/** M11.11: pure geometry and per-member progress rules of the free-for-all march (no world access).
 * Members walk side by side on lines of their own and never wait for each other; the formation is taken only at the goal.
 */
public final class ArmyFreePlan {
    /** A member that moved less than this in {@link #CHECK} ticks is stuck. */
    public static final double MOVE = 1.5;
    public static final int CHECK = 60;
    /** Progress from the first failed recovery that clears the failure count. */
    public static final double PROGRESS = 3.0;
    /** Consecutive recoveries without progress before a member is blocked. */
    public static final int MAX_FAILS = 5;
    /** A blocked member retries one search this often, and gives up for completion after GIVE_UP. */
    public static final int RETRY = 200;
    public static final int GIVE_UP = 600;

    private ArmyFreePlan() { }

    /** Project the actual displacement from the centroid into the march frame, without sorting. */
    public static Slot offset(double x, double z, double yaw) {
        return new Slot(x * FormationMath.rightX(yaw) + z * FormationMath.rightZ(yaw),
                -x * FormationMath.forwardX(yaw) - z * FormationMath.forwardZ(yaw));
    }

    /** Destination slots of the whole army; wide enough that 200 members are not 50 rows deep. */
    public static Slot[] slots(SquadOrder.Shape shape, int n) { return slots(shape, n, 0); }

    /** As above with a chosen number of files (0 = automatic); a ring has none. */
    public static Slot[] slots(SquadOrder.Shape shape, int n, int files) {
        if (n < 1) { return new Slot[0]; }
        int w = files > 0 ? Math.min(files, n) : width(shape, n);
        switch (shape) {
            case OBRAMBA: return FormationShape.ring(n, 3);
            case KOLONA: return FormationShape.column(n, w);
            case WEDGE: return FormationShape.wedge(n);
            case SQUARE: return FormationShape.square(n);
            case TIGHT: return FormationShape.tight(n, w);
            case LOOSE: return FormationShape.loose(n, w);
            case HORNS: return FormationShape.horns(n, w);
            default: return FormationShape.legion(n, w);
        }
    }

    /** Width of the front n members march in: a lane each, but a big army is several ranks deep. */
    public static double front(int n, double lane) { return n < 2 ? 0 : Math.min((n - 1) * lane, 8 + 4.5 * Math.sqrt(n)); }

    /** Which chunks are there to look at. */
    public interface Loaded { boolean loaded(int cx, int cz); }

    private static final int BACK = 3, AHEAD = 7;

    /**
     * Loaded chunks a march looks at: three around every member, seven towards the goal, and the surroundings of the
     * goal once it is that near. Nearest first, at most {@code cap}.
     */
    public static LongOpenHashSet region(LongOpenHashSet members, double goalX, double goalZ, int cap, Loaded loaded) {
        LongOpenHashSet out = new LongOpenHashSet();
        int gx = (int) Math.floor(goalX) >> 4, gz = (int) Math.floor(goalZ) >> 4;
        java.util.List<int[]> steps = new java.util.ArrayList<int[]>();
        for (int dx = -AHEAD; dx <= AHEAD; dx++) { for (int dz = -AHEAD; dz <= AHEAD; dz++) { steps.add(new int[] {dx, dz}); } }
        java.util.Collections.sort(steps, (a, b) -> Integer.compare(a[0] * a[0] + a[1] * a[1], b[0] * b[0] + b[1] * b[1]));
        boolean goalNear = false;
        for (int[] s : steps) {
            double d = Math.hypot(s[0], s[1]);
            if (d > AHEAD + 0.5) { break; }
            for (LongIterator it = members.iterator(); it.hasNext();) {
                long key = it.nextLong();
                int mx = (int) (key >> 32), mz = (int) key, cx = mx + s[0], cz = mz + s[1];
                double tx = gx - mx, tz = gz - mz, t = Math.hypot(tx, tz);
                goalNear |= t <= AHEAD + 1;
                if (d > BACK + 0.3 && (t < 0.5 || s[0] * tx + s[1] * tz < 0.3 * d * t)) { continue; }
                long k = MarchTerrain.key(cx, cz);
                if (out.contains(k) || !loaded.loaded(cx, cz)) { continue; }
                out.add(k);
                if (out.size() >= cap) { return out; }
            }
        }
        for (int dx = -BACK; goalNear && dx <= BACK; dx++) {
            for (int dz = -BACK; dz <= BACK; dz++) {
                if (loaded.loaded(gx + dx, gz + dz)) { out.add(MarchTerrain.key(gx + dx, gz + dz)); }
            }
        }
        return out;
    }

    /** Files of a front this many blocks wide, for a block formation (0 = automatic, also for a ring). */
    public static int files(SquadOrder.Shape shape, double front) {
        if (!(front > 0) || shape == SquadOrder.Shape.OBRAMBA || shape == SquadOrder.Shape.WEDGE || shape == SquadOrder.Shape.SQUARE) { return 0; }
        double step = shape == SquadOrder.Shape.TIGHT ? FormationShape.TIGHT_SPACING : shape == SquadOrder.Shape.LOOSE ? FormationShape.LOOSE_SPACING : shape == SquadOrder.Shape.HORNS ? 1.9 : 0;
        if (step > 0) { return 1 + (int) Math.min(ArmyOrder.MAX_FILES - 1, Math.round(front / step)); }
        if (shape == SquadOrder.Shape.KOLONA) { return 1 + (int) Math.min(ArmyOrder.MAX_FILES, Math.round(front / FormationShape.COLUMN_SIDE_SPACING)); }
        int w = 1;
        while (w < ArmyOrder.MAX_FILES && FormationShape.LEGION_SPACING * w + w / FormationShape.LEGION_GROUP * FormationShape.LEGION_GROUP_GAP <= front + 0.5) { w++; }
        return w;
    }

    /** Files of a block formation of n members (legion, column). */
    public static int width(SquadOrder.Shape shape, int n) {
        return shape == SquadOrder.Shape.KOLONA ? Math.max(2, (int) Math.round(Math.sqrt(n) / 2))
                : shape == SquadOrder.Shape.TIGHT ? Math.max(2, (int) Math.ceil(Math.sqrt(n)))
                : shape == SquadOrder.Shape.HORNS ? Math.max(5, (int) Math.ceil(n / 2.5))
                : Math.max(4, (int) Math.round(Math.sqrt(2.0 * n)));
    }

    /** M29: what a man does in a formation: he stands in front, shoots from behind, or rides on a wing. */
    public static final int FOOT = 0, BOW = 1, HORSE = 2;

    /**
     * M29: as {@link #destinations(double[], double[], double, double, double, Slot[], Slot[])}, but every kind among its own:
     * horses take the places farthest out, bows the rearmost of the rest. With one kind only, or in a ring, exactly the same as there.
     */
    public static double[][] destinations(double[] xs, double[] zs, int[] kinds, double goalX, double goalZ, double yaw, Slot[] slots, Slot[] chosen) {
        int n = xs.length;
        int[] count = new int[3];
        for (int k : kinds) { count[k]++; }
        if (n == 0 || count[kinds[0]] == n || slots[0].faceOutward) { return destinations(xs, zs, goalX, goalZ, yaw, slots, chosen); }
        java.util.List<Slot> free = new java.util.ArrayList<Slot>(java.util.Arrays.asList(slots));
        java.util.Map<Integer, java.util.List<Slot>> of = new java.util.HashMap<Integer, java.util.List<Slot>>();
        java.util.Collections.sort(free, (a, b) -> Double.compare(Math.abs(b.side), Math.abs(a.side)));
        of.put(HORSE, new java.util.ArrayList<Slot>(free.subList(0, count[HORSE])));
        free.subList(0, count[HORSE]).clear();
        java.util.Collections.sort(free, (a, b) -> Double.compare(a.back, b.back));
        of.put(FOOT, free.subList(0, count[FOOT]));
        of.put(BOW, free.subList(count[FOOT], free.size()));
        double[][] out = new double[n][];
        for (int kind = 0; kind < 3; kind++) {
            int m = count[kind], j = 0;
            if (m == 0) { continue; }
            double[] x = new double[m], z = new double[m];
            int[] who = new int[m];
            for (int i = 0; i < n; i++) { if (kinds[i] == kind) { x[j] = xs[i]; z[j] = zs[i]; who[j++] = i; } }
            Slot[] got = new Slot[m];
            double[][] d = destinations(x, z, goalX, goalZ, yaw, of.get(kind).toArray(new Slot[m]), got);
            for (int i = 0; i < m; i++) { out[who[i]] = d[i]; if (chosen != null) { chosen[who[i]] = got[i]; } }
        }
        return out;
    }

    /**
     * Owner request (QA 13. 12. 2026): latecomers line up behind those already standing, whose slots never move.
     * Legion and column get new rows behind the rearmost held slot (same files as the first layout of
     * {@code n0} members); a ring gets an outer ring. {@code held} are local slots already given out.
     */
    public static Slot[] appended(Slot[] held, int k, SquadOrder.Shape shape, int n0) { return appended(held, k, shape, n0, 0); }

    public static Slot[] appended(Slot[] held, int k, SquadOrder.Shape shape, int n0, int files) {
        if (k < 1) { return new Slot[0]; }
        if (shape == SquadOrder.Shape.OBRAMBA) {
            double r = 0;
            for (Slot s : held) { r = Math.max(r, Math.hypot(s.side, s.back)); }
            return FormationShape.ring(k, held.length == 0 ? 3 : r + FormationShape.RING_STEP);
        }
        boolean column = shape == SquadOrder.Shape.KOLONA;
        int w = files > 0 ? files : width(shape, Math.max(1, n0));
        Slot[] block = column ? FormationShape.column(k, w) : FormationShape.legion(k, w);
        double rear = Double.NEGATIVE_INFINITY, first = Double.POSITIVE_INFINITY;
        for (Slot s : held) { rear = Math.max(rear, s.back); }
        for (Slot s : block) { first = Math.min(first, s.back); }
        double step = column ? FormationShape.COLUMN_BACK_SPACING : FormationShape.LEGION_SPACING;
        double shift = held.length == 0 ? 0 : rear + step - first;
        Slot[] out = new Slot[block.length];
        for (int i = 0; i < block.length; i++) { out[i] = new Slot(block[i].side, block[i].back + shift); }
        return out;
    }

    /** World x/z of each member's destination, assigned without crossings from the current positions. */
    public static double[][] destinations(double[] xs, double[] zs, double goalX, double goalZ, double yaw,
            SquadOrder.Shape shape) {
        return destinations(xs, zs, goalX, goalZ, yaw, slots(shape, xs.length), null);
    }

    /** As above over given local slots; {@code chosen[i]} (when not null) receives member i's local slot. */
    public static double[][] destinations(double[] xs, double[] zs, double goalX, double goalZ, double yaw,
            Slot[] slots, Slot[] chosen) {
        int[] assignment = SlotAssigner.assign(xs, zs, slots, yaw);
        double[][] out = new double[xs.length][];
        for (int i = 0; i < xs.length; i++) {
            Slot s = slots[assignment[i]];
            if (chosen != null) { chosen[i] = s; }
            double x = FormationMath.worldX(goalX, yaw, s), z = FormationMath.worldZ(goalZ, yaw, s);
            out[i] = new double[] {x, z, s.faceOutward ? outward(goalX, goalZ, x, z, yaw) : yaw};
        }
        return out;
    }

    private static double outward(double cx, double cz, double x, double z, double fallback) {
        double dx = x - cx, dz = z - cz;
        return Math.hypot(dx, dz) < 1e-6 ? fallback : FormationMath.yawOf(dx, dz);
    }

    /** Per-member progress watch: stuck detection, recovery count and the blocked state. */
    public static final class Walker {
        private double checkX, checkZ, failX, failZ;
        private int since, fails, blockedAt, lastTry;
        private boolean blocked, started;

        public void reset(int tick, double x, double z) {
            checkX = x; checkZ = z; since = tick; started = true;
        }

        /** A new order: whatever held him up before does not count. */
        public void clear(int tick, double x, double z) { fails = 0; blocked = false; reset(tick, x, z); }

        /** True when the member has not moved {@link #MOVE} in {@link #CHECK} ticks. */
        public boolean stuck(int tick, double x, double z) {
            if (!started) { reset(tick, x, z); return false; }
            if (fails > 0 && Math.hypot(x - failX, z - failZ) >= PROGRESS) { fails = 0; blocked = false; }
            if (Math.hypot(x - checkX, z - checkZ) >= MOVE) { reset(tick, x, z); return false; }
            return tick - since >= CHECK;
        }

        /** A recovery search was issued at this position. Returns the attempt number (0 first). */
        public int recovery(int tick, double x, double z) {
            if (fails == 0) { failX = x; failZ = z; }
            int attempt = fails++;
            lastTry = tick;
            reset(tick, x, z);
            if (fails > MAX_FAILS && !blocked) { blocked = true; blockedAt = tick; }
            return attempt;
        }

        public boolean blocked() { return blocked; }
        public boolean retryDue(int tick) { return blocked && tick - lastTry >= RETRY; }
        public boolean gaveUp(int tick) { return blocked && tick - blockedAt >= GIVE_UP; }
        public int fails() { return fails; }
    }
}
