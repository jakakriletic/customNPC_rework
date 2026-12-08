package noppes.npcs.rework.nav;

import net.minecraft.pathfinding.PathNodeType;

/**
 * M4.13 (S15): mehkejse sledenje poti kopenskega NPC-ja po vzoru 1.21.1.
 *
 * <p>Vanilla 1.12 {@code PathNavigate.pathFollow} (272-308) vsak tick od zadnje tocke poti na
 * isti visini nazaj klice {@code isDirectPathBetweenPoints} in preskoci na prvo neposredno
 * dosegljivo; ta preverba bere bloke v kvadru med NPC-jem in tocko in je po S14b se 34,5 % ticka
 * boja-500 (M5.11) [M]. 1.21.1 ({@code PathNavigation.followThePath}, kopenski
 * {@code canMoveDirectly = false}) blokov ne bere: tocko doseze kot 1.12 (razdalja do sredine
 * vozlisca), naslednjo pa vzame tudi, ce je NPC blizje od 2 blokov, je naslednja tocka blizje od
 * trenutne (ali trenutna blizje od sqrt 0,5) in sta smeri do njiju nasprotni (NPC je trenutno
 * tocko ze presel) [K-1.21]. Vozlisca nevarnosti in vrat se tako ne preskocijo
 * ({@code canCutCorner}).
 *
 * <p>To je <b>sprememba obnasanja</b> (D-007): NPC ne reze vec vogalov po prosti crti, ampak
 * hodi od vozlisca do vozlisca. Zato stikalo {@code RwPathFollowSoft}, privzeto original.
 * Preverba zastoja ({@code checkForStuck}) ostane vanilla 1.12. Stikalo in stevci so staticni,
 * bere jih samo strezniska nit. Pravilo nima odvisnosti od sveta, da je preverjeno z JUnit.
 */
public final class PathFollowSoft {
    public static final int ORIGINAL = 0;
    public static final int ON = 1;
    public static final int MODES = 2;

    /** 1.21.1: naslednja tocka se presodi samo, ce je NPC od trenutne blizje od 2 blokov (kvadrat). */
    public static final double NEAR_SQ = 4.0D;
    /** 1.21.1: trenutna tocka blizje od tega (kvadrat razdalje) sama dovoli test smeri. */
    public static final double CLOSE_SQ = 0.5D;
    /** 1.21.1 {@code Vec3.normalize}: krajsi vektor je nic. */
    static final double NORMALIZE_MIN = 1.0E-5D;

    private static int mode = ORIGINAL;

    /** Mehka sledenja (klici v nacinu 1). */
    static long follows;
    /** Napredovanja, ker je NPC dosegel trenutno tocko (kot 1.12). */
    static long reached;
    /** Napredovanja po testu smeri (NPC je tocko ze presel). */
    static long passed;
    /** Testi smeri, ki jih je vozlisce prepovedalo ({@code canCutCorner}). */
    static long noCut;

    private PathFollowSoft() {
    }

    public static boolean isValidMode(int m) {
        return m >= ORIGINAL && m < MODES;
    }

    public static void setMode(int m) {
        mode = isValidMode(m) ? m : ORIGINAL;
    }

    public static int mode() {
        return mode;
    }

    public static boolean on() {
        return mode == ON;
    }

    public static void reset() {
        follows = 0;
        reached = 0;
        passed = 0;
        noCut = 0;
    }

    public static String counters() {
        return "mehSledenj=" + follows + " mehDoseglo=" + reached + " mehPreslo=" + passed + " mehBrezRezanja=" + noCut;
    }

    /**
     * 1.21.1 {@code canCutCorner}: vozlisca nevarnosti in vrat se ne preskocijo. 1.12 nima
     * {@code WALKABLE_DOOR}; vrata so tu {@code DOOR_*}, kaktus je {@code DANGER_CACTUS}.
     */
    public static boolean canCutCorner(PathNodeType type) {
        return type != PathNodeType.DANGER_FIRE && type != PathNodeType.DAMAGE_FIRE
                && type != PathNodeType.DANGER_CACTUS && type != PathNodeType.DANGER_OTHER
                && type != PathNodeType.DOOR_OPEN && type != PathNodeType.DOOR_WOOD_CLOSED
                && type != PathNodeType.DOOR_IRON_CLOSED;
    }

    /**
     * 1.21.1 {@code shouldTargetNextNodeInDirection} brez {@code canMoveDirectly} (kopenski vrne
     * {@code false}). {@code p} je polozaj NPC-ja ({@code getEntityPosition}), {@code c} spodnja
     * sredina trenutnega vozlisca, {@code n} spodnja sredina naslednjega. Klicatelj zagotovi, da
     * naslednje vozlisce obstaja.
     */
    public static boolean passedCurrent(double px, double py, double pz, double cx, double cy, double cz,
            double nx, double ny, double nz) {
        double ax = cx - px;
        double ay = cy - py;
        double az = cz - pz;
        double d0 = ax * ax + ay * ay + az * az;
        if (!(d0 < NEAR_SQ)) {
            return false;
        }
        double bx = nx - px;
        double by = ny - py;
        double bz = nz - pz;
        double d1 = bx * bx + by * by + bz * bz;
        if (!(d1 < d0) && !(d0 < CLOSE_SQ)) {
            return false;
        }
        double la = Math.sqrt(d0);
        double lb = Math.sqrt(d1);
        if (la < NORMALIZE_MIN || lb < NORMALIZE_MIN) {
            return false;
        }
        return (ax * bx + ay * by + az * bz) / (la * lb) < 0.0D;
    }
}
