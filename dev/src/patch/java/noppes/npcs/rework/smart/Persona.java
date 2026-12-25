package noppes.npcs.rework.smart;

/** Characters. They change when he runs, how long he waits for his chance, how close he creeps and how he talks. */
public enum Persona {
    //      runs below   patience  shy     talk
    BRAVE   (0.25, 0.6, 0.7, 0.5),
    CAREFUL (0.50, 1.4, 1.3, 0.3),
    SNEAKY  (0.40, 1.8, 0.9, 0.15),
    GREEDY  (0.35, 1.0, 1.0, 0.5),
    JOKER   (0.35, 0.8, 1.0, 1.0),
    STERN   (0.30, 1.1, 1.0, 0.2);

    /** Part of his health below which he breaks off a fight. */
    public final double retreat;
    /** How long he waits for a good moment, 1 = normal. */
    public final double patience;
    /** How far he stays from a target he watches, 1 = normal. */
    public final double shy;
    public final double chatty;

    Persona(double retreat, double patience, double shy, double chatty) { this.retreat = retreat; this.patience = patience; this.shy = shy; this.chatty = chatty; }

    public static Persona of(String s) {
        for (Persona p : values()) { if (p.name().equalsIgnoreCase(s)) { return p; } }
        return null;
    }
}
