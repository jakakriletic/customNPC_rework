# postavi.sh: Kaldbek na zivi streznik (kopija, kloni, liki, zivljenje, recept)
N=/c/Users/jakak/Desktop/Servers/novadvantura; V=$N/world/customnpcs; G=../vik-gradnja; PY=/c/Users/jakak/AppData/Local/Programs/Python/Python314/python.exe; MC="bash ../scit47/mc.sh run"
[ -e $V/villages/kaldbek.json ] && { echo "ze stoji"; exit 1; }
B=kopija-$(date +%H%M%S); mkdir -p $B; cp $V/scripts/ecmascript/viking_*.js $V/villages/*.json $N/customnpcs/realm/vikings.json $N/customnpcs/characters/{sigurd,astrid,torsten,gunnar,ylva,halvdan}.json $B/; mkdir -p $B/region; cp $N/world/region/r.-{1,2,3}.{-1,0}.mca $B/region/
cp izdaja/kloni/*.json $V/clones/14/; cp izdaja/liki/*.json $N/customnpcs/characters/
$PY - <<'P'
import json
N=r'C:\Users\jakak\Desktop\Servers\novadvantura';p=N+r'\customnpcs\realm\vikings.json';r=json.load(open(p,encoding='utf8'))
r['story']['Kaldbek']="The poor sister village, half a day's walk north-west along the road: some three dozen turf and straw longhouses round a market and a well, many mouths, thin soup. Ormund leads it, sworn to Jarl Sigurd; Gerda keeps its stores, Hroar its many ragged warriors, half as good as those of Skarnvik."
r['story']['The road']="It runs from the market of Skarnvik over the fjord bridge north-west to Kaldbek, with four watch towers and two camps, Hungry Halt and Stone Halt. Every day a caravan of each village walks it: grain, hides and wood to Skarnvik; stone, coal, iron and bread to Kaldbek."
json.dump(r,open(p,'w',encoding='utf8'),ensure_ascii=False,indent=1)
for n in('sigurd','astrid','torsten','gunnar','ylva','halvdan'):
    p=N+r'\customnpcs\characters\%s.json'%n;c=json.load(open(p,encoding='utf8'));t=" The poor sister village Kaldbek, north-west along the road with the watch towers, is sworn to Jarl Sigurd; its headman Ormund answers to him, and caravans go between you every day."
    if 'Kaldbek' not in c['persona']:c['persona']=c['persona'].rstrip()+t;json.dump(c,open(p,'w',encoding='utf8'),ensure_ascii=False,indent=1)
V=N+r'\world\customnpcs\scripts\ecmascript\viking_plan.js';head,_,b=open(V,encoding='ascii').read().partition('var PLAN = ');q=json.loads(b.rstrip().rstrip(';'));a=json.load(open('izdaja/plan-dodatek.json'))
for k,v in a.items():
    if isinstance(v,dict) and k in q:q[k].update(v)
    elif k in('beds','seats'):q[k]+=v
    else:q[k]=v
open(V,'w',encoding='ascii',newline='\n').write(head+'var PLAN = '+json.dumps(q,separators=(',',':'))+';\n')
P
cp $G/tools/clones/vikings/viking_{life,text}.js $V/scripts/ecmascript/; node --check $V/scripts/ecmascript/viking_plan.js || exit 1
$MC "/soul reload" "/noppes script reload" | tail -2; cp izdaja/vasi/kaldbek.json $V/villages/; $MC "/rwvillage load" | grep -i kald
