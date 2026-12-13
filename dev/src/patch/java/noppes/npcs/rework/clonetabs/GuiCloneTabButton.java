package noppes.npcs.rework.clonetabs;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import noppes.npcs.client.gui.util.GuiMenuSideButton;

/** Original side tab look; the tab number on top and the owner's note in small text under it. */
public class GuiCloneTabButton extends GuiMenuSideButton {
    private String note;

    public GuiCloneTabButton(int id, int x, int y, int tab, String note) {
        super(id, x, y, 70, 22, "Tab " + tab);
        this.note = note == null ? "" : note;
    }

    public void setNote(String note) { this.note = note == null ? "" : note; }

    @Override
    public void drawButton(Minecraft minecraft, int mouseX, int mouseY, float partialTicks) {
        if (!this.visible) { return; }
        if (this.note.isEmpty()) { super.drawButton(minecraft, mouseX, mouseY, partialTicks); return; }
        FontRenderer font = minecraft.fontRenderer;
        minecraft.renderEngine.bindTexture(resource);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        int width = this.width + (this.active ? 2 : 0);
        this.hovered = mouseX >= this.x && mouseY >= this.y && mouseX < this.x + width && mouseY < this.y + this.height;
        this.drawTexturedModalRect(this.x, this.y, 0, this.getHoverState(this.hovered) * 22, width, this.height);
        int color = this.active || this.hovered ? 0xFFFFA0 : 0xE0E0E0;
        this.drawCenteredString(font, this.displayString, this.x + width / 2, this.y + 2, color);
        float scale = 0.7f;
        String text = fit(font, this.note, (int) ((width - 6) / scale));
        GlStateManager.pushMatrix();
        GlStateManager.translate(this.x + width / 2.0f, this.y + 12.0f, 0.0f);
        GlStateManager.scale(scale, scale, 1.0f);
        font.drawStringWithShadow(text, -font.getStringWidth(text) / 2.0f, 0.0f, this.active ? 0xFFE080 : 0xA8C8FF);
        GlStateManager.popMatrix();
    }

    private static String fit(FontRenderer font, String text, int max) {
        if (font.getStringWidth(text) <= max) { return text; }
        StringBuilder out = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (font.getStringWidth(out.toString() + c + "..") > max) { break; }
            out.append(c);
        }
        return out + "..";
    }
}
