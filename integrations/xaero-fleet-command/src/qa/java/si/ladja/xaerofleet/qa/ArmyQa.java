package si.ladja.xaerofleet.qa;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Date;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ScreenShotHelper;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import si.ladja.xaerofleet.client.ArmyClient;
import si.ladja.xaerofleet.client.MapMode;
import si.ladja.xaerofleet.client.xaero.MapViewTransform;
import si.ladja.xaerofleet.network.ArmyMarker;
import xaero.map.gui.GuiMap;

/**
 * QA console for playing the army map by hand or by an agent (development only, separate QA jar).
 * Reads {@code <game>/qa/ukazi.txt} (taken and deleted), runs one line per tick and appends results and
 * chat to {@code <game>/qa/izhod.txt}. Lines: {@code /command}, {@code !wait ticks}, {@code !map},
 * {@code !mode 0-3}, {@code !load world-folder}, {@code !close}, {@code !shot name}, {@code !dump}, {@code !centre x z}, {@code !echo text}.
 */
@Mod(modid="armyqa",name="Army QA console",version="1",clientSideOnly=true,dependencies="required-after:xaerofleetcommand")
public final class ArmyQa {
    private final Deque<String> queue=new ArrayDeque<>();
    private int wait,poll;
    private String shot;

    @Mod.EventHandler public void init(FMLInitializationEvent event){
        if(FMLCommonHandler.instance().getSide().isClient())MinecraftForge.EVENT_BUS.register(this);
    }
    private static File dir(){File d=new File(new File(".").getAbsoluteFile(),"qa");d.mkdirs();return d;}
    static void log(String line){out(line);}
    private static void out(String line){
        String stamp=new SimpleDateFormat("HH:mm:ss").format(new Date());
        try{Files.write(new File(dir(),"izhod.txt").toPath(),Collections.singletonList(stamp+" "+line),StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(IOException ignored){}
    }
    // Kdo dela na istem racunalniku: njegova tipka med snemanjem ne odpre okna cez sliko.
    @SubscribeEvent public void window(net.minecraftforge.client.event.GuiOpenEvent e){if(e.getGui()!=null&&(QaCinema.recording()||QaCinema.filming()))e.setCanceled(true);}
    // Padci NPC-jev (M20): koliko jih je padlo in koliko skode so dobili od zadnjega !falls.
    private static int falls;private static float fallen;private static final java.util.Map<String,Integer> WHO=new java.util.TreeMap<>();
    @SubscribeEvent public void hurt(net.minecraftforge.event.entity.living.LivingHurtEvent e){
        if(e.getEntity().world.isRemote||e.getSource()!=net.minecraft.util.DamageSource.FALL||!e.getEntity().getClass().getName().contains("npc"))return;
        synchronized(WHO){falls++;fallen+=e.getAmount();WHO.merge(e.getEntity().getName()+" "+(int)e.getAmount(),1,Integer::sum);}
    }
    @SubscribeEvent public void chat(ClientChatReceivedEvent e){out("CHAT "+e.getMessage().getUnformattedText());}

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        QaCinema.tick();
        if(++poll>=5){
            poll=0;File in=new File(dir(),"ukazi.txt");
            if(in.isFile()){
                try{List<String> lines=Files.readAllLines(in.toPath(),StandardCharsets.UTF_8);Files.delete(in.toPath());
                    for(String l:lines)if(!l.trim().isEmpty() && !l.trim().startsWith("#"))queue.add(l.trim());}
                catch(IOException ex){out("ERR read "+ex);}
            }
        }
        if(wait>0){wait--;return;}
        if(MouseRobot.busy())return;   // the next line waits for the robot to finish
        for(int i=0;i<many;i++){
            String line=queue.poll();if(line==null)return;
            try{run(line);}catch(RuntimeException ex){out("ERR "+line+" -> "+ex);}
            if(wait>0||shot!=null||queue.isEmpty()||!queue.peek().startsWith("/")||!line.startsWith("/"))return;
        }
    }
    /** Commands of the game per tick (!fast n); above 1 they all go straight to the integrated server, in order. */
    private static int many=1;
    // !measure name: from here on every frame; !measure: the result (frames per second, frame times, server tick).
    private static String measured;private static long measuredAt,lastFrame;private static final java.util.List<Integer> frames=new java.util.ArrayList<>();
    private static void frame(){
        long n=System.nanoTime();if(measured!=null&&lastFrame!=0)frames.add((int)((n-lastFrame)/1000));lastFrame=n;
    }
    // Processor time of the client and of the server thread: other programs on the computer do not change it much.
    private static long cpuFrame,cpuTick,measuredTick;
    private static long cpu(boolean server){
        java.lang.management.ThreadMXBean m=java.lang.management.ManagementFactory.getThreadMXBean();if(!server)return m.getCurrentThreadCpuTime();
        for(Thread t:Thread.getAllStackTraces().keySet())if(t.getName().equals("Server thread"))return m.getThreadCpuTime(t.getId());return 0;
    }
    private static void measure(String name){
        if(measured!=null&&!frames.isEmpty()){
            double s=(System.nanoTime()-measuredAt)/1e9;int c=frames.size();java.util.Collections.sort(frames);
            net.minecraft.server.integrated.IntegratedServer srv=Minecraft.getMinecraft().getIntegratedServer();
            double tick=0;if(srv!=null){for(long t:srv.tickTimeArray)tick+=t;tick/=srv.tickTimeArray.length*1e6;}
            out(String.format(java.util.Locale.ROOT,"MEASURE %s s=%.1f fps=%.1f p50=%.2f p95=%.2f p99=%.2f max=%.1f ms serverTick=%.2f ms cpu frame=%.2f tick=%.2f ms",measured,s,c/s,
                    frames.get(c/2)/1e3,frames.get(c*95/100)/1e3,frames.get(c*99/100)/1e3,frames.get(c-1)/1e3,tick,(cpu(false)-cpuFrame)/1e6/c,(cpu(true)-cpuTick)/1e6/Math.max(1,Minecraft.getMinecraft().world.getTotalWorldTime()-measuredTick)));
        }
        measured=name.isEmpty()?null:name;measuredAt=System.nanoTime();frames.clear();lastFrame=0;cpuFrame=cpu(false);cpuTick=cpu(true);measuredTick=Minecraft.getMinecraft().world==null?0:Minecraft.getMinecraft().world.getTotalWorldTime();
    }
    private void run(String line){
        Minecraft mc=Minecraft.getMinecraft();
        String[] p=line.split("\\s+",2);String arg=p.length>1?p[1]:"";
        if(line.startsWith("/")){
            if(mc.player==null){out("ERR no player: "+line);return;}
            if((line.length()>=256||many>1) && mc.getIntegratedServer()!=null){
                // Chat cuts messages at 256 characters: a long command (e.g. NBT gear) runs on the integrated server directly.
                final net.minecraft.server.integrated.IntegratedServer srv=mc.getIntegratedServer();
                final java.util.UUID me=mc.player.getUniqueID();
                srv.addScheduledTask(()->{
                    net.minecraft.entity.player.EntityPlayerMP pl=srv.getPlayerList().getPlayerByUUID(me);
                    if(pl!=null)srv.getCommandManager().executeCommand(pl,line);
                });
                if(many==1||!line.startsWith("/summon")&&!line.startsWith("/entitydata"))out("RUN(server) "+line.substring(0,Math.min(80,line.length()))+"...");return;
            }
            mc.player.sendChatMessage(line);out("RUN "+line);return;
        }
        switch(p[0]){
            case "!wait": wait=Integer.parseInt(arg.trim());return;
            case "!falls": synchronized(WHO){out("FALLS "+falls+" damage="+(int)fallen+" "+(WHO.size()>12?WHO.size()+" kinds":WHO.toString()));falls=0;fallen=0;WHO.clear();}return;
            case "!echo": out("ECHO "+arg);return;
            case "!cfg": { // a switch of CustomNPCs for this run: name value
                try{String[] v=arg.trim().split("\\s+");java.lang.reflect.Field f=Class.forName("noppes.npcs.CustomNpcs").getField(v[0]);f.setInt(null,Integer.parseInt(v[1]));out("CFG "+v[0]+"="+f.getInt(null));}catch(ReflectiveOperationException e){out("ERR cfg "+e);}return;
            }
            case "!pikes": pikes();return; // who holds a pike and what each side knows of it
            case "!fast": many=Math.max(1,Integer.parseInt(arg.trim()));return;
            case "!measure": measure(arg.trim());return;
            case "!load":
                if(mc.world!=null){out("ERR already in a world");return;}
                {
                    // A missing world is made: creative, cheats on, the seed of the original QA world.
                    String name=arg.trim();
                    net.minecraft.world.WorldSettings made=null;
                    if(!new File(new File(".","saves"),name).isDirectory()){
                        made=new net.minecraft.world.WorldSettings(3051024567547162272L,net.minecraft.world.GameType.CREATIVE,
                                true,false,net.minecraft.world.WorldType.DEFAULT).enableCommands();
                    }
                    mc.launchIntegratedServer(name,name,made);out("OK load "+name+(made!=null?" (new)":""));wait=made!=null?600:200;return;
                }
            case "!map":
                mc.displayGuiScreen(new GuiMap(null,null,xaero.map.WorldMapSession.getCurrentSession().getMapProcessor(),mc.player));
                out("OK map");return;
            case "!mode": MapMode.setMode(Integer.parseInt(arg.trim()));out("OK mode "+arg);return;
            case "!connect": { // host port of a development server
                String[] c=arg.trim().split("\\s+");
                mc.displayGuiScreen(new net.minecraft.client.multiplayer.GuiConnecting(new net.minecraft.client.gui.GuiMainMenu(),mc,c[0],Integer.parseInt(c[1])));
                out("OK connect "+arg);return;
            }
            case "!fps": out("FPS "+Minecraft.getDebugFPS()+" "+si.ladja.xaerofleet.diorama.DioramaMap.status());return;
            case "!3d": // switch the model view on the open map
                if(mc.currentScreen instanceof GuiMap){si.ladja.xaerofleet.diorama.DioramaLayer.toggle((GuiMap)mc.currentScreen);
                    out("OK 3d "+si.ladja.xaerofleet.diorama.DioramaSettings.enabled());}else out("ERR no map");
                return;
            case "!close": mc.displayGuiScreen(null);out("OK close");return;
            case "!use": // right click with the held item, through the game's own key binding
                net.minecraft.client.settings.KeyBinding.onTick(mc.gameSettings.keyBindUseItem.getKeyCode());
                out("OK use");return;
            case "!screen": out("SCREEN "+(mc.currentScreen==null?"none":mc.currentScreen.getClass().getName()));return;
            case "!quit":
                out("OK quit");
                if(mc.world!=null){if(mc.getIntegratedServer()==null)mc.world.sendQuittingDisconnectingPacket();mc.loadWorld(null);/* own server: told to stop while it still runs, or the client waits for it for ever */mc.displayGuiScreen(new net.minecraft.client.gui.GuiMainMenu());}
                mc.shutdown();return;
            case "!shot": shot=(arg.isEmpty()?"qa":arg)+".png";return;
            case "!centre": {
                String[] c=arg.trim().split("\\s+");
                if(mc.currentScreen instanceof GuiMap){
                    MapViewTransform v=MapViewTransform.read((GuiMap)mc.currentScreen);
                    boolean done=v!=null && v.centreOn((GuiMap)mc.currentScreen,Double.parseDouble(c[0]),Double.parseDouble(c[1]));
                    out("CENTRE view="+(v!=null)+" applied="+done+(v!=null?" camera="+v.cameraX+","+v.cameraZ+" scale="+v.coordinateScale:""));
                }
                out("OK centre "+arg);return;
            }
            case "!select": { // army name, "all" or "none": like clicking its card
                String a=arg.trim();
                if(a.equals("none"))ArmyClient.selection().clear();
                else if(a.equals("all")){ArmyClient.selection().apply(ArmyClient.living(),si.ladja.xaerofleet.client.SelectionModel.Mode.ADD);}
                else ArmyClient.selection().apply(ArmyClient.armyFlags(a),si.ladja.xaerofleet.client.SelectionModel.Mode.ADD);
                out("OK select "+a+" -> "+ArmyClient.selection().size());return;
            }
            case "!order": { // right click on the map at world x z
                String[] c=arg.trim().split("\\s+");
                out("ORDER "+arg+" sent="+si.ladja.xaerofleet.client.ArmyMapLayer.qaOrder(Double.parseDouble(c[0]),Double.parseDouble(c[1])));return;
            }
            case "!line": case "!next": { // a front drawn with the right button x z x z; or one more point of the route x z
                String[] c=arg.trim().split("\\s+");double[] v=new double[4];
                for(int i=0;i<4;i++)v[i]=Double.parseDouble(c[i%c.length]);
                out("LINE "+arg+" sent="+si.ladja.xaerofleet.client.ArmyMapLayer.qaLine(v[0],v[1],v[2],v[3],p[0].equals("!next")));return;
            }
            case "!aim": { // hold the right button from world x z (the cursor is the other end); "!aim off" lets go
                String[] c=arg.trim().split("\\s+");boolean on=c.length==2;
                out("AIM "+arg+" "+si.ladja.xaerofleet.client.ArmyMapLayer.qaAim(on?Double.parseDouble(c[0]):0,on?Double.parseDouble(c[1]):0,on));return;
            }
            case "!rmb": { // press the right button at world x z, let it go at x z: through the map's own mouse handler
                String[] c=arg.trim().split("\\s+");MapViewTransform v=MapViewTransform.read((GuiMap)mc.currentScreen);
                try{
                    for(int i=0;i<2;i++){
                        int k=c.length>2?2*i:0;
                        set("eventButton",1);set("eventState",i==0);set("event_dwheel",0);
                        set("event_x",(int)v.realX(Double.parseDouble(c[k])));set("event_y",mc.displayHeight-1-(int)v.realY(Double.parseDouble(c[k+1])));
                        MinecraftForge.EVENT_BUS.post(new net.minecraftforge.client.event.GuiScreenEvent.MouseInputEvent.Pre(mc.currentScreen));
                    }
                    out("OK rmb "+arg);
                }catch(ReflectiveOperationException ex){out("ERR rmb "+ex);}
                return;
            }
            case "!left": { // down x z [hold: as if the button stayed down] | wheel n | up x z | drag x z x z: the left button through the map's own mouse handler
                String[] c=arg.trim().split("\\s+");MapViewTransform v=MapViewTransform.read((GuiMap)mc.currentScreen);
                try{
                    if(c[0].equals("drag")){run("!left down "+c[1]+" "+c[2]);run("!left up "+c[3]+" "+c[4]);return;}
                    boolean turn=c[0].equals("wheel");
                    set("eventButton",turn?-1:0);set("eventState",c[0].equals("down"));set("event_dwheel",turn?120*Integer.parseInt(c[1]):0);
                    if(!turn){set("event_x",(int)v.realX(Double.parseDouble(c[1])));set("event_y",mc.displayHeight-1-(int)v.realY(si.ladja.xaerofleet.diorama.DioramaMap.groundV(Double.parseDouble(c[1]),Double.parseDouble(c[2]))));}
                    boolean taken=MinecraftForge.EVENT_BUS.post(new net.minecraftforge.client.event.GuiScreenEvent.MouseInputEvent.Pre(mc.currentScreen));
                    if(c[0].equals("down") && c.length>3)si.ladja.xaerofleet.client.ArmyMapLayer.qaCarry();
                    out("OK left "+arg+" taken="+taken);
                }catch(ReflectiveOperationException ex){out("ERR left "+ex);}
                return;
            }
            case "!clicks": case "!drags": case "!boxes": out(MouseRobot.start(p[0],arg));return;   // a mouse below LWJGL: see MouseRobot
            case "!mouse": { // move the cursor to window pixels x y (from the top left), e.g. off the flags before a shot
                String[] c=arg.trim().split("\\s+");
                org.lwjgl.input.Mouse.setCursorPosition(Integer.parseInt(c[0]),mc.displayHeight-1-Integer.parseInt(c[1]));
                out("OK mouse "+arg);return;
            }
            case "!button": { // press the first visible button of the open screen whose label starts with the text
                if(mc.currentScreen==null){out("ERR no screen");return;}
                try{
                    java.lang.reflect.Field f=field(net.minecraft.client.gui.GuiScreen.class,"buttonList","field_146292_n");
                    @SuppressWarnings("unchecked") List<net.minecraft.client.gui.GuiButton> list=(List<net.minecraft.client.gui.GuiButton>)f.get(mc.currentScreen);
                    for(net.minecraft.client.gui.GuiButton b:list)if(b.visible && b.displayString.startsWith(arg.trim())){
                        java.lang.reflect.Method m=method(mc.currentScreen.getClass(),"actionPerformed","func_146284_a");
                        out("OK button "+b.displayString+(b.enabled?"":" (disabled, not pressed)"));
                        if(b.enabled)m.invoke(mc.currentScreen,b);
                        return;
                    }
                    out("ERR no button "+arg);
                }catch(ReflectiveOperationException ex){out("ERR button "+ex);}
                return;
            }
            case "!type": { // set the text of the first text field of the open screen
                if(mc.currentScreen==null){out("ERR no screen");return;}
                try{
                    for(Class<?> c=mc.currentScreen.getClass();c!=null;c=c.getSuperclass())
                        for(java.lang.reflect.Field f:c.getDeclaredFields())if(f.getType()==net.minecraft.client.gui.GuiTextField.class){
                            f.setAccessible(true);((net.minecraft.client.gui.GuiTextField)f.get(mc.currentScreen)).setText(arg);out("OK type "+arg);return;
                        }
                }catch(ReflectiveOperationException ex){out("ERR type "+ex);return;}
                out("ERR no text field");return;
            }
            case "!zoom": // map pixels per block, like the mouse wheel
                if(mc.currentScreen instanceof GuiMap){
                    double s=Double.parseDouble(arg.trim());
                    for(String f:new String[]{"scale","userScale","destScale"})try{
                        java.lang.reflect.Field fl=GuiMap.class.getDeclaredField(f);fl.setAccessible(true);fl.setDouble(mc.currentScreen,s);
                    }catch(ReflectiveOperationException|RuntimeException ignored){}
                }
                out("OK zoom "+arg);return;
            case "!dump":
                out("DUMP markers="+ArmyClient.markers().size()+" selected="+ArmyClient.selection().size()+" screen="
                        +(mc.currentScreen==null?"-":mc.currentScreen.getClass().getSimpleName())+" mode="+MapMode.current()
                        +(mc.player==null?"":String.format(" player=%.1f,%.1f,%.1f",mc.player.posX,mc.player.posY,mc.player.posZ)));
                for(ArmyMarker m:ArmyClient.markers())
                    out("  "+m.name+" "+m.kind+" at "+m.x+","+m.y+","+m.z+" n="+m.members+" state="+m.state+" mode="+m.mode+" shape="+m.shape+" stance="+m.stance+(m.commandable?"":" view"));
                return;
            default: {
                String r=QaCinema.command(p[0],arg); // camera and recorder: !cam !look !orbit !track !camstop !hud !rec
                out(r!=null?r:"ERR unknown "+line);
            }
        }
    }
    private static void set(String name,Object value) throws ReflectiveOperationException{
        java.lang.reflect.Field f=org.lwjgl.input.Mouse.class.getDeclaredField(name);f.setAccessible(true);f.set(null,value);
    }
    private static java.lang.reflect.Field field(Class<?> c,String... names) throws NoSuchFieldException{
        for(String n:names)try{java.lang.reflect.Field f=c.getDeclaredField(n);f.setAccessible(true);return f;}catch(NoSuchFieldException ignored){}
        throw new NoSuchFieldException(names[0]);
    }
    private static java.lang.reflect.Method method(Class<?> c,String... names) throws NoSuchMethodException{
        for(;c!=null;c=c.getSuperclass())for(String n:names)try{
            java.lang.reflect.Method m=c.getDeclaredMethod(n,net.minecraft.client.gui.GuiButton.class);m.setAccessible(true);return m;
        }catch(NoSuchMethodException ignored){}
        throw new NoSuchMethodException(names[0]);
    }
    @SubscribeEvent public void render(TickEvent.RenderTickEvent e){
        if(e.phase==TickEvent.Phase.START){QaCinema.frameStart();return;}
        QaCinema.frameEnd();frame();
        String played=MouseRobot.frame();if(played!=null)out(played);
        if(shot==null)return;
        Minecraft mc=Minecraft.getMinecraft();
        ScreenShotHelper.saveScreenshot(new File(".").getAbsoluteFile(),shot,mc.displayWidth,mc.displayHeight,mc.getFramebuffer());
        out("SHOT screenshots/"+shot);shot=null;
    }
    private static int[] pikes(net.minecraft.world.World w){
        int held=0,known=0,flags=0,all=0;
        for(net.minecraft.entity.Entity e:new java.util.ArrayList<>(w.loadedEntityList)){
            if(!(e instanceof net.minecraft.entity.EntityLivingBase)||!e.getClass().getName().startsWith("noppes.npcs.entity."))continue;
            all++;
            try{
                net.minecraft.item.ItemStack h=((net.minecraft.entity.EntityLivingBase)e).getHeldItemMainhand();
                boolean pike=String.valueOf(h.getItem().getRegistryName()).endsWith("_pike");
                if(pike)held++;
                if(e.getClass().getField("rwPike").getBoolean(e)&&pike)known++;
                if(e.getClass().getField("rwBanner").getBoolean(e))flags++;
            }catch(Exception x){out("ERR "+x);return new int[4];}
        }
        return new int[]{all,held,known,flags};
    }
    private static void pikes(){
        Minecraft mc=Minecraft.getMinecraft();
        out("PIKES client all/held/known/banners "+java.util.Arrays.toString(pikes(mc.world))+" server "+java.util.Arrays.toString(pikes(mc.getIntegratedServer().getWorld(0))));
    }
}
