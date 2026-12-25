// node streznik.js [folder in .overnight = m21-streznik] [seconds = 80]: the packaged JAR with all mods of the owner's server in a new survival world.
// A team works, one leads a company, a duel, a climb with the grappling hook; then a restart. Prints what each of them does and suspicious lines of the log.
const cp=require('child_process'),fs=require('fs'),net=require('net');const R='C:/Users/jakak/Desktop/customNPC_rework',K=R+'/.overnight/'+(process.argv[2]||'m21-streznik'),S=+(process.argv[3]||80);
const wait=ms=>new Promise(r=>setTimeout(r,ms)),t0=Date.now(),T=()=>((Date.now()-t0)/1000).toFixed(0)+' s';let all='',cur;
const port=()=>new Promise(r=>{const s=net.createServer();s.listen(0,'127.0.0.1',()=>{const p=s.address().port;s.close(()=>r(p));});});
function start(){let log='',ended=false;const p=cp.spawn(R+'/.tools/jdk8/bin/java.exe',['-Xmx4G','-Dfml.queryResult=confirm','-jar','forge-1.12.2-14.23.5.2855.jar','nogui'],{cwd:K});
  const take=d=>{log+=d;all+=d;};p.stdout.on('data',take);p.stderr.on('data',take);const end=new Promise(r=>p.on('exit',c=>{ended=true;console.log(T(),'exit',c);r();}));
  const until=async(re,from,ms)=>{const e=Date.now()+ms;while(Date.now()<e&&!ended){const m=log.slice(from).match(re);if(m)return m[0];await wait(150);}return null;};
  return {p,end,until,send:async(c,ms)=>{p.stdin.write(c+'\n');await wait(ms||200);},ask:async(c,ms)=>{const f=log.length;p.stdin.write(c+'\n');await wait(ms||600);return log.slice(f).split('\n').map(l=>l.replace(/^.*?\]: /,'').trim()).filter(l=>l&&!/refused duplicate/.test(l));}};}
const lim=setTimeout(()=>{console.log('TIME IS UP');if(cur)cur.p.kill();},420000);
(async()=>{
  fs.rmSync(K+'/svet',{recursive:true,force:true});
  fs.writeFileSync(K+'/server.properties',['level-name=svet','level-seed=rework21','online-mode=false','server-ip=127.0.0.1','server-port='+await port(),'spawn-protection=0','max-tick-time=-1','difficulty=2',''].join('\n'));
  cur=start();if(!await cur.until(/Done \(/,0,230000)){console.log('did not start',all.slice(-2500));cur.p.kill();return;}console.log(T(),'up');
  await cur.send('gamerule keepInventory false');await cur.send('time set 0');
  await cur.send('smart new delo 3',1500);await cur.send('smart delo gather stone_pickaxe 3');
  await cur.send('smart new boj 1',800);await cur.send('smart new tarca 1',800);await cur.send('smart give boj iron_sword');await cur.send('smart boj fight tarca');
  // The hook of Varied Commodities: up a wall of 14 on a platform in the sky.
  await wait(3000);const at=(await cur.ask('smart info delo')).join(' ').match(/\((-?\d+) -?\d+ (-?\d+)\)/);
  if(at){const x=+at[1],z=+at[2];await cur.send(`fill ${x-9} 180 ${z-9} ${x+9} 180 ${z+12} stone`,600);await cur.send(`fill ${x-9} 181 ${z+6} ${x+9} 194 ${z+8} stonebrick`,600);
    await cur.send(`smart new plez 1 ${x} 181 ${z-5}`,3500);console.log((await cur.ask('smart give plez customnpcs:grappling_hook')).join(' '));await cur.send(`smart plez go ${x} 195 ${z+7}`);
    for(let i=0;i<8;i++){await wait(1500);console.log(T(),(await cur.ask('smart info plez',300)).filter(l=>/ dim /.test(l)).join(' ').slice(0,110));}}
  for(let i=0;i<S/20;i++){await wait(20000);for(const t of ['delo','boj'])console.log(T(),(await cur.ask('smart info '+t)).map(l=>l.slice(0,170)).join('\n      '));}
  console.log((await cur.ask('forge tps')).pop());await cur.send('stop',100);await cur.end;
  cur=start();if(!await cur.until(/Done \(/,0,230000)){console.log('did not start again');cur.p.kill();return;}await wait(8000);
  console.log(T(),'again',(await cur.ask('smart list')).join(' | ').slice(0,600));console.log((await cur.ask('smart info delo')).map(l=>l.slice(0,170)).join('\n      '));
  await cur.send('stop',100);await cur.end;clearTimeout(lim);fs.writeFileSync(K+'/m21.log',all);
  const bad=all.split('\n').filter(l=>/NOT patched|noppes\.|npcbaritone|ClassCircularity|NoSuchMethod|NoClassDef|AbstractMethod|NullPointer|stumbled/.test(l)&&/ERROR|WARN|Exception|at noppes|NOT patched/.test(l));
  console.log('suspicious lines',bad.length);for(const b of [...new Set(bad.map(x=>x.replace(/^\[[^\]]*\] /,'').trim()))].slice(0,15))console.log('  ',b.slice(0,220));
})();
