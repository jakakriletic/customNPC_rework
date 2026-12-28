import fs from 'fs';let t=0,seen=new Map;for(const l of fs.readFileSync(process.argv[2],'utf8').split('\n')){const p=l.split(' ');if(p[0]=='T')t=+p[1]/1e9;if(p[0]=='S'&&!seen.has(p[1]))seen.set(p[1],[t,p[2]])}
const by={};for(const [t,n] of seen.values()){const k=n.replace(/\d*\.ogg/,'').replace('sounds/','');(by[k]=by[k]||[]).push(t.toFixed(1))}
for(const k of Object.keys(by).sort((a,b)=>by[b].length-by[a].length))console.log(by[k].length,k,by[k].slice(-14).join(' '));
