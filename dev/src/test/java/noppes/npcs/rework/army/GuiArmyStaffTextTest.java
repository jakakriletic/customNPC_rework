package noppes.npcs.rework.army;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** QA 10. 12.: the staff GUI shows server replies in words, without RWARMY and key=value fields. */
public class GuiArmyStaffTextTest {
    @Test public void repliesReadAsWords() {
        assertEquals("created lokostrelci",
                GuiArmyStaff.plain("RWARMY created lokostrelci owner=uuid:5b6c85da-0fcb (QA_Poveljnik)"));
        assertEquals("rdeci: marching to -89, 375 (freeforall)", GuiArmyStaff.plain(
                "order rdeci state=MOVING dim=0 target=-89.5,70.0,374.5 shape=LEGIJA company=8 mode=FREEFORALL stance=ENGAGE age=3"));
        assertEquals("rdeci: holding", GuiArmyStaff.plain("order rdeci state=NONE idle"));
        assertEquals("modri: marching to 1, 2", GuiArmyStaff.plain("RWARMY move modri dim=0 target=1.0,64.0,2.0"));
        assertEquals("rdeci: 12 NPCs recruited", GuiArmyStaff.plain("RWARMY assigned rdeci npcs=12 changed=12"));
    }
}
