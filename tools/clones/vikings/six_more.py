# six_more.py <server folder> : six more people of Skarnvik into viking_plan.js (30 Dec 2026); prints the commands that bring them into the world
import json,sys
F=sys.argv[1]+'/world/customnpcs/scripts/ecmascript/viking_plan.js'
head,_,b=open(F,encoding='ascii').read().partition('var PLAN = ');q=json.loads(b.rstrip().rstrip(';'))
W='spartanweaponry:'
N={'Haldor Stormhand':('Viking Warrior',{'skin':'custom_adventurer_norska_warrior_1','title':'Warrior','fighter':True,'right':W+'battleaxe_iron','left':'customnpcs:lotr/shield_dunland','beat':['square','crossroad','southgate','farmyard','market'],'shift':'day'},(-484,70,205)),
'Brynja Ravenhelm':('Viking Shieldmaiden',{'skin':'custom_viking_princess','title':'Shieldmaiden','fighter':True,'right':'customnpcs:lotr/sword_rohan','left':'customnpcs:lotr/shield_rohan','beat':['gate','smithyyard','crossroad','square','halldoor'],'shift':'night'},(-486,70,203)),
'Torbjorn Elkslayer':('Viking Bowman',{'skin':'norska_bowman_5','title':'Bowman','fighter':True,'right':W+'longbow_iron','post':'wallwest','spot':0,'shift':'day'},(-482,70,207)),
'Sigrid Goldbraid':('Viking Woman',{'skin':'norska_noblewoman','title':'Mead-keeper','job':'Mead-keeper','work':'hall'},(-486,70,207)),
'Arnfinn Hammerhand':('Viking Man',{'skin':'norska_man_5','title':'Smith','job':'Smith','work':'stonesmithy','right':'magistuarmory:blacksmith_hammer'},(-482,70,203)),
'Eskil Barleyhand':('Viking Man',{'skin':'norska_man_7','title':'Farmer','job':'Farmer','work':'field','right':'minecraft:iron_hoe'},(-484,70,208))}
for n,(c,d,p) in N.items():
    assert n not in q['cast'],n
    for k in ('work','post'):assert k not in d or d[k] in q['places'],d
    for k in d.get('beat',[]):assert k in q['places'],k
    q['cast'][n]=d;q['clones'][n]=c;q['spots'][n]=list(p)
    print('/noppes clone spawn %s 14 %d,%d,%d %s'%(c.replace(' ','%'),p[0],p[1]-1,p[2],n.replace(' ','%')))
open(F,'w',encoding='ascii',newline='\n').write(head+'var PLAN = '+json.dumps(q,separators=(',',':'))+';\n')
