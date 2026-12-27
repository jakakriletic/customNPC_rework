package noppes.npcs.rework.slave.client;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.block.statemap.StateMapperBase;
import net.minecraft.client.renderer.culling.ClippingHelperImpl;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import noppes.npcs.rework.builder.BuilderWand;
import noppes.npcs.rework.slave.Net;
import noppes.npcs.rework.slave.Plan;
import noppes.npcs.rework.slave.Slaves;
import noppes.npcs.rework.slave.WhistleItem;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

/** Models, the pale town that shows while the whistle or the wand is in the hand, and the menu. */
public final class SlaveClient {
    static final int FAR = 192;
    /** What the server last said about the crew. */
    static NBTTagCompound state = new NBTTagCompound();
    static final Map<Integer, Ghost> ghosts = new HashMap<Integer, Ghost>();
    /** The plan chosen in the menu. */
    static int chosen;
    private static World world;
    /** Until when a general shows him what he has in mind, by the time of the world. */
    private static long shown;
    private static boolean shows(Minecraft mc) { return WhistleItem.held(mc.player) || BuilderWand.held(mc.player) || mc.world.getTotalWorldTime() < shown; }

    private SlaveClient() { }

    public static void install() {
        MinecraftForge.EVENT_BUS.register(new SlaveClient());
        Net.client = new Net.Ear() {
            @Override public void hear(final NBTTagCompound c) { Minecraft.getMinecraft().addScheduledTask(new Runnable() { @Override public void run() { take(c); } }); }
        };
    }

