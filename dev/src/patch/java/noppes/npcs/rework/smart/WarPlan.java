package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.List;

/** The arithmetic of a battle plan: who does what, where they stand and which way the horses come. Knows nothing of the world. */
final class WarPlan {
    private WarPlan() { }

    enum Unit {
        GENERAL("general", "general"), GUARD("straža", "guard"), INFANTRY("pehota", "infantry"), CAVALRY("konjenica", "cavalry"), ASSASSIN("asasin", "assassin");
        final String sl, en;
        Unit(String sl, String en) { this.sl = sl; this.en = en; }
        String text() { return Talk.sl() ? sl : en; }
    }

    /** What the general knows of one of his elite. */
    static final class Soldier {
        final boolean horse;
        /** How well he would do as an assassin and as one who guards; above 0 = something speaks for it. */
        final double sly, steady;
        Unit unit = Unit.INFANTRY;
        Soldier(boolean horse, double sly, double steady) { this.horse = horse; this.sly = sly; this.steady = steady; }
    }

    /** A few to go round the back, two beside the general, half of the riders on the wing and the rest before the men. */
    static void split(List<Soldier> men) {
        int n = men.size(), sly = n < 6 ? 0 : Math.max(2, Math.min(4, Math.round(n / 6f))), guards = n < 5 ? 0 : n < 8 ? 1 : 2;
        List<Soldier> left = new ArrayList<Soldier>(men);
        for (Soldier s : men) { s.unit = Unit.INFANTRY; }
        for (int i = 0; i < sly; i++) { pick(left, Unit.ASSASSIN, s -> s.sly - (s.horse ? 0.4 : 0)); }
        for (int i = 0; i < guards; i++) { pick(left, Unit.GUARD, s -> s.steady - (s.horse ? 0.2 : 0)); }
        int horses = 0;
        for (Soldier s : left) { if (s.horse) { horses++; } }
        if (horses < 2) { return; }
        int ride = horses == left.size() ? Math.max(2, horses / 2) : Math.min(horses, Math.max(2, left.size() * 2 / 3));
        for (int i = 0; i < ride; i++) { pick(left, Unit.CAVALRY, s -> s.horse ? 1 : -100); }
    }

    private interface Worth { double of(Soldier s); }

    private static void pick(List<Soldier> left, Unit u, Worth w) {
        Soldier best = null;
        for (Soldier s : left) { if (best == null || w.of(s) > w.of(best)) { best = s; } }
        if (best != null) { best.unit = u; left.remove(best); }
    }

    /** Place i of n in ranks of this width: {x, z}. The first rank stands on the centre, the others behind it; (dx, dz) is where they look. */
    static double[] slot(int i, int n, int wide, double gap, double x, double z, double dx, double dz) {
        int w = Math.max(1, Math.min(wide, n)), row = i / w, in = Math.min(w, n - row * w);
        double side = (i % w - (in - 1) / 2.0) * gap, back = row * gap;
        return new double[] {x - dx * back - dz * side, z - dz * back + dx * side};
    }

    /** How bad this line is for a charge: heights of the ground every few blocks, NaN = water. */
    static double rough(double[] h) {
        double s = 0;
        for (int i = 0; i < h.length; i++) {
            if (Double.isNaN(h[i])) { s += 9; continue; }
            if (i == 0 || Double.isNaN(h[i - 1])) { continue; }
            double d = Math.abs(h[i] - h[i - 1]);
            s += d <= 1 ? d * 0.3 : d <= 3 ? d : 4 + d;
        }
        return s;
    }

    /** How far from the goal a unit forms up on this side: out of sight of the last defender there, but within one charge. */
    static double reach(List<double[]> foes, double x, double z, double dx, double dz) {
        double far = 8;
        for (double[] f : foes) {
            double a = (f[0] - x) * dx + (f[1] - z) * dz, b = Math.abs((f[0] - x) * dz - (f[1] - z) * dx);
            if (b < 40) { far = Math.max(far, a); }
        }
        return Math.max(36, Math.min(80, far + 30));
    }

    /** Whether the attack has failed: more than half are down and the rest is no match for those who stand there. */
    static boolean lost(double us, double start, double them, double stubborn) { return us < start * 0.5 && us < them * (0.75 - 0.4 * stubborn); }
}
