package noppes.npcs.rework.render.scene;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.nio.FloatBuffer;
import java.util.Random;
import org.junit.Test;
import org.lwjgl.util.vector.Matrix4f;
import org.lwjgl.util.vector.Vector3f;

/** M17: the CPU matrix stack against LWJGL's reference matrices, mesh storage and the instance lists. */
public class SceneMathTest {
    private static void same(Matrix4f want, AffineStack got) {
        FloatBuffer w = FloatBuffer.allocate(16), g = FloatBuffer.allocate(16);
        want.store(w);
        got.get(g);
        for (int i = 0; i < 16; ++i) {
            assertEquals("element " + i, w.get(i), g.get(i), 2.0e-4f * Math.max(1.0f, Math.abs(w.get(i))));
        }
    }

    @Test
    public void matchesReferenceMatrices() {
        Random r = new Random(17);
        for (int run = 0; run < 200; ++run) {
            AffineStack s = new AffineStack();
            s.reset();
            Matrix4f m = new Matrix4f();
            for (int i = 0; i < 12; ++i) {
                float x = r.nextFloat() * 4 - 2, y = r.nextFloat() * 4 - 2, z = r.nextFloat() * 4 - 2;
                switch (r.nextInt(5)) {
                    case 0:
                        s.translate(x, y, z);
                        m.translate(new Vector3f(x, y, z));
                        break;
                    case 1:
                        s.scale(x, y, z);
                        m.scale(new Vector3f(x, y, z));
                        break;
                    case 2: {
                        int axis = r.nextInt(3);
                        float sign = r.nextBoolean() ? 1 : -1, a = r.nextFloat() * 720 - 360;
                        s.rotate(a, axis == 0 ? sign : 0, axis == 1 ? sign : 0, axis == 2 ? sign : 0);
                        m.rotate((float) Math.toRadians(a), new Vector3f(axis == 0 ? sign : 0, axis == 1 ? sign : 0, axis == 2 ? sign : 0));
                        break;
                    }
                    case 3: {
                        float a = r.nextFloat() * 360, len = (float) Math.sqrt(x * x + y * y + z * z);
                        s.rotate(a, x, y, z);
                        m.rotate((float) Math.toRadians(a), new Vector3f(x / len, y / len, z / len));
                        break;
                    }
                    default: {
                        Matrix4f o = new Matrix4f();
                        o.translate(new Vector3f(x, y, z)).rotate(x, new Vector3f(0, 1, 0)).scale(new Vector3f(1, y, 1));
                        FloatBuffer b = FloatBuffer.allocate(16);
                        o.store(b);
                        b.flip();
                        assertTrue(s.mult(b));
                        Matrix4f.mul(m, o, m);
                    }
                }
            }
            same(m, s);
        }
    }

    @Test
    public void pushPopAndProjective() {
        AffineStack s = new AffineStack();
        s.reset();
        s.translate(1, 2, 3);
        float[] before = java.util.Arrays.copyOf(s.a, AffineStack.SIZE);
        s.push();
        s.rotate(33, 0, 1, 0);
        s.pop();
        assertArrayEquals(before, java.util.Arrays.copyOf(s.a, AffineStack.SIZE), 0);
        assertFalse(s.overflow);
        s.pop();
        assertTrue(s.overflow);
        FloatBuffer b = FloatBuffer.allocate(16);
        new Matrix4f().store(b);
        b.put(11, -1.0f);
        b.flip();
        assertFalse("projective", s.mult(b));
    }

    private static int[] quad(float x) {
        int[] v = new int[4 * SceneMesh.INTS];
        for (int i = 0; i < 4; ++i) {
            v[i * SceneMesh.INTS] = Float.floatToRawIntBits(x + i);
            v[i * SceneMesh.INTS + 6] = -1;
        }
        return v;
    }

    @Test
    public void equalGeometryIsStoredOnce() {
        SceneMeshes.clear();
        SceneMesh a = SceneMeshes.intern(quad(1), 28, false, false);
        assertSame(a, SceneMeshes.intern(quad(1), 28, false, false));
        assertNotSame(a, SceneMeshes.intern(quad(1), 28, true, false));
        assertNotSame(a, SceneMeshes.intern(quad(2), 28, false, false));
        for (int i = 0; i < 9000; ++i) {
            SceneMeshes.intern(quad(10 + i), 28, false, false);
        }
        assertSame(a, SceneMeshes.intern(quad(1), 28, false, false));
        assertEquals(9003, SceneMeshes.live());
        SceneMeshes.place(a);
        assertEquals(0, a.first);
        SceneMeshes.clear();
        SceneMeshes.place(SceneMeshes.intern(quad(5), 28, false, false));
        SceneMeshes.place(a);
        assertEquals("a kept piece gets a new place", 4, a.first);
        SceneMeshes.clear();
    }

