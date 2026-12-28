package noppes.npcs.rework.guns;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.DataInputStream;
import java.util.HashSet;
import java.util.Set;

import com.google.gson.JsonObject;
import net.minecraft.util.math.Vec3d;
import org.junit.Test;

/** M24: what guns.json says keeps to what was asked for, and the sums both sides share. */
public class GunsTest {
    @Test public void twentyOwnGunsWithinTheLimits() {
        int own = 0;
        Set<String> craft = new HashSet<String>();
        for (GunSpec g : GunSpec.ALL) {
            if (!g.pixel) { own++; }
            assertTrue(g.id, craft.add(java.util.Arrays.toString(g.craft)));
            for (String r : g.craft) { assertEquals(g.id, 3, r.length()); assertTrue(g.id + r, r.matches("[ IBGRWLDEUTPOQYFSCZH]{3}")); }
            if (g.shot != null && g.shot.blast > 0) { assertEquals(g.id, 50, g.damage, 0); continue; }
            assertTrue(g.id, g.damage >= 1.5 && g.damage <= 25 && g.head <= 25 && g.head >= g.damage);
            if (g.auto && g.pellets == 1) { assertTrue(g.id, g.damage >= 2 && g.head <= 7); }
            assertTrue(g.id, g.damage * g.pellets <= 25);
        }
        assertEquals(20, own);
    }

    @Test public void everythingAGunNamesIsThere() throws Exception {
        JsonObject points = GunSpec.json("points"), sounds = GunSpec.json("sounds"), poses = GunSpec.json("poses");
        for (GunSpec g : GunSpec.ALL) {
            JsonObject p = points.getAsJsonObject(g.id);
            assertTrue(g.id, p.has("grip") && p.has("support") && p.has("muzzle") && p.has("eject"));
            assertTrue(g.id + " sound", sounds.has(g.sound) && sounds.has(g.loop));
            assertTrue(g.id, poses.getAsJsonObject("types").has(g.type));
            assertNotNull(g.id, GunsTest.class.getResource("/assets/rwguns/textures/guns/" + g.id + ".png"));
            try (DataInputStream in = new DataInputStream(GunsTest.class.getResourceAsStream("/assets/rwguns/meshes/" + g.id + ".mesh"))) { assertEquals(0x52574731, in.readInt()); }
            for (GunSpec.Anim a : new GunSpec.Anim[] {g.reloadAnim, g.cycleAnim}) {
                if (a == null) { continue; }
                for (String s : a.sound) { assertTrue(s, sounds.has(s)); }
                for (GunSpec.Anim.Track t : a.tracks.values()) { for (int i = 1; i < t.at.length; i++) { assertTrue(g.id + " keys in order", t.at[i] >= t.at[i - 1]); } }
                assertTrue(g.id, a.time > 0 || a.fill < a.cut && a.fill > 0);
            }
            if (g.cycleAnim != null) { assertTrue(g.id + " is ready again in time", (g.cycleAnim.wait + g.cycleAnim.time) * 1000 < g.gap()); }
        }
        for (String s : new String[] {"empty", "draw", "aim", "hit", "head", "kill", "casing", "blast", "far_small", "far_rifle", "far_shotgun", "far_sniper", "rocket_fly", "dragon_breath_loop"}) { assertTrue(s, sounds.has(s)); }
    }

    /** Pixel Gun: these three shoot through blocks and their beam hangs in the air for half a second. */
    @Test public void lasersGoThroughBlocksAndHangInTheAir() {
        for (String id : new String[] {"prototype", "antihero_rifle", "laser_minigun"}) { GunSpec g = GunSpec.of(id); assertTrue(id, g.through && g.wall > 0 && g.wall < 1 && g.beam != null); assertEquals(id, 10, g.beamLife, 0); }
        for (GunSpec g : GunSpec.ALL) { assertTrue(g.id, !g.through || g.pixel && g.beam != null); }
    }

    @Test public void roundsAreNeitherLostNorMade() {
        for (int per : new int[] {1, 2, 5, 10, 25}) { for (int lacks = 0; lacks < 60; lacks++) { for (int loose = 0; loose < per; loose++) { for (int items = 0; items < 14; items++) {
            int[] l = GunMath.load(lacks, loose, per, items);
            assertTrue(l[0] <= lacks && l[1] <= items && l[2] >= 0 && l[2] < Math.max(per, 1) + loose);
            assertEquals(loose + per * l[1], l[0] + l[2]);
            assertTrue(l[0] == lacks || l[1] == items && l[2] == 0);
        } } } }
    }

    @Test public void pelletsStayInTheConeAndAreTheSameEverywhere() {
        Vec3d look = GunMath.look(37, -12);
        assertEquals(1, look.lengthVector(), 1e-6);
        assertEquals(0, GunMath.look(0, 0).subtract(new Vec3d(0, 0, 1)).lengthVector(), 1e-6);
        for (int seed = 0; seed < 200; seed++) {
            Vec3d[] a = GunMath.spread(look, 4, seed, 8), b = GunMath.spread(look, 4, seed, 8);
            for (int i = 0; i < 8; i++) { assertEquals(a[i], b[i]); assertTrue(Math.toDegrees(Math.acos(Math.min(1, a[i].dotProduct(look)))) <= 4.01); }
            assertEquals(0, GunMath.spread(look, 0, seed, 1)[0].subtract(look).lengthVector(), 1e-9);
        }
    }

    @Test public void damageFallsWithDistance() {
        GunSpec g = GunSpec.of("ak47");
        assertEquals(1, g.left(10), 0); assertEquals(g.rangeLeft, g.left(500), 0);
        for (double d = 0; d < 120; d++) { assertTrue(g.left(d + 1) <= g.left(d)); }
        assertEquals(1, GunMath.blast(0.5, 5), 0); assertEquals(0, GunMath.blast(5, 5), 0);
        assertTrue(GunMath.blast(3, 5) > 0.3 && GunMath.blast(3, 5) < 0.8);
    }
}
