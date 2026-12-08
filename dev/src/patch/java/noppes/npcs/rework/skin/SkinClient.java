package noppes.npcs.rework.skin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Lazily installed only when a managed URL texture is first created. */
@SideOnly(Side.CLIENT)
public final class SkinClient {
    private static SkinLoader loader;
    private static final Set<ManagedSkin> textures = Collections.newSetFromMap(new WeakHashMap<ManagedSkin, Boolean>());
    static final SkinUploads uploads = new SkinUploads();
    private static boolean connected;
    private SkinClient() { }
    public static SkinLoader loader() {
        if (loader == null) {
            loader = new SkinLoader(Minecraft.getMinecraft().getProxy());
            MinecraftForge.EVENT_BUS.register(new SkinClient());
        }
        return loader;
    }
    static void track(ManagedSkin texture) { loader(); textures.add(texture); }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void frame(TickEvent.RenderTickEvent ev) {
        if (ev.phase != TickEvent.Phase.START) { return; }
        uploads.beginFrame();
        if (!connected && Minecraft.getMinecraft().world == null) { return; }
        connected = Minecraft.getMinecraft().world != null;
        for (ManagedSkin texture : new ArrayList<ManagedSkin>(textures)) { texture.advance(); }
    }
    @SubscribeEvent public void disconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent ev) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            connected = false;
            for (ManagedSkin texture : new ArrayList<ManagedSkin>(textures)) { texture.disconnect(); }
        });
    }
}
