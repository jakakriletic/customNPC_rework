// Prizor: 20 legionarjev s sciti na tleh, 10 wingsuit lokostrelcev nad njimi; letalce ubijam v zraku. Snemanje + dnevnik zvokov.
import fs from 'fs';const o=[],L=s=>o.push(s),it=(s,id)=>`{Slot:${s}b,id:"minecraft:${id}",Count:1b}`;
L('!load QA Letalci');L('!wait 60');
for(const s of ['/kill @e[type=customnpcs:customnpc]','/rwarmy remove legija','/rwarmy remove letalci','/time set 5000','/gamerule doDaylightCycle false','/gamerule doMobSpawning false','/weather clear 1000000','/gamerule commandBlockOutput false','/gamerule sendCommandFeedback true','/gamemode spectator'])L(s);
const squad=(n,x,z,tag,army)=>{L(`!ground ${x} ${z}`);L('!wait 10');for(let i=0;i<n;i++)L('/summon customnpcs:customnpc ~ ~ ~');L('!wait 10');L(`/entitydata @e[type=customnpcs:customnpc,r=6] {${tag}}`);L(`/rwarmy create ${army}`);L('!wait 5');L(`/rwarmy assign ${army} @e[type=customnpcs:customnpc,r=6]`)};
squad(20,-215,400,`Tags:["legija"],Armor:[${it(0,'iron_helmet')},${it(1,'iron_chestplate')},${it(2,'iron_leggings')},${it(3,'iron_boots')}],Weapons:[${it(0,'iron_sword')},${it(2,'shield')}],FactionID:0,AttackOtherFactions:1b,ShowName:1,MaxHealth:2000,Health:2000f,AttackStrenght:5,AggroRange:40,SpawnCycle:3`,'legija');
squad(10,-190,400,`Tags:["letalec"],Armor:[${it(0,'leather_helmet')},${it(1,'leather_chestplate')},${it(2,'leather_leggings')},${it(3,'leather_boots')}],Weapons:[${it(0,'bow')},${it(1,'arrow')}],FactionID:2,AttackOtherFactions:1b,ShowName:1,MaxHealth:400,Health:400f,AttackStrenght:3,AggroRange:60,MaxFiringRange:40,Accuracy:70,FireRate:30,SpawnCycle:3`,'letalci');
L('/rwair wingsuit 6');L('!hud 0');L('!cam -205 82 432 180 -10 10');L('!look -205 84 400');L('!wait 20');L('!rec letalci 30');
for(let i=0;i<14;i++){L('!wait 40');L('/rwair info');L('/rwbattle')}
for(let i=0;i<10;i++){L('!echo ubijam');L('/kill @e[type=customnpcs:customnpc,tag=letalec,c=1]');L(i==3||i==6?'!shot padec'+i:'!wait 1');L('!wait 45');L('/rwair info')}
L('!wait 200');L('!shot konec');L('!rec stop');L('!wait 40');L('!quit');
fs.writeFileSync(process.argv[2],o.join('\n')+'\n');
