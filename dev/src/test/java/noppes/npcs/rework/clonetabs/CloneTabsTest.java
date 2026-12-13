package noppes.npcs.rework.clonetabs;

import static org.junit.Assert.assertEquals;

import net.minecraft.client.gui.GuiButton;
import org.junit.Test;

/** Clone tabs 1-39: page column 1-9, 10-19, 20-29, 30-39 and button id mapping. */
public class CloneTabsTest {
    @Test public void pagesCoverEveryTabOnce() {
        int[] seen = new int[CloneTabs.MAX_TAB + 1];
        for (int page = 0; page < CloneTabs.PAGES; ++page) {
            for (int tab = CloneTabs.firstOf(page); tab <= CloneTabs.lastOf(page); ++tab) {
                ++seen[tab];
                assertEquals(page, CloneTabs.pageOf(tab));
            }
        }
        for (int tab = 1; tab <= CloneTabs.MAX_TAB; ++tab) { assertEquals("tab " + tab, 1, seen[tab]); }
        assertEquals(1, CloneTabs.firstOf(0)); assertEquals(9, CloneTabs.lastOf(0));
        assertEquals(30, CloneTabs.firstOf(3)); assertEquals(39, CloneTabs.lastOf(3));
    }

    @Test public void buttonIdsSelectTabsAndPages() {
        assertEquals(1, CloneTabs.selected(new GuiButton(21, 0, 0, "")));
        assertEquals(39, CloneTabs.selected(new GuiButton(59, 0, 0, "")));
        assertEquals(1, CloneTabs.selected(new GuiButton(60, 0, 0, "")));
        assertEquals(20, CloneTabs.selected(new GuiButton(62, 0, 0, "")));
        assertEquals(-1, CloneTabs.selected(new GuiButton(7, 0, 0, "")));
        assertEquals(-1, CloneTabs.selected(new GuiButton(64, 0, 0, "")));
        assertEquals(39, CloneTabs.clamp(50)); assertEquals(1, CloneTabs.clamp(0));
    }
}
