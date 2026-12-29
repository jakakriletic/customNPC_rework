import zem,numpy as np
W=r'C:\Users\jakak\Desktop\Servers\novadvantura\world';out=[]
def s(x,y,z,b):out.append('/setblock %d %d %d minecraft:%s'%(x,y,z,b))
for x0,z0,x1,z1,ax in((-489,252,-473,273,'z'),(-564,302,-539,320,'x')):
    A,M,T=zem.area(W,x0,z0,x1,z1);lo,hi=(63,73) if ax=='z' else (72,81)
    for y,z,x in np.argwhere(np.isin(A[lo:hi],[96,102,134,5])):
        b=int(A[y+lo,z,x]);m=int(M[y+lo,z,x]);X,Y,Z=int(x)+x0,int(y)+lo,int(z)+z0
        if b==96:s(X,Y,Z,'air')
        elif b==102:s(X,Y,Z,'spruce_fence')
        elif b==134:s(X,Y,Z,'oak_stairs %d'%m)
        elif b==5 and (ax=='x' and Y in(73,74) or ax=='z' and Y<67) and (X+Z)%2==0 and any(int(A[y+lo,z+k[0],x+k[1]])==0 for k in((0,1),(0,-1),(1,0),(-1,0)) if 0<=z+k[0]<A.shape[1] and 0<=x+k[1]<A.shape[2]):s(X,Y,Z,'log 1')
    if ax=='z':heads=[(-482,72,253,6,2),(-482,72,271,7,3)]
    else:heads=[(-561,80,311,4,0),(-543,80,311,5,1)]
    for x,y,z,a,b in heads:
        s(x,y-1,z,'dark_oak_stairs %d'%a);s(x,y,z,'log 1');s(x,y+1,z,'dark_oak_stairs %d'%b)
        i=(0,1 if z<262 else -1) if ax=='z' else (1 if x<-552 else -1,0);s(x+i[0],y-1,z+i[1],'planks 5');s(x+i[0],y,z+i[1],'dark_oak_fence')
print(len(out));open('kolibi.txt','w').write('\n'.join(out))
