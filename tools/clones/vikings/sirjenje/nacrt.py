# nacrt.py : ves nacrt siritve -> dela.json (seznam del za vikings.json) in slike
import json,random,math,sys
from collections import Counter
from prostor import *
from risbe import *
R=random.Random(7);plan=json.load(open('plan.json'))
taken=np.zeros(H.shape,bool)
def mark(x0,z0,x1,z1):taken[max(0,z0-Z0):z1-Z0+1,max(0,x0-X0):x1-X0+1]=1
for r in plan['ways'].values():
    for p in r:mark(p[0]-1,p[2]-1,p[0]+1,p[2]+1)
for q in ((-552,311),(-482,262)):mark(q[0]-12,q[1]-9,q[0]+12,q[1]+9)
mark(-524,264,-492,283)
WORKS=[];ALL={}
def give(d,name):WORKS.append(d.work(name));ALL.update(d.c)
def used(d,m=1):
    xs=[k[0] for k in d.c];zs=[k[2] for k in d.c];mark(min(xs)-m,min(zs)-m,max(xs)+m,max(zs)+m)
def gy(x,z,r=2):return int(np.median(G[z-r-Z0:z+r+1-Z0,x-r-X0:x+r+1-X0]))
def place(d,w,dp,near,mask=IN,turn=0,mxs=(1,2,3,4,5),q=4):
    """najblizje mesto k tocki near, ravno"""
    if turn%2:w,dp=dp,w
    best=None
    for mx in mxs:
        for x,z,r,y in sites(w+2,dp+2,mask,mx,taken):
            s=math.hypot(x-near[0],z-near[1])+r*q
            if best is None or s<best[0]:best=(s,x,z,y,r)
    s,x,z,y,r=best;d.turn(turn).at(x,y,z);d.pos=(x,y,z,turn%4);used(d);print('  mesto',x,y,z,'naklon',r,'od zelje',round(math.hypot(x-near[0],z-near[1])));return d
# --- vrata
gates=[('the south gate',(-530,323),1),('the east gate',(-412,242),0)]
gd=[];gcells=set()
for n,(x,z),t in gates:
    d=gate().turn(t).at(x,gy(x,z,3),z);gd.append((n,d))
    for a,b,c in d.c:gcells.add((a,c))
    used(d,3)
    # pot skozi vrata ostane prosta
    mark(x-5,z-14,x+5,z+14) if t else mark(x-14,z-5,x+14,z+5)
# --- zid
path=[p for i,p in enumerate(trasa.path) if p not in trasa.path[:i] and not wet[p[1]-Z0,p[0]-X0]]
g=[h(*p) for p in path]
n=len(path);top=[max(g[j]-abs(i-j) for j in range(max(0,i-6),min(n,i+7))) for i in range(n)]
top=[max(top[max(0,i-1):i+2]) if False else top[i] for i in range(n)]
print('najvisji zid nad tlemi',max(t-a for t,a in zip(top,g))+5)
def wall(i0,i1):
    d=Draw()
    for i in range(i0,i1):
        x,z=path[i]
        if (x,z) in gcells:continue
        y0,y=g[i],top[i]
        post=i%6==0
        for k in range(y0,y+3):d.put(LY if post else ('mossy_cobblestone' if R.random()<.18 else COB),x,k,z)
        d.put(LY if post else DK,x,y+3,z);d.put(LY if post else DK if i%2 else PL,x,y+4,z)
        if post:
            d.put(LY,x,y+5,z)
            if i%18==0:d.put('torch 5',x,y+6,z)
        elif i%2:d.put('spruce_fence',x,y+5,z)
    return d
segs=8;cut=[round(n*k/segs) for k in range(segs+1)]
W=[('the new wall, part %d'%(k+1),wall(cut[k],cut[k+1])) for k in range(segs)]
# --- stolpi ob zidu
T=[]
for nm,p,t in(('the river tower',(-574,315),0),('the hill tower',(-487,299),1),('the sunrise tower',(-419,264),2),('the north tower',(-425,190),2)):
    m=np.ones(H.shape,bool);T.append((nm,place(tower(9),5,5,p,IN,t,(1,2,3,4,5,6,7,8),1)))
