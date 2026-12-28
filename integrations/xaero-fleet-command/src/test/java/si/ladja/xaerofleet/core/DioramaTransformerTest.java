package si.ladja.xaerofleet.core;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.util.zip.ZipFile;
import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import static org.junit.Assert.*;

/** The hooks land in every Xaero version this mod is used with. */
public class DioramaTransformerTest {
    private static final String[] JARS = {"libs/XaerosWorldMap_1.34.1_Forge_1.12.jar", "libs/XaerosWorldMap_1.37.8_Forge_1.12.jar", "libs/XaerosWorldMap_1.39.12_Forge_1.12.jar"};

    private static byte[] read(String jar, String type) throws Exception {
        try (ZipFile z = new ZipFile(new File(jar)); InputStream in = z.getInputStream(z.getEntry(type.replace('.', '/') + ".class"))) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
            return out.toByteArray();
        }
    }

    private static int hooks(byte[] bytes, String name) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        int n = 0;
        for (MethodNode m : node.methods) for (AbstractInsnNode i : m.instructions.toArray()) {
            if (i instanceof MethodInsnNode && ((MethodInsnNode) i).owner.endsWith("DioramaHooks") && ((MethodInsnNode) i).name.equals(name)) n++;
        }
        return n;
    }

    @Test public void everyVersion() throws Exception {
        DioramaTransformer t = new DioramaTransformer();
        for (String jar : JARS) {
            byte[] gui = read(jar, "xaero.map.gui.GuiMap");
            byte[] out = t.transform("xaero.map.gui.GuiMap", "xaero.map.gui.GuiMap", gui);
            assertEquals(jar, 1, hooks(out, "pickZ"));
            assertEquals(jar, 2, hooks(out, "highlight"));
            assertEquals(jar, 1, hooks(out, "draw"));
            assertEquals(jar, 1, hooks(out, "arrowZ"));
            assertEquals(jar, 1, hooks(out, "dotZ"));
            String reader = jar.contains("1.39") ? "xaero.map.element.render.ElementReader" : "xaero.map.element.MapElementReader", handler = "xaero.map.element.MapElementRenderHandler";
            assertTrue(jar, hooks(t.transform(reader, reader, read(jar, reader)), "renderZ") >= 2);
            assertTrue(jar, hooks(t.transform(handler, handler, read(jar, handler)), "renderZ") >= 1);
        }
    }

    @Test public void leavesTheRestAlone() throws Exception {
        byte[] other = read(JARS[0], "xaero.map.element.MapElementRenderer");
        assertSame(other, new DioramaTransformer().transform("x", "xaero.map.element.MapElementRenderer", other));
        // A map class without the expected places is not half-patched.
        byte[] strange = read(JARS[0], "xaero.map.gui.ExportScreen");
        assertSame(strange, new DioramaTransformer().transform("x", "xaero.map.gui.GuiMap", strange));
    }
}
