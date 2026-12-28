# M42 (Teptač, Mysterious Man): py -3 -u namesti.py <sha novega> <sha prejsnjega (M41)> [vaja]. Pocaka, da je na OBEH mestih prejsnji JAR in da sta igra in streznik
# ugasnjena, nato zamenja JAR, mapi bitij in skripto v lastnikovem klonu Teptača (klon.py); oboje ali nic. Kopija v .overnight/m42-namestitev-<cas>.
import sys,time,shutil,hashlib,subprocess
from pathlib import Path
G=Path(__file__).resolve().parents[2];O=G.parent;N='CustomNPCs-Rework-1.12.2-with-VariedCommodities-21Nov19.jar';W,PREV=sys.argv[1].lower(),sys.argv[2].lower()
T=[Path(r'C:\Users\jakak\Desktop\Servers\novadvantura'),Path(r'C:\Users\jakak\curseforge\minecraft\Instances\Giga Advantura')]
if len(sys.argv)>3:T=[O/'m42-vaja/s',O/'m42-vaja/k']
J=O/'m42-cakajoci'/N;P=G/'rig_src/examples/creatures';sha=lambda p:hashlib.sha256(Path(p).read_bytes()).hexdigest()
CR=['teptac','mysterious_man'];FILES=['creature.json','animations.json','model.geo.json','texture.png','script.js'];CLONE=T[1]/'customnpcs/clones/10/Teptač.json'
assert sha(J)==W
ours=lambda d:[p for p in (d/'mods').iterdir() if p.name.lower().startswith('customnpcs') and p.suffix=='.jar']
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
B=O/('m42-namestitev-'+time.strftime('%Y%m%d-%H%M%S'))
for d,k in zip(T,'sk'):
    (B/k).mkdir(parents=True);p=ours(d)[0];shutil.copy2(p,B/k/p.name);assert sha(B/k/p.name)==PREV
    for c in CR:
        if (d/'customnpcs/creatures'/c).exists():shutil.copytree(d/'customnpcs/creatures'/c,B/k/c)
shutil.copy2(CLONE,B/'k'/CLONE.name)
try:
    subprocess.run([sys.executable,str(Path(__file__).with_name('klon.py')),str(CLONE),str(P/'teptac/script.js'),str(B/'novi-klon.json')],check=True)
    for d in T:
        for p in ours(d):p.unlink()
        shutil.copy2(J,d/'mods'/N);assert sha(d/'mods'/N)==W and len(ours(d))==1
        for c in CR:
            q=d/'customnpcs/creatures'/c;q.mkdir(parents=True,exist_ok=True)
            for f in FILES:shutil.copyfile(P/c/f,q/f);assert sha(q/f)==sha(P/c/f)
    shutil.copyfile(B/'novi-klon.json',CLONE)
except BaseException as e:
    for d,k in zip(T,'sk'):
        for p in ours(d):p.unlink()
        shutil.copy2(B/k/N,d/'mods'/N)
        for c in CR:
            if (B/k/c).exists():shutil.copytree(B/k/c,d/'customnpcs/creatures'/c,dirs_exist_ok=True)
    shutil.copy2(B/'k'/CLONE.name,CLONE)
    print('VRNJENO NA STARO',repr(e),flush=True);sys.exit(1)
for d in T:print('NAMESCENO',d,[(p.name,sha(p)[:12]) for p in ours(d)])
print('kopija',B)
