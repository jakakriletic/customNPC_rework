package noppes.npcs.rework.soul;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import noppes.npcs.LogWriter;

/** The hands of the Claude sessions in the game: a small tool server on this computer only, with a secret of its own for every session. */
final class Mcp implements HttpHandler {
    /** Somebody with tools. Called on a thread of the server, never on that of the game. */
    interface Kit { JsonArray tools(); /** The content of the answer, or an exception with what went wrong. */ JsonArray call(String tool, JsonObject args) throws Exception; }

    private static Mcp one;
    private HttpServer server;
    private ExecutorService threads;
    private final Map<String, Kit> kits = new ConcurrentHashMap<String, Kit>();
    private static final SecureRandom DICE = new SecureRandom();

    private Mcp() { }

    static synchronized String open(Kit k) throws IOException {
        if (one == null) {
            Mcp m = new Mcp();
            m.server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 16);
            m.threads = Executors.newCachedThreadPool(new ThreadFactory() { @Override public Thread newThread(Runnable r) { Thread t = new Thread(r, "RwSoul tools"); t.setDaemon(true); return t; } });
            m.server.setExecutor(m.threads);
            m.server.createContext("/mcp", m);
            m.server.start();
            one = m;
        }
        byte[] b = new byte[24];
        DICE.nextBytes(b);
        StringBuilder s = new StringBuilder();
        for (byte x : b) { s.append(String.format("%02x", x)); }
        one.kits.put(s.toString(), k);
        return s.toString();
    }
    static synchronized void close(String key) { if (one != null && key != null) { one.kits.remove(key); } }
    static synchronized void stop() { if (one != null) { one.server.stop(0); one.threads.shutdownNow(); one = null; } }

    static synchronized String url() { return "http://127.0.0.1:" + one.server.getAddress().getPort() + "/mcp"; }

    /** What the program is told about it. */
    static synchronized String config(String key) {
        JsonObject h = new JsonObject(), w = new JsonObject(), s = new JsonObject(), all = new JsonObject();
        h.addProperty("Authorization", "Bearer " + key);
        w.addProperty("type", "http");
        w.addProperty("url", url());
        w.add("headers", h);
        s.add("world", w);
        all.add("mcpServers", s);
        return all.toString();
    }

    @Override public void handle(HttpExchange x) throws IOException {
        try {
            String auth = x.getRequestHeaders().getFirst("Authorization");
            Kit k = auth == null || !auth.startsWith("Bearer ") ? null : kits.get(auth.substring(7));
            // Pages in a browser have no business here.
            if (k == null || x.getRequestHeaders().getFirst("Origin") != null) { send(x, 401, null); return; }
            if (!x.getRequestMethod().equals("POST")) { send(x, 405, null); return; }
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            InputStream in = x.getRequestBody();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) { b.write(buf, 0, n); if (b.size() > 4000000) { send(x, 413, null); return; } }
            JsonElement e = new JsonParser().parse(new String(b.toByteArray(), StandardCharsets.UTF_8));
            if (e.isJsonArray()) {
                JsonArray out = new JsonArray();
                for (JsonElement i : e.getAsJsonArray()) { JsonObject r = answer(k, i.getAsJsonObject()); if (r != null) { out.add(r); } }
                send(x, out.size() == 0 ? 202 : 200, out.size() == 0 ? null : out);
                return;
            }
            JsonObject r = answer(k, e.getAsJsonObject());
            send(x, r == null ? 202 : 200, r);
        } catch (RuntimeException bad) { LogWriter.error("RWSOUL tools", bad); send(x, 400, null); }
        finally { x.close(); }
    }

    private static void send(HttpExchange x, int code, JsonElement e) throws IOException {
        if (e == null) { x.sendResponseHeaders(code, -1); return; }
        byte[] b = e.toString().getBytes(StandardCharsets.UTF_8);
        x.getResponseHeaders().set("Content-Type", "application/json");
        x.sendResponseHeaders(code, b.length);
        x.getResponseBody().write(b);
    }

    private static JsonObject answer(Kit k, JsonObject q) {
        if (!q.has("id")) { return null; }
        JsonObject r = new JsonObject(), out = new JsonObject();
        r.addProperty("jsonrpc", "2.0");
        r.add("id", q.get("id"));
        String m = q.has("method") ? q.get("method").getAsString() : "";
        JsonObject p = q.has("params") && q.get("params").isJsonObject() ? q.getAsJsonObject("params") : new JsonObject();
        if (m.equals("initialize")) {
            JsonObject c = new JsonObject(), s = new JsonObject();
            c.add("tools", new JsonObject());
            s.addProperty("name", "world"); s.addProperty("version", "1");
            out.addProperty("protocolVersion", p.has("protocolVersion") ? p.get("protocolVersion").getAsString() : "2025-06-18");
            out.add("capabilities", c); out.add("serverInfo", s);
        } else if (m.equals("tools/list")) { out.add("tools", k.tools()); }
        else if (m.equals("ping")) { /* an empty answer */ }
        else if (m.equals("tools/call")) {
            JsonArray c;
            try { c = k.call(p.get("name").getAsString(), p.has("arguments") && p.get("arguments").isJsonObject() ? p.getAsJsonObject("arguments") : new JsonObject()); }
            catch (Exception bad) {
                Throwable w = bad instanceof java.util.concurrent.ExecutionException && bad.getCause() != null ? bad.getCause() : bad;
                if (!(w instanceof Refused)) { LogWriter.error("RWSOUL tool " + p.get("name"), bad); }
                c = text(w instanceof Refused ? w.getMessage() : "that went wrong: " + w);
                out.addProperty("isError", true);
            }
            out.add("content", c);
        } else {
            JsonObject e = new JsonObject();
            e.addProperty("code", -32601); e.addProperty("message", "Method not found");
            r.add("error", e);
            return r;
        }
        r.add("result", out);
        return r;
    }

    /** Something he may not or cannot do, in words for him. */
    static final class Refused extends RuntimeException { Refused(String s) { super(s, null, false, false); } }

    static JsonArray text(String s) { JsonArray a = new JsonArray(); a.add(word(s)); return a; }
    static JsonObject word(String s) { JsonObject o = new JsonObject(); o.addProperty("type", "text"); o.addProperty("text", s); return o; }
    static JsonObject picture(byte[] png) { JsonObject o = new JsonObject(); o.addProperty("type", "image"); o.addProperty("data", java.util.Base64.getEncoder().encodeToString(png)); o.addProperty("mimeType", "image/png"); return o; }

    // ---- writing down what a tool takes

    /** args: "name:type:what it is", type is int, num, bool, text or a|b|c; a name with ? may be left out. */
    static JsonObject tool(String name, String what, String... args) {
        JsonObject t = new JsonObject(), s = new JsonObject(), ps = new JsonObject();
        JsonArray must = new JsonArray();
        t.addProperty("name", name); t.addProperty("description", what);
        s.addProperty("type", "object");
        for (String a : args) {
            String[] w = a.split(":", 3);
            JsonObject p = new JsonObject();
            boolean may = w[0].endsWith("?");
            String n = may ? w[0].substring(0, w[0].length() - 1) : w[0];
            switch (w[1]) {
                case "int": p.addProperty("type", "integer"); break;
                case "num": p.addProperty("type", "number"); break;
                case "bool": p.addProperty("type", "boolean"); break;
                case "text": p.addProperty("type", "string"); break;
                case "texts": { p.addProperty("type", "array"); JsonObject i = new JsonObject(); i.addProperty("type", "string"); p.add("items", i); break; }
                default: { p.addProperty("type", "string"); JsonArray e = new JsonArray(); for (String v : w[1].split("\\|")) { e.add(v); } p.add("enum", e); }
            }
            if (w.length > 2) { p.addProperty("description", w[2]); }
            ps.add(n, p);
            if (!may) { must.add(n); }
        }
        s.add("properties", ps);
        s.add("required", must);
        t.add("inputSchema", s);
        return t;
    }
    static String str(JsonObject o, String k, String other) { JsonElement e = o.get(k); return e == null || e.isJsonNull() || !e.isJsonPrimitive() ? other : e.getAsString(); }
    static int num(JsonObject o, String k, int other) { JsonElement e = o.get(k); try { return e == null || e.isJsonNull() ? other : (int) Math.floor(e.getAsDouble()); } catch (RuntimeException bad) { return other; } }
    static boolean yes(JsonObject o, String k, boolean other) { JsonElement e = o.get(k); try { return e == null || e.isJsonNull() ? other : e.getAsBoolean(); } catch (RuntimeException bad) { return other; } }
}
