from nacrt import *
cx,cz=-534,348;d=Draw();hh=lambda x,z:h(cx+x,cz+z)
for x in range(-11,12):
    for z in range(-9,10):
        if abs(x)==11 or abs(z)==9:
            if z==-9 and abs(x)<=1:continue
            y=hh(x,z);post=(abs(x)==11 and z%3==0) or (abs(z)==9 and (x+11)%4==0) or(z==-9 and abs(x)==2)
            d.put('stonebrick 0' if post else 'mossy_cobblestone' if R.random()<.3 else COB,cx+x,y,cz+z)
            d.put('cobblestone_wall 0' if post else 'stone_slab 3',cx+x,y+1,cz+z)
            if post and (x+z)%2==0:d.put('torch 5',cx+x,y+2,cz+z)
        elif abs(x)<=1:d.put('gravel',cx+x,hh(x,z)-1,cz+z)
# vhod: lok iz debel z zmajskima glavama
y=max(hh(-2,-9),hh(2,-9))
for s in(-2,2):d.box(LY,cx+s,hh(s,-9),cz-9,cx+s,y+3,cz-9)
d.box('log 5',cx-3,y+4,cz-9,cx+3,y+4,cz-9);d.put('dark_oak_stairs 1',cx-3,y+5,cz-9);d.put('dark_oak_stairs 0',cx+3,y+5,cz-9);d.put('spruce_fence',cx,y+3,cz-9)
# runski kamen in oltar na jugu
y=hh(0,7);d.box('stonebrick 0',cx-1,y,cz+7,cx+1,y,cz+7);d.box('stone 6',cx,y+1,cz+7,cx,y+3,cz+7);d.put('stone_slab 3',cx,y+4,cz+7)
for s in(-1,1):d.put('torch 5',cx+s,y+1,cz+7)
plots=[]
for z in(-4,0,4,7):
    for x in(-3,3,-6,6,-9,9):plots.append([cx+x,hh(x,z),cz+z,hh(x,z-1),hh(x,z-2)])
w=d.work('the graveyard');w['cells']=[[a,int(b),int(c),int(e)] for a,b,c,e in w['cells']]
T={n:c['title'] for n,c in plan['cast'].items()};fallen=[[n,T[n]] for n in json.load(open('padli.json'))]
json.dump(dict(work=w,yard=dict(work='the graveyard',at=[cx,hh(0,0),cz-1],plots=plots),fallen=fallen),open('pokop.json','w'));print(len(w['cells']),fallen,plots[:3])
