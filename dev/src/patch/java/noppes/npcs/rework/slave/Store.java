package noppes.npcs.rework.slave;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** All slave chests of a crew, as one store. Pays for blocks with the thing itself or with raw goods; change stays in the purse. */
final class Store {
    private final Crew crew;
    final int[] purse = new int[4];
    private int[] stock = new int[4];
    private long looked = -1000;
    private int free;

    Store(Crew crew) { this.crew = crew; }

    List<TileSlaveChest> chests() {
        List<TileSlaveChest> l = new ArrayList<TileSlaveChest>();
        World w = crew.world();
        if (w == null) { return l; }
        for (BlockPos p : new ArrayList<BlockPos>(crew.chests)) {
            if (!w.isBlockLoaded(p)) { continue; }
            TileEntity t = w.getTileEntity(p);
            if (t instanceof TileSlaveChest) { l.add((TileSlaveChest) t); } else { crew.chests.remove(p); crew.dirty = true; }
        }
        return l;
    }

    BlockPos nearest(BlockPos to) {
        BlockPos best = null;
        World w = crew.world();
        for (BlockPos p : crew.chests) {
            if (w == null || !w.isBlockLoaded(p) || !(w.getTileEntity(p) instanceof TileSlaveChest)) { continue; }
            if (best == null || p.distanceSq(to) < best.distanceSq(to)) { best = p; }
        }
        return best;
    }

    /** Points of every kind in the chests and the purse. */
    int[] stock() {
        long t = crew.time();
        if (t - looked > 40 || t < looked) {
            looked = t;
            int[] n = purse.clone();
            free = 0;
            for (TileSlaveChest c : chests()) { for (int i = 0; i < c.getSizeInventory(); i++) {
                ItemStack s = c.getStackInSlot(i);
                if (s.isEmpty()) { free++; continue; }
                int[] v = Price.value(s);
                if (v != null) { n[v[0]] += v[1] * s.getCount(); }
            } }
            stock = n;
        }
        return stock;
    }
    int freeSlots() { stock(); return free; }
    void changed() { looked = -1000; }

    /** Pays for one block; false when there is nothing to pay with. */
    boolean pay(IBlockState s) {
        if (crew.free) { return true; }
        int[] c = Price.cost(s);
        if (c[1] == 0) { return true; }
        // What is already in the chest as that very thing is used first.
        if (c[1] >= 1 && purse[c[0]] < c[1]) {
            ItemStack want = Price.item(s);
            if (!want.isEmpty() && take(want)) { return true; }
        }
        return points(c[0], c[1]);
    }

    private boolean take(ItemStack want) {
        for (TileSlaveChest c : chests()) { for (int i = 0; i < c.getSizeInventory(); i++) {
            ItemStack s = c.getStackInSlot(i);
            if (!s.isEmpty() && s.getItem() == want.getItem() && s.getMetadata() == want.getMetadata() && !s.hasTagCompound()) { c.decrStackSize(i, 1); return true; }
        } }
        return false;
    }

    private boolean points(int kind, int n) {
        if (draw(kind, n)) { return true; }
        // M46: stone and earth are as good as one another (walls of mud brick, banks of rubble), and where no tree grows stone stands in for wood
        // at a worse rate: nobody stands about while there is anything raw in the chests.
        if (kind == Price.EARTH || kind == Price.STONE) { return draw(Price.STONE + Price.EARTH - kind, n); }
        return kind == Price.WOOD && crew.treeless() && (draw(Price.STONE, n * 3) || draw(Price.EARTH, n * 3));
    }
    private boolean draw(int kind, int n) {
        while (purse[kind] < n) { if (!change(kind)) { return false; } }
        spend(kind, n);
        return true;
    }
    private void spend(int kind, int n) { purse[kind] -= n; stock[kind] -= n; }

    private boolean change(int kind) {
        TileSlaveChest from = null;
        int slot = -1, least = Integer.MAX_VALUE;
        for (TileSlaveChest c : chests()) { for (int i = 0; i < c.getSizeInventory(); i++) {
            ItemStack s = c.getStackInSlot(i);
            int[] v = s.isEmpty() ? null : Price.value(s);
            if (v != null && v[0] == kind && s.getCount() < least) { least = s.getCount(); from = c; slot = i; }
        } }
        if (from == null) { return false; }
        ItemStack s = from.getStackInSlot(slot);
        purse[kind] += Price.value(s)[1];
        from.decrStackSize(slot, 1);
        return true;
    }

