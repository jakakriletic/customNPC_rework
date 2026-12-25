// Skupno prizoriscem M20 (obleganje.mjs, teren.mjs): vrstice za QA konzolo, moze, priprava polja, vojski, kamera.
import { writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';

export const Y = 100, out = [], L = s => out.push(s);
let seed = 11;
export const rnd = () => ((seed = (seed * 1103515245 + 12345) & 0x7fffffff) / 0x7fffffff);
export const pick = a => a[Math.floor(rnd() * a.length)];
const item = (slot, id, extra = '') => `{Slot:${slot}b,id:"${id.includes(':') ? id : 'minecraft:' + id}",Count:1b${extra}}`;
const dyed = (slot, id, color) => item(slot, id, `,tag:{display:{color:${color}}}`);
const FACES = ['guardsteve', 'guardsteve2', 'mercenarysteve', 'knightsteve', 'townsmansteve', 'villagersteve', 'minersteve', 'tradersteve', 'steve', 'casualsteve'];
const E = id => 'magistuarmory:' + id;
/** Rdeci = frakcija 0 (z zahoda), modri = frakcija 2 (z vzhoda); sovrazni sta po sovrazni-frakciji.mjs. */
export const SIDE = { rdeci: { faction: 0, color: 0xB02E26, yaw: -90, horse: 3 }, modri: { faction: 2, color: 0x3C44AA, yaw: 90, horse: 4 } };
export const KIT = {
  mec: { hp: 120, str: 7, w: () => [item(0, E(pick(['iron_bastardsword', 'steel_shortsword', 'iron_heavymace']))), item(2, E(pick(['iron_heatershield', 'steel_roundshield', 'steel_buckler'])))] },
  sekira: { hp: 130, str: 9, w: () => [item(0, E(pick(['iron_lochaberaxe', 'iron_heavywarhammer', 'steel_claymore'])))] },
  pika: { hp: 130, str: 9, w: () => [item(0, E(pick(['iron_pike', 'steel_pike'])))] },
  lestev: { hp: 160, str: 7, w: () => [item(0, 'ladder')] },
  lok: { hp: 60, str: 4, ranged: true, w: () => [item(0, 'bow'), item(1, 'arrow')] },
  konj: { hp: 180, str: 13, w: () => [item(0, E(pick(['iron_chivalrylance', 'steel_bastardsword']))), item(2, E('iron_heatershield'))] },
};
let hx = 0, hz = 0; // pomozna tocka: tam se NPC-ji rodijo, nato gredo z zdruzenim NBT na svoje mesto
export function man(name, c, x, y, z) {
  const s = SIDE[name], k = KIT[c], light = c === 'lok' || c === 'lestev';
  const armor = [rnd() < 0.9 ? item(0, light ? 'chainmail_helmet' : E(pick(['sallet', 'greathelm', 'chainmail_helmet']))) : null, dyed(1, 'leather_chestplate', s.color), item(2, 'chainmail_leggings'), item(3, 'iron_boots')].filter(Boolean);
  const tag = [`Armor:[${armor.join(',')}]`, `Weapons:[${k.w().join(',')}]`, `FactionID:${s.faction}`, 'AttackOtherFactions:1b', 'ShowName:1', `MaxHealth:${k.hp}`, `Health:${k.hp}f`, `AttackStrenght:${k.str}`, 'AttackSpeed:26', 'AttackRange:2',
    'AggroRange:24', 'SpawnCycle:3', 'MovementType:0', `Texture:"customnpcs:textures/entity/humanmale/${pick(FACES)}.png"`, `RwArmy:"${name}"`, `StartPosNew:[I;${Math.floor(x)},${Math.floor(y)},${Math.floor(z)}]`, 'ReturnToStart:0b', `Rotation:[${s.yaw}f,0f]`,
    ...(k.ranged ? ['MaxFiringRange:32', 'Accuracy:70', 'minDelay:40', 'maxDelay:60', 'FireRate:20', 'ShotCount:1'] : [])].join(',');
  L(`/summon customnpcs:customnpc ${hx} ${Y + 25} ${hz}`);
  L(`/entitydata @e[type=customnpcs:customnpc,x=${hx},y=${Y + 25},z=${hz},r=3] {${tag},Pos:[${x.toFixed(2)}d,${y.toFixed(1)}d,${z.toFixed(2)}d]}`);
  if (c === 'konj') { L(`/summon minecraft:horse ${x.toFixed(1)} ${y} ${z.toFixed(1)} {Tame:1b,Variant:${s.horse},SaddleItem:{id:"minecraft:saddle",Count:1b},ArmorItem:{id:"minecraft:iron_horse_armor",Count:1b},Tags:["rwCloneMount"],Attributes:[{Name:"generic.movementSpeed",Base:0.3d}],Rotation:[${s.yaw}f,0f]}`); }
}
/** Prazno ravno polje 176 x 112 od x0 naprej, okrog z = cz. */
export function field(x0, cz) {
  hx = x0 + 88; hz = cz - 54;
  L('/gamemode spectator'); L('!hud 0'); L('!render 12');
  for (const s in SIDE) L(`/rwarmy remove ${s}`);
  for (const e of ['customnpcs:customnpc', 'customnpcs:corpse', 'customnpcs:siege_ladder', 'minecraft:horse', 'minecraft:item', 'customnpcs:customnpcprojectile']) L(`/kill @e[type=${e}]`);
  for (const r of ['doDaylightCycle false', 'doMobSpawning false', 'commandBlockOutput false', 'maxEntityCramming 0', 'sendCommandFeedback false', 'logAdminCommands false', 'doWeatherCycle false', 'doMobLoot false', 'doTileDrops false', 'randomTickSpeed 0']) L(`/gamerule ${r}`);
  L('!fast 24'); L('/time set 10800'); L('/weather clear 1000000');
  L(`/tp @p ${x0 + 88} ${Y + 30} ${cz}`); L('!wait 100');
  for (let x = x0; x < x0 + 176; x += 32) for (let z = cz - 56; z < cz + 56; z += 32) {
    const X = Math.min(x0 + 176, x + 31), Z = Math.min(cz + 56, z + 31);
    L(`/fill ${x} ${Y} ${z} ${X} ${Y + 30} ${Z} air`); L(`/fill ${x} ${Y - 9} ${z} ${X} ${Y - 2} ${Z} dirt`); L(`/fill ${x} ${Y - 1} ${z} ${X} ${Y - 1} ${Z} grass`);
  }
}
export function flowers(n, x0, x1, z0, z1, top = () => Y) {
  for (let i = 0; i < n; i++) { const x = Math.round(x0 + rnd() * (x1 - x0)), z = Math.round(z0 + rnd() * (z1 - z0)); L(`/setblock ${x} ${top(x, z)} ${z} ${pick(['tallgrass 1', 'tallgrass 1', 'tallgrass 1', 'red_flower 8', 'yellow_flower'])} 0 keep`.replace(/( \d) 0 keep/, '$1 keep').replace(/_flower 0 keep/, '_flower 0 keep')); }
}
/** Vsaka stran ena vojska: ime -> [x, y, z, polmer]. */
export function armies(where) {
  L('!mount 150'); L('!wait 20');
  for (const [name, p] of Object.entries(where)) { L(`/rwarmy create ${name}`); L(`/rwarmy assign ${name} @e[type=customnpcs:customnpc,x=${p[0]},y=${p[1]},z=${p[2]},r=${p[3]}]`); }
  L('!wait 20'); L('/rwarmy list'); L('!echo pripravljeno'); L('!fast 1');
}
let k = 0;
export const shot = (w, name = 'm20') => { L(`!wait ${w}`); L(`!shot ${name}-${String(++k).padStart(2, '0')}`); };
export const tp = (x, y, z, yaw, pitch) => L(`!cam ${x} ${y} ${z} ${yaw} ${pitch} 1`); // !cam, ker filmska kamera drzi pogled in bi /tp preglasila
export const cam = (x, y, z, yaw, pitch, t) => L(`!cam ${x} ${y} ${z} ${yaw} ${pitch} ${t}`);
export const status = () => { L('/rwbattle status'); L('!fps'); };
export function write(url, name) {
  L('!echo konec');
  writeFileSync(join(dirname(fileURLToPath(url)), name + '.txt'), out.join('\n') + '\n');
  console.log(`${name}.txt: ${out.length} vrstic`);
}
