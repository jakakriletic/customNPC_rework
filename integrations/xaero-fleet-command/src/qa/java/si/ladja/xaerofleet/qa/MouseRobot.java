package si.ladja.xaerofleet.qa;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import si.ladja.xaerofleet.client.ArmyClient;
import si.ladja.xaerofleet.client.ArmyMapLayer;
import si.ladja.xaerofleet.client.xaero.MapViewTransform;
import si.ladja.xaerofleet.diorama.DioramaMap;
import si.ladja.xaerofleet.network.ArmyMarker;
import xaero.map.gui.GuiMap;

/**
 * Plays the mouse of a person below LWJGL: the game reads the state of the buttons with every frame and gets the events
 * with the next tick, as from a real mouse (posting a GuiScreenEvent skips just that). The real cursor is not moved and
 * what the real mouse does meanwhile is not seen by the game.
 * !clicks n hold gap x z x z   right clicks, by turns on the two places; counts the orders that were sent there
 * !drags n hold gap x z x z    the flag of the selected army dragged with the left button
 * !boxes n hold gap x z x z    Ctrl+drag over the rectangle; counts how often something was selected
 */
final class MouseRobot implements InvocationHandler {
    private static final class Step {
        final long at;final Supplier<int[]> place;final int button;final boolean down;final Boolean ctrl;final Runnable then;
        Step(long at,Supplier<int[]> place,int button,boolean down,Boolean ctrl,Runnable then){this.at=at;this.place=place;this.button=button;this.down=down;this.ctrl=ctrl;this.then=then;}
    }
    private static MouseRobot robot;
    private final Object mouse,keyboard;
    private final Deque<Step> plan=new ArrayDeque<>();
    private final List<int[]> unread=new ArrayList<>();
    private final boolean[] held=new boolean[8];
    private int x,y,frames;
    private boolean ctrl,active;
    private String kind="";private int wanted,done,right;private long began,ends,lastOrder;private double[] goal;private boolean counted;

