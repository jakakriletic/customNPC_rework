package noppes.npcs.rework.render.scene;

import java.util.ArrayList;

/**
 * M17: the texture matrix of moving overlays (enchantment glint, creeper charge). Rotation and scale are the same
 * for every NPC and belong to the draw state; the shift differs per NPC and moment and travels with the instance.
 * These textures repeat, so whole turns of the shift are dropped and 16 bits hold it to 1/65536 of the picture.
 */
final class SceneTex {
    private static final int MAX = 64;
    private static final ArrayList<float[]> LINEAR = new ArrayList<float[]>();

    private SceneTex() {
    }

    /** Number of the matrix without its shift: 0 for no matrix at all, -1 when it changes from piece to piece. */
    static int matrix(AffineStack s) {
        if (s.isIdentity()) {
            return 0;
        }
        float a = s.a[s.top], b = s.a[s.top + 1], c = s.a[s.top + 4], d = s.a[s.top + 5];
        for (int i = 0; i < LINEAR.size(); ++i) {
            float[] l = LINEAR.get(i);
            if (l[0] == a && l[1] == b && l[2] == c && l[3] == d) {
                return i + 1;
            }
        }
        if (LINEAR.size() == MAX) {
            return -1;
        }
        LINEAR.add(new float[] {a, b, c, d});
        return LINEAR.size();
    }

    static float[] linear(int id) {
        return LINEAR.get(id - 1);
    }

    static int shift(AffineStack s) {
        return part(s.a[s.top + 3]) | part(s.a[s.top + 7]) << 16;
    }

    private static int part(float v) {
        return Math.round((v - (float) Math.floor(v)) * 65536.0f) & 0xFFFF;
    }

    static void clear() {
        LINEAR.clear();
    }
}