    @Test
    public void instancesKeepOrderAndRollBack() {
        SceneMeshes.clear();
        SceneBatch.forget();
        int[] st = new int[SceneGl.STATES];
        st[SceneGl.DEPTH] = st[SceneGl.MASK] = 1;
        st[SceneGl.TEXTURE] = 7;
        SceneMesh a = SceneMeshes.intern(quad(1), 28, false, false), b = SceneMeshes.intern(quad(2), 28, false, false);
        float[] m = new float[12];
        int state = SceneBatch.state(st);
        SceneBatch.Bucket armor = SceneBatch.bucket(2, 0, state, st), body = SceneBatch.bucket(0, 0, state, st);
        SceneBatch.add(armor, a, m, 0, 1, 0, 0, 0);
        SceneBatch.add(body, a, m, 0, 2, 0, 0, 0);
        int mark = SceneBatch.count;
        SceneBatch.add(body, b, m, 0, 3, 0, 0, 0);
        SceneBatch.add(body, a, m, 0, 4, 0, 0, 0);
        SceneBatch.rollback(mark);
        SceneBatch.add(body, a, m, 0, 5, 0, 0, 0);
        SceneBatch.build();
        assertEquals(3, SceneBatch.count);
        assertSame("the body goes before the armour", body, SceneBatch.active[0]);
        assertEquals("a batch emptied by the rollback draws nothing", 2, SceneBatch.commandCount);
        assertEquals(2, SceneBatch.instances.get(12));
        assertEquals(5, SceneBatch.instances.get(16 + 12));
        assertEquals(1, SceneBatch.instances.get(32 + 12));
        assertEquals(2, SceneBatch.commands.get(1));
        assertEquals(2, SceneBatch.commands.get(4 + 3));
        SceneBatch.reset();
        assertEquals(0, SceneBatch.count);
        SceneBatch.forget();
        SceneMeshes.clear();
    }

    @Test
    public void recordedMatricesRepeat() {
        SceneMeshes.clear();
        SceneRec r = new SceneRec();
        r.matrix().translate(1, 0, 0);
        r.quads(quad(1), 28, false, false);
        r.matrix().rotate(90, 0, 0, 1);
        r.end();
        assertTrue(r.bad == null && r.single == null && !r.empty());
        SceneRec plain = new SceneRec();
        plain.quads(quad(1), 28, false, false);
        plain.quads(quad(2), 28, false, false);
        plain.end();
        assertEquals("neighbouring quads become one piece", 8, plain.single.count);
        SceneRec open = new SceneRec();
        open.matrix().push();
        open.end();
        assertEquals("matrix stack", open.bad);
        SceneMeshes.clear();
    }

    /** Both glints of vanilla: rotation shared by all NPCs, only the shift moves, coordinates equal modulo 1. */
    @Test
    public void splitsGlintMatrix() {
        SceneTex.clear();
        int[] first = new int[4];
        for (int step = 0; step < 50; ++step) {
            for (int kind = 0; kind < 4; ++kind) {
                float f = kind < 2 ? step * 137.25f : step * 0.0191f / 8.0f;
                AffineStack a = new AffineStack();
                a.reset();
                Matrix4f m = new Matrix4f();
                if (kind < 2) {
                    float y = f * (0.001f + kind * 0.003f) * 20.0f;
                    a.scale(0.33333334f, 0.33333334f, 0.33333334f);
                    a.rotate(30.0f - kind * 60.0f, 0.0f, 0.0f, 1.0f);
                    a.translate(0.0f, y, 0.0f);
                    m.scale(new Vector3f(0.33333334f, 0.33333334f, 0.33333334f));
                    m.rotate((float) Math.toRadians(30.0f - kind * 60.0f), new Vector3f(0, 0, 1));
                    m.translate(new Vector3f(0, y, 0));
                } else {
                    float x = kind == 2 ? f : -f, r = kind == 2 ? -50.0f : 10.0f;
                    a.scale(8.0f, 8.0f, 8.0f);
                    a.translate(x, 0.0f, 0.0f);
                    a.rotate(r, 0.0f, 0.0f, 1.0f);
                    m.scale(new Vector3f(8, 8, 8));
                    m.translate(new Vector3f(x, 0, 0));
                    m.rotate((float) Math.toRadians(r), new Vector3f(0, 0, 1));
                }
                int id = SceneTex.matrix(a);
                if (step == 0) {
                    first[kind] = id;
                }
                assertEquals("one state per glint", first[kind], id);
                float[] l = SceneTex.linear(id);
                int shift = SceneTex.shift(a);
                for (float u = 0.0f; u <= 1.0f; u += 0.25f) {
                    float v = 1.0f - u * u;
                    wrapped(m.m00 * u + m.m10 * v + m.m30, l[0] * u + l[1] * v + (shift & 0xFFFF) / 65536.0f);
                    wrapped(m.m01 * u + m.m11 * v + m.m31, l[2] * u + l[3] * v + (shift >>> 16) / 65536.0f);
                }
            }
        }
        AffineStack none = new AffineStack();
        none.reset();
        assertEquals(0, SceneTex.matrix(none));
        for (int i = 0; i < 80; ++i) {
            none.reset();
            none.rotate(i + 0.5f, 0.0f, 0.0f, 1.0f);
            assertEquals("a turning matrix is refused in the end", i >= 60, SceneTex.matrix(none) < 0);
        }
        SceneTex.clear();
    }

    private static void wrapped(float want, float got) {
        float d = want - got;
        assertEquals(0.0f, d - Math.round(d), 1.0e-4f);
    }
}
