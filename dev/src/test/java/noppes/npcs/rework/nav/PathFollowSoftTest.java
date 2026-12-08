package noppes.npcs.rework.nav;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import net.minecraft.pathfinding.PathNodeType;
import org.junit.After;
import org.junit.Test;

/**
 * M4.13 (S15): pravilo mehkega sledenja po 1.21.1 {@code shouldTargetNextNodeInDirection} in
 * {@code canCutCorner}, preverjeno brez sveta. Vozlisca so spodnje sredine blokov (x+0,5, y, z+0,5).
 */
public class PathFollowSoftTest {
    @After
    public void pocisti() {
        PathFollowSoft.setMode(PathFollowSoft.ORIGINAL);
        PathFollowSoft.reset();
    }

    @Test
    public void stikaloSprejmeSamoVeljavneNacine() {
        assertEquals(PathFollowSoft.ORIGINAL, PathFollowSoft.mode());
        assertFalse(PathFollowSoft.on());
        PathFollowSoft.setMode(PathFollowSoft.ON);
        assertTrue(PathFollowSoft.on());
        PathFollowSoft.setMode(2);
        assertEquals("neveljaven nacin = original", PathFollowSoft.ORIGINAL, PathFollowSoft.mode());
        PathFollowSoft.setMode(-1);
        assertEquals(PathFollowSoft.ORIGINAL, PathFollowSoft.mode());
    }

    @Test
    public void presletoVozlisceNaRavniPoti() {
        // Trenutno (0,4,0), naslednje (0,4,1); NPC je ze 0,3 cez trenutno proti naslednjemu.
        assertTrue(PathFollowSoft.passedCurrent(0.5, 4, 0.8, 0.5, 4, 0.5, 0.5, 4, 1.5));
    }

    @Test
    public void nepresletoVozlisceOstane() {
        // NPC se pred trenutnim (0,3 pred njim): smeri do obeh sta enaki, ne nasprotni.
        assertFalse(PathFollowSoft.passedCurrent(0.5, 4, 0.2, 0.5, 4, 0.5, 0.5, 4, 1.5));
    }

    @Test
    public void dalecOdTrenutnegaNiPreskoka() {
        // 2 bloka ali vec od trenutnega: brez presoje (1.21.1 closerThan 2.0, stroga meja).
        assertFalse(PathFollowSoft.passedCurrent(0.5, 4, 2.5, 0.5, 4, 0.5, 0.5, 4, 1.5));
        assertFalse(PathFollowSoft.passedCurrent(0.5, 4, 3.0, 0.5, 4, 0.5, 0.5, 4, 1.5));
    }

    @Test
    public void vogalSeNeReze() {
        // Pot (0,0) -> (1,0) -> (1,1): NPC stoji pred vogalom na (0.5, 0.5) v smeri x, se ni presel
        // (1,0); naslednje (1,1) je diagonalno. Smeri imata pozitiven skalarni produkt -> ostane.
        assertFalse(PathFollowSoft.passedCurrent(1.0, 4, 0.5, 1.5, 4, 0.5, 1.5, 4, 1.5));
    }

    @Test
    public void naslednjeDljeInTrenutnoBlizuVseenoPreskoci() {
        // d0 < 0,5: ze sama blizina trenutnega dovoli test smeri, ceprav je naslednje dlje.
        // NPC 0,2 cez trenutno (0,0) proti naslednjemu (0,1): d0 = 0,04, d1 = 0,64 > d0, smeri nasprotni.
        assertTrue(PathFollowSoft.passedCurrent(0.5, 4, 0.7, 0.5, 4, 0.5, 0.5, 4, 1.5));
        // NPC 0,4 pred trenutnim: d0 = 0,16 < 0,5, a smeri do obeh enaki -> ne.
        assertFalse(PathFollowSoft.passedCurrent(0.5, 4, 0.1, 0.5, 4, 0.5, 0.5, 4, 1.5));
    }

    @Test
    public void naslednjeDljeInTrenutnoDalecNi() {
        // d0 = 1,0 >= 0,5 in d1 > d0 -> ne, ne glede na smer.
        assertFalse(PathFollowSoft.passedCurrent(0.5, 4, 1.5, 0.5, 4, 0.5, 0.5, 4, 3.5));
    }

    @Test
    public void npcNaTockiNePreskoci() {
        // Nicelni vektor do trenutnega: 1.21.1 normalize da nic, skalarni produkt 0 -> ne.
        assertFalse(PathFollowSoft.passedCurrent(0.5, 4, 0.5, 0.5, 4, 0.5, 0.5, 4, 1.5));
    }

    @Test
    public void stopnicaNavzgor() {
        // Trenutno (0,4,0), naslednje (0,5,1); NPC je 0,4 cez trenutno, na isti visini.
        assertTrue(PathFollowSoft.passedCurrent(0.5, 4, 0.9, 0.5, 4, 0.5, 0.5, 5, 1.5));
    }

    @Test
    public void vrataInNevarnostSeNePreskocijo() {
        assertFalse(PathFollowSoft.canCutCorner(PathNodeType.DOOR_OPEN));
        assertFalse(PathFollowSoft.canCutCorner(PathNodeType.DOOR_WOOD_CLOSED));
        assertFalse(PathFollowSoft.canCutCorner(PathNodeType.DOOR_IRON_CLOSED));
        assertFalse(PathFollowSoft.canCutCorner(PathNodeType.DANGER_FIRE));
        assertFalse(PathFollowSoft.canCutCorner(PathNodeType.DAMAGE_FIRE));
        assertFalse(PathFollowSoft.canCutCorner(PathNodeType.DANGER_CACTUS));
        assertFalse(PathFollowSoft.canCutCorner(PathNodeType.DANGER_OTHER));
        assertTrue(PathFollowSoft.canCutCorner(PathNodeType.WALKABLE));
        assertTrue(PathFollowSoft.canCutCorner(PathNodeType.OPEN));
        assertTrue(PathFollowSoft.canCutCorner(PathNodeType.WATER));
        assertTrue(PathFollowSoft.canCutCorner(null));
    }

    @Test
    public void stevciInPonastavitev() {
        PathFollowSoft.follows = 3;
        PathFollowSoft.passed = 1;
        assertTrue(PathFollowSoft.counters().contains("mehSledenj=3"));
        PathFollowSoft.reset();
        assertEquals("mehSledenj=0 mehDoseglo=0 mehPreslo=0 mehBrezRezanja=0", PathFollowSoft.counters());
    }
}
