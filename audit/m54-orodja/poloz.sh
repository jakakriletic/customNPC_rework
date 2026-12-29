# poloz.sh <server folder>: Bjarngrim to a server; then /rwcreature reload, /soul reload, /soul new bjarngrim x y z, /rwrig apply Bjarngrim bjarngrim.rig.json
H=$(cd "$(dirname "$0")/../.."; pwd)/rig_src/examples/creatures; D=$1/customnpcs
mkdir -p $D/creatures/bjarngrim $D/rigs
/c/Users/jakak/AppData/Local/Programs/Python/Python314/python.exe -X utf8 - "$(cygpath -m $H)" <<'P'
import json,sys
h=sys.argv[1]
json.dump({"model":"bjarngrim","idle":"idle","walk":"walk","hurt":"hurt","death":"death","scale":1.22,"script":open(h+'/bjarngrim/script.js',encoding='utf8').read().split('\n')},open(h+'/bjarngrim-dress.rig.json','w',encoding='utf8',newline='\n'),ensure_ascii=False,indent=0)
P
cp $H/bjarngrim/* $D/creatures/bjarngrim/; cp $H/bjarngrim-dress.rig.json $D/rigs/bjarngrim.rig.json; cp $H/bjarngrim-character.json $D/characters/bjarngrim.json
