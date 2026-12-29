"""ljudje.py: prebivalci, vojaki, karavani, voditelji in recept Kaldbeka -> izdaja/ (kloni, liki, recepti, dodatek k viking_plan.js, spawn.txt)"""
import json,os,random,copy,math,re
S=r'C:\Users\jakak\Desktop\Servers\novadvantura';W=S+r'\world\customnpcs';k=json.load(open('kald.json'));m=json.load(open('mreza.json'));P=m['places'];R=random.Random(9)
for d in('kloni','liki','vasi'):os.makedirs('izdaja/'+d,exist_ok=True)
plan=json.loads(open(W+r'\scripts\ecmascript\viking_plan.js',encoding='ascii').read().partition('var PLAN = ')[2].rstrip().rstrip(';'))
life=open('../vik-gradnja/tools/clones/vikings/viking_life.js',encoding='utf8').read()
# --- kloni: priblizno pol tako mocni kot v Skarnviku
def clone(src,name,hp=None,dmg=None,bow=None,interval=None,aggro=None):
    c=json.load(open(W+'/clones/14/'+src+'.json',encoding='utf8'));c['appearance']['name']=name;r=c['_nbt']['raw']['value'];s=c['stats']
    if hp:
        s['maxHealth']=hp;r['Health']['value']=float(hp)
        for a in r['Attributes']['value']:
            if a['value']['Name']['value']=='generic.maxHealth':a['value']['Base']['value']=float(hp)
        r['Resistances']['value']={q:dict(v,value=1.0) for q,v in r['Resistances']['value'].items()}
    if dmg:s['meleeDamage']=dmg;s['knockback']=0
    if bow:r['pDamage']['value']=bow;r['Accuracy']['value']=62
    if interval:s['attackInterval']=interval
    if aggro:s['aggroRange']=aggro
    json.dump(c,open('izdaja/kloni/'+name+'.json','w',encoding='utf8'),indent=1);return name
AX=clone('Viking Warrior','Kaldbek Axeman',45,5,interval=28);SP=clone('Viking Shieldmaiden','Kaldbek Spearwoman',43,5,interval=24)
AR=clone('Viking Bowman','Kaldbek Archer',33,3,4);HU=clone('Viking Bowwoman','Kaldbek Huntress',31,3,4);BR=clone('Viking Huscarl','Kaldbek Bruiser',75,6,interval=30)
WM=clone('Viking Watchman','Kaldbek Watchman',40,4,5);WW=clone('Viking Watchwoman','Kaldbek Watchwoman',38,4,5)
mu=clone('Viking Man','Viking Pack Donkey');c=json.load(open('izdaja/kloni/'+mu+'.json',encoding='utf8'));c['_nbt']['raw']['value']['NpcModelData']={'type':'compound','value':{'EntityClass':{'type':'string','value':'net.minecraft.entity.passive.EntityDonkey'}}};json.dump(c,open('izdaja/kloni/'+mu+'.json','w',encoding='utf8'),indent=1)
M,F='Viking Man','Viking Woman'
# --- imena
men='Arnkel Bard Dufnal Egron Faste Gisli Havard Ingjald Kolskegg Lodin Narfi Otkel Runolf Sturla Thorfinn Vestein Glum Hallvard Skeggi Tosti Audun Brodd Eldgrim Flosi Gunnlaug Hedin Illugi Jokul Klaufi Ljotolf Olvir Raud Svart Ulfhedin Vemund Yngolf Bersolf Drumb Finnbogi Geirmund Hroald Isgeir Kveldulf Lambi Mulstein Refkel Sigtrygg Thorolf Uggi Valgard Bjalfi Dyri Eyjolf Folki Grani Haki Hoskuld Ivald Kjartan Lyting Naddod Orlyg Ref Skuli Solmund Teit Thorgils Tjorvi Ulfkel Vifil'.split()
women='Aud Bothild Dagrun Eydis Fastny Gro Hallgerd Ingunn Jofrid Kolfinna Luta Mjoll Nidbjorg Osk Sunniva Thordis Ulfrun Valgerd Yri Asny Bergljot Dotta Gudny Hrefna Isgerd Ketilrid Steinvor Tofa Alof Arnora Bothvild Edda Fjorleif Geirrid Gunnvor Halla Herdis Hildigunn Jora Magnhild Oddlaug Ragnheid Saeunn Svala Thurid Turid Una Vebjorg Yngvildr Thorgunna'.split()
by='Patchcloak Thinsoup Onepot Mudknee Barefoot Turnip-Ear Saltless Leakyroof Smokeye Halfloaf Coldtoe Rattlebones Nettlehand Wormwood Crackedcup Draughty Gruelspoon Oldcoat Crookback Sootnose Dampwool Borrowed-Axe Ragmantle Limpfoot Beanfield Fishbreath Stickfire Tornsail Emptybowl Longwinter Two-Socks Bentnail Splinterhand Shortcandle Lastcoin Hardcrust Muddyhem Gapsmile Frostnose Hollowbelly Wet-Boots Strawhat Bristlechin Oddshoe Brokenpaddle Goatwhistle Thornfoot Greymitten Tallowthumb Stonebread Ashpocket Birchbark-Shoes Lowdoor Sourmilk Ropebelt Knucklecrack Humblehall Doublepatch Nohorse Quarterpenny Sneezewell Mossbeard Lopside Woodenspoon Eel-Eye Pinecough Badknee Snowshovel Rustbuckle Cabbagecrown Holepocket Latesupper Flatpillow Coldstove Quicksand Mendnet Leanpig Slowmule'.split()
R.shuffle(by);used={n.split()[0] for n in plan['cast']}|set(re.findall(r"([A-Z][a-z]+) [A-Z]",''.join(re.findall(r"  [mw]: '([^']*)'",life))))
men=[n for n in men if n not in used];women=[n for n in women if n not in used];print(len(men),'moskih,',len(women),'zenskih,',len(by),'vzdevkov')
PAT='Gorm Svein Arnor Hakon Torgil Orm Ketil Eirik Sigurd Harald Ivar Knut Olaf Bjorn Asgeir Ulf'.split()
def name(f):return (women if f else men).pop(0)+' '+(by.pop() if by and R.random()<.8 else R.choice(PAT)+('sdottir' if f else 'sson'))
cast={};clones={};spots={};people=[];spawn=[]
def add(cl,n,c,at,town='k',later=False):
    c['town']=town;cast[n]=c;clones[n]=cl;spots[n]=[int(v) for v in at];(spawn if later else people).append([cl,*spots[n],n]);return n