    /** Whether a block could be paid for now. */
    boolean can(IBlockState s) {
        if (crew.free) { return true; }
        int[] c = Price.cost(s), n = stock();
        if (c[1] == 0 || n[c[0]] >= c[1]) { return true; }
        int k = c[0] == Price.WOOD ? crew.treeless() ? 3 : 0 : 1;
        return k > 0 && (n[Price.STONE] >= c[1] * k || n[Price.EARTH] >= c[1] * k);
    }

    /** M28: something to eat, never what heals too well to waste nor what makes ill. */
    private static boolean eats(ItemStack s) { return s.getItem() instanceof net.minecraft.item.ItemFood && s.getItem() != net.minecraft.init.Items.GOLDEN_APPLE && s.getItem() != net.minecraft.init.Items.ROTTEN_FLESH && s.getItem() != net.minecraft.init.Items.SPIDER_EYE && s.getItem() != net.minecraft.init.Items.POISONOUS_POTATO; }
    boolean food() { for (TileSlaveChest c : chests()) { for (int i = 0; i < c.getSizeInventory(); i++) { if (eats(c.getStackInSlot(i))) { return true; } } } return false; }
    ItemStack bite() { for (TileSlaveChest c : chests()) { for (int i = 0; i < c.getSizeInventory(); i++) { if (eats(c.getStackInSlot(i))) { changed(); return c.decrStackSize(i, 1); } } } return ItemStack.EMPTY; }

    /** M47: whether there is such a thing, and up to n of it. */
    boolean has(java.util.function.Predicate<ItemStack> f) { for (TileSlaveChest c : chests()) { for (int i = 0; i < c.getSizeInventory(); i++) { if (!c.getStackInSlot(i).isEmpty() && f.test(c.getStackInSlot(i))) { return true; } } } return false; }
    int count(java.util.function.Predicate<ItemStack> f) { int n = 0; for (TileSlaveChest c : chests()) { for (int i = 0; i < c.getSizeInventory(); i++) { if (!c.getStackInSlot(i).isEmpty() && f.test(c.getStackInSlot(i))) { n += c.getStackInSlot(i).getCount(); } } } return n; }
    ItemStack some(java.util.function.Predicate<ItemStack> f, int n) {
        ItemStack r = ItemStack.EMPTY;
        for (TileSlaveChest c : chests()) { for (int i = 0; i < c.getSizeInventory() && r.getCount() < n; i++) {
            ItemStack s = c.getStackInSlot(i);
            if (s.isEmpty() || !f.test(s) || !r.isEmpty() && !(ItemStack.areItemsEqual(r, s) && ItemStack.areItemStackTagsEqual(r, s))) { continue; }
            ItemStack t = c.decrStackSize(i, Math.min(n, s.getMaxStackSize()) - r.getCount());
            if (r.isEmpty()) { r = t; } else { r.grow(t.getCount()); }
        } }
        changed();
        return r;
    }

    /** Puts a stack away, nearest chest first. What does not fit comes back. */
    ItemStack put(ItemStack s, BlockPos near) {
        List<TileSlaveChest> l = chests();
        l.sort((a, b) -> Double.compare(a.getPos().distanceSq(near), b.getPos().distanceSq(near)));
        s = s.copy();
        for (int pass = 0; pass < 2; pass++) { for (TileSlaveChest c : l) {
            boolean did = false;
            for (int i = 0; i < c.getSizeInventory() && !s.isEmpty(); i++) {
                ItemStack in = c.getStackInSlot(i);
                if (pass == 0 && !in.isEmpty() && ItemStack.areItemsEqual(in, s) && ItemStack.areItemStackTagsEqual(in, s)) {
                    int k = Math.min(s.getCount(), in.getMaxStackSize() - in.getCount());
                    if (k > 0) { in.grow(k); s.shrink(k); did = true; }
                } else if (pass == 1 && in.isEmpty()) { c.setInventorySlotContents(i, s.splitStack(Math.min(s.getCount(), s.getMaxStackSize()))); did = true; }
            }
            if (did) { c.markDirty(); }
            if (s.isEmpty()) { changed(); return ItemStack.EMPTY; }
        } }
        changed();
        return s;
    }

    /** Throws out a stack of the commonest rubble, so that something rarer finds room. */
    boolean clear() {
        TileSlaveChest from = null;
        int slot = -1, most = 0;
        int[] n = stock();
        for (TileSlaveChest c : chests()) { for (int i = 0; i < c.getSizeInventory(); i++) {
            ItemStack s = c.getStackInSlot(i);
            int[] v = s.isEmpty() ? null : Price.value(s);
            if (v != null && (v[0] == Price.STONE || v[0] == Price.EARTH) && n[v[0]] > most) { most = n[v[0]]; from = c; slot = i; }
        } }
        if (from == null) { return false; }
        from.setInventorySlotContents(slot, ItemStack.EMPTY);
        changed();
        return true;
    }
}
