// podri.js : za hip zazene lastnikov server, prek AI Builderja razveljavi posel 98, shrani in ugasne (samo proces, ki ga je sam zagnal)
const {spawn,spawnSync}=require('child_process'),fs=require('fs'),S='C:/Users/jakak/Desktop/Servers/novadvantura',O=__dirname;
const env={...process.env}; delete env.NoDefaultCurrentDirectoryInExePath;
const p=spawn('C:/Program Files/Java/jdk1.8.0_202/bin/java.exe',['-server','-Xms4G','-Xmx10G','-XX:+UseG1GC','-Dfml.readTimeout=180','-jar','forge-1.12.2-14.23.5.2855.jar','nogui'],{cwd:S,env}),log=fs.createWriteStream(O+'/podri.log');
const say=c=>{log.write('>>> '+c+'\n');p.stdin.write(c+'\n');}; let up=false;
const d=x=>{log.write(x); if(!up&&/Done \(/.test(x)){up=true; setTimeout(()=>{ if(/joined the game/.test(fs.readFileSync(O+'/podri.log','utf8'))) log.write('IGRALEC\n');
 const r=spawnSync('C:/Users/jakak/AppData/Local/Programs/Python/Python314/python.exe',['-X','utf8','posel.py','razveljavi','98'],{cwd:O,encoding:'utf8'}); console.log(r.stdout,r.stderr.slice(-300));
 setTimeout(()=>{ if(/joined the game/.test(fs.readFileSync(O+'/podri.log','utf8'))){console.log('igralec je na serverju, ne ugasnem');return;} say('save-all'); setTimeout(()=>say('stop'),4000);},8000);},8000);} };
p.stdout.on('data',d);p.stderr.on('data',d);p.on('exit',c=>{console.log('ugasnjen',c);process.exit(0);});
