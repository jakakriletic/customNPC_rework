package noppes.npcs.rework.soul;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** M35: the talk that is kept for good, who may read it, and what he notices about his things. */
public class WindowTest {
    @Rule public final TemporaryFolder dir = new TemporaryFolder();

    @Test public void talkSurvivesARestart() throws Exception {
        File f = new File(dir.getRoot(), "a.talk.txt");
        Chronicle c = new Chronicle(f);
        c.add(Chronicle.SAID, "Ana", "Norman", "Kje je\tsekira?\nČakam.");
        c.save();
        c.add(Chronicle.SELF, "Norman", "Ana", "Tu, žal zlomljena.");
        c.save(); c.save();
        Chronicle d = new Chronicle(f);
        assertEquals(2, d.lines.size());
        assertEquals("Kje je sekira? Čakam.", d.lines.get(0).text);
        assertEquals("Norman", d.lines.get(1).who);
        assertEquals(Chronicle.SELF, d.lines.get(1).kind);
        assertEquals(2, Files.readAllLines(f.toPath(), StandardCharsets.UTF_8).size());
    }
    @Test public void brokenLinesAreLeftOut() { assertNull(Chronicle.parse("abc")); assertNull(Chronicle.parse("x\t0\ta\tb\tc")); assertEquals("a\tb", Chronicle.parse("1\t0\ta\tb\ta\tb").text); }
    @Test public void theFileDoesNotGrowWithoutEnd() throws Exception {
        File f = new File(dir.getRoot(), "b.talk.txt");
        Chronicle c = new Chronicle(f);
        for (int i = 0; i < Chronicle.KEPT * 2 + 500; i++) { c.add(Chronicle.EVENT, "", "", "line " + i); if (i % 100 == 0) { c.save(); } }
        c.save();
        int n = Files.readAllLines(f.toPath(), StandardCharsets.UTF_8).size();
        assertTrue("" + n, n <= Chronicle.KEPT * 2 + 200);
        Chronicle d = new Chronicle(f);
        assertEquals("line " + (Chronicle.KEPT * 2 + 499), d.lines.get(d.lines.size() - 1).text);
        assertTrue(d.lines.size() <= Chronicle.KEPT + 200);
    }
    @Test public void aStrangerSeesOnlyHisOwnTalk() {
        assertTrue(new Chronicle.Line(0, Chronicle.SAID, "Bor", "Norman", "x").open("Bor"));
        assertTrue(new Chronicle.Line(0, Chronicle.SELF, "Norman", "Bor", "x").open("Bor"));
        assertFalse(new Chronicle.Line(0, Chronicle.SAID, "Ana", "Norman", "x").open("Bor"));
        assertFalse(new Chronicle.Line(0, Chronicle.SELF, "Norman", "Ana", "x").open("Bor"));
        assertFalse(new Chronicle.Line(0, Chronicle.EVENT, "", "", "x").open(""));
        assertFalse(new Chronicle.Line(0, Chronicle.DEED, "Norman", "", "x").open("Norman"));
    }
    private static Map<String, Integer> bag(Object... o) { Map<String, Integer> m = new LinkedHashMap<String, Integer>(); for (int i = 0; i < o.length; i += 2) { m.put((String) o[i], (Integer) o[i + 1]); } return m; }
    @Test public void heNoticesWhatWasGivenAndTaken() {
        assertEquals("", Window.change(bag("Bow", 1), bag("Bow", 1)));
        assertEquals("gave you 1 Axe, 5 Bread", Window.change(bag("Bread", 5), bag("Axe", 1, "Bread", 10)));
        assertEquals("gave you 1 Axe and took 2 Bread, 1 Bow", Window.change(bag("Bread", 5, "Bow", 1), bag("Axe", 1, "Bread", 3)));
    }
}
