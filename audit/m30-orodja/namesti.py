# Pocaka, da sta novadvantura in Giga Advantura ugasnjena, nato namesti M30 na oba ali na nobenega. python m30-namesti.py <sha256> [vaja]
import os,sys,time,shutil,hashlib,json,subprocess
O=r'C:\Users\jakak\Desktop\customNPC_rework\.overnight';N='CustomNPCs-Rework-1.12.2-with-VariedCommodities-21Nov19.jar'
NEW=os.path.join(O,'m27-izdaja','dev','build','libs','koncni',N);W=sys.argv[1].lower()
S=r'C:\Users\jakak\Desktop\Servers\novadvantura';G=r'C:\Users\jakak\curseforge\minecraft\Instances\Giga Advantura'
if len(sys.argv)>2:S,G=os.path.join(O,'m30-vaja','s'),os.path.join(O,'m30-vaja','k')
sha=lambda p:hashlib.sha256(open(p,'rb').read()).hexdigest()
assert sha(NEW)==W,'napacna gradnja'
T=[os.path.join(S,'mods'),os.path.join(G,'mods')]
def prosto(d):
    p=os.path.join(d,N)
    try:os.rename(p,p+'.x');os.rename(p+'.x',p);return True
    except OSError:
        if os.path.exists(p+'.x') and not os.path.exists(p):os.rename(p+'.x',p)
        return False
n=0
while n<3:
    n=n+1 if all(prosto(d) for d in T) else 0
    time.sleep(2)
B=os.path.join(O,'m30-kopija-'+time.strftime('%Y%m%d-%H%M%S'))
for i,d in enumerate(T):
    os.makedirs(os.path.join(B,'sk'[i]));shutil.copy2(os.path.join(d,N),os.path.join(B,'sk'[i],N))
C=os.path.join(S,'customnpcs');J=os.path.join(C,'characters','norman.json');V=os.path.join(C,'voice','feelings')
if os.path.exists(J):shutil.copy2(J,os.path.join(B,'norman.json'))
try:
    for d in T:
        shutil.copy2(NEW,os.path.join(d,N));assert sha(os.path.join(d,N))==W
        j=[f for f in os.listdir(d) if f.lower().startswith('customnpcs') and f.endswith('.jar')];assert j==[N],j
    q=os.path.join(O,'m30-glas-paket');shutil.copytree(q,V,dirs_exist_ok=True)
    for r,_,fs in os.walk(q):
        for f in fs:
            a=os.path.join(r,f);assert os.path.getsize(a)==os.path.getsize(os.path.join(V,os.path.relpath(a,q))),f
    os.makedirs(os.path.dirname(J),exist_ok=True);shutil.copy2(os.path.join(O,'m27-izdaja','dev','src','patch','resources','assets','rwsoul','characters','norman.json'),J);json.load(open(J,encoding='utf8'))
except BaseException as e:
    for i,d in enumerate(T):shutil.copy2(os.path.join(B,'sk'[i],N),os.path.join(d,N))
    if os.path.exists(os.path.join(B,'norman.json')):shutil.copy2(os.path.join(B,'norman.json'),J)
    print('VRNJENO NA STARO',repr(e),flush=True);sys.exit(1)
if len(sys.argv)==2:
    for k in('rwsoul','rwsmart'):
        p=os.path.join(os.environ['TEMP'],k,'claude.cmd')
        if os.path.exists(p):shutil.copy2(p,os.path.join(B,k+'-claude.cmd'));os.remove(p)
for d in T:print('NAMESCENO',d,sha(os.path.join(d,N)))
print('kopija',B,flush=True)
