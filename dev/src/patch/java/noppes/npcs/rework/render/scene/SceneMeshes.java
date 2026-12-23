package noppes.npcs.rework.render.scene;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;

/**
 * M17: all geometry in one static vertex buffer. Equal pieces are stored once (looked up by content), so a
 * model part shared by the whole army, or an eye that did not blink, costs nothing after its first frame.
 */
final class SceneMeshes {
    static final int STRIDE = SceneMesh.INTS * 4;
    private static final int MAX_MESHES = 24000;
    private static final int MAX_VERTICES = 3000000;

    private static SceneMesh[] table = new SceneMesh[4096];
    private static int size;
    static int generation;
    private static IntBuffer data = BufferUtils.createByteBuffer(STRIDE * 32768).asIntBuffer();
    private static int vertices, uploaded, capacity;
    static int vbo;
    static long uploads;

    private SceneMeshes() {
    }

    static int live() {
        return size;
    }

    static int vertices() {
        return vertices;
    }

    /** The stored piece equal to the first {@code ints} of {@code v} (copied when new). */
    static SceneMesh intern(int[] v, int ints, boolean color, boolean normal) {
        int h = (color ? 31 : 0) + (normal ? 17 : 0) + ints;
        for (int i = 0; i < ints; ++i) {
            h = h * 31 + v[i];
        }
        h ^= h >>> 15;
        h *= 0x2c1b3c6d;
        h ^= h >>> 12;
        int mask = table.length - 1;
        int slot = h & mask;
        SceneMesh m;
        while ((m = table[slot]) != null) {
            if (m.hash == h && m.data.length == ints && m.color == color && m.normal == normal && same(m.data, v)) {
                return m;
            }
            slot = slot + 1 & mask;
        }
        m = new SceneMesh(java.util.Arrays.copyOf(v, ints), h, color, normal);
        table[slot] = m;
        if (++size * 2 > table.length) {
            SceneMesh[] old = table;
            table = new SceneMesh[old.length * 2];
            for (SceneMesh o : old) {
                if (o != null) {
                    int s = o.hash & table.length - 1;
                    while (table[s] != null) {
                        s = s + 1 & table.length - 1;
                    }
                    table[s] = o;
                }
            }
        }
        return m;
    }

    private static boolean same(int[] a, int[] b) {
        for (int i = 0; i < a.length; ++i) {
            if (a[i] != b[i]) {
                return false;
            }
        }
        return true;
    }

    /** Gives the piece a place in the vertex buffer; the data goes up with the next {@link #upload()}. */
    static void place(SceneMesh m) {
        if (m.generation == generation) {
            return;
        }
        int need = (vertices + m.count) * SceneMesh.INTS;
        if (need > data.capacity()) {
            IntBuffer grown = BufferUtils.createByteBuffer(Math.max(need, data.capacity() * 2) * 4).asIntBuffer();
            data.position(0).limit(vertices * SceneMesh.INTS);
            grown.put(data);
            data = grown;
        }
        data.limit(data.capacity());
        data.position(vertices * SceneMesh.INTS);
        data.put(m.data);
        m.first = vertices;
        m.generation = generation;
        vertices += m.count;
    }

    /** Leaves the buffer bound to GL_ARRAY_BUFFER. */
    static void upload() {
        if (vbo == 0) {
            vbo = GL15.glGenBuffers();
            uploaded = capacity = 0;
        }
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
        if (vertices == uploaded) {
            return;
        }
        if (vertices > capacity) {
            capacity = data.capacity() / SceneMesh.INTS;
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, (long) capacity * STRIDE, GL15.GL_STATIC_DRAW);
            uploaded = 0;
        }
        data.limit(vertices * SceneMesh.INTS);
        data.position(uploaded * SceneMesh.INTS);
        GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, (long) uploaded * STRIDE, data);
        uploaded = vertices;
        ++uploads;
    }

    /** Between frames: forget everything once too much changing geometry has piled up. */
    static boolean trim() {
        if (size < MAX_MESHES && vertices < MAX_VERTICES) {
            return false;
        }
        clear();
        return true;
    }

    /** Pieces still held by recorded lists get a new place on their next draw. */
    static void clear() {
        table = new SceneMesh[4096];
        size = 0;
        vertices = uploaded = 0;
        ++generation;
    }

    static void release(boolean sameContext) {
        if (vbo != 0 && sameContext) {
            GL15.glDeleteBuffers(vbo);
        }
        vbo = 0;
        uploaded = capacity = 0;
    }

    /** Conventional arrays: the same conversions as in the original lists (signed byte normals). */
    static void pointers() {
        GL11.glVertexPointer(3, GL11.GL_FLOAT, STRIDE, 0L);
        GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
        GL11.glTexCoordPointer(2, GL11.GL_FLOAT, STRIDE, 12L);
        GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        GL11.glNormalPointer(GL11.GL_BYTE, STRIDE, 20L);
        GL11.glEnableClientState(GL11.GL_NORMAL_ARRAY);
        GL11.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, STRIDE, 24L);
        GL11.glEnableClientState(GL11.GL_COLOR_ARRAY);
    }

    static ByteBuffer bytes(int n) {
        return BufferUtils.createByteBuffer(n);
    }
}
