# M37 (miniguni, laserji): python -u namesti.py <sha novega> <sha prejsnjega (M36)> [vaja]. Pocaka, da je na OBEH mestih prejsnji JAR (M36 se namesca sam) in da sta igra in streznik
# ugasnjena, nato zamenja oba; oboje ali nic. Kopija v .overnight/m37-namestitev-<cas>. Caka lahko vec ur.
import sys,time,shutil,hashlib
from pathlib import Path
O=Path(__file__).resolve().parents[3];N='CustomNPCs-Rework-1.12.2-with-VariedCommodities-21Nov19.jar';W,PREV=sys.argv[1].lower(),sys.argv[2].lower()
T=[Path(r'C:\Users\jakak\Desktop\Servers\novadvantura\mods'),Path(r'C:\Users\jakak\curseforge\minecraft\Instances\Giga Advantura\mods')]
if len(sys.argv)>3:T=[O/'m37-vaja/s',O/'m37-vaja/k']
J=O/'m37-cakajoci'/N;sha=lambda p:hashlib.sha256(Path(p).read_bytes()).hexdigest()
assert sha(J)==W
ours=lambda d:[p for p in d.iterdir() if p.name.lower().startswith('customnpcs') and p.suffix=='.jar']
def free(p):
    q=p.with_name(p.name+'.x')
    try:p.rename(q);q.rename(p);return True
    except OSError:
        if q.exists() and not p.exists():q.rename(p)
        return False
def ready():
    try:
        a=[ours(d) for d in T]
        return all(len(x)==1 and sha(x[0])==PREV for x in a) and all(free(x[0]) for x in a)
    except OSError:return False
n=0
while n<5:
    n=n+1 if ready() else 0;time.sleep(1 if n else 5)
B=O/('m37-namestitev-'+time.strftime('%Y%m%d-%H%M%S'));before=[]
for d,k in zip(T,'sk'):(B/k).mkdir(parents=True);p=ours(d)[0];before.append(shutil.copy2(p,B/k/p.name));assert sha(before[-1])==PREV
try:
    for d in T:
        for p in ours(d):p.unlink()
        shutil.copy2(J,d/N);assert sha(d/N)==W and len(ours(d))==1
except BaseException as e:
    for d,b in zip(T,before):
        for p in ours(d):p.unlink()
        shutil.copy2(b,d/Path(b).name)
    print('VRNJENO NA STARO',repr(e),flush=True);sys.exit(1)
for d in T:print('NAMESCENO',d,[(p.name,sha(p)[:12]) for p in ours(d)])
print('kopija',B)
