// node streznik.js [mapa v .overnight = m20-streznik] [vrata, npr. 25580; 0 = poljubna] [napadalcev=80] [branilcev=30] [lestev=8]: koncni JAR z vsemi modi streznika, raven svet z gradom; napadalci
// (nekaj z lestvami, oprema Epic Knights) proti branilcem na obzidju. Izpise potek oblege (/rwbattle, /rwfast) in napake iz dnevnika.
const cp=require('child_process'),fs=require('fs'),net=require('net');const R='C:/Users/jakak/Desktop/customNPC_rework',K=R+'/.overnight/'+(process.argv[2]||'m20-streznik');
const wait=ms=>new Promise(r=>setTimeout(r,ms)),t0=Date.now(),T=()=>((Date.now()-t0)/1000).toFixed(0)+' s';let log='',ended=false;
const port=()=>new Promise(r=>{const s=net.createServer();s.listen(0,'127.0.0.1',()=>{const p=s.address().port;s.close(()=>r(p));});});
(async()=>{
  fs.rmSync(K+'/svet',{recursive:true,force:true});fs.mkdirSync(K+'/svet/customnpcs/clones/1',{recursive:true});
  fs.copyFileSync(R+'/dev/testworld/customnpcs/clones/1/M36_Stand.json',K+'/svet/customnpcs/clones/1/M36_Stand.json');
  cp.execFileSync(process.execPath,[__dirname+'/../../tools/qa/sovrazni-frakciji.mjs',K+'/svet/customnpcs/factions.dat','barve']);
  fs.writeFileSync(K+'/server.properties',['level-name=svet','level-type=FLAT','level-seed=rework','online-mode=false','server-ip=127.0.0.1','server-port='+(+process.argv[3]||await port()),'spawn-protection=0','max-tick-time=-1','enable-command-block=true','spawn-monsters=false','spawn-animals=false','spawn-npcs=false','generate-structures=false','allow-flight=true','gamemode=1','view-distance=8'].join('\n'));
  const p=cp.spawn(R+'/.tools/jdk8/bin/java.exe',['-Xmx4G','-Dfml.queryResult=confirm','-Drework.climb.trace=true','-jar','forge-1.12.2-14.23.5.2855.jar','nogui'],{cwd:K});
  console.log('pid',p.pid);const lim=setTimeout(()=>{console.log('CAS POTEKEL');p.kill();},290000);
  p.stdout.on('data',d=>log+=d);p.stderr.on('data',d=>log+=d);const end=new Promise(r=>p.on('exit',c=>{ended=true;console.log(T(),'izhod',c);r();}));
  const until=async(re,from,ms)=>{const e=Date.now()+ms;while(Date.now()<e&&!ended){const m=log.slice(from).match(re);if(m)return m[0];await wait(150);}return null;};
  const send=async(c,ms)=>{p.stdin.write(c+'\n');await wait(ms||15);},ask=async(c,re)=>{const f=log.length;p.stdin.write(c+'\n');return until(re,f,8000);};
  if(!await until(/Done \(/,0,230000)){console.log('ni se zagnal',log.slice(-2500));p.kill();return;}console.log(T(),'zagnan');
  for(const c of ['gamerule doMobSpawning false','gamerule maxEntityCramming 0','gamerule sendCommandFeedback false','setworldspawn 0 4 0'])await send(c,60);
  await send('noppes clone grid M36_Stand 1 2 1 0,4,-40',1500);await send('rwdiag chunks on 6',2500);await send('kill @e[type=customnpcs:customnpc]',300);
  await send('fill 0 4 -20 30 9 20 stonebrick',100);await send('fill 3 4 -17 27 9 17 air',100);for(let z=-20;z<=20;z+=2)await send(`setblock 0 10 ${z} stonebrick`);
  const it=(s,id)=>'{Slot:'+s+'b,id:"'+id+'",Count:1b}';
  const N=+(process.argv[4]||80),M=+(process.argv[5]||30),L=+(process.argv[6]||8);
  const man=async(a,f,x,y,z,w,more)=>{await send('summon customnpcs:customnpc 0 4 -40');
    await send('entitydata @e[type=customnpcs:customnpc,x=0,y=4,z=-40,r=3] {Armor:['+it(0,'magistuarmory:sallet')+'],Weapons:['+w+'],FactionID:'+f+',AttackOtherFactions:1b,MaxHealth:60,Health:60f,AttackStrenght:8,AttackSpeed:26,AttackRange:2,AggroRange:20,SpawnCycle:3,MovementType:0,RwArmy:"'+a+'",ReturnToStart:0b,StartPosNew:[I;'+Math.floor(x)+','+y+','+Math.floor(z)+']'+(more||'')+',Pos:['+x.toFixed(2)+'d,'+y+'.0d,'+z.toFixed(2)+'d]}');};
  const bow=it(0,'minecraft:bow')+','+it(1,'minecraft:arrow'),shot=',MaxFiringRange:30,Accuracy:70,minDelay:40,maxDelay:60,FireRate:20,ShotCount:1',sword=it(0,'magistuarmory:iron_bastardsword')+','+it(2,'magistuarmory:iron_heatershield');
  for(let i=0;i<N;i++)await man('rdeci',0,-22-Math.floor(i/16)*2,4,(i%16-7.5)*1.8,i<L?it(0,"minecraft:ladder"):i>=N*0.85?bow:sword,i>=N*0.85?shot:'');
  for(let i=0;i<M;i++)await man("modri",2,1.5+i%2,10,(i%30-14.5)*1.2,i%3===0?bow:sword,i%3===0?shot:'');
  for(const [a,f] of [['rdeci',0],['modri',2]])await send('rwarmy create '+a+' faction:'+f,60);
  if(+process.argv[3]){console.log('odprt na vratih',process.argv[3]);}
  await send('rwarmy move rdeci 15 4 0 freeforall 1 engage',60);
  for(let i=0;i<9;i++){await wait(6000);console.log(T(),(await ask('rwbattle',/RWBATTLE [^\n]*/)||'').slice(0,330));}
  console.log(await ask('rwfast',/items [^\n]*/));console.log(await ask('forge tps',/Overall[^\n]*/));
  await send('stop',100);await end;clearTimeout(lim);fs.writeFileSync(R+'/audit/m20-streznik.log',log);
  const tr=log.split('\n').filter(l=>/RWCLIMB/.test(l)),n=k=>tr.filter(l=>l.includes(' '+k+' ')).length;console.log('gor',n('up'),'dol',n('down'),'konec',n('off'),'padec',n('FELL'));
  const bad=log.split('\n').filter(l=>/NOT patched|noppes\.|ClassCircularity|NoSuchMethod|NoClassDef|AbstractMethod|NullPointer/.test(l)&&/ERROR|WARN|Exception|at noppes|NOT patched/.test(l));
  console.log('sumljivih vrstic',bad.length);for(const b of [...new Set(bad.map(x=>x.replace(/^\[[^\]]*\] /,'').trim()))].slice(0,15))console.log('  ',b.slice(0,220));
})();
