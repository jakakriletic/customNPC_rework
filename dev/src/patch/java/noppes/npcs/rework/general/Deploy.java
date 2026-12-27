package noppes.npcs.rework.general;

import java.util.ArrayList;
import java.util.List;
import noppes.npcs.rework.army.ArmyFreePlan;
import noppes.npcs.rework.formation.FormationMath;
import noppes.npcs.rework.formation.Slot;

/**
 * M29: where several units of one order stand: foot soldiers side by side in the order they already stand in, archers behind them, riders on
 * the wings, beasts at the back. Pure; used by the preview, and the same places go into the order.
 */
public final class Deploy {
    /** What does not fit into the line of battle stands behind everybody. */
    public static final int REAR = 3;
    private static final double GAP = 3, BEHIND = 3.5, WIDEST = 96;

    /** So many men of one role ({@link ArmyFreePlan#FOOT} ...), and where they are now. */
    public static final class Unit {
        final int n, role;
        final double x, z;
        public Unit(int n, int role, double x, double z) { this.n = n; this.role = role; this.x = x; this.z = z; }
    }

    /** Middle, direction and files of a unit, and the places of its men. */
    public static final class Place {
        public double x, z, yaw;
        public int files;
        public Slot[] slots;
        double left, right, front, rear;
    }

    private Deploy() { }

    /** Direction of a front drawn from its left end to its right end. */
    public static double yaw(double x0, double z0, double x1, double z1) { return Math.toDegrees(Math.atan2(-(z1 - z0), -(x1 - x0))); }

    /** @param front blocks from wing to wing, 0 = as the formation has it */
    public static Place[] plan(List<Unit> units, Formation f, double x, double z, double yaw, double front) {
        int k = units.size();
        Place[] out = new Place[k];
        boolean foot = false;
        int kinds = 0;
        for (Unit u : units) { foot |= u.role == ArmyFreePlan.FOOT; kinds |= 1 << u.role; }
        final double[] at = new double[k];
        List<Integer> line = new ArrayList<Integer>(), back = new ArrayList<Integer>(), rear = new ArrayList<Integer>(), wings = new ArrayList<Integer>();
        for (int i = 0; i < k; i++) {
            Unit u = units.get(i);
            at[i] = FormationMath.localSide(u.x - x, u.z - z, yaw);
            boolean one = Integer.bitCount(kinds) == 1;
            (one || u.role == ArmyFreePlan.FOOT ? line : u.role == ArmyFreePlan.HORSE ? wings : u.role == ArmyFreePlan.BOW ? foot ? back : line : rear).add(i);
        }
        if (line.isEmpty()) { line.addAll(wings); wings.clear(); }
        if (line.isEmpty()) { line.addAll(rear); rear.clear(); }
        java.util.Comparator<Integer> side = (a, b) -> Double.compare(at[a], at[b]);
        line.sort(side); back.sort(side); rear.sort(side); wings.sort(side);
        // One squadron of riders goes to the wing it is nearer to, several are shared out.
        int left = wings.size() == 1 ? at[wings.get(0)] < 0 ? 1 : 0 : wings.size() / 2;
        List<Integer> first = new ArrayList<Integer>(wings.subList(0, left));
        first.addAll(line);
        first.addAll(wings.subList(left, wings.size()));
        double depth = row(units, out, first, f, front), end = depth / 2;
        double from = -depth / 2;
        shift(out, first, from);
        for (List<Integer> r : java.util.Arrays.asList(back, rear)) {
            if (r.isEmpty()) { continue; }
            double d = row(units, out, r, f, front);
            shift(out, r, end + BEHIND);
            end += BEHIND + d;
        }
        for (int i = 0; i < k; i++) {
            Place p = out[i];
            Slot middle = new Slot(p.x, p.z);
            p.x = FormationMath.worldX(x, yaw, middle); p.z = FormationMath.worldZ(z, yaw, middle); p.yaw = yaw;
        }
        return out;
    }

    /** Puts them side by side round 0 (x = to the right, z = back, their fronts at 0) and gives the depth of the row. */
    private static double row(List<Unit> units, Place[] out, List<Integer> row, Formation f, double front) {
        int men = 0;
        double depth = 0;
        for (int i : row) { men += units.get(i).n; }
        double room = Math.max(row.size() * 2, front - GAP * (row.size() - 1));
        for (int round = 0; round < 2; round++) {
            double sum = GAP * (row.size() - 1);
            for (int i : row) {
                int n = units.get(i).n;
                Place p = out[i] == null ? out[i] = new Place() : out[i];
                if (round == 0) { p.files = front > 0 ? f.files(n, room * n / Math.max(1, men)) : f.files(n); }
                p.slots = f.slots(n, p.files);
                p.left = p.front = 1e9; p.right = p.rear = -1e9;
                for (Slot s : p.slots) { p.left = Math.min(p.left, s.side); p.right = Math.max(p.right, s.side); p.front = Math.min(p.front, s.back); p.rear = Math.max(p.rear, s.back); }
                if (n == 0) { p.left = p.right = p.front = p.rear = 0; }
                sum += p.right - p.left;
            }
            if (round > 0 || front > 0 || sum <= WIDEST || row.size() < 2 || f.fixed()) { break; }
            for (int i : row) { out[i].files = Math.max(Math.min(4, out[i].files), (int) (out[i].files * WIDEST / sum)); }
        }
        double width = GAP * (row.size() - 1);
        for (int i : row) { width += out[i].right - out[i].left; }
        double at = -width / 2;
        for (int i : row) {
            Place p = out[i];
            p.x = at - p.left; p.z = -p.front;
            at += p.right - p.left + GAP;
            depth = Math.max(depth, p.rear - p.front);
        }
        return depth;
    }

    private static void shift(Place[] out, List<Integer> row, double back) { for (int i : row) { out[i].z += back; } }
}
