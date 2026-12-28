# naredi.py: kloni obeh vojsk in funkcije sveta "Bitka z Elzo"
import json,os,random,sys,shutil,copy
import numpy as np
W='../m27-streznik/svet-bitka';G=r'C:\Users\jakak\curseforge\minecraft\Instances\Giga Advantura\customnpcs\clones\11'
H,T=np.load('../m36-orodja/v3.npy');R=256
y=lambda x,z:int(H[int(round(z))+R,int(round(x))+R])+1
C=W+'/customnpcs/clones/';random.seed(5)
for t in('1','2'):shutil.rmtree(C+t,ignore_errors=True);os.makedirs(C+t)
v=lambda t,x:{'type':t,'value':x}
rd=lambda n:json.load(open(G+'/'+n+'.json',encoding='utf8'))
def save(t,f,j):json.dump(j,open(C+t+'/'+f+'.json','w',encoding='utf8'),ensure_ascii=False,indent=1)
VAR='''// Vsak dobi svoj videz, ko se prvic pojavi.
var SKINS = %s;
function init(e) {
  var npc = e.npc, data = npc.getStoreddata();
  if (!data.has('videz')) {
    var v = Math.floor(Math.random() * SKINS.length);
    data.put('videz', v);
    npc.getDisplay().setSkinTexture(SKINS[v]);
    npc.updateClient();
  }
}'''
S='customnpcs:textures/entity/';N=S+'npc_war_skin_pack_new_format/%s_newformat.png';L='customnpcs:lotr/'
KNIGHT=[S+'wallcity/knight_%d.png'%i for i in range(1,7)];ARCH=[S+'wallcity/archer_%d.png'%i for i in range(1,7)]
HEAVY=[S+'wallcity/footsoldier_%d.png'%i for i in(1,3,4)]+[N%n for n in('poland4','poland6','knight14')]
RIDE=[N%n for n in('kingdom_of_england5','knight13','knight14','poland4','kingdom_of_england4')]
it=lambda s,n:{'slot':s,'item':n,'count':1,'damage':0}
def mine(src,f,name,army,hp,dmg,skins,weapons,**o):
    j=rd(src);a=j['appearance'];a['name']=name;a['texture']=skins[0]
    j['stats'].update(maxHealth=hp,meleeDamage=dmg);j['inventory']={'armor':[],'weapons':weapons}
    j['scripts']={'language':'ECMAScript','enabled':True,'tabs':[{'sourceLines':(VAR%json.dumps(skins)).split('\n')}]}
    r=j['_nbt']['raw']['value'];r['FactionID']=v('int',0);r['RwArmy']=v('string',army);r['PotionEffect']=v('int',0)
    r['Attributes']['value'][0]['value']['Base']=v('double',float(hp));r['Health']=v('float',float(hp))
    for k,x in r['Resistances']['value'].items():x['value']=round(1+(x['value']-1)*.8,2)
    if 'shot' in o:r['pDamage']=v('int',o['shot']);r['pEffect']=v('int',0);r['Accuracy']=v('int',85)
    if 'horse' in o:h=r['RwCloneHorse']['value'];h['Texture']=v('string','minecraft:textures/entity/horse/horse_%s.png'%o['horse']);h['Health']=v('float',120.0);h['Armor']=v('double',7.0)
    save('1',f,j)
sh=it(2,'variedcommodities:heater_shield')
mine('Winter Soldier','Pesak','Težki pešak','Pehota',104,7,KNIGHT,[it(0,L+'sword_gondor'),sh])
mine('Winter Berserker','Dvorocnik','Dvoročni mečevalec','Pehota',150,9,HEAVY,[it(0,L+'battleaxe_lossarnach')])
mine('Winter Archer','Lokostrelec','Lokostrelec','Lokostrelci',72,4,ARCH,[it(0,L+'gondor_bow'),it(1,'minecraft:arrow')],shot=9)
for h in('brown','black','chestnut'):mine('Winter Rider','Vitez_'+h,'Vitez na konju','Konjenica',144,9,RIDE,[it(0,L+'lance_gondor')],horse=h)
E={'Winter Pikeman':16,'Winter Spearman':14,'Winter Soldier':22,'Dwarf Warrior':4,'Winter Berserker':6,'Ice Troll':2,'Ice Golem':1,'Winter Archer':14,'Winter Crossbowman':6,'Ice Magician':2,'Ice Archmage':1,'Winter Rider':10,'Winter Winged Archer':1,'Winter Wyvern Rider':1}
assert sum(E.values())==100
for n in E:
    j=rd(n);j['_nbt']['raw']['value'].update(RwArmy=v('string','Elza'),FactionID=v('int',2));save('2',n.replace(' ',''),j)
out=[]
def put(f,t,x,z):
    x,z=round(x),round(z);assert T[z+R,x+R]!=2,(f,x,z);out.append(f'noppes clone spawn {f} {t} {x},{y(x,z)},{z}')
MX,EX,Z=-100,-16,-24
def rows(l,x0,dx,w,step):
    for i,(f,t) in enumerate(l):
        r,c=divmod(i,w);n=min(w,len(l)-r*w);put(f,t,x0+r*dx,Z+(c-(n-1)/2)*step)
