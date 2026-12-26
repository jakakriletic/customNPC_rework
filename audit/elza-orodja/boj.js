// node boj.js <mapa novih klonov> <mapa starih klonov> [po koliko vsake enote = 5] [boj = samo 3. del]: kopija streznika .overnight/elza-streznik, raven svet.
// 1. vsaka enota proti svoji tarci brez vojske, 2. isto z vojsko (RwArmy), 3. nova vojska proti stari. Izpise skodo in prezivele.
const cp=require('child_process'),fs=require('fs'),net=require('net');const R='C:/Users/jakak/Desktop/customNPC_rework',K=R+'/.overnight/elza-streznik',[,,NEW,OLD,PER,ONLY]=process.argv,per=+(PER||5);
const wait=ms=>new Promise(r=>setTimeout(r,ms)),t0=Date.now(),T=()=>((Date.now()-t0)/1000).toFixed(0)+' s';let log='',ended=false;
const port=()=>new Promise(r=>{const s=net.createServer();s.listen(0,'127.0.0.1',()=>{const p=s.address().port;s.close(()=>r(p));});});
(async()=>{
  const W=K+'/svet',C=W+'/customnpcs/clones/';fs.rmSync(W,{recursive:true,force:true});for(const t of [1,2,3,4,5])fs.mkdirSync(C+t,{recursive:true});
  fs.copyFileSync(R+'/dev/testworld/customnpcs/clones/1/M36_Stand.json',C+'1/M36_Stand.json');
  const names=fs.readdirSync(NEW).filter(f=>f.endsWith('.json')).map(f=>f.slice(0,-5)),rd=(d,n)=>JSON.parse(fs.readFileSync(d+'/'+n+'.json','utf8')),val=(type,value)=>({type,value});
  const put=(t,n,j,o)=>{Object.assign(j._nbt.raw.value,o);fs.writeFileSync(C+t+'/'+n+'.json',JSON.stringify(j,null,2)+'\n');};
  for(const n of names){put(2,n,rd(NEW,n),{});put(3,n,rd(NEW,n),{RwArmy:val('string','Elza')});put(4,n,rd(OLD,n),{RwArmy:val('string','Stara'),FactionID:val('int',0)});}
  const d=rd(OLD,'Winter Soldier');d.stats.maxHealth=5000;d.stats.healthRegen=0;d.scripts={language:'ECMAScript',enabled:false,tabs:[]};d.inventory={armor:[],weapons:[]};
  put(5,'Tarca',d,{FactionID:val('int',0),OnAttack:val('int',3),AttackOtherFactions:val('byte',0),Health:val('float',5000),Attributes:{type:'list',elementType:'compound',value:[val('compound',{Base:val('double',5000),Name:val('string','generic.maxHealth')})]}});
  cp.execFileSync(process.execPath,[R+'/tools/qa/sovrazni-frakciji.mjs',W+'/customnpcs/factions.dat','barve']);
  fs.writeFileSync(K+'/server.properties',['level-name=svet','level-type=FLAT','level-seed=rework','online-mode=false','server-ip=127.0.0.1','server-port='+await port(),'spawn-protection=0','max-tick-time=-1','spawn-monsters=false','spawn-animals=false','difficulty=2','generate-structures=false','enable-command-block=false',''].join('\n'));
  const p=cp.spawn(R+'/.tools/jdk8/bin/java.exe',['-Xmx4G','-Dfml.queryResult=confirm','-jar','forge-1.12.2-14.23.5.2855.jar','nogui'],{cwd:K});
  console.log('pid',p.pid);const lim=setTimeout(()=>{console.log('CAS POTEKEL');p.kill();},420000);
  p.stdout.on('data',d=>log+=d);p.stderr.on('data',d=>log+=d);const end=new Promise(r=>p.on('exit',c=>{ended=true;console.log(T(),'izhod',c);r();}));
  const until=async(re,from,ms)=>{const e=Date.now()+ms;while(Date.now()<e&&!ended){const m=log.slice(from).match(re);if(m)return m;await wait(100);}return null;};
  const send=async(c,ms)=>{p.stdin.write(c+'\n');await wait(ms||15);},ask=async(c,re)=>{const f=log.length;p.stdin.write(c+'\n');return until(re,f,5000);};
  if(!await until(/Done \(/,0,300000)){console.log('ni se zagnal',log.slice(-2500));p.kill();return;}console.log(T(),'zagnan');
  for(const c of ['gamerule doMobSpawning false','gamerule maxEntityCramming 0','gamerule sendCommandFeedback false','setworldspawn 0 4 0'])await send(c,60);
  await send('noppes clone grid M36_Stand 1 2 1 0,4,-40',1500);await send('rwdiag chunks on 6',2500);
  const clear=async()=>{for(const e of ['customnpcs:customnpc','customnpcs:mount','customnpcs:corpse','customnpcs:customnpcprojectile','minecraft:item'])await send('kill @e[type='+e+']',60);await wait(800);};
  const nbt=async sel=>{const m=await ask('entitydata '+sel+' {}',/did not change: ([\s\S]*?)\r?\n\[\d\d:|Entity '[^']*' cannot be found[^\n]*|[^\n]*(?:not a valid|No entity|cannot be found)[^\n]*/);return m&&m[1]||'';};
  const hp=s=>{const m=s.match(/[,{]Health:([\d.]+)f/);return m?+m[1]:NaN;};
  for(const [t,what] of ONLY==='boj'?[]:[[2,'brez vojske'],[3,'z vojsko']]){
    await clear();const at=i=>[(i%4)*52-78,Math.floor(i/4)*52-78];
    for(let i=0;i<names.length;i++){const [x,z]=at(i);await send(`noppes clone spawn Tarca 5 ${x},3,${z} T${i}`,60);await send(`noppes clone spawn ${names[i].replace(/ /g,'%')} ${t} ${x+9},3,${z} E${i}`,60);}
    await wait(1000);const full=[];for(let i=0;i<names.length;i++)full.push(await nbt('@e[name=E'+i+']'));
    await wait(30000);console.log(T(),'=== posamezno,',what,'(30 s)');
    for(let i=0;i<names.length;i++){const a=await nbt('@e[name=T'+i+']'),b=await nbt('@e[name=E'+i+']');
      console.log(' ',names[i].padEnd(20),'skoda',String(Math.round(5000-hp(a))).padStart(5),' zdravje',hp(full[i])+'/'+(full[i].match(/MaxHealth:(\d+)/)||[])[1],'zdaj',hp(b),'odpornosti',(b.match(/Resistances:(\{[^}]*\})/)||[])[1]);}
  }
  const count=async a=>{const f=log.length;p.stdin.write('testfor @e[type=customnpcs:customnpc,name='+a+']\n');await wait(250);return log.slice(f);};
  await clear();
  for(const [t,d,tag] of [[3,-1,'Nova'],[4,1,'Stara']])for(let i=0;i<names.length;i++)for(let k=0;k<per;k++){
    const back=/Archer|Crossbow|Mag|mage/.test(names[i]),pike=/Pike/.test(names[i]),x=d*(pike?12+Math.floor(k/5)*2:(back?28:18)+(i%4)*2),z=pike?(k%5-2)*2:Math.round((k-(per-1)/2)*(70/per)+(i%7-3)*2);await send(`noppes clone spawn ${names[i].replace(/ /g,'%')} ${t} ${x},3,${z} ${tag}`,20);}
  console.log(T(),'=== nova proti stari,',names.length*per,'na stran');
  for(let i=0;i<30;i++){await wait(6000);const l=async g=>{const m=await count(g);return (m.match(new RegExp('Found '+g,'g'))||[]).length;};const a=await l('Nova'),b=await l('Stara');const s=await ask('rwbattle',/RWBATTLE [^\n]*/);console.log(T(),'zivih',a,':',b,(s&&s[0]||'').slice(0,260));if(!a||!b)break;}
  console.log(((await ask('forge tps',/Overall[^\n]*/))||[''])[0]);
  await send('stop',100);await end;clearTimeout(lim);fs.writeFileSync(R+'/audit/elza-streznik.log',log);
  const bad=log.split('\n').filter(l=>/noppes\.|NPC script|TypeError|ReferenceError|ScriptException|clone/i.test(l)&&/ERROR|WARN|Exception|Error/.test(l));
  console.log('sumljivih vrstic',bad.length);for(const b of [...new Set(bad.map(x=>x.replace(/^\[[^\]]*\] /,'').trim()))].slice(0,15))console.log('  ',b.slice(0,240));
})();
