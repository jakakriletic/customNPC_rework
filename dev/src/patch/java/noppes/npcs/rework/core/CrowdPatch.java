package noppes.npcs.rework.core;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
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

/**
 * M18: the three places {@link Crowd} needs in the game: the section's list ({@link SectionHolder}), the box of an
 * entity ({@link SectionMember}) and the search in a chunk. Each class stands alone; when one is not patched, the
 * search falls back to the original loop.
 */
public final class CrowdPatch {
    public static final String LIST = "net.minecraft.util.ClassInheritanceMultiMap";
    public static final String ENTITY = "net.minecraft.entity.Entity";
    public static final String CHUNK = "net.minecraft.world.chunk.Chunk";
    public static final String PROP_PATCH = "rwcore.crowd.";

    private static final String CORE = "noppes/npcs/rework/core/";
    private static final String BOXES = CORE + "SectionBoxes";
    private static final String BOXES_DESC = "L" + BOXES + ";";
    private static final String BOX_DESC = "Lnet/minecraft/util/math/AxisAlignedBB;";
    private static final String LISTS_DESC = "[Lnet/minecraft/util/ClassInheritanceMultiMap;";
    private static final String QUERY_ARGS = "Lnet/minecraft/entity/Entity;" + BOX_DESC
            + "Ljava/util/List;Lcom/google/common/base/Predicate;)";

    /** The box in the installed game. Another mod's access transformer may have opened it (MorePlayerModels does). */
    private static final byte[] BOX_FIELD = "field_70121_D".getBytes(StandardCharsets.US_ASCII);
    private static final int[] SKIP = new int[256];
    /** Nobody but {@code Entity} can write a private box. */
    private static volatile boolean closed;
    /** A class that writes an opened box past the setter; the copies cannot be kept current. */
    private static volatile String writer;

    static {
        Arrays.fill(SKIP, BOX_FIELD.length);
        for (int i = 0; i < BOX_FIELD.length - 1; ++i) {
            SKIP[BOX_FIELD[i]] = BOX_FIELD.length - 1 - i;
        }
    }

    private static final Logger LOG = LogManager.getLogger("customnpcs-rework-core");

    private CrowdPatch() {
    }

    /** Every class before it is loaded, so before any of its code runs. */
    static void watch(String name, byte[] basicClass) {
        if (closed || writer != null || ENTITY.equals(name) || !names(basicClass)) {
            return;
        }
        boolean writes = false;
        try {
            ClassNode node = new ClassNode();
            new ClassReader(basicClass).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            String box = new String(BOX_FIELD, StandardCharsets.US_ASCII);
            for (MethodNode m : node.methods) {
                for (AbstractInsnNode i : m.instructions.toArray()) {
                    writes |= i.getOpcode() == Opcodes.PUTFIELD && ((FieldInsnNode) i).name.equals(box);
                }
            }
        } catch (Throwable t) {
            writes = true;
        }
        if (writes) {
            writer = name;
            LOG.error(RwCoreMod.MARKER + " " + name + " writes the box of an entity directly; RwCrowdIndex stays original");
        }
    }

    private static boolean names(byte[] b) {
        int last = BOX_FIELD.length - 1;
        for (int at = last; at < b.length; at += SKIP[b[at] & 255]) {
            int k = 0;
            while (k <= last && b[at - k] == BOX_FIELD[last - k]) {
                ++k;
            }
            if (k > last) {
                return true;
            }
        }
        return false;
    }

    /** False: the boxes can change unseen. */
    static boolean followed() {
        return writer == null;
    }

    static void forget() {
        closed = false;
        writer = null;
    }

    public static byte[] apply(String name, byte[] basicClass) {
        String why;
        try {
            ClassNode node = new ClassNode();
            new ClassReader(basicClass).accept(node, 0);
            why = LIST.equals(name) ? list(node) : ENTITY.equals(name) ? entity(node) : chunk(node);
            if (why == null) {
                ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
                node.accept(writer);
                System.setProperty(PROP_PATCH + name, "1");
                LOG.info(RwCoreMod.MARKER + " " + name + " patched (Crowd)");
                return writer.toByteArray();
            }
        } catch (Throwable t) {
            why = "exception " + t;
        }
        System.setProperty(PROP_PATCH + name, "0");
        LOG.error(RwCoreMod.MARKER + " " + name + " NOT patched (" + why + "); it stays original");
        return basicClass;
    }

