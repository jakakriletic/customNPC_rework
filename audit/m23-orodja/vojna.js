// node vojna.js <folder in .overnight> [citizens=300] [guards=100] [generals=5] [elite=20] [men=40] [march=60 s before the measurement] [sec=40 measured] [jfr=<file>] [ab="cmdA/cmdB" [win=6] [rounds=5]] [hp=3000] [viewers=<n>, needs -Drework.diag.viewers=true] [saves, a save-all every 2 s] [keep]
// A running streznik.js server (FAST=1): the clash of two kingdoms. A town of citizens and guards, and round it generals who each lead smart NPCs and an army into it.
// Everybody has so much health that the picture stays the same while it is measured. Prints the ticks, and with ab= the medians of two settings taken in turn.
const fs=require('fs'),cp=require('child_process'),path=require('path'),R=path.join(__dirname,'..','..'),K=path.join(R,'.overnight',process.argv[2]);
const o={citizens:300,guards:100,generals:5,elite:20,men:40,march:60,sec:40,hp:3000,x:400,z:-480,r:130,win:6,rounds:5};
for(const a of process.argv.slice(3)){const i=a.indexOf('=');if(i<0)o[a]=true;else{const v=a.slice(i+1);o[a.slice(0,i)]=isNaN(v)?v:+v;}}
const sleep=ms=>new Promise(r=>setTimeout(r,ms)),log=()=>fs.readFileSync(K+'/tek.log','utf8'),cmd=(...c)=>fs.appendFileSync(K+'/ukaz.txt',c.join('\n')+'\n');
const it=(s,id)=>`{Slot:${s}b,id:"minecraft:${id}",Count:1b,Damage:0s}`;
const group=(name,n,x,z,step,nbt)=>{const w=Math.ceil(Math.sqrt(n)),l=[];for(let i=0;i<n;i++)l.push(`summon customnpcs:customnpc ${x+(i%w-(w>>1))*step} 110 ${z+((i/w|0)-(w>>1))*step} {Tags:["${name}","nov"],FallDistance:-500f}`);
 l.push(`entitydata @e[tag=nov] {Name:"${name}",MaxHealth:${o.hp},Health:${o.hp}f,${nbt}}`,'scoreboard players tag @e[tag=nov] remove nov');return l;};
