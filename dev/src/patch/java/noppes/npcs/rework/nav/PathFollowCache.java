package noppes.npcs.rework.nav;

import java.util.Arrays;

/**
 * Stikalo in stevci sledenja poti kopenskega NPC-ja ({@link RwPathNavigateGround}).
 *
 * <p>Profil JFR 8. 10. in M5.10 (boj-500): ~50 % ticka je v vanilla
 * {@code PathNavigate.pathFollow -> PathNavigateGround.isDirectPathBetweenPoints}, ki isto mesto
 * oceni ~3x na klic (M5.0). M5.11 (S14b): posamezne ocene tipa vozlisca se za cas klica pomnijo.
 *
 * <ul>
 *   <li>0 = original ({@code super.isDirectPathBetweenPoints})</li>
 *   <li>1 = M18: {@link WalkWindow}, ocene blokov si NPC-ji delijo do prve spremembe bloka</li>
 *   <li>2 = preverba: original in M18, vrne original, steje neujemanja (samo za scenarij, dvojna cena)</li>
 *   <li>3 = S14b (do M18 nacin 1): original, posamezne ocene tipa vozlisca pomnjene po poziciji za cas
 *       klica; tudi rezerva nacina 1, ce okno ni na voljo</li>
 * </ul>
 * V nacinu 1 gre vsak {@value #SAMPLE}. klic se skozi original; ob prvem neujemanju (drug mod je spremenil
 * vanilla preverbo) se nacin 1 do ponovnega zagona umakne nacinu 3 in to zapise v dnevnik.
 * Do 9. 10. sta bila nacina 1/2 S14 (bloki prek predpomnilnika chunkov) in 3/4 S14b; S14 je bil z
 * A/B v sumu in je odstranjen, S14b je dobil stevilki 1/2. Stevci {@code klicev/ocen/izracunov}
 * so klici v nacinih 1-2, ocene tipa vozlisca in dejanski izracuni (zgresitve pomnilnika).
 * Stanje bere samo strezniska nit.
 *
 * <p>M5.10: neodvisno od nacina lahko steje cas in kandidate sledenja poti ({@link #setTiming}).
 * Merjenje je privzeto izklopljeno; vklopi ga ukaz {@code /rwpath cas 1} (scenarij meritve).
 *
 * <p>M5.11: merjenje steje tudi loceno po nacinu (nacin ob zacetku pathFollow oz. klica) in
 * ticke v vsakem nacinu ({@link #switchMode}), da se nacina primerjata v istem boju z
 * izmenjujocimi se okni.
 */
public final class PathFollowCache {
    public static final int ORIGINAL = 0;
    public static final int WINDOW = 1;
    public static final int VERIFY = 2;
    public static final int NODE_MEMO = 3;
    /** Stevilo nacinov (velikost tabel po nacinu). */
    public static final int MODES = 4;
    static final int SAMPLE = 1024;

    private static int mode = ORIGINAL;
    private static boolean distrust;
    static long calls;
    static long lookups;
    static long misses;
    static long compared;
    static long mismatches;

    /** M5.10: stevilo predalov histograma kandidatov na en pathFollow (zadnji = HIST-1 ali vec). */
    public static final int HIST = 6;
    private static boolean timing;
    static long followCalls;
    static long followNanos;
    static long directCalls;
    static long directNanos;
    static long directTrue;
    static final long[] candidateHist = new long[HIST];
    // M5.11: isto po nacinu
    static final long[] followCallsBy = new long[MODES];
    static final long[] followNanosBy = new long[MODES];
    static final long[] directCallsBy = new long[MODES];
    static final long[] directNanosBy = new long[MODES];
    static final long[] ticksBy = new long[MODES];
    private static int windowStartTick;

    private PathFollowCache() {
    }

    public static boolean isValidMode(int m) {
        return m >= ORIGINAL && m < MODES;
    }

    public static void setMode(int m) {
        mode = isValidMode(m) ? m : ORIGINAL;
    }

    /**
     * M5.11: preklop med tekom; ticki od zadnjega preklopa ali {@link #reset(int)} se pristejejo
     * dosedanjemu nacinu.
     */
    public static void switchMode(int m, int tick) {
        ticksBy[mode] += tick - windowStartTick;
        windowStartTick = tick;
        setMode(m);
    }

    /** Ticki v nacinu m od reset (vkljucno s tekocim oknom, ce je m trenutni nacin). */
    public static long ticksIn(int m, int tick) {
        return ticksBy[m] + (m == mode ? tick - windowStartTick : 0);
    }

