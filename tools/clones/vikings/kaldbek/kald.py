"""kald.py: Kaldbek, revna sestrska vas, cesta, stolpi in tabora -> kald.json (bloki, mesta, postelje) in predogled"""
import random,sys
from zemlja import *
from risbe import *
import risbe
from dolga import longhouse
R=random.Random(54);T=json.load(open('trasa.json'));C=(-992,-166)
B={};taken=nd.binary_dilation(built,iterations=2)|nd.binary_dilation(wet,iterations=1)|nd.binary_dilation(tree,iterations=1)
road=np.zeros(H.shape,bool);places={};beds=[];spots={};houses=[]
def cell(x,z):return z-Z0,x-X0
def blkA(x,y,z):return int(A[y-Y0,z-Z0,x-X0]) if Y0<=y<Y0+85 else 0
def gy(x,z,rx,rz):return int(round(float(np.percentile(H[z-rz-Z0:z+rz+1-Z0,x-rx-X0:x+rx+1-X0],60))))
def lay(d,m=1,clear=9,fill=True):
    """v svet: prosto nad tlemi, temelj do tal"""
    xs=[k[0] for k in d.c];zs=[k[2] for k in d.c];y0=min(k[1] for k in d.c if True);base={}
    for x,y,z in d.c:base[(x,z)]=min(y,base.get((x,z),999))
    top={}
    for x,y,z in d.c:top[(x,z)]=max(y,top.get((x,z),-999))
    for (x,z),y in base.items():
        for k in range(y,top[(x,z)]+4):
            if (x,k,z) not in d.c and blkA(x,k,z):B[(x,k,z)]='air 0'
        if fill and y<=H[cell(x,z)]+4 and not d.hang:
            for k in range(h(x,z)-1,y):B[(x,k,z)]=COB if R.random()<.6 else 'dirt 1'
    B.update(d.c)
    taken[min(zs)-m-Z0:max(zs)+m+1-Z0,min(xs)-m-X0:max(xs)+m+1-X0]=1
