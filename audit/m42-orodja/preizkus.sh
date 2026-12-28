# M42: bash preizkus.sh <slika mapa>: Teptač proti enemu in proti gruči, Mysterious Man z sovražniki tik ob sebi; vsak udarec se zapiše v dnevnik strežnika, slike iz pravega klienta
R=/c/Users/jakak/Desktop/customNPC_rework/.overnight; G=$R/m42-gradnja; S=$R/m37-streznik; K=$R/m37-klient; P=$G/rig_src/examples/creatures
C="/c/Users/jakak/curseforge/minecraft/Instances/Giga Advantura/customnpcs/clones/10/Teptač.json"
for d in $S $K; do cp ${JAR:-$R/m42-izdaja/dev/build/libs/koncni}/CustomNPCs*.jar $d/mods/; ls $d/mods | grep -ic '^customnpcs'; done
for m in $S $K; do for c in teptac mysterious_man; do [ -d $m/customnpcs ] && mkdir -p $m/customnpcs/creatures/$c && cp $P/$c/* $m/customnpcs/creatures/$c/; done; done
mkdir -p $S/ravno/customnpcs/clones/10
node $G/tools/qa/sovrazni-frakciji.mjs $(cygpath -m $S/ravno/customnpcs/factions.dat) barve
# le za štetje: vsak predvajan udarec v dnevnik
sed "s/^    Animators.of(npc).play(clip);/&\n    java.lang.System.out.println('UDAREC teptac ' + npc.getName() + ' ' + npc.getWorld().getTotalTime() + ' ' + clip);/" $P/teptac/script.js > $S/t.js
sed "s/^    npc.clearNavigation();/&\n    animation = { play: function (c) { java.lang.System.out.println('UDAREC mag x ' + now + ' ' + c + ' ' + gap(npc, e.target).toFixed(1)); Animators.of(npc).play(c); } };/" $P/mysterious_man/script.js > $S/customnpcs/creatures/mysterious_man/script.js
py -3 $G/audit/m42-orodja/klon.py "$(cygpath -m "$C")" "$(cygpath -m $S/t.js)" "$(cygpath -m $S/ravno/customnpcs/clones/10/Tep.json)"
node -e "
const o=['wait 80','cmd gamemode 1','cmd gamerule doDaylightCycle false','cmd gamerule doMobSpawning false','cmd time set 5000','cmd weather clear','cmd kill @e[type=!player]','cmd clear','cmd tp @p 9 6 -1 90 8','wait 10'];
const foe=(x,z,hp)=>{const e='cmd entitydata @e[type=customnpcs:customnpc,x='+x+',y=4,z='+z+',r=1,c=1] ';o.push('cmd summon customnpcs:customnpc '+x+' 4 '+z,'wait 5',e+'{MaxHealth:'+hp+'}','wait 2',e+'{Name:\"Foe\",FactionID:2,AttackOtherFactions:1b,MaxHealth:'+hp+',Health:'+hp+'f,AggroRange:30}','wait 2')};
o.push('cmd noppes clone spawn Tep 10 0,4,0 Sam','wait 10','shot a0','gui off','cmd entitydata @e[type=customnpcs:customnpc,name=Sam] {FactionID:0,AttackOtherFactions:1b}','shot a1');foe(0,-5,9000);
for(let i=0;i<40;i++)o.push('shot b'+String(i).padStart(2,'0'),'wait 9');
for(const [x,z] of [[4,3],[-4,3],[4,-3],[-4,-3],[0,5]])foe(x,z,9000);
for(let i=0;i<40;i++)o.push('shot c'+String(i).padStart(2,'0'),'wait 9');
if(!process.env.BREZ_MAGA){o.push('near','cmd kill @e[type=customnpcs:customnpc]','cmd tp @p 69 6 -1 90 8','wait 10','cmd rwcreature spawn mysterious_man 60 4 0','wait 10','cmd entitydata @e[x=60,y=4,z=0,r=2,type=!player] {FactionID:0,AttackOtherFactions:1b}');
foe(62,-3,9000);foe(58,-3,9000);foe(60,4,9000);
for(let i=0;i<60;i++)o.push('shot m'+String(i).padStart(2,'0'),'wait 9');}
o.push('near','quit');require('fs').writeFileSync(process.argv[1],o.join('\n')+'\n');" $(cygpath -m $G/audit/m42-orodja/keys.txt)
rm -f $S/tek.log; (cd $R && node $G/audit/m27-orodja/paket.js streznik m37-streznik 8 > $S/node.log 2>&1 &)
for i in $(seq 100); do grep -q 'Done (' $S/tek.log 2>/dev/null && break; sleep 1; done
rm -f $K/screenshots/gun-*; node $G/audit/m38-orodja/igra.js m37-klient $(cygpath -m $G/audit/m42-orodja/keys.txt) 300 25937; echo stop > $S/ukazi
grep -v '^shot' $K/qa/guns.txt | tail -30; grep -i 'unknown npc\|script.*error\|exception' $S/tek.log | sort | uniq -c | head
grep -o 'UDAREC.*' $S/tek.log | awk '{n[$2" "$5]++; if(!($2 in f))f[$2]=$4; l[$2]=$4} END{for(k in n)print k,n[k]; for(k in f)print k,"cas",(l[k]-f[k])/20,"s"}' | sort
