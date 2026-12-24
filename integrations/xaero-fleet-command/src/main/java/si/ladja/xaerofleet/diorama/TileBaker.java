package si.ladja.xaerofleet.diorama;

/**
 * Draws one tile by following lines of sight through the columns of blocks. A line of sight never changes its x:
 * it goes north and down through a wall of columns, four of them for each pixel. What it meets is lit by a low sun
 * from the west, by as much sky as it sees, and darker in corners; edges get a thin dark line behind them.
 *
 * <p>The lighting model, its constants, the clear water and the outlines follow Diorama's TileBaker and Lighting
 * (MIT, Copyright (c) 2026 Dara Adedeji).</p>
 */
final class TileBaker {
    /** Where the four lines of sight of a pixel are. */
    private static final double[][] SAMPLES = {{0.375, 0.125}, {0.875, 0.375}, {0.125, 0.625}, {0.625, 0.875}};
    private static final double[][] SUN_JITTER = {{0.03, -0.02}, {-0.02, 0.03}, {0.02, 0.02}, {-0.03, -0.03}};
    private static final double SUN_X, SUN_Y, SUN_Z;
    private static final double SHADOW_DISTANCE = 40, SKY_REACH = 12;
    private static final double[][] SKY = new double[13][];
    private static final double[] SKY_WEIGHT = new double[13];
    private static final double SKY_TOTAL;

    private static final float SATURATION = 1.18F, EXPOSURE = 1.5F, OUTLINE = 0.38F, SKY_OCCLUSION = 0.85F;
    private static final float AMBIENT = 0.34F, SUN = 0.62F, HEIGHT_SHADE = 0.22F, CORNERS = 1.5F, FACING = 0.82F;
    private static final float[] SUN_TINT = {1.14F, 1.0F, 0.8F}, SHADOW_TINT = {0.74F, 0.86F, 1.18F};
    private static final float KNEE = 0.62F;
    private static final float[] AO = {0.6F, 0.74F, 0.87F, 1F};
    private static final float OUTLINE_DEPTH = 1.5F, OUTLINE_WATER_FADE = 6;
    /** A little brightness from block to block, so that a field is not a flat sheet. */
    private static final float VARIATION = 0.035F;
    /** Lines of sight that leave the known world below this height show nothing instead of what is behind. */
    private static final double EDGE = 56;

    static {
        double el = Math.toRadians(38);
        SUN_X = -0.878 * Math.cos(el);
        SUN_Y = Math.sin(el);
        SUN_Z = 0.479 * Math.cos(el);
        double total = 0;
        for (int i = 0; i < 13; i++) {
            if (i == 12) { SKY[i] = new double[] {0, 1, 0}; SKY_WEIGHT[i] = 1.5; total += 1.5; break; }
            double e = Math.toRadians(i < 6 ? 25 : 55), a = Math.toRadians((i % 6) * 60 + (i < 6 ? 15 : 45));
            SKY[i] = new double[] {Math.cos(a) * Math.cos(e), Math.sin(e), Math.sin(a) * Math.cos(e)};
            SKY_WEIGHT[i] = Math.sin(e);
            total += SKY_WEIGHT[i];
        }
        SKY_TOTAL = total;
    }

    /** Where the baker gets its columns; null where nothing is known. */
    interface Source { ColumnChunk chunk(int cx, int cz); }

    private final TileKey key;
    private final int cx0, cz0, cw, cd;
    private final ColumnChunk[] grid;
    private final int maxTop;

    // what the last line of sight met
    private boolean hitTop;
    private int hitY, hitZ;
    private double atY, atZ;
    private long hitLook;
    private long water, glass;
    private int waterY, waterZ;
    private double waterAtY, waterAtZ;

    /** The light on faces already met, by position; one tile sees most faces many times. */
    private static final int FACES = 1 << 12;
    private final long[] faceKey = new long[FACES];
    private final float[][] faces = new float[FACES][];

    private final float[] rgb = new float[3];

    private TileBaker(TileKey key, Source source) {
        this.key = key;
        int size = Projection.blocks(key.level);
        int x0 = key.minX(), v0 = key.minV();
        cx0 = x0 - 32 >> 4;
        cw = (x0 + size + 16 >> 4) - cx0 + 1;
        cz0 = (int) Math.floor(Projection.z(v0, 0)) - 13 >> 4;
        cd = ((int) Math.ceil(Projection.z(v0 + size, 256)) + 18 >> 4) - cz0 + 1;
        grid = new ColumnChunk[cw * cd];
        int max = -1;
        for (int z = 0; z < cd; z++) for (int x = 0; x < cw; x++) {
            ColumnChunk c = source.chunk(cx0 + x, cz0 + z);
            grid[z * cw + x] = c;
            if (c != null) max = Math.max(max, c.maxTop);
        }
        maxTop = max;
        java.util.Arrays.fill(faceKey, Long.MIN_VALUE);
    }

