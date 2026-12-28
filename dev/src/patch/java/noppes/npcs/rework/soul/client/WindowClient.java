package noppes.npcs.rework.soul.client;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import noppes.npcs.rework.soul.Satchel;
import noppes.npcs.rework.soul.Voice;
import noppes.npcs.rework.soul.Window;

/** M35: what the server sends for the window of one with a soul. */
public final class WindowClient {
    private WindowClient() { }
    public static void install() {
        Window.client = new Voice.Ear() { @Override public void hear(final ByteBuf b) { Minecraft.getMinecraft().addScheduledTask(new Runnable() { @Override public void run() { take(b); } }); } };
    }
    private static void take(ByteBuf b) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null) { return; }
        byte what = b.readByte();
        if (what == Window.OPEN) {
            int window = b.readInt(), entity = b.readInt(), rank = b.readByte();
            GuiSoul g = new GuiSoul(new Satchel(mc.player, null, null, rank > 0), entity, rank, Voice.text(b), Voice.text(b));
            mc.displayGuiScreen(g);
            mc.player.openContainer = g.inventorySlots;
            mc.player.openContainer.windowId = window;
        } else if (mc.currentScreen instanceof GuiSoul) { ((GuiSoul) mc.currentScreen).take(what, b); }
    }
}
