package si.ladja.xaerofleet.diorama;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;
import si.ladja.xaerofleet.XaeroFleetCommandMod;
import xaero.map.MapProcessor;
import xaero.map.WorldMapSession;
import xaero.map.gui.GuiMap;
import xaero.map.world.MapDimension;
import xaero.map.world.MapWorld;

/** The model view on the client: which world it shows, its pictures on the graphics card, and what is where on it. */
public final class DioramaMap {
    private static final int TEXTURES = 220, UPLOADS_PER_FRAME = 3;
    private static final BlockLooks LOOKS = new BlockLooks();
    private static final ChunkWatcher WATCHER = new ChunkWatcher(LOOKS);

    private static MapSpace space;
    private static String spaceName;
    /** Dimension the space belongs to. */
    private static int dimension;
    private static int ticks;

    private static final Map<TileKey, Picture> pictures = new HashMap<>();
    private static ByteBuffer transfer;
    private static long frame;
    /** Height at the cursor, for the chunk highlight. */
    private static double cursorY = Projection.SEA;
    /** The map that is drawn as a model in this frame; null while the flat map shows. */
    private static GuiMap drawing;
    private static boolean broken;

    private static final class Picture {
        int texture;
        byte[] heights;
        long usedAt, madeAt;
        boolean empty;
    }

    private DioramaMap() { }

    // ------------------------------------------------------------ the world

    static void chunkLoaded(int cx, int cz) { WATCHER.loaded(cx, cz); }

    static void texturesChanged() { LOOKS.clear(); }

