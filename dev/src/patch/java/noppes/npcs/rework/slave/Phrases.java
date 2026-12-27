package noppes.npcs.rework.slave;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** M28: what human slaves say, from assets/rwslave/life.json: lines by occasion, and short talks between two of them. */
final class Phrases {
    static final class Said {
        final int who;
        private final String en, sl, f, tf, ftf;
        Said(JsonObject o) { who = o.has("s") ? o.get("s").getAsInt() : 0; en = o.get("en").getAsString(); sl = o.get("sl").getAsString(); f = get(o, "sl_f"); tf = get(o, "sl_tf"); ftf = get(o, "sl_ftf"); }
        private static String get(JsonObject o, String k) { return o.has(k) ? o.get(k).getAsString() : null; }
        /** In Slovene a woman speaks, and is spoken to, in other forms. */
        String say(boolean woman, boolean toWoman) { return Slaves.en() ? en : woman && toWoman && ftf != null ? ftf : woman && f != null ? f : toWoman && tf != null ? tf : sl; }
        int length() { return Slaves.en() ? en.length() : sl.length(); }
    }
    private static Map<String, List<Said>> pools;
    private static final List<List<Said>> TALKS = new ArrayList<List<Said>>();

    private Phrases() { }

    private static void load() {
        if (pools != null) { return; }
        pools = new HashMap<String, List<Said>>();
        try (InputStream in = Phrases.class.getResourceAsStream("/assets/rwslave/life.json")) {
            JsonObject r = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> e : r.getAsJsonObject("pools").entrySet()) { pools.put(e.getKey(), list(e.getValue().getAsJsonArray())); }
            for (JsonElement e : r.getAsJsonArray("chains")) { TALKS.add(list(e.getAsJsonObject().getAsJsonArray("lines"))); }
        } catch (Exception bad) { noppes.npcs.LogWriter.error("RWSLAVE life.json", bad); }
    }
    private static List<Said> list(JsonArray a) { List<Said> l = new ArrayList<Said>(); for (JsonElement e : a) { l.add(new Said(e.getAsJsonObject())); } return l; }

    static String line(String pool, boolean woman, Random r) { load(); List<Said> l = pools.get(pool); return l == null || l.isEmpty() ? null : l.get(r.nextInt(l.size())).say(woman, false); }
    static List<Said> talk(Random r) { load(); return TALKS.isEmpty() ? null : TALKS.get(r.nextInt(TALKS.size())); }
}
