package noppes.npcs.rework.render.scene;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.renderer.vertex.VertexFormatElement;
import org.lwjgl.opengl.GL11;

/**
 * M17: the receiving end of the patched GL helpers. While an NPC is being captured, the original render code
 * (models, layers, items, eyes) runs unchanged, but its GL calls land here: matrices and state are kept on the
 * CPU and every piece of geometry becomes one instance of the frame ({@link SceneBatch}).
 *
 * <p>Each hook returns true when the call was taken over; false lets the original GL call happen. Anything the
 * capture cannot repeat exactly aborts the current unit (one layer or the main model); the caller then draws
 * that unit the original way. Display lists are recorded when they are compiled, whoever compiles them, because
 * their geometry cannot be read back later. Render thread only.
 */
public final class SceneGl {
    static final int OFF = 0, WATCH = 1, CAPTURE = 2, RECORD = 3, COMPILE = 4;

    // Captured state; the codes up to TEXTURE decide which draws may share a call.
    static final int ALPHA = 0, LIGHT = 1, DEPTH = 2, MASK = 3, BLEND = 4, CULL = 5, TEX0 = 6, TEX1 = 7, RESCALE = 8,
            NORMALIZE = 9, FOG = 10, BLACK_FOG = 11, ALPHA_FUNC = 12, ALPHA_REF = 13, DEPTH_FUNC = 14, SRC = 15,
            DST = 16, SRC_A = 17, DST_A = 18, CULL_FACE = 19, NEAREST = 20, TEX_MATRIX = 21, TEXTURE = 22, COLOR = 23,
            NORMAL = 24, LIGHTMAP = 25, UNIT = 26, TEX_SHIFT = 27, TEX_ENABLE = 28;
    static final int STATES = 28;

    static int mode;
    static final int[] st = new int[STATES];
    static final AffineStack stack = new AffineStack();
    /** Texture matrix of unit 0 (enchantment glint, creeper charge): SceneTex splits it into state and instance. */
    private static final AffineStack texStack = new AffineStack();
    private static boolean texMode, texDirty;
    /** Block atlas id; its filter is switched per item in the original. */
    static int atlas = -1;

    private static boolean dirty = true;
    private static boolean aborted;
    private static boolean touched;
    private static SceneBatch.Bucket bucket;
    private static int unit, sub, unitState, unitTexture, overlay;

    // unit snapshot
    private static final int[] saved = new int[STATES];
    private static final float[] savedMatrix = new float[AffineStack.SIZE];
    private static int savedTop, savedCount;

    // list recording
    private static SceneRec rec;
    private static SceneRec[] lists = new SceneRec[1024];
    private static int compiling, before;
    private static SceneRec recBefore;
    private static boolean tapBefore, replayAfter;
    private static Thread compileThread;

    // glBegin .. glEnd
    private static int primitive = -1, immediate;
    private static float immU, immV;
    private static int[] scratch = new int[1024 * SceneMesh.INTS];

    static final Map<String, Long> ABORTS = new LinkedHashMap<String, Long>();
    static long listsRecorded, listsBad;

    private SceneGl() {
    }

    // ---- capture control (NpcScene) ----

    static void watch() {
        touched = false;
        mode = WATCH;
        GlTap.on = true;
    }

    /** True when an event handler moved the matrices. */
    /** Code of another mod acts on GL while watched: it must find the entity's light level. */
    private static void touch() {
        touched = true;
        SceneState.settle();
    }

    static boolean endWatch() {
        off();
        return touched;
    }

    static void off() {
        mode = OFF;
        GlTap.on = false;
    }

    /** The caller has filled {@link #st}. */
    static void begin(float[] base) {
        stack.reset(base);
        stack.overflow = false;
        texStack.reset();
        texMode = texDirty = false;
        beginUnit(0, 0);
        resume();
    }

    static void resume() {
        mode = CAPTURE;
        GlTap.on = true;
        dirty = true;
    }

    static boolean capturing() {
        return mode == CAPTURE;
    }

