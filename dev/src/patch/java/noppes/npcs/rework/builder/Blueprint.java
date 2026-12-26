package noppes.npcs.rework.builder;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import static noppes.npcs.rework.builder.Catalogue.*;

/** Local origin is the centre of the foundation. Entrances face +Z. */
final class Blueprint {
    final Map<BlockPos,IBlockState> blocks = new LinkedHashMap<>();
    final Map<BlockPos,Integer> columns = new LinkedHashMap<>();
    final Theme theme;
    final int span, rise;
    int x0, x1, z0, z1, height;

    Blueprint(Entry e) {
        theme = e.theme;
        span = theme.ordinal() % 3;
        rise = theme.ordinal() / 3;
        build(e.kind);
        for (BlockPos p : blocks.keySet()) {
            columns.merge(new BlockPos(p.getX(),0,p.getZ()),p.getY(),Math::max);
            x0 = Math.min(x0,p.getX());
            z0 = Math.min(z0,p.getZ());
            x1 = Math.max(x1,p.getX());
            z1 = Math.max(z1,p.getZ());
            height = Math.max(height,p.getY()+1);
        }
    }

    private void put(int x, int y, int z, IBlockState state) {
        BlockPos p = new BlockPos(x,y,z);
        if (state == null) { blocks.remove(p); }
        else { blocks.put(p,state); }
    }

    private void box(int a,int b,int c, int d,int f,int g, IBlockState state) {
        for (int y=b; y<=f; y++) {
            for (int x=a; x<=d; x++) {
                for (int z=c; z<=g; z++) { put(x,y,z,state); }
            }
        }
    }

    private void flag(int x,int y,int z) {
        box(x,y,z, x,y+3,z,theme.beam);
        box(x+1,y+2,z, x+2+span,y+3,z,theme.cloth);
        put(x+1,y+1,z,theme.cloth);
        put(x+3+span,y+2,z,theme.cloth);
    }

    private void post(int x,int z,int h) {
        box(x,0,z, x,h,z,theme.beam);
        put(x,h-1,z,theme.light);
        put(x,h,z,theme.roof);
    }

    private static final int[] SIDES = {-1,1};

