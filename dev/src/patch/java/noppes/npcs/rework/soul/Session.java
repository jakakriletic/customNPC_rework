package noppes.npcs.rework.soul;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;

/**
 * One running Claude: the program that is logged in on this computer, open for as long as somebody talks to it. It has no files, no shell and no
 * settings of its own there, only the tools of its {@link Mcp.Kit}. All callbacks come on a thread of its own.
 */
final class Session {
    /** What comes out of it. */
    interface Ear { void said(String text); /** A turn is over. */ void rest(boolean failed, String why); /** The program is gone. */ void gone(String why); }

    private final Ear ear;
    private final String key;
    private Process p;
    private OutputStream in;
    private final File dir;
    volatile String id = "";
    volatile boolean busy, dead;
    volatile long last = System.currentTimeMillis();
    volatile double dollars;
    volatile int turns;
    private volatile String wrong = "";

    /** resume: the id of an earlier session whose memory goes on, or "". */
    Session(String name, String model, String effort, String system, String resume, Mcp.Kit kit, Ear ear) throws IOException {
        this.ear = ear;
        key = Mcp.open(kit);
        dir = new File(System.getProperty("java.io.tmpdir"), "rwsoul" + File.separator + UUID.randomUUID().toString().substring(0, 8));
        dir.mkdirs();
        // The secret of the tools goes to a file only this user can read, not onto the command line.
        File cfg = new File(dir, "tools.json"), sys = new File(dir, "system.txt");
        Files.write(cfg.toPath(), Mcp.config(key).getBytes(StandardCharsets.UTF_8));
        Files.write(sys.toPath(), system.getBytes(StandardCharsets.UTF_8));
        List<String> c = new ArrayList<String>();
        if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) { c.addAll(Arrays.asList("cmd.exe", "/c")); }
        c.addAll(Arrays.asList(CustomNpcs.RwSmartClaudeCommand, "-p", "--model", model, "--input-format", "stream-json", "--output-format", "stream-json", "--verbose", "--tools", "", "--strict-mcp-config", "--mcp-config", cfg.getName(), "--allowedTools", "mcp__world", "--setting-sources", "", "--system-prompt-file", sys.getName()));
        if (!effort.isEmpty()) { c.addAll(Arrays.asList("--effort", effort)); }
        if (!resume.isEmpty()) { c.addAll(Arrays.asList("--resume", resume)); }
        ProcessBuilder b = new ProcessBuilder(c);
        // Always the same folder: sessions are found again by it.
        File home = new File(System.getProperty("java.io.tmpdir"), "rwsoul");
        b.directory(home);
        for (int i = 0; i < c.size(); i++) { if (c.get(i).equals(cfg.getName()) || c.get(i).equals(sys.getName())) { c.set(i, dir.getName() + File.separator + c.get(i)); } }
        b.redirectError(ProcessBuilder.Redirect.to(new File(dir, "log.txt")));
        try { p = b.start(); } catch (IOException bad) { Mcp.close(key); sweep(); throw bad; }
        in = p.getOutputStream();
        Thread t = new Thread("RwSoul " + name) { @Override public void run() { listen(); } };
        t.setDaemon(true);
        t.start();
        LogWriter.info("RWSOUL " + name + " opens his mind (" + model + (resume.isEmpty() ? "" : ", goes on with " + resume) + ")");
    }

    synchronized boolean tell(String text) {
        if (dead) { return false; }
        JsonObject o = new JsonObject(), m = new JsonObject(), w = Mcp.word(text);
        JsonArray c = new JsonArray();
        c.add(w);
        m.addProperty("role", "user"); m.add("content", c);
        o.addProperty("type", "user"); o.add("message", m);
        try {
            in.write((o + "\n").getBytes(StandardCharsets.UTF_8));
            in.flush();
            busy = true;
            last = System.currentTimeMillis();
            return true;
        } catch (IOException closed) { return false; }
    }

    private void listen() {
        String why = "";
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            for (String l; (l = r.readLine()) != null; ) {
                if (!l.startsWith("{")) { continue; }
                last = System.currentTimeMillis();
                try { line(new JsonParser().parse(l).getAsJsonObject()); } catch (RuntimeException odd) { LogWriter.error("RWSOUL line", odd); }
            }
        } catch (IOException closed) { /* it was stopped */ }
        dead = true;
        busy = false;
        Mcp.close(key);
        try { why = new String(Files.readAllBytes(new File(dir, "log.txt").toPath()), StandardCharsets.UTF_8).trim(); } catch (IOException none) { /* nothing to tell */ }
        sweep();
        if (why.length() > 300) { why = why.substring(0, 300); }
        ear.gone(wrong.isEmpty() ? why : wrong);
    }

    private void line(JsonObject o) {
        String t = Mcp.str(o, "type", "");
        if (o.has("session_id") && o.get("session_id").isJsonPrimitive()) { id = o.get("session_id").getAsString(); }
        if (t.equals("assistant") && o.has("message")) {
            // Words of helpers of his own would carry a parent; he has none.
            JsonElement c = o.getAsJsonObject("message").get("content");
            if (c != null && c.isJsonArray()) { for (JsonElement e : c.getAsJsonArray()) { JsonObject b = e.getAsJsonObject(); if (Mcp.str(b, "type", "").equals("text") && !o.has("error")) { ear.said(b.get("text").getAsString()); } } }
        } else if (t.equals("result")) {
            busy = false;
            turns++;
            if (o.has("total_cost_usd")) { dollars = o.get("total_cost_usd").getAsDouble(); }
            boolean bad = o.has("is_error") && o.get("is_error").getAsBoolean();
            String why = bad ? Mcp.str(o, "result", Mcp.str(o, "subtype", "error")) : "";
            if (bad) { wrong = why; }
            ear.rest(bad, why);
        }
    }

    /** Closing its ears is enough: it ends by itself and leaves nothing behind. */
    void close() {
        try { in.close(); } catch (IOException gone) { /* it has ended */ }
        final Process q = p;
        Thread t = new Thread("RwSoul farewell") { @Override public void run() { try { if (!q.waitFor(6, java.util.concurrent.TimeUnit.SECONDS)) { q.destroy(); } } catch (InterruptedException stop) { q.destroy(); } } };
        t.setDaemon(true);
        t.start();
    }
    private void sweep() { File[] l = dir.listFiles(); if (l != null) { for (File f : l) { f.delete(); } } dir.delete(); }
}
