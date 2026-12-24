package si.ladja.xaerofleet.diorama;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/** One finished picture: colours (ARGB, transparent where nothing is known) and what height each place shows. */
final class Tile {
    /** Raise when the look changes, so that old pictures are drawn again. */
    static final int VERSION = 4;

    final TileKey key;
    /** Null when there is nothing in this tile. */
    final int[] argb;
    /** Height of the surface seen, for every second pixel; 0 where nothing is known. */
    final byte[] heights;
    /** Something in it was not known when it was drawn. */
    final boolean gaps;
    /** What the map files looked like then; compared only when there are gaps. */
    final long stamp;

    Tile(TileKey key, int[] argb, byte[] heights, boolean gaps, long stamp) {
        this.key = key;
        this.argb = argb;
        this.heights = heights;
        this.gaps = gaps;
        this.stamp = stamp;
    }

    boolean empty() { return argb == null; }

    void save(File to) throws IOException {
        File dir = to.getParentFile();
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) throw new IOException("cannot make " + dir);
        File part = new File(dir, to.getName() + "." + Thread.currentThread().getId() + ".part");
        Deflater deflater = new Deflater(Deflater.BEST_SPEED);
        try (DataOutputStream out = new DataOutputStream(new DeflaterOutputStream(new FileOutputStream(part), deflater, 1 << 16))) {
            out.writeInt(VERSION);
            out.writeBoolean(gaps);
            out.writeLong(stamp);
            out.writeBoolean(argb != null);
            if (argb != null) {
                // Colour by colour, each as the difference to its left neighbour: packs far better than whole pixels.
                byte[] row = new byte[argb.length];
                for (int shift = 24; shift >= 0; shift -= 8) {
                    int last = 0;
                    for (int i = 0; i < row.length; i++) {
                        int c = argb[i] >>> shift & 255;
                        row[i] = (byte) (c - last);
                        last = c;
                    }
                    out.write(row);
                }
                out.write(heights);
            }
        } finally {
            deflater.end();
        }
        Files.move(part.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    /** The saved tile, or null if there is none that can be used. */
    static Tile load(TileKey key, File from) {
        if (!from.isFile()) return null;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new InflaterInputStream(new FileInputStream(from)), 1 << 16))) {
            if (in.readInt() != VERSION) return null;
            boolean gaps = in.readBoolean();
            long stamp = in.readLong();
            if (!in.readBoolean()) return new Tile(key, null, null, gaps, stamp);
            int[] argb = new int[Projection.TILE * Projection.TILE];
            byte[] row = new byte[argb.length];
            for (int shift = 24; shift >= 0; shift -= 8) {
                in.readFully(row);
                int last = 0;
                for (int i = 0; i < row.length; i++) {
                    last = last + row[i] & 255;
                    argb[i] |= last << shift;
                }
            }
            byte[] heights = new byte[Projection.HEIGHTS * Projection.HEIGHTS];
            in.readFully(heights);
            return new Tile(key, argb, heights, gaps, stamp);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** One tile made of the four of the level below; a missing one leaves a hole. */
    static Tile join(TileKey key, Tile[] four) {
        int half = Projection.TILE / 2, side = Projection.TILE;
        int[] argb = new int[side * side];
        byte[] heights = new byte[Projection.HEIGHTS * Projection.HEIGHTS];
        boolean any = false, gaps = false;
        for (int c = 0; c < 4; c++) {
            Tile t = four[c];
            gaps |= t == null || t.gaps;
            if (t == null || t.empty()) continue;
            any = true;
            int ox = (c & 1) * half, oy = (c >> 1) * half;
            for (int y = 0; y < half; y++) for (int x = 0; x < half; x++) {
                int i = y * 2 * side + x * 2;
                argb[(oy + y) * side + ox + x] = average(t.argb[i], t.argb[i + 1], t.argb[i + side], t.argb[i + side + 1]);
            }
            int h = Projection.HEIGHTS / 2;
            for (int y = 0; y < h; y++) for (int x = 0; x < h; x++) {
                heights[(oy / 2 + y) * Projection.HEIGHTS + ox / 2 + x] = t.heights[y * 2 * Projection.HEIGHTS + x * 2];
            }
        }
        return new Tile(key, any ? argb : null, any ? heights : null, gaps, 0);
    }

    private static int average(int a, int b, int c, int d) {
        int wa = a >>> 24, wb = b >>> 24, wc = c >>> 24, wd = d >>> 24, w = wa + wb + wc + wd;
        if (w == 0) return 0;
        int out = (w + 2) / 4;
        for (int s = 16; s >= 0; s -= 8) {
            float sum = Look.linear(a >> s) * wa + Look.linear(b >> s) * wb + Look.linear(c >> s) * wc + Look.linear(d >> s) * wd;
            out = out << 8 | Look.srgb(sum / w);
        }
        return out;
    }
}
