package noppes.npcs.rework.smart;

import static org.junit.Assert.*;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;
import org.junit.BeforeClass;
import org.junit.Test;

public class FreightTest {
    @BeforeClass public static void game() { Bootstrap.register(); }

    @Test public void foodTripWithFullDestinationAndRetry() {
        ItemStackHandler dock = new ItemStackHandler(3), porter = new ItemStackHandler(2), home = new ItemStackHandler(1);
        dock.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 30));
        dock.setStackInSlot(1, new ItemStack(Items.BREAD, 16));
        dock.setStackInSlot(2, new ItemStack(Items.BREAD, 48));
        assertEquals(40, Freight.transfer(dock, porter, "food", 40));
        assertEquals(30, dock.getStackInSlot(0).getCount());
        assertEquals(24, dock.getStackInSlot(2).getCount());
        home.setStackInSlot(0, new ItemStack(Items.BREAD, 60));
        assertEquals(4, Freight.transfer(porter, home, "all", 100));
        assertEquals(0, Freight.transfer(porter, home, "all", 100));
        ItemStackHandler saved = new ItemStackHandler();
        saved.deserializeNBT(porter.serializeNBT());
        assertEquals(36, Freight.transfer(saved, dock, "minecraft:bread", 100));
        assertEquals(0, Freight.transfer(saved, dock, "all", 100));
    }

    @Test public void theNamedPortersAreTaken() {
        java.util.List<String> there = java.util.Arrays.asList("Zola", "Faro", "Kwame", "Imani");
        java.util.List<Integer> chosen = new java.util.ArrayList<>();
        org.junit.Assert.assertTrue(Freight.named("kwame, Imani", there, chosen).isEmpty());
        org.junit.Assert.assertEquals(java.util.Arrays.asList(2, 3), chosen);
        org.junit.Assert.assertEquals(java.util.Arrays.asList("Harry"), Freight.named("Harry", there, chosen));
        org.junit.Assert.assertTrue(Freight.named("", there, chosen).isEmpty());
    }
    @Test public void severalCarriersAndNamedItems() {
        ItemStackHandler source = new ItemStackHandler(2), a = new ItemStackHandler(1), b = new ItemStackHandler(1);
        source.setStackInSlot(0, new ItemStack(Items.DIAMOND, 42).setStackDisplayName("Otok"));
        source.setStackInSlot(1, new ItemStack(Items.DIAMOND, 35));
        assertEquals(42, Freight.transfer(source, a, "diamond", 50));
        assertEquals("Otok", a.getStackInSlot(0).getDisplayName());
        assertEquals(8, Freight.transfer(source, b, "diamond", 8));
        assertEquals(27, source.getStackInSlot(1).getCount());
    }
}
