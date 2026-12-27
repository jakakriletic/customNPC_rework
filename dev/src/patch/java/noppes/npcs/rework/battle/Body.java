package noppes.npcs.rework.battle;

/** Somebody on the field as the others see him: where he is, whose side he is on, how many already go for him. */
class Body {
    int id, side;
    double x, y, z;
    /** Blocks he really moved in the last tick. */
    double vx, vz;
    double radius = 0.3;
    boolean alive = true, mounted;
    /** In the air, out of reach of blades; a beast that many can go for at once. */
    boolean aloft, giant;
    /** The entity behind it (adapter only). */
    Object owner;
    /** Men who go for him with a blade; {@link Battle} counts them. */
    int claims;
    /** Next body in the same cell of the two grids. */
    int near, far;

    double distance(Body o) { return len(o.x - x, o.z - z); }

    /** Length of a flat vector. Math.hypot of Java 8 is a slow native call; no overflow to fear here. */
    public static double len(double x, double z) { return Math.sqrt(x * x + z * z); }
}