    public static boolean patched() {
        return followed() && "1".equals(System.getProperty(PROP_PATCH + LIST)) && "1".equals(System.getProperty(PROP_PATCH + ENTITY))
                && "1".equals(System.getProperty(PROP_PATCH + CHUNK));
    }

    private static String list(ClassNode c) {
        // iterator() decides which list is searched; the patch must hand out the same one.
        FieldInsnNode values = null;
        for (MethodNode m : c.methods) {
            if (m.name.equals("iterator") && m.desc.equals("()Ljava/util/Iterator;")) {
                for (AbstractInsnNode i : m.instructions.toArray()) {
                    if (i.getOpcode() == Opcodes.GETFIELD) {
                        FieldInsnNode f = (FieldInsnNode) i;
                        if (!f.desc.equals("Ljava/util/List;") || values != null && !values.name.equals(f.name)) {
                            return "iterator() reads another field";
                        }
                        values = f;
                    }
                }
            }
        }
        if (values == null) {
            return "no list in iterator()";
        }
        int hooks = 0;
        for (MethodNode m : c.methods) {
            if ((m.name.equals("add") || m.name.equals("remove")) && m.desc.equals("(Ljava/lang/Object;)Z")) {
                InsnList l = new InsnList();
                l.add(new VarInsnNode(Opcodes.ALOAD, 0));
                l.add(new FieldInsnNode(Opcodes.GETFIELD, c.name, "rwBoxes", BOXES_DESC));
                l.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BOXES, "changed", "(" + BOXES_DESC + ")V", false));
                m.instructions.insert(l);
                ++hooks;
            }
        }
        if (hooks != 2) {
            return hooks + " of add and remove";
        }
        c.interfaces.add(CORE + "SectionHolder");
        field(c, "rwBoxes", BOXES_DESC);
        getter(c, "rwValues", "Ljava/util/List;", values.name, Opcodes.ARETURN);
        getter(c, "rwBoxes", BOXES_DESC, "rwBoxes", Opcodes.ARETURN);
        MethodNode set = method(c, "rwBoxes", "(" + BOXES_DESC + ")V");
        put(set, c, "rwBoxes", BOXES_DESC, Opcodes.ALOAD, 1);
        set.instructions.add(new InsnNode(Opcodes.RETURN));
        return null;
    }

    private static String entity(ClassNode c) {
        String field = null;
        MethodNode setter = null;
        for (MethodNode m : c.methods) {
            for (AbstractInsnNode i : m.instructions.toArray()) {
                if (i.getOpcode() != Opcodes.PUTFIELD || !((FieldInsnNode) i).desc.equals(BOX_DESC) || m.name.equals("<init>")) {
                    continue;
                }
                if (setter != null || !m.desc.equals("(" + BOX_DESC + ")V")) {
                    return "the box is written in " + m.name + m.desc;
                }
                setter = m;
                field = ((FieldInsnNode) i).name;
            }
        }
        if (setter == null) {
            return "no setter of the box";
        }
        for (FieldNode f : c.fields) {
            if (f.name.equals(field)) {
                closed = (f.access & Opcodes.ACC_PRIVATE) != 0;
            }
        }
        for (AbstractInsnNode i : setter.instructions.toArray()) {
            if (i.getOpcode() == Opcodes.RETURN) {
                InsnList l = new InsnList();
                l.add(new VarInsnNode(Opcodes.ALOAD, 0));
                l.add(new VarInsnNode(Opcodes.ALOAD, 0));
                l.add(new FieldInsnNode(Opcodes.GETFIELD, c.name, "rwSection", BOXES_DESC));
                l.add(new VarInsnNode(Opcodes.ALOAD, 0));
                l.add(new FieldInsnNode(Opcodes.GETFIELD, c.name, "rwSlot", "I"));
                l.add(new VarInsnNode(Opcodes.ALOAD, 1));
                l.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BOXES, "moved",
                        "(L" + c.name + ";" + BOXES_DESC + "I" + BOX_DESC + ")V", false));
                setter.instructions.insertBefore(i, l);
            }
        }
        c.interfaces.add(CORE + "SectionMember");
        field(c, "rwSection", BOXES_DESC);
        field(c, "rwSlot", "I");
        getter(c, "rwSection", BOXES_DESC, "rwSection", Opcodes.ARETURN);
        getter(c, "rwSlot", "I", "rwSlot", Opcodes.IRETURN);
        MethodNode place = method(c, "rwPlace", "(" + BOXES_DESC + "I)V");
        put(place, c, "rwSection", BOXES_DESC, Opcodes.ALOAD, 1);
        put(place, c, "rwSlot", "I", Opcodes.ILOAD, 2);
        place.instructions.add(new InsnNode(Opcodes.RETURN));
        return null;
    }

    private static final String TYPED_ARGS = "Ljava/lang/Class;" + BOX_DESC + "Ljava/util/List;Lcom/google/common/base/Predicate;)";

    private static String chunk(ClassNode c) {
        String why = search(c, QUERY_ARGS, "query");
        if (why != null) {
            return why;
        }
        // M23. On its own: without it only the search by class stays original.
        why = search(c, TYPED_ARGS, "typed");
        if (why != null) {
            LOG.error(RwCoreMod.MARKER + " " + c.name + ": the search by class stays original (" + why + ")");
        }
        return null;
    }

    private static String search(ClassNode c, String args, String to) {
        MethodNode search = null;
        for (MethodNode m : c.methods) {
            if (m.desc.equals("(" + args + "V")) {
                if (search != null) {
                    return "two searches";
                }
                search = m;
            }
        }
        if (search == null) {
            return "no search";
        }
        FieldInsnNode lists = null;
        for (AbstractInsnNode i : search.instructions.toArray()) {
            if (i.getOpcode() == Opcodes.GETFIELD && ((FieldInsnNode) i).desc.equals(LISTS_DESC)) {
                lists = (FieldInsnNode) i;
            }
        }
        if (lists == null) {
            return "no entity lists";
        }
        InsnList l = new InsnList();
        LabelNode original = new LabelNode();
        l.add(new VarInsnNode(Opcodes.ALOAD, 0));
        l.add(new FieldInsnNode(Opcodes.GETFIELD, lists.owner, lists.name, lists.desc));
        for (int v = 1; v <= 4; ++v) {
            l.add(new VarInsnNode(Opcodes.ALOAD, v));
        }
        l.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CORE + "Crowd", to, "(" + LISTS_DESC + args + "Z", false));
        l.add(new JumpInsnNode(Opcodes.IFEQ, original));
        l.add(new InsnNode(Opcodes.RETURN));
        l.add(original);
        l.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        search.instructions.insert(l);
        return null;
    }

    private static void field(ClassNode c, String name, String desc) {
        c.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_TRANSIENT | Opcodes.ACC_SYNTHETIC, name, desc, null, null));
    }

    private static MethodNode method(ClassNode c, String name, String desc) {
        MethodNode m = new MethodNode(Opcodes.ACC_PUBLIC | Opcodes.ACC_SYNTHETIC, name, desc, null, null);
        c.methods.add(m);
        return m;
    }

    private static void getter(ClassNode c, String name, String type, String field, int ret) {
        MethodNode m = method(c, name, "()" + type);
        m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        m.instructions.add(new FieldInsnNode(Opcodes.GETFIELD, c.name, field, type));
        m.instructions.add(new InsnNode(ret));
    }

    private static void put(MethodNode m, ClassNode c, String field, String type, int load, int var) {
        m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        m.instructions.add(new VarInsnNode(load, var));
        m.instructions.add(new FieldInsnNode(Opcodes.PUTFIELD, c.name, field, type));
    }
}
