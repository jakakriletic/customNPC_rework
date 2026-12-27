package noppes.npcs.rework.diag;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Plays the script -Drework.slaves=<file> in a new world of the seed -Drework.slaves.seed: commands, clicks in the menu, pictures. Off without it. */
public final class SlaveHarness {
    private static final String FILE = System.getProperty("rework.slaves", "");
    private final ArrayDeque<String> todo = new ArrayDeque<String>();
    private int wait, turned;
    private boolean opened;
    private String shot, until, film;
    /** Somebody the camera goes with: his name, how far, from which side (degrees from behind), how high; pictures of him every so many ticks. */
    private String near;
    private double far, side, high;
    private int every, left, films;
    private PrintStream out;

    public static void install() { if (!FILE.isEmpty()) { MinecraftForge.EVENT_BUS.register(new SlaveHarness()); } }

    private void say(String s) { try { if (out == null) { out = new PrintStream(new FileOutputStream(FILE + ".out"), true, "UTF-8"); } } catch (IOException e) { throw new IllegalStateException(e); } out.println(s); }

    @SubscribeEvent public void chat(ClientChatReceivedEvent e) { String s = e.getMessage().getUnformattedText(); say("chat " + s); if (until != null && s.contains(until)) { until = null; wait = 0; } }

    @SubscribeEvent public void frame(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.END || shot == null || --turned > 0) { return; }
        Minecraft mc = Minecraft.getMinecraft();
        mc.ingameGUI.getChatGUI().clearChatMessages(true);
        net.minecraft.util.ScreenShotHelper.saveScreenshot(mc.mcDataDir, "slaves-" + shot + ".png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        say("shot " + shot + " fps " + Minecraft.getDebugFPS() + " at " + (int) mc.player.posX + " " + (int) mc.player.posY + " " + (int) mc.player.posZ);
        shot = null;
    }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e) throws Exception {
        Minecraft mc = Minecraft.getMinecraft();
        if (e.phase != TickEvent.Phase.START) { return; }
        if (mc.currentScreen instanceof GuiMainMenu && !opened && !System.getProperty("rework.slaves.world", "").equals("server")) {
            opened = true;
            mc.gameSettings.pauseOnLostFocus = false;
            todo.addAll(Files.readAllLines(new File(FILE).toPath(), StandardCharsets.UTF_8));
            WorldSettings w = new WorldSettings(System.getProperty("rework.slaves.seed", "rework26").hashCode(), GameType.CREATIVE, true, false, WorldType.DEFAULT);
            String old = System.getProperty("rework.slaves.world");
            if (old != null) { mc.launchIntegratedServer(old, "slaves", null); } else mc.launchIntegratedServer("slaves" + System.currentTimeMillis() / 1000, "slaves", w.enableCommands());
        }
        // Started with --server: he joins somebody else's world and plays the script there.
        if (!opened && mc.player != null && System.getProperty("rework.slaves.world", "").equals("server")) { opened = true; mc.gameSettings.pauseOnLostFocus = false; todo.addAll(Files.readAllLines(new File(FILE).toPath(), StandardCharsets.UTF_8)); }
        if (mc.player == null || shot != null) { return; }
        if (near != null) { with(mc); }
        if (wait > 0 && until != null && new File(FILE + ".go").delete()) { wait = 0; until = null; }
        if (wait > 0) { wait--; return; }
        if (until != null) { say("not seen: " + until); until = null; }
        // More lines while it runs: put them into <file>.more.
        File more = new File(FILE + ".more");
        if (mc.player.ticksExisted % 20 == 0 && more.isFile()) { todo.addAll(Files.readAllLines(more.toPath(), StandardCharsets.UTF_8)); more.delete(); }
        while (!todo.isEmpty() && wait == 0 && shot == null) {
            String[] s = todo.poll().trim().split(" ", 2);
            String a = s.length > 1 ? s[1] : "";
            String[] v = a.split(" ");
            switch (s[0]) {
                case "wait": wait = Integer.parseInt(a); break;
                case "until": wait = Integer.parseInt(v[0]); until = a.substring(v[0].length() + 1); break;
                case "cmd": mc.player.sendChatMessage("/" + a); break;
                case "voice": say(noppes.npcs.rework.soul.client.VoiceClient.state()); break;
                case "chatlog": { java.util.List<?> l = net.minecraftforge.fml.common.ObfuscationReflectionHelper.getPrivateValue(net.minecraft.client.gui.GuiNewChat.class, mc.ingameGUI.getChatGUI(), "field_146252_h", "chatLines"); say("chatlog " + l.size()); for (int i = Math.min(l.size(), 6) - 1; i >= 0; i--) { say("  | " + ((net.minecraft.client.gui.ChatLine) l.get(i)).getChatComponent().getUnformattedText()); } mc.ingameGUI.getChatGUI().clearChatMessages(true); break; }
                case "chat": mc.player.sendChatMessage(a); break;
                case "hold": KeyBinding.setKeyBindState(org.lwjgl.input.Keyboard.getKeyIndex(v[0]), v[1].equals("on")); if (v[1].equals("on")) { KeyBinding.onTick(org.lwjgl.input.Keyboard.getKeyIndex(v[0])); } break;
                case "face": {
                    net.minecraft.entity.Entity best = null;
                    for (net.minecraft.entity.Entity o : mc.world.loadedEntityList) { if (o != mc.player && o.getName().equals(a) && (best == null || o.getDistanceSq(mc.player) < best.getDistanceSq(mc.player))) { best = o; } }
                    if (best == null) { say("nobody called " + a); break; }
                    double dx = best.posX - mc.player.posX, dz = best.posZ - mc.player.posZ, dy = best.posY + best.getEyeHeight() - mc.player.posY - mc.player.getEyeHeight();
                    mc.player.rotationYaw = (float) Math.toDegrees(Math.atan2(-dx, dz)); mc.player.rotationPitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
                    break;
                }
                case "with": near = v.length < 4 ? null : v[0].replace('_', ' '); if (near != null) { far = Double.parseDouble(v[1]); side = Double.parseDouble(v[2]); high = Double.parseDouble(v[3]); } break;
                case "film": film = v[0]; every = Integer.parseInt(v[1]); left = Integer.parseInt(v[2]); films = 0; break;
                case "option":
                    if (v[0].equals("size")) { org.lwjgl.opengl.Display.setDisplayMode(new org.lwjgl.opengl.DisplayMode(Integer.parseInt(v[1]), Integer.parseInt(v[2]))); mc.resize(Integer.parseInt(v[1]), Integer.parseInt(v[2])); }
                    if (v[0].equals("distance")) { mc.gameSettings.renderDistanceChunks = Integer.parseInt(v[1]); } else if (v[0].equals("gui")) { mc.gameSettings.hideGUI = v[1].equals("off"); } else if (v[0].equals("scale")) { mc.gameSettings.guiScale = Integer.parseInt(v[1]); mc.resize(mc.displayWidth, mc.displayHeight); }
                    break;
                case "swing": mc.player.swingArm(net.minecraft.util.EnumHand.MAIN_HAND); break;
                case "fly": mc.player.capabilities.isFlying = true; mc.player.sendPlayerAbilities(); break;
                case "slot": mc.player.inventory.currentItem = Integer.parseInt(a); break;
                case "use": KeyBinding.onTick(mc.gameSettings.keyBindUseItem.getKeyCode()); break;
                case "key": KeyBinding.onTick(org.lwjgl.input.Keyboard.getKeyIndex(a)); break;
                case "close": mc.displayGuiScreen(null); break;
                case "click": case "type":
                    if (mc.currentScreen == null) { say("no screen for " + a); break; }
                    GuiScreen g = mc.currentScreen;
                    if (s[0].equals("click")) {
                        // Shares of the screen in thousandths, so that the script fits any size of the window.
                        int x = mc.currentScreen.width * Integer.parseInt(v[0]) / 1000, y = mc.currentScreen.height * Integer.parseInt(v[1]) / 1000;
                        g.drawScreen(x, y, 0); // some buttons ask whether the mouse was over them in the last picture
                        call(g, "mouseClicked", "func_73864_a", new Class<?>[] {int.class, int.class, int.class}, x, y, 0);
                        if (mc.currentScreen == g) { call(g, "mouseReleased", "func_146286_b", new Class<?>[] {int.class, int.class, int.class}, x, y, 0); }
                    } else { for (char c : a.toCharArray()) { call(g, "keyTyped", "func_73869_a", new Class<?>[] {char.class, int.class}, c, 0); } }
                    break;
                case "press": if (mc.currentScreen != null) { for (String key : v) { call(mc.currentScreen, "keyTyped", "func_73869_a", new Class<?>[] {char.class, int.class}, ' ', org.lwjgl.input.Keyboard.getKeyIndex(key)); } } break;
                case "drag": { // button x y x y: pressed, drawn over the screen and let go
                    GuiScreen d = mc.currentScreen;
                    if (d == null) { say("no screen for a drag"); break; }
                    int b = Integer.parseInt(v[0]), x0 = d.width * Integer.parseInt(v[1]) / 1000, y0 = d.height * Integer.parseInt(v[2]) / 1000, x1 = d.width * Integer.parseInt(v[3]) / 1000, y1 = d.height * Integer.parseInt(v[4]) / 1000;
                    call(d, "mouseClicked", "func_73864_a", new Class<?>[] {int.class, int.class, int.class}, x0, y0, b);
                    for (int i = 1; i <= 8 && mc.currentScreen == d; i++) { call(d, "mouseClickMove", "func_146273_a", new Class<?>[] {int.class, int.class, int.class, long.class}, x0 + (x1 - x0) * i / 8, y0 + (y1 - y0) * i / 8, b, 50L * i); }
                    if (mc.currentScreen == d) { call(d, "mouseReleased", "func_146286_b", new Class<?>[] {int.class, int.class, int.class}, x1, y1, b); }
                    break;
                }
                case "shot": shot = a; turned = 4; break;
                case "say": say("== " + a); break;
                case "quit": mc.shutdown(); return;
                default: if (!s[0].isEmpty() && !s[0].startsWith("#")) { say("? " + s[0]); }
            }
        }
    }

    private void with(Minecraft mc) {
        net.minecraft.entity.Entity b = null;
        for (net.minecraft.entity.Entity o : mc.world.loadedEntityList) { if (o != mc.player && o.getName().equals(near) && !o.isDead) { b = o; } }
        if (b == null) { return; }
        double a = Math.toRadians(b.rotationYaw + side), x = b.posX + Math.sin(a) * far, z = b.posZ - Math.cos(a) * far, y = b.posY + high;
        mc.player.capabilities.isFlying = true;
        double k = mc.player.getDistance(x, y, z) > 40 ? 1 : .35;
        mc.player.setPosition(mc.player.posX + (x - mc.player.posX) * k, Math.max(mc.player.posY + (y - mc.player.posY) * k, mc.world.getHeight((int) Math.floor(mc.player.posX), (int) Math.floor(mc.player.posZ)) + 1), mc.player.posZ + (z - mc.player.posZ) * k);
        mc.player.motionX = mc.player.motionY = mc.player.motionZ = 0;
        double dx = b.posX - mc.player.posX, dz = b.posZ - mc.player.posZ, dy = b.posY + b.height * .6 - mc.player.posY - mc.player.getEyeHeight();
        mc.player.rotationYaw = (float) Math.toDegrees(Math.atan2(-dx, dz)); mc.player.rotationPitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        if (left > 0 && mc.player.ticksExisted % every == 0) { left--; shot = film + films++; turned = 1; }
    }

    /** The screen's own method, wherever in its family it is written. */
    private static void call(GuiScreen g, String name, String srg, Class<?>[] types, Object... args) throws Exception {
        for (Class<?> c = g.getClass(); c != null; c = c.getSuperclass()) {
            for (String n : new String[] {name, srg}) { try { java.lang.reflect.Method m = c.getDeclaredMethod(n, types); m.setAccessible(true); m.invoke(g, args); return; } catch (NoSuchMethodException next) { /* further up */ } }
        }
    }
}
