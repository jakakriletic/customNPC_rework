"""mreza.py: poti prebivalcev kot eno drevo (vas, cesta, tabora) -> mreza.json"""
import json,sys,types,pickle,numpy as np,math
from scipy import ndimage as nd
from zemlja import A,M,X0,Z0,X1,Z1,Y0,H
k=json.load(open('kald.json'));ids=pickle.load(open('../tabor/vas.pkl','rb'))[0];ids=dict(ids);ids[0]='minecraft:air';nm={};O={}
for x,y,z,b in k['B']:
    n,m=b.split();n=n if ':' in n else 'minecraft:'+n
    if n=='minecraft:air':O[(x,y,z)]=(0,0);continue
    if n not in nm:nm[n]=100000+len(nm);ids[nm[n]]=n
    O[(x,y,z)]=(nm[n],int(m))
def blk(x,y,z):
    q=O.get((x,y,z))
    if q:return q
    if not(X0<=x<=X1 and Z0<=z<=Z1 and Y0<=y<Y0+85):return 0,0
    return int(A[y-Y0,z-Z0,x-X0]),int(M[y-Y0,z-Z0,x-X0])
lib=types.ModuleType('lib');lib.blk=blk;lib.ids=ids;sys.modules['lib']=lib;sys.path.insert(0,'../vik-gradnja/tools/clones/vikings')
import pot
mask=np.zeros(H.shape,bool)
for x,y,z in k['line']:mask[z-Z0,x-X0]=1
mask=nd.binary_dilation(mask,iterations=16)
mask[-270-Z0:-62-Z0,-1075-X0:-908-X0]=1;mask[236-Z0:264-Z0,-575-X0:-515-X0]=1
for p in k['places']:
    if p.startswith('k_halt'):x,y,z=k['places'][p]['s'][0];mask[z-22-Z0:z+22-Z0,x-22-X0:x+22-X0]=1
st=pot.stand;pot.stand=lambda x,y,z,g=False:bool(X0<x<X1 and Z0<z<Z1 and mask[z-Z0,x-X0]) and st(x,y,z,g)
pot.AREA=[X0,Z0,X1,Z1]
P=k['places'];P['k_end']=dict(s=[[-527,69,251],[-526,69,252],[-528,69,250]])
bad=[];
for n,p in P.items():
    l=[]
    for q in p['s']:
        g=pot.near(q,3)
        if g and g not in l:l.append(g)
    if not l:bad.append(('ni tal',n,p['s'][0]))
    p['s']=l
D,T=pot.tree(P['k_square']['s'][0],lim=1200)
keep={};par={}
for n,p in P.items():
    ok=[tuple(q) for q in p['s'] if tuple(q) in D]
    if not ok:bad.append(('ni poti',n,p['s'][:1]));continue
    p['s']=ok;e=ok[0];keep[e]=n
    while e in T and e not in par:par[e]=T[e];e=T[e]
root=P['k_square']['s'][0];kids={}
for c,q in par.items():kids.setdefault(q,[]).append(c)
dr=lambda q:pot.kind(*q)=='d'
nodes=[];idx={}
def add(q,p,d):idx[q]=len(nodes);nodes.append([*q,p,1] if d else [*q,p]);return idx[q]
stack=[(root,-1,0)];
while stack:
    q,p,d=stack.pop();ks=kids.get(q,[]);door=dr(q) or any(dr(c) for c in ks) or(q in par and dr(par[q]))
    if q==root or q in keep or len(ks)!=1 or door or d>=6:p=add(q,p,door);d=0
    for c in ks:stack.append((c,p,d+1))
for n,p in P.items():
    if p['s'] and tuple(p['s'][0]) in idx:p['n']=idx[tuple(p['s'][0])]
    p['s']=[list(q) for q in p['s']]
beds=[]
for x,y,z,d,n in k['beds']:
    c=[(x+a,y,z+b) for a in(-1,0,1) for b in(-1,0,1)];c=[q for q in c if q in D]
    if c and P[n]['s']:g=min(c,key=lambda q:D[q]);beds.append([x,y,z,d,*g,n])
    else:bad.append(('postelja',n,(x,y,z)))
seats=[s for s in k['seats']];
for s in seats:
    if tuple(s[4:7]) not in D:bad.append(('sedez',s))
print(len(D),'celic',len(nodes),'vozlisc',len(beds),'postelj, slabo:',len(bad),bad[:14]);print('pot do Skarnvika',round(D.get(tuple(P['k_end']['s'][0]),0)))
json.dump(dict(nodes=nodes,places=P,beds=beds,seats=seats),open('mreza.json','w'))
if len(sys.argv)>1:
    for nm,x,y,z,t in k['houses']:
        if ('ni poti','k_'+nm) in [b[:2] for b in bad]:
            dx,dz=[(1,0),(0,1),(-1,0),(0,-1)][t];print(nm,x,y,z,'zasuk',t)
            for q in range(1,11):print('  ',q,[pot.kind(x+dx*q,y+j,z+dz*q) for j in range(-3,4)],O.get((x+dx*q,y,z+dz*q)) and ids[O[(x+dx*q,y,z+dz*q)][0]],[ (x+dx*q,y+j,z+dz*q) in D for j in range(-2,3)].count(True))
