package noppes.npcs.rework.climb;

/** One man on his way up or down a ladder: the points he passes, and where he is among the others ({@link Climbs}). */
public final class Climb {
    /** x, y, z of the points still to be passed; the last one is firm ground. */
    final double[] way;
    final float yaw;
    final double pace;
    final Rungs on;
    final Rungs.Man man;
    int leg, still, since;
    /** His way ends here in the middle of the ladder (he follows somebody): so long he has been waiting for a new one. */
    int hangs;
    double left = 1e9;

    Climb(double[] way, float yaw, double pace, Rungs on, Rungs.Man man) { this.way = way; this.yaw = yaw; this.pace = pace; this.on = on; this.man = man; }

    public boolean up() { return man.up; }
    /** He holds on where he is and may be sent on. */
    public boolean waits() { return hangs > 0; }
    /** On the last stretch: over the edge onto the wall, or off the last rung. */
    boolean leaving() { return leg * 3 + 3 >= way.length; }
}
