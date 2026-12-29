import sys,nacrt,zem
from lega import *
ID={'planks':5,'cobblestone':4,'mossy_cobblestone':4,'log':17,'spruce_fence':85,'dark_oak_fence':85,'torch':50,'wool':35,'gravel':13,'hay_block':170,'stone':1}
B=A.copy()
for (x,y,z),b in nacrt.ALL.items():
    n=b.split()[0];B[y,z-Z0,x-X0]=0 if n=='air' else 134 if n.endswith('stairs') else ID.get(n,42)
def pogled(f,x0,z0,x1,z1,y0,y1,s):
    zem.area=lambda *a:(B[:,z0-Z0:z1-Z0+1,x0-X0:x1-X0+1],None,None)
    sys.argv=['izo.py',f,*map(str,(x0,z0,x1,z1,y0,y1)),'x',str(s)];exec(open('izo.py').read(),{'__name__':'x'})
pogled('nov-vse.png',-630,160,-340,335,58,100,4);pogled('nov-vzhod.png',-475,200,-345,290,60,100,8);pogled('nov-tabor.png',-625,176,-590,211,62,92,16)
