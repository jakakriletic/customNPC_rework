// node mirni.js <folder>: after vojna.js with a town and without armies near: who chose a slower life (M23.2) sleeps alone and wakes for a player, a blow and after a restart of the choice.
const fs=require('fs'),path=require('path'),K=path.join(__dirname,'..','..','.overnight',process.argv[2]);const sleep=ms=>new Promise(r=>setTimeout(r,ms)),log=()=>fs.readFileSync(K+'/tek.log','utf8'),cmd=(...c)=>fs.appendFileSync(K+'/ukaz.txt',c.join('\n')+'\n');
const ask=async()=>{const f=log().length;cmd('rwquiet');for(let i=0;i<40;i++){await sleep(50);const m=/RWQUIET chosen=(\d+) slowNow=(\d+)/.exec(log().slice(f));if(m)return [+m[1],+m[2]];}return [-1,-1];};
let bad=0;const say=(ok,t)=>{if(!ok)bad++;console.log((ok?'PASS ':'FAIL ')+t);};
(async()=>{
 cmd('rwquiet npc @e[type=customnpcs:customnpc] off','rwquiet faction 1 off','rwdiag viewers 0 400 -480');await sleep(1500);let r=await ask();say(r[0]===0&&r[1]===0,'nobody chosen, nobody slow: '+r);
 cmd('rwquiet faction 1 on');await sleep(15000);r=await ask();say(r[1]>r[0]*0.4,'alone: slow '+r[1]+' of '+r[0]);
 cmd('effect @e[tag=vojna,name=Obrtnik] minecraft:instant_damage 1 0');await sleep(150);let h=await ask();say(h[1]<r[1]-150,'after a blow to every craftsman: slow '+h[1]);
 await sleep(18000);r=await ask();cmd('rwdiag viewers 1 400 -480 1');await sleep(700);h=await ask();say(h[1]<r[1]*0.6,'a player in the town: slow '+r[1]+' -> '+h[1]);
 cmd('rwdiag viewers 0 400 -480');await sleep(2500);r=await ask();say(r[1]>h[1],'the player gone: slow '+r[1]);
 cmd('rwquiet faction 1 off','rwquiet npc @e[tag=vojna,name=Obrtnik] on');await sleep(3000);r=await ask();say(r[0]>0&&r[1]>r[0]*0.5,'chosen one by one: slow '+r[1]+' of '+r[0]);
 cmd('rwquiet npc @e[type=customnpcs:customnpc] off');await sleep(1000);r=await ask();say(r[1]===0,'choice taken back: '+r);say(!/Exception/.test(log()),'no exception');console.log(bad?'FAILED '+bad:'ALL PASS');
})();
