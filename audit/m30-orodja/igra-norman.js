// Norman v pravi igri z vsemi modi: tabor, vrste, boj, pospravljanje; slike v m27-klient/screenshots
const fs=require('fs'),{spawn}=require('child_process');const O='C:/Users/jakak/Desktop/customNPC_rework/.overnight/',H=O+'um/odprto/',P=O+'m27-gradnja/audit/m27-orodja/paket.js',S=O+'m27-streznik/tek.log',C=H+'igra.txt',F=C+'.out';
const sleep=m=>new Promise(r=>setTimeout(r,m)),rd=f=>{try{return fs.readFileSync(f,'utf8')}catch(e){return''}},until=async(f,re,s,from=0)=>{for(let i=0;i<s*5;i++){if(re.test(rd(f).slice(from)))return true;await sleep(200)}return false};
const cmd=c=>fs.writeFileSync(O+'m27-streznik/ukazi',c+'\n'),cl=async c=>{while(fs.existsSync(C+'.more'))await sleep(100);fs.writeFileSync(C+'.more',c.join('\n')+'\n')};
const show=(a)=>console.log(rd(S).slice(a).split('\n').filter(l=>/RWSOUL|camp|Exception|gone/.test(l)&&!/may speak/.test(l)).map(l=>l.replace(/^\[(\d+:\d+:\d+)\].*?RWSOUL/,'$1').slice(0,330)).join('\n'));
(async()=>{fs.writeFileSync(C,'wait 20\n');fs.rmSync(F,{force:true});fs.rmSync(C+'.more',{force:true});fs.writeFileSync(S,'');
const s=spawn('node',[P,'streznik','m27-streznik','12'],{stdio:'inherit'}),k=spawn('node',[P,'klient','m27-klient',C,'25893','QA_Poveljnik'],{stdio:'inherit'});const t0=Date.now();
console.log('server',await until(S,/Done \(/,200),'client',await until(S,/QA_Poveljnik joined/,260),((Date.now()-t0)/1000|0)+' s');await sleep(5000);
cmd('op QA_Poveljnik\ngamemode 1 QA_Poveljnik\nweather clear\ntime set 2000\ngamerule doDaylightCycle false');await sleep(1500);
let a=rd(S).length;await cl(['cmd soul stage','wait 160','face Norman','wait 10','shot n1']);await until(S,/men with him/,30,a);await sleep(12000);show(a);
const say=async(t,re,w,shot)=>{const a=rd(S).length;console.log('\n### '+t);await cl(['chat '+t]);await until(S,re,w,a);await sleep(3000);if(shot)await cl(['face Norman','wait 10','shot '+shot]);await sleep(1500);show(a)};
await say('Norman, kdo si in koga imaš tu?',/RWSOUL spoke/,30,'n2');
await say('Norman, zberi četo in jo postroji pred mano.',/line_up/,60);await sleep(12000);await cl(['shot n3']);await sleep(1500);
a=rd(S).length;await cl(['cmd soul stage foes 15']);await until(S,/rebels camp/,10,a);await sleep(1500);
await say('Norman, napadi upornike! Potem pripelji četo nazaj v tabor.',/The fight is over/,150,'n4');await until(S,/You are there now|did not get/,40);await sleep(4000);show(a);
a=rd(S).length;await cl(['voice','chatlog','cmd soul stage clear']);await until(S,/gone/,15,a);show(a);console.log('klient:',rd(F).slice(-1200));
await cl(['quit']);await sleep(4000);cmd('stop');await sleep(12000);process.exit()})();
