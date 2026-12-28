package noppes.npcs.rework.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;

import org.junit.After;
import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** M41: the four methods of the staff call ours, everything else stays; a staff of another shape stays whole. The class of the mod is not ours to ship, so it is rebuilt here by its signatures. */
public class StaffPatchTest {
    private static final String W = "Lnet/minecraft/world/World;", S = "Lnet/minecraft/item/ItemStack;", L = "Lnet/minecraft/entity/EntityLivingBase;";
    private static final String[][] SHAPE = {{"func_77659_a", "(" + W + "Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;)Lnet/minecraft/util/ActionResult;", "click"},
        {"onUsingTick", "(" + S + L + "I)V", "using"}, {"func_77615_a", "(" + S + W + L + "I)V", "stopped"}, {"func_77661_b", "(" + S + ")Lnet/minecraft/item/EnumAction;", "action"}};

    @After public void clear() { System.clearProperty(StaffPatch.PROP_PATCH); }

    private static byte[] staff(int methods) {
        ClassWriter w = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        w.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "noppes/vc/items/ItemStaff", null, "net/minecraft/item/Item", null);
        for (int i = 0; i < methods; i++) { body(w, SHAPE[i][0], SHAPE[i][1]); }
        body(w, "func_77619_b", "()I");
        w.visitEnd();
        return w.toByteArray();
    }
    private static void body(ClassWriter w, String name, String desc) {
        org.objectweb.asm.MethodVisitor m = w.visitMethod(Opcodes.ACC_PUBLIC, name, desc, null, null);
        m.visitCode();
        if (desc.endsWith("V")) { m.visitInsn(Opcodes.RETURN); } else if (desc.endsWith("I")) { m.visitIntInsn(Opcodes.BIPUSH, 15); m.visitInsn(Opcodes.IRETURN); } else { m.visitInsn(Opcodes.ACONST_NULL); m.visitInsn(Opcodes.ARETURN); }
        m.visitMaxs(0, 0);
        m.visitEnd();
    }

    @Test public void theFourMethodsCallOurs() {
        byte[] was = staff(4), is = StaffPatch.apply(was);
        assertNotSame(was, is);
        assertEquals("1", System.getProperty(StaffPatch.PROP_PATCH));
        ClassNode n = new ClassNode();
        new ClassReader(is).accept(n, 0);
        int calls = 0;
        for (MethodNode m : n.methods) {
            for (AbstractInsnNode i : m.instructions.toArray()) {
                if (!(i instanceof MethodInsnNode)) { continue; }
                MethodInsnNode c = (MethodInsnNode) i;
                for (String[] s : SHAPE) { if (s[0].equals(m.name)) { assertEquals(StaffPatch.HOOK, c.owner); assertEquals(s[2], c.name); assertEquals(m.desc, c.desc); calls++; } }
            }
            if (m.name.equals("func_77619_b")) { assertEquals(2, m.instructions.size()); }
        }
        assertEquals(4, calls);
    }

    @Test public void advanturaMagicFindsNoElementalStaff() throws Exception {
        ClassWriter w = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        w.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "si/advantura/magic/Magic", null, "java/lang/Object", null);
        org.objectweb.asm.MethodVisitor m = w.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "staff", "(" + S + ")Z", null, null);
        m.visitCode(); m.visitInsn(Opcodes.ICONST_1); m.visitInsn(Opcodes.IRETURN); m.visitMaxs(0, 0); m.visitEnd();
        w.visitEnd();
        byte[] was = w.toByteArray(), is = StaffPatch.quiet(was);
        assertNotSame(was, is);
        ClassNode n = new ClassNode();
        new ClassReader(is).accept(n, 0);
        assertEquals(1, n.methods.size());
        assertEquals(Opcodes.ICONST_0, n.methods.get(0).instructions.getFirst().getOpcode());
        assertEquals(Opcodes.IRETURN, n.methods.get(0).instructions.getLast().getOpcode());
        byte[] other = staff(1);
        assertSame(other, StaffPatch.quiet(other));
    }

    @Test public void anotherShapeStaysAsItWas() {
        byte[] was = staff(3);
        assertSame(was, StaffPatch.apply(was));
        assertEquals("0", System.getProperty(StaffPatch.PROP_PATCH));
    }
}
