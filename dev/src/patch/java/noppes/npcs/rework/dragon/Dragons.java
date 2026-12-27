package noppes.npcs.rework.dragon;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import noppes.npcs.LogWriter;

/** Everything the dragon needs from the game, put in place once. */
public final class Dragons {
    private static boolean done;
    private Dragons() { }
    public static void install(boolean client) {
        if (done) { return; }
        done = true;
        DragonNet.install();
        Frost.install();
        MinecraftForge.EVENT_BUS.register(new DragonTalk());
        MinecraftForge.EVENT_BUS.register(new Dragons());
        if (client) {
            try { Class.forName("noppes.npcs.rework.dragon.client.DragonClient").getMethod("install").invoke(null); Class.forName("noppes.npcs.rework.air.client.AirPose").getMethod("install").invoke(null); }
            catch (ReflectiveOperationException e) { LogWriter.error("RWDRAGON client", e); }
        }
    }
    @SubscribeEvent public void gone(WorldEvent.Unload e) { if (!e.getWorld().isRemote && e.getWorld().provider.getDimension() == 0) { Frost.clear(); } }
}