    public static int mode() {
        return mode;
    }

    /** A sampled call differed from the original: no more windows until restart. */
    static void distrust() {
        distrust = true;
    }

    static boolean window() {
        return mode == VERIFY || mode == WINDOW && !distrust;
    }

    public static String describe(int m) {
        switch (m) {
            case WINDOW:
                return distrust ? "okno sledenja umaknjeno, pomnjenje tipa vozlisca" : "okno sledenja";
            case VERIFY:
                return "preverba: original in okno sledenja";
            case NODE_MEMO:
                return "pomnjenje tipa vozlisca";
            default:
                return "original";
        }
    }

    /** Reset stevcev; tekoce okno nacina se zacne pri ticku tick. */
    public static void reset(int tick) {
        reset();
        windowStartTick = tick;
    }

    public static void reset() {
        calls = 0;
        lookups = 0;
        misses = 0;
        compared = 0;
        mismatches = 0;
        followCalls = 0;
        followNanos = 0;
        directCalls = 0;
        directNanos = 0;
        directTrue = 0;
        Arrays.fill(candidateHist, 0L);
        Arrays.fill(followCallsBy, 0L);
        Arrays.fill(followNanosBy, 0L);
        Arrays.fill(directCallsBy, 0L);
        Arrays.fill(directNanosBy, 0L);
        Arrays.fill(ticksBy, 0L);
        windowStartTick = 0;
    }

    public static void setTiming(boolean on) {
        timing = on;
    }

    public static boolean timing() {
        return timing;
    }

    /** En pathFollow: trajanje (z vsemi kandidati) in stevilo klicev isDirectPathBetweenPoints. */
    static void recordFollow(int m, long nanos, int candidates) {
        ++followCallsBy[m];
        followNanosBy[m] += nanos;
        ++followCalls;
        followNanos += nanos;
        ++candidateHist[Math.min(Math.max(candidates, 0), HIST - 1)];
    }

    /** En klic isDirectPathBetweenPoints (kandidat) v katerem koli nacinu. */
    static void recordDirect(int m, long nanos, boolean result) {
        ++directCallsBy[m];
        directNanosBy[m] += nanos;
        ++directCalls;
        directNanos += nanos;
        if (result) {
            ++directTrue;
        }
    }

    /** Merjeni klici pathFollow (samo pri vklopljenem merjenju). */
    public static long followCalls() {
        return followCalls;
    }

    public static long followNanos() {
        return followNanos;
    }

    /** Merjeni klici isDirectPathBetweenPoints (kandidati) v katerem koli nacinu. */
    public static long directCalls() {
        return directCalls;
    }

    public static long directNanos() {
        return directNanos;
    }

    /** Kandidati, do katerih je bila prosta pot (pathFollow se pri prvem ustavi). */
    public static long directTrue() {
        return directTrue;
    }

    /** Histogram kandidatov na pathFollow kot "a/b/c/..." (predal i = i kandidatov, zadnji = HIST-1 ali vec). */
    public static String candidateHistogram() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < HIST; ++i) {
            if (i > 0) {
                sb.append('/');
            }
            sb.append(candidateHist[i]);
        }
        return sb.toString();
    }

    /**
     * M5.11: stevci po nacinu kot "m:tickov:sledenj:sledenjNs:kandidatov:kandidatNs" za vsak
     * nacin z vsaj enim tickom ali klicem, loceno s ';' (prazno, ce ni nicesar).
     */
    public static String perMode(int tick) {
        StringBuilder sb = new StringBuilder();
        for (int m = 0; m < MODES; ++m) {
            long t = ticksIn(m, tick);
            if (t == 0 && followCallsBy[m] == 0 && directCallsBy[m] == 0) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(';');
            }
            sb.append(m).append(':').append(t).append(':').append(followCallsBy[m]).append(':').append(followNanosBy[m])
                    .append(':').append(directCallsBy[m]).append(':').append(directNanosBy[m]);
        }
        return sb.toString();
    }

    /** Klici isDirectPathBetweenPoints v nacinih 1-2. */
    public static long calls() {
        return calls;
    }

    /** Ocene tipa vozlisca prek pomnilnika (nacina 1-2). */
    public static long lookups() {
        return lookups;
    }

    /** Dejanski izracuni ocene (zgresitve pomnilnika). */
    public static long misses() {
        return misses;
    }

    public static long compared() {
        return compared;
    }

    public static long mismatches() {
        return mismatches;
    }
}
