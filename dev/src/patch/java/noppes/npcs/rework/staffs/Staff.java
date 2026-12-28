package noppes.npcs.rework.staffs;

import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

/** M41, M44: the ten staffs of Varied Commodities that have magic, each of them six spells from simple to great. */
public enum Staff {
    WOOD("wooden_staff", "Living Wood", 0x5FBF3A), STONE("stone_staff", "Old Stone", 0xA98FC0), BRONZE("bronze_staff", "Storm", 0x7FF5EA), IRON("iron_staff", "Swords", 0xF2F6C0), GOLD("golden_staff", "Sun", 0xFFB52E),
    DIAMOND("diamond_staff", "Broken Light", 0x58A6FF), EMERALD("emerald_staff", "Jade and Mirrors", 0x4FE08A), FROST("frost_staff", "Winter", 0xA9DCFF), MITHRIL("mithril_staff", "Moon", 0xD6ECFF), DEMONIC("demonic_staff", "Shadow", 0xFF3B2F);

    private static final Staff[] ALL = values();
    public final ResourceLocation item;
    /** What its magic is about. */
    public final String title;
    public final int color;

    Staff(String item, String title, int color) { this.item = new ResourceLocation("variedcommodities", item); this.title = title; this.color = color; }

    /** @param tier 1 to 6 */
    public Spell spell(int tier) { return Spell.of(ordinal() * Spell.TIERS + Math.max(1, Math.min(Spell.TIERS, tier)) - 1); }

    /** Null for everything else, the elemental staffs too. */
    public static Staff of(ItemStack s) {
        ResourceLocation r = s == null || s.isEmpty() ? null : s.getItem().getRegistryName();
        if (r == null || !r.getResourceDomain().equals("variedcommodities")) { return null; }
        for (Staff k : ALL) { if (k.item.equals(r)) { return k; } }
        return null;
    }
    public static Staff of(int i) { return i < 0 || i >= ALL.length ? null : ALL[i]; }
}
