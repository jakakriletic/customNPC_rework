package noppes.npcs.rework.render;

import java.util.HashMap;
import java.util.Map;

/**
 * M17: LayerArmorBase.getArmorResource put the texture path together with String.format for every armour piece of
 * every entity in every frame (about a microsecond each). RenderCallsPatch sends those calls here; equal
 * arguments give the text of the first time. Render thread only.
 */
public final class ArmorPaths {
    private static final int LIMIT = 4096;
    private static final Map<Key, String> CACHE = new HashMap<Key, String>();
    public static long built;

    private ArmorPaths() {
    }

    public static String format(String format, Object[] args) {
        Key k = new Key(format, args);
        String s = CACHE.get(k);
        if (s == null) {
            s = String.format(format, args);
            if (CACHE.size() >= LIMIT) {
                CACHE.clear();
            }
            CACHE.put(k, s);
            ++built;
        }
        return s;
    }

    private static final class Key {
        private final String format;
        private final Object[] args;
        private final int hash;

        Key(String format, Object[] args) {
            this.format = format;
            this.args = args;
            int h = format.hashCode();
            for (Object o : args) {
                h = h * 31 + (o == null ? 0 : o.hashCode());
            }
            this.hash = h;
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
            if (k.hash != this.hash || k.args.length != this.args.length || !k.format.equals(this.format)) {
                return false;
            }
            for (int i = 0; i < this.args.length; ++i) {
                if (this.args[i] == null ? k.args[i] != null : !this.args[i].equals(k.args[i])) {
                    return false;
                }
            }
            return true;
        }
    }
}
