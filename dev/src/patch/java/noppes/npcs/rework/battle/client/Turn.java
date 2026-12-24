package noppes.npcs.rework.battle.client;

/** Rotations in the order of a ModelRenderer (z, then y, then x), row by row; render thread only. */
final class Turn {
    static final float[] A = new float[9], B = new float[9], C = new float[9], D = new float[9];

    private Turn() { }

    static float[] matrix(float x, float y, float z, float[] m) {
        float sx = (float) Math.sin(x), cx = (float) Math.cos(x), sy = (float) Math.sin(y), cy = (float) Math.cos(y), sz = (float) Math.sin(z), cz = (float) Math.cos(z);
        m[0] = cz * cy; m[1] = cz * sy * sx - sz * cx; m[2] = cz * sy * cx + sz * sx;
        m[3] = sz * cy; m[4] = sz * sy * sx + cz * cx; m[5] = sz * sy * cx - cz * sx;
        m[6] = -sy; m[7] = cy * sx; m[8] = cy * cx;
        return m;
    }

    static float[] times(float[] a, float[] b, float[] out) {
        for (int r = 0; r < 3; r++) { for (int c = 0; c < 3; c++) { out[r * 3 + c] = a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c]; } }
        return out;
    }

    static void angles(float[] m, float[] out, int at) {
        out[at] = (float) Math.atan2(m[7], m[8]);
        out[at + 1] = (float) Math.asin(Math.max(-1, Math.min(1, -m[6])));
        out[at + 2] = (float) Math.atan2(m[3], m[0]);
    }
}