    /** Draws the tile; only for levels up to {@link Projection#BASE_LEVEL}. */
    static Tile bake(TileKey key, Source source, long stamp) {
        return new TileBaker(key, source).draw(stamp);
    }

    private Tile draw(long stamp) {
        int side = Projection.TILE;
        if (maxTop < 0) return new Tile(key, null, null, true, stamp);
        int ppb = 8 >> key.level, w = side + 2, h = side + 2;
        double px = 1.0 / ppb;
        int minX = key.minX(), minV = key.minV();
        int[] pixels = new int[w * h];
        float[] depth = new float[w * h], deep = new float[w * h];
        java.util.Arrays.fill(depth, Float.NaN);
        byte[] heights = new byte[Projection.HEIGHTS * Projection.HEIGHTS];
        boolean any = false, gaps = false;
        float[] acc = new float[8 * 5];
        for (int bx = minX - 1; bx <= minX + side / ppb; bx++) {
            int from = Math.max(0, (bx - minX) * ppb + 1), to = Math.min(w, (bx - minX + 1) * ppb + 1), lanes = to - from;
            for (int row = 0; row < h; row++) {
                java.util.Arrays.fill(acc, 0);
                int known = 0;
                float height = 0;
                for (int s = 0; s < 4; s++) {
                    double v = minV + (row - 1 + SAMPLES[s][1]) * px;
                    if (!trace(bx, v)) continue;
                    known++;
                    double seenY = water != 0 ? waterAtY : atY;
                    height = Math.max(height, (float) seenY);
                    float d = (float) (-atY * Projection.SIN - atZ * Projection.COS);
                    float under = water != 0 ? (float) ((waterAtY - atY) / Projection.SIN) : 0;
                    for (int l = 0; l < lanes; l++) {
                        double fx = (from + l - 1 + SAMPLES[s][0]) * px - (bx - minX);
                        shade(bx, fx, s, under);
                        acc[l * 5] += rgb[0];
                        acc[l * 5 + 1] += rgb[1];
                        acc[l * 5 + 2] += rgb[2];
                        acc[l * 5 + 3] += d;
                        acc[l * 5 + 4] += under;
                    }
                }
                if (known < 4) gaps = true;
                if (known == 0) continue;
                any = true;
                for (int l = 0; l < lanes; l++) {
                    int i = row * w + from + l;
                    pixels[i] = known * 255 / 4 << 24 | grade(acc[l * 5] / known, acc[l * 5 + 1] / known, acc[l * 5 + 2] / known);
                    depth[i] = acc[l * 5 + 3] / known;
                    deep[i] = acc[l * 5 + 4] / known;
                    int ix = from + l - 1, iy = row - 1;
                    if ((ix | iy) >= 0 && ix < side && iy < side && (ix & 1) == 0 && (iy & 1) == 0) {
                        heights[(iy >> 1) * Projection.HEIGHTS + (ix >> 1)] = (byte) Math.max(1, Math.min(255, Math.round(height)));
                    }
                }
            }
        }
        if (!any) return new Tile(key, null, null, true, stamp);
        // Far out every bush would get its ring: the lines grow fainter with distance.
        float line = OUTLINE * (key.level >= 3 ? 0.55F : key.level == 2 ? 0.8F : 1F);
        int[] out = new int[side * side];
        for (int y = 0; y < side; y++) for (int x = 0; x < side; x++) {
            int i = (y + 1) * w + x + 1, p = pixels[i];
            float here = depth[i] - OUTLINE_DEPTH;
            if (p != 0 && (depth[i - 1] < here || depth[i + 1] < here || depth[i - w] < here || depth[i + w] < here)) {
                float keep = 1 - line * (deep[i] == 0 ? 1 : (float) Math.exp(-deep[i] / OUTLINE_WATER_FADE));
                p = p & 0xFF000000 | Math.round((p >> 16 & 255) * keep) << 16 | Math.round((p >> 8 & 255) * keep) << 8
                        | Math.round((p & 255) * keep);
            }
            out[y * side + x] = p;
        }
        return new Tile(key, out, heights, gaps, stamp);
    }

