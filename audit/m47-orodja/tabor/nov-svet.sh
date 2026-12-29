# nov-svet.sh : the stopped test server gets the land and the Vikings of the live world as they are now, the new JAR and the new files (camp, towers)
O=/c/Users/jakak/Desktop/customNPC_rework/.overnight; L=/c/Users/jakak/Desktop/Servers/novadvantura; K=$O/vik-streznik; J=CustomNPCs-Rework-1.12.2-with-VariedCommodities-21Nov19.jar
netstat -ano | grep -q "25897.*LISTENING" && { echo "server runs"; exit 1; }
for x in -2 -1 0 1; do for z in -1 0 1; do f=r.$x.$z.mca; [ -f $L/world/region/$f ] && cp $L/world/region/$f $K/svet/region/$f; done; done
cp $L/world/data/rwarmies.dat $L/world/data/rwsmart_teams.dat $K/svet/data/
for d in villages slaves souls scripts clones; do rm -rf $K/svet/customnpcs/$d; cp -r $L/world/customnpcs/$d $K/svet/customnpcs/$d; done; cp $L/world/customnpcs/factions.dat $K/svet/customnpcs/
rm -f $K/mods/CustomNPCs-Rework*.jar; cp $O/vik-izdaja/dev/build/libs/koncni/$J $K/mods/
cp $L/customnpcs/characters/*.json $K/customnpcs/characters/
[ -n "$STAR" ] && cp $L/mods/$J $K/mods/ || bash $O/tabor/datoteke.sh $K $K/svet
