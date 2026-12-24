package si.ladja.xaerofleet.diorama;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.BiConsumer;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * One mapped world: the columns of its chunks (seen by this client, or read from what Xaero or the save knows), the
 * tiles drawn from them, and the few low-priority threads that do the work while the map is open.
 */
final class MapSpace {
    /** Where chunks this client has not seen itself come from. */
    interface Archive {
        /** Region positions, {@link #pack}ed. */
        Set<Long> list();
        /** Changes whenever the region's file does; 0 without one. */
        long stamp(int rx, int rz);
        ColumnChunk[] read(int rx, int rz, LookSource looks) throws IOException;
    }

    private static final int COLUMNS_VERSION = 1;
    private static final int REGIONS_KEPT = 24;
    private static final long SAVE_EVERY = 30_000, LIST_EVERY = 15_000;

    final File dir;
    private final Archive archive;
    private final LookSource looks;
    private final BiConsumer<String, Throwable> log;

    private final LinkedHashMap<Long, Region> regions = new LinkedHashMap<>(32, 0.75F, true);
    private volatile Set<Long> listed = Collections.emptySet();
    private final Set<Long> ownFiles = ConcurrentHashMap.newKeySet();
    private long listedAt;

    private final Object lock = new Object();
    private List<TileKey> wanted = Collections.emptyList();
    private double centreX, centreV;
    private long wantedAt;
    private final Set<TileKey> working = new HashSet<>();
    /** Tiles whose blocks changed since they were drawn, as far as anyone is looking at them. */
    private final Set<TileKey> stale = ConcurrentHashMap.newKeySet();
    /** Tiles the renderer holds. */
    final Set<TileKey> shown = ConcurrentHashMap.newKeySet();
    /** Tiles from blocks that far-out tiles still miss. */
    private final Set<TileKey> backlog = new HashSet<>();
    private final Queue<long[]> arrivedAt = new ConcurrentLinkedQueue<>();
    private final Map<Long, ColumnChunk> arrived = new ConcurrentHashMap<>();
    /** Finished tiles the renderer has not taken yet; they are not drawn again meanwhile. */
    private final Map<TileKey, Tile> ready = new LinkedHashMap<>();
    private static final int READY_AT_MOST = 24;
    private final List<Thread> threads = new ArrayList<>();
    private volatile boolean closed;
    private long savedAt = System.currentTimeMillis();

    private final class Region {
        final int rx, rz;
        final AtomicReferenceArray<ColumnChunk> chunks = new AtomicReferenceArray<>(1024);
        final boolean[] own = new boolean[1024];
        private boolean loaded;
        volatile boolean dirty;

        Region(int rx, int rz) { this.rx = rx; this.rz = rz; }

        synchronized void load() {
            if (loaded) return;
            loaded = true;
            int have = 0;
            File file = file();
            if (file.isFile()) try (DataInputStream in = new DataInputStream(new BufferedInputStream(
                    new InflaterInputStream(new FileInputStream(file)), 1 << 16))) {
                if (in.readInt() == COLUMNS_VERSION) {
                    for (int i = in.readShort(); i >= 0; i = in.readShort()) {
                        ColumnChunk c = ColumnChunk.read(in);
                        chunks.set(i, c);
                        own[i] = true;
                        have++;
                    }
                }
            } catch (IOException | RuntimeException e) {
                log.accept("could not read " + file.getName(), e);
            }
            if (have == 1024 || archive == null || !listed.contains(pack(rx, rz))) return;
            try {
                ColumnChunk[] old = archive.read(rx, rz, looks);
                for (int i = 0; i < 1024; i++) if (!own[i] && old[i] != null) chunks.set(i, old[i]);
            } catch (IOException | RuntimeException e) {
                log.accept("could not read map region " + rx + ", " + rz, e);
            }
        }

        File file() { return new File(dir, "columns/" + rx + "_" + rz + ".bin"); }

