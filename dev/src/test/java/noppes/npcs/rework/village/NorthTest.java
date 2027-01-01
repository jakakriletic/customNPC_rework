package noppes.npcs.rework.village;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public class NorthTest {
    @org.junit.BeforeClass public static void game() { net.minecraft.init.Bootstrap.register(); }

    @Test public void actualMajorityAndRecentLootAreBothRequired() {
        assertFalse(Refuge.rout(0,0,0,0));
        assertFalse(Refuge.rout(9,18,0,0));
        assertTrue(Refuge.rout(10,18,0,0));
        assertTrue(Refuge.rout(17,33,1,1));
        assertFalse(Refuge.rout(17,33,6000,0));
        assertFalse(Refuge.rout(17,33,0,6000));
        assertFalse(Villages.taken(64,64,1,1));
        assertFalse(Villages.taken(64,61,1,1));
        assertFalse(Villages.taken(64,64,1,4));
        assertTrue(Villages.taken(64,61,1,4));
    }

    @Test public void blueprintsPersistStructureButNoLoot() {
        VillageFabric fabric=new VillageFabric("village");
        net.minecraft.util.math.BlockPos p=new net.minecraft.util.math.BlockPos(-1004,71,-621);
        assertTrue(fabric.remember(p,net.minecraft.init.Blocks.CHEST.getDefaultState()));
        assertTrue(fabric.remember(p.up(),net.minecraft.init.Blocks.SPRUCE_STAIRS.getDefaultState()));
        assertFalse(fabric.remember(p.down(),net.minecraft.init.Blocks.GOLD_BLOCK.getDefaultState()));
        assertFalse(fabric.remember(p.down(32),net.minecraft.init.Blocks.PLANKS.getDefaultState()));
        net.minecraft.nbt.NBTTagCompound saved=fabric.writeToNBT(new net.minecraft.nbt.NBTTagCompound());
        assertFalse(saved.toString().contains("Items"));
        assertEquals(6,saved.getIntArray("cells").length);
        VillageFabric restored=new VillageFabric("village");
        restored.readFromNBT(saved);
        assertEquals(saved,restored.writeToNBT(new net.minecraft.nbt.NBTTagCompound()));
    }

    @Test public void hungerIsBoundedAndReversible() {
        int lost=North.debt(0,20,0);
        assertEquals(.8F,North.strength(lost),.001F);
        for (int i=0;i<20;i++) { lost=North.debt(lost,20,0); }
        assertEquals(.6F,North.strength(lost),.001F);
        for (int i=0;i<4;i++) { lost=North.debt(lost,20,20); }
        assertEquals(1F,North.strength(lost),.001F);
        assertEquals(1,North.debt(0,20,15));
    }
    @Test public void scarcityRedirectsWorkersWithoutCreatingAny() {
        Map<String,Integer> jobs=new LinkedHashMap<>();
        jobs.put("FARM",1); jobs.put("BUILD",2); jobs.put("MINE",0); jobs.put("HERD",1);
        North.assign(jobs,"MINE",1);
        assertEquals(1,(int)jobs.get("MINE"));
        North.assign(jobs,"FARM",5);
        assertEquals(1,(int)jobs.get("BUILD"));
        assertEquals(3,(int)jobs.get("FARM"));
        assertEquals(4,jobs.values().stream().mapToInt(Integer::intValue).sum());
    }
    @Test public void merchantKeepsTheLocalReserve() {
        assertFalse(North.surplus(63,48,16));
        assertTrue(North.surplus(64,48,16));
    }
}