# --- hise
def house(p,t,**k):return place(hall(9,7,**k),11,9,p,IN,t)
big2=place(hall(13,9,fit='bunk',wall=DK,roof='dark_oak'),15,11,(-424,222),IN,2)
big1=place(hall(13,9,fit='bunk',roof='spruce',ridge=PL),15,11,(-572,290),IN,0)
H1=house((-444,240),2,seed=1);H2=house((-452,252),0,seed=2,wall=DK,roof='spruce',ridge=PL)
H3=house((-451,268),3,seed=3);H4=house((-430,205),1,seed=4,roof='spruce',ridge=PL)
H5=house((-468,248),0,seed=5,wall=DK);H6=house((-461,176),1,seed=6,roof='spruce',ridge=PL)
HM=np.zeros(H.shape,bool);HM[285-Z0:330-Z0,-480-X0:-415-X0]=1
S=place(stones(),11,11,(-450,302),HM,0,(3,5,7,9))
# --- tabora
def camp(cx,cz,turn,flag):
    y=gy(cx,cz,6);d=Draw();r=12
    pts=[]
    for a in range(720):
        q=(round(r*math.cos(a*math.pi/360)),round(r*math.sin(a*math.pi/360)))
        if not pts or q!=pts[-1]:
            if pts and q[0]!=pts[-1][0] and q[1]!=pts[-1][1]:pts.append((pts[-1][0],q[1]))
            pts.append(q)
    pts=list(dict.fromkeys(pts));gg=[]
    k=turn%4
    def rot(x,z):
        for _ in range(k):x,z=-z,x
        return x,z
    hs=[h(cx+rot(*q)[0],cz+rot(*q)[1]) for q in pts];m=len(pts)
    tp=[max(hs[(i+j)%m]-abs(j) for j in range(-5,6)) for i in range(m)]
    for i,(x,z) in enumerate(pts):
        if x>0 and abs(z)<=2:continue
        X,Zz=rot(x,z);X+=cx;Zz+=cz
        post=i%5==0 or(x>0 and abs(z)==3)
        for q in range(hs[i],tp[i]+4):d.put(LY if post else COB if q<tp[i]+1 else DK if i%2 else PL,X,q,Zz)
        if post:d.put(LY,X,tp[i]+4,Zz)
        else:d.put('spruce_fence',X,tp[i]+4,Zz)
        if x>0 and abs(z)==3:d.put(LY,X,tp[i]+5,Zz);d.put('torch 5',X,tp[i]+6,Zz)
    inn=Draw()
    def lay(o,x,z,t):
        a,b=rot(x,z);yy=int(np.median([h(cx+a+i,cz+b+j) for i in(-2,0,2) for j in(-2,0,2)]));o.turn(t+k).at(cx+a,yy,cz+b);inn.add(o)
    lay(tent('wool '+flag,'wool 0'),0,-9,1);lay(tent('wool '+flag,'wool 0'),0,9,3)
    lay(tower(6),-6,0,0)
    f=Draw();f.put('netherrack',0,-1,0);f.put('customnpcs:slave_campfire',0,0,0)
    f.put('log 9',2,0,0);f.put('log 9',-2,0,0);f.put('log 5',0,0,2);f.put('log 5',0,0,-2);lay(f,2,0,0)
    for z in(-5,5):
        q=Draw();q.put('spruce_fence',0,0,0);q.put('hay_block',0,1,0);q.put('pumpkin 1',0,2,0);lay(q,7,z,0)
    d.add(inn);return d,(cx,y,cz)
C1,c1=camp(-607,193,0,'11');C2,c2=camp(-363,221,2,'14')
order=[gd[0],W[2],('the second longhouse of the thralls',big1),W[1],T[0],W[0],('the house of the Ravn family',H1),W[3],T[1],('the house of Ketil the sailor',H2),W[4],('Ravnsborg, the camp across the river',C1),
 gd[1],W[5],T[2],('the house of the bronze caster',H3),W[6],('the barracks',big2),W[7],T[3],('Bjornsgard, the camp in the east',C2),('the house of the falconer',H4),('the runestones on the hill',S),('the house of the netmaker',H5),('the house of the ferryman',H6)]