    @SubscribeEvent public void models(ModelRegistryEvent e) {
        String[] names = {"slave_chest", "slave_scaffold", "slave_campfire"};
        for (final String n : names) {
            net.minecraft.block.Block b = net.minecraft.block.Block.getBlockFromName("customnpcs:" + n);
            if (b == null || b == net.minecraft.init.Blocks.AIR) { return; }
            ModelLoader.setCustomStateMapper(b, new StateMapperBase() { @Override protected ModelResourceLocation getModelResourceLocation(IBlockState s) { return new ModelResourceLocation("rwslave:" + n, getPropertyString(s.getProperties())); } });
            ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(b), 0, new ModelResourceLocation("rwslave:" + n, "inventory"));
        }
        ModelLoader.setCustomModelResourceLocation(Item.getByNameOrId("customnpcs:slave_whistle"), 0, new ModelResourceLocation("rwslave:slave_whistle", "inventory"));
    }
    @SubscribeEvent public void stitched(TextureStitchEvent.Post e) { for (Ghost g : ghosts.values()) { g.clear(); } GuiWhistle.forget(); }

    private static void take(NBTTagCompound c) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) { return; }
        look(mc.world);
        if (c.getString("Do").equals("plan")) {
            Plan p = Plan.read(c.getCompoundTag("Plan"));
            Ghost old = ghosts.put(p.id, new Ghost(p, false));
            if (old != null) { old.clear(); }
            return;
        }
        if (!c.getString("Do").equals("state")) { return; }
        state = c;
        shown = mc.world.getTotalWorldTime() + c.getInteger("Show");
        Set<Integer> live = new HashSet<Integer>();
        for (NBTBase t : c.getTagList("Plans", 10)) { NBTTagCompound p = (NBTTagCompound) t; if (!p.getString("State").equals("DONE")) { live.add(p.getInteger("Id")); } }
        for (Iterator<Map.Entry<Integer, Ghost>> i = ghosts.entrySet().iterator(); i.hasNext(); ) { Map.Entry<Integer, Ghost> g = i.next(); if (!live.contains(g.getKey())) { g.getValue().clear(); i.remove(); } }
        if (c.getBoolean("Open") && mc.currentScreen == null) { mc.displayGuiScreen(new GuiWhistle()); }
    }

    private static void look(World w) {
        if (world == w) { return; }
        world = w;
        for (Ghost g : ghosts.values()) { g.clear(); }
        ghosts.clear();
        state = new NBTTagCompound();
        shown = 0;
    }

    static NBTTagCompound plan(int id) { for (NBTBase t : state.getTagList("Plans", 10)) { if (((NBTTagCompound) t).getInteger("Id") == id) { return (NBTTagCompound) t; } } return null; }

    @SubscribeEvent public void ghosts(RenderWorldLastEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity cam = mc.getRenderViewEntity();
        if (mc.world == null || mc.player == null || cam == null) { return; }
        look(mc.world);
        if (ghosts.isEmpty() || !shows(mc)) { return; }
        float t = e.getPartialTicks();
        double x = cam.lastTickPosX + (cam.posX - cam.lastTickPosX) * t, y = cam.lastTickPosY + (cam.posY - cam.lastTickPosY) * t, z = cam.lastTickPosZ + (cam.posZ - cam.lastTickPosZ) * t;
        Frustum eye = new Frustum(ClippingHelperImpl.getInstance());
        eye.setPosition(x, y, z);
        mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        mc.entityRenderer.disableLightmap();
        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.enableCull();
        GlStateManager.enableAlpha();
        GlStateManager.enablePolygonOffset();
        GlStateManager.doPolygonOffset(-1, -2);
        long stop = System.nanoTime() + 4000000L, now = mc.world.getTotalWorldTime();
        // A faint glow of what woods and hills hide; then only the depth, so that of every house just the outside shows; then that, pale.
        for (int pass = 0; pass < 4; pass++) {
            if (pass == 0) {
                GlStateManager.disableTexture2D();
                GlStateManager.depthMask(false);
                GlStateManager.depthFunc(GL11.GL_GREATER);
                GlStateManager.enableBlend();
                GL11.glBlendFunc(GL11.GL_CONSTANT_COLOR, GL11.GL_ONE);
                GL14.glBlendColor(0.022F, 0.034F, 0.042F, 1);
            } else if (pass == 1) {
                GlStateManager.enableTexture2D();
                GlStateManager.depthMask(true);
                GlStateManager.disableBlend();
                GlStateManager.colorMask(false, false, false, false);
                GlStateManager.depthFunc(GL11.GL_LEQUAL);
            } else if (pass == 3) {
                GlStateManager.disableTexture2D();
                GL11.glBlendFunc(GL11.GL_CONSTANT_COLOR, GL11.GL_ONE);
                GL14.glBlendColor(0.13F, 0.18F, 0.22F, 1);
            } else {
                GlStateManager.colorMask(true, true, true, true);
                GlStateManager.depthFunc(GL11.GL_EQUAL);
                GlStateManager.enableBlend();
                GL11.glBlendFunc(GL11.GL_CONSTANT_ALPHA, GL11.GL_ONE_MINUS_CONSTANT_ALPHA);
            }
            for (Ghost g : ghosts.values()) {
                if (g.plan.dim != mc.world.provider.getDimension()) { continue; }
                if (pass == 0 && g.plan.state != Plan.State.DRAFT) { continue; }
                if (pass == 2) { GL14.glBlendColor(1, 1, 1, 0.52F); }
                for (int i = 0; i < g.plan.lots.size(); i++) {
                    Plan.Lot l = g.plan.lots.get(i);
                    if (away(l, x, z) > (pass == 0 ? 72 : FAR) || !eye.isBoundingBoxInFrustum(new AxisAlignedBB(l.x0, l.y0, l.z0, l.x1 + 1, l.y1 + 1, l.z1 + 1))) { continue; }
                    if (pass == 1 && System.nanoTime() < stop) { g.refresh(mc.world, i, now); }
                    GlStateManager.pushMatrix();
                    GlStateManager.translate(l.x0 - x, l.y0 - y, l.z0 - z);
                    g.draw(i);
                    GlStateManager.popMatrix();
                }
            }
        }
        GL14.glBlendColor(0, 0, 0, 0);
        GlStateManager.enableTexture2D();
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.doPolygonOffset(0, 0);
        GlStateManager.disablePolygonOffset();
        GlStateManager.resetColor();
        GlStateManager.color(1, 1, 1, 1);
        names(mc, cam, x, y, z, t);
        GlStateManager.disableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1, 1, 1, 1);
    }

    private static double away(Plan.Lot l, double x, double z) { double a = Math.max(0, Math.max(l.x0 - x, x - l.x1)), b = Math.max(0, Math.max(l.z0 - z, z - l.z1)); return Math.sqrt(a * a + b * b); }

    /** Names of the houses close by, and a frame around the plan that is chosen in the menu. */
    private static void names(Minecraft mc, Entity cam, double x, double y, double z, float t) {
        float yaw = cam.prevRotationYaw + (cam.rotationYaw - cam.prevRotationYaw) * t, pitch = cam.prevRotationPitch + (cam.rotationPitch - cam.prevRotationPitch) * t;
        for (Ghost g : ghosts.values()) {
            if (g.plan.dim != mc.world.provider.getDimension()) { continue; }
            if (g.plan.id == chosen) {
                GlStateManager.disableTexture2D();
                GlStateManager.depthMask(false);
                GlStateManager.enableBlend();
                RenderGlobal.drawSelectionBoundingBox(new AxisAlignedBB(g.plan.x0, g.plan.y0, g.plan.z0, g.plan.x1 + 1, g.plan.y1 + 1, g.plan.z1 + 1).offset(-x, -y, -z), 0.49F, 0.89F, 0.8F, 0.7F);
                GlStateManager.depthMask(true);
                GlStateManager.enableTexture2D();
            }
            for (int i = 0; i < g.plan.lots.size(); i++) {
                Plan.Lot l = g.plan.lots.get(i);
                if (l.to - l.from < 60 || g.left(i) == 0 || away(l, x, z) > 28) { continue; }
                int made = 100 - 100 * g.left(i) / Math.max(1, l.to - l.from);
                String s = l.name + (g.plan.state == Plan.State.BUILD && made > 0 ? "  " + made + " %" : "");
                GlStateManager.pushMatrix();
                GlStateManager.translate((float) ((l.x0 + l.x1 + 1) * 0.5 - x), (float) (l.y1 + 2 - y), (float) ((l.z0 + l.z1 + 1) * 0.5 - z));
                GlStateManager.scale(2.2F, 2.2F, 2.2F);
                EntityRenderer.drawNameplate(mc.fontRenderer, s, 0, 0, 0, 0, yaw, pitch, mc.gameSettings.thirdPersonView == 2, false);
                GlStateManager.popMatrix();
            }
        }
    }

    @SubscribeEvent public void hud(RenderGameOverlayEvent.Post e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (e.getType() != RenderGameOverlayEvent.ElementType.ALL || mc.currentScreen != null || mc.gameSettings.showDebugInfo || !WhistleItem.held(mc.player) || !state.hasKey("Do")) { return; }
        int y = e.getResolution().getScaledHeight() * 35 / 100; // below the minimaps, which sit in the corner
        String who = state.getTagList("Slaves", 10).tagCount() + Slaves.t(" sužnjev · ", " slaves · ") + state.getInteger("Chests") + Slaves.t(" skrinj", " chests");
        mc.fontRenderer.drawStringWithShadow(who, 8, y, 0xffdb91);
        for (NBTBase b : state.getTagList("Plans", 10)) {
            NBTTagCompound p = (NBTTagCompound) b;
            if (p.getString("State").equals("DONE") || y > 80) { continue; }
            mc.fontRenderer.drawStringWithShadow(p.getString("Name") + "  " + GuiWhistle.how(p), 8, y += 12, 0xffffff);
        }
        if (!state.getString("Trouble").isEmpty()) { mc.fontRenderer.drawStringWithShadow(state.getString("Trouble"), 8, y += 12, 0xff8880); }
        mc.fontRenderer.drawStringWithShadow(Slaves.t("Desni klik · meni    Shift + klik v tla · rudnik tukaj", "Right-click · menu    Shift + click the ground · mine here"), 8, y + 12, 0x9fb4bb);
    }
}
