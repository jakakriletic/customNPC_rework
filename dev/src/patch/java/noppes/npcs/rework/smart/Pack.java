package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import com.google.common.collect.Multimap;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemShield;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.init.Items;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;

/** What a smart NPC carries: 36 slots like a player. Armour is worn in the NPC's own armour slots. Server thread only. */
public final class Pack extends ItemStackHandler {
    /** Goes up with every change, so that plans know when to look again. */
    public int version;
    /** Registry name of the weapon he is to use before any other, "" for the best. */
    public String favour = "";

    public Pack() { super(36); }

    @Override protected void onContentsChanged(int slot) { version++; }

    public int count(Predicate<ItemStack> what) {
        int n = 0;
        for (ItemStack s : stacks) { if (!s.isEmpty() && what.test(s)) { n += s.getCount(); } }
        return n;
    }

    public int count(Item item) { return count(s -> s.getItem() == item); }

    public int slot(Predicate<ItemStack> what) {
        for (int i = 0; i < stacks.size(); i++) { if (!stacks.get(i).isEmpty() && what.test(stacks.get(i))) { return i; } }
        return -1;
    }

    public boolean has(Predicate<ItemStack> what) { return slot(what) >= 0; }

    /** The live stack, or EMPTY. */
    public ItemStack find(Predicate<ItemStack> what) { int i = slot(what); return i < 0 ? ItemStack.EMPTY : stacks.get(i); }

    /** Removes up to n matching items; returns them as stacks. */
    public List<ItemStack> take(Predicate<ItemStack> what, int n) {
        List<ItemStack> out = new ArrayList<ItemStack>();
        for (int i = 0; i < stacks.size() && n > 0; i++) {
            ItemStack s = stacks.get(i);
            if (s.isEmpty() || !what.test(s)) { continue; }
            ItemStack got = extractItem(i, Math.min(n, s.getCount()), false);
            n -= got.getCount();
            out.add(got);
        }
        return out;
    }

    public ItemStack takeOne(Predicate<ItemStack> what) { List<ItemStack> l = take(what, 1); return l.isEmpty() ? ItemStack.EMPTY : l.get(0); }

    /** Puts a stack in; returns what did not fit. */
    public ItemStack add(ItemStack stack) { return stack.isEmpty() ? stack : ItemHandlerHelper.insertItemStacked(this, stack, false); }

    public int free() { int n = 0; for (ItemStack s : stacks) { if (s.isEmpty()) { n++; } } return n; }

    public List<ItemStack> all() { List<ItemStack> l = new ArrayList<ItemStack>(); for (ItemStack s : stacks) { if (!s.isEmpty()) { l.add(s); } } return l; }

