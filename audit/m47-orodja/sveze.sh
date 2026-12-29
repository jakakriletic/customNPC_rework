# sveze.sh : stopped test server -> the land of the live world as it is, new JAR, village files (SP = scratchpad with out/)
O=/c/Users/jakak/Desktop/customNPC_rework/.overnight; K=$O/vik-streznik; L=/c/Users/jakak/Desktop/Servers/novadvantura; J=CustomNPCs-Rework-1.12.2-with-VariedCommodities-21Nov19.jar
if [ "$1" != jar ]; then for x in -2 -1 0 1 2; do for z in -2 -1 0 1 2; do f=r.$x.$z.mca; [ -f $L/world/region/$f ] && { rm -f $K/svet/region/$f; cp $L/world/region/$f $K/svet/region/$f; }; done; done
cp $L/world/customnpcs/factions.dat $K/svet/customnpcs/; rm -f $K/svet/customnpcs/villages/*.state.json $K/svet/customnpcs/slaves/* ; fi
rm -f $K/mods/$J; cp $O/vik-izdaja/dev/build/libs/koncni/$J $K/mods/
python=/c/Users/jakak/AppData/Local/Programs/Python/Python314/python.exe
(cd $SP; GROVE="$(cat grove.txt)" $python $O/vik-gradnja/tools/clones/vikings/make_village.py out/js/cast.txt sneg.txt out/vas)
mkdir -p $K/svet/customnpcs/villages $K/customnpcs/characters $K/customnpcs/realm; cp $SP/out/vas/villages/* $K/svet/customnpcs/villages/; cp $SP/out/vas/characters/* $K/customnpcs/characters/; cp $SP/out/vas/realm/* $K/customnpcs/realm/
