// node otroci.js <vzorci.json> <nit> <metoda> [globina=3]: kaj se dogaja pod metodo (vrstice, sesteto).
const d=JSON.parse(require('fs').readFileSync(process.argv[2],'utf8')).recording.events,[,,,t,m]=process.argv,G=+process.argv[5]||3,c={};let n=0;
for(const e of d){const v=e.values;if(!v.sampledThread||v.sampledThread.javaName!==t||!v.stackTrace)continue;n++;const f=v.stackTrace.frames.map(x=>x.method.type.name.split('/').pop().split('.').pop()+'.'+x.method.name+':'+x.lineNumber);let i=-1;f.forEach((x,j)=>{if(x.includes(m))i=j;});if(i<0)continue;const s=f.slice(Math.max(0,i-G),i+1).reverse().join(' > ');c[s]=(c[s]||0)+1;}
for(const [s,x] of Object.entries(c).sort((a,b)=>b[1]-a[1]).slice(0,16))console.log((100*x/n).toFixed(1)+' %  '+s);