    private void build(Kind k) {
        int r = 3+span, h = 4+rise;
        switch (k) {
            case COTTAGE:
                house(0,0,r,3,h,1);
                chimney(1,-2,h+r+1);
                break;
            case LODGE:
                house(0,0,r+1,5,h,1);
                porch(0,5,r,3);
                chimney(-r,-2,h+4);
                break;
            case INN:
                house(0,0,r+1,4,4,2);
                porch(0,4,r+1,3+rise);
                chimney(r,-2,12);
                box(-r,5,5,-r,5,8,theme.beam);
                box(-r,3,7,-r,4,8,theme.cloth);
                break;
            case MANOR:
                house(0,0,4,5,h,2);
                for (int side : SIDES) { house(side*(r+4),1,r,4,h+1,1); }
                porch(0,5,3,2);
                break;
            case HALL:
                house(0,0,r+1,8,h+1,1);
                for (int s : SIDES) {
                    box(0,h+r+3,s*9,0,h+r+4,s*9,theme.beam);
                    put(0,h+r+4,s*10,theme.light);
                    for (int z=-8; z<=8; z+=4) { post(s*(r+2),z,h); }
                }
                break;
            case WATCH: case MAGE: case BEACON: case BELL: case KEEP:
                tower(0,0,k==Kind.KEEP ? r+1 : r, (k==Kind.MAGE ? 18 : k==Kind.BELL ? 9 : 12)+rise,k);
                break;
            case SMITH:
                house(-2,0,r,4,h,1);
                box(r-1,0,-3,r+5,0,4,theme.base);
                for (int z : new int[]{-3,4}) { post(r+5,z,4); }
                box(r-1,4,-3,r+5,4,4,theme.roof);
                box(r,1,-2,r+3,3,0,theme.base);
                box(r+1,2,0,r+2,2,0,theme.light);
                chimney(r+2,-1,h+3);
                put(r+3,1,2,Blocks.ANVIL.getDefaultState());
                break;
            case LIBRARY:
                house(0,0,r+1,6,h,2);
                for (int s : SIDES) {
                    for (int y : new int[]{1,h+1}) {
                        box(s*r,y,-4,s*r,y+2,4,Blocks.BOOKSHELF.getDefaultState());
                    }
                }
                porch(0,6,2,2);
                break;
            case MILL:
                tower(0,0,r,10+rise,Kind.MILL);
                int hub = 9+rise;
                box(0,hub,r,0,hub,r+3,theme.beam);
                for (int s : SIDES) {
                    box(-6,hub,r+3,6,hub,r+3,theme.beam);
                    box(0,hub-6,r+3,0,hub+6,r+3,theme.beam);
                    for (int i=2; i<=6; i++) {
                        for (int j=1; j<=2; j++) {
                            put(s*i,hub+s*j,r+3,theme.cloth);
                            put(-s*j,hub+s*i,r+3,theme.cloth);
                        }
                    }
                }
                put(0,hub,r+4,theme.light);
                break;
            case STABLE:
                house(0,0,r+2,4,h,1);
                box(-r-1,1,4,r+1,3,4,null);
                for (int i=-r-1; i<=r+2; i+=3) {
                    box(i,1,4,i,h-1,4,theme.beam);
                    box(i,1,-3,i,1,3,theme.wall);
                    put(i,2,-3,Blocks.HAY_BLOCK.getDefaultState());
                }
                break;
            case BARN:
                house(0,0,r,6,h+1,1);
                box(-1,1,6,1,4,6,null);
                box(-r+1,1,-5,r-1,2,-3,Blocks.HAY_BLOCK.getDefaultState());
                box(-r+1,3,-5,0,3,-4,Blocks.HAY_BLOCK.getDefaultState());
                break;
            case GATE:
                gate(r+3,h+2,0);
                for (int s : SIDES) { tower(s*(r+3),0,3,h+5,Kind.WATCH); }
                break;
            case WALL:
                rampart(0,0,8+span,h+1,false);
                for (int s : SIDES) { post(6*s,2,h+3); }
                break;
            case CASTLE:
                for (int s : SIDES) {
                    rampart(s*10,0,9,h,true);
                    for (int z : SIDES) { tower(s*10,z*9,2+span,h+4,Kind.WATCH); }
                }
                rampart(0,-9,8,h,false);
                gate(8,h+1,9);
                box(-8,0,-7,8,0,7,theme.base);
                house(0,-5,4,2,h,1);
                flag(0,h+5,-5);
                break;
            case BARRACKS:
                house(0,-2,r+2,5,h,2);
                box(-r-2,0,4,r+2,0,8,theme.base);
                for (int s : SIDES) {
                    post(s*(r+2),8,h);
                    for (int x=2; x<=r; x+=2) {
                        box(s*x,1,6,s*x,3,6,theme.beam);
                        box(s*x-1,2,6,s*x+1,2,6,theme.cloth);
                    }
                }
                break;
            case CAMP:
                for (int s : SIDES) {
                    for (int x=0; x<=r; x++) {
                        box(s*5+x,r-x+1,-4,s*5+x,r-x+1,1,theme.cloth);
                        box(s*5-x,r-x+1,-4,s*5-x,r-x+1,1,theme.cloth);
                    }
                    box(s*5-r,0,-4,s*5+r,0,1,theme.wall);
                    box(s*5,1,-4,s*5,r+1,-4,theme.beam);
                }
                disc(0,3,0,2,theme.base,false);
                post(0,3,h);
                flag(0,h+1,3);
                break;
            case CHAPEL:
                house(0,0,r,7,h+2,1);
                tower(0,7,2,h+5,Kind.BELL);
                box(0,1,5,0,3,7,null);
                box(-1,1,-5,1,1,-5,theme.beam);
                put(0,2,-5,theme.light);
                break;
            case SHRINE: case GAZEBO:
                int radius = r+(k==Kind.SHRINE ? 2 : 0);
                disc(0,0,0,radius,theme.wall,false);
                for (int s : SIDES) {
                    for (int i=-1; i<=1; i++) {
                        int d = (radius-1)*s;
                        post(d,i*2,h);
                        if (i!=0) { post(i*2,d,h); }
                    }
                }
                spire(0,0,h+1,radius,k==Kind.SHRINE ? 2 : 1);
                if (k==Kind.SHRINE) {
                    disc(0,0,1,2,theme.beam,false);
                    jewel(0,2,0,h);
                }
                break;
            case PORTAL:
                gate(r,h+1,0);
                for (int s : SIDES) {
                    for (int i=0;i<3;i++) { post(s*(r+i),1+i,h+2-i*2); }
                }
                jewel(0,h+4,0,4);
                break;
            case CRYSTAL:
                disc(0,0,0,r+2,theme.wall,false);
                disc(0,0,1,r+1,theme.roof,true);
                jewel(0,1,0,7+rise);
                for (int s : SIDES) {
                    for (int t : SIDES) { jewel(s*(r-1),1,t*(r-1),h); }
                }
                break;
            case RUINS:
                disc(0,0,0,r+2,theme.base,false);
                for (int i=-r; i<=r; i++) {
                    box(i,1,-r,i,1+Math.abs(i*7+2)%h,-r,theme.wall);
                    if (i%2==0) { put(i,1,r,Blocks.MOSSY_COBBLESTONE.getDefaultState()); }
                }
                for (int s : SIDES) {
                    post(s*r,1,h);
                    box(s*r,h+1,1,s*r,h+1,3,theme.beam);
                }
                break;
            case WELL:
                disc(0,0,0,r-1,theme.base,false);
                disc(0,0,1,r-1,theme.wall,true);
                disc(0,0,0,r-2,Blocks.STAINED_GLASS.getStateFromMeta(3),false);
                for (int s : SIDES) { post(s*(r-1),0,h); }
                spire(0,0,h+1,r,1);
                box(0,h-2,0,0,h,0,theme.beam);
                put(0,h-3,0,theme.light);
                break;
            case MARKET:
                box(-r,0,-2,r,0,2,theme.wall);
                for (int s : SIDES) { for (int t : SIDES) { post(s*r,t*2,h); } }
                box(-r,1,2,r,1,2,theme.beam);
                for (int x=-r; x<=r; x++) {
                    box(x,h,-2,x,h,3,x%2==0 ? theme.cloth : Blocks.WOOL.getDefaultState());
                    put(x,h-1,3,x%2==0 ? theme.cloth : Blocks.WOOL.getDefaultState());
                    if (x%2==0 && Math.abs(x)<r) { put(x,2,2,Blocks.MELON_BLOCK.getDefaultState()); }
                }
                break;
            case BRIDGE:
                int length = 7+span;
                for (int z=-length; z<=length; z++) {
                    int y = Math.min(1+rise,(length-Math.abs(z))/2);
                    box(-2,y,z,2,y,z,theme.wall);
                    for (int s : SIDES) {
                        put(s*2,y+1,z,theme.beam);
                        if (Math.abs(z)==length) { post(s*2,z,3+rise); }
                        if (Math.abs(z)==length-3) { box(s*2,0,z,s*2,y,z,theme.base); }
                    }
                }
                break;
            case FOUNTAIN:
                disc(0,0,0,r+1,theme.base,false);
                disc(0,0,1,r+1,theme.wall,true);
                disc(0,0,1,r,Blocks.STAINED_GLASS.getStateFromMeta(3),false);
                box(0,1,0,0,h,0,theme.beam);
                disc(0,0,h-1,2,theme.wall,false);
                for (int s : SIDES) {
                    box(s*2,1,0,s*2,h-2,0,theme.glass);
                    box(0,1,s*2,0,h-2,s*2,theme.glass);
                }
                jewel(0,h,0,3);
                break;
            default: throw new AssertionError(k);
        }
    }

