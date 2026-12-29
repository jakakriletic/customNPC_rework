# datoteke.sh <server> <world> : the files of the camp into a server (towers come after the founding of the camp: stolpi.sh)
O=/c/Users/jakak/Desktop/customNPC_rework/.overnight; T=$O/vik-gradnja/tools/clones/vikings; C=$2/customnpcs
cp $T/viking_life.js $T/viking_text.js $O/tabor/js/viking_plan.js $C/scripts/ecmascript/
[ -n "$LOGP" ] && sed -i 's/"jarl":"Sigurd"/"log":'$LOGP',&/' $C/scripts/ecmascript/viking_plan.js
cp $O/tabor/kloni/Viking\ Watch*.json $C/clones/14/
cp $O/tabor/vas/villages/wolfgard.json $C/villages/
cp $O/tabor/vas/characters/halvdan.json $1/customnpcs/characters/; cp $O/tabor/vas/realm/vikings.json $1/customnpcs/realm/
