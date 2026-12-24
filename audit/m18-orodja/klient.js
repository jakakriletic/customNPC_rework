// node klient.js <ime> 1 10 20 0 x 0 : koncni JAR v .overnight/m18-klient (kopija instance), bitka 400 NPC-jev z rwpath/rwfast/rwdata 2; razlike so v dnevniku kot "mismatch"
const fs=require('fs'),path=require('path'),cp=require('child_process');
const R='C:/Users/jakak/Desktop/customNPC_rework',K=R+'/.overnight/m18-klient',I='C:/Users/jakak/curseforge/minecraft/Install',V='forge-14.23.5.2859';
const [,,name,scene,warm,meas,check,types,sample]=process.argv;
const read=v=>JSON.parse(fs.readFileSync(`${I}/versions/${v}/${v}.json`));
const f=read(V),m=read('1.12.2'),seen=new Set(),cpath=[];
for(const l of f.libraries.concat(m.libraries)){const [g,a,v,c]=l.name.split(':');if(l.natives||c&&c.startsWith('natives'))continue;
  if(l.rules&&!l.rules.some(r=>r.action==='allow'&&(!r.os||r.os.name==='windows')))continue;
  if(seen.has(g+a))continue;const p=`${I}/libraries/${g.replace(/\./g,'/')}/${a}/${v}/${a}-${v}${c?'-'+c:''}.jar`;
  if(!fs.existsSync(p)){console.log('manjka',p);continue;}seen.add(g+a);cpath.push(p);}
cpath.push(`${I}/versions/1.12.2/1.12.2.jar`);
const list=types.split(','),per=25,n=400,out=`${R}/audit/${name}-klient.json`;
for(const x of [out])if(fs.existsSync(x))fs.unlinkSync(x);
const save=K+'/saves/m17-pravi';for(const x of fs.readdirSync(save))if(x!=='customnpcs')fs.rmSync(save+'/'+x,{recursive:true,force:true});
const cmds=['gamerule doDaylightCycle false','gamerule doWeatherCycle false','gamerule doMobSpawning false','gamerule doFireTick false','gamerule mobGriefing false','gamerule randomTickSpeed 0','time set 6000','weather clear 1000000','gamerule maxEntityCramming 0','setworldspawn 0 4 0','difficulty 1','fill 44 4 -16 76 4 38 minecraft:air',
 "noppes clone grid PERF_BojA 1 20 10 48,4,-12","noppes clone grid PERF_BojB 1 20 10 48,4,2","rwpath 2","rwfast 2","rwdata 2",'rwdiag chunks on 1'];
const job=['world=m17-pravi','createSeed=customnpc-rework','expectNpc='+n,'expectNpcMin='+100,'cam=60.5,17,6,180,42.9','renderDistance=8','fov=70','hideGui=0','sampleMs='+(sample||0),'headwearSkip=1','headwearCheck=0','instancingCheck=0','sceneCheck='+check,'labelCache=1','labelCheck=0','lodStart=32','farView=2','impostorStart=56','renderBox=1','specialPrefix=','settle=4','warmup='+warm,'measure='+meas,'out='+out,...cmds.map((c,i)=>`cmd.${i+1}=${c}`)].join('\n');
const jf=`${R}/audit/${name}.job`;fs.writeFileSync(jf,job);
const args=['-Xmx5G','-Xms2G',`-Djava.library.path=${I}/natives/${V}`,'-Dfml.ignoreInvalidMinecraftCertificates=true','-Dfml.ignorePatchDiscrepancies=true',`-Drwharness=${jf}`,`-Drwset=RwNpcScene=1`,'-cp',cpath.join(';'),f.mainClass,'--username','Preizkus','--version',V,'--gameDir',K,'--assetsDir',I+'/assets','--assetIndex',m.assets,'--uuid','00000000000000000000000000000001','--accessToken','0','--userType','legacy','--tweakClass','net.minecraftforge.fml.common.launcher.FMLTweaker','--versionType','Forge','--width','854','--height','480'];
const log=fs.openSync(`${R}/audit/${name}.log`,'w');const p=cp.spawn(R+'/.tools/jdk8/bin/java.exe',args,{cwd:K,stdio:['ignore',log,log]});
console.log('pid',p.pid);const t0=Date.now();const lim=setTimeout(()=>{console.log('CAS POTEKEL, ustavljam svoj proces',p.pid);p.kill();},280000);
p.on('exit',c=>{clearTimeout(lim);console.log('izhod',c,Math.round((Date.now()-t0)/1000)+' s');if(fs.existsSync(out)){const r=JSON.parse(fs.readFileSync(out));for(const k of Object.keys(r))if(/^(faza|napaka|p50|p95|p99|fps|low|npc|slicic|scena|gpu|zasnova|kamera)/i.test(k))console.log('  ',k,JSON.stringify(r[k]).slice(0,260));}else console.log('ni rezultata');});
