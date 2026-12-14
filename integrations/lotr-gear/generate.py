"""Build the Rework item catalogue from a local LOTR 36.15 jar. No legacy classes are shipped."""
import hashlib, io, json, math, os, re, subprocess, sys, zipfile
from PIL import Image
from pathlib import Path

source,javap,dest,client=sys.argv[1:]
if hashlib.sha256(Path(source).read_bytes()).hexdigest() != '4f296e749c0d4739ecf859217a526b4218a2a45a768c08d3d551af0d0d3d5635':
    raise ValueError('Expected LOTRMod v36.15')
def inspect(cls):
    return subprocess.check_output([javap,'-p','-classpath',source,'-c','lotr.common.'+cls]).decode('utf8','replace')
def numeric(line):
    m=re.search(r'(?:[ifd]const_|[sb]ipush +|// (?:float|double|int) )(-?[\d.]+)',line)
    if not m: raise ValueError(line)
    return float(m[1])

materials={'WOOD':(59,0,15),'STONE':(131,1,5),'IRON':(250,2,14),'GOLD':(32,0,22),'DIAMOND':(1561,3,10)}
protection={}
for mat,body in re.findall(r'// String ([A-Z_]+)\s+([^@]*?)putstatic',inspect('item.LOTRMaterial').split('static {};')[-1]):
    rows=body.splitlines()
    def value(k):
        return next(numeric(rows[i-1]) for i,row in enumerate(rows) if 'Method set'+k+':' in row)
    if 'setUses:' in body: materials[mat]=(int(value('Uses')),value('Damage'),int(value('Enchantability')))
    if 'setProtection:' in body: protection[mat]=value('Protection')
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

# Ice Uruk-hai (owner request 13. 12.): recoloured copies of the Uruk weapons, same stats, frost on hit.
ICE={'scimitarUruk':'iceScimitarUruk','scimitarUrukBerserker':'iceScimitarUrukBerserker','daggerUruk':'iceDaggerUruk',
     'spearUruk':'iceSpearUruk','pikeUruk':'icePikeUruk','battleaxeUruk':'iceBattleaxeUruk','hammerUruk':'iceHammerUruk',
     'axeUruk':'iceAxeUruk','urukCrossbow':'iceUrukCrossbow','blackUrukBow':'iceUrukBow'}
for src,ice in ICE.items():
    kind,title,uses,power,enchant,draw,factor=records[src]
    title=title.replace('Black Uruk','Ice Uruk') if 'Black Uruk' in title else title.replace('Uruk','Ice Uruk')
    records[ice]=(kind,title,uses,power,enchant,draw,factor)
    for t in list(textures):
        if re.search(r'(^|/)'+src+r'($|_)',t): textures[re.sub(r'(^|/)'+src,r'\g<1>'+ice,t)]='ICE:'+textures[t]

ICE=[(0.0,(5,7,14)),(0.35,(18,30,52)),(0.6,(48,84,128)),(0.82,(118,162,204)),(1.0,(214,234,250))]
SNOW=[(0.0,(6,8,14)),(0.3,(40,48,62)),(0.55,(104,118,138)),(0.78,(176,190,206)),(1.0,(232,240,248))]
GLACIER=[(0.0,(6,10,20)),(0.3,(24,46,80)),(0.55,(70,120,170)),(0.8,(150,200,236)),(1.0,(236,248,255))]
def icy(raw,shade=1.0,stops=ICE):
    """Blue-black frost steel (owner: not plain blue, not plasticine): keeps the original shading and
    contrast, maps it onto near-black -> deep steel blue -> pale frost highlights."""
    im=Image.open(io.BytesIO(raw)).convert('RGBA')
    px=im.load()
    lum=lambda p:(0.3*p[0]+0.59*p[1]+0.11*p[2])/255
    seen=sorted(lum(px[x,y]) for y in range(im.height) for x in range(im.width) if px[x,y][3])
    lo=seen[int(len(seen)*.03)] if seen else 0; hi=seen[int(len(seen)*.97)-1] if seen else 1
    if hi-lo<.08: hi=lo+.08
    for y in range(im.height):
        for x in range(im.width):
            r,g,b,a=px[x,y]
            if a==0: continue
            # stretch this sprite's own range so dark Uruk steel keeps its edges and highlights
            l=max(0.0,min(1.0,(lum(px[x,y])-lo)/(hi-lo)*0.92+0.04))**0.95*shade
            for (l0,c0),(l1,c1) in zip(stops,stops[1:]):
                if l<=l1:
                    t=(l-l0)/(l1-l0); c=[c0[i]+(c1[i]-c0[i])*t for i in range(3)]; break
            px[x,y]=(int(c[0]),int(c[1]),int(c[2]),a)
    out=io.BytesIO(); im.save(out,'PNG'); return out.getvalue()
