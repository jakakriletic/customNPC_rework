// node streznik.js [mapa v .overnight = m19-streznik]: koncni JAR z vsemi modi streznika, raven svet, 60 proti 60 (16 pikinirjev na stran).
// Izpise potek bitke (/rwbattle), telesa in napake iz dnevnika.
const cp=require('child_process'),fs=require('fs'),net=require('net');const R='C:/Users/jakak/Desktop/customNPC_rework',K=R+'/.overnight/'+(process.argv[2]||'m19-streznik');
const wait=ms=>new Promise(r=>setTimeout(r,ms)),t0=Date.now(),T=()=>((Date.now()-t0)/1000).toFixed(0)+' s';let log='',ended=false;
const port=()=>new Promise(r=>{const s=net.createServer();s.listen(0,'127.0.0.1',()=>{const p=s.address().port;s.close(()=>r(p));});});
(async()=>{
  fs.rmSync(K+'/svet',{recursive:true,force:true});fs.mkdirSync(K+'/svet/customnpcs/clones/1',{recursive:true});
  fs.copyFileSync(R+'/dev/testworld/customnpcs/clones/1/M36_Stand.json',K+'/svet/customnpcs/clones/1/M36_Stand.json');
  cp.execFileSync(process.execPath,[__dirname+'/../../tools/qa/sovrazni-frakciji.mjs',K+'/svet/customnpcs/factions.dat','barve']);
  fs.writeFileSync(K+'/server.properties',['level-name=svet','level-type=FLAT','level-seed=rework','online-mode=false','server-ip=127.0.0.1','server-port='+await port(),'spawn-protection=0','max-tick-time=-1','enable-command-block=true','spawn-monsters=false','spawn-animals=false','spawn-npcs=false','generate-structures=false'].join('\n'));
  const p=cp.spawn(R+'/.tools/jdk8/bin/java.exe',['-Xmx4G','-Dfml.queryResult=confirm','-jar','forge-1.12.2-14.23.5.2855.jar','nogui'],{cwd:K});
  console.log('pid',p.pid);const lim=setTimeout(()=>{console.log('CAS POTEKEL');p.kill();},280000);
  p.stdout.on('data',d=>log+=d);p.stderr.on('data',d=>log+=d);const end=new Promise(r=>p.on('exit',c=>{ended=true;console.log(T(),'izhod',c);r();}));
  const until=async(re,from,ms)=>{const e=Date.now()+ms;while(Date.now()<e&&!ended){const m=log.slice(from).match(re);if(m)return m[0];await wait(150);}return null;};
  const send=async(c,ms)=>{p.stdin.write(c+'\n');await wait(ms||15);},ask=async(c,re)=>{const f=log.length;p.stdin.write(c+'\n');return until(re,f,8000);};
  if(!await until(/Done \(/,0,230000)){console.log('ni se zagnal',log.slice(-2500));p.kill();return;}console.log(T(),'zagnan');
  for(const c of ['gamerule doMobSpawning false','gamerule maxEntityCramming 0','gamerule sendCommandFeedback false','setworldspawn 0 4 0'])await send(c,60);
  await send('noppes clone grid M36_Stand 1 2 1 0,4,-40',1500);await send('rwdiag chunks on 6',2500); // brez igralca chunki niso nalozeni in bitja stojijo
  await send('kill @e[type=customnpcs:customnpc]',300);
  const it=(s,id)=>'{Slot:'+s+'b,id:"'+id+'",Count:1b}';
  for(const [a,f,d] of [['rdeci',0,-1],['modri',2,1]])for(let i=0;i<60;i++){
    const pike=i<16,bow=i>=48,x=d*(12+(pike?0:bow?14:5)+(pike?Math.floor(i/8)*1.5:Math.floor((i-16)%4)*2)),z=pike?(i%8-3.5)*1.4:bow?(i-54)*2:(Math.floor((i-16)/4)-4)*2.4;
    const w=pike?it(0,'magistuarmory:steel_pike'):bow?it(0,'minecraft:bow')+','+it(1,'minecraft:arrow'):it(0,'magistuarmory:iron_bastardsword')+','+it(2,'magistuarmory:iron_heatershield');
    await send('summon customnpcs:customnpc 0 4 -40');
    await send('entitydata @e[type=customnpcs:customnpc,x=0,y=4,z=-40,r=3] {Armor:['+it(0,'magistuarmory:sallet')+'],Weapons:['+w+'],FactionID:'+f+',AttackOtherFactions:1b,MaxHealth:60,Health:60f,AttackStrenght:8,AttackSpeed:26,AttackRange:2,AggroRange:20,SpawnCycle:3,MovementType:0,RwArmy:"'+a+'",ReturnToStart:0b,StartPosNew:[I;'+Math.floor(x)+',4,'+Math.floor(z)+']'+(bow?',MaxFiringRange:30,Accuracy:70,minDelay:40,maxDelay:60,FireRate:20,ShotCount:1':'')+',Pos:['+x.toFixed(2)+'d,4.0d,'+z.toFixed(2)+'d]}');}
  for(const [a,f] of [['rdeci',0],['modri',2]]){await send('rwarmy create '+a+' faction:'+f,60);}
  await send('rwarmy move rdeci 14 4 0 freeforall 1 engage',60);await send('rwarmy move modri -14 4 0 freeforall 1 engage',60);
  for(let i=0;i<7;i++){await wait(6000);console.log(T(),await ask('rwbattle',/RWBATTLE [^\n]*/));}
  console.log(await ask('testfor @e[type=customnpcs:corpse,c=1]',/Found[^\n]*|found nothing[^\n]*/));console.log(await ask('forge tps',/Overall[^\n]*/));
  await send('stop',100);await end;clearTimeout(lim);fs.writeFileSync(R+'/audit/m19-streznik.log',log);
  const bad=log.split('\n').filter(l=>/NOT patched|noppes\.|ClassCircularity|NoSuchMethod|NoClassDef|AbstractMethod|NullPointer/.test(l)&&/ERROR|WARN|Exception|at noppes|NOT patched/.test(l));
  console.log('sumljivih vrstic',bad.length);for(const b of [...new Set(bad.map(x=>x.replace(/^\[[^\]]*\] /,'').trim()))].slice(0,15))console.log('  ',b.slice(0,220));
})();
