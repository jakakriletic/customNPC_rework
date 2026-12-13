package noppes.npcs.rework.clonetabs;

import net.minecraft.client.gui.GuiButton;
import noppes.npcs.client.gui.util.GuiMenuSideButton;
import noppes.npcs.client.gui.util.GuiNPCInterface;

/**
 * Clone tabs 1-39 for the cloner screens. A page column at the far left (1-9, 10-19,
 * 20-29, 30-39) picks which tabs the original tab column shows; each tab button shows
 * its number with the owner's note under it. Button ids: tab t = 20 + t, page p = 60 + p.
 */
public final class CloneTabs {
    public static final int MAX_TAB = 39;
    public static final int PAGES = 4;
    public static final int PAGE_ID = 60;
    private static final String[] PAGE_LABELS = {"1-9", "10-19", "20-29", "30-39"};

    private CloneTabs() {}

    public static int pageOf(int tab) { return tab <= 9 ? 0 : Math.min(PAGES - 1, tab / 10); }
    public static int firstOf(int page) { return page == 0 ? 1 : page * 10; }
    public static int lastOf(int page) { return page == 0 ? 9 : page * 10 + 9; }
    public static int clamp(int tab) { return Math.max(1, Math.min(MAX_TAB, tab)); }

    /** Adds the page column and the tab column of the active page. */
    public static void add(GuiNPCInterface gui, int guiLeft, int guiTop, int activeTab, boolean server) {
        int page = pageOf(activeTab);
        for (int p = 0; p < PAGES; ++p) {
            GuiMenuSideButton button = new GuiMenuSideButton(PAGE_ID + p, guiLeft - 69 - 44, guiTop + 2 + p * 23, 44, 22, PAGE_LABELS[p]);
            button.active = p == page;
            gui.addSideButton(button);
        }
        int first = firstOf(page);
        for (int tab = first; tab <= lastOf(page); ++tab) {
            GuiCloneTabButton button = new GuiCloneTabButton(20 + tab, guiLeft - 69, guiTop + 2 + (tab - first) * 21, tab,
                    CloneTabNotes.get(server, tab));
            button.active = tab == activeTab;
            gui.addSideButton(button);
        }
    }

    /** The tab a pressed button selects, or -1 when the button is not a tab or page button. */
    public static int selected(GuiButton button) {
        int id = button.id;
        if (id > 20 && id <= 20 + MAX_TAB) { return id - 20; }
        if (id >= PAGE_ID && id < PAGE_ID + PAGES) { return firstOf(id - PAGE_ID); }
        return -1;
    }
}