    private void house(int cx,int cz,int r,int d,int storey,int floors) {
        int h = floors*storey;
        box(cx-r,0,cz-d,cx+r,0,cz+d,theme.wall);
        for (int y=1; y<=h; y++) {
            for (int i=-r; i<=r; i++) {
                for (int s : SIDES) { put(cx+i,y,cz+s*d,panel(i,y,storey,r)); }
            }
            for (int i=1-d; i<d; i++) {
                for (int s : SIDES) { put(cx+s*r,y,cz+i,panel(i,y,storey,d)); }
            }
        }
        if (floors>1) {
            box(cx-r+1,storey,cz-d+1,cx+r-1,storey,cz+d-1,theme.wall);
            ladder(cx,cz-d+1,storey+1);
        }
        for (int i=0; i<=r; i++) {
            for (int s : SIDES) {
                box(cx-i,h+r-i,cz+s*d,cx+i,h+r-i,cz+s*d,theme.wall);
                if (i==1) { put(cx,h+r-i,cz+s*d,theme.light); }
            }
        }
        for (int x=-r-1; x<=r+1; x++) {
            int y = h+r+1-Math.abs(x);
            box(cx+x,y,cz-d-1,cx+x,y,cz+d+1,theme.roof);
            for (int s : SIDES) {
                put(cx+x,y,cz+s*(d+1),theme.beam);
                if (Math.abs(x)==r+1 && rise>=2) { put(cx+x,y+1,cz+s*(d+1),theme.light); }
            }
        }
        box(cx,1,cz+d,cx,2,cz+d,null);
        put(cx,3,cz+d,theme.light);
        for (int s : SIDES) {
            box(cx+s,1,cz+d,cx+s,3,cz+d,theme.beam);
            box(cx+s*(r-1),1,cz-1,cx+s*(r-1),1,cz+1,theme.roof);
        }
        put(cx-1,1,cz-d+1,Blocks.CRAFTING_TABLE.getDefaultState());
        put(cx,1,cz,theme.beam);
        put(cx,2,cz,theme.light);
    }

