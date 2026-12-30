package noppes.npcs.rework.soul;

import com.google.gson.JsonObject;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** Shared subscription, independent ephemeral turns. No Claude session identifier goes to Codex. */
final class Astra {
    static final String MODEL = "gpt-6.3-astra";
    private static volatile long until;
    private static final Pattern LIMIT = Pattern.compile(
        "\\b(?:rate[ _-]?limit(?:ed|ing|_error)?|usage[ _-]?limit(?:_reached)?|insufficient_quota|quota[ _-]?(?:exceeded|exhausted)|too many requests|"
        + "credit balance is too low|out of extra usage|(?:http|status|error|api error)[: ]+429|"
        + "(?:hit|reached|exceeded) (?:your |the )?(?:claude |session |weekly |monthly |token |usage )?limit)\\b");

    static boolean limited(String why) {
        String s = why.toLowerCase(Locale.ROOT).replace('’', '\'').trim();
        return s.matches("(?s).*\\\"(?:status|status_code|code)\\\"\\s*:\\s*\\\"?429\\b.*")
            || s.equals("429") || s.startsWith("429 ") || LIMIT.matcher(s).find();
    }

    static boolean rejected(JsonObject o) {
        return "rate_limit_event".equals(Mcp.str(o, "type", "")) && o.has("rate_limit_info")
            && o.get("rate_limit_info").isJsonObject()
            && "rejected".equals(Mcp.str(o.getAsJsonObject("rate_limit_info"), "status", ""));
    }

    static boolean active() { return System.currentTimeMillis() < until; }
    static synchronized void blocked(long reset) {
        until = Math.max(until, retryAt(System.currentTimeMillis(), reset));
    }

    static long retryAt(long now, long reset) {
        if (reset > 0 && reset < 10000000000L) { reset *= 1000; }
        return reset > now ? Math.min(reset, now + 86400000L) + 5000 : now + 900000L;
    }

    static String executable() {
        String custom = System.getProperty("rework.soul.codex", "");
        if (!custom.isEmpty()) { return custom; }
        String base = System.getenv("LOCALAPPDATA");
        if (base == null) { return "codex"; }
        File[] versions = new File(base, "OpenAI/Codex/bin").listFiles();
        File latest = null;
        if (versions != null) {
            for (File v : versions) {
                File exe = new File(v, "codex.exe");
                if (exe.isFile() && (latest == null || latest.lastModified() < exe.lastModified())) { latest = exe; }
            }
        }
        return latest == null ? "codex.exe" : latest.getAbsolutePath();
    }

    private volatile Process process;
    private volatile boolean cancelled;
    void cancel() {
        cancelled = true;
        Process q = process;
        if (q != null) { q.destroyForcibly(); }
    }

    /** Only the world kit is configured. The bearer key and the conversation stay out of argv. */
    String run(String prompt, Mcp.Kit kit) throws IOException, InterruptedException {
        File dir = Files.createTempDirectory("rw-astra-").toFile();
        File answer = new File(dir, "answer.txt");
        String key = null;
        try {
            key = Mcp.open(kit);
            List<String> cmd = new ArrayList<>(Arrays.asList(executable(), "exec", "--model", MODEL,
                "--effort", "low", "--sandbox", "read-only", "--ignore-user-config", "--no-subagents",
                "--web-search", "disabled", "--ephemeral", "--skip-git-repo-check",
                "--disable", "shell_tool", "--disable", "apps", "--disable", "plugins",
                "-c", "mcp_servers.world.url=\"" + Mcp.url() + "\"",
                "-c", "mcp_servers.world.bearer_token_env_var=\"RW_WORLD\"",
                "-c", "mcp_servers.world.required=true",
                "-c", "mcp_servers.world.default_tools_approval_mode=\"approve\"",
                "--json", "-o", answer.getName(), "-"));
            ProcessBuilder builder = new ProcessBuilder(cmd).directory(dir);
            builder.environment().put("RW_WORLD", key);
            builder.redirectErrorStream(true);
            builder.redirectOutput(new File(File.separatorChar == '\\' ? "NUL" : "/dev/null"));
            if (cancelled) { throw new InterruptedException(); }
            Process q = builder.start();
            process = q;
            if (cancelled) { throw new InterruptedException(); }
            try (OutputStream input = q.getOutputStream()) { input.write(prompt.getBytes(StandardCharsets.UTF_8)); }
            if (!q.waitFor(180, TimeUnit.SECONDS)) { throw new IOException("timeout"); }
            if (q.exitValue() != 0 || !answer.isFile() || answer.length() > 65536) {
                throw new IOException("Codex exit " + q.exitValue());
            }
            return new String(Files.readAllBytes(answer.toPath()), StandardCharsets.UTF_8).trim();
        } finally {
            Mcp.close(key);
            cancel();
            answer.delete();
            dir.delete();
        }
    }
}
