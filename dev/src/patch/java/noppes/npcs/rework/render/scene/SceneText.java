package noppes.npcs.rework.render.scene;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.gui.FontRenderer;

/** M17: name labels as recorded text; the counterpart of LabelCache for captured NPCs. */
public final class SceneText {
    private static final int MAX = 2048;

    private static final class Key {
        final String text;
        final int color, hash;
        final boolean unicode, bidi;

        Key(String text, int color, boolean unicode, boolean bidi) {
            this.text = text;
            this.color = color;
            this.unicode = unicode;
            this.bidi = bidi;
            this.hash = (text.hashCode() * 31 + color) * 4 + (unicode ? 2 : 0) + (bidi ? 1 : 0);
        }

        @Override
        public int hashCode() {
            return this.hash;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Key)) {
                return false;
            }
            Key k = (Key) o;
            return this.hash == k.hash && this.color == k.color && this.unicode == k.unicode && this.bidi == k.bidi
                    && this.text.equals(k.text);
        }
    }

    private static final LinkedHashMap<Key, SceneRec> CACHE = new LinkedHashMap<Key, SceneRec>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, SceneRec> e) {
            return size() > MAX;
        }
    };
    private static FontRenderer font;

    private SceneText() {
    }

    static void clear() {
        CACHE.clear();
    }

    /** {@code fr.drawString(text, -fr.getStringWidth(text) / 2, 0, color)} into the capture. */
    static void drawCentered(final FontRenderer fr, final String text, final int color) {
        if (fr != font) {
            font = fr;
            CACHE.clear();
        }
        // Random characters change every frame.
        boolean keep = !text.contains("\u00a7k") && !text.contains("\u00a7K");
        Key k = new Key(text, color, fr.getUnicodeFlag(), fr.getBidiFlag());
        SceneRec r = keep ? CACHE.get(k) : null;
        if (r == null) {
            r = SceneGl.record(new Runnable() {
                @Override
                public void run() {
                    fr.drawString(text, -fr.getStringWidth(text) / 2, 0, color);
                }
            });
            if (keep) {
                CACHE.put(k, r);
            }
        }
        if (r.bad != null) {
            SceneGl.abort("text with " + r.bad);
            return;
        }
        r.replay(SceneGl.stack);
    }

    /** The plain vanilla font only: other font renderers may draw in their own way. */
    static boolean usable(FontRenderer fr) {
        return fr.getClass() == FontRenderer.class;
    }
}
