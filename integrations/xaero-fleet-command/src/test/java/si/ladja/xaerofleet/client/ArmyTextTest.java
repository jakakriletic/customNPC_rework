package si.ladja.xaerofleet.client;

import org.junit.Test;
import static org.junit.Assert.*;

public class ArmyTextTest {
    @Test public void repliesBecomeSentences() {
        assertEquals("rdeci: marching to -260, 432",
                ArmyText.reply("RWARMY move rdeci dim=0 target=-259.6887072808321,66.0,431.760029717682 shape=x"));
        assertEquals("modri: army created",ArmyText.reply("RWARMY created modri"));
        assertEquals("modri: halted",ArmyText.reply("cancelled modri"));
        assertEquals("rdeci: 12 NPCs recruited",ArmyText.reply("RWARMY assigned rdeci npcs=12 changed=12"));
        assertEquals("rdeci-2: marching to 1, 2 (4 split from rdeci)",
                ArmyText.reply("split rdeci -> rdeci-2 members=4; move rdeci-2 dim=0 target=1.0,64.0,2.0"));
        assertEquals("create needs an operator",ArmyText.reply("RWARMY create needs an operator"));
    }
    @Test public void splitArmyKeepsParentColourAndStatesHaveWords() {
        assertEquals(ArmyText.colour("North"),ArmyText.colour("north-2"));
        assertEquals(0xFF3E8EF7,ArmyText.colour("modri"));
        assertTrue(ArmyText.secondClick(250,1,2,false));
        assertFalse(ArmyText.secondClick(900,1,2,false));
        assertFalse(ArmyText.secondClick(250,1,2,true));
        assertFalse(ArmyText.secondClick(250,10,2,false));
        assertTrue(ArmyText.secondClick(250,10,0.5,false));
        assertEquals(0xFFE5484D,ArmyText.colour("Red-3"));
        assertTrue(ArmyText.quiet("RWARMY member Divina dim=0 at 1 2 3"));
        assertTrue(ArmyText.quiet("RWARMY info rdeci owner=x"));
        assertFalse(ArmyText.quiet("RWARMY created konjenica"));
        assertFalse(ArmyText.quiet("RWARMY move rdeci dim=0 target=1,2,3"));
        assertEquals("Marching",ArmyText.state("MOVING"));
        assertEquals("Holding",ArmyText.state("NONE"));
        assertTrue(ArmyText.active("JOINING"));
        assertFalse(ArmyText.active("ARRIVED"));
        assertEquals("Free for all",ArmyText.shape("FREEFORALL"));
        assertEquals("Legion",ArmyText.shape("LEGIJA"));
    }
    @Test public void nearbyNamePlatesStack() {
        java.util.List<int[]> placed=new java.util.ArrayList<>();
        assertEquals(100,ArmyText.freeRow(placed,10,100,50,10));
        placed.add(new int[]{10,99,50,109});
        assertEquals(89,ArmyText.freeRow(placed,40,100,80,10));
        assertEquals(100,ArmyText.freeRow(placed,60,100,90,10));
        // A crowd: two rows up are taken too, so the plate is left out instead of piling up.
        placed.add(new int[]{10,89,50,99});placed.add(new int[]{10,79,50,89});
        assertEquals(ArmyText.NO_ROW,ArmyText.freeRow(placed,20,100,40,10));
    }
    @Test public void distanceAndTimeToArrival() {
        assertEquals("",ArmyText.eta(100,-1,0));
        assertEquals("100 m",ArmyText.eta(100,100,1000));      // no pace yet
        assertEquals("84 m",ArmyText.eta(100,84,3000));        // too early to judge the pace
        assertEquals("80 m ~1:20",ArmyText.eta(100,80,20000));  // 1 block/s
        assertEquals("50 m",ArmyText.eta(-1,50,60000));         // start unknown
        assertEquals(0.25,ArmyText.progress(100,75),1e-9);
        assertEquals(0,ArmyText.progress(0,75),1e-9);
        assertEquals(1,ArmyText.progress(100,-5),1e-9);
    }
    @Test public void nearbyFlagsSideBySide() {
        java.util.List<int[]> placed=new java.util.ArrayList<>();
        assertEquals(100,ArmyText.freeColumn(placed,100,50,120,62));
        placed.add(new int[]{100,50,120,62});
        assertEquals(121,ArmyText.freeColumn(placed,105,52,125,64));
        placed.add(new int[]{121,52,141,64});
        assertEquals(142,ArmyText.freeColumn(placed,110,50,130,62));
        assertEquals(110,ArmyText.freeColumn(placed,110,70,130,82));
    }
}