    /** A clean-up as every player does it: stones, dirt and seeds beyond a stack or two go first. Returns what was thrown out. */
    public List<ItemStack> tidy() { return tidy(4, true); }
    /** With a full pack only; tools says whether spare ones may go too. */
    List<ItemStack> tidy(int room, boolean tools) {
        List<ItemStack> out = new ArrayList<ItemStack>();
        if (free() > room) { return out; }
        int stone = 0;
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack s = stacks.get(i);
            if (s.isEmpty()) { continue; }
            if (Know.junk(s)) { out.add(extractItem(i, 64, false)); }
            else if (Know.filler(s)) { stone += s.getCount(); if (stone > 160) { out.add(extractItem(i, 64, false)); } }
        }
        // Worn-out spare tools: only the best of each kind stays.
        for (int kind = 0; tools && kind < 4 && free() <= room; kind++) {
            final int k = kind;
            int best = bestSlot(s -> kind(s) == k, s -> tier(s) * 10000 + s.getMaxDamage() - s.getItemDamage());
            for (int i = 0; i < stacks.size(); i++) { if (i != best && kind(stacks.get(i)) == k) { out.add(extractItem(i, 64, false)); } }
        }
        return out;
    }

    interface Score { double of(ItemStack s); }

    int bestSlot(Predicate<ItemStack> what, Score score) {
        int best = -1;
        double top = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack s = stacks.get(i);
            if (s.isEmpty() || !what.test(s)) { continue; }
            double v = score.of(s);
            if (v > top) { top = v; best = i; }
        }
        return best;
    }

    /** 0 pickaxe, 1 axe, 2 shovel, 3 sword, -1 other. */
    static int kind(ItemStack s) {
        Item i = s.getItem();
        return s.isEmpty() ? -1 : i instanceof ItemPickaxe ? 0 : i instanceof ItemAxe ? 1 : i instanceof ItemSpade ? 2 : i instanceof ItemSword ? 3 : -1;
    }

    /** Harvest level of a tool: wood and gold 0, stone 1, iron 2, diamond 3. */
    static int tier(ItemStack s) {
        if (s.getItem() instanceof ItemPickaxe) { return s.getItem().getHarvestLevel(s, "pickaxe", null, null); }
        if (s.getItem() instanceof ItemAxe) { return s.getItem().getHarvestLevel(s, "axe", null, null); }
        if (s.getItem() instanceof ItemSpade) { return s.getItem().getHarvestLevel(s, "shovel", null, null); }
        return (int) Math.max(0, damage(s) - 4);
    }

    /** A pickaxe that is as good as broken. */
    static boolean spent(ItemStack s) { return kind(s) == 0 && s.getMaxDamage() - s.getItemDamage() <= 8; }
    /** The best pickaxe level carried, -1 without one. A pickaxe about to break does not count. */
    public int pickTier() {
        int best = -1;
        for (ItemStack s : stacks) { if (kind(s) == 0 && !spent(s)) { best = Math.max(best, tier(s)); } }
        return best;
    }

    /** Damage of one full blow, as for a player: 1 + the weapon's attribute. */
    public static double damage(ItemStack s) {
        double d = 1;
        if (s.isEmpty()) { return d; }
        Multimap<String, AttributeModifier> mods = s.getAttributeModifiers(EntityEquipmentSlot.MAINHAND);
        for (AttributeModifier m : mods.get(SharedMonsterAttributes.ATTACK_DAMAGE.getName())) { if (m.getOperation() == 0) { d += m.getAmount(); } }
        return d;
    }

    /** Ticks between full blows. */
    public static int cooldown(ItemStack s) {
        double speed = 4;
        if (!s.isEmpty()) {
            for (AttributeModifier m : s.getAttributeModifiers(EntityEquipmentSlot.MAINHAND).get(SharedMonsterAttributes.ATTACK_SPEED.getName())) { if (m.getOperation() == 0) { speed += m.getAmount(); } }
        }
        return (int) Math.max(5, Math.min(40, Math.ceil(20 / Math.max(0.5, speed))));
    }

    /** Slot of the best melee weapon by damage per second, -1 for the bare hand. */
    public int weapon() {
        if (!favour.isEmpty()) { int i = slot(s -> favour.equals(String.valueOf(s.getItem().getRegistryName()))); if (i >= 0) { return i; } }
        return bestSlot(s -> damage(s) > 1.5, s -> damage(s) * 20 / cooldown(s) + (s.getItem() instanceof ItemSword ? 0.5 : 0));
    }

    public double weaponDamage() { int i = weapon(); return i < 0 ? 1 : damage(stacks.get(i)); }

    public int arrows() { return count(Know::arrow); }

    public boolean canShoot() { return arrows() > 0 && has(s -> s.getItem() instanceof ItemBow); }

    /** Food points carried that can be eaten safely. */
    public int food() {
        int n = 0;
        for (ItemStack s : stacks) { if (Know.edible(s)) { n += ((ItemFood) s.getItem()).getHealAmount(s) * s.getCount(); } }
        return n;
    }

    public int shieldSlot() { return slot(s -> s.getItem() instanceof ItemShield || s.getItem().isShield(s, null)); }

    static double armour(ItemStack s) {
        if (s.isEmpty() || !(s.getItem() instanceof ItemArmor)) { return -1; }
        ItemArmor a = (ItemArmor) s.getItem();
        return a.damageReduceAmount + a.toughness * 0.5 + (s.getMaxDamage() - s.getItemDamage()) / 2000.0;
    }

    public String summary() {
        java.util.LinkedHashMap<String, Integer> m = new java.util.LinkedHashMap<String, Integer>();
        for (ItemStack s : stacks) { if (!s.isEmpty()) { m.merge(String.valueOf(s.getItem().getRegistryName()).replace("minecraft:", ""), s.getCount(), Integer::sum); } }
        StringBuilder b = new StringBuilder();
        for (java.util.Map.Entry<String, Integer> e : m.entrySet()) { if (b.length() > 0) { b.append(", "); } b.append(e.getValue()).append("x ").append(e.getKey()); }
        return b.length() == 0 ? "-" : b.toString();
    }

    NBTTagCompound save() { NBTTagCompound c = serializeNBT(); if (!favour.isEmpty()) { c.setString("Favour", favour); } return c; }

    void load(NBTTagCompound c) {
        favour = c.getString("Favour");
        if (c.hasKey("Items")) { c = c.copy(); c.setInteger("Size", 36); deserializeNBT(c); }
        else { for (int i = 0; i < stacks.size(); i++) { stacks.set(i, ItemStack.EMPTY); } }
        version++;
    }
}
