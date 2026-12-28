package noppes.npcs.rework.battle;

import java.util.Locale;

/**
 * M31: how the pikes of an army are made. Chosen by hand (Duty.LOOK "rwpike:id"), else by the names of the army, the faction and the man, else by what he
 * holds. Pure; drawn by battle.client.Pikes.
 */
public enum PikeStyle {
    CLASSIC("classic", "Plain pike", ""),
    ICE("ice", "Frost pike", "elza elsa elzina ledeni ledena sever winter frost ice snow zima snezna"),
    IRON("iron", "Iron pike", "william williams viliam viliams viljem wilvitez wallcity"),
    WOOD("wood", "Wooden pike", "sani sanija sanijeva sanijevi peasant kmet townsfolk vaska uporniki"),
    ROYAL("royal", "Royal pike", "king kings royal kralj kraljeva kraljevi"),
    BLACK("black", "Black pike", "black crna crni crnarmada norman mrtvi skeleton nether"),
    BRONZE("bronze", "Bronze sarissa", "egypt legionar spartan puscavnik puscavniki"),
    BONE("bone", "Bone pike", "barbar barbari troll domorodci orc"),
    HOOK("hook", "Hooked bill", "");

    public static final String MOD = "rwpike:";
    public final String id, title;
    private final String[] names;
    PikeStyle(String id, String title, String names) { this.id = id; this.title = title; this.names = names.isEmpty() ? new String[0] : names.split(" "); }

    public String look() { return MOD + id; }
    /** Null when it is no style but an item or nothing. */
    public static PikeStyle of(String look) {
        if (look != null && look.startsWith(MOD)) { for (PikeStyle s : values()) { if (s.look().equals(look)) { return s; } } }
        return null;
    }

    /** By names, the most telling first; then by the item he holds. */
    public static PikeStyle by(String item, String... of) {
        for (String name : of) {
            if (name == null) { continue; }
            String plain = java.text.Normalizer.normalize(name, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
            for (String word : plain.split("[^a-z]+")) { for (PikeStyle s : values()) { for (String n : s.names) { if (n.equals(word)) { return s; } } } }
        }
        String i = item == null ? "" : item;
        return i.contains("ice_") || i.contains("frost") ? ICE : i.contains("wood") ? WOOD : i.contains("gold") ? ROYAL : i.contains("bronze") || i.contains("copper") ? BRONZE
                : i.contains("netherite") || i.contains("obsidian") || i.contains("demonic") ? BLACK : CLASSIC;
    }
}