    /** Every client tick. */
    static void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        World world = mc.world;
        if (world == null) { leave(); return; }
        if (broken || !DioramaSettings.enabled()) return;
        if (ticks++ % 20 == 0) find();
        if (space != null && world.provider.getDimension() == dimension) WATCHER.tick(world, space);
    }

    /** For the QA console and bug reports. */
    public static String status() {
        return (space == null ? "no space" : spaceName + ", left " + space.left()) + ", pictures " + pictures.size() + ", " + WATCHER.cost();
    }

    private static void leave() {
        if (space != null) space.close();
        space = null;
        spaceName = null;
        WATCHER.clear();
        for (Picture p : pictures.values()) drop(p);
        pictures.clear();
        drawing = null;
    }

    /** Opens the space of the world Xaero's map is in now. */
    private static void find() {
        try {
            WorldMapSession session = WorldMapSession.getCurrentSession();
            MapProcessor processor = session == null ? null : session.getMapProcessor();
            MapWorld world = processor == null ? null : processor.getMapWorld();
            MapDimension dim = world == null ? null : world.getCurrentDimension();
            String id = processor == null ? null : processor.getCurrentWorldId();
            if (dim == null || id == null || !processor.isMapWorldUsable()) return;
            Minecraft mc = Minecraft.getMinecraft();
            boolean save = !world.isMultiplayer() && mc.getIntegratedServer() != null && !Boolean.getBoolean("dioramaQaServer");
            Path folder = dim.getMainFolderPath();
            if (folder == null) return;
            if (dim.getCurrentMultiworld() != null) folder = folder.resolve(dim.getCurrentMultiworld());
            String name = folder.toString();
            if (name.equals(spaceName)) return;
            leave();
            if (mc.world.provider.getDimension() == dim.getDimId() && mc.world.provider.isNether()) {
                // A roof of bedrock over everything: nothing to see from above.
                spaceName = name;
                return;
            }
            Path root = folder;
            while (root.getParent() != null && !root.getFileName().toString().equals("XaeroWorldMap")) root = root.getParent();
            File own = new File(mc.gameDir, "xaero-diorama");
            own = new File(own, root.getParent() == null ? Integer.toHexString(name.hashCode()) : root.relativize(folder).toString());
            MapSpace.Archive archive;
            if (save) {
                File dir = processor.getWorldDataHandler().getWorldDir();
                archive = dir == null ? null : new SaveArchive(new File(dir, "region"));
            } else {
                archive = new XaeroArchive(folder.toFile());
            }
            space = new MapSpace(own, archive, LOOKS, DioramaSettings.threads(), DioramaMap::log);
            spaceName = name;
            dimension = dim.getDimId();
            XaeroFleetCommandMod.LOG.info("Model map: {} ({})", own, save ? "save" : "server");
        } catch (RuntimeException | LinkageError e) {
            broken = true;
            log("it does not work with this version of Xaero's World Map", e);
        }
    }

    private static void log(String what, Throwable e) { XaeroFleetCommandMod.LOG.warn("Model map: " + what, e); }

    // ------------------------------------------------------------- the view

    /** Whether the model view can be shown in this map at all. */
    static boolean available(GuiMap map) {
        if (broken || CAMERA_X == null || CAMERA_Z == null || SCALE == null || MOUSE_X == null) return false;
        if (space == null && DioramaSettings.enabled()) return false;
        try {
            MapProcessor p = map.getMapProcessor();
            if (p == null || p.getCurrentCaveLayer() != Integer.MAX_VALUE || p.getMapWorld() == null) return false;
            MapDimension dim = p.getMapWorld().getCurrentDimension();
            return dim != null && (space == null || dim.getDimId() == dimension);
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    static boolean active(GuiMap map) { return DioramaSettings.enabled() && space != null && available(map); }

    /** Whether the map being drawn is the model view, for overlays that place things by height. */
    public static boolean showing() {
        return drawing != null && space != null && DioramaSettings.enabled();
    }

    /** Blocks by which something {@code y} high is drawn further north; 0 on the flat map. */
    public static double rise(double y) { return showing() ? Projection.RISE * (y - Projection.SEA) : 0; }

    /** Where on the map's z axis the ground at x, z is drawn. */
    public static double groundV(double x, double z) { return showing() ? Projection.v(z, groundY(x, z)) : z; }

    /** Which z the place drawn at x and map z {@code v} has. */
    public static double pick(double x, double v) { return showing() ? Projection.z(v, seenY(x, v)) : v; }

    /** The level that answered last: the one on the screen, most likely. */
    private static int seenLevel;

    /** The height of what is seen at x and map z {@code v}; sea level where nothing is known. */
    static double seenY(double x, double v) {
        int y = seenAt(seenLevel, x, v);
        for (int level = 0; y == 0 && level <= Projection.MAX_LEVEL; level++) {
            y = seenAt(level, x, v);
            if (y != 0) seenLevel = level;
        }
        return y == 0 ? Projection.SEA : y;
    }

    private static int seenAt(int level, double x, double v) {
        double size = Projection.blocks(level);
        int tx = (int) Math.floor(x / size), tv = (int) Math.floor(v / size);
        Picture p = pictures.get(new TileKey(level, tx, tv));
        if (p == null || p.heights == null) return 0;
        int i = Math.min(255, (int) ((x / size - tx) * Projection.HEIGHTS));
        int j = Math.min(255, (int) ((v / size - tv) * Projection.HEIGHTS));
        return p.heights[j * Projection.HEIGHTS + i] & 255;
    }

    /** Height of the surface at x, z as far as the pictures tell: the highest one seen there. */
    static double groundY(double x, double z) {
        for (int y = 254; y > 1; y--) {
            double seen = seenY(x, Projection.v(z, y));
            if (Math.abs(seen - y) <= 0.7) return seen;
        }
        return Projection.SEA;
    }

    // ----------------------------------------------------- called by the map

    /** The world z under the cursor instead of the flat map's one. */
    static int pickZ(int z, GuiMap map) {
        if (!active(map)) { drawing = null; return z; }
        try {
            double x = MOUSE_X.getInt(map) + 0.5, v = z + 0.5;
            cursorY = seenY(x, v);
            return (int) Math.floor(Projection.z(v, cursorY) - 0.01);
        } catch (IllegalAccessException | RuntimeException e) {
            return z;
        }
    }

    static double cursorRise() { return showing() ? Projection.RISE * (cursorY - Projection.SEA) : 0; }

    /**
     * Draws the pictures over Xaero's finished map, before waypoints and arrows; coordinates are blocks from the
     * camera. Straight to the screen and not through Xaero's frame buffer, which would blur them.
     */
    static void draw(GuiMap map) {
        if (!active(map)) { drawing = null; return; }
        drawing = map;
        frame++;
        double scale = scale(map), camX = cameraX(map), camV = cameraZ(map);
        Minecraft mc = Minecraft.getMinecraft();
        int before = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        upload();
        seenLevel = Projection.level(scale);
        double halfW = mc.displayWidth / 2.0 / scale, halfH = mc.displayHeight / 2.0 / scale;
        int level = Projection.level(scale), size = Projection.blocks(level);
        int x0 = (int) Math.floor((camX - halfW) / size), x1 = (int) Math.floor((camX + halfW) / size);
        int v0 = (int) Math.floor((camV - halfH) / size), v1 = (int) Math.floor((camV + halfH) / size);
        List<TileKey> need = new ArrayList<>();
        long now = System.currentTimeMillis();

        GlStateManager.enableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableAlpha();
        GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1F, 1F, 1F, 1F);
        for (int v = v0; v <= v1; v++) for (int x = x0; x <= x1; x++) {
            TileKey key = new TileKey(level, x, v);
            Picture p = pictures.get(key);
            if (p == null) {
                need.add(key);
                standIn(key, camX, camV);
                continue;
            }
            p.usedAt = frame;
            if (space.isStale(key) && now - p.madeAt > (level > Projection.BASE_LEVEL ? 1200 : 2500)) need.add(key);
            if (!p.empty) quad(p, key.minX() - camX, key.minV() - camV, size, 0, 0, 1);
        }
        GlStateManager.bindTexture(before);
        GlStateManager.enableDepth();
        GlStateManager.enableAlpha();

        need.sort(Comparator.comparingDouble(k -> Math.hypot(k.minX() + size / 2.0 - camX, k.minV() + size / 2.0 - camV)));
        // Around the view as well once it is complete, so that moving the map shows no holes.
        if (need.isEmpty()) {
            for (int v = v0 - 1; v <= v1 + 1; v++) for (int x = x0 - 1; x <= x1 + 1; x++) {
                TileKey key = new TileKey(level, x, v);
                Picture p = pictures.get(key);
                if (p == null) need.add(key);
                else p.usedAt = frame;
            }
        }
        space.want(need, camX, camV);
        trim();
    }

    /** What another level already knows about this place, until the right picture is there. */
    private static void standIn(TileKey key, double cameraX, double cameraZ) {
        int size = Projection.blocks(key.level);
        // Finer pictures first: after zooming out they are there and sharp.
        if (key.level > 0) {
            boolean all = true;
            for (int i = 0; i < 4; i++) all &= pictures.containsKey(key.child(i));
            if (all) {
                for (int i = 0; i < 4; i++) {
                    TileKey c = key.child(i);
                    Picture p = pictures.get(c);
                    p.usedAt = frame;
                    if (!p.empty) quad(p, c.minX() - cameraX, c.minV() - cameraZ, size / 2.0, 0, 0, 1);
                }
                return;
            }
        }
        for (TileKey up = key.parent(); up.level <= Projection.MAX_LEVEL; up = up.parent()) {
            Picture p = pictures.get(up);
            if (p == null) continue;
            p.usedAt = frame;
            if (p.empty) return;
            double whole = Projection.blocks(up.level);
            quad(p, key.minX() - cameraX, key.minV() - cameraZ, size, (key.minX() - up.minX()) / whole, (key.minV() - up.minV()) / whole, size / whole);
            return;
        }
    }

    private static void quad(Picture p, double x, double y, double size, double u, double v, double part) {
        GlStateManager.bindTexture(p.texture);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2d(u, v + part);
        GL11.glVertex3d(x, y + size, 0);
        GL11.glTexCoord2d(u + part, v + part);
        GL11.glVertex3d(x + size, y + size, 0);
        GL11.glTexCoord2d(u + part, v);
        GL11.glVertex3d(x + size, y, 0);
        GL11.glTexCoord2d(u, v);
        GL11.glVertex3d(x, y, 0);
        GL11.glEnd();
    }

    private static void upload() {
        for (int i = 0; i < UPLOADS_PER_FRAME; i++) {
            Tile t = space.poll();
            if (t == null) return;
            Picture p = pictures.computeIfAbsent(t.key, k -> new Picture());
            p.usedAt = frame;
            p.madeAt = System.currentTimeMillis();
            p.empty = t.empty();
            p.heights = t.heights;
            space.shown.add(t.key);
            if (p.empty) { drop(p); continue; }
            boolean first = p.texture == 0, mip = GLContext.getCapabilities().OpenGL30;
            if (first) p.texture = GL11.glGenTextures();
            GlStateManager.bindTexture(p.texture);
            if (first) {
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, t.key.level == 0 ? GL11.GL_NEAREST : GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, mip ? GL11.GL_LINEAR_MIPMAP_LINEAR : GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 3);
                GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_LOD_BIAS, -0.3F);
            }
            if (transfer == null) transfer = ByteBuffer.allocateDirect(Projection.TILE * Projection.TILE * 4).order(ByteOrder.nativeOrder());
            IntBuffer ints = transfer.asIntBuffer();
            ints.put(t.argb).flip();
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, Projection.TILE, Projection.TILE, 0,
                    GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, ints);
            if (mip) GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        }
    }

    private static void trim() {
        if (pictures.size() <= TEXTURES || frame % 30 != 0) return;
        List<Map.Entry<TileKey, Picture>> all = new ArrayList<>(pictures.entrySet());
        all.sort(Comparator.comparingLong(e -> e.getValue().usedAt));
        for (int i = 0; i < all.size() - TEXTURES * 3 / 4 && all.get(i).getValue().usedAt < frame - 10; i++) {
            TileKey key = all.get(i).getKey();
            drop(all.get(i).getValue());
            pictures.remove(key);
            space.shown.remove(key);
        }
    }

    private static void drop(Picture p) {
        if (p.texture != 0) GlStateManager.deleteTexture(p.texture);
        p.texture = 0;
    }

    /** Tiles the open view still waits for. */
    static int left() { return space == null ? 0 : space.left(); }

    // ------------------------------------------------------------ the camera

    static void moveCamera(GuiMap map, double blocks) {
        try {
            CAMERA_Z.setDouble(map, CAMERA_Z.getDouble(map) + blocks);
        } catch (IllegalAccessException | RuntimeException ignored) { }
    }

    static double cameraX(GuiMap map) { return read(CAMERA_X, map); }
    static double cameraZ(GuiMap map) { return read(CAMERA_Z, map); }
    static double scale(GuiMap map) { return read(SCALE, map); }

    private static double read(Field f, GuiMap map) {
        try { return f.getDouble(map); } catch (IllegalAccessException | RuntimeException e) { return Double.NaN; }
    }

    private static final Field CAMERA_X = field("cameraX"), CAMERA_Z = field("cameraZ"), SCALE = field("scale"),
            MOUSE_X = field("mouseBlockPosX");

    private static Field field(String name) {
        try {
            Field f = GuiMap.class.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }
}