for nm,d in order:give(d,nm)
# --- stara palisada: sele ko novi zid stoji; zadnji kol ostane za spomin
import subprocess
L=[(-524,250),(-508,247),(-492,241),(-478,241),(-468,237),(-450,229),(-443,221),(-440,208),(-436,200)]
im2=Image.new('1',(H.shape[1],H.shape[0]));ImageDraw.Draw(im2).line([(x-X0,z-Z0) for x,z in L],fill=1,width=9);B2=np.array(im2)
low=nd.median_filter(H,size=15);PAL={(17,1),(17,9)};OLD=Draw();col={}
for z,x in np.argwhere(B2):
    c=[(y,int(A[y,z,x]),int(M[y,z,x])) for y in range(int(low[z,x])-4,int(low[z,x])+10)]
    col[(int(x),int(z))]=c
def other(x,z):return any(b in(5,125,126,134,65) for y,b,m in col.get((x,z),[]))
for (x,z),c in col.items():
    if any(other(x+i,z+k) for i in range(-2,3) for k in range(-2,3)):continue
    lg=[y for y,b,m in c if (b,m) in PAL]
    leaves=any(int(A[y,z+k,x+i])==18 for y in range(int(low[z,x]),int(low[z,x])+10) for i in(-1,0,1) for k in(-1,0,1))
    if leaves:continue
    for y,b,m in c:
        if (b,m) in PAL or b==50 or b==188:OLD.put('air',x+X0,y,z+Z0)
print('stara palisada',len(OLD.c),'blokov');k=min(OLD.c,key=lambda q:(abs(q[0]+478),q[1]));OLD.put(LY,*k)
WORKS.append(OLD.work('the old palisade, which comes down'))
# --- novi ljudje
def door(d,L):
    x,y,z,t=d.pos;a,b=L//2+2,0
    for _ in range(t):a,b=-b,a
    return x+a,z+b
SW,LO,MC='spartanweaponry:','customnpcs:lotr/','minecraft:'
KIT={'Viking Huscarl':(LO+'battleaxe_rohan',LO+'shield_rohan','Huscarl',('custom_viking_huscarl','custom_viking_thane','norska_blood_jarl_1','custom_viking_ivars_guard')),
 'Viking Warrior':(SW+'battleaxe_iron',LO+'shield_dunland','Warrior',('norska_warrior_1','norska_7','norska_12','norska_10','norska_warrior_3','custom_viking_warrior','custom_adventurer_norska_varangian')),
 'Viking Shieldmaiden':(LO+'sword_rohan',LO+'shield_rohan','Shieldmaiden',('custom_viking_shieldmaiden','custom_viking_princess','custom_viking_shieldmaiden_veteran')),
 'Viking Berserker':(SW+'battleaxe_iron',None,'Berserker',('norska_berserker_4','norska_berserker_7')),
 'Viking Bowman':(SW+'longbow_iron',None,'Bowman',('norska_bowman_1','norska_bowman_3','norska_bowman_6')),
 'Viking Bowwoman':(SW+'longbow_iron',None,'Bowwoman',('norska_woman_7','norska_woman_9'))}
cast={};growth=[];used_skin=Counter()
def fighter(cl,name,of):
    r,l,t,sk=KIT[cl];c=dict(skin=sk[used_skin[cl]%len(sk)],title=t+of,fighter=True,right=r,roam=1);used_skin[cl]+=1
    if l:c['left']=l
    cast[name]=c;return cl