    static void beginUnit(int id, int overlayColor) {
        System.arraycopy(st, 0, saved, 0, STATES);
        System.arraycopy(stack.a, stack.top, savedMatrix, 0, AffineStack.SIZE);
        savedTop = stack.top;
        savedCount = SceneBatch.count;
        unit = id;
        sub = -1;
        unitState = unitTexture = -1;
        overlay = overlayColor;
        aborted = false;
        dirty = true;
    }

    /** False: nothing of the unit is kept and the state is as at its start. */
    static boolean endUnit() {
        overlay = 0;
        if (stack.top != savedTop || stack.overflow) {
            abort("matrix stack");
        }
        if (texMode || texStack.top != 0 || texStack.overflow || !texStack.isIdentity()) {
            abort("texture matrix left behind");
        }
        if (!aborted) {
            return true;
        }
        rollback();
        return false;
    }

    static void rollback() {
        SceneBatch.rollback(savedCount);
        System.arraycopy(saved, 0, st, 0, STATES);
        stack.top = savedTop;
        stack.overflow = false;
        System.arraycopy(savedMatrix, 0, stack.a, stack.top, AffineStack.SIZE);
        texStack.reset();
        texMode = texDirty = false;
        primitive = -1;
        aborted = false;
        dirty = true;
    }

    /** What is not even tried in the capture; the log names each kind once. */
    static boolean refuse(String what) {
        Long n = ABORTS.get(what);
        if (n == null) {
            System.out.println("RWSCENE drawn the original way: " + what);
        }
        ABORTS.put(what, n == null ? 1L : n + 1L);
        return false;
    }

    static void abort(String why) {
        if (!aborted) {
            aborted = true;
            Long n = ABORTS.get(why);
            if (n == null) {
                System.out.println("RWSCENE original kept for a unit: " + why);
            }
            ABORTS.put(why, n == null ? 1L : n + 1L);
        }
    }

    static void emit(SceneMesh m) {
        if (aborted) {
            return;
        }
        if (texDirty) {
            texDirty = false;
            int id = SceneTex.matrix(texStack);
            if (id < 0) {
                abort("changing texture matrix");
                return;
            }
            put(TEX_MATRIX, id);
            st[TEX_SHIFT] = id == 0 ? 0 : SceneTex.shift(texStack);
        }
        if (st[TEX_MATRIX] != 0 && st[LIGHT] != 0) {
            // The instance has one place for the normal or the shift.
            abort("lit geometry with a texture matrix");
            return;
        }
        if (dirty) {
            int state = SceneBatch.state(st);
            if (state != unitState || st[TEXTURE] != unitTexture) {
                unitState = state;
                unitTexture = st[TEXTURE];
                if (sub < 15) {
                    ++sub;
                }
            }
            bucket = SceneBatch.bucket(unit, sub, state, st);
            dirty = false;
        }
        SceneBatch.add(bucket, m, stack.a, stack.top, m.color ? -1 : st[COLOR], st[LIGHTMAP], overlay,
                st[TEX_MATRIX] != 0 ? st[TEX_SHIFT] : m.normal ? 0 : st[NORMAL] & 0xFFFFFF | 0x7F000000);
        // A drawn list leaves the colour and normal of its last vertex as the current ones.
        if (m.normal) {
            st[NORMAL] = m.lastNormal;
        }
        if (m.color) {
            st[COLOR] = m.lastColor;
        }
    }

    static void put(int code, int value) {
        if (code == TEX_ENABLE) {
            int u = st[UNIT];
            if (u > 1) {
                if (value != 0) {
                    abort("texture unit " + u);
                }
                return;
            }
            code = u == 0 ? TEX0 : TEX1;
        } else if (code == TEXTURE && st[UNIT] != 0) {
            abort("texture bind on unit " + st[UNIT]);
            return;
        }
        if (st[code] != value) {
            st[code] = value;
            if (code <= TEXTURE) {
                dirty = true;
                if (code == TEXTURE) {
                    st[NEAREST] = 0;
                }
            }
        }
    }

    // ---- hooks: shared parts ----

