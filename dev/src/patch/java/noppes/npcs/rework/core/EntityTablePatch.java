package noppes.npcs.rework.core;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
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

/** M18: {@link EntityTable} in {@code EntityDataManager}. Anything unexpected returns the original bytes. */
public final class EntityTablePatch {
    public static final String TARGET_CLASS = "net.minecraft.network.datasync.EntityDataManager";
    public static final String PROP_PATCH = "rwcore.table";

    static final String FIELD = "rwTable";
    private static final String OWNER = "net/minecraft/network/datasync/EntityDataManager";
    private static final String ENTRY = OWNER + "$DataEntry";
    private static final String ENTRY_DESC = "L" + ENTRY + ";";
    private static final String TABLE_DESC = "[" + ENTRY_DESC;
    private static final String KEY_DESC = "Lnet/minecraft/network/datasync/DataParameter;";
    private static final String GET_DESC = "(" + KEY_DESC + ")" + ENTRY_DESC;
    private static final String SET_DESC = "(" + KEY_DESC + "Ljava/lang/Object;)V";
    private static final String GATE = "noppes/npcs/rework/core/EntityTable";

    private static final Logger LOG = LogManager.getLogger("customnpcs-rework-core");

    private EntityTablePatch() {
    }

    public static byte[] apply(byte[] basicClass) {
        try {
            ClassNode node = new ClassNode();
            new ClassReader(basicClass).accept(node, 0);
            MethodNode get = null, set = null;
            for (MethodNode m : node.methods) {
                if ((m.access & Opcodes.ACC_STATIC) != 0) {
                    continue;
                }
                if (GET_DESC.equals(m.desc)) {
                    if (get != null) {
                        return fail(basicClass, "two getEntry");
                    }
                    get = m;
                } else if (SET_DESC.equals(m.desc) && (m.name.equals("setEntry") || m.name.equals("func_187222_c"))) {
                    set = m;
                }
            }
            if (get == null || set == null) {
                return fail(basicClass, "getEntry or setEntry missing");
            }

            // setEntry: after the only Map.put (and its POP), while the write lock is held.
            AbstractInsnNode put = null;
            int entryVar = -1;
            for (AbstractInsnNode i : set.instructions.toArray()) {
                if (i.getOpcode() == Opcodes.INVOKEINTERFACE && ((MethodInsnNode) i).name.equals("put")
                        && ((MethodInsnNode) i).owner.equals("java/util/Map")) {
                    if (put != null) {
                        return fail(basicClass, "two Map.put in setEntry");
                    }
                    put = i;
                } else if (i.getOpcode() == Opcodes.INVOKESPECIAL && ((MethodInsnNode) i).owner.equals(ENTRY)
                        && i.getNext().getOpcode() == Opcodes.ASTORE) {
                    entryVar = ((VarInsnNode) i.getNext()).var;
                }
            }
            if (put == null || entryVar < 0 || put.getNext().getOpcode() != Opcodes.POP) {
                return fail(basicClass, "setEntry has another shape");
            }
            InsnList store = new InsnList();
            store.add(new VarInsnNode(Opcodes.ALOAD, 0));
            store.add(new VarInsnNode(Opcodes.ALOAD, 0));
            store.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, FIELD, TABLE_DESC));
            store.add(new VarInsnNode(Opcodes.ALOAD, 1));
            store.add(new VarInsnNode(Opcodes.ALOAD, entryVar));
            store.add(new MethodInsnNode(Opcodes.INVOKESTATIC, GATE, "put",
                    "(" + TABLE_DESC + KEY_DESC + ENTRY_DESC + ")" + TABLE_DESC, false));
            store.add(new FieldInsnNode(Opcodes.PUTFIELD, OWNER, FIELD, TABLE_DESC));
            set.instructions.insert(put.getNext(), store);

            // getEntry: compare before the original return, look into the array first.
            AbstractInsnNode ret = null;
            for (AbstractInsnNode i : get.instructions.toArray()) {
                if (i.getOpcode() == Opcodes.ARETURN) {
                    if (ret != null) {
                        return fail(basicClass, "two returns in getEntry");
                    }
                    ret = i;
                }
            }
            if (ret == null) {
                return fail(basicClass, "no return in getEntry");
            }
            InsnList compare = new InsnList();
            compare.add(new VarInsnNode(Opcodes.ALOAD, 0));
            compare.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, FIELD, TABLE_DESC));
            compare.add(new VarInsnNode(Opcodes.ALOAD, 1));
            compare.add(new MethodInsnNode(Opcodes.INVOKESTATIC, GATE, "check",
                    "(" + ENTRY_DESC + TABLE_DESC + KEY_DESC + ")" + ENTRY_DESC, false));
            get.instructions.insertBefore(ret, compare);
            InsnList head = new InsnList();
            LabelNode original = new LabelNode();
            head.add(new VarInsnNode(Opcodes.ALOAD, 0));
            head.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, FIELD, TABLE_DESC));
            head.add(new VarInsnNode(Opcodes.ALOAD, 1));
            head.add(new MethodInsnNode(Opcodes.INVOKESTATIC, GATE, "find",
                    "(" + TABLE_DESC + KEY_DESC + ")" + ENTRY_DESC, false));
            head.add(new InsnNode(Opcodes.DUP));
            head.add(new JumpInsnNode(Opcodes.IFNULL, original));
            head.add(new InsnNode(Opcodes.ARETURN));
            head.add(original);
            head.add(new FrameNode(Opcodes.F_SAME1, 0, null, 1, new Object[] { ENTRY }));
            head.add(new InsnNode(Opcodes.POP));
            get.instructions.insert(head);

            node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_VOLATILE | Opcodes.ACC_SYNTHETIC, FIELD,
                    TABLE_DESC, null, null));
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            System.setProperty(PROP_PATCH, "1");
            LOG.info(RwCoreMod.MARKER + " " + TARGET_CLASS + " patched (EntityTable)");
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

    public static boolean patched() {
        return "1".equals(System.getProperty(PROP_PATCH));
    }
}
