# podrto.py : celice mesteca v zivem svetu proti stanju pred njim (varnostna-kopija regij)
from svet import *; import iz_sveta as I, os, shutil
from aibuild import nbt; from collections import Counter
K='izvor-svet'; os.makedirs(K+'/region',exist_ok=True)
for f in('r.-1.1.mca','r.-1.2.mca','r.0.1.mca','r.0.2.mca'): shutil.copy('varnostna-kopija/'+f,K+'/region/'+f)
W=I.W0; ids={int(e['V']):str(e['K']) for e in nbt.load(W+'/level.dat')[1]['FML']['Registries']['minecraft:blocks']['ids']}
b=(-150,21,916,1035); a=I.beri(W,b); o=I.beri(K,b); n=np.load('novo.npz'); D=n['a']!=np.load('svet.npz')['a']
m=(a!=o)&D; print('celic mesteca',int(D.sum()),'drugace kot prej',int(m.sum()))
c=Counter(((ids[o[t]//16],int(o[t])%16),(ids[a[t]//16],int(a[t])%16)) for t in map(tuple,np.argwhere(m))); [print(k,v) for k,v in c.most_common(12)]
print('se stojece mestne kocke:',int(sum(1 for t in map(tuple,np.argwhere(D)) if ids[a[t]//16].startswith('davincis') and a[t]!=o[t])))
# NPC-ji: kdo stoji v trdnem ali visi v zraku
import struct,zlib; solid=lambda x,y,z:(lambda s:s not in('minecraft:air','minecraft:tallgrass','minecraft:water','minecraft:flowing_water','minecraft:torch','minecraft:grass_path','minecraft:red_flower','minecraft:yellow_flower','minecraft:wheat','minecraft:carpet') and 'door' not in s)(ids[a[y-Y0,z-Z0,x-X0]//16]) if -150<=x<=21 and 916<=z<=1035 and Y0<=y<Y0+70 else None
import math
for cx in range(-10,2):
    for cz in range(57,65):
        f=open(f'{W}/region/r.{cx>>5}.{cz>>5}.mca','rb').read(); q=struct.unpack('>I',f[4*((cx&31)+32*(cz&31)):][:4])[0]; p=(q>>8)*4096; k,t=struct.unpack('>IB',f[p:p+5])
        for e in nbt.loads(zlib.decompress(f[p+5:p+4+k]))[1]['Level']['Entities']:
            if 'npc' not in str(e['id']).lower() and 'slave' not in str(e['id']).lower(): continue
            x,y,z=[float(v) for v in e['Pos']]; X,Yy,Z=math.floor(x),math.floor(y+.01),math.floor(z); h=solid(X,Yy+1,Z); g=[solid(X,Yy-i,Z) for i in(0,1,2,3)]
            print(e.get('Name') or e.get('CustomName') or e['id'],round(x),round(y,1),round(z),'ZAKOPAN' if h else '', 'V ZRAKU' if h is not None and not any(g) else '')
