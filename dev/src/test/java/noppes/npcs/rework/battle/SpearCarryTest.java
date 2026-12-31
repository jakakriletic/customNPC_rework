package noppes.npcs.rework.battle;

import static org.junit.Assert.*;
import org.junit.Test;

public class SpearCarryTest {
    @Test public void aSpearmanCanGuardTheSideButNotABackstab() {
        Fighter by = new Fighter(), defender = new Fighter();
        defender.arms = Arms.SPEAR;
        defender.lookX = 0; defender.lookZ = 1;
        by.x = 2;
        assertFalse(Battle.canWard(by, defender));
        defender.shield = true;
        assertTrue(Battle.canWard(by, defender));
        by.z = -3;
        assertFalse(Battle.canWard(by, defender));
        defender.arms = Arms.SHIELD;
        assertFalse(Battle.canWard(by, defender));
    }

    @Test public void keepShieldAndSpearDuty() {
        String item = "magistuarmory:steel_pike";
        assertTrue(SpearCarry.weapon(item));
        assertEquals(Arms.SPEAR, Duty.SPEAR.arms(item, "customnpcs:lotr/shield_ranger", false));
        assertFalse(SpearCarry.weapon("minecraft:iron_sword"));
        assertFalse(SpearCarry.weapon(null));
        assertEquals(-90, 10 + SpearCarry.ARM + SpearCarry.WRIST, 0.001);
    }

    @Test public void lowerOnlyAtContactAndRecover() {
        assertFalse(SpearCarry.engaged(false, 0, 4, false));
        assertFalse(SpearCarry.engaged(true, 18, 4, false));
        assertTrue(SpearCarry.engaged(true, 6, 4, false));
        assertTrue(SpearCarry.engaged(true, 7, 4, true));
        assertFalse(SpearCarry.engaged(true, 8, 4, true));
        assertFalse(SpearCarry.engaged(false, 1, 4, true));
    }
}
