package noppes.npcs.rework.army;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

/** Where ladders are put, and that they are a way for everybody once they stand. */
public class SiegePlanTest {
    private static final int Y = 64;

    /** A closed square castle, walls {@code high} blocks and three wide, a stair inside; outside a flat field. */
    private static class Castle extends FakeGround {
        final int high;
        boolean gate;
        Castle(int high) { this.high = high; }
        @Override int top(int x, int z) {
            int r = Math.max(Math.abs(x), Math.abs(z));
            if (Math.max(Math.abs(x), Math.abs(z)) > 90) { return Y + 40; }
            if (r >= 18 && r <= 20) { return gate && z < 0 && Math.abs(x) <= 1 ? Y : Y + high; }
            if (r == 17 && z == 17 && x >= -high && x < 0) { return Y + high + x + 1 - 1; } // stair up along the wall
            return Y;
        }
    }

    private static LongOpenHashSet all() {
        LongOpenHashSet c = new LongOpenHashSet();
        for (int x = -7; x <= 7; x++) { for (int z = -7; z <= 7; z++) { c.add(MarchTerrain.key(x, z)); } }
        return c;
    }
    private static List<SiegePlan.Spot> plan(MarchTerrain t, int count, java.util.List<MarchTerrain.Link> taken) {
        MarchField goal = MarchField.toNearest(t, false, new int[] {0, Y + 1, 0}, all(), new int[0], 0, 60000);
        while (!goal.step(Long.MAX_VALUE)) { }
        MarchField near = MarchField.toNearest(t, false, new int[] {-2, Y + 1, -45, 3, Y + 1, -44}, all(), new int[0], 0, 60000);
        while (!near.step(Long.MAX_VALUE)) { }
        SiegePlan p = new SiegePlan(t, near, goal);
        while (!p.step(System.nanoTime() + 1000)) { }
        return p.best(count, taken);
    }

    @Test public void laddersStandAtTheNearSideAndLeadIn() {
        Castle g = new Castle(7);
        MarchTerrain t = new MarchTerrain(g);
        List<SiegePlan.Spot> s = plan(t, 5, new java.util.ArrayList<MarchTerrain.Link>());
        assertEquals(5, s.size());
        for (SiegePlan.Spot a : s) {
            assertEquals(7, a.height());
            assertEquals("north wall", -20, a.link.tz);
            assertEquals("a step out", -22, a.link.fz);
            for (SiegePlan.Spot b : s) { assertTrue(a == b || Math.abs(a.link.tx - b.link.tx) >= 4); }
        }
        MarchField before = g.field(t, 0.5, Y + 1, 0.5, -2, Y + 1, -45);
        assertEquals(MarchField.Kind.NEAREST, before.kind);
        t.link(s.get(0).link);
        MarchField f = g.field(t, 0.5, Y + 1, 0.5, -2, Y + 1, -45);
        assertEquals(MarchField.Kind.GOAL, f.kind);
        MarchClimb c = MarchClimb.ahead(t, f, s.get(0).link.fx, Y + 1, s.get(0).link.fz);
        assertNotNull(c);
        assertSame(s.get(0).link, c.link);
        assertEquals(Y + 8, c.ey);
        // Another one keeps away from it.
        java.util.List<MarchTerrain.Link> taken = new java.util.ArrayList<MarchTerrain.Link>();
        taken.add(s.get(0).link);
        for (SiegePlan.Spot x : plan(t, 4, taken)) { assertTrue(Math.abs(x.link.tx - s.get(0).link.tx) >= 4); }
    }

    @Test public void notWhereTheGateIsNearOrTheWallTooHigh() {
        Castle g = new Castle(7);
        g.gate = true;
        for (SiegePlan.Spot x : plan(new MarchTerrain(g), 5, new java.util.ArrayList<MarchTerrain.Link>())) { assertTrue("only where it saves a long way " + x.link.tx + " " + x.link.tz, Math.abs(x.link.tx) > 8 || x.link.tz > -20); }
        assertEquals(0, plan(new MarchTerrain(new Castle(15)), 5, new java.util.ArrayList<MarchTerrain.Link>()).size());
    }
}
