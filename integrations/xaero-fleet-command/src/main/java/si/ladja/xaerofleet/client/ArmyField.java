package si.ladja.xaerofleet.client;

import java.util.*;

/** v0.1.17: single soldiers and routes as last heard from the server; soldiers glide between two answers. */
public final class ArmyField {
    /** One soldier on the map. */
    static final class Man {
        double fromX,fromZ,x,z;long since;int state;
        double atX(long now,long step){return fromX+(x-fromX)*part(now,step);}
        double atZ(long now,long step){return fromZ+(z-fromZ)*part(now,step);}
        private double part(long now,long step){return Math.max(0,Math.min(1.25,(now-since)/(double)step));}
    }
    /** Farther than this between two answers he was moved, not walked. */
    private static final double JUMP=12;
    private static Map<String,Map<Integer,Man>> men=Collections.emptyMap();
    private static Map<String,double[]> routes=Collections.emptyMap();
    private static int dimension;
    private static long received,step=250;
    private ArmyField(){}

    public static void update(int dim,Map<String,int[]> soldiers,Map<String,double[]> ways,long now){
        long gap=now-received;
        boolean fresh=dim!=dimension || gap>2000;
        if(!fresh)step=Math.max(100,Math.min(1000,(step*3+gap)/4));
        Map<String,Map<Integer,Man>> next=new LinkedHashMap<>();
        for(Map.Entry<String,int[]> e:soldiers.entrySet()){
            Map<Integer,Man> old=fresh?null:men.get(e.getKey()),list=new LinkedHashMap<>();
            int[] v=e.getValue();
            for(int i=0;i+3<v.length;i+=4){
                Man m=new Man(),was=old==null?null:old.get(v[i]);
                m.x=v[i+1]/10.0;m.z=v[i+2]/10.0;m.state=v[i+3];m.since=now;m.fromX=m.x;m.fromZ=m.z;
                if(was!=null){
                    double x=was.atX(now,step),z=was.atZ(now,step);
                    if(Math.hypot(x-m.x,z-m.z)<JUMP){m.fromX=x;m.fromZ=z;}
                }
                list.put(v[i],m);
            }
            next.put(e.getKey(),list);
        }
        Map<String,double[]> r=new HashMap<>();
        for(Map.Entry<String,double[]> e:ways.entrySet())r.put(e.getKey().toLowerCase(Locale.ROOT),e.getValue());
        men=next;routes=r;dimension=dim;received=now;
    }
    static Map<String,Map<Integer,Man>> men(int dim,long now){return dim==dimension && now-received<3000?men:Collections.<String,Map<Integer,Man>>emptyMap();}
    static long step(){return step;}
    /** yaw at the goal and the points still ahead (x, z), or null when the server knows of no march of this army. */
    static double[] route(String army,int dim){return dim==dimension?routes.get(army.toLowerCase(Locale.ROOT)):null;}
    static boolean heard(long now){return now-received<3000;}
    public static void clear(){men=Collections.emptyMap();routes=Collections.emptyMap();received=0;}
}
