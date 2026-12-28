package noppes.npcs.rework.battle;

/** M31: names of items that can be chosen as the picture of a pike, for the clients. */
public final class Shafted {
    private Shafted() { }
    public static boolean pike(String path) { return Arms.pike(path) || path.contains("longspear"); }
}
