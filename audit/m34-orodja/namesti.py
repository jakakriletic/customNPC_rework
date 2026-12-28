# M34: pocaka, da sta igra in server ugasnjena in da M30/M31 namestitev konca, nato zamenja CustomNPCs in Xaero most na obeh ali na nobenem.
# python razredi-namesti.py <sha CustomNPCs> <sha most> [vaja]
import os,sys,time,shutil,hashlib,subprocess
O=r'C:\Users\jakak\Desktop\customNPC_rework\.overnight';N='CustomNPCs-Rework-1.12.2-with-VariedCommodities-21Nov19.jar';X='xaerofleetcommand-1.12.2-v0.1.19.jar'
Q=os.path.join(O,'razredi-cakajoci');W={N:sys.argv[1].lower(),X:sys.argv[2].lower()}
S,G=r'C:\Users\jakak\Desktop\Servers\novadvantura',r'C:\Users\jakak\curseforge\minecraft\Instances\Giga Advantura'
if len(sys.argv)>3:S,G=os.path.join(O,'razredi-vaja','s'),os.path.join(O,'razredi-vaja','k')
T=[os.path.join(S,'mods'),os.path.join(G,'mods')]
sha=lambda p:hashlib.sha256(open(p,'rb').read()).hexdigest()
for n in W:assert sha(os.path.join(Q,n))==W[n],n
ours=lambda d:[f for f in os.listdir(d) if f.endswith('.jar') and f.lower().startswith(('customnpcs','xaerofleetcommand'))]
def prosto(d):
    for f in ours(d):
        p=os.path.join(d,f)
        try:os.rename(p,p+'.x');os.rename(p+'.x',p)
        except OSError:
            if os.path.exists(p+'.x') and not os.path.exists(p):os.rename(p+'.x',p)
            return False
    return True
def drugi():
    r=subprocess.run(['powershell','-NoProfile','-c',"@(Get-CimInstance Win32_Process -Filter \"name='python.exe'\" | ? { $_.CommandLine -match 'm30-namesti|m33-namesti' }).Count"],capture_output=True,text=True)
    return r.stdout.strip() not in ('0','')
n=0
while True:
    n=n+1 if all(prosto(d) for d in T) else 0
    if n>=3 and not drugi():break
    time.sleep(2)
B=os.path.join(O,'razredi-kopija-'+time.strftime('%Y%m%d-%H%M%S'));old=[ours(d) for d in T]
for i,d in enumerate(T):
    os.makedirs(os.path.join(B,'sk'[i]))
    for f in old[i]:shutil.copy2(os.path.join(d,f),os.path.join(B,'sk'[i],f))
try:
    for d,fs in zip(T,old):
        for f in fs:os.remove(os.path.join(d,f))
        for m in W:shutil.copy2(os.path.join(Q,m),os.path.join(d,m));assert sha(os.path.join(d,m))==W[m]
        assert sorted(ours(d))==sorted(W),ours(d)
except BaseException as e:
    for i,d in enumerate(T):
        for f in ours(d):
            try:os.remove(os.path.join(d,f))
            except OSError:pass
        for f in old[i]:shutil.copy2(os.path.join(B,'sk'[i],f),os.path.join(d,f))
    print('VRNJENO NA STARO',repr(e),flush=True);sys.exit(1)
for d in T:print('NAMESCENO',d,[(f,sha(os.path.join(d,f))[:8]) for f in ours(d)],flush=True)
print('kopija',B,flush=True)
