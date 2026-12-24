package si.ladja.xaerofleet.diorama;

/** How one block looks on the map, packed in a long: kind (4 bits), glow or cover (4), colour from above (24), from the side (24). */
final class Look {
    static final int AIR = 0, SOLID = 1, LEAVES = 2, WATER = 3, LAVA = 4, GLASS = 5;
    /** Not a shape of its own: colours the top of the block below, as much as its cover says (0..15). */
    static final int COVER = 6;

    private static final float[] TO_LINEAR = new float[256];
    private static final byte[] TO_SRGB = new byte[4096];

    static {
        for (int i = 0; i < 256; i++) {
            double c = i / 255.0;
            TO_LINEAR[i] = (float) (c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4));
        }
        for (int i = 0; i < 4096; i++) {
            double c = i / 4095.0;
            TO_SRGB[i] = (byte) Math.round(255 * (c <= 0.0031308 ? c * 12.92 : 1.055 * Math.pow(c, 1 / 2.4) - 0.055));
        }
    }

    private Look() { }

    static long of(int kind, int level, int top, int side) {
        return (long) kind << 52 | (long) (level & 15) << 48 | (long) (top & 0xFFFFFF) << 24 | side & 0xFFFFFF;
    }
    static int kind(long look) { return (int) (look >>> 52) & 15; }
    static int level(long look) { return (int) (look >>> 48) & 15; }
    static int top(long look) { return (int) (look >>> 24) & 0xFFFFFF; }
    static int side(long look) { return (int) look & 0xFFFFFF; }

    /** Blocks light and sight completely. */
    static boolean solid(int kind) { return kind == SOLID || kind == LEAVES || kind == LAVA; }

    static float linear(int srgb) { return TO_LINEAR[srgb & 255]; }

    static int srgb(float linear) {
        int i = (int) (linear * 4095 + 0.5F);
        return TO_SRGB[i < 0 ? 0 : i > 4095 ? 4095 : i] & 255;
    }

    /** {@code look} with {@code cover} lying on it. */
    static long covered(long look, long cover) {
        float f = level(cover) / 15F;
        // A full cover, like snow, hangs over the rim and lightens the side too.
        return of(kind(look), level(look), mix(top(look), top(cover), f), f < 1 ? side(look) : mix(side(look), top(cover), 0.4F));
    }

    private static int mix(int a, int b, float f) {
        int mixed = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            mixed = mixed << 8 | srgb(linear(a >> shift) * (1 - f) + linear(b >> shift) * f);
        }
        return mixed;
    }
}
