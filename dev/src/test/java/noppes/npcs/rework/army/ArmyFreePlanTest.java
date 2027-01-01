package noppes.npcs.rework.army;

import java.util.HashSet;
import java.util.Set;
import noppes.npcs.rework.formation.Slot;
import noppes.npcs.rework.formation.SquadOrder;
import org.junit.Test;
import static org.junit.Assert.*;

/** M11.11: free-for-all destinations, the front and the blocked rule; no world. */
public class ArmyFreePlanTest {
    @Test public void straightMarchSurvivesOrderStateChangesAndSave() {
        ArmyOrder a = new ArmyOrder(0, 10, 64, 20, SquadOrder.Shape.LEGIJA, 1, 8, ArmyOrder.State.WAITING);
        assertFalse(ArmyOrder.read(a.write()).translate);
        ArmyOrder b = a.translating(true).withMode(ArmyOrder.Mode.FREEFORALL)
                .withStance(ArmyOrder.Stance.PASSIVE).withState(ArmyOrder.State.MOVING);
        assertTrue(ArmyOrder.read(b.write()).translate);
        assertFalse(b.translating(false).translate);
    }

    @Test public void twoHundredMembersGetDistinctCompactDestinations() {
        for (SquadOrder.Shape shape : new SquadOrder.Shape[] {SquadOrder.Shape.LEGIJA, SquadOrder.Shape.KOLONA,
                SquadOrder.Shape.OBRAMBA}) {
            int n = 200;
            double[] xs = new double[n], zs = new double[n];
            for (int i = 0; i < n; i++) { xs[i] = (i * 37) % 90 - 45; zs[i] = -100 - (i * 53) % 70; }
            double[][] d = ArmyFreePlan.destinations(xs, zs, 0, 0, 0, shape);
            Set<String> blocks = new HashSet<String>();
            double far = 0;
            for (double[] p : d) {
                assertTrue(Double.isFinite(p[0]) && Double.isFinite(p[1]) && Double.isFinite(p[2]));
                blocks.add((int) Math.floor(p[0]) + "," + (int) Math.floor(p[1]));
                far = Math.max(far, Math.hypot(p[0], p[1]));
            }
            assertEquals(shape + " slots on distinct blocks", n, blocks.size());
            assertTrue(shape + " compact: " + far, far < 60);
        }
    }

    @Test public void legionIsWideNotFiftyRowsDeep() {
        Slot[] s = ArmyFreePlan.slots(SquadOrder.Shape.LEGIJA, 200);
        double maxBack = 0;
        for (Slot slot : s) { maxBack = Math.max(maxBack, Math.abs(slot.back)); }
        assertEquals(200, s.length);
        assertTrue("depth " + maxBack, maxBack < 15);
        assertEquals(0, ArmyFreePlan.slots(SquadOrder.Shape.LEGIJA, 0).length);
    }

    @Test public void ringMembersFaceOutward() {
        double[][] d = ArmyFreePlan.destinations(new double[] {5, -5, 0}, new double[] {0, 0, 5}, 0, 0, 0,
                SquadOrder.Shape.OBRAMBA);
        for (double[] p : d) {
            double fx = -Math.sin(Math.toRadians(p[2])), fz = Math.cos(Math.toRadians(p[2]));
            assertTrue("outward", fx * p[0] + fz * p[1] > 0);
        }
    }

    @Test public void chosenWidthSetsTheFilesOfTheFront() {
        assertEquals(0, ArmyFreePlan.files(SquadOrder.Shape.LEGIJA, 0));
        assertEquals(0, ArmyFreePlan.files(SquadOrder.Shape.OBRAMBA, 30));
        int n = 60;
        for (double front : new double[] {4, 12, 30, 60}) {
            Slot[] slots = ArmyFreePlan.slots(SquadOrder.Shape.LEGIJA, n, ArmyFreePlan.files(SquadOrder.Shape.LEGIJA, front));
            double lo = 0, hi = 0;
            for (Slot s : slots) { lo = Math.min(lo, s.side); hi = Math.max(hi, s.side); }
            assertEquals(n, slots.length);
            assertEquals("front " + front, front, hi - lo, 2.5);
        }
    }

    @Test public void frontIsALaneEachButABigArmyIsDeep() {
        assertEquals(0, ArmyFreePlan.front(1, 1.8), 0);
        assertEquals(7.2, ArmyFreePlan.front(5, 1.8), 1e-9);
        assertTrue(ArmyFreePlan.front(200, 1.8) > 60 && ArmyFreePlan.front(200, 1.8) < 90);
    }

