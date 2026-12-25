package noppes.npcs.rework.core;

import static org.junit.Assert.*;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import net.minecraft.launchwrapper.IClassTransformer;
import org.junit.After;
import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;

/** M18: the engine patches on the real classes, loaded and run ({@link FastLookupsInside}). */
public class FastLookupsPatchTest {
    private static final String[] TARGETS = { EntityTablePatch.TARGET_CLASS, CrowdPatch.LIST, CrowdPatch.ENTITY, CrowdPatch.CHUNK,
            BlockReadsPatch.WORLD, BlockReadsPatch.CHUNKS, BlockReadsPatch.BLOCKS, ItemCapsPatch.TARGET_CLASS };

    @After public void clean() {
        System.clearProperty(EntityTablePatch.PROP_PATCH);
        System.clearProperty(ItemCapsPatch.PROP_PATCH);
        for (String t : TARGETS) {
            System.clearProperty(CrowdPatch.PROP_PATCH + t);
            System.clearProperty(BlockReadsPatch.PROP_PATCH + t);
        }
        System.clearProperty(CollisionBoxesPatch.PROP_PATCH);
        CrowdPatch.forget();
    }

    static byte[] bytes(String name) throws IOException {
        InputStream in = FastLookupsPatchTest.class.getResourceAsStream("/" + name.replace('.', '/') + ".class");
        if (in == null) { return null; }
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0;) { out.write(buf, 0, n); }
            return out.toByteArray();
        } finally { in.close(); }
    }

    /** The game's classes once more, with the patches. */
    private static final class Patched extends ClassLoader {
        Patched() { super(FastLookupsPatchTest.class.getClassLoader()); }
        @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (getClassLoadingLock(name)) {
                Class<?> c = findLoadedClass(name);
                if (c == null && (name.startsWith("net.minecraft") || name.startsWith("noppes."))) {
                    try {
                        byte[] b = bytes(name);
                        if (b == null) { throw new ClassNotFoundException(name); }
                        b = new RwTransformer().transform(name, name, b);
                        c = defineClass(name, b, 0, b.length);
                    } catch (IOException e) { throw new ClassNotFoundException(name, e); }
                }
                return c != null ? c : super.loadClass(name, resolve);
            }
        }
    }

    private static void inside(String method) throws Throwable {
        Patched loader = new Patched();
        Thread t = Thread.currentThread();
        ClassLoader before = t.getContextClassLoader();
        t.setContextClassLoader(loader);
        try {
            loader.loadClass("noppes.npcs.rework.core.FastLookupsInside").getMethod(method).invoke(null);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        } finally { t.setContextClassLoader(before); }
    }

    @Test public void tableAnswersWithTheSameEntries() throws Throwable {
        inside("table");
        assertTrue(EntityTablePatch.patched());
    }

    @Test public void dataOfItemsComparesTheSame() throws Throwable {
        inside("items");
        assertTrue(ItemCapsPatch.patched());
    }

    @Test public void crowdFindsTheSameEntitiesInTheSameOrder() throws Throwable {
        inside("crowd");
        assertTrue(CrowdPatch.patched());
    }

    @Test public void aBoxChangedUnseenEndsTheCopies() throws Throwable {
        inside("unseen");
    }

    @Test public void blocksAndChunksAreTheSame() throws Throwable {
        inside("blocks");
        assertTrue(BlockReadsPatch.patched());
    }

    /** The same patches must fit the names of the installed game. */
    @Test public void productionNamesArePatchedToo() throws IOException {
        for (String target : TARGETS) {
            byte[] srg = production(target);
            assertNotSame(target, srg, new RwTransformer().transform(target, target, srg));
        }
        assertTrue(EntityTablePatch.patched());
        assertTrue(CrowdPatch.patched());
        assertTrue(BlockReadsPatch.patched());
    }

    /** MorePlayerModels opens every field of Entity; that alone changes nothing, a class that writes the box does. */
    @Test public void anOpenedBoxIsFollowedUntilAnotherClassWritesIt() throws IOException {
        for (boolean first : new boolean[] { false, true }) {
            CrowdPatch.forget();
            byte[] reads = user(Opcodes.GETFIELD), writes = user(Opcodes.PUTFIELD);
            if (first) {
                assertSame(writes, new RwTransformer().transform("a.Mod", "a.Mod", writes));
            }
            for (String target : new String[] { CrowdPatch.LIST, CrowdPatch.ENTITY, CrowdPatch.CHUNK }) {
                byte[] srg = production(target);
                if (target.equals(CrowdPatch.ENTITY)) {
                    ClassNode open = new ClassNode();
                    new ClassReader(srg).accept(open, 0);
                    for (FieldNode f : open.fields) { f.access = f.access & ~Opcodes.ACC_PRIVATE | Opcodes.ACC_PUBLIC; }
                    ClassWriter w = new ClassWriter(0);
                    open.accept(w);
                    srg = w.toByteArray();
                }
                assertNotSame(target, srg, new RwTransformer().transform(target, target, srg));
            }
            assertSame(reads, new RwTransformer().transform("a.Reader", "a.Reader", reads));
            assertEquals(!first, CrowdPatch.patched());
            assertSame(writes, new RwTransformer().transform("a.Mod", "a.Mod", writes));
            assertFalse(CrowdPatch.patched());
        }
        // A private box: no class outside can write it, so none is searched.
        CrowdPatch.forget();
        byte[] srg = production(CrowdPatch.ENTITY);
        new RwTransformer().transform(CrowdPatch.ENTITY, CrowdPatch.ENTITY, srg);
        new RwTransformer().transform("a.Mod", "a.Mod", user(Opcodes.PUTFIELD));
        assertTrue(CrowdPatch.patched());
    }

    /** As in the game: the transformer's own classes come through the transformer too. */
    @Test public void theTransformerLoadsItself() throws Exception {
        final IClassTransformer[] active = new IClassTransformer[1];
        ClassLoader game = new ClassLoader(FastLookupsPatchTest.class.getClassLoader()) {
            @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                synchronized (getClassLoadingLock(name)) {
                    Class<?> c = findLoadedClass(name);
                    if (c == null && name.startsWith("noppes.")) {
                        try {
                            byte[] b = bytes(name);
                            if (active[0] != null) { b = active[0].transform(name, name, b); }
                            c = defineClass(name, b, 0, b.length);
                        } catch (IOException e) { throw new ClassNotFoundException(name, e); }
                    }
                    return c != null ? c : super.loadClass(name, resolve);
                }
            }
        };
        active[0] = (IClassTransformer) game.loadClass("noppes.npcs.rework.core.RwTransformer").newInstance();
        for (String target : TARGETS) {
            byte[] srg = production(target);
            assertNotSame(target, srg, active[0].transform(target, target, srg));
        }
        active[0].transform("a.Mod", "a.Mod", user(Opcodes.PUTFIELD));
    }

    private static byte[] user(int op) {
        ClassWriter w = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        w.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "a/Mod", null, "java/lang/Object", null);
        MethodVisitor m = w.visitMethod(Opcodes.ACC_STATIC, "use", "(Lnet/minecraft/entity/Entity;)V", null, null);
        m.visitCode();
        m.visitVarInsn(Opcodes.ALOAD, 0);
        if (op == Opcodes.PUTFIELD) { m.visitInsn(Opcodes.ACONST_NULL); }
        m.visitFieldInsn(op, "net/minecraft/entity/Entity", "field_70121_D", "Lnet/minecraft/util/math/AxisAlignedBB;");
        if (op == Opcodes.GETFIELD) { m.visitInsn(Opcodes.POP); }
        m.visitInsn(Opcodes.RETURN);
        m.visitMaxs(0, 0);
        m.visitEnd();
        w.visitEnd();
        return w.toByteArray();
    }

    private static byte[] production(String target) throws IOException {
        ClassWriter w = new ClassWriter(0);
        new ClassReader(bytes(target)).accept(new ClassRemapper(w, new Remapper() {
            @Override public String mapMethodName(String owner, String name, String desc) {
                return name.equals("setEntry") ? "func_187222_c" : name.equals("getEntry") ? "func_187219_c"
                        : name.equals("setEntityBoundingBox") ? "func_174826_a"
                        : name.equals("getEntitiesWithinAABBForEntity") ? "func_177414_a"
                        : name.equals("getChunkFromChunkCoords") ? "func_72964_e"
                        : name.equals("set") && desc.startsWith("(IL") ? "func_186014_b" : name;
            }
            @Override public String mapFieldName(String owner, String name, String desc) {
                return name.equals("entityLists") ? "field_76645_j" : name.equals("boundingBox") ? "field_70121_D"
                        : name.equals("values") ? "field_181745_e" : name.equals("chunkProvider") ? "field_73020_y"
                        : name.equals("id2ChunkMap") ? "field_73244_f" : name;
            }
        }), 0);
        return w.toByteArray();
    }

    @Test public void otherShapesStayOriginal() throws IOException {
        byte[] other = bytes("net.minecraft.util.math.BlockPos");
        assertSame(other, EntityTablePatch.apply(other));
        assertFalse(EntityTablePatch.patched());
        assertSame(other, ItemCapsPatch.apply(other));
        assertFalse(ItemCapsPatch.patched());
        for (String t : new String[] { CrowdPatch.LIST, CrowdPatch.ENTITY, CrowdPatch.CHUNK }) {
            assertSame(other, CrowdPatch.apply(t, other));
        }
        assertFalse(CrowdPatch.patched());
        for (String t : new String[] { BlockReadsPatch.WORLD, BlockReadsPatch.CHUNKS, BlockReadsPatch.BLOCKS }) {
            assertSame(other, BlockReadsPatch.apply(t, other));
        }
        assertFalse(BlockReadsPatch.patched());
    }
}
