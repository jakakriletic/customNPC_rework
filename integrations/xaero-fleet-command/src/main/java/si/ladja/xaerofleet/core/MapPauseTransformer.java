package si.ladja.xaerofleet.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Adds {@code doesGuiPauseGame()} to {@code xaero.map.gui.GuiMap} (which inherits GuiScreen's {@code true}),
 * returning {@code MapPause.pauses()}. A GuiMap that already declares the method (a future Xaero) is left alone.
 * Any failure leaves the class unchanged: the map then pauses as before.
 */
public final class MapPauseTransformer implements IClassTransformer {
    private static final String TARGET = "xaero.map.gui.GuiMap";
    private static final String HOOK = "si/ladja/xaerofleet/client/MapPause";

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || !TARGET.equals(transformedName)) return bytes;
        try {
            String method = FleetCorePlugin.obfuscated ? "func_73868_f" : "doesGuiPauseGame";
            ClassNode node = new ClassNode();
            new ClassReader(bytes).accept(node, 0);
            for (MethodNode m : node.methods) {
                if ((m.name.equals("doesGuiPauseGame") || m.name.equals("func_73868_f")) && m.desc.equals("()Z")) return bytes;
            }
            MethodNode m = new MethodNode(Opcodes.ACC_PUBLIC, method, "()Z", null, null);
            m.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "pauses", "()Z", false));
            m.instructions.add(new InsnNode(Opcodes.IRETURN));
            m.maxStack = 1;
            m.maxLocals = 1;
            node.methods.add(m);
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            System.out.println("[xaerofleetcommand] world map no longer pauses the game (" + method + ")");
            return writer.toByteArray();
        } catch (RuntimeException e) {
            System.out.println("[xaerofleetcommand] map pause patch skipped: " + e);
            return bytes;
        }
    }
}
