package noppes.npcs.rework.climb;

import java.util.ArrayList;
import java.util.List;

/**
 * Who is on one ladder. All go the same way, one below the other at arm's length; those who want the other way get their
 * turn after a while. Pure arithmetic, no Minecraft types.
 */
final class Rungs {
    /** Blocks from man to man. */
    static final double GAP = 1.95;
    /** So much earlier the next one may step up to the foot: by the time he has hold of it, the other is that much higher. */
    static final double STEP = 0.6;
    /** Ticks after which those at the other end get their turn, and for which a man counts as waiting after he asked. */
    static final int TURN = 80, ASKED = 25;

    static final class Man {
        final boolean up;
        double y;
        Object who;
        Man(boolean up, double y) { this.up = up; this.y = y; }
    }

    final List<Man> men = new ArrayList<Man>();
    /** Since when, and when last, somebody waits to go down (0) or up (1). */
    private final int[] since = {-1, -1}, last = {-1000, -1000};
    private int waiting, counted, counting;
    int used;

    /** He may get on at this height now. */
    boolean free(boolean up, double y, int now) {
        int me = up ? 1 : 0, other = 1 - me;
        boolean theirs = since[other] >= 0 && now - last[other] <= ASKED && now - since[other] > TURN;
        boolean ok = true;
        for (Man m : men) { if (m.up != up || (up ? m.y - y < GAP - STEP : y - m.y < GAP)) { ok = false; } }
        if (ok && !(theirs && !men.isEmpty())) { since[me] = -1; return true; }
        if (since[me] < 0 || now - last[me] > ASKED) { since[me] = now; }
        last[me] = now;
        if (now - counted >= 20) { waiting = counting; counting = 0; counted = now; }
        counting++;
        return false;
    }

    /** How far he can go on before he has the next man's boots in his face. */
    double room(Man me) {
        double least = 1e9;
        for (Man m : men) {
            if (m == me) { continue; }
            double ahead = me.up ? m.y - me.y : me.y - m.y;
            if (ahead > 0 || ahead == 0 && men.indexOf(m) < men.indexOf(me)) { least = Math.min(least, ahead - GAP); }
        }
        return Math.max(0, least);
    }

    /** Somebody has climbed here or wanted to in the last moments. */
    boolean busy(int now) { return !men.isEmpty() || now - used < 60 || now - last[0] < 60 || now - last[1] < 60; }
    /** About how many ask to get on (each asks every few ticks). */
    int queue(int now) { return now - counted > 60 ? 0 : (waiting + 2) / 4; }
}
