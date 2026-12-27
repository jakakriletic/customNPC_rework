// The packaged JAR with all mods: an open microphone, a talk with sentences for others in between. node igra.js
const fs=require('fs'),{spawn,execFileSync}=require('child_process');const O='C:/Users/jakak/Desktop/customNPC_rework/.overnight/',H=O+'um/odprto/' /* recordings made with reci.js */,P=O+'m27-gradnja/audit/m27-orodja/paket.js',S=O+'m27-streznik/tek.log',C=H+'igra.txt',F=C+'.out';
const sleep=m=>new Promise(r=>setTimeout(r,m)),rd=f=>{try{return fs.readFileSync(f,'utf8')}catch(e){return''}},until=async(f,re,s,from=0)=>{for(let i=0;i<s*5;i++){if(re.test(rd(f).slice(from)))return true;await sleep(200)}return false};
const cmd=c=>fs.writeFileSync(O+'m27-streznik/ukazi',c+'\n'),cl=c=>fs.writeFileSync(C+'.more',c.join('\n')+'\n');
(async()=>{fs.writeFileSync(C,'wait 20\n');fs.rmSync(F,{force:true});fs.writeFileSync(S,'');
fs.copyFileSync(H+'nic.wav',H+'mic.wav');
const s=spawn('node',[P,'streznik','m27-streznik','12'],{stdio:'inherit'});const k=spawn('node',[P,'klient','m27-klient',C,'25893','QA_Poveljnik','-Drwsoul.mic='+H+'mic.wav'],{stdio:'inherit'});

console.log('server',await until(S,/Done \(/,200),'client',await until(S,/QA_Poveljnik joined/,240));await sleep(6000);
cmd('op QA_Poveljnik\ngamemode 1 QA_Poveljnik\nweather clear\ntime set 2000');await sleep(1500);
cl(['cmd soul new gregor','wait 100','voice','shot odprt']);await sleep(9000);
const say=async(n,wait)=>{const a=rd(S).length,b=rd(F).length;console.log('\n### '+(n.startsWith('*')?'chat: '+n.slice(1):n));if(n.startsWith('*'))cl(['chat '+n.slice(1)]);else fs.copyFileSync(H+n+'.wav',H+'mic.wav'),fs.utimesSync(H+'mic.wav',new Date(),new Date());await sleep(wait*1000);
 cl(['voice','chatlog']);await sleep(1300);console.log(rd(S).slice(a).split('\n').filter(l=>/RWSOUL/.test(l)&&!/may speak/.test(l)).map(l=>l.replace(/^\[(\d+:\d+:\d+)\].*?RWSOUL/,'$1')).join('\n').slice(0,1800));console.log('  klient:',rd(F).slice(b).trim().split('\n').map(x=>x.slice(0,330)).join('\n  '))};
await say('nic',6);await say('kako',10);await say('nadalj',11);await say('mami',8);await say('lag',8);await say('*Gregor, kaj misliš o galebih?',10);
const c=rd(S).length;console.log('\n### klic in premor');fs.copyFileSync(H+'ime.wav',H+'mic.wav');fs.utimesSync(H+'mic.wav',new Date(),new Date());await until(S,/that was for/,9,c);await sleep(700);await say('zid',13);console.log(rd(S).slice(c).split('\n').filter(l=>/<-/.test(l)).join('\n'));
const a=rd(S).length;fs.copyFileSync(H+'hisa.wav',H+'mic.wav');fs.utimesSync(H+'mic.wav',new Date(),new Date());await until(S,/RWSOUL spoke/,25,a);await sleep(1500);await say('ustavi',8);
// his own words come back out of the loudspeakers
const own=[...rd(S).matchAll(/RWSOUL gregor -> (.*)/g)].map(m=>m[1].trim()).filter(x=>x.length>30).pop();execFileSync('node',[H+'reci.js','odmev',own.split(/(?<=[.!?])\s/)[0]]);console.log('\nodmev:',own.split(/(?<=[.!?])\s/)[0]);
await say('odmev',9);
cl(['quit']);await sleep(4000);cmd('stop');await sleep(15000);try{k.kill()}catch(e){}process.exit()})();