def readtex(path):
    return icy(z.read(path[4:])) if path.startswith('ICE:') else z.read(path)
catalog=[]
for name,(kind,title,uses,power,enchant,draw,factor) in sorted(records.items(),key=lambda x:(groups.index(x[1][0]),x[0])):
    key=re.sub(r'([A-Z])',r'_\1',name).lower()
    large=next((x for x in ['large2/','large/'] if x+name in textures),'')
    glow=name+'_glowing' in textures
    pulls=kind in ('Bow','Crossbow')
    catalog.append('\t'.join(map(str,[key,kind,title,uses,power,enchant,draw,factor,int(bool(large)),int(glow)])))
    def model(suffix,orig,held=False):
        ident=key+suffix+('_hand' if held else '')
        raw=readtex(textures[orig])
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

# ---- Armour: every LOTRItemArmor piece (lotr:armor/<material>_<1|2|extra>.png layers, 64x32 like 1.12) ----
BASE=[0.14,0.4,0.32,0.14]                      # LOTRMaterial.protectionBase, slots helmet, body, legs, boots
jround=lambda f: math.floor(f+0.5)            # java Math.round(float)
armor=[]; layers=set()
def armor_row(key,slot,title,mat,uses,prot,enchant,layer):
    durability=jround(uses*0.06)
    p=[jround(BASE[i]*prot*25) for i in range(4)]
    # 1.12 ArmorMaterial order is feet, legs, chest, head
    armor.append('\t'.join(map(str,[key,['head','chest','legs','feet'][slot],title,mat.lower(),durability,p[3],p[2],p[1],p[0],enchant,layer])))
for body in re.split(r'(?m)^\s*\d+: new +#\d+ +// class ',inspect('LOTRMod'))[1:]:
    if body.splitlines()[0].split('/')[-1]!='LOTRItemArmor': continue
    code=body.split('// String lotr:')[0]
    mat=re.search(r'LOTRMaterial\.(\w+):',code)[1]
    slot=int(re.search(r'iconst_(\d)',code)[1])
    extra=re.search(r'// String (\w+)',code)
    name=re.search(r'// String lotr:(\w+)',body)[1]
    layer=mat.lower()+'_'+(extra[1] if extra else ('2' if slot==2 else '1'))
    uses,_,enchant=materials[mat]
    armor_row(re.sub(r'([A-Z])',r'_\1',name).lower(),slot,lang['item.lotr:'+name+'.name'],mat,uses,protection[mat],enchant,layer)
    layers.add(layer)
    write('assets/customnpcs/textures/items/lotr/'+armor[-1].split('\t')[0]+'.png',z.read(textures[name]))
if len(armor)!=235: raise ValueError(len(armor))
ICE_ARMOR={'helmetUruk':('iceHelmetUruk',0),'helmetUrukBerserker':('iceHelmetUrukBerserker',0),'bodyUruk':('iceBodyUruk',1),
           'legsUruk':('iceLegsUruk',2),'bootsUruk':('iceBootsUruk',3)}