house=[n for n in P if re.match(r'k_h\d+$',n)];BED={}
for i,b in enumerate(m['beds']):BED.setdefault(b[7],[]).append(i+len(plan['beds']))
free=[(h,i) for h in sorted(house,key=lambda q:int(q[3:])) for i in BED.get(h,[])];bunk=[i for h in('k_bunk1','k_bunk2') for i in BED.get(h,[])];print(len(free),'postelj v hisah,',len(bunk),'v vojasnicah')
STR=['k_square','k_market','k_store','k_pen','k_drill','k_gate1','k_wood','k_rack']
ms=['custom_villager_fisherman','custom_villager_forester','custom_villager_farmer_1','custom_villager_lumberman_1','custom_villager_lumberman_3','custom_villager_old_peasant','custom_villager_old_man_2','custom_villager_begger_2','norska_man_1','norska_man_7','norska_man_8','norska_trader_1','custom_villager_cattle_farmer','custom_villager_carpenter','custom_villager_begger_1','custom_villager_old_codger']
ws=['custom_villager_fishwife','custom_villager_goodwife_1','custom_villager_goodwife_2','custom_villager_milkmaid','custom_villager_old_crone_1','custom_villager_woman','norska_woman_3','norska_woman_4','norska_woman_6','norska_woman_8','custom_villager_farm_girl','custom_villager_healer_woman','custom_villager_beggar_girl']
JOB=[('Farmer','Farmer','k_f_wheat',0,'minecraft:stone_hoe'),('Farmer','Beet-picker','k_f_potato',1,None),('Farmer','Farmer','k_f_carrot',0,'minecraft:wooden_hoe'),('Herdswoman','Goose-girl','k_pen',1,'minecraft:stick'),('Herdswoman','Cowherd','k_pen',0,'minecraft:stick'),
 ('Fisherman','Fisherman','k_rack',0,'minecraft:fishing_rod'),('Fisherman','Fish-smoker','k_rack',1,None),('Smith','Patch-smith','k_smithy',0,'magistuarmory:blacksmith_hammer'),('Smith','Bellows-boy','k_smithy',0,None),('Woodcarver','Woodcutter','k_wood',0,'minecraft:stone_axe'),('Woodcarver','Firewood-seller','k_wood',0,None),
 ('Weaver','Rag-weaver',None,1,None),('Weaver','Spinner',None,1,None),('Trader','Turnip-seller','k_market',1,None),('Trader','Junk-seller','k_market',0,None),('Trader','Fishwife','k_stall1',1,None),('Mead-keeper','Small-beer brewer','k_hall',1,None),('Herb-wife','Wart-healer',None,1,None),('Tanner','Tanner','k_rack',0,None),('Elder','Elder','k_hall',0,None),
 ('Farmer','Ditch-digger','k_f_wheat',0,'minecraft:wooden_shovel'),('Farmer','Dung-carrier','k_pen',0,None),('Weaver','Net-mender','k_rack',1,None),('Trader','Beggar','k_square',0,None),('Skald','Bad skald','k_square',0,None),('Fisherman','Ice-fisher','k_rack',0,'minecraft:fishing_rod'),('Woodcarver','Roof-mender','k_store',0,'minecraft:iron_axe'),('Herdswoman','Egg-woman','k_pen',1,None),('Farmer','Widow','k_square',1,None),('Farmer','Potato-digger','k_f_potato',0,'minecraft:wooden_shovel'),('Mead-keeper','Soup-cook','k_hall',1,None),('Smith','Pot-mender','k_market',0,None)]
