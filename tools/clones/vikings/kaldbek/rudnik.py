import zem,numpy as np,sys
W=r'C:\Users\jakak\Desktop\Servers\novadvantura\world'
for (x0,z0,x1,z1) in((-489,252,-473,273),(-564,302,-539,320)):
    A,M,T=zem.area(W,x0,z0,x1,z1);N={0:'.',5:'P',164:'^',53:'o',134:'s',96:'t',17:'L',4:'C',162:'K',85:'f',188:'f',50:'i',193:'D',64:'D',1:',',2:',',3:',',78:'.',31:'.',65:'l',126:'-',125:'=',13:'g',48:'C',18:'v',161:'v'}
    for y in range(68,80):
        a=A[y];
        if np.isin(a,[5,164,96,17,162,4]).sum()<4:continue
        print('y',y);[print(z+z0,''.join(N.get(int(b),'?') for b in a[z])) for z in range(a.shape[0])]
    q=A[66:82];u=[int(b) for b in np.unique(q)];print({b:int((q==b).sum()) for b in u})
    k=np.argwhere(np.isin(A,[96,53,164])&(np.arange(256)[:,None,None]>66))
    print([(int(y),int(z)+z0,int(x)+x0,int(A[y,z,x]),int(M[y,z,x])) for y,z,x in k][:12])
