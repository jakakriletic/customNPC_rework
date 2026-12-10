package noppes.npcs.rework.army;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** QA 10. 12.: the staff GUI shows server replies in words, without RWARMY and key=value fields. */
public class GuiArmyStaffTextTest {
    @Test public void repliesReadAsWords() {
        assertEquals("created lokostrelci",
                GuiArmyStaff.plain("RWARMY created lokostrelci owner=uuid:5b6c85da-0fcb (QA_Poveljnik)"));
        assertEquals("rdeci: marching to -89, 375 (free for all)", GuiArmyStaff.plain(
                "order rdeci state=MOVING dim=0 target=-89.5,70.0,374.5 shape=LEGIJA company=8 mode=FREEFORALL stance=ENGAGE age=3"));
        assertEquals("rdeci: holding", GuiArmyStaff.plain("order rdeci state=NONE idle"));
        assertEquals("modri: marching to 1, 2", GuiArmyStaff.plain("RWARMY move modri dim=0 target=1.0,64.0,2.0"));
        assertEquals("rdeci: 12 NPCs recruited", GuiArmyStaff.plain("RWARMY assigned rdeci npcs=12 changed=12"));
    }
    @Test public void grantsReadAsWords() {
        assertEquals("Ana has no rights to your armies yet.", GuiArmyStaff.permText("RWARMY grants count=0", "Ana"));
        assertEquals("Ana may (1 grant):\nfrom Bor: view all armies, command rdeci, modri", GuiArmyStaff.permText(
                "RWARMY grants count=1\nRWARMY grant Ana by Bor view=all command=rdeci,modri", "Ana"));
        assertEquals("from server: view none, command none",
                GuiArmyStaff.permText("RWARMY grant Ana by server view=- command=-", "Ana"));
    }
    @Test public void modesReadAsWords() {
        assertEquals("Free for all", GuiArmyStaff.modeWord("freeforall"));
        assertEquals("Legion", GuiArmyStaff.modeWord("LEGIJA"));
        assertEquals("Column", GuiArmyStaff.modeWord("column"));
    }
}
