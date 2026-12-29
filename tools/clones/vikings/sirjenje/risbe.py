# risbe.py : stavbe siritve Skarnvika; krajevne koordinate, vrata na vzhod, potem zasuk
import random
PL,DK,COB="planks 1","planks 5","cobblestone 0"
LY="log 1"
STAIR={0:2,2:1,1:3,3:0};TOR={1:3,3:2,2:4,4:1};LAD={2:5,5:3,3:4,4:2}
def rotb(b):
    n,m=b.split();m=int(m)
    if n.endswith('stairs'):m=STAIR[m&3]|m&4
    elif n=='torch':m=TOR.get(m,m)
    elif n in('ladder','furnace','chest','lit_furnace','wall_banner'):m=LAD.get(m,m)
    elif n in('log','log2'):m=(m&3)|{0:0,4:8,8:4,12:12}[m&12]
    elif n=='bed':m=(m&12)|(m+1&3)
    elif n.endswith('door') and m<8:m=(m&12)|(m+1&3)
    elif n=='hay_block':m={0:0,4:8,8:4}[m]
    return f'{n} {m}'
class Draw:
    def __init__(s):s.c={}
    def put(s,b,x,y,z):s.c[(x,y,z)]=b if ' ' in b else b+' 0'
    def box(s,b,x0,y0,z0,x1,y1,z1):
        for y in range(min(y0,y1),max(y0,y1)+1):
            for x in range(min(x0,x1),max(x0,x1)+1):
                for z in range(min(z0,z1),max(z0,z1)+1):s.put(b,x,y,z)
    def rm(s,x,y,z):s.c.pop((x,y,z),None)
    def turn(s,k):
        for _ in range(k%4):s.c={(-z,y,x):rotb(b) for (x,y,z),b in s.c.items()}
        return s
    def at(s,x,y,z):
        s.c={(a+x,b+y,c+z):v for (a,b,c),v in s.c.items()};return s
    def add(s,o):s.c.update(o.c);return s
    def work(s,name):
        pal=sorted(set(s.c.values()))
        return {"name":name,"palette":pal,"cells":[[pal.index(b),*k] for k,b in sorted(s.c.items(),key=lambda q:(q[0][1],q[0][0],q[0][2]))]}
