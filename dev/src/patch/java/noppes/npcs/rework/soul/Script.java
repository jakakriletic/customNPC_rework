package noppes.npcs.rework.soul;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import javax.script.Bindings;
import javax.script.ScriptContext;
import javax.script.ScriptEngine;
import javax.script.ScriptEngineFactory;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;

/** Runs a drawing script. It knows numbers, words and the board and nothing else: no files, no net, no classes of the game, and not for long. */
final class Script {
    private Script() { }

    private static final String[] GONE = {"load", "loadWithNewGlobal", "exit", "quit", "Java", "Packages", "java", "javax", "javafx", "org", "com", "edu", "net", "JavaImporter", "JavaAdapter", "engine", "context", "readFully", "readLine", "$EXEC", "$ENV", "$ARG", "$OPTIONS"};
    private static String prelude;

    private static ScriptEngine engine() throws ScriptException {
        // The factory class is only known by its name to the loaders of the game.
        for (ScriptEngineFactory f : new ScriptEngineManager(null).getEngineFactories()) {
            if (!f.getEngineName().contains("Nashorn")) { continue; }
            try {
                // No class passes the filter, and with one there is no way through getClass() either.
                ClassLoader l = f.getClass().getClassLoader();
                Class<?> filter = Class.forName("jdk.nashorn.api.scripting.ClassFilter", true, l);
                Object none = java.lang.reflect.Proxy.newProxyInstance(l, new Class<?>[] {filter}, new java.lang.reflect.InvocationHandler() {
                    @Override public Object invoke(Object p, java.lang.reflect.Method m, Object[] a) { return m.getReturnType() == boolean.class ? Boolean.FALSE : m.getReturnType() == int.class ? (Object) 0 : null; }
                });
                return (ScriptEngine) f.getClass().getMethod("getScriptEngine", String[].class, ClassLoader.class, filter).invoke(f, new String[] {"--no-java", "--no-syntax-extensions"}, l, none);
            } catch (ReflectiveOperationException bad) { throw new ScriptException("no closed engine: " + bad); }
        }
        throw new ScriptException("this Java has no script engine (Java 8 is needed)");
    }

    private static synchronized String prelude() throws ScriptException {
        // For work on it in a test server.
        String live = System.getProperty("rwsoul.prelude");
        if (live != null) { try { return new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(live)), StandardCharsets.UTF_8); } catch (java.io.IOException bad) { throw new ScriptException(bad); } }
        if (prelude == null) {
            try (InputStream in = Script.class.getResourceAsStream("/assets/rwsoul/board.js")) {
                java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
                byte[] b = new byte[8192];
                for (int n; (n = in.read(b)) > 0; ) { o.write(b, 0, n); }
                prelude = new String(o.toByteArray(), StandardCharsets.UTF_8);
            } catch (java.io.IOException | NullPointerException bad) { throw new ScriptException("no board.js: " + bad); }
        }
        return prelude;
    }

    /** Draws. Null when all went well, otherwise what went wrong and where. */
    @SuppressWarnings("deprecation")
    static String run(final Board board, final String text, int seconds) {
        final String[] wrong = {null};
        final boolean[] done = {false};
        board.stop = System.nanoTime() + seconds * 1000000000L;
        Thread t = new Thread("RwSoul drawing") {
            @Override public void run() {
                try {
                    ScriptEngine e = engine();
                    Bindings b = e.getBindings(ScriptContext.ENGINE_SCOPE);
                    for (String k : GONE) { b.remove(k); }
                    b.put("__op", new Door(board));
                    b.put(ScriptEngine.FILENAME, "board");
                    e.eval(prelude());
                    b.remove("__op");
                    b.put(ScriptEngine.FILENAME, "script");
                    e.eval("(function(){\"use strict\";" + text + "\n})()");
                } catch (ScriptException x) { wrong[0] = tell(x); }
                catch (Board.Bad | Blocks12.Unknown x) { wrong[0] = x.getMessage() + line(x); }
                catch (ThreadDeath x) { wrong[0] = "the script ran too long"; }
                catch (Throwable x) { wrong[0] = String.valueOf(x) + line(x); }
                done[0] = true;
            }
        };
        t.setDaemon(true);
        t.start();
        try { t.join(seconds * 1000L + 1500); } catch (InterruptedException gone) { return "stopped"; }
        // A loop that never touches the board cannot be asked to stop.
        if (!done[0]) { t.stop(); return "the script ran too long; is there an endless loop?"; }
        return wrong[0];
    }

    private static String tell(ScriptException x) {
        String m = String.valueOf(x.getMessage()).replace("noppes.npcs.rework.soul.", "").replace("javax.script.ScriptException: ", "");
        m = m.replaceAll(" in <eval> at line number \\d+( at column number \\d+)?", "").replaceAll(" in (script|board) at line number \\d+( at column number \\d+)?", "");
        return (m.length() > 700 ? m.substring(0, 700) : m) + (x.getCause() == null ? "" : line(x.getCause()));
    }
    /** The line of the script in which it happened. */
    private static String line(Throwable x) {
        for (StackTraceElement s : x.getStackTrace()) { if ("script".equals(s.getFileName()) && s.getLineNumber() > 0) { return " (line " + s.getLineNumber() + ")"; } }
        return "";
    }

    /** Public, or the engine may not call it. */
    public static final class Door implements Board.Op {
        private final Board b;
        Door(Board b) { this.b = b; }
        @Override public Object op(String w, Object a, Object c, Object d, Object e, Object f, Object g, Object h) { return b.call(w, a, c, d, e, f, g, h); }
    }
}