uses,_,enchant=materials['URUK']
for src,(ice,slot) in ICE_ARMOR.items():
    key=re.sub(r'([A-Z])',r'_\1',ice).lower()
    srcrow=next(r for r in armor if r.split('\t')[0]==re.sub(r'([A-Z])',r'_\1',src).lower())
    layer='ice_'+srcrow.split('\t')[-1]
    armor_row(key,slot,lang['item.lotr:'+src+'.name'].replace('Uruk','Ice Uruk'),'ICE_URUK',int(uses*1.1),protection['URUK']+0.05,enchant,layer)
    write('assets/customnpcs/textures/items/lotr/'+key+'.png',icy(z.read(textures[src])))
    write('assets/customnpcs/textures/lotr/armor/'+layer+'.png',icy(z.read('assets/lotr/armor/'+srcrow.split('\t')[-1]+'.png')))
for layer in sorted(layers):
    write('assets/customnpcs/textures/lotr/armor/'+layer+'.png',z.read('assets/lotr/armor/'+layer+'.png'))
for row in armor:
    key=row.split('\t')[0]
    write('assets/customnpcs/models/item/lotr/'+key+'.json',json.dumps(dict(parent='minecraft:item/generated',textures={'layer0':'customnpcs:items/lotr/'+key}),separators=(',',':')))
write('assets/customnpcs/lotr/armor.tsv','\n'.join(armor)+'\n')
print(len(armor),'armour pieces')

# ---- Shields: LOTR has only cosmetic back shields; each alignment shield becomes a 1.12 shield item ----
# The 64x32 LOTR shield has the front in the left half and the back in the right half. Both are cropped to
# their art and scaled onto the vanilla shield plate (12x22 px, here 24x44 texels) of a 64x64 texture.
shields=[]
def shield_texture(raw):
    im=Image.open(io.BytesIO(raw)).convert('RGBA')
    out=Image.new('RGBA',(64,64),(0,0,0,0))
    for i in range(2):
        half=im.crop((i*32,0,i*32+32,32))
        box=half.getbbox() or (0,0,32,32)
        out.paste(half.crop(box).resize((24,44),Image.NEAREST),(i*24,0))
    # edge colour: darkest opaque pixel of the back
    edge=min((p for p in im.crop((32,0,64,32)).get_flattened_data() if p[3]>200),key=lambda p:sum(p[:3]),default=(60,40,25,255))
    for x in range(48,52):
        for y in range(0,4): out.putpixel((x,y),edge[:3]+(255,))
    b=io.BytesIO(); out.save(b,'PNG'); return b.getvalue()
for path in sorted(p for p in names if re.match(r'assets/lotr/shield/alignment_\w+\.png$',p)):
    faction=path.split('alignment_')[1][:-4]
    key='shield_'+faction
    title=lang.get('lotr.shields.ALIGNMENT_'+faction.upper()+'.name','Shield of '+faction.replace('_',' ').title()).strip()
    shields.append(key+'\t'+title)
    write('assets/customnpcs/textures/lotr/shield/'+key+'.png',shield_texture(z.read(path)))
shields.append('shield_ice_uruk\tShield of the Frozen Hand')
write('assets/customnpcs/textures/lotr/shield/shield_ice_uruk.png',shield_texture(icy(z.read('assets/lotr/shield/alignment_uruk_hai.png'))))
HELD=dict(thirdperson_righthand=dict(rotation=[0,90,0],translation=[10.51,6,-4],scale=[1,1,1]),
          thirdperson_lefthand=dict(rotation=[0,90,0],translation=[10.51,6,12],scale=[1,1,1]),
          firstperson_righthand=dict(rotation=[0,180,5],translation=[-10,2,-10],scale=[1.25,1.25,1.25]),
          firstperson_lefthand=dict(rotation=[0,180,5],translation=[10,0,-10],scale=[1.25,1.25,1.25]),
          gui=dict(rotation=[15,-25,-5],translation=[2,3,0],scale=[.65,.65,.65]),
          fixed=dict(rotation=[0,180,0],translation=[-2,4,-5],scale=[.5,.5,.5]),
          ground=dict(rotation=[0,0,0],translation=[4,4,2],scale=[.25,.25,.25]))