    private IBlockState panel(int i,int y,int storey,int extent) {
        if (y%storey==0 || Math.abs(i)==extent || i%4==0) { return theme.beam; }
        return i%2==0 && (y%storey==2 || y%storey==3) ? theme.glass : theme.wall;
    }

    private void ladder(int x,int z,int h) {
        for (int y=1; y<=h; y++) {
            put(x,y,z-1,theme.beam);
            put(x,y,z,Blocks.LADDER.getStateFromMeta(3));
        }
    }

    private void porch(int x,int z,int r,int depth) {
        box(x-r,0,z+1,x+r,0,z+depth,theme.wall);
        for (int s : SIDES) { post(x+s*r,z+depth,4); }
        for (int i=-r; i<=r; i++) {
            box(x+i,4,z+1,x+i,4,z+depth,i%2==0 ? theme.roof : theme.cloth);
        }
    }

    private void chimney(int x,int z,int h) {
        box(x,1,z,x,h,z,theme.base);
        put(x,h+1,z,theme.beam);
    }

    private void tower(int x,int z,int r,int h,Kind k) {
        boolean square = k==Kind.KEEP || k==Kind.WATCH;
        for (int y=0; y<=h; y++) {
            boolean floor = y==0 || y==h || y%5==0 && y+3<h;
            for (int i=-r; i<=r; i++) {
                for (int j=-r; j<=r; j++) {
                    int edge = square ? Math.max(Math.abs(i),Math.abs(j)) : radius(i,j);
                    if (edge>r || !floor && edge<r) { continue; }
                    IBlockState block = theme.wall;
                    if (edge==r) {
                        if (y==h || y%5==0 || Math.abs(i)==Math.abs(j)) { block = theme.beam; }
                        else if ((i==0 || j==0) && (y%5==2 || y%5==3)) { block = theme.glass; }
                        else if (k==Kind.BEACON && y%5<=2) { block = theme.cloth; }
                    }
                    put(x+i,y,z+j,block);
                }
            }
        }
        box(x,1,z+r-1,x,2,z+r,null);
        put(x,3,z+r,theme.light);
        if (square) {
            for (int s : SIDES) {
                for (int i=-r; i<=r; i++) {
                    put(x+i,h+1,z+s*r,(i+r)%2==0 ? theme.wall : null);
                    put(x+s*r,h+1,z+i,(i+r)%2==0 ? theme.wall : null);
                }
            }
            flag(x+r,h+2,z+r);
            if (k==Kind.KEEP) { spire(x,z,h+4,r+1,1); }
            for (int s : SIDES) { for (int t : SIDES) { post(x+s*r,z+t*r,h+2); } }
            if (k==Kind.KEEP) {
                for (int s : SIDES) { for (int t : SIDES) { put(x+s*r,h+3,z+t*r,theme.beam); } }
            }
        } else {
            disc(x,z,h,r+1,theme.wall,false);
            for (int s : SIDES) {
                for (int t : SIDES) {
                    int u = (int)Math.round(r*0.68);
                    box(x+s*u,h+1,z+t*u,x+s*u,h+3,z+t*u,theme.beam);
                }
            }
            if (k==Kind.BELL) {
                box(x,h+2,z,x,h+3,z,Blocks.GOLD_BLOCK.getDefaultState());
                put(x,h+1,z,theme.light);
            } else {
                box(x,h+1,z,x,h+3,z,theme.light);
                disc(x,z,h+1,r,theme.glass,true);
            }
            spire(x,z,h+4,r+1,k==Kind.MAGE ? 2 : 1);
        }
        ladder(x,z-r+1,h);
    }

