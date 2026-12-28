package si.ladja.xaerofleet.client;

import java.util.*;

/**
 * v0.1.17: where selected armies will stand, before the order is sent. The same places the server gives out (CNPC
 * FormationShape and ArmyFreePlan), so the ghost on the map is what the army then does. No game classes.
 */
public final class ArmyPlan {
    /** Blocks between armies side by side, between two lines of armies, and the longest line of a plain click. */
    static final double GAP=4, BEHIND=5, LONGEST=110;
    /** Most ghosts drawn for one army. */
    static final int GHOSTS=600;
    private ArmyPlan(){}

    /** One army (or one flag of it) and the place the plan gives it. */
    public static final class Unit {
        public final String name;
        /** Where it is now, and the flag the player picked (NaN = the whole army). */
        public final double x,z,flagX,flagZ;
        public final int men;
        /** The place of the formation: its middle, the way it faces (Minecraft yaw, NaN = as it comes) and its front in blocks (0 = automatic). */
        public double goalX,goalZ,yaw=Double.NaN,front;
        public Unit(String name,double x,double z,int men,double flagX,double flagZ){
            this.name=name;this.x=x;this.z=z;this.men=Math.max(1,men);this.flagX=flagX;this.flagZ=flagZ;
        }
    }

    /** Side and back of every place of a formation of n men; shape 0 legion, 1 column, 2 ring (others: legion). */
    static double[][] slots(int shape,int n,double front){
        if(shape==2)return ring(n);
        boolean column=shape==1;
        int w=Math.max(1,Math.min(n,front>0?files(column,front):column?Math.max(2,(int)Math.round(Math.sqrt(n)/2)):Math.max(4,(int)Math.round(Math.sqrt(2.0*n)))));
        double side=column?1.5:2;
        double last=side*(w-1)+(column?0:(w-1)/5),sum=0;
        double[][] out=new double[n][];
        for(int k=0;k<n;k++){
            int r=k/w,c=k%w,inRow=Math.min(w,n-r*w);
            double s=inRow==w?c*side+(column?0:c/5)-last/2:(c-(inRow-1)/2.0)*side;
            out[k]=new double[]{s,r*2.0};sum+=r*2.0;
        }
        for(double[] p:out)p[1]-=sum/n;
        return out;
    }
    private static double[][] ring(int n){
        double[][] out=new double[n][];int k=0;
        for(double r=3;k<n;r+=3){
            int here=Math.min(Math.max(1,(int)Math.floor(r*2*Math.PI/2.3)),n-k);
            for(int c=0;c<here;c++){double phi=(c+1)/(double)here*2*Math.PI;out[k++]=new double[]{Math.cos(phi)*r,Math.sin(phi)*r};}
        }
        return out;
    }
    static int files(boolean column,double front){
        if(column)return 1+(int)Math.min(100,Math.round(front/1.5));
        int w=1;while(w<100 && 2.0*w+w/5<=front+0.5)w++;
        return w;
    }
    /** {width, depth} of the formation. */
    static double[] size(int shape,int n,double front){
        double lo=0,hi=0,a=0,b=0;
        for(double[] s:slots(shape,n,front)){lo=Math.min(lo,s[0]);hi=Math.max(hi,s[0]);a=Math.min(a,s[1]);b=Math.max(b,s[1]);}
        return new double[]{hi-lo,b-a};
    }

    /** Minecraft yaw of a direction. */
    static double yaw(double dx,double dz){return Math.toDegrees(Math.atan2(-dx,dz));}

