# cesta.sh: ko Kaldbek stoji: budne zaplate ob cesti, nato ljudje stolpov, taborov in karavan
N=/c/Users/jakak/Desktop/Servers/novadvantura; V=$N/world/customnpcs; PY=/c/Users/jakak/AppData/Local/Programs/Python/Python314/python.exe; MC="bash ../scit47/mc.sh run"
for i in $(seq 1 100); do grep -q '"ormund"' $V/villages/kaldbek.state.json && grep -q '"stage": [89]' $V/villages/kaldbek.state.json && break; sleep 4; done
cat $V/villages/kaldbek.state.json
[ -e $V/villages/kaldbek_road1.json ] && { echo "cesta ze je"; exit 1; }
$PY - <<'P' || exit 1
import json,shutil
V=r'C:\Users\jakak\Desktop\Servers\novadvantura\world\customnpcs\villages/';u=json.load(open(V+'kaldbek.state.json'))['officers']['ormund']
for i in range(1,9):
    shutil.copy('izdaja/vasi/kaldbek_road%d.json'%i,V);json.dump({'stage':8,'step':0,'council':0,'evening':0,'officers':{'ormund':u}},open(V+'kaldbek_road%d.state.json'%i,'w'))
P
$MC "/rwvillage load" | tail -15; sleep 8
mapfile -t A < izdaja/spawn.txt; $MC "${A[@]}" | tail -4