i=0
for n,(job,title,work,f,r) in enumerate(JOB):
    h,b=free[i];i+=1;c=dict(skin=(ws if f else ms)[n*7%len(ws if f else ms)],title=title,job=job,work=work or h,home=h,bed=b,zone='kald',hall='k_hall',stroll=STR)
    if r:c['right']=r
    add(F if f else M,name(f),c,P[h]['s'][0])
for f,sk in((1,'custom_villager_girl_1'),(1,'norska_girl'),(0,'custom_villager_beggerboy'),(1,'custom_villager_girl_3'),(0,'custom_villager_beggerboy'),(1,'custom_villager_girl_5')):
    h,b=free[i];i+=1;add(F if f else M,name(f),dict(skin=sk,title='Child of Kaldbek',job='Child',work='k_square',home=h,bed=b,zone='kald',hall='k_hall',stroll=STR[:5],child=1,size=3),P['k_square']['s'][n%len(P['k_square']['s'])])
SW='spartanweaponry:';SH='customnpcs:lotr/shield_dunland';I='minecraft:'
mw=['norska_warrior_2','norska_warrior_3','custom_adventurer_norska_warrior_1','custom_adventurer_norska_warrior_2','custom_adventurer_norska_warrior_3','norska_7','norska_10','custom_viking_warrior','custom_adventurer_norska_wanderer'];ww=['custom_adventurer_norska_shieldmaiden','custom_viking_shieldmaiden','norska_woman_9','norska_woman_7']
bm=['norska_bowman_1','norska_bowman_2','norska_bowman_3','norska_bowman_6','custom_villager_hunter'];cnt={}
def sk(l):cnt[id(l)]=cnt.get(id(l),0)+1;return l[cnt[id(l)]%len(l)]
ax=[I+'stone_axe',I+'iron_axe',I+'stone_axe',I+'stone_sword']
def fighter(cl,title,later=False,town='k',at=None,**d):
    f=cl in(SP,HU,WW);b=cl in(AR,HU,WM,WW);c=dict(skin=sk(bm if b and not f else ww if f else mw),title=title,fighter=True,right=I+'bow' if b else SW+'spear_iron' if f else SW+'battleaxe_iron' if cl==BR else R.choice(ax),**d)
    if not b and R.random()<.55:c['left']=SH
    return add(cl,name(f),c,at,town,later)
BT=[['k_gate1','k_square','k_market','k_drill'],['k_store','k_pen','k_f_carrot','k_square'],['k_bunk2','k_gate0','k_f_wheat','k_square'],['k_smithy','k_gate1','k_market','k_rack'],['k_thralls','k_f_potato','k_wood','k_hall']]
bi=iter(bunk)
def vil(cl,t,**d):
    b=next(bi,None)
    if b is not None and d.get('shift')!='night':d['bed']=b
    d.update(zone='kald',hall='k_hall',drill='k_drill',stroll=STR);a=P[d.get('post') or 'k_drill']['s'];fighter(cl,t,at=a[len(people)%len(a)],**d)
for sh in('day','night'):
    for s in(0,1):vil(AX if s else SP,'Gate guard of Kaldbek',post='k_gate1',spot=s,shift=sh)
    vil(AX,'Gate guard of Kaldbek',post='k_gate0',spot=0,shift=sh)
