# shematika.py : izreze obmocje iz sveta (samo branje datotek) in zapise .schematic s pravimi stevilkami blokov (WorldEdit, suznji)
import sys,zlib,struct,json; sys.path.insert(0,r'C:\Users\jakak\Desktop\schematics_mod\engine')
import numpy as np
from aibuild import nbt
S=r'C:\Users\jakak\Desktop\Servers\novadvantura\world'
x0,x1,y0,y1,z0,z1=-150,21,46,110,916,1035; W,H,L=x1-x0+1,y1-y0+1,z1-z0+1
B=np.zeros((H,L,W),np.uint16); D=np.zeros((H,L,W),np.uint8); T=[]; F={}
def nib(b): a=np.frombuffer(bytes(b),np.uint8); return np.stack([a&15,a>>4],1).reshape(16,16,16)
for cx in range(x0>>4,(x1>>4)+1):
    for cz in range(z0>>4,(z1>>4)+1):
        r=(cx>>5,cz>>5); f=F.setdefault(r,open(f'{S}/region/r.{r[0]}.{r[1]}.mca','rb').read()); o=struct.unpack('>I',f[4*((cx&31)+32*(cz&31)):][:4])[0]; p=(o>>8)*4096; n,t=struct.unpack('>IB',f[p:p+5])
        lv=nbt.loads(zlib.decompress(f[p+5:p+4+n]))[1]['Level']
        for s in lv['Sections']:
            Y=int(s['Y'])*16; b=np.frombuffer(bytes(s['Blocks']),np.uint8).reshape(16,16,16).astype(np.uint16)
            if 'Add' in s: b=b|(nib(s['Add']).astype(np.uint16)<<8)
            d=nib(s['Data'])
            for y in range(16):
                if not y0<=Y+y<=y1: continue
                xs=max(x0,cx*16),min(x1,cx*16+15); zs=max(z0,cz*16),min(z1,cz*16+15); g=(slice(zs[0]-cz*16,zs[1]-cz*16+1),slice(xs[0]-cx*16,xs[1]-cx*16+1)); q=(Y+y-y0,slice(zs[0]-z0,zs[1]-z0+1),slice(xs[0]-x0,xs[1]-x0+1))
                B[q]=b[y][g]; D[q]=d[y][g]
        for t in lv['TileEntities']:
            if x0<=t['x']<=x1 and y0<=t['y']<=y1 and z0<=t['z']<=z1 and t['id'] in('minecraft:bed','minecraft:flower_pot','minecraft:banner','minecraft:skull'): T.append({**t,'x':t['x']-x0,'y':t['y']-y0,'z':t['z']-z0})
ids={int(e['V']):str(e['K']) for e in nbt.load(S+'/level.dat')[1]['FML']['Registries']['minecraft:blocks']['ids']}
# samo mestece: celice, ki jih je spremenilo; naravna tla ostanejo zunaj (zrak)
sys.path.insert(0,'.')
from svet import X0,Y0,Z0
n=np.load('novo.npz'); P=[str(p) for p in n['pal']]; s_=(slice(y0-Y0,y1-Y0+1),slice(z0-Z0,z1-Z0+1),slice(x0-X0,x1-X0+1)); A=n['a'][s_]; M=A!=np.load('svet.npz')['a'][s_]
B0=B.copy(); B=np.where(M,B,0).astype(np.uint16); D=np.where(M,D,0).astype(np.uint8); T=[t for t in T if M[t['y'],t['z'],t['x']]]
u=np.unique(B); print('celic',int((B>0).sum()),len(u),[ids[i] for i in u if 'travertine' in ids[i]],'najvisji id',u.max(),'postelj',len(T))
f=B.ravel(); a=((f>>8)&15).astype(np.uint8); a=np.append(a,0) if len(a)%2 else a
sm=nbt.dumps  # noqa
R={'Width':nbt.Short(W),'Height':nbt.Short(H),'Length':nbt.Short(L),'Materials':'Alpha','Blocks':bytearray((f&255).astype(np.uint8).tobytes()),'Data':bytearray(D.ravel().tobytes()),'AddBlocks':bytearray((a[0::2]|(a[1::2]<<4)).tobytes()),
   'TileEntities':nbt.List(T,nbt.COMPOUND),'Entities':nbt.List([],nbt.COMPOUND),'SchematicaMapping':{ids[i]:nbt.Short(int(i)) for i in u},'WEOriginX':x0,'WEOriginY':y0,'WEOriginZ':z0,'WEOffsetX':0,'WEOffsetY':0,'WEOffsetZ':0}
nbt.dump(R,'pristanisce.schematic',name='Schematic')
bad=[(P[A[tuple(c)]].split('[')[0],ids[B[tuple(c)]]) for c in np.argwhere(M) if P[A[tuple(c)]].split('[')[0]!=ids[B[tuple(c)]]]
from collections import Counter
print('po imenu drugace kot nacrt:',len(bad),Counter(bad).most_common(6),W,H,L)
