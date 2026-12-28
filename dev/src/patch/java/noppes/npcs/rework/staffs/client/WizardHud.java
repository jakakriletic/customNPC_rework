package noppes.npcs.rework.staffs.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.client.GuiIngameForge;
import net.minecraftforge.client.event.GuiContainerEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.internal.FMLProxyPacket;
import noppes.npcs.rework.staffs.Heart;
import noppes.npcs.rework.staffs.Spell;
import noppes.npcs.rework.staffs.Staff;
import noppes.npcs.rework.staffs.Staffs;
import noppes.npcs.rework.staffs.Wizard;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

/**
 * M44: what a wizard has on his screen: the six spells of his staff beside the hotbar, his mana above his food, and in the inventory the heart that beats in
 * the breast of his figure. The arrow keys to the left and to the right change the spell, the one up opens the book.
 */
final class WizardHud {
    private static final ResourceLocation SPELLS = new ResourceLocation("rwstaffs", "textures/gui/spells.png"), PARTS = new ResourceLocation("rwstaffs", "textures/gui/wizard.png");
    private static final Minecraft MC = Minecraft.getMinecraft();
    /** With a staff in the hand, and not on a ship: there the arrows belong to the ship. */
    private static final IKeyConflictContext WITH_STAFF = new IKeyConflictContext() {
        @Override public boolean isActive() { return MC.player != null && MC.currentScreen == null && Staff.of(staff()) != null && (MC.player.getRidingEntity() == null || MC.player.getRidingEntity() instanceof EntityLivingBase); }
        @Override public boolean conflicts(IKeyConflictContext o) { return o == this; }
    };
    private static final KeyBinding BEFORE = key("Previous spell of the staff", Keyboard.KEY_LEFT), AFTER = key("Next spell of the staff", Keyboard.KEY_RIGHT), BOOK = key("Book of spells", Keyboard.KEY_UP);
    private static KeyBinding key(String name, int code) { return new KeyBinding(name, WITH_STAFF, code, "key.categories.gameplay"); }

    private static final int SLOT = 19, SHOWN = 60;
    /** Ticks since a spell was chosen, since the staff was taken up; the time of the last own choice. */
    private static int since = 99, tick;
    private static long chose = -999;
    private static Staff held;

    WizardHud() { ClientRegistry.registerKeyBinding(BEFORE); ClientRegistry.registerKeyBinding(AFTER); ClientRegistry.registerKeyBinding(BOOK); }

    static ItemStack staff() { EntityPlayerSP p = MC.player; return Staff.of(p.getHeldItemMainhand()) != null ? p.getHeldItemMainhand() : p.getHeldItemOffhand(); }
    static void show() { since = 0; }

    // ---- told by the server, asked of the server

    /** What he chose a moment ago holds, even when the server speaks of the choice before. */
    static void hear(PacketBuffer b, long now) {
        byte[] own = tick - chose < 20 ? Wizard.mine.pick.clone() : null;
        Wizard.mine.hear(b, now);
        if (own != null) { System.arraycopy(own, 0, Wizard.mine.pick, 0, own.length); }
    }
    private static void ask(byte what, int a, int i) { PacketBuffer b = Staffs.packet(what); b.writeByte(a); b.writeByte(i); Staffs.channel.sendToServer(new FMLProxyPacket(b, Staffs.CHANNEL)); }
    static void take() { ask(Staffs.TAKE, 0, 0); }

    /** @param i 0 to 5 */
    static void pick(Staff k, int i) {
        Wizard.mine.pick[k.ordinal()] = (byte) i;
        chose = tick; since = 0;
        ask(Staffs.PICK, k.ordinal(), i);
        MC.getSoundHandler().playSound(PositionedSoundRecord.getRecord(SoundEvents.BLOCK_NOTE_CHIME, 0.8F + i * 0.14F, 0.22F));
    }
    /** One to the left, one to the right; after the last comes the first. */
    static void turn(int by) {
        Staff k = Staff.of(staff());
        if (k == null || MC.player.isHandActive()) { return; }
        int n = Wizard.free(MC.player) ? Spell.TIERS : Wizard.mine.heart ? Math.min(Spell.TIERS, Wizard.mine.level) : 0, i = Wizard.mine.pick[k.ordinal()];
        since = 0;
        if (n > 1) { pick(k, i >= n ? 0 : Math.floorMod(i + by, n)); }
    }

