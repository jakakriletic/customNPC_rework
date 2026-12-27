package noppes.npcs.rework.army;

/**
 * Whether the fight of one man gets anywhere. An enemy on the other side of a cliff or a wall kept him in a fight for as
 * long as that enemy lived: he stood at the wall and his army never marched on. Who can neither strike nor comes nearer
 * for {@link #PATIENCE} ticks leaves the enemy alone for {@link #APART} ticks and goes on along his way; somebody he can
 * strike, or another enemy close by on his level, draws him back at once.
 */
final class FightWatch {
    static final int PATIENCE = 80, APART = 160;
    /** Blocks nearer that count as getting there, and the distance at which another enemy draws him back. */
    static final double NEARER = 1, CLOSE = 6;

    private int since = -1, until = -1;
    private double best;
    /** Weak: two who fight each other would otherwise keep each other, and their world, for ever ({@link ArmyEngage}). */
    private java.lang.ref.WeakReference<Object> enemy = NOBODY, left = NOBODY;
    private static final java.lang.ref.WeakReference<Object> NOBODY = new java.lang.ref.WeakReference<Object>(null);

    /**
     * @param strikes the enemy is in sight and as near as he strikes or shoots
     * @param close the enemy is in sight, within {@link #CLOSE} and on his level
     * @return true: he fights on, false: he marches on for now
     */
    boolean worth(int tick, Object target, double distance, boolean strikes, boolean close) {
        if (apart(tick)) {
            if (!strikes && (!close || target == left.get())) { return false; }
            until = -1; since = -1;
        }
        // A new enemy every second is no progress either: only the distance starts anew.
        if (target != enemy.get()) { enemy = new java.lang.ref.WeakReference<Object>(target); best = distance; }
        if (since < 0 || strikes || distance <= best - NEARER) { since = tick; best = Math.min(best, distance); }
        if (tick - since <= PATIENCE) { return true; }
        until = tick + APART; since = -1; left = enemy; enemy = NOBODY;
        return false;
    }

    /** He has given up on enemies he cannot get to. */
    boolean apart(int tick) { return until >= 0 && tick < until; }

    /** No enemy at the moment. */
    void over() { since = -1; enemy = NOBODY; }
}