    @Test public void fieldLooksAheadAndAroundTheGoalOnly() {
        it.unimi.dsi.fastutil.longs.LongOpenHashSet at = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        at.add(MarchTerrain.key(0, 0));
        it.unimi.dsi.fastutil.longs.LongOpenHashSet far = ArmyFreePlan.region(at, 1000, 8, 420, (x, z) -> true);
        assertTrue(far.contains(MarchTerrain.key(7, 0)));
        assertTrue(far.contains(MarchTerrain.key(-3, 0)));
        assertFalse(far.contains(MarchTerrain.key(-6, 0)));
        assertFalse(far.contains(MarchTerrain.key(62, 0)));
        it.unimi.dsi.fastutil.longs.LongOpenHashSet near = ArmyFreePlan.region(at, 100, 8, 420, (x, z) -> x < 9);
        assertTrue(near.contains(MarchTerrain.key(8, 2)));
        assertFalse(near.contains(MarchTerrain.key(9, 0)));
        assertEquals(10, ArmyFreePlan.region(at, 1000, 8, 10, (x, z) -> true).size());
    }

    @Test public void walkerDetectsStuckOnlyWithoutProgress() {
        ArmyFreePlan.Walker w = new ArmyFreePlan.Walker();
        assertFalse(w.stuck(0, 0, 0));
        for (int t = 10; t <= 200; t += 10) { assertFalse(w.stuck(t, t / 10.0, 0)); }
        assertFalse(w.stuck(250, 20, 0));
        assertTrue(w.stuck(260, 20.5, 0));
    }

    @Test public void repeatedFailuresBlockButProgressClearsThem() {
        ArmyFreePlan.Walker w = new ArmyFreePlan.Walker();
        int t = 0;
        for (int k = 0; k < ArmyFreePlan.MAX_FAILS; k++) { assertEquals(k, w.recovery(t += 60, 0, 0)); }
        assertFalse(w.blocked());
        w.recovery(t += 60, 0, 0);
        assertTrue(w.blocked());
        assertFalse(w.gaveUp(t + ArmyFreePlan.GIVE_UP - 1)); assertTrue(w.gaveUp(t + ArmyFreePlan.GIVE_UP));
        assertFalse(w.retryDue(t + ArmyFreePlan.RETRY - 1)); assertTrue(w.retryDue(t + ArmyFreePlan.RETRY));
        w.stuck(t + 10, ArmyFreePlan.PROGRESS, 0);
        assertFalse(w.blocked()); assertEquals(0, w.fails());
    }

    @Test public void freeForAllShapeValues() {
        assertEquals("legion", ArmyCommandService.freeShape("freeforall"));
        assertEquals("legion", ArmyCommandService.freeShape("FFA"));
        assertEquals("ring", ArmyCommandService.freeShape("freeforall:ring"));
        assertEquals("column", ArmyCommandService.freeShape("ffa:column"));
        assertNull(ArmyCommandService.freeShape("freeforall:"));
        assertNull(ArmyCommandService.freeShape("legion"));
        assertNull(ArmyCommandService.freeShape("swarm"));
    }

    @Test public void freeForAllOrderSurvivesNbt() {
        ArmyOrder o = new ArmyOrder(0, 10, 64, -20, SquadOrder.Shape.KOLONA, 3, 8, ArmyOrder.State.MOVING,
                ArmyOrder.Mode.FREEFORALL, ArmyOrder.Stance.PASSIVE);
        ArmyOrder copy = ArmyOrder.read(o.write());
        assertEquals(ArmyOrder.Mode.FREEFORALL, copy.mode);
        assertEquals(SquadOrder.Shape.KOLONA, copy.shape);
        assertEquals(ArmyOrder.Stance.PASSIVE, copy.stance);
    }

    /** QA 13. 12.: latecomers get rows behind the standing formation; held slots do not move. */
    @Test public void latecomersLineUpBehindHeldSlots() {
        for (SquadOrder.Shape shape : new SquadOrder.Shape[] {SquadOrder.Shape.LEGIJA, SquadOrder.Shape.KOLONA}) {
            Slot[] held = ArmyFreePlan.slots(shape, 20);
            double rear = Double.NEGATIVE_INFINITY;
            for (Slot s : held) { rear = Math.max(rear, s.back); }
            Slot[] extra = ArmyFreePlan.appended(held, 7, shape, 20);
            assertEquals(7, extra.length);
            Set<String> taken = new HashSet<String>();
            for (Slot s : held) { taken.add(s.side + "," + s.back); }
            for (Slot s : extra) {
                assertTrue(shape + " behind: " + s.back + " rear " + rear, s.back > rear + 0.5);
                assertTrue(shape + " distinct", taken.add(s.side + "," + s.back));
            }
        }
        Slot[] ring = ArmyFreePlan.slots(SquadOrder.Shape.OBRAMBA, 10);
        double r = 0;
        for (Slot s : ring) { r = Math.max(r, Math.hypot(s.side, s.back)); }
        for (Slot s : ArmyFreePlan.appended(ring, 4, SquadOrder.Shape.OBRAMBA, 10)) {
            assertTrue("outer ring", Math.hypot(s.side, s.back) > r + 1);
            assertTrue(s.faceOutward);
        }
        assertEquals(0, ArmyFreePlan.appended(ring, 0, SquadOrder.Shape.OBRAMBA, 10).length);
    }
}
