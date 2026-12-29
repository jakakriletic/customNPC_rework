"""dolga.py: vikinska dolga hisa: ladijski tloris, nizka strma streha, dvignjen gredelj z zmajskima glavama, odprto ognjisce. Vrata na vzhod, y=0 hoja."""
import random
from risbe import Draw,COB
def longhouse(L,D,style='oak',fit='home',bow=True,seed=0,rich=True):
    """style: oak=skodle s svetlim robom, dark=temne skodle, turf=rusa, hay=slama"""
    d=Draw();r=random.Random(seed);X=L//2;H=(D-1)//2;PL='planks 1' if style!='oak' else 'planks 1';DK='planks 5';LG='log 1'
    end=lambda x:bow and abs(x)>=X-(1 if L<13 else 2)
    hw=lambda x:H-1 if end(x) else H
    top=H+2                       # vrh slemena
    verge={'oak':'oak_stairs ','dark':'spruce_stairs ','turf':'spruce_stairs ','hay':'dark_oak_stairs '}[style];roof={'oak':'spruce_stairs ','dark':'dark_oak_stairs '}.get(style)
    foot=lambda:'mossy_cobblestone 0' if r.random()<(.25 if rich else .5) else COB
    # tla in stene
    for x in range(-X,X+1):
        w=hw(x);g=abs(x)==X;turn=bow and end(x)!=end(x-(1 if x>0 else -1))
        for z in range(-w,w+1):d.put(COB if abs(z)==w or g else (DK if (x%3==0) else PL),x,-1,z)
        for z in range(-w,w+1):
            ceil=top-abs(z)       # tu lezi streha
            if g or abs(z)==w or (turn and abs(z)>=w):
                for y in range(0,ceil):
                    post=(abs(z)==w and (g or x%3==0)) or (g and abs(z)==1 and y<3)
                    d.put(LG if post else foot() if y==0 and not g else ('log 9' if g and y==2 and abs(z)>1 else LG if (rich and g and (z%2==0)) else PL),x,y,z)
            else:
                for y in range(0,ceil):d.put('air',x,y,z)
        if turn:
            for z in(-H,H):pass
    # stopnica med sirokim in ozkim delom
    if bow:
        for s in(-1,1):
            x=next(x for x in range(0,X+1) if end(x))*s;xi=x-s
            for z in(-H,H):
                for y in range(0,top-H):d.put(LG,xi,y,z)
    # streha
    for x in range(-X-1,X+2):
        over=abs(x)>X;w=(H-1 if bow else H) if over else hw(x);lift=1 if over else 0
        for k in range(1,w+2):
            y=top-k+lift
            for s,m in((-1,2),(1,3)):
                z=s*k
                if over:d.put(verge+str(m),x,y,z);d.put(DK if k<=w else 'air',x,y-1,z) if k<=w else None
                elif roof:d.put((verge if r.random()<.05 else roof)+str(m),x,y,z)
                elif k==w+1:d.put(verge+str(m),x,y,z)
                elif style=='turf':d.put('grass 0' if r.random()<.86 else 'dirt 1',x,y,z)
                else:d.put('hay_block 4',x,y,z)
        d.put(DK,x,top+lift,0)
        if over:d.put(DK,x,top,0)
        elif not(abs(x)<=1 and fit!='x'):d.put('wooden_slab 5' if roof else 'wooden_slab 1',x,top+1,0)
    # zmajski glavi
    if not rich:
        for s in(-1,1):
            for z in(-1,1):d.put('spruce_fence',s*(X+1),top+1,z)
            d.put('spruce_fence',s*(X+1),top+2,0)
    for s in((-1,1) if rich else ()):
        x=s*(X+2);d.put('dark_oak_stairs '+('5' if s>0 else '4'),x,top+1,0);d.put(LG,x,top+2,0);d.put('dark_oak_stairs '+('1' if s>0 else '0'),x,top+3,0)
        if rich:d.put('spruce_fence',s*(X+1),top+2,0)
    # odprtina za dim z malo streho
    d.put('air',0,top,0)
    for x in(-1,1):d.put('spruce_fence',x,top+1,0)
    for x in(-1,0,1):d.put('wooden_slab 5',x,top+2,0)
    # stebrici pod kapom
    for x in range(-X+2,X-1,3):
        for z in(-H-1,H+1):
            if not end(x):
                for y in range(0,top-H-1):d.put('spruce_fence',x,y,z)
    # vrata z rezbarijo
    for y in range(3):
        for z in(-1,1):d.put(LG,X,y,z)
    d.put('log 5' if 0 else 'spruce_stairs 5',X+1,2,0) if rich else None
    d.put('log 9',X,2,0);d.put('spruce_door 2',X,0,0);d.put('spruce_door 8',X,1,0);d.put('torch 1',X+1,1,1);d.put('torch 1',X+1,1,-1) if rich else None
    # znotraj
    b=H-1;ib=H-2 if bow else H-1
    d.put('torch 1',-X+1,2,0);d.put('torch 2',X-1,3 if top>4 else 2,0) if H>2 else None
    if L>=9 and fit!='store':d.put('customnpcs:slave_campfire',0,0,0)
    elif L<9:d.put('furnace 5',-X+1,0,0)
    if fit=='home':
        if H>2:
            for s in(-1,1):
                d.put('bed 1',-1,0,s*b);d.put('bed 9',-2 if not bow or not end(-2) else -2,0,s*b)
            d.put('crafting_table',1,0,b);d.put('chest 3',1,0,-b);d.put('hay_block',2,0,b) if not end(2) else None;d.put('bookshelf',-X+1,0,ib)
        else:
            for s in(-1,1):d.put('bed 1',0 if L<9 else -1,0,s*b);d.put('bed 9',-1 if L<9 else -2,0,s*b)
            if L>=9:d.put('hay_block',2,0,b);d.put('crafting_table',2,0,-b)
    elif fit=='bunk':
        m=X-(1 if L<13 else 2)-1
        for x in range(-m,m+1,2):
            if x==0:continue
            for s,f,h2 in((-1,2,10),(1,0,8)):d.put('bed %d'%f,x,0,s*(b-1));d.put('bed %d'%h2,x,0,s*b)
    return d
