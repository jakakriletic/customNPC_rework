package noppes.npcs.rework.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import noppes.npcs.rework.render.ArmorPaths;
import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** M17: the two redirected calls of vanilla render code. */
public class RenderCallsPatchTest {
    private static byte[] bytes(String name) throws Exception {
        InputStream in = RenderCallsPatchTest.class.getResourceAsStream("/" + name.replace('.', '/') + ".class");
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

    private static int calls(byte[] b, String owner, String name) {
        ClassNode n = new ClassNode();
        new ClassReader(b).accept(n, 0);
        int c = 0;
        for (MethodNode m : n.methods) {
            for (AbstractInsnNode i : m.instructions.toArray()) {
                if (i instanceof MethodInsnNode && ((MethodInsnNode) i).owner.equals(owner) && ((MethodInsnNode) i).name.equals(name)) {
                    ++c;
                }
            }
        }
        return c;
    }

    @Test
    public void redirectsExactlyTheseCalls() throws Exception {
        byte[] manager = bytes(RenderCallsPatch.MANAGER), armor = bytes(RenderCallsPatch.ARMOR);
        byte[] manager2 = RenderCallsPatch.apply(RenderCallsPatch.MANAGER, manager), armor2 = RenderCallsPatch.apply(RenderCallsPatch.ARMOR, armor);
        assertNotSame(manager, manager2);
        assertNotSame(armor, armor2);
        String helper = "net/minecraft/client/renderer/OpenGlHelper";
        assertEquals(1, calls(manager2, RenderCallsPatch.SCENE, "light"));
        assertEquals(calls(manager, helper, "setLightmapTextureCoords") - 1, calls(manager2, helper, "setLightmapTextureCoords"));
        assertEquals(2, calls(armor2, RenderCallsPatch.PATHS, "format"));
        assertEquals(calls(armor, "java/lang/String", "format") - 2, calls(armor2, "java/lang/String", "format"));
        // A second pass finds nothing to redirect and returns the same bytes.
        assertSame(armor2, RenderCallsPatch.apply(RenderCallsPatch.ARMOR, armor2));
        assertNotNull(Class.forName("noppes.npcs.rework.render.scene.NpcScene", false, getClass().getClassLoader())
                .getMethod("light", int.class, float.class, float.class, net.minecraft.entity.Entity.class));
    }

    @Test
    public void pathsEqualStringFormat() {
        String f = "%s:textures/models/armor/%s_layer_%d%s.png";
        for (int round = 0; round < 2; ++round) {
            for (String type : new String[] {"", "_overlay"}) {
                for (int layer = 1; layer < 3; ++layer) {
                    for (String name : new String[] {"iron", "gold"}) {
                        Object[] a = {"minecraft", name, layer, type};
                        assertEquals(String.format(f, a), ArmorPaths.format(f, a));
                    }
                }
            }
        }
        assertEquals("_overlay", ArmorPaths.format("_%s", new Object[] {"overlay"}));
        assertEquals(9, ArmorPaths.built);
        assertSame(ArmorPaths.format(f, new Object[] {"a", "b", 1, ""}), ArmorPaths.format(f, new Object[] {"a", "b", 1, ""}));
    }
}
