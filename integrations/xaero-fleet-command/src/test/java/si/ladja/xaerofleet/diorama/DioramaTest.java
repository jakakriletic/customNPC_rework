package si.ladja.xaerofleet.diorama;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

public class DioramaTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();
    private static final LookSource LOOKS = new PlainLooks();
    private static final int STONE = 1, GRASS = 2, WATER = 9, LOG = 17, LEAVES = 18, SNOW = 78, PLANKS = 5;

    /** Stone below, one block of grass at 63, with changes on top. */
    private static ColumnChunk chunk(int... xyzState) {
        Map<Integer, Integer> set = new HashMap<>();
        for (int i = 0; i < xyzState.length; i += 4) set.put(xyzState[i + 1] << 8 | xyzState[i + 2] << 4 | xyzState[i], xyzState[i + 3]);
        return new VoxelChunk() {
            @Override int height() { return 127; }
            @Override int state(int x, int y, int z) {
                Integer s = set.get(y << 8 | z << 4 | x);
                return s != null ? s : y < 63 ? STONE : y == 63 ? GRASS : 0;
            }
            @Override int biome(int x, int z) { return 1; }
        }.build(LOOKS);
    }

    @Test public void columnsKeepTheirShapeAndRoundTrip() throws Exception {
        // A tree at 5,5 and snow at 1,1; the snow colours the grass and is no block of its own.
        ColumnChunk c = chunk(5, 64, 5, LOG, 5, 65, 5, LOG, 5, 66, 5, LEAVES, 1, 64, 1, SNOW);
        int tree = 5 << 4 | 5, snow = 1 << 4 | 1;
        assertEquals(66, c.maxTop);
        assertEquals(66, c.top[c.start[tree]] & 255);
        assertEquals(Look.LEAVES, Look.kind(c.palette[c.look[c.start[tree]]]));
        assertEquals(63, c.top[c.start[snow]] & 255);
        assertEquals(0xF0FAFA, Look.top(c.palette[c.look[c.start[snow]]]));
        assertEquals("ground reaches the bottom", 0, c.bot[c.start[1] - 1]);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        c.write(new DataOutputStream(out));
        ColumnChunk back = ColumnChunk.read(new DataInputStream(new ByteArrayInputStream(out.toByteArray())));
        assertTrue(back.sameAs(c));
        assertFalse(chunk().sameAs(c));
    }

    @Test public void somethingAfloatDoesNotGrowRoots() {
        // Open sea with a raft over the whole chunk's corner.
        ColumnChunk c = new VoxelChunk() {
            @Override int height() { return 79; }
            @Override int state(int x, int y, int z) { return y < 30 ? STONE : y < 63 ? WATER : y < 65 ? PLANKS : 0; }
            @Override int biome(int x, int z) { return 0; }
        }.build(LOOKS);
        for (int i = 0; i < 256; i++) {
            assertEquals(64, c.top[c.start[i]] & 255);
            assertEquals(63, c.bot[c.start[i]] & 255);
            assertEquals(Look.WATER, Look.kind(c.palette[c.look[c.start[i] + 1]]));
        }
    }

    @Test public void highThingsStandNorthOfTheirPlaceAndPickingFindsThem() {
        ColumnChunk flat = chunk();
        int[] tower = new int[20 * 4];
        for (int i = 0; i < 20; i++) { tower[i * 4] = 8; tower[i * 4 + 1] = 64 + i; tower[i * 4 + 2] = 8; tower[i * 4 + 3] = STONE; }
        ColumnChunk with = chunk(tower);
        TileKey key = new TileKey(0, 0, 0);
        TileBaker.Source plain = (x, z) -> flat, built = (x, z) -> x == 0 && z == 2 ? with : flat;
        Tile a = TileBaker.bake(key, plain, 7), b = TileBaker.bake(key, built, 7);
        assertFalse(a.gaps);
        assertEquals(7, a.stamp);
        // Grass everywhere: one colour within the little brightness from block to block, seen at its top, 64.
        for (byte h : a.heights) assertEquals(64, h);
        for (int p : a.argb) assertTrue(Integer.toHexString(p), p >>> 24 == 255 && (p >> 8 & 255) > (p >> 16 & 255) && (p >> 16 & 255) > (p & 255));
        // The top of the tower: 84 high, at z 40.5.
        double v = Projection.v(40.5, 84);
        assertTrue(v > 16 && v < 40);
        int row = (int) (v * 4), column = (int) (8.5 * 4);
        assertEquals(84, b.heights[row * 256 + column]);
        assertEquals(40.5, Projection.z(row / 4.0, 84), 0.3);
        // Its south face below, and untouched ground beside it on the sunny side.
        assertEquals(74, b.heights[(int) (Projection.v(41, 74) * 4) * 256 + column], 1);
        assertEquals(64, b.heights[row * 256 + 4 * 4]);
        // Its shadow falls to the east and a little north.
        int y = (int) (Projection.v(38.4, 64) * 8);
        assertTrue("shadow", green(b, 8 * 12, y) < green(a, 8 * 12, y) * 0.8);
        assertEquals("sun", green(a, 8 * 4, y), green(b, 8 * 4, y), 12);
    }
    private static int green(Tile t, int x, int y) { return t.argb[y * 512 + x] >> 8 & 255; }

    @Test public void unknownLandIsTransparent() {
        ColumnChunk flat = chunk();
        Tile none = TileBaker.bake(new TileKey(3, 0, 0), (x, z) -> null, 0);
        assertTrue(none.empty() && none.gaps);
        Tile half = TileBaker.bake(new TileKey(3, 0, 0), (x, z) -> x < 16 ? flat : null, 0);
        assertTrue(half.gaps);
        assertEquals(255, half.argb[256 * 512 + 100] >>> 24);
        assertEquals(0, half.argb[256 * 512 + 400]);
    }

    @Test public void tilesAreSavedAndJoined() throws Exception {
        ColumnChunk flat = chunk();
        Tile t = TileBaker.bake(new TileKey(3, 0, 0), (x, z) -> flat, 42);
        File f = new File(folder.getRoot(), "3/0_0.tile");
        t.save(f);
        Tile back = Tile.load(t.key, f);
        assertArrayEquals(t.argb, back.argb);
        assertArrayEquals(t.heights, back.heights);
        assertEquals(42, back.stamp);
        Tile joined = Tile.join(new TileKey(4, 0, 0), new Tile[] {t, null, null, null});
        assertTrue(joined.gaps);
        assertEquals(0, joined.argb[300]);
        assertEquals(255, joined.argb[10 * 512 + 10] >>> 24);
        assertEquals(64, joined.heights[10 * 256 + 10]);
        assertNull(Tile.load(t.key, new File(folder.getRoot(), "none")));
    }

    /** A region as Xaero writes it (version 8), one chunk: grass at 70, a pond, snow on it, a tree crown. */
    private File xaero() throws Exception {
        File f = folder.newFile("0_0.zip");
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(f))) {
            z.putNextEntry(new ZipEntry("region.xaero"));
            DataOutputStream d = new DataOutputStream(z);
            d.write(255);
            d.writeInt(8);
            d.write(0);
            for (int c = 0; c < 16; c++) {
                if (c != 1) { d.writeInt(-1); continue; }
                for (int x = 0; x < 16; x++) for (int q = 0; q < 16; q++) {
                    int biome = 1048576;
                    if (x == 3) { d.writeInt(1 | biome | 60 << 12 | 2 | 16777216); d.writeInt(12); d.write(62); d.write(1); d.writeInt(0); }
                    else if (x == 6) { d.writeInt(1 | biome | 71 << 12); d.writeInt(SNOW); }
                    else if (x == 9) { d.writeInt(1 | biome | 80 << 12); d.writeInt(LEAVES); }
                    else d.writeInt(biome | 70 << 12);
                    d.write(1);
                }
                d.write(1);
                d.writeInt(Integer.MAX_VALUE);
                d.write(0);
            }
            z.closeEntry();
        }
        return f;
    }

    @Test public void readsXaerosRegions() throws Exception {
        ColumnChunk[] all = XaeroRegion.read(xaero(), LOOKS);
        assertNull(all[0]);
        ColumnChunk c = all[1 << 5];
        assertNotNull("i counts x, j counts z: the second chunk is south of the first", c);
        int s = c.start[3];
        assertEquals(62, c.top[s]);
        assertEquals(61, c.bot[s]);
        assertEquals(Look.WATER, Look.kind(c.palette[c.look[s]]));
        assertEquals(60, c.top[s + 1]);
        s = c.start[6];
        assertEquals("snow lies on the grass", 70, c.top[s]);
        assertEquals(0xF0FAFA, Look.top(c.palette[c.look[s]]));
        s = c.start[9];
        assertEquals(80, c.top[s]);
        assertEquals(Look.LEAVES, Look.kind(c.palette[c.look[s]]));
        assertEquals("ground under the crown", 70, c.top[s + 1]);
        assertEquals(0, c.bot[c.start[10] - 1]);
    }

    /** The whole path: blocks arrive, a far-out tile is asked for, and it shows them; a change is drawn again. */
    @Test public void spaceDrawsWhatArrives() throws Exception {
        MapSpace.Archive nothing = new MapSpace.Archive() {
            @Override public Set<Long> list() { return Collections.emptySet(); }
            @Override public long stamp(int rx, int rz) { return 0; }
            @Override public ColumnChunk[] read(int rx, int rz, LookSource looks) { return new ColumnChunk[1024]; }
        };
        File dir = folder.newFolder();
        MapSpace space = new MapSpace(dir, nothing, LOOKS, 2, (s, e) -> { throw new AssertionError(s, e); });
        for (int z = 0; z < 32; z++) for (int x = 0; x < 32; x++) space.offer(x, z, chunk());
        TileKey far = new TileKey(4, 0, 0);
        Tile t = await(space, far, x -> !x.empty() && x.argb[60 * 512 + 128] >>> 24 == 255);
        assertEquals(64, t.heights[30 * 256 + 64]);
        space.shown.add(far);
        TileKey near = new TileKey(1, 0, 0);
        await(space, near, x -> !x.empty());
        space.shown.add(near);
        int[] roof = new int[256 * 4];
        for (int i = 0; i < 256; i++) { roof[i * 4] = i & 15; roof[i * 4 + 1] = 74; roof[i * 4 + 2] = i >> 4; roof[i * 4 + 3] = PLANKS; }
        space.want(Collections.emptyList(), 0, 0);
        while (space.poll() != null) { }
        Thread.sleep(200);
        space.offer(3, 3, chunk(roof));
        for (int i = 0; i < 100 && !space.isStale(near); i++) Thread.sleep(20);
        assertTrue(space.isStale(near) && space.isStale(far));
        int row = (int) (Projection.v(56, 75) * 2), column = 56 * 2;
        await(space, near, x -> x.heights[row * 256 + column] == 75);
        space.close();
        File saved = new File(dir, "columns/0_0.bin");
        for (int i = 0; i < 200 && !saved.isFile(); i++) Thread.sleep(20);
        MapSpace again = new MapSpace(dir, nothing, LOOKS, 0, (s, e) -> { throw new AssertionError(s, e); });
        assertEquals(75, again.now(near).heights[row * 256 + column]);
    }

    private static Tile await(MapSpace space, TileKey key, java.util.function.Predicate<Tile> good) throws Exception {
        Tile last = null;
        for (int i = 0; i < 1500; i++) {
            if (i % 10 == 0) space.want(Collections.singletonList(key), 0, 0);
            Tile t = space.poll();
            if (t != null && t.key.equals(key)) { last = t; if (good.test(t)) return t; }
            if (t == null) Thread.sleep(10);
        }
        throw new AssertionError("never drawn: " + key + ", last " + (last == null ? "none" : "empty " + last.empty()));
    }

    @Test public void levels() {
        assertEquals(0, Projection.level(8));
        assertEquals(0, Projection.level(40));
        assertEquals(3, Projection.level(1));
        assertEquals(Projection.MAX_LEVEL, Projection.level(0.001));
        assertEquals(new TileKey(4, -1, -1), new TileKey(3, -1, -2).parent());
        assertEquals(new TileKey(3, -2, -1), new TileKey(4, -1, -1).child(2));
    }
}
