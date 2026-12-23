package noppes.npcs.rework.diag;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;
import javax.imageio.ImageIO;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.core.RenderEntitiesPatch;
import noppes.npcs.rework.far.FarClient;
import noppes.npcs.rework.far.FarCompat;
import noppes.npcs.rework.far.FarRender;
import noppes.npcs.rework.far.ImpostorBaker;
import noppes.npcs.rework.render.HeadwearSkip;
import noppes.npcs.rework.render.Lod;
import noppes.npcs.rework.render.LabelCache;
import noppes.npcs.rework.render.NpcBatch;
import noppes.npcs.rework.render.scene.NpcScene;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

/**
 * Klientski merilni harness M2.4r (M5-K.0).
 *
 * <p>Obstaja samo, kadar razvojni klient dobi {@code -Drwharness=<navodilo>} (glej
 * {@link HarnessJob}); {@code CustomNpcs} ga takrat namesti prek refleksije, zato ga
 * dedicated server nikoli ne nalozi. Obnasanja igre ne spreminja, nastavitev ne shrani
 * ({@code options.txt} ostane, kot je bil).
 *
 * <p>Potek: glavni meni → integrirani svet {@code world} (nov FLAT, ce ga se ni) → spectator +
 * teleport → 5 s nalaganja chunkov → ukazi
 * navodila na integriranem strezniku (kot konzola, kot pri {@code perf-run.ps1}) → umiritev
 * in stetje NPC-jev v klientu → ogrevanje → belezenje casa med zaporednima
 * {@code RenderTickEvent} START (= cas slicice) → JSON → izhod iz igre.
 *
 * <p>Kamera je med ogrevanjem in merjenjem pribita vsak tick; odmik se zapise (merilo
 * "kamera res fiksna"). Vidni NPC-ji se berejo iz {@code RenderGlobal.getDebugInfoEntities()}
 * enkrat na sekundo (stevilo res upodobljenih entitet v zadnji slicici).
 *
 * <p>M5-V.1 ({@code connect=}): namesto integriranega sveta se klient poveze na dedicirani
 * streznik, ki ga vodi {@code v-run.ps1}. Ukazov ne izvaja; po vstopu izpise
 * {@code RWHARNESS-IGRALEC <ime>}, skripta prek konzole nastavi nacin, teleport in prizorisce ter
 * na koncu poslje {@code say RWHARNESS-SCENA}, sele nato se NPC-je steje. Dodatno belezi zicne
 * bajte s streznika (stevec na zacetku Netty cevovoda, pred razpakiranjem) in cas klientskega
 * ticka (START do END {@code ClientTickEvent}).
 *
 * <p>M5-V.2: po koncu merjenja in zapisu JSON klient na dediciranem strezniku ostane povezan, dokler
 * skripta ne poslje {@code say RWHARNESS-IZHOD} (najvec 120 s), da streznik stevce na igralca
 * ({@code /rwfar}, {@code /rwdiag vd}) izpise, ko je igralec se prijavljen.
 *
 * <p>M5-V.5: {@code farDrawCheck=1} po ogrevanju izvede A/B pikslov sonde ({@link FarDrawCheck}, kamera usmerjena
 * vanjo, FOV 10, nato nazaj in 2 s pred merjenjem); {@code seamCheck=1} po merjenju zgradi JSON merjenja, 5 s
 * miruje (skripta prebere streznik) in v fazi {@code SEAM} kamero s hitrostjo hoje premakne nazaj in naprej cez
 * mejo sledilnika ({@link FarDrawCheck.Seam}); izid prehoda se doda JSON-u.
 */
@SideOnly(Side.CLIENT)
public final class ClientHarness {
    private enum Phase { MENU, JOINING, SCENE, PRELOAD, COMMANDS, SETTLE, WARMUP, MEASURE, SEAM, SNAP, DONE }

    private static final int MAX_FRAMES = 1 << 20;
    private static final long JOIN_TIMEOUT_NS = 180L * 1000000000L;
    private static final long NPC_TIMEOUT_NS = 180L * 1000000000L;
    /** M5-V.1: skripta pred sporocilom generira do 49 x 49 chunkov in spawna do 5.000 NPC-jev. */
    private static final long SCENE_TIMEOUT_NS = 900L * 1000000000L;
    static final String SCENE_MARKER = "RWHARNESS-SCENA";
    /** M5-V.2: skripta je prebrala strezniske stevce; klient se lahko ugasne. */
    static final String EXIT_MARKER = "RWHARNESS-IZHOD";
    private static final long EXIT_TIMEOUT_NS = 120L * 1000000000L;
    /** M5-V.5: tickov mirovanja na zacetku faze SEAM. */
    private static final int SEAM_HOLD_TICKS = 100;
    /** M5-V.8: slicic po usmeritvi kamere in FOV pred posnetkom; FOV drugega posnetka (povecava). */
    private static final int SNAP_FRAMES = 40;
    private static final float SNAP_ZOOM_FOV = 10.0f;

    private final HarnessJob job;
    private Phase phase = Phase.MENU;
    private long phaseStart;
    private final long[] frames = new long[MAX_FRAMES];
    private int frameCount;
    private long lastFrame;
    private long lastSample;
    private int renderedMin = Integer.MAX_VALUE;
    private int renderedMax = -1;
    private int renderedSamples;
    private int aliveMin = Integer.MAX_VALUE;
    private double renderedShareMin = Double.MAX_VALUE;
    private int npcLoaded = -1;
    private int renderWeightResets;
    private int renderWeightResetsMeasure;
    private double maxPosDrift;
    private double maxAngleDrift;
    private long gcCount0;
    private long gcMillis0;
    private long measureStartNs;
    private long measureEndNs;
    private volatile int commandsDone = -1;
    /** M5-K.1: vzorcevalnik sklada render niti med merjenjem (samo s {@code sampleMs > 0}). */
    private StackSampler sampler;
    /** M5-K K14b: zahteva za preverbo pokrivala v naslednjem RenderWorldLastEvent in njen izid. */
    private boolean headwearCheckPending;
    private HeadwearCheck headwearCheck;
    private LabelCheck labelCheck;
    /** M5-V.4: izid primerjave impostor - model. */
    private ImpostorCheck impostorCheck;
    /** M14.2: image proof of RwNpcInstancing and batch counters at the measurement bounds. */
    private NpcBatchCheck instancingCheck;
    /** M17: image proof of RwNpcScene and its counters at the measurement bounds. */
    private SceneCheck sceneCheck;
    private final long[] sceneAtMeasure = new long[7], sceneAtEnd = new long[7];

    private static void sceneCounters(long[] c) {
        c[0] = NpcScene.frames;
        c[1] = NpcScene.npcs;
        c[2] = NpcScene.npcsOriginal;
        c[3] = NpcScene.unitsLive;
        c[4] = NpcScene.instancesDrawn;
        c[5] = NpcScene.drawCalls();
        c[6] = NpcScene.flushNanos;
    }
    private long batchDrawsAtMeasure;
    private long batchDrawsAtEnd;
    private long[] batchFallbacksAtMeasure = new long[NpcBatch.REASONS.length];
    private long[] batchFallbacksAtEnd = new long[NpcBatch.REASONS.length];
    /** M5-V.5: A/B pikslov sonde (V23) in prehod cez mejo po merjenju (V24). */
    private FarDrawCheck farDraw;
    private FarDrawCheck.Seam seam;
    private int seamTick;
    /** M5-V.5: JSON merjenja, zgrajen ob koncu MEASURE (prehod cez mejo spremeni stevce klienta). */
    private String jsonBody;
    private long farDrawDoneNs;
    private final List<String> errors = new ArrayList<String>();
    /** M5-V.1: klientski tick (START..END) med merjenjem in zicni bajti s streznika. */
    private final long[] ticks = new long[MAX_FRAMES];
    private int tickCount;
    private long tickStart;
    private volatile boolean sceneReady;
    private boolean exitPending;
    private volatile boolean exitReady;
    private final AtomicLong bytesIn = new AtomicLong();
    private boolean bytesInstalled;
    private long bytesAtWarmup = -1L;
    private long bytesAtMeasure = -1L;
    private long bytesAtEnd = -1L;
    /** M5-V.2: nadomestki v shrambi in koristni bajti kanala rwfar ob zacetku merjenja. */
    private int farAtMeasure = -1;
    /** M16.5: rig frames (RigClient.frames) at the start and end of the measurement window. */
    private int rigFramesAtMeasure = -1;
    private int rigFramesAtEnd = -1;
    private long farBytesAtMeasure = -1L;
    private long farBytesAtEnd = -1L;
    /** M5-V.8: hoja po merjenju (zicni in rwfar bajti, cas). */
    private long walkBytes0 = -1L;
    private long walkBytes1 = -1L;
    private long walkFar0 = -1L;
    private long walkFar1 = -1L;
    private long walkNs0;
    private long walkNs1;
    /** M5-V.8: posnetki - indeks cilja, posnetek (0 = FOV merjenja, 1 = povecava), slicice cakanja, smer kamere. */
    private int snapIndex;
    private int snapShot;
    private int snapWait;
    private boolean snapAim;
    private float snapYaw;
    private float snapPitch;
    private final List<String> snapFiles = new ArrayList<String>();
    private String snapErrors = "";