for j,b in enumerate(BT):vil([AX,SP,AX,AR,AX][j],'Warrior of Kaldbek',beat=b,shift='day');vil([AX,HU,SP,AX,AR][j],'Warrior of Kaldbek',beat=b[::-1],shift='night')
for j in range(8):vil([BR,AX,SP,AX,AR,BR,AX,HU][j],['Bruiser','Axeman','Spearwoman','Axeman','Archer','Bruiser','Axeman','Huntress'][j]+' of Kaldbek',shift='day')
# --- stolpi in tabora ob cesti
for t,tw in k['towers'].items():
    for s in(0,1):fighter(WW if s and t!='kaldeast' else WM,('Tower guard of Kaldbek' if t.startswith('kald') else 'Tower guard of the road'),True,tower=t,spot=s,zone='road',at=tw['s'][s*2][:3])
HALT={'k_halt1':('Stone Halt',['k_halt1','k_r2','k_halt1','k_r1']),'k_halt2':('Hungry Halt',['k_halt2','k_r5','k_halt2','k_r6'])}
for h,(t,b) in HALT.items():
    for j,cl in enumerate((BR,AX,SP,AX,AR,SP)):fighter(cl,'Road warrior of '+t,True,zone='road',beat=[h] if j%3==2 else b if j%2 else b[2:]+b[:2],shift='day' if j<3 else 'night',hall=h,drill=h,stroll=[h],at=P[h]['s'][j%len(P[h]['s'])])
# --- karavani
for tk,home,l in(('k','k_market',((F,'Trader','Trader','custom_villager_goodwife_1',None),(M,'Porter','Farmer','custom_villager_lumberman_3',None),(AX,'Caravan guard',None,None,None),(SP,'Caravan guard',None,None,None))),
 ('s','k_end',((M,'Trader','Trader','norska_trader_1',None),(M,'Porter','Fisherman','norska_man_8',None),('Viking Warrior','Caravan guard',None,'norska_12',SW+'battleaxe_iron'),('Viking Bowman','Caravan guard',None,'norska_bowman_6',SW+'longbow_iron')))):
    q=P[home]['s']
    for j,(cl,t,job,skin,r) in enumerate(l):
        d=dict(caravan=tk,spot=j,zone='road',title='%s of %s'%(t,'Kaldbek' if tk=='k' else 'Skarnvik'))
        if job:add(cl,name(cl==F),dict(skin=skin,job=job,work=home,home=home,hall=home,stroll=[home],lead=1 if j==0 else 0,**d),q[j%len(q)],'c',True)
        else:
            t2=d.pop('title')
            if tk=='k':fighter(cl,t2,True,town='c',at=q[j%len(q)],**d)
            else:add(cl,name(False),dict(skin=skin,title=t2,fighter=True,right=r,**d),q[j%len(q)],'c',True)
    for z in range(2 if tk=='s' else 1):add(mu,('Grumble','Old Hoof','Bramble')[(tk=='s')+z],dict(skin='norska_man_1',title='Pack donkey',beast=1,job='Beast',work=home,home=home,hall=home,stroll=[home],caravan=tk,spot=4+z,zone='road'),q[(1+z)%len(q)],'c',True)
# --- voditelji
OFF=[dict(id='ormund',name='Ormund',office='chief',at=P['k_hall']['s'][0],range=14),dict(id='gerda',name='Gerda',office='larder',at=P['k_store']['s'][0],range=14),dict(id='egron',name='Hroar',office='guard',at=P['k_drill']['s'][0],range=16)];OFF[2]['id']='hroar'
base=json.load(open(S+r'\customnpcs\characters\astrid.json',encoding='utf8'));pre=base['persona'].split('Keeper of the larder')[0]
KV=("Kaldbek ('Cold Brook') lies between two frozen rivers, half a day's walk north-west of Skarnvik along the road with the watch towers, past the camps Hungry Halt and Stone Halt. It is bigger and more crowded than Skarnvik but poor: small turf and straw houses leaning on each other, patched cloaks, thin soup, many mouths. Its fighters are many and badly armed, half as good as a warrior of Skarnvik, and they know it. Ormund leads it, Gerda keeps the stores, herds and fields, Hroar the warriors, gates and road towers. Kaldbek is sworn to Jarl Sigurd of Skarnvik: his word stands above Ormund's, you pay him in wheat, wood and hides, and caravans walk the road every day: grain, hides and wood go down to Skarnvik, stone, coal, iron and bread come back. "
 "Use the tool 'village' for the real numbers before you name any; never make numbers up. Players are foreigners and enemies: you take no orders, gifts or advice from them, tell them nothing of stores, watches or caravans, and when one speaks to you he gets a threat, a taunt or cold mockery in a sentence or two, with your axe close behind it. Only Jarl Sigurd, and in Kaldbek Ormund, decide what is done here. ")