    private static int grade(float r, float g, float b) {
        float l = luminance(r, g, b);
        return Look.srgb(knee((l + (r - l) * SATURATION) * EXPOSURE)) << 16
                | Look.srgb(knee((l + (g - l) * SATURATION) * EXPOSURE)) << 8
                | Look.srgb(knee((l + (b - l) * SATURATION) * EXPOSURE));
    }

    /** Eases bright light toward white instead of cutting it off, so that snow keeps its hills. */
    private static float knee(float c) {
        return c <= KNEE ? c : KNEE + (1 - KNEE) * (float) (1 - Math.exp(-(c - KNEE) / (1 - KNEE)));
    }

    private static float luminance(float r, float g, float b) { return 0.2126F * r + 0.7152F * g + 0.0722F * b; }

    private ColumnChunk chunk(int x, int z) {
        int cx = (x >> 4) - cx0, cz = (z >> 4) - cz0;
        return cx < 0 || cz < 0 || cx >= cw || cz >= cd ? null : grid[cz * cw + cx];
    }

    /** Follows one line of sight; false if it leaves the known world. */
    private boolean trace(int x, double v) {
        water = glass = 0;
        double yHi = maxTop + 1;
        int bz = (int) Math.floor(Projection.z(v, yHi));
        while (true) {
            ColumnChunk c = chunk(x, bz);
            int north = bz & ~15;
            double yOut = Projection.SEA + (north - v) / Projection.RISE;
            if (c == null) {
                // Past the edge of the world as we know it, the cut through the ground shows a little.
                if (yHi <= EDGE || yOut <= 0) return false;
                bz = north - 1;
                yHi = Math.min(yHi, yOut);
                continue;
            }
            if (c.maxTop + 1 <= yOut) {
                bz = north - 1;
                yHi = Math.min(yHi, yOut);
                if (yHi <= 0) return false;
                continue;
            }
            for (; bz >= north; bz--) {
                double yLo = Projection.SEA + (bz - v) / Projection.RISE;
                int i = (bz & 15) << 4 | x & 15;
                for (int r = c.start[i], end = c.start[i + 1]; r < end; r++) {
                    int top = (c.top[r] & 255) + 1, bot = c.bot[r] & 255;
                    if (bot >= yHi) continue;
                    if (top <= yLo) break;
                    long look = c.palette[c.look[r] & 255];
                    boolean above = top < yHi + 1e-6;   // a line of sight that just touches the edge sees the top
                    double y = above ? top : yHi;
                    int by = (int) Math.ceil(y) - 1;
                    int kind = Look.kind(look);
                    if (kind == Look.WATER) {
                        if (water == 0) {
                            water = look;
                            waterY = by;
                            waterZ = bz;
                            waterAtY = y;
                            waterAtZ = above ? Projection.z(v, y) : bz + 1;
                        }
                        continue;
                    }
                    if (kind == Look.GLASS) {
                        if (glass == 0) glass = look;
                        continue;
                    }
                    hitTop = above;
                    hitY = by;
                    hitZ = bz;
                    atY = y;
                    atZ = above ? Projection.z(v, y) : bz + 1;
                    hitLook = look;
                    return true;
                }
                yHi = Math.min(yHi, yLo);
                if (yHi <= 0) return false;
            }
        }
    }

    /** Whether something opaque fills this place. */
    private boolean occludes(int x, int y, int z) {
        ColumnChunk c = chunk(x, z);
        if (c == null || y > c.maxTop) return false;
        int i = (z & 15) << 4 | x & 15;
        for (int r = c.start[i], end = c.start[i + 1]; r < end; r++) {
            if (y > (c.top[r] & 255)) return false;
            if (y >= (c.bot[r] & 255)) return Look.solid(Look.kind(c.palette[c.look[r] & 255]));
        }
        return false;
    }

