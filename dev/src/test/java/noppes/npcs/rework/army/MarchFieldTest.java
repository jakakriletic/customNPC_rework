package noppes.npcs.rework.army;

import org.junit.Test;
import static org.junit.Assert.*;

/** The shared walking distance: round walls, through gaps, over the edge of the loaded world and to a walled-in goal. */
public class MarchFieldTest {
    private static final int Y = 64;

    private static FakeGround flat() { return new FakeGround() { @Override int top(int x, int z) { return Y - 1; } }; }

    @Test public void emptyRefreshHasNoFieldAndCanResumeWithEitherGroup() {
        MarchField[] next = new MarchField[2];
        assertNull(ArmyFreeMarch.pending(next));
        FakeGround g = flat();
        MarchTerrain terrain = new MarchTerrain(g);
        MarchField horse = g.field(terrain, 12.5, Y, 0.5, 0, Y, 0);
        MarchField foot = g.field(terrain, 24.5, Y, 0.5, 0, Y, 0);
        next[1] = horse;
        assertSame(horse, ArmyFreeMarch.pending(next));
        next[0] = foot;
        assertSame(foot, ArmyFreeMarch.pending(next));
        next[1] = null;
        assertSame(foot, ArmyFreeMarch.pending(next));
        next[0] = null;
        assertNull(ArmyFreeMarch.pending(next));
    }

    @Test public void onOpenGroundTheFieldIsTheDistance() {
        FakeGround g = flat();
        MarchField f = g.field(new MarchTerrain(g), 60.5, Y, 0.5, 0, Y, 0);
        assertEquals(MarchField.Kind.GOAL, f.kind);
        assertEquals(600, f.cost(0, Y, 0), 5);
        assertEquals(0, f.cost(60, Y, 0));
        int[] way = new int[90];
        assertEquals(30, f.descend(0, Y, 0, 30, way));
        assertEquals(30, way[87]);
    }

    @Test public void aWallIsWalkedRoundThroughItsGap() {
        FakeGround g = new FakeGround() {
            @Override int top(int x, int z) { return x == 20 && z != 30 ? Y + 3 : Y - 1; }
        };
        MarchField f = g.field(new MarchTerrain(g), 40.5, Y, 0.5, 0, Y, 0);
        assertEquals(MarchField.Kind.GOAL, f.kind);
        assertTrue("round the wall: " + f.cost(0, Y, 0), f.cost(0, Y, 0) > 700);
        assertEquals(MarchField.INF, f.cost(20, Y + 4, 0)); // nobody climbs onto the wall
        int x = 0, y = Y, z = 0; boolean gap = false;
        int[] way = new int[3];
        for (int i = 0; i < 200 && f.descend(x, y, z, 1, way) > 0; i++) { x = way[0]; y = way[1]; z = way[2]; gap |= x == 20 && z == 30; }
        assertTrue(gap);
        assertEquals(40, x); assertEquals(0, z);
    }

    @Test public void stepsAreClimbedAndDeepDropsAreNot() {
        FakeGround g = new FakeGround() {
            // Stairs up along x to a plateau; a cliff of 6 behind it, open only at z > 40 as a slope.
            @Override int top(int x, int z) {
                int h = Math.max(0, Math.min(6, x - 5));
                if (x >= 30) { h = z > 40 ? Math.max(0, 6 - (x - 30)) : 0; }
                return Y - 1 + h;
            }
        };
        MarchField f = g.field(new MarchTerrain(g), 60.5, Y, 0.5, 0, Y, 0);
        assertTrue("over the slope, not down the cliff: " + f.cost(0, Y, 0), f.cost(0, Y, 0) > 800);
    }

    @Test public void aGoalBeyondTheLoadedWorldStillLeadsTowardsIt() {
        FakeGround g = flat();
        g.reach = 5;
        MarchField f = g.field(new MarchTerrain(g), 2000.5, Y, 0.5, 0, Y, 0);
        assertEquals(MarchField.Kind.AROUND, f.kind);
        int[] way = new int[60];
        assertEquals(20, f.descend(0, Y, 0, 20, way));
        assertEquals(20, way[57]);
        assertTrue(f.cost(0, Y, 0) > 19000);
    }

    @Test public void aWalledInGoalIsApproachedAsNearAsItGets() {
        FakeGround g = new FakeGround() {
            @Override int top(int x, int z) { return Math.max(Math.abs(x - 50), Math.abs(z)) == 6 ? Y + 5 : Y - 1; }
        };
        MarchField f = g.field(new MarchTerrain(g), 50.5, Y, 0.5, 0, Y, 0);
        assertEquals(MarchField.Kind.NEAREST, f.kind);
        assertEquals(43, f.endX); assertEquals(0, f.endZ, 1);
        assertTrue(f.cost(0, Y, 0) < 500);
    }

    @Test public void waterIsCrossedOnlyWhenTheBridgeIsFar() {
        final int[] bridge = {8};
        FakeGround g = new FakeGround() {
            @Override int top(int x, int z) { return x >= 20 && x < 30 && z != bridge[0] ? Y - 4 : Y - 1; }
            @Override byte above(int x, int z, int h) { return x >= 20 && x < 30 && z != bridge[0] && h <= 3 ? MarchTerrain.WATER : MarchTerrain.AIR; }
        };
        MarchField near = g.field(new MarchTerrain(g), 50.5, Y, 0.5, 0, Y, 0);
        bridge[0] = 150;
        MarchField far = g.field(new MarchTerrain(g), 50.5, Y, 0.5, 0, Y, 0);
        assertTrue(near.cost(0, Y, 0) < far.cost(0, Y, 0));
        assertTrue("swims instead of walking 300 blocks: " + far.cost(0, Y, 0), far.cost(0, Y, 0) < 1000);
    }
}
