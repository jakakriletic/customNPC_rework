# M37: bash npc.sh : NPC-ji z minigunoma streljata na igralca, pogled od strani (namenski streznik m37-streznik, klient m37-klient)
cd "$(dirname "$0")/../../.."; T=m37-gradnja/audit/m37-orodja
node -e "
const fs=require('fs');
const npc=(x,z,f,w,hp,name,a)=>{const e='cmd entitydata @e[type=customnpcs:customnpc,x='+x+',y=4,z='+z+',r=1] ';return ['cmd summon customnpcs:customnpc '+x+' 4 '+z,'wait 6',e+'{Name:\"'+name+'\",FactionID:'+f+',AttackOtherFactions:1b,MaxHealth:'+hp+',Health:'+hp+'f,AggroRange:30}','wait 3',e+'{Accuracy:95,minDelay:5,maxDelay:10,FireRate:5,ShotCount:4,MovementType:0,MaxFiringRange:30}','wait 3',...(w?[e+'{Weapons:[{Slot:0b,id:\"customnpcs:'+w+'\",Count:1b,Damage:0s}]}','wait 3']:[])]};
const o=['wait 80','cmd gamemode 1','cmd gamerule doDaylightCycle false','cmd gamerule doMobSpawning false','cmd time set 5000','cmd kill @e[type=!player]','cmd clear','cmd tp @p 0 4 0 -90 0','wait 10','cmd effect @p resistance 1000 5 true',...npc(1,4,2,'laser_minigun',400,'Laser',''),...npc(1,-4,2,'automatic_peacemaker',400,'Mir',''),'gui off','view 1','look -90 0','wait 10','shot npc00','wait 5','shot npc01','cmd gamemode 0','wait 8'];
for(let i=2;i<12;i++)o.push('look -90 0','shot npc'+(i<4?'0'+i:(i<8?'1':'2')+i%4),'wait 9');
o.push('near','quit');fs.writeFileSync('$T/keys3.txt',o.join('\n')+'\n');"
rm -f m37-streznik/tek.log; (node m37-gradnja/audit/m27-orodja/paket.js streznik m37-streznik 8 > m37-streznik/node.log 2>&1 &)
for i in $(seq 100); do grep -q 'Done (' m37-streznik/tek.log 2>/dev/null && break; sleep 1; done
rm -f m37-klient/screenshots/*; node $T/igra.js m37-klient $T/keys3.txt 200 25937; echo stop > m37-streznik/ukazi
grep -v '^shot' m37-klient/qa/guns.txt; cd m37-klient/screenshots; a=();for i in 00 01 02 03 10 11 12 13 20 21 22 23;do a+=(-i gun-npc$i.png);done
ffmpeg -v error -y "${a[@]}" -filter_complex "$(for k in $(seq 0 11);do echo -n "[$k]scale=480:-1[s$k];";done)[s0][s1][s2][s3]hstack=4[a];[s4][s5][s6][s7]hstack=4[b];[s8][s9][s10][s11]hstack=4[c];[a][b][c]vstack=3" "$1"
