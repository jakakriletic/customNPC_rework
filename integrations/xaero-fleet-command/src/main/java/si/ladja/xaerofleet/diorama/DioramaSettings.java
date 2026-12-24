package si.ladja.xaerofleet.diorama;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Properties;

/** The player's choice between the model view and Xaero's flat map, kept beside the other configs. */
public final class DioramaSettings {
    public static final String FILE_NAME = "xaerofleetcommand-diorama.properties";
    private static File file;
    private static boolean enabled = true;
    /** Drawing threads, 0: chosen by the number of processors. */
    private static int threads;

    private DioramaSettings() { }

    public static void useFile(File where) {
        file = where;
        enabled = true;
        threads = 0;
        if (!where.isFile()) return;
        Properties p = new Properties();
        try (InputStream in = new FileInputStream(where)) {
            p.load(in);
            enabled = !"false".equalsIgnoreCase(p.getProperty("enabled", "true").trim());
            threads = Math.max(0, Math.min(8, Integer.parseInt(p.getProperty("threads", "0").trim())));
        } catch (IOException | IllegalArgumentException ignored) { }
    }

    public static boolean enabled() { return enabled; }

    public static void setEnabled(boolean value) {
        enabled = value;
        if (file == null) return;
        Properties p = new Properties();
        p.setProperty("enabled", Boolean.toString(value));
        p.setProperty("threads", Integer.toString(threads));
        try (OutputStream out = new FileOutputStream(file)) {
            p.store(out, "World map as a model (3D look). threads: 0 = automatic, 1-8");
        } catch (IOException ignored) { }
    }

    static int threads() {
        return threads > 0 ? threads : Math.max(1, Math.min(3, Runtime.getRuntime().availableProcessors() / 4));
    }
}
