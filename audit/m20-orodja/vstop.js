// node vstop.js [mapa=m20-klient]: koliko casa klient lastnika ob vstopu v svet in izstopu znova nalaga vire (jstack vsako sekundo).
const cp=require('child_process'),fs=require('fs');const R='C:/Users/jakak/Desktop/customNPC_rework',K=R+'/.overnight/'+(process.argv[2]||'m20-klient');
fs.writeFileSync(K+'/qa/ukazi.txt','!load QA Bitka\n!wait 200\n!echo v svetu\n!quit\n');fs.rmSync(K+'/qa/izhod.txt',{force:true});
const p=cp.spawn(process.execPath,[R+'/audit/m19-orodja/klient.js',process.argv[2]||'m20-klient','240000'],{stdio:['ignore','pipe','inherit']});let pid=0,n=0,who={};
p.stdout.on('data',d=>{process.stdout.write(d);const m=/pid (\d+)/.exec(d);if(m)pid=m[1];});
const T=()=>new Date().toTimeString().slice(0,8);const load=()=>{try{return fs.readFileSync(K+'/qa/izhod.txt','utf8');}catch(e){return '';}};
const t=setInterval(()=>{if(!pid||!load())return;cp.execFile(R+'/.tools/jdk8/bin/jstack.exe',[String(pid)],{maxBuffer:1e8},(e,o)=>{if(e)return;
  const s=(o.split(/\n\r?\n/).find(x=>/^"(Client thread|main)"/.test(x))||'');if(/func_110541_a|func_110436_a/.test(s)){n++;const w=(/func_110436_a.*\r?\n\s+at ([\w.$]+)/.exec(s)||[])[1]||'?';who[w]=(who[w]||0)+1;}});},1000);
p.on('exit',()=>{clearInterval(t);console.log(T(),'vzorcev z nalaganjem virov',n,JSON.stringify(who));console.log(load().split('\n').filter(l=>/load|ECHO|quit|ERR/i.test(l)).join('\n'));});
