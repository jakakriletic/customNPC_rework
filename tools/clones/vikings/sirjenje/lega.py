# lega.py : tla okrog vasi, zasedeno, trasa novega obzidja, prosti prostori
import numpy as np, zem
from PIL import Image, ImageDraw
W=r'C:\Users\jakak\Desktop\Servers\novadvantura\world'
X0,Z0,X1,Z1=-720,130,-330,440
A,M,T=zem.area(W,X0,Z0,X1,Z1)
NAT=[0,1,2,3,8,9,10,11,12,13,15,16,14,18,31,32,37,38,39,40,78,79,80,82,83,106,111,161,174,175,24,17,162]
SOFT=zem.SOFT
H=zem.ground(A);Zi,Xi=np.indices(H.shape);top=A[H,Zi,Xi]
wet=np.isin(top,[8,9,79,174])
built=~np.isin(top,NAT)
above=np.zeros(H.shape,bool)
for d in range(1,14):
    y=np.clip(H+d,0,255);b=A[y,Zi,Xi];above|=~np.isin(b,NAT)
built|=above
# pod stavbami so tla streha: oceni jih iz okolice
tree=np.zeros(H.shape,bool)
for d in range(1,10): tree|=np.isin(A[np.clip(H+d,0,255),Zi,Xi],[17,162])
def h(x,z):return int(H[z-Z0,x-X0])+1
def ok(x,z):return not(built[z-Z0,x-X0] or wet[z-Z0,x-X0])
