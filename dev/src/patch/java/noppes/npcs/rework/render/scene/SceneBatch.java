package noppes.npcs.rework.render.scene;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import org.lwjgl.BufferUtils;

/**
 * M17: the frame as data. Every drawn piece is one instance of 16 ints (3x4 matrix, colour, light, overlay,
 * normal), linked into the batch of its mesh inside the bucket of its texture and state. Buckets keep the order
 * in which one NPC draws its parts, so pieces that share a surface still cover each other as before.
 */
final class SceneBatch {
    static final int INTS = 16;
    /** Unit id of name labels: drawn after everything else, the see-through copies first. */
    static final int NAME_UNIT = 31;

    static final class Batch {
        final SceneMesh mesh;
        int head = -1;
        int n;
        boolean listed;

        Batch(SceneMesh mesh) {
            this.mesh = mesh;
        }
    }

    static final class Bucket implements Comparable<Bucket> {
        final long key;
        final int state, texture;
        private Batch[] table = new Batch[16];
        private int size;
        Batch[] live = new Batch[8];
        int liveCount;
        boolean listed;
        int firstCommand, commands;

        int unit() {
            return (int) (this.key >>> 52) & 31;
        }

        Bucket(long key, int state, int texture) {
            this.key = key;
            this.state = state;
            this.texture = texture;
        }

        Batch batch(SceneMesh m) {
            int mask = this.table.length - 1;
            int s = m.hash & mask;
            Batch b;
            while ((b = this.table[s]) != null) {
                if (b.mesh == m) {
                    return b;
                }
                s = s + 1 & mask;
            }
            b = new Batch(m);
            this.table[s] = b;
            ++batches;
            if (++this.size * 2 > this.table.length) {
                Batch[] old = this.table;
                this.table = new Batch[old.length * 2];
                for (Batch o : old) {
                    if (o != null) {
                        int k = o.mesh.hash & this.table.length - 1;
                        while (this.table[k] != null) {
                            k = k + 1 & this.table.length - 1;
                        }
                        this.table[k] = o;
                    }
                }
            }
            return b;
        }

        @Override
        public int compareTo(Bucket o) {
            return Long.compare(this.key, o.key);
        }
    }

    static int[] inst = new int[INTS * 4096];
    private static int[] next = new int[4096];
    private static Batch[] owner = new Batch[4096];
    static int count;
    static int batches;

    private static final ArrayList<int[]> STATES = new ArrayList<int[]>();
    private static final ArrayList<Integer> HASHES = new ArrayList<Integer>();
    private static final Long2ObjectOpenHashMap<Bucket> BUCKETS = new Long2ObjectOpenHashMap<Bucket>();
    static Bucket[] active = new Bucket[64];
    static int activeCount;

    static IntBuffer instances = BufferUtils.createIntBuffer(INTS * 4096);
    static IntBuffer commands = BufferUtils.createIntBuffer(4 * 1024);
    static int commandCount;

    private SceneBatch() {
    }

    /** Small number for a combination of the state codes below TEXTURE. */
    static int state(int[] st) {
        int h = 0;
        for (int i = 0; i < SceneGl.TEXTURE; ++i) {
            h = h * 31 + st[i];
        }
        next:
        for (int k = 0, n = HASHES.size(); k < n; ++k) {
            if (HASHES.get(k) == h) {
                int[] s = STATES.get(k);
                for (int i = 0; i < SceneGl.TEXTURE; ++i) {
                    if (s[i] != st[i]) {
                        continue next;
                    }
                }
                return k;
            }
        }
        STATES.add(Arrays.copyOf(st, SceneGl.TEXTURE));
        HASHES.add(h);
        return STATES.size() - 1;
    }

    static int[] stateOf(int id) {
        return STATES.get(id);
    }

