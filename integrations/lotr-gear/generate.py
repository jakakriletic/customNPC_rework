"""Build the Rework item catalogue from a local LOTR 36.15 jar. No legacy classes are shipped."""
import hashlib, json, re, subprocess, sys, zipfile
from pathlib import Path

source,javap,dest=sys.argv[1:]
if hashlib.sha256(Path(source).read_bytes()).hexdigest() != '4f296e749c0d4739ecf859217a526b4218a2a45a768c08d3d551af0d0d3d5635':
    raise ValueError('Expected LOTRMod v36.15')
def inspect(cls):
    return subprocess.check_output([javap,'-p','-classpath',source,'-c','lotr.common.'+cls]).decode('utf8','replace')
def numeric(line):
    m=re.search(r'(?:[ifd]const_|[sb]ipush +|// (?:float|double|int) )(-?[\d.]+)',line)
    if not m: raise ValueError(line)
    return float(m[1])

materials={'WOOD':(59,0,15),'STONE':(131,1,5),'IRON':(250,2,14),'GOLD':(32,0,22),'DIAMOND':(1561,3,10)}
for mat,body in re.findall(r'// String ([A-Z_]+)\s+([^@]*?)putstatic',inspect('item.LOTRMaterial').split('static {};')[-1]):
    rows=body.splitlines()
    def value(k):
        return next(numeric(rows[i-1]) for i,row in enumerate(rows) if 'Method set'+k+':' in row)
    if 'setUses:' in body: materials[mat]=(int(value('Uses')),value('Damage'),int(value('Enchantability')))
groups="""Sword Dagger Polearm PolearmLong Lance Pike Spear Bow ThrowingAxe Crossbow Battleaxe Hammer
ArrowPoisoned Sling Blowgun Dart CrossbowBolt Trident Anduril Sting Glamdring Ringil SauronMace BalrogWhip
GandalfStaffGrey GandalfStaffWhite OrcSkullStaff CommandSword Axe Pebble FirePot""".split()
special=dict(Anduril=('IRON',1500,9),Sting=('HIGH_ELVEN',700,5),Ringil=('HIGH_ELVEN',1500,9),
             SauronMace=('MORDOR',1500,8),BalrogWhip=('UTUMNO',1000,7),
             GandalfStaffWhite=('HIGH_ELVEN',1500,8),GandalfStaffGrey=('WOOD',1000,4),
             CommandSword=('IRON',0,1))
default=dict(Glamdring='GONDOLIN',OrcSkullStaff='MORDOR')
z=zipfile.ZipFile(source)
lang=dict(x.split('=',1) for x in z.read('assets/lotr/lang/en_US.lang').decode('utf-8-sig').splitlines() if '=' in x)
names=set(z.namelist())
textures={p[27:-4]:p for p in z.namelist() if p.startswith('assets/lotr/textures/items/') and p.endswith('.png')}
root=Path(dest)
def write(path,data):
    f=root/path
    f.parent.mkdir(parents=True,exist_ok=True)
    f.write_bytes(data if isinstance(data,bytes) else data.encode('utf8'))
write('META-INF/LOTR-credits.txt',z.read('credits.txt'))
write('META-INF/LOTR-source.txt','Original artwork and names from The Lord of the Rings Mod v36.15 by Mevans and contributors (see LOTR-credits.txt). Local import for CustomNPCs Rework.\n')
records={}
for body in re.split(r'(?m)^\s*\d+: new +#\d+ +// class ',inspect('LOTRMod'))[1:]:
    kind=body.splitlines()[0].split('/')[-1].replace('LOTRItem','')
    if kind not in groups: continue
    name=re.search(r'// String lotr:(\w+)',body)[1]
    code=body.split('// String lotr:')[0]
    mat=re.search(r'(?:LOTRMaterial|ToolMaterial)\.(\w+):',code)
    material=mat[1] if mat else default.get(kind,special.get(kind,('IRON',))[0])
    uses,bonus,enchant=materials[material]
    power=4+bonus+dict(Dagger=-3,Spear=-1,Hammer=2,Battleaxe=2,Axe=1).get(kind,0)
    if kind in special: _,uses,power=special[kind]
    draw=20
    factor=1
    if kind=='Bow':
        uses=int(uses*1.5)
        factor=float((re.findall(r'// double ([\d.]+)d',code) or [1])[0])
        if 'setDrawTime' in code: draw=int(re.findall(r'bipush +(\d+)',code)[-1])
    if kind=='Crossbow':
        uses=int(uses*1.25)
        factor=1+max(0,bonus-2)*.1
        draw=50
    if kind=='Blowgun': draw=5
    if kind=='Sling': uses=250
    records[name]=(kind,lang['item.lotr:'+name+'.name'],uses,power,enchant,draw,factor)