    private int radius(int x,int z) { return (int)Math.round(Math.sqrt(x*x+z*z)); }

    private void disc(int x,int z,int y,int r,IBlockState state,boolean ring) {
        for (int i=-r; i<=r; i++) {
            for (int j=-r; j<=r; j++) {
                int dist = radius(i,j);
                if (dist==r || !ring && dist<r) { put(x+i,y,z+j,state); }
            }
        }
    }

    private void spire(int x,int z,int y,int r,int pitch) {
        for (int i=0; i<=r*pitch; i++) {
            disc(x,z,y+i,r-i/pitch,i==0 || i==r*pitch ? theme.beam : theme.roof,true);
            if (i%pitch==0 && i>0) { disc(x,z,y+i-1,r-i/pitch,theme.roof,true); }
        }
        put(x,y+r*pitch+1,z,theme.light);
    }

    private void jewel(int x,int y,int z,int h) {
        for (int i=0; i<h; i++) {
            if (i>0 && i<h-1) { disc(x,z,y+i,1,theme.glass,true); }
            put(x,y+i,z,i%2==0 ? theme.light : theme.cloth);
        }
    }

    private void rampart(int x,int z,int length,int h,boolean alongZ) {
        for (int i=-length; i<=length; i++) {
            for (int j=-1; j<=1; j++) {
                int a = x+(alongZ ? j : i), c = z+(alongZ ? i : j);
                box(a,0,c,a,h,c,i%5==0 && j!=0 ? theme.beam : theme.wall);
                if (i%2==0 && j!=0) { put(a,h+1,c,theme.beam); }
                if (i%5==0 && j!=0) { put(a,h-1,c,theme.light); }
            }
        }
    }

    private void gate(int r,int h,int z) {
        rampart(0,z,r,h,false);
        for (int x=-2; x<=2; x++) {
            int top = h-1-Math.abs(x);
            box(x,1,z-1,x,top,z+1,null);
            put(x,top+1,z+1,Math.abs(x)==2 ? theme.light : theme.beam);
        }
        box(-1,h+1,z,1,h+1,z,theme.beam);
        put(0,h+2,z,theme.light);
        put(0,h+3,z,theme.roof);
    }
}
