// node streznik.js <folder in .overnight> [flat|normal] [seconds = 1500] [seed | keep]: a packaged server that stays up. Lines added to <folder>/ukaz.txt go to its console;
// the log is <folder>/tek.log. 'flat' = an endless sea 10 deep (sea level 63), for ships. A file named 'stop' ends it. PORT and JDWP change the ports, XMX the memory, JX adds flags.
const fs=require('fs'),cp=require('child_process'),path=require('path');const R=path.resolve(__dirname,'..','..'),K=path.join(R,'.overnight',process.argv[2]),flat=process.argv[3]!=='normal',S=+(process.argv[4]||1500),SEED=process.argv[5]||'rework21';
if(SEED!=='keep')fs.rmSync(K+'/svet',{recursive:true,force:true});fs.writeFileSync(K+'/ukaz.txt','');fs.rmSync(K+'/stop',{force:true});
fs.writeFileSync(K+'/server.properties',['level-name=svet','level-seed='+SEED,'online-mode=false','server-ip=127.0.0.1','server-port='+(process.env.PORT||25871),'spawn-protection=0','max-tick-time=-1','difficulty=2','spawn-monsters='+!flat,'spawn-animals=true',
  ...(flat?['level-type=FLAT','generate-structures=false','generator-settings=3;minecraft:bedrock,52*minecraft:stone,10*minecraft:water;0;']:[]),''].join('\n'));
const log=fs.createWriteStream(K+'/tek.log');
const p=cp.spawn(R+'/.tools/jdk8/bin/java.exe',['-Xmx'+(process.env.XMX||'3G'),'-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=127.0.0.1:'+(process.env.JDWP||5021),'-Dfml.queryResult=confirm','-Dmovingworld.shiplab=true',...(process.env.JX||'').split(' ').filter(Boolean),'-Drwsmart.trace=true','-Drework.smart.fleet=true','-Drwsmart.fast='+(process.env.FAST||1),'-jar','forge-1.12.2-14.23.5.2855.jar','nogui'],{cwd:K});
p.stdout.pipe(log,{end:false});p.stderr.pipe(log,{end:false});let at=0;
const t=setInterval(()=>{const b=fs.readFileSync(K+'/ukaz.txt','utf8');if(b.length>at){const s=b.slice(at,b.lastIndexOf('\n')+1);at+=s.length;for(const l of s.split('\n'))if(l.trim()){log.write('>>> '+l+'\n');p.stdin.write(l+'\n');}}if(fs.existsSync(K+'/stop')){fs.rmSync(K+'/stop');p.stdin.write('stop\n');}},150);
setTimeout(()=>p.stdin.write('stop\n'),S*1000);p.on('exit',c=>{clearInterval(t);console.log('exit',c);process.exit(0);});
