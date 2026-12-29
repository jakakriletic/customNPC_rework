# nacrt.py : iz svet.npz/novo.npz naredi nacrt za suznje (pristanisce.plan, razdeljen na dele v smiselnem vrstnem redu)
from svet import *
import pickle,math,random,struct
from collections import defaultdict,Counter
from aibuild import nbt
o=np.load('svet.npz')['a']; n=np.load('novo.npz'); A=n['a']; P=[str(p) for p in n['pal']]; TE=pickle.load(open('novo_te.pkl','rb')); K=pickle.load(open('oznake.pkl','rb')); YS=K['ys']; H=np.load('tla.npy').astype(int)
C={(int(x)+X0,int(y)+Y0,int(z)+Z0):P[A[y,z,x]] for y,z,x in np.argwhere(A!=o)}
print('celic',len(C))
B=[]    # (ime, vrsta, tla, x0,x1,y0,z0,z1)
def b(ime,vrsta,tla,x0,x1,y0,z0,z1): B.append((ime,vrsta,tla,x0,x1,y0,z0,z1))
b('Vodnjak','well',69,-64,-56,69,985,993)
b('Cerkev','church',69,-94,-75,69,983,995); b('Zvonik','tower',69,-81,-77,69,980,984)
b('Zahodno stebrišče','hall',69,-74,-62,69,994,1000); b('Vzhodno stebrišče','hall',69,-56,-45,69,994,1000)
for i,(x0,x1,z0,z1,y,f,k,fl) in enumerate(sorted(K['hise'],key=lambda h:math.hypot((h[0]+h[1])/2+60,(h[2]+h[3])/2-985))): b(f'Hiša {i+1}','house',y+1,x0-1,x1+1,y+1,z0-1,z1+1)
b('Svetilnik','tower',65,-34,-22,65,922,934)
for i,((x,z),y) in enumerate(zip(((5,950),(5,964),(4,979)),(70,70,67))): b(f'Mlin {i+1}','mill',y+1,x-6,x+5,y+1,z-7,z+7)
b('Tempelj','temple',69,-115,-93,69,929,947)
for i,(x,z,ax,L) in enumerate(((-29,961,'z',9),(-28,973,'z',9),(-40,957,'z',9),(-44,946,'z',11),(-24,950,'x',9))):
    r=L//2+2; rx,rz=(r,2) if ax=='x' else (2,r); b(f'Čoln {i+1}','boat',63,x-rx,x+rx,60,z-rz,z+rz)
b('Kamniti pomol','pier',64,-56,-48,40,916,960); b('Leseni pomol','pier',64,-37,-31,40,955,980)
UP=('leaves','log','fence','lantern','lamp','flower','tallgrass','plant','carpet','vine_pergola','amphora','dolium','crate','barrel','bench','bollard','brazier','net','fish','rope','marble_bust','wool','basket','cypress','coral','thatch','trapdoor','grass')
L=defaultdict(dict)
for (x,y,z),s in C.items():
    for q in B:
        if q[3]<=x<=q[4] and q[6]<=z<=q[7] and y>=q[5]:
            if q[1]=='boat' and s=='minecraft:water': continue
            L[q[0]][x,y,z]=s; break
    else:
        t=(math.floor((x+150)/14),math.floor((z-916)/14)); g=YS.get((x,z),int(H[z-Z0,x-X0]))
        L[('d' if s!=AIR and y>g and any(k in s for k in UP) else 't',)+t][x,y,z]=s
INFO={q[0]:q for q in B}
def lot(k):
    if k in INFO: return INFO[k][0],INFO[k][1],INFO[k][2]
    c=L[k]; ys=sorted(YS[x,z] for x,y,z in c if (x,z) in YS) or sorted(int(H[z-Z0,x-X0]) for x,y,z in c); f=ys[len(ys)//3]+1; f=max(f,63)
    wet=sum(1 for (x,y,z),s in c.items() if y<=62 and s!=AIR)>len(c)*.3
    return (('Obala' if wet else 'Ulica') if k[0]=='t' else 'Vrt in luči'),('quay' if wet else 'street') if k[0]=='t' else 'decor',f
def box(c): X=[p[0] for p in c]; Z=[p[2] for p in c]; return min(X),max(X),min(Z),max(Z)
def sek(a,b,m=0): return a[0]-m<=b[1] and b[0]-m<=a[1] and a[2]-m<=b[3] and b[2]-m<=a[3]
ORD=[]; tla=[k for k in L if k not in INFO and k[0]=='t']; dc=lambda k:(lambda b:math.hypot((b[0]+b[1])/2+60,(b[2]+b[3])/2-985))(box(L[k]))
stavbe=[q[0] for q in B if q[0] in L]; boats=[s for s in stavbe if INFO[s][1]=='boat']; stavbe=[s for s in stavbe if s not in boats]; stavbe=stavbe[:5]+sorted(stavbe[5:],key=dc)
for s in stavbe:
    for t in sorted(tla,key=dc):
        if t not in ORD and sek(box(L[t]),box(L[s])): ORD.append(t)
    ORD.append(s)
ORD+=sorted((t for t in tla if t not in ORD),key=dc)+boats+sorted((k for k in L if k not in INFO and k[0]=='d'),key=dc)
assert len(ORD)==len(L)==len(set(ORD)) and sum(map(len,L.values()))==len(C)
x0=min(p[0] for p in C); y0=min(p[1] for p in C); z0=min(p[2] for p in C)
ST=Counter(); pal=[];ix={};cells=bytearray();lots=[];m=0
from aibuild.volume import split_state
for k in ORD:
    ime,vrsta,tl=lot(k); a=m; ST[ime]+=1; ime+=f' {ST[ime]}' if k not in INFO else ''
    for (x,y,z),s in sorted(L[k].items(),key=lambda e:(e[0][1],e[0][2],e[0][0])):
        if s not in ix: ix[s]=len(pal); pal.append(s)
        cells+=struct.pack('>HBHh',x-x0,y-y0,z-z0,ix[s]); m+=1
    lots.append({'Name':ime,'Kind':vrsta,'From':a,'To':m,'Feet':int(tl),'Done':nbt.Byte(0)})
def pst(s):
    i=s.find('['); e={'Name':s if i<0 else s[:i]}
    if i>0: e['Properties']=dict(q.split('=') for q in s[i+1:-1].split(','))
    return e
R={'Id':0,'Dim':0,'Version':1,'Name':'Pristanišče pod gradom','State':'DRAFT','Service':nbt.Byte(0),'Town':nbt.Byte(0),'Drawn':nbt.Byte(1),'Lots':nbt.List(lots,nbt.COMPOUND),'Palette':nbt.List([pst(s) for s in pal],nbt.COMPOUND),'Base':nbt.IntArray([x0,y0,z0]),'Cells':cells,
   'Extra':nbt.List([{'At':nbt.IntArray([x-x0,y-y0,z-z0]),'Is':t} for (x,y,z),t in TE.items()],nbt.COMPOUND)}
nbt.dump(R,Path('pristanisce.plan')); print('delov',len(lots),'velikost',Path('pristanisce.plan').stat().st_size)
for l in lots: print(l['Name'],l['Kind'],l['Feet'],l['To']-l['From'],end=' | ')
