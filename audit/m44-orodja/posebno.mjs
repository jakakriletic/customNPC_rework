// node posebno.mjs [samo=teren,streha,pot,prijatelj,npc,smrt] [brez] > keys.txt : posebni primeri urokov M44: razgiban teren, streha, zid, hoja, prijatelj, CustomNPC, smrt sredi uroka (konec: quit, z "brez" ostane odprto)
const o = ['cmd gamerule doMobSpawning false', 'cmd gamerule sendCommandFeedback false', 'cmd gamerule doMobLoot false', 'cmd time set 4500', 'cmd weather clear', 'cmd gamemode 1', 'orbit off', 'gui on', 'view 0', 'cmd difficulty 2', 'cmd tp @p 6000 4 0 0 4', 'wait 160'];
const only = (process.argv.find(a => a.startsWith('samo=')) || 'samo=teren,streha,pot,prijatelj,npc,smrt').slice(5).split(',');
let n = Math.floor(Math.random() * 40);
const HP = 'Attributes:[{Name:"generic.maxHealth",Base:200}],Health:200f';
const place = name => { const x = 6000 + n++ * 64; o.push('wait 1'); o.push('say ' + name, `cmd tp @p ${x} 4 0 0 4`, 'wait 40', 'cmd kill @e[type=!player]', `cmd fill ${x - 14} 4 -10 ${x + 14} 20 30 air`, 'wait 3', 'slot 0'); return x; };
const staff = (k, t) => o.push(`cmd replaceitem entity @p slot.hotbar.0 variedcommodities:${k}_staff`, 'wait 12', 'wizard pick ' + t, 'wait 2');
const cast = (hold, name, after) => { o.push(name.includes('npc') ? 'aim' : 'aim Husk', 'wait 2', 'use on', 'wait ' + hold, 'use off'); after.forEach((w, i) => o.push('wait ' + w, `shot ${name}-${'abcdefgh'[i]}`)); };
const husks = (x, y = 4, z = 9) => { for (const [dx, dz] of [[0, 0], [2.5, 2], [-2.5, 1.5]]) o.push(`cmd summon husk ${x + dx} ${y} ${z + dz} {NoAI:1,Rotation:[180f],${HP}}`); o.push('wait 8'); };
for (const [k, t, hold, after] of [['stone', 2, 11, [5, 5]], ['stone', 5, 22, [6, 12]], ['wooden', 5, 20, [12, 5]], ['frost', 4, 18, [4, 6, 10]], ['frost', 5, 22, [6, 8]], ['demonic', 2, 11, [8]], ['demonic', 5, 20, [10, 16]], ['diamond', 4, 17, [8]], ['stone', 4, 16, [12, 160, 4, 6]]]) if (only.includes('teren')) {
  const x = place(`teren ${k}${t}`); staff(k, t);
  o.push(`cmd fill ${x - 5} 4 5 ${x + 1} 4 16 grass`, `cmd fill ${x - 3} 5 7 ${x + 3} 5 14 stone`, `cmd fill ${x + 2} 4 1 ${x + 5} 4 6 stonebrick`); husks(x, 6); cast(hold, `x-teren-${k}${t}`, after); o.push('near', 'wait 10');
}
for (const [k, t, hold, after] of [['stone', 6, 32, [20, 22]], ['iron', 6, 30, [18, 10]], ['mithril', 6, 32, [30, 50]], ['bronze', 6, 30, [30]], ['wooden', 6, 32, [30]], ['diamond', 6, 32, [30, 20]], ['mithril', 4, 17, [14]], ['demonic', 6, 32, [30, 20]]]) if (only.includes('streha')) {
  const x = place(`streha ${k}${t}`); staff(k, t);
  o.push(`cmd fill ${x - 8} 9 -4 ${x + 8} 9 18 planks`, `cmd fill ${x - 8} 4 18 ${x + 8} 9 18 planks`); husks(x); cast(hold, `x-streha-${k}${t}`, after); o.push('near', 'wait 10');
}
if (only.includes('pot')) { const x = place('pot'); staff('frost', 2); o.push(`cmd fill ${x - 6} 3 4 ${x + 6} 3 24 water`, 'use on', 'wait 9', 'use off', 'look 0 20', 'sprint on', 'ahead on', 'wait 20', 'shot x-pot-a', 'wait 20', 'shot x-pot-b', 'look 180 20', 'wait 1', 'shot x-pot-c', 'ahead off', 'state', 'wait 180', 'shot x-pot-d'); }
if (only.includes('prijatelj')) { const x = place('prijatelj'); staff('stone', 6); husks(x); o.push(`cmd summon wolf ${x + 1} 4 8 {NoAI:1,Tame:1,Health:20f,Sitting:1}`, `cmd summon villager ${x - 1} 4 8 {NoAI:1}`, 'wait 8'); cast(32, 'x-prijatelj', [50]); o.push('near'); }
for (const [k, t, hold] of [['golden', 4, 16], ['frost', 6, 32], ['frost', 3, 16]]) if (only.includes('npc')) { const x = place(`npc ${k}${t}`); staff(k, t); o.push(`cmd summon customnpcs:customnpc ${x} 4 7`, `cmd summon customnpcs:customnpc ${x + 2} 4 8`, 'wait 12'); cast(hold, `x-npc-${k}${t}`, [12]); o.push('near', 'wait 110', `shot x-npc-${k}${t}-po`, 'near'); }
if (only.includes('smrt')) { const x = place('smrt'); staff('iron', 5); husks(x); cast(18, 'x-smrt', [6]); o.push('cmd kill @p', 'wait 30', 'staff', `cmd tp @p ${x} 4 0 0 4`, 'wait 20', 'staff'); staff('diamond', 3); husks(x); o.push('aim', 'use on', 'wait 24', 'shot x-smrt-prizma', 'use off'); }
o.push('say konec4'); if (!process.argv.includes('brez')) o.push('quit');
console.log(o.join('\n'));
