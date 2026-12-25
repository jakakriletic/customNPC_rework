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
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import noppes.npcs.rework.hook.EntityHook;
import noppes.npcs.rework.hook.Hooks;

/** M22.4, only with -Drework.hook.qa=&lt;folder&gt;: plays the keys written in keys.txt as a player would press them and writes his flight to flight.txt. */
public final class HookHarness {
    private static final String FOLDER = System.getProperty("rework.hook.qa", "");
    private final Deque<String> todo = new ArrayDeque<String>();
    private int wait, log, shots;
    private PrintStream out;

    public static void install() { if (!FOLDER.isEmpty()) { MinecraftForge.EVENT_BUS.register(new HookHarness()); } }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent ev) throws IOException {
        Minecraft mc = Minecraft.getMinecraft();
        if (ev.phase != TickEvent.Phase.START || mc.player == null) { return; }
        mc.gameSettings.pauseOnLostFocus = false;
        if (mc.currentScreen != null) { mc.displayGuiScreen(null); }
        if (mc.isGamePaused()) { return; }
        if (mc.player.getHealth() <= 0) { mc.player.respawnPlayer(); return; }
        File f = new File(FOLDER, "keys.txt");
        if (todo.isEmpty() && mc.player.ticksExisted % 10 == 0 && f.isFile()) {
            todo.addAll(Files.readAllLines(f.toPath(), StandardCharsets.UTF_8));
            f.delete();
            if (out == null) { out = new PrintStream(new FileOutputStream(new File(FOLDER, "flight.txt")), true, "UTF-8"); }
        }
        if (log > 0) {
            log--;
            EntityHook h = Hooks.of(mc.player);
            if (log % 2 == 0) { out.println(String.format(java.util.Locale.ROOT, "%5d  %7.2f %6.2f %7.2f  v %5.2f %5.2f %5.2f %s %s", mc.player.ticksExisted, mc.player.posX, mc.player.posY, mc.player.posZ, mc.player.motionX, mc.player.motionY, mc.player.motionZ, mc.player.onGround ? "ground" : "air",
                    h == null ? "-" : "hook " + h.state() + " bends " + h.rope.bends.size() + String.format(java.util.Locale.ROOT, " len %.1f", h.rope.length))); }
        }
        if (wait > 0) { wait--; return; }
        while (!todo.isEmpty() && wait == 0) {
            String[] s = todo.poll().trim().split(" ", 2);
            String a = s.length > 1 ? s[1] : "";
            switch (s[0]) {
                case "wait": wait = Integer.parseInt(a); break;
                case "log": log = Integer.parseInt(a); break;
                case "say": out.println("== " + a); break;
                case "cmd": mc.player.sendChatMessage("/" + a); break;
                case "look": { String[] v = a.split(" "); mc.player.rotationYaw = mc.player.prevRotationYaw = Float.parseFloat(v[0]); mc.player.rotationPitch = mc.player.prevRotationPitch = Float.parseFloat(v[1]); break; }
                case "aim": { net.minecraft.entity.Entity b = null; for (net.minecraft.entity.Entity x : mc.world.loadedEntityList) { if (x instanceof net.minecraft.entity.EntityLivingBase && x != mc.player && x.isEntityAlive() && (b == null || mc.player.getDistanceSq(x) < mc.player.getDistanceSq(b))) { b = x; } }
                    if (b != null) { double x = b.posX - mc.player.posX, y = b.posY + 1.1 - mc.player.posY - mc.player.getEyeHeight(), z = b.posZ - mc.player.posZ; mc.player.rotationYaw = (float) Math.toDegrees(Math.atan2(z, x)) - 90; mc.player.rotationPitch = (float) -Math.toDegrees(Math.atan2(y, Math.sqrt(x * x + z * z))); out.println("riding " + b.isRiding() + " me " + mc.player.getPositionVector()); out.println(String.format(java.util.Locale.ROOT, "aim %s at %.1f blocks, %.1f %.1f %.1f", b.getName(), Math.sqrt(x * x + y * y + z * z), b.posX, b.posY, b.posZ)); } break; }
                case "view": mc.gameSettings.thirdPersonView = Integer.parseInt(a); break;
                case "use": press(mc.gameSettings.keyBindUseItem, a); break;
                case "jump": press(mc.gameSettings.keyBindJump, a); break;
                case "sneak": press(mc.gameSettings.keyBindSneak, a); break;
                case "ahead": press(mc.gameSettings.keyBindForward, a); break;
                case "shot": mc.ingameGUI.getChatGUI().clearChatMessages(true); net.minecraft.util.ScreenShotHelper.saveScreenshot(mc.mcDataDir, "hook-" + (a.isEmpty() ? "" + shots++ : a) + ".png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer()); break;
                default:
            }
        }
    }

    private static void press(KeyBinding k, String a) { boolean on = a.equals("on"); KeyBinding.setKeyBindState(k.getKeyCode(), on); if (on) { KeyBinding.onTick(k.getKeyCode()); } }
}
