package noppes.npcs.rework.staffs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.util.math.Vec3d;
import org.junit.Test;

/** M41: what both sides reckon with. */
public class CastsTest {
    @Test public void everyStaffHasASpellOfItsOwn() {
        Set<Object> items = new HashSet<Object>(), titles = new HashSet<Object>();
        for (Spell k : Spell.values()) { items.add(k.item); titles.add(k.title); assertTrue(k.charge >= 5 && k.charge <= 20 && k.rest >= 15); assertSame(k, Spell.of(k.ordinal())); }
        assertEquals(10, items.size()); assertEquals(10, titles.size());
        assertEquals(null, Spell.of(-1)); assertEquals(null, Spell.of(10));
    }

    @Test public void aBladeBendsButKeepsItsSpeed() {
        Vec3d at = Vec3d.ZERO, v = new Vec3d(0, 0, Casts.BLADE_SPEED), goal = new Vec3d(4, 0, 12);
        double near = 99;
        for (int i = 0; i < 12; i++) { v = Casts.turn(at, v, goal, i); at = at.add(v); assertEquals(Casts.BLADE_SPEED, v.lengthVector(), 1e-6); near = Math.min(near, at.distanceTo(goal)); }
        assertTrue("" + near, near < 1.2);
        Vec3d away = new Vec3d(0, 0, -Casts.BLADE_SPEED);
        assertSame(away, Casts.turn(Vec3d.ZERO, away, goal, 1));
        assertSame(away, Casts.turn(Vec3d.ZERO, away, null, 1));
    }

    @Test public void theScytheGrowsToItsBreadth() { assertEquals(1.3, Casts.wide(0), 1e-9); assertEquals(2.8, Casts.wide(Casts.REAP_LIFE), 1e-9); }
}
