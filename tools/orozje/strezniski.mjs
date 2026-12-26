// node strezniski.mjs <minecraft.jar with MCP names> <folder of compiled classes> <javap>: finds calls from the common classes of the guns to members that a dedicated server
// does not have (@SideOnly(CLIENT)). No output = fine.
import {execFileSync} from 'node:child_process';import fs from 'node:fs';import path from 'node:path';
const [,,jar,out,javap]=process.argv,dir=path.join(out,'noppes/npcs/rework/guns');
const run=a=>{try{return execFileSync(javap,a,{encoding:'utf8',maxBuffer:1<<28,stdio:['ignore','pipe','ignore']});}catch(e){return e.stdout||'';}};
const refs=new Map();
for(const f of fs.readdirSync(dir).filter(x=>x.endsWith('.class')))for(const m of run(['-p','-c',path.join(dir,f)]).matchAll(/\/\/ (?:Interface)?(?:Method|Field) (net\/minecraft\/[\w$\/]+)\.("?[\w$<>]+"?):(\S+)/g))refs.set(m[1]+' '+m[2].replace(/"/g,'')+' '+m[3],f);
const cache=new Map();
// javap 8 prints an annotation as #68(#69=e#70.#71): the numbers stand for texts of the constant pool
const client=(t,pool)=>[...t.matchAll(/=e#(\d+)\.#(\d+)\)/g)].some(a=>/relauncher\/Side;/.test(pool.get(a[1]))&&pool.get(a[2])==='CLIENT');
const load=c=>{if(!cache.has(c)){const t=run(['-p','-v','-cp',jar,c.replace(/\//g,'.')]).replace(/\r/g,''),pool=new Map([...t.matchAll(/^ *#(\d+) = Utf8 +(.*)$/gm)].map(x=>[x[1],x[2]]));
  const a=t.indexOf('\n{'),z=t.lastIndexOf('\n}'),o={sup:(t.match(/^[\w ]*(?:class|interface) \S+ extends ([\w.$]+)/m)||[])[1],side:new Set(),has:new Set(),all:client(t.slice(z),pool)};
  for(const b of t.slice(a+2,z).split(/\n(?=  \S)/)){const d=b.match(/\n    descriptor: (\S+)/),h=b.split('\n')[0];if(!d)continue;const p=h.indexOf('('),q=(p<0?h.replace(/;.*/,''):h.slice(0,p)).trim().split(' ').pop(),k=(q.includes('.')?'<init>':q)+' '+d[1];
    o.has.add(k);if(client(b,pool))o.side.add(k);}
  cache.set(c,o);}return cache.get(c);};
let n=0;for(const [r,f] of refs){const [c,m,d]=r.split(' ');for(let k=c;k&&k.startsWith('net/minecraft');){const o=load(k);if(o.all){console.log('client-only class',k,'in',f);break;}if(o.has.has(m+' '+d)){n++;if(o.side.has(m+' '+d))console.log('client-only',k+'.'+m+d,'in',f);break;}k=o.sup&&o.sup.replace(/\./g,'/');}}
console.error(refs.size+' uses, '+n+' found in Minecraft');