    private ClientHarness(HarnessJob job) {
        this.job = job;
    }

    /** Klice {@code CustomNpcs} prek refleksije, samo na klientu in samo z lastnostjo. */
    public static void install(String path) {
        try {
            PackagedSkinProbe.installIfRequested(path);
            if (ProfileSkinHarness.installIfRequested(path)) { return; }
            if (UrlSkinLifecycleHarness.installIfRequested(path)) { return; }
            if (UrlSkinCacheHarness.installIfRequested(path)) { return; }
            if (UrlSkinIntegrationHarness.installIfRequested(path)) { return; }
            if (UrlSkinPipelineHarness.installIfRequested(path)) { return; }
            if (UrlSkinBaselineHarness.installIfRequested(path)) { return; }
            if (NpcBatchCompatHarness.installIfRequested(path)) { return; }
            if (NpcBatchL2Harness.installIfRequested(path)) { return; }
            if (NpcBatchMotionHarness.installIfRequested(path)) { return; }
            if (ModelScaleBaseline.installIfRequested(path)) { return; }
            if (HitboxGuiHarness.installIfRequested(path)) { return; }
            // M4.15c is a separate, explicitly requested functional job, never a timing run.
            if (NavGuiHarness.installIfRequested(path)) { return; }
            // M6.12: script language GUI acceptance, also an explicit functional job.
            if (ScriptGuiHarness.installIfRequested(path)) { return; }
            // P6: flight mode GUI acceptance, explicit functional job.
            if (FlightGuiHarness.installIfRequested(path)) { return; }
            // P7b: blendTo pose acceptance with the optional entities mod, explicit functional job.
            if (AnimBlendHarness.installIfRequested(path)) { return; }
            if (AnimReloadHarness.installIfRequested(path)) { return; }
            // M16: built-in animation core acceptance, explicit functional job.
            if (RigHarness.installIfRequested(path)) { return; }
            if (CreatureHarness.installIfRequested(path)) { return; }
            if (SiegiusHarness.installIfRequested(path)) { return; }
            if (CloneWorkspaceHarness.installIfRequested(path)) { return; }
            if (CommandStaffHarness.installIfRequested(path)) { return; }
            if (ArmySnapshotHarness.installIfRequested(path)) { return; }
            if (ArmyGuiHarness.installIfRequested(path)) { return; }
            if (ArmyPermHarness.installIfRequested(path)) { return; }
            if (LinkedGuiHarness.installIfRequested(path)) { return; }
            if (LinkedWandHarness.installIfRequested(path)) { return; }
            if (LinkedClonerHarness.installIfRequested(path)) { return; }
            if (LinkedHundredHarness.installIfRequested(path)) { return; }
            if (ReadableCloneHarness.installIfRequested(path)) { return; }
            HarnessJob job = HarnessJob.load(new File(path));
            MinecraftForge.EVENT_BUS.register(new ClientHarness(job));
            System.out.println("RWHARNESS-INSTALL world=" + job.world + " out=" + job.out);
        } catch (Exception e) {
            System.out.println("RWHARNESS-NAPAKA navodilo " + path + ": " + e);
        }
    }

    private void enter(Phase p) {
        this.phase = p;
        this.phaseStart = System.nanoTime();
        System.out.println("RWHARNESS-FAZA " + p);
    }

