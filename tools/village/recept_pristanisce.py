# recept.py : naredi pristanisce.json (naselje M50) za <svet>/customnpcs/villages
import json,numpy as np
d=np.load('teren.npz');H=d['H'];F=d['F'];G=d['G'];X0,Z0=-160,910
h=lambda x,z:int(H[z-Z0,x-X0])+1
pal=[];
def P(n,m=0):
    k=f'{n} {m}'
    if k not in pal:pal.append(k)
    return pal.index(k)
class W:
    def __init__(s,n):s.n=n;s.c={};s.p=[]
    def b(s,x,y,z,n,m=0):
        k=f'{n} {m}'
        if k not in s.p:s.p.append(k)
        s.c[(x,y,z)]=s.p.index(k)
    def j(s,**k):return dict(name=s.n,palette=s.p,cells=[[i,x,y,z] for (x,y,z),i in s.c.items()],**k)
# --- Normanovo skladisce: odprto proti jugu, tla iz kamna
s=W("the General's storehouse");y=69
for x in range(-50,-43):
    for z in range(1002,1007):s.b(x,y-1,z,'cobblestone' if (x+z)%3 else 'gravel')
for x,z in((-50,1002),(-44,1002),(-50,1006),(-44,1006),(-47,1006)):
    for k in range(3):s.b(x,y+k,z,'log',1)
for k in range(3):
    for x in(-49,-48,-47,-46,-45):s.b(x,y+k,1002,'planks',1 if k<2 else 5)
    for z in(1003,1004):s.b(-50,y+k,z,'planks',1);s.b(-44,y+k,z,'planks',1)
for x in range(-51,-42):
    s.b(x,y+3,1001,'spruce_stairs',2);s.b(x,y+3,1007,'spruce_stairs',3)
    s.b(x,y+4,1002,'spruce_stairs',2);s.b(x,y+4,1006,'spruce_stairs',3)
    for z in(1003,1004,1005):s.b(x,y+4,z,'planks',1)
    for z in(1002,1006):
        if -50<=x<=-44:s.b(x,y+3,z,'planks',5)
for z in(1003,1004,1005):s.b(-50,y+3,z,'planks',5);s.b(-44,y+3,z,'planks',5)
s.b(-49,y+2,1003,'torch',3);s.b(-45,y+2,1003,'torch',3);s.b(-49,y+2,1007,'torch',3) if 0 else None
s.b(-51,y,1005,'hay_block');s.b(-51,y,1004,'log',1)
# --- ognjisce: pec iz opeke z dimnikom, miza
o=W('the bread oven')
for x in range(-41,-37):
    for z in range(1003,1007):o.b(x,y-1,z,'stonebrick' if (x*3+z)%4 else 'cobblestone')
for x in(-41,-40,-39):o.b(x,y,1003,'brick_block');o.b(x,y+1,1003,'brick_block')
o.b(-41,y,1004,'furnace',3);o.b(-40,y,1004,'furnace',3);o.b(-39,y,1004,'crafting_table')
for k in(2,3,4):o.b(-40,y+k,1003,'brick_block')
o.b(-40,y+5,1003,'cobblestone_wall');o.b(-41,y+2,1003,'stone_slab',4);o.b(-39,y+2,1003,'stone_slab',4)
o.b(-38,y,1003,'hay_block');o.b(-38,y,1006,'fence');o.b(-38,y+1,1006,'torch',5)
# --- njive z ograjo in prehodi
fields=[]
def field(x0,z0,x1,z1,y,water,crop='wheat'):
    bad=[(x,z,h(x,z)) for x in range(x0,x1+1) for z in range(z0,z1+1) if h(x,z)!=y or F[z-Z0,x-X0]]
    print('njiva',x0,z0,x1,z1,'slabih',bad[:8],len(bad));fields.append(dict(box=[x0,y,z0,x1,z1],crop=crop,water=water))
field(-51,1010,-42,1018,69,[[-48,1014],[-44,1014]])
field(-35,1005,-30,1011,68,[[-33,1008]])
field(-43,1020,-36,1026,68,[[-40,1023]],'wheat')
f=W('the fence of the fields')
def fence(x0,z0,x1,z1,gaps):
    for x in range(x0,x1+1):
        for z in range(z0,z1+1):
            if x in(x0,x1) or z in(z0,z1):
                if (x,z) in gaps or F[z-Z0,x-X0]:continue
                f.b(x,h(x,z),z,'spruce_fence')
fence(-52,1009,-41,1019,{(-47,1009),(-46,1009),(-41,1014),(-41,1015),(-47,1019),(-46,1019),(-52,1014),(-52,1015)})
for x,z in((-52,1009),(-41,1009),(-52,1019),(-41,1019)):f.b(x,h(x,z)+1,z,'torch',5)
# --- rudnik
def fits(cx,cz):
    q=[(x,z) for x in range(cx-10,cx+11) for z in range(cz-10,cz+11)]
    a=np.array([h(x,z) for x,z in q]);g=np.array([G[z-Z0,x-X0] in(1,2,3,12,13) and not F[z-Z0,x-X0] for x,z in q]);return a.max()-a.min(),g.all()
c=sorted((int(r),abs(x+47)+abs(z-1004),x,z) for x in range(-40,40,2) for z in range(1026,1070,2) for r,g in[fits(x,z)] if g and r<=5)
print('rudniki',c[:12]);mines=[]
for r,_,x,z in sorted(c,key=lambda t:t[0]*8+t[1]):
    if all(abs(x-a)+abs(z-b)>12 for a,b in mines):mines.append([x,z])
mines=mines[:5];print(mines);m=mines[0]
pit=[[m[0]-14,h(m[0]-14,m[1]-3),m[1]-3,'south'],[m[0]-14,h(m[0]-14,m[1]+1),m[1]+1,'south']]
R=dict(name='The harbour below the castle',dim=0,sole=True,crew='8521469a-eaf1-39ac-bab0-c96f84aaf40c',lord='jakakriletic',language='en',book='norman',
 hunger=True,bakes=True,hearth=[-41,69,1004],margin=1,land=[-62,1000,-20,1040],awake=[-150,900,40,1070],
 officers=[dict(id='norman',office='overseer',name='Norman',at=[-46,69,1008],range=14)],
 chests=[[x,69,1003,'south'] for x in(-47,-48,-46,-49,-45)]+pit+[[14,h(14,1062),1062,'north']],
 stock=['log 64','log 64 1','cobblestone 256','dirt 64','bread 64','bread 64','wheat_seeds 64','wheat_seeds 64','wheat_seeds 64','torch 64'],
 thralls=dict(count=24,at=[-30,68,1014],phrases='norman'),fields=fields,mines=mines,groves=[[25,1065],[-165,960],[30,1095]],
 works=[s.j(),o.j(also=True),f.j(also=True),dict(name='the harbour town',file='Pristanisce pod gradom.plan',at=[-64,69,975],also=True)],
 rounds=dict(overseer=[[-47,69,1005,'stores'],[-47,69,1008,'field'],[m[0]-9,h(m[0]-9,m[1]),m[1],'mine'],[-58,69,1001,'site'],[-38,64,985,'shore']]))
json.dump(R,open('pristanisce.json','w'),indent=None);print('skrinje',R['chests'],'ob',m)