    static Bucket bucket(int unit, int sub, int state, int[] st) {
        int pass = unit == NAME_UNIT ? st[SceneGl.DEPTH] == 0 ? 3 : 4
                : st[SceneGl.MASK] == 0 || st[SceneGl.DEPTH] == 0 ? 2 : st[SceneGl.BLEND] != 0 ? 1 : 0;
        // Within a name the glyph order does not matter; one bucket per font texture.
        long order = pass << 9 | unit << 4 | (unit == NAME_UNIT ? 0 : sub);
        long key = order << 48 | (long) (state & 0xFFFF) << 32 | st[SceneGl.TEXTURE] & 0xFFFFFFFFL;
        Bucket b = BUCKETS.get(key);
        if (b == null) {
            b = new Bucket(key, state, st[SceneGl.TEXTURE]);
            BUCKETS.put(key, b);
        }
        return b;
    }

    static void add(Bucket k, SceneMesh mesh, float[] m, int o, int color, int light, int overlay, int normal) {
        int i = count;
        if (i == next.length) {
            next = Arrays.copyOf(next, i * 2);
            owner = Arrays.copyOf(owner, i * 2);
            inst = Arrays.copyOf(inst, i * 2 * INTS);
        }
        ++count;
        int[] d = inst;
        int p = i * INTS;
        for (int e = 0; e < 12; ++e) {
            d[p + e] = Float.floatToRawIntBits(m[o + e]);
        }
        d[p + 12] = color;
        d[p + 13] = light;
        d[p + 14] = overlay;
        d[p + 15] = normal;
        Batch b = k.batch(mesh);
        next[i] = b.head;
        owner[i] = b;
        b.head = i;
        ++b.n;
        if (!b.listed) {
            b.listed = true;
            if (k.liveCount == k.live.length) {
                k.live = Arrays.copyOf(k.live, k.liveCount * 2);
            }
            k.live[k.liveCount++] = b;
            if (!k.listed) {
                k.listed = true;
                if (activeCount == active.length) {
                    active = Arrays.copyOf(active, activeCount * 2);
                }
                active[activeCount++] = k;
            }
        }
    }

    static void rollback(int to) {
        while (count > to) {
            Batch b = owner[--count];
            b.head = next[count];
            --b.n;
        }
    }

    /** Sorts the buckets and lays instances and draw commands out one after another. */
    static void build() {
        Arrays.sort(active, 0, activeCount);
        if (instances.capacity() < count * INTS) {
            instances = BufferUtils.createIntBuffer(Math.max(count * INTS, instances.capacity() * 2));
        }
        instances.clear();
        commandCount = 0;
        int base = 0;
        for (int a = 0; a < activeCount; ++a) {
            Bucket k = active[a];
            k.firstCommand = commandCount;
            for (int j = 0; j < k.liveCount; ++j) {
                Batch b = k.live[j];
                if (b.n == 0) {
                    continue;
                }
                SceneMeshes.place(b.mesh);
                int at = base + b.n;
                for (int i = b.head; i >= 0; i = next[i]) {
                    instances.position(--at * INTS);
                    instances.put(inst, i * INTS, INTS);
                }
                if (commands.capacity() < (commandCount + 1) * 4) {
                    IntBuffer grown = BufferUtils.createIntBuffer(commands.capacity() * 2);
                    commands.position(0).limit(commandCount * 4);
                    grown.put(commands);
                    commands = grown;
                }
                commands.limit(commands.capacity());
                int c = commandCount++ * 4;
                commands.put(c, b.mesh.count);
                commands.put(c + 1, b.n);
                commands.put(c + 2, b.mesh.first);
                commands.put(c + 3, base);
                base += b.n;
            }
            k.commands = commandCount - k.firstCommand;
        }
        instances.position(0).limit(count * INTS);
        commands.position(0).limit(commandCount * 4);
    }

    static void reset() {
        for (int a = 0; a < activeCount; ++a) {
            Bucket k = active[a];
            for (int j = 0; j < k.liveCount; ++j) {
                Batch b = k.live[j];
                b.head = -1;
                b.n = 0;
                b.listed = false;
                k.live[j] = null;
            }
            k.liveCount = 0;
            k.listed = false;
            active[a] = null;
        }
        activeCount = 0;
        count = 0;
    }

    /** Between frames only. */
    static void forget() {
        reset();
        Arrays.fill(owner, null);
        BUCKETS.clear();
        STATES.clear();
        HASHES.clear();
        SceneTex.clear();
        batches = 0;
    }
}
