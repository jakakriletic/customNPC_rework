package noppes.npcs.rework.air.client;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class AirPoseTest {
    private static final double E = 1e-6, HALF = Math.PI / 2;

    @Test public void uprightManAimsWhereHeLooks() {
        double[] d = AirPose.inBody(.7, .3, 0, 0);
        assertEquals(.7, d[0], E); assertEquals(.3, d[1], E);
    }
    /** Flat on the air, head first: what is under him is before his chest, what is before him is over his head. */
    @Test public void lyingManSeesTheGroundBeforeHisChest() {
        double[] d = AirPose.inBody(0, HALF, 0, -HALF);
        assertEquals(0, d[0], E); assertEquals(0, d[1], E);
        assertEquals(-HALF, AirPose.inBody(0, 0, 0, -HALF)[1], E);
    }
    @Test public void leaningDoesNotChangeWhatIsAtHisSide() {
        double[] d = AirPose.inBody(HALF, 0, 0, -.6);
        assertEquals(HALF, d[0], E); assertEquals(0, d[1], E);
    }
}
