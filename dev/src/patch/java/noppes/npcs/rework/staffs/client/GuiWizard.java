package noppes.npcs.rework.staffs.client;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import noppes.npcs.rework.staffs.Spell;
import noppes.npcs.rework.staffs.Staff;
import noppes.npcs.rework.staffs.Wizard;
import org.lwjgl.opengl.GL11;

/** M44: the book of a wizard. On the left the heart, which a click takes out; on the right all sixty spells, and a click chooses. */
public final class GuiWizard extends GuiScreen {
    private static final ResourceLocation PAGE = new ResourceLocation("rwstaffs", "textures/gui/book.png"), PARTS = new ResourceLocation("rwstaffs", "textures/gui/wizard.png");
    private static final int W = 252, H = 214, GRID_X = 98, GRID_Y = 19, ROW = 19, COL = 21, HEART_X = 46, HEART_Y = 55;
    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI"};
    private final GuiScreen back;
    private final ItemStack[] staffs = new ItemStack[10];
    private int left, top;

    GuiWizard(GuiScreen back) {
        this.back = back;
        for (int i = 0; i < staffs.length; i++) { Item it = Item.REGISTRY.getObject(Staff.of(i).item); staffs[i] = it == null ? ItemStack.EMPTY : new ItemStack(it); }
    }
    @Override public void initGui() { left = (width - W) / 2; top = (height - H) / 2; }
    @Override public boolean doesGuiPauseGame() { return false; }

    private boolean onHeart(int x, int y) { return Wizard.mine.heart && Math.abs(x - left - HEART_X) < 22 && Math.abs(y - top - HEART_Y) < 20; }
    private Staff row(int y) { int r = y - top - GRID_Y; return r < 0 ? null : Staff.of(r / ROW); }
    private Spell spell(int x, int y) {
        Staff k = row(y);
        int c = x - left - GRID_X - COL;
        return k == null || c < 0 || c >= Spell.TIERS * COL || c % COL > 18 || (y - top - GRID_Y) % ROW > 17 ? null : k.spell(c / COL + 1);
    }

    @Override public void drawScreen(int mx, int my, float t) {
        drawDefaultBackground();
        Wizard z = Wizard.mine;
        boolean free = Wizard.free(mc.player);
        GlStateManager.enableBlend(); GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0); GlStateManager.disableLighting();
        GlStateManager.color(1, 1, 1, 1);
        WizardHud.picture(PAGE);
        WizardHud.part(left, top, 0, 0, W, H);
        Staff own = Staff.of(WizardHud.staff());
        Spell over = spell(mx, my);

        // ---- the heart
        WizardHud.heart(left + HEART_X, top + HEART_Y, onHeart(mx, my) ? 44 : 40, z.heart);
        middle(z.heart ? Wizard.rank(z.level) : free ? "Creator" : "No wizard", 14, 0xF0D8FF);
        if (z.heart) {
            middle("Level " + z.level, 84, 0xFFFFFF);
            gauge(97, z.level >= Wizard.TOP ? 1 : (double) z.xp / z.next(), 0xFFD77CFF, 0xFF8A3FC8);
            middle(z.level >= Wizard.TOP ? "The highest" : z.xp + " / " + z.next(), 105, 0xB9A3C8);
            gauge(124, z.mana / z.most(), 0xFF8FDCFF, 0xFF3A7FD8);
            middle((int) z.mana + " / " + z.most() + " mana", 132, 0x9FD8FF);
            middle(WizardHud.number(z.flow()) + " a second", 143, 0x7F92B0);
            words("Every spell you cast teaches your heart.", 162, 0x9C8AA8);
        } else { words(free ? "In creative you need no heart. Every spell is yours." : "Eat a Heart of Wizard and the staffs will wake for you.", 90, 0xB9A3C8); }

