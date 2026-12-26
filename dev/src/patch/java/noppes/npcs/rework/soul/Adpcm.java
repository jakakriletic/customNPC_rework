package noppes.npcs.rework.soul;

/** Speech in a quarter of its size: IMA ADPCM, four bits a sample. Every piece starts with its own state, so a lost one harms nothing. */
public final class Adpcm {
    private Adpcm() { }
    private static final int[] STEP = {7, 8, 9, 10, 11, 12, 13, 14, 16, 17, 19, 21, 23, 25, 28, 31, 34, 37, 41, 45, 50, 55, 60, 66, 73, 80, 88, 97, 107, 118, 130, 143, 157, 173, 190, 209, 230, 253, 279, 307, 337, 371, 408, 449, 494, 544, 598, 658, 724, 796, 876, 963, 1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066, 2272, 2499, 2749, 3024, 3327, 3660, 4026, 4428, 4871, 5358, 5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487, 12635, 13899, 15289, 16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767};
    private static final int[] INDEX = {-1, -1, -1, -1, 2, 4, 6, 8};

    /** 16 bit samples, from..to. */
    public static byte[] pack(short[] s, int from, int to) {
        int n = to - from;
        byte[] o = new byte[5 + (n + 1) / 2];
        int v = n > 0 ? s[from] : 0, k = 0;
        // Loud starts need a coarse step at once.
        if (n > 1) { int d = Math.abs(s[from + 1] - v); while (k < 80 && STEP[k] < d) { k++; } }
        o[0] = (byte) (v >> 8); o[1] = (byte) v; o[2] = (byte) k; o[3] = (byte) (n >> 8); o[4] = (byte) n;
        for (int i = 0; i < n; i++) {
            int d = s[from + i] - v, c = 0, st = STEP[k], q = st >> 3;
            if (d < 0) { c = 8; d = -d; }
            if (d >= st) { c |= 4; d -= st; q += st; }
            if (d >= st >> 1) { c |= 2; d -= st >> 1; q += st >> 1; }
            if (d >= st >> 2) { c |= 1; q += st >> 2; }
            v = clip((c & 8) != 0 ? v - q : v + q);
            k = Math.max(0, Math.min(88, k + INDEX[c & 7]));
            o[5 + i / 2] |= (byte) ((i & 1) == 0 ? c << 4 : c);
        }
        return o;
    }
    public static short[] open(byte[] b) {
        if (b.length < 5) { return new short[0]; }
        int v = (short) ((b[0] & 255) << 8 | b[1] & 255), k = Math.min(88, b[2] & 127), n = Math.min((b[3] & 255) << 8 | b[4] & 255, (b.length - 5) * 2);
        short[] s = new short[n];
        for (int i = 0; i < n; i++) {
            int c = (i & 1) == 0 ? b[5 + i / 2] >> 4 & 15 : b[5 + i / 2] & 15, st = STEP[k], q = st >> 3;
            if ((c & 4) != 0) { q += st; }
            if ((c & 2) != 0) { q += st >> 1; }
            if ((c & 1) != 0) { q += st >> 2; }
            v = clip((c & 8) != 0 ? v - q : v + q);
            k = Math.max(0, Math.min(88, k + INDEX[c & 7]));
            s[i] = (short) v;
        }
        return s;
    }
    private static int clip(int v) { return Math.max(-32768, Math.min(32767, v)); }
}