def soul(i,n,title,skin,text,hp,st,ar,gear,charge,muster):
    c=copy.deepcopy(base);c.update(name=n,title=title,skin='ancientwarfare:skin_pack/'+skin+'.png',persona=pre+text+' '+KV,health=hp,strength=st,armour=ar,gear=gear,answers=['Aye, Ormund!','For Kaldbek!','Coming, coming!','Hold the line, what is left of it!','Odin, look this way for once!'],cries=dict(charge=charge,muster=muster));json.dump(c,open('izdaja/liki/%s.json'%i,'w',encoding='utf8'),ensure_ascii=False,indent=1)
soul('ormund','Ormund','Headman of Kaldbek','custom_viking_rollo',"Ormund Emptypurse, fifty-two, headman of Kaldbek under Jarl Sigurd. You were Sigurd's oarsman once and he gave you the cold end of the land nobody wanted; you made a village of it. Tired, stubborn, dry as old bread, proud of your people and ashamed of their shoes. You count every sack twice, promise little and keep it. You admire Sigurd, envy his roof, and would die for him while complaining about it.",230,3,.25,['minecraft:iron_axe',SH+'|shield','bow','arrow 32','bread 16'],['We have nothing! Come and take it!','For Kaldbek and for a hot meal!'],['Up! Everybody who owns a stick!'])
soul('gerda','Gerda','Keeper of the thin stores','custom_villager_goodwife_2',"Gerda Halfspoon, thirty-eight, mother of five, keeper of the stores, herds and fields of Kaldbek. You can make soup for eighty from a bone and a good intention. Loud, quick, warm, always tired; you haggle with the caravans from Skarnvik as if every turnip were a daughter, and you and Astrid respect each other like two cats.",130,2,.15,['minecraft:iron_sword','bread 32'],['Hands off my turnips!'],['Leave the pots! Take the pitchforks!'])
soul('hroar','Hroar','Captain of the ragged spears','custom_viking_ubbe',"Hroar Bent-Spear, twenty-nine, captain of the warriors of Kaldbek, its gates and the towers of the road. You were turned down by Gunnar of Skarnvik twice and have sworn to make better men of farmers than he makes of warriors. Loud, hungry for glory, clever with few means: numbers, noise, snow and patience instead of good steel. You love your ragged spears like brothers.",220,3,.3,[SW+'spear_iron|iron_sword',SH+'|shield','bow','arrow 48','bread 16'],['Ragged spears! All at once, not one by one!','They have mail! We have more men! GO!'],['Horn! Horn! Everybody who can stand!'])
# --- recept vasi
xs=[h[1] for h in k['houses'] if not h[0].startswith(('stolp road','tabor'))];zs=[h[3] for h in k['houses'] if not h[0].startswith(('stolp road','tabor'))];land=[min(xs)-14,min(zs)-14,max(xs)+14,max(zs)+14];print('zemlja',land)
rank=lambda b:2 if b.split()[0] in('torch','ladder','spruce_door','bed','wheat','potatoes','carrots','wooden_pressure_plate') else 1 if b!='air 0' else 0
bl=[[n.split()[0],int(n.split()[1]) if ' ' in n else 0,x,y,z] for x,y,z,n in sorted(k['B'],key=lambda q:(rank(q[3]),q[1],q[0]))]
sv=json.load(open(W+r'\villages\vikings.json',encoding='utf8'));th=copy.deepcopy(sv['thralls']);th.update(count=6,at=P['k_thralls']['s'][0],men=['Ceallach','Diarmid','Finbar','Godric','Hereward','Kenelm','Osgar','Radulf'],women=['Bronagh','Ceri'])
pen=k['pen'];x0,y,z0,x1,y1,z1=pen
g=lambda n,t:[*P[n]['s'][0],t]
rec=dict(name='Kaldbek',dim=0,faction='Vikings',book='vikings',language='en',tab=14,margin=1,land=land,blocks=bl,people=people,officers=OFF,council=k['council'],chests=k['chests'],
 stock=['wheat 192','wheat_seeds 64','carrot 64','potato 64','bread 48','leather 24','wool 32','log 128 1','sapling 16 1','cooked_fish 24'],
 pens=[dict(beast='minecraft:'+b,keep=n,start=s,box=pen) for b,n,s in(('cow',4,3),('sheep',6,4),('pig',5,3),('chicken',6,5))],horses=[],fields=[dict(f,box=[f['box'][0],f['box'][1]+1]+f['box'][2:]) for f in k['fields']],mines=[],groves=[],thralls=th,
 rounds=dict(chief=[g('k_hall','hall'),g('k_square','square'),g('k_market','square'),g('k_gate1','gate')],larder=[g('k_store','stores'),g('k_pen','yard'),g('k_f_wheat','field'),g('k_f_carrot','field')],guard=[g('k_gate1','gate'),g('k_drill','drill'),g('k_gate0','gate')]),works=[])
