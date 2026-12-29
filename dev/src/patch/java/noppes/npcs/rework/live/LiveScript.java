package noppes.npcs.rework.live;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.function.Supplier;
import javax.script.Invocable;
import javax.script.ScriptEngine;

/** One script file with command(args) and tick(), read again as soon as it changes. A broken new version leaves the old one in charge. */
final class LiveScript {
    final File file;
    private final Supplier<ScriptEngine> engines;
    private ScriptEngine engine;
    private long stamp = -1, size = -1;
    /** The last error, until a command has told it. */
    String error = "";
    private int failures;
    boolean busy;

    LiveScript(File file, Supplier<ScriptEngine> engines) { this.file = file; this.engines = engines; }

    boolean loaded() { return engine != null; }

    /** True if there is a script to call. */
    boolean load() {
        long s = file.lastModified(), n = file.length();
        if (s == 0 || s == stamp && n == size) { return engine != null; }
        stamp = s; size = n;
        try {
            ScriptEngine e = engines.get();
            if (e == null) { throw new IllegalStateException("no ECMAScript engine"); }
            e.put("DIR", file.getParentFile().getPath());
            e.eval(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
            engine = e; busy = true; failures = 0;
        } catch (Throwable t) { error = "new version of " + file.getName() + " not taken: " + t; }
        return engine != null;
    }

    String command(String[] args) {
        if (!load()) { return error.isEmpty() ? "no script " + file : error; }
        String r;
        try { r = String.valueOf(((Invocable) engine).invokeFunction("command", (Object) args)); busy = true; }
        catch (Throwable t) { r = "ERROR " + t; }
        if (!error.isEmpty()) { r = "ERROR " + error + "\n" + r; error = ""; }
        return r;
    }

    /** Asleep as soon as the script says that there is nothing left to do. */
    void tick() {
        if (!busy || !load()) { return; }
        try { busy = Boolean.TRUE.equals(((Invocable) engine).invokeFunction("tick")); failures = 0; }
        catch (Throwable t) { error = "tick: " + t; if (++failures >= 20) { busy = false; } }
    }
}