    /**
     * The mode this call belongs to. A list under compilation may have been closed past us (GL11.glEndList):
     * then the recording ends here and the call belongs to whatever came before. The splash screen draws on
     * its own thread meanwhile; its calls are none of ours.
     */
    private static int now() {
        if (mode == COMPILE) {
            if (Thread.currentThread() != compileThread) {
                return OFF;
            }
            // No queries are allowed between glBegin and glEnd.
            if (primitive < 0 && GL11.glGetInteger(GL11.GL_LIST_INDEX) != compiling) {
                finish();
            }
        }
        return mode;
    }

    private static boolean state(int code, int value) {
        switch (now()) {
            case CAPTURE:
                put(code, value);
                return true;
            case RECORD:
                rec.state(code, value);
                return true;
            case COMPILE:
                rec.state(code, value);
                return false;
            default:
                return false;
        }
    }

    /** The stack the matrix call belongs to; null lets the original call happen unrecorded. */
    private static AffineStack matrix() {
        switch (now()) {
            case CAPTURE:
                if (texMode) {
                    texDirty = true;
                    return texStack;
                }
                return stack;
            case RECORD:
            case COMPILE:
                return rec.matrix();
            case WATCH:
                touch();
                return null;
            default:
                return null;
        }
    }

    /** A call the capture does not repeat. */
    public static boolean unsupported(String what) {
        switch (now()) {
            case CAPTURE:
                abort(what);
                return true;
            case RECORD:
                rec.bad(what);
                return true;
            case COMPILE:
                rec.bad(what);
                return false;
            case WATCH:
                touch();
                return false;
            default:
                return false;
        }
    }

    /** Uploads and parameters belong to the texture object, not to the draw: they happen for real. */
    private static boolean textureObject() {
        int id = mode == CAPTURE ? st[TEXTURE] : mode == RECORD ? rec.texture : -1;
        if (id >= 0) {
            boolean on = GlTap.on;
            GlTap.on = false;
            try {
                GlStateManager.bindTexture(id);
            } finally {
                GlTap.on = on;
            }
        }
        return false;
    }

    // ---- hooks: state ----

    public static boolean enableAlpha() { return state(ALPHA, 1); }
    public static boolean disableAlpha() { return state(ALPHA, 0); }
    public static boolean enableLighting() { return state(LIGHT, 1); }
    public static boolean disableLighting() { return state(LIGHT, 0); }
    public static boolean enableDepth() { return state(DEPTH, 1); }
    public static boolean disableDepth() { return state(DEPTH, 0); }
    public static boolean enableBlend() { return state(BLEND, 1); }
    public static boolean disableBlend() { return state(BLEND, 0); }
    public static boolean enableCull() { return state(CULL, 1); }
    public static boolean disableCull() { return state(CULL, 0); }
    public static boolean enableNormalize() { return state(NORMALIZE, 1); }
    public static boolean disableNormalize() { return state(NORMALIZE, 0); }
    public static boolean enableRescaleNormal() { return state(RESCALE, 1); }
    public static boolean disableRescaleNormal() { return state(RESCALE, 0); }
    public static boolean enableTexture2D() { return state(TEX_ENABLE, 1); }
    public static boolean disableTexture2D() { return state(TEX_ENABLE, 0); }
    public static boolean enableFog() { return state(FOG, 1); }
    public static boolean disableFog() { return state(FOG, 0); }
    public static boolean depthMask(boolean on) { return state(MASK, on ? 1 : 0); }
    public static boolean depthFunc(int f) { return state(DEPTH_FUNC, f); }
    public static boolean cullFace(int f) { return state(CULL_FACE, f); }
    public static boolean setActiveTexture(int t) { return state(UNIT, t - OpenGlHelper.defaultTexUnit); }
    public static boolean bindTexture(int id) { return state(TEXTURE, id); }

    /** Smooth or flat makes no difference here: every quad has one normal and one colour. */
    public static boolean shadeModel(int m) { return taken(now()); }

    /** Only GlStateManager's own memory of the colour. */
    public static boolean resetColor() { return taken(now()); }

    private static boolean taken(int m) { return m == CAPTURE || m == RECORD; }

