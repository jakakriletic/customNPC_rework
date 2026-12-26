package noppes.npcs.rework.slave;

import java.util.UUID;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.ItemStackHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntityLockable;
import net.minecraft.util.NonNullList;

/** The slaves' chest: 54 slots, one store together with all others of the same owner. */
public final class TileSlaveChest extends TileEntityLockable {
    private NonNullList<ItemStack> items = NonNullList.withSize(54, ItemStack.EMPTY);
    UUID owner;

    @Override public int getSizeInventory() { return 54; }
    @Override public boolean isEmpty() { for (ItemStack s : items) { if (!s.isEmpty()) { return false; } } return true; }
    @Override public ItemStack getStackInSlot(int i) { return items.get(i); }
    @Override public ItemStack decrStackSize(int i, int n) { ItemStack s = ItemStackHelper.getAndSplit(items, i, n); if (!s.isEmpty()) { markDirty(); } return s; }
    @Override public ItemStack removeStackFromSlot(int i) { return ItemStackHelper.getAndRemove(items, i); }
    @Override public void setInventorySlotContents(int i, ItemStack s) { items.set(i, s); if (s.getCount() > getInventoryStackLimit()) { s.setCount(getInventoryStackLimit()); } markDirty(); }
    @Override public int getInventoryStackLimit() { return 64; }
    @Override public boolean isUsableByPlayer(EntityPlayer p) { return world.getTileEntity(pos) == this && p.getDistanceSqToCenter(pos) <= 64; }
    @Override public void openInventory(EntityPlayer p) { }
    @Override public void closeInventory(EntityPlayer p) { }
    @Override public boolean isItemValidForSlot(int i, ItemStack s) { return true; }
    @Override public int getField(int id) { return 0; }
    @Override public void setField(int id, int v) { }
    @Override public int getFieldCount() { return 0; }
    @Override public void clear() { items.clear(); }
    @Override public String getName() { return "Slave Chest"; }
    @Override public boolean hasCustomName() { return true; }
    @Override public Container createContainer(InventoryPlayer inv, EntityPlayer p) { return new ContainerChest(inv, this, p); }
    @Override public String getGuiID() { return "minecraft:chest"; }

    @Override public void readFromNBT(NBTTagCompound c) {
        super.readFromNBT(c);
        items = NonNullList.withSize(54, ItemStack.EMPTY);
        ItemStackHelper.loadAllItems(c, items);
        owner = c.hasUniqueId("Owner") ? c.getUniqueId("Owner") : null;
    }
    @Override public NBTTagCompound writeToNBT(NBTTagCompound c) {
        super.writeToNBT(c);
        ItemStackHelper.saveAllItems(c, items);
        if (owner != null) { c.setUniqueId("Owner", owner); }
        return c;
    }

    void own(UUID who) { owner = who; markDirty(); if (world != null && !world.isRemote) { Crews.of(who).chest(world, pos); } }
    @Override public void onLoad() { if (!world.isRemote && owner != null) { Crews.of(owner).chest(world, pos); } }
}
