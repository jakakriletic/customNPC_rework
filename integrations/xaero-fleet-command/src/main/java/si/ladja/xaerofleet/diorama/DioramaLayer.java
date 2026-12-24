package si.ladja.xaerofleet.diorama;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import si.ladja.xaerofleet.client.ClientMapEvents;
import si.ladja.xaerofleet.client.MapDraw;
import xaero.map.gui.GuiMap;

/** The "3D" switch on the world map, and the events that keep the model up to date. */
public final class DioramaLayer {
    private static final int KEY = Keyboard.KEY_V;
    private static final int TOP = 13, HEIGHT = 14, PAD = 8;
    private static final String LABEL = "3D";

    /** The map whose camera already stands right for the model view. */
    private static GuiMap settled;
    private int left = -1, right;
    private boolean tookPress;

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e) {
        if (e.phase == TickEvent.Phase.END) DioramaMap.tick();
    }

    @SubscribeEvent public void loaded(ChunkEvent.Load e) {
        if (e.getWorld().isRemote) DioramaMap.chunkLoaded(e.getChunk().x, e.getChunk().z);
    }

    @SubscribeEvent public void stitched(TextureStitchEvent.Post e) { DioramaMap.texturesChanged(); }

    @SubscribeEvent public void beforeDraw(GuiScreenEvent.DrawScreenEvent.Pre e) {
        if (!(e.getGui() instanceof GuiMap) || e.getGui() == settled) return;
        GuiMap map = (GuiMap) e.getGui();
        Minecraft mc = Minecraft.getMinecraft();
        if (!DioramaMap.active(map) || mc.player == null) return;
        settled = map;
        // The map opens on the player; on the model a player on a mountain stands further north.
        if (Math.abs(DioramaMap.cameraX(map) - mc.player.posX) < 2 && Math.abs(DioramaMap.cameraZ(map) - mc.player.posZ) < 2) {
            DioramaMap.moveCamera(map, -Projection.RISE * (mc.player.posY - Projection.SEA));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW) public void afterDraw(GuiScreenEvent.DrawScreenEvent.Post e) {
        left = -1;
        if (!(e.getGui() instanceof GuiMap) || !DioramaMap.available((GuiMap) e.getGui())) return;
        Minecraft mc = Minecraft.getMinecraft();
        FontRenderer font = mc.fontRenderer;
        boolean on = DioramaSettings.enabled();
        int after = ClientMapEvents.switchRight(), width = font.getStringWidth(LABEL) + 2 * PAD;
        // Next to the map switch and its key hint, or alone in the middle on servers without it.
        left = after < 0 ? (e.getGui().width - width) / 2 : after + 28;
        right = left + width;
        double gs = mc.displayWidth / (double) e.getGui().width;
        boolean hover = over(Mouse.getX() / gs, (mc.displayHeight - Mouse.getY() - 1) / gs);
        MapDraw.rect(left, TOP, right, TOP + HEIGHT, 0xB0101418);
        if (on || hover) MapDraw.rect(left + 1, TOP + 1, right - 1, TOP + HEIGHT - 1, on ? 0x4DFFD54A : 0x22FFFFFF);
        MapDraw.frame(left, TOP, right, TOP + HEIGHT, 1, on ? 0xB0FFD54A : 0x60FFFFFF);
        font.drawStringWithShadow(LABEL, left + PAD, TOP + 3, on ? 0xFFFFD54A : hover ? 0xFFFFFFFF : 0xFFA0A8B0);
        String note = hover ? (on ? "Flat map (V)" : "Model view (V)") : on && DioramaMap.left() > 0 ? "drawing " + DioramaMap.left() : null;
        if (note != null) font.drawStringWithShadow(note, right + 5, TOP + 3, 0xFFA0A8B0);
    }

    private boolean over(double x, double y) { return left >= 0 && x >= left && x < right && y >= TOP && y < TOP + HEIGHT; }

    @SubscribeEvent(priority = EventPriority.HIGH) public void mouse(GuiScreenEvent.MouseInputEvent.Pre e) {
        if (!(e.getGui() instanceof GuiMap) || Mouse.getEventButton() != 0) return;
        if (!Mouse.getEventButtonState()) {
            if (tookPress) e.setCanceled(true);
            tookPress = false;
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        double gs = mc.displayWidth / (double) e.getGui().width;
        if (!over(Mouse.getEventX() / gs, (mc.displayHeight - Mouse.getEventY() - 1) / gs)) return;
        toggle((GuiMap) e.getGui());
        tookPress = true;
        e.setCanceled(true);
    }

    @SubscribeEvent public void key(GuiScreenEvent.KeyboardInputEvent.Pre e) {
        if (!(e.getGui() instanceof GuiMap) || !Keyboard.getEventKeyState() || Keyboard.getEventKey() != KEY || Keyboard.isRepeatEvent()
                || GuiScreen.isCtrlKeyDown() || !DioramaMap.available((GuiMap) e.getGui())) return;
        toggle((GuiMap) e.getGui());
        e.setCanceled(true);
    }

    /** Changes the view and keeps the place in the middle of the screen there. */
    public static void toggle(GuiMap map) {
        double x = DioramaMap.cameraX(map), z = DioramaMap.cameraZ(map);
        if (DioramaSettings.enabled()) {
            double y = DioramaMap.showing() ? DioramaMap.seenY(x, z) : Projection.SEA;
            DioramaSettings.setEnabled(false);
            DioramaMap.moveCamera(map, Projection.RISE * (y - Projection.SEA));
        } else {
            DioramaSettings.setEnabled(true);
            double y = DioramaMap.groundY(x, z);
            // Nothing drawn here yet: the player's own height is right when the map was opened on them.
            Minecraft mc = Minecraft.getMinecraft();
            if (y == Projection.SEA && mc.player != null && Math.hypot(mc.player.posX - x, mc.player.posZ - z) < 32) y = mc.player.posY;
            settled = map;
            DioramaMap.moveCamera(map, -Projection.RISE * (y - Projection.SEA));
        }
    }
}