    public static boolean alphaFunc(int func, float ref) {
        state(ALPHA_FUNC, func);
        return state(ALPHA_REF, Float.floatToRawIntBits(ref));
    }

    public static boolean blendFunc(int s, int d) {
        return tryBlendFuncSeparate(s, d, s, d);
    }

    public static boolean tryBlendFuncSeparate(int s, int d, int sa, int da) {
        state(SRC, s);
        state(DST, d);
        state(SRC_A, sa);
        return state(DST_A, da);
    }

    public static boolean color(float r, float g, float b, float a) {
        return state(COLOR, pack(r, g, b, a));
    }

    static int pack(float r, float g, float b, float a) {
        return unorm(r) | unorm(g) << 8 | unorm(b) << 16 | unorm(a) << 24;
    }

    private static int unorm(float v) {
        return v <= 0.0f ? 0 : v >= 1.0f ? 255 : (int) (v * 255.0f + 0.5f);
    }

    public static boolean glNormal3f(float x, float y, float z) {
        return state(NORMAL, snorm(x) | snorm(y) << 8 | snorm(z) << 16);
    }

    private static int snorm(float v) {
        return Math.round(Math.max(-1.0f, Math.min(1.0f, v)) * 127.0f) & 0xFF;
    }

    public static boolean setLightmapTextureCoords(int target, float x, float y) {
        int m = now();
        if (m == WATCH) {
            SceneState.lightReal(x, y);
        }
        if (m == OFF || m == WATCH) {
            return false;
        }
        if (target != OpenGlHelper.lightmapTexUnit) {
            return unsupported("texture coordinates of another unit");
        }
        if (!state(LIGHTMAP, Math.round(x) & 0xFFFF | Math.round(y) << 16)) {
            return false;
        }
        OpenGlHelper.lastBrightnessX = x;
        OpenGlHelper.lastBrightnessY = y;
        return true;
    }

    public static boolean glFog(int pname, FloatBuffer p) {
        if (pname != GL11.GL_FOG_COLOR) {
            return unsupported("glFog");
        }
        int i = p.position();
        return state(BLACK_FOG, p.get(i) == 0.0f && p.get(i + 1) == 0.0f && p.get(i + 2) == 0.0f ? 1 : 0);
    }

    // ---- hooks: textures ----

    public static boolean glTexParameteri(int target, int pname, int value) {
        if (mode == CAPTURE && atlas >= 0 && st[TEXTURE] == atlas && st[UNIT] == 0
                && (pname == GL11.GL_TEXTURE_MIN_FILTER || pname == GL11.GL_TEXTURE_MAG_FILTER)) {
            if (pname == GL11.GL_TEXTURE_MIN_FILTER && st[NEAREST] != (value == GL11.GL_NEAREST ? 1 : 0)) {
                st[NEAREST] = value == GL11.GL_NEAREST ? 1 : 0;
                dirty = true;
            }
            return true;
        }
        return textureObject();
    }

    public static boolean glTexParameterf(int target, int pname, float value) {
        return textureObject();
    }

    public static boolean textureUpload() {
        return textureObject();
    }

    // ---- hooks: matrices ----

    public static boolean matrixMode(int m) {
        if (now() == CAPTURE && (m == GL11.GL_TEXTURE && st[UNIT] == 0 || m == GL11.GL_MODELVIEW)) {
            texMode = m == GL11.GL_TEXTURE;
            return true;
        }
        if (m != GL11.GL_MODELVIEW) {
            return unsupported("matrix mode " + m);
        }
        return taken(now());
    }

    public static boolean pushMatrix() {
        AffineStack s = matrix();
        if (s == null) { return false; }
        s.push();
        return mode != COMPILE;
    }

    public static boolean popMatrix() {
        AffineStack s = matrix();
        if (s == null) { return false; }
        s.pop();
        return mode != COMPILE;
    }

    public static boolean loadIdentity() {
        AffineStack s = matrix();
        if (s == null) { return false; }
        if (mode != CAPTURE) { return unsupported("load identity"); }
        s.identity();
        return true;
    }