    private MouseRobot(Object mouse,Object keyboard){this.mouse=mouse;this.keyboard=keyboard;}
    private static Field field(Class<?> c,String n) throws ReflectiveOperationException{Field f=c.getDeclaredField(n);f.setAccessible(true);return f;}
    private static MouseRobot get() throws ReflectiveOperationException{
        if(robot!=null)return robot;
        Field m=field(Mouse.class,"implementation"),k=field(Keyboard.class,"implementation");
        robot=new MouseRobot(m.get(null),k.get(null));
        Class<?> type=m.getType();
        Object proxy=Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},robot);
        m.set(null,proxy);k.set(null,proxy);
        return robot;
    }
    @Override public Object invoke(Object self,Method method,Object[] args) throws Throwable{
        method.setAccessible(true);
        String n=method.getName();int from=n.equals("readMouse")?((ByteBuffer)args[0]).position():0;
        Object r;
        try{r=method.invoke(n.contains("Keyboard")?keyboard:mouse,args);}catch(InvocationTargetException e){throw e.getCause();}
        if(!active)return r;
        switch(n){
            case "pollMouse": {
                advance();
                IntBuffer c=(IntBuffer)args[0];c.put(0,x).put(1,y).put(2,0);
                ByteBuffer b=(ByteBuffer)args[1];for(int i=0;i<Math.min(b.capacity(),held.length);i++)b.put(i,(byte)(held[i]?1:0));
                break;
            }
            case "readMouse": {
                ByteBuffer b=(ByteBuffer)args[0];b.position(from);
                for(int[] e:unread)b.put((byte)e[0]).put((byte)e[1]).putInt(e[2]).putInt(e[3]).putInt(0).putLong(System.nanoTime());
                unread.clear();break;
            }
            case "pollKeyboard": ((ByteBuffer)args[0]).put(Keyboard.KEY_LCONTROL,(byte)(ctrl?1:0));break;
            case "isInsideWindow": return true;
            default:
        }
        return r;
    }
    private void advance(){
        long now=System.currentTimeMillis();
        while(!plan.isEmpty() && plan.peek().at<=now){
            Step s=plan.poll();
            if(s.ctrl!=null)ctrl=s.ctrl;
            if(s.then!=null)s.then.run();
            int[] p=s.place.get();if(p!=null){x=p[0];y=p[1];}
            if(s.button>=0)held[s.button]=s.down;
            unread.add(new int[]{s.button,s.down?1:0,x,y});
            if(s.button>=0)return;   // press and release are never seen in one poll
        }
    }
    private static int[] at(double wx,double wz){
        Minecraft mc=Minecraft.getMinecraft();
        if(!(mc.currentScreen instanceof GuiMap))return null;
        MapViewTransform v=MapViewTransform.read((GuiMap)mc.currentScreen);
        return v==null?null:new int[]{(int)v.realX(wx),mc.displayHeight-1-(int)v.realY(DioramaMap.groundV(wx,wz))};
    }
    /** The middle of the drawn flag of the selected army, as the player aims at it (a miss would drag the map away). */
    private static int[] flag(){
        try{
            for(ArmyMarker m:ArmyClient.selectedFlags()){
                Object l=((Map<?,?>)layer("flagAt")).get(ArmyClient.flagId(m));if(l==null)continue;
                Minecraft mc=Minecraft.getMinecraft();int k=new net.minecraft.client.gui.ScaledResolution(mc).getScaleFactor()>=2?2:1;
                Method cx=l.getClass().getDeclaredMethod("cx"),cy=l.getClass().getDeclaredMethod("cy");cx.setAccessible(true);cy.setAccessible(true);
                return new int[]{(int)((Double)cx.invoke(l)*k),mc.displayHeight-1-(int)((Double)cy.invoke(l)*k)};
            }
        }catch(ReflectiveOperationException e){return null;}
        return null;
    }
    private static Object layer(String f) throws ReflectiveOperationException{
        Object l=field(ArmyMapLayer.class,"instance").get(null);return field(ArmyMapLayer.class,f).get(l);
    }
    static String start(String kind,String arg){
        try{
            String[] c=arg.trim().split("\\s+");int n=Integer.parseInt(c[0]),hold=Integer.parseInt(c[1]),gap=Integer.parseInt(c[2]);
            double[] w=new double[4];for(int i=0;i<4;i++)w[i]=Double.parseDouble(c[3+i]);
            MouseRobot r=get();r.plan.clear();r.unread.clear();r.kind=kind;r.wanted=n;r.done=r.right=r.frames=0;r.ctrl=false;
            Random random=new Random(7);long t=System.currentTimeMillis()+500;r.began=t;
            for(int i=0;i<n;i++){
                long press=t+(long)i*gap+random.nextInt(60),let=press+hold+random.nextInt(50);
                final double ax=w[i%2*2],az=w[i%2*2+1];
                if(kind.equals("!clicks")){
                    r.plan.add(new Step(press-60,()->at(ax,az),-1,false,null,null));
                    r.plan.add(new Step(press,()->at(ax,az),1,true,null,()->{r.goal=new double[]{ax,az};r.counted=false;}));
                    r.plan.add(new Step(let,()->null,1,false,null,null));
                }else if(kind.equals("!drags")){
                    r.plan.add(new Step(press,MouseRobot::flag,0,true,null,()->{r.goal=new double[]{ax,az};r.counted=false;}));
                    r.plan.add(new Step(press+hold/2,()->at(ax,az),-1,false,null,null));
                    r.plan.add(new Step(let,()->at(ax,az),0,false,null,null));
                }else{
                    r.plan.add(new Step(press-60,()->at(w[0],w[1]),-1,false,true,()->{ArmyClient.selection().clear();r.counted=false;}));
                    r.plan.add(new Step(press,()->at(w[0],w[1]),0,true,null,null));
                    r.plan.add(new Step(press+hold/2,()->at(w[2],w[3]),-1,false,null,null));
                    r.plan.add(new Step(let,()->at(w[2],w[3]),0,false,null,null));
                    r.plan.add(new Step(let+120,()->null,-1,false,false,null));
                }
            }
            r.ends=t+(long)n*gap+hold+700;r.lastOrder=(Long)layer("lastOrder");r.active=true;
            return "OK "+kind.substring(1)+" "+arg;
        }catch(ReflectiveOperationException | RuntimeException e){return "ERR "+kind+" "+e;}
    }
    /** After every frame. Returns the result once it is all played. */
    static String frame(){
        MouseRobot r=robot;if(r==null || !r.active)return null;
        r.frames++;
        try{
            if(r.kind.equals("!boxes")){
                if(!r.counted && !ArmyClient.selection().isEmpty()){r.counted=true;r.done++;r.right++;}
            }else{
                long last=(Long)layer("lastOrder");
                if(last!=r.lastOrder){
                    r.lastOrder=last;if(!r.counted)r.done++;r.counted=true;
                    for(Object t:((Map<?,?>)layer("targets")).values()){double[] d=(double[])t;
                        if((long)d[2]==last && Math.hypot(d[0]-r.goal[0],d[1]-r.goal[1])<=2){r.right++;break;}}
                }
            }
        }catch(ReflectiveOperationException e){r.active=false;return "ERR robot "+e;}
        long now=System.currentTimeMillis();if(now<r.ends)return null;
        r.active=false;java.util.Arrays.fill(r.held,false);r.ctrl=false;
        return String.format(java.util.Locale.ROOT,"ROBOT %s wanted=%d done=%d right=%d fps=%.0f",r.kind.substring(1),r.wanted,r.done,r.right,r.frames*1000.0/(now-r.began+500));
    }
    static boolean busy(){return robot!=null && robot.active;}
}
