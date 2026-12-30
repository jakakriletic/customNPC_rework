package noppes.npcs.rework.soul;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;

/** Who somebody is: one file in customnpcs/characters for each, which people may write themselves. */
final class Character {
    String id = "", name = "", title = "", skin = "", persona = "", voice = "", language = "", model = "", effort = "low", greeting = "";
    int skill = 3;
    double pitch = 1, pace = 1;
    /** His body, when it is not that of a common man: health, blows harder by this, and the part of every blow his armour takes. */
    int health = 20;
    double strength, armour;
    /** His armour is painted on: he puts nothing over it. */
    boolean bare;
    String cloak = "";
    /** How far he wanders from his place when he is free, and after about how many quiet minutes with his lord near he starts something himself; 0 = never. */
    int wander = 22, lively = 9;
    final List<String> gear = new ArrayList<String>();
    /** Whom he calls his men: "Knight 12, Archer 6", and how they answer him. */
    String men = "";
    /** Whether he can call soldiers and fighters out of nowhere; without it he leads only those who stand in the world already. */
    boolean calls = true;
    /** Whether slaves, building and labour are his business; without it he commands soldiers and nothing else. */
    boolean labour = true;
    /** Whose story and places he knows: a file in customnpcs/realm. */
    String realm = "story";
    final List<String> answers = new ArrayList<String>();
    /** What he likes to do when he is free, by the names of Leisure, 0 = never, more = more often. */
    final Map<String, Integer> pastimes = new TreeMap<String, Integer>();
    /** What he shouts himself: charge, muster, victory. */
    final Map<String, List<String>> cries = new TreeMap<String, List<String>>();

    private static final Map<String, Character> ALL = new TreeMap<String, Character>();
    private static final String[] SHIPPED = {"gregor", "marija", "senca", "norman", "harry"};