BLOCK=dict(thirdperson_righthand=dict(rotation=[45,135,0],translation=[3.51,11,-2],scale=[1,1,1]),
           thirdperson_lefthand=dict(rotation=[45,135,0],translation=[13.51,3,5],scale=[1,1,1]),
           firstperson_righthand=dict(rotation=[0,180,-5],translation=[-15,5,-11],scale=[1.25,1.25,1.25]),
           firstperson_lefthand=dict(rotation=[0,180,-5],translation=[5,5,-11],scale=[1.25,1.25,1.25]),
           gui=dict(rotation=[15,-25,-5],translation=[2,3,0],scale=[.65,.65,.65]))
write('assets/customnpcs/models/item/lotr/shield_blocking.json',json.dumps({'parent':'builtin/entity','display':BLOCK},separators=(',',':')))
for row in shields:
    key=row.split('\t')[0]
    write('assets/customnpcs/models/item/lotr/'+key+'.json',json.dumps({'parent':'builtin/entity','display':HELD,
        'overrides':[{'predicate':{'blocking':1},'model':'customnpcs:item/lotr/shield_blocking'}]},separators=(',',':')))
write('assets/customnpcs/lotr/shields.tsv','\n'.join(shields)+'\n')
print(len(shields),'shields')

# ---- Elza army (clone tab 11): snow orc, ice mage and dwarf skins, ice troll / ice golem rig textures.
def skin64(raw):
    """A 64x32 legacy skin as 64x64 (left arm and leg copied from the right), for the steve-family rigs."""
    im=Image.open(io.BytesIO(raw)).convert('RGBA')
    if im.height==32:
        full=Image.new('RGBA',(64,64)); full.paste(im,(0,0))
        full.paste(im.crop((0,16,16,32)),(16,48)); full.paste(im.crop((40,16,56,32)),(32,48)); im=full
    b=io.BytesIO(); im.save(b,'PNG'); return b.getvalue()
def dwarf64(raw):
    """A LOTR dwarf skin (64x64, but the lower half holds the beard of the LOTR dwarf model, not the
    left limbs and overlays of a player skin) as a player skin: lower half cleared, left arm and leg
    copied from the right, as skin64 does for legacy skins (owner 14. 12.: dwarves without a leg and arm)."""
    im=Image.open(io.BytesIO(raw)).convert('RGBA')
    full=Image.new('RGBA',(64,64)); full.paste(im.crop((0,0,64,32)),(0,0))
    full.paste(im.crop((0,16,16,32)),(16,48)); full.paste(im.crop((40,16,56,32)),(32,48))
    b=io.BytesIO(); full.save(b,'PNG'); return b.getvalue()
skins=[]; skins_raw=[]
for i,src in enumerate(['orc/urukHai/0','orc/urukHai/1','orc/urukHai/2','orc/orc/0','orc/orc/2','orc/orc/5']):
    skins_raw.append(icy(z.read('assets/lotr/mob/'+src+'.png'),stops=SNOW))
    skins.append('snow_orc_%d'%i); write('assets/customnpcs/textures/entity/lotr/snow_orc_%d.png'%i,skin64(skins_raw[-1]))
