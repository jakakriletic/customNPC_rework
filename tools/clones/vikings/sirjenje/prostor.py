# prostor.py : prosti ravni prostori znotraj obroca in za tabora
import trasa
from lega import *
from scipy import ndimage as nd
P=trasa.P
river=[(-590,300),(-600,280),(-590,262),(-575,248),(-560,238),(-530,218),(-505,205),(-495,190),(-478,172)]
im=Image.new('1',(H.shape[1],H.shape[0]));ImageDraw.Draw(im).polygon([(x-X0,z-Z0) for x,z in trasa.path]+[(x-X0,z-Z0) for x,z in river[::1]],fill=1)
IN=np.array(im);wall=np.zeros(H.shape,bool)
for x,z in trasa.path:wall[z-Z0,x-X0]=1
bad=nd.binary_dilation(built|wet,iterations=3)|nd.binary_dilation(wall,iterations=4)|nd.binary_dilation(tree,iterations=1)
G=H+1
def sites(w,d,mask,mx,taken,n=12):
    hi=nd.maximum_filter(G,size=(d,w));lo=nd.minimum_filter(G,size=(d,w));b=nd.maximum_filter((bad|taken|~mask).astype(np.uint8),size=(d,w))
    c=np.argwhere((b==0)&(hi-lo<=mx));return [(int(x)+X0,int(z)+Z0,int(hi[z,x]-lo[z,x]),int(np.median(G[z-d//2:z+d//2+1,x-w//2:x+w//2+1]))) for z,x in c]
if __name__=='__main__':
    t=np.zeros(H.shape,bool);I=im.convert('L').convert('RGB')
    for w,d in((13,11),(15,13),(11,11)):
        for mx in(1,2,3):
            s=sites(w,d,IN,mx,t);print(w,d,mx,len(s),s[::max(1,len(s)//14)][:14])
    for nm,b in(('vzhod',(-408,190,-345,262)),('sever',(-640,140,-520,225))):
        m=np.zeros(H.shape,bool);m[b[1]-Z0:b[3]-Z0,b[0]-X0:b[2]-X0]=1
        for mx in(1,2,3):
            s=sites(27,27,m,mx,t);print(nm,mx,len(s),s[::max(1,len(s)//12)][:12])
