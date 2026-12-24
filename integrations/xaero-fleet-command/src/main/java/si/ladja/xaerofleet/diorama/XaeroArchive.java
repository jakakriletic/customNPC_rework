package si.ladja.xaerofleet.diorama;

import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

/** Xaero's own saved regions of a multiplayer world. */
final class XaeroArchive implements MapSpace.Archive {
    private final File dir;

    XaeroArchive(File dir) { this.dir = dir; }

    private File file(int rx, int rz) { return new File(dir, rx + "_" + rz + ".zip"); }

    @Override public Set<Long> list() {
        Set<Long> out = new HashSet<>();
        String[] names = dir.list();
        if (names != null) for (String n : names) {
            if (!n.matches("-?\\d{1,6}_-?\\d{1,6}\\.zip")) continue;
            String[] p = n.substring(0, n.length() - 4).split("_");
            out.add(MapSpace.pack(Integer.parseInt(p[0]), Integer.parseInt(p[1])));
        }
        return out;
    }

    @Override public long stamp(int rx, int rz) { return file(rx, rz).lastModified(); }

    @Override public ColumnChunk[] read(int rx, int rz, LookSource looks) throws IOException {
        return XaeroRegion.read(file(rx, rz), looks);
    }
}
