// node general.js <folder in .overnight> [men=40] [foes=30] [elite=20] [riders=6] [hp=20] [str=4] [sec=240 game seconds] [fast=4 as FAST of the server] [x=440] [z=200] [recruit] [plain, without a general] [kill=<second>] [umik=<second>] [place] [keep]
// A running streznik.js server: a general with his elite and an army against a chief with guards 200 blocks away. Prints the course of the battle.
const fs=require('fs'),path=require('path'),K=path.join(__dirname,'..','..','.overnight',process.argv[2]),o={men:40,foes:30,elite:20,riders:6,hp:20,str:4,sec:240,x:440,z:200};
for(const a of process.argv.slice(3)){const i=a.indexOf('=');if(i<0)o[a]=true;else o[a.slice(0,i)]=isNaN(a.slice(i+1))?a.slice(i+1):+a.slice(i+1);}
const F=+(o.fast||4),sleep=ms=>new Promise(r=>setTimeout(r,ms/F)),log=()=>fs.readFileSync(K+'/tek.log','utf8'),cmd=(...c)=>fs.appendFileSync(K+'/ukaz.txt',c.join('\n')+'\n');
const it=(s,id)=>`{Slot:${s}b,id:"minecraft:${id}",Count:1b,Damage:0s}`,A=[240,200];
const soldiers=(name,n,x,z,f,hp,str,bow,metal)=>{const w=Math.ceil(Math.sqrt(n)),l=[];for(let i=0;i<n;i++)l.push(`summon customnpcs:customnpc ${x+(i%w-(w>>1))*2} ${x<A[0]+90?82:90} ${z+((i/w|0)-(w>>1))*2} {Tags:["${name}","nov"]}`);
 const arm=['helmet','chestplate','leggings','boots'].map((p,i)=>it(i,metal+'_'+p)).join(',');
 l.push(`entitydata @e[tag=nov] {Name:"${name}",Armor:[${arm}],Weapons:[${it(0,bow?'bow':'iron_sword')}${bow?','+it(1,'arrow'):''}],FactionID:${f},AttackOtherFactions:1b,MaxHealth:900,Health:900f,AttackStrenght:${str},AggroRange:24,SpawnCycle:3${bow?',MaxFiringRange:28,Accuracy:70,FireRate:30':''}}`,`scoreboard players tag @e[tag=nov] remove nov`);return l;};
(async()=>{
 const from=log().length;
 cmd('smart remove g','smart remove oko','rwarmy remove legija','gamerule doMobSpawning false','gamerule keepInventory true');await sleep(1500);
 cmd(`smart new oko 1 ${o.x} 100 ${o.z}`,`smart new g ${o.elite} ${A[0]} 80 ${A[1]}`,'smart oko guard','smart g guard');await sleep(7000);cmd('kill @e[type=customnpcs:customnpc,tag=Vojak]','kill @e[type=customnpcs:customnpc,tag=Straza]','kill @e[type=customnpcs:customnpc,tag=Lokostrelec]','kill @e[type=customnpcs:customnpc,tag=Poglavar]');
 for(const [x,z] of [[o.x,o.z],[A[0]+10,A[1]+10]])for(const b of ['leaves','leaves2','log'])for(const y of [62,82])cmd(`fill ${x-18} ${y} ${z-18} ${x+18} ${y+19} ${z+18} air 0 replace ${b}`);await sleep(1500);
 cmd(...soldiers('Straza',o.foes-6,o.x,o.z,2,o.hp,o.str,false,'chainmail'),...soldiers('Lokostrelec',6,o.x+13,o.z,2,o.hp,3,true,'leather'),...soldiers('Poglavar',1,o.x+2,o.z,2,100,7,false,'golden'));
 if(o.men)cmd(...soldiers('Vojak',o.men,A[0]+10,A[1]+10,0,o.hp,4,false,'iron'));
 for(const g of ['iron_sword','iron_helmet','iron_chestplate','iron_leggings','iron_boots','shield','cooked_beef 16'])cmd('smart give g '+g);
 await sleep(3000);for(const [n,h] of [['Straza',o.hp],['Lokostrelec',o.hp],['Poglavar',100],['Vojak',o.hp]])cmd(`entitydata @e[tag=${n}] {MaxHealth:${h},Health:${h}f}`);if(!o.recruit&&!o.plain)cmd('rwarmy create legija faction:0','rwarmy assign legija @e[tag=Vojak]');await sleep(1500);
 cmd(`smart g cavalry`);await sleep(2500);
 cmd(...(o.plain?[]:o.recruit?['smart g general']:['smart g general','smart g general army legija']),`smart g raid ${o.place?o.x+' 79 '+o.z:'Poglavar'}${o.recruit||o.plain?' '+o.men:''}`);
 cmd('smart remove oko');
 const t0=Date.now();let seen=from,nt=0,tick=[],done=0;
 while((Date.now()-t0)*F/1000<o.sec){await sleep(1000);const s=Math.round((Date.now()-t0)*F/1000);
  if(!(++nt%5))cmd('forge tps');if(o.kill&&s>=o.kill){const m=[...log().slice(from).matchAll(/general (\S+), army/g)].pop();cmd(`kill @e[name=${m?m[1]:'x'}]`);console.log(s,'>> general killed',m&&m[1]);o.kill=0;}if(o.umik&&s>=o.umik){cmd('smart g general retreat');console.log(s,'>> umik');o.umik=0;o.naprej=s+60;}if(o.naprej&&s>=o.naprej){cmd('smart g general now');console.log(s,'>> naprej');o.naprej=0;}
  const l=log();for(const x of l.slice(seen).split('\n')){const m=/Overall : Mean tick time: ([\d.,]+)/.exec(x);if(m)tick.push(+m[1].replace(',','.'));
   if(/RWWAR|RWSMART \[g\]|stumbled|lost the thread|Exception|gives up|cannot reach|stuck/.test(x)&&!/No path/.test(x))console.log(String(s).padStart(4),x.replace(/^\[[^\]]*\]( \[[^\]]*\] \[[^\]]*\]: |\[FINE[^\]]*\]\[[^\]]*\] )/,'').replace(/RWSMART /,'').slice(0,+(o.w||230)));
   if(/Zmaga!|premočan/.test(x))done=done||Date.now();}
  seen=l.length;if(done&&Date.now()-done>1500)break;}
 cmd('smart info g','testfor @e[tag=Vojak]','testfor @e[tag=Straza]');await sleep(900*F);const e=log().slice(seen),c=n=>(e.match(new RegExp('Found '+n,'g'))||[]).length;
 console.log(`left: Vojak ${c('Vojak')}, Straza ${c('Straza')}; tick mean ${(tick.reduce((a,b)=>a+b,0)/tick.length).toFixed(1)} max ${Math.max(...tick)} ms`);
 console.log(e.split('\n').filter(x=>/ general |dim 0 \(/.test(x)).map(x=>x.replace(/^\[[^\]]*\]( \[[^\]]*\] \[[^\]]*\]: )?/,'').slice(0,170)).slice(0,24).join('\n'));
})();
