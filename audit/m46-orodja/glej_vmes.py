from glej import *
if __name__=='__main__':
    z=np.load(sys.argv[1]); a=z['a'].copy(); pal=[str(p) for p in z['pal']]; ix={p:i for i,p in enumerate(pal)}
    for x,y,zz,n in json.load(open('ladja.json')):
        if Y0<=y<Y0+70:
            if n not in ix: ix[n]=len(pal); pal.append(n)
            a[y-Y0,zz-Z0,x-X0]=ix[n]
    N=sys.argv[3]
    with E(4) as ex: [f.result() for f in [ex.submit(slika,a,pal,f'v_{n}.png',*V[n],1000,600,70,260) for n in N]]
    im=Image.new('RGB',(2000,600*((len(N)+1)//2)))
    for i,n in enumerate(N): im.paste(Image.open(f'v_{n}.png'),(i%2*1000,i//2*600))
    im.save(sys.argv[2])
