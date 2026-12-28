package noppes.npcs.rework.core;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * M41: the staffs of Varied Commodities hand their use over to {@code noppes.npcs.rework.staffs.Staffs}. The file of the mod stays as it was released; four
 * methods get another body while the class loads. Anything unexpected returns the original bytes, never half of the change.
 * The owner wants the elemental staffs to be plain staffs. Their magic comes from a mod of its own (Advantura Magic), which asks one method whether a stack is
 * such a staff, for casting, for the picture on the screen, for the keys and for the text; here that method says no, and the book of that magic has no recipe.
 */
public final class StaffPatch {
    public static final String TARGET_CLASS = "noppes.vc.items.ItemStaff";
    public static final String MAGIC_CLASS = "si.advantura.magic.Magic";
    public static final String PROP_PATCH = "rwcore.staffs";
    static final String HOOK = "noppes/npcs/rework/staffs/Staffs";

    private static final String STACK = "Lnet/minecraft/item/ItemStack;", WORLD = "Lnet/minecraft/world/World;", LIVING = "Lnet/minecraft/entity/EntityLivingBase;",
            PLAYER = "Lnet/minecraft/entity/player/EntityPlayer;", HAND = "Lnet/minecraft/util/EnumHand;", RESULT = "Lnet/minecraft/util/ActionResult;", ACTION = "Lnet/minecraft/item/EnumAction;";
    /** SRG name, MCP name, descriptor, name of the hook. */
    private static final String[][] METHODS = {
            {"func_77659_a", "onItemRightClick", "(" + WORLD + PLAYER + HAND + ")" + RESULT, "click"},
            {"onUsingTick", "onUsingTick", "(" + STACK + LIVING + "I)V", "using"},
            {"func_77615_a", "onPlayerStoppedUsing", "(" + STACK + WORLD + LIVING + "I)V", "stopped"},
            {"func_77661_b", "getItemUseAction", "(" + STACK + ")" + ACTION, "action"}};
    private static final Logger LOG = LogManager.getLogger("customnpcs-rework-core");

    private StaffPatch() { }

    public static byte[] apply(byte[] basicClass) {
        try {
            ClassNode node = new ClassNode();
            new ClassReader(basicClass).accept(node, 0);
            int done = 0;
            for (String[] want : METHODS) {
                for (MethodNode m : node.methods) {
                    if (!m.desc.equals(want[2]) || !m.name.equals(want[0]) && !m.name.equals(want[1]) || (m.access & (Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT)) != 0) { continue; }
                    InsnList body = new InsnList();
                    int slot = 1;
                    for (org.objectweb.asm.Type t : org.objectweb.asm.Type.getArgumentTypes(m.desc)) { body.add(new VarInsnNode(t.getOpcode(Opcodes.ILOAD), slot)); slot += t.getSize(); }
                    body.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, want[3], m.desc, false));
                    body.add(new InsnNode(org.objectweb.asm.Type.getReturnType(m.desc).getOpcode(Opcodes.IRETURN)));
                    m.instructions.clear();
                    m.instructions.add(body);
                    m.tryCatchBlocks.clear();
                    m.localVariables = null;
                    done++;
                }
            }
            if (done != METHODS.length) { return fail(basicClass, done + " of " + METHODS.length + " methods"); }
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            System.setProperty(PROP_PATCH, "1");
            LOG.info(RwCoreMod.MARKER + " " + TARGET_CLASS + " patched (staffs)");
            return writer.toByteArray();
        } catch (Throwable t) {
            return fail(basicClass, "exception " + t);
        }
    }

    /** Advantura Magic finds no elemental staff any more. */
    public static byte[] quiet(byte[] basicClass) {
        try {
            ClassNode node = new ClassNode();
            new ClassReader(basicClass).accept(node, 0);
            int done = 0;
            for (MethodNode m : node.methods) {
                boolean asked = m.name.equals("staff") && m.desc.equals("(" + STACK + ")Z"), recipes = m.name.equals("recipes") && m.desc.endsWith(")V");
                if (!asked && !recipes || (m.access & Opcodes.ACC_STATIC) == 0) { continue; }
                m.instructions.clear();
                if (asked) { m.instructions.add(new InsnNode(Opcodes.ICONST_0)); done++; }
                m.instructions.add(new InsnNode(asked ? Opcodes.IRETURN : Opcodes.RETURN));
                m.tryCatchBlocks.clear();
                m.localVariables = null;
            }
            if (done != 1) { LOG.error(RwCoreMod.MARKER + " " + MAGIC_CLASS + " NOT patched; the elemental staffs keep its magic"); return basicClass; }
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            LOG.info(RwCoreMod.MARKER + " " + MAGIC_CLASS + " patched (elemental staffs are plain)");
            return writer.toByteArray();
        } catch (Throwable t) {
            LOG.error(RwCoreMod.MARKER + " " + MAGIC_CLASS + " NOT patched (exception " + t + ")");
            return basicClass;
        }
    }

    private static byte[] fail(byte[] basicClass, String why) {
        System.setProperty(PROP_PATCH, "0");
        LOG.error(RwCoreMod.MARKER + " " + TARGET_CLASS + " NOT patched (" + why + "); it stays original");
        return basicClass;
    }
}
