package noppes.npcs.rework.staffs;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;

/**
 * M44: what makes somebody a wizard. He carries a Heart of Wizard in his breast; the heart has the mana and the level, so both go with it when he takes it
 * out. Who plays in creative needs no heart, no mana and no level. The server decides; the player's own client has a copy to show and to foresee.
 */
public final class Wizard {
    public static final int TOP = 7;
    /** What it takes from each level to the next: every spell teaches as much as its mana, twice as much when it strikes an enemy. */
    private static final int[] NEXT = {120, 400, 1200, 3000, 7000, 15000};
    private static final int[] MANA = {60, 80, 105, 135, 170, 215, 300};
    /** Mana that comes back in a second. */
    private static final float[] FLOW = {2, 2.5F, 3.2F, 4, 5, 6.5F, 9};
    private static final String TAG = "RwWizard";

    private static final Map<EntityPlayer, Wizard> ALL = new WeakHashMap<EntityPlayer, Wizard>();
    /** The copy of the player at this client. */
    public static Wizard mine = new Wizard();

    public boolean heart;
    public int level = 1, xp;
    public float mana;
    /** The chosen spell of each staff, 0 to 5. */
    public final byte[] pick = new byte[10];
    /** When each spell has rested, in the time of the world, and since when. */
    public final long[] ready = new long[Spell.count()], spent = new long[Spell.count()];
    private boolean changed = true;
    /** What he gathers, on the server. */
    Spell now;
    private int since;

    // ---- numbers

    public int most() { return most(level); }
    public static int most(int level) { return MANA[level - 1]; }
    public float flow() { return FLOW[level - 1]; }
    /** What is needed for the next level; 0 at the top. */
    public int next() { return level >= TOP ? 0 : NEXT[level - 1]; }
    /** A master strikes harder. */
    public float power() { return heart && level >= TOP ? 1.15F : 1; }
    public static String rank(int level) { return new String[] {"Apprentice", "Adept", "Conjurer", "Magus", "Sorcerer", "High Wizard", "Archmage"}[Math.max(1, Math.min(TOP, level)) - 1]; }

    /** @return how many levels he rose */
    public int learn(int much) {
        int was = level;
        for (xp += much; level < TOP && xp >= next(); level++) { xp -= next(); }
        if (level >= TOP) { xp = 0; }
        if (level > was) { mana = most(); }
        changed = true;
        return level - was;
    }
    public void flows(int ticks) { if (heart && mana < most()) { mana = Math.min(most(), mana + flow() * ticks / 20); } }

    // ---- who is one

