# znova.sh <rage> <hunger>: puts the newest script on Gorgon of the test server, loud and already in this mood
PY="/c/Users/jakak/AppData/Local/Programs/Python/Python314/python.exe -X utf8"; D=../m27-streznik
bash audit/m52-orodja/poloz.sh $D; $PY audit/m52-orodja/glasno.py $D
$PY - $1 $2 <<'P'
import json,sys
p='../m27-streznik/customnpcs/rigs/gorgon.rig.json';d=json.load(open(p,encoding='utf8'))
d['script']=[l.replace("rage = 0, nextFit","rage = %s, nextFit"%sys.argv[1]).replace("hunger = 40","hunger = %s"%sys.argv[2]).replace("if (d.has('hunger'))","if (false)") for l in d['script']];json.dump(d,open(p,'w',encoding='utf8'))
P
