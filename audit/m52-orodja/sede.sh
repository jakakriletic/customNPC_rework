# m52-sede.sh: Norman je ravno takrat, ko ni na tleh; nato ga poklicemo: ali hodi sede?
cd /c/Users/jakak/Desktop/customNPC_rework/.overnight/m27-gradnja; J=Jed$(date +%M%S); X=audit/m31-orodja/do.sh; K=../m27-streznik
/c/Users/jakak/AppData/Local/Programs/Python/Python314/python.exe -X utf8 - $J <<'P'
import json
d='../m27-streznik/customnpcs/characters/';c=json.load(open(d+'norman.json',encoding='utf8'))
import sys;c['name']=sys.argv[1];c['pastimes']={k:0 for k in ('look','stroll','view','fire','inspect','drill','whet','chat','study','rest','sleep')};c['pastimes']['eat']=100
json.dump(c,open(d+'jedec.json','w',encoding='utf8'),ensure_ascii=False,indent=1)
P
sha256sum $K/mods/CustomNPCs-Rework*.jar | cut -c1-12
bash $X 3 - xxxx "rwdiag player jakakriletic join 716 262 creative" "gamerule doMobSpawning false" "soul reload" "time set 3000" "tp @e[name=Norman] -93 68 1028" "tp @e[name=Gorgon] 760 100 300" "tp @e[type=customnpcs:customnpc,x=704,y=77,z=262,r=60] -93 68 1028"
bash $X 1 - xxxx "fill 703 76 261 705 80 263 minecraft:barrier" "fill 704 76 262 704 78 262 minecraft:air" "soul new jedec 704 76 262" "soul lord $J jakakriletic"
A=$(stat -c %s $K/tek.log)
bash $X 1 - xxxx "rwdiag player $J watch 75" "rwdiag player $J own bread 16" "tp jakakriletic 716 77 262" "effect @e[name=$J] minecraft:levitation 70 0 true"
bash $X 50 "jem pose 1" xxxx "rwdiag player jakakriletic say $J, be free here."
bash $X 9 - xxxx "tp jakakriletic 724 77 254" "fill 703 76 261 705 80 263 minecraft:air" "effect @e[name=$J] clear"
bash $X 12 - xxxx "rwdiag player jakakriletic say $J, come here."
tail -c +$A $K/tek.log | grep -aE "RWTEST [0-9]+s $J|RWSOUL jedec.*move" | sed -E 's/^\[([0-9:]+)\].{0,90}RW/\1 RW/' | cut -c1-170
