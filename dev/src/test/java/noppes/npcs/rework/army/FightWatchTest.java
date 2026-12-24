package noppes.npcs.rework.army;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FightWatchTest {
    private final Object a = new Object(), b = new Object();

    @Test
    public void fightsOnWhileHeComesNearerOrStrikes() {
        FightWatch w = new FightWatch();
        int t = 0;
        for (double d = 22; d > 2; d -= 1, t += 20) { assertTrue(w.worth(t, a, d, false, false)); }
        for (int i = 0; i < 40; i++, t += 20) { assertTrue(w.worth(t, a, 2, true, true)); }
    }

    @Test
    public void leavesAnEnemyBehindAWallAloneForAWhile() {
        FightWatch w = new FightWatch();
        int t = 0;
        while (w.worth(t, a, 9, false, false)) { t += 10; assertTrue(t < 200); }
        assertTrue(t > FightWatch.PATIENCE);
        assertTrue(w.apart(t + 10));
        assertFalse(w.worth(t + 50, b, 9, false, false));
        assertFalse("the same enemy up on the ledge", w.worth(t + 60, a, 5, false, true));
        assertTrue("another one close by", w.worth(t + 70, b, 5, false, true));
        assertFalse(w.apart(t + 80));
    }

    @Test
    public void triesAgainAfterTheTimeApart() {
        FightWatch w = new FightWatch();
        int t = 0;
        while (w.worth(t, a, 9, false, false)) { t += 10; }
        assertTrue(w.worth(t + FightWatch.APART, a, 9, false, false));
    }

    @Test
    public void changingEnemiesIsNoProgress() {
        FightWatch w = new FightWatch();
        int t = 0;
        while (w.worth(t, t % 20 == 0 ? a : b, 9, false, false)) { t += 10; assertTrue(t < 200); }
    }

    @Test
    public void anArcherShootsFromWhereHeStands() {
        FightWatch w = new FightWatch();
        for (int t = 0; t < 600; t += 10) { assertTrue(w.worth(t, a, 15, true, false)); }
    }

    @Test
    public void aNewFightStartsWithFullPatience() {
        FightWatch w = new FightWatch();
        assertTrue(w.worth(0, a, 9, false, false));
        assertTrue(w.worth(70, a, 9, false, false));
        w.over();
        assertTrue(w.worth(300, a, 9, false, false));
        assertTrue(w.worth(370, a, 9, false, false));
    }

    @Test
    public void whomHeCanStrikeAlwaysCounts() {
        FightWatch w = new FightWatch();
        int t = 0;
        while (w.worth(t, a, 9, false, false)) { t += 10; }
        assertTrue(w.worth(t + 10, a, 2, true, true));
    }
}
