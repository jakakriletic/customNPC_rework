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
    String id = "", name = "", title = "", skin = "", persona = "", voice = "", model = "", effort = "low", greeting = "";
    int skill = 3;
    double pitch = 1, pace = 1;
    final List<String> gear = new ArrayList<String>();

    private static final Map<String, Character> ALL = new TreeMap<String, Character>();
    private static final String[] SHIPPED = {"gregor", "marija", "senca"};

    static File dir() { File f = new File(CustomNpcs.Dir, "characters"); f.mkdirs(); return f; }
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
                c.voice = Mcp.str(o, "voice", "");
                c.model = Mcp.str(o, "model", "");
                c.effort = Mcp.str(o, "effort", "low").matches("low|medium|high") ? Mcp.str(o, "effort", "low") : "low";
                c.greeting = Mcp.str(o, "greeting", "");
                c.skill = Math.max(1, Math.min(3, Mcp.num(o, "skill", 3)));
                if (o.has("pitch")) { c.pitch = Math.max(0.6, Math.min(1.6, o.get("pitch").getAsDouble())); }
                if (o.has("pace")) { c.pace = Math.max(0.6, Math.min(1.6, o.get("pace").getAsDouble())); }
                if (!c.model.matches("[A-Za-z0-9._\\[\\]-]*")) { c.model = ""; }
                if (o.has("gear")) { for (JsonElement e : o.getAsJsonArray("gear")) { c.gear.add(e.getAsString()); } }
                ALL.put(c.id, c);
            } catch (IOException | RuntimeException e) { bad.add(f.getName() + ": " + e.getMessage()); LogWriter.info("RWSOUL character " + f.getName() + " is not readable: " + e.getMessage()); }
        }
        return bad;
    }

    List<ItemStack> things() {
        List<ItemStack> l = new ArrayList<ItemStack>();
        for (String s : gear) {
            String[] w = s.trim().split("\\s+");
            Item i = Item.getByNameOrId(w[0]);
            if (i != null) { int n = 1; try { if (w.length > 1) { n = Math.max(1, Math.min(64, Integer.parseInt(w[1]))); } } catch (NumberFormatException odd) { /* one */ } l.add(new ItemStack(i, n)); }
        }
        return l;
    }
}
