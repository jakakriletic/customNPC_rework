package noppes.npcs.rework.shield;

/** The numbers of a shield, without the world: how often it is in the way, what it takes, when the arm gives in. */
public final class Guard {
    /** Small round ones, the usual ones, a scutum or a pavise. */
    public static final int NONE = 0, SMALL = 1, USUAL = 2, GREAT = 3;
    private static final float[] SHOT = {0, 0.5f, 0.68f, 0.85f}, BLOW = {0, 0.34f, 0.44f, 0.54f}, POISE = {0, 34, 52, 80};

    private final int size;
    private float poise;
    private long at;

    public Guard(int size, long now) { this.size = size; this.poise = POISE[size]; this.at = now; }

    public int size() { return size; }

    /** Horizontal half-angle 120 degrees. A steep shot retains its horizontal bearing. */
    public static boolean covers(double facing) { return facing >= -0.5 - 1e-9; }

    public static double facing(double lookX, double lookZ, double dx, double dz) {
        double length = Math.sqrt((lookX * lookX + lookZ * lookZ) * (dx * dx + dz * dz));
        return length > 0 ? (lookX * dx + lookZ * dz) / length : 0;
    }

    public static int size(String item) {
        for (String w : new String[] {"scutum", "tower", "pavise", "pavese", "mantlet"}) { if (item.contains(w)) { return GREAT; } }
        for (String w : new String[] {"buckler", "rondache", "shield_basic", "targe"}) { if (item.contains(w)) { return SMALL; } }
        return USUAL;
    }

    /**
     * @param raised Shields.DOWN / UP / OVER
     * @param facing 1 = straight from the front, -1 = from behind
     * @param falling the shot comes down from above
     * @param wall friends with shields at his side, two count
     */
    public static float chance(int size, int raised, boolean shot, double facing, boolean falling, int wall) {
        if (size == NONE || raised == Shields.BROKEN || !covers(facing)) { return 0; }
        if (raised == Shields.OVER) { return !shot ? 0 : falling ? 0.95f : facing > 0.2 ? 0.8f : 0.5f; }
        if (raised == Shields.DOWN && facing < 0.2) { return 0; }
        float c = shot ? SHOT[size] : BLOW[size];
        if (raised == Shields.DOWN) { return shot ? c * 0.3f : 0; }
        return Math.min(0.95f, c + 0.05f * Math.min(2, wall));
    }

    /** Takes a blow on the shield; false = the arm gives in and the shield is beaten aside. */
    public boolean take(float damage, boolean shot, boolean heavy, int wall, long now) {
        poise = Math.min(POISE[size], poise + (now - at) * POISE[size] / 200f);
        at = now;
        poise -= damage * (shot ? 0.4f : heavy ? 2.2f : 1) * (1 - 0.15f * Math.min(2, wall));
        if (poise > 0) { return true; }
        poise = POISE[size] * 0.6f;
        return false;
    }
}
