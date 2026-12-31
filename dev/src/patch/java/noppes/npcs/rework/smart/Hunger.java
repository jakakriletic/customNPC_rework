package noppes.npcs.rework.smart;

import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.EnumDifficulty;

/** A player's stomach: work makes hungry, a full stomach heals, an empty one hurts. */
final class Hunger {
    int food = 20;
    private float full = 5, tired;
    private int timer, chewing, bit;
    private double lx, lz;

    void work(float effort) { tired += effort; }

    void tick(Mind m) {
        double dx = m.npc.posX - lx, dz = m.npc.posZ - lz, d = Math.sqrt(dx * dx + dz * dz);
        lx = m.npc.posX; lz = m.npc.posZ;
        if (d < 2 && m.npc.onGround) { tired += (float) d * (m.npc.isSprinting() || d > 0.22 ? 0.1F : 0.01F) * 0.5F; }
        if (tired > 4) { tired -= 4; if (full > 0) { full = Math.max(0, full - 1); } else if (m.npc.world.getDifficulty() != EnumDifficulty.PEACEFUL) { food = Math.max(0, food - 1); } }
        boolean hurt = m.npc.getHealth() < m.npc.getMaxHealth() && m.npc.getHealth() > 0;
        if (full > 0 && hurt && food >= 20) {
            if (++timer >= 10) { float f = Math.min(full, 6); m.npc.heal(f / 6); tired += f; timer = 0; }
        } else if (food >= 18 && hurt) {
            if (++timer >= 80) { m.npc.heal(1); tired += 6; timer = 0; }
        } else if (food <= 0) {
            if (++timer >= 80) { if (m.npc.getHealth() > 1) { m.npc.attackEntityFrom(net.minecraft.util.DamageSource.STARVE, 1); } timer = 0; }
        } else { timer = 0; }
    }

    /** What closes wounds: golden apples and healing draughts. */
    static boolean cure(ItemStack s) {
        if (s.getItem() == Items.GOLDEN_APPLE) { return true; }
        if (s.getItem() != Items.POTIONITEM) { return false; }
        for (net.minecraft.potion.PotionEffect e : net.minecraft.potion.PotionUtils.getEffectsFromStack(s)) { if (e.getPotion() == net.minecraft.init.MobEffects.INSTANT_HEALTH || e.getPotion() == net.minecraft.init.MobEffects.REGENERATION) { return true; } }
        return false;
    }
    private int cured = -9999;

    /**
     * The last bite or drop, of anything one can eat or drink, also from other mods: a player's body takes it, and what it does to him goes over to the NPC.
     * Named characters get only the actual potion effects, independent of maximum health.
     */
    static void swallow(Mind m, int slot) {
        ItemStack one = m.pack.extractItem(slot, 1, false);
        Ghost g = m.hands.ghost().as(m.npc, one);
        g.clearActivePotions();
        g.setHealth(10);
        float share = m.role().soul.isEmpty() ? Math.max(1, m.npc.getMaxHealth() / 40) : 1;
        if (m.role().soul.isEmpty() && one.getItem() instanceof ItemFood) { m.npc.heal(((ItemFood) one.getItem()).getHealAmount(one) * 0.25F * share); }
        ItemStack left = ItemStack.EMPTY;
        try { left = one.onItemUseFinish(m.npc.world, g); }
        catch (RuntimeException odd) { noppes.npcs.LogWriter.info("RWSMART " + m.npc.getName() + " cannot swallow " + one + ": " + odd); }
        float d = g.getHealth() - 10;
        if (d > 0) { m.npc.heal(d * share); } else if (d < 0) { m.npc.attackEntityFrom(net.minecraft.util.DamageSource.MAGIC, -d); }
        for (net.minecraft.potion.PotionEffect e : new java.util.ArrayList<net.minecraft.potion.PotionEffect>(g.getActivePotionEffects())) {
            m.npc.addPotionEffect(new net.minecraft.potion.PotionEffect(e));
            if (e.getPotion() == net.minecraft.init.MobEffects.REGENERATION && share > 1) { m.npc.heal(m.npc.getMaxHealth() * 0.12F); }
        }
        g.clearActivePotions();
        g.setHealth(20);
        g.inventory.setInventorySlotContents(0, ItemStack.EMPTY);
        for (int i = 1; i < g.inventory.getSizeInventory(); i++) { ItemStack got = g.inventory.removeStackFromSlot(i); if (!got.isEmpty()) { m.keep(got); } }
        if (!left.isEmpty()) { m.keep(left); }
        m.hands.hold(ItemStack.EMPTY);
    }

