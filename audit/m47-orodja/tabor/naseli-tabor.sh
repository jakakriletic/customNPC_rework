# naseli-tabor.sh <kopija|zivo> : settles the camp and both towers on a running server; nothing that exists is overwritten except the three Viking scripts and their realm file (backup first)
O=/c/Users/jakak/Desktop/customNPC_rework/.overnight; cd $O; M=$1; U="bash tabor/ukaz.sh $M"; P=/c/Users/jakak/AppData/Local/Programs/Python/Python314/python.exe
if [ $M = zivo ]; then K=/c/Users/jakak/Desktop/Servers/novadvantura; W=$K/world; else K=$O/vik-streznik; W=$K/svet; fi; C=$W/customnpcs; V=$C/villages; LG=$K/logs/CustomNPCs-latest.log; [ $M = kopija ] && LG=$K/tek.log
[ -e $V/wolfgard.json ] && { echo "Wolfgard is there already"; exit 1; }
B=$O/tabor/kopija-$M-$(date +%H%M%S); mkdir -p $B; cp $C/scripts/ecmascript/viking_*.js $V/*.json $W/data/rwsmart_teams.dat $B/; cp $K/customnpcs/realm/vikings.json $B/realm-vikings.json
A=$(stat -c %s $LG); LOGP=$LOGP bash tabor/datoteke.sh $K $W; mkdir -p $C/clones/14; cp "tabor/Viking Herald.json" $C/clones/14/
$U "noppes clone spawn Viking%Herald 14 -484,70,205" "soul reload" "rwvillage load"
for i in $(seq 60); do tail -c +$A $LG | grep -aq "Wolfgard is founded" && break; sleep .5; done; rm -f "$C/clones/14/Viking Herald.json"
for i in $(seq 180); do [ -s $V/wolfgard.state.json ] && break; sleep .5; done; sleep 1
$P tabor/stolpi.py $W || exit 1; $U "rwvillage load"; sleep 3
mapfile -t L < tabor/spawn.txt; $U "${L[@]}"; sleep 4; $U "rwvillage list" "smart list"
tail -c +$A $LG | grep -aE "RWVILLAGE.*(founded|no |not |stumbled)|herald|VIKINGS war" | cut -c1-200