    /** Whether something opaque stands within {@code reach} from here in this (upward) direction. */
    private boolean blocked(double ox, double oy, double oz, double dx, double dy, double dz, double reach) {
        ox += dx * 1e-4;
        oz += dz * 1e-4;
        int x = (int) Math.floor(ox), z = (int) Math.floor(oz);
        int sx = dx > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
        double perX = dx == 0 ? 1e9 : Math.abs(1 / dx), perZ = dz == 0 ? 1e9 : Math.abs(1 / dz);
        double nextX = dx == 0 ? 1e9 : (dx > 0 ? x + 1 - ox : ox - x) * perX;
        double nextZ = dz == 0 ? 1e9 : (dz > 0 ? z + 1 - oz : oz - z) * perZ;
        double y0 = oy;
        while (true) {
            double t = Math.min(reach, Math.min(nextX, nextZ));
            double y1 = oy + dy * t;
            ColumnChunk c = chunk(x, z);
            if (c != null && y0 < c.maxTop + 1) {
                int i = (z & 15) << 4 | x & 15;
                for (int r = c.start[i], end = c.start[i + 1]; r < end; r++) {
                    if ((c.top[r] & 255) + 1 <= y0) break;
                    if ((c.bot[r] & 255) >= y1) continue;
                    if (Look.solid(Look.kind(c.palette[c.look[r] & 255]))) return true;
                }
            }
            if (t >= reach || y1 > maxTop + 1) return false;
            if (nextX < nextZ) { x += sx; nextX += perX; } else { z += sz; nextZ += perZ; }
            y0 = y1;
        }
    }

    private float sky(double x, double y, double z) {
        double open = 0;
        for (int i = 0; i < 13; i++) {
            if (!blocked(x, y, z, SKY[i][0], SKY[i][1], SKY[i][2], SKY_REACH)) open += SKY_WEIGHT[i];
        }
        return (float) (open / SKY_TOTAL);
    }

    private boolean shadowed(double x, double y, double z, int sample) {
        return blocked(x, y, z, SUN_X + SUN_JITTER[sample][0], SUN_Y, SUN_Z + SUN_JITTER[sample][1], SHADOW_DISTANCE);
    }

    private static float corner(boolean a, boolean b, boolean diagonal) {
        return a && b ? AO[0] : AO[3 - (a ? 1 : 0) - (b ? 1 : 0) - (diagonal ? 1 : 0)];
    }

    /** Corner shade (0..3), open sky (4..7) at the face's corners, and its own brightness (8). */
    private float[] face(int x, int y, int z, boolean top) {
        long k = ((long) (x & 0xFFFFFF) << 33 | (long) (z & 0xFFFFFF) << 9 | (long) y << 1) ^ (top ? 1 : 0);
        int slot = (int) ((k * 0x9E3779B97F4A7C15L) >>> 52);
        if (faceKey[slot] == k) return faces[slot];
        float[] f = faces[slot] == null ? faces[slot] = new float[9] : faces[slot];
        faceKey[slot] = k;
        if (top) {
            int u = y + 1;
            boolean n = occludes(x, u, z - 1), s = occludes(x, u, z + 1), w = occludes(x - 1, u, z), e = occludes(x + 1, u, z);
            f[0] = corner(w, n, occludes(x - 1, u, z - 1));
            f[1] = corner(e, n, occludes(x + 1, u, z - 1));
            f[2] = corner(w, s, occludes(x - 1, u, z + 1));
            f[3] = corner(e, s, occludes(x + 1, u, z + 1));
        } else {
            int q = z + 1;
            boolean n = occludes(x, y + 1, q), s = occludes(x, y - 1, q), w = occludes(x - 1, y, q), e = occludes(x + 1, y, q);
            f[0] = corner(w, n, occludes(x - 1, y + 1, q));
            f[1] = corner(e, n, occludes(x + 1, y + 1, q));
            f[2] = corner(w, s, occludes(x - 1, y - 1, q));
            f[3] = corner(e, s, occludes(x + 1, y - 1, q));
        }
        if (key.level >= 2) {
            // A face is a pixel or two here: once in its middle is enough.
            f[4] = f[5] = f[6] = f[7] = top ? sky(x + 0.5, y + 1.001, z + 0.5) : sky(x + 0.5, y + 0.5, z + 1.001);
        } else if (top) {
            f[4] = sky(x + 0.001, y + 1.001, z + 0.001);
            f[5] = sky(x + 0.999, y + 1.001, z + 0.001);
            f[6] = sky(x + 0.001, y + 1.001, z + 0.999);
            f[7] = sky(x + 0.999, y + 1.001, z + 0.999);
        } else {
            f[4] = sky(x + 0.001, y + 0.999, z + 1.001);
            f[5] = sky(x + 0.999, y + 0.999, z + 1.001);
            f[6] = sky(x + 0.001, y + 0.001, z + 1.001);
            f[7] = sky(x + 0.999, y + 0.001, z + 1.001);
        }
        f[8] = 1 + VARIATION * noise(x, y, z);
        return f;
    }

    private static float noise(int x, int y, int z) {
        int h = x * 73856093 ^ y * 19349663 ^ z * 83492791;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        h ^= h >>> 15;
        return (h & 0xFFFF) / 32767.5F - 1;
    }

