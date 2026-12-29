package noppes.npcs.rework.core;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.util.ArrayList;
import java.util.List;

/**
 * Dead body (13. 12. 2026, owner): client patch of {@code net.minecraft.client.model.ModelBiped}. Before every
 * {@code return} of {@code setRotationAngles(FFFFFF Entity)} it calls
 * {@code CorpseModelHook.limbs(this, entity)}, which poses head and limbs of a corpse stand-in and returns at
 * once for anything else. So the NPC body and every biped armour model (vanilla or modded, all of which call
 * ModelBiped.setRotationAngles) lie in the same pose. The call is stack neutral (two loads, a void static
 * call); max stack is recomputed, and {@link #keepEntity} corrects the stack map. Without the method or a return the original bytes are kept and
 * bodies lie with their limbs as standing. Result in the system property {@value #PROP_PATCH}.
 */
public final class CorpseModelPatch {
    public static final String TARGET_CLASS = "net.minecraft.client.model.ModelBiped";
    public static final String PROP_PATCH = "rwcore.patch.corpse";
    static final String TARGET_DESC = "(FFFFFFLnet/minecraft/entity/Entity;)V";
    static final String[] TARGET_METHOD = {"setRotationAngles", "func_78087_a"};
    static final String HOOK_OWNER = "noppes/npcs/rework/corpse/client/CorpseModelHook";
    static final String HOOK_NAME = "limbs";
    static final String HOOK_DESC = "(Lnet/minecraft/client/model/ModelBiped;Lnet/minecraft/entity/Entity;)V";
    private static final int ENTITY_SLOT = 7;
    private static final String ENTITY = "net/minecraft/entity/Entity";
    private static final Logger LOG = LogManager.getLogger("customnpcs-rework-core");

    private CorpseModelPatch() {
    }

    /** @return the patched class or the very same array when the method or a return is missing */
    public static byte[] apply(byte[] basicClass) {
        try {
            ClassNode node = new ClassNode();
            new ClassReader(basicClass).accept(node, ClassReader.EXPAND_FRAMES);
            MethodNode target = null;
            for (MethodNode m : node.methods) {
                if (TARGET_DESC.equals(m.desc) && (TARGET_METHOD[0].equals(m.name) || TARGET_METHOD[1].equals(m.name))) {
                    if (target != null) {
                        return fail(basicClass, "setRotationAngles ni enolicna");
                    }
                    target = m;
                }
            }
            if (target == null) {
                return fail(basicClass, "metode setRotationAngles" + TARGET_DESC + " ni");
            }
            if ((target.access & (Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT)) != 0) {
                return fail(basicClass, "setRotationAngles ni metoda primerka");
            }
            if (!keepEntity(target)) {
                return fail(basicClass, "mesto parametra entity je prepisano");
            }
            int returns = 0;
            for (AbstractInsnNode n = target.instructions.getFirst(); n != null; n = n.getNext()) {
                if (n.getOpcode() == Opcodes.RETURN) {
                    InsnList call = new InsnList();
                    call.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    call.add(new VarInsnNode(Opcodes.ALOAD, ENTITY_SLOT));
                    call.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK_OWNER, HOOK_NAME, HOOK_DESC, false));
                    target.instructions.insertBefore(n, call);
                    ++returns;
                }
            }
            if (returns == 0) {
                return fail(basicClass, "setRotationAngles brez return");
            }
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            System.setProperty(PROP_PATCH, "1");
            LOG.info(RwCoreMod.MARKER + " poseg v " + TARGET_CLASS + "." + target.name + " uspel (poza trupel, "
                    + returns + "x)");
            return writer.toByteArray();
        } catch (Throwable t) {
            return fail(basicClass, "izjema: " + t);
        }
    }

    /**
     * The stack map of the original game drops a parameter after its last use, so at the return the entity in
     * slot 7 counts as gone, and loading it there is a VerifyError that stops the game while it starts. Nothing
     * ever writes to the slot, so the entity is still in it: declare it in every frame.
     *
     * @return false, with nothing changed, when something does write to the slot
     */
    private static boolean keepEntity(MethodNode method) {
        for (AbstractInsnNode n = method.instructions.getFirst(); n != null; n = n.getNext()) {
            int op = n.getOpcode();
            if (n instanceof IincInsnNode && ((IincInsnNode) n).var == ENTITY_SLOT) {
                return false;
            }
            if (op >= Opcodes.ISTORE && op <= Opcodes.ASTORE) {
                int var = ((VarInsnNode) n).var;
                if (var == ENTITY_SLOT || var == ENTITY_SLOT - 1 && (op == Opcodes.LSTORE || op == Opcodes.DSTORE)) {
                    return false;
                }
            }
        }
        for (AbstractInsnNode n = method.instructions.getFirst(); n != null; n = n.getNext()) {
            if (!(n instanceof FrameNode)) {
                continue;
            }
            FrameNode frame = (FrameNode) n;
            List<Object> locals = new ArrayList<Object>();
            int slot = 0;
            for (Object local : frame.local) {
                locals.add(slot == ENTITY_SLOT ? ENTITY : local);
                slot += local == Opcodes.LONG || local == Opcodes.DOUBLE ? 2 : 1;
            }
            for (; slot <= ENTITY_SLOT; ++slot) {
                locals.add(slot == ENTITY_SLOT ? ENTITY : Opcodes.TOP);
            }
            frame.local = locals;
        }
        return true;
    }

    private static byte[] fail(byte[] basicClass, String why) {
        System.setProperty(PROP_PATCH, "0");
        LOG.error(RwCoreMod.MARKER + " poseg v " + TARGET_CLASS + " NI uspel (" + why
                + "); trupla lezijo z udi kot stoje");
        return basicClass;
    }

    public static boolean patched() {
        return "1".equals(System.getProperty(PROP_PATCH));
    }
}
