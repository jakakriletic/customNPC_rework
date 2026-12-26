// node ladje.js <folder in .overnight> [men=40] [foes=30] [elite=20] [riders] [sec=420 game seconds] [fast=4] [far=300] [ships=galeon,galeon] [off=<blocks the ships lie from the shore>] [gap=44 between the ships] [real=<x>,<z>,<goal x>,<goal z>,<ship x>,<ship z> in a natural world] [home] [restart=<second>, the server is stopped and started again: needs PORT and JDWP as given to it] [keep] [name=value ...]
// A running streznik.js server with 'flat' (endless sea): two islands, ships at the first one, a chief with guards on the second. The general sails there and attacks.
const fs=require('fs'),path=require('path'),K=path.join(__dirname,'..','..','.overnight',process.argv[2]),o={men:40,foes:30,elite:20,hp:20,str:4,sec:420,far:300,ships:'galeon,galeon',off:4};
for(const a of process.argv.slice(3)){const i=a.indexOf('=');if(i<0)o[a]=true;else o[a.slice(0,i)]=isNaN(a.slice(i+1))?a.slice(i+1):+a.slice(i+1);}
const F=+(o.fast||4),real=ms=>new Promise(r=>setTimeout(r,ms)),sleep=ms=>real(ms/F),log=()=>fs.readFileSync(K+'/tek.log','utf8'),cmd=(...c)=>fs.appendFileSync(K+'/ukaz.txt',c.join('\n')+'\n');
const it=(s,id)=>`{Slot:${s}b,id:"minecraft:${id}",Count:1b,Damage:0s}`,B=o.far;
const real6=o.real?String(o.real).split(',').map(Number):null;
const soldiers=(name,n,x,z,f,hp,str,bow,metal)=>{if(real6){const g=x>=B-20;x=x-(g?B:0)+real6[g?2:0];z+=real6[g?3:1];}const w=Math.ceil(Math.sqrt(n)),l=[];for(let i=0;i<n;i++)l.push(`summon customnpcs:customnpc ${x+(i%w-(w>>1))*2} 66 ${z+((i/w|0)-(w>>1))*2} {Tags:["${name}","nov"]}`);
 if(real6)l.push(`spreadplayers ${x} ${z} 1 ${Math.max(6,w+3)} false @e[tag=nov]`);
 const arm=['helmet','chestplate','leggings','boots'].map((p,i)=>it(i,metal+'_'+p)).join(',');
 l.push(`entitydata @e[tag=nov] {Name:"${name}",Armor:[${arm}],Weapons:[${it(0,bow?'bow':'iron_sword')}${bow?','+it(1,'arrow'):''}],FactionID:${f},AttackOtherFactions:1b,MaxHealth:${hp},Health:${hp}f,AttackStrenght:${str},AggroRange:24,SpawnCycle:3${bow?',MaxFiringRange:28,Accuracy:70,FireRate:30':''}}`,`scoreboard players tag @e[tag=nov] remove nov`);return l;};
