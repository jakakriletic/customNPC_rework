package noppes.npcs.rework.battle;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import noppes.npcs.LogWriter;
import noppes.npcs.rework.rig.AnimClip;
import noppes.npcs.rework.rig.AnimLibrary;

/**
 * The moves of an army: {@value #RESOURCE}, and over it {@code customnpcs/battle/moves.animation.json} of the game folder
 * (clips of the same name replace, others add). A clip is written like any M16 clip and carries a {@code battle} part:
 * kind, arms, with (sword axe blunt point; none = all), hit (seconds), weight, step, push, ward, heavy, sound. Read by the server (timing) and the client (picture).
 */
public final class MoveFile {
    public static final String RESOURCE = "/assets/rwbattle/moves.animation.json";
    /** One clip with its battle part. */
    public static final class Entry {
        public final AnimClip clip;
        public final JsonObject battle;
        Entry(AnimClip clip, JsonObject battle) { this.clip = clip; this.battle = battle; }
        public String kind() { return battle.has("kind") ? battle.get("kind").getAsString() : "attack"; }
        public String sound() { return battle.has("sound") ? battle.get("sound").getAsString() : ""; }
        public float number(String key, float or) { return battle.has(key) ? battle.get(key).getAsFloat() : or; }
        public boolean flag(String key) { return battle.has(key) && battle.get(key).getAsBoolean(); }
    }

    private MoveFile() { }

    /** All clips by name, the same order everywhere. {@code folder}: the game folder, may be null. */
    public static TreeMap<String, Entry> read(File folder) {
        TreeMap<String, Entry> out = new TreeMap<String, Entry>();
        try (InputStream in = MoveFile.class.getResourceAsStream(RESOURCE)) { add(out, in, RESOURCE); }
        catch (Exception e) { LogWriter.error("RWBATTLE moves not read", e); }
        File own = folder == null ? null : new File(folder, "customnpcs/battle/moves.animation.json");
        if (own != null && own.isFile()) {
            try (InputStream in = new FileInputStream(own)) { add(out, in, own.getPath()); }
            catch (Exception e) { LogWriter.error("RWBATTLE own moves not read: " + own, e); }
        }
        return out;
    }

    private static void add(Map<String, Entry> out, InputStream in, String from) {
        if (in == null) { LogWriter.error("RWBATTLE no file " + from); return; }
        JsonObject root = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        List<String> errors = new ArrayList<String>();
        AnimLibrary lib = AnimLibrary.of(root, errors);
        for (String e : errors) { LogWriter.error("RWBATTLE " + from + ": " + e); }
        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("animations").entrySet()) {
            AnimClip clip = lib.clipOrNull(e.getKey());
            JsonObject o = e.getValue().getAsJsonObject();
            if (clip != null && o.has("battle")) { out.put(e.getKey(), new Entry(clip, o.getAsJsonObject("battle"))); }
        }
    }

    /** What the server needs of them. */
    static Moves moves(TreeMap<String, Entry> clips) {
        List<Move> out = new ArrayList<Move>();
        for (Map.Entry<String, Entry> e : clips.entrySet()) {
            Entry b = e.getValue();
            Move.Kind kind;
            try { kind = Move.Kind.valueOf(b.kind().toUpperCase(java.util.Locale.ROOT)); }
            catch (IllegalArgumentException x) { LogWriter.error("RWBATTLE clip " + e.getKey() + ": unknown kind " + b.kind()); continue; }
            if (kind == Move.Kind.STANCE) { continue; }
            int arms = 0;
            String names = b.battle.has("arms") ? b.battle.get("arms").getAsString() : "all";
            for (Arms a : Arms.values()) { if (names.equals("all") || (" " + names + " ").contains(" " + a.name().toLowerCase(java.util.Locale.ROOT) + " ")) { arms |= 1 << a.ordinal(); } }
            int with = 0;
            if (b.battle.has("with")) { for (Edge a : Edge.values()) { if ((" " + b.battle.get("with").getAsString() + " ").contains(" " + a.name().toLowerCase(java.util.Locale.ROOT) + " ")) { with |= 1 << a.ordinal(); } } }
            int length = Math.max(1, Math.round(b.clip.length * 20)), hit = Math.min(length, Math.round(b.number("hit", 0) * 20));
            Move m = new Move(out.size(), e.getKey(), kind, arms, b.number("weight", 1), hit, length, b.number("step", 0), b.number("push", 0), b.number("ward", 1), b.flag("heavy"));
            m.with = with;
            if (kind == Move.Kind.RIDE) { m.lane = (int) b.number("lane", Move.ANY); }
            out.add(m);
        }
        return new Moves(out);
    }
}
