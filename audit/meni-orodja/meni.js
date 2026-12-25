// node meni.js <mapa kopije klienta v .overnight> [sekund v meniju = 50; 0 = brez sveta, samo LOTR]
// Zapakiran klient z lastnikovimi modi: svet z daljnimi NPC-ji, izhod v glavni meni (prej sesutje), nato nalaganje virov brez enega LOTR modela
// (prej "removing all assigned resourcepacks"). Potrebuje winter-qa.jar in pqtest.jar (PqMod.java) v mods.
const fs=require('fs'),cp=require('child_process'),path=require('path');
const R='C:/Users/jakak/Desktop/customNPC_rework',name=process.argv[2],K=R+'/.overnight/'+name,I='C:/Users/jakak/curseforge/minecraft/Install',V='forge-14.23.5.2859';
const read=v=>JSON.parse(fs.readFileSync(`${I}/versions/${v}/${v}.json`));const f=read(V),m=read('1.12.2'),seen=new Set(),cpath=[];
for(const l of f.libraries.concat(m.libraries)){const [g,a,v,c]=l.name.split(':');if(l.natives||c&&c.startsWith('natives'))continue;
  if(l.rules&&!l.rules.some(r=>r.action==='allow'&&(!r.os||r.os.name==='windows')))continue;
  if(seen.has(g+a))continue;const p=`${I}/libraries/${g.replace(/\./g,'/')}/${a}/${v}/${a}-${v}${c?'-'+c:''}.jar`;if(!fs.existsSync(p)){console.log('manjka',p);continue;}seen.add(g+a);cpath.push(p);}
cpath.push(`${I}/versions/1.12.2/1.12.2.jar`);
const args=['-Xmx5G','-Xms2G',`-Djava.library.path=${I}/natives/${V}`,'-Dfml.ignoreInvalidMinecraftCertificates=true','-Dfml.ignorePatchDiscrepancies=true','-Dfml.queryResult=confirm','-Dfml.readTimeout=180','-cp',cpath.join(';'),f.mainClass,'--username','QA_Poveljnik','--version',V,'--gameDir',K,'--assetsDir',I+'/assets','--assetIndex',m.assets,'--uuid','00000000000000000000000000000001','--accessToken','0','--userType','legacy','--tweakClass','net.minecraftforge.fml.common.launcher.FMLTweaker','--versionType','Forge','--width','960','--height','540'];
const wait=ms=>new Promise(r=>setTimeout(r,ms)),t0=Date.now(),say=(...a)=>console.log(((Date.now()-t0)/1000).toFixed(0)+' s',...a),rd=n=>{try{return fs.readFileSync(K+'/qa/'+n,'utf8');}catch(e){return '';}};
(async()=>{
  for(const n of ['izhod.txt','pq-izhod.txt','ukazi.txt','pq.txt'])fs.rmSync(K+'/qa/'+n,{force:true});
  fs.rmSync(K+'/saves/PQ',{recursive:true,force:true});fs.mkdirSync(K+'/qa',{recursive:true});
  const L=['!load PQ','/gamemode creative','/gamerule doMobSpawning false','/tp @p 0 170 0 0 0','!wait 60','/fill -8 169 -2 8 169 2 stone','/fill -12 169 56 12 169 64 stone'];
  for(let i=0;i<10;i++)L.push(`/summon customnpcs:customnpc ${i*2-9} 170 ${58+i%3} {Name:"Dalec${i}"}`);
  L.push('/tp @p 0 170 0 0 2','!wait 160','!shot pq-svet','!wait 10','!echo SVET');
  const S=+(process.argv[3]||50);
  fs.writeFileSync(K+'/qa/ukazi.txt',S?L.join('\n'):'!wait 100\n!echo SVET');
  const log=fs.openSync(K+'/klient.log','w'),p=cp.spawn(R+'/.tools/jdk8/bin/java.exe',args,{cwd:K,stdio:['ignore',log,log]});let code=null;p.on('exit',c=>{code=c===null?'ustavljen':c;});say('pid',p.pid);
  const lim=setTimeout(()=>{say('CAS POTEKEL');p.kill();},420000);
  const until=async(fn,ms)=>{const e=Date.now()+ms;while(Date.now()<e&&code===null){if(fn())return true;await wait(250);}return false;};
  const order=async(s,ms)=>{const n=rd('pq-izhod.txt').length;fs.writeFileSync(K+'/qa/pq.txt',s);const ok=await until(()=>/(OK|ERR) [^\n]*\n/.test(rd('pq-izhod.txt').slice(n)),ms);say(s,ok?rd('pq-izhod.txt').slice(n).trim():'BREZ ODGOVORA');};
  if(!await until(()=>rd('izhod.txt').includes('ECHO SVET'),360000)){say('sveta ni',code,rd('izhod.txt').slice(-600));p.kill();return;}
  if(S){await order('status',8000);await order('leave',30000);}
  const dead=await until(()=>false,S*1000);
  say('v meniju',S,'s:',code===null?'IGRA TECE':'IGRA SE JE SESULA, izhod '+code);
  if(code===null){await order('status',8000);await order('reload missing',120000);await order('status',8000);await order('reload',120000);fs.writeFileSync(K+'/qa/ukazi.txt','!shot pq-meni\n!wait 20\n!quit');await until(()=>false,30000);}
  clearTimeout(lim);if(code===null)p.kill();
  const t=fs.readFileSync(K+'/klient.log','utf8');say('izhod',code);
  for(const s of ['Unreported exception thrown','FarRender.onRenderTick','LOTR model missing','LOTR models missing','removing all assigned resourcepacks'])say(' dnevnik:',s,'=',t.split(s).length-1);
})();
