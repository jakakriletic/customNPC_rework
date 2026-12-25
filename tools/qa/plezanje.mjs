// QA plezanje navadnih NPC-jev (M20): zapise tools/qa/plezanje.txt. Stirje stolpi z lestvijo; NPC-ji brez vojske hodijo po poti
// gor in dol: 1 lestev na zidu, 2 skozi zaprto loputo, 3 lestev ob strani hodnika (vstop s strani), 4 klet pod loputo; pet moz na isti lestvi.
import { Y, L, field, shot, tp, write } from './vojska.mjs';
const cx = -215, cz = 400;
field(cx - 88, cz);
const fill = (x0, y0, z0, x1, y1, z1, b) => L(`/fill ${cx + x0} ${Y + y0} ${cz + z0} ${cx + x1} ${Y + y1} ${cz + z1} ${b}`), set = (x, y, z, b) => L(`/setblock ${cx + x} ${Y + y} ${cz + z} ${b}`);
const walk = (name, x, y, z, path) => {
  const p = path.map(([a, b, c]) => `{Array:[I;${cx + a},${Y + b},${cz + c}]}`).join(',');
  L(`/summon customnpcs:customnpc ${cx} ${Y + 25} ${cz - 54}`);
  L(`/entitydata @e[type=customnpcs:customnpc,x=${cx},y=${Y + 25},z=${cz - 54},r=3] {Name:"${name}",Weapons:[{Slot:0b,id:"minecraft:iron_sword",Count:1b},{Slot:2b,id:"minecraft:shield",Count:1b}],Armor:[{Slot:0b,id:"minecraft:iron_helmet",Count:1b},{Slot:1b,id:"minecraft:iron_chestplate",Count:1b}],FactionID:0,ShowName:0,MaxHealth:100,Health:100f,SpawnCycle:3,ReturnToStart:0b,MoveSpeed:5,StartPosNew:[I;${cx + x},${Y + y},${cz + z}],MovementType:0,MovingPathNew:[${p}],MovingPatern:0,MovingState:2,MovingPause:0b,Pos:[${cx + x + 0.5}d,${Y + y}.0d,${cz + z + 0.5}d]}`);
};
// 1: stolp 9 visok, lestev na zahodni steni, vstop cez rob
fill(-20, 0, 0, -16, 8, 4, 'stonebrick'); for (let y = 0; y < 9; y++) set(-21, y, 2, 'ladder 4');
for (let i = 0; i < 5; i++) walk('lestev' + i, -28 - i, 0, 2, [[-28 - i, 0, 2], [-18, 9, 2], [-17, 9, 1 + (i % 3)]]);
// 2: stolp s prostorom, lestev v kotu in loputa na vrhu
fill(-6, 0, 0, 0, 6, 6, 'cobblestone'); fill(-5, 0, 1, -1, 5, 5, 'air'); fill(-3, 0, 0, -3, 1, 0, 'air'); for (let y = 0; y < 7; y++) set(-1, y, 3, 'ladder 4'); set(-1, 6, 3, 'trapdoor 10');
walk('loputa', -3, 0, -5, [[-3, 0, -5], [-3, 7, 3]]);
// 3: hodnik ob lestvi, vstop z leve na visini 5
fill(14, 0, 0, 14, 10, 8, 'stonebrick'); fill(12, 4, 3, 13, 4, 6, 'planks 1'); for (let y = 0; y < 5; y++) set(13, y, 2, 'ladder 4');
walk('stran', 8, 0, 2, [[8, 0, 2], [13, 5, 5]]);
// 4: klet
fill(24, -6, 0, 32, -2, 8, 'stone'); fill(25, -5, 1, 31, -3, 7, 'air'); fill(28, -5, 7, 28, -1, 7, 'air'); fill(28, -5, 8, 28, -2, 8, 'stone'); for (let y = -5; y < 0; y++) set(28, y, 7, 'ladder 2'); set(28, -1, 7, 'trapdoor 8'); set(26, -4, 3, 'torch');
walk('klet', 28, 0, 14, [[28, 0, 14], [27, -5, 2]]);
L('!wait 60'); L('!echo pripravljeno'); L('!fast 1'); L('!falls'); // pristanek ob rojstvu ne steje
// Vsaka lestev od blizu, dva kroga gor in dol.
const views = { lestev: [cx - 26, Y + 5, cz - 3, -45, 8], loputa: [cx + 2.5, Y + 10.5, cz + 0.5, 70, 38], notri: [cx - 4.6, Y + 1.5, cz + 5.4, -125, -12], stran: [cx + 10, Y + 7.5, cz - 2.5, -28, 24], klet: [cx + 25.6, Y - 3.2, cz + 1.8, -28, -8] };
for (let i = 0; i < 9; i++) { for (const v of Object.values(views)) { tp(...v); shot(9, 'plez'); } L('!wait 20'); }
L('!wait 200'); L('!falls');
write(import.meta.url, 'plezanje');
