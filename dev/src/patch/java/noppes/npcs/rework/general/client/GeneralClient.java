package noppes.npcs.rework.general.client;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.general.GeneralNet;
import noppes.npcs.rework.general.GeneralStaff;
import noppes.npcs.rework.general.Picture;

/** M29: client side: the model of the item, the messages, and everything that has to happen outside the screen of the general. */
public final class GeneralClient {
    static GuiGeneral up;
    private static boolean listens;

    public static void install() { MinecraftForge.EVENT_BUS.register(new GeneralClient()); }

    @SubscribeEvent public void model(ModelRegistryEvent e) { if (GeneralStaff.item != null) { ModelLoader.setCustomModelResourceLocation(GeneralStaff.item, 0, new ModelResourceLocation("rwgeneral:general_staff", "inventory")); } }

    public static void use() {
        Minecraft mc = Minecraft.getMinecraft();
        if (up != null || mc.player == null || mc.currentScreen != null || CustomNpcs.RwArmies < 1 || GeneralNet.channel() == null) { return; }
        if (!listens) { listens = true; GeneralNet.channel().register(new Ear()); }
        mc.displayGuiScreen(new GuiGeneral());
    }

    public static final class Ear {
        @SubscribeEvent public void got(FMLNetworkEvent.ClientCustomPacketEvent e) {
            ByteBuf b = e.getPacket().payload();
            if (b.readableBytes() < 1) { return; }
            final int kind = b.readByte();
            final byte[] data = new byte[b.readableBytes()];
            b.readBytes(data);
            final Picture p = kind == GeneralNet.PICTURE ? Picture.decode(data) : null;
            Minecraft.getMinecraft().addScheduledTask(() -> {
                if (p != null && up != null) { up.war.take(p); }
                else if (kind == GeneralNet.WORDS) {
                    String s = new String(data, java.nio.charset.StandardCharsets.UTF_8);
                    if (up != null) { up.war.say(s, Art.GOLD); } else if (Minecraft.getMinecraft().player != null) { Minecraft.getMinecraft().player.sendMessage(new TextComponentString(s)); }
                }
            });
        }
    }

    static void send(int kind, byte[] data) { GeneralNet.channel().sendToServer(GeneralNet.packet(kind, data)); }

    @SubscribeEvent public void frame(TickEvent.RenderTickEvent e) {
        if (up == null || e.phase != TickEvent.Phase.START) { return; }
        try { up.before(e.renderTickTime); } catch (RuntimeException x) { failed(x); }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public void world(RenderWorldLastEvent e) {
        if (up == null) { return; }
        try { up.world(e.getPartialTicks()); } catch (RuntimeException x) { failed(x); }
    }
    /** Nobody shall be stuck in the air because of a fault here. */
    static void failed(RuntimeException x) { LogWriter.error("RWGENERAL", x); Minecraft.getMinecraft().displayGuiScreen(null); }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e) {
        if (up == null || e.phase != TickEvent.Phase.END) { return; }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.player == null || mc.currentScreen != up) { up.leave(); return; }
        up.tick();
    }
    @SubscribeEvent public void hand(RenderHandEvent e) { if (up != null) { e.setCanceled(true); } }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public void overlay(RenderGameOverlayEvent.Pre e) { if (up != null && e.getType() == RenderGameOverlayEvent.ElementType.ALL) { e.setCanceled(true); } }
    @SubscribeEvent public void fov(EntityViewRenderEvent.FOVModifier e) { if (up != null) { double u = up.eye.up; e.setFOV((float) (e.getFOV() + (58 - e.getFOV()) * u * u * (3 - 2 * u))); } }
    /** From up there names are only clutter; the standards say who is who. */
    @SubscribeEvent public void names(RenderLivingEvent.Specials.Pre<?> e) { if (up != null && e.getEntity() instanceof EntityNPCInterface) { e.setCanceled(true); } }
}
