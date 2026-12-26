package noppes.npcs.rework.guns.client;

import static org.junit.Assert.assertTrue;

import noppes.npcs.rework.guns.GunSpec;
import org.junit.Test;

/** M24: whatever a gun does, its arms are arms: as long as they are, on the gun, and never cut off in the picture. */
public class GunPoseTest {
    @Test public void armsNeverHangInTheAir() {
        GunPose p = new GunPose();
        for (GunSpec g : GunSpec.ALL) {
            for (GunSpec.Anim a : new GunSpec.Anim[] {null, g.reloadAnim, g.cycleAnim}) {
                for (int i = 0; i <= 100; i++) {
                    p.anim = a; p.u = i / 100F;
                    p.compute(g);
                    end(g.id + " left " + p.u, p.leftHand, p.leftArm);
                    end(g.id + " right " + p.u, p.rightHand, p.rightArm);
                }
            }
        }
    }
    private static void end(String what, float[] hand, float[] shoulder) {
        float[] y = GunPose.along(hand, shoulder);
        assertTrue(what, Math.abs(y[0] * y[0] + y[1] * y[1] + y[2] * y[2] - 1) < 1e-4);
        float l = GunPose.armEnd(hand) * GunPose.armScale(), ey = hand[1] + y[1] * l, ez = hand[2] + y[2] * l;
        assertTrue(what + " end seen at " + ey + ", " + ez, ez > GunPose.back - 0.05F || ey <= GunPose.edge(ez) + 0.001F);
    }
}