# Armoured snow orcs (owner 14. 12.: infantry wears its armour on the skin, not as armour items, which lag
# in big armies). The ice Uruk armour layers (64x32, same UVs as the top half of a skin) are drawn over the
# orc in wear order: leggings (uruk_2), chestplate (body and arms of uruk_1), boots (legs of uruk_1), helmet
# (uruk_helmet; berserker helmet on the 7th and 8th skin, as the old random berserker helmet).
iced=lambda layer:Image.open(io.BytesIO(icy(z.read('assets/lotr/armor/'+layer+'.png')))).convert('RGBA')
legs,body,helmets=iced('uruk_2'),iced('uruk_1'),{h:iced(h) for h in ('uruk_helmet','uruk_helmet_berserker')}
def piece(layer,box):
    out=Image.new('RGBA',(64,32)); out.paste(layer.crop(box),box[:2]); return out
for i,(src,helm) in enumerate([(0,'uruk_helmet'),(1,'uruk_helmet'),(2,'uruk_helmet'),(3,'uruk_helmet'),(4,'uruk_helmet'),
                               (5,'uruk_helmet'),(0,'uruk_helmet_berserker'),(3,'uruk_helmet_berserker')]):
    orc=Image.open(io.BytesIO(skins_raw[src])).convert('RGBA').crop((0,0,64,32))
    for layer in (piece(legs,(0,16,40,32)),piece(body,(16,16,56,32)),piece(body,(0,16,16,32)),piece(helmets[helm],(0,0,64,16))):
        orc=Image.alpha_composite(orc,layer)
    b=io.BytesIO(); orc.save(b,'PNG')
    skins.append('snow_orc_armored_%d'%i); write('assets/customnpcs/textures/entity/lotr/snow_orc_armored_%d.png'%i,skin64(b.getvalue()))
for i in range(3):
    skins.append('winter_dwarf_%d'%i); write('assets/customnpcs/textures/entity/lotr/winter_dwarf_%d.png'%i,dwarf64(z.read('assets/lotr/mob/dwarf/dwarf_male/%d.png'%i)))
for i,n in enumerate([3,7,11]):
    skins.append('ice_mage_%d'%i); write('assets/customnpcs/textures/entity/lotr/ice_mage_%d.png'%i,skin64(icy(z.read('assets/lotr/mob/elf/highElf_male/%d.png'%n),shade=0.85)))
rig=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','..','dev','src','patch','resources','assets','customnpcs','textures','rig')
for out,src,pal in [('ice_troll','troll',ICE)]:
    skins.append(out); write('assets/customnpcs/textures/entity/lotr/'+out+'.png',icy(open(os.path.join(rig,src+'.png'),'rb').read(),stops=pal))
# Ice skeleton horse with ice armour (Elza rider's mount, customnpcs:mount): the vanilla 1.12.2 skeleton
# horse in glacier colours under the LOTR mithril horse armour in ice steel, one 128x128 horse sheet.
vanilla=zipfile.ZipFile(client)
bones=vanilla.read('assets/minecraft/textures/entity/horse/horse_skeleton.png')
if hashlib.sha256(bones).hexdigest()!='0ec777bb1c821216c8637542c0b148e7e36a419a4dd3581999a369dcb6831a5a':
    raise ValueError('Expected the Minecraft 1.12.2 client jar')
horse=Image.alpha_composite(Image.open(io.BytesIO(icy(bones,stops=GLACIER))).convert('RGBA'),
                            Image.open(io.BytesIO(icy(z.read('assets/lotr/armor/mount/horse_mithril.png')))).convert('RGBA'))
b=io.BytesIO(); horse.save(b,'PNG'); write('assets/customnpcs/textures/entity/lotr/ice_skeleton_horse.png',b.getvalue())
skins.append('ice_skeleton_horse')
# Ice Golem (owner 14. 12.: a smaller golem, not a second troll): the vanilla iron golem sheet in glacier colours,
# drawn on an NPC with the iron golem model.
skins.append('ice_golem'); write('assets/customnpcs/textures/entity/lotr/ice_golem.png',icy(vanilla.read('assets/minecraft/textures/entity/iron_golem.png'),stops=GLACIER))
print(len(skins),'army textures')