    boolean wants(Mind m) {
        if (chewing > 0) { return true; }
        if (!m.role().soul.isEmpty()) { return m.npc.getHealth() < m.npc.getMaxHealth() * 0.45F && m.npc.ticksExisted - cured > 240 && m.pack.has(Hunger::cure); }
        boolean weak = m.npc.getHealth() < m.npc.getMaxHealth() * 0.7F;
        return food <= 13 && m.pack.has(Know::edible) || weak && (food < 20 && m.pack.has(Know::edible) || m.npc.getHealth() < 8 && m.pack.has(s -> s.getItem() == Items.GOLDEN_APPLE));
    }

    /** One tick of a meal; true while he eats. */
    boolean eat(Mind m) {
        boolean dire = m.npc.getHealth() < 8 && m.pack.has(s -> s.getItem() == Items.GOLDEN_APPLE);
        int slot = dire ? m.pack.slot(s -> s.getItem() == Items.GOLDEN_APPLE) : m.pack.bestSlot(Know::edible, s -> ((ItemFood) s.getItem()).getHealAmount(s) * (Know.raw(s) ? 0.3 : 1));
        if (slot < 0 && m.role().soul.isEmpty()) { chewing = 0; return false; }
        if (!m.role().soul.isEmpty()) { slot = m.pack.slot(Hunger::cure); if (slot < 0) { chewing = 0; return false; } }
        ItemStack s = m.pack.getStackInSlot(slot);
        bit = m.npc.ticksExisted;
        m.hands.hold(s);
        if (chewing == 0) { m.npc.resetActiveHand(); m.npc.setActiveHand(EnumHand.MAIN_HAND); }
        if (++chewing % 4 == 0) { m.npc.playSound(s.getItem() == Items.POTIONITEM ? SoundEvents.ENTITY_GENERIC_DRINK : SoundEvents.ENTITY_GENERIC_EAT, 0.6F, 0.9F + m.npc.getRNG().nextFloat() * 0.2F); }
        if (chewing < 32) { return true; }
        chewing = 0;
        m.npc.resetActiveHand();
        if (!m.role().soul.isEmpty()) { cured = m.npc.ticksExisted; swallow(m, slot); return true; }
        ItemFood f = (ItemFood) s.getItem();
        food = Math.min(20, food + f.getHealAmount(s));
        full = Math.min(food, full + f.getHealAmount(s) * f.getSaturationModifier(s) * 2);
        if (f == Items.GOLDEN_APPLE) {
            m.npc.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.REGENERATION, 100, 1));
            m.npc.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.ABSORPTION, 2400, 0));
        }
        m.pack.extractItem(slot, 1, false);
        m.npc.world.playSound(null, m.npc.posX, m.npc.posY, m.npc.posZ, SoundEvents.ENTITY_PLAYER_BURP, SoundCategory.NEUTRAL, 0.5F, 1);
        return true;
    }

    void interrupted(Mind m) { if (chewing > 0 && bit != m.npc.ticksExisted) { chewing = 0; m.npc.resetActiveHand(); } }

    void fresh() { food = 20; full = 5; tired = 0; chewing = 0; }

    void save(NBTTagCompound c) { c.setInteger("Food", food); c.setFloat("Full", full); }
    void load(NBTTagCompound c) { if (c.hasKey("Food")) { food = c.getInteger("Food"); full = c.getFloat("Full"); } }
}
