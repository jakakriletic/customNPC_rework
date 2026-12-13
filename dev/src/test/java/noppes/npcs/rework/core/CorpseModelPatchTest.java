package noppes.npcs.rework.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import org.junit.After;
import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Dead body: the hook call before every return of ModelBiped.setRotationAngles, on the real class bytes. */
public class CorpseModelPatchTest {
    @After
    public void clear() {
        System.clearProperty(CorpseModelPatch.PROP_PATCH);
    }

    private static byte[] bytes() throws IOException {
        InputStream in = CorpseModelPatchTest.class.getResourceAsStream("/net/minecraft/client/model/ModelBiped.class");
        assertNotNull(in);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) { out.write(buf, 0, n); }
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    private static MethodNode method(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        for (MethodNode m : node.methods) {
            if (CorpseModelPatch.TARGET_DESC.equals(m.desc) && "setRotationAngles".equals(m.name)) { return m; }
        }
        return null;
    }

    @Test
    public void callsTheHookBeforeEveryReturn() throws IOException {
        byte[] original = bytes();
        MethodNode before = method(original);
        int returns = 0;
        for (AbstractInsnNode n : before.instructions.toArray()) { if (n.getOpcode() == Opcodes.RETURN) { ++returns; } }
        assertTrue(returns >= 1);
        byte[] patched = CorpseModelPatch.apply(original);
        assertTrue(CorpseModelPatch.patched());
        MethodNode after = method(patched);
        assertEquals(before.instructions.size() + 3 * returns, after.instructions.size());
        int calls = 0;
        AbstractInsnNode[] ins = after.instructions.toArray();
        for (int i = 0; i < ins.length; ++i) {
            if (ins[i] instanceof MethodInsnNode && CorpseModelPatch.HOOK_OWNER.equals(((MethodInsnNode) ins[i]).owner)) {
                ++calls;
                MethodInsnNode m = (MethodInsnNode) ins[i];
                assertEquals(Opcodes.INVOKESTATIC, m.getOpcode());
                assertEquals(CorpseModelPatch.HOOK_DESC, m.desc);
                assertEquals(Opcodes.RETURN, ins[i + 1].getOpcode());
                assertEquals(0, ((VarInsnNode) ins[i - 2]).var);
                assertEquals(7, ((VarInsnNode) ins[i - 1]).var);
            }
        }
        assertEquals(returns, calls);
        // the hook exists with exactly this signature
        boolean found = false;
        for (java.lang.reflect.Method m : noppes.npcs.rework.corpse.client.CorpseModelHook.class.getMethods()) {
            if (m.getName().equals(CorpseModelPatch.HOOK_NAME) && m.getParameterCount() == 2
                    && m.getParameterTypes()[0] == net.minecraft.client.model.ModelBiped.class) { found = true; }
        }
        assertTrue(found);
    }

    @Test
    public void otherBytesStayUnchanged() {
        byte[] junk = {1, 2, 3};
        assertSame(junk, CorpseModelPatch.apply(junk));
        assertEquals("0", System.getProperty(CorpseModelPatch.PROP_PATCH));
    }
}
