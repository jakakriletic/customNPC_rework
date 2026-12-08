package noppes.npcs.rework.diag;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import noppes.npcs.CustomNpcs;
import noppes.npcs.client.renderer.ImageBufferDownloadAlt;
import noppes.npcs.client.renderer.RenderCustomNpc;
import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.rework.skin.*;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/** Controller-only M12.3 disk cache proof, one client run of three (A cold,
 * B warm restart + real resource reload, C unusable cache directory). The
 * PowerShell side damages/replaces files between runs and checks the HTTP peer.
 * Functional only: no cost windows.
 */
public final class UrlSkinCacheHarness {
    private static final long SECOND = 1000000000L;
    static final String[] MODES = {"fresh","nocache","expired","nostore","changed","corrupt","gone","flaky"};
    private final Properties job;
    private final File out;
    private final String run;
    private final JsonArray checks = new JsonArray(), images = new JsonArray(), urls = new JsonArray();
    private final Map<String,ManagedSkin> skins = new LinkedHashMap<>();
    private final Map<String,SkinLoader.Ticket> before = new HashMap<>();
    private final List<EntityCustomNpc> actors = new ArrayList<>();
    private final Set<Integer> posted = new HashSet<>();
    private String phase = "MENU", error = "";
    private long since = System.nanoTime();
    private boolean finished;
    private volatile boolean setupDone;
    private volatile String serverError;
    private int glErrors;

