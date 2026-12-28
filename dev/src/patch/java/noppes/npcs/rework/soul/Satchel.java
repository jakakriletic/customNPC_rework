package noppes.npcs.rework.soul;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.smart.Puppet;

/**
 * M35: the things of one with a soul, open to his lord and to those whom his lord trusts: his 36 slots like a player's, what he wears, the other hand,
 * and below the player's own. For a stranger there is only the talk and no slot at all.
 */
public final class Satchel extends Container {
    public static final EntityEquipmentSlot[] WORN = {EntityEquipmentSlot.HEAD, EntityEquipmentSlot.CHEST, EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET, EntityEquipmentSlot.OFFHAND};
    public static final int PACK = 36, HIS = 41, X = 126, Y = 44, WORN_X = 102;
    /** The client hides them behind the other pages. */
    public boolean shown = true;
    final Puppet who;
    private final EntityNPCInterface npc;
    private final IItemHandlerModifiable pack, worn;

    /** What an NPC has on, as slots. */
    private static final class Body implements IItemHandlerModifiable {
        private final EntityNPCInterface n;
        Body(EntityNPCInterface n) { this.n = n; }
        @Override public int getSlots() { return WORN.length; }
        @Override public ItemStack getStackInSlot(int i) { return n.getItemStackFromSlot(WORN[i]); }
        @Override public void setStackInSlot(int i, ItemStack s) { n.setItemStackToSlot(WORN[i], s); }
        @Override public ItemStack insertItem(int i, ItemStack s, boolean dry) {
            if (s.isEmpty() || !getStackInSlot(i).isEmpty()) { return s; }
            if (!dry) { setStackInSlot(i, ItemHandlerHelper.copyStackWithSize(s, 1)); }
            return ItemHandlerHelper.copyStackWithSize(s, s.getCount() - 1);
        }
        @Override public ItemStack extractItem(int i, int k, boolean dry) {
            ItemStack s = getStackInSlot(i);
            if (s.isEmpty() || k <= 0) { return ItemStack.EMPTY; }
            int m = Math.min(k, s.getCount());
            ItemStack out = ItemHandlerHelper.copyStackWithSize(s, m);
            if (!dry) { setStackInSlot(i, m >= s.getCount() ? ItemStack.EMPTY : ItemHandlerHelper.copyStackWithSize(s, s.getCount() - m)); }
            return out;
        }
        @Override public int getSlotLimit(int i) { return 1; }
    }

    private class His extends SlotItemHandler {
        final EntityEquipmentSlot on;
        His(IItemHandlerModifiable h, int i, int x, int y, EntityEquipmentSlot on) { super(h, i, x, y); this.on = on; }
        @Override public boolean canTakeStack(EntityPlayer p) { return near(p) && super.canTakeStack(p); }
        @Override public boolean isItemValid(ItemStack s) { return !s.isEmpty() && near(null) && (on == null || on == EntityEquipmentSlot.OFFHAND || (npc == null ? net.minecraft.entity.EntityLiving.getSlotForItemStack(s) == on : s.getItem().isValidArmor(s, on, npc))); }
        @Override public int getSlotStackLimit() { return on == null ? 64 : 1; }
        @Override public int getItemStackLimit(ItemStack s) { return on == null ? Math.min(64, s.getMaxStackSize()) : 1; }
        @SideOnly(Side.CLIENT) @Override public boolean isEnabled() { return shown; }
    }
    private final class Own extends Slot {
        Own(EntityPlayer p, int i, int x, int y) { super(p.inventory, i, x, y); }
        @SideOnly(Side.CLIENT) @Override public boolean isEnabled() { return shown; }
    }

    private final EntityPlayer player;
    /** On the server with him, on the client with empty ones that the server fills. */
    public Satchel(EntityPlayer p, Puppet who, EntityNPCInterface npc, boolean open) {
        this.player = p; this.who = who; this.npc = npc;
        pack = who == null ? new ItemStackHandler(PACK) : who.pack();
        worn = who == null ? new ItemStackHandler(WORN.length) : new Body(npc);
        if (!open) { return; }
        // As with a player: the first nine are at the bottom.
        for (int i = 0; i < PACK; i++) { addSlotToContainer(new His(pack, i, X + i % 9 * 18, i < 9 ? Y + 58 : Y + (i / 9 - 1) * 18, null)); }
        for (int i = 0; i < 4; i++) { addSlotToContainer(new His(worn, i, WORN_X, Y + i * 18 + (i == 3 ? 4 : 0), WORN[i])); }
        addSlotToContainer(new His(worn, 4, WORN_X, Y + 86, EntityEquipmentSlot.OFFHAND));
        for (int i = 0; i < 36; i++) { addSlotToContainer(new Own(p, i, X + i % 9 * 18, i < 9 ? Y + 144 : Y + 86 + (i / 9 - 1) * 18)); }
    }

    private boolean near(EntityPlayer p) { return who == null || (p == null ? player : p).getDistanceSq(npc) < 9 * 9; }
    @Override public boolean canInteractWith(EntityPlayer p) { return who == null || npc.isEntityAlive() && !npc.isKilled() && npc.world == p.world && p.getDistanceSq(npc) < 64 * 64; }

    @Override public ItemStack transferStackInSlot(EntityPlayer p, int i) {
        Slot s = i < 0 || i >= inventorySlots.size() ? null : inventorySlots.get(i);
        if (s == null || !s.getHasStack() || !near(p)) { return ItemStack.EMPTY; }
        ItemStack a = s.getStack(), was = a.copy(), rest = a.copy();
        if (i < HIS) {
            if (!s.canTakeStack(p) || !mergeItemStack(rest, HIS, HIS + 36, true)) { return ItemStack.EMPTY; }
        } else {
            boolean put = false;
            for (int k = PACK; k < HIS - 1 && !put; k++) { Slot w = inventorySlots.get(k); if (!w.getHasStack() && w.isItemValid(rest)) { w.putStack(rest.splitStack(1)); put = true; } }
            if (!rest.isEmpty()) { put |= mergeItemStack(rest, 0, PACK, false); }
            if (!put) { return ItemStack.EMPTY; }
        }
        s.putStack(rest.isEmpty() ? ItemStack.EMPTY : rest);
        s.onSlotChanged();
        return rest.getCount() == was.getCount() ? ItemStack.EMPTY : was;
    }

    @Override public void onContainerClosed(EntityPlayer p) { super.onContainerClosed(p); if (who != null) { Window.closed(p, this); } }
}
