// node dodatki.mjs [dan|noc] > keys.txt : elementarna palica (nic), brez mane, placilo z mano, puscice proti mecem in krogu, mokre tarce, razgiban teren
const o = ['cmd gamerule sendCommandFeedback false', 'cmd gamerule doMobSpawning false', 'cmd difficulty 2', 'cmd time set ' + (process.argv[2] === 'noc' ? 16500 : 4500), 'orbit off', 'gui on', 'view 0'];
let n = 0;
const place = (name) => { const x = 3000 + n++ * 48; o.push('say ' + name, 'cmd gamemode 1', `cmd tp @p ${x} 4 0 0 4`, 'wait 25', 'cmd kill @e[type=!player]', 'cmd clear @p', `cmd fill ${x - 14} 4 -10 ${x + 14} 20 30 air`, 'wait 3', 'slot 0'); return x; };
const staff = (k, d = 0) => o.push(`cmd replaceitem entity @p slot.hotbar.0 variedcommodities:${k}_staff 1 ${d}`, 'wait 10');
const husks = (x) => { for (const [dx, dz] of [[0, 9], [2.5, 11], [-2.5, 10.5]]) o.push(`cmd summon husk ${x + dx} 4 ${dz} {NoAI:1,Rotation:[180f]}`); o.push('wait 10', 'aim', 'wait 2'); };
let x = place('elemental'); staff('elemental', 3); husks(x); o.push('use on', 'wait 25', 'shot x-elemental-a', 'staff', 'use off', 'wait 3', 'shot x-elemental-b', 'staff', 'wait 25', 'near');
x = place('nomana'); staff('golden'); husks(x); o.push('cmd gamemode 0', 'wait 5', 'use on', 'wait 6', 'shot x-nomana', 'staff', 'wait 14', 'use off', 'wait 20', 'near');
x = place('mana'); staff('golden'); o.push('cmd replaceitem entity @p slot.hotbar.1 variedcommodities:mana 7'); husks(x); o.push('cmd gamemode 0', 'wait 5', 'use on', 'wait 20', 'use off', 'wait 14', 'shot x-mana', 'state', 'near');
const archers = (x) => { for (const [dx, dz] of [[0, 11], [4, 10], [-4, 10]]) o.push(`cmd summon skeleton ${x + dx} 4 ${dz} {HandItems:[{id:bow,Count:1},{}],ArmorItems:[{},{},{},{id:leather_helmet,Count:1}],Attributes:[{Name:"generic.movementSpeed",Base:0}],PersistenceRequired:1}`); };
x = place('blades'); staff('iron'); o.push('cmd replaceitem entity @p slot.hotbar.1 variedcommodities:mana 30', 'use on', 'wait 40', 'cmd gamemode 0', 'state'); archers(x); for (const s of 'abcdef') o.push('wait 9', `shot x-blades-${s}`, 'state'); o.push('use off', 'wait 5', 'near');
x = place('ward'); staff('mithril'); o.push('cmd replaceitem entity @p slot.hotbar.1 variedcommodities:mana 30', 'use on', 'wait 22', 'use off', 'wait 30', 'cmd gamemode 0', 'state'); archers(x); for (const s of 'abcdef') o.push('wait 9', `shot x-ward-${s}`, 'state'); o.push('near');
x = place('wet'); staff('bronze'); o.push(`cmd fill ${x - 6} 4 6 ${x + 6} 4 14 water`); husks(x); o.push('use on', 'wait 12', 'use off', 'wait 1', 'shot x-wet-a', 'wait 2', 'shot x-wet-b', 'wait 10', 'near', `cmd fill ${x - 14} 4 -10 ${x + 14} 6 30 air`);
for (const [k, hold, after] of [['wooden', 13, [8, 12, 30]], ['stone', 19, [6, 3, 4]], ['demonic', 18, [3, 5, 6]], ['golden', 17, [16, 20]], ['mithril', 20, [30]], ['emerald', 12, [6]]]) {
  x = place('uneven ' + k); staff(k);
  o.push(`cmd fill ${x - 5} 4 5 ${x + 1} 4 16 grass`, `cmd fill ${x - 3} 5 7 ${x + 3} 5 14 stone`, `cmd fill ${x + 2} 4 1 ${x + 5} 4 6 stonebrick`, `cmd summon husk ${x} 6 9 {NoAI:1,Rotation:[180f]}`, `cmd summon husk ${x + 2} 6 11 {NoAI:1,Rotation:[180f]}`, `cmd summon husk ${x - 3.5} 5 10 {NoAI:1,Rotation:[180f]}`, 'wait 14', 'aim', 'wait 2', 'use on', 'wait ' + hold, `shot x-un-${k}-a`, 'use off');
  after.forEach((w, i) => o.push('wait ' + w, `shot x-un-${k}-${'bcde'[i]}`));
  o.push('near', 'wait 12');
}
o.push('gui on', 'orbit off', 'say konec3');
console.log(o.join('\n'));
