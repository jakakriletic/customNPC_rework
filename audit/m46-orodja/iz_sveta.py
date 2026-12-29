# iz_sveta.py <mapa sveta> <izhod.npz> : blokovno stanje obmocja iz datotek regij (id:meta), za slike in primerjavo s postavljenim mestecem
import sys,zlib,struct; from svet import *; from aibuild import nbt

def nib(b): q=np.frombuffer(bytes(b),np.uint8); return np.stack([q&15,q>>4],1).reshape(16,16,16)
def beri(S,box=(-268,51,858,1177)):
    F={}; a=np.zeros((70,320,320),np.int32)
    for cx in range(box[0]>>4,(box[1]>>4)+1):
        for cz in range(box[2]>>4,(box[3]>>4)+1):
            r=(cx>>5,cz>>5); f=F.setdefault(r,open(f'{S}/region/r.{r[0]}.{r[1]}.mca','rb').read()); o=struct.unpack('>I',f[4*((cx&31)+32*(cz&31)):][:4])[0]; p=(o>>8)*4096
            if not p: continue
            n,t=struct.unpack('>IB',f[p:p+5]); lv=nbt.loads(zlib.decompress(f[p+5:p+4+n]))[1]['Level']
            for s in lv['Sections']:
                Y=int(s['Y'])*16; b=np.frombuffer(bytes(s['Blocks']),np.uint8).reshape(16,16,16).astype(np.int32)
                if 'Add' in s: b=b|(nib(s['Add']).astype(np.int32)<<8)
                b=b*16+nib(s['Data'])
                for y in range(16):
                    q=Y+y-Y0
                    if not 0<=q<70: continue
                    x1,z1=cx*16-X0,cz*16-Z0; g0,g1=max(0,-x1),max(0,-z1); e0,e1=min(16,320-x1),min(16,320-z1)
                    a[q,z1+g1:z1+e1,x1+g0:x1+e0]=b[y][g1:e1,g0:e0]
    return a
W0=r'C:\Users\jakak\Desktop\Servers\novadvantura\world'
if __name__=='__main__':
    S,OUT=sys.argv[1:3]
    import pickle; ids={int(e['V']):str(e['K']) for e in nbt.load(S+'/level.dat')[1]['FML']['Registries']['minecraft:blocks']['ids']}
    a=beri(S)
    # imena s stanji: slovar id:meta -> ime iz zivega sveta, kjer mestece stoji (novo.npz), drugo po imenu
    L=beri(W0); n=np.load('novo.npz'); P=[str(p) for p in n['pal']]; from collections import Counter,defaultdict
    li={int(e['V']):str(e['K']) for e in nbt.load(W0+'/level.dat')[1]['FML']['Registries']['minecraft:blocks']['ids']}
    k=L.ravel().astype(np.int64)*4096+n['a'].ravel(); u,c=np.unique(k,return_counts=True); M=defaultdict(Counter)
    for v,m in zip(u,c):
        i,p=int(v//4096),P[int(v%4096)]
        if li.get(i//16,'').split('[')[0]==p.split('[')[0]: M[(li[i//16],i%16)][p]+=int(m)
    pal=[AIR]; ix={AIR:0}; o=np.zeros((70,320,320),np.uint16)
    for v in np.unique(a):
        nm=ids.get(int(v)//16,AIR); s=M[(nm,int(v)%16)].most_common(1)[0][0] if (nm,int(v)%16) in M else nm
        if s not in ix: ix[s]=len(pal); pal.append(s)
        o[a==v]=ix[s]
    np.savez_compressed(OUT,a=o,pal=np.array(pal)); D=n['a']!=np.load('svet.npz')['a']; print('postavljeno kot v zivem svetu:',int((a==L)[D].sum()),'od',int(D.sum()))
