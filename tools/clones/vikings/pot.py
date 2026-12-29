from lib import *
import heapq,json,sys
SOFT=('air','stone_pressure_plate','wooden_pressure_plate','light_weighted_pressure_plate','heavy_weighted_pressure_plate','tallgrass','double_plant','torch','snow_layer','carpet','red_flower','yellow_flower','deadbush','vine')
def kind(x,y,z):
    b,d=blk(x,y,z); n=ids.get(b,'?').split(':')[1]
    if b==0: return 'o'
    if n=='snow_layer': return 'o' if (d&7)<2 else 'h' if (d&7)<5 else 'f'
    if n in SOFT: return 'o'
    if n.endswith('door') and 'trap' not in n: return 'x' if 'iron' in n else 'd'
    if 'fence_gate' in n: return 'g'
    if 'water' in n: return 'w'
    if 'lava' in n or n=='fire' or 'fire_pit' in n: return 'x'
    if 'slab' in n and 'double' not in n: return 'f' if d&8 else 'h'
    if 'stairs' in n: return 'f'
    if any(k in n for k in('fence','wall','bench','table','bed','chest','ladder','leaves','pane','skull','pot','sign','anvil','banner','spawner','cactus')) or n=='bed': 
        return 'l' if 'leaves' in n else 'x' if not 'ladder' in n else 'x'
    return 'f'
from functools import lru_cache
AREA = [-564, 184, -434, 324]  # how far the ways are looked for
@lru_cache(None)
def stand(x,y,z,gates=False):
    ok='od'+('g' if gates else '')
    a,b,c=kind(x,y,z),kind(x,y+1,z),kind(x,y-1,z)
    if a in ok+'h' and b in ok and c in 'f' : return True
    if a=='h' and b in ok: return True
    return a in ok and b in ok and c=='h' and False
def nb(p,gates):
    x,y,z=p
    for dx,dz in((1,0),(-1,0),(0,1),(0,-1)):
        for dy in(0,1,-1,-2):
            q=(x+dx,y+dy,z+dz)
            if stand(*q,gates):
                if dy==1 and kind(x,y+2,z) not in 'od': break
                if dy<0 and any(kind(x+dx,k,z+dz) not in 'od' for k in range(y+dy,y+2)): break
                yield q,1+abs(dy)*.6+(.0)
                break
    for dx in(1,-1):
        for dz in(1,-1):
            if stand(x+dx,y,z+dz,gates) and stand(x+dx,y,z,gates) and stand(x,y,z+dz,gates) and all(kind(a,y,b) !='d' for a,b in((x,z),(x+dx,z+dz),(x+dx,z),(x,z+dz))): yield (x+dx,y,z+dz),1.42
def near(p,r=2):
    best=None
    for x in range(p[0]-r,p[0]+r+1):
        for z in range(p[2]-r,p[2]+r+1):
            for y in range(p[1]-2,p[1]+3):
                if stand(x,y,z):
                    d=abs(x-p[0])+abs(z-p[2])+abs(y-p[1])*1.5
                    if best is None or d<best[0]: best=(d,(x,y,z))
    return best and best[1]
def wall(p):  # radi stopajo stran od zidov
    x,y,z=p; return sum(kind(x+a,y,z+b) in 'fxg' for a,b in((1,0),(-1,0),(0,1),(0,-1)))
def tree(src,gates=False,lim=260):
    D={src:0};P={};h=[(0,src)]
    while h:
        d,p=heapq.heappop(h)
        if d>D[p]: continue
        for q,c in nb(p,gates):
            if not(AREA[0]<q[0]<AREA[2] and AREA[1]<q[2]<AREA[3]): continue
            e=d+c+wall(q)*.4
            if e<D.get(q,1e9) and e<lim*1.6: D[q]=e;P[q]=p;heapq.heappush(h,(e,q))
    return D,P
