package noppes.npcs.rework.core;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** M20: {@link ItemCaps} at the start of {@code CapabilityDispatcher.areCompatible}. Anything unexpected returns the original bytes. */
public final class ItemCapsPatch {
    public static final String TARGET_CLASS = "net.minecraftforge.common.capabilities.CapabilityDispatcher";
    public static final String PROP_PATCH = "rwcore.itemcaps";

    private static final String OWNER = "net/minecraftforge/common/capabilities/CapabilityDispatcher";
    private static final String WRITERS = "[Lnet/minecraftforge/common/util/INBTSerializable;", NAMES = "[Ljava/lang/String;";
    private static final Logger LOG = LogManager.getLogger("customnpcs-rework-core");

    private ItemCapsPatch() { }

    public static byte[] apply(byte[] basicClass) {
        try {
            ClassNode node = new ClassNode();
            new ClassReader(basicClass).accept(node, 0);
            int fields = 0;
            for (FieldNode f : node.fields) { if (f.name.equals("writers") && f.desc.equals(WRITERS) || f.name.equals("names") && f.desc.equals(NAMES)) { fields++; } }
            MethodNode m = null;
            for (MethodNode x : node.methods) { if (x.name.equals("areCompatible") && x.desc.equals("(L" + OWNER + ";)Z") && (x.access & Opcodes.ACC_STATIC) == 0) { m = x; } }
            if (!node.name.equals(OWNER) || fields != 2 || m == null) { return fail(basicClass, "another shape"); }
            InsnList head = new InsnList();
            LabelNode original = new LabelNode(), unknown = new LabelNode();
            head.add(new VarInsnNode(Opcodes.ALOAD, 1));
            head.add(new JumpInsnNode(Opcodes.IFNULL, original));
            for (int who = 0; who < 2; who++) {
                head.add(new VarInsnNode(Opcodes.ALOAD, who));
                head.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, "names", NAMES));
                head.add(new VarInsnNode(Opcodes.ALOAD, who));
                head.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, "writers", WRITERS));
            }
            head.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "noppes/npcs/rework/core/ItemCaps", "same", "(" + NAMES + WRITERS + NAMES + WRITERS + ")I", false));
            head.add(new InsnNode(Opcodes.DUP));
            head.add(new JumpInsnNode(Opcodes.IFLT, unknown));
            head.add(new InsnNode(Opcodes.IRETURN));
            head.add(unknown);
            head.add(new FrameNode(Opcodes.F_SAME1, 0, null, 1, new Object[] {Opcodes.INTEGER}));
            head.add(new InsnNode(Opcodes.POP));
            head.add(original);
            head.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
            m.instructions.insert(head);
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            System.setProperty(PROP_PATCH, "1");
            LOG.info(RwCoreMod.MARKER + " " + TARGET_CLASS + " patched (ItemCaps)");
            return writer.toByteArray();
        } catch (Throwable t) {
            return fail(basicClass, "exception " + t);
        }
    }

    private static byte[] fail(byte[] basicClass, String why) {
        System.setProperty(PROP_PATCH, "0");
        LOG.error(RwCoreMod.MARKER + " " + TARGET_CLASS + " NOT patched (" + why + "); it stays original");
        return basicClass;
    }

    public static boolean patched() { return "1".equals(System.getProperty(PROP_PATCH)); }
}
