package noppes.npcs.rework.guns.client;

import java.nio.FloatBuffer;

import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;

/** Matrices by rows, sixteen numbers. The model of a gun counts x to the right, y up and l forward; the eye looks along -z. */
final class Mat {
    private static final FloatBuffer BUFFER = GLAllocation.createDirectFloatBuffer(16);
    static final float[] ID = move(0, 0, 0);

    private Mat() { }

    static float[] move(float x, float y, float z) { return new float[] {1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z, 0, 0, 0, 1}; }
    static float[] scale(float s) { return new float[] {s, 0, 0, 0, 0, s, 0, 0, 0, 0, s, 0, 0, 0, 0, 1}; }
    static float[] turn(int axis, float degrees) {
        float c = (float) Math.cos(Math.toRadians(degrees)), s = (float) Math.sin(Math.toRadians(degrees));
        return axis == 0 ? new float[] {1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0, 0, 0, 0, 1} : axis == 1 ? new float[] {c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0, 0, 0, 0, 1} : new float[] {c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1};
    }
    static float[] mul(float[]... m) {
        float[] a = m[0];
        for (int i = 1; i < m.length; i++) {
            float[] b = m[i], o = new float[16];
            for (int r = 0; r < 4; r++) { for (int c = 0; c < 4; c++) { o[r * 4 + c] = a[r * 4] * b[c] + a[r * 4 + 1] * b[4 + c] + a[r * 4 + 2] * b[8 + c] + a[r * 4 + 3] * b[12 + c]; } }
            a = o;
        }
        return a;
    }
    /** Turned about a point of the gun. */
    static float[] about(float[] p, float[]... m) { return mul(move(p[0], p[1], -p[2]), mul(m), move(-p[0], -p[1], p[2])); }
    /** A point given as the eye sees it. */
    static float[] at(float[] m, float x, float y, float z) { return new float[] {m[0] * x + m[1] * y + m[2] * z + m[3], m[4] * x + m[5] * y + m[6] * z + m[7], m[8] * x + m[9] * y + m[10] * z + m[11]}; }
    /** A point of the gun: x, y, l. */
    static float[] of(float[] m, float[] p) { return at(m, p[0], p[1], -p[2]); }
    static float[] mix(float[] a, float[] b, float t) { float[] o = new float[a.length]; for (int i = 0; i < o.length; i++) { o[i] = a[i] + (b[i] - a[i]) * t; } return o; }
    static float smooth(float t) { return t <= 0 ? 0 : t >= 1 ? 1 : t * t * (3 - 2 * t); }

    static void gl(float[] m) {
        BUFFER.clear();
        for (int c = 0; c < 4; c++) { for (int r = 0; r < 4; r++) { BUFFER.put(m[r * 4 + c]); } }
        BUFFER.flip();
        GlStateManager.multMatrix(BUFFER);
    }
}
