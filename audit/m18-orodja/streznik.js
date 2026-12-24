// node streznik.js : koncni JAR v .overnight/m18-server (kopija novadvantura: mods, config, libraries, forge; nov raven svet, PERF_BojA/B in frakcije iz dev/run), bitka, preverba enakosti, izmenicna meritev
const cp=require('child_process'),fs=require('fs');const R='C:/Users/jakak/Desktop/customNPC_rework',K=R+'/.overnight/m18-server';
const p=cp.spawn(R+'/.tools/jdk8/bin/java.exe',['-Xmx4G','-Dfml.queryResult=confirm','-jar','forge-1.12.2-14.23.5.2855.jar','nogui'],{cwd:K});let log='';
p.stdout.on('data',d=>log+=d);p.stderr.on('data',d=>log+=d);const t0=Date.now();const T=()=>((Date.now()-t0)/1000).toFixed(0)+' s';
let ended=false;p.on('exit',c=>{ended=true;fs.writeFileSync(R+'/audit/m18-streznik-modi.log',log);console.log(T(),'izhod',c);process.exit(0);});
const wait=ms=>new Promise(r=>setTimeout(r,ms));const send=async(c,ms)=>{p.stdin.write(c+'\n');await wait(ms||300);};
const until=async(re,from,ms)=>{const e=Date.now()+ms;while(Date.now()<e&&!ended){const m=log.slice(from).match(re);if(m)return m;await wait(250);}return null;};
const ask=async(c,re)=>{const f=log.length;await send(c,50);return until(re,f,15000);};
setTimeout(()=>{console.log('CAS POTEKEL, ustavljam svoj proces',p.pid);p.kill();},260000);
(async()=>{console.log('pid',p.pid);if(!await until(/Done \(/,0,150000)){console.log(T(),'ni se zagnal',log.slice(-1500));p.kill();return;}console.log(T(),'zagnan');
for(const c of ['gamerule doMobSpawning false','gamerule doDaylightCycle false','gamerule maxEntityCramming 0','gamerule mobGriefing false','difficulty 1','setworldspawn 0 4 0'])await send(c);await wait(1000);
for(const c of ['noppes clone grid PERF_BojA 1 15 20 48,4,-12','noppes clone grid PERF_BojB 1 15 20 48,4,8','rwdiag chunks on 3','rwdiag chunks'])await send(c,1500);await wait(6000);
console.log((await ask('testfor @e[type=customnpcs:customnpc,c=1]',/Found .*/)||['ni NPC'])[0]);
for(const c of ['rwpath 2','rwfast 2','rwdata 2','rwpath reset','rwfast reset'])await send(c);await wait(12000);
for(const [c,re] of [['rwpath',/RWPATH .*/],['rwfast',/RWFAST .*/],['rwdata',/RWDATA.*/]]){const m=await ask(c,re);console.log(T(),m?m[0].replace(/(cas|isk)=.*?(oken|$)/,'$2').slice(0,330):c+' brez odgovora');}
await send('rwdata 1');const r={};for(let i=0;i<4;i++){const m=i%2?'1/1':'3/0';await send('rwpath '+m[0]);await send('rwfast '+m[2]);await wait(6000);const a=await ask('forge tps',/Overall ?: Mean tick time: ([\d.,]+)/);(r[m]=r[m]||[]).push(a?+a[1].replace(',','.'):NaN);}
console.log(T(),JSON.stringify(r));console.log((await ask('testfor @e[type=customnpcs:customnpc,c=1]',/Found .*/)||['ni NPC'])[0]);
await send('noppes slay npcs 2000',2000);await send('stop',100);})();
