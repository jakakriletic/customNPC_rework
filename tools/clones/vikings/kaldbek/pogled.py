import json,sys,numpy as np,pickle
from zemlja import A,X0,Z0,Y0
from PIL import Image
x0,z0,x1,z1,y0,y1,s=map(int,sys.argv[2:9]);k=json.load(open('kald.json'))
C={'log':(74,52,33),'log2':(60,42,28),'planks 1':(125,90,55),'planks 5':(70,46,28),'spruce_stairs':(118,84,52),'dark_oak_stairs':(66,44,27),'oak_stairs':(172,138,88),'grass':(225,235,240),'hay_block':(205,175,60),'cobblestone':(125,125,125),'mossy_cobblestone':(105,125,100),'spruce_fence':(100,72,45),'torch':(255,220,90),'wooden_slab':(80,55,35),'spruce_door':(150,110,65),'dirt':(110,78,50),'gravel':(140,130,120),'wool':(190,60,50),'farmland':(90,60,40),'wheat':(200,185,80),'potatoes':(100,160,70),'carrots':(210,130,50),'water':(70,110,220),'cobblestone_wall':(115,115,115)}
W=np.zeros((y1-y0+1,z1-z0+1,x1-x0+1,3),np.int16)-1;a=A[y0-Y0:y1-Y0+1,z0-Z0:z1-Z0+1,x0-X0:x1-X0+1]
P={2:(232,238,243),3:(120,86,58),1:(125,125,125),12:(220,205,150),13:(140,130,120),79:(150,185,240),9:(70,110,220),8:(70,110,220),17:(74,52,33),18:(50,85,55)}
for b in np.unique(a):
    if b not in(0,31,78,37,38,175,6):W[a==b]=P.get(int(b),(150,140,130))
for x,y,z,b in k['B']:
    if x0<=x<=x1 and z0<=z<=z1 and y0<=y<=y1:W[y-y0,z-z0,x-x0]=(-1,-1,-1) if b=='air 0' else C.get(b,C.get(b.split()[0],(170,130,160)))
Yn,Zn,Xn=W.shape[:3];im=np.full(((Xn+Zn)*s//2+Yn*s+20,(Xn+Zn)*s+20,3),(175,205,235),np.uint8);ox=Zn*s+10
S=W[...,0]>=0;vis=S.copy();vis[:-1,:-1,:-1]&=~(S[1:,:-1,:-1]&S[:-1,1:,:-1]&S[:-1,:-1,1:])
for y in range(Yn):
    q=np.argwhere(vis[y]);q=q[np.argsort(q.sum(1),kind='stable')]
    for z,x in q:
        c=W[y,z,x];px=ox+(x-z)*s;py=10+(x+z)*s//2+(Yn-1-y)*s
        im[py:py+s,px-s:px+s]=np.clip(c*1.08,0,255);im[py+s//2:py+s+s//2,px-s:px]=c*.68;im[py+s//2:py+s+s//2,px:px+s]=c*.86
Image.fromarray(im).save(sys.argv[1])
