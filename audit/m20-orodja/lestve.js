// node lestve.js [dnevnik]: iz sledi RWCLIMB za vsako lestev, kdaj se je kdo prijel, koliko casa je bil na njej in koliko jih je bilo hkrati.
const L=require('fs').readFileSync(process.argv[2]||'audit/m20-streznik.log','utf8').split('\n').filter(l=>/RWCLIMB t=/.test(l)),on={},lad={};
for(const l of L){const m=l.match(/t=(\d+) (.+?) (up|down|off|FELL)\b(.*)/);if(!m)continue;const t=+m[1];
  if(m[3]==='up'||m[3]==='down'){const k=(m[4].match(/\[([-\d.]+), [-\d.]+, ([-\d.]+)/)||[]).slice(1).join(' ');on[m[2]]={k,t};(lad[k]=lad[k]||[]).push({a:t,b:0,who:m[2]});}
  else if(m[3]==='off'&&on[m[2]]){const e=lad[on[m[2]].k].find(e=>e.who===m[2]&&!e.b);if(e){e.b=t;e.how=m[4].trim();}delete on[m[2]];}}
for(const k in lad){const v=lad[k];let most=0,sum=0;for(const e of v){if(e.b)sum+=e.b-e.a;most=Math.max(most,v.filter(o=>o.a<=e.a&&(o.b||1e9)>e.a).length);}
  console.log(k.padEnd(16),'mož',v.length,'hkrati',most,'povpr.',(sum/v.length|0),'tikov; prijeli',v.map(e=>e.a).join(' '));}
const n={};for(const k in lad)for(const e of lad[k]){const h=(e.how||'?').replace(/still=\d+/,m=>+m.slice(6)>20?'dolgo':'').replace(/at .*/,'');n[h]=(n[h]||0)+1;}console.log(n);
