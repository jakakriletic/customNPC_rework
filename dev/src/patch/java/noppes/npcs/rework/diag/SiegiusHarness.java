package noppes.npcs.rework.diag;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.Properties;
import java.util.TreeSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityVindicator;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import noppes.npcs.rework.rig.EntitySiegius;
import noppes.npcs.rework.rig.client.RigClient;
import noppes.npcs.rework.rig.client.RigOrbs;

/**
 * Siegius pair (or, with {@code what=behemoth}, the Behemoth) in a real integrated client: the Mysterious Man and the Mace Rider at rest, by night, in each
 * attack and dying, with pictures; the ball hurts its target, its neighbours less and nobody behind a wall;
 * both fight on their own by their scripts. Explicit functional job ({@code siegius=1}), never a timing run.
 */
@SideOnly(Side.CLIENT)
public final class SiegiusHarness {
    /** Returns true once done; called every client tick. */
    private interface Step { boolean run() throws Exception; }

    private final Minecraft mc = Minecraft.getMinecraft();
    private final Properties job;
    private final File out;
    private final JsonArray checks = new JsonArray(), screenshots = new JsonArray();
    private final ArrayDeque<Step> steps = new ArrayDeque<Step>();
    private final TreeSet<String> mageClips = new TreeSet<String>(), riderClips = new TreeSet<String>();
    private long since = System.nanoTime();
    private volatile String error;
    private boolean finished;
    private EntitySiegius mage, rider;
    private EntityVindicator near, beside;
    private int ballsSeen, failed;

    private SiegiusHarness(Properties job) {
        this.job = job;
        out = new File(job.getProperty("out"));
        world0();
        if ("behemoth".equals(job.getProperty("what"))) { giant(); } else { plan(); }
    }

    static boolean installIfRequested(String path) throws Exception {
        Properties p = new Properties();
        try (InputStreamReader in = new InputStreamReader(new FileInputStream(path), StandardCharsets.UTF_8)) { p.load(in); }
        if (!"1".equals(p.getProperty("siegius"))) { return false; }
        MinecraftForge.EVENT_BUS.register(new SiegiusHarness(p));
        return true;
    }

    // ---- small vocabulary

    private void step(Step s) { steps.add(s); }

    private void pause(int ticks) {
        int[] left = {ticks};
        step(() -> --left[0] < 0);
    }

    private void server(Runnable work) {
        boolean[] state = new boolean[2];
        step(() -> {
            if (!state[0]) {
                state[0] = true;
                mc.getIntegratedServer().addScheduledTask(() -> {
                    try { work.run(); } catch (Exception | LinkageError e) { e.printStackTrace(); error = e.toString(); }
                    state[1] = true;
                });
            }
            return state[1];
        });
    }

    private void command(String... lines) {
        server(() -> {
            MinecraftServer s = mc.getIntegratedServer();
            for (String line : lines) { s.getCommandManager().executeCommand(s, line); }
        });
    }

    private void camera(double x, double y, double z, float yaw, float pitch) {
        step(() -> {
            mc.player.capabilities.isFlying = true;
            mc.player.setLocationAndAngles(x, y, z, yaw, pitch);
            mc.player.motionX = mc.player.motionY = mc.player.motionZ = 0;
            return true;
        });
        pause(8);
    }

    private void shot(String name) { step(() -> { save(name); return true; }); }

