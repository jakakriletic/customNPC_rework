package noppes.npcs.rework.diag;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.awt.image.BufferedImage;
import java.io.*;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import noppes.npcs.CustomNpcs;
import noppes.npcs.client.renderer.ImageBufferDownloadAlt;
import noppes.npcs.client.renderer.RenderCustomNpc;
import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.rework.far.*;
import noppes.npcs.rework.rig.client.RigClient;
import noppes.npcs.rework.skin.*;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

/** Controller-only M12.2 integration. No timed cost windows. Actual resource
 * reload, TextureManager deletion and disconnect/reconnect; independent late
 * L2/L3 job uses >30s of real FIFO waiting (no clock/deadline/wait-map writes).
 * L3 input is a synthetic decoded client-store entry, not a network/tracking test.
 */
public final class UrlSkinIntegrationHarness {
    private static final long SECOND = 1000000000L;
    private final Properties job;
    private final File out;
    private final boolean late;
    private final JsonArray checks = new JsonArray(), images = new JsonArray();
    private final List<ManagedSkin> blockers = new ArrayList<>();
    private final Map<ManagedSkin,ResourceLocation> keys = new IdentityHashMap<>();
    private final List<SkinLoader.Ticket> cancelled = new ArrayList<>();
    private String phase = "MENU", error = "";
    private long since = System.nanoTime(), introduced, initialGeneration;
    private boolean finished, reconnect;
    private volatile boolean setupDone;
    private volatile String serverError;
    private volatile int disconnects;
    private int frameRigStart, worldRigFrames, lateFallbackFrames, lateFinalFrames;
    private EntityCustomNpc plain, rig;
    private ManagedSkin main, victim;
    private ResourceLocation mainKey, victimKey;
    private SkinLoader.Ticket old, queued, ready;
    private final List<SkinLoader.Ticket> holds = new ArrayList<>();
    private int initialId;
    private long l2Hash, l3Hash, unrelatedHash;
    private NBTTagCompound l2Desc, l3Desc;
    private ImpostorAtlas.Entry unrelated;
    private int[] fallbackL2, fallbackL3, unrelatedPixels;
    private final Set<Integer> posted = new HashSet<>();
    private int glErrors;

