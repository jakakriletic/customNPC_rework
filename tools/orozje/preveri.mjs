// M24: node preveri.mjs - pri vseh puskah in animacijah: konec roke ni viden, pest ni dlje, kot roka seze (nic izpisa = v redu)
import { readFileSync } from 'node:fs';
import { pathToFileURL } from 'node:url';
process.argv[1]='x';
const { pose, along, long } = await import(pathToFileURL(process.cwd()+'/drza.mjs'));
const A='../../dev/src/patch/resources/assets/rwguns/',J=f=>JSON.parse(readFileSync(A+f)),guns=J('guns.json').guns,anims=J('anims.json'),poses=J('poses.json'),s=poses.arm.scale,B=poses.view.back,Z=poses.view.zoom;
for(const g of guns){const as=[[null,1],[g.anim||(g.type==='pistol'?'pistol':'mag'),51]];if(g.cycle)as.push(['cycle_'+g.cycle,51]);for(const [an,n] of as){if(an&&!anims[an])continue;const bad={};for(let i=0;i<n;i++){const u=i/50,p=pose(g.id,{anim:an,u});for(const k of['left','right']){const h=p[k],sh=p[k+'Arm']||poses.arm[k],y=along(h,sh),L=long(h),e=h.map((c,q)=>c+y[q]*L*s);const top=e[1]+2.3*s*Math.abs(y[2])/Math.hypot(y[1],y[2]);const vis=e[2]-B<-.05&&top>.7/Z*(e[2]-B)+.004&&Math.abs(e[0])-2*s<1.24/Z*(B-e[2]);const d=Math.hypot(...h.map((c,q)=>c-sh[q]));if(vis)(bad[k+' konec']??=[]).push(u);if(d>poses.arm.reach+1e-6)(bad[k+' doseg']??=[]).push(u)}}for(const k in bad)console.log(g.id,an,k,bad[k][0]+'..'+bad[k].at(-1))}}
