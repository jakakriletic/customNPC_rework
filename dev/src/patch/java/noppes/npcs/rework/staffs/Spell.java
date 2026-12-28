package noppes.npcs.rework.staffs;

import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

/** M41: what each staff of Varied Commodities can do. Ticks: how long it is held before it works, and how long it rests afterwards. */
public enum Spell {
    WOOD("wooden_staff", "Briar Path", 11, 34, 0x5FBF3A, "Roots race along the ground and hold whom they reach.", "Crops beside their way grow."),
    STONE("stone_staff", "Uprooted Earth", 17, 38, 0xA98FC0, "Tears a boulder out of the ground you stand on", "and hurls it."),
    BRONZE("bronze_staff", "Forked Lightning", 10, 26, 0x7FF5EA, "Leaps from enemy to enemy,", "farther when they are wet."),
    IRON("iron_staff", "Five Blades", 9, 34, 0xF2F6C0, "Hold to forge up to five blades.", "While they wait each one stops an arrow."),
    GOLD("golden_staff", "Little Sun", 15, 110, 0xFFB52E, "A sun rises where you look and burns", "enemies beneath it, the undead most of all."),
    DIAMOND("diamond_staff", "Prism", 8, 18, 0x58A6FF, "Hold for a ray that breaks into colours", "in the one it strikes."),
    EMERALD("emerald_staff", "Mirror Step", 6, 52, 0xD98BFF, "Step up to 14 blocks. The image you leave", "behind breaks into splinters."),
    FROST("frost_staff", "Winter Bloom", 14, 46, 0xA9DCFF, "A lance of ice that blossoms where it strikes.", "Freezes enemies, and water to walk on."),
    MITHRIL("mithril_staff", "Ithildin", 18, 220, 0xD6ECFF, "Moon letters that stop arrows and heal friends.", "Under the night sky they last longer."),
    DEMONIC("demonic_staff", "Reaping", 16, 42, 0xFF3B2F, "A scythe of shadow goes through everyone.", "The souls it frees come to heal you.");

    private static final Spell[] ALL = values();
    public final ResourceLocation item;
    public final String title;
    public final String[] words;
    public final int charge, rest, color;

    Spell(String item, String title, int charge, int rest, int color, String... words) {
        this.item = new ResourceLocation("variedcommodities", item); this.title = title; this.charge = charge; this.rest = rest; this.color = color; this.words = words;
    }

    /** Works for as long as the button is held, not when it is let go. */
    public boolean ray() { return this == DIAMOND; }

    /** The spell of this staff; null for everything else, the elemental staffs too. */
    public static Spell of(ItemStack s) {
        ResourceLocation r = s == null || s.isEmpty() ? null : s.getItem().getRegistryName();
        if (r == null || !r.getResourceDomain().equals("variedcommodities")) { return null; }
        for (Spell k : ALL) { if (k.item.equals(r)) { return k; } }
        return null;
    }
    public static Spell of(int i) { return i < 0 || i >= ALL.length ? null : ALL[i]; }
}
