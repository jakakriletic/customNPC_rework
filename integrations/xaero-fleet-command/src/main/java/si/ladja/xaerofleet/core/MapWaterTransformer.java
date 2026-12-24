package si.ladja.xaerofleet.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/**
 * Davinci's neutral water sprites get tinted by its world renderer. Xaero averages the raw
 * texture and misses this tint. Supply the original 1.12.2 map sample just for neutral water,
 * before Xaero combines it with biome, depth, light and the sea bed. No world texture changes.
 */
public final class MapWaterTransformer implements IClassTransformer {
    private static final String WRITER="xaero.map.MapWriter", SETTINGS="xaero.map.settings.ModSettings";
    private static final int CACHE_FORMAT=0x41515701;

    public static int waterSample(int argb,int state) {
        int id=state & 4095;
        if((state & 0xFFFF0000)!=0 || (id!=8 && id!=9))return argb;
        int r=(argb>>16)&255, g=(argb>>8)&255, b=argb&255;
        if(r<185 || r>235 || Math.abs(r-g)>3 || Math.abs(r-b)>3 || (argb>>>24)==0)return argb;
        // Mean ARGB of Xaero's 8x8 samples of flowing and still water respectively.
        return id==8 ? 0xB2334BF4 : 0xB52F44F4;
    }

    @Override public byte[] transform(String name,String mapped,byte[] input) {
        boolean writer=WRITER.equals(mapped);
        if(input==null || (!writer && !SETTINGS.equals(mapped)))return input;
        try {
            ClassNode type=new ClassNode();
            new ClassReader(input).accept(type,0);
            for(MethodNode method:type.methods){
                if((method.access & Opcodes.ACC_STATIC)!=0)continue;
                if(writer) {
                    if(!method.name.equals("loadBlockColourFromTexture") || !method.desc.startsWith("(IZL")
                            || !method.desc.endsWith(")I"))continue;
                }else if(!method.name.equals("getRegionCacheHashCode") || !method.desc.equals("()I"))continue;
                for(AbstractInsnNode ins:method.instructions.toArray()){
                    if(ins.getOpcode()!=Opcodes.IRETURN)continue;
                    InsnList patch=new InsnList();
                    if(writer){
                        patch.add(new VarInsnNode(Opcodes.ILOAD,1));
                        patch.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                                "si/ladja/xaerofleet/core/MapWaterTransformer","waterSample","(II)I",false));
                    }else{
                        // Xaero invalidates old rendered tiles once. Region data and waypoints are untouched.
                        patch.add(new LdcInsnNode(CACHE_FORMAT));
                        patch.add(new InsnNode(Opcodes.IXOR));
                    }
                    method.instructions.insertBefore(ins,patch);
                }
                ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
                type.accept(out);
                System.out.println("[xaerofleetcommand] water tint: "+mapped);
                return out.toByteArray();
            }
        }catch(RuntimeException e){
            System.err.println("[xaerofleetcommand] map water hook skipped: "+e);
        }
        return input;
    }
}
