package noppes.npcs.rework.diag;

import com.google.gson.*;
import java.awt.image.*;
import java.io.*;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.nio.*;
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
import net.minecraftforge.fml.common.eventhandler.*;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import noppes.npcs.CustomNpcs;
import noppes.npcs.client.renderer.ImageBufferDownloadAlt;
import noppes.npcs.client.renderer.RenderCustomNpc;
import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.rework.skin.*;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/** M12.4 functional proof only. No timing claims: readback and explicit GC are
 * outside all cost scenarios. Production limits, ownership and events unchanged. */
public final class UrlSkinLifecycleHarness {
    private static final long SECOND=1000000000L;
    private static final int CYCLES=4, N=8;
    private final Properties job;
    private final File out;
    private final JsonArray checks=new JsonArray(), images=new JsonArray(), frames=new JsonArray();
    // Deliberately retain dead owners and all generations: collection of an owner
    // or ticket must not hide an image retained inside it.
    private final List<ManagedSkin> owners=new ArrayList<>();
    private final List<SkinLoader.Ticket> tickets=new ArrayList<>();
    private final List<WeakReference<?>> rasters=new ArrayList<>();
    private final ImageBufferDownloadAlt legacyParser=new ImageBufferDownloadAlt();
    private WeakReference<int[]> legacyRaster;
    private final ManagedSkin[] batch=new ManagedSkin[N];
    private final ResourceLocation[] keys=new ResourceLocation[N];
    private final SkinLoader.Ticket[] seeded=new SkinLoader.Ticket[N];
    private EntityCustomNpc actor;
    private ManagedSkin held, recreated;
    private ResourceLocation heldKey;
    private SkinLoader.Ticket cancelled;
    private String phase="MENU",error="";
    private int cycle,disconnects,maxUploads,glErrors;
    private long since=System.nanoTime(),nextGc,maxBytes;
    private boolean finished;
    private volatile boolean setupDone;
    private volatile String serverError;
    private UrlSkinLifecycleHarness(Properties p) { job=p;out=new File(p.getProperty("out")); }
    static boolean installIfRequested(String path) throws Exception {
        Properties p=new Properties();
        try(Reader r=new InputStreamReader(new FileInputStream(path),StandardCharsets.UTF_8)) { p.load(r); }
        if(!"1".equals(p.getProperty("urlSkinLifecycle"))) { return false; }
        for(String k:new String[]{"out","world","base","fixture"}) { if(!p.containsKey(k)) { throw new IllegalArgumentException(k); } }
        MinecraftForge.EVENT_BUS.register(new UrlSkinLifecycleHarness(p));return true;
    }
    private void check(String key,boolean ok,String detail) {
        JsonObject c=new JsonObject();c.addProperty("key",cycle+"-"+key);c.addProperty("ok",ok);c.addProperty("detail",detail);checks.add(c);
        System.out.println("M124 CHECK "+cycle+"-"+key+" ok="+ok+" "+detail);
        if(!ok) { throw new IllegalStateException(key+": "+detail); }
    }
    private void enter(String p) { phase=p;since=System.nanoTime();System.out.println("M124 PHASE "+cycle+" "+p); }
    private static Object field(Object o,String name) throws Exception {
        Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);
    }
    private String url(int i) { return job.getProperty("base")+"/cycles/"+(i<2?"max":"small")+"/"+i+".png"; }
    private ResourceLocation key(String url) { return new ResourceLocation("skins/"+org.apache.commons.codec.digest.DigestUtils.md5Hex(url)); }
    private ManagedSkin attach(Minecraft mc,String u) {
        EntityCustomNpc n=new EntityCustomNpc(mc.world);n.ticksExisted=80;n.display.setSkinUrl(u);n.textureLocation=null;
        ResourceLocation k=((RenderCustomNpc)mc.getRenderManager().getEntityRenderObject(n)).getEntityTexture(n);
        ManagedSkin s=(ManagedSkin)mc.getTextureManager().getTexture(k);
        owners.add(s);return s;
    }
    @SubscribeEvent public void disconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent e) { disconnects++; }
    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e) {
        if(finished||e.phase!=TickEvent.Phase.END) { return; }
        Minecraft mc=Minecraft.getMinecraft();
        try {
            if(serverError!=null) { throw new IllegalStateException(serverError); }
            if(System.nanoTime()-since>120*SECOND) {
                throw new IllegalStateException("timeout "+phase+" setup="+setupDone+" player="+
                    (mc.player==null?"absent":mc.player.posX+","+mc.player.posY+","+mc.player.posZ+" flying="+mc.player.capabilities.isFlying));
            }
            if(phase.equals("MENU")&&mc.currentScreen instanceof GuiMainMenu) {
                mc.gameSettings.pauseOnLostFocus=false;mc.gameSettings.enableVsync=false;mc.gameSettings.limitFramerate=120;
                mc.gameSettings.renderDistanceChunks=10;mc.gameSettings.fovSetting=70;mc.gameSettings.viewBobbing=false;
                mc.gameSettings.hideGUI=false;mc.gameSettings.thirdPersonView=0;mc.resize(1280,720);
                CustomNpcs.RwSkinPipeline=1;CustomNpcs.RwFarView=0;CustomNpcs.RwNpcInstancing=0;CustomNpcs.RwLodStart=0;
                setupDone=false;enter("JOIN");
                mc.launchIntegratedServer(job.getProperty("world"),job.getProperty("world"),
                    new WorldSettings(HarnessJob.seedOf("customnpc-rework"),GameType.CREATIVE,false,false,WorldType.FLAT).enableCommands());
            } else if(phase.equals("JOIN")&&mc.world!=null&&mc.player!=null&&mc.currentScreen==null) {
                mc.getIntegratedServer().addScheduledTask(()->{
                    try {
                        for(String c:new String[]{"gamerule doMobSpawning false","gamerule doDaylightCycle false","weather clear 100000","time set 6000",
                            // Integer X/Z are block-centred by /tp (+0.5).
                            // Decimal coordinates match the exact camera readiness check.
                            "tp "+mc.player.getName()+" 0.0 70.0 -12.0 0 0"}) {
                            if(mc.getIntegratedServer().getCommandManager().executeCommand(mc.getIntegratedServer(),c)<1) { throw new IllegalStateException(c); }
                        }
                        net.minecraft.entity.player.EntityPlayerMP p=mc.getIntegratedServer().getPlayerList().getPlayerByUsername(mc.player.getName());
                        p.capabilities.isFlying=true;p.sendPlayerAbilities();setupDone=true;
                    } catch(Exception x) { serverError=x.toString(); }
                });enter("SCENE");
            } else if(phase.equals("SCENE")&&setupDone&&mc.player.capabilities.isFlying
                &&Math.abs(mc.player.posX)<.01&&Math.abs(mc.player.posY-70)<.01&&Math.abs(mc.player.posZ+12)<.01) {
                if(cycle==CYCLES) { check("rejoined",true,"final real reconnect completed");finish(mc);return; }
                actor=new EntityCustomNpc(mc.world);actor.display.setName("M124");actor.setNoAI(true);actor.setNoGravity(true);
                actor.setPosition(0,70,12);actor.prevPosX=actor.lastTickPosX=0;actor.prevPosY=actor.lastTickPosY=70;actor.prevPosZ=actor.lastTickPosZ=12;
                actor.rotationYaw=actor.prevRotationYaw=actor.renderYawOffset=actor.prevRenderYawOffset=180;
                actor.textureLocation=DefaultPlayerSkin.getDefaultSkinLegacy();mc.world.addEntityToWorld(-1240,actor);enter("WARM");
            } else if(phase.equals("DISCONNECTED")&&System.nanoTime()-since>SECOND) {
                if(SkinClient.loader().workingCount()!=0) { return; }
                check("disconnect",disconnects==cycle+1&&mc.world==null&&cancelled.state==SkinLoader.State.CANCELLED&&held.ticket()==null,"actual event cancelled pending generation");
                check("disconnect-empty",empty(),"all active/queued/working/reserved empty before rejoin");
                check("cancel-image",field(cancelled,"image")==null,"cancelled ticket retained, raster absent");
                mc.getTextureManager().deleteTexture(heldKey);check("held-deleted",held.getGlTextureId()==0,"suspended owner also deleted");
                cycle++;enter("MENU");
            }
        } catch(Exception|LinkageError x) { fail(mc,x); }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public void render(TickEvent.RenderTickEvent e) {
        if(finished||e.phase!=TickEvent.Phase.END) { return; }
        Minecraft mc=Minecraft.getMinecraft();
        try {
            if(GL11.glGetError()!=0) { glErrors++;throw new IllegalStateException("world GL error"); }
            int count=0;long bytes=0;
            for(ManagedSkin s:owners) {
                // Every generation here has the same size, so uploadedBytes is
                // not cumulative. Count transitions via Ticket identity below.
                SkinLoader.Ticket t=s.ticket();
                if(t!=null&&t.state==SkinLoader.State.UPLOADED&&!observed.contains(t)) {
                    observed.add(t);count++;bytes+=s.uploadedBytes;
                }
            }
            maxUploads=Math.max(maxUploads,count);maxBytes=Math.max(maxBytes,bytes);
            if(count>SkinUploads.COUNT||bytes>SkinUploads.BYTES) { throw new IllegalStateException("frame upload allowance exceeded "+count+" "+bytes); }
            if(count>0) { JsonObject f=new JsonObject();f.addProperty("cycle",cycle);f.addProperty("count",count);f.addProperty("bytes",bytes);frames.add(f); }
            // Observe before a step can delete an owner or replace its ticket.
            // Steps only attach unbound owners or read already-uploaded images.
            if(mc.world!=null) { step(mc); }
        } catch(Exception|LinkageError x) { fail(mc,x); }
    }
    private final Set<SkinLoader.Ticket> observed=Collections.newSetFromMap(new IdentityHashMap<SkinLoader.Ticket,Boolean>());
    private boolean empty() { SkinLoader l=SkinClient.loader();return l.activeCount()==0&&l.workingCount()==0&&l.queuedCount()==0&&l.reservedBytes()==0; }
    private boolean uploadedAll() { for(ManagedSkin s:batch) { if(s.ticket()==null||s.ticket().state!=SkinLoader.State.UPLOADED) { return false; } }return empty(); }
    private void step(Minecraft mc) throws Exception {
        switch(phase) {
            case "WARM":
                if(System.nanoTime()-since<2*SECOND) { break; }
                if(cycle==0) {
                    BufferedImage b=legacyParser.parseUserSkin(new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB));
                    legacyRaster=new WeakReference<>(((DataBufferInt)b.getRaster().getDataBuffer()).getData());
                    check("legacy-parser-control",field(legacyParser,"imageData")==legacyRaster.get(),"original parser strongly retains raster even when caller drops image");
                }
                // Seed real loader tickets without GL owners. This deliberately
                // stages a ready burst, without changing production frame hooks.
                for(int i=0;i<N;i++) { seeded[i]=SkinClient.loader().admit(url(i));tickets.add(seeded[i]); }
                enter("SEED");break;
            case "SEED":
                for(SkinLoader.Ticket t:seeded) { if(t.state==SkinLoader.State.FAILED) { throw new IllegalStateException(t.failure); }if(t.state!=SkinLoader.State.DECODED) { return; } }
                for(SkinLoader.Ticket t:seeded) { capture(t); }
                check("ready-burst",SkinClient.loader().reservedBytes()==2L*2048*2048*4+6L*64*64*4,"two maximum-size and six small rasters ready simultaneously");
                for(int i=0;i<N;i++) { batch[i]=attach(mc,url(i));keys[i]=key(url(i));check("dedup-"+i,batch[i].ticket()==seeded[i],"real renderer attaches staged ticket"); }
                actor.display.setSkinUrl(url(2));actor.textureLocation=keys[2];enter("INITIAL");break;
            case "INITIAL":
                if(!uploadedAll()) { break; }
                verifyPixels(mc,"initial",false);enter("COLLECT");nextGc=0;break;
            case "COLLECT":
                if(System.nanoTime()>=nextGc) { System.gc();nextGc=System.nanoTime()+SECOND/2; }
                for(WeakReference<?> r:rasters) { if(r.get()!=null) { return; } }
                check("cpu-collected",legacyRaster.get()!=null&&field(legacyParser,"imageData")==legacyRaster.get(),"all managed images AND pixel arrays collected with tickets/owners kept; legacy parser control remains");
                for(SkinLoader.Ticket t:tickets) { check("released-"+tickets.indexOf(t),field(t,"image")==null,"retained ticket has no raster"); }
                long[] generations=new long[N];for(int i=0;i<N;i++) { generations[i]=batch[i].generation; }
                mc.refreshResources();
                for(int i=0;i<N;i++) { check("reload-"+i,batch[i].ticket()!=seeded[i]&&batch[i].generation>generations[i]&&batch[i].hasUpload(),"resource reload retains good GL image and replaces ticket");tickets.add(batch[i].ticket()); }
                enter("RELOAD");break;
            case "RELOAD":
                if(!uploadedAll()) { break; }
                verifyPixels(mc,"reload",true);
                for(int i=0;i<N;i++) {
                    int id=batch[i].getGlTextureId();mc.getTextureManager().deleteTexture(keys[i]);
                    check("delete-"+i,!GL11.glIsTexture(id)&&batch[i].getGlTextureId()==0&&batch[i].ticket()==null&&!batch[i].pending(),"manager delete frees GL; retained object cannot revive");
                }
                check("delete-empty",empty(),"no CPU jobs or ready memory after deleting burst");
                recreated=attach(mc,url(2));actor.textureLocation=keys[2];tickets.add(recreated.ticket());enter("RECREATE");break;
            case "RECREATE":
                if(recreated.ticket().state!=SkinLoader.State.UPLOADED||!empty()) { break; }
                check("recreated",recreated!=batch[2]&&gpu(recreated,oracle(false,false)),"same key gets new owner and actual source pixels");
                mc.getTextureManager().deleteTexture(keys[2]);
                actor.textureLocation=DefaultPlayerSkin.getDefaultSkinLegacy();actor.display.setSkinTexture(actor.textureLocation.toString());
                String u=job.getProperty("base")+"/cycles/hold/"+cycle+".png";heldKey=key(u);held=attach(mc,u);cancelled=held.ticket();tickets.add(cancelled);enter("HOLD");break;
            case "HOLD":
                if(!peerStarted("/cycles/hold/"+cycle+".png")) { break; }
                mc.world.sendQuittingDisconnectingPacket();mc.loadWorld(null);mc.displayGuiScreen(new GuiMainMenu());enter("DISCONNECTED");break;
            default:break;
        }
    }
    private void capture(SkinLoader.Ticket t) {
        BufferedImage b=SkinClient.loader().ready(t);rasters.add(new WeakReference<>(b));
        rasters.add(new WeakReference<>(((DataBufferInt)b.getRaster().getDataBuffer()).getData()));
    }
    private BufferedImage oracle(boolean max,boolean alternate) throws Exception {
        return new ImageBufferDownloadAlt().parseUserSkin(ImageIO.read(new File(job.getProperty("fixture"),(max?"max":"small")+(alternate?"-alternate":"")+".png")));
    }
    private void verifyPixels(Minecraft mc,String label,boolean alternate) throws Exception {
        for(int i=0;i<N;i++) { check(label+"-gpu-"+i,gpu(batch[i],oracle(i<2,alternate)),"exact ARGB including alpha at original dimensions"); }
        check(label+"-empty",empty(),"all reservations/worker locals drained");
        String name=out.getName()+"-"+cycle+"-"+label+".png";
        ScreenShotHelper.saveScreenshot(out.getParentFile(),name,mc.displayWidth,mc.displayHeight,mc.getFramebuffer());
        images.add(new File(new File(out.getParentFile(),"screenshots"),name).getPath());
    }
    private boolean gpu(ManagedSkin s,BufferedImage b) {
        int binding=GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D),w=b.getWidth(),h=b.getHeight();
        try {
            GlStateManager.bindTexture(s.getGlTextureId());
            if(GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D,0,GL11.GL_TEXTURE_WIDTH)!=w||GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D,0,GL11.GL_TEXTURE_HEIGHT)!=h) { return false; }
            ByteBuffer data=BufferUtils.createByteBuffer(w*h*4);GL11.glGetTexImage(GL11.GL_TEXTURE_2D,0,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,data);
            for(int y=0;y<h;y++) { for(int x=0;x<w;x++) {
                int j=4*(y*w+x);int argb=((data.get(j+3)&255)<<24)|((data.get(j)&255)<<16)|((data.get(j+1)&255)<<8)|(data.get(j+2)&255);
                if(argb!=b.getRGB(x,y)) { return false; }
            } }return true;
        } finally { b.flush();GlStateManager.bindTexture(binding); }
    }
    private boolean peerStarted(String path) throws Exception {
        File p=new File(job.getProperty("fixture"),"http.jsonl");if(!p.isFile()) { return false; }
        for(String line:Files.readAllLines(p.toPath(),StandardCharsets.UTF_8)) {
            if(!line.endsWith("}")) { continue; }JsonObject r=new JsonParser().parse(line).getAsJsonObject();
            if(r.has("url")&&path.equals(r.get("url").getAsString())&&"start".equals(r.get("event").getAsString())) { return true; }
        }return false;
    }
    private void fail(Minecraft mc,Throwable x) { x.printStackTrace();error=x.toString();finish(mc); }
    private void finish(Minecraft mc) {
        if(finished) { return; }
        try {
            if(error.isEmpty()) {
                check("budget",maxUploads==2&&maxBytes>=16L*1024*1024,"real per-frame uploads: max count="+maxUploads+", max bytes="+maxBytes);
                check("final-empty",empty()&&disconnects==CYCLES,"four complete real lifecycle cycles");
                for(SkinLoader.Ticket t:tickets) { if(field(t,"image")!=null) { throw new IllegalStateException("retained terminal image"); } }
                check("limits",SkinClient.loader().peakReservedBytes()<=SkinLoader.MEMORY&&SkinClient.loader().peakWorkingCount()<=4&&GL11.glGetError()==0,"frozen memory/worker/GL limits");
            }
        } catch(Exception x) { error=x.toString(); }
        finished=true;
        try {
            JsonObject p=new JsonObject();p.addProperty("success",error.isEmpty());p.addProperty("error",error);p.addProperty("phase",phase);
            p.addProperty("cycles",cycle);p.addProperty("disconnects",disconnects);p.addProperty("glErrors",glErrors);
            p.addProperty("maxFrameUploads",maxUploads);p.addProperty("maxFrameBytes",maxBytes);
            p.addProperty("active",SkinClient.loader().activeCount());p.addProperty("reservedBytes",SkinClient.loader().reservedBytes());
            p.addProperty("retainedTickets",tickets.size());p.addProperty("weakRasterReferences",rasters.size());
            p.addProperty("glRenderer",GL11.glGetString(GL11.GL_RENDERER));p.add("checks",checks);p.add("images",images);p.add("frames",frames);
            try(Writer w=Files.newBufferedWriter(out.toPath(),StandardCharsets.UTF_8)) { new GsonBuilder().setPrettyPrinting().create().toJson(p,w); }
            System.out.println("M124 DONE success="+error.isEmpty());
        } catch(Exception x) { x.printStackTrace(); }mc.shutdown();
    }
}
