package noppes.npcs.rework.shield;

import static org.junit.Assert.*;
import org.junit.Test;

public class GuardTest {
    @Test public void sizesByName() {
        assertEquals(Guard.GREAT, Guard.size("scutum_legion"));
        assertEquals(Guard.GREAT, Guard.size("shield_tower_steel"));
        assertEquals(Guard.USUAL, Guard.size("lotr/shield_gondor"));
        assertEquals(Guard.SMALL, Guard.size("steel_rondache"));
    }

    @Test public void onlyFromTheFrontAndOnlyWhenRaised() {
        assertEquals(0, Guard.chance(Guard.GREAT, Shields.UP, true, -1, false, 2), 0);
        assertEquals(0, Guard.chance(Guard.GREAT, Shields.UP, false, 0.1, false, 2), 0);
        assertEquals(0, Guard.chance(Guard.GREAT, Shields.DOWN, false, 1, false, 0), 0);
        assertEquals(0, Guard.chance(Guard.GREAT, Shields.BROKEN, true, 1, false, 2), 0);
        assertTrue(Guard.chance(Guard.GREAT, Shields.UP, true, 1, false, 0) > Guard.chance(Guard.SMALL, Shields.UP, true, 1, false, 0));
        assertTrue(Guard.chance(Guard.USUAL, Shields.UP, true, 1, false, 2) > Guard.chance(Guard.USUAL, Shields.UP, true, 1, false, 0));
    }

    @Test public void theRoofHoldsArrowsNotBlades() {
        assertTrue(Guard.chance(Guard.USUAL, Shields.OVER, true, -1, true, 0) > 0.9f);
        assertEquals(0, Guard.chance(Guard.GREAT, Shields.OVER, false, 1, false, 2), 0);
    }

    @Test public void heavyBlowsBeatItAsideAndRestHelps() {
        Guard light = new Guard(Guard.USUAL, 0), heavy = new Guard(Guard.USUAL, 0);
        assertTrue(light.take(12, false, false, 0, 0)); assertTrue(light.take(12, false, false, 0, 1));
        assertTrue(heavy.take(12, false, true, 0, 0)); assertFalse(heavy.take(12, false, true, 0, 1));
        Guard rested = new Guard(Guard.USUAL, 0);
        assertTrue(rested.take(12, false, true, 0, 0)); assertTrue(rested.take(12, false, true, 0, 200));
        Guard arrows = new Guard(Guard.GREAT, 0);
        for (int i = 0; i < 9; i++) { assertTrue(arrows.take(20, true, false, 0, i)); }
    }
}