    /**
     * A line drawn from A to B: the first rank stands on it and faces away to its left, as seen walking from A to B
     * (drawn left to right on the map it faces north). Every army gets its share of the line by its strength, in the
     * order they already stand, so nobody has to cross another.
     */
    static void line(List<Unit> units,int shape,double ax,double az,double bx,double bz){
        double len=Math.hypot(bx-ax,bz-az);
        if(units.isEmpty() || len<1.0E-6)return;
        final double rx=(bx-ax)/len,rz=(bz-az)/len;
        double fx=rz,fz=-rx,yaw=yaw(fx,fz);
        List<Unit> row=new ArrayList<>(units);
        row.sort(Comparator.comparingDouble(u->u.x*rx+u.z*rz));
        int men=0;for(Unit u:row)men+=u.men;
        double free=Math.max(row.size()*2,len-GAP*(row.size()-1)),at=(len-free-GAP*(row.size()-1))/2;
        for(Unit u:row){
            double share=free*u.men/men;
            u.yaw=yaw;u.front=Math.max(1,share);
            double back=shape==2?0:size(shape,u.men,u.front)[1]/2;
            u.goalX=ax+rx*(at+share/2)-fx*back;u.goalZ=az+rz*(at+share/2)-fz*back;
            at+=share+GAP;
        }
    }

    /** A plain click: one army simply goes there; several stand side by side facing the way they go, in two lines or more when they are many. */
    static void point(List<Unit> units,int shape,double x,double z){point(units,shape,x,z,Double.NaN);}
    /** The same with the way they shall face there (NaN = the way they go). */
    static void point(List<Unit> units,int shape,double x,double z,double face){
        if(units.size()==1){Unit u=units.get(0);u.goalX=x;u.goalZ=z;u.yaw=face;u.front=0;return;}
        double cx=0,cz=0;int men=0;
        for(Unit u:units){cx+=u.x*u.men;cz+=u.z*u.men;men+=u.men;}
        if(men==0)return;
        cx/=men;cz/=men;
        double d=Math.hypot(x-cx,z-cz);
        boolean own=!Double.isNaN(face);
        final double fx=own?-Math.sin(Math.toRadians(face)):d<1?0:(x-cx)/d,fz=own?Math.cos(Math.toRadians(face)):d<1?-1:(z-cz)/d,rx=-fz,rz=fx;
        double yaw=yaw(fx,fz);
        List<Unit> row=new ArrayList<>(units);
        row.sort(Comparator.comparingDouble(u->-(u.x*fx+u.z*fz)));   // those in front take the first line
        List<List<Unit>> rows=new ArrayList<>();List<Unit> now=null;double width=0;
        for(Unit u:row){
            double w=size(shape,u.men,0)[0]+GAP;
            if(now==null || width+w>LONGEST){rows.add(now=new ArrayList<>());width=0;}
            now.add(u);width+=w;
        }
        double back=0;List<double[]> depth=new ArrayList<>();
        for(List<Unit> r:rows){double deep=0;for(Unit u:r)deep=Math.max(deep,size(shape,u.men,0)[1]);depth.add(new double[]{back+deep/2});back+=deep+BEHIND;}
        double middle=(back-BEHIND)/2;
        for(int i=0;i<rows.size();i++){
            List<Unit> r=rows.get(i);r.sort(Comparator.comparingDouble(u->u.x*rx+u.z*rz));
            double all=-GAP;for(Unit u:r)all+=size(shape,u.men,0)[0]+GAP;
            double at=-all/2,b=depth.get(i)[0]-middle;
            for(Unit u:r){
                double w=size(shape,u.men,0)[0];
                u.yaw=yaw;u.front=0;u.goalX=x+rx*(at+w/2)-fx*b;u.goalZ=z+rz*(at+w/2)-fz*b;at+=w+GAP;
            }
        }
    }

    /** World places of the men of one planned army; without an ordered way to face it looks along the way it comes. */
    static double[][] ghosts(Unit u,int shape){
        double yaw=Double.isNaN(u.yaw)?yaw(u.goalX-u.x,u.goalZ-u.z):u.yaw,a=Math.toRadians(yaw);
        double fx=-Math.sin(a),fz=Math.cos(a),rx=-fz,rz=fx;
        double[][] s=slots(shape,Math.min(u.men,GHOSTS),u.front);
        double[][] out=new double[s.length][];
        for(int i=0;i<s.length;i++)out[i]=new double[]{u.goalX+rx*s[i][0]-fx*s[i][1],u.goalZ+rz*s[i][0]-fz*s[i][1]};
        return out;
    }
}
