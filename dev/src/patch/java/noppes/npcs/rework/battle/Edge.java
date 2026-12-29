package noppes.npcs.rework.battle;

/**
 * What the weapon in his hand does, whichever way he holds it ({@link Arms}): a sword cuts from all sides, an axe is swung wide and
 * bites into shields, a club or a hammer crushes with short heavy blows, a rapier, dagger or spear thrusts. A clip names the ones it is for ("with").
 */
enum Edge {
    SWORD, AXE, BLUNT, POINT;

    /** @param main registry path of the item in the main hand, in lower case, "" = none */
    static Edge of(String main) {
        if (has(main, "halberd", "glaive", "bardiche", "naginata", "guisarme", "poleaxe", "hatchet", "tomahawk", "cleaver", "sekir") || Arms.axe(main) || main.contains("pickaxe")) { return AXE; }
        if (has(main, "sword", "claymore", "zweih", "katana", "saber", "sabre", "scimitar", "katzbalger", "flamberge", "scythe")) { return SWORD; }
        if (has(main, "spear", "lance", "trident", "pike", "ranseur", "partisan", "javelin", "pitchfork", "ahlspiess", "rapier", "dagger", "knife", "sai", "stiletto", "estoc", "sulic", "kopj")) { return POINT; }
        if (has(main, "hammer", "maul", "club", "mace", "morgenstern", "morningstar", "flail", "staff", "stick", "bone", "shovel", "buzdovan", "kladiv")) { return BLUNT; }
        return SWORD;
    }

    private static boolean has(String s, String... words) {
        for (String w : words) { if (s.contains(w)) { return true; } }
        return false;
    }
}
