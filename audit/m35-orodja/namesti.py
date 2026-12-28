# M35: pocaka, da sta igra in server ugasnjena in da prejsnja namestitev (razredi-namesti.py) konca, nato zamenja CustomNPCs na obeh ali na nobenem.
# python m35-namesti.py <sha> [vaja]
import os,sys,time,shutil,hashlib,subprocess
O=r'C:\Users\jakak\Desktop\customNPC_rework\.overnight';N='CustomNPCs-Rework-1.12.2-with-VariedCommodities-21Nov19.jar';NEW=os.path.join(O,'m35-cakajoci',N);W=sys.argv[1].lower()
S,G=r'C:\Users\jakak\Desktop\Servers\novadvantura',r'C:\Users\jakak\curseforge\minecraft\Instances\Giga Advantura'
if len(sys.argv)>2:S,G=os.path.join(O,'m35-vaja','s'),os.path.join(O,'m35-vaja','k')
T=[os.path.join(S,'mods'),os.path.join(G,'mods')]
sha=lambda p:hashlib.sha256(open(p,'rb').read()).hexdigest()
assert sha(NEW)==W,'napacna gradnja'
def prosto(d):
    p=os.path.join(d,N)
    try:os.rename(p,p+'.x');os.rename(p+'.x',p);return True
    except OSError:
        if os.path.exists(p+'.x') and not os.path.exists(p):os.rename(p+'.x',p)
        return False
def drugi():
    r=subprocess.run(['powershell','-NoProfile','-c',"@(Get-CimInstance Win32_Process -Filter \"name='python.exe'\" | ? { $_.CommandLine -match 'm30-namesti|razredi-namesti' }).Count"],capture_output=True,text=True)
    return r.stdout.strip()!='0'
n=0
while True:
    n=n+1 if all(prosto(d) for d in T) else 0
    if n>=3 and (len(sys.argv)>2 or not drugi()):break
    time.sleep(2)
B=os.path.join(O,'m35-kopija-'+time.strftime('%Y%m%d-%H%M%S'))
for i,d in enumerate(T):os.makedirs(os.path.join(B,'sk'[i]));shutil.copy2(os.path.join(d,N),os.path.join(B,'sk'[i],N))
try:
    for d in T:
        shutil.copy2(NEW,os.path.join(d,N));assert sha(os.path.join(d,N))==W
        j=[f for f in os.listdir(d) if f.lower().startswith('customnpcs') and f.endswith('.jar')];assert j==[N],j
except BaseException as e:
    for i,d in enumerate(T):shutil.copy2(os.path.join(B,'sk'[i],N),os.path.join(d,N))
    print('VRNJENO NA STARO',repr(e),flush=True);sys.exit(1)
for d in T:print('NAMESCENO',d,sha(os.path.join(d,N)),flush=True)
print('kopija',B,flush=True)
