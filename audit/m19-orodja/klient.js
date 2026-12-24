// node klient.js [ime mape v .overnight = m19-klient]: kopija lastnikovega klienta z vsemi modi in koncnima JAR-oma; ukaze bere QA konzola
// (winter-qa.jar, gradlew reobfQaJar) iz <mapa>/qa/ukazi.txt, odgovarja v qa/izhod.txt. Konec: !quit ali 280 s.
const fs=require('fs'),cp=require('child_process');
const R='C:/Users/jakak/Desktop/customNPC_rework',K=R+'/.overnight/'+(process.argv[2]||'m19-klient'),I='C:/Users/jakak/curseforge/minecraft/Install',V='forge-14.23.5.2859';
const read=v=>JSON.parse(fs.readFileSync(`${I}/versions/${v}/${v}.json`));const f=read(V),m=read('1.12.2'),seen=new Set(),cpath=[];
for(const l of f.libraries.concat(m.libraries)){const [g,a,v,c]=l.name.split(':');if(l.natives||c&&c.startsWith('natives'))continue;
  if(l.rules&&!l.rules.some(r=>r.action==='allow'&&(!r.os||r.os.name==='windows')))continue;
  if(seen.has(g+a))continue;const p=`${I}/libraries/${g.replace(/\./g,'/')}/${a}/${v}/${a}-${v}${c?'-'+c:''}.jar`;if(!fs.existsSync(p)){console.log('manjka',p);continue;}seen.add(g+a);cpath.push(p);}
cpath.push(`${I}/versions/1.12.2/1.12.2.jar`);
const args=['-Xmx5G','-Xms2G',`-Djava.library.path=${I}/natives/${V}`,'-Dfml.ignoreInvalidMinecraftCertificates=true','-Dfml.ignorePatchDiscrepancies=true','-Dfml.queryResult=confirm','-Dfml.readTimeout=180','-cp',cpath.join(';'),f.mainClass,'--username','QA_Poveljnik','--version',V,'--gameDir',K,'--assetsDir',I+'/assets','--assetIndex',m.assets,'--uuid','00000000000000000000000000000001','--accessToken','0','--userType','legacy','--tweakClass','net.minecraftforge.fml.common.launcher.FMLTweaker','--versionType','Forge','--width','1280','--height','720'];
const log=fs.openSync(R+'/audit/m19-klient.log','w');const p=cp.spawn(R+'/.tools/jdk8/bin/java.exe',args,{cwd:K,stdio:['ignore',log,log]});
console.log('pid',p.pid);const lim=setTimeout(()=>{console.log('CAS POTEKEL, ustavljam svoj proces',p.pid);p.kill();},Number(process.argv[3]||280000));p.on('exit',c=>{clearTimeout(lim);console.log('izhod',c);});
