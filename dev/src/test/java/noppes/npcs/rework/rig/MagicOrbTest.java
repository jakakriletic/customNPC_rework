package noppes.npcs.rework.rig;

import org.junit.Test;
import static org.junit.Assert.*;

public class MagicOrbTest {
    @Test public void fliesAtFixedSpeedAndArrivesOnce() {
        MagicOrb orb = new MagicOrb(0, 0, 0, null, 5);
        int ticks = 0;
        while (!orb.step(10, 0, 0)) {
            ticks++;
            assertEquals(ticks * MagicOrb.SPEED, orb.x, 1e-9);
            assertTrue(ticks < 20);
        }
        assertEquals(10, orb.x, 0);
        // 10 blocks at 0.7/tick, arriving within HIT + SPEED: about 12 ticks, well under the flight limit
        assertTrue(ticks >= 11 && ticks <= 13);
        assertTrue(MagicOrb.MAX_TICKS * MagicOrb.SPEED > 16 + MagicOrb.HIT);
    }

    @Test public void followsAMovingTarget() {
        MagicOrb orb = new MagicOrb(0, 0, 0, null, 5);
        orb.step(10, 0, 0);
        orb.step(0.7, 0, 10);
        assertTrue(orb.z > 0.6);
    }

    @Test public void flightMessageFitsAndSurvivesTheWire() {
        String far = MagicOrb.encode(Integer.MAX_VALUE, Integer.MIN_VALUE, -29999999.994, 255.5, 29999999.99);
        assertTrue(far, far.length() <= 64);
        double[] m = MagicOrb.decode(far);
        assertEquals(Integer.MAX_VALUE, (int) m[0]);
        assertEquals(Integer.MIN_VALUE, (int) m[1]);
        assertEquals(-29999999.99, m[2], .011);
        assertEquals(255.5, m[3], .006);
        assertEquals(29999999.99, m[4], .006);
        for (String bad : new String[]{null, "", "1,2,3", "1,2,3,4,x", "1,2,3,4,5,6"}) { assertNull(bad, MagicOrb.decode(bad)); }
    }
}
