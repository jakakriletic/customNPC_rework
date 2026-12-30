package noppes.npcs.rework.soul;

import static org.junit.Assert.*;
import org.junit.Test;
import com.google.gson.JsonElement;
import java.util.HashSet;
import java.util.Set;

public class HarryTest {
    @Test public void restrictedTools() {
        Set<String> names = new HashSet<>();
        for (JsonElement e : Tools.freightTools()) {
            String name = e.getAsJsonObject().get("name").getAsString();
            assertTrue(Tools.civilian(name, "open"));
            names.add(name);
        }
        for (String key : "army army_order my_men soldiers army_create raise_army team_order companions ship garrison dismiss_soldiers".split(" ")) {
            assertFalse(names.contains(key));
            assertFalse(Tools.civilian(key, ""));
        }
        assertTrue(names.containsAll(java.util.Arrays.asList("map", "look", "freight", "assign_slaves")));
        assertFalse(Tools.civilian("work", "open; kill Karl"));
        assertFalse(Tools.civilian("work", "give bread\nhunt sheep"));
        assertTrue(Tools.civilian("work", "take bread 8; give bread 8"));
        assertEquals(-25, Tools.triple("-25 67 18").getX());
    }
    @Test(expected = Mcp.Refused.class) public void rejectsIncompleteSource() { Tools.triple("2 3"); }
}