const box=(x,h,y0,y1,b)=>{const l=[];for(let y=y0;y<=y1;y+=5)for(let a=-h;a<=h;a+=40)l.push(`fill ${x+a} ${y} ${-h} ${x+Math.min(h,a+39)} ${Math.min(y1,y+4)} ${h} ${b}`);return l;};
const isle=x=>[...box(x,40,53,61,'stone'),...box(x,40,62,62,'sand'),...box(x,34,63,63,'grass'),...box(x,26,64,64,'grass')];
const until=async(re,n=1)=>{for(let i=0;i<150;i++){if((log().slice(from).match(re)||[]).length>=n)return;await real(200);}console.log('!! no answer:',re);};let from=0;
(async()=>{
 from=log().length;
 cmd('smart remove g','smart remove oko','rwarmy remove legija','gamerule doMobSpawning false','gamerule keepInventory true','shiplab clear','kill @e[type=customnpcs:customnpc]','kill @e[type=horse]',real6?`shiplab load ${real6[4]-100} ${real6[5]-100} ${real6[4]+100} ${real6[5]+130}`:`shiplab load -70 -90 ${B+70} 90`);await real(1500);
 if(!o.keep&&!real6){cmd(...isle(0),...isle(B));await real(2500);}
 let z=-(o.gap||44)/2;for(const s of o.ships.split(',')){cmd(real6?`dvpirateship at ${real6[4]} ${real6[5]+z+(o.gap||44)/2} ${s} ally nocrew`:/^\d$/.test(s)?`dvpirateship at ${58+o.off} ${z} ${s} ally nocrew`:`shiplab build ${s} ${43+o.off} 61 ${z}`);z+=+(o.gap||44);}
 cmd(...(real6?[`smart new oko 1 ${real6[2]} 90 ${real6[3]+10}`,`smart new g ${o.elite} ${real6[0]} 90 ${real6[1]}`]:[`smart new oko 1 ${B} 66 20`,`smart new g ${o.elite} 0 66 0`]),'smart oko guard','smart g guard');await until(/\]: g: \+/g);await until(/built \w+ id=/g,o.ships.split(',').filter(x=>!/^\d$/.test(x)).length);await sleep(8000);
 cmd(...soldiers('Straza',o.foes-6,B,0,2,o.hp,o.str,false,'chainmail'),...soldiers('Lokostrelec',6,B+8,8,2,o.hp,3,true,'leather'),...soldiers('Poglavar',1,B+2,0,2,100,7,false,'golden'));
 if(o.men)cmd(...soldiers('Vojak',o.men,-14,8,0,o.hp,4,false,'iron'));
 for(const g of ['iron_sword','iron_helmet','iron_chestplate','iron_leggings','iron_boots','shield','cooked_beef 16'])cmd('smart give g '+g);await sleep(3000);
 if(o.riders){const n=o.riders===true?6:o.riders,l=[];for(let i=0;i<n;i++)l.push(`summon horse ${-20+i*3} 66 -18 {Tame:1b,SaddleItem:{id:"minecraft:saddle",Count:1b,Damage:0s},Attributes:[{Name:"generic.maxHealth",Base:26d},{Name:"generic.movementSpeed",Base:0.25d}],Health:26f}`);cmd(...l,...Array(n).fill('smart give g saddle'),'smart g cavalry');await sleep(9000);}
 cmd('rwarmy create legija faction:0','rwarmy assign legija @e[tag=Vojak]');await sleep(1200);
 cmd('smart g general','smart g general army legija','smart g raid Poglavar');
 const t0=Date.now();let seen=log().length,nt=0,tick=[],done=0,home=!o.home;
 while((Date.now()-t0)*F/1000<o.sec){await sleep(1500);const s=Math.round((Date.now()-t0)*F/1000);if(!(++nt%5))cmd('forge tps');
  if(o.restart&&s>=o.restart&&/ SAIL /.test(log().slice(from).split('RWFLEET').pop())){o.restart=0;console.log(s,'>> the server restarts');const l0=log().length;fs.writeFileSync(K+'/stop','');while(!/^exit/m.test(fs.readFileSync(K+'/zagon.txt','utf8')))await real(200);
   const out=fs.openSync(K+'/zagon.txt','w');require('child_process').spawn(process.execPath,[path.join(__dirname,'streznik.js'),process.argv[2],'flat','3000','keep'],{detached:true,stdio:['ignore',out,out],env:Object.assign({},process.env,{FAST:String(F)})}).unref();
   await real(3000);from=seen=0;while(!/Done \(/.test(log()))await real(300);console.log(s,'>> up again');cmd('gamerule doMobSpawning false');}

  const l=log();for(const x of l.slice(seen).split('\n')){const m=/Overall : Mean tick time: ([\d.,]+)/.exec(x);if(m)tick.push(+m[1].replace(',','.'));
   if(/RWWAR|RWFLEET|RWSMART \[g\]|stumbled|lost the thread|Exception|^\s+at |gives up|cannot reach|stuck|ERROR/.test(x)&&!/No path|RWARMY/.test(x))console.log(String(s).padStart(4),x.replace(/^\[[^\]]*\]( \[[^\]]*\] \[[^\]]*\]: |\[FINE[^\]]*\]\[[^\]]*\] )/,'').replace(/RWSMART /,'').slice(0,+(o.w||230)));
   if(/Zmaga!|premočan|ladij ni več/.test(x)&&!done){done=Date.now();if(!home){home=true;done=0;setTimeout(()=>cmd('smart g general home'),1500);}}if(/doma smo/.test(x))done=done||Date.now();}
  seen=l.length;if(done&&Date.now()-done>1500)break;}
 cmd('smart info g','testfor @e[tag=Vojak]','testfor @e[tag=Straza]','testfor @e[type=horse]');await real(900);const e=log().slice(seen),c=n=>(e.match(new RegExp('Found '+n,'g'))||[]).length;
 console.log(`left: Vojak ${c('Vojak')}, Straza ${c('Straza')}, horses ${c('Horse')}; tick mean ${(tick.reduce((a,b)=>a+b,0)/tick.length).toFixed(1)} max ${Math.max(...tick)} ms`);
 console.log(e.split('\n').filter(x=>/ general |dim 0 \(/.test(x)).map(x=>x.replace(/^\[[^\]]*\]( \[[^\]]*\] \[[^\]]*\]: )?/,'').slice(0,+(o.w||170))).slice(0,+(o.lines||24)).join('\n'));
})();
