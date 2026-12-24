package noppes.npcs.rework.far;

import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

/**
 * M5-V.4: atlas impostorjev (raziskava M5-V.0 §5.4, D-046) - ena kvadratna RGBA tekstura z
 * {@link ImpostorFrames#LEVELS} stopnjami mipmap, en trak {@link ImpostorFrames#ANGLES} okvirjev na videz,
 * dodelitev trakov z LRU ({@link ImpostorSlots}). Filtriranje {@code GL_NEAREST} pri povecavi (pikselni
 * videz kot entitete vanille) in {@code GL_NEAREST_MIPMAP_LINEAR} pri pomanjsavi ("slabsa tekstura z
 * razdaljo"). Pri 2048 je to 168 videzov in ~21 MB VRAM (z mipmapi).
 */
@SideOnly(Side.CLIENT)
public final class ImpostorAtlas {
    /** Pecen videz: trak, velikost okvirja v tekslih in pravokotnik ploskve v blokih glede na noge. */
    public static final class Entry {
        public final long hash;
        public final int slot;
        public final int tw;
        public final int th;
        /** Sirina ploskve (bloki), sredina na osi entitete. */
        public final float width;
        /** Spodnji rob ploskve glede na noge (bloki). */
        public final float bottom;
        public final float height;
        /** Kdaj je bil nazadnje narisan (ms). */
        long used = System.currentTimeMillis();

        Entry(long hash, int slot, int tw, int th, float width, float bottom, float height) {
            this.hash = hash;
            this.slot = slot;
            this.tw = tw;
            this.th = th;
            this.width = width;
            this.bottom = bottom;
            this.height = height;
        }
    }

    public final int size;
    final ImpostorSlots slots;
    private final Map<Long, Entry> entries = new HashMap<Long, Entry>();
    private int texture = -1;

    ImpostorAtlas(int size) {
        this.size = size;
        this.slots = new ImpostorSlots(ImpostorFrames.slots(size));
    }

    /** Veljavna stranica atlasa iz stikala {@code RwImpostorAtlas} (1024 / 2048 / 4096, sicer 2048). */
    public static int sanitize(int size) {
        return size == 1024 || size == 4096 ? size : 2048;
    }

