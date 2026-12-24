package noppes.npcs.rework.army;

import java.util.LinkedHashSet;
import net.minecraft.nbt.NBTTagCompound;
import noppes.npcs.rework.diag.DiagChunkPlan;
import noppes.npcs.rework.formation.SquadOrder;
import org.junit.Test;
import static org.junit.Assert.*;

/** Facing, width and further waypoints of a durable order; chunks held ahead of a march. */
public class ArmyOrderRouteTest {
    private static ArmyOrder order() {
        return new ArmyOrder(0, 10, 64, -20, SquadOrder.Shape.LEGIJA, 3, 8, ArmyOrder.State.MOVING, ArmyOrder.Mode.FREEFORALL,
                ArmyOrder.Stance.ENGAGE);
    }

    @Test public void anOrdinaryOrderIsSavedAsBefore() {
        NBTTagCompound c = order().write();
        assertFalse(c.hasKey("Yaw")); assertFalse(c.hasKey("Files")); assertFalse(c.hasKey("Via"));
        ArmyOrder back = ArmyOrder.read(c);
        assertTrue(Double.isNaN(back.yaw)); assertEquals(0, back.files); assertTrue(back.via.isEmpty());
    }

    @Test public void waypointsSurviveARestartAndAreWalkedInOrder() {
        ArmyOrder o = order().then(100, 70, 5, SquadOrder.Shape.KOLONA, 90, 12).then(200, 71, 6, SquadOrder.Shape.KOLONA, 45, 9);
        ArmyOrder back = ArmyOrder.read(o.write());
        assertEquals(10, back.x, 0); assertEquals(2, back.via.size());
        assertEquals(45, back.yaw, 0); assertEquals(9, back.files);
        ArmyOrder second = back.advance(), third = second.advance();
        assertEquals(100, second.x, 0); assertEquals(1, second.via.size());
        assertEquals(200, third.x, 0); assertEquals(71, third.y, 0); assertTrue(third.via.isEmpty());
        assertSame(third, third.advance());
        assertEquals(200, back.end()[0], 0);
        assertEquals(2, back.withState(ArmyOrder.State.WAITING).via.size());
        assertEquals(2, back.withStance(ArmyOrder.Stance.PASSIVE).via.size());
    }

    @Test public void chunksAheadLeadTowardsTheGoalAndNotPastIt() {
        double[] xs = {8, 9}, zs = {8, 40};
        LinkedHashSet<Long> far = ArmyTicketPlan.marching(xs, zs, 1000, 8, 1, 400);
        assertTrue(far.contains(DiagChunkPlan.pack(6, 0)));
        assertFalse(far.contains(DiagChunkPlan.pack(-3, 0)));
        assertTrue(far.size() < 60);
        LinkedHashSet<Long> near = ArmyTicketPlan.marching(xs, zs, 40, 8, 1, 400);
        assertFalse(near.contains(DiagChunkPlan.pack(5, 0)));
        assertEquals(20, ArmyTicketPlan.marching(xs, zs, 1000, 8, 1, 20).size());
    }
}
