package noppes.npcs.rework.climb;

import static org.junit.Assert.*;

/** Order on a ladder. */
public final class RungsTestAccess {
    public static void check() {
        Rungs r = new Rungs();
        assertTrue(r.free(true, 64, 0));
        Rungs.Man a = new Rungs.Man(true, 64);
        r.men.add(a);
        assertFalse(r.free(true, 64, 1));
        a.y = 66;
        assertTrue(r.free(true, 64, 2));
        Rungs.Man b = new Rungs.Man(true, 64);
        r.men.add(b);
        assertEquals(1e9, r.room(a), 1);
        assertEquals(0.05, r.room(b), 1e-9);
        // Somebody wants down: not while men come up, but soon nobody else is let on from below.
        int now = 3;
        for (; now < 100; now += 5) { assertFalse(r.free(false, 72, now)); }
        a.y = 70; b.y = 68;
        assertFalse(r.free(true, 64, now));
        r.men.clear();
        assertTrue(r.free(false, 72, now + 1));
    }
    private RungsTestAccess() { }
}
