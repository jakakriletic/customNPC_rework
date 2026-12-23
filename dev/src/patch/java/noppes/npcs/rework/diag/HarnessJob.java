package noppes.npcs.rework.diag;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

/**
 * Navodilo za klientski harness (M5-K.0). Datoteko zapise {@code k-run.ps1}, klient jo dobi
 * prek {@code -Drwharness=<pot>}; brez lastnosti harness ne obstaja.
 *
 * <pre>
 * world=rwk-idle-200          mapa v saves/
 * createSeed=customnpc-rework ce svet se nima level.dat: nov FLAT svet s tem semenom (kot server.properties)
 * cmd.1=noppes slay npcs 2000 ukazi na integriranem strezniku (konzola), po vrsti od 1
 * expectNpc=200               toliko NPC-jev mora biti nalozenih v klientu
 * expectNpcMin=180            (boj) dovolj je toliko; brez kljuca natancno expectNpc
 * cam=60.5,12,-30,0,30        x,y,z,yaw,pitch (igralec v nacinu spectator)
 * renderDistance=8            chunki
 * fov=70
 * hideGui=0                   1 = F1 (brez HUD-a); v 1.12 to skrije tudi imena nad NPC-ji
 *                             ({@code RenderLivingBase.canRenderName} zahteva {@code isGuiEnabled}), zato privzeto 0
 * headwearSkip=-1             M5-K K14b: &gt;= 0 = ob vstopu nastavi {@code CustomNpcs.RwHeadwearSkip} (klient in
 *                             integrirani streznik si delita JVM); -1 = pusti nastavitev iz CustomNpcs.cfg
 * headwearCheck=0             M5-K K14b: 1 = po ogrevanju primerjaj piksle in globino z RwHeadwearSkip 0 in 1
 *                             ({@link HeadwearCheck}); izid v JSON
 * sceneCheck=0               M17: 1 = po ogrevanju primerjaj sliko RwNpcScene 0/1/0 ({@link SceneCheck}); izid v JSON;
 *                            2 = prej se znova nalozi vse vire (kot F3+T), da se izmeri slika po izgubi tekstur
 * instancingCheck=0           M14.2: 1 = po ogrevanju primerjaj sliko RwNpcInstancing 0/1/0 ({@link NpcBatchCheck}); izid v JSON
 * labelCache=-1               M5-K K4: &gt;= 0 = ob vstopu nastavi {@code CustomNpcs.RwLabelCache}; -1 = iz konfiguracije
 * labelCheck=0                M5-K K4: 1 = po ogrevanju primerjaj piksle in globino z RwLabelCache 0 in 1 ({@link LabelCheck})
 * lodStart=-1                 M5-K K5: &gt;= 0 = ob vstopu nastavi {@code CustomNpcs.RwLodStart} (bloki, 0 = original); -1 = iz konfiguracije
 * farView=-1                 M5-V.2: &gt;= 0 = ob vstopu nastavi {@code CustomNpcs.RwFarView} (klient: 1 = HELLO na kanalu rwfar,
 *                             shramba nadomestkov); -1 = iz konfiguracije
 * impostorStart=-1           M5-V.6: &gt;= 0 = ob vstopu nastavi {@code CustomNpcs.RwImpostorStart} (bloki, prag L2 pri
 *                             farView=2); -1 = iz konfiguracije
 * renderBox=-1               M5-K K12: &gt;= 0 = ob vstopu nastavi {@code CustomNpcs.RwRenderBox} (0 = hitbox, 1 = okvir modela);
 *                             -1 = iz konfiguracije
 * specialPrefix=             M5-V.7: neprazno = med merjenjem stej izrise L2 po NPC-jih, katerih ime se zacne s to predpono
 *                             ({@code FarRender.SPECIAL}, posebni NPC-ji); izid v JSON ({@code posebni})
 * impostorCheck=0             M5-V.4: 1 = po ogrevanju speci testne videze in primerjaj piksle impostor - model pri 56 blokih
 *                             ({@link ImpostorCheck}); potrebuje opis videza s kanala rwfar (farView=1)
 * farDrawCheck=0              M5-V.5: 1 = po ogrevanju A/B pikslov najbolj oddaljenega nadomestka v pravi slicici
 *                             (izris L3 vklopljen / izklopljen / vklopljen; {@link FarDrawCheck})
 * seamCheck=0                 M5-V.5: 1 = po merjenju kamera hodi nazaj in naprej cez mejo sledilnika; vsako slicico se
 *                             preveri, da je vsak prej viden NPC narisan kot ziva entiteta ali impostor ({@link FarDrawCheck.Seam})
 * walk=0                      M5-V.8: 1 = po merjenju ista hoja kamere kot pri seamCheck tudi brez preverbe (A/B z originalom);
 *                             zicni in rwfar bajti med hojo v JSON ({@code hoja*})
 * snap.1=64,0.5,4.9,2936.5    M5-V.8: po merjenju (in hoji) kamera z mesta {@code cam} pogleda v tocko x,y,z in shrani posnetek
 *                             slicice pri FOV merjenja in pri FOV 10 ({@code out} brez .json + -posnetek-&lt;oznaka&gt;-fov&lt;f&gt;.png);
 *                             oznaka (prvo polje) je celo stevilo, po vrsti od 1
 * connect=127.0.0.1:25565     M5-V.1: namesto integriranega sveta se poveze na dedicirani streznik; ukazov cmd.* ne
 *                             izvaja (prizorisce postavi skripta prek konzole) in pred stetjem NPC-jev caka na
 *                             sporocilo {@code RWHARNESS-SCENA} v klepetu
 * renderWeight=0              M5-V.1 (varianta A): &gt; 0 = po nalaganju rendererjev {@code Entity.setRenderDistanceWeight};
 *                             0 = vanilla ({@code RD / 8}, omejeno na 1..2,5)
 * sampleMs=0                 M5-K.1: &gt; 0 = med merjenjem vzorci sklad render niti vsakih toliko ms
 *                             ({@link StackSampler}); izhod {@code out} s koncnico -skladi.txt
 * settle=5                  s po ukazih, preden se steje NPC-je
 * warmup=30                   s ogrevanja
 * measure=60                  s belezenja
 * out=C:/.../k-idle-200.json
 * </pre>
 *
 * Brez Minecraft tipov, testljivo brez klienta.
 */
