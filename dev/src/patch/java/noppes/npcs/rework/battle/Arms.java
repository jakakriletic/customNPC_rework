package noppes.npcs.rework.battle;

/** How a man fights, by what he holds. */
enum Arms {
    /** One hand, nothing in the other; blade and shield; both hands on something heavy; a long shaft; bare hands; bow; a pike, longer than two
     * men, for a block of men ({@link Block}). */
    BLADE, SHIELD, HEAVY, SPEAR, FISTS, BOW, PIKE;

    /** A pike of any mod, or anything somebody named so; not a "spiked" club. */
    static boolean pike(String item) {
        for (int i = item.indexOf("pike"); i >= 0; i = item.indexOf("pike", i + 1)) { if (i == 0 || item.charAt(i - 1) != 's') { return true; } }
        return item.contains("sarissa") || item.contains("sarisa");
    }

    /** An axe wherever the word stands in the name ("iron_axe", "lotr/axe_dwarven"); no pickaxe. */
    static boolean axe(String item) { return item.replace("pickaxe", "").contains("axe") || item.contains("sekir"); }

    /** A ladder to climb walls with; the hands of its man are empty for fighting. */
    static boolean ladder(String item) { return item.contains("ladder") || item.contains("lestev") || item.contains("lojtr"); }

    /**
     * @param main registry path of the item in the main hand ("" = none), in lower case
     * @param off the same for the other hand
     */
    static Arms of(String main, String off, boolean shoots) {
        if (shoots && (main.isEmpty() || has(main, "bow", "gun", "musket", "rifle", "sling", "staff", "wand"))) { return BOW; }
        if (pike(main)) { return PIKE; }
        if (ladder(main)) { return has(off, "shield", "buckler") ? SHIELD : BLADE; }
        if (has(main, "spear", "halberd", "lance", "trident", "partisan", "glaive", "naginata", "ranseur", "guisarme", "javelin", "pitchfork", "ahlspiess", "sulic", "kopj")) { return SPEAR; }
        if (has(off, "shield", "buckler", "targe", "pavise", "pavese", "rondache", "tartsche")) { return SHIELD; }
        if (has(main, "battleaxe", "greatsword", "claymore", "zweih", "flamberge", "flameblad", "hammer", "maul", "poleaxe", "bardiche", "scythe", "club", "mace", "morgenstern", "greataxe", "longsword", "morningstar", "buzdovan", "kladiv")) { return HEAVY; }
        if (off.isEmpty() && axe(main)) { return HEAVY; } // both hands on it
        if (main.isEmpty()) { return FISTS; }
        return BLADE;
    }

    private static boolean has(String s, String... words) {
        for (String w : words) { if (s.contains(w)) { return true; } }
        return false;
    }
}
