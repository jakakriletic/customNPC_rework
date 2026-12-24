package si.ladja.xaerofleet.diorama;

/**
 * How the model view lies over Xaero's flat map. The camera looks north and 50 degrees down. Sea level stays
 * exactly where the flat map has it, and higher ground is drawn {@link #RISE} blocks further up (north) per block of
 * height, so ships, storms and everything else at sea needs no correction.
 *
 * <p>A place on the drawn map is {@code (x, v)} with {@code v = z - RISE * (y - SEA)}, in blocks.</p>
 */
final class Projection {
    static final double PITCH = Math.toRadians(50);
    static final double SIN = Math.sin(PITCH), COS = Math.cos(PITCH);
    static final double RISE = COS / SIN;
    /** Top of the sea: the water surface in block 62. */
    static final double SEA = 63;

    /** Tiles are this many pixels a side. */
    static final int TILE = 512;
    /** Tile heights are kept for every second pixel. */
    static final int HEIGHTS = 256;
    /** The last level drawn from blocks (1 pixel per block); the ones after it are made of smaller tiles. */
    static final int BASE_LEVEL = 3;
    static final int MAX_LEVEL = 8;

    private Projection() { }

    static double v(double z, double y) { return z - RISE * (y - SEA); }
    static double z(double v, double y) { return v + RISE * (y - SEA); }

    /** Side of a tile of this level in blocks. */
    static int blocks(int level) { return 64 << level; }

    /** The level whose pixels are closest to the screen's at this many pixels per block. */
    static int level(double pixelsPerBlock) {
        int level = (int) Math.floor(Math.log(8 / pixelsPerBlock) / Math.log(2) + 0.35);
        return Math.max(0, Math.min(MAX_LEVEL, level));
    }
}
