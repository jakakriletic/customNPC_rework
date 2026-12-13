package noppes.npcs.rework.clonetabs;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

/**
 * Owner notes per clone tab ("tukaj so Williamsovi vitezi"). Client-only, kept in
 * {@code .minecraft/customnpcs/clone-tab-notes.json}: local clone tabs under "local",
 * server clone tabs per server address (or per singleplayer world), so no packet changes.
 */
public final class CloneTabNotes {
    public static final int MAX_NOTE = 40;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static JsonObject root;

    private CloneTabNotes() {}

    static String scope(boolean server) {
        if (!server) { return "local"; }
        Minecraft mc = Minecraft.getMinecraft();
        ServerData data = mc.getCurrentServerData();
        if (data != null && data.serverIP != null && !data.serverIP.isEmpty()) {
            return "server:" + data.serverIP.trim().toLowerCase(Locale.ROOT);
        }
        if (mc.getIntegratedServer() != null) { return "world:" + mc.getIntegratedServer().getFolderName(); }
        return "server:unknown";
    }

    public static String get(boolean server, int tab) {
        JsonElement scope = load().get(scope(server));
        if (scope == null || !scope.isJsonObject()) { return ""; }
        JsonElement note = scope.getAsJsonObject().get(Integer.toString(tab));
        return note == null || !note.isJsonPrimitive() ? "" : note.getAsString();
    }

    public static void set(boolean server, int tab, String note) {
        String clean = note == null ? "" : note.trim();
        if (clean.length() > MAX_NOTE) { clean = clean.substring(0, MAX_NOTE); }
        if (clean.equals(get(server, tab))) { return; }
        String key = scope(server);
        JsonObject all = load();
        JsonObject scope = all.has(key) && all.get(key).isJsonObject() ? all.getAsJsonObject(key) : new JsonObject();
        if (clean.isEmpty()) { scope.remove(Integer.toString(tab)); } else { scope.addProperty(Integer.toString(tab), clean); }
        if (scope.size() == 0) { all.remove(key); } else { all.add(key, scope); }
        write(all);
    }

    private static File file() {
        return new File(new File(Minecraft.getMinecraft().mcDataDir, "customnpcs"), "clone-tab-notes.json");
    }

    private static JsonObject load() {
        if (root != null) { return root; }
        root = new JsonObject();
        File file = file();
        if (file.isFile()) {
            try (Reader in = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
                JsonElement parsed = new JsonParser().parse(in);
                if (parsed != null && parsed.isJsonObject()) { root = parsed.getAsJsonObject(); }
            } catch (Exception e) {
                System.err.println("[CustomNPCs] clone tab notes unreadable, starting empty: " + e);
            }
        }
        return root;
    }

    private static void write(JsonObject all) {
        File file = file();
        try {
            file.getParentFile().mkdirs();
            File tmp = new File(file.getParentFile(), file.getName() + ".tmp");
            try (Writer out = Files.newBufferedWriter(tmp.toPath(), StandardCharsets.UTF_8)) { GSON.toJson(all, out); }
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            System.err.println("[CustomNPCs] could not save clone tab notes: " + e);
        }
    }
}
