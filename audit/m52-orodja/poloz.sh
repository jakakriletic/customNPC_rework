# poloz.sh <server folder>: Gorgon's files to a server; then /rwcreature reload, /soul reload, /soul new gorgon x y z, /soul lord Gorgon <player>, /rwrig apply Gorgon gorgon.rig.json
H=$(cd "$(dirname "$0")/../.."; pwd)/rig_src/examples/creatures; D=$1/customnpcs
mkdir -p $D/creatures/gorgon $D/rigs
/c/Users/jakak/AppData/Local/Programs/Python/Python314/python.exe -X utf8 - "$(cygpath -m $H)" <<'P'
import json,sys
h=sys.argv[1]
json.dump({"model":"gorgon","idle":"idle","walk":"walk","hurt":"hurt","death":"death","script":open(h+'/gorgon/script.js',encoding='utf8').read().split('\n')},open(h+'/gorgon-dress.rig.json','w',encoding='utf8',newline='\n'),ensure_ascii=False,indent=0)
P
cp $H/gorgon/* $D/creatures/gorgon/; cp $H/gorgon-dress.rig.json $D/rigs/gorgon.rig.json; cp $H/gorgon-character.json $D/characters/gorgon.json
