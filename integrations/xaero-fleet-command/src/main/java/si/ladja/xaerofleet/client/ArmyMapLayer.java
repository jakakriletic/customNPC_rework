package si.ladja.xaerofleet.client;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.*;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import si.ladja.xaerofleet.XaeroFleetCommandMod;
import si.ladja.xaerofleet.client.xaero.MapViewTransform;
import si.ladja.xaerofleet.diorama.DioramaMap;
import si.ladja.xaerofleet.network.*;
import xaero.map.gui.GuiMap;

/**
 * The army command map (v0.1.14 UI): a roster of armies in their colours, formation/speed/stance controls,
 * visible march targets, tactical pause and army creation/recruiting, on top of the v0.1.13 gestures
 * (click a flag, double click its army, Ctrl+drag box, right click to move).
 */
public final class ArmyMapLayer {
    private MapViewTransform view;
    private int ticks=40,shape=4,scroll;
    private double speed=1.0,boxX,boxY;
    private boolean engage=true,boxing,add,tookPress,tookRight,emptyPress,naming;
    private double pressX,pressY;
    private UUID lastClick;
    private String lastCard="",pendingArmy="",confirmDisband="";
    private long lastClickAt,lastOrder,lastCardAt,confirmAt;
    private boolean ranLast;private double[] lastMove;
    private final StringBuilder nameBuf=new StringBuilder();
    /** Real pixels per block from which single soldiers are drawn. */
    private static final double SOLDIERS_FROM=1.2;
    /** The right button is held on the map: a short click sends the army there, a drawn line is the front it takes. */
    private boolean aiming;
    private double aimX,aimY;
    /** v0.1.19: a flag is held with the left button; moved, it carries the selection to where it is let go. The wheel turns the front. */
    private boolean holding,carrying;
    private double carryYaw=Double.NaN;
    /** A held flag that was selected already: only a click without a drag makes it the whole selection. */
    private UUID pick;
    private int liveTicks;
    /** Rings that spread where an order was given or a fight began: x, z, time, colour. */
    private final List<double[]> pings=new ArrayList<>();
    private final Map<String,String> lastState=new HashMap<>();
    /** Last requested destination per army (lower-case name): x, z, time set. Shown until the army stops marching. */
    private final Map<String,double[]> targets=new HashMap<>();
    private static final String[] SHAPE_SHORT={"Legion","Column","Ring","Swarm","Free"};
    /** Button order in the formation row: Free first, as it is the default and most robust move. */
    private static final int[] SHAPE_ORDER={4,0,1,2,3};
    private static final int PANEL_W=192,PX=6,PY=30;
    private static final int GOLD=0xFFFFD54A,TEXT=0xFFE8EEF2,DIM=0xFF9AA7B4,BG=0xE0141B22,CARD=0xC0222C36,EDGE=0x50FFFFFF,LOSS=0xFFFF6B5E;
    /** Blocks between the main body and the target below which a march reads as arriving. */
    private static final double ARRIVING=4;
    private int px1=PX+PANEL_W,py1=200;
    private final List<int[]> buttons=new ArrayList<>();   // x0,y0,x1,y1,id (negative: disabled)
    private final Map<Integer,String> tips=new HashMap<>();
    private final List<Object[]> cards=new ArrayList<>();  // int[]{x0,y0,x1,y1}, String army
    /** Where each flag was drawn last frame (screen x, y): nearby flags stand side by side, clicks follow them. */
    private final Map<UUID,FlagLayout> flagAt=new LinkedHashMap<>();
    private static ArmyMapLayer instance;
    public ArmyMapLayer(){instance=this;}
    /** QA console only: the same order a right click at world x, z gives the current selection. */
    public static boolean qaOrder(double x,double z){
        if(instance==null || instance.view==null || ArmyClient.selection().isEmpty())return false;
        instance.lastOrder=0;instance.move(instance.plan(x,z,x,z,false,false),false,x,z);return true;
    }
    /** QA console only: a front drawn with the right button from one world place to another; or one more point of the route. */
    public static boolean qaLine(double ax,double az,double bx,double bz,boolean append){
        if(instance==null || instance.view==null || ArmyClient.selection().isEmpty())return false;
        instance.lastOrder=0;instance.move(instance.plan(ax,az,bx,bz,ax!=bx || az!=bz,append),append,(ax+bx)/2,(az+bz)/2);return true;
    }
    /** QA console only: hold the right button from here to there (world), to look at the ghosts; false lets go without an order. */
    public static boolean qaAim(double ax,double az,boolean hold){
        if(instance==null || instance.view==null)return false;
        instance.aiming=instance.qaHeld=hold;instance.aimX=instance.view.screenX(ax);instance.aimY=instance.view.screenY(DioramaMap.groundV(ax,az));return true;
    }
    /** QA console only: the flag pressed with !left down is carried as if the button stayed down, till the release. */
    public static void qaCarry(){if(instance!=null && instance.holding)instance.carrying=instance.qaHeld=true;}
    private boolean qaHeld;
    private final LostRelease release=new LostRelease();