    private void save(String name) {
        ScreenShotHelper.saveScreenshot(out.getParentFile(), "siegius-" + name + ".png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        screenshots.add("siegius-" + name + ".png");
    }

    private void check(String key, java.util.concurrent.Callable<String> test) {
        step(() -> {
            String detail = test.call();
            boolean ok = !detail.startsWith("!");
            JsonObject row = new JsonObject();
            row.addProperty("key", key); row.addProperty("ok", ok); row.addProperty("detail", detail);
            checks.add(row);
            if (!ok) { failed++; }
            System.out.println("SIEGIUS CHECK " + key + " ok=" + ok + " " + detail);
            return true;
        });
    }

    private WorldServer world() { return mc.getIntegratedServer().getWorld(0); }

    private EntitySiegius spawn(String id, double x, double z, float yaw, boolean ai) {
        Entity e = net.minecraft.entity.EntityList.createEntityByIDFromName(new net.minecraft.util.ResourceLocation("customnpcs", id), world());
        e.setLocationAndAngles(x, 4, z, yaw, 0);
        EntitySiegius npc = (EntitySiegius) e;
        npc.rotationYawHead = npc.renderYawOffset = yaw;
        npc.ais.orientation = (int) yaw;
        npc.setNoAI(!ai);
        world().spawnEntity(npc);
        return npc;
    }

    /** A living target that neither moves nor dies. */
    private EntityVindicator dummy(double x, double z) {
        EntityVindicator v = new EntityVindicator(world());
        v.setLocationAndAngles(x, 4, z, 0, 0);
        v.setNoAI(true);
        v.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(1000);
        v.setHealth(1000);
        world().spawnEntity(v);
        return v;
    }

    private static float lost(EntityLivingBase e) { return 1000 - e.getHealth(); }

    /** Plays an attack and takes pictures when the client's copy reaches the given ticks. */
    private void act(java.util.function.Supplier<EntitySiegius> who, String clip, EntityLivingBase[] target, String name, int... ages) {
        server(() -> {
            who.get().setAttackTarget(target[0]);
            if (!who.get().rwRigPlayer.play(who.get(), clip, 0)) { throw new IllegalStateException("not played " + clip); }
        });
        int[] at = new int[2];
        step(() -> {
            EntitySiegius seen = (EntitySiegius) mc.world.getEntityByID(who.get().getEntityId());
            ballsSeen = Math.max(ballsSeen, RigOrbs.active());
            boolean playing = clip.equals(seen.rwRigPlayer.clip());
            if (!playing && at[1] == 0) { return false; }
            at[1]++;
            if (at[0] < ages.length && at[1] >= ages[at[0]]) { save(name + "-" + ages[at[0]++]); }
            return at[0] >= ages.length;
        });
        pause(30);
    }

    // ---- the plan

    private final EntityLivingBase[] target = new EntityLivingBase[1];

    private void world0() {
        step(() -> {
            if (!(mc.currentScreen instanceof GuiMainMenu)) { return false; }
            mc.gameSettings.pauseOnLostFocus = false;
            mc.gameSettings.hideGUI = true;
            mc.gameSettings.setSoundLevel(net.minecraft.util.SoundCategory.MASTER, 0);
            mc.launchIntegratedServer("siegius", "siegius",
                    new WorldSettings(1, GameType.CREATIVE, false, false, WorldType.FLAT).enableCommands());
            return true;
        });
        step(() -> mc.world != null && mc.player != null && mc.currentScreen == null);
        command("gamerule doMobSpawning false", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "time set 5000",
                "weather clear 100000", "setworldspawn 0 4 0", "tp @a 0 5 2 0 5", "kill @e[type=!player]");
        pause(20);
    }

    private void plan() {
        server(() -> { mage = spawn("mysterious_man", -2.2, 8, 180, false); rider = spawn("mace_rider", 2.6, 8, 180, false); });
        camera(0, 4.4, 2.6, 0, 4);
        pause(60);
        check("client-meshes", () -> {
            for (EntitySiegius npc : new EntitySiegius[]{mage, rider}) {
                Entity e = mc.world.getEntityByID(npc.getEntityId());
                if (!(e instanceof EntitySiegius) || !RigClient.active((EntitySiegius) e)) { return "!no mesh for " + npc.getName(); }
            }
            return "both";
        });
        shot("front");
        camera(-2.2, 4.3, 5.0, 0, 2); shot("mage-front");
        camera(-4.6, 4.8, 5.9, -48, 8); shot("mage-side");
        camera(-1.0, 4.8, 10.9, 158, 8); shot("mage-back");
        camera(2.6, 4.5, 4.0, 0, 3); shot("rider-front");
        camera(-.4, 5.0, 5.2, -46, 6);
        for (int i = 0; i < 6; i++) { shot("rider-whirl-" + i); }
        camera(4.8, 5.4, 11.2, 145, 8); shot("rider-back");
        command("time set 18000");
        camera(0, 4.4, 2.6, 0, 4); pause(20); shot("night");
        command("time set 5000");
        // the ball: target 9 blocks away with a neighbour
        server(() -> { near = dummy(-2.2, -1); beside = dummy(-3.8, -1.4); target[0] = near; });
        camera(-10.5, 6.2, 3.6, -90, 14);
        act(() -> mage, "cast_bolt", target, "cast", 4, 7, 9, 12, 16, 19, 21, 23);
        check("ball-drawn", () -> (ballsSeen > 0 ? "" : "!") + "balls " + ballsSeen);
        check("ball-damage", () -> (lost(near) > 0 ? "" : "!") + "target -" + lost(near));
        check("splash-damage", () -> (lost(beside) > 0 && lost(beside) < lost(near) ? "" : "!") + "neighbour -" + lost(beside));
        float[] before = new float[2];
        step(() -> { before[0] = lost(near); before[1] = lost(beside); return true; });
        server(() -> {
            // the wall appears after the release: before it he could not see the target and would not cast
            mage.setAttackTarget(near);
            mage.rwRigPlayer.play(mage, "cast_bolt", 0);
        });
        step(() -> mage.rwRigPlayer.age() >= 8);
        command("fill -8 4 2 4 10 2 stone");
        pause(3); shot("wall-1"); pause(2); shot("wall-2"); pause(30);
        check("wall-stops-ball", () -> (lost(near) == before[0] && lost(beside) == before[1] ? "" : "!") + "target -" + lost(near));
        command("fill -8 4 2 4 10 2 air");
        server(() -> { near.setDead(); beside.setDead(); near = dummy(-2.2, 5.6); target[0] = near; });
        camera(-7.2, 6.4, 5.4, -70, 16);
        act(() -> mage, "staff_whirl", target, "whirl", 3, 5, 7, 9, 12);
        check("whirl-damage", () -> (lost(near) > 0 ? "" : "!") + "target -" + lost(near));
        server(() -> { near.setDead(); near = dummy(2.6, 4.4); target[0] = near; });
        camera(9.6, 6.4, 5.2, 80, 14);
        act(() -> rider, "chain_strike", target, "strike", 2, 4, 6, 7, 8, 10, 14, 18);
        check("strike-damage", () -> (lost(near) > 0 ? "" : "!") + "target -" + lost(near));
        // on their own: scripts choose the attacks
        server(() -> {
            near.setDead(); mage.setDead(); rider.setDead();
            mage = spawn("mysterious_man", -12, 12, 180, true); rider = spawn("mace_rider", 12, 12, 180, true);
            near = dummy(-12, 2); beside = dummy(12, 4.5);
        });
        camera(5.5, 6.4, 7.6, -80, 12);
        int[] ticks = new int[2];
        step(() -> {
            String m = mage.rwRigPlayer.clip(), r = rider.rwRigPlayer.clip();
            if (!m.isEmpty()) { mageClips.add(m); }
            if (!r.isEmpty()) { riderClips.add(r); }
            if (r.equals("boar_charge") && ticks[1] < 40 && riderClips.size() == 1) {
                int age = rider.rwRigPlayer.age();
                if (age % 4 == 0 && age > 3) { save("charge-" + age); }
                ticks[1]++;
            }
            return ++ticks[0] > 240;
        });
        check("mage-fights", () -> (mageClips.contains("cast_bolt") && lost(near) > 0 ? "" : "!") + mageClips + " -" + lost(near)
                + " distance " + mage.getDistance(near));
        check("rider-fights", () -> (riderClips.contains("boar_charge") && riderClips.contains("chain_strike") && lost(beside) > 0 ? "" : "!")
                + riderClips + " -" + lost(beside));
        server(() -> { beside.setDead(); beside = dummy(12, -9); near.setDead(); near = dummy(-12, 10.5); });
        pause(14); shot("gallop-1"); pause(3); shot("gallop-2");
        pause(80);
        check("mage-whirls-when-close", () -> {
            if (!mage.rwRigPlayer.clip().isEmpty()) { mageClips.add(mage.rwRigPlayer.clip()); }
            return (lost(near) > 0 ? "" : "!") + "target -" + lost(near);
        });
        server(() -> {
            near.setDead(); beside.setDead(); mage.setDead(); rider.setDead();
            mage = spawn("mysterious_man", -2.2, 8, 180, false); rider = spawn("mace_rider", 2.6, 8, 180, false);
        });
        camera(0, 5.6, 2.2, 0, 16);
        pause(30);
        server(() -> { mage.attackEntityFrom(DamageSource.OUT_OF_WORLD, 1e6F); rider.attackEntityFrom(DamageSource.OUT_OF_WORLD, 1e6F); });
        for (int i = 1; i <= 5; i++) { pause(7); shot("death-" + i); }
    }

    /** The Behemoth at rest, by night, walking, both attacks, a fight of his own, his death ({@code what=behemoth}). */
    private void giant() {
        server(() -> { rider = spawn("behemoth", 0, 12, 180, false); });
        camera(0, 5.4, 4.2, 0, 2);
        pause(60);
        check("client-mesh", () -> {
            Entity e = mc.world.getEntityByID(rider.getEntityId());
            return e instanceof EntitySiegius && RigClient.active((EntitySiegius) e) ? "yes" : "!no";
        });
        shot("giant-front");
        camera(-5.4, 6.4, 6.2, -44, 8); shot("giant-right");
        camera(5.6, 6.4, 6.4, 45, 8); shot("giant-left");
        camera(4.0, 6.6, 18.4, 148, 8); shot("giant-back");
        camera(-1.2, 6.2, 8.2, -18, -2); shot("giant-face");
        command("time set 18000");
        camera(0, 5.4, 4.2, 0, 2); pause(20); shot("giant-night");
        command("time set 5000");
        // the swing: one in front, one behind him
        server(() -> { near = dummy(0, 7); beside = dummy(0, 15.5); target[0] = near; });
        camera(-11, 6.8, 7.5, -80, 10);
        act(() -> rider, "log_swing", target, "swing", 5, 8, 9, 10, 11, 12, 14, 19);
        check("swing-damage", () -> (lost(near) > 0 && lost(beside) == 0 ? "" : "!") + "front -" + lost(near) + " behind -" + lost(beside));
        server(() -> { near.setDead(); beside.setDead(); near = dummy(0, 8.4); beside = dummy(-.8, 15.5); target[0] = near; });
        camera(-8.5, 9.4, 5.0, -52, 28);
        act(() -> rider, "log_slam", target, "slam", 8, 10, 12, 13, 14, 15, 17, 20);
        check("slam-damage", () -> (lost(near) > 0 && lost(beside) > 0 ? "" : "!") + "front -" + lost(near) + " behind -" + lost(beside));
        // on his own: he walks up, swings, and slams once the second one stands behind him
        server(() -> {
            near.setDead(); beside.setDead(); rider.setDead();
            rider = spawn("behemoth", 0, 12, 180, true); near = dummy(0, 2); beside = null;
        });
        camera(-9, 6.2, 5.5, -70, 7);
        int[] ticks = new int[1];
        step(() -> {
            if (!rider.rwRigPlayer.clip().isEmpty()) { riderClips.add(rider.rwRigPlayer.clip()); }
            if (ticks[0] > 20 && ticks[0] <= 50 && ticks[0] % 5 == 0) { save("giant-walk-" + ticks[0]); }
            return ++ticks[0] > 200 && lost(near) > 0 && rider.rwRigPlayer.clip().isEmpty() || ticks[0] > 600;
        });
        check("walks-up-and-swings", () -> (riderClips.contains("log_swing") && !riderClips.contains("log_slam") && lost(near) > 0 ? "" : "!")
                + riderClips + " -" + lost(near) + " distance " + rider.getDistance(near));
        server(() -> { beside = dummy(rider.posX + .6, rider.posZ + 2.4); beside.setAttackTarget(rider); });
        step(() -> { ticks[0] = 0; return true; });
        step(() -> {
            if (!rider.rwRigPlayer.clip().isEmpty()) { riderClips.add(rider.rwRigPlayer.clip()); }
            return ++ticks[0] > 40 && lost(beside) > 0 || ticks[0] > 200;
        });
        check("slams-when-surrounded", () -> (riderClips.contains("log_slam") && lost(beside) > 0 ? "" : "!") + riderClips + " behind -" + lost(beside));
        server(() -> { near.setDead(); beside.setDead(); rider.setDead(); rider = spawn("behemoth", 0, 12, 180, false); });
        camera(-6.5, 8.0, 5.0, -48, 20);
        pause(30);
        server(() -> rider.attackEntityFrom(DamageSource.OUT_OF_WORLD, 1e6F));
        for (int i = 1; i <= 7; i++) { pause(3); shot("giant-death-" + i); }
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || finished) { return; }
        try {
            if (error != null) { throw new IllegalStateException(error); }
            if (System.nanoTime() - since > 90000000000L) { throw new IllegalStateException("step timed out, left " + steps.size()); }
            if (steps.isEmpty()) { finish(failed == 0, failed + " failed"); return; }
            if (steps.peek().run()) { steps.poll(); since = System.nanoTime(); }
        } catch (Exception | LinkageError problem) {
            problem.printStackTrace();
            finish(false, problem.toString());
        }
    }

    private void finish(boolean ok, String text) {
        finished = true;
        JsonObject proof = new JsonObject();
        proof.addProperty("success", ok); proof.addProperty("error", ok ? "" : text);
        proof.add("checks", checks); proof.add("screenshots", screenshots);
        try (Writer w = Files.newBufferedWriter(out.toPath(), StandardCharsets.UTF_8)) {
            new GsonBuilder().setPrettyPrinting().create().toJson(proof, w);
        } catch (java.io.IOException io) { io.printStackTrace(); }
        System.out.println("SIEGIUS DONE success=" + ok + " " + text);
        try {
            if (mc.world != null) { mc.world.sendQuittingDisconnectingPacket(); mc.loadWorld(null); }
        } catch (RuntimeException leaving) { leaving.printStackTrace(); }
        mc.shutdown();
    }
}
