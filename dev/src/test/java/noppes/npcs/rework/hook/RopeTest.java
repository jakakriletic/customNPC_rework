package noppes.npcs.rework.hook;

import static org.junit.Assert.*;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.math.Vec3d;
import org.junit.BeforeClass;
import org.junit.Test;

/** M22.4: the sums of the rope, without a world. */
public class RopeTest {
    private static final Vec3d CLAW = new Vec3d(0, 40, 0);

    @BeforeClass public static void game() { Bootstrap.register(); }

    /** One tick in free air: the rope, then the step, then gravity and the little drag there is on it. */
    private static Vec3d step(EntityArmorStand e, Rope r, Vec3d p, boolean reel, boolean down) {
        r.move(e, p, reel, down, 1.35);
        p = p.addVector(e.motionX, e.motionY, e.motionZ);
        e.motionY = (e.motionY - 0.08) * 0.98; e.motionX *= 0.992; e.motionZ *= 0.992;
        return p;
    }

    @Test public void swingsWithoutGettingLongerOrGainingHeight() {
        EntityArmorStand e = new EntityArmorStand(null);
        Vec3d p = new Vec3d(14, 30, 0);
        Rope r = new Rope();
        r.start(CLAW, p);
        double low = 99, far = 0;
        for (int i = 0; i < 400; i++) {
            p = step(e, r, p, false, false);
            assertTrue("rope " + p.distanceTo(CLAW), p.distanceTo(CLAW) <= r.length + 0.01);
            assertTrue("height " + p.y, p.y <= 30.01);
            low = Math.min(low, p.y); far = Math.min(far, p.x);
        }
        assertTrue("through the lowest point", low < 23.5);
        assertTrue("up on the other side " + far, far < -7);
    }

    @Test public void reelsInFastAndHangsStill() {
        EntityArmorStand e = new EntityArmorStand(null);
        Vec3d p = new Vec3d(3, 10, 0);
        Rope r = new Rope();
        r.start(CLAW, p);
        int up = 0;
        while (p.distanceTo(CLAW) > 1.6 && up < 200) { p = step(e, r, p, true, false); up++; }
        assertTrue("ticks " + up, up < 50);
        for (int i = 0; i < 60; i++) { p = step(e, r, p, true, false); }
        Vec3d q = p;
        for (int i = 0; i < 20; i++) { p = step(e, r, p, true, false); assertTrue("still " + p.distanceTo(q), p.distanceTo(q) < 0.25); }
        assertTrue("under the claw " + p.y, p.y < CLAW.y);
    }

    @Test public void letsDownSlowlyAndNoFurtherThanItIsLong() {
        EntityArmorStand e = new EntityArmorStand(null);
        Vec3d p = new Vec3d(0, 38, 0);
        Rope r = new Rope();
        r.start(CLAW, p);
        for (int i = 1; i <= 400; i++) {
            p = step(e, r, p, false, true);
            assertTrue("no free fall " + e.motionY, e.motionY > -0.9);
            assertTrue("hand under hand " + p.y, p.y > 37.5 - 0.35 * i);
        }
        assertTrue("length " + r.length, r.length <= EntityHook.RANGE + 8 && r.length > EntityHook.RANGE);
    }
}