    // ------------------------------------------------------------------ lifecycle
    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        boolean open=Minecraft.getMinecraft().currentScreen instanceof GuiMap;
        if(++ticks>=20 && open && XaeroFleetCommandMod.serverSupportsArmies() && MapViewTransform.isSupported()){
            ticks=0;FleetNetwork.CHANNEL.sendToServer(new ArmyRequest());
        }
        // Soldiers and routes four times a second while the army map is open.
        if(++liveTicks>=5 && open && view!=null && active() && routes()){
            liveTicks=0;
            Minecraft mc=Minecraft.getMinecraft();
            int reach=view.pixelsPerBlock<SOLDIERS_FROM?0:(int)Math.ceil(Math.max(mc.displayWidth,mc.displayHeight)/2.0/view.pixelsPerBlock*view.coordinateScale)+24;
            FleetNetwork.CHANNEL.sendToServer(new ArmyLiveRequest((int)Math.round(view.cameraX*view.coordinateScale),(int)Math.round(view.cameraZ*view.coordinateScale),reach));
        }
        if(open && active())news();
        // The release itself is handled in mouse(); this only lets go of what no event will end any more.
        if(release.tick((aiming || holding || boxing) && !qaHeld,Mouse.isButtonDown(aiming?1:0)))boxing=aiming=holding=carrying=false;
        if(!MapMode.isArmyMap()){boxing=tookPress=tookRight=emptyPress=aiming=holding=carrying=false;naming=false;}
        // A march target goes when its army stops marching (some time after the order, so a late snapshot does not clear it).
        long now=System.currentTimeMillis();
        for(Iterator<Map.Entry<String,double[]>> it=targets.entrySet().iterator();it.hasNext();){
            Map.Entry<String,double[]> t=it.next();
            if(now-(long)t.getValue()[2]<4000)continue;
            boolean marching=false,seen=false;
            for(ArmyMarker m:ArmyClient.markers()){
                String n=m.name.toLowerCase(Locale.ROOT);
                if(n.equals(t.getKey()) || n.startsWith(t.getKey()+"-")){seen=true;marching|=ArmyText.active(m.state);}
            }
            if(seen && !marching)it.remove();
        }
        if(!pendingArmy.isEmpty())for(ArmyMarker m:ArmyClient.markers())if(m.name.equalsIgnoreCase(pendingArmy)){pendingArmy="";break;}
    }
    @SubscribeEvent public void open(GuiOpenEvent e){
        view=null;flagAt.clear();boxing=tookPress=tookRight=emptyPress=aiming=holding=carrying=false;naming=false;pings.clear();lastState.clear();
        if(e.getGui() instanceof GuiMap)ticks=40;     // ask for armies on the first tick, not after a second
        else MapPause.reset();                        // closing the map never leaves the game paused
    }
    @SubscribeEvent public void disconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent e){
        Minecraft.getMinecraft().addScheduledTask(()->{ArmyClient.clear();targets.clear();view=null;pendingArmy="";});
    }
    /** CNPC answers commands sent from this panel in chat, which the map hides: repeat them on the map. */
    @SubscribeEvent public void chat(ClientChatReceivedEvent e){
        if(!(Minecraft.getMinecraft().currentScreen instanceof GuiMap) || !MapMode.isArmyMap())return;
        String text=e.getMessage().getUnformattedText();
        if(!text.startsWith("RWARMY") || ArmyText.quiet(text))return;
        String lower=text.toLowerCase(Locale.ROOT);
        boolean bad=lower.contains("needs")||lower.contains("invalid")||lower.contains("unknown")||lower.contains("no npc")
                ||lower.contains("exists")||lower.contains("denied")||lower.contains(" not ");
        MapToast.show(ArmyText.reply(text),bad?MapToast.BAD:MapToast.GOOD);
    }
    private static boolean freeForAll(){
        return XaeroFleetCommandMod.serverSupportsFreeForAll() || Minecraft.getMinecraft().isIntegratedServerRunning();
    }
    /** Facing, front, points one after another and single soldiers (map v0.1.17 on both ends). */
    private static boolean routes(){
        return XaeroFleetCommandMod.serverSupportsRoutes() || Minecraft.getMinecraft().isIntegratedServerRunning();
    }
    /** The chosen formation; on a new server every formation walks free for all, so only the shape at the goal is left to choose. */
    private int form(){return routes()?(shape>2?0:shape):shape==4 && !freeForAll()?0:shape;}
    /** What the player should hear about without looking for it: an army of his met an enemy, came to its goal, or fell. */
    private void news(){
        for(Row r:roster(view==null?0:view.dimension)){
            if(!r.command || r.main==null)continue;
            String now=r.destroyed && !r.loaded?"destroyed":!r.loaded?"away":r.fighting>0?"fighting":ArmyText.active(r.state)?"marching":r.state;
            String key=r.name.toLowerCase(Locale.ROOT),was=lastState.put(key,now);
            if(was==null || was.equals(now))continue;
            if(now.equals("fighting")){
                ping(r.main.x,r.main.z,0xFFFF5A40);MapToast.show(r.name+" is in combat",MapToast.BAD);sound(net.minecraft.init.SoundEvents.BLOCK_NOTE_BELL,0.8F);
            }else if(now.equals("destroyed"))MapToast.show(r.name+" was destroyed",MapToast.BAD);
            else if(now.equalsIgnoreCase("ARRIVED") && was.equals("marching")){
                ping(r.main.x,r.main.z,ArmyText.colour(r.name));MapToast.show(r.name+" has arrived",MapToast.GOOD);
            }
        }
    }
    private void ping(double x,double z,int colour){pings.add(new double[]{x,z,System.currentTimeMillis(),colour});}
    private static void sound(net.minecraft.util.SoundEvent s,float pitch){
        Minecraft.getMinecraft().getSoundHandler().playSound(net.minecraft.client.audio.PositionedSoundRecord.getMasterRecord(s,pitch));
    }
    private boolean active(){return MapMode.isArmyMap() && XaeroFleetCommandMod.serverSupportsArmies();}

    // ------------------------------------------------------------------ roster model
    /** One row per army: its flags summed, the state of its main body. */
    private static final class Row{String name;int members,flags,fighting,losses;String state="NONE",shape="",stance="",owner="";boolean command,loaded,destroyed;ArmyMarker main;}
    private List<Row> roster(int dimension){
        Map<String,Row> rows=new LinkedHashMap<>();
        for(ArmyMarker m:ArmyClient.markers()){
            if(m.dimension!=dimension)continue;
            Row r=rows.computeIfAbsent(m.name.toLowerCase(Locale.ROOT),k->{Row n=new Row();n.name=m.name;return n;});
            if(!ArmyText.absent(m.kind)){r.members+=m.members;r.loaded=true;}
            r.destroyed|="destroyed".equals(m.kind);r.fighting+=m.fighting;r.losses+=m.losses;
            r.flags++;r.command|=m.commandable;r.owner=m.owner;
            if(r.main==null || "main".equals(m.kind)){r.main=m;r.state=m.state;r.shape=routes()?m.shape:ArmyText.formation(m.mode,m.shape);r.stance=m.stance;}
        }
        List<Row> out=new ArrayList<>(rows.values());
        out.sort((a,b)->a.command!=b.command?(a.command?-1:1):a.name.compareToIgnoreCase(b.name));
        return out;
    }
    private boolean armySelected(String name){
        Set<UUID> flags=ArmyClient.armyFlags(name);
        if(flags.isEmpty())return false;
        for(UUID id:flags)if(!ArmyClient.selection().contains(id))return false;
        return true;
    }

    /** Where on the map's z axis a flag is drawn: on the model view higher ground lies further north. */
    private static double mapZ(ArmyMarker m){return ArmyClient.atZ(m,System.currentTimeMillis())-DioramaMap.rise(m.y);}
    private static double mapX(ArmyMarker m){return ArmyClient.atX(m,System.currentTimeMillis());}

    // ------------------------------------------------------------------ drawing
    @SubscribeEvent(priority=EventPriority.LOW) public void draw(GuiScreenEvent.DrawScreenEvent.Post e){
        if(!(e.getGui() instanceof GuiMap) || !active())return;
        GuiMap map=(GuiMap)e.getGui();view=MapViewTransform.read(map);if(view==null)return;
        Minecraft mc=Minecraft.getMinecraft();FontRenderer font=mc.fontRenderer;
        double mx=Mouse.getX()/view.guiScale,my=(mc.displayHeight-Mouse.getY()-1)/view.guiScale;
        long now=System.currentTimeMillis();
        px1=PX+PANEL_W;py1=panelBottom(map);   // clear of Xaero's buttons at the bottom left
        boolean overPanel=panel(mx,my);

        // March targets first, under the flags.
        double phase=(now%1000)/1000.0*8;
        if(routes())drawRoutes(font,now,phase);
        else for(Map.Entry<String,double[]> t:targets.entrySet()){
            double tx=view.screenX(t.getValue()[0]),ty=view.screenY(DioramaMap.groundV(t.getValue()[0],t.getValue()[1]));
            int colour=ArmyText.colour(t.getKey());
            boolean sel=armySelected(t.getKey());
            for(ArmyMarker m:ArmyClient.markers()){
                String n=m.name.toLowerCase(Locale.ROOT);
                if(m.dimension!=view.dimension || ArmyText.absent(m.kind) || !(n.equals(t.getKey()) || n.startsWith(t.getKey()+"-")))continue;
                // A dark solid underlay keeps the dashed march line readable on grass, sand and snow.
                MapDraw.line(view.screenX(mapX(m)),view.screenY(mapZ(m)),tx,ty,(float)(view.guiScale*(sel?3.0:2.2)),sel?0x90000000:0x60000000,0,0);
                MapDraw.line(view.screenX(mapX(m)),view.screenY(mapZ(m)),tx,ty,(float)(view.guiScale*(sel?1.5:1.0)),MapDraw.withAlpha(colour,sel?0.95F:0.6F),5,-phase);
            }
            double pulse=sel?Math.sin(now/220.0)*1.5:0;
            MapDraw.ring(tx,ty,8+pulse,(float)view.guiScale,MapDraw.withAlpha(0xFF000000,0.5F));
            MapDraw.ring(tx,ty,7+pulse,(float)view.guiScale,MapDraw.withAlpha(colour,sel?1F:0.7F));
            MapDraw.rect(tx-1,ty-4,tx+1,ty+4,colour);MapDraw.rect(tx-4,ty-1,tx+4,ty+1,colour);
        }
        // Aim preview: where a right click would send the selection.
        drawSoldiers(now);
        drawPings(now);
        if(holding && !carrying && !qaHeld && Mouse.isButtonDown(0) && Math.hypot(mx-aimX,my-aimY)*view.guiScale>=6)carrying=true;
        if(aiming || carrying)drawAim(font,mx,my);
        else if(!ArmyClient.selection().isEmpty() && !overPanel && my>28 && !boxing){
            double cx=0,cz=0;int n=0;
            for(ArmyMarker m:ArmyClient.selectedFlags())if(m.dimension==view.dimension){cx+=mapX(m);cz+=mapZ(m);n++;}
            if(n>0){
                MapDraw.line(view.screenX(cx/n),view.screenY(cz/n),mx,my,(float)view.guiScale,0x70FFFFFF,3,0);
                MapDraw.ring(mx,my,6,(float)view.guiScale,0xA0FFFFFF);
                if(hit(mx,my)==null)font.drawStringWithShadow("right click: go here",(float)mx+9,(float)my+5,0xB0FFFFFF);
            }
        }

        // Use the physical display for markers. The map and roster keep their own GUI scale.
        int unit=FlagLayout.pixelSize(view.guiScale);
        double ratio=unit/view.guiScale;
        int right=mc.displayWidth/unit, bottom=mc.displayHeight/unit;
        flagAt.clear();
        List<ArmyMarker> flags=new ArrayList<>();
        for(ArmyMarker m:ArmyClient.markers())if(m.dimension==view.dimension)flags.add(m);
        flags.sort(Comparator.comparingDouble((ArmyMarker m)->view.realX(mapX(m))).thenComparingDouble(m->view.realY(mapZ(m))));
        GlStateManager.pushMatrix();
        try {
            GlStateManager.scale(ratio,ratio,1.0);
            for(ArmyMarker m:flags){
                int tx=(int)Math.round(view.realX(mapX(m))/unit),ty=(int)Math.round(view.realY(mapZ(m))/unit);
                if(tx<2 || tx>=right-2 || ty<29/ratio || ty>=bottom-8)continue;
                if(panel(tx*ratio,ty*ratio))continue;
                boolean main="main".equals(m.kind);
                String count=flagCount(m);
                int left=(ty*ratio<=py1+10 && tx*ratio>px1)?(int)Math.ceil(px1/ratio)+2:0;
                FlagLayout pos=FlagLayout.place(flagAt.values(),tx,ty,main,font.getStringWidth(count),
                        left,right,(int)Math.ceil(28/ratio),bottom);
                flagAt.put(ArmyClient.flagId(m),pos);
                if(pos.x!=tx || pos.y+4!=ty){
                    int colour=m.commandable?ArmyText.colour(m.name):0xFF8A949E;
                    MapDraw.line(tx,ty,pos.x,pos.y+4,1F,0xC0FFFFFF,0,0);
                    MapDraw.rect(tx-1.5,ty-1.5,tx+1.5,ty+1.5,0xC0000000);
                    MapDraw.rect(tx-0.5,ty-0.5,tx+0.5,ty+0.5,colour);
                }
            }
            List<int[]> labels=new ArrayList<>();
            for(FlagLayout f:flagAt.values())labels.add(new int[]{f.x-2,f.y-f.height-3,f.x+f.width+3,f.y+5});
            for(Map.Entry<UUID,FlagLayout> item:flagAt.entrySet()){
                UUID id=item.getKey();
                ArmyMarker m=ArmyClient.flag(id);
                FlagLayout pos=item.getValue();
                int x=pos.x,y=pos.y,bw=pos.width,bh=pos.height;
                boolean selected=ArmyClient.selection().contains(id);
                boolean main="main".equals(m.kind),known=ArmyText.absent(m.kind),dead="destroyed".equals(m.kind);
                int colour=m.commandable?ArmyText.colour(m.name):0xFF8A949E;
                if(selected)MapDraw.frame(x-3,y-bh-5,x+bw+3,y+3,1,GOLD);
                MapDraw.rect(x-1.5,y-bh-3,x+1.5,y+5,0xE0000000);
                MapDraw.rect(x-0.5,y-bh-2,x+0.5,y+4,0xFFE0D8C0);
                MapDraw.rect(x+0.5,y-bh-3,x+bw+1.5,y+1,0xE0000000);
                if(dead){
                    MapDraw.frame(x+1,y-bh-2,x+bw+1,y,1,colour);
                    MapDraw.line(x+3,y-bh,x+bw-1,y-2,unit,0xFFE04A3A,0,0);
                    MapDraw.line(x+3,y-2,x+bw-1,y-bh,unit,0xFFE04A3A,0,0);
                }else{
                    if(known)MapDraw.frame(x+1,y-bh-2,x+bw+1,y,1,colour);
                    else MapDraw.rect(x+1,y-bh-2,x+bw+1,y,colour);
                    String count=flagCount(m);
                    font.drawString(count,x+1+(bw-font.getStringWidth(count))/2,y-bh+1,known?TEXT:0xFF101010);
                }
                boolean fighting=main && m.fighting>0;
                if(fighting){
                    int c=MapDraw.withAlpha(0xFFFF5A40,0.65F+0.35F*(float)Math.sin(now/150.0));
                    double sx=pos.cx(),sy=y-bh-9;
                    MapDraw.line(sx-4,sy-4,sx+4,sy+4,unit*1.5F,c,0,0);
                    MapDraw.line(sx+4,sy-4,sx-4,sy+4,unit*1.5F,c,0,0);
                }
                // The roster and hover tooltip identify other armies without covering the terrain.
                if(selected && main){
                    int lw=font.getStringWidth(m.name);
                    int lx=Math.max(2,Math.min(right-lw-2,(int)pos.cx()-lw/2));
                    int ly=ArmyText.freeRow(labels,lx-2,y-bh-(fighting?25:15),lx+lw+2,10);
                    if(ly!=ArmyText.NO_ROW && ly>28/ratio){
                        labels.add(new int[]{lx-2,ly-1,lx+lw+2,ly+9});
                        MapDraw.rect(lx-2,ly-1,lx+lw+2,ly+9,0xC0000000);
                        font.drawStringWithShadow(m.name,lx,ly,GOLD);
                    }
                }
                if("BLOCKED".equalsIgnoreCase(m.state))font.drawStringWithShadow("!",x-6,y-bh-1,0xFFFF5040);
            }
        }finally{GlStateManager.popMatrix();}
        ArmyMarker hover=overPanel?null:hit(mx,my);

        if(boxing){
            MapDraw.rect(boxX,boxY,mx,my,0x20FFD54A);MapDraw.frame(boxX,boxY,mx,my,1,GOLD);
        }
        if(MapPause.paused()){
            String p="PAUSED  -  P to resume";int w=font.getStringWidth(p);
            MapDraw.rect(map.width/2-w/2-8,30,map.width/2+w/2+8,44,0xD0402020);
            font.drawStringWithShadow(p,map.width/2-w/2,33,0xFFFFE0A0);
        }
        drawPanel(mc,map,mx,my);
        if(hover!=null)tooltip(mc,map,hover,mx,my);
    }

    /** The way an army still has to go: x, z of its points, or null when it does not march. */
    private double[] ahead(String army){
        double[] r=ArmyField.route(army,view.dimension);
        if(r!=null)return Arrays.copyOfRange(r,1,r.length);
        double[] t=targets.get(army.toLowerCase(Locale.ROOT));
        return t==null?null:new double[]{t[0],t[1]};
    }
    private static double length(double x,double z,double[] way){
        double sum=0;for(int i=0;i+1<way.length;i+=2){sum+=Math.hypot(way[i]-x,way[i+1]-z);x=way[i];z=way[i+1];}
        return sum;
    }
    /** March lines from every group of an army through its points to the goal, with the way it will face there. */
    private void drawRoutes(FontRenderer font,long now,double phase){
        Set<String> done=new HashSet<>();
        for(ArmyMarker first:ArmyClient.markers()){
            if(first.dimension!=view.dimension || !first.commandable || "destroyed".equals(first.kind) || !done.add(first.name.toLowerCase(Locale.ROOT)))continue;
            double[] r=ArmyField.route(first.name,view.dimension);
            if(r==null || r.length<3)continue;
            int colour=ArmyText.colour(first.name),n=(r.length-1)/2;boolean sel=armySelected(first.name);
            double[] sx=new double[n],sy=new double[n];
            for(int i=0;i<n;i++){sx[i]=view.screenX(r[1+2*i]);sy[i]=view.screenY(DioramaMap.groundV(r[1+2*i],r[2+2*i]));}
            for(ArmyMarker m:ArmyClient.markers()){
                if(m.dimension==view.dimension && !ArmyText.absent(m.kind) && m.name.equalsIgnoreCase(first.name))
                    march(view.screenX(mapX(m)),view.screenY(mapZ(m)),sx[0],sy[0],colour,sel,phase);
            }
            for(int i=1;i<n;i++)march(sx[i-1],sy[i-1],sx[i],sy[i],colour,sel,phase);
            for(int i=0;i<n-1;i++){
                String s=Integer.toString(i+1);
                MapDraw.dot(sx[i],sy[i],6,0xB0000000);MapDraw.ring(sx[i],sy[i],6,(float)view.guiScale,colour);
                font.drawStringWithShadow(s,(float)(sx[i]-font.getStringWidth(s)/2.0+0.5),(float)sy[i]-4,TEXT);
            }
            double tx=sx[n-1],ty=sy[n-1],pulse=sel?Math.sin(now/220.0)*1.5:0;
            MapDraw.ring(tx,ty,8+pulse,(float)view.guiScale,MapDraw.withAlpha(0xFF000000,0.5F));
            MapDraw.ring(tx,ty,7+pulse,(float)view.guiScale,MapDraw.withAlpha(colour,sel?1F:0.7F));
            MapDraw.rect(tx-1,ty-3,tx+1,ty+3,colour);MapDraw.rect(tx-3,ty-1,tx+3,ty+1,colour);
            if(!Double.isNaN(r[0])){
                double a=Math.toRadians(r[0]);
                MapDraw.pointer(tx,ty,Math.atan2(Math.cos(a),-Math.sin(a)),10+pulse,6,colour);
            }
        }
    }
    private void march(double x0,double y0,double x1,double y1,int colour,boolean sel,double phase){
        // A dark solid underlay keeps the dashed march line readable on grass, sand and snow.
        MapDraw.line(x0,y0,x1,y1,(float)(view.guiScale*(sel?3.0:2.2)),sel?0x90000000:0x60000000,0,0);
        MapDraw.line(x0,y0,x1,y1,(float)(view.guiScale*(sel?1.5:1.0)),MapDraw.withAlpha(colour,sel?0.95F:0.6F),5,-phase);
    }
    /** Every soldier as a dot in the colour of his army; the rim of a fighting one flashes. */
    private void drawSoldiers(long now){
        if(!routes() || view.pixelsPerBlock<SOLDIERS_FROM)return;
        double half=Math.max(1.5,Math.min(4,view.pixelsPerBlock*0.42))/view.guiScale,line=1/view.guiScale;
        double w=view.centreX*2/view.guiScale,h=view.centreY*2/view.guiScale;
        long step=ArmyField.step();
        for(Map.Entry<String,Map<Integer,ArmyField.Man>> army:ArmyField.men(view.dimension,now).entrySet()){
            double[] calm=new double[2*army.getValue().size()],fight=new double[calm.length];int c=0,f=0;
            for(ArmyField.Man m:army.getValue().values()){
                double x=m.atX(now,step),z=m.atZ(now,step);
                double sx=view.realX(x)/view.guiScale,sy=view.realY(DioramaMap.groundV(x,z))/view.guiScale;
                if(sx<-4 || sy<24 || sx>w+4 || sy>h+4 || panel(sx,sy))continue;
                if(m.state==2){fight[2*f]=sx;fight[2*f+1]=sy;f++;}else{calm[2*c]=sx;calm[2*c+1]=sy;c++;}
            }
            int colour=ArmyText.colour(army.getKey());
            if(armySelected(army.getKey())){MapDraw.squares(calm,c,half+2*line,GOLD);MapDraw.squares(fight,f,half+3*line,GOLD);}
            // The colour of the army stays, so both sides of a battle can be told apart: only the rim of a fighting man flashes.
            MapDraw.squares(calm,c,half+line,0xE0000000);MapDraw.squares(fight,f,half+2*line,(now/200)%2==0?0xFFFFFFFF:0xFF701008);
            MapDraw.squares(calm,c,half,colour);MapDraw.squares(fight,f,half,colour);
        }
    }
    private void drawPings(long now){
        for(Iterator<double[]> it=pings.iterator();it.hasNext();){
            double[] p=it.next();double t=(now-p[2])/900.0;
            if(t>=1){it.remove();continue;}
            double sx=view.screenX(p[0]),sy=view.screenY(DioramaMap.groundV(p[0],p[1]));
            for(int i=0;i<2;i++){
                double u=t-i*0.22;
                if(u>0)MapDraw.ring(sx,sy,3+u*24,(float)view.guiScale*2,MapDraw.withAlpha((int)(long)p[3],(float)(1-u)));
            }
        }
    }
    /** The right button is held: ghosts of the men where they will stand, and the way they will face. */
    private void drawAim(FontRenderer font,double mx,double my){
        boolean line=!carrying && drawn(mx,my);
        List<ArmyPlan.Unit> units=plan(worldX(aimX),worldZ(aimX,aimY),worldX(mx),worldZ(mx,my),line,GuiScreen.isShiftKeyDown());
        if(units.isEmpty())return;
        double half=Math.max(1.5,Math.min(4,view.pixelsPerBlock*0.42))/view.guiScale;
        for(ArmyPlan.Unit u:units){
            int colour=ArmyText.colour(u.name);
            double gx=view.screenX(u.goalX),gy=view.screenY(DioramaMap.groundV(u.goalX,u.goalZ));
            MapDraw.line(view.screenX(u.x),view.screenY(DioramaMap.groundV(u.x,u.z)),gx,gy,(float)view.guiScale,MapDraw.withAlpha(colour,0.7F),3,0);
            double[][] men=ArmyPlan.ghosts(u,form());double[] at=new double[2*men.length];
            for(int i=0;i<men.length;i++){at[2*i]=view.realX(men[i][0])/view.guiScale;at[2*i+1]=view.realY(DioramaMap.groundV(men[i][0],men[i][1]))/view.guiScale;}
            MapDraw.squares(at,men.length,half+1/view.guiScale,0xA0000000);
            MapDraw.squares(at,men.length,half,MapDraw.withAlpha(ArmyText.shade(colour,1F),0.85F));
            double yaw=Math.toRadians(Double.isNaN(u.yaw)?ArmyPlan.yaw(u.goalX-u.x,u.goalZ-u.z):u.yaw),dx=-Math.sin(yaw),dz=Math.cos(yaw);
            double deep=ArmyPlan.size(form(),u.men,u.front)[1]/2*view.pixelsPerBlock/view.guiScale;
            if(form()!=2)MapDraw.pointer(gx,gy,Math.atan2(dz,dx),deep+4,7,0xF0FFFFFF);
        }
        if(line){
            MapDraw.line(aimX,aimY,mx,my,(float)view.guiScale*1.5F,0xE0FFD54A,0,0);
            String s=Math.round(Math.hypot(worldX(mx)-worldX(aimX),worldZ(mx,my)-worldZ(aimX,aimY)))+" m";
            font.drawStringWithShadow(s,(float)mx+8,(float)my-10,GOLD);
        }
        if(carrying){
            String say=panel(mx,my)?"let go: stay":routes()?"let go: march here, wheel: turn":"let go: march here";
            font.drawStringWithShadow(say,(float)Math.min(mx+8,view.centreX*2/view.guiScale-font.getStringWidth(say)-28),(float)my+12,GOLD);
        }
        if(GuiScreen.isShiftKeyDown())font.drawStringWithShadow("next point",(float)mx+8,(float)my+2,TEXT);
    }
    private double worldX(double sx){return view.worldX(sx);}
    private double worldZ(double sx,double sy){return DioramaMap.pick(view.worldX(sx),view.worldZ(sy));}
    /** The held right button has moved far enough to mean a line, not a point. */
    private boolean drawn(double x,double y){return routes() && Math.hypot(x-aimX,y-aimY)*view.guiScale>=8 && Math.hypot(x-aimX,y-aimY)*view.guiScale/view.pixelsPerBlock>=3;}

    /**
     * The selected armies (single flags of an army that is not selected whole) and the places an order from a to b
     * gives them. One more point of a route starts where the route so far ends.
     */
    private List<ArmyPlan.Unit> plan(double ax,double az,double bx,double bz,boolean line,boolean append){
        List<ArmyPlan.Unit> units=new ArrayList<>();
        for(String name:ArmyClient.marching()){
            if(!ArmyClient.wholeArmySelected(name) && flags()){
                for(ArmyMarker m:ArmyClient.selectedFlags())if(m.name.equalsIgnoreCase(name))units.add(new ArmyPlan.Unit(m.name,m.x,m.z,m.members,m.x,m.z));
                continue;
            }
            double x=0,z=0;int men=0;
            for(ArmyMarker m:ArmyClient.markers())if(m.dimension==view.dimension && m.name.equalsIgnoreCase(name)){
                int n=Math.max(1,m.members);x+=m.x*(double)n;z+=m.z*(double)n;men+=n;
            }
            double[] ahead=append?ahead(name):null;
            if(men>0 && ahead!=null)units.add(new ArmyPlan.Unit(name,ahead[ahead.length-2],ahead[ahead.length-1],men,Double.NaN,Double.NaN));
            else if(men>0)units.add(new ArmyPlan.Unit(name,x/men,z/men,men,Double.NaN,Double.NaN));
        }
        if(line)ArmyPlan.line(units,form(),ax,az,bx,bz);else ArmyPlan.point(units,form(),bx,bz,carrying?carryYaw:Double.NaN);
        return units;
    }

    private void drawPanel(Minecraft mc,GuiMap map,double mx,double my){
        FontRenderer font=mc.fontRenderer;
        buttons.clear();tips.clear();cards.clear();
        List<Row> rows=roster(view.dimension);
        int rowH=22,top=PY+18;
        int extra=pendingArmy.isEmpty()?0:1;
        py1=panelBottom(map);
        MapDraw.rect(PX,PY,px1,py1,BG);
        MapDraw.frame(PX,PY,px1,py1,1,EDGE);
        MapDraw.rect(PX,PY,px1,PY+14,0x40FFD54A);
        font.drawStringWithShadow("ARMIES",PX+6,PY+3,GOLD);
        int sel=ArmyClient.selection().size();
        String s=sel==0?"none selected":sel+" selected";
        font.drawStringWithShadow(s,px1-6-font.getStringWidth(s),PY+3,sel==0?DIM:TEXT);

        // Orders block at the bottom, roster fills the rest.
        int ordersTop=py1-100;
        int visible=Math.max(1,(ordersTop-6-top)/rowH);
        scroll=Math.max(0,Math.min(scroll,Math.max(0,rows.size()+extra-visible)));
        if(rows.isEmpty() && pendingArmy.isEmpty()){
            font.drawStringWithShadow("No armies here yet.",PX+6,top+4,DIM);
            font.drawStringWithShadow("+ New army, then Recruit",PX+6,top+16,DIM);
            font.drawStringWithShadow("enlists NPCs near you.",PX+6,top+26,DIM);
        }
        int y=top;
        for(int i=scroll;i<rows.size() && y+rowH<=ordersTop-4;i++,y+=rowH){
            Row r=rows.get(i);boolean picked=armySelected(r.name);
            int colour=r.command?ArmyText.colour(r.name):0xFF8A949E;
            boolean hov=mx>=PX+4 && mx<px1-4 && my>=y && my<y+rowH-2;
            MapDraw.rect(PX+4,y,px1-4,y+rowH-2,picked?0xC0403A20:hov?0xC0303B47:CARD);
            MapDraw.rect(PX+4,y,PX+7,y+rowH-2,colour);
            if(picked)MapDraw.frame(PX+4,y,px1-4,y+rowH-2,1,GOLD);
            font.drawStringWithShadow(r.name,PX+11,y+2,picked?GOLD:TEXT);
            // Total War style strength: with men lost in the last minutes "7/13 men" in red.
            boolean hurt=r.losses>0 && r.loaded;
            String n=r.destroyed && !r.loaded?"destroyed":!r.loaded?"far away"
                    :r.members+(hurt?"/"+(r.members+r.losses):"")+" men"+(r.flags>1?" / "+r.flags+" groups":"");
            font.drawStringWithShadow(n,px1-8-font.getStringWidth(n),y+2,r.destroyed && !r.loaded?LOSS:hurt?0xFFFFA090:DIM);
            double[] t=targets.get(r.name.toLowerCase(Locale.ROOT));
            // The main body stands at the target while stragglers still walk in: no "0 m ~0:00".
            double[] ahead=ahead(r.name);
            double go=ahead==null || r.main==null?-1:length(r.main.x,r.main.z,ahead);
            if(t==null && ahead!=null && go>=0)targets.put(r.name.toLowerCase(Locale.ROOT),t=new double[]{ahead[ahead.length-2],ahead[ahead.length-1],now(),go});
            boolean arriving=go>=0 && r.loaded && "MOVING".equalsIgnoreCase(r.state) && go<ARRIVING;
            if(t!=null && go>=0 && r.main!=null && r.loaded && ArmyText.active(r.state) && r.fighting==0 && !arriving){
                // Total War style: how far the march has come, metres left and time to arrival.
                double left=go,start=t.length>3?t[3]:-1;
                String eta=ArmyText.eta(start,left,System.currentTimeMillis()-(long)t[2]);
                int ex=px1-8-font.getStringWidth(n)-8-font.getStringWidth(eta);
                if(ex>PX+11+font.getStringWidth(r.name)+4)font.drawStringWithShadow(eta,ex,y+2,0xFFC8D2DC);
                double done=ArmyText.progress(start,left);
                MapDraw.rect(PX+7,y+rowH-4,px1-4,y+rowH-2,0x60000000);
                if(done>0)MapDraw.rect(PX+7,y+rowH-4,PX+7+(px1-4-PX-7)*done,y+rowH-2,MapDraw.withAlpha(colour,0.9F));
            }
            String line=ArmyText.state(r.state);
            if(ArmyText.active(r.state)||"ARRIVED".equalsIgnoreCase(r.state))line+=" - "+ArmyText.shape(r.shape);
            if(arriving)line="Arriving - last men";
            boolean fight=r.loaded && r.fighting>0;
            if(fight)line="Fighting ("+r.fighting+(r.fighting==1?" man)":" men)");
            if(!r.loaded)line=r.destroyed?"All men fell":"Not loaded - last seen";
            if(!r.command)line="view only ("+r.owner+")";
            font.drawStringWithShadow(line,PX+11,y+11,!r.command?DIM:fight?LOSS:r.destroyed && !r.loaded?0xFF9A8A88:ArmyText.stateColour(r.state));
            String st=ArmyText.stance(r.stance);
            if(r.command && !st.isEmpty() && (r.loaded || !r.destroyed))font.drawStringWithShadow(st,px1-8-font.getStringWidth(st),y+11,st.equals("Engage")?0xFFFF9A7A:0xFF8AC8FF);
            if(r.command)cards.add(new Object[]{new int[]{PX+4,y,px1-4,y+rowH-2},r.name});
        }
        if(!pendingArmy.isEmpty() && y+rowH<=ordersTop-4){
            int colour=ArmyText.colour(pendingArmy);
            MapDraw.rect(PX+4,y,px1-4,y+rowH-2,CARD);MapDraw.frame(PX+4,y,px1-4,y+rowH-2,1,0x80FFFFFF);
            MapDraw.rect(PX+4,y,PX+7,y+rowH-2,colour);
            font.drawStringWithShadow(pendingArmy+" (new)",PX+11,y+2,TEXT);
            font.drawStringWithShadow("0 men - press Recruit",PX+11,y+11,DIM);
        }
        if(rows.size()+extra>visible){
            String more=(scroll+1)+"-"+Math.min(rows.size()+extra,scroll+visible)+" of "+(rows.size()+extra)+"  (wheel)";
            font.drawStringWithShadow(more,PX+6,ordersTop-10,DIM);
        }

        // Orders.
        int x0=PX+5,w=PANEL_W-10;y=ordersTop;
        MapDraw.rect(PX+1,y-2,px1-1,y-1,EDGE);
        font.drawStringWithShadow("FORMATION",x0,y+1,DIM);
        y+=11;
        int kinds=routes()?3:5,bw=w/kinds;
        for(int i=0;i<kinds;i++){
            int sh=routes()?i:SHAPE_ORDER[i];
            boolean enabled=sh!=4 || freeForAll();
            button(mc,10+sh,x0+i*bw,y,x0+(i+1)*bw-2,y+14,SHAPE_SHORT[sh],form()==sh,enabled,mx,my);
        }
        tips.put(14,"Free for all: every soldier takes the shared route at his own pace and forms a legion at the target. Best on rough ground.");
        // On a new server nobody waits on the march, whatever the formation: it is what they form at the goal.
        tips.put(10,routes()?"Legion: a broad block at the goal. Everybody walks his own way there.":"Legion: companies march in a block.");
        tips.put(11,routes()?"Column: narrow and deep at the goal, for roads and gates.":"Column: a long file, good on roads and through gaps.");
        tips.put(12,routes()?"Ring: a circle around the goal, facing outwards.":"Ring: a circle around the target.");tips.put(13,"Swarm: a loose crowd.");
        y+=17;
        int half=w/2;
        button(mc,20,x0,y,x0+16,y+14,"-",false,speed>0.5,mx,my);
        String sp="speed x"+(speed==Math.floor(speed)?Integer.toString((int)speed):Double.toString(speed));int spw=font.getStringWidth(sp);
        font.drawStringWithShadow(sp,x0+17+(half-36-spw)/2,y+3,TEXT);
        button(mc,21,x0+half-18,y,x0+half-2,y+14,"+",false,speed<6,mx,my);
        tips.put(20,"Slower march (min 0.5)");tips.put(21,"Faster march (max 6)");
        button(mc,22,x0+half,y,x0+half+half/2-1,y+14,"Engage",engage,true,mx,my);
        button(mc,23,x0+half+half/2+1,y,x0+w-2,y+14,"Passive",!engage,true,mx,my);
        tips.put(22,"Attack move: whoever meets an enemy on the way fights him, then marches on (also changes marching selected armies now).");
        tips.put(23,"Ignore enemies and keep marching (also changes marching selected armies now).");
        y+=17;
        boolean any=!ArmyClient.selection().isEmpty();
        int third=w/3;
        button(mc,30,x0,y,x0+third-2,y+14,"Stop [X]",false,any,mx,my);
        button(mc,31,x0+third,y,x0+2*third-2,y+14,"Centre",false,any,mx,my);
        button(mc,32,x0+2*third,y,x0+w-2,y+14,MapPause.paused()?"Resume [P]":"Pause [P]",MapPause.paused(),mc.isSingleplayer(),mx,my);
        tips.put(30,"Cancel the orders of the selected armies.");tips.put(31,"Centre the map on the selected armies (Space).");
        tips.put(32,"Tactical pause (single player): freeze the world while you plan.");
        y+=17;
        if(naming){
            MapDraw.rect(x0,y,x0+w-60,y+14,0xFF0B0F14);MapDraw.frame(x0,y,x0+w-60,y+14,1,GOLD);
            String t=nameBuf+((System.currentTimeMillis()/500)%2==0?"_":"");
            font.drawStringWithShadow(nameBuf.length()==0?"army name"+t:t,x0+3,y+3,nameBuf.length()==0?DIM:TEXT);
            button(mc,41,x0+w-58,y,x0+w-30,y+14,"OK",false,validName(nameBuf.toString()),mx,my);
            button(mc,42,x0+w-28,y,x0+w-2,y+14,"Esc",false,true,mx,my);
            tips.put(41,"Create the army (Enter). Letters, digits, _ and -, up to 32.");
        }else{
            String recruitFor=recruitTarget();
            boolean confirm=!confirmDisband.isEmpty() && System.currentTimeMillis()-confirmAt<3000;
            button(mc,40,x0,y,x0+third-2,y+14,"+ New army",false,true,mx,my);
            button(mc,43,x0+third,y,x0+2*third-2,y+14,"Recruit",false,!recruitFor.isEmpty(),mx,my);
            button(mc,44,x0+2*third,y,x0+w-2,y+14,confirm?"Sure?":"Disband",confirm,ArmyClient.names().size()==1,mx,my);
            tips.put(40,"Create a new army (you become its owner).");
            tips.put(43,recruitFor.isEmpty()?"Select one army (or create one) to recruit into.":"Enlist all NPCs within 16 blocks of you into "+recruitFor+".");
            tips.put(44,"Remove the selected army (its NPCs stay, without an army). Click twice.");
        }
        y+=18;
        font.drawStringWithShadow(routes()?"Drag flag or RMB, hover for help":"Drag flag | RMB move | 2x run",x0,y,DIM);
        if(mx>=x0 && mx<x0+w && my>=y-1 && my<y+10){
            List<String> help=new ArrayList<>(Arrays.asList("Drag a flag with the left button: carry it to its place","Right click: march there, twice: run"));
            if(routes())help.add(1,"  turn the wheel while you hold it: which way they face");
            if(routes())help.addAll(Arrays.asList("Right drag: draw the front line; the army faces","  away to the left of the line you draw","Shift + right click: one more point of the route"));
            help.addAll(Arrays.asList("Click a flag: that group, double click: its army","Ctrl + drag: select in a box, Ctrl + A: all","Ctrl + 1-9: save a group, 1-9: call it","X: stop, Space: centre, P: pause"));
            net.minecraftforge.fml.client.config.GuiUtils.drawHoveringText(help,(int)mx,(int)my,map.width,map.height,280,font);
        }
        for(int[] b:buttons){
            int id=b[4]<0?-b[4]-1:b[4];
            if(mx>=b[0] && mx<b[2] && my>=b[1] && my<b[3] && tips.containsKey(id)){
                List<String> lines=font.listFormattedStringToWidth(tips.get(id),180);
                net.minecraftforge.fml.client.config.GuiUtils.drawHoveringText(lines,(int)mx,(int)my,map.width,map.height,200,font);
            }
        }
    }
    private void button(Minecraft mc,int id,int x0,int y0,int x1,int y1,String label,boolean on,boolean enabled,double mx,double my){
        boolean hov=enabled && mx>=x0 && mx<x1 && my>=y0 && my<y1;
        MapDraw.rect(x0,y0,x1,y1,on?0xD06B5520:hov?0xD03A4A5A:0xD0263240);
        MapDraw.frame(x0,y0,x1,y1,1,on?GOLD:hov?0x90FFFFFF:0x40FFFFFF);
        FontRenderer f=mc.fontRenderer;int w=f.getStringWidth(label);
        f.drawStringWithShadow(label,x0+(x1-x0-w)/2,y0+(y1-y0-8)/2,!enabled?0xFF5E6873:on?GOLD:TEXT);
        buttons.add(new int[]{x0,y0,x1,y1,enabled?id:-id-1});
    }
    private void tooltip(Minecraft mc,GuiMap map,ArmyMarker m,double mx,double my){
        List<String> lines=new ArrayList<>();
        lines.add("§l"+m.name+"§r"+(m.commandable?"":"  §7(view only)"));
        lines.add("destroyed".equals(m.kind)?"§cDestroyed: its last men fell here":"last_known".equals(m.kind)?"§7Last seen here (not loaded)":m.members+" men - "+ArmyText.kind(m.kind));
        if(m.fighting>0)lines.add("§c"+m.fighting+(m.fighting==1?" man":" men")+" fighting");
        if(m.losses>0)lines.add("§c"+m.losses+" fell in the last minutes");
        String st=ArmyText.state(m.state);
        boolean moving=ArmyText.active(m.state)||"ARRIVED".equalsIgnoreCase(m.state);
        lines.add(st+(moving?" - "+ArmyText.shape(ArmyText.formation(m.mode,m.shape))+(ArmyText.stance(m.stance).isEmpty()?"":", "+ArmyText.stance(m.stance)):""));
        if(m.omittedClusters>0)lines.add("§7+"+m.omittedMembers+" more in "+m.omittedClusters+" small groups");
        if(!m.owner.isEmpty() && !m.owner.equalsIgnoreCase(Minecraft.getMinecraft().player.getName()))lines.add("§7Owner: "+m.owner);
        if(m.commandable)lines.add("§7Click: this group - double click: whole army");
        net.minecraftforge.fml.client.config.GuiUtils.drawHoveringText(lines,(int)mx,(int)my,map.width,map.height,260,mc.fontRenderer);
    }
    /** The panel is as tall as its armies need (orders block below them), never past Xaero's buttons. */
    private int panelBottom(GuiMap map){
        int n=roster(view.dimension).size()+(pendingArmy.isEmpty()?0:1);
        int need=n==0?40:n*22+2;
        return Math.min(map.height-40,PY+18+need+6+100);
    }
    private static long now(){return System.currentTimeMillis();}
    private boolean panel(double x,double y){return x>=PX && x<px1 && y>=PY && y<py1;}

    // ------------------------------------------------------------------ input
    private static String flagCount(ArmyMarker m){
        return "destroyed".equals(m.kind)?"":ArmyText.absent(m.kind)?"?":Integer.toString(m.members);
    }
    private ArmyMarker hit(double x,double y){
        double scale=view.guiScale/FlagLayout.pixelSize(view.guiScale);
        ArmyMarker found=null;
        double best=Double.POSITIVE_INFINITY;
        for(Map.Entry<UUID,FlagLayout> entry:flagAt.entrySet()){
            ArmyMarker m=ArmyClient.flag(entry.getKey());
            if(m==null || m.dimension!=view.dimension)continue;
            double d=entry.getValue().distance(x*scale,y*scale);
            if(d<best){found=m;best=d;}
        }
        return found==null?amongMen(x,y):found;
    }
    /** v0.1.19: his soldiers count for the flag too: whoever takes hold of the men on the map means their army. */
    private ArmyMarker amongMen(double x,double y){
        if(!routes() || view.pixelsPerBlock<SOLDIERS_FROM)return null;
        long now=System.currentTimeMillis(),step=ArmyField.step();
        double near=Math.max(8,view.pixelsPerBlock*1.8)/view.guiScale,mx=0,mz=0;String army=null;
        for(Map.Entry<String,Map<Integer,ArmyField.Man>> e:ArmyField.men(view.dimension,now).entrySet())for(ArmyField.Man m:e.getValue().values()){
            double wx=m.atX(now,step),wz=m.atZ(now,step),d=Math.hypot(view.realX(wx)/view.guiScale-x,view.realY(DioramaMap.groundV(wx,wz))/view.guiScale-y);
            if(d<near){near=d;army=e.getKey();mx=wx;mz=wz;}
        }
        if(army==null)return null;
        ArmyMarker found=null;double best=Double.POSITIVE_INFINITY;
        for(UUID id:flagAt.keySet()){
            ArmyMarker m=ArmyClient.flag(id);
            if(m==null || m.dimension!=view.dimension || !m.name.equalsIgnoreCase(army))continue;
            double d=Math.hypot(m.x-mx,m.z-mz);if(d<best){best=d;found=m;}
        }
        return found;
    }
    private void select(Collection<UUID> ids,SelectionModel.Mode mode){
        int dropped=ArmyClient.selection().apply(ids,mode);
        if(dropped>0)MapToast.show("At most 16 groups: "+dropped+" left out",MapToast.INFO);
    }
    private int buttonAt(double x,double y){
        for(int[] b:buttons)if(x>=b[0] && x<b[2] && y>=b[1] && y<b[3])return b[4];
        return Integer.MIN_VALUE;
    }
    @SubscribeEvent(priority=EventPriority.HIGH) public void mouse(GuiScreenEvent.MouseInputEvent.Pre e){
        if(!(e.getGui() instanceof GuiMap) || !active() || view==null)return;
        Minecraft mc=Minecraft.getMinecraft();double x=Mouse.getEventX()/view.guiScale,y=(mc.displayHeight-Mouse.getEventY()-1)/view.guiScale;
        int b=Mouse.getEventButton();boolean down=Mouse.getEventButtonState();
        int wheel=Mouse.getEventDWheel();
        if(wheel!=0 && carrying){
            if(routes()){
                if(Double.isNaN(carryYaw))for(ArmyPlan.Unit u:plan(0,0,worldX(x),worldZ(x,y),false,GuiScreen.isShiftKeyDown())){
                    carryYaw=Double.isNaN(u.yaw)?ArmyPlan.yaw(u.goalX-u.x,u.goalZ-u.z):u.yaw;break;
                }
                carryYaw=(carryYaw+(wheel>0?15:-15))%360;
            }
            e.setCanceled(true);return;   // the map does not zoom meanwhile
        }
        if(wheel!=0 && panel(x,y)){scroll+=wheel<0?1:-1;e.setCanceled(true);return;}
        if(b==0 && !down && tookPress){
            tookPress=false;e.setCanceled(true);
            if(holding){
                boolean go=carrying || Math.hypot(x-aimX,y-aimY)*view.guiScale>=6;
                if(go && !panel(x,y) && y>=28){
                    carrying=true;   // also when he was quicker than a frame
                    double wx=worldX(x),wz=worldZ(x,y);boolean append=GuiScreen.isShiftKeyDown();
                    move(plan(wx,wz,wx,wz,false,append),append,wx,wz);
                    lastMove=null;       // a second drop on the spot is no double click
                }else if(!go && pick!=null)select(Collections.singleton(pick),SelectionModel.Mode.REPLACE);
                holding=carrying=false;
            }
            return;
        }
        if(holding && b==1 && down){holding=carrying=false;tookRight=true;e.setCanceled(true);return;}   // the right button leaves them where they are
        if(b==1 && !down && tookRight){
            tookRight=false;e.setCanceled(true);
            if(aiming){
                aiming=false;boolean line=drawn(x,y);
                if(line || !panel(x,y)){
                    double wx=worldX(x),wz=worldZ(x,y),ax=worldX(aimX),az=worldZ(aimX,aimY);
                    move(plan(ax,az,wx,wz,line,GuiScreen.isShiftKeyDown()),GuiScreen.isShiftKeyDown(),line?(ax+wx)/2:wx,line?(az+wz)/2:wz);
                }
            }
            return;
        }
        if(aiming && b==0 && down){aiming=false;tookPress=true;e.setCanceled(true);return;}   // the left button takes the order back
        if(b==0 && !down && emptyPress){
            emptyPress=false;
            if(Math.hypot(x-pressX,y-pressY)*view.guiScale<5 && !GuiScreen.isShiftKeyDown())ArmyClient.selection().clear();
        }
        if(y<28 && !panel(x,y))return; // Mode switch owns the full gesture.
        if(boxing){
            if(b==0 && !down){
                boxing=false;List<UUID> ids=new ArrayList<>();
                double ratio=FlagLayout.pixelSize(view.guiScale)/view.guiScale;
                for(Map.Entry<UUID,FlagLayout> entry:flagAt.entrySet()){
                    ArmyMarker m=ArmyClient.flag(entry.getKey());
                    FlagLayout f=entry.getValue();
                    if(m!=null && m.commandable && !"destroyed".equals(m.kind) && m.dimension==view.dimension
                            && SelectionModel.inBox(f.cx()*ratio,f.cy()*ratio,boxX,boxY,x,y))ids.add(entry.getKey());
                }
                select(new LinkedHashSet<>(ids),add?SelectionModel.Mode.ADD:SelectionModel.Mode.REPLACE);
            }e.setCanceled(true);return;
        }
        if(panel(x,y)){
            if(b==0 && down){tookPress=true;press(x,y);}
            if(b>=0)e.setCanceled(true);
            return;
        }
        if(b==0 && down){
            if(GuiScreen.isCtrlKeyDown()){boxing=true;emptyPress=false;add=GuiScreen.isShiftKeyDown();boxX=x;boxY=y;e.setCanceled(true);return;}
            ArmyMarker m=hit(x,y);
            if(m!=null && m.commandable){
                UUID id=ArmyClient.flagId(m);long now=System.currentTimeMillis();
                List<UUID> ids=new ArrayList<>();ids.add(id);
                boolean twice=id.equals(lastClick) && now-lastClickAt<350,shift=GuiScreen.isShiftKeyDown();
                if(twice)ids.addAll(ArmyClient.armyFlags(m.name));
                pick=!twice && !shift && ArmyClient.selection().contains(id)?id:null;
                if(pick==null)select(new LinkedHashSet<>(ids),shift?SelectionModel.Mode.TOGGLE:SelectionModel.Mode.REPLACE);
                lastClick=id;lastClickAt=now;tookPress=true;e.setCanceled(true);
                holding=ArmyClient.selection().contains(id) && !ArmyText.absent(m.kind);carrying=false;qaHeld=false;carryYaw=Double.NaN;aimX=x;aimY=y;
            }else{
                emptyPress=true;pressX=x;pressY=y;
            }
        }
        if(b==1 && down && !ArmyClient.selection().isEmpty()){
            aiming=true;qaHeld=false;aimX=x;aimY=y;tookRight=true;e.setCanceled(true);
        }
    }
    private void press(double x,double y){
        int id=buttonAt(x,y);
        if(id!=Integer.MIN_VALUE){
            if(id<0)return;
            if(id>=10 && id<=14){shape=id-10;return;}
            switch(id){
                case 20: speed=Math.max(0.5,speed-0.5);return;
                case 21: speed=Math.min(6,speed+0.5);return;
                // QA 10. 12.: like a Total War toggle, the stance applies at once to selected armies on the march;
                // it also stays the stance of the next order.
                case 22: case 23:
                    engage=id==22;
                    if(selectionMarching())send(ArmyAction.ENGAGEMENT,0,0);
                    return;
                case 30: send(ArmyAction.CANCEL,0,0);return;
                case 31: centre(Minecraft.getMinecraft().currentScreen);return;
                case 32: MapPause.toggle();return;
                case 40: naming=true;nameBuf.setLength(0);return;
                case 41: create();return;
                case 42: naming=false;return;
                case 43: recruit();return;
                case 44: disband();return;
                default: return;
            }
        }
        for(Object[] c:cards){
            int[] r=(int[])c[0];
            if(x<r[0] || x>=r[2] || y<r[1] || y>=r[3])continue;
            String name=(String)c[1];long now=System.currentTimeMillis();
            Set<UUID> flags=ArmyClient.armyFlags(name);
            if(GuiScreen.isShiftKeyDown()){
                if(armySelected(name))for(UUID f:flags)ArmyClient.selection().apply(Collections.singleton(f),SelectionModel.Mode.TOGGLE);
                else select(flags,SelectionModel.Mode.ADD);
            }else select(flags,SelectionModel.Mode.REPLACE);
            if(name.equals(lastCard) && now-lastCardAt<350)centre(Minecraft.getMinecraft().currentScreen);
            lastCard=name;lastCardAt=now;
            return;
        }
    }
    private static boolean selectionMarching(){
        for(ArmyMarker m:ArmyClient.selectedFlags())if(ArmyText.active(m.state))return true;
        return false;
    }
    private void centre(GuiScreen screen){
        if(!(screen instanceof GuiMap) || view==null)return;
        double x=0,z=0;int n=0;
        for(ArmyMarker m:ArmyClient.selectedFlags())if(m.dimension==view.dimension){x+=m.x;z+=mapZ(m);n++;}
        // Centre in the free part of the map, right of the roster panel, not under it.
        double shift=(PX+PANEL_W)*view.guiScale/2/Math.max(0.05,view.pixelsPerBlock)*view.coordinateScale;
        if(n>0)view.centreOn((GuiMap)screen,x/n-shift,z/n);
    }
    private static boolean flags(){
        return XaeroFleetCommandMod.serverSupportsFlags() || Minecraft.getMinecraft().isIntegratedServerRunning();
    }
    /** Sends a planned move; append = one more point after the present march. */
    private void move(List<ArmyPlan.Unit> units,boolean append,double x,double z){
        if(view==null || units.isEmpty())return;
        if(!routes()){send(ArmyAction.MOVE,x,z);return;}
        long now=System.currentTimeMillis();
        if(now-lastOrder<120){MapToast.show("Wait a moment before the next army order",MapToast.INFO);return;}
        // Total War habit: a second right click on the same spot makes the march a run (at least x2).
        boolean run=!append && lastMove!=null && ArmyText.secondClick(now-lastOrder,Math.hypot(x-lastMove[0],z-lastMove[1]),view.pixelsPerBlock,ranLast);
        lastOrder=now;ranLast=run;lastMove=append?null:new double[]{x,z};
        double speed=run?Math.max(this.speed,2.0):this.speed;
        List<ArmyRouteAction.Entry> entries=new ArrayList<>();
        for(ArmyPlan.Unit u:units){
            if(entries.size()==ArmyRouteAction.MAX)break;
            entries.add(new ArmyRouteAction.Entry(u.name,u.flagX,u.flagZ,u.goalX,u.goalZ,u.yaw,Math.min(1000,u.front)));
            ping(u.goalX,u.goalZ,ArmyText.colour(u.name));
            String key=u.name.toLowerCase(Locale.ROOT);
            double way=Math.hypot(u.goalX-u.x,u.goalZ-u.z);
            double[] ahead=append?ahead(u.name):null;
            if(ahead!=null)for(ArmyMarker m:ArmyClient.markers())if("main".equals(m.kind) && m.name.equalsIgnoreCase(u.name))way+=length(m.x,m.z,ahead);
            targets.put(key,new double[]{u.goalX,u.goalZ,now,way});
        }
        FleetNetwork.CHANNEL.sendToServer(new ArmyRouteAction(entries,view.dimension,form(),speed,engage,append));
        liveTicks=2;   // the route comes back at once
        sound(net.minecraft.init.SoundEvents.ITEM_ARMOR_EQUIP_CHAIN,append?1.2F:1F);
        if(run){sound(net.minecraft.init.SoundEvents.BLOCK_NOTE_SNARE,1F);MapToast.show("Running (x"+(speed==Math.floor(speed)?Integer.toString((int)speed):Double.toString(speed))+")",MapToast.GOOD);}
    }
    private void send(int action,double x,double z){
        if(view==null)return;
        List<String> names=action==ArmyAction.MOVE?ArmyClient.marching():ArmyClient.names();if(names.isEmpty())return;
        long now=System.currentTimeMillis();
        // Total War habit: a second right click on the same spot makes the march a run (at least x2).
        boolean run=action==ArmyAction.MOVE && lastMove!=null
                && ArmyText.secondClick(now-lastOrder,Math.hypot(x-lastMove[0],z-lastMove[1]),view.pixelsPerBlock,ranLast);
        if(now-lastOrder<120){MapToast.show("Wait a moment before the next army order",MapToast.INFO);return;}
        lastOrder=now;ranLast=run;lastMove=action==ArmyAction.MOVE?new double[]{x,z}:null;
        double speed=run?Math.max(this.speed,2.0):this.speed;
        if(run)MapToast.show("Running (x"+(speed==Math.floor(speed)?Integer.toString((int)speed):Double.toString(speed))+")",MapToast.GOOD);
        int sentShape=form();
        if(action==ArmyAction.MOVE){
            List<String> whole=new ArrayList<>(),parts=new ArrayList<>();List<double[]> at=new ArrayList<>();
            for(String name:names){
                if(ArmyClient.wholeArmySelected(name) || !flags()){whole.add(name);continue;}
                for(ArmyMarker m:ArmyClient.selectedFlags())if(m.name.equalsIgnoreCase(name)){parts.add(m.name);at.add(new double[]{m.x,m.z});}
            }
            if(!flags() && whole.size()<ArmyClient.selectedFlags().size())
                MapToast.show("This server moves whole armies only (needs map v0.1.13)",MapToast.INFO);
            if(!whole.isEmpty())FleetNetwork.CHANNEL.sendToServer(new ArmyAction(action,whole,view.dimension,x,z,sentShape,speed,engage));
            for(int from=0;from<parts.size();from+=ArmyFlagAction.MAX_FLAGS){
                int to=Math.min(parts.size(),from+ArmyFlagAction.MAX_FLAGS);
                double[] fx=new double[to-from],fz=new double[to-from];
                for(int i=from;i<to;i++){fx[i-from]=at.get(i)[0];fz[i-from]=at.get(i)[1];}
                FleetNetwork.CHANNEL.sendToServer(new ArmyFlagAction(parts.subList(from,to),fx,fz,view.dimension,x,z,sentShape,speed,engage));
            }
            for(String name:names){
                double start=-1;   // distance at the order, for the progress bar and time to arrival on the card
                for(ArmyMarker m:ArmyClient.markers())if("main".equals(m.kind) && m.name.equalsIgnoreCase(name))start=Math.hypot(m.x-x,m.z-z);
                targets.put(name.toLowerCase(Locale.ROOT),new double[]{x,z,now,start});
            }
        } else {
            FleetNetwork.CHANNEL.sendToServer(new ArmyAction(action,names,view.dimension,x,z,sentShape,speed,engage));
            if(action==ArmyAction.CANCEL)for(String name:names)targets.remove(name.toLowerCase(Locale.ROOT));
        }
    }

    // ------------------------------------------------------------------ army management (the server checks rights)
    private static boolean validName(String s){return s.matches("[A-Za-z0-9_-]{1,32}") && !s.equalsIgnoreCase("all");}
    private String recruitTarget(){
        List<String> names=ArmyClient.names();
        if(names.size()==1)return names.get(0);
        return names.isEmpty()?pendingArmy:"";
    }
    private void create(){
        String name=nameBuf.toString().trim();
        if(!validName(name)){MapToast.show("Army name: letters, digits, _ or -, up to 32",MapToast.BAD);return;}
        Minecraft.getMinecraft().player.sendChatMessage("/rwarmy create "+name);
        pendingArmy=name;naming=false;ArmyClient.selection().clear();
    }
    private void recruit(){
        String army=recruitTarget();if(army.isEmpty())return;
        Minecraft.getMinecraft().player.sendChatMessage("/rwarmy assign "+army+" @e[type=customnpcs:customnpc,r=16]");
        ticks=15;   // refresh the roster soon
    }
    private void disband(){
        List<String> names=ArmyClient.names();if(names.size()!=1)return;
        String army=names.get(0);long now=System.currentTimeMillis();
        if(army.equals(confirmDisband) && now-confirmAt<3000){
            Minecraft.getMinecraft().player.sendChatMessage("/rwarmy remove "+army);
            confirmDisband="";ArmyClient.selection().clear();targets.remove(army.toLowerCase(Locale.ROOT));
        }else{confirmDisband=army;confirmAt=now;}
    }

    @SubscribeEvent(priority=EventPriority.HIGH) public void key(GuiScreenEvent.KeyboardInputEvent.Pre e){
        if(!(e.getGui() instanceof GuiMap) || !active() || view==null || !Keyboard.getEventKeyState()
                || ((GuiMap)e.getGui()).getFocused()!=null)return;
        int key=Keyboard.getEventKey();char c=Keyboard.getEventCharacter();
        if(naming){
            if(key==Keyboard.KEY_ESCAPE)naming=false;
            else if(key==Keyboard.KEY_RETURN || key==Keyboard.KEY_NUMPADENTER)create();
            else if(key==Keyboard.KEY_BACK){if(nameBuf.length()>0)nameBuf.setLength(nameBuf.length()-1);}
            else if((Character.isLetterOrDigit(c) || c=='_' || c=='-') && c<128 && nameBuf.length()<32)nameBuf.append(c);
            e.setCanceled(true);return;
        }
        SelectionModel selection=ArmyClient.selection();boolean ctrl=GuiScreen.isCtrlKeyDown();
        if(key==Keyboard.KEY_ESCAPE && (aiming || holding)){aiming=holding=carrying=false;e.setCanceled(true);return;}
        if(key==Keyboard.KEY_ESCAPE && (!selection.isEmpty() || boxing)){selection.clear();boxing=false;e.setCanceled(true);}
        if(key==Keyboard.KEY_A && ctrl){select(ArmyClient.living(),SelectionModel.Mode.REPLACE);e.setCanceled(true);}
        if(key==Keyboard.KEY_X && !selection.isEmpty()){send(ArmyAction.CANCEL,0,0);e.setCanceled(true);}
        if(key==Keyboard.KEY_P && Minecraft.getMinecraft().isSingleplayer()){MapPause.toggle();e.setCanceled(true);}
        if(key==Keyboard.KEY_SPACE && !selection.isEmpty()){centre(e.getGui());e.setCanceled(true);}
        if(key>=Keyboard.KEY_1 && key<=Keyboard.KEY_9){
            int group=key-Keyboard.KEY_1+1;
            if(ctrl)selection.saveGroup(group);else selection.recallGroup(group,GuiScreen.isShiftKeyDown(),ArmyClient.commandable());
            e.setCanceled(true);
        }
    }
}
