package noppes.npcs.rework.render.scene;

import java.nio.FloatBuffer;

/**
 * M17: the model-view matrix stack kept on the CPU. Entries are 3x4 affine matrices, row major (the bottom row
 * is always 0 0 0 1). Each operation multiplies from the right, as the fixed-function calls do.
 */
final class AffineStack {
    static final int SIZE = 12;
    private static final int DEPTH = 48;
    private static final float RAD = (float) (Math.PI / 180.0);

    // The same few angles come back for every layer of one NPC (body, armour, held item, headwear).
    private static final int TRIG = 1024;
    private static final int[] TRIG_KEY = new int[TRIG];
    private static final float[] TRIG_SIN = new float[TRIG];
    private static final float[] TRIG_COS = new float[TRIG];

    static {
        java.util.Arrays.fill(TRIG_COS, 1.0f);
    }

    final float[] a = new float[SIZE * DEPTH];
    /** Offset of the current matrix in {@link #a}. */
    int top;
    boolean overflow;

    void reset() {
        this.top = 0;
        this.overflow = false;
        identity();
    }

    void reset(float[] base) {
        this.top = 0;
        this.overflow = false;
        System.arraycopy(base, 0, this.a, 0, SIZE);
    }

    void identity() {
        float[] m = this.a;
        int t = this.top;
        for (int i = 0; i < SIZE; ++i) {
            m[t + i] = i % 5 == 0 ? 1.0f : 0.0f;
        }
    }

    boolean isIdentity() {
        for (int i = 0; i < SIZE; ++i) {
            if (this.a[this.top + i] != (i % 5 == 0 ? 1.0f : 0.0f)) {
                return false;
            }
        }
        return true;
    }

    void push() {
        if (this.top + 2 * SIZE > this.a.length) {
            this.overflow = true;
            return;
        }
        System.arraycopy(this.a, this.top, this.a, this.top + SIZE, SIZE);
        this.top += SIZE;
    }

    void pop() {
        if (this.top == 0) {
            this.overflow = true;
            return;
        }
        this.top -= SIZE;
    }

    void translate(float x, float y, float z) {
        float[] m = this.a;
        int t = this.top;
        m[t + 3] += m[t] * x + m[t + 1] * y + m[t + 2] * z;
        m[t + 7] += m[t + 4] * x + m[t + 5] * y + m[t + 6] * z;
        m[t + 11] += m[t + 8] * x + m[t + 9] * y + m[t + 10] * z;
    }

    void scale(float x, float y, float z) {
        float[] m = this.a;
        int t = this.top;
        m[t] *= x;
        m[t + 1] *= y;
        m[t + 2] *= z;
        m[t + 4] *= x;
        m[t + 5] *= y;
        m[t + 6] *= z;
        m[t + 8] *= x;
        m[t + 9] *= y;
        m[t + 10] *= z;
    }

    void rotate(float degrees, float x, float y, float z) {
        int bits = Float.floatToRawIntBits(degrees);
        int slot = (bits ^ bits >>> 10 ^ bits >>> 20) & TRIG - 1;
        if (TRIG_KEY[slot] != bits) {
            double r = degrees * (double) RAD;
            TRIG_KEY[slot] = bits;
            TRIG_SIN[slot] = (float) Math.sin(r);
            TRIG_COS[slot] = (float) Math.cos(r);
        }
        float s = TRIG_SIN[slot], c = TRIG_COS[slot];
        if (y == 0.0f && z == 0.0f && x != 0.0f) {
            columns(1, 2, c, x > 0.0f ? s : -s);
        } else if (x == 0.0f && z == 0.0f && y != 0.0f) {
            columns(2, 0, c, y > 0.0f ? s : -s);
        } else if (x == 0.0f && y == 0.0f && z != 0.0f) {
            columns(0, 1, c, z > 0.0f ? s : -s);
        } else {
            float len = (float) Math.sqrt(x * x + y * y + z * z);
            if (len == 0.0f) {
                return;
            }
            x /= len;
            y /= len;
            z /= len;
            float k = 1.0f - c;
            mult(x * x * k + c, x * y * k - z * s, x * z * k + y * s, 0.0f,
                    y * x * k + z * s, y * y * k + c, y * z * k - x * s, 0.0f,
                    z * x * k - y * s, z * y * k + x * s, z * z * k + c, 0.0f);
        }
    }

    /** Rotation in the plane of columns p and q: p' = c p + s q, q' = c q - s p. */
    private void columns(int p, int q, float c, float s) {
        float[] m = this.a;
        for (int r = this.top, end = r + SIZE; r < end; r += 4) {
            float mp = m[r + p], mq = m[r + q];
            m[r + p] = c * mp + s * mq;
            m[r + q] = c * mq - s * mp;
        }
    }

    private void mult(float b0, float b1, float b2, float b3, float b4, float b5, float b6, float b7, float b8,
            float b9, float b10, float b11) {
        float[] m = this.a;
        for (int r = this.top, end = r + SIZE; r < end; r += 4) {
            float x = m[r], y = m[r + 1], z = m[r + 2];
            m[r] = x * b0 + y * b4 + z * b8;
            m[r + 1] = x * b1 + y * b5 + z * b9;
            m[r + 2] = x * b2 + y * b6 + z * b10;
            m[r + 3] += x * b3 + y * b7 + z * b11;
        }
    }

    /** top = base * local, both 3x4. */
    void set(float[] base, int bo, float[] local, int lo) {
        System.arraycopy(base, bo, this.a, this.top, SIZE);
        mult(local[lo], local[lo + 1], local[lo + 2], local[lo + 3], local[lo + 4], local[lo + 5], local[lo + 6],
                local[lo + 7], local[lo + 8], local[lo + 9], local[lo + 10], local[lo + 11]);
    }

    /** Column-major 4x4 at the buffer position (not moved); false when it is not affine. */
    boolean mult(FloatBuffer b) {
        int p = b.position();
        if (b.get(p + 3) != 0.0f || b.get(p + 7) != 0.0f || b.get(p + 11) != 0.0f || b.get(p + 15) != 1.0f) {
            return false;
        }
        mult(b.get(p), b.get(p + 4), b.get(p + 8), b.get(p + 12), b.get(p + 1), b.get(p + 5), b.get(p + 9),
                b.get(p + 13), b.get(p + 2), b.get(p + 6), b.get(p + 10), b.get(p + 14));
        return true;
    }

    /** Writes the current matrix as a column-major 4x4 at the buffer position (not moved). */
    void get(FloatBuffer b) {
        int p = b.position();
        for (int c = 0; c < 4; ++c) {
            for (int r = 0; r < 3; ++r) {
                b.put(p + c * 4 + r, this.a[this.top + r * 4 + c]);
            }
            b.put(p + c * 4 + 3, c == 3 ? 1.0f : 0.0f);
        }
    }

    /** Reads a column-major 4x4 into {@code out} (3x4); false when it is not affine. */
    static boolean read(FloatBuffer b, float[] out) {
        for (int c = 0; c < 4; ++c) {
            for (int r = 0; r < 3; ++r) {
                out[r * 4 + c] = b.get(c * 4 + r);
            }
        }
        return b.get(3) == 0.0f && b.get(7) == 0.0f && b.get(11) == 0.0f && b.get(15) == 1.0f;
    }
}
