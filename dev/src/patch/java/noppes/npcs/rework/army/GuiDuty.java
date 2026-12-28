package noppes.npcs.rework.army;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.battle.Duty;
import noppes.npcs.rework.battle.PikeStyle;
import noppes.npcs.rework.battle.client.BattleClient;
import noppes.npcs.rework.battle.client.PikeSprite;

/** M31: what this man is in his army, and which pike he has. What he holds stays as it is. */
@SideOnly(Side.CLIENT)
public final class GuiDuty extends GuiScreen {
    private static final int ROW = 21;
    private final int npc;
    private final GuiScreen parent;
    private Duty duty = Duty.AUTO;
    private String look = "", message = "";
    private int page, last = -1;

    public GuiDuty(int npc, GuiScreen parent) { this.npc = npc; this.parent = parent; read(); }
    private EntityNPCInterface man() { Entity e = net.minecraft.client.Minecraft.getMinecraft().world.getEntityByID(npc); return e instanceof EntityNPCInterface ? (EntityNPCInterface) e : null; }
    private void read() { EntityNPCInterface n = man(); if (n != null) { duty = n.rwDuty; look = n.rwPikeLook; } }
    private int left() { return width / 2 - 200; }
    private int top() { return height / 2 - 116; }
    private int pages() { return Math.max(1, (PikeSprite.looks().size() + ROW - 1) / ROW); }

    @Override public void initGui() {
        buttonList.clear();
        int x = left(), y = top();
        for (Duty d : Duty.values()) { buttonList.add(new GuiButton(d.ordinal(), x + d.ordinal() % 3 * 134, y + 14 + d.ordinal() / 3 * 22, 131, 20, (d == duty ? "> " : "") + d.title)); buttonList.get(buttonList.size() - 1).enabled = d != duty; }
        if (duty == Duty.PIKE) {
            for (int i = 0; i <= PikeStyle.values().length; i++) {
                PikeStyle s = i == 0 ? null : PikeStyle.values()[i - 1];
                String its = s == null ? "" : s.look();
                GuiButton b = new GuiButton(20 + i, x + i % 5 * 80, y + 108 + i / 5 * 22, 78, 20, s == null ? "As his army" : s.title);
                b.enabled = !its.equals(look); buttonList.add(b);
            }
            if (pages() > 1) { buttonList.add(new GuiButton(40, x + 380, y + 152, 20, 20, ">")); }
        }
        buttonList.add(new GuiButton(41, x + 300, y + 212, 100, 20, "Done"));
    }
    private void send(Duty d, String l) { duty = d; look = l; last = ArmyClient.duty(npc, d, l); message = ""; initGui(); }
    boolean received(ArmyStaffCodec.Response r) {
        if (r.id != last) { return false; }
        message = GuiArmyStaff.plain(r.text);
        if (!r.ok) { read(); initGui(); }
        return true;
    }
    @Override protected void actionPerformed(GuiButton b) {
        if (b.id < 20) { send(Duty.values()[b.id], look); }
        else if (b.id < 40) { send(duty, b.id == 20 ? "" : PikeStyle.values()[b.id - 21].look()); }
        else if (b.id == 40) { page = (page + 1) % pages(); }
        else { mc.displayGuiScreen(parent); }
    }
    /** The items of this page with their places. */
    private List<ItemStack> shown() { List<ItemStack> all = PikeSprite.looks(); return duty != Duty.PIKE || all.isEmpty() ? new ArrayList<ItemStack>() : all.subList(Math.min(all.size(), page * ROW), Math.min(all.size(), page * ROW + ROW)); }
    private int over(int mx, int my) { int i = (mx - left()) / 18; return my >= top() + 153 && my < top() + 171 && mx >= left() && i < shown().size() ? i : -1; }
    @Override protected void mouseClicked(int x, int y, int button) throws IOException {
        int i = over(x, y);
        if (i >= 0) { send(duty, shown().get(i).getItem().getRegistryName().toString()); } else { super.mouseClicked(x, y, button); }
    }
    @Override protected void keyTyped(char c, int key) throws IOException { if (key == 1) { mc.displayGuiScreen(parent); } }
    @Override public boolean doesGuiPauseGame() { return false; }

    @Override public void drawScreen(int mx, int my, float partial) {
        drawDefaultBackground();
        int x = left(), y = top();
        EntityNPCInterface n = man();
        drawString(fontRenderer, "What " + (n == null ? "he" : n.getName()) + " is in his army", x, y + 2, 0xffffff);
        super.drawScreen(mx, my, partial);
        Duty d = duty;
        for (GuiButton b : buttonList) { if (b.id < 20 && mx >= b.x && my >= b.y && mx < b.x + b.width && my < b.y + b.height) { d = Duty.values()[b.id]; } }
        drawString(fontRenderer, d.about + ".", x, y + 82, 0xffe39f);
        int tip = over(mx, my);
        if (duty == Duty.PIKE) {
            drawString(fontRenderer, "His pike:", x, y + 97, 0xffffff);
            List<ItemStack> items = shown();
            RenderHelper.enableGUIStandardItemLighting(); GlStateManager.enableRescaleNormal();
            for (int i = 0; i < items.size(); i++) {
                Gui.drawRect(x + i * 18, y + 153, x + i * 18 + 17, y + 170, items.get(i).getItem().getRegistryName().toString().equals(look) ? 0xffd8b048 : i == tip ? 0xff707070 : 0xff383838);
                mc.getRenderItem().renderItemAndEffectIntoGUI(items.get(i), x + i * 18, y + 153);
            }
            RenderHelper.disableStandardItemLighting();
            // The pike itself: of the button under the mouse, or his.
            String see = tip >= 0 ? items.get(tip).getItem().getRegistryName().toString() : look;
            for (GuiButton b : buttonList) { if (b.id > 20 && b.id < 40 && mx >= b.x && my >= b.y && mx < b.x + b.width && my < b.y + b.height) { see = PikeStyle.values()[b.id - 21].look(); } }
            Gui.drawRect(x, y + 174, x + 400, y + 209, 0xa0101418);
            BattleClient.showPike(see, n == null ? PikeStyle.CLASSIC : n.rwPikeStyle, x + 8, y + 191, 384);
        }
        fontRenderer.drawSplitString(message.isEmpty() ? "What he holds and wears is not changed." : message, x, y + 213, 290, 0xffffff);
        if (tip >= 0) { renderToolTip(shown().get(tip), mx, my); }
    }
}
