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
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * M18: {@link ChunkMap} in {@code ChunkProviderServer}, and in {@code World} its use for every chunk lookup and
 * {@link BlockBoxes} for block collisions. Without the first the second finds no such map and stays original.
 * {@code BlockStateContainer} reports every written block to {@link BlockChanges}.
 */
public final class BlockReadsPatch {
    public static final String WORLD = "net.minecraft.world.World";
    public static final String CHUNKS = "net.minecraft.world.gen.ChunkProviderServer";
    public static final String BLOCKS = "net.minecraft.world.chunk.BlockStateContainer";
    public static final String PROP_PATCH = "rwcore.blocks.";

    private static final String CORE = "noppes/npcs/rework/core/";
    private static final String MAP = "it/unimi/dsi/fastutil/longs/Long2ObjectOpenHashMap";
    private static final String CHUNK = "net/minecraft/world/chunk/Chunk";
    private static final String LOOKUP_DESC = "(II)L" + CHUNK + ";";
    private static final String BOXES_ARGS = "Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/AxisAlignedBB;ZLjava/util/List;)";

    private static final Logger LOG = LogManager.getLogger("customnpcs-rework-core");

    private BlockReadsPatch() {
    }

    public static byte[] apply(String name, byte[] basicClass) {
        String why;
        try {
            ClassNode node = new ClassNode();
            new ClassReader(basicClass).accept(node, 0);
            why = WORLD.equals(name) ? world(node) : BLOCKS.equals(name) ? blocks(node) : chunks(node);
            if (why == null) {
                ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
                node.accept(writer);
                System.setProperty(PROP_PATCH + name, "1");
                LOG.info(RwCoreMod.MARKER + " " + name + " patched (" + (BLOCKS.equals(name) ? "BlockChanges" : "ChunkMap, BlockBoxes") + ")");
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
        return "1".equals(System.getProperty(PROP_PATCH + WORLD)) && "1".equals(System.getProperty(PROP_PATCH + CHUNKS))
                && BlockChanges.patched();
    }

    private static String chunks(ClassNode c) {
        TypeInsnNode create = null;
        MethodInsnNode init = null;
        for (MethodNode m : c.methods) {
            for (AbstractInsnNode i : m.instructions.toArray()) {
                if (i.getOpcode() == Opcodes.NEW && ((TypeInsnNode) i).desc.equals(MAP)) {
                    if (create != null || !m.name.equals("<init>")) {
                        return "another map of this type";
                    }
                    create = (TypeInsnNode) i;
                } else if (i.getOpcode() == Opcodes.INVOKESPECIAL && ((MethodInsnNode) i).owner.equals(MAP)) {
                    if (init != null || !((MethodInsnNode) i).desc.equals("(I)V")) {
                        return "the map is created in another way";
                    }
                    init = (MethodInsnNode) i;
                }
            }
        }
        if (create == null || init == null) {
            return "no map";
        }
        create.desc = CORE + "ChunkMap";
        init.owner = CORE + "ChunkMap";
        return null;
    }

    private static String blocks(ClassNode c) {
        MethodNode set = null;
        for (MethodNode m : c.methods) {
            if (m.desc.equals("(ILnet/minecraft/block/state/IBlockState;)V") && (m.name.equals("set") || m.name.equals("func_186014_b"))) {
                set = m;
            }
        }
        if (set == null) {
            return "no method that writes a block";
        }
        set.instructions.insert(new MethodInsnNode(Opcodes.INVOKESTATIC, CORE + "BlockChanges", "changed", "()V", false));
        String why = saving(c);
        if (why != null) {
            LOG.error(RwCoreMod.MARKER + " " + c.name + ": saving stays original (" + why + ")");
        }
        return null;
    }

    private static final String NIBBLES = "Lnet/minecraft/world/chunk/NibbleArray;";

    /** M23: {@link BlockWriter}. On its own; without it only saving stays original. */
    private static String saving(ClassNode c) {
        FieldNode storage = null, palette = null;
        for (FieldNode f : c.fields) {
            if ((f.access & Opcodes.ACC_STATIC) == 0 && f.desc.equals("Lnet/minecraft/util/BitArray;")) {
                if (storage != null) { return "two storages"; }
                storage = f;
            } else if ((f.access & Opcodes.ACC_STATIC) == 0 && f.desc.equals("Lnet/minecraft/world/chunk/IBlockStatePalette;")) {
                if (palette != null) { return "two palettes"; }
                palette = f;
            }
        }
        MethodNode write = null;
        for (MethodNode m : c.methods) {
            if (m.desc.equals("([B" + NIBBLES + ")" + NIBBLES)) {
                if (write != null) { return "two methods"; }
                write = m;
            }
        }
        if (storage == null || palette == null || write == null) { return "not found"; }
        InsnList l = new InsnList();
        LabelNode go = new LabelNode();
        l.add(new VarInsnNode(Opcodes.ALOAD, 0));
        l.add(new FieldInsnNode(Opcodes.GETFIELD, c.name, storage.name, storage.desc));
        l.add(new VarInsnNode(Opcodes.ALOAD, 0));
        l.add(new FieldInsnNode(Opcodes.GETFIELD, c.name, palette.name, palette.desc));
        l.add(new VarInsnNode(Opcodes.ALOAD, 1));
        l.add(new VarInsnNode(Opcodes.ALOAD, 2));
        l.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CORE + "BlockWriter", "write", "(" + storage.desc + palette.desc + "[B" + NIBBLES + ")" + NIBBLES, false));
        l.add(new InsnNode(Opcodes.DUP));
        l.add(new FieldInsnNode(Opcodes.GETSTATIC, CORE + "BlockWriter", "ORIGINAL", NIBBLES));
        l.add(new JumpInsnNode(Opcodes.IF_ACMPEQ, go));
        l.add(new InsnNode(Opcodes.ARETURN));
        l.add(go);
        l.add(new FrameNode(Opcodes.F_SAME1, 0, null, 1, new Object[] { "net/minecraft/world/chunk/NibbleArray" }));
        l.add(new InsnNode(Opcodes.POP));
        write.instructions.insert(l);
        return null;
    }

