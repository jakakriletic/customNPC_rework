package noppes.npcs.rework.live;

import static org.junit.Assert.*;
import java.io.File;
import java.nio.file.Files;
import javax.script.ScriptEngineManager;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class LiveScriptTest {
    @Rule public TemporaryFolder dir = new TemporaryFolder();
    private long at = 1000000000000L;

    private void write(File f, String s) throws Exception { Files.write(f.toPath(), s.getBytes("UTF-8")); assertTrue(f.setLastModified(at += 5000)); }

    @Test public void newVersionIsTakenAtOnceAndABrokenOneIsNot() throws Exception {
        File f = new File(dir.getRoot(), "director.js");
        LiveScript s = new LiveScript(f, () -> new ScriptEngineManager(null).getEngineByName("nashorn"));
        assertTrue(s.command(new String[0]).startsWith("no script"));
        write(f, "var n = 0; function command(a) { return 'one ' + a[0] + ' ' + n; } function tick() { n++; return n < 2; }");
        assertEquals("one x 0", s.command(new String[] {"x"}));
        s.tick(); assertTrue(s.busy);
        s.tick(); assertFalse(s.busy);
        s.tick();
        assertEquals("one x 2", s.command(new String[] {"x"}));
        write(f, "function command(a) { return 'two'; } function tick() { throw 'bad'; }");
        assertEquals("two", s.command(new String[0]));
        write(f, "function command(a { ");
        String r = s.command(new String[0]);
        assertTrue(r, r.startsWith("ERROR new version") && r.endsWith("two"));
        assertEquals("two", s.command(new String[0]));
        for (int i = 0; i < 20; i++) { s.tick(); }
        assertFalse(s.busy);
        assertTrue(s.command(new String[0]).contains("tick: "));
    }
}
