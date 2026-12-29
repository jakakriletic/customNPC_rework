"""zemlja.py: tla od Kaldbeka do Skarnvika (samo branje), trasa ceste"""
import numpy as np,zem,os,json,math,heapq
from scipy import ndimage as nd
W=r'C:\Users\jakak\Desktop\Servers\novadvantura\world'
X0,Z0,X1,Z1=-1130,-335,-490,300;Y0=45
if os.path.exists('tla.npz'):q=np.load('tla.npz');A,M=q['A'],q['M']
else:
    A,M,_=zem.area(W,X0,Z0,X1,Z1);A=A[Y0:Y0+85].copy();M=M[Y0:Y0+85].copy();np.savez('tla.npz',A=A,M=M)
SOFT=zem.SOFT;NAT=[0,1,2,3,8,9,10,11,12,13,15,16,14,18,31,32,37,38,39,40,78,79,80,82,83,106,111,161,174,175,24,17,162]
S=~np.isin(A,SOFT);HI=S.shape[0]-1-np.argmax(S[::-1],axis=0);Zi,Xi=np.indices(HI.shape);H=HI+Y0+1  # prva hoja
top=A[HI,Zi,Xi];wet=np.isin(top,[8,9,79,174]);tree=np.zeros(H.shape,bool);built=~np.isin(top,NAT)
for d in range(1,14):
    b=A[np.clip(HI+d,0,84),Zi,Xi];built|=~np.isin(b,NAT)
    if d<10:tree|=np.isin(b,[17,162])
def h(x,z):return int(H[z-Z0,x-X0])
def trasa(pts,built2):
    """pot po tleh skozi tocke; strmina, voda in stavbe stanejo"""
    out=[];hf=nd.median_filter(H,size=3).astype(float)
    sl=nd.maximum_filter(hf,5)-nd.minimum_filter(hf,5);cost=1+sl*0.9+wet*2.5+nd.binary_dilation(tree,iterations=2)*4+nd.binary_dilation(built2,iterations=2)*60
    for a,b in zip(pts,pts[1:]):
        D={a:0};P={};q=[(0,a)]
        while q:
            d,p=heapq.heappop(q)
            if p==b:break
            if d>D[p]:continue
            for dx in(-1,0,1):
                for dz in(-1,0,1):
                    n=(p[0]+dx,p[1]+dz)
                    if n==p or not(X0<n[0]<X1 and Z0<n[1]<Z1):continue
                    i=(n[1]-Z0,n[0]-X0);e=d+math.hypot(dx,dz)*cost[i]+abs(hf[i]-hf[p[1]-Z0,p[0]-X0])*2
                    if e<D.get(n,1e9):D[n]=e;P[n]=p;heapq.heappush(q,(e,n))
        l=[b]
        while l[-1]!=a:l.append(P[l[-1]])
        out+=l[::-1][(1 if out else 0):]
    return out
if __name__=='__main__':
    from PIL import Image,ImageDraw
    d=json.load(open('../m53-sirjenje/dela.json'));b2=built.copy()
    for w in d['works']:
        for c in w['cells']:
            x,z=c[1]-X0,c[3]-Z0
            if 0<=x<H.shape[1] and 0<=z<H.shape[0] and w['palette'][c[0]]!='air 0':b2[z,x]=1
    P=trasa([(-975,-88),(-924,-20),(-899,43),(-839,66),(-739,128),(-649,143),(-604,226),(-560,250)],b2);json.dump(P,open('trasa.json','w'))
    g=[h(*p) for p in P];print(len(P),'dolga, voda',sum(wet[z-Z0,x-X0] for x,z in P),'skoki',sum(abs(a-b)>1 for a,b in zip(g,g[1:])),min(g),max(g))
    G=(60+(H-55).clip(0,40)*4).astype(np.uint8);im=np.stack([G]*3,-1);im[wet]=(70,110,220);im[tree]=(20,90,20);im[b2]=(200,60,60)
    sm=nd.maximum_filter(H,9)-nd.minimum_filter(H,9);im[(sm<=2)&~wet&~b2&~tree]=(im[(sm<=2)&~wet&~b2&~tree]*.6+np.array([40,90,20])).astype(np.uint8)
    for x,z in P:im[z-Z0-1:z-Z0+2,x-X0-1:x-X0+2]=(255,220,0)
    I=Image.fromarray(im).resize((im.shape[1]*2,im.shape[0]*2),0);D=ImageDraw.Draw(I)
    for x in range(-1120,X1,40):D.line([((x-X0)*2,0),((x-X0)*2,I.height)],fill=(0,0,0));D.text(((x-X0)*2+2,2),str(x),fill=(255,0,255))
    for z in range(-320,Z1,40):D.line([(0,(z-Z0)*2),(I.width,(z-Z0)*2)],fill=(0,0,0));D.text((2,(z-Z0)*2),str(z),fill=(255,0,255))
    I.save('trasa2.png')
