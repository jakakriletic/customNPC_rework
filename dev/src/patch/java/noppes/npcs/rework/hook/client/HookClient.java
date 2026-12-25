package noppes.npcs.rework.hook.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.FOVUpdateEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import noppes.npcs.rework.hook.EntityHook;
import noppes.npcs.rework.hook.HookItem;
import noppes.npcs.rework.hook.Hooks;

/** The player's side: keys, crosshair, wind in the ears and the wider view at speed. */
@SideOnly(Side.CLIENT)
public final class HookClient implements Hooks.Keys {
    private final Minecraft mc = Minecraft.getMinecraft();
    private boolean reach, wasReach;
    private float wide, wideWas;
    private Wind wind;

    public static void install() {
        HookClient c = new HookClient();
        Hooks.keys = c;
        MinecraftForge.EVENT_BUS.register(c);
        RenderingRegistry.registerEntityRenderingHandler(EntityHook.class, HookRender::new);
    }

    @Override public boolean mine(EntityLivingBase e) { return e == mc.player; }
    @Override public boolean jump() { return mc.currentScreen == null && mc.gameSettings.keyBindJump.isKeyDown(); }
    @Override public boolean sneak() { return mc.currentScreen == null && mc.gameSettings.keyBindSneak.isKeyDown(); }

    /** Whether this is what he sees in his own hands. */
    @Override public boolean before(ItemStack s) { return mc.player != null && mc.gameSettings.thirdPersonView == 0 && (s == mc.player.getHeldItemMainhand() || s == mc.player.getHeldItemOffhand() || s == mc.player.getActiveItemStack()); }

    @SubscribeEvent public void model(ModelRegistryEvent e) { if (HookItem.item != null) { ModelLoader.setCustomModelResourceLocation(HookItem.item, 0, new ModelResourceLocation("rwhook:grappling_hook", "inventory")); } }

    private static boolean holding(EntityPlayerSP p) { return HookItem.is(p.getHeldItemMainhand()) || HookItem.is(p.getHeldItemOffhand()); }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent ev) {
        EntityPlayerSP p = mc.player;
        if (ev.phase != TickEvent.Phase.END || p == null || mc.isGamePaused()) { return; }
        wideWas = wide;
        if (!holding(p)) { reach = false; wide *= 0.8F; return; }
        if (p.ticksExisted % 2 == 0) {
            Vec3d a = p.getPositionEyes(1), b = a.add(p.getLookVec().scale(EntityHook.RANGE - 1));
            RayTraceResult r = mc.world.rayTraceBlocks(a, b, false, true, false);
            reach = r != null && r.typeOfHit == RayTraceResult.Type.BLOCK;
        }
        EntityHook h = Hooks.of(p);
        boolean on = Hooks.rides(p);
        double v = Math.sqrt(p.motionX * p.motionX + p.motionY * p.motionY + p.motionZ * p.motionZ);
        wide += ((on ? (float) Math.min(0.22, Math.max(0, v - 0.45) * 0.22) : 0) - wide) * 0.25F;
        if (!on) { return; }
        if (wind == null || wind.isDonePlaying()) { mc.getSoundHandler().playSound(wind = new Wind(p)); }
        if (h != null && h.holds() && p.isHandActive() && p.ticksExisted % 3 == 0 && v > 0.1) { p.playSound(SoundEvents.BLOCK_TRIPWIRE_CLICK_ON, 0.35F, (float) (0.9 + Math.min(1, v) * 0.9)); }
        if (v > 0.95 && mc.gameSettings.thirdPersonView == 0) {
            for (int i = p.ticksExisted % 2; i < 1; i++) {
                mc.world.spawnParticle(EnumParticleTypes.CLOUD, p.posX + (mc.world.rand.nextDouble() - 0.5) * 2 + p.motionX * 3, p.posY + mc.world.rand.nextDouble() * 2.2 + p.motionY * 3, p.posZ + (mc.world.rand.nextDouble() - 0.5) * 2 + p.motionZ * 3, -p.motionX * 0.1, -p.motionY * 0.1, -p.motionZ * 0.1);
            }
        }
    }

    @SubscribeEvent public void ropes(net.minecraftforge.client.event.RenderWorldLastEvent e) { java.util.Collection<EntityHook> l = Hooks.seen(); if (!l.isEmpty()) { HookRender.ropes(l, e.getPartialTicks()); } }

    @SubscribeEvent public void fov(FOVUpdateEvent e) { if (e.getEntity() == mc.player && wide > 0.002F) { e.setNewfov(e.getNewfov() + wideWas + (wide - wideWas) * mc.getRenderPartialTicks()); } }

    /** Four small marks round the crosshair while something is within the rope's reach. */
    @SubscribeEvent public void overlay(RenderGameOverlayEvent.Post e) {
        if (e.getType() != RenderGameOverlayEvent.ElementType.CROSSHAIRS || mc.player == null || !reach || !holding(mc.player) || mc.gameSettings.thirdPersonView > 1) { return; }
        int x = e.getResolution().getScaledWidth() / 2, y = e.getResolution().getScaledHeight() / 2, c = Hooks.of(mc.player) != null ? 0xC0FFC850 : 0xC080FF90;
        for (int s = -1; s < 2; s += 2) {
            Gui.drawRect(x + s * 8, y - 2, x + s * 8 + 1, y + 2, c);
            Gui.drawRect(x - 2, y + s * 8, x + 2, y + s * 8 + 1, c);
        }
        net.minecraft.client.renderer.GlStateManager.color(1, 1, 1, 1);
        net.minecraft.client.renderer.GlStateManager.enableBlend();
    }

    private static final class Wind extends MovingSound {
        private final EntityPlayerSP p;
        Wind(EntityPlayerSP p) { super(SoundEvents.ITEM_ELYTRA_FLYING, SoundCategory.PLAYERS); this.p = p; repeat = true; repeatDelay = 0; volume = 0.01F; }
        @Override public void update() {
            double v = Math.sqrt(p.motionX * p.motionX + p.motionY * p.motionY + p.motionZ * p.motionZ);
            boolean on = !p.isDead && Hooks.rides(p);
            xPosF = (float) p.posX; yPosF = (float) p.posY; zPosF = (float) p.posZ;
            float want = on ? (float) Math.min(0.7, v * 0.5) : 0;
            volume += (want - volume) * 0.2F;
            pitch = (float) (0.8 + Math.min(1.2, v) * 0.5);
            if (!on && volume < 0.02F) { donePlaying = true; }
        }
    }
}