        synchronized void save() {
            if (!dirty) return;
            dirty = false;
            File file = file(), part = new File(file.getPath() + ".part");
            file.getParentFile().mkdirs();
            Deflater deflater = new Deflater(Deflater.BEST_SPEED);
            try {
                try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(
                        new DeflaterOutputStream(new FileOutputStream(part), deflater, 1 << 16), 1 << 16))) {
                    out.writeInt(COLUMNS_VERSION);
                    for (int i = 0; i < 1024; i++) {
                        if (!own[i]) continue;
                        out.writeShort(i);
                        chunks.get(i).write(out);
                    }
                    out.writeShort(-1);
                }
                Files.move(part.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
                ownFiles.add(pack(rx, rz));
            } catch (IOException | RuntimeException e) {
                log.accept("could not save " + file.getName(), e);
            } finally {
                deflater.end();
            }
        }
    }

    MapSpace(File dir, Archive archive, LookSource looks, int workers, BiConsumer<String, Throwable> log) {
        this.dir = dir;
        this.archive = archive;
        this.looks = looks;
        this.log = log;
        String[] names = new File(dir, "columns").list();
        if (names != null) for (String n : names) {
            if (!n.endsWith(".bin")) continue;
            try {
                String[] p = n.substring(0, n.length() - 4).split("_");
                ownFiles.add(pack(Integer.parseInt(p[0]), Integer.parseInt(p[1])));
            } catch (RuntimeException ignored) { }
        }
        for (int i = 0; i < workers; i++) {
            Thread t = new Thread(this::work, "Diorama map " + (i + 1));
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            threads.add(t);
            t.start();
        }
    }

    static long pack(int x, int z) { return (long) x << 32 | z & 0xFFFFFFFFL; }

    /** Stops the threads and writes down what is not saved yet. */
    void close() {
        closed = true;
        synchronized (lock) { lock.notifyAll(); }
        // Not a daemon: leaving the game right away must not lose the chunks seen last.
        new Thread(() -> {
            for (Thread t : threads) try { t.join(5000); } catch (InterruptedException e) { return; }
            while (takeArrived()) { }
            saveRegions();
        }, "Diorama map save").start();
    }

    // ---------------------------------------------------------------- blocks

    private ColumnChunk chunk(int cx, int cz) {
        Region r = region(cx >> 5, cz >> 5);
        return r == null ? null : r.chunks.get((cz & 31) << 5 | cx & 31);
    }

    /** The region, loaded, or null when nothing is known about it. */
    private Region region(int rx, int rz) {
        long k = pack(rx, rz);
        if (!known(k)) return null;
        return regionAt(k, rx, rz);
    }

    private boolean known(long k) {
        if (listed.contains(k) || ownFiles.contains(k)) return true;
        synchronized (regions) { return regions.containsKey(k); }
    }

    private Region regionAt(long k, int rx, int rz) {
        Region r;
        Region save = null;
        synchronized (regions) {
            r = regions.get(k);
            if (r == null) {
                r = new Region(rx, rz);
                regions.put(k, r);
                if (regions.size() > REGIONS_KEPT) {
                    for (Iterator<Region> it = regions.values().iterator(); it.hasNext(); ) {
                        Region old = it.next();
                        if (old.dirty) { if (save == null) save = old; continue; }
                        if (regions.size() <= REGIONS_KEPT) break;
                        it.remove();
                    }
                }
            }
        }
        if (save != null) save.save();
        r.load();
        return r;
    }

    /** A chunk as this client sees it now. */
    void offer(int cx, int cz, ColumnChunk chunk) {
        if (closed) return;
        if (arrived.put(pack(cx, cz), chunk) == null) arrivedAt.add(new long[] {cx, cz});
        synchronized (lock) { lock.notify(); }
    }

    private boolean takeArrived() {
        long[] at = arrivedAt.poll();
        if (at == null) return false;
        int cx = (int) at[0], cz = (int) at[1];
        ColumnChunk chunk = arrived.remove(pack(cx, cz));
        if (chunk == null) return true;
        Region r = regionAt(pack(cx >> 5, cz >> 5), cx >> 5, cz >> 5);
        int i = (cz & 31) << 5 | cx & 31;
        synchronized (r) {
            ColumnChunk old = r.chunks.get(i);
            boolean same = chunk.sameAs(old);
            if (same && r.own[i]) return true;
            r.chunks.set(i, chunk);
            r.own[i] = true;
            r.dirty = true;
            if (same) return true;
            changed(cx, cz, Math.max(chunk.maxTop, old == null ? 0 : old.maxTop));
        }
        return true;
    }

    /** Every tile that shows this chunk, or its shadow, has to be drawn again. */
    private void changed(int cx, int cz, int top) {
        double v0 = Projection.v(cz * 16 - 18, top + 1), v1 = Projection.v(cz * 16 + 16 + 12, 0);
        int x0 = cx * 16 - 13, x1 = cx * 16 + 16 + 30;
        for (int level = 0; level <= Projection.MAX_LEVEL; level++) {
            int size = Projection.blocks(level);
            for (int v = (int) Math.floor(v0 / size); v <= (int) Math.floor(v1 / size); v++)
                for (int x = Math.floorDiv(x0, size); x <= Math.floorDiv(x1, size); x++) forget(new TileKey(level, x, v));
        }
    }

    private void forget(TileKey key) {
        boolean busy;
        synchronized (lock) { busy = working.contains(key); }
        if (busy || shown.contains(key)) stale.add(key);
        file(key).delete();
    }

    boolean isStale(TileKey key) { return stale.contains(key); }

    private void saveRegions() {
        List<Region> all;
        synchronized (regions) { all = new ArrayList<>(regions.values()); }
        for (Region r : all) r.save();
    }

    // ----------------------------------------------------------------- tiles

    /** What the open map needs now, most urgent first; to be called while it is open. */
    void want(List<TileKey> keys, double x, double v) {
        synchronized (lock) {
            wanted = keys;
            centreX = x;
            centreV = v;
            wantedAt = System.currentTimeMillis();
            if (!keys.isEmpty() || !backlog.isEmpty()) lock.notifyAll();
        }
    }

    /** The next finished tile, or null. */
    Tile poll() {
        synchronized (lock) {
            Iterator<Tile> it = ready.values().iterator();
            if (!it.hasNext()) return null;
            Tile t = it.next();
            it.remove();
            return t;
        }
    }

    /** Tiles still to be drawn before the view is complete. */
    int left() { synchronized (lock) { return wanted.size() + backlog.size(); } }

    private void work() {
        while (!closed) {
            TileKey key = null;
            try {
                if (takeArrived()) continue;
                chores();
                synchronized (lock) {
                    key = next();
                    if (key == null) { lock.wait(400); continue; }
                    working.add(key);
                }
                stale.remove(key);
                Tile tile = key.level <= Projection.BASE_LEVEL ? base(key) : far(key);
                synchronized (lock) { ready.put(key, tile); }
            } catch (InterruptedException e) {
                return;
            } catch (Throwable e) {
                log.accept("tile " + key + " failed", e);
                if (key != null) synchronized (lock) { ready.put(key, new Tile(key, null, null, true, 0)); }
                if (e instanceof OutOfMemoryError) synchronized (regions) { regions.values().removeIf(r -> !r.dirty); }
            } finally {
                if (key != null) synchronized (lock) { working.remove(key); }
            }
        }
    }

    private TileKey next() {
        if (System.currentTimeMillis() - wantedAt > 1000 || ready.size() >= READY_AT_MOST) return null;
        for (TileKey k : wanted) if (!working.contains(k) && !ready.containsKey(k)) return k;
        TileKey best = null;
        double least = Double.MAX_VALUE;
        for (TileKey k : backlog) {
            if (working.contains(k) || ready.containsKey(k)) continue;
            double d = Math.abs(k.minX() + 256 - centreX) + Math.abs(k.minV() + 256 - centreV);
            if (d < least) { least = d; best = k; }
        }
        return best;
    }

    private void chores() {
        long now = System.currentTimeMillis();
        boolean list = false, save = false;
        synchronized (lock) {
            if (now - listedAt > LIST_EVERY) { listedAt = now; list = archive != null; }
            if (now - savedAt > SAVE_EVERY) { savedAt = now; save = true; }
        }
        if (list) listed = archive.list();
        if (save) saveRegions();
    }

    private File file(TileKey key) { return new File(dir, "tiles/" + key.level + "/" + key.x + "_" + key.v + ".tile"); }

    private Tile base(TileKey key) {
        long stamp = stamp(key);
        Tile tile = key.level == 0 ? null : Tile.load(key, file(key));
        boolean fresh = tile == null || tile.gaps && tile.stamp != stamp;
        if (fresh) {
            tile = TileBaker.bake(key, this::chunk, stamp);
            save(tile);
        }
        if (key.level == Projection.BASE_LEVEL) {
            boolean missed;
            synchronized (lock) { missed = backlog.remove(key); }
            if (fresh || missed) {
                for (TileKey p = key.parent(); p.level <= Projection.MAX_LEVEL; p = p.parent()) forget(p);
            }
        }
        return tile;
    }

    /** A far-out tile from the four below it. Where those are not drawn yet it has holes, and they join the backlog. */
    private Tile far(TileKey key) {
        Tile tile = Tile.load(key, file(key));
        if (tile != null && tile.stamp == 0) return tile;
        Tile[] four = new Tile[4];
        boolean complete = true;
        for (int i = 0; i < 4; i++) {
            TileKey child = key.child(i);
            if (!known(child)) continue;
            if (child.level > Projection.BASE_LEVEL) {
                four[i] = far(child);
                complete &= four[i].stamp == 0;
            } else {
                Tile t = Tile.load(child, file(child));
                if (t != null && !(t.gaps && t.stamp != stamp(child))) {
                    four[i] = t;
                } else {
                    four[i] = t;
                    complete = false;
                    synchronized (lock) { backlog.add(child); }
                }
            }
        }
        Tile joined = Tile.join(key, four);
        tile = new Tile(key, joined.argb, joined.heights, joined.gaps, complete ? 0 : 1);
        save(tile);
        return tile;
    }

    private void save(Tile tile) {
        // The closest level is drawn as fast as it is read, and there would be thousands of them.
        if (tile.key.level == 0) return;
        try {
            tile.save(file(tile.key));
            // Blocks may have changed while it was being drawn.
            if (stale.contains(tile.key)) file(tile.key).delete();
        } catch (IOException e) {
            log.accept("could not save tile " + tile.key, e);
        }
    }

    /** Whether any known region can be seen in this tile. */
    private boolean known(TileKey key) {
        int[] r = regionsOf(key);
        for (int z = r[2]; z <= r[3]; z++) for (int x = r[0]; x <= r[1]; x++) if (known(pack(x, z))) return true;
        return false;
    }

    private long stamp(TileKey key) {
        if (archive == null) return 0;
        long sum = 0;
        int[] r = regionsOf(key);
        for (int z = r[2]; z <= r[3]; z++) for (int x = r[0]; x <= r[1]; x++) {
            if (listed.contains(pack(x, z))) sum = sum * 31 + archive.stamp(x, z);
        }
        return sum;
    }

    /** First and last region across, first and last down, that a tile can show. */
    private static int[] regionsOf(TileKey key) {
        int size = Projection.blocks(key.level);
        return new int[] {key.minX() >> 9, key.minX() + size - 1 >> 9,
                (int) Math.floor(Projection.z(key.minV(), 30)) >> 9, (int) Math.floor(Projection.z(key.minV() + size, 200)) >> 9};
    }

    /** Draws one tile here and now, for tests and pictures. */
    Tile now(TileKey key) {
        if (archive != null) listed = archive.list();
        return TileBaker.bake(key, this::chunk, 0);
    }
}
