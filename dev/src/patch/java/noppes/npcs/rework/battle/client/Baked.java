package noppes.npcs.rework.battle.client;

import noppes.npcs.rework.battle.MoveFile;
import noppes.npcs.rework.rig.Pose;

/** A clip as plain numbers, sixty frames a second: a frame of a thousand men costs array reads, no lookups. */
final class Baked {
    static final String[] BONES = {"root", "torso", "head", "arm_r", "arm_l", "leg_r", "leg_l", "hand_r", "hand_l"};
    static final int ROOT = 0, TORSO = 1, HEAD = 2, ARM_R = 3, ARM_L = 4, LEG_R = 5, LEG_L = 6, HAND_R = 7, HAND_L = 8;
    /** Nine rotations (degrees), the position of the root (pixels), and how much each bone says (0 or 1). */
    static final int POS = 27, SAYS = 30, SIZE = 39;
    private static final float RATE = 60;

    final String name, kind, sound;
    final float length, hit;
    final boolean loop, heavy;
    /** Head turns with the clip (a blow in the face); otherwise it stays on the enemy. */
    final boolean ownHead;
    private final float[][] frames;

    Baked(MoveFile.Entry e) {
        name = e.clip.name; kind = e.kind(); sound = e.sound(); length = e.clip.length; hit = e.number("hit", 0); loop = e.clip.loop; heavy = e.flag("heavy");
        ownHead = kind.equals("hurt") || kind.equals("down") || kind.equals("cheer") || kind.equals("taunt");
        int n = Math.max(2, Math.round(length * RATE) + 1);
        frames = new float[n][];
        java.util.Set<String> says = e.clip.bones();
        for (int i = 0; i < n; i++) {
            Pose p = e.clip.sample(Math.min(length - (loop ? 1e-4f : 0), i / RATE), new Pose());
            float[] f = frames[i] = new float[SIZE];
            for (int b = 0; b < BONES.length; b++) {
                float[] v = p.get(BONES[b]);
                System.arraycopy(v, Pose.ROT, f, b * 3, 3);
                if (b == ROOT) { System.arraycopy(v, Pose.POS, f, POS, 3); }
                f[SAYS + b] = says.contains(BONES[b]) ? 1 : 0;
            }
        }
        flow();
    }

    /** Takes the corners out of the keys: a body has weight, its limbs neither start nor stop at once. The trunk and the legs are slower than arm and wrist. */
    private void flow() {
        int n = frames.length;
        float[] line = new float[n];
        for (int c = 0; c < SAYS; c++) {
            int bone = c / 3, r = bone == ARM_R || bone == ARM_L || bone == HAND_R || bone == HAND_L ? 1 : 3;
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < n; i++) { line[i] = frames[i][c]; }
                for (int i = 0; i < n; i++) {
                    float sum = 0;
                    for (int k = -r; k <= r; k++) {
                        int j = i + k;
                        if (loop) { j = Math.floorMod(j, n - 1); } else { j = Math.max(0, Math.min(n - 1, j)); }
                        sum += line[j];
                    }
                    frames[i][c] = sum / (2 * r + 1);
                }
            }
        }
    }

    /** t: seconds. */
    void sample(float t, float[] out) {
        if (loop) { t %= length; if (t < 0) { t += length; } }
        float at = Math.max(0, Math.min(frames.length - 1, t * RATE));
        int i = Math.min(frames.length - 2, (int) at);
        float k = at - i;
        float[] a = frames[i], b = frames[i + 1];
        for (int c = 0; c < SAYS; c++) { out[c] = a[c] + (b[c] - a[c]) * k; }
        System.arraycopy(a, SAYS, out, SAYS, SIZE - SAYS);
    }
}
