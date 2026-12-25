// node plezalci.js [sekund=60] [JAR]: lahek streznik (.overnight/m20-lahek, samo nas mod), stolpi iz tools/qa/plezanje.txt, NPC-ji hodijo gor in dol.
// Izpise za vsakega moza vzpone, sestope in padce; polna sled v audit/m20-plezalci.log.
const cp=require('child_process'),fs=require('fs'),net=require('net'),path=require('path');const R='C:/Users/jakak/Desktop/customNPC_rework',K=R+'/.overnight/m20-lahek',W=R+'/.overnight/obleganje';
const S=+process.argv[2]||60,JAR=process.argv[3]||W+'/dev/build/libs/koncni/CustomNPCs-Rework-1.12.2-with-VariedCommodities-21Nov19.jar',SCENE=fs.existsSync(W)?W:R;
const wait=ms=>new Promise(r=>setTimeout(r,ms)),t0=Date.now(),T=()=>((Date.now()-t0)/1000).toFixed(0)+' s';let log='',ended=false;
const port=()=>new Promise(r=>{const s=net.createServer();s.listen(0,'127.0.0.1',()=>{const p=s.address().port;s.close(()=>r(p));});});
(async()=>{
  for(const f of fs.readdirSync(K+'/mods'))if(f.endsWith('.jar'))fs.unlinkSync(K+'/mods/'+f);fs.copyFileSync(JAR,K+'/mods/'+path.basename(JAR));
  fs.rmSync(K+'/svet',{recursive:true,force:true});fs.cpSync(K+'/predloga',K+'/svet',{recursive:true}); // predloga: raven svet z izhodiscem 0 4 0
  fs.writeFileSync(K+'/server.properties',['level-name=svet','level-type=FLAT','online-mode=false','server-ip=127.0.0.1','server-port='+await port(),'spawn-protection=0','max-tick-time=-1','spawn-monsters=false','spawn-animals=false','spawn-npcs=false','view-distance=6','generate-structures=false'].join('\n'));
  const p=cp.spawn(R+'/.tools/jdk8/bin/java.exe',['-Xmx2G','-Dfml.queryResult=confirm','-Drework.climb.trace=true','-jar','forge-1.12.2-14.23.5.2855.jar','nogui'],{cwd:K});
  console.log('pid',p.pid);const lim=setTimeout(()=>{console.log('CAS POTEKEL');p.kill();},(S+90)*1000);
  p.stdout.on('data',d=>log+=d);p.stderr.on('data',d=>log+=d);const end=new Promise(r=>p.on('exit',c=>{ended=true;console.log(T(),'izhod',c);r();}));
  const until=async(re,from,ms)=>{const e=Date.now()+ms;while(Date.now()<e&&!ended){const m=log.slice(from).match(re);if(m)return m[0];await wait(100);}return null;};
  const send=async(c,ms)=>{p.stdin.write(c+'\n');await wait(ms||4);};
  if(!await until(/Done \(/,0,80000)){console.log('ni se zagnal',log.slice(-2500));p.kill();return;}console.log(T(),'zagnan');
  // Prizor premaknjen k 0, 4, 0 (raven svet ima tla na 4): x+215, y-96, z-400.
  const move=l=>{let c=l.replace(/x=-215,y=125,z=346/g,'x=0,y=29,z=-54');
    c=c.replace(/^\/(fill|setblock|summon customnpcs:customnpc) (.*)$/,(m,k,r)=>{const a=r.split(' ');for(let i=0;i<(k==='fill'?6:3);i++)a[i]=+a[i]+[215,-96,-400][i%3];return '/'+k+' '+a.join(' ');});
    c=c.replace(/\[I;(-?\d+),(-?\d+),(-?\d+)\]/g,(m,x,y,z)=>`[I;${+x+215},${+y-96},${+z-400}]`).replace(/Pos:\[([-\d.]+)d,([-\d.]+)d,([-\d.]+)d\]/,(m,x,y,z)=>`Pos:[${+x+215}d,${+y-96}d,${+z-400}d]`);return c.slice(1);};
  await send('gamerule maxEntityCramming 0');await send('setworldspawn 0 4 0',50);
  const lines=fs.readFileSync(SCENE+'/tools/qa/plezanje.txt','utf8').split('\n').filter(l=>/^\/(fill|setblock|summon customnpcs|entitydata)/.test(l)).slice(-200).filter(l=>!/ (air|dirt|grass)$/.test(l)||/ air$/.test(l)&&!/ -?\d+ 130 -?\d+ air$/.test(l)).map(move);
  for(const l of lines)await send(l,3);await send('rwdiag chunks on 6',100);const from=log.length;await wait(S*1000);
  p.stdin.write('stop\n');await end;clearTimeout(lim);
  const tr=log.slice(from).split('\n').filter(l=>/RWCLIMB/.test(l)).map(l=>l.replace(/^.*RWCLIMB /,''));fs.writeFileSync(R+'/audit/m20-plezalci.log',tr.join('\n'));
  const who={};for(const l of tr){const m=l.match(/t=\d+ (\S+) (up|down|off|FELL)/);if(!m)continue;const w=who[m[1]]=who[m[1]]||{up:0,down:0,off:0,FELL:0};w[m[2]]++;}
  console.table(who);const err=log.split('\n').filter(l=>/Exception|Cannot place|failed|Unable/.test(l));if(err.length)console.log('NAPAKE',err.length,err.slice(0,4).join('\n').slice(0,700));
})();
