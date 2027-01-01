package noppes.npcs.rework.general;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import noppes.npcs.rework.army.ArmyFreePlan;
import noppes.npcs.rework.formation.FormationMath;
import noppes.npcs.rework.formation.Slot;
import org.junit.Test;

public class GeneralTest {
    @Test public void straightMarchPreservesIrregularRanksInEveryDirection() {
        Order o = new Order();
        o.flags = Order.TRANSLATE | Order.QUIET;
        Order.Group g = new Order.Group();
        g.unit = "South"; g.men = new int[] {7, 23, 12};
        o.groups.add(g);
        Order copy = Order.decode(o.encode());
        assertEquals(o.flags, copy.flags);
        assertArrayEquals(g.men, copy.groups.get(0).men);
        for (double yaw = -180; yaw <= 180; yaw += 7.5) {
            for (double[] p : new double[][] {{3, 5}, {-1.25, 4}, {8.75, -16}}) {
                Slot slot = ArmyFreePlan.offset(p[0], p[1], yaw);
                assertEquals(40 + p[0], FormationMath.worldX(40, yaw, slot), 1e-8);
                assertEquals(-10 + p[1], FormationMath.worldZ(-10, yaw, slot), 1e-8);
            }
        }
    }

    /** Every formation gives every man a place of his own, none on top of another. */
    @Test public void everyManHasRoom() {
        for (Formation f : Formation.values()) {
            for (int n : new int[] {1, 2, 3, 5, 8, 20, 37, 100, 240}) {
                Slot[] s = f.slots(n, f.files(n));
                assertEquals(f + " " + n, n, s.length);
                double least = 99;
                for (int i = 0; i < n; i++) { for (int k = 0; k < i; k++) { least = Math.min(least, Math.hypot(s[i].side - s[k].side, s[i].back - s[k].back)); } }
                assertTrue(f + " " + n + " nearest " + least, n == 1 || least > 0.9);
            }
        }
    }

    @Test public void theLineIsAsWideAsDrawn() {
        for (Formation f : Formation.values()) {
            if (f.fixed()) { continue; }
            List<Deploy.Unit> u = new ArrayList<Deploy.Unit>();
            for (int i = 0; i < 3; i++) { u.add(new Deploy.Unit(60, ArmyFreePlan.FOOT, i * 10, 0)); }
            Deploy.Place[] p = Deploy.plan(u, f, 100, 50, 0, 60);
            double lo = 1e9, hi = -1e9;
            for (Deploy.Place a : p) { for (Slot s : a.slots) { double x = FormationMath.worldX(a.x, a.yaw, s); lo = Math.min(lo, x); hi = Math.max(hi, x); } }
            assertEquals(f.toString(), 60, hi - lo, 12);
            assertEquals(100, (hi + lo) / 2, 1.5);
        }
    }

    @Test public void drawnFromLeftToRightTheyLookAwayFromTheViewer() {
        // seen from the south, looking north (-z): left is west, right is east; they shall look north, yaw 180
        assertEquals(180, Math.abs(FormationMath.wrap(Deploy.yaw(0, 0, 10, 0))), 1e-6);
        assertEquals(0, FormationMath.wrap(Deploy.yaw(10, 0, 0, 0)), 1e-6);
    }

    /** Foot in front, archers behind them, riders on the wings, and no unit through another. */
    @Test public void everyArmInItsPlace() {
        List<Deploy.Unit> u = new ArrayList<Deploy.Unit>();
        u.add(new Deploy.Unit(20, ArmyFreePlan.FOOT, 0, 0)); u.add(new Deploy.Unit(30, ArmyFreePlan.BOW, 9, 0)); u.add(new Deploy.Unit(12, ArmyFreePlan.HORSE, -9, 0)); u.add(new Deploy.Unit(12, ArmyFreePlan.HORSE, 30, 0)); u.add(new Deploy.Unit(25, ArmyFreePlan.FOOT, 20, 0)); u.add(new Deploy.Unit(1, Deploy.REAR, 0, 0));
        for (double yaw : new double[] {0, 37, 180, -120}) {
            Deploy.Place[] p = Deploy.plan(u, Formation.LINE, 0, 0, yaw, 0);
            double[] back = new double[p.length], side = new double[p.length];
            for (int i = 0; i < p.length; i++) { back[i] = FormationMath.localBack(p[i].x, p[i].z, yaw); side[i] = FormationMath.localSide(p[i].x, p[i].z, yaw); }
            assertTrue(back[1] > back[0] && back[1] > back[4]); assertTrue(back[5] > back[1]);
            double l = Math.min(side[2], side[3]), r = Math.max(side[2], side[3]);
            assertTrue(l < Math.min(side[0], side[4]) && r > Math.max(side[0], side[4]));
            for (int i = 0; i < p.length; i++) { for (int k = 0; k < i; k++) { for (Slot a : p[i].slots) { for (Slot b : p[k].slots) {
                assertTrue(i + " in " + k, Math.hypot(FormationMath.worldX(p[i].x, yaw, a) - FormationMath.worldX(p[k].x, yaw, b), FormationMath.worldZ(p[i].z, yaw, a) - FormationMath.worldZ(p[k].z, yaw, b)) > 1.2); } } } }
        }
    }