    /** Null for other players on a client: nobody knows what they have in their breast. */
    public static Wizard of(EntityPlayer p) {
        if (p.world.isRemote) { return Staffs.eyes != null && Staffs.eyes.me(p) ? mine : null; }
        Wizard w = ALL.get(p);
        if (w == null) { ALL.put(p, w = new Wizard()); w.read(p.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG).getCompoundTag(TAG)); }
        return w;
    }
    public static boolean free(EntityPlayer p) { return p.capabilities.isCreativeMode; }
    public static int cost(Spell k, ItemStack s) { return Staffs.level("vc_infinite", s) > 0 ? (k.mana + 1) / 2 : k.mana; }

    public Spell chosen(Staff k) { return k.spell(pick[k.ordinal()] + 1); }
    public boolean knows(EntityPlayer p, Spell k) { return free(p) || heart && level >= k.tier(); }

    /** Why he cannot do it now; null when he can. */
    public String bars(EntityPlayer p, Spell k, ItemStack s) {
        if (!free(p)) {
            if (!heart) { return "The staff sleeps. Only who has eaten a Heart of Wizard can wake it"; }
            if (level < k.tier()) { return k.title + " needs a wizard of level " + k.tier(); }
        }
        long rests = ready[k.ordinal()] - p.world.getTotalWorldTime();
        if (rests > 0) { return k.title + ": " + (rests + 19) / 20 + " s"; }
        if (!free(p) && mana < cost(k, s)) { return "Not enough mana for " + k.title; }
        return null;
    }
    /** @return false when he has not enough */
    boolean pay(EntityPlayer p, int much) {
        if (free(p)) { return true; }
        if (!heart || mana < much) { return false; }
        mana -= much;
        changed = true;
        return true;
    }
    /** Who has everything does not wait for anything either. */
    void rests(EntityPlayer p, Spell k, int ticks) { if (p.capabilities.isCreativeMode) { ticks = Math.min(ticks, 30); } long t = p.world.getTotalWorldTime(); spent[k.ordinal()] = t; ready[k.ordinal()] = t + ticks; changed = true; }

    // ---- the heart

    void takeIn(EntityPlayer p, ItemStack s) {
        NBTTagCompound n = s.getSubCompound(TAG);
        heart = true; level = 1; xp = 0; mana = MANA[0] / 2F;
        if (n != null) { level = Math.max(1, Math.min(TOP, n.getInteger("Level"))); xp = Math.max(0, n.getInteger("Xp")); mana = Math.max(0, Math.min(most(), n.getFloat("Mana"))); }
        changed = true;
        store(p);
    }
    /** @return the heart with all it has learned */
    ItemStack takeOut(EntityPlayer p) {
        ItemStack s = new ItemStack(Heart.heart);
        NBTTagCompound n = s.getOrCreateSubCompound(TAG);
        n.setInteger("Level", level); n.setInteger("Xp", xp); n.setFloat("Mana", mana);
        heart = false; level = 1; xp = 0; mana = 0; changed = true;
        store(p);
        return s;
    }
    /** What a heart outside of a body knows. */
    public static int[] inside(ItemStack s) { NBTTagCompound n = s.getSubCompound(TAG); return n == null ? new int[] {1, 0} : new int[] {Math.max(1, Math.min(TOP, n.getInteger("Level"))), n.getInteger("Xp")}; }

    // ---- kept and told

    void read(NBTTagCompound n) {
        heart = n.getBoolean("Heart"); level = Math.max(1, Math.min(TOP, n.getInteger("Level"))); xp = Math.max(0, n.getInteger("Xp")); mana = Math.max(0, Math.min(most(), n.getFloat("Mana")));
        byte[] b = n.getByteArray("Pick");
        for (int i = 0; i < pick.length && i < b.length; i++) { pick[i] = (byte) Math.max(0, Math.min(Spell.TIERS - 1, b[i])); }
    }
    NBTTagCompound write() {
        NBTTagCompound n = new NBTTagCompound();
        n.setBoolean("Heart", heart); n.setInteger("Level", level); n.setInteger("Xp", xp); n.setFloat("Mana", mana); n.setByteArray("Pick", pick.clone());
        return n;
    }
    /** With the player, and still there after his death. */
    void store(EntityPlayer p) {
        NBTTagCompound d = p.getEntityData(), k = d.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        k.setTag(TAG, write());
        d.setTag(EntityPlayer.PERSISTED_NBT_TAG, k);
    }
    void changed() { changed = true; }

    /** Every tick on the server. */
    void tick(EntityPlayerMP p) {
        flows(1);
        if (changed || ++since >= 40 && heart && mana < most()) { changed = false; since = 0; store(p); tell(p); }
    }
    void tell(EntityPlayerMP p) {
        PacketBuffer b = Staffs.packet(Staffs.SELF);
        long t = p.world.getTotalWorldTime();
        b.writeBoolean(heart); b.writeByte(level); b.writeVarInt(xp); b.writeFloat(mana); b.writeBytes(pick);
        int n = 0;
        for (long r : ready) { if (r > t) { n++; } }
        b.writeByte(n);
        for (int i = 0; i < ready.length; i++) { if (ready[i] > t) { b.writeByte(i); b.writeVarInt((int) (ready[i] - t)); b.writeVarInt((int) Math.max(0, t - spent[i])); } }
        Staffs.send(p, b);
    }
    /** @param t the time of the world here */
    public void hear(PacketBuffer b, long t) {
        heart = b.readBoolean(); level = b.readByte(); xp = b.readVarInt(); mana = b.readFloat(); b.readBytes(pick);
        java.util.Arrays.fill(ready, 0);
        for (int n = b.readByte(); n > 0; n--) { int i = b.readByte(); ready[i] = t + b.readVarInt(); spent[i] = t - b.readVarInt(); }
    }
}
