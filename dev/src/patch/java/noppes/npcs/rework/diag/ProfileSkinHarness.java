package noppes.npcs.rework.diag;

import com.google.gson.*;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.*;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.rework.far.FarCompat;
import noppes.npcs.rework.skin.ProfileSkinCache;
import org.apache.commons.codec.binary.Base64;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/** M12.5 functional proof of skinType 1 (player profile) NPC skins with
 * RwSkinProfileCache 0 (vanilla control) and 1, in one client. Uses the real
 * renderer, the real client NPC update path (readToNBT) and the real vanilla
 * session decode; skin images are pre-registered at skins/<hash>, so the
 * vanilla downloader finds them and no network is used. Timing is data only. */
public final class ProfileSkinHarness {
    private static final long SECOND = 1000000000L, WINDOW = 20 * SECOND;
    private static final int MISSES = 50;
    private final Properties job;
    private final File out;
    private final JsonArray checks = new JsonArray(), images = new JsonArray(), loadTimes = new JsonArray();
    private final JsonObject miss = new JsonObject();
    private final EntityCustomNpc[] npcs = new EntityCustomNpc[3];
    private String phase = "MENU", error = "";
    private int mode, glErrors;
    private long since = System.nanoTime(), t0, lastLoads, firstLoad, retryLoad;
    private boolean finished, updated;
    private double[][] firstMeans;
    private String[] firstLabels;
    private volatile boolean setupDone;
    private volatile String serverError;
    private ProfileSkinHarness(Properties p) { job = p; out = new File(p.getProperty("out")); }
    static boolean installIfRequested(String path) throws Exception {
        Properties p = new Properties();
        try (Reader r = new InputStreamReader(new FileInputStream(path), StandardCharsets.UTF_8)) { p.load(r); }
        if (!"1".equals(p.getProperty("profileSkin"))) { return false; }
        for (String k : new String[]{"out", "world"}) { if (!p.containsKey(k)) { throw new IllegalArgumentException(k); } }
        MinecraftForge.EVENT_BUS.register(new ProfileSkinHarness(p)); return true;
    }
    private void check(String key, boolean ok, String detail) {
        JsonObject c = new JsonObject(); c.addProperty("key", mode + "-" + key); c.addProperty("ok", ok); c.addProperty("detail", detail); checks.add(c);
        System.out.println("M125 CHECK " + mode + "-" + key + " ok=" + ok + " " + detail);
        if (!ok) { throw new IllegalStateException(key + ": " + detail); }
    }
    private void enter(String p) { phase = p; since = System.nanoTime(); System.out.println("M125 PHASE " + mode + " " + p); }
    private static UUID id(int mode, int n) { return UUID.fromString(String.format("0000a125-0000-4000-8000-%012d", mode * 10 + n)); }
    static String payload(UUID id, String name, String hash) {
        String json = "{\"timestamp\":0,\"profileId\":\"" + id.toString().replace("-", "") + "\",\"profileName\":\"" + name
            + "\",\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + hash + "\"}}}";
        return Base64.encodeBase64String(json.getBytes(StandardCharsets.UTF_8));
    }
    private static GameProfile profile(UUID id, String name, String hash) {
        GameProfile p = new GameProfile(id, name);
        if (hash != null) { p.getProperties().put("textures", new Property("textures", payload(id, name, hash))); }
        return p;
    }
    /** The client update path: EntityNPCInterface.readSpawn... -> display.readToNBT. */
    private static void apply(EntityCustomNpc n, GameProfile p) {
        NBTTagCompound c = n.display.writeToNBT(new NBTTagCompound());
        c.setByte("UsingSkinUrl", (byte)1);
        c.setTag("SkinUsername", NBTUtil.writeGameProfile(new NBTTagCompound(), p));
        n.display.readToNBT(c);
    }
    private static void skin(Minecraft mc, String hash, int rgb) {
        BufferedImage b = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 64; y++) { for (int x = 0; x < 64; x++) { b.setRGB(x, y, 0xFF000000 | rgb); } }
        mc.getTextureManager().loadTexture(new ResourceLocation("skins/" + hash), new DynamicTexture(b));
    }
    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e) {
        if (finished || e.phase != TickEvent.Phase.END) { return; }
        Minecraft mc = Minecraft.getMinecraft();
        try {
            if (serverError != null) { throw new IllegalStateException(serverError); }
            if (System.nanoTime() - since > 120 * SECOND) { throw new IllegalStateException("timeout " + phase); }
            if (phase.equals("MENU") && mc.currentScreen instanceof GuiMainMenu) {
                mc.gameSettings.pauseOnLostFocus = false; mc.gameSettings.enableVsync = false; mc.gameSettings.limitFramerate = 120;
                mc.gameSettings.renderDistanceChunks = 10; mc.gameSettings.fovSetting = 70; mc.gameSettings.viewBobbing = false;
                mc.gameSettings.hideGUI = true; mc.gameSettings.thirdPersonView = 0; mc.resize(1280, 720);
                CustomNpcs.RwSkinProfileCache = 0; CustomNpcs.RwSkinPipeline = 0; CustomNpcs.RwFarView = 0; CustomNpcs.RwNpcInstancing = 0; CustomNpcs.RwLodStart = 0;
                setupDone = false; enter("JOIN");
                mc.launchIntegratedServer(job.getProperty("world"), job.getProperty("world"),
                    new WorldSettings(HarnessJob.seedOf("customnpc-rework"), GameType.CREATIVE, false, false, WorldType.FLAT).enableCommands());
            } else if (phase.equals("JOIN") && mc.world != null && mc.player != null && mc.currentScreen == null) {
                mc.getIntegratedServer().addScheduledTask(() -> {
                    try {
                        for (String c : new String[]{"gamerule doMobSpawning false", "gamerule doDaylightCycle false", "weather clear 100000", "time set 6000",
                            "tp " + mc.player.getName() + " 0.0 70.0 -12.0 0 0"}) {
                            if (mc.getIntegratedServer().getCommandManager().executeCommand(mc.getIntegratedServer(), c) < 1) { throw new IllegalStateException(c); }
                        }
                        net.minecraft.entity.player.EntityPlayerMP p = mc.getIntegratedServer().getPlayerList().getPlayerByUsername(mc.player.getName());
                        p.capabilities.isFlying = true; p.sendPlayerAbilities(); setupDone = true;
                    } catch (Exception x) { serverError = x.toString(); }
                }); enter("SCENE");
            } else if (phase.equals("SCENE") && setupDone && mc.player.capabilities.isFlying
                && Math.abs(mc.player.posX) < .01 && Math.abs(mc.player.posY - 70) < .01 && Math.abs(mc.player.posZ + 12) < .01
                && System.nanoTime() - since > 3 * SECOND) {
                skin(mc, "m125red", 0xDC1E1E); skin(mc, "m125magenta", 0xDC1EDC);
                enter("SPAWN");
            }
        } catch (Exception | LinkageError x) { fail(mc, x); }
    }
    private void spawn(Minecraft mc) {
        CustomNpcs.RwSkinProfileCache = mode;
        String name = "m125s" + mode;
        GameProfile[] start = {profile(id(mode, 1), name + "a", null), profile(id(mode, 2), name + "b", "m125red"), profile(id(mode, 3), name + "c", null)};
        for (int i = 0; i < 3; i++) {
            EntityCustomNpc n = new EntityCustomNpc(mc.world); n.display.setName("M125-" + i); n.setNoAI(true); n.setNoGravity(true);
            double x = 2 - 2 * i; n.setPosition(x, 70, -6); n.prevPosX = n.lastTickPosX = x; n.prevPosY = n.lastTickPosY = 70; n.prevPosZ = n.lastTickPosZ = -6;
            n.rotationYaw = n.prevRotationYaw = n.renderYawOffset = n.prevRenderYawOffset = n.rotationYawHead = n.prevRotationYawHead = 180;
            apply(n, start[i]); mc.world.addEntityToWorld(-1250 - 10 * mode - i, n); npcs[i] = n;
        }
        check("spawned", npcs[0].display.skinType == 1 && npcs[0].textureLocation == null && npcs[1].textureLocation == null, "three real client NPCs with player profiles");
        lastLoads = mode == 1 ? ProfileSkinCache.client().loads() : 0; firstLoad = retryLoad = 0; updated = false; loadTimes.add(new JsonArray());
        t0 = System.nanoTime(); enter("WINDOW");
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public void render(TickEvent.RenderTickEvent e) {
        if (finished || e.phase != TickEvent.Phase.END) { return; }
        Minecraft mc = Minecraft.getMinecraft();
        try {
            if (GL11.glGetError() != 0) { glErrors++; throw new IllegalStateException("world GL error"); }
            if (mc.world == null) { return; }
            if (phase.equals("SPAWN")) { spawn(mc); return; }
            if (!phase.equals("WINDOW")) { return; }
            long now = System.nanoTime();
            if (mode == 1) {
                long loads = ProfileSkinCache.client().loads();
                if (loads != lastLoads) {
                    for (long l = lastLoads; l < loads; l++) {
                        JsonObject r = new JsonObject(); r.addProperty("load", l + 1); r.addProperty("ms", (now - t0) / 1e6);
                        r.addProperty("decodeMicros", ProfileSkinCache.client().lastLoadNanos() / 1e3);
                        loadTimes.get(loadTimes.size() - 1).getAsJsonArray().add(r);
                    }
                    if (firstLoad == 0) { firstLoad = now; }
                    if (loads >= 6 && retryLoad == 0) { retryLoad = now; }
                    lastLoads = loads;
                }
            }
            if (!updated && now - t0 >= 2 * SECOND) {
                check("start-a", npcs[0].textureLocation == null, "profile without skin: default skin");
                check("start-b", new ResourceLocation("skins/m125red").equals(npcs[1].textureLocation), "profile A resolved to skins/m125red");
                check("start-c", npcs[2].textureLocation == null, "retry NPC without skin");
                if (mode == 1) { check("start-loads", lastLoads == 3, "three first decodes, then no per-frame decode: " + lastLoads); }
                shot(mc, "start"); pixels(mc, "start", "default", "red", "default");
                String name = "m125s" + mode;
                apply(npcs[0], profile(id(mode, 1), name + "a", "m125red"));
                apply(npcs[1], profile(id(mode, 2), name + "b", "m125magenta"));
                updated = true;
            } else if (now - t0 >= WINDOW) {
                ResourceLocation red = new ResourceLocation("skins/m125red"), magenta = new ResourceLocation("skins/m125magenta");
                if (mode == 0) {
                    // Vanilla control: same id+name, access every frame -> Guava keeps the old result.
                    check("vanilla-stale-empty", npcs[0].textureLocation == null, "vanilla keeps the empty result for 18 s after the profile got a skin");
                    check("vanilla-stale-changed", red.equals(npcs[1].textureLocation), "vanilla keeps the old skin after a payload change");
                    shot(mc, "end"); pixels(mc, "end", "default", "red", "default");
                    for (int i = 0; i < 3; i++) { mc.world.removeEntityFromWorld(-1250 - i); }
                    check("removed", mc.world.getEntityByID(-1250) == null && mc.world.getEntityByID(-1252) == null, "vanilla control NPCs removed before mode 1");
                    mode = 1; enter("SPAWN"); return;
                }
                check("fresh-empty", red.equals(npcs[0].textureLocation), "profile that got a skin shows it");
                check("fresh-changed", magenta.equals(npcs[1].textureLocation), "changed payload shows the new skin");
                check("retry-loads", lastLoads == 6, "3 start + 2 changed profiles + 1 retry, no other decodes: " + lastLoads);
                double retryS = (retryLoad - firstLoad) / 1e9;
                check("retry-time", retryLoad > 0 && retryS >= 14.9 && retryS <= 15.5, "empty result retried while in view after " + retryS + " s");
                check("bounded", ProfileSkinCache.client().size() == 5, "five distinct keys cached");
                shot(mc, "end"); pixels(mc, "end", "red", "magenta", "default");
                measure(mc); finish(mc);
            }
        } catch (Exception | LinkageError x) { fail(mc, x); }
    }
    /** Synchronous miss cost, data only: vanilla Guava loader vs ProfileSkinCache, fresh keys each. */
    private void measure(Minecraft mc) {
        long[] vanilla = new long[MISSES], cache = new long[MISSES];
        ProfileSkinCache c = ProfileSkinCache.client();
        for (int i = 0; i < MISSES + 5; i++) {
            GameProfile a = profile(id(7, i), "m125v" + i, "m125v" + i), b = profile(id(8, i), "m125c" + i, "m125c" + i);
            long s = System.nanoTime(); int va = mc.getSkinManager().loadSkinFromCache(a).size(); long v = System.nanoTime() - s;
            s = System.nanoTime(); int ca = c.lookup(b).size(); long k = System.nanoTime() - s;
            if (va != 1 || ca != 1) { throw new IllegalStateException("miss decode " + va + " " + ca); }
            if (i >= 5) { vanilla[i - 5] = v; cache[i - 5] = k; }
        }
        Arrays.sort(vanilla); Arrays.sort(cache);
        miss.addProperty("samples", MISSES);
        miss.addProperty("vanillaMedianMicros", vanilla[MISSES / 2] / 1e3); miss.addProperty("vanillaMaxMicros", vanilla[MISSES - 1] / 1e3);
        miss.addProperty("cacheMedianMicros", cache[MISSES / 2] / 1e3); miss.addProperty("cacheMaxMicros", cache[MISSES - 1] / 1e3);
        check("miss-measured", true, miss.toString());
    }
    private void shot(Minecraft mc, String label) {
        String name = out.getName() + "-" + mode + "-" + label + ".png";
        ScreenShotHelper.saveScreenshot(out.getParentFile(), name, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        images.add(new File(new File(out.getParentFile(), "screenshots"), name).getPath());
    }
    /** Classify the three NPC columns (x=+2 left, 0, -2 right) of the drawn frame. */
    private void pixels(Minecraft mc, String label, String... expected) {
        int w = mc.displayWidth, h = mc.displayHeight;
        ByteBuffer d = BufferUtils.createByteBuffer(w * h * 4);
        GL11.glReadPixels(0, 0, w, h, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, d);
        if (FarCompat.shaderPack()) { shaderPixels(d, w, h, label, expected); return; }
        for (int i = 0; i < 3; i++) {
            int cx = w / 2 + (i - 1) * w * 2 / 15, red = 0, magenta = 0;
            for (int y = h / 4; y < h / 2; y++) {
                for (int x = cx - w / 30; x < cx + w / 30; x++) {
                    int j = 4 * (y * w + x), r = d.get(j) & 255, g = d.get(j + 1) & 255, b = d.get(j + 2) & 255;
                    // Dominance, not absolute bounds: shaded default skin (103,68,45) is not red.
                    if (r > 100 && 4 * g < r && 4 * b < r) { red++; } else if (r > 100 && b > 100 && 4 * g < r && 4 * g < b) { magenta++; }
                }
            }
            String got = red > 300 && magenta == 0 ? "red" : magenta > 300 && red == 0 ? "magenta" : red == 0 && magenta == 0 ? "default" : "mixed";
            check(label + "-pixels-" + i, got.equals(expected[i]), "column " + i + " red=" + red + " magenta=" + magenta + " -> " + got);
        }
    }
    /** M12.6 (Q607): a shader pack (BSL) fogs and tone-maps the final frame, so the
     * red skin reads (115,102,145) and absolute colour bounds cannot apply. Each
     * column's mean over non-sky pixels (G<180) is compared instead with the same
     * shot and with that column in the first shot (mode 0 start): an equal label
     * must stay within 4 per channel, a changed label must move its marker channel
     * by at least 6 (red vs default: R up; magenta vs red: B up; magenta vs default: R up).
     * Q608: BSL exposure drifts between shots (all columns about -5 per channel), so the
     * comparison with the first shot first removes the drift of column 2, which stays
     * default in every shot. */
    private void shaderPixels(ByteBuffer d, int w, int h, String label, String[] expected) {
        double[][] mean = new double[3][];
        int[] count = new int[3];
        for (int i = 0; i < 3; i++) {
            int cx = w / 2 + (i - 1) * w * 2 / 15; double r = 0, g = 0, b = 0;
            for (int y = h / 4; y < h / 2; y++) {
                for (int x = cx - w / 30; x < cx + w / 30; x++) {
                    int j = 4 * (y * w + x), gg = d.get(j + 1) & 255;
                    if (gg < 180) { count[i]++; r += d.get(j) & 255; g += gg; b += d.get(j + 2) & 255; }
                }
            }
            mean[i] = count[i] == 0 ? new double[3] : new double[]{r / count[i], g / count[i], b / count[i]};
        }
        if (firstMeans == null) { firstMeans = mean; firstLabels = expected.clone(); }
        if (!"default".equals(expected[2]) || !"default".equals(firstLabels[2])) { throw new IllegalStateException("shader anchor column 2 must stay default"); }
        double[] drift = new double[3];
        for (int c = 0; c < 3; c++) { drift[c] = mean[2][c] - firstMeans[2][c]; }
        for (int i = 0; i < 3; i++) {
            StringBuilder why = new StringBuilder(String.format(Locale.ROOT, "shader column %d n=%d mean=%.1f,%.1f,%.1f", i, count[i], mean[i][0], mean[i][1], mean[i][2]));
            boolean ok = count[i] > 300;
            for (int k = 0; k < 3; k++) { if (k != i) { ok &= relate(expected[i], mean[i], expected[k], mean[k], "col" + k, why); } }
            if (firstMeans != mean && i != 2) {
                double[] base = new double[3];
                for (int c = 0; c < 3; c++) { base[c] = firstMeans[i][c] + drift[c]; }
                why.append(String.format(Locale.ROOT, "; drift=%.1f,%.1f,%.1f", drift[0], drift[1], drift[2]));
                ok &= relate(expected[i], mean[i], firstLabels[i], base, "first", why);
            }
            check(label + "-pixels-" + i, ok, why.toString());
        }
    }
    private static boolean relate(String a, double[] ma, String b, double[] mb, String name, StringBuilder why) {
        boolean ok;
        if (a.equals(b)) { ok = Math.abs(ma[0] - mb[0]) <= 4 && Math.abs(ma[1] - mb[1]) <= 4 && Math.abs(ma[2] - mb[2]) <= 4; }
        else if (a.equals("red") && b.equals("default") || a.equals("magenta") && b.equals("default")) { ok = ma[0] - mb[0] >= 6; }
        else if (a.equals("default")) { ok = mb[0] - ma[0] >= 6; }
        else if (a.equals("magenta")) { ok = ma[2] - mb[2] >= 6; }
        else { ok = mb[2] - ma[2] >= 6; }
        why.append(String.format(Locale.ROOT, "; %s %s/%s=%.1f,%.1f,%.1f %s", name, a, b, mb[0], mb[1], mb[2], ok ? "ok" : "BAD"));
        return ok;
    }
    private void fail(Minecraft mc, Throwable x) { x.printStackTrace(); error = x.toString(); finish(mc); }
    private void finish(Minecraft mc) {
        if (finished) { return; }
        finished = true;
        try {
            JsonObject p = new JsonObject(); p.addProperty("success", error.isEmpty()); p.addProperty("error", error); p.addProperty("phase", phase);
            p.addProperty("mode", mode); p.addProperty("glErrors", glErrors); p.addProperty("glRenderer", GL11.glGetString(GL11.GL_RENDERER));
            p.add("checks", checks); p.add("images", images); p.add("loads", loadTimes); p.add("miss", miss);
            try (Writer w = Files.newBufferedWriter(out.toPath(), StandardCharsets.UTF_8)) { new GsonBuilder().setPrettyPrinting().create().toJson(p, w); }
            System.out.println("M125 DONE success=" + error.isEmpty());
        } catch (Exception x) { x.printStackTrace(); }
        CustomNpcs.RwSkinProfileCache = 0; mc.shutdown();
    }
}
