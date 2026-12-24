package si.ladja.xaerofleet.diorama;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;

/** The visible part of one chunk: for each column its runs of equal blocks from the top down. Immutable. */
final class ColumnChunk {
    /** First run of column {@code z << 4 | x}; one more at the end. */
    final char[] start;
    /** Highest and lowest block of each run, both included. */
    final byte[] top, bot;
    final byte[] look;
    final long[] palette;
    /** Highest block of any run, or -1 in an empty chunk. */
    final int maxTop;
    final int hash;

    private ColumnChunk(char[] start, byte[] top, byte[] bot, byte[] look, long[] palette) {
        this.start = start;
        this.top = top;
        this.bot = bot;
        this.look = look;
        this.palette = palette;
        int max = -1;
        for (int i = 0; i < 256; i++) if (start[i] < start[i + 1]) max = Math.max(max, top[start[i]] & 255);
        this.maxTop = max;
        this.hash = ((Arrays.hashCode(start) * 31 + Arrays.hashCode(top)) * 31 + Arrays.hashCode(bot)) * 31
                + Arrays.hashCode(look) * 17 + Arrays.hashCode(palette);
    }

    boolean sameAs(ColumnChunk o) {
        return o != null && o.hash == hash && Arrays.equals(top, o.top) && Arrays.equals(bot, o.bot)
                && Arrays.equals(look, o.look) && Arrays.equals(palette, o.palette) && Arrays.equals(start, o.start);
    }

    void write(DataOutputStream out) throws IOException {
        out.writeByte(palette.length - 1);
        for (long l : palette) out.writeLong(l);
        for (int i = 0; i < 256; i++) out.writeByte(start[i + 1] - start[i]);
        out.write(top);
        out.write(bot);
        out.write(look);
    }

    static ColumnChunk read(DataInputStream in) throws IOException {
        long[] palette = new long[in.readUnsignedByte() + 1];
        for (int i = 0; i < palette.length; i++) palette[i] = in.readLong();
        char[] start = new char[257];
        for (int i = 0; i < 256; i++) start[i + 1] = (char) (start[i] + in.readUnsignedByte());
        byte[][] a = new byte[3][start[256]];
        for (byte[] b : a) in.readFully(b);
        for (byte b : a[2]) if ((b & 255) >= palette.length) throw new IOException("broken column data");
        return new ColumnChunk(start, a[0], a[1], a[2], palette);
    }

    /** Takes columns in the order {@code z << 4 | x}, each from the top down. */
    static final class Builder {
        private final char[] start = new char[257];
        private byte[] top = new byte[1024], bot = new byte[1024], look = new byte[1024];
        private long[] palette = new long[32];
        private int runs, colours, columns, inColumn;

        /** One run; runs that continue the previous one with the same look are joined to it. */
        void run(int from, int to, long l) {
            int index = index(l);
            if (inColumn > 0 && (look[runs - 1] & 255) == index && (bot[runs - 1] & 255) == from + 1) {
                bot[runs - 1] = (byte) to;
                return;
            }
            if (inColumn == 255) return;
            if (runs == top.length) {
                top = Arrays.copyOf(top, runs * 2);
                bot = Arrays.copyOf(bot, runs * 2);
                look = Arrays.copyOf(look, runs * 2);
            }
            top[runs] = (byte) from;
            bot[runs] = (byte) to;
            look[runs++] = (byte) index;
            inColumn++;
        }

        /** Makes the last run of this column reach the bottom of the world. */
        void toBottom() { if (inColumn > 0) bot[runs - 1] = 0; }

        void endColumn() {
            start[++columns] = (char) runs;
            inColumn = 0;
        }

        private int index(long l) {
            for (int i = colours - 1; i >= 0; i--) if (palette[i] == l) return i;
            if (colours == 256) return nearest(l);
            if (colours == palette.length) palette = Arrays.copyOf(palette, colours * 2);
            palette[colours] = l;
            return colours++;
        }

        /** A chunk with over 256 looks (a wall of heads or paint): the closest one of the same kind. */
        private int nearest(long l) {
            int best = 0;
            long least = Long.MAX_VALUE;
            for (int i = 0; i < colours; i++) {
                long d = Look.kind(palette[i]) == Look.kind(l) ? 0 : 1 << 24;
                for (int s = 0; s < 48; s += 8) {
                    long c = (palette[i] >>> s & 255) - (l >>> s & 255);
                    d += c * c;
                }
                if (d < least) { least = d; best = i; }
            }
            return best;
        }

        ColumnChunk build() {
            if (columns != 256) throw new IllegalStateException("columns: " + columns);
            return new ColumnChunk(start, Arrays.copyOf(top, runs), Arrays.copyOf(bot, runs), Arrays.copyOf(look, runs),
                    Arrays.copyOf(palette, Math.max(1, colours)));
        }
    }
}