    public static boolean translate(float x, float y, float z) {
        AffineStack s = matrix();
        if (s == null) { return false; }
        s.translate(x, y, z);
        return mode != COMPILE;
    }

    public static boolean translate(double x, double y, double z) {
        return translate((float) x, (float) y, (float) z);
    }

    public static boolean scale(float x, float y, float z) {
        AffineStack s = matrix();
        if (s == null) { return false; }
        s.scale(x, y, z);
        return mode != COMPILE;
    }

    public static boolean scale(double x, double y, double z) {
        return scale((float) x, (float) y, (float) z);
    }

    public static boolean rotate(float angle, float x, float y, float z) {
        AffineStack s = matrix();
        if (s == null) { return false; }
        s.rotate(angle, x, y, z);
        return mode != COMPILE;
    }

    public static boolean multMatrix(FloatBuffer m) {
        AffineStack s = matrix();
        if (s == null) { return false; }
        if (!s.mult(m)) { return unsupported("projective matrix"); }
        return mode != COMPILE;
    }

    /** ForgeHooksClient.multiplyCurrentGlMatrix: the perspective of a baked item model. */
    public static boolean multMatrix(javax.vecmath.Matrix4f m) {
        AffineStack s = matrix();
        if (s == null) { return false; }
        FloatBuffer b = MATRIX;
        for (int c = 0; c < 4; ++c) {
            for (int r = 0; r < 4; ++r) {
                b.put(c * 4 + r, m.getElement(r, c));
            }
        }
        if (!s.mult(b)) { return unsupported("projective matrix"); }
        return mode != COMPILE;
    }

    private static final FloatBuffer MATRIX = FloatBuffer.allocate(16);

    public static boolean getFloat(int pname, FloatBuffer out) {
        if (pname != GL11.GL_MODELVIEW_MATRIX) {
            return false;
        }
        int m = now();
        if (m == CAPTURE) {
            stack.get(out);
            return true;
        }
        return m == RECORD && unsupported("matrix read in a recording");
    }

    // ---- hooks: geometry ----

    public static boolean callList(int list) {
        int m = now();
        if (m == COMPILE || m == RECORD) {
            return unsupported("list in a list");
        }
        if (m != CAPTURE) {
            return false;
        }
        SceneRec r = list >= 0 && list < lists.length ? lists[list] : null;
        if (r == null) {
            abort("unknown display list");
        } else if (r.bad != null) {
            abort("display list with " + r.bad);
        } else {
            r.replay(stack);
        }
        return true;
    }

    /** Always hooked: a list can be used in the scene long after it was compiled elsewhere. */
    public static boolean glNewList(int list, int how) {
        if (mode == COMPILE && Thread.currentThread() != compileThread) {
            return false;
        }
        primitive = -1;
        if (now() == COMPILE) {
            finish();
        }
        before = mode;
        tapBefore = GlTap.on;
        recBefore = rec;
        rec = new SceneRec();
        compiling = list;
        compileThread = Thread.currentThread();
        mode = COMPILE;
        GlTap.on = true;
        // While capturing, "compile and execute" would draw with the wrong matrix: compile, then replay.
        replayAfter = before == CAPTURE && how == GL11.GL_COMPILE_AND_EXECUTE;
        if (before == RECORD && how == GL11.GL_COMPILE_AND_EXECUTE) {
            recBefore.bad("list compiled in a recording");
            replayAfter = false;
        }
        if (before == CAPTURE || before == RECORD) {
            GL11.glNewList(list, GL11.GL_COMPILE);
            return true;
        }
        return false;
    }

    public static boolean glEndList() {
        if (mode == COMPILE && Thread.currentThread() == compileThread) {
            finish();
        }
        return false;
    }

    private static void finish() {
        SceneRec r = rec;
        r.end();
        if (compiling >= lists.length) {
            lists = java.util.Arrays.copyOf(lists, Math.max(compiling + 1, lists.length * 2));
        }
        lists[compiling] = r;
        ++listsRecorded;
        if (r.bad != null) {
            ++listsBad;
        }
        rec = recBefore;
        recBefore = null;
        mode = before;
        GlTap.on = tapBefore;
        if (replayAfter) {
            replayAfter = false;
            callList(compiling);
        }
    }

