from lega import *
import sys
P=[(-581,320),(-568,323),(-540,324),(-515,322),(-492,308),(-466,292),(-446,279),(-422,272),(-412,250),(-411,212),(-417,190),(-436,172),(-458,164),(-470,166)]
def line(a,b):
    n=max(abs(a[0]-b[0]),abs(a[1]-b[1]));o=[]
    for i in range(n+1):
        x=round(a[0]+(b[0]-a[0])*i/n);z=round(a[1]+(b[1]-a[1])*i/n)
        if o and x!=o[-1][0] and z!=o[-1][1]:o.append((x,o[-1][1]))
        o.append((x,z))
    return o
path=[]
for a,b in zip(P,P[1:]):
    l=line(a,b);path+=l if not path else l[1:]
if __name__=='__main__':
    print(len(path));bad=[p for p in path if not ok(*p)];print('ovire',bad)
    print([ (p,h(*p)) for p in path[::8]])
    im=Image.open('vse.png').convert('RGB');k=im.width//(X1-X0+1);D=ImageDraw.Draw(im)
    for x,z in path:D.rectangle([(x-X0)*k,(z-Z0)*k,(x-X0)*k+k,(z-Z0)*k+k],fill=(255,40,40) if ok(x,z) else (255,255,0))
    b=np.argwhere(built)
    im.crop(((-625-X0)*k,(150-Z0)*k,(-360-X0)*k,(345-Z0)*k)).resize((1590,1170)).save('trasa.png')
