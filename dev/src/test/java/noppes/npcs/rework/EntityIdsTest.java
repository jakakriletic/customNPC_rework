package noppes.npcs.rework;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/** M28: a corpse and a shot of a gun both had number 99, so a client took every corpse for a shot and crashed. Numbers of entities in the network are unique. */
public class EntityIdsTest {
    private static final Pattern ID = Pattern.compile("\\.id\\((?:new ResourceLocation\\([^)]*\\)|[\\w.]+), *(\\d+)\\)");
    private final Map<String, String> seen = new HashMap<String, String>();

    @Test public void everyKindHasItsOwnNumber() throws Exception {
        walk(new File("src/patch/java/noppes/npcs/rework"));
        assertTrue("found only " + seen, seen.size() >= 9);
    }
    private void walk(File d) throws Exception {
        for (File f : d.listFiles()) {
            if (f.isDirectory()) { walk(f); continue; }
            String s = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            if (!s.contains("EntityEntryBuilder")) { continue; }
            Matcher m = ID.matcher(s);
            while (m.find()) { String had = seen.put(m.group(1), f.getName()); assertNull(m.group(1) + " in " + had + " and " + f.getName(), had); }
        }
    }
}