    // ---- keys

    @SubscribeEvent public void key(InputEvent.KeyInputEvent e) {
        int c = Keyboard.getEventKey();
        if (!Keyboard.getEventKeyState() || Keyboard.isRepeatEvent() || !WITH_STAFF.isActive()) { return; }
        press(BEFORE.isActiveAndMatches(c) ? -1 : AFTER.isActiveAndMatches(c) ? 1 : BOOK.isActiveAndMatches(c) ? 2 : 0);
    }
    /** @param what -1 the spell before, 1 the next, 2 the book */
    static void press(int what) { if (what == 2) { MC.displayGuiScreen(new GuiWizard(null)); } else if (what != 0) { turn(what); } }

    /** Sneaking, the wheel of the mouse goes through the spells as well. */
    @SubscribeEvent(priority = EventPriority.HIGH) public void wheel(MouseEvent e) {
        if (e.getDwheel() == 0 || MC.player == null || !MC.player.isSneaking() || Staff.of(MC.player.getHeldItemMainhand()) == null) { return; }
        e.setCanceled(true);
        turn(e.getDwheel() > 0 ? -1 : 1);
    }
    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || MC.player == null || MC.isGamePaused()) { return; }
        tick++; since++;
        Wizard.mine.flows(1);
        Staff k = Staff.of(staff());
        if (k != held) { held = k; since = 0; }
    }

    // ---- small drawing

    static void picture(ResourceLocation r) { MC.getTextureManager().bindTexture(r); }
    static void part(double x, double y, int u, int v, int w, int h) { Gui.drawModalRectWithCustomSizedTexture((int) x, (int) y, u, v, w, h, 256, 256); }
    static void color(int rgb, double a) { GlStateManager.color((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F, (float) a); }
    /** The picture of a spell, 16 by 16; dim when it is not his yet. */
    static void icon(Spell k, int x, int y, double bright, double alpha) {
        picture(SPELLS);
        GlStateManager.color((float) bright, (float) bright, (float) bright, (float) alpha);
        part(x, y, (k.tier() - 1) * 16, k.staff().ordinal() * 16, 16, 16);
    }
    /** What still has to rest of it, 1 to 0. */
    static double rests(Spell k, float t) {
        long r = Wizard.mine.ready[k.ordinal()], s = Wizard.mine.spent[k.ordinal()];
        return r <= s ? 0 : Show.clamp((r - MC.world.getTotalWorldTime() - t) / (r - s));
    }
    private static void blend() { GlStateManager.enableBlend(); GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0); GlStateManager.disableLighting(); GlStateManager.enableAlpha(); }
    /** Beats as a heart does: twice, then a rest. */
    static double beat(double time) { double u = time % 26 / 26; return Math.exp(-Math.pow((u - 0.12) / 0.05, 2)) + 0.7 * Math.exp(-Math.pow((u - 0.30) / 0.06, 2)); }
    static double time() { return System.nanoTime() / 5e7; }
    static void heart(double x, double y, double size, boolean full) {
        double b = full ? beat(time()) : 0, s = size / 32 * (1 + 0.11 * b);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0); GlStateManager.scale(s, s, 1);
        picture(PARTS);
        if (full) { GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, 1, 0); color(0xD05CFF, 0.45 + 0.4 * b); part(-32, -32, 64, 64, 64, 64); GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0); }
        GlStateManager.color(1, 1, 1, 1);
        part(-16, -16, full ? 0 : 32, 64, 32, 32);
        GlStateManager.popMatrix();
    }

    // ---- on the screen

    /** Mana, above the food. */
    @SubscribeEvent public void mana(RenderGameOverlayEvent.Pre e) {
        if (e.getType() != RenderGameOverlayEvent.ElementType.AIR || !Wizard.mine.heart || MC.player == null || Wizard.free(MC.player)) { return; }
        Wizard z = Wizard.mine;
        int x = e.getResolution().getScaledWidth() / 2 + 91, y = e.getResolution().getScaledHeight() - GuiIngameForge.right_height;
        GuiIngameForge.right_height += 10;
        ItemStack s = staff();
        Staff k = Staff.of(s);
        int cost = k == null ? 0 : Wizard.cost(z.chosen(k), s);
        double per = z.most() / 20.0, blink = 0.5 + 0.5 * Math.sin(time() * 0.45);
        blend();
        picture(PARTS);
        for (int i = 0; i < 10; i++) {
            int o = x - i * 8 - 9;
            double have = z.mana / per - i * 2, after = (z.mana - cost) / per - i * 2;
            GlStateManager.color(1, 1, 1, 1);
            part(o, y, 72, 0, 9, 9);
            if (have >= 0.5) { part(o, y, have >= 1.5 ? 54 : 63, 0, 9, 9); }
            if (cost > 0 && after < 1.5 && have >= 0.5) { GlStateManager.color(1, 1, 1, (float) (0.75 * blink)); part(o, y, 81, 0, 9, 9); }
        }
        if (cost > z.mana) { color(0xFF5A5A, 0.35 + 0.4 * blink); for (int i = 0; i < 10; i++) { part(x - i * 8 - 9, y, 90, 0, 9, 9); } }
        GlStateManager.color(1, 1, 1, 1);
        if (k != null) { small((int) z.mana + "/" + z.most(), x + 3, y + 2, 0x9FD8FF, 1); }
    }
    private static void small(String t, double x, double y, int rgb, double alpha) {
        if (alpha < 0.05) { return; }
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0); GlStateManager.scale(0.75, 0.75, 1);
        MC.fontRenderer.drawStringWithShadow(t, 0, 0, (int) (alpha * 255) << 24 | rgb);
        GlStateManager.popMatrix();
        GlStateManager.color(1, 1, 1, 1);
    }

    /** The six spells of the staff in his hand. */
    @SubscribeEvent public void bar(RenderGameOverlayEvent.Post e) {
        if (e.getType() != RenderGameOverlayEvent.ElementType.HOTBAR || MC.player == null || MC.player.isSpectator() || MC.getRenderViewEntity() != MC.player) { return; }
        ItemStack stack = staff();
        Staff k = Staff.of(stack);
        if (k == null) { return; }
        Wizard z = Wizard.mine;
        boolean free = Wizard.free(MC.player);
        ScaledResolution r = e.getResolution();
        float t = e.getPartialTicks();
        int wide = Spell.TIERS * SLOT + (z.heart ? 14 : 0), x = r.getScaledWidth() / 2 + 99, y = r.getScaledHeight() - 21;
        if (MC.gameSettings.attackIndicator == 2) { x += 20; }
        if (MC.player.getPrimaryHand() == EnumHandSide.LEFT && !MC.player.getHeldItemOffhand().isEmpty()) { x += 28; }
        if (x + wide > r.getScaledWidth() - 2) { x = r.getScaledWidth() - wide - 2; y -= 44; }
        double a = since + t, up = Show.out(a / 5);
        blend();
        for (int i = 0; i < Spell.TIERS; i++) {
            Spell s = k.spell(i + 1);
            boolean own = z.knows(MC.player, s), on = own && z.pick[k.ordinal()] == i;
            int px = x + i * SLOT, py = y - (on ? 2 : 0);
            picture(PARTS);
            GlStateManager.color(1, 1, 1, own ? 0.95F : 0.6F);
            part(px, py, 0, 0, 18, 18);
            icon(s, px + 1, py + 1, own ? 1 : 0.22, own ? 1 : 0.8);
            double rest = own ? rests(s, t) : 0;
            if (rest > 0) { int h = (int) Math.ceil(16 * rest); Gui.drawRect(px + 1, py + 17 - h, px + 17, py + 17, 0xA0101018); blend(); long left = z.ready[s.ordinal()] - MC.world.getTotalWorldTime(); if (left > 30) { String n = String.valueOf((left + 19) / 20); small(n, px + 9 - MC.fontRenderer.getStringWidth(n) * 0.375, py + 6, 0xFFFFFF, 1); } }
            if (own && !free && z.mana < Wizard.cost(s, stack)) { Gui.drawRect(px + 1, py + 1, px + 17, py + 17, 0x60401030); blend(); }
            picture(PARTS);
            if (!own) { GlStateManager.color(1, 1, 1, 0.9F); part(px + 5, py + 4, 100, 0, 8, 10); }
            if (on) {
                color(k.color, 1); part(px - 2, py - 2, 20, 0, 22, 22);
                if (a < 8) { GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, 1, 0); color(k.color, 0.8 * (1 - a / 8)); part(px - 23, py - 23, 64, 64, 64, 64); GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0); }
            }
        }
        if (z.heart) {
            heart(x + Spell.TIERS * SLOT + 7, y + 8, 13, true);
            String n = String.valueOf(z.level);
            GlStateManager.pushMatrix(); GlStateManager.translate(0, 0, 5); small(n, x + Spell.TIERS * SLOT + 7.4 - MC.fontRenderer.getStringWidth(n) * 0.375, y + 5, 0xFFFFFF, 1); GlStateManager.popMatrix();
            // How far it is to the next level.
            if (z.level < Wizard.TOP) { int w = Spell.TIERS * SLOT - 1; Gui.drawRect(x, y + 19, x + w, y + 20, 0xA0201028); Gui.drawRect(x, y + 19, x + (int) (w * (double) z.xp / z.next()), y + 20, 0xFFD77CFF); }
        }
        double shown = Math.min(1, (SHOWN - a) / 10);
        if (shown > 0.05) {
            FontRenderer f = MC.fontRenderer;
            blend();
            if (!free && !z.heart) { small("Eat a Heart of Wizard", x, y - 11, 0xD0B0E0, shown); }
            else {
                Spell s = z.chosen(k);
                int o = (int) (4 * (1 - up)), al = (int) (shown * 255) << 24, w = f.getStringWidth(s.title);
                f.drawStringWithShadow(s.title, x + o, y - 14, al | k.color);
                if (!free) { f.drawStringWithShadow(String.valueOf(Wizard.cost(s, stack)), x + o + w + 14, y - 14, al | (z.mana < Wizard.cost(s, stack) ? 0xFF6A6A : 0x9FD8FF)); GlStateManager.color(1, 1, 1, (float) shown); picture(PARTS); part(x + o + w + 4, y - 14, 54, 0, 9, 9); }
            }
        }
        GlStateManager.color(1, 1, 1, 1);
        blend();
    }

    // ---- in the breast of his figure

    /** Where it beats: from the corner of the screen, and how large; null when there is no figure. */
    private static int[] breast(GuiScreen g) {
        if (!Wizard.mine.heart) { return null; }
        if (g instanceof GuiInventory) { return new int[] {((GuiContainer) g).getGuiLeft() + 54, ((GuiContainer) g).getGuiTop() + 38, 13}; }
        if (g instanceof GuiContainerCreative && ((GuiContainerCreative) g).getSelectedTabIndex() == CreativeTabs.INVENTORY.getTabIndex()) { return new int[] {((GuiContainer) g).getGuiLeft() + 90, ((GuiContainer) g).getGuiTop() + 21, 10}; }
        return null;
    }
    private static boolean over(int[] b, int x, int y) { return b != null && Math.abs(x - b[0]) <= b[2] / 2 + 1 && Math.abs(y - b[1]) <= b[2] / 2 + 1; }

    @SubscribeEvent public void figure(GuiContainerEvent.DrawForeground e) {
        int[] b = breast(e.getGuiContainer());
        if (b == null) { return; }
        boolean over = over(b, e.getMouseX(), e.getMouseY());
        GlStateManager.pushMatrix();
        GlStateManager.translate(-e.getGuiContainer().getGuiLeft(), -e.getGuiContainer().getGuiTop(), 130);
        blend();
        heart(b[0], b[1], b[2] * (over ? 1.35 : 1), true);
        GlStateManager.popMatrix();
        GlStateManager.enableLighting();
    }
    @SubscribeEvent public void told(GuiScreenEvent.DrawScreenEvent.Post e) {
        int[] b = breast(e.getGui());
        if (!over(b, e.getMouseX(), e.getMouseY()) || !MC.player.inventory.getItemStack().isEmpty()) { return; }
        List<String> l = about();
        l.add(TextFormatting.DARK_GRAY + "Click to open it");
        e.getGui().drawHoveringText(l, e.getMouseX(), e.getMouseY());
        GlStateManager.disableLighting();
    }
    static List<String> about() {
        Wizard z = Wizard.mine;
        List<String> l = new ArrayList<String>();
        l.add(TextFormatting.LIGHT_PURPLE + "Heart of Wizard");
        l.add(TextFormatting.WHITE + Wizard.rank(z.level) + TextFormatting.GRAY + ", level " + z.level + (z.level < Wizard.TOP ? "  (" + z.xp + "/" + z.next() + ")" : ""));
        l.add(TextFormatting.AQUA + "Mana " + (int) z.mana + "/" + z.most() + TextFormatting.GRAY + ", " + number(z.flow()) + " a second");
        return l;
    }
    static String number(double b) { double a = Math.round(b * 10) / 10.0; return a == Math.rint(a) ? String.valueOf((int) a) : String.valueOf(a); }
    @SubscribeEvent public void clicked(GuiScreenEvent.MouseInputEvent.Pre e) {
        GuiScreen g = e.getGui();
        if (!Mouse.getEventButtonState() || Mouse.getEventButton() != 0 || !(g instanceof GuiContainer)) { return; }
        int x = Mouse.getEventX() * g.width / MC.displayWidth, y = g.height - Mouse.getEventY() * g.height / MC.displayHeight - 1;
        if (!over(breast(g), x, y) || !MC.player.inventory.getItemStack().isEmpty()) { return; }
        e.setCanceled(true);
        MC.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.UI_BUTTON_CLICK, 1.3F));
        MC.displayGuiScreen(new GuiWizard(g));
    }

    // ---- words and models

    /** What stands under the name of a staff. */
    static List<String> words(Staff k, ItemStack stack) {
        List<String> l = new ArrayList<String>();
        l.add(TextFormatting.GRAY + "Magic: " + TextFormatting.WHITE + k.title);
        if (MC.player == null) { return l; }
        Spell s = Wizard.mine.chosen(k);
        l.add(TextFormatting.YELLOW + s.title + TextFormatting.DARK_GRAY + "  " + s.tier() + " of " + Spell.TIERS);
        for (String w : s.words) { l.add(TextFormatting.GRAY + w); }
        l.add(TextFormatting.AQUA.toString() + Wizard.cost(s, stack) + " mana" + TextFormatting.DARK_GRAY + ", " + number(Math.round(s.rest / 2.0) / 10.0) + " s of rest");
        l.add(TextFormatting.DARK_GRAY + BEFORE.getDisplayName() + " / " + AFTER.getDisplayName() + " changes the spell, " + BOOK.getDisplayName() + " opens the book");
        if (!Wizard.free(MC.player) && !Wizard.mine.heart) { l.add(TextFormatting.LIGHT_PURPLE + "Sleeps until you have eaten a Heart of Wizard"); }
        return l;
    }

    @SubscribeEvent public void models(ModelRegistryEvent e) {
        if (Heart.heart == null) { return; }
        ModelLoader.setCustomModelResourceLocation(Heart.heart, 0, new ModelResourceLocation("rwstaffs:heart_of_wizard", "inventory"));
        ModelLoader.setCustomModelResourceLocation(Heart.elixir, 0, new ModelResourceLocation("rwstaffs:elixir_of_wizardry", "inventory"));
    }
}
