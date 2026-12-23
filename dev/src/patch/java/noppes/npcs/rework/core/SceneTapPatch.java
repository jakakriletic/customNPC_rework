package noppes.npcs.rework.core;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * M17: lets the NPC scene ({@code rework.render.scene}) take over the GL calls of the original render code. At
 * the head of each listed method goes
 *
 * <pre>if (GlTap.on &amp;&amp; SceneGl.hook(same arguments)) return;</pre>
 *
 * and nothing else changes; while the flag is false (always, outside the NPC capture) the method is the original
 * plus one static read. The three display-list methods call their hook unconditionally, because a list has to be
 * recorded at the time it is compiled. A class is patched completely or not at all, and the scene only works
 * when every class was: the system property {@value #PROP_PATCH} becomes "1" with the last of them.
 */
public final class SceneTapPatch {
    public static final String PROP_PATCH = "rwcore.patch.scene";
    static final String HOOKS = "noppes/npcs/rework/render/scene/SceneGl";
    static final String ITEMS = "noppes/npcs/rework/render/scene/SceneItems";
    static final String TAP = "noppes/npcs/rework/render/scene/GlTap";
    private static final Logger LOG = LogManager.getLogger("customnpcs-rework-core");

    static final String GSM = "net.minecraft.client.renderer.GlStateManager";
    static final String UPLOADER = "net.minecraft.client.renderer.WorldVertexBufferUploader";
    static final String HELPER = "net.minecraft.client.renderer.OpenGlHelper";
    static final String ITEM = "net.minecraft.client.renderer.RenderItem";
    static final String FORGE = "net.minecraftforge.client.ForgeHooksClient";
    static final String[] CLASSES = {GSM, UPLOADER, HELPER, ITEM, FORGE};

    /** Class to its entries: MCP name, SRG name, descriptor, hook ("!x" = unsupported call x, "*" = without the flag). */
    static final Map<String, String[][]> HOOKED = new HashMap<String, String[][]>();

    static {
        String buf = "Ljava/nio/FloatBuffer;";
        String ints = "Ljava/nio/IntBuffer;";
        String gen = "Lnet/minecraft/client/renderer/GlStateManager$TexGen;";
        HOOKED.put(GSM, new String[][] {
            {"disableAlpha", "func_179118_c", "()V", "disableAlpha"},
            {"enableAlpha", "func_179141_d", "()V", "enableAlpha"},
            {"alphaFunc", "func_179092_a", "(IF)V", "alphaFunc"},
            {"enableLighting", "func_179145_e", "()V", "enableLighting"},
            {"disableLighting", "func_179140_f", "()V", "disableLighting"},
            {"disableDepth", "func_179097_i", "()V", "disableDepth"},
            {"enableDepth", "func_179126_j", "()V", "enableDepth"},
            {"depthFunc", "func_179143_c", "(I)V", "depthFunc"},
            {"depthMask", "func_179132_a", "(Z)V", "depthMask"},
            {"disableBlend", "func_179084_k", "()V", "disableBlend"},
            {"enableBlend", "func_179147_l", "()V", "enableBlend"},
            {"blendFunc", "func_179112_b", "(II)V", "blendFunc"},
            {"tryBlendFuncSeparate", "func_179120_a", "(IIII)V", "tryBlendFuncSeparate"},
            {"enableFog", "func_179127_m", "()V", "enableFog"},
            {"disableFog", "func_179106_n", "()V", "disableFog"},
            {"glFog", "func_187402_b", "(I" + buf + ")V", "glFog"},
            {"enableCull", "func_179089_o", "()V", "enableCull"},
            {"disableCull", "func_179129_p", "()V", "disableCull"},
            {"cullFace", "func_179107_e", "(I)V", "cullFace"},
            {"setActiveTexture", "func_179138_g", "(I)V", "setActiveTexture"},
            {"enableTexture2D", "func_179098_w", "()V", "enableTexture2D"},
            {"disableTexture2D", "func_179090_x", "()V", "disableTexture2D"},
            {"bindTexture", "func_179144_i", "(I)V", "bindTexture"},
            {"glTexParameteri", "func_187421_b", "(III)V", "glTexParameteri"},
            {"glTexParameterf", "func_187403_b", "(IIF)V", "glTexParameterf"},
            {"glTexImage2D", "func_187419_a", "(IIIIIIII" + ints + ")V", "textureUpload"},
            {"glTexSubImage2D", "func_187414_b", "(IIIIIIII" + ints + ")V", "textureUpload"},
            {"glCopyTexSubImage2D", "func_187443_a", "(IIIIIIII)V", "textureUpload"},
            {"glGetTexImage", "func_187433_a", "(IIII" + ints + ")V", "textureUpload"},
            {"enableNormalize", "func_179108_z", "()V", "enableNormalize"},
            {"disableNormalize", "func_179133_A", "()V", "disableNormalize"},
            {"shadeModel", "func_179103_j", "(I)V", "shadeModel"},
            {"enableRescaleNormal", "func_179091_B", "()V", "enableRescaleNormal"},
            {"disableRescaleNormal", "func_179101_C", "()V", "disableRescaleNormal"},
            {"color", "func_179131_c", "(FFFF)V", "color"},
            {"resetColor", "func_179117_G", "()V", "resetColor"},
            {"glNormal3f", "func_187432_a", "(FFF)V", "glNormal3f"},
            {"matrixMode", "func_179128_n", "(I)V", "matrixMode"},
            {"loadIdentity", "func_179096_D", "()V", "loadIdentity"},
            {"pushMatrix", "func_179094_E", "()V", "pushMatrix"},
            {"popMatrix", "func_179121_F", "()V", "popMatrix"},
            {"getFloat", "func_179111_a", "(I" + buf + ")V", "getFloat"},
            {"rotate", "func_179114_b", "(FFFF)V", "rotate"},
            {"scale", "func_179152_a", "(FFF)V", "scale"},
            {"scale", "func_179139_a", "(DDD)V", "scale"},
            {"translate", "func_179109_b", "(FFF)V", "translate"},
            {"translate", "func_179137_b", "(DDD)V", "translate"},
            {"multMatrix", "func_179110_a", "(" + buf + ")V", "multMatrix"},
            {"glBegin", "func_187447_r", "(I)V", "glBegin"},
            {"glEnd", "func_187437_J", "()V", "glEnd"},
            {"glTexCoord2f", "func_187426_b", "(FF)V", "glTexCoord2f"},
            {"glVertex3f", "func_187435_e", "(FFF)V", "glVertex3f"},
            {"callList", "func_179148_o", "(I)V", "callList"},
            {"glNewList", "func_187423_f", "(II)V", "*glNewList"},
            {"glEndList", "func_187415_K", "()V", "*glEndList"},
            {"glDeleteLists", "func_187449_e", "(II)V", "*glDeleteLists"},
            {"pushAttrib", "func_179123_a", "()V", "!push attrib"},
            {"popAttrib", "func_179099_b", "()V", "!pop attrib"},
            {"enableLight", "func_179085_a", "(I)V", "!light"},
            {"disableLight", "func_179122_b", "(I)V", "!light"},
            {"enableColorMaterial", "func_179142_g", "()V", "!color material"},
            {"disableColorMaterial", "func_179119_h", "()V", "!color material"},
            {"colorMaterial", "func_179104_a", "(II)V", "!color material"},
            {"glLight", "func_187438_a", "(II" + buf + ")V", "!light"},
            {"glLightModel", "func_187424_a", "(I" + buf + ")V", "!light model"},
            {"glBlendEquation", "func_187398_d", "(I)V", "!blend equation"},
            {"enableOutlineMode", "func_187431_e", "(I)V", "!outline"},
            {"disableOutlineMode", "func_187417_n", "()V", "!outline"},
            {"setFog", "func_179093_d", "(I)V", "!fog"},
            {"setFogDensity", "func_179095_a", "(F)V", "!fog"},
            {"setFogStart", "func_179102_b", "(F)V", "!fog"},
            {"setFogEnd", "func_179153_c", "(F)V", "!fog"},
            {"glFogi", "func_187412_c", "(II)V", "!fog"},
            {"glPolygonMode", "func_187409_d", "(II)V", "!polygon mode"},
            {"enablePolygonOffset", "func_179088_q", "()V", "!polygon offset"},
            {"disablePolygonOffset", "func_179113_r", "()V", "!polygon offset"},
            {"doPolygonOffset", "func_179136_a", "(FF)V", "!polygon offset"},
            {"enableColorLogic", "func_179115_u", "()V", "!color logic"},
            {"disableColorLogic", "func_179134_v", "()V", "!color logic"},
            {"colorLogicOp", "func_179116_f", "(I)V", "!color logic"},
            {"enableTexGenCoord", "func_179087_a", "(" + gen + ")V", "!texture generation"},
            {"disableTexGenCoord", "func_179100_b", "(" + gen + ")V", "!texture generation"},
            {"texGen", "func_179149_a", "(" + gen + "I)V", "!texture generation"},
            {"texGen", "func_179105_a", "(" + gen + "I" + buf + ")V", "!texture generation"},
            {"glTexEnv", "func_187448_b", "(II" + buf + ")V", "!texture environment"},
            {"glTexEnvi", "func_187399_a", "(III)V", "!texture environment"},
            {"glTexEnvf", "func_187436_a", "(IIF)V", "!texture environment"},
            {"viewport", "func_179083_b", "(IIII)V", "!viewport"},
            {"colorMask", "func_179135_a", "(ZZZZ)V", "!color mask"},
            {"clear", "func_179086_m", "(I)V", "!clear"},
            {"ortho", "func_179130_a", "(DDDDDD)V", "!ortho"},
            {"glDrawArrays", "func_187439_f", "(III)V", "glDrawArrays"},
            {"glLineWidth", "func_187441_d", "(F)V", "!line width"},
        });
        HOOKED.put(UPLOADER, new String[][] {
            {"draw", "func_181679_a", "(Lnet/minecraft/client/renderer/BufferBuilder;)V", "draw"},
        });
        HOOKED.put(HELPER, new String[][] {
            {"setLightmapTextureCoords", "func_77475_a", "(IFF)V", "setLightmapTextureCoords"},
        });
        HOOKED.put(ITEM, new String[][] {
            {"renderModel", "func_191967_a", "(Lnet/minecraft/client/renderer/block/model/IBakedModel;ILnet/minecraft/item/ItemStack;)V", "renderModel"},
        });
        HOOKED.put(FORGE, new String[][] {
            {"multiplyCurrentGlMatrix", "multiplyCurrentGlMatrix", "(Ljavax/vecmath/Matrix4f;)V", "multMatrix"},
        });
    }

    private static final Set<String> DONE = new HashSet<String>();

    private SceneTapPatch() {
    }

    /** @return the patched class, or the very same array when any listed method is missing */
    public static byte[] apply(String name, byte[] basicClass) {
        try {
            ClassNode node = new ClassNode();
            new ClassReader(basicClass).accept(node, 0);
            String[][] entries = HOOKED.get(name);
            MethodNode[] found = new MethodNode[entries.length];
            for (int i = 0; i < entries.length; ++i) {
                String[] e = entries[i];
                for (MethodNode m : node.methods) {
                    if (e[2].equals(m.desc) && (e[0].equals(m.name) || e[1].equals(m.name))) {
                        if (found[i] != null) {
                            return fail(name, basicClass, e[0] + e[2] + " ni enolicna");
                        }
                        found[i] = m;
                    }
                }
                if (found[i] == null) {
                    return fail(name, basicClass, "metode " + e[0] + e[2] + " ni");
                }
            }
            for (int i = 0; i < entries.length; ++i) {
                insert(node, found[i], entries[i][3], ITEM.equals(name));
            }
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            byte[] out = writer.toByteArray();
            DONE.add(name);
            if (DONE.size() == CLASSES.length && !"0".equals(System.getProperty(PROP_PATCH))) {
                System.setProperty(PROP_PATCH, "1");
            }
            LOG.info(RwCoreMod.MARKER + " poseg v " + name + " uspel (skupni izris NPC-jev, " + entries.length + " metod)");
            return out;
        } catch (Throwable t) {
            return fail(name, basicClass, "izjema: " + t);
        }
    }

    private static void insert(ClassNode owner, MethodNode m, String hook, boolean item) {
        InsnList in = new InsnList();
        LabelNode original = new LabelNode();
        boolean always = hook.charAt(0) == '*';
        boolean unsupported = hook.charAt(0) == '!';
        if (!always) {
            in.add(new FieldInsnNode(Opcodes.GETSTATIC, TAP, "on", "Z"));
            in.add(new JumpInsnNode(Opcodes.IFEQ, original));
        }
        if (unsupported) {
            in.add(new LdcInsnNode(hook.substring(1)));
            in.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "unsupported", "(Ljava/lang/String;)Z", false));
        } else if (hook.equals("textureUpload")) {
            in.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, hook, "()Z", false));
        } else {
            int local = 0;
            if (item) {
                in.add(new VarInsnNode(Opcodes.ALOAD, 0));
            }
            if ((m.access & Opcodes.ACC_STATIC) == 0) {
                local = 1;
            }
            for (Type t : Type.getArgumentTypes(m.desc)) {
                in.add(new VarInsnNode(t.getOpcode(Opcodes.ILOAD), local));
                local += t.getSize();
            }
            String args = m.desc.substring(1, m.desc.indexOf(')'));
            in.add(new MethodInsnNode(Opcodes.INVOKESTATIC, item ? ITEMS : HOOKS, always ? hook.substring(1) : hook,
                    "(" + (item ? "L" + owner.name + ";" : "") + args + ")Z", false));
        }
        in.add(new JumpInsnNode(Opcodes.IFEQ, original));
        in.add(new InsnNode(Opcodes.RETURN));
        in.add(original);
        in.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        // The original may begin with a jump target of its own; two frames must not meet.
        in.add(new InsnNode(Opcodes.NOP));
        m.instructions.insert(in);
    }

    private static byte[] fail(String name, byte[] basicClass, String why) {
        System.setProperty(PROP_PATCH, "0");
        LOG.error(RwCoreMod.MARKER + " poseg v " + name + " NI uspel (" + why + "); NPC-ji se risejo po originalu");
        return basicClass;
    }

    public static boolean patched() {
        return "1".equals(System.getProperty(PROP_PATCH));
    }
}
