package noppes.npcs.rework.general;

import java.util.Locale;
import noppes.npcs.rework.army.ArmyFreePlan;
import noppes.npcs.rework.formation.FormationShape;
import noppes.npcs.rework.formation.Slot;
import noppes.npcs.rework.formation.SquadOrder.Shape;

/** M29: the formations a general can order. Pure; the screen draws its pictures and its preview from the very places the men will take. */
public enum Formation {
    LINE("Line", "two ranks, wide", Shape.LEGIJA),
    DEEP("Deep line", "four ranks", Shape.LEGIJA),
    BLOCK("Block", "as deep as wide", Shape.LEGIJA),
    WALL("Shield wall", "shield at shield, three ranks", Shape.TIGHT),
    OPEN("Open order", "wide gaps, against arrows and breath", Shape.LOOSE),
    WEDGE("Wedge", "point ahead, breaks a line", Shape.WEDGE),
    HORNS("Horns", "wings reach round the enemy", Shape.HORNS),
    SQUARE("Square", "faces every side, against riders", Shape.SQUARE),
    RING("Ring", "round a place to guard", Shape.OBRAMBA),
    FILE("Column of two", "through narrow ways", Shape.KOLONA),
    COLUMN("Column of four", "on the road", Shape.KOLONA);

    public final String title, about;
    final Shape shape;

    Formation(String title, String about, Shape shape) { this.title = title; this.about = about; this.shape = shape; }

    public static Formation of(int i) { return i < 0 || i >= values().length ? null : values()[i]; }

    /** Men side by side when nobody drew a line. */
    public int files(int n) {
        double w;
        switch (this) {
            case LINE: w = n / 2.0; break;
            case DEEP: w = n / 4.0; break;
            case BLOCK: w = Math.sqrt(n); break;
            case WALL: w = n / 3.0; break;
            case OPEN: w = n / 3.0; break;
            case HORNS: w = n / 2.5; break;
            case FILE: return 2;
            case COLUMN: return 4;
            default: return 0;
        }
        return Math.max(Math.min(n, 3), Math.min(40, (int) Math.ceil(w)));
    }

    /** Men side by side on a front of so many blocks. */
    public int files(int n, double front) {
        int f = ArmyFreePlan.files(shape, front);
        return f == 0 ? 0 : Math.max(1, Math.min(n, f));
    }

    /** The front makes no difference to these. */
    public boolean fixed() { return shape == Shape.WEDGE || shape == Shape.SQUARE || shape == Shape.OBRAMBA; }

    public Slot[] slots(int n, int files) { return ArmyFreePlan.slots(shape, n, files); }

    /** The word {@link noppes.npcs.rework.army.ArmyCommandService#submitMove} knows it by. */
    public String word() {
        return "freeforall:" + (shape == Shape.LEGIJA ? "legion" : shape == Shape.OBRAMBA ? "ring" : shape == Shape.KOLONA ? "column" : shape.name().toLowerCase(Locale.ROOT));
    }

    /** The one that comes nearest to a saved order. */
    static Formation of(Shape shape, int files, int n) {
        if (shape == Shape.LEGIJA) { double ranks = files <= 0 ? 2 : n / (double) files; return ranks <= 3 ? LINE : ranks >= files * 0.7 ? BLOCK : DEEP; }
        if (shape == Shape.KOLONA) { return files > 2 ? COLUMN : FILE; }
        for (Formation f : values()) { if (f.shape == shape) { return f; } }
        return LINE;
    }

    static final double STEP = FormationShape.LEGION_SPACING;
}