    private double secondsInPhase() {
        return (System.nanoTime() - this.phaseStart) / 1.0e9;
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent ev) {
        if (ev.phase == TickEvent.Phase.START) {
            this.tickStart = System.nanoTime();
            return;
        }
        if (ev.phase != TickEvent.Phase.END) {
            return;
        }
        if (this.phase == Phase.MEASURE && this.tickStart != 0L && this.tickCount < MAX_FRAMES) {
            this.ticks[this.tickCount++] = System.nanoTime() - this.tickStart;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (this.job.renderWeight > 0.0 && this.phase.ordinal() > Phase.JOINING.ordinal()
                && Entity.getRenderDistanceWeight() != this.job.renderWeight) {
            // M5-V.1: vsak RenderGlobal.loadRenderers (tudi po vstopu) jo vrne na clamp(RD / 8, 1, 2,5).
            Entity.setRenderDistanceWeight(this.job.renderWeight);
            this.renderWeightResets++;
            if (this.phase == Phase.MEASURE) {
                this.renderWeightResetsMeasure++;
            }
        }
        try {
            switch (this.phase) {
                case MENU:
                    if (mc.currentScreen instanceof GuiMainMenu && this.job.connectHost != null) {
                        enter(Phase.JOINING);
                        System.out.println("RWHARNESS-POVEZAVA " + this.job.connectHost + ":" + this.job.connectPort);
                        mc.displayGuiScreen(new GuiConnecting(new GuiMainMenu(), mc, this.job.connectHost, this.job.connectPort));
                    } else if (mc.currentScreen instanceof GuiMainMenu) {
                        File save = new File(new File(mc.mcDataDir, "saves"), this.job.world);
                        WorldSettings create = null;
                        if (!new File(save, "level.dat").isFile()) {
                            if (this.job.createSeed == null) {
                                fail("svet ne obstaja in createSeed ni podan: " + save);
                                return;
                            }
                            // Kot dedicated server iz dev/testworld/server.properties: FLAT, brez struktur.
                            create = new WorldSettings(HarnessJob.seedOf(this.job.createSeed), GameType.CREATIVE,
                                    false, false, WorldType.FLAT).enableCommands();
                            create.setGeneratorOptions("");
                        }
                        enter(Phase.JOINING);
                        mc.launchIntegratedServer(this.job.world, this.job.world, create);
                    }
                    break;
                case JOINING:
                    if (this.job.connectHost != null && mc.player != null && mc.world != null
                            && mc.getConnection() != null && mc.currentScreen == null) {
                        applySettings(mc);
                        installByteCounter(mc);
                        System.out.println("RWHARNESS-IGRALEC " + mc.player.getName());
                        enter(Phase.SCENE);
                    } else if (mc.player != null && mc.world != null && mc.getIntegratedServer() != null
                            && mc.currentScreen == null) {
                        applySettings(mc);
                        String name = mc.player.getName();
                        List<String> pre = new ArrayList<String>();
                        pre.add("gamemode 3 " + name);
                        pre.add(String.format(Locale.ROOT, "tp %s %.3f %.3f %.3f %.2f %.2f", name,
                                this.job.camX, this.job.camY, this.job.camZ, this.job.camYaw, this.job.camPitch));
                        runOnServer(mc.getIntegratedServer(), pre, false);
                        enter(Phase.PRELOAD);
                    } else if (System.nanoTime() - this.phaseStart > JOIN_TIMEOUT_NS) {
                        fail("vstop v svet ni uspel v 180 s");
                    }
                    break;
                case SCENE:
                    // Kamero postavi streznik (tp); pred tem bi jo pribijanje vleklo v nepripravljen svet.
                    if (this.sceneReady) {
                        pinCamera(mc, false);
                        enter(Phase.SETTLE);
                    } else if (System.nanoTime() - this.phaseStart > SCENE_TIMEOUT_NS) {
                        fail("streznik ni poslal " + SCENE_MARKER + " v 900 s");
                    }
                    break;
                case PRELOAD:
                    // Chunki okoli kamere se nalozijo sele po teleportu; 'clone grid' v nenalozenem
                    // chunku ne postavi nicesar (perf-setup-commands.txt, setworldspawn).
                    pinCamera(mc, false);
                    if (secondsInPhase() >= 5.0) {
                        runOnServer(mc.getIntegratedServer(), this.job.commands, true);
                        enter(Phase.COMMANDS);
                    }
                    break;
                case COMMANDS:
                    pinCamera(mc, false);
                    if (this.commandsDone >= 0) {
                        enter(Phase.SETTLE);
                    }
                    break;
                case SETTLE:
                    pinCamera(mc, false);
                    if (secondsInPhase() >= this.job.settleSeconds) {
                        int n = countNpcs(mc);
                        if (this.job.expectNpc < 0 || (n >= this.job.expectNpcMin && n <= this.job.expectNpc)) {
                            this.npcLoaded = n;
                            this.bytesAtWarmup = this.bytesIn.get();
                            enter(Phase.WARMUP);
                        } else if (System.nanoTime() - this.phaseStart > NPC_TIMEOUT_NS) {
                            this.npcLoaded = n;
                            fail("v klientu je " + n + " NPC-jev, pricakovano " + this.job.expectNpc);
                        }
                    }
                    break;
                case WARMUP:
                    pinCamera(mc, false);
                    if (secondsInPhase() >= this.job.warmupSeconds && ((this.job.headwearCheck && this.headwearCheck == null)
                            || (this.job.labelCheck && this.labelCheck == null)
                            || (this.job.impostorCheck && this.impostorCheck == null)
                            || (this.job.sceneCheck && this.sceneCheck == null)
                            || (this.job.instancingCheck && this.instancingCheck == null))) {
                        // M5-K K14b: preverba v naslednjem RenderWorldLastEvent, merjenje po njej.
                        this.headwearCheckPending = true;
                    } else if (secondsInPhase() >= this.job.warmupSeconds && this.job.farDrawCheck
                            && (this.farDraw == null || !this.farDraw.done)) {
                        // M5-V.5: A/B pikslov sonde v treh zaporednih slicicah (onRenderWorldLastFar).
                        if (this.farDraw == null) {
                            this.farDraw = new FarDrawCheck();
                            this.farDraw.start(mc);
                            mc.gameSettings.fovSetting = FarDrawCheck.FOV;
                            pinCamera(mc, false);
                            System.out.println("RWHARNESS-DALEC zacetek sonda=" + this.farDraw.probeId);
                        }
                    } else if (secondsInPhase() >= this.job.warmupSeconds
                            && (this.farDraw == null || System.nanoTime() - this.farDrawDoneNs >= 2000000000L)) {
                        this.npcLoaded = countNpcs(mc);
                        this.maxPosDrift = 0.0;
                        this.maxAngleDrift = 0.0;
                        long[] gc = gcTotals();
                        this.gcCount0 = gc[0];
                        this.gcMillis0 = gc[1];
                        this.frameCount = 0;
                        this.lastFrame = 0L;
                        this.lastSample = 0L;
                        this.tickCount = 0;
                        this.bytesAtMeasure = this.bytesIn.get();
                        this.farAtMeasure = FarClient.size();
                        this.rigFramesAtMeasure = rigFrames();
                        this.batchDrawsAtMeasure = NpcBatch.draws;
                        this.batchFallbacksAtMeasure = NpcBatch.fallbacks();
                        sceneCounters(this.sceneAtMeasure);
                        this.farBytesAtMeasure = FarClient.payloadBytes;
                        FarRender.resetStats();
                        this.measureStartNs = System.nanoTime();
                        if (this.job.sampleMs > 0) {
                            // ClientTickEvent tece na render niti, zato je currentThread() prava nit.
                            this.sampler = new StackSampler(Thread.currentThread(), this.job.sampleMs, 96);
                            this.sampler.start();
                        }
                        enter(Phase.MEASURE);
                    }
                    break;
                case MEASURE:
                    pinCamera(mc, true);
                    if (secondsInPhase() >= this.job.measureSeconds) {
                        this.measureEndNs = System.nanoTime();
                        this.bytesAtEnd = this.bytesIn.get();
                        this.farBytesAtEnd = FarClient.payloadBytes;
                        this.rigFramesAtEnd = rigFrames();
                        this.batchDrawsAtEnd = NpcBatch.draws;
                        this.batchFallbacksAtEnd = NpcBatch.fallbacks();
                        sceneCounters(this.sceneAtEnd);
                        if ((this.job.seamCheck || this.job.walk) && this.errors.isEmpty()) {
                            // M5-V.5: JSON merjenja zdaj; skripta ob fazi SEAM prebere streznik.
                            this.jsonBody = buildJson(mc, Phase.MEASURE);
                            if (this.job.seamCheck) {
                                this.seam = new FarDrawCheck.Seam(Math.min(384, (this.job.renderDistance - 1) * 16));
                                this.seam.deadHiddenAtStart = FarRender.deadHidden;
                                FarRender.trackIds = true;
                            }
                            // 5 s mirovanja: skripta v tem casu prebere streznik (merilno okno ostane mirno).
                            this.seamTick = -SEAM_HOLD_TICKS;
                            enter(Phase.SEAM);
                        } else if (!this.job.snaps.isEmpty() && this.errors.isEmpty()) {
                            // M5-V.8: posnetki ne spremenijo merjenja; skripta ob fazi SNAP prebere streznik.
                            this.jsonBody = buildJson(mc, Phase.MEASURE);
                            startSnaps(mc);
                        } else {
                            finish(mc);
                        }
                    }
                    break;
                case SEAM:
                    if (this.seamTick < 0) {
                        pinCamera(mc, false);
                        ++this.seamTick;
                    } else if (this.seamTick >= FarDrawCheck.Seam.ticks()) {
                        this.walkBytes1 = this.bytesIn.get();
                        this.walkFar1 = FarClient.payloadBytes;
                        this.walkNs1 = System.nanoTime();
                        if (!this.job.snaps.isEmpty() && this.errors.isEmpty()) {
                            // M5-V.8: brez sledenja prehodu (posnetki ne sodijo v V24).
                            FarRender.trackIds = false;
                            startSnaps(mc);
                        } else {
                            finish(mc);
                        }
                    } else {
                        if (this.seamTick == 0) {
                            this.walkBytes0 = this.bytesIn.get();
                            this.walkFar0 = FarClient.payloadBytes;
                            this.walkNs0 = System.nanoTime();
                        }
                        moveCamera(mc, FarDrawCheck.Seam.offset(this.seamTick++));
                    }
                    break;
                case SNAP:
                    pinCamera(mc, false);
                    break;
                case DONE:
                    if (this.exitPending && (this.exitReady || System.nanoTime() - this.phaseStart > EXIT_TIMEOUT_NS)) {
                        this.exitPending = false;
                        System.out.println("RWHARNESS-IZHOD " + (this.exitReady ? "signal" : "cas"));
                        mc.shutdown();
                    }
                    break;
                default:
                    break;
            }
        } catch (RuntimeException e) {
            fail("izjema v fazi " + this.phase + ": " + e);
        }
    }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent ev) {
        if (this.phase == Phase.SCENE && ev.getMessage() != null
                && ev.getMessage().getUnformattedText().contains(SCENE_MARKER)) {
            this.sceneReady = true;
        }
        if (this.exitPending && ev.getMessage() != null
                && ev.getMessage().getUnformattedText().contains(EXIT_MARKER)) {
            this.exitReady = true;
        }
    }

