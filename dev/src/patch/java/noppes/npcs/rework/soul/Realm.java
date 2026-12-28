package noppes.npcs.rework.soul;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.util.math.BlockPos;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;

/**
 * What all characters of one realm know: its story by topics and its places by name. One file in customnpcs/realm, which people may write
 * and which the characters write on when their lord tells them news. Whoever is awake hears of every change with the next word to him.
 */
final class Realm {
    static final class Place { int x, y, z; String about = ""; BlockPos at() { return new BlockPos(x, y, z); } }
    static final int TOPICS = 40, PLACES = 80, LONG = 900;

    final String id;
    final Map<String, String> story = new LinkedHashMap<String, String>();
    final Map<String, Place> places = new LinkedHashMap<String, Place>();
    /** The made ways of the realm by name, each a row of points: over stairs, bridges and through gates, not over the hill. Written in the file by people. */
    final Map<String, List<BlockPos>> roads = new LinkedHashMap<String, List<BlockPos>>();
    /** Every change since the start, in words; a character remembers how many of them he has heard. */
    final List<String> news = new ArrayList<String>();
    private File file;

    private static final Map<String, Realm> ALL = new TreeMap<String, Realm>();

    Realm(String id) { this.id = id; }

    static Realm of(String id) {
        Realm r = ALL.get(id);
        if (r == null) { r = new Realm(id); File d = new File(CustomNpcs.Dir, "realm"); d.mkdirs(); r.file = new File(d, id + ".json"); r.load(); r.news.clear(); ALL.put(id, r); }
        return r;
    }
    /** Reads the files again; what has changed in them is news. */
    static void reload() { for (Realm r : ALL.values()) { r.load(); } }

