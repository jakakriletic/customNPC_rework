package noppes.npcs.rework.army;

import noppes.npcs.rework.formation.SquadOrder;
import org.junit.Test;
import static org.junit.Assert.*;

/** QA bitka: only an army that holds (arrived) with stance Engage joins a nearby fight on its own; no world. */
public class ArmyEngageTest {
    private static ArmyOrder order(ArmyOrder.State state, ArmyOrder.Stance stance) {
        return new ArmyOrder(0, 0, 64, 0, SquadOrder.Shape.LEGIJA, 1, 8, state, ArmyOrder.Mode.FORMATION, stance);
    }

    @Test public void arrivedEngagedArmyJoinsTheFight() {
        assertTrue(ArmyEngage.holdsEngaged(order(ArmyOrder.State.ARRIVED, ArmyOrder.Stance.ENGAGE)));
    }

    @Test public void passiveMarchingOrNoOrderStaysOut() {
        assertFalse(ArmyEngage.holdsEngaged(order(ArmyOrder.State.ARRIVED, ArmyOrder.Stance.PASSIVE)));
        assertFalse(ArmyEngage.holdsEngaged(order(ArmyOrder.State.MOVING, ArmyOrder.Stance.ENGAGE)));
        assertFalse(ArmyEngage.holdsEngaged(null));
    }
}