    public int textureId() {
        if (this.texture < 0) {
            this.texture = GlStateManager.generateTexture();
            GlStateManager.bindTexture(this.texture);
            GlStateManager.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, ImpostorFrames.LEVELS - 1);
            GlStateManager.glTexParameterf(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MIN_LOD, 0.0f);
            GlStateManager.glTexParameterf(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LOD, ImpostorFrames.LEVELS - 1);
            GlStateManager.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST_MIPMAP_LINEAR);
            GlStateManager.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GlStateManager.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GlStateManager.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            // Brez zacetne vsebine: vsak trak se ob peki zapise cel (z robovi) na vseh stopnjah, ostanka
            // atlasa izven trakov nihce ne vzorci.
            for (int l = 0; l < ImpostorFrames.LEVELS; ++l) {
                GlStateManager.glTexImage2D(GL11.GL_TEXTURE_2D, l, GL11.GL_RGBA, this.size >> l, this.size >> l, 0,
                        GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, (IntBuffer) null);
            }
        }
        return this.texture;
    }

    public int count() {
        return this.entries.size();
    }

    public boolean contains(long hash) {
        return this.entries.containsKey(hash);
    }

    /** Invalidate only a changed appearance, preserving unrelated atlas slots. */
    public void invalidate(long hash) {
        this.entries.remove(hash);
        this.slots.release(hash);
    }

    /** Pecen videz ali {@code null}; steje kot uporaba (LRU). */
    public Entry get(long hash) {
        Entry e = this.entries.get(hash);
        if (e != null) {
            this.slots.touch(hash);
            e.used = System.currentTimeMillis();
        }
        return e;
    }

    private final Map<Long, long[]> traits = new HashMap<Long, long[]>();
    private final Map<Long, Long> stand = new HashMap<Long, Long>();

    /** M19: najbolj podoben pecen videz za videz, za katerega ni prostora; {@code null}, ce ni nobenega z enakim telesom. */
    Entry similar(long hash) {
        Long s = this.stand.get(hash);
        if (s != null && this.entries.containsKey(s)) {
            return this.get(s);
        }
        NBTTagCompound d = FarClient.DESCS.get(hash);
        if (d == null) {
            return null;
        }
        long[] own = FarLook.traits(d);
        long best = 0L;
        int most = -1;
        for (Long h : this.entries.keySet()) {
            long[] t = this.traits.get(h);
            if (t == null) {
                NBTTagCompound o = FarClient.DESCS.get(h);
                if (o == null) {
                    continue;
                }
                this.traits.put(h, t = FarLook.traits(o));
            }
            int n = FarLook.likeness(own, t);
            if (n > most) {
                most = n;
                best = h;
            }
        }
        if (most < 0) {
            return null;
        }
        if (this.stand.size() > 4096) {
            this.stand.clear();
        }
        this.stand.put(hash, best);
        return this.get(best);
    }

    /** M19: ali je prostor za nov videz, ne da bi izrinil takega, ki se zdaj rise (vec videzov kot trakov = nenehna peka). */
    boolean room() {
        long hash = this.slots.eldest();
        Entry e = hash == 0L ? null : this.entries.get(hash);
        return e == null || System.currentTimeMillis() - e.used > 5000L;
    }

    /**
     * Zapise vse okvirje in stopnje videza ({@code cells[kot][stopnja]}, ARGB, celica
     * {@link ImpostorFrames#CELL_W} x {@link ImpostorFrames#CELL_H} na stopnji 0) v trak; ce je atlas poln,
     * izrine najdlje neuporabljen videz.
     */
    Entry store(long hash, int[][][] cells, int tw, int th, float width, float bottom, float height) {
        int slot = this.slots.allocate(hash);
        if (this.slots.lastEvicted != 0L) {
            this.traits.remove(this.slots.lastEvicted);
            this.entries.remove(this.slots.lastEvicted);
        }
        GlStateManager.bindTexture(textureId());
        GlStateManager.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GlStateManager.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GlStateManager.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GlStateManager.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        int sx = ImpostorFrames.slotX(slot, this.size);
        int sy = ImpostorFrames.slotY(slot, this.size);
        IntBuffer buf = BufferUtils.createIntBuffer(ImpostorFrames.CELL_W * ImpostorFrames.CELL_H);
        for (int k = 0; k < ImpostorFrames.ANGLES; ++k) {
            for (int l = 0; l < ImpostorFrames.LEVELS; ++l) {
                buf.clear();
                buf.put(cells[k][l]);
                buf.flip();
                GlStateManager.glTexSubImage2D(GL11.GL_TEXTURE_2D, l, (sx + k * ImpostorFrames.CELL_W) >> l, sy >> l,
                        ImpostorFrames.CELL_W >> l, ImpostorFrames.CELL_H >> l, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, buf);
            }
        }
        Entry e = new Entry(hash, slot, tw, th, width, bottom, height);
        this.entries.put(hash, e);
        return e;
    }

    /** UV okvirja {@code k}: {@code {u0, v0, u1, v1}}; {@code v0} je zgornji rob slike. */
    public float[] uv(Entry e, int k) {
        float[] out = new float[4];
        uvInto(e, k, out);
        return out;
    }

    /** Kot {@link #uv}, v podano polje (izris L3 brez dodeljevanja). */
    public void uvInto(Entry e, int k, float[] out) {
        int x = ImpostorFrames.slotX(e.slot, this.size) + k * ImpostorFrames.CELL_W + ImpostorFrames.frameX(e.tw);
        int y = ImpostorFrames.slotY(e.slot, this.size) + ImpostorFrames.frameY(e.th);
        float s = this.size;
        out[0] = x / s;
        out[1] = y / s;
        out[2] = (x + e.tw) / s;
        out[3] = (y + e.th) / s;
    }

    void delete() {
        if (this.texture >= 0) {
            GlStateManager.deleteTexture(this.texture);
            this.texture = -1;
        }
        this.entries.clear();
        this.slots.clear();
    }
}
