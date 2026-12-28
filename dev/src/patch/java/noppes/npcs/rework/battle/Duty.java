package noppes.npcs.rework.battle;

import java.util.Locale;

/**
 * M31: what a man of an army is, as his owner says. AUTO is as before: by what he holds, and one man in so many carries the banner. Anything
 * else is kept with the NPC and decides alone; what he holds is never changed by it. Pure.
 */
public enum Duty {
    AUTO("auto", "Automatic", "By what he holds; now and then one carries the banner"),
    SWORD("swordsman", "Swordsman", "Fights hand to hand with what he holds"),
    SHIELD("shieldbearer", "Shield bearer", "Front rank, takes blows on his shield"),
    HEAVY("heavy", "Two-handed", "Great swings with both hands"),
    SPEAR("spearman", "Spearman", "Thrusts from behind the first rank"),
    PIKE("pikeman", "Pikeman", "Blocks of long pikes; choose which pike below"),
    BOW("archer", "Archer", "Shoots from behind; needs a projectile in his inventory"),
    BANNER("banner", "Standard bearer", "Carries the banner of the army"),
    LADDER("ladder", "Ladder bearer", "Carries a siege ladder to the walls");

    public static final String KEY = "RwDuty", LOOK = "RwPikeLook";
    public final String id, title, about;
    Duty(String id, String title, String about) { this.id = id; this.title = title; this.about = about; }

    /** AUTO for anything unknown. */
    public static Duty of(String id) { Duty d = find(id); return d == null ? AUTO : d; }
    /** Null for anything unknown. */
    public static Duty find(String id) {
        String s = id == null ? "" : id.toLowerCase(Locale.ROOT);
        for (Duty d : values()) { if (d.id.equals(s)) { return d; } }
        return null;
    }
    public static Duty of(int i) { return i < 0 || i >= values().length ? null : values()[i]; }

    /** Name of an item for a pike: "mod:path", or "" for what he holds. */
    public static boolean look(String s) { return s != null && s.length() <= 96 && (s.isEmpty() || s.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")); }

    /** How he fights. */
    Arms arms(String main, String off, boolean shoots) {
        Arms held = Arms.of(main, off, false);
        switch (this) {
            case AUTO: return Arms.of(main, off, shoots);
            case SHIELD: return Arms.SHIELD;
            case HEAVY: return Arms.HEAVY;
            case SPEAR: return Arms.SPEAR;
            case PIKE: return Arms.PIKE;
            case BOW: return shoots ? Arms.BOW : held;
            // The banner fills one hand, the ladder both: no pike with them.
            case BANNER: return held == Arms.PIKE ? Arms.SPEAR : held;
            default: return held == Arms.SHIELD ? Arms.SHIELD : Arms.BLADE;
        }
    }
}