    private static float bilinear(float[] f, int o, double fx, double fy) {
        double a = f[o] + (f[o + 1] - f[o]) * fx, b = f[o + 2] + (f[o + 3] - f[o + 2]) * fx;
        return (float) (a + (b - a) * fy);
    }

    private static float heightShade(double y) {
        return 1 + HEIGHT_SHADE * (float) Math.max(-1, Math.min(1, (y - 64) / 64));
    }

    /** Colour of what the last line of sight met, at {@code fx} across the block, into {@link #rgb}. */
    private void shade(int x, double fx, int sample, float under) {
        float[] f = face(x, hitY, hitZ, hitTop);
        int albedo = hitTop ? Look.top(hitLook) : Look.side(hitLook);
        double fy = hitTop ? atZ - hitZ : 1 - (atY - hitY);
        float ao = bilinear(f, 0, fx, fy), sky = bilinear(f, 4, fx, fy);
        float aoSun = Math.max(0, 1 - CORNERS * (1 - ao)), aoSky = Math.min(ao, aoSun);
        double lambert = hitTop ? 1 : SUN_Z / SUN_Y;
        float direct = aoSun <= 0 || shadowed(x + fx, hitTop ? atY + 1e-3 : atY, hitTop ? atZ : hitZ + 1 + 1e-3, sample)
                ? 0 : (float) (SUN * lambert) * aoSun;
        float ambient = AMBIENT * aoSky * (1 - SKY_OCCLUSION * (1 - (0.15F + 0.85F * sky)));
        float shade = heightShade(atY) * (hitTop ? 1 : FACING), glow = 0;
        int level = Look.level(hitLook);
        if (level > 0) glow = (0.35F + level / 15F * 0.85F) * (hitTop ? 1 : FACING);
        float r = Look.linear(albedo >> 16) * f[8] * Math.max(glow, (ambient * SHADOW_TINT[0] + direct * SUN_TINT[0]) * shade);
        float g = Look.linear(albedo >> 8) * f[8] * Math.max(glow, (ambient * SHADOW_TINT[1] + direct * SUN_TINT[1]) * shade);
        float b = Look.linear(albedo) * f[8] * Math.max(glow, (ambient * SHADOW_TINT[2] + direct * SUN_TINT[2]) * shade);
        if (water != 0) {
            f = face(x, waterY, waterZ, true);
            sky = bilinear(f, 4, fx, Math.max(0, Math.min(1, waterAtZ - waterZ)));
            float light = AMBIENT * (1 - SKY_OCCLUSION * (1 - (0.15F + 0.85F * sky)))
                    + (shadowed(x + fx, waterAtY + 1e-3, waterAtZ, sample) ? 0 : SUN);
            light *= heightShade(waterY + 1);
            int c = Look.top(water);
            float wr = Look.linear(c >> 16), wg = Look.linear(c >> 8), wb = Look.linear(c);
            // Light through water loses the colours the water does not have, red first: shallows over sand turn
            // turquoise, and the floor fades into the water's own colour a few blocks down.
            // Even a puddle has to look wet on a map, so the first bit of colour comes at once.
            under += 1.3F;
            float peak = Math.max(1e-4F, Math.max(wr, Math.max(wg, wb)));
            float tr = (float) Math.exp(-under * (0.45 * (1 - wr / peak) + 0.16));
            float tg = (float) Math.exp(-under * (0.45 * (1 - wg / peak) + 0.16));
            float tb = (float) Math.exp(-under * (0.45 * (1 - wb / peak) + 0.16));
            float dark = light * (float) (0.3 + 0.7 * Math.exp(-under / 18));
            float l = luminance(wr, wg, wb);
            r = r * tr + Math.max(0, l + (wr - l) * 1.2F) * dark * (1 - tr);
            g = g * tg + Math.max(0, l + (wg - l) * 1.2F) * dark * (1 - tg);
            b = b * tb + Math.max(0, l + (wb - l) * 1.2F) * dark * (1 - tb);
        }
        if (glass != 0) {
            int c = Look.top(glass);
            r = r * 0.68F + Look.linear(c >> 16) * 0.32F * 0.8F;
            g = g * 0.68F + Look.linear(c >> 8) * 0.32F * 0.85F;
            b = b * 0.68F + Look.linear(c) * 0.32F * 0.9F;
        }
        rgb[0] = r;
        rgb[1] = g;
        rgb[2] = b;
    }
}