def hall(L,D,wall=PL,roof='dark_oak',base=COB,ridge=DK,fit='home',seed=0):
    """L po x, D (liho) po z, sredisce 0,0; vrata v vzhodnem zatrepu; y=0 je hoja"""
    d=Draw();x0=-(L//2);x1=x0+L-1;h=(D-1)//2;z0,z1=-h,h;r=random.Random(seed)
    d.box(COB,x0,-1,z0,x1,-1,z1);d.box(DK if wall==PL else PL,x0+1,-1,z0+1,x1-1,-1,z1-1)
    for z in(z0,z1):
        d.box(base,x0,0,z,x1,0,z);d.box(wall,x0,1,z,x1,2,z)
        for x in list(range(x0,x1,4))+[x1]:d.box(LY,x,0,z,x,2,z)
        for x in range(x0+2,x1-1,4):d.put('spruce_fence',x,1,z)
        d.box('log 5',x0,3,z,x1,3,z)
    for x in(x0,x1):
        d.box(base,x,0,z0+1,x,0,z1-1);d.box(wall,x,1,z0+1,x,3,z1-1)
        for i in range(1,h):d.box(wall,x,3+i,z0+i,x,3+i,z1-i)
        for z in(-2,2):d.box(LY,x,0,z,x,3,z)
        d.put('spruce_fence',x,4,0)
    R=roof+'_stairs '
    for x in range(x0-1,x1+2):
        for i in range(h+1):d.put(R+'2',x,2+i,z0-1+i);d.put(R+'3',x,2+i,z1+1-i)
        d.put(ridge,x,3+h,0);d.put('wooden_slab '+ridge.split()[1],x,4+h,0)
    F=('dark_oak' if roof=='spruce' else 'spruce')+'_fence'
    for x in(x0-1,x1+1):
        for z in(-1,1):d.put(F,x,4+h,z);d.put(F,x,5+h,z)
    d.put('spruce_door 2',x1,0,0);d.put('spruce_door 8',x1,1,0)
    d.put('torch 1',x1+1,1,-1);d.put('torch 1',x1+1,1,1)
    for x in(x0+2,x1-2):d.put('torch 3',x,2,z0+1);d.put('torch 4',x,2,z1-1)
    if fit=='home':
        # ognjisce na zahodu, postelji, miza, klop, skrinja
        d.box(COB,x0+1,0,0,x0+1,h+4,0);d.put('furnace 5',x0+2,0,0) if h>3 else None
        d.put('bed 2',x0+3,0,z0+2);d.put('bed 10',x0+3,0,z0+1);d.put('bed 0',x0+3,0,z1-2);d.put('bed 8',x0+3,0,z1-1)
        d.put('crafting_table',x0+1,0,z1-1);d.put('bookshelf',x0+1,0,z0+1);d.put('chest 3',x0+4,0,z0+1)
        d.put('spruce_fence',x1-2,0,z1-1);d.put('wooden_pressure_plate',x1-2,1,z1-1);d.put('spruce_stairs 1',x1-3,0,z1-1)
        d.put('flower_pot',x1-1,0,z0+1) if r.random()<.5 else d.put('hay_block',x1-1,0,z0+1)
    else:
        m=0;d.put('furnace 4',m-1,0,0);d.put('furnace 5',m+1,0,0);d.box(COB,m,0,0,m,h+5,0)
        for x in list(range(x0+1,m,2))+list(range(m+2,x1-1,2)):
            d.put('bed 2',x,0,z0+2);d.put('bed 10',x,0,z0+1);d.put('bed 0',x,0,z1-2);d.put('bed 8',x,0,z1-1)
    return d
def tower(H=9):
    """5x5, vrata na vzhod, lestev, ploscad, streha"""
    d=Draw();a,b=-2,2
    d.box(COB,a,-3,a,b,-1,b)
    for y in range(H):
        for x in range(a,b+1):
            for z in range(a,b+1):
                e=(abs(x)==2)+(abs(z)==2)
                if e==2:d.put(LY,x,y,z)
                elif e==1:d.put(COB if y<4 else PL,x,y,z)
    for x,z in((a,0),(0,a),(0,b)):d.put('spruce_fence',x,H-4,z)
    d.box(PL,-3,H,-3,3,H,3)
    for x in range(-3,4):
        for z in range(-3,4):
            if 3 in(abs(x),abs(z)):d.put('spruce_fence',x,H+1,z)
            if abs(x)==3 and abs(z)==3:d.box(LY,x,H+1,z,x,H+3,z)
    for i in range(4):
        for x in range(-4,5):d.put('dark_oak_stairs 2',x,H+3+i,-4+i);d.put('dark_oak_stairs 3',x,H+3+i,4-i)
    d.box(DK,-4,H+7,0,4,H+7,0)
    d.box('ladder 5',a+1,0,0,a+1,H,0)
    d.put('spruce_door 2',b,0,0);d.put('spruce_door 8',b,1,0)
    d.put('torch 2',b-1,2,1);d.put('torch 2',b-1,H-2,0);d.put('torch 5',1,H+1,1);d.put('torch 1',b+1,2,0)
    return d
def gate():
    """prehod po x (5 sirok po z), dva stolpica, hodnik cez; y=0 hoja"""
    d=Draw()
    for s in(-1,1):
        for x in range(-2,3):
            for zz in range(3,7):
                z=s*zz;e=(abs(x)==2)+(zz in(3,6))
                d.put(COB,x,-1,z)
                for y in range(0,8):
                    if e==2:d.put(LY,x,y,z)
                    elif e==1:d.put(COB if y<3 else PL,x,y,z)
        d.box(PL,-2,8,s*3,2,8,s*6)
        for x in range(-2,3):
            for zz in(3,6):
                if abs(x)==2 or zz==6:d.put('spruce_fence',x,9,s*zz)
        for x in(-2,2):
            for zz in(4,5):d.put('spruce_fence',x,9,s*zz)
        for i in range(3):
            for zz in range(2,8):
                d.put('dark_oak_stairs 0',-3+i,11+i,s*zz);d.put('dark_oak_stairs 1',3-i,11+i,s*zz)
        d.box(DK,0,14,s*2,0,14,s*7)
        for x in(-2,2):
            for zz in(3,6):d.box(LY,x,9,s*zz,x,11,s*zz)
        d.put('torch 1',3,3,s*4);d.put('torch 2',-3,3,s*4)
        d.put('wool 14',3,6,s*4);d.put('wool 14',3,5,s*4);d.put('wool 0',3,6,s*5);d.put('wool 0',3,5,s*5)
    d.box('gravel 0',-3,-1,-2,3,-1,2)
    d.box('log 9',-2,5,-2,-2,5,2);d.box('log 9',2,5,-2,2,5,2);d.box(PL,-1,5,-2,1,5,2)
    for x in(-2,2):d.box('spruce_fence',x,6,-2,x,6,2)
    d.put('spruce_fence',2,4,-2);d.put('spruce_fence',2,4,2)
    return d
def tent(c1,c2,L=6):
    """sotor A, odprt na vzhod"""
    d=Draw()
    for x in range(L):
        for i in range(3):
            c=c1 if x%2==0 else c2
            d.put(c,x,i,-3+i);d.put(c,x,i,3-i)
            if i<2:d.put(c,x,i+1,-3+i) if 0 else None
        d.put('log 5',x,3,0)
    for i in range(3):d.box(c1,0,i,-2+i,0,i,2-i)
    d.put('log 5',L,3,0);d.put('spruce_fence',L-1,4,0)
    d.put('bed 1',2,0,-1);d.put('bed 9',1,0,-1);d.put('bed 1',2,0,1);d.put('bed 9',1,0,1)
    d.put('torch 1',1,1,0)
    return d
def stones():
    d=Draw()
    import math
    d.box('stone 5',-1,-1,-1,1,-1,1);d.box('stone 5',0,0,0,0,3,0);d.put('stone_slab 3',0,4,0)
    for k in range(8):
        x,z=round(5*math.cos(k*math.pi/4)),round(5*math.sin(k*math.pi/4))
        d.box('mossy_cobblestone' if k%2 else 'stone 5',x,0,z,x,1+k%3,z)
    for x,z in((1,0),(-1,0),(0,1),(0,-1)):d.put({(1,0):'torch 1',(-1,0):'torch 2',(0,1):'torch 3',(0,-1):'torch 4'}[(x,z)],x,2,z)
    return d
