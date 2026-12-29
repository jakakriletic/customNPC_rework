# M47: python vik-namesti.py <sha novega> <sha prejsnjega> [vaja]
# Pocaka, da sta igra in server ugasnjena; zamenja CustomNPCs na obeh ali na nobenem in da na server datoteke Skarnvika. Obstojecih datotek ne prepise.
import os,sys,time,shutil,hashlib
O=r'C:\Users\jakak\Desktop\customNPC_rework\.overnight';N='CustomNPCs-Rework-1.12.2-with-VariedCommodities-21Nov19.jar';C=os.path.join(O,'vik-cakajoci');NEW=os.path.join(C,N);W,PREV=sys.argv[1].lower(),sys.argv[2].lower();VAJA=len(sys.argv)>3
S,G=r'C:\Users\jakak\Desktop\Servers\novadvantura',r'C:\Users\jakak\curseforge\minecraft\Instances\Giga Advantura'
if VAJA:S,G=os.path.join(O,'vik-vaja','s'),os.path.join(O,'vik-vaja','k')
T=[os.path.join(S,'mods'),os.path.join(G,'mods')]
sha=lambda p:hashlib.sha256(open(p,'rb').read()).hexdigest()
assert sha(NEW)==W,'napacna gradnja'
# kaj gre kam na serverju: mapa v vik-cakajoci -> mapa serverja
MAPE={'clones14':r'world\customnpcs\clones\14','scripts':r'world\customnpcs\scripts\ecmascript','villages':r'world\customnpcs\villages','characters':r'customnpcs\characters','realm':r'customnpcs\realm'}
DAT=[(os.path.join(C,k,f),os.path.join(S,v,f)) for k,v in MAPE.items() for f in sorted(os.listdir(os.path.join(C,k)))]
def prosto(p):
    try:os.rename(p,p+'.x');os.rename(p+'.x',p);return True
    except OSError:
        if os.path.exists(p+'.x') and not os.path.exists(p):os.rename(p+'.x',p)
        return False
def jari(d):return [f for f in os.listdir(d) if f.lower().startswith('customnpcs') and f.endswith('.jar')]
def pripravljen():return all(jari(d)==[N] and sha(os.path.join(d,N))==PREV and prosto(os.path.join(d,N)) for d in T)
n=0
while n<3:
    n=n+1 if pripravljen() else 0;time.sleep(1 if n else 4)
zasedeno=[b for a,b in DAT if os.path.exists(b) and sha(a)!=sha(b)]
if zasedeno:print('USTAVLJENO, ze obstaja:',zasedeno,flush=True);sys.exit(2)
B=os.path.join(O,'vik-kopija-'+time.strftime('%Y%m%d-%H%M%S'))
for i,d in enumerate(T):os.makedirs(os.path.join(B,'sk'[i]));shutil.copy2(os.path.join(d,N),os.path.join(B,'sk'[i],N))
for f in ('factions.dat',):
    p=os.path.join(S,r'world\customnpcs',f)
    if os.path.exists(p):shutil.copy2(p,os.path.join(B,f))
dano=[]
try:
    for d in T:
        shutil.copy2(NEW,os.path.join(d,N));assert sha(os.path.join(d,N))==W and jari(d)==[N]
    for a,b in DAT:
        if not os.path.exists(b):os.makedirs(os.path.dirname(b),exist_ok=True);dano.append(b);shutil.copy2(a,b)
        assert sha(a)==sha(b)
except BaseException as e:
    for b in dano:
        if os.path.exists(b):os.remove(b)
    for i,d in enumerate(T):shutil.copy2(os.path.join(B,'sk'[i],N),os.path.join(d,N))
    print('VRNJENO NA STARO',repr(e),flush=True);sys.exit(1)
for d in T:print('NAMESCENO',d,sha(os.path.join(d,N)),flush=True)
print(len(dano),'datotek Skarnvika, kopija',B,flush=True)
