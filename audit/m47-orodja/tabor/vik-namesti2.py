# M47b: python vik-namesti2.py <sha novega> <sha prejsnjega,sha prejsnjega>  (vsebuje tudi M48)
# Pocaka, da sta igra in server ugasnjena; zamenja CustomNPCs na obeh ali na nobenem. Drugih datotek se ne dotakne.
import os, sys, time, shutil, hashlib
O = r'C:\Users\jakak\Desktop\customNPC_rework\.overnight'
N = 'CustomNPCs-Rework-1.12.2-with-VariedCommodities-21Nov19.jar'
NEW = os.path.join(O, 'vik-cakajoci', N)
W, PREV = sys.argv[1].lower(), sys.argv[2].lower().split(',')
T = [r'C:\Users\jakak\Desktop\Servers\novadvantura\mods', r'C:\Users\jakak\curseforge\minecraft\Instances\Giga Advantura\mods']


def sha(p):
    with open(p, 'rb') as f: return hashlib.sha256(f.read()).hexdigest()


def jari(d): return [f for f in os.listdir(d) if f.lower().startswith('customnpcs') and f.endswith('.jar')]


def prosto(p):
    # Na Windows se odprt JAR ne da preimenovati: tako vemo, da igra oziroma server ne tece.
    try:
        os.rename(p, p + '.x'); os.rename(p + '.x', p); return True
    except OSError:
        if os.path.exists(p + '.x') and not os.path.exists(p): os.rename(p + '.x', p)
        return False


assert sha(NEW) == W, 'napacna gradnja'
# Druga seja (M48) caka na isti trenutek: zato 12 zaporednih prostih pregledov, da ona prej konca, in potrpljenje, ko je JAR za hip preimenovan.
def stanje():
    try: return all(jari(d) == [N] and sha(os.path.join(d, N)) in PREV for d in T)
    except OSError: return False
n = tuje = 0
while n < 12:
    if not stanje():
        n = 0; tuje += 1
        if tuje >= 12: print('USTAVLJENO, druga izdaja:', [jari(d) for d in T], flush=True); sys.exit(2)
        time.sleep(5); continue
    tuje = 0
    n = n + 1 if all(prosto(os.path.join(d, N)) for d in T) else 0
    time.sleep(1 if n else 5)
B = os.path.join(O, 'vik-kopija-' + time.strftime('%Y%m%d-%H%M%S'))
for i, d in enumerate(T):
    os.makedirs(os.path.join(B, 'sk'[i])); shutil.copy2(os.path.join(d, N), os.path.join(B, 'sk'[i], N))
try:
    for d in T:
        shutil.copy2(NEW, os.path.join(d, N)); assert sha(os.path.join(d, N)) == W and jari(d) == [N]
except BaseException as e:
    for i, d in enumerate(T): shutil.copy2(os.path.join(B, 'sk'[i], N), os.path.join(d, N))
    print('VRNJENO NA STARO', repr(e), flush=True); sys.exit(1)
for d in T: print('NAMESCENO', d, sha(os.path.join(d, N)), flush=True)
print('kopija', B, flush=True)