    private UrlSkinCacheHarness(Properties p) { job=p; out=new File(p.getProperty("out")); run=p.getProperty("run"); }
    static boolean installIfRequested(String path) throws Exception {
        Properties p=new Properties();
        try(Reader r=new InputStreamReader(new FileInputStream(path),StandardCharsets.UTF_8)) { p.load(r); }
        if(!"1".equals(p.getProperty("urlSkinCache"))) { return false; }
        for(String key:new String[]{"out","world","base","fixture","run"}) { if(!p.containsKey(key)) { throw new IllegalArgumentException(key); } }
        if(!Arrays.asList("A","B","C").contains(p.getProperty("run"))) { throw new IllegalArgumentException("run"); }
        MinecraftForge.EVENT_BUS.register(new UrlSkinCacheHarness(p)); return true;
    }
    private void check(String key,boolean pass,String detail) {
        JsonObject c=new JsonObject(); c.addProperty("key",key);c.addProperty("ok",pass);c.addProperty("detail",detail);checks.add(c);
        System.out.println("M123 CHECK "+key+" ok="+pass+" "+detail);
        if(!pass) { throw new IllegalStateException(key+": "+detail); }
    }
    private void enter(String p) { phase=p;since=System.nanoTime();System.out.println("M123 PHASE "+p); }
    private String url(String mode) { return job.getProperty("base")+"/cache/"+mode+".png"; }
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
                // Read when the first managed texture creates the loader.
                CustomNpcs.RwSkinPipeline=1;CustomNpcs.RwSkinDiskCacheMiB=256;CustomNpcs.RwFarView=0;CustomNpcs.RwNpcInstancing=0;
                CustomNpcs.RwLodStart=0;CustomNpcs.RwHeadwearSkip=0;CustomNpcs.RwAnimCore=0;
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
                for(int i=0;i<MODES.length;i++) { actors.add(actor(mc,-7+2*i,-1301-i)); }
                enter("WARM");
            }
        } catch(Exception|LinkageError x) { fail(mc,x); }
    }
    private EntityCustomNpc actor(Minecraft mc,double x,int id) {
        EntityCustomNpc n=new EntityCustomNpc(mc.world);n.display.setName("M123_"+id);n.display.setShowName(1);
        n.setNoAI(true);n.setNoGravity(true);n.setPosition(x,70,12);n.prevPosX=n.lastTickPosX=x;n.prevPosY=n.lastTickPosY=70;n.prevPosZ=n.lastTickPosZ=12;
        n.rotationYaw=n.prevRotationYaw=n.renderYawOffset=n.prevRenderYawOffset=180;
        n.textureLocation=DefaultPlayerSkin.getDefaultSkinLegacy();mc.world.addEntityToWorld(id,n);return n;
    }
    private ManagedSkin request(Minecraft mc,EntityCustomNpc n,String u) {
        n.display.setSkinUrl(u);n.textureLocation=null;
        // Real renderer key skins/<MD5(url)>: the cache must not change it.
        ResourceLocation key=((RenderCustomNpc)mc.getRenderManager().getEntityRenderObject(n)).getEntityTexture(n);
        return (ManagedSkin)mc.getTextureManager().getTexture(key);
    }
    private boolean settled() {
        for(ManagedSkin s:skins.values()) {
            SkinLoader.Ticket t=s.ticket();
            if(t==null||(t.state!=SkinLoader.State.UPLOADED&&t.state!=SkinLoader.State.FAILED)) { return false; }
        }
        return SkinClient.loader().activeCount()==0;
    }
    @SubscribeEvent public void render(TickEvent.RenderTickEvent e) {
        if(finished) { return; }
        Minecraft mc=Minecraft.getMinecraft();
        if(e.phase==TickEvent.Phase.START) { posted.clear();return; }
        if(mc.world==null||actors.isEmpty()) { return; }
        try {
            int gl=GL11.glGetError();if(gl!=0) { glErrors++;throw new IllegalStateException("world GL "+gl+" "+phase); }
            if(phase.equals("WARM")&&System.nanoTime()-since>5*SECOND) {
                boolean all=true;for(EntityCustomNpc a:actors) { all&=posted.contains(a.getEntityId()); }
                check("live-scene",all,"all eight client actors rendered in world");
                for(int i=0;i<MODES.length;i++) { skins.put(MODES[i],request(mc,actors.get(i),url(MODES[i]))); }
                enter("LOAD");
            } else if(phase.equals("LOAD")&&settled()) {
                verify(mc,run.equals("A")?"cold":run.equals("B")?"warm":"unusable");
                if(run.equals("B")) {
                    for(Map.Entry<String,ManagedSkin> s:skins.entrySet()) { before.put(s.getKey(),s.getValue().ticket()); }
                    Files.write(new File(job.getProperty("fixture"),"phase").toPath(),"B-reload".getBytes(StandardCharsets.UTF_8));
                    mc.refreshResources();
                    for(Map.Entry<String,ManagedSkin> s:skins.entrySet()) {
                        SkinLoader.Ticket t=s.getValue().ticket();
                        if(t==null||t==before.get(s.getKey())||!t.revalidate) { check("reload-revalidates",false,s.getKey()); }
                    }
                    check("reload-revalidates",true,"a real resource reload starts a revalidating generation for all eight URLs");
                    enter("RELOAD");
                } else { done(mc); }
            } else if(phase.equals("RELOAD")&&settled()) {
                verify(mc,"reload");done(mc);
            }
        } catch(Exception|LinkageError x) { fail(mc,x); }
    }
    /** Exact expected source/state per run, real GPU pixels against the original parser. */
    private void verify(Minecraft mc,String stage) throws Exception {
        SkinDiskCache cache=SkinClient.loader().cache();
        check(stage+"-cache-configured",cache!=null&&cache.directory().equals(new File(mc.mcDataDir,"customnpcs/cache/url-skins/v1")),"managed loader uses customnpcs/cache/url-skins/v1");
        for(String mode:MODES) {
            ManagedSkin s=skins.get(mode);SkinLoader.Ticket t=s.ticket();
            String source=expected(stage,mode);boolean failed=source.equals("FAILED");
            String image=!stage.equals("cold")&&!stage.equals("unusable")&&mode.equals("changed")?"alternate":"normal";
            JsonObject r=new JsonObject();r.addProperty("stage",stage);r.addProperty("mode",mode);r.addProperty("url",s.url);
            r.addProperty("state",t.state.name());r.addProperty("source",t.source==null?"":t.source.name());r.addProperty("attempts",t.attempts);
            r.addProperty("failure",t.failure);r.addProperty("revalidate",t.revalidate);urls.add(r);
            if(failed) {
                check(stage+"-"+mode,t.state==SkinLoader.State.FAILED&&t.failure.contains("HTTP 404")&&!s.hasUpload(),"404 leaves the original fallback; "+t.state+" "+t.failure);
            } else {
                boolean pixels=t.state==SkinLoader.State.UPLOADED&&gpu(s,oracle(image));
                check(stage+"-"+mode,pixels&&t.source!=null&&t.source.name().equals(source),
                    "expected "+source+"/"+image+", got "+t.state+"/"+t.source+" attempts="+t.attempts+" "+t.failure);
            }
        }
        JsonObject c=new JsonObject();c.addProperty("stage",stage);
        c.addProperty("unavailable",cache.unavailable());c.addProperty("entries",cache.entries());c.addProperty("bytes",cache.bytes());
        c.addProperty("hits",cache.hits());c.addProperty("revalidated",cache.revalidated());c.addProperty("stale",cache.stale());
        c.addProperty("writes",cache.writes());c.addProperty("writeFailures",cache.writeFailures());c.addProperty("corrupt",cache.corrupt());
        c.addProperty("removed",cache.removed());c.addProperty("evictions",cache.evictions());
        String counters=c.toString();cacheStages.add(c);
        switch(stage) {
            case "cold":
                check("cold-counters",!cache.unavailable()&&cache.entries()==7&&cache.writes()==7&&cache.hits()==0&&cache.writeFailures()==0&&cache.corrupt()==0,counters);break;
            case "warm":
                // fresh hit; nocache/expired 304; changed/corrupt rewritten; gone removed; flaky stale.
                check("warm-counters",!cache.unavailable()&&cache.hits()==1&&cache.revalidated()==2&&cache.stale()==1&&cache.corrupt()==1
                    &&cache.removed()==1&&cache.writes()==4&&cache.writeFailures()==0&&cache.entries()==6,counters);break;
            case "reload":
                check("reload-counters",cache.hits()==1&&cache.revalidated()==7&&cache.stale()==2&&cache.corrupt()==1&&cache.writeFailures()==0&&cache.entries()==6,counters);break;
            default:
                check("unusable-counters",cache.unavailable()&&cache.entries()==0&&cache.writes()==0&&cache.hits()==0,counters);break;
        }

        check(stage+"-released",SkinClient.loader().reservedBytes()==0&&SkinClient.loader().activeCount()==0,"no active jobs or reserved CPU bytes");

        shot(mc,stage);
    }
    private final JsonArray cacheStages=new JsonArray();
    static String expected(String stage,String mode) {
        switch(stage) {
            case "cold": case "unusable": return "NETWORK";
            case "warm":
                switch(mode) {
                    case "fresh": return "DISK";
                    case "nocache": case "expired": return "REVALIDATED";
                    case "gone": return "FAILED";
                    case "flaky": return "STALE";
                    default: return "NETWORK"; // nostore, changed, corrupt
                }
            default: // reload: every stored entry is checked with the server
                switch(mode) {
                    case "nostore": return "NETWORK";
                    case "gone": return "FAILED";
                    case "flaky": return "STALE";
                    default: return "REVALIDATED";
                }
        }
    }
    private BufferedImage oracle(String name) throws Exception { return new ImageBufferDownloadAlt().parseUserSkin(ImageIO.read(new File(job.getProperty("fixture"),name+".png"))); }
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
    private void shot(Minecraft mc,String key) {
        String name=out.getName()+"-"+key+"-world.png";ScreenShotHelper.saveScreenshot(out.getParentFile(),name,mc.displayWidth,mc.displayHeight,mc.getFramebuffer());
        images.add(new File(new File(out.getParentFile(),"screenshots"),name).getPath());
    }
    private void done(Minecraft mc) {
        check("no-gl-errors",glErrors==0&&GL11.glGetError()==0,"world and proof GL clean");finish(mc);
    }
    private void fail(Minecraft mc,Throwable x) { x.printStackTrace();error=x.toString();finish(mc); }
    private void finish(Minecraft mc) {
        if(finished) { return; }finished=true;
        try {
            JsonObject p=new JsonObject();p.addProperty("success",error.isEmpty());p.addProperty("error",error);p.addProperty("phase",phase);p.addProperty("run",run);
            p.addProperty("glErrors",glErrors);
            p.addProperty("glRenderer",GL11.glGetString(GL11.GL_RENDERER));p.addProperty("glVersion",GL11.glGetString(GL11.GL_VERSION));
            p.add("checks",checks);p.add("urls",urls);p.add("cache",cacheStages);p.add("images",images);
            try(Writer w=Files.newBufferedWriter(out.toPath(),StandardCharsets.UTF_8)) { new GsonBuilder().setPrettyPrinting().create().toJson(p,w); }
            System.out.println("M123 DONE success="+error.isEmpty());
        } catch(Exception x) { x.printStackTrace(); }mc.shutdown();
    }
}
