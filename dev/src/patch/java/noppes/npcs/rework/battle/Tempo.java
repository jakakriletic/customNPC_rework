package noppes.npcs.rework.battle;

/** Everybody has a measure of his own: how quick this man is with his weapon and on his feet. Both sides know it from his id. */
public final class Tempo {
    private Tempo() { }

    /** 0.85..1.14 */
    public static float of(int id) { return 0.85f + 0.29f * ((id * 0x9E3779B9 >>> 16 & 255) / 255f); }
}
