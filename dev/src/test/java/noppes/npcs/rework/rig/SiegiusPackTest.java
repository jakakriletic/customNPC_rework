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

    @Test public void hammerLandsOnceAndRecovers() throws Exception {
        Path dir = temp.newFolder().toPath();
        RigCreatureAssets.installBundled(dir);
        RigCreatureAssets.Snapshot snapshot = RigCreatureAssets.read(dir, false);
        for (String id : new String[]{"teptac", "gorgon"}) {
            boolean knight = id.equals("gorgon");
            RigModels.Model model = snapshot.models.get(id);
            for (String name : new String[]{"pound", "smash", "sweep", "leap", knight ? "upper" : "quake"}) {
                AnimClip clip = model.clips.clipOrNull(name);
                assertEquals(name, 1, clip.events.stream().filter(e -> e.type.equals("hit")).count());
                AnimEvent blow = clip.events.stream().filter(e -> e.type.equals("hit")).findFirst().get();
                assertTrue(name, blow.getFloat("damage", 0) > 1.3);
                assertTrue(name, clip.length - blow.time > .7);
                assertEquals(name, 1, clip.events.stream().filter(e -> e.type.equals("camera_shake")).count());
                for (AnimEvent e : clip.events) {
                    if ("camera_shake".equals(e.type)) { assertEquals(blow.time, e.time, .03); }
                }
                if ("pound".equals(name)) {
                    assertEquals(knight ? 1.05 : 1.15, blow.time, .001);
                    assertTrue(blow.getFloat("damage", 0) >= 2.2F);
                    assertEquals(knight ? 1 : 0, clip.events.stream().filter(e -> e.type.equals("script")).count());
                }
            }
        }
        String old = "var LANDS = { smash: [15], pound: [10, 21, 33], quake: [18], trample: [13], leap: [23] };";
        assertEquals(old, HeavyBlows.legacyTimers(old));
        assertTrue(HeavyBlows.legacyTimers(old + " // teptac_rage").contains("smash: [20], pound: [23], quake: [24]"));
    }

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
                // the crystal at the release: pushed well forward of him, at the height of his chest or higher
                assertTrue("forward " + tip[Pose.POS + 2], tip[Pose.POS + 2] < -24 && tip[Pose.POS + 2] > -48);
                assertTrue("height " + tip[Pose.POS + 1], tip[Pose.POS + 1] > 18 && tip[Pose.POS + 1] < 44);
                assertTrue("side " + tip[Pose.POS], Math.abs(tip[Pose.POS]) < 16);
                for (String each : model.clips.clipNames()) {
                    assertTrue(each, model.clips.clipOrNull(each).samplePosition("orb_tip", 0, tip));
                }
                assertFalse(clip.samplePosition("missing", 0, tip));
                assertEquals("old volley requests fire one bolt", 1, model.clips.clipOrNull("cast_volley").events.stream().filter(e -> e.type.equals("magic_bolt")).count());
            }
            int impacts = 0;
            for (AnimEvent e : clip.events) {
                if (e.type.equals("sound") || e.type.equals("camera_shake")) { continue; }
                assertEquals(rider ? "hit" : "magic_bolt", e.type);
                if (rider) { assertEquals("line", e.getString("shape","")); }
                assertEquals(11F / 30, e.time, .0001F);
                impacts++;
            }
            assertEquals(1, impacts);
            float[] spin = model.clips.clipOrNull("idle").spin.get(rider ? "spin" : "crystal");
            assertNotNull("turns without end", spin);
            assertTrue(mesh.hasBone(rider ? "spin" : "crystal"));
            assertTrue("a full turn at least twice a second", !rider || spin[1] >= 720);
            AnimClip second = model.clips.clipOrNull(rider ? "boar_charge" : "staff_whirl");
            assertTrue(second.events.stream().anyMatch(e -> e.type.equals("hit")));
            assertTrue(!rider || second.events.stream().anyMatch(e -> e.type.equals("lunge")));
        }
    }

    /** The mace keeps turning the same way, without a jump, through a strike begun at any moment. */
    @Test public void whirlingMaceNeverJumpsOrTurnsBack() throws Exception {
        Path dir = temp.newFolder().toPath();
        RigCreatureAssets.installBundled(dir);
        AnimLibrary clips = RigCreatureAssets.read(dir, false).models.get("mace_rider").clips;
        AnimClip idle = clips.clipOrNull("idle"), strike = clips.clipOrNull("chain_strike");
        float fade = .25F, step = 1F / 60;
        for (float begin = 0; begin < 1; begin += .07F) {
            Float last = null;
            for (float at = -.2F; at < strike.length + .3F; at += step) {
                float time = 100 + begin + at;
                Pose pose = idle.sample(time, new Pose());
                idle.turn(pose, time);
                if (at >= 0 && at <= strike.length) {
                    idle.meet(strike, pose, at, time, .12F, fade);
                    pose.blendOnly(strike.sample(at, new Pose()), Math.min(1, at / .12F) * Math.min(1, (strike.length - at) / fade));
                }
                float angle = pose.get("spin")[Pose.ROT + 1];
                if (last != null) {
                    float moved = ((angle - last) % 360 + 540) % 360 - 180;
                    assertTrue("begin " + begin + " at " + at + " moved " + moved, moved > -1 && moved < 90);
                }
                last = angle;
            }
        }
    }

    @Test public void meetingAngleLiesOnTheTurningSide() {
        for (float start = -700; start < 700; start += 37) {
            for (float rate : new float[]{720, -720}) {
                float in = AnimClip.meeting(start, 40, rate, false), out = AnimClip.meeting(start, 40, rate, true);
                assertEquals(0, Math.IEEEremainder(in - start, 360), .01);
                assertEquals(0, Math.IEEEremainder(out - start, 360), .01);
                assertTrue(rate > 0 ? in <= 40 && in > -320 : in >= 40 && in < 400);
                assertTrue(rate > 0 ? out >= 40 && out < 400 : out <= 40 && out > -320);
            }
        }
    }

    @Test public void combatScriptsChooseTheAttackByDistance() throws Exception {
        String world = "var active='', plays=[], now=1000, clears=0, canceled=0, sees=true, distance=2;"
                + "var target={getX:function(){return distance;},getY:function(){return 64;},getZ:function(){return 0;},getWidth:function(){return .6;},isAlive:function(){return true;}};"
                + "var npc={getX:function(){return 0;},getY:function(){return 64;},getZ:function(){return 0;},getAttackTarget:function(){return target;},"
                + "getWorld:function(){return {getTotalTime:function(){return now;}};},canSeeEntity:function(o){return sees;},clearNavigation:function(){clears++;}};"
                + "Animators={of:function(n){return {getClip:function(){return active;},play:function(v){active=v;plays.push(v);}};}};"
                + "var e={npc:npc,target:target,setCanceled:function(v){canceled++;}};";
        javax.script.ScriptEngine mage = script("mysterious_man");
        mage.eval(world + "var roll=.9; Math.random=function(){return roll;}; meleeAttack(e); meleeAttack(e); active=''; distance=9; meleeAttack(e);"
                + "active=''; roll=.1; meleeAttack(e); active=''; distance=1; roll=.9; now+=239; meleeAttack(e); active=''; now+=1; meleeAttack(e);");
        assertEquals("whirls only against somebody right beside him and seldom", "staff_whirl,cast_bolt,cast_bolt,cast_bolt,staff_whirl", mage.eval("plays.join()"));
        assertEquals("vanilla melee is always cancelled", 6, ((Number) mage.eval("canceled")).intValue());
        javax.script.ScriptEngine rider = script("mace_rider");
        rider.eval(world + "tick(e); distance=7; sees=false; tick(e); sees=true; tick(e); active=''; tick(e); now+=119; tick(e); now+=1; tick(e);"
                + "active=''; distance=3; meleeAttack(e); meleeAttack(e);");
        assertEquals("boar_charge,boar_charge,chain_strike", rider.eval("plays.join()"));
    }

    private static javax.script.ScriptEngine script(String pack) throws Exception {
        javax.script.ScriptEngine engine = new javax.script.ScriptEngineManager().getEngineByName("nashorn");
        assertNotNull(engine);
        try (java.io.InputStream in = SiegiusPackTest.class.getResourceAsStream("/assets/customnpcs/rig/creatures/" + pack + "/script.js")) {
            engine.eval(new java.io.InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return engine;
    }

    @Test public void lineHasConstantWidthAndExcludesRear() {
        assertTrue(RigEvents.inLine(.6, 3, 0, 1, .8));
        assertFalse(RigEvents.inLine(.9, 4, 0, 1, .8));
        assertFalse(RigEvents.inLine(0, -1, 0, 1, .8));
        assertTrue(RigEvents.inLine(-3, .7, -1, 0, .8));
    }
}