rows([('Pesak',1)]*100+[('Dvorocnik',1)]*50,MX,-3,30,2.4)
rows([('Lokostrelec',1)]*90,MX-20,-3,30,2.4)
for s in(-1,1):
    for i in range(30):put('Vitez_'+('brown','black','chestnut')[i%3],1,MX-2-i//5*5,Z+s*(43+i%5*3.5))
e=lambda *a:[(n.replace(' ',''),2) for n in a for _ in range(E[n])]
f=e('Winter Spearman','Winter Soldier','Dwarf Warrior','Winter Berserker');random.shuffle(f)
rows(e('Winter Pikeman'),EX,3,12,2.4);rows(f,EX+4,3,21,2.4)
rows(e('Ice Troll','Ice Golem'),EX+13,4,5,9)
b=e('Winter Archer','Winter Crossbowman','Ice Magician','Ice Archmage');rows(b,EX+18,3,12,3)
for i in range(10):put('WinterRider',2,EX+2+i//2%3*5,Z+(1 if i%2 else -1)*(32+i//6*4))
rows(e('Winter Winged Archer','Winter Wyvern Rider'),EX+27,3,7,6)
D=W+'/data/functions/bitka';shutil.rmtree(D,ignore_errors=True);os.makedirs(D)
DX,DZ=EX+33,Z;zm=f'{DX} {y(DX,DZ)} {DZ}'
wr=lambda n,l:open(f'{D}/{n}.mcfunction','w',encoding='utf8',newline='\n').write('\n'.join(l)+'\n')
clean=['zmaj gone']+[f'rwarmy stop {a}' for a in('Elza','Pehota','Konjenica','Lokostrelci')]+[f'kill @e[type={t}]' for t in('customnpcs:mount','customnpcs:customnpc','customnpcs:corpse','customnpcs:customnpcprojectile','minecraft:item','minecraft:xp_orb')]
wr('pocisti',clean)
wr('postavi',out+[f'zmaj new {zm}','zmaj faction 2','zmaj army Elza','zmaj lead on',f'zmaj guard {zm}'])
wr('napad',[f'zmaj lead on',f'zmaj attack {MX} {y(MX,Z)} {Z}','tellraw @a {"text":"Zmaj Mrazgaur vodi Elzino vojsko v napad!","color":"aqua","bold":true}'])
json.dump({'MX':MX,'EX':EX,'Z':Z,'zmaj':zm},open('../m36-orodja/kraj.json','w'))
print(len(out),'npc',{a:sum(1 for o in out if o.split()[4]==a) for a in '12'},'zmaj',zm)
for x in range(-170,-150,4):print(x,[int(H[z+R,x+R]) for z in range(-40,30,5)])
# opazovalnica z gumbi
hx,hz=-156,18;hy=max(int(H[z+R,x+R]) for x in range(hx-4,hx+5) for z in range(hz-4,hz+5))+1
b=[f'fill {hx-4} {hy} {hz-4} {hx+4} {hy+8} {hz+4} minecraft:air',f'fill {hx-4} {hy-7} {hz-4} {hx+4} {hy-1} {hz+4} minecraft:stonebrick',f'fill {hx-3} {hy-1} {hz-3} {hx+3} {hy-1} {hz+3} minecraft:planks 1']
for dx,dz in((-4,-4),(-4,4),(4,-4),(4,4)):b+=[f'fill {hx+dx} {hy} {hz+dz} {hx+dx} {hy+1} {hz+dz} minecraft:cobblestone_wall',f'setblock {hx+dx} {hy+2} {hz+dz} minecraft:torch']
for i,(f,l) in enumerate((('napad',('NAPAD!','Zmaj povede','Elzino vojsko','nate')),('znova',('ZNOVA','Obe vojski','spet cela na','svojem mestu')),('mir',('MIR','Vsi obstanejo,','zmaj gre','domov')))):
    z=hz-2+2*i;t=','.join(f'Text{k+1}:"{{\\"text\\":\\"{q}\\"{",\\\"bold\\\":true" if k==0 else ""}}}"' for k,q in enumerate(l))
    b+=[f'setblock {hx+3} {hy} {z} minecraft:command_block 0 replace {{Command:"function bitka:{f}",TrackOutput:0b}}',f'setblock {hx+3} {hy+1} {z} minecraft:stone_button 5',f'setblock {hx+2} {hy} {z} minecraft:wall_sign 4 replace {{{t}}}']
wr('opazovalnica',b)
M='execute @e[name=Mrazgaur] ~ ~ ~ zmaj ' # posiljatelj stoji pri njem, zato ga nikoli ne zamenja z wyvernom
wr('postavi',[f'zmaj new {zm}',M+'faction 2',M+'army Elza',M+'lead on',M+f'guard {zm}']+out)
wr('znova',clean+[f'zmaj new {zm}',M+'faction 2',M+'army Elza',M+'lead on',M+f'guard {zm}']+out+['tellraw @a {"text":"Obe vojski sta spet na svojem mestu.","color":"yellow"}'])
wr('napad',[M+'lead on',M+f'attack {MX} {y(MX,Z)} {Z}','tellraw @a {"text":"Zmaj Mrazgaur vodi Elzino vojsko v napad!","color":"aqua","bold":true}'])
wr('mir',[f'rwarmy stop {a}' for a in('Elza','Pehota','Konjenica','Lokostrelci')]+[M+'lead off',M+f'land {zm}'])
json.dump({'hq':[hx,hy,hz]},open('../m36-orodja/hq.json','w'));print('hq',hx,hy,hz)
