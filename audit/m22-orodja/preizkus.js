// node preizkus.js <folder in .overnight> konji|ladja [pot|hisa|boj]: starts streznik.js there and checks the finished JAR in about two minutes.
// konji: 20 riders 500 blocks over a wood, a hill, a river and a bay; a goal inside a house; 8 riders against 8 on foot.
// ladja: 20 on a galleon that circles and heaves; a ladder and steps built on her; a fight on her deck; ashore over the rail.
const fs=require('fs'),cp=require('child_process'),path=require('path');const R=path.resolve(__dirname,'..','..'),K=path.join(R,'.overnight',process.argv[2]),what=process.argv[3],part=process.argv[4];
const sleep=ms=>Atomics.wait(new Int32Array(new SharedArrayBuffer(4)),0,0,ms),log=()=>fs.readFileSync(K+'/tek.log').toString('utf8'),cmd=(...c)=>{for(const x of c){fs.appendFileSync(K+'/ukaz.txt',x+'\n');sleep(350);}},ask=(ms,...c)=>{const n=log().length;cmd(...c);sleep(ms);return log().slice(n);};
let bad=0;const say=(ok,t)=>{if(!ok)bad++;console.log((ok?'OK   ':'FAIL ')+t);};
fs.writeFileSync(K+'/tek.log','');const p=cp.spawn(process.execPath,[__dirname+'/streznik.js',process.argv[2],what==='ladja'?'flat':'normal','900'],{stdio:'ignore',env:what==='ladja'?{...process.env,PORT:25873,JDWP:5023}:process.env});
for(let i=0;i<120&&!log().includes('Done (');i++)sleep(1000);
const men=t=>[...ask(900,'smart info '+t).matchAll(/: (\S+) dim (-?\d+) \((-?\d+) (-?\d+) (-?\d+)\) hp (\d+)  (.*)/g)].map(m=>({x:+m[3],y:+m[4],z:+m[5],hp:+m[6],on:/na konju/.test(m[7])}));
const tps=()=>+(ask(600,'forge tps').match(/Overall : Mean tick time: ([\d,.]+)/)||[0,'99'])[1].replace(',','.');
const deck=()=>[...ask(700,'shiplab ents').matchAll(/ent CustomNpc id=(\d+) .*deck=(-?[\d.]+),(-?[\d.]+),(-?[\d.]+)/g)].map(m=>m.slice(1).map(Number));
cmd('gamerule doDaylightCycle false','gamerule doMobSpawning false','gamerule doWeatherCycle false','time set 1000');
if(what==='konji'){
 if(!part||part==='pot'){
  cmd('smart new k 10','smart new k 10','smart k stop');sleep(10000);cmd('smart k cavalry');sleep(3000);cmd('smart k go 660 70 248');const t0=Date.now();let l=[],top=0,tick=[];
  for(let i=0;i<60;i++){sleep(2500);tick.push(tps());l=men('k');top=Math.max(top,l.filter(m=>m.on).length);if(l.length&&l.every(m=>Math.hypot(m.x-660,m.z-248)<45))break;}
  const d=l.map(m=>Math.round(Math.hypot(m.x-660,m.z-248)));say(l.length===20&&d.every(x=>x<45),`${d.filter(x=>x<45).length}/20 riders there after ${Math.round((Date.now()-t0)/1000)} s; most in the saddle at once ${top}; tick ${Math.min(...tick)}-${Math.max(...tick)} ms`);
  say(!/umrl sem/.test(log()),'nobody died on the way; least health '+Math.min(...l.map(m=>m.hp)));cmd('smart remove k');
 }if(!part||part==='hisa'){
  cmd('smart new h 4 162 71 248','smart h stop');sleep(9000);cmd('smart h cavalry','fill 214 66 214 246 71 246 grass','fill 214 72 214 246 92 246 air','fill 226 71 226 234 76 234 stone','fill 227 72 227 233 75 233 air','fill 230 72 226 230 73 226 air');sleep(3000);cmd('smart h go 230 72 230');sleep(22000);
  l=men('h');say(l.filter(m=>!m.on&&Math.hypot(m.x-230,m.z-230)<5&&m.y<76).length>=3,'in the house on foot: '+l.map(m=>`${m.x} ${m.y} ${m.z}${m.on?' on horse':''}`).join(', '));cmd('smart remove h');
 }if(!part||part==='boj'){
  cmd('smart new e 8 240 72 200','smart new f 8 285 72 200','smart e stop','smart f stop');sleep(9000);cmd('smart e cavalry');for(const g of ['iron_sword','iron_chestplate','shield'])cmd('smart give e '+g,'smart give f '+g);sleep(2500);const n=log().length;cmd('smart e fight f','smart f fight e');sleep(20000);
  const s=log().slice(n),c=t=>(s.match(new RegExp('\\['+t+'\\] \\S+ umrl sem','g'))||[]).length;say(c('f')>c('e'),`8 riders against 8 on foot, 20 s: fallen riders ${c('e')}, men on foot ${c('f')}; horses that died with their riders ${(s.match(/death Horse/g)||[]).length}`);
 }
}else{
  cmd('shiplab load -64 -64 200 64','shiplab build galeon 0 61 0');for(let x=18;x<22;x++)for(let z=3;z<6;z++)cmd1(`shiplab setblock @ ${x} 3 ${z} planks`);
  function cmd1(c){fs.appendFileSync(K+'/ukaz.txt',c+'\n');}
  for(let y=0;y<3;y++)cmd1(`shiplab setblock @ 18 ${y} 4 planks`);for(let y=0;y<4;y++)cmd1(`shiplab setblock @ 17 ${y} 4 ladder 4`);for(let i=0;i<4;i++)cmd1(`shiplab setblock @ ${25+i} ${i} -4 planks`);for(let x=28;x<31;x++)for(let z=-5;z<-2;z++)cmd1(`shiplab setblock @ ${x} 3 ${z} planks`);
  sleep(1500);cmd('smart new g 10 26 71 0','smart g stop','smart new h 10 34 71 0','smart h stop');sleep(10000);
  const a=deck();cmd('shiplab motion @ circle 20 400');sleep(10000);const b=deck();const slid=Math.max(...a.map(v=>{const w=b.find(q=>q[0]===v[0]);return w?Math.hypot(w[1]-v[1],w[3]-v[3]):99;}));say(a.length===20&&slid<1,`20 men, 10 s in a circle at 0.31 a tick: the farthest slid ${slid.toFixed(2)} blocks; tick ${tps()} ms`);
  cmd('shiplab clear');sleep(500);cmd('smart remove g','smart remove h','shiplab build galeon 0 61 0');for(let x=18;x<22;x++)for(let z=3;z<6;z++)cmd1(`shiplab setblock @ ${x} 3 ${z} planks`);for(let y=0;y<3;y++)cmd1(`shiplab setblock @ 18 ${y} 4 planks`);for(let y=0;y<4;y++)cmd1(`shiplab setblock @ 17 ${y} 4 ladder 4`);for(let i=0;i<4;i++)cmd1(`shiplab setblock @ ${25+i} ${i} -4 planks`);for(let x=28;x<31;x++)for(let z=-5;z<-2;z++)cmd1(`shiplab setblock @ ${x} 3 ${z} planks`);
  sleep(1500);cmd('smart new g 5 26 71 0','smart g stop','smart new h 5 34 71 0','smart h stop');sleep(10000);cmd('shiplab motion @ bob 0.4 80','smart g go 32 74 4','smart h go 41 74 -4');sleep(10000);let d=deck();say(d.filter(v=>v[2]>2.5).length>=9,`up a ladder and up steps while she heaves: ${d.filter(v=>v[2]>2.5).length}/10`);
  cmd('smart g go 14 70 0','smart h go 14 70 0');sleep(10000);d=deck();say(d.filter(v=>v[2]<0.6&&v[2]>-1).length>=9,`and down on deck again: ${d.filter(v=>v[2]<0.6&&v[2]>-1).length}/10`);
  for(const g of ['iron_sword','iron_chestplate'])cmd('smart give g '+g,'smart give h '+g);cmd('shiplab motion @ circle 20 400');sleep(1500);const n=log().length;cmd('smart g fight h','smart h fight g');sleep(15000);const s=log().slice(n);d=deck();
  say(/umrl sem/.test(s)&&(s.match(/inWater=1/g)||[]).length===0,`fight on deck under way: fallen ${(s.match(/umrl sem/g)||[]).length}, of them in the sea ${(s.match(/inWater=1/g)||[]).length}, back on board ${(s.match(/back at his ship/g)||[]).length}, now off the ship ${d.filter(v=>v[2]<-1).length}`);
}
say(!/stumbled|lost the thread|Exception/.test(log()),'no errors in the log');fs.writeFileSync(K+'/stop','');sleep(6000);console.log(bad?bad+' FAILED':'ALL OK');process.exit(bad);
