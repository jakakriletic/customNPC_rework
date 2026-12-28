package noppes.npcs.rework.diag;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.Deque;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import noppes.npcs.rework.guns.client.GunClient;

/** M24, only with -Drework.guns.qa=&lt;folder&gt;: a player who does what keys.txt says and writes what the gun did to guns.txt. */
public final class GunHarness {
    private static final String FOLDER = System.getProperty("rework.guns.qa", "");
    private final Deque<String> todo = new ArrayDeque<String>();
    private int wait;
    private boolean opened;
    private PrintStream out;
    /** A picture is taken at the end of a frame, after so many seconds. */
    private double shotAt = -1;
    private String shot;

    public static void install() { if (!FOLDER.isEmpty()) { MinecraftForge.EVENT_BUS.register(new GunHarness()); } }

    /** The mouse for screens, without moving the real one: x and y from the middle of the screen. */
    private int[] mouse;
    private boolean inside;
    @SubscribeEvent public void screen(net.minecraftforge.client.event.GuiScreenEvent.DrawScreenEvent.Pre e) {
        if (mouse == null || inside) { return; }
        int x = e.getGui().width / 2 + mouse[0], y = e.getGui().height / 2 + mouse[1];
        e.setCanceled(true); inside = true;
        try { e.getGui().drawScreen(x, y, e.getRenderPartialTicks()); MinecraftForge.EVENT_BUS.post(new net.minecraftforge.client.event.GuiScreenEvent.DrawScreenEvent.Post(e.getGui(), x, y, e.getRenderPartialTicks())); } finally { inside = false; }
    }

    /** The camera goes round the player: degrees, height, and how much farther away. Only with view 1. */
    private float[] orbit;
    @SubscribeEvent public void camera(net.minecraftforge.client.event.EntityViewRenderEvent.CameraSetup e) {
        if (orbit == null || Minecraft.getMinecraft().gameSettings.thirdPersonView != 1) { return; }
        net.minecraft.client.renderer.GlStateManager.translate(0, 0, -orbit[2]);
        e.setYaw(e.getYaw() + orbit[0]); e.setPitch(orbit[1]);
    }