def grow(work,l):growth.append(dict(work=work,men=l))
OFF=[(4,-3),(4,3),(1,-4),(1,4),(8,-1),(8,2),(-1,3),(-1,-3)]
for work,(cx,cy,cz),s,of,men in(('Ravnsborg, the camp across the river',c1,1,' of Ravnsborg',(('Viking Huscarl','Eirik Ravenbanner'),('Viking Huscarl','Hakon Icebreaker'),('Viking Warrior','Ulfar Greycloak'),('Viking Warrior','Snorri Halfhand'),('Viking Warrior','Dag Stormcrow'),('Viking Shieldmaiden','Ingrid Blackraven'),('Viking Berserker','Bersi Wolfbite'),('Viking Bowman','Finn Longsight'))),
 ('Bjornsgard, the camp in the east',c2,-1,' of Bjornsgard',(('Viking Huscarl','Bjorn Ironjaw'),('Viking Huscarl','Rurik Stonewall'),('Viking Warrior','Leidolf Redaxe'),('Viking Warrior','Gorm Saltbeard'),('Viking Warrior','Hjalmar Broadback'),('Viking Shieldmaiden','Svanhild Spearbreaker'),('Viking Berserker','Ottar Bearshirt'),('Viking Bowwoman','Eydis Swiftarrow')))):
    grow(work,[[fighter(cl,n,of),n,cx+s*a,h(cx+s*a,cz+s*b),cz+s*b,7] for (cl,n),(a,b) in zip(men,OFF)])
bx,bz=door(big2,13);l=[]
for i,(cl,n) in enumerate((('Viking Warrior','Aki Gatewarden'),('Viking Warrior','Toki Firebeard'),('Viking Shieldmaiden','Astrun Coldblade'),('Viking Bowman','Kolbein Farshot'))):
    fighter(cl,n,'');x,z=[(-416,240),(-416,244),(-532,319),(-528,319)][i];l.append([cl,n,x,h(x,z),z,5])
grow('the barracks',l)
FOLK=[('the house of the Ravn family',H1,(('Viking Man','Ravn Tallfather','norska_trader_1','Woodcarver','Head of the Ravn family',None),('Viking Woman','Tove Ravnswife','norska_woman_6','Weaver','Weaver',None))),
 ('the house of Ketil the sailor',H2,(('Viking Man','Ketil Saltblood','norska_man_8','Fisherman','Sailor',MC+'fishing_rod'),('Viking Woman','Sif Netmender','norska_woman_3','Trader','Fishwife',None))),
 ('the house of the bronze caster',H3,(('Viking Man','Volund Bronzehand','norska_man_5','Smith','Bronze caster','magistuarmory:blacksmith_hammer'),('Viking Woman','Yngvild Emberhair','norska_woman_8','Smith','Smith',None))),
 ('the house of the falconer',H4,(('Viking Man','Hauk Skyfriend','norska_trader_3','Farmer','Falconer',None),)),
 ('the house of the netmaker',H5,(('Viking Woman','Ragnhild Knotfinger','norska_woman_4','Weaver','Netmaker',None),('Viking Man','Orri Lazybones','norska_man_1','Fisherman','Fisherman',MC+'fishing_rod'))),
 ('the house of the ferryman',H6,(('Viking Man','Grimnir Oarsman','norska_man_7','Shipwright','Ferryman',None),))]
for work,d,men in FOLK:
    x,z=door(d,9);l=[]
    for i,(cl,n,sk,job,title,r) in enumerate(men):
        cast[n]=dict(skin=sk,title=title,job=job,roam=1);l.append([cl,n,x,h(x,z),z,9])
        if r:cast[n]['right']=r
    grow(work,l)
print('novih ljudi',sum(len(q['men']) for q in growth));names=[w['name'] for w in WORKS];assert all(q['work'] in names for q in growth) and not set(cast)&set(plan['cast'])
json.dump(dict(works=WORKS,cast=cast,growth=growth),open('dela.json','w'))
from collections import Counter
cnt=Counter(b.split()[0] for b in ALL.values());print(len(ALL),'blokov',cnt.most_common(12))
for w in WORKS:
    xs=[c[1] for c in w['cells']];zs=[c[3] for c in w['cells']];print(w['name'],len(w['cells']),min(xs),max(xs),min(zs),max(zs))
wood=sum(8 if b.split()[0]=='log' else 2 if any(q in b for q in('planks','stairs','fence')) else 1 if 'wooden_slab' in b else 0 for b in ALL.values())/8;print('hlodov',wood)
# trki z obstojecim
hit=[(k,b) for k,b in ALL.items() if k[1]>=0 and built[k[2]-Z0,k[0]-X0]];print('nad obstojeco stavbo',len(hit),hit[:5])
