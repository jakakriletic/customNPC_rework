package noppes.npcs.rework.soul;

/** Hears in an open microphone where speech begins and ends. Fed with fiftieths of a second at {@link Voice#RATE}. */
public final class Gate {
    public static final int FRAME = Voice.RATE / 50;
    public static final int NOTHING = 0, BEGINS = 1, GOES_ON = 2, ENDS = 3, WAS_NOTHING = 4;
    /** Silence that ends a sentence: people stop to think within one. */
    private static final int HANG = 45, LONG = 50 * 37;
    private double floor = -1;
    private int bits, silent, loud, length;
    private boolean on;
    /** How loud the last frame was. */
    public double level;

    public int feed(short[] s, int from) {
        double q = 0;
        for (int i = 0; i < FRAME; i++) { q += (double) s[from + i] * s[from + i]; }
        double e = level = Math.sqrt(q / FRAME);
        if (floor < 0) { floor = Math.min(e, 200); }
        // The noise of the room is what remains when nobody speaks: it falls at once and rises slowly.
        floor += (e - floor) * (e < floor ? 0.2 : on ? 0.0008 : 0.004);
        boolean l = e > (on ? Math.max(45, floor * 1.9) : Math.max(70, floor * 3.2));
        if (!on) {
            bits = bits << 1 & 1023 | (l ? 1 : 0);
            // A click of a key or the mouse is shorter than any syllable.
            if (Integer.bitCount(bits) < 6) { return NOTHING; }
            on = true; silent = 0; loud = 6; length = 0;
            return BEGINS;
        }
        length++;
        if (l) { silent = 0; loud++; } else { silent++; }
        if (silent < HANG && length < LONG) { return GOES_ON; }
        on = false; bits = 0;
        return loud < 9 ? WAS_NOTHING : ENDS;
    }
    public boolean on() { return on; }
    public void reset() { on = false; bits = 0; }
}