    /** M5-V.1: zicni bajti s streznika; prvi v cevovodu, torej pred razpakiranjem in razrezom paketov. */
    private void installByteCounter(Minecraft mc) {
        if (this.bytesInstalled) {
            return;
        }
        this.bytesInstalled = true;
        final AtomicLong counter = this.bytesIn;
        mc.getConnection().getNetworkManager().channel().pipeline().addFirst("rwharness_bytes", new ChannelInboundHandlerAdapter() {
            @Override
            public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
                if (msg instanceof ByteBuf) {
                    counter.addAndGet(((ByteBuf) msg).readableBytes());
                }
                ctx.fireChannelRead(msg);
            }
        });
    }

    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent ev) {
        if (!this.headwearCheckPending) {
            return;
        }
        this.headwearCheckPending = false;
        if (this.job.headwearCheck) {
            HeadwearCheck r = HeadwearCheck.run(Minecraft.getMinecraft(), ev.getPartialTicks());
            StringBuilder s = new StringBuilder();
            for (HeadwearCheck.Series x : r.series) {
                s.append(" | ").append(x);
            }
            System.out.println("RWHARNESS-POKRIVALO ok=" + r.ok() + " npc=" + r.npcs + " obcutljivost=" + r.sensitivity + s + " " + r.error);
            this.headwearCheck = r;
        }
        if (this.job.labelCheck) {
            LabelCheck r = LabelCheck.run(Minecraft.getMinecraft(), ev.getPartialTicks());
            StringBuilder s = new StringBuilder();
            for (LabelCheck.Series x : r.series) {
                s.append(" | ").append(x);
            }
            System.out.println("RWHARNESS-NAPISI ok=" + r.ok() + " npc=" + r.npcs + " vDometu=" + r.labelled + " obcutljivost=" + r.sensitivity + s + " " + r.error);
            this.labelCheck = r;
        }
        if (this.job.sceneCheck) {
            if (this.job.sceneReload) {
                Minecraft.getMinecraft().refreshResources();
            }
            SceneCheck r = SceneCheck.run(Minecraft.getMinecraft(), ev.getPartialTicks(), this.job.out.replaceAll("\\.json$", ""));
            System.out.println("RWHARNESS-SCENA ok=" + r.ok() + " npc=" + r.npcs + " zajetih=" + r.captured + " enot po originalu=" + r.live
                    + " | brez imen " + r.plain + " | z imeni " + r.names + " | ranjeni " + r.hurt + " | z nazivi " + r.titles + " | sum " + r.noise + " | kontrola " + r.control
                    + " | posamez " + r.singlesEqual + "/" + r.singles + " najslabsi " + r.worst + " | gl=" + r.glError
                    + " slike=" + r.images + " " + r.error);
            this.sceneCheck = r;
        }
        if (this.job.instancingCheck) {
            NpcBatchCheck r = NpcBatchCheck.run(Minecraft.getMinecraft(), ev.getPartialTicks(), this.job.out.replaceAll("\\.json$", ""));
            System.out.println("RWHARNESS-INSTANCING ok=" + r.ok() + " npc=" + r.npcs + " npcOk=" + r.npcPassed + " npcPadlih=" + r.npcFailed
                    + " | scena " + r.scene + " | poza " + r.poseControl + " | uv " + r.uvControl + " | najslabsi " + r.worst
                    + " | prvi padli " + r.firstFailed + " | gl=" + r.glError + " slike=" + r.images + " " + r.error);
            this.instancingCheck = r;
        }
        if (this.job.impostorCheck) {
            ImpostorCheck r = ImpostorCheck.run(Minecraft.getMinecraft());
            StringBuilder s = new StringBuilder();
            for (ImpostorCheck.Series x : r.series) {
                s.append(" | ").append(x);
            }
            System.out.println("RWHARNESS-IMPOSTOR ok=" + r.ok() + " videzov=" + r.series.size() + "/" + r.expected + " obcutljivost=" + r.sensitivity + s + " " + r.error);
            this.impostorCheck = r;
        }
    }

    /** M5-V.5: po izrisu L3 te slicice (rezerva FarRender ima najvisjo prednost). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onRenderWorldLastFar(RenderWorldLastEvent ev) {
        Minecraft mc = Minecraft.getMinecraft();
        if (this.farDraw != null && !this.farDraw.done) {
            this.farDraw.onFrame(mc);
            if (this.farDraw.done) {
                // Nazaj na FOV in kot merjenja; merjenje se zacne sele 2 s pozneje.
                mc.gameSettings.fovSetting = this.job.fov;
                this.farDrawDoneNs = System.nanoTime();
                System.out.println("RWHARNESS-DALEC ok=" + this.farDraw.ok() + " " + this.farDraw);
            }
        }
        if (this.phase == Phase.SEAM && this.seam != null) {
            this.seam.onFrame(mc);
        }
    }

    /** M5-V.5: zive entitete NPC, narisane v tej slicici (prehod cez mejo). */
    @SubscribeEvent
    public void onRenderLivingPost(RenderLivingEvent.Post<EntityLivingBase> ev) {
        if (this.phase == Phase.SEAM && this.seam != null && ev.getEntity() instanceof EntityNPCInterface) {
            this.seam.liveRendered.add(ev.getEntity().getEntityId());
        }
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent ev) {
        if (ev.phase == TickEvent.Phase.START && this.phase == Phase.SEAM && this.seam != null) {
            this.seam.liveRendered.clear();
            FarRender.DRAWN_IDS.clear();
        }
        if (ev.phase == TickEvent.Phase.END && this.phase == Phase.SNAP) {
            onSnapFrame(Minecraft.getMinecraft());
            return;
        }
        if (ev.phase != TickEvent.Phase.START || this.phase != Phase.MEASURE) {
            return;
        }
        long now = System.nanoTime();
        if (this.lastFrame != 0L && this.frameCount < MAX_FRAMES) {
            this.frames[this.frameCount++] = now - this.lastFrame;
        }
        this.lastFrame = now;
        if (now - this.lastSample >= 1000000000L) {
            this.lastSample = now;
            int r = renderedEntities(Minecraft.getMinecraft());
            if (r >= 0) {
                this.renderedMin = Math.min(this.renderedMin, r);
                this.renderedMax = Math.max(this.renderedMax, r);
                this.renderedSamples++;
                // Boj: NPC-ji umirajo, zato se upodobljeni primerjajo z zivimi v istem vzorcu.
                int alive = countNpcs(Minecraft.getMinecraft());
                this.aliveMin = Math.min(this.aliveMin, alive);
                if (alive > 0) {
                    this.renderedShareMin = Math.min(this.renderedShareMin, r / (double) alive);
                }
            }
        }
    }

    private void applySettings(Minecraft mc) {
        // Samo v pomnilniku: saveOptions() se ne klice, options.txt ostane.
        if (this.job.headwearSkip >= 0) {
            // M5-K K14b: klient in integrirani streznik si delita JVM in staticno polje.
            CustomNpcs.RwHeadwearSkip = this.job.headwearSkip;
        }
        if (this.job.labelCache >= 0) {
            CustomNpcs.RwLabelCache = this.job.labelCache;
        }
        if (this.job.lodStart >= 0) {
            CustomNpcs.RwLodStart = this.job.lodStart;
        }
        if (this.job.farView >= 0) {
            // M5-V.2: FarClient poslje HELLO v naslednjem ticku (nov svet z vklopljenim stikalom).
            CustomNpcs.RwFarView = this.job.farView;
        }
        if (this.job.impostorStart >= 0) {
            CustomNpcs.RwImpostorStart = this.job.impostorStart;
        }
        if (this.job.renderBox >= 0) {
            CustomNpcs.RwRenderBox = this.job.renderBox;
        }
        // M5-V.7: stevci L2 po posebnih NPC-jih (FarRender.resetStats jih ob zacetku merjenja pocisti).
        FarRender.specialPrefix = this.job.specialPrefix;
        mc.gameSettings.renderDistanceChunks = this.job.renderDistance;
        mc.gameSettings.enableVsync = false;
        mc.gameSettings.viewBobbing = false;
        mc.gameSettings.limitFramerate = 260; // 260 = neomejeno v 1.12
        mc.gameSettings.fovSetting = this.job.fov;
        // M5-K.1: s skritim GUI-jem vanilla ne narise nobenega imena (canRenderName -> isGuiEnabled).
        mc.gameSettings.hideGUI = this.job.hideGui;
        mc.gameSettings.showDebugInfo = false;
        mc.gameSettings.pauseOnLostFocus = false;
        org.lwjgl.opengl.Display.setVSyncEnabled(false);
        mc.renderGlobal.loadRenderers();
        if (this.job.renderWeight > 0.0) {
            // M5-V.1 varianta A: loadRenderers jo pravkar nastavi na RD / 8 (1..2,5).
            Entity.setRenderDistanceWeight(this.job.renderWeight);
        }
    }

    private void runOnServer(final MinecraftServer server, final List<String> cmds, final boolean signal) {
        server.addScheduledTask(new Runnable() {
            @Override
            public void run() {
                int n = 0;
                for (String c : cmds) {
                    int r = server.getCommandManager().executeCommand(server, c);
                    System.out.println("RWHARNESS-UKAZ " + r + " " + c);
                    n++;
                }
                if (signal) {
                    ClientHarness.this.commandsDone = n;
                }
            }
        });
    }

    private void pinCamera(Minecraft mc, boolean record) {
        Entity p = mc.player;
        if (p == null) {
            return;
        }
        if (record) {
            double dx = p.posX - this.job.camX;
            double dy = p.posY - this.job.camY;
            double dz = p.posZ - this.job.camZ;
            this.maxPosDrift = Math.max(this.maxPosDrift, Math.sqrt(dx * dx + dy * dy + dz * dz));
            float da = Math.abs(wrap(p.rotationYaw - this.job.camYaw)) + Math.abs(p.rotationPitch - this.job.camPitch);
            this.maxAngleDrift = Math.max(this.maxAngleDrift, da);
        }
        // M5-V.5: med preverbo vidnosti je kamera usmerjena v sondo (FarDrawCheck), polozaj ostane.
        boolean aim = this.farDraw != null && !this.farDraw.done;
        float yaw = aim ? this.farDraw.aimYaw : this.snapAim ? this.snapYaw : this.job.camYaw;
        float pitch = aim ? this.farDraw.aimPitch : this.snapAim ? this.snapPitch : this.job.camPitch;
        p.motionX = 0.0;
        p.motionY = 0.0;
        p.motionZ = 0.0;
        p.setPositionAndRotation(this.job.camX, this.job.camY, this.job.camZ, yaw, pitch);
        p.prevRotationYaw = yaw;
        p.prevRotationPitch = pitch;
    }

    /** M5-V.5: kamera {@code off} blokov nazaj od pribite tocke (vodoravno, nasproti pogleda), isti koti. */
    private void moveCamera(Minecraft mc, double off) {
        Entity p = mc.player;
        if (p == null) {
            return;
        }
        double yaw = Math.toRadians(this.job.camYaw);
        p.motionX = 0.0;
        p.motionY = 0.0;
        p.motionZ = 0.0;
        p.setPositionAndRotation(this.job.camX + Math.sin(yaw) * off, this.job.camY, this.job.camZ - Math.cos(yaw) * off,
                this.job.camYaw, this.job.camPitch);
        p.prevRotationYaw = this.job.camYaw;
        p.prevRotationPitch = this.job.camPitch;
    }

    private static float wrap(float a) {
        a %= 360.0f;
        if (a >= 180.0f) {
            a -= 360.0f;
        }
        if (a < -180.0f) {
            a += 360.0f;
        }
        return a;
    }

    private static int countNpcs(Minecraft mc) {
        int n = 0;
        for (Entity e : mc.world.loadedEntityList) {
            if (e instanceof EntityNPCInterface && !e.isDead) {
                n++;
            }
        }
        return n;
    }

    /** "E: 12/50, B: 0" → 12; -1, ce oblika ni znana. */
    static int renderedEntities(Minecraft mc) {
        return FrameStats.parseRendered(mc.renderGlobal.getDebugInfoEntities());
    }

    private static long[] gcTotals() {
        long c = 0L;
        long t = 0L;
        for (GarbageCollectorMXBean b : ManagementFactory.getGarbageCollectorMXBeans()) {
            c += Math.max(0L, b.getCollectionCount());
            t += Math.max(0L, b.getCollectionTime());
        }
        return new long[] {c, t};
    }

    private void fail(String why) {
        if (this.phase == Phase.SEAM && this.seam != null) {
            // M5-V.5: napaka prehoda je izid V24, merjenje je ze zapisano.
            this.seam.error = why;
            System.out.println("RWHARNESS-NAPAKA prehod: " + why);
            finish(Minecraft.getMinecraft());
            return;
        }
        this.errors.add(why);
        System.out.println("RWHARNESS-NAPAKA " + why);
        finish(Minecraft.getMinecraft());
    }

    private void finish(Minecraft mc) {
        if (this.phase == Phase.DONE) {
            return;
        }
        Phase reached = this.phase == Phase.SEAM || this.phase == Phase.SNAP ? Phase.MEASURE : this.phase;
        this.snapAim = false;
        FarRender.trackIds = false;
        if (this.seam != null) {
            this.seam.deadHidden = FarRender.deadHidden - this.seam.deadHiddenAtStart;
            System.out.println("RWHARNESS-SIV ok=" + this.seam.ok() + " " + this.seam);
        }
        enter(Phase.DONE);
        if (this.sampler != null) {
            this.sampler.stop();
            try {
                this.sampler.writeFolded(new File(this.job.out.replaceAll("\\.json$", "") + "-skladi.txt"));
            } catch (Exception e) {
                this.errors.add("zapis skladov: " + e);
            }
        }
        try {
            writeJson(mc, reached);
            System.out.println("RWHARNESS-KONEC " + this.job.out);
        } catch (Exception e) {
            System.out.println("RWHARNESS-NAPAKA zapis " + this.job.out + ": " + e);
        }
        if (this.job.connectHost != null && reached == Phase.MEASURE && this.errors.isEmpty()) {
            this.exitPending = true;
            System.out.println("RWHARNESS-CAKAM " + EXIT_MARKER);
            return;
        }
        mc.shutdown();
    }

    private static int rigFrames() {
        return CustomNpcs.RwAnimCore == 1 ? noppes.npcs.rework.rig.client.RigClient.frames : 0;
    }

    private void writeJson(Minecraft mc, Phase reached) throws Exception {
        StringBuilder b = new StringBuilder(this.jsonBody != null ? this.jsonBody : buildJson(mc, reached));
        FarDrawCheck.Seam sm = this.seam;
        num(b, "sivPreverba", sm == null ? -1 : (sm.ok() ? 1 : 0));
        if (sm != null) {
            num(b, "sivSlicic", sm.frames);
            num(b, "sivVrzeli", sm.gaps);
            num(b, "sivZivDoImpostorja", sm.liveToImpostor);
            num(b, "sivImpostorDoZivega", sm.impostorToLive);
            num(b, "sivDvojnih", sm.doubles);
            num(b, "sivIzPasu", sm.leftBand);
            num(b, "sivIzvenFrustuma", sm.culledExcused);
            num(b, "sivNajvecNarisanih", sm.maxWatched);
            kv(b, "sivOpis", sm.toString());
        }
        boolean walked = this.walkNs1 > this.walkNs0 && this.walkBytes0 >= 0L;
        num(b, "hojaPreverba", walked ? 1 : 0);
        if (walked) {
            double ws = (this.walkNs1 - this.walkNs0) / 1.0e9;
            num(b, "hojaSekund", ws);
            num(b, "hojaBajtov", this.walkBytes1 - this.walkBytes0);
            num(b, "hojaBajtovNaS", (this.walkBytes1 - this.walkBytes0) / ws);
            num(b, "hojaFarBajtov", this.walkFar1 - this.walkFar0);
            num(b, "hojaFarBajtovNaS", (this.walkFar1 - this.walkFar0) / ws);
        }
        num(b, "posnetkov", this.snapFiles.size());
        kv(b, "posnetki", String.join(";", this.snapFiles));
        kv(b, "posnetkiNapake", this.snapErrors);
        b.append("  \"cam\": [").append(this.job.camX).append(", ").append(this.job.camY).append(", ")
                .append(this.job.camZ).append(", ").append(this.job.camYaw).append(", ").append(this.job.camPitch).append("]\n");
        b.append("}\n");
        File out = new File(this.job.out);
        File tmp = new File(out.getPath() + ".tmp");
        if (out.getParentFile() != null) {
            out.getParentFile().mkdirs();
        }
        Writer w = new OutputStreamWriter(new FileOutputStream(tmp), StandardCharsets.UTF_8);
        try {
            w.write(b.toString());
        } finally {
            w.close();
        }
        if (out.exists() && !out.delete()) {
            throw new IllegalStateException("ne morem prepisati " + out);
        }
        if (!tmp.renameTo(out)) {
            throw new IllegalStateException("ne morem preimenovati " + tmp);
        }
    }

    /** JSON brez sklepne vrstice {@code cam} (M5-V.5: polja prehoda cez mejo se dodajo za njim). */
    private String buildJson(Minecraft mc, Phase reached) {
        FrameStats st = FrameStats.of(this.frames, this.frameCount);
        long[] gc = gcTotals();
        double serverMs = -1.0;
        MinecraftServer srv = mc.getIntegratedServer();
        if (srv != null) {
            long s = 0L;
            for (long v : srv.tickTimeArray) {
                s += v;
            }
            serverMs = s / (double) srv.tickTimeArray.length / 1.0e6;
        }
        StringBuilder b = new StringBuilder();
        b.append("{\n");
        kv(b, "harness", "M5-K.0");
        kv(b, "svet", this.job.world);
        kv(b, "faza", reached.name());
        b.append("  \"napake\": [");
        for (int i = 0; i < this.errors.size(); i++) {
            b.append(i == 0 ? "" : ", ").append('"').append(esc(this.errors.get(i))).append('"');
        }
        b.append("],\n");
        num(b, "pricakovanoNpc", this.job.expectNpc);
        num(b, "npcVKlientu", this.npcLoaded);
        num(b, "upodobljenoMin", this.renderedSamples == 0 ? -1 : this.renderedMin);
        num(b, "upodobljenoMax", this.renderedMax);
        num(b, "upodobljenoVzorcev", this.renderedSamples);
        num(b, "zivihMin", this.renderedSamples == 0 ? -1 : this.aliveMin);
        num(b, "upodobljenoDelezMin", this.renderedShareMin == Double.MAX_VALUE ? -1.0 : this.renderedShareMin);
        num(b, "slicic", st.count);
        num(b, "sekundMerjenja", (this.measureEndNs - this.measureStartNs) / 1.0e9);
        num(b, "frameMsP50", st.p50 / 1.0e6);
        num(b, "frameMsP95", st.p95 / 1.0e6);
        num(b, "frameMsP99", st.p99 / 1.0e6);
        num(b, "frameMsMax", st.max / 1.0e6);
        num(b, "fps", st.fps);
        num(b, "fpsLow1", st.low1);
        num(b, "fpsLow01", st.low01);
        num(b, "gcStevilo", gc[0] - this.gcCount0);
        num(b, "gcMs", gc[1] - this.gcMillis0);
        num(b, "kameraOdmikPoz", this.maxPosDrift);
        num(b, "kameraOdmikKot", this.maxAngleDrift);
        num(b, "integriraniStreznikMsPovp", serverMs);
        kv(b, "povezava", this.job.connectHost == null ? "integrirani" : this.job.connectHost + ":" + this.job.connectPort);
        FrameStats tk = FrameStats.of(this.ticks, this.tickCount);
        num(b, "klientTickov", tk.count);
        num(b, "klientTickMsP50", tk.p50 / 1.0e6);
        num(b, "klientTickMsP95", tk.p95 / 1.0e6);
        num(b, "klientTickMsP99", tk.p99 / 1.0e6);
        num(b, "klientTickMsMax", tk.max / 1.0e6);
        num(b, "bajtovPredMeritvijo", this.bytesAtWarmup);
        boolean bytesOk = this.bytesAtEnd >= 0L && this.bytesAtMeasure >= 0L;
        num(b, "bajtovMeritev", bytesOk ? this.bytesAtEnd - this.bytesAtMeasure : -1L);
        double measured = (this.measureEndNs - this.measureStartNs) / 1.0e9;
        num(b, "bajtovNaS", bytesOk && measured > 0.0 ? (this.bytesAtEnd - this.bytesAtMeasure) / measured : -1.0);
        num(b, "renderWeight", Entity.getRenderDistanceWeight());
        num(b, "renderWeightPonastavitev", this.renderWeightResets);
        num(b, "renderWeightPonastavitevMeritev", this.renderWeightResetsMeasure);
        num(b, "renderDistance", mc.gameSettings.renderDistanceChunks);
        num(b, "fov", mc.gameSettings.fovSetting);
        num(b, "vsync", mc.gameSettings.enableVsync ? 1 : 0);
        num(b, "limitFramerate", mc.gameSettings.limitFramerate);
        num(b, "hideGui", mc.gameSettings.hideGUI ? 1 : 0);
        num(b, "vzorcevSklada", this.sampler == null ? 0 : this.sampler.samples());
        num(b, "vzorcevSkladaRunnable", this.sampler == null ? 0 : this.sampler.samplesInState(Thread.State.RUNNABLE));
        num(b, "vzorcevalnikUsNaVzorec", this.sampler == null ? 0.0 : this.sampler.avgCostMicros());
        num(b, "rwHeadwearSkip", CustomNpcs.RwHeadwearSkip);
        num(b, "pokrivaloIzrisov", HeadwearSkip.draws);
        num(b, "pokrivaloOriginal", HeadwearSkip.fallbacks);
        num(b, "pokrivaloOriginalStanje", HeadwearSkip.stateFallbacks);
        num(b, "pokrivaloAnaliz", HeadwearSkip.analyses);
        num(b, "pokrivaloDelovNic", HeadwearSkip.partsNone);
        num(b, "pokrivaloDelovNekaj", HeadwearSkip.partsSome);
        num(b, "pokrivaloDelovVse", HeadwearSkip.partsAll);
        num(b, "rwLodStart", CustomNpcs.RwLodStart);
        num(b, "lodDalec", Lod.farDraws);
        num(b, "lodBlizu", Lod.nearDraws);
        num(b, "rwFarView", CustomNpcs.RwFarView);
        num(b, "farHello", FarClient.hellos);
        num(b, "farVKlientuZacetek", this.farAtMeasure);
        num(b, "farVKlientu", FarClient.size());
        num(b, "farSporocil", FarClient.messages);
        num(b, "farVnosov", FarClient.upserts);
        num(b, "farOdstranitev", FarClient.removes);
        num(b, "farBajtov", FarClient.payloadBytes);
        num(b, "farBajtovMeritev", this.farBytesAtEnd >= 0 ? this.farBytesAtEnd - this.farBytesAtMeasure : -1L);
        num(b, "farVidezov", FarClient.looks());
        num(b, "farVidezZahtev", FarClient.lookReqIds);
        num(b, "farVidezOdgovorov", FarClient.lookReplies);
        num(b, "farVidezNapak", FarClient.lookErrors);
        num(b, "farBrezVideza", FarClient.missingLooks());
        num(b, "impPeceno", ImpostorBaker.baked);
        num(b, "impVAtlasu", ImpostorBaker.inAtlas());
        num(b, "impBrezPeke", ImpostorBaker.missing());
        num(b, "impNapak", ImpostorBaker.failures);
        num(b, "impOdlozenih", ImpostorBaker.deferred);
        num(b, "impObrezanih", ImpostorBaker.clipped);
        num(b, "impPonovitev", ImpostorBaker.retries);
        num(b, "impIzrinjenih", ImpostorBaker.evictions());
        num(b, "impBrezFbo", ImpostorBaker.noFbo ? 1 : 0);
        num(b, "impPekaMsPovp", ImpostorBaker.baked > 0 ? ImpostorBaker.bakeNs / 1.0e6 / ImpostorBaker.baked : -1.0);
        num(b, "impPekaMsMax", ImpostorBaker.bakeNsMax / 1.0e6);
        // M5-V.8: stranica atlasa (VRAM = vsota stopenj mipmap x 4 B + FBO peke ImpostorBaker.FB_W x FB_H).
        num(b, "impAtlasStran", ImpostorBaker.current() == null ? -1 : ImpostorBaker.current().size);
        // M5-V.5: izris L3 v merilnem oknu (FarRender.resetStats ob zacetku merjenja).
        num(b, "farPoseg", RenderEntitiesPatch.patched() ? 1 : 0);
        num(b, "farIzrisSlicic", FarRender.statFrames);
        num(b, "farIzrisRezerva", FarRender.statFallback);
        num(b, "farIzrisNarisanihMin", FarRender.statFrames == 0 ? -1 : FarRender.statDrawnMin);
        num(b, "farIzrisNarisanihMax", FarRender.statDrawnMax);
        num(b, "farIzrisZivihMax", FarRender.statLiveMax);
        num(b, "farIzrisIzvenFrustumaMax", FarRender.statCulledMax);
        num(b, "farIzrisBrezPekeMax", FarRender.statUnbakedMax);
        num(b, "farIzrisNajdlje", FarRender.statMaxDist);
        num(b, "farIzrisUsPovp", FarRender.statFrames == 0 ? -1.0 : FarRender.statNs / 1000.0 / FarRender.statFrames);
        num(b, "farIzrisUsMax", FarRender.statNsMax / 1000.0);
        // M5-V.6: L2 v merilnem oknu (FarRender.resetStats ob zacetku merjenja).
        num(b, "rwImpostorStart", CustomNpcs.RwImpostorStart);
        num(b, "l2NarisanihMin", FarRender.statFrames == 0 ? -1 : FarRender.statL2Min);
        num(b, "l2NarisanihMax", FarRender.statL2Max);
        num(b, "l2IzvenDometaMax", FarRender.statL2RangeMax);
        num(b, "l2Preklicev", FarRender.statL2Cancelled);
        num(b, "l2BrezPeke", FarRender.statL2Unbaked);
        num(b, "l2Videzov", FarRender.l2Hashes);
        num(b, "l2VidezNapak", FarRender.l2HashErrors);
        // M5-V.7: zdruzljivost (OptiFine/senčila) in posebni NPC-ji.
        num(b, "rwFarShaders", CustomNpcs.RwFarShaders);
        num(b, "farOptifine", FarCompat.optifine() ? 1 : 0);
        num(b, "farSencila", FarCompat.shaderPack() ? 1 : 0);
        num(b, "farSencilaIzklop", FarCompat.offFrames);
        num(b, "farSencniPreskok", FarCompat.shadowSkips);
        num(b, "impPrenosCakanj", ImpostorBaker.downloadWaits);
        kv(b, "posebni", FarRender.specialSummary(mc.world));
        // M5-K K12: okvir upodobitve ob koncu merjenja (vsi NPC-ji v svetu klienta).
        // M16.5: rig izrisi v merilnem oknu (RigClient steje en izris na NPC na sliko).
        num(b, "rwAnimCore", CustomNpcs.RwAnimCore);
        num(b, "rigIzrisovMeritev", this.rigFramesAtEnd >= 0 && this.rigFramesAtMeasure >= 0 ? this.rigFramesAtEnd - this.rigFramesAtMeasure : -1);
        // M14.2: one-draw NPC model; draws and fallbacks inside the measurement window.
        num(b, "rwNpcInstancing", CustomNpcs.RwNpcInstancing);
        num(b, "instancingIzrisov", this.batchDrawsAtEnd - this.batchDrawsAtMeasure);
        StringBuilder fbs = new StringBuilder();
        long fbTotal = 0;
        for (int i = 0; i < NpcBatch.REASONS.length; i++) {
            long d = this.batchFallbacksAtEnd[i] - this.batchFallbacksAtMeasure[i];
            fbTotal += d;
            if (d != 0) {
                fbs.append(fbs.length() == 0 ? "" : ",").append(NpcBatch.REASONS[i]).append('=').append(d);
            }
        }
        num(b, "instancingRezerv", fbTotal);
        kv(b, "instancingRezerveRazlogi", fbs.length() == 0 ? "none" : fbs.toString());
        num(b, "instancingZivih", NpcBatch.live());
        num(b, "rwGearLodStart", noppes.npcs.CustomNpcs.RwGearLodStart);
        num(b, "rwGearLodMode", noppes.npcs.CustomNpcs.RwGearLodMode);
        num(b, "opremaLodIzrisov", noppes.npcs.rework.render.GearLod.farDraws);
        num(b, "opremaLodSlojev", noppes.npcs.rework.render.GearLod.skippedLayers);
        num(b, "instancingProgram", NpcBatch.programReady() ? 1 : 0);
        num(b, "instancingGlNapaka", GL11.glGetError());
        NpcBatchCheck ncheck = this.instancingCheck;
        num(b, "instancingPreverba", ncheck == null ? -1 : (ncheck.ok() ? 1 : 0));
        if (ncheck != null) {
            num(b, "instancingNpc", ncheck.npcs);
            num(b, "instancingNpcOk", ncheck.npcPassed);
            num(b, "instancingNpcPadlih", ncheck.npcFailed);
            kv(b, "instancingScena", String.valueOf(ncheck.scene));
            kv(b, "instancingPoza", String.valueOf(ncheck.poseControl));
            kv(b, "instancingUv", String.valueOf(ncheck.uvControl));
            kv(b, "instancingNajslabsi", ncheck.worst);
            kv(b, "instancingPrviPadli", ncheck.firstFailed);
            kv(b, "instancingSlike", ncheck.images);
            kv(b, "instancingNapaka", ncheck.error);
        }
        // M17: the NPC scene; everything per measurement window except the last frame's sizes.
        long[] sc = new long[this.sceneAtEnd.length];
        for (int i = 0; i < sc.length; i++) {
            sc[i] = this.sceneAtEnd[i] - this.sceneAtMeasure[i];
        }
        num(b, "rwNpcScene", CustomNpcs.RwNpcScene);
        num(b, "scenaPripravljena", NpcScene.ready() ? 1 : 0);
        num(b, "scenaSlicic", sc[0]);
        num(b, "scenaNpc", sc[1]);
        num(b, "scenaNpcOriginal", sc[2]);
        num(b, "scenaEnotOriginal", sc[3]);
        num(b, "scenaKosovNaSliko", sc[0] == 0 ? 0 : sc[4] / (double) sc[0]);
        num(b, "scenaKlicevNaSliko", sc[0] == 0 ? 0 : sc[5] / (double) sc[0]);
        num(b, "scenaIzrisUs", sc[0] == 0 ? 0 : sc[6] / 1000.0 / sc[0]);
        num(b, "scenaMrez", NpcScene.meshes());
        num(b, "scenaOglisc", NpcScene.meshVertices());
        kv(b, "scenaZavrnjeno", NpcScene.refusedText());
        kv(b, "scenaPrekinjeno", NpcScene.abortText());
        kv(b, "scenaZapisi", NpcScene.listText());
        SceneCheck scene = this.sceneCheck;
        num(b, "scenaPreverba", scene == null ? -1 : (scene.ok() ? 1 : 0));
        if (scene != null) {
            kv(b, "scenaBrezImen", String.valueOf(scene.plain));
            kv(b, "scenaZImeni", String.valueOf(scene.names));
            kv(b, "scenaRanjeni", String.valueOf(scene.hurt));
            kv(b, "scenaKontrola", String.valueOf(scene.control));
            kv(b, "scenaOblacek", String.valueOf(scene.bubbles));
            num(b, "scenaSencnih", scene.shadows);
            num(b, "scenaZajetih", scene.captured);
            num(b, "scenaZivih", scene.live);
            num(b, "scenaSijaj", scene.glint ? 1 : 0);
            kv(b, "scenaSum", scene.noise + " (premiki:" + scene.noises + ")");
            kv(b, "scenaZNazivi", String.valueOf(scene.titles));
            kv(b, "scenaPosamez", scene.singlesEqual + "/" + scene.singles);
            kv(b, "scenaNajslabsi", scene.worst);
            kv(b, "scenaSlike", scene.images);
            kv(b, "scenaNapaka", scene.error);
            num(b, "scenaGlNapaka", scene.glError);
        }
        num(b, "rwRenderBox", CustomNpcs.RwRenderBox);
        kv(b, "okvir", RenderBoxAudit.summary(mc.world, mc.getRenderViewEntity(), FarRender.specialPrefix));
        FarDrawCheck fd = this.farDraw;
        num(b, "dalecPreverba", fd == null ? -1 : (fd.ok() ? 1 : 0));
        if (fd != null) {
            num(b, "dalecRazdalja", fd.probeDist);
            num(b, "dalecSpremenjenih", fd.changed);
            num(b, "dalecNajvecRazlika", fd.maxDiff);
            num(b, "dalecKontrola", fd.control);
            num(b, "dalecPoskusov", fd.attempts);
            kv(b, "dalecOpis", fd.toString());
        }
        ImpostorCheck ic = this.impostorCheck;
        num(b, "impPreverba", ic == null ? -1 : (ic.ok() ? 1 : 0));
        if (ic != null) {
            num(b, "impVidezov", ic.series.size());
            num(b, "impObcutljivost", ic.sensitivity);
            StringBuilder is = new StringBuilder();
            for (ImpostorCheck.Series x : ic.series) {
                is.append(is.length() == 0 ? "" : " | ").append(x);
            }
            kv(b, "impSerije", is.toString());
            kv(b, "impNapaka", ic.error);
        }
        num(b, "rwLabelCache", CustomNpcs.RwLabelCache);
        num(b, "napisiZListom", LabelCache.drawsList);
        num(b, "napisiOriginal", LabelCache.drawsOriginal);
        num(b, "napisiPrevodov", LabelCache.compiles);
        LabelCheck lc = this.labelCheck;
        num(b, "napisiPreverba", lc == null ? -1 : (lc.ok() ? 1 : 0));
        if (lc != null) {
            num(b, "napisiNpc", lc.npcs);
            num(b, "napisiVDometu", lc.labelled);
            num(b, "napisiObcutljivost", lc.sensitivity);
            StringBuilder ls = new StringBuilder();
            for (LabelCheck.Series x : lc.series) {
                ls.append(ls.length() == 0 ? "" : " | ").append(x);
            }
            kv(b, "napisiSerije", ls.toString());
            kv(b, "napisiNapaka", lc.error);
        }
        HeadwearCheck hc = this.headwearCheck;
        num(b, "pokrivaloPreverba", hc == null ? -1 : (hc.ok() ? 1 : 0));
        if (hc != null) {
            num(b, "pokrivaloNpc", hc.npcs);
            num(b, "pokrivaloObcutljivost", hc.sensitivity);
            StringBuilder s = new StringBuilder();
            for (HeadwearCheck.Series x : hc.series) {
                s.append(s.length() == 0 ? "" : " | ").append(x);
            }
            kv(b, "pokrivaloSerije", s.toString());
            kv(b, "pokrivaloNapaka", hc.error);
        }
        num(b, "sirina", mc.displayWidth);
        num(b, "visina", mc.displayHeight);
        num(b, "heapMaxMb", Runtime.getRuntime().maxMemory() / (1024L * 1024L));
        return b.toString();
    }

    /** M5-V.8: zacetek posnetkov (kamera na mestu merjenja, usmerjena v prvi cilj). */
    private void startSnaps(Minecraft mc) {
        this.snapIndex = 0;
        this.snapShot = 0;
        aimSnap(mc);
        enter(Phase.SNAP);
    }

    private void aimSnap(Minecraft mc) {
        double[] t = this.job.snaps.get(this.snapIndex);
        double eye = mc.player == null ? 1.62 : mc.player.getEyeHeight();
        double dx = t[1] - this.job.camX;
        double dy = t[2] - (this.job.camY + eye);
        double dz = t[3] - this.job.camZ;
        this.snapYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        this.snapPitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        this.snapAim = true;
        mc.gameSettings.fovSetting = this.snapShot == 0 ? this.job.fov : SNAP_ZOOM_FOV;
        this.snapWait = 0;
        pinCamera(mc, false);
    }

    /** Konec slicice v fazi SNAP: po {@link #SNAP_FRAMES} slicicah preberi framebuffer in shrani PNG. */
    private void onSnapFrame(Minecraft mc) {
        if (++this.snapWait < SNAP_FRAMES) {
            return;
        }
        double[] t = this.job.snaps.get(this.snapIndex);
        int fov = Math.round(mc.gameSettings.fovSetting);
        File f = new File(this.job.out.replaceAll("\\.json$", "") + "-posnetek-" + (int) t[0] + "-fov" + fov + ".png");
        try {
            writeFrame(mc, f);
            this.snapFiles.add(f.getName());
            System.out.println("RWHARNESS-POSNETEK " + f.getName());
        } catch (Exception e) {
            this.snapErrors += (this.snapErrors.isEmpty() ? "" : "; ") + f.getName() + ": " + e;
        }
        if (++this.snapShot > 1) {
            this.snapShot = 0;
            ++this.snapIndex;
        }
        if (this.snapIndex >= this.job.snaps.size()) {
            mc.gameSettings.fovSetting = this.job.fov;
            finish(mc);
            return;
        }
        aimSnap(mc);
    }

    /** Celotna slicica iz glavnega framebufferja (konec RenderTickEvent: svet in GUI sta narisana) v PNG. */
    private static void writeFrame(Minecraft mc, File f) throws Exception {
        Framebuffer fb = mc.getFramebuffer();
        int w = fb.framebufferWidth;
        int h = fb.framebufferHeight;
        fb.bindFramebuffer(false);
        IntBuffer buf = BufferUtils.createIntBuffer(w * h);
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 4);
        GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, 0);
        GL11.glReadPixels(0, 0, w, h, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, buf);
        int[] px = new int[w * h];
        buf.get(px);
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; ++y) {
            for (int x = 0; x < w; ++x) {
                img.setRGB(x, h - 1 - y, px[y * w + x] & 0xFFFFFF);
            }
        }
        if (f.getParentFile() != null) {
            f.getParentFile().mkdirs();
        }
        ImageIO.write(img, "png", f);
    }

    private static void kv(StringBuilder b, String k, String v) {
        b.append("  \"").append(k).append("\": \"").append(esc(v)).append("\",\n");
    }

    private static void num(StringBuilder b, String k, double v) {
        b.append("  \"").append(k).append("\": ").append(String.format(Locale.ROOT, "%.4f", v)).append(",\n");
    }

    private static void num(StringBuilder b, String k, long v) {
        b.append("  \"").append(k).append("\": ").append(v).append(",\n");
    }

    private static String esc(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
