package si.ladja.xaerofleet.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Lets Xaero's world map show the model view (see {@code si.ladja.xaerofleet.diorama}). In {@code GuiMap}: the block
 * under the cursor, the chunk highlight, the model's own pictures between Xaero's map and what lies on it, and the
 * places of the player's arrow and footprints; in the map elements: the places of waypoints and players. Each hook
 * gives Xaero's own value while the flat map shows. A class where not everything is found stays as it is.
 */
public final class DioramaTransformer implements IClassTransformer {
    private static final String GUI = "xaero/map/gui/GuiMap", HOOKS = "si/ladja/xaerofleet/diorama/DioramaHooks";
    /** Xaero 1.39 moved the drawing code of the map elements from the first class to the second. */
    private static final String READER = "xaero/map/element/MapElementReader", BASE_READER = "xaero/map/element/render/ElementReader";
    private static final String PLAYERS = "xaero/map/radar/tracker/PlayerTrackerMapElementRenderer";
    private static final String HIGHLIGHT = "(IIIIIIFFFFFFFF)V", RENDER_Z = "(Ljava/lang/Object;Ljava/lang/Object;F)D";

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null) return null;
        boolean gui = "xaero.map.gui.GuiMap".equals(transformedName);
        if (!gui && !"xaero.map.element.MapElementReader".equals(transformedName)
                && !"xaero.map.element.render.ElementReader".equals(transformedName)
                && !"xaero.map.element.MapElementRenderHandler".equals(transformedName)) return bytes;
        try {
            ClassNode node = new ClassNode();
            new ClassReader(bytes).accept(node, 0);
            int done = gui ? gui(node) : elements(node);
            if (done == 0) {
                System.out.println("[xaerofleetcommand] model map: " + transformedName + " is not as expected, left alone");
                return bytes;
            }
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            System.out.println("[xaerofleetcommand] model map: " + done + " hooks in " + transformedName);
            return writer.toByteArray();
        } catch (RuntimeException e) {
            System.out.println("[xaerofleetcommand] model map patch skipped: " + e);
            return bytes;
        }
    }

    private static int gui(ClassNode node) {
        int pick = 0, highlight = 0, places = 0, draw = 0;
        for (MethodNode m : node.methods) {
            if (m.desc.equals("(DDFD)V") && (m.name.equals("drawArrowOnMap") || m.name.equals("drawDotOnMap"))) {
                InsnList l = new InsnList();
                l.add(new VarInsnNode(Opcodes.DLOAD, 1));
                l.add(new VarInsnNode(Opcodes.DLOAD, 3));
                l.add(new VarInsnNode(Opcodes.ALOAD, 0));
                l.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, m.name.equals("drawDotOnMap") ? "dotZ" : "arrowZ", "(DDL" + GUI + ";)D", false));
                l.add(new VarInsnNode(Opcodes.DSTORE, 3));
                m.instructions.insert(l);
                places++;
                continue;
            }
            for (AbstractInsnNode i : m.instructions.toArray()) {
                if (i instanceof MethodInsnNode && ((MethodInsnNode) i).name.equals("renderDynamicHighlight") && ((MethodInsnNode) i).desc.equals(HIGHLIGHT)) {
                    ((MethodInsnNode) i).owner = HOOKS;
                    ((MethodInsnNode) i).name = "highlight";
                    highlight++;
                } else if (i instanceof MethodInsnNode && ((MethodInsnNode) i).name.equals("update") && ((MethodInsnNode) i).owner.equals(PLAYERS)) {
                    // The last thing before Xaero draws waypoints and players on its map.
                    InsnList l = new InsnList();
                    l.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    l.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "draw", "(L" + GUI + ";)V", false));
                    m.instructions.insert(i, l);
                    draw++;
                } else if (i.getOpcode() == Opcodes.PUTFIELD && ((FieldInsnNode) i).name.equals("mouseBlockPosZ") && fromCast(i)) {
                    InsnList l = new InsnList();
                    l.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    l.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "pickZ", "(IL" + GUI + ";)I", false));
                    m.instructions.insertBefore(i, l);
                    pick++;
                }
            }
        }
        return pick == 1 && highlight > 0 && places == 2 && draw == 1 ? pick + highlight + places + draw : 0;
    }

    /** The cursor's block is a cast {@code Math.floor}; Xaero then rounds the field to whole map pixels, which stays. */
    private static boolean fromCast(AbstractInsnNode put) {
        AbstractInsnNode i = put.getPrevious();
        while (i != null && i.getOpcode() < 0) i = i.getPrevious();
        return i != null && i.getOpcode() == Opcodes.D2I;
    }

    private static int elements(ClassNode node) {
        int done = 0;
        for (MethodNode m : node.methods) for (AbstractInsnNode i : m.instructions.toArray()) {
            if (!(i instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) i;
            if (call.getOpcode() != Opcodes.INVOKEVIRTUAL || !(call.owner.equals(READER) || call.owner.equals(BASE_READER)) || !call.name.equals("getRenderZ") || !call.desc.equals(RENDER_Z)) continue;
            m.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "renderZ", "(Ljava/lang/Object;" + RENDER_Z.substring(1), false));
            done++;
        }
        return done;
    }
}