    public static boolean glDeleteLists(int list, int range) {
        for (int i = Math.max(0, list); i < list + range && i < lists.length; ++i) {
            lists[i] = null;
        }
        return false;
    }

    /** Content drawn by {@code draw} as a repeatable record, without any GL list (text, item models). */
    static SceneRec record(Runnable draw) {
        int modeBefore = mode;
        SceneRec outer = rec;
        SceneRec r = rec = new SceneRec();
        mode = RECORD;
        try {
            draw.run();
        } finally {
            r.end();
            rec = outer;
            mode = modeBefore;
        }
        return r;
    }

    public static boolean glBegin(int m) {
        int n = now();
        if (n == WATCH) {
            SceneState.settle();
        }
        if (n == OFF || n == WATCH) {
            return false;
        }
        primitive = m;
        immediate = 0;
        return n != COMPILE;
    }

    public static boolean glTexCoord2f(float u, float v) {
        int n = now();
        if (n == WATCH) {
            SceneState.settle();
        }
        if (n == OFF || n == WATCH) {
            return false;
        }
        immU = u;
        immV = v;
        return mode != COMPILE;
    }

    public static boolean glVertex3f(float x, float y, float z) {
        int n = now();
        if (n == WATCH) {
            SceneState.settle();
        }
        if (n == OFF || n == WATCH) {
            return false;
        }
        if (primitive < 0) {
            return unsupported("vertex outside glBegin");
        }
        room(immediate + 1);
        int o = immediate++ * SceneMesh.INTS;
        scratch[o] = Float.floatToRawIntBits(x);
        scratch[o + 1] = Float.floatToRawIntBits(y);
        scratch[o + 2] = Float.floatToRawIntBits(z);
        scratch[o + 3] = Float.floatToRawIntBits(immU);
        scratch[o + 4] = Float.floatToRawIntBits(immV);
        scratch[o + 5] = 0;
        scratch[o + 6] = -1;
        return mode != COMPILE;
    }

    public static boolean glEnd() {
        int k = now();
        if (k == WATCH) {
            SceneState.settle();
        }
        if (k == OFF || k == WATCH) {
            return false;
        }
        int m = primitive;
        int n = quads(m, immediate);
        if (n < 0) {
            unsupported("primitive " + m);
        } else {
            geometry(n, false, false);
        }
        primitive = -1;
        return k != COMPILE;
    }

    /** WorldVertexBufferUploader.draw: everything the Tessellator draws. */
    private static int arrays;

    public static boolean glDrawArrays(int primitive, int first, int count) {
        if (arrays > 0 && now() == COMPILE) {
            --arrays;
            return false;
        }
        return unsupported("vertex array");
    }

    public static boolean draw(BufferBuilder b) {
        int m = now();
        if (m == WATCH) {
            SceneState.settle();
        }
        if (m == OFF || m == WATCH) {
            return false;
        }
        boolean taken = m != COMPILE;
        if (b.getVertexCount() > 0) {
            // The original goes on to glDrawArrays while a list is compiled; that call is this one.
            arrays = taken ? 0 : 1;
            Layout l = layout(b.getVertexFormat());
            if (l.position < 0) {
                unsupported("vertex format " + b.getVertexFormat());
            } else {
                read(b, l);
                int n = quads(b.getDrawMode(), b.getVertexCount());
                if (n < 0) {
                    unsupported("primitive " + b.getDrawMode());
                } else {
                    geometry(n, l.color >= 0, l.normal >= 0);
                }
            }
        }
        if (taken) {
            b.reset();
        }
        return taken;
    }

    private static void geometry(int vertices, boolean color, boolean normal) {
        if (vertices == 0) {
            return;
        }
        int ints = vertices * SceneMesh.INTS;
        if (mode == CAPTURE) {
            if (!aborted) {
                emit(SceneMeshes.intern(scratch, ints, color, normal));
            }
        } else {
            rec.quads(scratch, ints, color, normal);
        }
    }