    private UrlSkinIntegrationHarness(Properties p) { job=p; out=new File(p.getProperty("out")); late="late".equals(p.getProperty("case")); }
    static boolean installIfRequested(String path) throws Exception {
        Properties p=new Properties();
        try(Reader r=new InputStreamReader(new FileInputStream(path),StandardCharsets.UTF_8)) { p.load(r); }
        if(!"1".equals(p.getProperty("urlSkinIntegration"))) { return false; }
        for(String key:new String[]{"out","world","base","fixture","case"}) { if(!p.containsKey(key)) { throw new IllegalArgumentException(key); } }
        if(!Arrays.asList("lifecycle","late").contains(p.getProperty("case"))) { throw new IllegalArgumentException("case"); }
        MinecraftForge.EVENT_BUS.register(new UrlSkinIntegrationHarness(p)); return true;
    }
    private void check(String key,boolean pass,String detail) {
        JsonObject c=new JsonObject(); c.addProperty("key",key);c.addProperty("ok",pass);c.addProperty("detail",detail);checks.add(c);
        System.out.println("M122I CHECK "+key+" ok="+pass+" "+detail);
        if(!pass) { throw new IllegalStateException(key+": "+detail); }
    }
    private void enter(String p) { phase=p;since=System.nanoTime();System.out.println("M122I PHASE "+p); }
    private static Field field(Class<?> c,String n) throws Exception { Field f=c.getDeclaredField(n);f.setAccessible(true);return f; }
    private static boolean emptyImage(SkinLoader.Ticket t) throws Exception { return field(SkinLoader.Ticket.class,"image").get(t)==null; }
    private String url(String mode,String id) { return job.getProperty("base")+"/integration/"+mode+"/"+id+".png"; }
    @SubscribeEvent public void disconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent e) { disconnects++; }
    @SubscribeEvent public void post(net.minecraftforge.client.event.RenderLivingEvent.Post<?> e) { posted.add(e.getEntity().getEntityId()); }
    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e) {
        if(finished||e.phase!=TickEvent.Phase.END) { return; }
        Minecraft mc=Minecraft.getMinecraft();
        try {
            if(serverError!=null) { throw new IllegalStateException(serverError); }
            if(System.nanoTime()-since>180*SECOND) { throw new IllegalStateException("Timeout "+phase); }
            if(phase.equals("MENU")&&mc.currentScreen instanceof GuiMainMenu) {
                mc.gameSettings.pauseOnLostFocus=false;mc.gameSettings.enableVsync=false;mc.gameSettings.limitFramerate=120;
                mc.gameSettings.renderDistanceChunks=10;mc.gameSettings.fovSetting=70;mc.gameSettings.viewBobbing=false;
                mc.gameSettings.hideGUI=false;mc.gameSettings.thirdPersonView=0;mc.gameSettings.guiScale=2;mc.resize(1280,720);
                CustomNpcs.RwSkinPipeline=1;CustomNpcs.RwFarView=late?1:0;CustomNpcs.RwNpcInstancing=0;
                CustomNpcs.RwLodStart=0;CustomNpcs.RwHeadwearSkip=0;CustomNpcs.RwAnimCore=1;
                setupDone=false;enter("JOIN");
                mc.launchIntegratedServer(job.getProperty("world"),job.getProperty("world"),
                    new WorldSettings(HarnessJob.seedOf("customnpc-rework"),GameType.CREATIVE,false,false,WorldType.FLAT).enableCommands());
            } else if(phase.equals("JOIN")&&mc.world!=null&&mc.player!=null&&mc.currentScreen==null) {
                mc.getIntegratedServer().addScheduledTask(()->{
                    try {
                        for(String c:new String[]{"gamerule doMobSpawning false","gamerule doDaylightCycle false","weather clear 100000","time set 6000",
                            "tp "+mc.player.getName()+" 0.0 70.0 -12.0 0 0"}) {
                            if(mc.getIntegratedServer().getCommandManager().executeCommand(mc.getIntegratedServer(),c)<1) { throw new IllegalStateException(c); }
                        }
                        net.minecraft.entity.player.EntityPlayerMP p=mc.getIntegratedServer().getPlayerList().getPlayerByUsername(mc.player.getName());
                        p.capabilities.isFlying=true;p.sendPlayerAbilities();setupDone=true;
                    } catch(Exception x) { serverError=x.toString(); }
                });enter("SCENE");
            } else if(phase.equals("SCENE")&&setupDone&&mc.player.capabilities.isFlying&&Math.abs(mc.player.posZ+12)<.01) {
                plain=actor(mc,-1.5,-1201);rig=actor(mc,1.5,-1202);
                // Only a player-skin model exercises M16's CNPC skin bridge.
                // Knight deliberately uses its own texture (RigModels.skin=false).
                if(!late) { rig.rwRig.model="steve"; }
                enter(reconnect?"RECONNECT_START":"WARM");
            } else if(phase.equals("DISCONNECTED")&&System.nanoTime()-since>SECOND) {
                check("disconnect-event",disconnects==1,"real network disconnect events="+disconnects);
                check("disconnect-cancel",old.state==SkinLoader.State.CANCELLED&&victim.ticket()==null,"pending ticket cancelled and owner suspended");
                check("disconnect-no-work",SkinClient.loader().activeCount()==0&&SkinClient.loader().reservedBytes()==0,"no retained active jobs/rasters");
                check("disconnect-retains-good",main.hasUpload()&&main.ticket()==null,"last good GPU owner kept without re-admission in menu");
                reconnect=true;enter("MENU");
            }
        } catch(Exception|LinkageError x) { fail(mc,x); }
    }
    private EntityCustomNpc actor(Minecraft mc,double x,int id) {
        EntityCustomNpc n=new EntityCustomNpc(mc.world);n.display.setName("M122I_"+id);n.display.setShowName(1);
        n.setNoAI(true);n.setNoGravity(true);n.setPosition(x,70,12);n.prevPosX=n.lastTickPosX=x;n.prevPosY=n.lastTickPosY=70;n.prevPosZ=n.lastTickPosZ=12;
        n.rotationYaw=n.prevRotationYaw=n.renderYawOffset=n.prevRenderYawOffset=180;
        n.textureLocation=DefaultPlayerSkin.getDefaultSkinLegacy();mc.world.addEntityToWorld(id,n);return n;
    }
    private ManagedSkin request(Minecraft mc,EntityCustomNpc n,String u) {
        n.display.setSkinUrl(u);n.textureLocation=null;
        ResourceLocation key=((RenderCustomNpc)mc.getRenderManager().getEntityRenderObject(n)).getEntityTexture(n);
        ManagedSkin skin=(ManagedSkin)mc.getTextureManager().getTexture(key);keys.put(skin,key);return skin;
    }
    private ManagedSkin standalone(Minecraft mc,String mode,String id) {
        // Use the real renderer and its skins/<MD5(url)> key even for invisible
        // requests; a custom test-only TextureManager key would bypass ownership.
        return request(mc,new EntityCustomNpc(mc.world),url(mode,id));
    }
    private static boolean uploaded(ManagedSkin s) { return s.ticket()!=null&&s.ticket().state==SkinLoader.State.UPLOADED; }
    @SubscribeEvent public void render(TickEvent.RenderTickEvent e) {
        if(finished) { return; }
        Minecraft mc=Minecraft.getMinecraft();
        if(e.phase==TickEvent.Phase.START) { posted.clear();frameRigStart=RigClient.frames;return; }
        if(mc.world==null||plain==null) { return; }
        try {
            // M16 returns before RenderLivingBase and intentionally has no Forge
            // Post callback. This isolated scene contains exactly one active rig;
            // capture its production counter before any diagnostic FBO renders.
            // Shader packs (BSL) draw entities again in their shadow pass, so a
            // world frame may count the one rig more than once.
            if(!late&&RigClient.frames-frameRigStart>=1) { worldRigFrames++; }
            int gl=GL11.glGetError();if(gl!=0) { glErrors++;throw new IllegalStateException("world GL "+gl+" "+phase); }
            if(phase.equals("WARM")&&System.nanoTime()-since>5*SECOND) {
                check("live-scene",posted.contains(plain.getEntityId())&&(late?posted.contains(rig.getEntityId()):RigClient.frames-frameRigStart>=1),"both client actors rendered in world (M16 counter for rig)");
                if(late) { beginLate(mc); } else {
                    main=request(mc,plain,url("reload","main"));mainKey=plain.textureLocation;
                    check("dedup-rig",request(mc,rig,main.url)==main,"ordinary and player rig use same actual ManagedSkin owner");
                    enter("INITIAL");
                }
            } else if(late) { late(mc); } else { lifecycle(mc); }
        } catch(Exception|LinkageError x) { fail(mc,x); }
    }
    private void lifecycle(Minecraft mc) throws Exception {
        switch(phase) {
            case "INITIAL":
                if(!uploaded(main)) { break; }
                check("initial-gpu",gpu(main,oracle("normal")),"GPU pixels equal CNPC parser oracle");
                check("initial-release",emptyImage(main.ticket())&&SkinClient.loader().reservedBytes()==0,"no retained decoded raster/reservation");
                check("rig-world",RigClient.active(rig)&&worldRigFrames>5,"real M16 rig frames="+worldRigFrames);
                rigImage(mc,"initial","normal");shot(mc,"initial");
                initialId=main.getGlTextureId();initialGeneration=main.generation;old=main.ticket();
                mc.refreshResources();
                check("reload-new-ticket",main.ticket()!=old&&main.generation>initialGeneration,"real resource-manager reload changes generation");
                check("reload-keeps-good",main.hasUpload()&&main.getGlTextureId()==initialId&&gpu(main,oracle("normal")),"no Steve flash while fetching invalid replacement");
                enter("FAILED_RELOAD");break;
            case "FAILED_RELOAD":
                check("reload-pending-image",main.hasUpload()&&gpu(main,oracle("normal")),"old pixels retained during every observed frame");
                // Emit the per-frame invariant once, then check silently below.
                enter("WAIT_FAILED_RELOAD");break;
            case "WAIT_FAILED_RELOAD":
                if(!gpu(main,oracle("normal"))) { check("reload-no-flash",false,"GPU changed before accepted replacement"); }
                if(main.ticket().pending()) { break; }
                check("failed-reload-keeps-good",main.ticket().state==SkinLoader.State.FAILED&&main.hasUpload()&&emptyImage(main.ticket()),"invalid generation failed, previous upload remains");
                if("texture-manager".equals(job.getProperty("reloadCancelSetup"))) {
                    // Packaged full reloads can outlast the unchanged 3.5s HTTP
                    // fixture response. Start the cancellation precondition via
                    // the same public TextureManager operation used by its reload
                    // listener, without unrelated sound/model reload work. The
                    // CANCEL_RELOAD step still performs a full real reload while
                    // the peer-observed request is pending. No timing/state edits.
                    SkinLoader.Ticket failed=main.ticket();
                    if(!mc.getTextureManager().loadTexture(mainKey,main)||main.ticket()==failed) {
                        throw new IllegalStateException("TextureManager did not start a new reload generation");
                    }
                } else { mc.refreshResources(); }
                old=main.ticket();enter("CANCEL_RELOAD");break;
            case "CANCEL_RELOAD":
                if(old.startedNs==0||!fixtureStarted("/integration/reload/main.png",3)) { break; }
                check("reload-actually-inflight",old.pending(),"third HTTP request observed by peer before cancellation");
                mc.refreshResources();cancelled.add(old);
                check("cancel-reload",old.state==SkinLoader.State.CANCELLED&&main.ticket()!=old,"in-flight generation cancelled by second real reload");
                enter("REPLACEMENT");break;
            case "REPLACEMENT":
                if(!uploaded(main)) { break; }
                check("new-generation-pixels",gpu(main,oracle("alternate")),"fourth response wins; cancelled third generation cannot publish");
                check("cancelled-released",old.state==SkinLoader.State.CANCELLED&&emptyImage(old),"cancelled in-flight raster released");
                rigImage(mc,"replacement","alternate");shot(mc,"replacement");
                ready=SkinClient.loader().admit(url("normal","ready"));enter("READY_CANCEL");break;
            case "READY_CANCEL":
                if(ready.state!=SkinLoader.State.DECODED) { break; }
                check("ready-has-image",SkinClient.loader().ready(ready)!=null,"real decoded result awaiting GL owner");
                SkinClient.loader().cancel(ready);cancelled.add(ready);
                check("ready-cancel",ready.state==SkinLoader.State.CANCELLED&&emptyImage(ready),"ready cancellation frees raster without GPU publication");
                for(int i=0;i<4;i++) { holds.add(SkinClient.loader().admit(url("hold","worker"+i))); }
                enter("QUEUED_CANCEL");break;
            case "QUEUED_CANCEL":
                if(SkinClient.loader().workingCount()!=4) { break; }
                queued=SkinClient.loader().admit(url("normal","queued"));
                check("actually-queued",queued.startedNs==0&&queued.state==SkinLoader.State.QUEUED,"four real HTTP requests occupy fixed workers");
                SkinClient.loader().cancel(queued);cancelled.add(queued);
                check("queued-cancel",queued.state==SkinLoader.State.CANCELLED&&emptyImage(queued),"queued job removed before network start");
                for(SkinLoader.Ticket t:holds) { SkinClient.loader().cancel(t);cancelled.add(t); }
                enter("DRAIN_CANCEL");break;
            case "DRAIN_CANCEL":
                if(SkinClient.loader().activeCount()!=0||SkinClient.loader().workingCount()!=0) { break; }
                check("cancel-drain",SkinClient.loader().reservedBytes()==0&&queued.attempts==0,"cancel frees active jobs and queued request never starts");
                victim=standalone(mc,"hold","delete");victimKey=keys.get(victim);old=victim.ticket();enter("DELETE");break;
            case "DELETE":
                if(old.state!=SkinLoader.State.DOWNLOADING||!fixtureStarted("/integration/hold/delete.png",1)) { break; }
                int deletedId=victim.getGlTextureId();
                mc.getTextureManager().deleteTexture(victimKey);
                // Vanilla removes mapTextureObjects and calls TextureUtil directly;
                // do not call ManagedSkin.deleteGlTexture ourselves to hide a broken adapter.
                check("manager-delete-immediate",old.state==SkinLoader.State.CANCELLED&&victim.ticket()==null&&!GL11.glIsTexture(deletedId),
                    "public manager delete synchronously cancels real HTTP and releases GL name");
                enter("DELETE_CHECK");break;
            case "DELETE_CHECK":
                if(System.nanoTime()-since<SECOND) { break; }
                check("manager-delete-cancels",mc.getTextureManager().getTexture(victimKey)==null&&old.state==SkinLoader.State.CANCELLED&&victim.ticket()==null,
                    "public TextureManager.deleteTexture cancels pending owner; old="+old.state);
                check("delete-no-late-upload",!victim.hasUpload()&&emptyImage(old),"deleted object cannot republish; strong reference intentionally retained");
                victim.request();
                check("delete-no-revival",victim.getGlTextureId()==0&&victim.ticket()==null&&!victim.pending(),
                    "old strong reference cannot re-admit or allocate a GL name");
                victim=standalone(mc,"hold","disconnect");old=victim.ticket();enter("DISCONNECT");break;
            case "DISCONNECT":
                if(old.startedNs==0||!fixtureStarted("/integration/hold/disconnect.png",1)) { break; }
                mc.world.sendQuittingDisconnectingPacket();mc.loadWorld(null);mc.displayGuiScreen(new GuiMainMenu());enter("DISCONNECTED");break;
            case "RECONNECT_START":
                check("reuse-owner",request(mc,plain,main.url)==main,"TextureManager URL key reused across real worlds");mainKey=plain.textureLocation;
                check("reuse-rig",request(mc,rig,main.url)==main,"new rig shares owner");enter("RECONNECT_WAIT");break;
            case "RECONNECT_WAIT":
                if(!uploaded(main)||SkinClient.loader().activeCount()!=0) { break; }
                check("reconnect-upload",gpu(main,oracle("alternate"))&&main.ticket().startedNs>0,"new world requests and uploads fresh generation");
                check("disconnect-ticket-terminal",old.state==SkinLoader.State.CANCELLED&&emptyImage(old),"no stale disconnect publication");
                rigImage(mc,"reconnect","alternate");shot(mc,"reconnect");
                check("lifecycle-empty",SkinClient.loader().activeCount()==0&&SkinClient.loader().reservedBytes()==0,"all jobs/rasters released after complete lifecycle");
                check("no-gl-errors",glErrors==0&&GL11.glGetError()==0,"world and proof GL clean");finish(mc);break;
            default:break;
        }
    }
    @SuppressWarnings("unchecked") private static <T> T far(String key) throws Exception { return (T)field(FarClient.class,key).get(null); }
    private void beginLate(Minecraft mc) throws Exception {
        // The target waits behind 108 distinct 1.5s requests: >40s of real queue
        // time, while every individual HTTP attempt stays inside the frozen limits.
        for(int i=0;i<108;i++) { blockers.add(standalone(mc,"normal","fifo"+i)); }
        introduced=System.nanoTime();main=request(mc,plain,url("normal","late"));mainKey=plain.textureLocation;
        mc.world.removeEntityFromWorld(rig.getEntityId());
        l2Desc=FarLook.describe("customnpcs:customnpc",plain.writeSpawnData());l2Hash=FarLook.hash(l2Desc);
        l3Desc=l2Desc.copy();l3Desc.setInteger("Size",6);l3Hash=FarLook.hash(l3Desc);
        Map<Long,NBTTagCompound> descs=far("DESCS");descs.put(l3Hash,l3Desc);
        Map<Integer,Long> looks=far("LOOK_IDS");looks.put(991,l3Hash);
        Map<Integer,int[]> store=far("STORE");store.put(-1299,FarInterp.entryOf(null,12,560,96,128,991,0,(int)System.currentTimeMillis()));
        NBTTagCompound d=l2Desc.copy();d.setByte("UsingSkinUrl",(byte)0);d.setString("Texture",DefaultPlayerSkin.getDefaultSkinLegacy().toString());
        unrelatedHash=FarLook.hash(d);unrelated=ImpostorBaker.bakeNow(mc,unrelatedHash,d);unrelatedPixels=strip(unrelated);
        check("late-prerequisites",main.ticket().state==SkinLoader.State.QUEUED&&main.ticket().startedNs==0&&unrelated!=null,"target really queued; unrelated atlas entry exists");
        CustomNpcs.RwFarView=2;CustomNpcs.RwImpostorStart=8;FarRender.trackIds=true;enter("LATE_WAIT");
    }
    private void late(Minecraft mc) throws Exception {
        if(phase.equals("LATE_WAIT")) {
            double elapsed=(System.nanoTime()-introduced)/1e9;
            if(elapsed<33) { return; }
            ImpostorAtlas a=ImpostorBaker.current();
            check("real-over-30s",main.pending()&&!main.hasUpload()&&main.ticket().startedNs==0,"pending FIFO age="+elapsed+"s, no altered clock/deadline");
            check("l2-l3-fallback-baked",a!=null&&a.get(l2Hash)!=null&&a.get(l3Hash)!=null,"production 30s wait expired and baked both fallbacks");
            fallbackL2=strip(a.get(l2Hash));fallbackL3=strip(a.get(l3Hash));
            check("l2-steve-fallback",Arrays.equals(fallbackL2,unrelatedPixels),"natural L2 fallback exactly equals independently baked Steve");
            check("l3-steve-fallback",Arrays.equals(fallbackL3,reference(mc,l3Desc,DefaultPlayerSkin.getDefaultSkinLegacy())),"natural L3 fallback exactly equals independently baked Steve");
            check("l2-l3-fallback-drawn",FarRender.DRAWN_IDS.contains(plain.getEntityId())&&FarRender.DRAWN_IDS.contains(-1299),"live L2 and synthetic-store L3 each drawn");
            lateFallbackFrames++;png(fallbackL2,ImpostorFrames.STRIP_W,ImpostorFrames.CELL_H,"l2-fallback");
            png(fallbackL3,ImpostorFrames.STRIP_W,ImpostorFrames.CELL_H,"l3-fallback");shot(mc,"late-fallback");enter("LATE_UPLOAD");
        } else if(phase.equals("LATE_UPLOAD")) {
            if(!uploaded(main)) { return; }
            ImpostorAtlas a=ImpostorBaker.current();
            if(a.get(l2Hash)==null||a.get(l3Hash)==null||!FarRender.DRAWN_IDS.contains(plain.getEntityId())||!FarRender.DRAWN_IDS.contains(-1299)) { return; }
            // Wait several natural world frames after invalidation/rebake, then
            // compare actual GPU atlas tiles against freshly baked local references.
            if(++lateFinalFrames<10) { return; }
            int[] l2=strip(a.get(l2Hash)), l3=strip(a.get(l3Hash));
            check("late-gpu",gpu(main,oracle("normal")),"late target is the accepted GPU skin");
            check("late-both-replaced",!Arrays.equals(l2,fallbackL2)&&!Arrays.equals(l3,fallbackL3),"both previously baked Steve tiles changed after upload");
            check("unrelated-preserved",a.get(unrelatedHash)==unrelated&&Arrays.equals(strip(unrelated),unrelatedPixels),"unrelated Entry identity and exact GPU tile preserved");
            ResourceLocation ref=mc.getTextureManager().getDynamicTextureLocation("m122i-late-reference",new DynamicTexture(oracle("normal")));
            try {
                check("l2-reference",Arrays.equals(l2,reference(mc,l2Desc,ref)),"all eight actual L2 atlas angles equal local-source bake");
                check("l3-reference",Arrays.equals(l3,reference(mc,l3Desc,ref)),"all eight actual L3 atlas angles equal local-source bake");
            } finally { mc.getTextureManager().deleteTexture(ref); }
            png(l2,ImpostorFrames.STRIP_W,ImpostorFrames.CELL_H,"l2-loaded");png(l3,ImpostorFrames.STRIP_W,ImpostorFrames.CELL_H,"l3-loaded");shot(mc,"late-loaded");
            check("late-release",emptyImage(main.ticket())&&SkinClient.loader().reservedBytes()==0&&SkinClient.loader().activeCount()==0,"whole FIFO drained, no CPU rasters retained");
            check("no-gl-errors",glErrors==0&&GL11.glGetError()==0,"late bake/readback/world GL clean");finish(mc);
        }
    }
    private int[] reference(Minecraft mc,NBTTagCompound desc,ResourceLocation ref) throws Exception {
        NBTTagCompound d=desc.copy();d.setByte("UsingSkinUrl",(byte)0);d.setString("Texture",ref.toString());
        return strip(ImpostorBaker.bakeNow(mc,FarLook.hash(d),d));
    }
    private int[] strip(ImpostorAtlas.Entry entry) {
        if(entry==null) { throw new IllegalStateException("missing atlas entry"); }
        ImpostorAtlas a=ImpostorBaker.current();int binding=GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            GlStateManager.bindTexture(a.textureId());IntBuffer b=BufferUtils.createIntBuffer(a.size*a.size);
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D,0,GL12.GL_BGRA,GL12.GL_UNSIGNED_INT_8_8_8_8_REV,b);
            int[] r=new int[ImpostorFrames.STRIP_W*ImpostorFrames.CELL_H];
            int sx=ImpostorFrames.slotX(entry.slot,a.size),sy=ImpostorFrames.slotY(entry.slot,a.size);
            for(int y=0;y<ImpostorFrames.CELL_H;y++) { for(int x=0;x<ImpostorFrames.STRIP_W;x++) { r[y*ImpostorFrames.STRIP_W+x]=b.get((sy+y)*a.size+sx+x); } }return r;
        } finally { GlStateManager.bindTexture(binding); }
    }
    private BufferedImage oracle(String name) throws Exception { return new ImageBufferDownloadAlt().parseUserSkin(ImageIO.read(new File(job.getProperty("fixture"),name+".png"))); }
    private boolean fixtureStarted(String path,int count) throws Exception {
        File p=new File(job.getProperty("fixture"),"http.jsonl");if(!p.isFile()) { return false; }
        for(String line:Files.readAllLines(p.toPath(),StandardCharsets.UTF_8)) {
            // Writer appends one complete JSON line per event. Ignore the final
            // partially observed line; a later frame will observe the full event.
            if(!line.endsWith("}")) { continue; }
            JsonObject r=new com.google.gson.JsonParser().parse(line).getAsJsonObject();
            if(r.has("url")&&path.equals(r.get("url").getAsString())&&"start".equals(r.get("event").getAsString())&&r.get("count").getAsInt()==count) { return true; }
        }return false;
    }
    private boolean gpu(ManagedSkin skin,BufferedImage expected) {
        int binding=GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D),w=expected.getWidth(),h=expected.getHeight();
        try {
            GlStateManager.bindTexture(skin.getGlTextureId());
            if(GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D,0,GL11.GL_TEXTURE_WIDTH)!=w||GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D,0,GL11.GL_TEXTURE_HEIGHT)!=h) { return false; }
            ByteBuffer b=BufferUtils.createByteBuffer(w*h*4);GL11.glGetTexImage(GL11.GL_TEXTURE_2D,0,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,b);
            for(int y=0;y<h;y++) { for(int x=0;x<w;x++) {
                int i=4*(y*w+x),argb=((b.get(i+3)&255)<<24)|((b.get(i)&255)<<16)|((b.get(i+1)&255)<<8)|(b.get(i+2)&255);
                if(argb!=expected.getRGB(x,y)) { return false; }
            } }return true;
        } finally { GlStateManager.bindTexture(binding); }
    }
    private void rigImage(Minecraft mc,String key,String expected) throws Exception {
        ResourceLocation ref=mc.getTextureManager().getDynamicTextureLocation("m122i-rig-ref",new DynamicTexture(oracle(expected)));
        Method texture=RigClient.class.getDeclaredMethod("texture",Render.class,noppes.npcs.entity.EntityNPCInterface.class,noppes.npcs.rework.rig.RigData.class);texture.setAccessible(true);
        Render<Entity> render=mc.getRenderManager().getEntityRenderObject(rig);
        ResourceLocation selected=(ResourceLocation)texture.invoke(null,render,rig,rig.rwRig);
        check("rig-key-"+key,selected.equals(mainKey),"M16 selects exact CNPC URL key; model="+rig.rwRig.model+" actual="+selected+" expected="+mainKey);
        int oldTicks=rig.ticksExisted;rig.ticksExisted=80;
        String oldTexture=rig.rwRig.texture;
        try {
            int before=RigClient.frames;int[] got=rigPixels(mc,render);
            rig.rwRig.texture=ref.toString();int[] want=rigPixels(mc,render);
            rig.rwRig.texture=DefaultPlayerSkin.getDefaultSkinLegacy().toString();int[] control=rigPixels(mc,render);
            int visible=0,different=0;for(int i=0;i<got.length;i++) { if((got[i]>>>24)>25) { visible++; }if(got[i]!=control[i]) { different++; } }
            check("rig-image-"+key,RigClient.frames-before>=3&&Arrays.equals(got,want)&&visible>100&&different>100,"actual M16 renders match local oracle; visible="+visible+" Steve-control differences="+different);
            png(got,256,256,"rig-"+key);png(want,256,256,"rig-"+key+"-reference");png(control,256,256,"rig-"+key+"-steve");
        } finally { rig.ticksExisted=oldTicks;rig.rwRig.texture=oldTexture;mc.getTextureManager().deleteTexture(ref); }
    }
    private int[] rigPixels(Minecraft mc,Render<Entity> render) {
        NpcBatchSceneCheck.SavedState saved=new NpcBatchSceneCheck.SavedState();
        boolean shadow=mc.getRenderManager().isRenderShadow();Framebuffer f=new Framebuffer(256,256,true);
        GlStateManager.matrixMode(GL11.GL_PROJECTION);GlStateManager.pushMatrix();GlStateManager.matrixMode(GL11.GL_MODELVIEW);GlStateManager.pushMatrix();
        try {
            f.setFramebufferColor(0,0,0,0);f.framebufferClear();f.bindFramebuffer(true);
            GlStateManager.matrixMode(GL11.GL_PROJECTION);GlStateManager.loadIdentity();GlStateManager.ortho(-1.5,1.5,-.4,2.6,-1000,1000);
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);GlStateManager.loadIdentity();mc.getRenderManager().setRenderShadow(false);
            ImpostorBaker.drawModel(mc,render,rig,0);return ImpostorBaker.readArgb(256,256,BufferUtils.createIntBuffer(256*256));
        } finally {
            GlStateManager.matrixMode(GL11.GL_PROJECTION);GlStateManager.popMatrix();GlStateManager.matrixMode(GL11.GL_MODELVIEW);GlStateManager.popMatrix();
            mc.getFramebuffer().bindFramebuffer(true);saved.restore();mc.getRenderManager().setRenderShadow(shadow);f.deleteFramebuffer();mc.getFramebuffer().bindFramebuffer(true);
        }
    }
    private void png(int[] data,int w,int h,String key) throws Exception {
        BufferedImage b=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);b.setRGB(0,0,w,h,data,0,w);
        File p=new File(out.getPath()+"-"+key+".png");ImageIO.write(b,"png",p);images.add(p.getPath());
    }
    private void shot(Minecraft mc,String key) {
        String name=out.getName()+"-"+key+"-world.png";ScreenShotHelper.saveScreenshot(out.getParentFile(),name,mc.displayWidth,mc.displayHeight,mc.getFramebuffer());
        images.add(new File(new File(out.getParentFile(),"screenshots"),name).getPath());
    }
    private void fail(Minecraft mc,Throwable x) { x.printStackTrace();error=x.toString();finish(mc); }
    private void finish(Minecraft mc) {
        if(finished) { return; }finished=true;
        try {
            JsonObject p=new JsonObject();p.addProperty("success",error.isEmpty());p.addProperty("error",error);p.addProperty("phase",phase);p.addProperty("case",job.getProperty("case"));
            p.addProperty("glErrors",glErrors);p.addProperty("disconnects",disconnects);p.addProperty("worldRigFrames",worldRigFrames);
            p.addProperty("lateFallbackFrames",lateFallbackFrames);p.addProperty("lateFinalFrames",lateFinalFrames);
            p.addProperty("targetAgeMs",introduced==0?0:(System.nanoTime()-introduced)/1e6);
            p.addProperty("active",SkinClient.loader().activeCount());p.addProperty("reservedBytes",SkinClient.loader().reservedBytes());
            p.addProperty("glRenderer",GL11.glGetString(GL11.GL_RENDERER));p.addProperty("glVersion",GL11.glGetString(GL11.GL_VERSION));
            p.add("checks",checks);p.add("images",images);
            try(Writer w=Files.newBufferedWriter(out.toPath(),StandardCharsets.UTF_8)) { new GsonBuilder().setPrettyPrinting().create().toJson(p,w); }
            System.out.println("M122I DONE success="+error.isEmpty());
        } catch(Exception x) { x.printStackTrace(); }mc.shutdown();
    }
}
