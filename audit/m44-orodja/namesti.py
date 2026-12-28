# M44: py -3 -u namesti.py <sha novega> <sha prejsnjega (M43)> [vaja]. Caka, da je na obeh mestih prejsnji JAR in sta igra in streznik ugasnjena; zamenja oba ali nobenega.
import sys,time,shutil,hashlib
from pathlib import Path
O=Path(r'C:\Users\jakak\Desktop\customNPC_rework\.overnight');N='CustomNPCs-Rework-1.12.2-with-VariedCommodities-21Nov19.jar';W,PREV=sys.argv[1].lower(),sys.argv[2].lower()
T=[Path(r'C:\Users\jakak\Desktop\Servers\novadvantura'),Path(r'C:\Users\jakak\curseforge\minecraft\Instances\Giga Advantura')]
if len(sys.argv)>3:T=[O/'m44-vaja/s',O/'m44-vaja/k']
J=O/'m44-cakajoci'/N;sha=lambda p:hashlib.sha256(Path(p).read_bytes()).hexdigest();assert sha(J)==W
ours=lambda d:[p for p in (d/'mods').iterdir() if p.name.lower().startswith('customnpcs') and p.suffix=='.jar']
def free(p):
    q=p.with_name(p.name+'.x44')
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
while n<8:
    n=n+1 if ready() else 0;time.sleep(1 if n else 5)
B=O/('m44-namestitev-'+time.strftime('%Y%m%d-%H%M%S'))
for d,k in zip(T,'sk'):(B/k).mkdir(parents=True);p=ours(d)[0];shutil.copy2(p,B/k/N);assert sha(B/k/N)==PREV
try:
    for d in T:
        for p in ours(d):p.unlink()
        shutil.copy2(J,d/'mods'/N);assert sha(d/'mods'/N)==W and len(ours(d))==1
except BaseException as e:
    for d,k in zip(T,'sk'):
        for p in ours(d):p.unlink()
        shutil.copy2(B/k/N,d/'mods'/N)
    print('VRNJENO NA STARO',repr(e),flush=True);sys.exit(1)
for d in T:print('NAMESCENO',d,sha(ours(d)[0])[:12],flush=True)
print('kopija',B,time.strftime('%F %T'),flush=True)
