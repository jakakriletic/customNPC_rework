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
    @Test public void everyStaffHasMagicOfItsOwn() {
        Set<Object> items = new HashSet<Object>(), titles = new HashSet<Object>();
        for (Staff k : Staff.values()) { items.add(k.item); titles.add(k.title); assertSame(k, Staff.of(k.ordinal())); }
        assertEquals(10, items.size()); assertEquals(10, titles.size());
        assertEquals(null, Staff.of(-1)); assertEquals(null, Staff.of(10));
    }

    @Test public void sixSpellsToAStaffFromSimpleToGreat() {
        Set<String> titles = new HashSet<String>();
        assertEquals(60, Spell.count());
        for (Staff k : Staff.values()) {
            for (int t = 1; t <= Spell.TIERS; t++) {
                Spell a = k.spell(t);
                assertSame(k, a.staff()); assertEquals(t, a.tier()); assertTrue(a.title, titles.add(a.title)); assertTrue(a.title, a.words.length > 0 && a.words.length < 3);
                assertTrue(a.title, a.charge >= 4 && a.charge <= 30 && a.rest >= 9 && a.rest <= 900);
                if (t > 1) { assertTrue(a.title, a.mana > k.spell(t - 1).mana); }
                // Who may cast it has the mana for it, too.
                assertTrue(a.title, Wizard.most(t) >= a.mana);
            }
        }
        assertEquals(null, Spell.of(-1)); assertEquals(null, Spell.of(60));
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
