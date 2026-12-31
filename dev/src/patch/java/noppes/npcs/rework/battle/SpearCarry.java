package noppes.npcs.rework.battle;

/** Jakavas shield infantry. An early lowering allows time for the first thrust. */
public final class SpearCarry {
    private SpearCarry() { }

    public static boolean weapon(Object id) {
        return id != null && "magistuarmory:steel_pike".equals(id.toString());
    }

    static boolean engaged(boolean live, double distance, double reach, boolean lowered) {
        return live && distance <= reach + (lowered ? 3.5 : 2);
    }

    // Epic Knights' diagonal sprite is ten degrees below level in an unrotated hand.
    public static final float ARM = -56;
    public static final float WRIST = -100 - ARM;
}
