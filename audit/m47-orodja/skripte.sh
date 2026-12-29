# skripte.sh : makes the clones and scripts anew and puts them into the test server, with the report in the log
X=$(cd "$(dirname "$0")" && pwd); SP=${SP:?folder with the scan}; T=$X/../../tools/clones/vikings; J=$X/../../../vik-streznik/svet/customnpcs
/c/Users/jakak/AppData/Local/Programs/Python/Python314/python.exe $T/make_vikings.py $SP $SP/out/14 $SP/out/js || exit 1
sed -i -e '$a\' $SP/out/js/cast.txt; bash $X/naseli.sh $SP/out/js/cast.txt > $SP/spawn.txt
cp $SP/out/14/*.json $J/clones/14/; cp $SP/out/js/viking_{life,text}.js $J/scripts/ecmascript/; sed 's/"jarl":"Sigurd"/"log":400,&/' $SP/out/js/viking_plan.js > $J/scripts/ecmascript/viking_plan.js
