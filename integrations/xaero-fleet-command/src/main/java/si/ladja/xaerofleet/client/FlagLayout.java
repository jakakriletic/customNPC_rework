package si.ladja.xaerofleet.client;

import java.util.Collection;

/** Positions in flag pixels, independent of the map zoom and the size of the roster. */
final class FlagLayout {
    final int x, y, width, height;

    static int pixelSize(double guiScale) { return guiScale >= 2 ? 2 : 1; }

    private FlagLayout(int x, int y, int width, int height) {
        this.x=x; this.y=y; this.width=width; this.height=height;
    }

    // The pole ends at the actual location. Prefer the closest available slot on either side.
    static FlagLayout place(Collection<FlagLayout> used, int tx, int ty, boolean main, int countWidth,
                            int left, int right, int top, int bottom) {
        int w=Math.max(main?16:12,countWidth+3), h=main?10:9;
        int x=Math.max(left+2,Math.min(tx,right-w-3));
        int y=Math.max(top+h+4,Math.min(ty-4,bottom-5));
        FlagLayout origin=new FlagLayout(x,y,w,h);
        for(int row=0; row<=used.size(); row++) {
            int yy=y+(row%2==1?-1:1)*((row+1)/2)*21;
            if(yy-h-3<top || yy+5>bottom)continue;
            int lo=x,hi=x;
            for(int i=0;i<=used.size();i++) {
                boolean goLeft=x-lo<hi-x;
                int xx=goLeft?lo:hi;
                if(xx<left+2 || xx+w+3>right) {
                    if(goLeft)lo=Integer.MIN_VALUE/2; else hi=Integer.MAX_VALUE/2;
                    if(lo<left+2 && hi+w+3>right)break;
                    continue;
                }
                FlagLayout overlap=null;
                for(FlagLayout p:used) {
                    if(xx+w+4>p.x-2 && xx-2<p.x+p.width+4 && yy+6>p.y-p.height-3 && yy-h-3<p.y+6) {
                        overlap=p; break;
                    }
                }
                if(overlap==null)return new FlagLayout(xx,yy,w,h);
                lo=Math.min(lo,overlap.x-w-6);
                hi=Math.max(hi,overlap.x+overlap.width+6);
            }
        }
        return origin;
    }

    double cx(){return x+1+width*0.5;}
    double cy(){return y-(height+2)*0.5;}
    double distance(double mx,double my){
        if(mx<x-2 || mx>x+width+3 || my<y-height-4 || my>y+5)return Double.POSITIVE_INFINITY;
        double dx=mx-cx(), dy=my-cy();
        return dx*dx+dy*dy;
    }
}
