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
}
