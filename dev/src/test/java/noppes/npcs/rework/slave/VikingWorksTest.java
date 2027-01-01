package noppes.npcs.rework.slave;

import java.util.Collections;
import java.util.HashSet;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.*;

public class VikingWorksTest {
    @BeforeClass public static void game() { Bootstrap.register(); }
    @Test public void repairsNeverDigThroughANewWallOrStorage() {
        assertTrue(Site.vacant(net.minecraft.init.Blocks.AIR.getDefaultState()));
        assertTrue(Site.vacant(net.minecraft.init.Blocks.SNOW_LAYER.getDefaultState()));
        assertFalse(Site.vacant(net.minecraft.init.Blocks.CHEST.getDefaultState()));
        assertFalse(Site.vacant(net.minecraft.init.Blocks.STONEBRICK.getDefaultState()));
        assertFalse(Site.vacant(net.minecraft.init.Blocks.WATER.getDefaultState()));
    }
    @Test public void lowestLandingClearsBedrock() {
        for (int y=24;y<180;y++) {
            int floor=y-Mine.FIRST-Mine.STEP*(Mine.levelsToBedrock(y)-1);
            assertTrue(floor>=7 && floor<13);
        }
    }
    @Test public void allSettlementsHaveStoresAndRoutes() throws Exception {
        for (String id:new String[]{"vikings","kaldbek","frostholt"}) {
            VikingWorks sites=new VikingWorks(id);
            assertEquals(29,new HashSet<>(sites.bins).size());
            assertEquals(4,new HashSet<>(sites.ovens).size());
            try (java.io.InputStream in=VikingWorks.class.getResourceAsStream("/assets/rwvillage/"+id+".roads")) {
                assertNotNull(in);
                assertTrue(in.read()!=-1);
            }
        }
    }
    @Test public void storesHaveFloorsAndSmeltersHaveAccessibleOvens() throws Exception {
        java.lang.reflect.Method lodge=VikingWorks.class.getDeclaredMethod("lodge",Canvas.class,BlockPos.class,boolean.class);
        lodge.setAccessible(true);
        for (String id:new String[]{"vikings","kaldbek","frostholt"}) {
            VikingWorks sites=new VikingWorks(id);
            Canvas hall=new Canvas().lot("hall","house",sites.hall.getY());
            lodge.invoke(sites,hall,sites.hall,false);
            for (BlockPos p:sites.bins) {
                assertSame(net.minecraft.init.Blocks.PLANKS,hall.get(p.down()).getBlock());
                assertSame(net.minecraft.init.Blocks.AIR,hall.get(p).getBlock());
                assertSame(net.minecraft.init.Blocks.AIR,hall.get(p.up()).getBlock());
            }
            Canvas forge=new Canvas().lot("forge","house",sites.smith.getY());
            lodge.invoke(sites,forge,sites.smith,true);
            for (BlockPos p:sites.ovens) {
                assertSame(net.minecraft.init.Blocks.FURNACE,forge.get(p).getBlock());
                assertSame(net.minecraft.init.Blocks.AIR,forge.get(p.north()).getBlock());
                assertSame(net.minecraft.init.Blocks.AIR,forge.get(p.north().up()).getBlock());
            }
        }
    }

    @Test public void paymentReservedBeforeMovingStacksAndVaultRejectsFood() {
        TileSlaveChest a=new TileSlaveChest(), b=new TileSlaveChest();
        b.setPos(new BlockPos(10,64,2));
        a.setInventorySlotContents(0,new ItemStack(Items.BREAD,40));
        b.setInventorySlotContents(0,new ItemStack(Items.BREAD,48));
        assertNull(Store.Shipment.reserve(Collections.singletonList(a),Collections.singletonList(b),b.getPos(),s->true,16));
        Store.Shipment shipment=Store.Shipment.reserve(Collections.singletonList(a),Collections.singletonList(b),null,s->s.getItem()==Items.BREAD,16);
        assertNotNull(shipment);
        assertEquals(40,a.getStackInSlot(0).getCount());
        shipment.deliver();
        assertEquals(24,a.getStackInSlot(0).getCount());
        assertEquals(64,b.getStackInSlot(0).getCount());
        for (int i=1;i<b.getSizeInventory();i++) { b.setInventorySlotContents(i,new ItemStack(Items.COAL,64)); }
        assertNull(Store.Shipment.reserve(Collections.singletonList(a),Collections.singletonList(b),null,s->true,16));
        assertEquals(24,a.getStackInSlot(0).getCount());
    }
}
