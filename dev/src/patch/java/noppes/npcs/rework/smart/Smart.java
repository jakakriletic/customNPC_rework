package noppes.npcs.rework.smart;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import noppes.npcs.CustomNpcs;

/** The entry point for the mod class. */
public final class Smart {
    private Smart() { }
    private static boolean installed;
    private static final Smart EARS = new Smart();

    /** Before the first world loads. */
    public static void install() {
        if (installed) { return; }
        installed = true;
        MinecraftForge.EVENT_BUS.register(EARS);
        MinecraftForge.EVENT_BUS.register(Nature.EARS);
    }

    public static void stopping() { Teams.close(); Tickets.release(); Claude.stop(); }
    public static void stopped() { Teams.forget(); Atlas.clear(); }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.START || CustomNpcs.RwSmart < 1) { return; }
        Teams.tick(FMLCommonHandler.instance().getMinecraftServerInstance());
        if (FAST > 1) { hurry(FMLCommonHandler.instance().getMinecraftServerInstance()); }
    }

    /** For tests only (-Drwsmart.fast=5): a dedicated server that runs this many times faster, as far as it keeps up. */
    private static final int FAST = Integer.getInteger("rwsmart.fast", 1);
    private static long last;
    private static void hurry(net.minecraft.server.MinecraftServer s) {
        double ms = net.minecraft.util.math.MathHelper.average(s.tickTimeArray) * 1.0E-6D;
        double k = Math.min(FAST, 40 / Math.max(1, ms));
        long real = System.currentTimeMillis(), gone = Math.min(100, real - last);
        last = real;
        if (k <= 1 || gone <= 0) { return; }
        long now = net.minecraftforge.fml.common.ObfuscationReflectionHelper.<Long, net.minecraft.server.MinecraftServer>getPrivateValue(net.minecraft.server.MinecraftServer.class, s, "field_175591_ab");
        net.minecraftforge.fml.common.ObfuscationReflectionHelper.setPrivateValue(net.minecraft.server.MinecraftServer.class, s, now - (long) (gone * (k - 1)), "field_175591_ab");
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void chat(ServerChatEvent e) {
        if (CustomNpcs.RwSmart < 1 || e.isCanceled() || e.getPlayer() instanceof net.minecraftforge.common.util.FakePlayer) { return; }
        final net.minecraft.entity.player.EntityPlayerMP p = e.getPlayer();
        final String text = e.getMessage();
        // Chat may come from a network thread.
        p.getServerWorld().addScheduledTask(new Runnable() { @Override public void run() { Talk.heard(p, text); } });
    }
}
