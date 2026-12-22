package noppes.npcs.rework.rig;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import noppes.npcs.rework.rig.client.GeoMesh;
import org.junit.Test;
import static org.junit.Assert.*;

/** Load the real shipped pack and exercise its combat hooks in the production JS engine. */
public class BehemothPackTest {
    private static InputStream resource(String name) {
        InputStream in = BehemothPackTest.class.getResourceAsStream(
                "/assets/customnpcs/rig/creatures/behemoth/" + name);
        assertNotNull(name, in);
        return in;
    }

    @Test public void firstInstallLoadsAndReloadPreservesOwnerEdits() throws Exception {
        Path root = Files.createTempDirectory("behemoth-pack");
        Path creatures = root.resolve("creatures");
        try {
            RigCreatureAssets.installBundled(creatures);
            RigCreatureAssets.Snapshot snapshot = RigCreatureAssets.read(creatures, false);
            assertTrue(snapshot.packs.containsKey("logbreaker"));
            RigModels.Model model = snapshot.models.get("behemoth");
            assertNotNull(model);
            assertTrue(model.errors.toString(), model.errors.isEmpty());
            for (String role : new String[]{"idle", "walk", "hurt", "death", "log_swing", "log_slam"}) {
                assertTrue(role, model.clips.has(role));
            }
            JsonObject geo = new JsonParser().parse(new String(model.geometry, StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
            GeoMesh mesh = new GeoMesh(geo);
            assertTrue(mesh.quadCount() > 0);
            assertTrue(mesh.hasBone("held_log"));
            assertFalse("RigClient strips action-only props from idle and walk", Pose.isProp("held_log"));
            assertFalse(noppes.npcs.rework.anim.PoseBlend.isProp("held_log"));
            assertTrue(mesh.hasBone("handR"));
            AnimClip swing = model.clips.clipOrNull("log_swing");
            int hits = 0;
            for (AnimEvent e : swing.events) {
                if (!e.type.equals("hit")) { continue; }
                hits++;
                assertEquals(17F / 30, e.time, 0.0001F);
                assertEquals("arc", e.getString("shape", ""));
            }
            assertEquals("one impact, no duplicate melee hit", 1, hits);
            for (float t = 0; t <= swing.length; t += 0.025F) {
                assertEquals("the log never disappears", 1, swing.sample(t, new Pose()).get("held_log")[Pose.SCALE], 0);
            }
            AnimClip slam = model.clips.clipOrNull("log_slam");
            hits = 0;
            for (AnimEvent e : slam.events) {
                if (e.type.equals("hit")) { hits++; assertEquals("circle", e.getString("shape", "")); }
            }
            assertEquals("one shock wave", 1, hits);
            Path config = root.resolve("creatures/behemoth/creature.json");
            String own = "{\"name\":\"My Behemoth\"}";
            Files.write(config, own.getBytes(StandardCharsets.UTF_8));
            RigCreatureAssets.installBundled(creatures);
            assertEquals(own, new String(Files.readAllBytes(config), StandardCharsets.UTF_8));
            assertTrue(RigCreatureAssets.read(creatures, false).packs.containsKey("behemoth"));
        } finally {
            try (java.util.stream.Stream<Path> paths = Files.walk(root)) {
                paths.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                    try { Files.delete(p); } catch (java.io.IOException e) { throw new RuntimeException(e); }
                });
            }
        }
    }

    @Test public void combatScriptInitializesOnceAndDoesNotRestartAnActiveSwing() throws Exception {
        ScriptEngine engine = new ScriptEngineManager().getEngineByName("nashorn");
        assertNotNull(engine);
        try (InputStream in = resource("script.js")) {
            engine.eval(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        // the NPC looks along +z; foe(id, x, z) is a mob that attacks it
        engine.eval("var near=[], now=0; var world={getTotalTime:function(){return now;},getNearbyEntities:function(p,r,t){return near;}};"
                + "function foe(id,x,z){return {getX:function(){return x;},getZ:function(){return z;},isAlive:function(){return true;},"
                + "getType:function(){return 3;},getUUID:function(){return id;},getAttackTarget:function(){return npc;}};}"
                + "var health=0, strength=0, speed=0, initialized=false, active='', plays=0, clears=0, canceled=false;"
                + "var melee={setStrength:function(v){strength=v;},setRange:function(v){},setDelay:function(v){}};"
                + "var stats={setMaxHealth:function(v){},getMelee:function(){return melee;}};"
                + "var npc={getStats:function(){return stats;},setHealth:function(v){health=v;},"
                + "getDisplay:function(){return {setTitle:function(v){}};},"
                + "getAi:function(){return {setWalkingSpeed:function(v){speed=v;}};},"
                + "getStoreddata:function(){return {has:function(k){return initialized;},put:function(k,v){initialized=true;}};},"
                + "getWorld:function(){return world;},getPos:function(){return null;},getX:function(){return 0;},getZ:function(){return 0;},"
                + "getRotation:function(){return 0;},getUUID:function(){return 'me';},getAttackTarget:function(){return near[0];},"
                + "updateClient:function(){},clearNavigation:function(){clears++;}};"
                + "Animators={of:function(n){return {getClip:function(){return active;},play:function(v){active=v;plays++;}};}};"
                + "var e={npc:npc,setCanceled:function(v){canceled=v;}}; init(e);");
        assertEquals(500, ((Number) engine.eval("health")).intValue());
        assertEquals(50, ((Number) engine.eval("strength")).intValue());
        assertEquals(2, ((Number) engine.eval("speed")).intValue());
        engine.eval("health=73; strength=18; init(e);");
        assertEquals("reload must not heal the NPC", 73, ((Number) engine.eval("health")).intValue());
        assertEquals("owner's edited stats survive", 18, ((Number) engine.eval("strength")).intValue());
        engine.eval("meleeAttack(e); meleeAttack(e); tick(e);");
        assertEquals(Boolean.TRUE, engine.eval("canceled"));
        assertEquals("log_swing", engine.eval("active"));
        assertEquals(1, ((Number) engine.eval("plays")).intValue());
        assertEquals(2, ((Number) engine.eval("clears")).intValue());
        engine.eval("active=''; meleeAttack(e);");
        assertEquals(2, ((Number) engine.eval("plays")).intValue());
        assertEquals("alone: the swing", "log_swing", engine.eval("active"));
        engine.eval("near=[foe('a',0,3), foe('b',1,3)]; active=''; meleeAttack(e);");
        assertEquals("both in front: the swing", "log_swing", engine.eval("active"));
        engine.eval("near=[foe('a',0,3), foe('b',-1,-3)]; active=''; meleeAttack(e);");
        assertEquals("one behind him: the slam", "log_slam", engine.eval("active"));
        engine.eval("active=''; now=60; meleeAttack(e);");
        assertEquals("not again so soon", "log_swing", engine.eval("active"));
        engine.eval("active=''; now=200; meleeAttack(e);");
        assertEquals("log_slam", engine.eval("active"));
        engine.eval("near=[foe('a',0,3), foe('b',0,-7)]; active=''; now=400; meleeAttack(e);");
        assertEquals("too far behind", "log_swing", engine.eval("active"));
    }
}