    private static String world(ClassNode c) {
        MethodNode lookup = null, boxes = null;
        for (MethodNode m : c.methods) {
            if (m.desc.equals(LOOKUP_DESC) && (m.name.equals("getChunkFromChunkCoords") || m.name.equals("func_72964_e"))) {
                lookup = m;
            } else if (m.desc.equals("(" + BOXES_ARGS + "Z")) {
                if (boxes != null) {
                    return "two searches for boxes";
                }
                boxes = m;
            }
        }
        if (lookup == null || boxes == null) {
            return "chunk lookup or search for boxes missing";
        }
        FieldInsnNode provider = null;
        for (AbstractInsnNode i : lookup.instructions.toArray()) {
            if (i.getOpcode() == Opcodes.GETFIELD && ((FieldInsnNode) i).desc.equals("Lnet/minecraft/world/chunk/IChunkProvider;")) {
                provider = (FieldInsnNode) i;
            }
        }
        if (provider == null) {
            return "no chunk provider in the chunk lookup";
        }
        InsnList l = new InsnList();
        l.add(new VarInsnNode(Opcodes.ALOAD, 0));
        l.add(new FieldInsnNode(Opcodes.GETFIELD, provider.owner, provider.name, provider.desc));
        l.add(new VarInsnNode(Opcodes.ILOAD, 1));
        l.add(new VarInsnNode(Opcodes.ILOAD, 2));
        l.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CORE + "ChunkMap", "near", "(" + provider.desc + "II)L" + CHUNK + ";", false));
        answer(lookup, l, Opcodes.IFNULL, Opcodes.ARETURN, CHUNK);

        for (AbstractInsnNode i : boxes.instructions.toArray()) {
            if (i.getOpcode() == Opcodes.IRETURN) {
                InsnList check = new InsnList();
                check.add(new VarInsnNode(Opcodes.ALOAD, 4));
                check.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CORE + "BlockBoxes", "check", "(Ljava/util/List;)V", false));
                boxes.instructions.insertBefore(i, check);
            }
        }
        l = new InsnList();
        l.add(new VarInsnNode(Opcodes.ALOAD, 0));
        l.add(new VarInsnNode(Opcodes.ALOAD, 1));
        l.add(new VarInsnNode(Opcodes.ALOAD, 2));
        l.add(new VarInsnNode(Opcodes.ILOAD, 3));
        l.add(new VarInsnNode(Opcodes.ALOAD, 4));
        l.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CORE + "BlockBoxes", "collect", "(Lnet/minecraft/world/World;" + BOXES_ARGS + "I", false));
        answer(boxes, l, Opcodes.IFLT, Opcodes.IRETURN, Opcodes.INTEGER);
        return null;
    }

    /** At the start of the method: return the answer unless the jump says that the original has to run. */
    private static void answer(MethodNode m, InsnList l, int original, int ret, Object type) {
        LabelNode go = new LabelNode();
        l.add(new InsnNode(Opcodes.DUP));
        l.add(new JumpInsnNode(original, go));
        l.add(new InsnNode(ret));
        l.add(go);
        l.add(new FrameNode(Opcodes.F_SAME1, 0, null, 1, new Object[] { type }));
        l.add(new InsnNode(Opcodes.POP));
        m.instructions.insert(l);
    }
}
