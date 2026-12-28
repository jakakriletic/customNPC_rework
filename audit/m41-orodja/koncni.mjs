// node koncni.mjs > keys.txt : zadnji preizkus paketa na namenskem strezniku: opisi vseh palic, vsaka enkrat proti trem tarcam, kamnita na razgibanem terenu (bash izdaja.sh)
const o = ['wait 80', 'cmd gamemode 1', 'cmd gamerule sendCommandFeedback false', 'cmd gamerule doMobSpawning false', 'cmd gamerule doDaylightCycle false', 'cmd difficulty 2', 'cmd time set 4500', 'gui on', 'view 0'];
let n = 0;
const place = (name) => { const x = 9000 + n++ * 48; o.push('say ' + name, `cmd tp @p ${x} 4 0 0 4`, 'wait 30', 'cmd kill @e[type=!player]', 'cmd clear @p', `cmd fill ${x - 14} 4 -10 ${x + 14} 20 30 air`, 'wait 3', 'slot 0'); return x; };
const staff = (k) => o.push(`cmd replaceitem entity @p slot.hotbar.0 variedcommodities:${k}_staff 1 0`, 'wait 10');
for (const [k, hold, after] of [['elemental', 25, 8], ['wooden', 13, 16], ['stone', 19, 9], ['bronze', 12, 3], ['iron', 50, 8], ['golden', 17, 30], ['diamond', 34, 2], ['emerald', 9, 5], ['frost', 16, 8], ['mithril', 20, 26], ['demonic', 18, 8]]) {
  const x = place(k); staff(k); o.push('tip');
  for (const [dx, dz] of [[0, 9], [2.5, 11], [-2.5, 10.5]]) o.push(`cmd summon husk ${x + dx} 4 ${dz} {NoAI:1,Rotation:[180f]}`);
  o.push('wait 10', 'aim', 'wait 2', 'use on', 'wait ' + hold, `shot p-${k}-a`, 'use off', 'wait ' + after, `shot p-${k}-b`, 'wait 14', 'near');
}
const x = place('uneven stone'); staff('stone');
o.push(`cmd fill ${x - 5} 4 5 ${x + 1} 4 16 grass`, `cmd fill ${x - 3} 5 7 ${x + 3} 5 14 stone`, `cmd fill ${x + 2} 4 1 ${x + 5} 4 6 stonebrick`, `cmd summon husk ${x} 6 9 {NoAI:1,Rotation:[180f]}`, `cmd summon husk ${x + 2} 6 11 {NoAI:1,Rotation:[180f]}`, `cmd summon husk ${x - 3.5} 5 10 {NoAI:1,Rotation:[180f]}`, 'wait 20', 'aim', 'wait 3', 'shot p-uneven-a', 'use on', 'wait 19', 'use off', 'wait 9', 'shot p-uneven-b', 'wait 3', 'shot p-uneven-c', 'wait 3', 'shot p-uneven-d', 'wait 10', 'near', 'say konec', 'wait 5', 'quit');
console.log(o.join('\n'));
