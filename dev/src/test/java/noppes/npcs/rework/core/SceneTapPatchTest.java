package noppes.npcs.rework.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import org.junit.After;
import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** M17: the taps in the real vanilla and Forge classes (MCP names). */
public class SceneTapPatchTest {
    @After
    public void clear() {
        System.clearProperty(SceneTapPatch.PROP_PATCH);
    }

    private static byte[] bytes(String name) throws IOException {
        InputStream in = SceneTapPatchTest.class.getResourceAsStream("/" + name.replace('.', '/') + ".class");
        assertNotNull(name, in);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0;) {
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    private static ClassNode node(byte[] b) {
        ClassNode n = new ClassNode();
        new ClassReader(b).accept(n, 0);
        return n;
    }

    @Test
    public void everyListedMethodGetsExactlyOneHookAndNothingElseChanges() throws IOException {
        for (String name : SceneTapPatch.CLASSES) {
            byte[] before = bytes(name);
            byte[] after = SceneTapPatch.apply(name, before);
            ClassNode a = node(before), b = node(after);
            assertEquals(name, a.methods.size(), b.methods.size());
            int hooked = 0;
            for (int i = 0; i < a.methods.size(); ++i) {
                MethodNode m = a.methods.get(i), n = b.methods.get(i);
                int hooks = 0;
                for (AbstractInsnNode x : n.instructions.toArray()) {
                    if (x instanceof MethodInsnNode && (((MethodInsnNode) x).owner.equals(SceneTapPatch.HOOKS)
                            || ((MethodInsnNode) x).owner.equals(SceneTapPatch.ITEMS))) {
                        ++hooks;
                    }
                }
                assertTrue(name + "." + m.name, hooks <= 1);
                hooked += hooks;
                if (hooks == 0) {
                    assertEquals(name + "." + m.name, m.instructions.size(), n.instructions.size());
                } else {
                    // The original instructions follow the inserted head unchanged and in order.
                    int shift = n.instructions.size() - m.instructions.size();
                    AbstractInsnNode[] o = m.instructions.toArray(), p = n.instructions.toArray();
                    for (int k = 0; k < o.length; ++k) {
                        assertEquals(name + "." + m.name + " @" + k, o[k].getOpcode(), p[k + shift].getOpcode());
                    }
                }
            }
            assertEquals(name, SceneTapPatch.HOOKED.get(name).length, hooked);
        }
        assertTrue(SceneTapPatch.patched());
    }

    /** Deciding about a class must not touch SceneTapPatch: loading it there would be circular. */
    @Test
    public void transformerNamesTheClassesItself() throws IOException {
        for (String name : SceneTapPatch.CLASSES) {
            assertTrue(name, RwTransformer.scene(name));
        }
        assertFalse(RwTransformer.scene("net.minecraft.client.main.Main"));
        for (MethodNode m : node(bytes(RwTransformer.class.getName())).methods) {
            for (AbstractInsnNode x : m.instructions.toArray()) {
                assertFalse("field read of SceneTapPatch in " + m.name, x instanceof org.objectweb.asm.tree.FieldInsnNode
                        && ((org.objectweb.asm.tree.FieldInsnNode) x).owner.endsWith("SceneTapPatch"));
                if (x instanceof MethodInsnNode && ((MethodInsnNode) x).owner.endsWith("SceneTapPatch")) {
                    assertEquals("apply", ((MethodInsnNode) x).name);
                }
            }
        }
    }

    /** The verifier accepts the patched classes and every hook exists with the called signature. */
    @Test
    public void hooksResolve() throws Exception {
        for (String name : SceneTapPatch.CLASSES) {
            for (MethodNode m : node(SceneTapPatch.apply(name, bytes(name))).methods) {
                for (AbstractInsnNode x : m.instructions.toArray()) {
                    if (!(x instanceof MethodInsnNode) || !((MethodInsnNode) x).owner.startsWith("noppes/npcs/rework/render/scene/")) {
                        continue;
                    }
                    MethodInsnNode call = (MethodInsnNode) x;
                    boolean found = false;
                    for (Method h : Class.forName(call.owner.replace('/', '.'), false, getClass().getClassLoader()).getDeclaredMethods()) {
                        found |= h.getName().equals(call.name) && Type.getMethodDescriptor(h).equals(call.desc)
                                && Modifier.isStatic(h.getModifiers()) && Modifier.isPublic(h.getModifiers());
                    }
                    assertTrue(call.name + call.desc, found);
                }
            }
        }
    }

    @Test
    public void patchedClassesPassTheVerifier() throws Exception {
        final String name = SceneTapPatch.GSM;
        final byte[] patched = SceneTapPatch.apply(name, bytes(name));
        ClassLoader loader = new ClassLoader(getClass().getClassLoader()) {
            @Override
            protected Class<?> loadClass(String n, boolean resolve) throws ClassNotFoundException {
                if (n.equals(name)) {
                    Class<?> c = findLoadedClass(n);
                    return c != null ? c : defineClass(n, patched, 0, patched.length);
                }
                return super.loadClass(n, resolve);
            }
        };
        // Reflection over the methods links and verifies the class without running its GL code.
        Class<?> c = Class.forName(name, false, loader);
        assertSame(loader, c.getClassLoader());
        java.lang.invoke.MethodHandles.lookup().findStatic(c, "resetColor", java.lang.invoke.MethodType.methodType(void.class));
        assertTrue(c.getDeclaredMethods().length > 90);
    }

    @Test
    public void missingMethodKeepsTheBytes() {
        ClassNode n = new ClassNode();
        n.version = Opcodes.V1_8;
        n.access = Opcodes.ACC_PUBLIC;
        n.name = "rwtest/Empty";
        n.superName = "java/lang/Object";
        ClassWriter w = new ClassWriter(0);
        n.accept(w);
        byte[] b = w.toByteArray();
        assertSame(b, SceneTapPatch.apply(SceneTapPatch.GSM, b));
        assertFalse(SceneTapPatch.patched());
        assertEquals("0", System.getProperty(SceneTapPatch.PROP_PATCH));
    }
}
