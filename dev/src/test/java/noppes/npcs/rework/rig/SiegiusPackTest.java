package noppes.npcs.rework.rig;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import noppes.npcs.rework.rig.client.GeoMesh;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class SiegiusPackTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test public void installationAndAttackTiming() throws Exception {
        Path dir = temp.newFolder().toPath();
        RigCreatureAssets.installBundled(dir);
        RigCreatureAssets.Snapshot snapshot = RigCreatureAssets.read(dir, false);
        for (String id : new String[]{"mace_rider", "mysterious_man"}) {
            boolean rider = id.equals("mace_rider");
            RigModels.Model model = snapshot.models.get(id);
            assertNotNull(id, model);
            assertTrue(model.errors.toString(), model.errors.isEmpty());
            JsonObject geo = new JsonParser().parse(new String(model.geometry, StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
            GeoMesh mesh = new GeoMesh(geo);
            assertTrue(mesh.hasBone(rider ? "chain" : "staff"));
            assertTrue(mesh.hasBone(rider ? "mace" : "crystal"));
            for (String role : new String[]{"idle", "walk", "hurt", "death"}) {
                assertTrue(role, model.clips.has(role));
            }
            AnimClip clip = model.clips.clipOrNull(rider ? "chain_strike" : "cast_bolt");
            if (!rider) {
                assertTrue(mesh.hasBone("wrist"));
                assertTrue(mesh.hasBone("orb_tip"));
                float[] tip = new float[6];
                assertTrue(clip.samplePosition("orb_tip", 11F / 30, tip));
                assertEquals(3.03F, tip[Pose.POS], .1F);
                assertEquals(20.12F, tip[Pose.POS + 1], .1F);
                assertEquals(-27.29F, tip[Pose.POS + 2], .1F);
                assertFalse(clip.samplePosition("missing", 0, tip));
            }
            int impacts = 0;
            for (AnimEvent e : clip.events) {
                if (e.type.equals("sound")) { continue; }
                assertEquals(rider ? "hit" : "magic_bolt", e.type);
                if (rider) { assertEquals("line", e.getString("shape","")); }
                assertEquals(11F / 30, e.time, .0001F);
                impacts++;
            }
            assertEquals(1, impacts);
        }
    }

    @Test public void lineHasConstantWidthAndExcludesRear() {
        assertTrue(RigEvents.inLine(.6, 3, 0, 1, .8));
        assertFalse(RigEvents.inLine(.9, 4, 0, 1, .8));
        assertFalse(RigEvents.inLine(0, -1, 0, 1, .8));
        assertTrue(RigEvents.inLine(-3, .7, -1, 0, .8));
    }
}
