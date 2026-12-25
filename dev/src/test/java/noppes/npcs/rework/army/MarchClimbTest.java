package noppes.npcs.rework.army;

import org.junit.Test;
import static org.junit.Assert.*;

/** Ladders in the march field: up a wall, down again, through a hatch, and a ladder leaned against it. */
public class MarchClimbTest {
    private static final int Y = 64;

    /** A wall 8 high along x = 0..2 from edge to edge, with a walkway on top; a ladder at z = 5 on this side, one at z = -9 on the other. */
    private static class Castle extends FakeGround {
        boolean near = true, far = true;
        @Override int top(int x, int z) { return Math.abs(x) > 60 || Math.abs(z) > 60 ? Y + 40 : x >= 0 && x <= 2 ? Y + 8 : Y; }
        @Override byte above(int x, int z, int h) {
            if (h <= 8 && (near && x == -1 && z == 5 || far && x == 3 && z == -9)) { return MarchTerrain.LADDER; }
            return MarchTerrain.AIR;
        }
    }

    @Test public void overAWallByItsLadders() {
        Castle g = new Castle();
        MarchTerrain t = new MarchTerrain(g);
        MarchField f = g.field(t, 20.5, Y + 1, 0.5, -20, Y + 1, 0);
        assertEquals(MarchField.Kind.GOAL, f.kind);
        int[] way = new int[600];
        int n = f.descend(-20, Y + 1, 0, 200, way);
        assertEquals(20, way[n * 3 - 3]);
        boolean top = false;
        for (int i = 0; i < n; i++) { top |= way[i * 3 + 1] == Y + 9; }
        assertTrue(top);
        // From the foot he climbs to the walkway in one go.
        MarchClimb c = MarchClimb.ahead(t, f, -1, Y + 1, 5);
        assertNotNull(c);
        assertArrayEquals(new double[] {-0.5, Y + 1, 5.5, -0.5, Y + 9, 5.5, 0.5, Y + 9, 5.5}, c.way, 1e-9);
        assertEquals(1, c.toX, 0);
        // One cell before it he already knows.
        MarchClimb b = MarchClimb.ahead(t, f, -2, Y + 1, 5);
        assertNotNull(b);
        assertEquals(-1, b.x);
        assertNull(MarchClimb.ahead(t, f, -6, Y + 1, 5));
        // And down on the other side.
        MarchClimb d = MarchClimb.ahead(t, f, 2, Y + 9, -9);
        assertNotNull(d);
        assertArrayEquals(new double[] {3.5, Y + 9, -8.5, 3.5, Y + 1, -8.5}, d.way, 1e-9);
        assertEquals(-1, d.toX, 0);
    }

    @Test public void onlyBySomethingToHoldOn() {
        Castle g = new Castle();
        g.near = g.far = false;
        MarchTerrain t = new MarchTerrain(g);
        MarchField f = g.field(t, 20.5, Y + 1, 0.5, -20, Y + 1, 0);
        assertEquals(MarchField.Kind.NEAREST, f.kind);
        assertEquals(-1, f.endX);
        // A ladder leaned against this side, and a jump of the field over the edge: down on the far side there is still none.
        t.link(new MarchTerrain.Link(-2, Y + 1, 0, 0, Y + 9, 0));
        g.far = true; t = again(g, t);
        f = g.field(t, 20.5, Y + 1, 0.5, -20, Y + 1, 0);
        assertEquals(MarchField.Kind.GOAL, f.kind);
        MarchClimb c = MarchClimb.ahead(t, f, -2, Y + 1, 0);
        assertNotNull(c);
        assertNotNull(c.link);
        assertEquals(Y + 9, c.ey);
        assertEquals(9, c.way.length);
        assertEquals(-0.33, c.way[3], 1e-9);
        // It is thrown over: until the field is made anew nobody climbs where it was, up or down.
        t.unlink(c.link);
        MarchClimb gone = MarchClimb.ahead(t, f, -2, Y + 1, 0);
        assertNotNull(gone);
        assertTrue(gone.gone);
        assertNull(gone.way);
    }
    private static MarchTerrain again(Castle g, MarchTerrain old) { MarchTerrain t = new MarchTerrain(g); for (MarchTerrain.Link l : old.links()) { t.link(l); } return t; }

    /** A cellar: a shaft through the floor with a ladder, shut by a hatch. */
    @Test public void throughAHatch() {
        FakeGround g = new FakeGround() {
            @Override int top(int x, int z) { return Y; }
            @Override public boolean section(int cx, int cy, int cz, byte[] out) {
                for (int i = 0; i < 4096; i++) {
                    int x = (cx << 4) + (i & 15), y = (cy << 4) + (i >> 8), z = (cz << 4) + (i >> 4 & 15);
                    byte c = y <= Y ? MarchTerrain.SOLID : MarchTerrain.AIR;
                    if (y > Y - 6 && y < Y - 2 && Math.abs(x) <= 3 && Math.abs(z) <= 3) { c = MarchTerrain.AIR; }
                    if (x == 3 && z == 0 && y > Y - 6 && y <= Y) { c = y == Y ? MarchTerrain.HATCH : MarchTerrain.LADDER; }
                    out[i] = c;
                }
                return true;
            }
        };
        MarchTerrain t = new MarchTerrain(g);
        assertTrue(t.hangs(3, Y, 0));
        assertEquals(0, t.node(3, Y, 0, false));
        assertNotEquals(0, t.node(3, Y + 1, 0, false));
        // Out of the cellar.
        MarchField f = g.field(t, 20.5, Y + 1, 0.5, -2, Y - 5, 0);
        assertEquals(MarchField.Kind.GOAL, f.kind);
        MarchClimb c = MarchClimb.ahead(t, f, 3, Y - 5, 0);
        assertNotNull(c);
        assertEquals(Y + 1, c.ey);
        // And into it.
        MarchField in = g.field(t, -1.5, Y - 5, 0.5, 20, Y + 1, 0);
        assertEquals(MarchField.Kind.GOAL, in.kind);
        MarchClimb d = MarchClimb.ahead(t, in, 3, Y + 1, 0);
        assertNotNull(d);
        assertEquals(Y - 5, d.ey);
    }

    /** What the army's ways side by side do with one ladder: everybody comes over. */
    @Test public void nobodyWalksOffTheWall() {
        Castle g = new Castle();
        MarchTerrain t = new MarchTerrain(g);
        assertEquals(MarchTerrain.NONE, t.step(0, Y + 9, 5, -1, 5, MarchTerrain.DROP, false));
        assertEquals(Y + 1, t.floor(-0.5, Y + 1, 5.5, false));
    }

    @Test public void takesTurns() {
        noppes.npcs.rework.climb.RungsTestAccess.check();
    }
}