    static File dir() { File f = new File(CustomNpcs.Dir, "characters"); f.mkdirs(); return f; }
    /** Files written before a new word was known get it from the character they came from. */
    private static JsonObject shipped(String s) {
        try (InputStream in = Character.class.getResourceAsStream("/assets/rwsoul/characters/" + s + ".json")) {
            return in == null ? new JsonObject() : new JsonParser().parse(new java.io.InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException | RuntimeException bad) { return new JsonObject(); }
    }
    static synchronized Character get(String id) { if (ALL.isEmpty()) { load(); } return ALL.get(id == null ? "" : id.toLowerCase(Locale.ROOT)); }
    static synchronized Collection<Character> all() { if (ALL.isEmpty()) { load(); } return new ArrayList<Character>(ALL.values()); }

    /** Reads them all again; what is wrong with a file is told, the others work. */
    static synchronized List<String> load() {
        List<String> bad = new ArrayList<String>();
        ALL.clear();
        for (String s : SHIPPED) {
            File f = new File(dir(), s + ".json");
            if (f.exists() || new File(dir(), s + ".off").exists()) { continue; }
            try (InputStream in = Character.class.getResourceAsStream("/assets/rwsoul/characters/" + s + ".json")) { if (in != null) { Files.copy(in, f.toPath()); } } catch (IOException e) { bad.add(s + ": " + e.getMessage()); }
        }
        File[] l = dir().listFiles();
        if (l == null) { return bad; }
        for (File f : l) {
            if (!f.getName().toLowerCase(Locale.ROOT).endsWith(".json")) { continue; }
            try {
                String t = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                JsonObject o = new JsonParser().parse(t.startsWith("\uFEFF") ? t.substring(1) : t).getAsJsonObject();
                Character c = new Character();
                c.id = f.getName().substring(0, f.getName().length() - 5).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "");
                c.name = Board.clean(Mcp.str(o, "name", c.id), 24);
                c.title = Mcp.str(o, "title", "");
                c.skin = Mcp.str(o, "skin", "");
                c.persona = Mcp.str(o, "persona", "");
                c.voice = Mcp.str(o, "voice", "").replaceAll("[^A-Za-z0-9_-]", "");
                // The tongue he speaks in, whatever he is spoken to in; empty = that of the server.
                c.language = Mcp.str(o, "language", "").toLowerCase(Locale.ROOT);
                c.model = Mcp.str(o, "model", "");
                c.effort = Mcp.str(o, "effort", "low").matches("low|medium|high") ? Mcp.str(o, "effort", "low") : "low";
                c.greeting = Mcp.str(o, "greeting", "");
                c.skill = Math.max(1, Math.min(3, Mcp.num(o, "skill", 3)));
                if (o.has("pitch")) { c.pitch = Math.max(0.6, Math.min(1.6, o.get("pitch").getAsDouble())); }
                if (o.has("pace")) { c.pace = Math.max(0.6, Math.min(1.6, o.get("pace").getAsDouble())); }
                if (!c.model.matches("[A-Za-z0-9._\\[\\]-]*")) { c.model = ""; }
                if (o.has("gear")) { for (JsonElement e : o.getAsJsonArray("gear")) { c.gear.add(e.getAsString()); } }
                if (!o.has("pastimes") && shipped(c.id).has("pastimes")) { o.add("pastimes", shipped(c.id).get("pastimes")); }
                if (o.has("pastimes")) { for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("pastimes").entrySet()) { c.pastimes.put(e.getKey().toLowerCase(Locale.ROOT), Math.max(0, Math.min(1000, e.getValue().getAsInt()))); } }
                c.health = Math.max(1, Math.min(5000, Mcp.num(o, "health", 20)));
                if (o.has("strength")) { c.strength = Math.max(0, Math.min(100, o.get("strength").getAsDouble())); }
                if (o.has("armour")) { c.armour = Math.max(0, Math.min(0.9, o.get("armour").getAsDouble())); }
                c.bare = Mcp.yes(o, "bare", false);
                c.cloak = Mcp.str(o, "cloak", "");
                c.wander = Math.max(6, Math.min(48, Mcp.num(o, "wander", 22)));
                c.lively = Math.max(0, Math.min(240, Mcp.num(o, "lively", 9)));
                c.men = Mcp.str(o, "men", "");
                c.calls = Mcp.yes(o, "calls", Mcp.yes(shipped(c.id), "calls", true));
                c.labour = Mcp.yes(o, "labour", true);
                c.realm = Mcp.str(o, "realm", "story").replaceAll("[^A-Za-z0-9_-]", "");
                if (c.realm.isEmpty()) { c.realm = "story"; }
                if (o.has("answers")) { for (JsonElement e : o.getAsJsonArray("answers")) { c.answers.add(e.getAsString()); } }
                if (o.has("cries")) { for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("cries").entrySet()) { List<String> w = new ArrayList<String>(); for (JsonElement q : e.getValue().getAsJsonArray()) { w.add(q.getAsString()); } c.cries.put(e.getKey(), w); } }
                ALL.put(c.id, c);
            } catch (IOException | RuntimeException e) { bad.add(f.getName() + ": " + e.getMessage()); LogWriter.info("RWSOUL character " + f.getName() + " is not readable: " + e.getMessage()); }
        }
        return bad;
    }

    List<ItemStack> things() {
        List<ItemStack> l = new ArrayList<ItemStack>();
        for (String s : gear) {
            // "a|b": the first of them that this game has.
            String[] w = s.trim().split("\\s+");
            Item i = null;
            for (String x : w[0].split("\\|")) { if (i == null) { i = Item.getByNameOrId(x); } }
            if (i != null) { int n = 1; try { if (w.length > 1) { n = Math.max(1, Math.min(64, Integer.parseInt(w[1]))); } } catch (NumberFormatException odd) { /* one */ } ItemStack z = new ItemStack(i, n); if (z.isItemStackDamageable()) { net.minecraft.nbt.NBTTagCompound t = new net.minecraft.nbt.NBTTagCompound(); t.setBoolean("Unbreakable", true); z.setTagCompound(t); } l.add(z); }
        }
        return l;
    }
}
