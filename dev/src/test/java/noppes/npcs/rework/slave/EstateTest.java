package noppes.npcs.rework.slave;

import static org.junit.Assert.*;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.util.math.BlockPos;
import org.junit.BeforeClass;
import org.junit.Test;

/** M47: what a village file says about land, herds and fields. */
public class EstateTest {
    @BeforeClass public static void start() { Bootstrap.register(); }

    private static Estate estate() {
        return Estate.read(new JsonParser().parse(("{'land':[-10,-10,30,30],'wood':[20,20,30,30],'language':'en','pens':[{'beast':'minecraft:cow','keep':4,'box':[0,64,0,9,67,9]},{'beast':'minecraft:chicken','keep':4,'box':[12,64,0,14,66,1]}],"
            + "'fields':[{'crop':'carrot','box':[0,64,12,4,16],'water':[[2,14]]}],'beds':[[1,65,1]],'thralls':{'men':['Osric'],'title':'Thrall','phrases':'vikings'}}").replace('\'', '"')).getAsJsonObject());
    }

    @Test public void theFileIsRead() {
        Estate e = estate();
        assertEquals(2, e.pens.size());
        assertEquals(4, e.pens.get(0).keep);
        assertFalse(e.pens.get(0).small());
        assertTrue(e.pens.get(1).small());
        assertTrue(e.english);
        assertEquals("Thrall", e.title);
        assertEquals(new BlockPos(1, 65, 1), e.beds.get(0));
        assertTrue(e.fields.get(0).wet(2, 14));
        assertFalse(e.fields.get(0).wet(3, 14));
        assertEquals(63, e.fields.get(0).water.get(0).getY());
    }
    @Test public void theLandHasItsBorderAndItsWood() {
        Estate e = estate();
        assertTrue(e.holds(new BlockPos(30, 200, 30)));
        assertFalse(e.holds(new BlockPos(31, 64, 0)));
        assertTrue(e.wood(20, 30));
        assertFalse(e.wood(19, 25));
    }
    @Test public void everyCropHasItsSeed() {
        assertSame(Items.CARROT, Estate.seed("carrot"));
        assertSame(Items.WHEAT_SEEDS, Estate.seed("wheat"));
        assertSame(Blocks.POTATOES, Estate.plant("potato"));
        assertSame(Blocks.BEETROOTS, Estate.plant("beetroot"));
    }
    /** The thralls of the Vikings have a line for every pool the slaves have, and none of it is Slovenian. */
    @Test public void theBookOfTheVikingsIsWhole() throws Exception {
        JsonObject a = book("life"), b = book("life_vikings");
        for (Map.Entry<String, JsonElement> e : a.getAsJsonObject("pools").entrySet()) { assertTrue(e.getKey(), b.getAsJsonObject("pools").has(e.getKey())); }
        assertFalse(b.toString().contains("\"sl\""));
        assertTrue(b.getAsJsonArray("chains").size() > 8);
    }
    private static JsonObject book(String n) throws Exception { try (InputStreamReader r = new InputStreamReader(EstateTest.class.getResourceAsStream("/assets/rwslave/" + n + ".json"), StandardCharsets.UTF_8)) { return new JsonParser().parse(r).getAsJsonObject(); } }
}
