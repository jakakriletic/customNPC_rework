package noppes.npcs.rework.corpse;

import java.util.Random;

/**
 * Dead body (13. 12. 2026, owner): how one corpse lies, decided only by its seed so every client sees the
 * same body. Angles of the limbs are in radians as in ModelBiped (right limbs: positive Z = outwards, left
 * limbs: negative Z = outwards; negative X = forwards); {@link #lay} and {@link #roll} are degrees.
 *
 * <p>Three kinds: on the back (fell backwards), face down (fell forwards) and on the side (curled up).
 * {@link #progress} is the client's fall, 0 standing to 1 lying, set before each frame.
 */
public final class CorpseLook {
    public static final int BACK = 0, FACE = 1, SIDE = 2;

    public final int kind;
    /** Degrees about the body's sideways axis: +90 falls backwards onto the back, -90 forwards onto the face. */
    public final float lay;
    /** Degrees about the body's own long axis after it lies (a little twist, or onto one side). */
    public final float roll;
    /** Height of the body's centre line above the ground, model pixels (1/16 block at size 5). */
    public final float lift;
    /** x, y, z angles of head, right arm, left arm, right leg, left leg. */
    public final float[] head, rightArm, leftArm, rightLeg, leftLeg;
    /** Client only: fall progress of this frame, 0..1. */
    public float progress = 1;
    /** Client only: degrees it has turned head over heels in the air, and ticks it has been falling (0: it lies). */
    public float turned, flail;

    private CorpseLook(int kind, float lay, float roll, float lift, float[] head, float[] rightArm, float[] leftArm,
            float[] rightLeg, float[] leftLeg) {
        this.kind = kind;
        this.lay = lay;
        this.roll = roll;
        this.lift = lift;
        this.head = head;
        this.rightArm = rightArm;
        this.leftArm = leftArm;
        this.rightLeg = rightLeg;
        this.leftLeg = leftLeg;
    }

    /**
     * The body of this seed. A humanoid lies on its back (45 %), face down (35 %) or on its side (20 %);
     * any other shape (an NPC drawn as an animal or other mob model) always on its side.
     */
    public static CorpseLook of(int seed, boolean humanoid) {
        Random r = new Random(seed * 0x9E3779B97F4A7C15L + 0x2545F4914F6CDD1DL);
        int roll100 = r.nextInt(100);
        int kind = !humanoid ? SIDE : roll100 < 45 ? BACK : roll100 < 80 ? FACE : SIDE;
        switch (kind) {
            case BACK: {
                float[] head = {range(r, -0.25F, 0.1F), range(r, -0.9F, 0.9F), range(r, -0.2F, 0.2F)};
                return new CorpseLook(BACK, 90, range(r, -12, 12), 3, head, arm(r, true, false), arm(r, false, false),
                        leg(r, true), leg(r, false));
            }
            case FACE: {
                float side = r.nextBoolean() ? 1 : -1;
                float[] head = {range(r, -0.1F, 0.2F), side * range(r, 0.9F, 1.3F), range(r, -0.15F, 0.15F)};
                return new CorpseLook(FACE, -90, range(r, -12, 12), 3, head, arm(r, true, true), arm(r, false, true),
                        leg(r, true), leg(r, false));
            }
            default: {
                float side = r.nextBoolean() ? 1 : -1;
                float[] head = {range(r, 0.1F, 0.45F), range(r, -0.3F, 0.3F), range(r, -0.15F, 0.15F)};
                float[] rightArm = {range(r, -1.5F, -0.6F), range(r, -0.2F, 0.2F), range(r, -0.1F, 0.3F)};
                float[] leftArm = {range(r, -1.5F, -0.6F), range(r, -0.2F, 0.2F), -range(r, -0.1F, 0.3F)};
                float[] rightLeg = {range(r, -1.2F, -0.4F), range(r, -0.1F, 0.1F), range(r, 0F, 0.15F)};
                float[] leftLeg = {range(r, -1.0F, -0.2F), range(r, -0.1F, 0.1F), -range(r, 0F, 0.15F)};
                return new CorpseLook(SIDE, 90, side * range(r, 80, 95), 7, head, rightArm, leftArm, rightLeg, leftLeg);
            }
        }
    }

    /** An arm lying along the body or spread out (70 %), or stretched over the head (30 %). */
    private static float[] arm(Random r, boolean right, boolean faceDown) {
        float out = right ? 1 : -1;
        if (r.nextInt(100) < 70) {
            float x = faceDown ? range(r, -0.3F, 0.3F) : range(r, -0.35F, 0.25F);
            return new float[] {x, range(r, -0.2F, 0.2F), out * range(r, 0.15F, faceDown ? 1.2F : 1.5F)};
        }
        return new float[] {range(r, -3.1F, -2.65F), range(r, -0.2F, 0.2F), out * range(r, 0F, 0.55F)};
    }

    private static float[] leg(Random r, boolean right) {
        float out = right ? 1 : -1;
        return new float[] {range(r, -0.2F, 0.15F), out * range(r, -0.2F, 0.3F), out * range(r, 0.03F, 0.4F)};
    }

    private static float range(Random r, float from, float to) {
        return from + r.nextFloat() * (to - from);
    }

    /** Fall eased in (a body tips over slowly, then hits the ground). */
    public static float fall(float t) {
        float c = t < 0 ? 0 : t > 1 ? 1 : t;
        return c * c;
    }
}