if __name__=='__main__':
    from PIL import Image,ImageDraw
    C={'log':(74,52,33),'planks 1':(125,90,55),'planks 5':(70,46,28),'planks 0':(170,135,85),'spruce_stairs':(118,84,52),'dark_oak_stairs':(66,44,27),'oak_stairs':(172,138,88),'grass':(95,150,70),'hay_block':(205,175,60),'cobblestone':(125,125,125),'mossy_cobblestone':(105,125,100),'spruce_fence':(100,72,45),'torch':(255,220,90),'wooden_slab':(80,55,35),'spruce_door':(150,110,65),'dirt':(110,78,50)}
    def iso(d,s=13):
        q=[(x,y,z) for (x,y,z),b in d.c.items() if b!='air 0'];xs,ys,zs=zip(*q);im=Image.new('RGB',(560,470),(175,205,235));g=ImageDraw.Draw(im);ox=280;oy=250
        for x,y,z in sorted(q,key=lambda k:(k[1],k[0]+k[2])):
            b=d.c[(x,y,z)];n=b.split()[0];c=C.get(b,C.get(n,(200,120,200)));px=ox+(x-z)*s;py=oy+(x+z)*s//2-y*s;f=lambda k:tuple(min(255,int(v*k)) for v in c)
            if 'fence' in n or n=='torch':g.rectangle([px-2,py+s//2,px+2,py+s//2+s],fill=f(.9));continue
            sl='slab' in n;t=py+(s//2 if sl else 0)
            g.polygon([(px-s,t+s//2),(px,t+s),(px,py+2*s),(px-s,py+s//2+s)],fill=f(.68));g.polygon([(px+s,t+s//2),(px,t+s),(px,py+2*s),(px+s,py+s//2+s)],fill=f(.86));g.polygon([(px,t),(px+s,t+s//2),(px,t+s),(px-s,t+s//2)],fill=f(1.1))
        return im
    l=[longhouse(9,7,'oak'),longhouse(13,9,'dark','bunk'),longhouse(9,7,'turf',seed=3),longhouse(7,5,'turf',bow=False,rich=False),longhouse(9,7,'hay',rich=False),longhouse(7,5,'hay',bow=False,rich=False)]
    o=Image.new('RGB',(1680,940))
    for i,d in enumerate(l):o.paste(iso(d),(560*(i%3),470*(i//3)))
    o.save('hise.png')
    for d in l:
        for y in(0,1):
            print('\n'.join(''.join({'air':'.','bed':'b','log':'L','torch':'t','spruce_door':'D','customnpcs:slave_campfire':'F'}.get(d.c.get((x,y,z),'  ').split()[0] if d.c.get((x,y,z)) else '',' ' if (x,y,z) not in d.c else '#') for x in range(-8,9)) for z in range(-5,6)));break