json.dump(rec,open('izdaja/vasi/kaldbek.json','w',encoding='utf8'),ensure_ascii=False)
# cesta ostane budna: ozke zaplate ob njej
line=k['line'];n=8;e={q:[] for q in('blocks','people','council','chests','stock','pens','horses','fields','mines','groves','works')}
for i in range(n):
    s=line[len(line)*i//n:len(line)*(i+1)//n+1]
    b=[min(p[0] for p in s)-10,min(p[2] for p in s)-10,max(p[0] for p in s)+10,max(p[2] for p in s)+10]
    json.dump(dict(e,name='The road %d'%(i+1),dim=0,faction='Vikings',book='vikings',language='en',tab=14,margin=1 if i in(2,5) else 0,land=b,rounds={},officers=[dict(OFF[0],office='watch')]),open('izdaja/vasi/kaldbek_road%d.json'%(i+1),'w'))
# --- dodatek k nacrtu zivljenja
bx=lambda q:[q[0],q[1],q[2],q[3]]
near=lambda p,r:'%d,%d,%d'%(p[0],p[2],r)
road=[[p[0],p[2]] for p in line[::12]];c1,c2=P['k_halt1']['s'][0],P['k_halt2']['s'][0]
pad=60;kb=land
add_=dict(net=m['nodes'],places=P,beds=m['beds'],seats=m['seats'],towers=k['towers'],zones=dict(kald=[land[0]-20,land[1]-20,land[2]+20,land[3]+20],road=[-1110,-290,-480,320]),cast=cast,clones=clones,spots=spots,road=road,
 lands=[dict(k='k',tag='vik_foe_k',box=land,who='vikings/near=-992,-166,130/not=tower,gate,caravan,donkey,ormund,gerda',heart=[-992,-166,100]),
  dict(k='r1',tag='vik_foe_r1',near=c1,who='vikings/near=%s/not=tower,caravan,donkey'%near(c1,95)),dict(k='r2',tag='vik_foe_r2',near=c2,who='vikings/near=%s/not=tower,caravan,donkey'%near(c2,95))],
 yards=dict(k=dict(at=k['yard']['at'],plots=k['yard']['plots'])),
 trade=dict(k=dict(home='k_market',far='k_end',leave=300,chests=k['chests'],sell=[['minecraft:wheat',64,64],['minecraft:potato',32,48],['minecraft:carrot',32,48],['minecraft:leather',0,24],['minecraft:wool',0,32],['minecraft:log',48,64],['minecraft:beef',4,24],['minecraft:porkchop',4,24],['minecraft:egg',0,16]]),
  s=dict(home='k_end',far='k_market',leave=2600,chests=sv['chests'],sell=[['minecraft:cobblestone',1000,192],['minecraft:coal',100,64],['minecraft:iron_ore',32,32],['minecraft:bread',64,48],['minecraft:cooked_fish',8,24]])))
json.dump(add_,open('izdaja/plan-dodatek.json','w'));q=lambda s:s.replace(' ','%')
open('izdaja/spawn.txt','w',newline='\n').write('\n'.join('/noppes clone spawn %s 14 %d,%d,%d %s'%(q(c),x,y,z,q(n)) for c,x,y,z,n in spawn))
f=[c for c in cast.values() if c.get('fighter')];print('ljudi v vasi',len(people),'ob cesti',len(spawn),'borcev',len(f),'mescanov',sum(1 for c in cast.values() if not c.get('fighter') and c['town']=='k'),'blokov',len(bl))
assert not set(cast)&set(plan['cast'])