        // ---- the spells
        for (int i = 0; i < Spell.TIERS; i++) { String s = ROMAN[i]; boolean on = free || z.heart && z.level > i; fontRenderer.drawStringWithShadow(s, left + GRID_X + COL * (i + 1) + 9 - fontRenderer.getStringWidth(s) / 2F, top + 8, on ? 0xF0D8FF : 0x6A5C74); }
        for (int r = 0; r < staffs.length; r++) {
            Staff k = Staff.of(r);
            int y = top + GRID_Y + r * ROW;
            if (k == own) { Gui.drawRect(left + GRID_X - 2, y - 1, left + GRID_X + COL * 7 - 1, y + 18, 0x38000000 | k.color); GlStateManager.enableBlend(); }
            for (int i = 0; i < Spell.TIERS; i++) {
                Spell s = k.spell(i + 1);
                boolean knows = z.knows(mc.player, s), on = knows && z.pick[r] == i;
                int x = left + GRID_X + COL * (i + 1);
                GlStateManager.color(1, 1, 1, 1);
                WizardHud.picture(PARTS); WizardHud.part(x, y, 0, 0, 18, 18);
                WizardHud.icon(s, x + 1, y + 1, knows ? 1 : 0.2, 1);
                double rest = knows ? WizardHud.rests(s, t) : 0;
                if (rest > 0) { Gui.drawRect(x + 1, y + 17 - (int) Math.ceil(16 * rest), x + 17, y + 17, 0xA0101018); GlStateManager.enableBlend(); }
                WizardHud.picture(PARTS);
                if (!knows) { GlStateManager.color(1, 1, 1, 0.8F); WizardHud.part(x + 5, y + 4, 100, 0, 8, 10); }
                if (on || s == over && knows) { WizardHud.color(on ? k.color : 0xFFFFFF, on ? 1 : 0.6); WizardHud.part(x - 2, y - 2, 20, 0, 22, 22); }
            }
        }
        GlStateManager.color(1, 1, 1, 1);
        RenderHelper.enableGUIStandardItemLighting();
        for (int r = 0; r < staffs.length; r++) { itemRender.renderItemAndEffectIntoGUI(staffs[r], left + GRID_X, top + GRID_Y + r * ROW + 1); }
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableLighting();

        // ---- what it is
        if (over != null) { drawHoveringText(tell(over, free), mx, my); }
        else if (onHeart(mx, my)) { List<String> l = WizardHud.about(); l.add(TextFormatting.YELLOW + "Click to take it out"); l.add(TextFormatting.GRAY + "It keeps its level. Eat it again and all is as before."); drawHoveringText(l, mx, my); }
        else if (row(my) != null && mx >= left + GRID_X && mx < left + GRID_X + 18) { List<String> l = new ArrayList<String>(); l.add(staffs[row(my).ordinal()].getDisplayName()); l.add(TextFormatting.GRAY + row(my).title); drawHoveringText(l, mx, my); }
    }
    private static List<String> tell(Spell s, boolean free) {
        Wizard z = Wizard.mine;
        List<String> l = new ArrayList<String>();
        l.add(TextFormatting.YELLOW + s.title);
        for (String w : s.words) { l.add(TextFormatting.GRAY + w); }
        l.add(TextFormatting.AQUA.toString() + s.mana + " mana" + TextFormatting.DARK_GRAY + ", " + WizardHud.number(Math.round(s.charge / 2.0) / 10.0) + " s to gather, " + WizardHud.number(Math.round(s.rest / 2.0) / 10.0) + " s of rest");
        if (!free && !(z.heart && z.level >= s.tier())) { l.add(TextFormatting.RED + "Needs level " + s.tier() + ", " + Wizard.rank(s.tier())); }
        return l;
    }
    private void middle(String s, int y, int rgb) { fontRenderer.drawStringWithShadow(s, left + HEART_X - fontRenderer.getStringWidth(s) / 2F, top + y, rgb); GlStateManager.color(1, 1, 1, 1); }
    private void words(String s, int y, int rgb) { for (String l : fontRenderer.listFormattedStringToWidth(s, 76)) { middle(l, y, rgb); y += 10; } }
    private void gauge(int y, double k, int light, int dark) {
        int x = left + HEART_X - 34, w = 68, f = (int) Math.round(w * Math.max(0, Math.min(1, k)));
        Gui.drawRect(x - 1, top + y - 1, x + w + 1, top + y + 5, 0xFF120A18); Gui.drawRect(x, top + y, x + w, top + y + 4, 0xFF2A1D34);
        if (f > 0) { drawGradientRect(x, top + y, x + f, top + y + 4, light, dark); }
        GlStateManager.enableBlend(); GlStateManager.enableAlpha(); GlStateManager.color(1, 1, 1, 1);
    }

    @Override protected void mouseClicked(int mx, int my, int button) throws IOException {
        super.mouseClicked(mx, my, button);
        if (button != 0) { return; }
        Spell s = spell(mx, my);
        if (onHeart(mx, my)) { mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.UI_BUTTON_CLICK, 0.8F)); WizardHud.take(); }
        else if (s != null) { if (Wizard.mine.knows(mc.player, s)) { WizardHud.pick(s.staff(), s.tier() - 1); } else { mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.BLOCK_CHEST_LOCKED, 1.4F)); } }
    }
    @Override protected void keyTyped(char c, int code) throws IOException {
        if (code == 1 || mc.gameSettings.keyBindInventory.isActiveAndMatches(code) || code == org.lwjgl.input.Keyboard.KEY_UP) { mc.displayGuiScreen(back); if (back == null) { mc.setIngameFocus(); } }
    }
}