Draw.hang=False
def hut(L,D,st,seed):
    """majhna revna hisa: brvna ali deske, slama ali skodle; vrata na vzhod"""
    r=random.Random(seed);d=Draw();x0=-(L//2);x1=x0+L-1;hh=(D-1)//2;a,b=-hh,hh
    wall,post,roof,rg=[('log 5','log 1','spruce','planks 1'),('planks 1','log 1','dark_oak','planks 5'),('planks 0','log 0','spruce','planks 1'),('planks 1','log 0','hay','planks 0'),('planks 5','log 1','hay','planks 1')][st]
    d.box(COB,x0,-1,a,x1,-1,b);d.box('planks 1' if st!=1 else 'planks 0',x0+1,-1,a+1,x1-1,-1,b-1)
    for z in(a,b):
        d.box(wall if r.random()<.6 else 'mossy_cobblestone',x0,0,z,x1,0,z);d.box(wall,x0,1,z,x1,1,z);d.box('log 5',x0,2,z,x1,2,z)
        for x in(x0,x1):d.box(post,x,0,z,x,1,z)
        d.put('spruce_fence',0,1,z)
    for x in(x0,x1):
        d.box(wall if wall!='log 5' else 'log 9',x,0,a+1,x,2,b-1)
        for i in range(1,hh):d.box(rg,x,2+i,a+i,x,2+i,b-i)
    for x in range(x0-1,x1+2):
        for i in range(hh+1):
            if roof=='hay':
                if i==0:d.put('wooden_slab 9',x,1,a-1);d.put('wooden_slab 9',x,1,b+1)
                else:d.put('hay_block 4',x,1+i,a-1+i);d.put('hay_block 4',x,1+i,b+1-i)
            else:
                n=('oak' if r.random()<.10 else roof)+'_stairs ';d.put(n+'2',x,1+i,a-1+i);d.put(n+'3',x,1+i,b+1-i)
        d.put(rg,x,2+hh,0)
    d.box('air',x0+1,0,a+1,x1-1,1,b-1)
    for x in range(x0+1,x1):
        for z in range(a+1,b):
            for y in range(2,2+hh):
                if (x,y,z) not in d.c:d.put('air',x,y,z)
    d.put('spruce_door 2',x1,0,0);d.put('spruce_door 8',x1,1,0);d.put('torch 1',x1+1,1,1)
    d.put('furnace 5',x0+1,0,0);d.box('cobblestone_wall',x0,0,0,x0,3+hh,0);d.put(COB,x0,0,0);d.put(COB,x0,1,0)
    d.put('bed 9',x0+1,0,a+1);d.put('bed 1',x0+2,0,a+1);d.put('bed 9',x0+1,0,b-1);d.put('bed 1',x0+2,0,b-1)
    if L>7:d.put('crafting_table',x1-2,0,a+1);d.put('hay_block',x1-2,0,b-1)
    d.put('torch 3',x1-1,1,a+1);return d
def stall(c):
    d=Draw()
    for x in(-1,1):
        for z in(-2,2):d.box('spruce_fence',x,0,z,x,2,z)
    for x in range(-1,2):
        for z in range(-2,3):d.put('wool '+(c if z%2 else '0'),x,3,z)
    for z in range(-1,2):d.put('wooden_slab 9',1,0,z)
    d.put('hay_block',-1,0,-1);d.put('pumpkin 1',-1,0,1);return d
RY={}
def porch(x,y,z,t,a,n=9):
    """stopnice od praga do ulice: po en blok na korak"""
    dx,dz=[(1,0),(0,1),(-1,0),(0,-1)][t];cur=y
    for k in range(a,a+n):
        X,Zz=x+dx*k,z+dz*k;q=(X,Zz);g=RY.get(q,h(X,Zz))
        if (B.get((X,y,Zz)) or 'air 0').split()[0] in('log','planks','cobblestone') and k>a:break
        if k>a+1:cur+=max(-1,min(1,g-cur))
        if cur!=g or q not in RY:
            if cur!=g or k<=a+1:B[(X,cur-1,Zz)]='cobblestone 0' if k==a else 'gravel 0'
            else:B[(X,cur-1,Zz)]='gravel 0'
            for j in range(min(g,cur)-1,cur-1):B[(X,j,Zz)]='dirt 1'
            for j in range(cur,cur+(2 if k==a else 3)):
                if (X,j,Zz) not in B or B[(X,j,Zz)].split()[0] in('dirt','gravel','grass','cobblestone'):B[(X,j,Zz)]='air 0'
            RY[q]=cur
        elif cur==g and k>a+1:break
def fitat(w,dp,c,rad,mx,score,step=1):
    best=None
    for x in range(c[0]-rad,c[0]+rad+1,step):
        for z in range(c[1]-rad,c[1]+rad+1,step):
            a=(slice(z-dp//2-Z0,z+dp//2+1-Z0),slice(x-w//2-X0,x+w//2+1-X0))
            if taken[a].any() or road[a].any():continue
            g=H[a];q=int(g.max()-g.min())
            if q>mx:continue
            s=score(x,z)+q*2.5
            if best is None or s<best[0]:best=(s,x,z)
    return best and best[1:]
# --- ulice
STREETS=[[(-975,-88),(-980,-112),(-992,-133),C],[C,(-990,-190),(-984,-214),(-990,-240),(-1002,-262)],[C,(-1012,-172),(-1034,-168),(-1052,-176)],[C,(-972,-160),(-950,-158),(-932,-160)],
 [(-990,-190),(-1012,-200),(-1034,-196)],[(-992,-133),(-1010,-141),(-1032,-146)],[(-984,-214),(-966,-206),(-950,-196)],[(-1034,-168),(-1036,-186),(-1034,-196)],[(-980,-112),(-1000,-108),(-1014,-100)],[(-972,-160),(-966,-172),(-958,-190)]]
SP=[]
for s in STREETS:SP.append(trasa(s,built))
def pave(path,w,rough):
    g=[float(np.median(H[max(0,z-2-Z0):z+3-Z0,max(0,x-2-X0):x+3-X0])) for x,z in path];n=len(g);wt=[bool(wet[cell(*p)]) for p in path]
    g=[sum(g[max(0,i-4):i+5])/len(g[max(0,i-4):i+5]) for i in range(n)]
    y=[int(round(v)) for v in g]
    for i in range(1,n):y[i]=max(y[i-1]-1,min(y[i-1]+1,y[i]))
    for i in range(n):
        if any(wt[max(0,i-3):i+4]):y[i]=max(y[i],int(H[cell(*path[i])])+1)
    for i in range(n-2,-1,-1):y[i]=max(y[i],y[i+1]-1)
    for i in range(1,n):y[i]=max(y[i],y[i-1]-1)
    done={}
    for i,(x,z) in enumerate(path):
        for a in range(-w,w+1):
            for b in range(-w,w+1):
                if a*a+b*b>w*w+w*.6:continue
                k=(x+a,z+b);dd=a*a+b*b
                if k not in done or dd<done[k][0]:done[k]=(dd,y[i],any(wt[max(0,i-3):i+4]))
    for (x,z),(dd,yy,br) in done.items():
        if built[cell(x,z)] or road[cell(x,z)]:continue
        t=h(x,z);road[cell(x,z)]=1;RY[(x,z)]=yy
        if br:
            B[(x,yy-1,z)]='planks 1'
            if dd>=w*w and (x+z)%2==0:B[(x,yy,z)]='spruce_fence 0'
            if (x+z)%5==0:
                for k in range(t-4,yy-1):B[(x,k,z)]='log 1'
        else:
            for k in range(t-1,yy-1):B[(x,k,z)]='dirt 1'
            q=R.random();B[(x,yy-1,z)]='gravel 0' if q<.6 else 'dirt 1' if q<.85 else COB
            if q>.93 and dd>w:B[(x,yy-1,z)]='grass 0'
        for k in range(yy,yy+4):
            if (x,k,z) not in B and blkA(x,k,z):B[(x,k,z)]='air 0'
    return [(x,yy,z) for (x,z),yy in zip(path,y)]
line=pave(T,1,0)
for p in SP:pave(p,1,1)
# trg
for x in range(C[0]-9,C[0]+10):
    for z in range(C[1]-8,C[1]+9):
        if (x-C[0])**2/81+(z-C[1])**2/64<=1 and not wet[cell(x,z)] and not road[cell(x,z)]:
            t=h(x,z);road[cell(x,z)]=1;RY[(x,z)]=t;B[(x,t-1,z)]=R.choice(['gravel 0','dirt 1','gravel 0','cobblestone 0']);
            for k in range(t,t+4):
                if blkA(x,k,z):B[(x,k,z)]='air 0'
def put(d,w,dp,c,name,rad=40,mx=3,turn=None,face=C,beds_=False):
    ts=[turn] if turn is not None else [0,1,2,3];best=None
    for t in ts:
        a,b=(w,dp) if t%2==0 else (dp,w);p=fitat(a,b,c,rad,mx,lambda x,z:math.hypot(x-c[0],z-c[1]))
        if not p:continue
        dx,dz=[(1,0),(0,1),(-1,0),(0,-1)][t];s=math.hypot(p[0]-c[0],p[1]-c[1])
        # vrata gledajo na pot
        g=min((k for k in range(1,16) if road[cell(p[0]+dx*(w//2+k),p[1]+dz*(w//2+k))]),default=20);s+=g*1.2
        if best is None or s<best[0]:best=(s,p,t)
    if not best:print('ni prostora za',name);return None
    _,(x,z),t=best;y=gy(x,z,w//2-1,dp//2-1);d.turn(t).at(x,y,z);lay(d);dx,dz=[(1,0),(0,1),(-1,0),(0,-1)][t]
    n='k_'+name;places[n]=dict(s=[[x,y,z]]);houses.append((name,x,y,z,t))
    if beds_:
        for (a,b,c2),v in d.c.items():
            q=v.split()
            if q[0]=='bed' and int(q[1])<8:beds.append([a,b,c2,int(q[1])&3,n])
    porch(x,y,z,t,max(k[0]*dx+k[2]*dz for k in [(a-x,0,c-z) for (a,b2,c),v in d.c.items() if v.startswith('spruce_door')] or [(w//2*dx,0,w//2*dz)])+1)
    return d
# --- velike stavbe
put(longhouse(15,9,'dark','x'),19,11,(-1012,-158),'hall',18,4)
hx,hy,hz,ht=houses[-1][1:]
put(longhouse(13,9,'oak','bunk',seed=1),17,11,(-968,-180),'bunk1',30,3,None,C,True)
put(longhouse(13,9,'turf','bunk',seed=2),17,11,(-1005,-215),'bunk2',30,3,None,C,True)
put(longhouse(11,9,'hay','bunk',rich=False,seed=3),13,11,(-1035,-158),'thralls',30,3)
put(longhouse(11,9,'turf','store',rich=False,seed=4),13,11,(-978,-150),'store',25,3)
sd=houses[-1]
put(longhouse(9,7,'oak',seed=5),13,9,(-985,-120),'smithy',25,3)
for i,c in enumerate(('14','12','11','13')):put(stall(c),3,5,(C[0]+(-8,8,-5,7)[i],C[1]+(-10,-9,10,9)[i]),'stall%d'%i,9,2)
# --- hise ob ulicah, tesno
n=0;allp=[p for s in SP for p in s]
order=sorted(range(0,len(allp),3),key=lambda i:math.hypot(allp[i][0]-C[0],allp[i][1]-C[1]))
for i in order:
    if n>=44:break
    x,z=allp[i];big=n%4==1;L,D=(9,7) if big else (7,5)
    for t in R.sample(range(4),4):
        dx,dz=[(1,0),(0,1),(-1,0),(0,-1)][t];done=False
        for off in(2,3,4):
            cx,cz=x-dx*(L//2+off),z-dz*(L//2+off);a,b=(L+1,D+1) if t%2==0 else (D+1,L+1)
            s=(slice(cz-b//2-Z0,cz+b//2+1-Z0),slice(cx-a//2-X0,cx+a//2+1-X0))
            if taken[s].any() or road[s].any() or int(H[s].max()-H[s].min())>3:continue
            y=gy(cx,cz,a//2-1,b//2-1)
            if abs(y-h(x,z))>3:continue
            d=longhouse(L,D,R.choice(['turf','turf','hay','hay','oak','dark']),bow=big,rich=False,seed=n).turn(t).at(cx,y,cz);lay(d,0 if n%3 else 1);nm='k_h%d'%n;places[nm]=dict(s=[[cx,y,cz]]);houses.append(('h%d'%n,cx,y,cz,t))
            for (p,q,r),v in d.c.items():
                v=v.split()
                if v[0]=='bed' and int(v[1])<8:beds.append([p,q,r,int(v[1])&3,nm])
            porch(cx,y,cz,t,L//2+1)
            n+=1;done=True;break
        if done:break
print('his',n)
# --- dvorana: mize, klopi, sedez vodje
x,y,z,t=hx,hy,hz,ht;seats=[];f=Draw()
for X in(-4,-1,2):
    for s in(-1,1):
        f.put('spruce_fence',X,0,2*s);f.put('wooden_pressure_plate',X,1,2*s)
        for q,m in((X-1,1),(X+1,0)):f.put('spruce_stairs %d'%m,q,0,2*s);seats.append((q,2*s,m))
f.put('netherrack',4,-1,0);f.put('customnpcs:slave_campfire',0,0,0);f.put('dark_oak_stairs 1',-6,0,0);f.put('wool 14',-6,0,-1);f.put('wool 14',-6,0,1);f.c.pop((4,-1,0))
for s in seats:pass
tmp=Draw()
for i,(a,b,m) in enumerate(seats):tmp.put('stone %d'%0,a,0,b)
g=Draw();g.c=dict(f.c);g.turn(t).at(x,y,z);B.update(g.c)
rot=lambda a,b:[(a,b),(-b,a),(-a,-b),(b,-a)][t]
SE=[]
for a,b,m in seats:
    p=rot(a,b);side=rot(a,b-(1 if b>0 else -1));look=rot(1 if m==1 else -1,0);yaw={(0,1):0,(-1,0):90,(0,-1):180,(1,0):270}[look]
    SE.append([x+p[0],y,z+p[1],yaw,x+side[0],y,z+side[1],'k_hall'])
q=rot(5,0);places['k_hall']=dict(s=[[x+q[0],y,z+q[1]]]+[[x+rot(a,b)[0],y,z+rot(a,b)[1]] for a,b in((3,0),(-3,0),(5,2))])
chief=[x+rot(-5,0)[0],y,z+rot(-5,0)[1]];council=[[x+rot(a,b)[0],y,z+rot(a,b)[1]] for a,b in((-5,0),(-3,1),(-3,-1))]
# --- skrinje v skladiscu
_,x,y,z,t=sd;chests=[];side=['west','north','east','south']
for a in(-3,-2,1,2):
    p=rot2=[(a,-3),(3,a),(-a,3),(-3,-a)][t];chests.append([x+p[0],y,z+p[1],['south','west','north','east'][t]])
for k in chests:
    for d in(0,1):B[(k[0],k[1]+d,k[2])]='air 0'
places['k_store']=dict(s=[[x,y,z],[x+[2,0,-2,0][t],y,z+[0,2,0,-2][t]]])
# --- stolpa v vasi
towers={}
def tow(nm,c,H1=8,rad=14,mx=5):
    d=tower(H1);p=fitat(7,7,c,rad,mx,lambda x,z:math.hypot(x-c[0],z-c[1]))
    if not p:print('ni stolpa',nm);return
    # vrata proti cesti
    x,z=p;t=min(range(4),key=lambda t:next((k for k in range(3,25) if road[cell(x+[1,0,-1,0][t]*k,z+[0,1,0,-1][t]*k)]),99));y=gy(x,z,2,2);d.turn(t).at(x,y,z);lay(d);porch(x,y,z,t,3);Y=y+H1+1
    towers[nm]=dict(at=[x,z],s=[[x,Y,z-2,180],[x+2,Y,z,270],[x,Y,z+2,0],[x-2,Y,z,90]]);houses.append(('stolp '+nm,x,y,z,t))
tow('kaldnorth',(-998,-238));tow('kaldeast',(-934,-166));tow('kaldsouth',(-968,-84))
# --- polja in ograda
def field(crop,c,w=9,dp=9):
    p=fitat(w+2,dp+2,c,45,2,lambda x,z:math.hypot(x-c[0],z-c[1]))
    x,z=p;y=gy(x,z,w//2,dp//2);x0,z0,x1,z1=x-w//2,z-dp//2,x+w//2,z+dp//2;d=Draw();b,m={'wheat':('wheat',7),'potato':('potatoes',7),'carrot':('carrots',7)}[crop]
    for X in range(x0-1,x1+2):
        for Zz in range(z0-1,z1+2):
            e=X in(x0-1,x1+1) or Zz in(z0-1,z1+1)
            if (X,Zz)==(x,z):d.put('water',X,y-1,Zz)
            elif e:
                d.put('dirt 1',X,y-1,Zz)
                if not(X==x and Zz==z1+1):d.put('spruce_fence',X,y,Zz) if (X+Zz)%4 else d.put('log 1',X,y,Zz)
            else:d.put('farmland 7',X,y-1,Zz);d.put('%s %d'%(b,R.randint(2,7)),X,y,Zz)
    lay(d,1);places['k_f_'+crop]=dict(s=[[x,y,z1+2],[x+2,y,z1+2]]);return dict(crop=crop,box=[x0,y-1,z0,x1,z1],water=[[x,z]])
fields=[field('wheat',(-1040,-215),11,11),field('potato',(-1040,-200)),field('carrot',(-950,-140)),field('wheat',(-960,-225),11,9)]
def pen(c,w=11,dp=11):
    p=fitat(w+2,dp+2,c,45,2,lambda x,z:math.hypot(x-c[0],z-c[1]));x,z=p;y=gy(x,z,w//2,dp//2);d=Draw();x0,z0,x1,z1=x-w//2,z-dp//2,x+w//2,z+dp//2
    for X in range(x0-1,x1+2):
        for Zz in range(z0-1,z1+2):
            d.put('grass',X,y-1,Zz)
            if X in(x0-1,x1+1) or Zz in(z0-1,z1+1):d.put('spruce_fence_gate 0' if (X,Zz)==(x,z1+1) else 'spruce_fence',X,y,Zz)
            else:d.put('air',X,y,Zz)
    d.box('hay_block',x0,y,z0,x0+1,y,z0);d.put('water',x1,y-1,z0)
    for a in(x0+4,x0+8):d.box('spruce_fence',a,y,z0,a,y+1,z0);d.box('spruce_fence',a,y,z0+3,a,y+1,z0+3)
    for a in range(x0+3,x0+10):
        for b in range(z0-1,z0+5):d.put('wooden_slab 9',a,y+2,b)
    lay(d,1);places['k_pen']=dict(s=[[x,y,z1+2],[x-2,y,z1+2]]);return [x0,y,z0,x1,y+3,z1]
penb=pen((-945,-180))
# --- drobnarije: vodnjak, susila, drvarnice, sod, lutke, pokopalisce
x,z=C;y=h(x,z);d=Draw();d.box(COB,x-1,y-1,z-1,x+1,y,z+1);d.box('water',x,y-1,z,x,y,z);[d.box('spruce_fence',x+a,y+1,z+b,x+a,y+2,z+b) for a in(-1,1) for b in(-1,1)];d.box('wooden_slab 1',x-1,y+3,z-1,x+1,y+3,z+1);B.update(d.c)
places['k_square']=dict(s=[[x+3,h(x+3,z+2),z+2],[x-3,h(x-3,z+3),z+3],[x+4,h(x+4,z-3),z-3],[x-4,h(x-4,z-2),z-2]])
places['k_market']=dict(s=[[x+5,h(x+5,z+5),z+5],[x+6,h(x+6,z+3),z+3],[x+3,h(x+3,z+6),z+6]])
def small(kind,c,name=None):
    w,dp={'rack':(5,3),'wood':(5,3),'drill':(13,9),'cart':(5,3),'yard':(17,13),'pyre':(5,5)}[kind];p=fitat(w,dp,c,30,2,lambda x,z:math.hypot(x-c[0],z-c[1]))
    if not p:print('ni',kind);return None
    x,z=p;y=gy(x,z,w//2,dp//2);d=Draw()
    if kind=='rack':
        for a in(-2,2):d.box('spruce_fence',x+a,y,z,x+a,y+2,z)
        d.box('log 5',x-2,y+3,z,x+2,y+3,z);[d.put('trapdoor 8' if 0 else 'spruce_fence',x+a,y+2,z) for a in(-1,1)];d.put('wool 12',x-1,y+1,z);d.put('wool 12',x+1,y+1,z)
    elif kind=='wood':
        for a in range(-2,3):
            for b in range(2):d.put('log 9',x+a,y+b,z);
        d.put('log 9',x-1,y+2,z);d.put('log 9',x,y+2,z);d.put('log 1',x+2,y,z+1);d.put('wooden_pressure_plate',x+2,y+1,z+1)
    elif kind=='cart':
        d.box('planks 1',x-1,y+1,z-1,x+1,y+1,z+1);[d.put('dark_oak_fence',x+a,y,z+b) for a in(-1,1) for b in(-1,1)];d.put('hay_block',x-1,y+2,z);d.put('hay_block',x,y+2,z);d.put('spruce_fence',x+2,y+1,z)
    elif kind=='drill':
        for a in(-4,0,4):d.put('spruce_fence',x+a,y,z-3);d.put('hay_block',x+a,y+1,z-3);d.put('pumpkin 0',x+a,y+2,z-3)
        [d.put('gravel',x+a,y-1,z+b) for a in range(-6,7) for b in range(-3,5) if R.random()<.6];places['k_drill']=dict(s=[[x,y,z],[x-4,y,z-1],[x+4,y,z-1],[x+2,y,z+2],[x-2,y,z+2]])
    elif kind=='yard':
        for a in range(-8,9):
            for b in range(-6,7):
                if abs(a)==8 or abs(b)==6:
                    if b==-6 and abs(a)<2:continue
                    d.put('cobblestone_wall 1' if (a+b)%2 else 'spruce_fence',x+a,h(x+a,z+b),z+b)
        d.box('stone 5',x,y,z+5,x,y+2,z+5);d.put('stone_slab 3',x,y+3,z+5)
        P=[[x+a,h(x+a,z+b),z+b,h(x+a,z+b-1),h(x+a,z+b-2)] for b in(-1,3) for a in(-3,3,-6,6)];lay(d,1,fill=False);places['k_yard']=dict(s=[[x,h(x,z-4),z-4]]);return dict(at=[x,h(x,z-3),z-3],plots=P)
    lay(d,0,fill=False)
    if name:places['k_'+name]=dict(s=[[x,h(x,z+2),z+2],[x+2,h(x+2,z+2),z+2]])
small('drill',(-965,-195));yard=small('yard',(-950,-108))
for c,nm in(((-1010,-118),'rack'),((-1005,-112),None),((-1020,-125),None),((-960,-150),None)):small('rack',c,nm)
for c,nm in(((-1030,-185),'wood'),((-975,-200),None),((-1000,-185),None),((-1015,-150),None),((-960,-165),None)):small('wood',c,nm)
for c in((-985,-155),(-1000,-175),(-975,-105),(-1020,-165)):small('cart',c)
# --- ograja okrog vasi: neenaka kola, na vec mestih luknje
P2=np.zeros(H.shape,bool)
for nm,x,y,z,t in houses:P2[cell(x,z)]=1
for v in fields+[dict(box=[penb[0],0,penb[2],penb[3],penb[5]])]:
    a=v['box'];P2[a[2]-Z0:a[4]+1-Z0,a[0]-X0:a[3]+1-X0]=1
for q in(yard['at'],):P2[cell(q[0],q[2])]=1
yy,xx=np.mgrid[-13:14,-13:14];disk=xx**2+yy**2<=169
from PIL import Image,ImageDraw
pts=np.argwhere(P2);
from scipy.spatial import ConvexHull
hu=ConvexHull(pts);hp=[tuple(pts[i]) for i in hu.vertices];im=Image.new('1',(H.shape[1],H.shape[0]));ImageDraw.Draw(im).polygon([(int(b),int(a)) for a,b in hp],fill=1)
IN=nd.binary_dilation(np.array(im),iterations=1,structure=disk);ring=IN&~nd.binary_erosion(IN);ring=nd.binary_dilation(ring,structure=np.array([[0,0,0],[0,1,1],[0,1,1]],bool))&IN&~nd.binary_erosion(IN,iterations=2)
rd=nd.binary_dilation(road,iterations=2);nw=0
for zz,xx_ in np.argwhere(ring):
    x,z=int(xx_)+X0,int(zz)+Z0
    if (x+z)%1 or wet[zz,xx_] or rd[zz,xx_] or tree[zz,xx_] or built[zz,xx_] or R.random()<.05:continue
    if (x,h(x,z),z) in B:continue
    k=R.choice([2,2,3,3,3,4])if R.random()<.8 else 1
    for j in range(k):B[(x,h(x,z)+j,z)]='log 1'
    nw+=1
gates=[]
lab,ng=nd.label(ring&road,structure=np.ones((3,3)));
for i in range(1,ng+1):
    q=np.argwhere(lab==i).mean(0);gates.append((int(q[1])+X0,int(q[0])+Z0))
for gx,gz in gates:
    e=[(gx+a,gz) for a in(-4,4)];y=max(h(gx,gz),h(gx-4,gz),h(gx+4,gz))
    for X,q in e:
        for k in range(h(X,gz),y+6):B[(X,k,gz)]='log 1'
        o=1 if X>gx else 0;B[(X,y+6,gz)]='dark_oak_stairs %d'%o;B[(X,y+3,gz-1)]='torch 4'
    for a in range(-3,4):B[(gx+a,y+4,gz)]='log 5'
    B[(gx,y+5,gz)]='dark_oak_fence 0';B[(gx,y+6,gz)]='hay_block 0'
print('ograja',nw,'vrata',gates)
for i,(x,z) in enumerate(gates):places['k_gate%d'%i]=dict(s=[[x,h(x,z),z],[x+1,h(x+1,z+1),z+1]],yaw=int(math.degrees(math.atan2(-(x-C[0]),z-C[1])))%360)
# --- cesta: stolpi, tabora, bakle, smerokazi
L=len(line);road_pl=[]
def side(i,off):
    a,b=line[max(0,i-6)],line[min(L-1,i+6)];dx,dz=b[0]-a[0],b[2]-a[2];n=math.hypot(dx,dz);return int(line[i][0]-dz/n*off),int(line[i][2]+dx/n*off)
for nm,fr,o in(('roadone',.17,8),('roadtwo',.42,-8),('roadthree',.62,8),('roadfour',.83,-8)):tow(nm,side(int(L*fr),o),10,16,4)
def camp(nm,fr,flag,off):
    global B
    i=int(L*fr);c=side(i,off);p=fitat(25,25,c,34,5,lambda x,z:math.hypot(x-c[0],z-c[1]))
    if not p:print('ni tabora',nm);return
    cx,cz=p;j=min(range(L),key=lambda q:math.hypot(line[q][0]-cx,line[q][2]-cz));vx,vz=line[j][0]-cx,line[j][2]-cz
    t=(0 if vx>0 else 2) if abs(vx)>abs(vz) else (1 if vz>0 else 3);d=Draw();r=10
    rt=lambda x,z:[(x,z),(-z,x),(-x,-z),(z,-x)][t]
    for a in range(720):
        x,z=round(r*math.cos(a*math.pi/360)),round(r*math.sin(a*math.pi/360))
        if x>0 and abs(z)<=1:continue
        X,Zz=cx+rt(x,z)[0],cz+rt(x,z)[1];g=h(X,Zz);k=3 if (x*7+z*3)%3 else 4
        for q in range(k):d.put('log 1',X,g+q,Zz)
        if x>0 and abs(z)==2:d.put('log 1',X,g+3,Zz);d.put('log 1',X,g+4,Zz);d.put('torch 5',X,g+5,Zz)
    def pl(o,x,z,tt):
        a,b=cx+rt(x,z)[0],cz+rt(x,z)[1];yy=int(np.median(H[b-2-Z0:b+3-Z0,a-2-X0:a+3-X0]));o.turn(tt+t).at(a,yy,b);d.c.update(o.c)
    pl(tent('wool '+flag,'wool 12'),0,-7,1);pl(tent('wool 12','wool '+flag),0,7,3)
    pl(tent('wool 7','wool '+flag,5),-7,0,0)
    f=Draw();f.put('customnpcs:slave_campfire',0,0,0);f.put('log 9',2,0,0);f.put('log 5',0,0,2);f.put('log 5',0,0,-2);pl(f,2,0,0)
    q=Draw();q.put('spruce_fence',0,0,0);q.put('hay_block',0,1,0);q.put('pumpkin 1',0,2,0);pl(q,5,5,0)
    lay(d,1);a,b=cx+rt(5,-1)[0],cz+rt(5,-1)[1];places['k_'+nm]=dict(s=[[a,h(a,b),b],[cx+rt(4,3)[0],h(cx+rt(4,3)[0],cz+rt(4,3)[1]),cz+rt(4,3)[1]],[cx+rt(4,-3)[0],h(cx+rt(4,-3)[0],cz+rt(4,-3)[1]),cz+rt(4,-3)[1]]])
    # steza od vrat do ceste
    g0=(cx+rt(11,0)[0],cz+rt(11,0)[1]);pave(trasa([g0,(line[j][0],line[j][2])],built|(taken&~road&(np.add(*np.ogrid[-1:1,-1:1])[0,0]==99) if 0 else built)),1,1)
    houses.append(('tabor '+nm,cx,h(cx,cz),cz,t));print('tabor',nm,cx,cz,'cesta',j)
camp('halt1',.30,'7',20);camp('halt2',.72,'15',-20)
for i in range(12,L-6,16):
    x,z=side(i,3)
    if road[cell(x,z)] or taken[cell(x,z)] or wet[cell(x,z)]:continue
    y=h(x,z);B[(x,y,z)]='cobblestone_wall 0';B[(x,y+1,z)]='spruce_fence 0';B[(x,y+2,z)]='torch 5'
for i,fr in enumerate((.12,.24,.36,.5,.56,.68,.78,.9)):
    x,y,z=line[int(L*fr)];places['k_r%d'%i]=dict(s=[[x,y,z]])
x,y,z=line[-1];places['k_end']=dict(s=[[x,y,z]])
B={k:v for k,v in B.items() if not(v=='air 0' and blkA(*k)==0)}
json.dump(dict(B=[[*k,v] for k,v in B.items()],places=places,beds=beds,seats=SE,towers=towers,fields=fields,pen=penb,chests=chests,chief=chief,council=council,yard=yard,line=line,houses=houses,gates=gates,streets=SP),open('kald.json','w'))
from collections import Counter
print(len(B),'blokov',len(beds),'postelj',len(places),'mest',list(towers));print([k for k in houses if k[0][0]!='h' or k[0]=='hall'])
if __name__=='__main__':
    def view(f,x0,z0,x1,z1,k):
        A2=(60+(H-55).clip(0,40)*4).astype(np.uint8);im=np.stack([A2]*3,-1);im[wet]=(70,110,220);im[tree]=(20,90,20)
        col={'gravel':(170,160,150),'dirt':(120,90,60),'log':(80,55,35),'planks':(170,130,80),'spruce_stairs':(110,75,45),'dark_oak_stairs':(65,42,25),'oak_stairs':(150,120,70),'hay_block':(215,185,60),'wool':(200,70,60),'wheat':(190,190,70),'carrots':(220,130,50),'potatoes':(90,160,60),'cobblestone':(130,130,130),'spruce_fence':(140,100,60),'wooden_slab':(150,110,70)}
        tp={}
        for (x,y,z),b in B.items():
            if b!='air 0' and y>=tp.get((x,z),(-9,))[0]:tp[(x,z)]=(y,b)
        for (x,z),(y,b) in tp.items():im[z-Z0,x-X0]=np.array(col.get(b.split()[0],(230,120,230)))*min(1.2,.75+(y-h(x,z))*.05)if 0 else col.get(b.split()[0],(230,120,230))
        Image.fromarray(im[z0-Z0:z1-Z0,x0-X0:x1-X0]).resize(((x1-x0)*k,(z1-z0)*k),0).save(f)
    view('n-vas.png',-1085,-280,-905,-65,6);view('n-cesta.png',-1000,-110,-495,290,3)
