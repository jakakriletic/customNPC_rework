package noppes.npcs.rework.battle;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** What men do when the straight line to the enemy is not open. */
public class HardGroundTest {
    /** A wall along x = 0, eight high; the enemy stands on it or behind it. A way round is known, or none. */
    private static class Walled extends BattleSim {
        int answer = Fighter.CUT;
        int drops, topples, asked;
        double[] head;
        Walled(long seed) { super(moves(), seed); }
        @Override public boolean open(Fighter f, Body foe) { return Math.signum(f.x) == Math.signum(foe.x) && Math.abs(f.y - foe.y) < 2; }
        @Override public int way(Fighter f) { asked++; f.wayX = 0; f.wayZ = 1; f.wayLeft = 40; return answer; }
        @Override public void drop(Fighter f) { drops++; f.climbs = false; }
        @Override public double[] post(Fighter f, double reach) { return head != null && f.side == 1 && Body.len(head[0] - f.x, head[2] - f.z) < reach ? head : null; }
        @Override public boolean topple(Fighter f) { topples++; return true; }
        @Override public boolean brink(Fighter f, double dx, double dz) { return dx < -0.5; }
    }

    @Test public void cutOffTheyKeepAway() {
        Walled s = new Walled(3);
        for (int i = 0; i < 30; i++) { s.man(0, Arms.SHIELD, -12 - i / 10 * 1.6, (i % 10 - 5) * 1.6, false); }
        for (int i = 0; i < 6; i++) { s.man(1, Arms.BLADE, 1.5, (i - 3) * 2, false).keeps = true; }
        for (Fighter f : s.battle.fighters) { if (f.side == 1) { f.y = 8; } }
        for (int t = 0; t < 300; t++) { s.tick(); }
        for (Fighter f : s.battle.fighters) {
            if (f.side == 0) { assertTrue("under the wall " + f.x, f.x < -8); } else { assertTrue("left the wall " + f.x, f.x > 0.5); }
        }
        assertEquals(0, s.strikes);
        // A way: everybody goes along it.
        s.answer = Fighter.LED;
        double before = 0, after = 0;
        for (Fighter f : s.battle.fighters) { if (f.side == 0) { before += f.z; } }
        for (int t = 0; t < 60; t++) { s.tick(); }
        for (Fighter f : s.battle.fighters) { if (f.side == 0) { after += f.z; } }
        assertTrue("went " + (after - before) / 30, (after - before) / 30 > 3);
    }

    @Test public void menOnLaddersFallWhenHitAndTheWallIsHeld() {
        Walled s = new Walled(5) { @Override public boolean open(Fighter f, Body foe) { return true; } };
        s.head = new double[] {0.5, 8, 0.5, 1};
        Fighter up = s.man(0, Arms.BLADE, -0.5, 0.5, false);
        up.climbs = true; up.y = 7.2;
        for (int i = 0; i < 4; i++) { Fighter f = s.man(1, Arms.SHIELD, 6 + i, 1 + i, false); f.y = 8; f.keeps = true; }
        s.hp[up.id] = s.full[up.id] = 1e6;
        int near = 0;
        for (int t = 0; t < 600; t++) {
            s.tick();
            assertTrue("a climber does not walk", up.vx == 0 && up.vz == 0 || !up.climbs);
            if (!up.climbs) { up.climbs = true; up.x = -0.5; up.z = 0.5; }
        }
        for (Fighter f : s.battle.fighters) { if (f.side == 1 && Body.len(f.x, f.z) < 4.5) { near++; } }
        assertTrue("at the head " + near, near >= 3);
        assertTrue("struck off the ladder " + s.drops, s.drops > 0);
    }

    @Test public void bearersOnlyBear() {
        Walled s = new Walled(9) {
            @Override public int bear(Fighter f) { f.wayX = 1; f.wayZ = 0; return f.x < -3 ? Fighter.LED : Fighter.WAITS; }
        };
        Fighter b = s.man(0, Arms.BLADE, -20, 0, false);
        b.bears = true;
        for (int i = 0; i < 4; i++) { s.man(1, Arms.BLADE, 4, i * 2, false).keeps = true; }
        for (int t = 0; t < 260; t++) { s.tick(); }
        assertEquals(-2.6, b.x, 0.7);
        assertEquals(0, s.done[0][Move.Kind.ATTACK.ordinal()]);
    }
}