public final class HarnessJob {
    public final String world;
    public final String createSeed;
    public final List<String> commands;
    public final int expectNpc;
    /** Spodnja meja za boj, kjer NPC-ji ze med umiritvijo umirajo; privzeto = expectNpc (natancno). */
    public final int expectNpcMin;
    public final double camX;
    public final double camY;
    public final double camZ;
    public final float camYaw;
    public final float camPitch;
    public final int renderDistance;
    public final float fov;
    /** M5-K.1: F1 skrije tudi imena NPC-jev; M5-K.0 je meril s skritim GUI-jem (brez imen). */
    public final boolean hideGui;
    /** M5-K.1: interval vzorcevalnika sklada render niti v ms, 0 = izklopljen. */
    public final int sampleMs;
    /** M5-K K14b: RwHeadwearSkip za zagon, -1 = iz konfiguracije. */
    public final int headwearSkip;
    /** M5-K K14b: preverba enakosti slike pokrivala po ogrevanju. */
    public final boolean headwearCheck;
    /** M14.2: A/B/A2 image proof of the one-draw NPC model ({@link NpcBatchCheck}). */
    public final boolean instancingCheck;
    public final boolean sceneCheck, sceneReload;
    /** M5-K K4: RwLabelCache za zagon, -1 = iz konfiguracije. */
    public final int labelCache;
    /** M5-K K4: preverba enakosti slike napisov po ogrevanju. */
    public final boolean labelCheck;
    /** M5-K K5: RwLodStart za zagon (bloki), -1 = iz konfiguracije. */
    public final int lodStart;
    /** M5-V.2: RwFarView za zagon (klient), -1 = iz konfiguracije. */
    public final int farView;
    /** M5-V.6: RwImpostorStart za zagon (bloki), -1 = iz konfiguracije. */
    public final int impostorStart;
    /** M5-K K12: RwRenderBox za zagon, -1 = iz konfiguracije. */
    public final int renderBox;
    /** M5-V.7: predpona imen posebnih NPC-jev za stevce L2 ali {@code null}. */
    public final String specialPrefix;
    /** M5-V.4: primerjava pikslov impostor - model ({@link ImpostorCheck}). */
    public final boolean impostorCheck;
    /** M5-V.5: A/B pikslov izrisa L3 v pravi slicici ({@link FarDrawCheck}). */
    public final boolean farDrawCheck;
    /** M5-V.5: prehod cez mejo sledilnika po merjenju ({@link FarDrawCheck.Seam}). */
    public final boolean seamCheck;
    /** M5-V.8: hoja kamere po merjenju tudi brez preverbe prehoda. */
    public final boolean walk;
    /** M5-V.8: posnetki po merjenju, vsak {@code {oznaka, x, y, z}}. */
    public final List<double[]> snaps;
    /** M5-V.1: gostitelj dediciranega streznika ali {@code null} (integrirani svet). */
    public final String connectHost;
    public final int connectPort;
    public final double renderWeight;
    public final int settleSeconds;
    public final int warmupSeconds;
    public final int measureSeconds;
    public final String out;

