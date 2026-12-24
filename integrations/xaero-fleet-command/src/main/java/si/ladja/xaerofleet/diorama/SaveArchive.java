package si.ladja.xaerofleet.diorama;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

/** The region files of a single-player world, which Xaero's map reads as well. Opened read only. */
final class SaveArchive implements MapSpace.Archive {
    private final File dir;

    SaveArchive(File dir) { this.dir = dir; }

    private File file(int rx, int rz) { return new File(dir, "r." + rx + "." + rz + ".mca"); }

    @Override public Set<Long> list() {
        Set<Long> out = new HashSet<>();
        String[] names = dir.list();
        if (names != null) for (String n : names) {
            if (!n.matches("r\\.-?\\d{1,6}\\.-?\\d{1,6}\\.mca")) continue;
            String[] p = n.split("\\.");
            out.add(MapSpace.pack(Integer.parseInt(p[1]), Integer.parseInt(p[2])));
        }
        return out;
    }

    @Override public long stamp(int rx, int rz) { return file(rx, rz).lastModified(); }

    @Override public ColumnChunk[] read(int rx, int rz, LookSource looks) throws IOException {
        ColumnChunk[] out = new ColumnChunk[1024];
        try (RandomAccessFile f = new RandomAccessFile(file(rx, rz), "r")) {
            if (f.length() < 8192) return out;
            byte[] head = new byte[4096];
            f.readFully(head);
            for (int i = 0; i < 1024; i++) {
                int sector = (head[i * 4] & 255) << 16 | (head[i * 4 + 1] & 255) << 8 | head[i * 4 + 2] & 255;
                if (sector < 2) continue;
                try {
                    f.seek(sector * 4096L);
                    int length = f.readInt();
                    if (length < 2 || length > (head[i * 4 + 3] & 255) * 4096) continue;
                    int type = f.read();
                    byte[] data = new byte[length - 1];
                    f.readFully(data);
                    InputStream in = new ByteArrayInputStream(data);
                    in = type == 1 ? new GZIPInputStream(in) : new InflaterInputStream(in);
                    NBTTagCompound level = CompressedStreamTools.read(new DataInputStream(new BufferedInputStream(in))).getCompoundTag("Level");
                    if (level.hasKey("Sections", 9)) out[i] = new Saved(level).build(looks);
                } catch (IOException | RuntimeException e) {
                    // Half-written by the running game, or damaged: this chunk stays unknown for now.
                }
            }
        }
        return out;
    }

    private static final class Saved extends VoxelChunk {
        private final byte[][] blocks = new byte[16][], add = new byte[16][], data = new byte[16][];
        private final int[][] palette = new int[16][];
        private final byte[] biomes;
        private final int[] wideBiomes;
        private int height = -1;

        Saved(NBTTagCompound level) {
            NBTTagList sections = level.getTagList("Sections", 10);
            for (int i = 0; i < sections.tagCount(); i++) {
                NBTTagCompound s = sections.getCompoundTagAt(i);
                int y = s.getByte("Y");
                if (y < 0 || y > 15 || s.getByteArray("Blocks").length != 4096) continue;
                blocks[y] = s.getByteArray("Blocks");
                data[y] = s.getByteArray("Data").length == 2048 ? s.getByteArray("Data") : new byte[2048];
                if (s.getByteArray("Add").length == 2048) add[y] = s.getByteArray("Add");
                // Mods that lift the limit of block ids keep a palette of state ids in the section.
                if (s.hasKey("Palette", 11)) palette[y] = s.getIntArray("Palette");
                height = Math.max(height, y * 16 + 15);
            }
            biomes = level.getByteArray("Biomes");
            wideBiomes = level.hasKey("Biomes", 11) ? level.getIntArray("Biomes") : null;
        }

        @Override int height() { return height; }

        @Override int state(int x, int y, int z) {
            byte[] b = blocks[y >> 4];
            if (b == null) return 0;
            int i = (y & 15) << 8 | z << 4 | x, id = b[i] & 255, meta = nibble(data[y >> 4], i);
            int high = add[y >> 4] == null ? 0 : nibble(add[y >> 4], i);
            int[] p = palette[y >> 4];
            if (p != null) {
                int at = id << 4 | meta | high << 12;
                return at < p.length ? p[at] : 0;
            }
            id |= high << 8;
            return id == 0 ? 0 : id | meta << 12;
        }
        private static int nibble(byte[] a, int i) { return (i & 1) == 0 ? a[i >> 1] & 15 : a[i >> 1] >> 4 & 15; }

        @Override int biome(int x, int z) {
            int i = z << 4 | x;
            return wideBiomes != null ? (i < wideBiomes.length ? wideBiomes[i] : 1) : i < biomes.length ? biomes[i] & 255 : 1;
        }
    }
}
