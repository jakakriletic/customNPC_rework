package noppes.npcs.rework.builder;

import io.netty.buffer.Unpooled;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.internal.FMLProxyPacket;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

@SideOnly(Side.CLIENT)
public final class BuilderClient {
    final ModelPreview model = new ModelPreview();
    final Set<Integer> favorites = new HashSet<>();
    final KeyBinding place = new KeyBinding("Postavi strukturo",KeyConflictContext.IN_GAME,Keyboard.KEY_N,BuilderWand.NAME);
    final KeyBinding rotate = new KeyBinding("Zavrti strukturo",KeyConflictContext.IN_GAME,Keyboard.KEY_O,BuilderWand.NAME);
    Catalogue.Entry choice;
    Blueprint plan;
    int turns;
    boolean smart, slaves;
    String query = "";
    int theme = -1, group = -1;
    boolean starred;
    private World world;
    private BlockPos target;
    private Site site;
    private int refresh;
    private boolean pinned, using;

    public static void install() {
        BuilderClient client = new BuilderClient();
        // Switched off here the wand is only an item with its picture, known to a server that has it.
        if (noppes.npcs.CustomNpcs.RwBuilderWand != 1) { MinecraftForge.EVENT_BUS.register(client); return; }
        ClientRegistry.registerKeyBinding(client.place);
        ClientRegistry.registerKeyBinding(client.rotate);
        MinecraftForge.EVENT_BUS.register(client);
        BuilderWand.menu = () -> {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.currentScreen!=null || client.using) { return; }
            client.using=true;
            if (client.site!=null && mc.player.isSneaking()) {
                client.pinned=!client.pinned;
            } else {
                mc.displayGuiScreen(new BuilderScreen(client));
            }
        };
    }

    @SubscribeEvent public void model(ModelRegistryEvent e) {
        ModelLoader.setCustomModelResourceLocation(BuilderWand.item,0,
                new ModelResourceLocation("rwbuilder:jakas_builder_wand","inventory"));
    }

    @SubscribeEvent public void reload(TextureStitchEvent.Post e) { model.clear(); }

    void select(Catalogue.Entry next, Blueprint b, boolean adapt) {
        choice = next;
        plan = b;
        smart = adapt;
        pinned = false;
        site = null;
    }

    private boolean active(Minecraft mc) {
        return mc.currentScreen==null && mc.world!=null && BuilderWand.holding(mc.player) && mc.player.isEntityAlive();
    }

    private int flags() { return turns | (smart ? 4 : 0); }
    private boolean fits() { return site!=null && site.origin!=null && (slaves || site.error==null); }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e) {
        if (e.phase!=TickEvent.Phase.END) { return; }
        Minecraft mc = Minecraft.getMinecraft();
        boolean build = place.isPressed(), spin = rotate.isPressed();
        if (!mc.gameSettings.keyBindUseItem.isKeyDown()) { using=false; }
        if (world!=mc.world) {
            world = mc.world;
            site = null;
            pinned = false;
            model.clear();
        }
        if (!active(mc) || plan==null) { site = null; pinned = false; return; }
        if (pinned && mc.player.getDistanceSq(target)>BuilderWand.RANGE*BuilderWand.RANGE) {
            pinned=false;
            site=null;
        }
        if (spin) { turns = (turns+1)&3; site = null; }
        // Only submit a previously displayed site. Never silently retarget on the confirmation tick.
        if (build && fits() && mc.inGameHasFocus
                && !mc.player.getCooldownTracker().hasCooldown(BuilderWand.item)) {
            PacketBuffer out = new PacketBuffer(Unpooled.buffer(16));
            out.writeShort(choice.id).writeByte(flags() | (slaves ? 8 : 0)).writeInt(mc.player.dimension)
                    .writeLong(target.toLong()).writeByte(site.origin.getY());
            BuilderWand.channel.sendToServer(new FMLProxyPacket(out,BuilderWand.CHANNEL));
            site = null;
            pinned = false;
            return;
        }
        BlockPos next = target;
        if (!pinned) {
            RayTraceResult hit = mc.player.rayTrace(BuilderWand.RANGE,1);
            if (hit==null || hit.typeOfHit!=RayTraceResult.Type.BLOCK) { site = null; return; }
            next = hit.getBlockPos();
        }
        if (site==null || !next.equals(target) || --refresh<=0) {
            target = next;
            site = BuilderWand.survey(world,plan,target,flags());
            refresh = 10;
        }
    }

    @SubscribeEvent public void hud(RenderGameOverlayEvent.Post event) {
        if (event.getType()!=RenderGameOverlayEvent.ElementType.ALL) { return; }
        Minecraft mc = Minecraft.getMinecraft();
        if (!active(mc)) { return; }
        // Below the minimaps, which sit in the corner.
        int y = event.getResolution().getScaledHeight()*35/100;
        String title = choice==null ? BuilderWand.NAME : choice.kind.name + " / " + choice.theme.name
                + "   " + turns*90 + "°" + (smart ? "   Smart" : "") + (slaves ? "   Za sužnje" : "");
        mc.fontRenderer.drawStringWithShadow(title,8,y,0xffdb91);
        String keys = "Desni klik · katalog";
        if (choice!=null) { keys += "    "+rotate.getDisplayName()+" · zasuk    "+place.getDisplayName()+" · postavi"; }
        mc.fontRenderer.drawStringWithShadow(keys,8,y+12,0xffffff);
        if (choice==null) { return; }
        String hint = site==null ? "Nameri v tla" : site.error!=null && !slaves ? site.error
                : "Y " + site.origin.getY() + (smart ? "    Temelji +" + site.fill + "    Izkop " + site.cut : "");
        mc.fontRenderer.drawStringWithShadow(hint,8,y+24,site!=null && !fits() ? 0xff8880 : 0x7de2cb);
        if (site!=null) {
            mc.fontRenderer.drawStringWithShadow("Shift + desni klik · "+(pinned ? "odkleni" : "zakleni položaj"),
                    8,y+36,pinned ? 0xffdb91 : 0xffffff);
        }
    }

    @SubscribeEvent public void preview(RenderWorldLastEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (site==null || !active(mc) || world!=mc.world) { return; }
        Entity camera = mc.getRenderViewEntity();
        if (camera==null) { return; }
        float t = e.getPartialTicks();
        double x = camera.lastTickPosX+(camera.posX-camera.lastTickPosX)*t;
        double y = camera.lastTickPosY+(camera.posY-camera.lastTickPosY)*t;
        double z = camera.lastTickPosZ+(camera.posZ-camera.lastTickPosZ)*t;
        boolean ok = fits();
        GlStateManager.pushMatrix();
        GlStateManager.translate(site.origin.getX()-x+.5,site.origin.getY()-y,site.origin.getZ()-z+.5);
        GlStateManager.rotate(-90*turns,0,1,0);
        GlStateManager.translate(-.5,0,-.5);
        model.draw(plan,true);
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.depthMask(false);
        GlStateManager.disableDepth();
        RenderGlobal.drawSelectionBoundingBox(new AxisAlignedBB(plan.x0,0,plan.z0,plan.x1+1,plan.height,plan.z1+1),
                ok?.25f:1f,ok?.94f:.23f,ok?.8f:.19f,.8f);
        GlStateManager.popMatrix();
        if (smart && site.error==null && !site.footing.isEmpty()) {
            GlStateManager.enableDepth();
            GlStateManager.pushMatrix();
            GlStateManager.translate(-x,-y,-z);
            Tessellator tess = Tessellator.getInstance();
            BufferBuilder buffer = tess.getBuffer();
            buffer.begin(org.lwjgl.opengl.GL11.GL_LINE_STRIP,DefaultVertexFormats.POSITION_COLOR);
            site.footing.forEach((p,depth)->RenderGlobal.drawBoundingBox(buffer,p.getX(),p.getY()-depth,p.getZ(),
                    p.getX()+1,p.getY(),p.getZ()+1,.98f,.7f,.28f,.6f));
            tess.draw();
            GlStateManager.popMatrix();
        }
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.color(1,1,1,1);
    }
}