const armed=(f,metal)=>`Armor:[${['helmet','chestplate','leggings','boots'].map((p,i)=>it(i,metal+'_'+p)).join(',')}],Weapons:[${it(0,'iron_sword')}],FactionID:${f},AttackOtherFactions:1b,AttackStrenght:4,AggroRange:24`;
const wait=async(re,from,s)=>{for(let i=0;i<s*5;i++){await sleep(200);const m=re.exec(log().slice(from));if(m)return m;}return null;};
(async()=>{
 const T=[];for(let i=0;i<o.generals;i++){const a=2*Math.PI*i/o.generals;T.push(['k'+(i+1),Math.round(o.x+Math.cos(a)*o.r),Math.round(o.z+Math.sin(a)*o.r)]);}
 if(!o.keep){
  cmd('gamerule doMobSpawning false','gamerule keepInventory true','gamerule doDaylightCycle false','time set 1000','weather clear 100000',...T.flatMap(([t])=>['smart remove '+t,'rwarmy remove v'+t]),'smart remove oko');await sleep(1500);
  cmd(`smart new oko 1 ${o.x} 100 ${o.z}`,'smart oko guard',...T.map(([t,x,z])=>`smart new ${t} ${o.elite} ${x} 100 ${z}`),...T.map(([t,x,z])=>`smart ${t} guard ${x} 80 ${z}`));await sleep(9000);cmd('kill @e[type=customnpcs:customnpc,tag=vojna]');
  for(let x=-48;x<48;x+=32)for(let z=-48;z<48;z+=32)for(const b of ['leaves','leaves2','log','log2'])for(const y of [62,82])cmd(`fill ${o.x+x} ${y} ${o.z+z} ${o.x+x+31} ${y+19} ${o.z+z+31} air 0 replace ${b}`);await sleep(3000);
  const tag=l=>l.map(s=>s.replace('"nov"]','"nov","vojna"]'));
  const third=Math.round(o.citizens/3);
  cmd(...tag(group('Mescan',o.citizens-third,o.x,o.z,5,'FactionID:1,MovingState:1,WalkingRange:12')),...tag(group('Obrtnik',third,o.x+2,o.z+2,6,'FactionID:1')),...tag(group('Straza',o.guards,o.x,o.z,4,armed(2,'chainmail'))));
  for(const [t,x,z] of T)cmd(...tag(group('Vojak_'+t,o.men,x+8,z+8,2,armed(0,'iron'))));
  await sleep(4000);cmd(`entitydata @e[tag=vojna] {MaxHealth:${o.hp},Health:${o.hp}f}`);
  for(const [t] of T){for(const g of ['iron_sword','iron_helmet','iron_chestplate','iron_leggings','iron_boots','shield','cooked_beef 16'])cmd(`smart give ${t} ${g}`);
   if(o.men)cmd(`rwarmy create v${t} faction:0`,`rwarmy assign v${t} @e[tag=Vojak_${t}]`);}
  await sleep(2500);
  for(const [t] of T)cmd(`smart ${t} general`,...(o.men?[`smart ${t} general army v${t}`]:[]),`smart ${t} general ships off`,`smart ${t} raid ${o.x} 72 ${o.z}`,`smart ${t} general now`);
  await sleep(1000);cmd('smart remove oko');
  for(let s=0;s<o.march;s+=5){await sleep(5000);if(s%10===0&&s>=20)for(const [t] of T)cmd(`smart ${t} general now`);}
 }
 if(o.viewers!==undefined){cmd(`rwdiag viewers ${o.viewers} ${o.x} ${o.z} 60`);await sleep(9000);cmd("rwdiag viewers");}
 if(o.jfr){const J=R+'/.tools/jdk8/bin/',me=cp.execFileSync(J+'jps.exe',['-lm']).toString().split('\n').filter(l=>/forge-1.12.2/.test(l)).map(l=>l.split(' ')[0]).find(p=>{try{return cp.execFileSync(J+'jcmd.exe',[p,'VM.system_properties']).toString().includes(process.argv[2]);}catch(e){return false;}});
  if(!me)throw Error('no server found');fs.rmSync(path.resolve(o.jfr),{force:true});cp.execFileSync(J+'jcmd.exe',[me,'JFR.start','name=v'+Date.now(),'settings='+(fs.existsSync(K+'/p10.jfc')?K+'/p10.jfc':'profile'),'duration='+o.sec+'s','filename='+path.resolve(o.jfr)],{stdio:'inherit'});}
 if(o.ab){const [a,b]=o.ab.split('/').map(s=>s.split(',')),got=[[],[]];for(let i=0;i<o.rounds;i++)for(const k of i%2?[1,0]:[0,1]){cmd(...[a,b][k]);await sleep(1200);const f=log().length;cmd('rwdiag on','rwdiag reset');await sleep(o.win*1000);cmd('rwdiag dump vojna');const m=await wait(/RWDIAG-DUMP (\S+\.txt)/,f,10);await sleep(100);const t=m&&/tick\.ns\.nosave \(ms\)\s+(.*)/.exec(fs.readFileSync(path.join(K,m[1]),'utf8'));if(t)got[k].push(t[1].trim().split(/\s+/).map(Number));}
  fs.writeFileSync(K+'/ab.json',JSON.stringify(got));const med=(g,i)=>g.map(r=>r[i]).sort((x,y)=>x-y)[g.length>>1];for(const k of [0,1])console.log([a,b][k].join(','),'| mean',med(got[k],2),'p50',med(got[k],3),'p95',med(got[k],4),'max',med(got[k],6),'| means',got[k].map(r=>r[2]).join(' '));return;}
 if(o.saves)(async()=>{for(let i=0;i<o.sec/2;i++){cmd("save-all");await sleep(2000);}})();
 const f=log().length;cmd('rwdiag on','rwdiag reset');await sleep(o.sec*1000+1000);cmd("rwdiag dump vojna","rwdiag viewers","forge tps",'smart info k1','rwarmy list','rwpath','rwfast');await sleep(2500);console.log(log().slice(f).slice(0,o.w||6000));
})();
