package noppes.npcs.rework.battle;

import java.util.ArrayList;
import java.util.List;

/**
 * Pikemen or Jug legionaries shoulder to shoulder. Only pike blocks level their points. All ranks go
 * forward at one pace. A dead man's place is taken by the man behind him. {@link Blocks} leads it.
 */
public final class Block {
    /** Room of a man in the rank, distance from rank to rank, how far before the first rank the points are. */
    static final double FILE = 1.35, RANK = 1.5, POINTS = 4.6;

    final int side;
    String legion;

    public static boolean legionary(String name) {
        return "Jug legionar".equalsIgnoreCase(name) || "Jug legionar elite".equalsIgnoreCase(name);
    }
    final List<Fighter> men = new ArrayList<Fighter>();
    /** Man at rank * files + file, or null. */
    Fighter[] places = new Fighter[0];
    int files, ranks, most, dressedAt;
    /** Middle of the first rank and where it looks (unit vector). */
    double x, z, fx = 1, fz;
    double speed;
    /** Height of the ground under it; the most files the ground before it lets through; for how many looks it has not, and has been torn. */
    double y;
    int wide = 99, shut, torn;
    /** Pikes down: the enemy is near. */
    boolean level;
    /** What it sees ({@link Blocks}): anybody at all, which way, the nearest, the nearest before it, how many under its points. */
    boolean sees;
    double toX, toZ, near = 1e9, front = 1e9;
    int pressed;

    Block(int side) { this.side = side; }

    double slotX(int rank, int file) { return x - fz * across(rank, file) - fx * rank * RANK; }
    double slotZ(int rank, int file) { return z + fx * across(rank, file) - fz * rank * RANK; }
    /** To his right of the middle; the last rank stands in the middle too when it is not full. */
    private double across(int rank, int file) { return (file - (files - 1) / 2.0) * FILE; }
    double half() { return (files - 1) / 2.0 * FILE; }

    /** How far before (+) the first rank; how far to the right of the middle. */
    double ahead(double px, double pz) { return (px - x) * fx + (pz - z) * fz; }
    double beside(double px, double pz) { return -(px - x) * fz + (pz - z) * fx; }

    /** Ranks for so many men: a wide front, but never fewer than two deep. */
    static int ranks(int n) { return n < 14 ? 2 : n < 27 ? 3 : 4; }

    /** Files on open ground. */
    static int natural(int n) { return (n + ranks(n) - 1) / ranks(n); }

    /** Gives everybody a place, the ones in front to the first rank, so that nobody has to cross another. */
    void dress(int now) {
        dressedAt = now;
        int n = men.size();
        files = Math.max(1, Math.min(wide, natural(n))); ranks = (n + files - 1) / files;
        places = new Fighter[ranks * files];
        List<Fighter> todo = new ArrayList<Fighter>(men);
        for (Fighter f : todo) { f.key = -ahead(f.x, f.z); }
        todo.sort(BY_KEY);
        for (int r = 0; r < ranks; r++) {
            List<Fighter> rank = new ArrayList<Fighter>(todo.subList(r * files, Math.min(n, (r + 1) * files)));
            for (Fighter f : rank) { f.key = beside(f.x, f.z); }
            rank.sort(BY_KEY);
            int first = (files - rank.size()) / 2;
            for (int i = 0; i < rank.size(); i++) { put(rank.get(i), r, first + i); }
        }
    }
    private static final java.util.Comparator<Fighter> BY_KEY = (a, b) -> a.key != b.key ? Double.compare(a.key, b.key) : Integer.compare(a.id, b.id);

    private void put(Fighter f, int rank, int file) { places[rank * files + file] = f; f.rank = rank; f.file = file; }

    /** The man behind steps into the gap. */
    void close() {
        for (int file = 0; file < files; file++) {
            for (int r = 0; r + 1 < ranks; r++) {
                if (places[r * files + file] != null) { continue; }
                for (int q = r + 1; q < ranks; q++) {
                    Fighter f = places[q * files + file];
                    if (f == null) { continue; }
                    places[q * files + file] = null; put(f, r, file);
                    break;
                }
            }
        }
    }

    void remove(Fighter f) {
        men.remove(f);
        int i = f.rank * files + f.file;
        if (i >= 0 && i < places.length && places[i] == f) { places[i] = null; }
        f.block = null;
    }
}