for i,typ in enumerate(['Sword','Dagger']):
    records['ancient_'+typ.lower()]=(typ,lang['item.lotr:ancient.'+str(i)+'.name'],250,6-3*i,14,20,1)
if len(records)!=261: raise ValueError(len(records))
catalog=[]
for name,(kind,title,uses,power,enchant,draw,factor) in sorted(records.items(),key=lambda x:(groups.index(x[1][0]),x[0])):
    key=re.sub(r'([A-Z])',r'_\1',name).lower()
    large=next((x for x in ['large2/','large/'] if x+name in textures),'')
    glow=name+'_glowing' in textures
    pulls=kind in ('Bow','Crossbow')
    catalog.append('\t'.join(map(str,[key,kind,title,uses,power,enchant,draw,factor,int(bool(large)),int(glow)])))
    def model(suffix,orig,held=False):
        ident=key+suffix+('_hand' if held else '')
        raw=z.read(textures[orig])
        write('assets/customnpcs/textures/items/lotr/'+ident+'.png',raw)
        if textures[orig]+'.mcmeta' in names:
            write('assets/customnpcs/textures/items/lotr/'+ident+'.png.mcmeta',z.read(textures[orig]+'.mcmeta'))
        base='generated' if kind in ('Dart','ArrowPoisoned','CrossbowBolt','FirePot','Pebble','Sling') else 'handheld'
        data=dict(parent='minecraft:item/'+base,textures={'layer0':'customnpcs:items/lotr/'+ident})
        size=int.from_bytes(raw[16:20],'big')/16
        if held or kind in ('Bow','Crossbow','Blowgun'):
            display={}
            for side,sign in [('righthand',1),('lefthand',-1)]:
                for first in (True,False):
                    if kind in ('Bow','Crossbow'):
                        # LOTRRenderBow/LOTRRenderCrossbow hold them in the vanilla bow pose (vanilla bow.json).
                        rot=[0,-90*sign,25*sign] if first else [-80,260 if sign>0 else -280,-40*sign]
                        pos=[1.13,3.2,1.13] if first else [-1,-2,2.5]
                        depth=.68 if first else .9
                    else:
                        # Vanilla handheld pose (tools, swords, polearms, blowgun).
                        rot=[0,-90*sign,25*sign] if first else [0,-90*sign,55*sign]
                        pos=[1.1,2.6,.5] if first else [0,4,0]
                        depth=.68 if first else .85
                    # Like LOTRRenderLargeItem (glScalef(s,s,1)): a large sprite grows in width and height by
                    # its folder scale (large 2, large2 3) and keeps the thickness of an ordinary held item.
                    scale=depth*size
                    if held and size==3 and kind not in ('Bow','Crossbow'): scale=1.38 if first else 2.3
                    display[('firstperson_' if first else 'thirdperson_')+side]=dict(rotation=rot,translation=pos,scale=[scale,scale,depth])
            data['display']=display
        write('assets/customnpcs/models/item/lotr/'+ident+'.json',json.dumps(data,separators=(',',':')))
    model('',name)
    if large: model('',large+name,True)
    if glow:
        model('_glow',name+'_glowing')
        if large: model('_glow',large+name+'_glowing',True)
    if pulls:
        for i in range(3):
            suffix='_pull_'+str(i)
            model(suffix,large+name+suffix, bool(large))
write('assets/customnpcs/lotr/catalog.tsv','\n'.join(catalog)+'\n')
print(len(catalog),'items')