    private static void room(int vertices) {
        if (vertices * SceneMesh.INTS > scratch.length) {
            scratch = java.util.Arrays.copyOf(scratch, Math.max(vertices * SceneMesh.INTS, scratch.length * 2));
        }
    }

    /** Turns the scratch vertices into quads; the vertex count, or -1 for lines and points. */
    private static int quads(int primitive, int n) {
        int i = SceneMesh.INTS;
        switch (primitive) {
            case GL11.GL_QUADS:
                return n - n % 4;
            case GL11.GL_TRIANGLE_STRIP: {
                if (n == 4) {
                    // 0 1 2 / 2 1 3 is the quad 0 1 3 2
                    for (int k = 0; k < i; ++k) {
                        int t = scratch[2 * i + k];
                        scratch[2 * i + k] = scratch[3 * i + k];
                        scratch[3 * i + k] = t;
                    }
                    return 4;
                }
                return n < 3 ? 0 : -1;
            }
            case GL11.GL_TRIANGLE_FAN:
            case GL11.GL_POLYGON:
                return n == 4 ? 4 : n < 3 ? 0 : -1;
            case GL11.GL_TRIANGLES: {
                int t = n / 3;
                room(t * 4);
                for (int k = t - 1; k >= 0; --k) {
                    System.arraycopy(scratch, k * 3 * i, scratch, k * 4 * i, 3 * i);
                    System.arraycopy(scratch, (k * 4 + 2) * i, scratch, (k * 4 + 3) * i, i);
                }
                return t * 4;
            }
            default:
                return -1;
        }
    }

    private static final class Layout {
        int position = -1, uv = -1, color = -1, normal = -1;
    }

    private static final IdentityHashMap<VertexFormat, Layout> LAYOUTS = new IdentityHashMap<VertexFormat, Layout>();

    private static Layout layout(VertexFormat f) {
        Layout l = LAYOUTS.get(f);
        if (l == null) {
            l = new Layout();
            boolean ok = f.getNextOffset() % 4 == 0;
            List<VertexFormatElement> e = f.getElements();
            for (int i = 0; i < e.size(); ++i) {
                VertexFormatElement x = e.get(i);
                int at = f.getOffset(i);
                switch (x.getUsage()) {
                    case POSITION:
                        ok &= x.getType() == VertexFormatElement.EnumType.FLOAT && x.getElementCount() == 3;
                        l.position = at;
                        break;
                    case UV:
                        ok &= x.getType() == VertexFormatElement.EnumType.FLOAT && x.getElementCount() == 2 && x.getIndex() == 0;
                        l.uv = at;
                        break;
                    case COLOR:
                        ok &= x.getType() == VertexFormatElement.EnumType.UBYTE && x.getElementCount() == 4;
                        l.color = at;
                        break;
                    case NORMAL:
                        ok &= x.getType() == VertexFormatElement.EnumType.BYTE && x.getElementCount() == 3;
                        l.normal = at;
                        break;
                    case PADDING:
                        break;
                    default:
                        ok = false;
                }
            }
            if (!ok || l.uv < 0 && l.color < 0) {
                l.position = -1;
            }
            LAYOUTS.put(f, l);
        }
        return l;
    }

    private static void read(BufferBuilder b, Layout l) {
        int n = b.getVertexCount();
        room(n);
        ByteBuffer in = b.getByteBuffer();
        int stride = b.getVertexFormat().getNextOffset();
        int[] s = scratch;
        for (int i = 0, o = 0, p = 0; i < n; ++i, o += SceneMesh.INTS, p += stride) {
            s[o] = in.getInt(p + l.position);
            s[o + 1] = in.getInt(p + l.position + 4);
            s[o + 2] = in.getInt(p + l.position + 8);
            s[o + 3] = l.uv < 0 ? 0 : in.getInt(p + l.uv);
            s[o + 4] = l.uv < 0 ? 0 : in.getInt(p + l.uv + 4);
            s[o + 5] = l.normal < 0 ? 0 : in.getInt(p + l.normal) & 0xFFFFFF;
            s[o + 6] = l.color < 0 ? -1 : in.getInt(p + l.color);
        }
    }
}
