from svet import *; import iz_sveta as I
from aibuild import nbt; from collections import Counter
S='C:/Users/jakak/Desktop/customNPC_rework/.overnight/m46-streznik/svet'; ids={int(e['V']):str(e['K']) for e in nbt.load(S+'/level.dat')[1]['FML']['Registries']['minecraft:blocks']['ids']}
a=I.beri(S); n=np.load('novo.npz'); o=np.load('svet.npz')['a']; P=[str(p).split('[')[0] for p in n['pal']]; D=n['a']!=o
nm=np.vectorize(lambda i:ids.get(int(i)//16,'?')); w=nm(a); was=np.array(P,object)[o]
m=(w!=was)&~D
N=('stone','dirt','grass','sand','gravel','ore','log','leaves','air','tallgrass','flower','plant','vine','water','sandstone','clay','lava','snow','sapling','mushroom')
c=Counter(); ex={}
for y,z,x in np.argwhere(m):
    q=was[y,z,x].split(':')[1]
    if any(q==k or q.endswith('_'+k) or k in('leaves','flower','plant','ore','lava','water','log') and k in q for k in N): continue
    c[q,w[y,z,x]]+=1; ex.setdefault((q,w[y,z,x]),[]).append((int(x)+X0,int(y)+Y0,int(z)+Z0))
print('nenaravno zunaj mesteca spremenjeno:',sum(c.values())); [print(k,v,ex[k][:4]) for k,v in c.most_common(20)]
print('odri:',int(np.char.find(w.astype(str),'scaffold').__ge__(0).sum()), [k for k in ids.values() if 'scaffold' in k])
