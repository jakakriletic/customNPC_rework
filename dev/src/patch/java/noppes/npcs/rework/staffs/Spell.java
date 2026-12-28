package noppes.npcs.rework.staffs;

/**
 * M44: the sixty spells, six to a staff, from the one everybody can to the one of a master. A spell of the tier n needs a wizard of the level n.
 * Mana, ticks to gather, ticks of rest, harm of one blow (what the spell does besides stands with the spell itself), and what the player reads.
 */
public enum Spell {
    // living wood
    SPLINTERS(5, 5, 10, 1.6F, "Splinters", "Three thorns, one after the other."),
    BRIAR(12, 10, 50, 6, "Briar Path", "Roots race along the ground and hold", "whom they reach. Crops beside them grow."),
    HORNETS(22, 13, 170, 1.2F, "Hornets' Nest", "A swarm finds your enemies by itself", "and leaves its poison in them."),
    BLOSSOM(36, 16, 380, 0, "Mother Blossom", "A great flower heals you and yours.", "Its pollen makes enemies slow and weak."),
    FIST(60, 18, 340, 16, "Oaken Fist", "A fist of oak breaks out of the ground", "and throws whoever stands there."),
    TREE(100, 30, 900, 14, "World Tree", "An ancient tree rises. It binds every enemy", "beneath it and heals those in its shade."),
    // old stone
    SKIP(5, 6, 12, 4.5F, "Skipping Stone", "Jumps over the ground from one to the next."),
    FANGS(12, 10, 45, 6.5F, "Stone Fangs", "A row of teeth grows out of the ground."),
    BOULDER(22, 17, 80, 11, "Uprooted Earth", "Tears a boulder out of the ground you stand on", "and hurls it."),
    BASTION(36, 14, 320, 12, "Bastion", "A wall stops enemies and arrows,", "then falls on those who stand before it."),
    FAULT(60, 20, 360, 8, "Fault Line", "The earth opens under your enemies,", "and closes again."),
    MOUNTAIN(100, 30, 900, 28, "Falling Mountain", "What was torn out of the ground long ago", "comes back."),
    // storm
    SPARK(5, 4, 9, 4.5F, "Spark", "Short, quick, never misses."),
    CLAP(12, 8, 80, 5, "Thunderclap", "Throws back everyone around you,", "arrows as well."),
    FORK(22, 10, 60, 9, "Forked Lightning", "Leaps from enemy to enemy,", "farther when they are wet."),
    ROD(36, 14, 280, 2.4F, "Storm Rod", "A bronze rod that strikes at whoever", "comes near, for ten seconds."),
    STRIDE(60, 14, 240, 15, "Stormstride", "For a moment you are the lightning", "and go through everyone in your way."),
    CLOUD(100, 28, 900, 7, "Thunderhead", "A storm of your own hangs over the field", "and looks for your enemies."),
    // swords
    RETURN(5, 5, 18, 3, "Returning Blade", "Cuts on its way out and on its way back."),
    LODESTONE(12, 10, 100, 5, "Lodestone", "Pulls enemies together,", "and brings you what lies around."),
    BLADES(22, 9, 80, 4, "Five Blades", "Hold to forge up to five blades.", "While they wait each one stops an arrow."),
    SHACKLES(36, 14, 260, 4, "Shackles", "Chains hold up to six enemies", "and tear them together."),
    WHEEL(60, 16, 400, 3, "Wheel of Swords", "Ten swords circle you. Nothing", "comes through, no arrow and no enemy."),
    GIANT(100, 28, 900, 26, "Sword of the Giant", "Somebody up there has dropped his sword."),
    // sun
    SUNBURST(5, 6, 13, 4.5F, "Sunburst", "Hot light right before you.", "The undead fear it."),
    HALO(12, 10, 320, 2, "Halo", "Fire does not harm you, wounds close,", "and who strikes you burns."),
    SUN(22, 15, 140, 1.7F, "Little Sun", "A sun rises where you look and burns", "enemies beneath it, the undead most of all."),
    MIDAS(36, 14, 300, 12, "Touch of Midas", "Turns enemies into gold.", "Gold does not bend, it breaks."),
    PHOENIX(60, 18, 380, 14, "Phoenix", "A bird of fire flies where you look", "and comes back to heal you."),
    NOON(100, 28, 900, 1.3F, "High Noon", "A pillar of sunlight follows your eyes."),
    // broken light
    SHARD(5, 5, 10, 4.5F, "Shard", "Goes through three of them."),
    FACETS(12, 9, 340, 0, "Facets", "Four diamonds circle you.", "Each takes one blow for you."),
    PRISM(22, 8, 40, 1.9F, "Prism", "Hold for a ray that breaks into colours", "in the one it strikes."),
    GARDEN(36, 15, 260, 9, "Crystal Garden", "Crystals break out of the ground", "and cut whoever walks among them."),
    LATTICE(60, 20, 360, 3.4F, "Starlight Lattice", "Five crystals and the light between them.", "Nobody gets out."),
    BRILLIANT(100, 30, 900, 3.2F, "The Brilliant", "The greatest of all diamonds. It breaks", "into splinters that know the way."),
    // jade and mirrors
    COIN(5, 5, 13, 3.5F, "Lucky Coin", "Springs from one to the next.", "Sometimes you are lucky."),
    MIRROR(12, 6, 60, 8, "Mirror Step", "Step up to 14 blocks. The image you leave", "behind breaks into splinters."),
    TRADE(22, 10, 130, 8, "Fair Trade", "You change places with an enemy.", "His friends do not notice at once."),
    WHIRL(36, 15, 280, 1.2F, "Jade Whirlwind", "Goes where you look and takes", "everyone along, up and round."),
    TROUPE(60, 16, 440, 1.2F, "Mirror Troupe", "Four images fight at your side.", "Your enemies do not know who you are."),
    DRAGON(100, 30, 900, 6.5F, "Jade Dragon", "It comes through the gate, bites", "whom it finds, and goes home."),
    // winter
    ICICLES(5, 5, 14, 1.4F, "Icicles", "Five at once. The nearer the better."),
    ROAD(12, 8, 220, 0, "Winter Road", "Ice grows under your feet, over water too.", "You are fast, your enemies slip."),
    LANCE(22, 14, 80, 8, "Winter Bloom", "A lance of ice that blossoms where it strikes.", "Freezes enemies, and water to walk on."),
    AVALANCHE(36, 16, 280, 12, "Avalanche", "Snow rolls over them and takes them along."),
    CROWN(60, 20, 380, 4, "Crown of Winter", "Ice closes round them from all sides."),
    ZERO(100, 30, 900, 16, "Absolute Zero", "Everything stands still.", "Then it breaks."),
    // moon
    ARROW(5, 7, 15, 5, "Silver Arrow", "Flies far and straight, and marks", "whom it hits. Stronger at night."),
    VEIL(12, 9, 380, 0, "Starlit Veil", "Nobody sees you until you strike.", "That first blow is half as strong again."),
    WARD(22, 18, 280, 0, "Ithildin", "Moon letters that stop arrows and heal friends.", "Under the night sky they last longer."),
    STARS(36, 15, 280, 3.5F, "Starfall", "Fifteen stars, and they know where to."),
    STAG(60, 18, 380, 15, "White Stag", "It runs through your enemies", "and heals the friends it meets."),
    MOON(100, 30, 900, 24, "Fall of the Moon", "She comes so near that they rise to her,", "and lets them go."),
    // shadow
    SKULL(5, 7, 15, 5, "Hex Skull", "Slow, but it follows. Its bite withers."),
    HANDS(12, 10, 100, 6, "Grasping Hands", "The dead below hold on to the living."),
    REAPING(22, 16, 80, 9, "Reaping", "A scythe of shadow goes through everyone.", "The souls it frees come to heal you."),
    LEASH(36, 14, 300, 0.9F, "Soul Leash", "Binds up to four of them to you", "and drinks their life."),
    MAW(60, 18, 380, 18, "The Maw", "A mouth opens under them, and shuts.", "The weak do not come out again."),
    HORNED(100, 30, 900, 13, "The Horned One", "He stands behind you", "and strikes where you look.");

    public static final int TIERS = 6;
    private static final Spell[] ALL = values();
    public final int mana, charge, rest;
    public final float harm;
    public final String title;
    public final String[] words;

    Spell(int mana, int charge, int rest, float harm, String title, String... words) { this.mana = mana; this.charge = charge; this.rest = rest; this.harm = harm; this.title = title; this.words = words; }

    public Staff staff() { return Staff.of(ordinal() / TIERS); }
    /** 1 to 6, and the level a wizard needs for it. */
    public int tier() { return ordinal() % TIERS + 1; }
    /** Works for as long as the button is held, not when it is let go. */
    public boolean ray() { return this == PRISM; }
    /** Something is ready before the time is up; it works already while it is held. */
    public boolean held() { return this == PRISM || this == BLADES; }

    public static int count() { return ALL.length; }
    public static Spell of(int i) { return i < 0 || i >= ALL.length ? null : ALL[i]; }
}
