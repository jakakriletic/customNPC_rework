package noppes.npcs.rework.render.scene;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * M17: what a display list (or a drawn text, or an item model) consists of: pieces of geometry, matrices
 * local to the list, and state changes, replayed later without GL.
 */
final class SceneRec {
    private static final int MESH = 0, MATRIX = 1, STATE = 2;

    /** Set while the content cannot be repeated from here; the caller then draws the original. */
    String bad;
    /** The usual list: one piece and nothing else. */
    SceneMesh single;
    /** The content depends on the light level at recording time. */
    boolean light;

    private final ArrayList<SceneMesh> meshes = new ArrayList<SceneMesh>(1);
    private final ArrayList<float[]> matrices = new ArrayList<float[]>(1);
    private int[] ops = new int[8];
    private int n;
    private int endMatrix = -1;

    // recording only
    AffineStack stack = new AffineStack();
    int unit;
    int texture = -1;
    private int lastMatrix = -1;
    private boolean matrixTouched;
    private int[] quads;
    private int ints;
    private boolean quadColor, quadNormal;

    SceneRec() {
        this.stack.reset();
    }

    AffineStack matrix() {
        this.matrixTouched = true;
        return this.stack;
    }

    void bad(String why) {
        if (this.bad == null) {
            this.bad = why;
        }
    }

    private void op(int a, int b, int c) {
        if (this.n + 3 > this.ops.length) {
            this.ops = Arrays.copyOf(this.ops, this.ops.length * 2);
        }
        this.ops[this.n++] = a;
        this.ops[this.n++] = b;
        this.ops[this.n++] = c;
    }

    void state(int code, int value) {
        flushQuads();
        op(STATE, code, value);
        if (code == SceneGl.TEXTURE) {
            this.texture = value;
        } else if (code == SceneGl.LIGHTMAP) {
            this.light = true;
        }
    }

    void quads(int[] v, int count, boolean color, boolean normal) {
        if (this.ints > 0 && (this.matrixTouched || color != this.quadColor || normal != this.quadNormal)) {
            flushQuads();
        }
        this.matrixTouched = false;
        if (this.ints == 0) {
            int id = this.stack.isIdentity() ? -1 : matrixId();
            if (id != this.lastMatrix) {
                op(MATRIX, id, 0);
                this.lastMatrix = id;
            }
        }
        if (this.quads == null || this.ints + count > this.quads.length) {
            this.quads = this.quads == null ? new int[Math.max(count, 224)]
                    : Arrays.copyOf(this.quads, Math.max(this.ints + count, this.quads.length * 2));
        }
        System.arraycopy(v, 0, this.quads, this.ints, count);
        this.ints += count;
        this.quadColor = color;
        this.quadNormal = normal;
    }

    private int matrixId() {
        float[] m = Arrays.copyOfRange(this.stack.a, this.stack.top, this.stack.top + AffineStack.SIZE);
        if (this.lastMatrix >= 0 && Arrays.equals(m, this.matrices.get(this.lastMatrix))) {
            return this.lastMatrix;
        }
        this.matrices.add(m);
        return this.matrices.size() - 1;
    }

    private void flushQuads() {
        if (this.ints > 0) {
            op(MESH, this.meshes.size(), 0);
            this.meshes.add(SceneMeshes.intern(this.quads, this.ints, this.quadColor, this.quadNormal));
            this.ints = 0;
        }
    }

    void end() {
        flushQuads();
        if (this.stack.top != 0 || this.stack.overflow) {
            bad("matrix stack");
        }
        if (this.bad == null) {
            if (!this.stack.isIdentity()) {
                this.endMatrix = matrixId();
            }
            if (this.n == 3 && this.ops[0] == MESH && this.endMatrix < 0) {
                this.single = this.meshes.get(0);
            }
        }
        this.stack = null;
        this.quads = null;
    }

    boolean empty() {
        return this.n == 0 && this.endMatrix < 0;
    }

    /** Repeats the content into the current capture. */
    void replay(AffineStack to) {
        if (this.single != null) {
            SceneGl.emit(this.single);
            return;
        }
        float[] base = null;
        if (!this.matrices.isEmpty()) {
            base = Arrays.copyOfRange(to.a, to.top, to.top + AffineStack.SIZE);
        }
        for (int i = 0; i < this.n; i += 3) {
            int b = this.ops[i + 1];
            switch (this.ops[i]) {
                case MESH:
                    SceneGl.emit(this.meshes.get(b));
                    break;
                case MATRIX:
                    load(to, base, b);
                    break;
                default:
                    SceneGl.put(b, this.ops[i + 2]);
            }
        }
        if (base != null) {
            load(to, base, this.endMatrix);
        }
    }

    private void load(AffineStack to, float[] base, int id) {
        if (id < 0) {
            System.arraycopy(base, 0, to.a, to.top, AffineStack.SIZE);
        } else {
            to.set(base, 0, this.matrices.get(id), 0);
        }
    }
}
