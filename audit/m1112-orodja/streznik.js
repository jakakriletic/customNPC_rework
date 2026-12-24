// node streznik.js [ime mape v .overnight = m1112-server]: koncni JAR z vsemi modi streznika, nov raven svet; 40 moz dobi ukaz z dvema tockama,
// smerjo in fronto, nato ponovni zagon sredi pohoda. Izpise stanje pohoda in napake iz dnevnika.
const cp=require('child_process'),fs=require('fs'),net=require('net');const R='C:/Users/jakak/Desktop/customNPC_rework',K=R+'/.overnight/'+(process.argv[2]||'m1112-server');
const port=()=>new Promise(r=>{const s=net.createServer();s.listen(0,'127.0.0.1',()=>{const p=s.address().port;s.close(()=>r(p));});});
const wait=ms=>new Promise(r=>setTimeout(r,ms));const t0=Date.now();const T=()=>((Date.now()-t0)/1000).toFixed(0)+' s';let all='';
function start(){let log='',ended=false;const p=cp.spawn(R+'/.tools/jdk8/bin/java.exe',['-Xmx4G','-Dfml.queryResult=confirm','-jar','forge-1.12.2-14.23.5.2855.jar','nogui'],{cwd:K});
p.stdout.on('data',d=>{log+=d;all+=d;});p.stderr.on('data',d=>{log+=d;all+=d;});const end=new Promise(r=>p.on('exit',c=>{ended=true;console.log(T(),'izhod',c);r();}));
const until=async(re,from,ms)=>{const e=Date.now()+ms;while(Date.now()<e&&!ended){const m=log.slice(from).match(re);if(m)return m;await wait(200);}return null;};
return {p,end,until,send:async(c,ms)=>{p.stdin.write(c+'\n');await wait(ms||150);},ask:async(c,re)=>{const f=log.length;p.stdin.write(c+'\n');return until(re,f,8000);},len:()=>log.length};}
const lim=setTimeout(()=>{console.log('CAS POTEKEL');if(cur)cur.p.kill();},330000);let cur;
(async()=>{fs.rmSync(K+'/svet',{recursive:true,force:true});fs.writeFileSync(K+'/server.properties',['level-name=svet','level-type=FLAT','level-seed=rework','online-mode=false','server-ip=127.0.0.1','server-port='+await port(),'spawn-monsters=false','spawn-animals=true','spawn-npcs=true','generate-structures=false','max-tick-time=-1','view-distance=8','allow-flight=true','enable-command-block=true'].join('\n'));
fs.mkdirSync(K+'/svet/customnpcs/clones/1',{recursive:true});fs.copyFileSync(R+'/dev/testworld/customnpcs/clones/1/M36_Stand.json',K+'/svet/customnpcs/clones/1/M36_Stand.json');
const stat=async()=>{const m=await cur.ask('rwarmy status ffa',/RWARMY order ffa.*/);return m?m[0]:'brez odgovora';};
cur=start();if(!await cur.until(/Done \(/,0,200000)){console.log('ni se zagnal',all.slice(-2500));cur.p.kill();return;}console.log(T(),'zagnan');
for(const c of ['gamerule doMobSpawning false','gamerule maxEntityCramming 0','setworldspawn 0 4 0'])await cur.send(c);
await cur.send('noppes clone grid M36_Stand 1 10 4 -15,4,-6',1500);await cur.send('rwdiag chunks on 6',2500);
for(const c of ['rwarmy create ffa faction:0','rwarmy assign ffa @e[type=customnpcs:customnpc]','rwarmy route ffa 60 4 40 auto 0 legion 2 passive','rwarmy route ffa 60 4 110 90 30 append legion 2 passive'])console.log((await cur.ask(c,/RWARMY .*/)||['brez odgovora: '+c])[0].slice(0,200));
await wait(9000);{const q=await stat();console.log(T(),q);if(!/state=/.test(q)){cur.p.kill();return;}}await cur.send('stop',100);await cur.end;
cur=start();if(!await cur.until(/Done \(/,0,200000)){console.log('ni se zagnal');cur.p.kill();return;}console.log(T(),'spet zagnan');
let s='';for(let i=0;i<30;i++){await wait(2000);s=await stat();if(/state=(ARRIVED|BLOCKED)/.test(s))break;}console.log(T(),s);
const tps=await cur.ask('forge tps',/Overall.*/);console.log(tps&&tps[0]);await cur.send('stop',100);await cur.end;clearTimeout(lim);
fs.writeFileSync(R+'/audit/m1112-streznik.log',all);const bad=all.split('\n').filter(l=>/NOT patched|noppes\.|xaerofleet|ClassCircularity|NoSuchMethod|NoClassDef|AbstractMethod/.test(l)&&/ERROR|WARN|Exception|NOT patched|Error/.test(l));
console.log('sumljivih vrstic',bad.length);for(const b of [...new Set(bad.map(x=>x.replace(/^\[[^\]]*\] /,'').trim()))].slice(0,15))console.log('  ',b.slice(0,220));})();
