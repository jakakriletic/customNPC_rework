package noppes.npcs.rework.army;

import org.junit.Test;
import static org.junit.Assert.*;

/** A member standing on its slot settles onto the middle of it; no world. */
public class ArmyFreeLaneTest {
    @Test public void heldMemberSettlesBackOntoItsSlotWithoutOvershoot() {
        assertEquals(0.0, ArmyFreeMarch.settle(0.01), 0);
        double off = 0.28;
        for (int t = 0; t < 40; t++) {
            double step = ArmyFreeMarch.settle(off);
            assertTrue(Math.abs(step) <= 0.05);
            double next = off - step;
            assertTrue("no overshoot", next >= -1e-9 || Math.abs(off) < 0.02);
            off = next;
        }
        assertTrue("settled: " + off, Math.abs(off) < 0.03);
        assertTrue(ArmyFreeMarch.settle(-0.2) > 0 == false);
    }
}