    /** In a mixed unit the archers stand behind and the riders outside, and everybody has exactly one place. */
    @Test public void kindsInOneUnit() {
        Random r = new Random(4);
        int n = 60; double[] x = new double[n], z = new double[n]; int[] kind = new int[n];
        for (int i = 0; i < n; i++) { x[i] = r.nextDouble() * 40; z[i] = r.nextDouble() * 40; kind[i] = i % 3; }
        Slot[] got = new Slot[n];
        double[][] d = ArmyFreePlan.destinations(x, z, kind, 100, 100, 0, Formation.DEEP.slots(n, 15), got);
        double[] back = new double[3], side = new double[3];
        java.util.Set<Slot> all = new java.util.HashSet<Slot>();
        for (int i = 0; i < n; i++) { back[kind[i]] += got[i].back; side[kind[i]] += Math.abs(got[i].side); all.add(got[i]); assertEquals(3, d[i].length); }
        assertEquals(n, all.size());
        assertTrue(back[ArmyFreePlan.BOW] > back[ArmyFreePlan.FOOT]);
        assertTrue(side[ArmyFreePlan.HORSE] > side[ArmyFreePlan.FOOT] && side[ArmyFreePlan.HORSE] > side[ArmyFreePlan.BOW]);
    }

    @Test public void thePictureComesThroughWhole() {
        Picture p = new Picture(); p.time = 77; p.x = -500; p.y = 70; p.z = 9000; p.operator = true;
        for (int i = 0; i < 3; i++) { Picture.Side s = new Picture.Side(); s.id = i * 5; s.name = "Stran \u010d" + i; s.color = 0xff00ff; s.foes = 1L << i; p.sides.add(s); }
        Picture.Unit u = new Picture.Unit(); u.name = "Elza-2"; u.mine = true; u.total = 300; u.state = 2; u.stance = 1; u.formation = 5; u.files = 40; u.yaw = Float.NaN; u.way = new float[] {1, 2, 3, 4, 5, 6}; u.hunts = true; p.units.add(u);
        for (int i = 0; i < 500; i++) { Picture.Man m = new Picture.Man(); m.id = 100000 + i * 91; m.unit = i % 2 - 1; m.side = i % 3; m.kind = i % 7; m.health = i % 8; m.fights = i % 5 == 0; m.aloft = i % 11 == 0; m.x = -500 + i / 4F; m.y = 71.5F; m.z = 9000 - i / 8F; p.men.add(m); }
        byte[] b = p.encode();
        assertTrue("" + b.length, b.length < 500 * 13 + 200);
        Picture q = Picture.decode(b);
        assertEquals(500, q.men.size()); assertEquals("Stran \u010d1", q.sides.get(1).name); assertEquals(6, q.units.get(0).way.length, 0); assertTrue(q.units.get(0).hunts && q.units.get(0).mine);
        for (int i = 0; i < 500; i++) { Picture.Man m = p.men.get(i), o = q.men.get(i); assertEquals(m.id, o.id); assertEquals(m.unit, o.unit); assertEquals(m.kind, o.kind); assertEquals(m.health, o.health); assertEquals(m.fights, o.fights); assertEquals(m.aloft, o.aloft); assertEquals(m.x, o.x, .04); assertEquals(m.z, o.z, .04); }
        Random r = new Random(1);
        for (int i = 0; i < 3000; i++) { byte[] c = b.clone(); if (i % 2 == 0) { c = java.util.Arrays.copyOf(c, r.nextInt(c.length)); assertNull(Picture.decode(c)); } else { for (int k = 0; k < 5; k++) { c[r.nextInt(c.length)] = (byte) r.nextInt(); } Picture.decode(c); } }
    }

    @Test public void ordersAreRead() {
        Order o = new Order(); o.what = Order.Do.ATTACK; o.flags = 3; o.formation = 4; o.target = 99;
        Order.Group g = new Order.Group(); g.unit = "Elza"; g.men = new int[] {4, 5, 6}; g.x = 1; g.y = 2; g.z = 3; g.yaw = 90; g.files = 12; o.groups.add(g);
        g = new Order.Group(); g.unit = "Vitezi"; o.groups.add(g);
        Order q = Order.decode(o.encode());
        assertEquals(Order.Do.ATTACK, q.what); assertEquals(2, q.groups.size()); assertArrayEquals(new int[] {4, 5, 6}, q.groups.get(0).men); assertNull(q.groups.get(1).men); assertEquals(12, q.groups.get(0).files);
        byte[] b = o.encode(); Random r = new Random(2);
        for (int i = 0; i < 3000; i++) { byte[] c = b.clone(); for (int k = 0; k < 3; k++) { c[r.nextInt(c.length)] = (byte) r.nextInt(); } Order.decode(c); Order.decode(java.util.Arrays.copyOf(b, r.nextInt(b.length))); }
        g.x = Float.NaN; assertNull(Order.decode(o.encode()));
        o.formation = 77; g.x = 0; assertNull(Order.decode(o.encode()));
    }
}
