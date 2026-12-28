# visine.py <world>: HeightMap of region files into npy + picture
import struct,zlib,sys,glob,os,io
import numpy as np
from PIL import Image
def rd(b):
    p=0
    def s():
        nonlocal p
        n=struct.unpack_from('>H',b,p)[0];p+=2;r=b[p:p+n].decode('utf8','replace');p+=n;return r
    def v(t):
        nonlocal p
        if t in(1,2,3,4,5,6):
            f,n={1:('b',1),2:('h',2),3:('i',4),4:('q',8),5:('f',4),6:('d',8)}[t];r=struct.unpack_from('>'+f,b,p)[0];p+=n;return r
        if t==7:n=struct.unpack_from('>i',b,p)[0];p+=4;r=b[p:p+n];p+=n;return r
        if t==8:return s()
        if t==9:
            k=b[p];n=struct.unpack_from('>i',b,p+1)[0];p+=5;return [v(k) for _ in range(n)]
        if t==10:
            d={}
            while True:
                k=b[p];p+=1
                if k==0:return d
                n=s();d[n]=v(k)
        if t==11:n=struct.unpack_from('>i',b,p)[0];p+=4;r=np.frombuffer(b,'>i4',n,p);p+=4*n;return r
        if t==12:n=struct.unpack_from('>i',b,p)[0];p+=4+8*n;return None
    k=b[p];p+=1;s();return v(k)
def world(w,R=256):
    H=np.zeros((2*R,2*R),int);T=np.zeros((2*R,2*R),int)
    for f in glob.glob(w+'/region/*.mca'):
        d=open(f,'rb').read()
        if len(d)<8192:continue
        for i in range(1024):
            o=int.from_bytes(d[i*4:i*4+3],'big')*4096
            if not o:continue
            n=struct.unpack_from('>i',d,o)[0];L=rd(zlib.decompress(d[o+5:o+4+n]))['Level']
            x,z=L['xPos']*16+R,L['zPos']*16+R
            if x<0 or z<0 or x>=2*R or z>=2*R:continue
            h=np.array(L['HeightMap']).reshape(16,16)
            a=np.zeros((256,16,16),int)
            for S in L['Sections']:
                y=S['Y']
                if 0<=y<16:a[y*16:y*16+16]=np.frombuffer(S['Blocks'],'u1').reshape(16,16,16)
            solid=np.isin(a,[1,2,3,12,13,24,80,8,9,11,82]);g=255-solid[::-1].argmax(0)
            H[z:z+16,x:x+16]=g;top=np.take_along_axis(a,g[None],0)[0];wood=np.isin(a,[17,18,161,162]).any(0)
            T[z:z+16,x:x+16]=np.where(np.isin(top,[8,9]),2,np.where(wood,1,0))
    return H,T
if __name__=='__main__':
    H,T=world(sys.argv[1]);np.save(sys.argv[2]+'.npy',np.stack([H,T]))
    m=H>0;print('known',m.mean(),'h',H[m].min(),H[m].max());k=np.clip((H-55)*6,0,255).astype('u1')
    im=np.stack([np.where(T==1,0,k),np.where(T==1,140,k),np.where(T==2,255,k)],2);Image.fromarray(im.astype('u1')).resize((1024,1024),0).save(sys.argv[2]+'.png')
