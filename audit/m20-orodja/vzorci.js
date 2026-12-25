// node vzorci.js <pid> <st. vzorcev> [nit ...]: kje je nit med risanjem ali tickom; jstack vsakih ~0,3 s, sestevek po okvirih.
const cp=require('child_process'),J='C:/Program Files/Java/jdk1.8.0_202/bin/jstack.exe';const [pid,n]=[process.argv[2],+process.argv[3]||40],T=process.argv.slice(4).length?process.argv.slice(4):['Client thread','Server thread'];
const seen={};for(const t of T)seen[t]={top:{},in:{},n:0};
for(let i=0;i<n;i++){let s;try{s=cp.execFileSync(J,[pid],{encoding:'utf8',maxBuffer:1<<28,timeout:15000});}catch(e){continue;}
  for(const t of T){const a=s.indexOf('"'+t+'"');if(a<0)continue;const b=s.slice(a,s.indexOf('\n\n',a)<0?undefined:s.indexOf('\n\n',a)).split(/\r?\n/).filter(l=>/^\s+at /.test(l)).map(l=>l.trim().slice(3).replace(/\(.*:(\d+)\)/,':$1').replace(/\(.*\)/,''));
    if(!b.length)continue;const S=seen[t];S.n++;S.top[b[0]]=(S.top[b[0]]||0)+1;for(const f of new Set(b.map(x=>x.replace(/:\d+$/,''))))S.in[f]=(S.in[f]||0)+1;}}
for(const t of T){const S=seen[t];console.log('== '+t+' vzorcev '+S.n);const p=(o,k)=>Object.entries(o).sort((a,b)=>b[1]-a[1]).slice(0,k).map(([f,c])=>`  ${(100*c/S.n).toFixed(0).padStart(3)} %  ${f}`).join('\n');console.log('na vrhu:\n'+p(S.top,14));console.log('skupaj z vsem pod sabo:\n'+p(S.in,46));}
