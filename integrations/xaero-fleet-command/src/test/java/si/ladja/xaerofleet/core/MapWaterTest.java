package si.ladja.xaerofleet.core;
import org.junit.Test;
import static org.junit.Assert.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

public class MapWaterTest {
    @Test public void neutralWaterOnly(){
        assertEquals(0xB52F44F4,MapWaterTransformer.waterSample(0xDED8D8D8,9));
        assertEquals(0xB2334BF4,MapWaterTransformer.waterSample(0xDBDDDDDD,0x5008));
        for(int id:new int[]{1,13,35,78,79,80,95,0x10009}){
            assertEquals(0xDED8D8D8,MapWaterTransformer.waterSample(0xDED8D8D8,id));
        }
        for(int v:new int[]{0,0xB52F44F4,0xFFD59DC3,0xFF2196FF,0xFFFFFFFF})
            assertEquals(v,MapWaterTransformer.waterSample(v,9));
    }
    @Test public void hooksEveryReturn()throws Exception{
        for(String target:new String[]{"xaero.map.MapWriter","xaero.map.settings.ModSettings"}){
            String path="/"+target.replace('.','/')+".class";
            ClassReader reader=new ClassReader(getClass().getResourceAsStream(path));
            ClassWriter orig=new ClassWriter(0);
            reader.accept(orig,0);
            byte[] raw=orig.toByteArray();
            byte[] patched=new MapWaterTransformer().transform(target,target,raw);
            assertNotSame(raw,patched);
            ClassNode type=new ClassNode();
            new ClassReader(patched).accept(type,0);
            int hooks=0;
            for(MethodNode m:type.methods){
                if(!m.name.equals("getRegionCacheHashCode") && !m.name.equals("loadBlockColourFromTexture"))continue;
                for(AbstractInsnNode ins:m.instructions.toArray())if(ins.getOpcode()==Opcodes.IRETURN){
                    int prev=ins.getPrevious().getOpcode();
                    assertEquals(target.endsWith("Writer")?Opcodes.INVOKESTATIC:Opcodes.IXOR,prev);
                    hooks++;
                }
            }
            assertTrue(hooks>0);
        }
    }
}
