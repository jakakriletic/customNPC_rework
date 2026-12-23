package noppes.npcs.rework.core;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * M17: two single calls of vanilla render code are redirected.
 *
 * <ul>
 * <li>RenderManager.renderEntityStatic: the light level goes through {@code NpcScene.light(unit, x, y, entity)},
 * which passes it on to GL at once unless the entity is an NPC the scene collects.</li>
 * <li>LayerArmorBase.getArmorResource: String.format goes through {@code ArmorPaths.format}, which remembers.</li>
 * </ul>
 *
 * Each replaces a call by one with the same result. A class without the expected call stays untouched, and
 * nothing else depends on it.
 */
public final class RenderCallsPatch {
    static final String MANAGER = "net.minecraft.client.renderer.entity.RenderManager";
    static final String ARMOR = "net.minecraft.client.renderer.entity.layers.LayerArmorBase";
    static final String SCENE = "noppes/npcs/rework/render/scene/NpcScene";
    static final String PATHS = "noppes/npcs/rework/render/ArmorPaths";
    private static final Logger LOG = LogManager.getLogger("customnpcs-rework-core");

    private RenderCallsPatch() {
    }

    public static byte[] apply(String name, byte[] basicClass) {
        try {
            ClassNode node = new ClassNode();
            new ClassReader(basicClass).accept(node, 0);
            boolean manager = MANAGER.equals(name);
            int done = 0;
            for (MethodNode m : node.methods) {
                boolean target = manager
                        ? ("renderEntityStatic".equals(m.name) || "func_188388_a".equals(m.name)) && "(Lnet/minecraft/entity/Entity;FZ)V".equals(m.desc)
                        // The Forge method in use; the two private vanilla ones are left alone.
                        : "getArmorResource".equals(m.name) && m.desc.startsWith("(Lnet/minecraft/entity/Entity;");
                if (!target) {
                    continue;
                }
                for (AbstractInsnNode i : m.instructions.toArray()) {
                    if (!(i instanceof MethodInsnNode) || i.getOpcode() != Opcodes.INVOKESTATIC) {
                        continue;
                    }
                    MethodInsnNode c = (MethodInsnNode) i;
                    if (manager && "net/minecraft/client/renderer/OpenGlHelper".equals(c.owner) && "(IFF)V".equals(c.desc)) {
                        m.instructions.insertBefore(c, new VarInsnNode(Opcodes.ALOAD, 1));
                        c.owner = SCENE;
                        c.name = "light";
                        c.desc = "(IFFLnet/minecraft/entity/Entity;)V";
                        ++done;
                    } else if (!manager && "java/lang/String".equals(c.owner) && "format".equals(c.name)
                            && "(Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/String;".equals(c.desc)) {
                        c.owner = PATHS;
                        ++done;
                    }
                }
            }
            if (done != (manager ? 1 : 2)) {
                LOG.warn(RwCoreMod.MARKER + " poseg v " + name + ": klicev " + done + "; razred ostane originalen");
                return basicClass;
            }
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            byte[] out = writer.toByteArray();
            LOG.info(RwCoreMod.MARKER + " poseg v " + name + " uspel (" + done + " klicev)");
            return out;
        } catch (Throwable t) {
            LOG.warn(RwCoreMod.MARKER + " poseg v " + name + " NI uspel: " + t);
            return basicClass;
        }
    }
}