    @SubscribeEvent public void frame(TickEvent.RenderTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END || shot == null || System.nanoTime() * 1e-9 < shotAt) { return; }
        Minecraft mc = Minecraft.getMinecraft();
        mc.ingameGUI.getChatGUI().clearChatMessages(true);
        net.minecraft.util.ScreenShotHelper.saveScreenshot(mc.mcDataDir, "gun-" + shot + ".png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        out.println("shot " + shot + "  " + GunClient.get().state());
        shot = null;
    }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent ev) throws IOException {
        Minecraft mc = Minecraft.getMinecraft();
        if (ev.phase != TickEvent.Phase.START) { return; }
        if (mc.currentScreen instanceof net.minecraft.client.gui.GuiMainMenu && Boolean.getBoolean("rework.guns.world") && !opened) {
            opened = true;
            net.minecraft.world.WorldSettings w = new net.minecraft.world.WorldSettings(5, net.minecraft.world.GameType.CREATIVE, false, false, net.minecraft.world.WorldType.FLAT);
            mc.launchIntegratedServer("gunqa" + System.currentTimeMillis() / 1000, "gunqa", w.enableCommands());
        }
        if (mc.player == null) { return; }
        mc.gameSettings.pauseOnLostFocus = false;
        if (mc.currentScreen != null && !(mc.currentScreen instanceof net.minecraft.client.gui.inventory.GuiContainer) && !(mc.currentScreen instanceof noppes.npcs.rework.staffs.client.GuiWizard)) { mc.displayGuiScreen(null); }
        if (mc.isGamePaused()) { return; }
        if (mc.player.getHealth() <= 0) { mc.player.respawnPlayer(); return; }
        if (out == null) { out = new PrintStream(new FileOutputStream(new File(FOLDER, "guns.txt")), true, "UTF-8"); }
        File f = new File(FOLDER, "keys.txt");
        if (todo.isEmpty() && mc.player.ticksExisted % 10 == 0 && f.isFile()) { todo.addAll(Files.readAllLines(f.toPath(), StandardCharsets.UTF_8)); f.delete(); }
        if (wait > 0) { wait--; return; }
        while (!todo.isEmpty() && wait == 0 && shot == null) {
            String[] s = todo.poll().trim().split(" ", 2);
            String a = s.length > 1 ? s[1] : "";
            switch (s[0]) {
                case "wait": wait = Integer.parseInt(a); break;
                case "say": out.println("== " + a); break;
                case "cmd": mc.player.sendChatMessage("/" + a); break;
                case "quit": mc.shutdown(); return;
                case "staff": out.println(noppes.npcs.rework.staffs.client.StaffClient.state()); break;
                case "wizard": out.println(noppes.npcs.rework.staffs.client.StaffClient.test(a)); break;
                case "mouse": { String[] v = a.split(" "); mouse = a.equals("off") ? null : new int[] {Integer.parseInt(v[0]), Integer.parseInt(v[1])}; break; }
                case "close": mc.player.closeScreen(); break;
                case "back": press(mc.gameSettings.keyBindBack, a); break;
                case "gui": mc.gameSettings.hideGUI = a.equals("off"); break;
                case "state": out.println(GunClient.get().state() + "  health " + mc.player.getHealth()); break;
                case "near": for (Entity e : mc.world.loadedEntityList) { if (e instanceof EntityLivingBase && e != mc.player && e.getDistance(mc.player) < 80) { out.println("  " + e.getName() + " " + ((EntityLivingBase) e).getHealth() + "/" + ((EntityLivingBase) e).getMaxHealth() + " at " + Math.round(e.getDistance(mc.player))); } } break;
                case "look": { String[] v = a.split(" "); mc.player.rotationYaw = mc.player.prevRotationYaw = Float.parseFloat(v[0]); mc.player.rotationPitch = mc.player.prevRotationPitch = Float.parseFloat(v[1]); break; }
                case "aim": aim(mc, a); break;
                case "tip": for (String line : mc.player.getHeldItemMainhand().getTooltip(mc.player, net.minecraft.client.util.ITooltipFlag.TooltipFlags.NORMAL)) { out.println("  | " + net.minecraft.util.text.TextFormatting.getTextWithoutFormattingCodes(line)); } break;
                case "orbit": { String[] v = a.split(" "); orbit = a.equals("off") ? null : new float[] {Float.parseFloat(v[0]), Float.parseFloat(v[1]), Float.parseFloat(v[2])}; break; }
                case "slot": mc.player.inventory.currentItem = Integer.parseInt(a); break;
                case "view": mc.gameSettings.thirdPersonView = Integer.parseInt(a); break;
                case "fire": press(mc.gameSettings.keyBindAttack, a); break;
                case "use": press(mc.gameSettings.keyBindUseItem, a); break;
                case "jump": press(mc.gameSettings.keyBindJump, a); break;
                case "sneak": press(mc.gameSettings.keyBindSneak, a); break;
                case "ahead": press(mc.gameSettings.keyBindForward, a); break;
                case "left": press(mc.gameSettings.keyBindLeft, a); break;
                case "sprint": mc.player.setSprinting(a.equals("on")); break;
                case "reload": GunClient.get().pressReload(); break;
                case "inventory": if (a.equals("off")) { mc.player.closeScreen(); } else if (a.equals("own")) { mc.displayGuiScreen(new net.minecraft.client.gui.inventory.GuiInventory(mc.player)); } else { mc.displayGuiScreen(new net.minecraft.client.gui.inventory.GuiContainerCreative(mc.player)); } break;
                case "tab": try { net.minecraftforge.fml.relauncher.ReflectionHelper.findMethod(net.minecraft.client.gui.inventory.GuiContainerCreative.class, "setCurrentCreativeTab", "func_147050_b", net.minecraft.creativetab.CreativeTabs.class).invoke(mc.currentScreen, noppes.npcs.rework.guns.GunItems.gun("ak47").getCreativeTab()); } catch (ReflectiveOperationException e) { out.println(e); } break;
                case "shot": { String[] v = a.split(" "); shot = v[0]; shotAt = System.nanoTime() * 1e-9 + (v.length > 1 ? Double.parseDouble(v[1]) : 0); break; }
                default:
            }
        }
    }

    private static void aim(Minecraft mc, String name) {
        Entity b = null;
        for (Entity x : mc.world.loadedEntityList) { if (x instanceof EntityLivingBase && x != mc.player && x.isEntityAlive() && (name.isEmpty() || x.getName().contains(name)) && (b == null || mc.player.getDistanceSq(x) < mc.player.getDistanceSq(b))) { b = x; } }
        if (b == null) { return; }
        double x = b.posX - mc.player.posX, y = b.posY + b.height * 0.55 - mc.player.posY - mc.player.getEyeHeight(), z = b.posZ - mc.player.posZ;
        mc.player.rotationYaw = mc.player.prevRotationYaw = (float) Math.toDegrees(Math.atan2(z, x)) - 90; mc.player.rotationPitch = mc.player.prevRotationPitch = (float) -Math.toDegrees(Math.atan2(y, Math.sqrt(x * x + z * z)));
    }
    private static void press(KeyBinding k, String a) { boolean on = a.equals("on"); KeyBinding.setKeyBindState(k.getKeyCode(), on); if (on) { KeyBinding.onTick(k.getKeyCode()); } }
}