    private void load() {
        if (!file.exists()) { return; }
        try { read(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8)); } catch (IOException | RuntimeException bad) { LogWriter.error("RWSOUL realm " + file.getName(), bad); }
    }
    void read(String text) {
        JsonObject o = new JsonParser().parse(text.startsWith("\uFEFF") ? text.substring(1) : text).getAsJsonObject();
        Map<String, String> s = new LinkedHashMap<String, String>();
        Map<String, Place> p = new LinkedHashMap<String, Place>();
        if (o.has("story")) { for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("story").entrySet()) { s.put(e.getKey(), e.getValue().getAsString()); } }
        if (o.has("places")) { for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("places").entrySet()) { JsonObject q = e.getValue().getAsJsonObject(); Place a = new Place(); a.x = q.get("x").getAsInt(); a.y = q.get("y").getAsInt(); a.z = q.get("z").getAsInt(); a.about = Mcp.str(q, "about", ""); p.put(e.getKey(), a); } }
        Map<String, List<BlockPos>> w = new LinkedHashMap<String, List<BlockPos>>();
        if (o.has("roads")) { for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("roads").entrySet()) { List<BlockPos> l = new ArrayList<BlockPos>(); for (JsonElement q : e.getValue().getAsJsonArray()) { l.add(new BlockPos(q.getAsJsonArray().get(0).getAsInt(), q.getAsJsonArray().get(1).getAsInt(), q.getAsJsonArray().get(2).getAsInt())); } w.put(e.getKey(), l); } }
        for (String k : story.keySet()) { if (!s.containsKey(k)) { news.add("no longer true: " + k); } }
        for (Map.Entry<String, String> e : s.entrySet()) { if (!e.getValue().equals(story.get(e.getKey()))) { news.add(e.getKey() + ": " + e.getValue()); } }
        for (String k : places.keySet()) { if (!p.containsKey(k)) { news.add("no such place any more: " + k); } }
        for (Map.Entry<String, Place> e : p.entrySet()) { Place was = places.get(e.getKey()); if (was == null || !line(e.getKey(), was).equals(line(e.getKey(), e.getValue()))) { news.add("place " + line(e.getKey(), e.getValue())); } }
        story.clear(); story.putAll(s); places.clear(); places.putAll(p); roads.clear(); roads.putAll(w);
    }
    String write() {
        JsonObject o = new JsonObject(), s = new JsonObject(), p = new JsonObject();
        for (Map.Entry<String, String> e : story.entrySet()) { s.addProperty(e.getKey(), e.getValue()); }
        for (Map.Entry<String, Place> e : places.entrySet()) { JsonObject q = new JsonObject(); q.addProperty("x", e.getValue().x); q.addProperty("y", e.getValue().y); q.addProperty("z", e.getValue().z); q.addProperty("about", e.getValue().about); p.add(e.getKey(), q); }
        o.add("story", s); o.add("places", p);
        if (!roads.isEmpty()) {
            JsonObject w = new JsonObject();
            for (Map.Entry<String, List<BlockPos>> e : roads.entrySet()) { JsonArray l = new JsonArray(); for (BlockPos b : e.getValue()) { JsonArray q = new JsonArray(); q.add(b.getX()); q.add(b.getY()); q.add(b.getZ()); l.add(q); } w.add(e.getKey(), l); }
            o.add("roads", w);
        }
        return new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o);
    }
    private void save() {
        if (file == null) { return; }
        try {
            File n = new File(file.getPath() + ".new");
            Files.write(n.toPath(), write().getBytes(StandardCharsets.UTF_8));
            // One step back is always there, should somebody have told nonsense.
            if (file.exists()) { Files.copy(file.toPath(), new File(file.getPath() + ".old").toPath(), StandardCopyOption.REPLACE_EXISTING); }
            Files.move(n.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException bad) { LogWriter.error("RWSOUL realm " + file.getName(), bad); }
    }

    private static String line(String n, Place p) { return n + " (x " + p.x + " y " + p.y + " z " + p.z + ")" + (p.about.isEmpty() ? "" : ": " + p.about); }
    private static <T> String key(Map<String, T> m, String name) {
        String q = Board.plain(name).trim();
        if (q.isEmpty()) { return null; }
        for (String k : m.keySet()) { if (Board.plain(k).trim().equals(q)) { return k; } }
        // "the castle gate" is the longest name in it, not the castle; a part of two names is neither of them.
        String only = null;
        for (String k : m.keySet()) { if (q.contains(Board.plain(k)) && (only == null || k.length() > only.length())) { only = k; } }
        if (only != null) { return only; }
        for (String k : m.keySet()) { if (Board.plain(k).contains(q)) { if (only != null) { return null; } only = k; } }
        return only;
    }

    /** One topic anew, or some words more to it. Null when done, else what is wrong. */
    String tell(String topic, String text, boolean more) {
        String t = Board.clean(topic, 60), k = key(story, t);
        if (t.isEmpty() || text.trim().isEmpty()) { return "it needs a topic and a text"; }
        if (k == null) { if (story.size() >= TOPICS) { return "the story has " + TOPICS + " topics already; put it to one of them"; } k = t; }
        String all = (more && story.containsKey(k) ? story.get(k) + " " : "") + text.replaceAll("\\s+", " ").trim();
        if (all.length() > LONG) { return "a topic holds " + LONG + " letters and this would be " + all.length() + "; write the whole topic anew and shorter (set)"; }
        story.put(k, all); news.add(k + ": " + all); save();
        return null;
    }
    boolean drop(String topic) { String k = key(story, topic); if (k == null) { return false; } story.remove(k); news.add("no longer true: " + k); save(); return true; }
    String mark(String name, BlockPos at, String about) {
        String t = Board.clean(name, 48), k = key(places, t);
        if (t.isEmpty()) { return "it needs a name"; }
        if (k != null && !Board.plain(k).equals(Board.plain(t))) { k = null; }
        if (k == null) { if (places.size() >= PLACES) { return "there are " + PLACES + " places already"; } k = t; }
        Place p = places.containsKey(k) ? places.get(k) : new Place();
        if (at != null) { p.x = at.getX(); p.y = at.getY(); p.z = at.getZ(); } else if (!places.containsKey(k)) { return "where is it?"; }
        if (!about.trim().isEmpty()) { p.about = Board.clean(about, 300); }
        places.put(k, p); news.add("place " + line(k, p)); save();
        return null;
    }
    boolean unmark(String name) { String k = key(places, name); if (k == null) { return false; } places.remove(k); news.add("no such place any more: " + k); save(); return true; }
    Place place(String name) { String k = key(places, name); return k == null ? null : places.get(k); }
    String name(String name) { return key(places, name); }
    String names() { return String.join(", ", places.keySet()); }

    /** What it costs to go there across country: a slope counts far more than a way round, so nobody climbs a rock beside its stairs. */
    private static double wild(BlockPos a, BlockPos b) { double x = a.getX() - b.getX(), y = a.getY() - b.getY(), z = a.getZ() - b.getZ(); return 4 * Math.sqrt(x * x + z * z) + 3 * y * y; }
    /** The points of the best road between the two, in the order he comes to them, up or down; empty when it is better to go straight. */
    List<BlockPos> way(BlockPos from, BlockPos to) {
        double best = wild(from, to);
        List<BlockPos> out = new ArrayList<BlockPos>();
        for (List<BlockPos> r : roads.values()) {
            for (int i = 0; i < r.size(); i++) { for (int step = -1; step < 2; step += 2) {
                double c = wild(from, r.get(i));
                for (int k = i + step; k >= 0 && k < r.size(); k += step) {
                    c += Math.sqrt(r.get(k).distanceSq(r.get(k - step)));
                    if (c + wild(r.get(k), to) < best) {
                        best = c + wild(r.get(k), to); out.clear();
                        for (int q = i; q != k + step; q += step) { out.add(r.get(q)); }
                    }
                }
            } }
        }
        while (!out.isEmpty() && out.get(0).distanceSq(from) < 9) { out.remove(0); }
        while (!out.isEmpty() && out.get(out.size() - 1).distanceSq(to) < 9) { out.remove(out.size() - 1); }
        return out;
    }

    String text() {
        if (story.isEmpty() && places.isEmpty()) { return "(nothing told yet)"; }
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, String> e : story.entrySet()) { b.append("- ").append(e.getKey()).append(": ").append(e.getValue()).append('\n'); }
        if (!places.isEmpty()) { b.append("PLACES (north is smaller z, east is larger x)\n"); for (Map.Entry<String, Place> e : places.entrySet()) { b.append("- ").append(line(e.getKey(), e.getValue())).append('\n'); } }
        if (!roads.isEmpty()) { b.append("ROADS (`move` takes them by itself wherever they lead, up and down; never over the hill): ").append(String.join(", ", roads.keySet())).append('\n'); }
        return b.toString();
    }
}