    private HarnessJob(Properties p) {
        this.world = required(p, "world");
        String seed = p.getProperty("createSeed");
        this.createSeed = seed == null || seed.trim().isEmpty() ? null : seed.trim();
        List<String> cmds = new ArrayList<String>();
        for (int i = 1; p.containsKey("cmd." + i); i++) {
            String c = p.getProperty("cmd." + i).trim();
            if (c.startsWith("/")) {
                c = c.substring(1);
            }
            if (!c.isEmpty()) {
                cmds.add(c);
            }
        }
        this.commands = Collections.unmodifiableList(cmds);
        this.expectNpc = intValue(p, "expectNpc", -1);
        this.expectNpcMin = intValue(p, "expectNpcMin", this.expectNpc);
        String[] cam = required(p, "cam").split(",");
        if (cam.length != 5) {
            throw new IllegalArgumentException("cam mora biti x,y,z,yaw,pitch: " + p.getProperty("cam"));
        }
        this.camX = Double.parseDouble(cam[0].trim());
        this.camY = Double.parseDouble(cam[1].trim());
        this.camZ = Double.parseDouble(cam[2].trim());
        this.camYaw = Float.parseFloat(cam[3].trim());
        this.camPitch = Float.parseFloat(cam[4].trim());
        this.renderDistance = intValue(p, "renderDistance", 8);
        this.fov = Float.parseFloat(p.getProperty("fov", "70").trim());
        this.hideGui = intValue(p, "hideGui", 0) != 0;
        this.sampleMs = intValue(p, "sampleMs", 0);
        this.headwearSkip = intValue(p, "headwearSkip", -1);
        this.headwearCheck = intValue(p, "headwearCheck", 0) != 0;
        this.instancingCheck = intValue(p, "instancingCheck", 0) != 0;
        this.sceneCheck = intValue(p, "sceneCheck", 0) != 0;
        this.sceneReload = intValue(p, "sceneCheck", 0) == 2;
        this.labelCache = intValue(p, "labelCache", -1);
        this.labelCheck = intValue(p, "labelCheck", 0) != 0;
        this.lodStart = intValue(p, "lodStart", -1);
        this.farView = intValue(p, "farView", -1);
        this.impostorStart = intValue(p, "impostorStart", -1);
        this.renderBox = intValue(p, "renderBox", -1);
        String special = p.getProperty("specialPrefix");
        this.specialPrefix = special == null || special.trim().isEmpty() ? null : special.trim();
        this.impostorCheck = intValue(p, "impostorCheck", 0) != 0;
        this.farDrawCheck = intValue(p, "farDrawCheck", 0) != 0;
        this.seamCheck = intValue(p, "seamCheck", 0) != 0;
        this.walk = intValue(p, "walk", 0) != 0;
        List<double[]> snaps = new ArrayList<double[]>();
        for (int i = 1; p.containsKey("snap." + i); i++) {
            String[] s = p.getProperty("snap." + i).split(",");
            if (s.length != 4) {
                throw new IllegalArgumentException("snap." + i + " mora biti oznaka,x,y,z: " + p.getProperty("snap." + i));
            }
            int label = Integer.parseInt(s[0].trim());
            if (label < 0) {
                throw new IllegalArgumentException("oznaka posnetka mora biti nenegativna: " + label);
            }
            snaps.add(new double[] {label, Double.parseDouble(s[1].trim()), Double.parseDouble(s[2].trim()), Double.parseDouble(s[3].trim())});
        }
        this.snaps = Collections.unmodifiableList(snaps);
        String connect = p.getProperty("connect");
        if (connect == null || connect.trim().isEmpty()) {
            this.connectHost = null;
            this.connectPort = -1;
        } else {
            String c = connect.trim();
            int colon = c.lastIndexOf(':');
            this.connectHost = colon < 0 ? c : c.substring(0, colon);
            this.connectPort = colon < 0 ? 25565 : Integer.parseInt(c.substring(colon + 1).trim());
            if (this.connectHost.isEmpty() || this.connectPort < 1 || this.connectPort > 65535) {
                throw new IllegalArgumentException("connect mora biti gostitelj[:vrata]: " + connect);
            }
        }
        this.renderWeight = Double.parseDouble(p.getProperty("renderWeight", "0").trim());
        if (this.renderWeight < 0.0 || this.renderWeight > 16.0) {
            throw new IllegalArgumentException("renderWeight izven 0..16: " + this.renderWeight);
        }
        this.settleSeconds = intValue(p, "settle", 5);
        this.warmupSeconds = intValue(p, "warmup", 30);
        this.measureSeconds = intValue(p, "measure", 60);
        this.out = required(p, "out");
        if (this.renderDistance < 2 || this.renderDistance > 32) {
            throw new IllegalArgumentException("renderDistance izven 2..32: " + this.renderDistance);
        }
        if (this.measureSeconds < 1 || this.warmupSeconds < 0 || this.settleSeconds < 0 || this.sampleMs < 0
                || this.headwearSkip < -1 || this.headwearSkip > 1 || this.labelCache < -1 || this.labelCache > 1
                || this.lodStart < -1 || this.lodStart > 512 || this.farView < -1 || this.farView > 2
                || this.impostorStart < -1 || this.impostorStart > 512 || this.renderBox < -1 || this.renderBox > 1) {
            throw new IllegalArgumentException("casi morajo biti nenegativni, measure >= 1, headwearSkip in labelCache -1..1, lodStart -1..512, farView -1..2, impostorStart -1..512, renderBox -1..1");
        }
    }

    public static HarnessJob parse(Properties p) {
        return new HarnessJob(p);
    }

    public static HarnessJob load(File f) throws IOException {
        Properties p = new Properties();
        InputStream in = new FileInputStream(f);
        try {
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } finally {
            in.close();
        }
        return parse(p);
    }

    /** Seme kot ga izracuna dedicated server iz {@code level-seed}: stevilo ali hashCode niza. */
    public static long seedOf(String s) {
        try {
            long v = Long.parseLong(s);
            if (v != 0L) {
                return v;
            }
        } catch (NumberFormatException e) {
            // niz
        }
        return s.hashCode();
    }

    private static String required(Properties p, String key) {
        String v = p.getProperty(key);
        if (v == null || v.trim().isEmpty()) {
            throw new IllegalArgumentException("manjka kljuc " + key);
        }
        return v.trim();
    }

    private static int intValue(Properties p, String key, int def) {
        String v = p.getProperty(key);
        return v == null || v.trim().isEmpty() ? def : Integer.parseInt(v.trim());
    }
}
