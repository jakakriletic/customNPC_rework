// node pozeni.js <min> : poskusni server; ukazi v datoteki ukazi, dnevnik tek.log
const fs=require('fs'),{spawn}=require('child_process'),K=__dirname; const env={...process.env}; delete env.NoDefaultCurrentDirectoryInExePath;
const p=spawn(K+'/../../.tools/jdk8/bin/java.exe',['-Xmx5G','-Dfml.queryResult=confirm','-Drwsmart.fast='+(process.argv[3]||6),'-jar','forge-1.12.2-14.23.5.2855.jar','nogui'],{cwd:K,env}),out=fs.createWriteStream(K+'/tek.log'),box=K+'/ukazi';
fs.writeFileSync(K+'/pid',''+p.pid); p.stdout.on('data',d=>out.write(d)); p.stderr.on('data',d=>out.write(d)); fs.rmSync(box,{force:true});
setInterval(()=>{ try{ if(fs.existsSync(box)){ const t=fs.readFileSync(box,'utf8'); fs.rmSync(box); for(const c of t.split('\n').filter(Boolean)){ out.write('>>> '+c+'\n'); p.stdin.write(c+'\n'); } } }catch(e){} },200);
setTimeout(()=>p.stdin.write('stop\n'),process.argv[2]*60000); p.on('exit',c=>{console.log('konec',c);process.exit(0);});
