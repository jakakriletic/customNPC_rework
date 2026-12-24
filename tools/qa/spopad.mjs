// QA spopad (M19): zapise tools/qa/spopad.txt - dve vojski v bojnih vrstah na ravnem bojiscu, naskok na ukaz, snemanje.
// Rdeci = frakcija Friendly (0), modri = Aggressive (2) (sovrazni ju naredi sovrazni-frakciji.mjs). Vsaka stran je ena vojska.
// Uporaba: node tools/qa/spopad.mjs [mozNaStran=150] [razmik=64] [posnetek: kratko|dolgo|meri|brez] [arena 1|0] [pik na stran] [epic: oprema Epic Knights]
import { writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';

const n = Number(process.argv[2] || 150), gap = Number(process.argv[3] || 64), film = process.argv[4] || 'kratko', arena = process.argv[5] !== '0', pikes = Number(process.argv[6] || 0), epic = process.argv[7] === 'epic';
const cx = -215, cz = 400, Y = 100;
const out = [], L = s => out.push(s);
let seed = 7;
const rnd = () => ((seed = (seed * 1103515245 + 12345) & 0x7fffffff) / 0x7fffffff);
const pick = a => a[Math.floor(rnd() * a.length)];
const item = (slot, id, extra = '') => `{Slot:${slot}b,id:"${id.includes(':') ? id : 'minecraft:' + id}",Count:1b${extra}}`;
const dyed = (slot, id, color) => item(slot, id, `,tag:{display:{color:${color}}}`);
const FACES = ['guardsteve', 'guardsteve2', 'mercenarysteve', 'knightsteve', 'townsmansteve', 'villagersteve', 'minersteve', 'tradersteve', 'steve', 'casualsteve'];

const sides = [{ name: 'rdeci', faction: 0, color: 0xB02E26, dir: -1, horse: 3 }, { name: 'modri', faction: 2, color: 0x3C44AA, dir: 1, horse: 4 }];
const E = id => 'magistuarmory:' + id;
function armor(c, s) {
  if (epic && c !== 'lok') {
    const set = pick(['knight', 'crusader', 'platemail', 'gothic', 'chainmail']);
    return [rnd() < 0.85 ? item(0, E(pick(['sallet', 'greathelm', 'chainmail_helmet', 'maximilian_helmet']))) : null, rnd() < 0.55 ? dyed(1, 'leather_chestplate', s.color) : item(1, E(set + '_chestplate')),
      item(2, E(set + '_leggings')), item(3, E(set + '_boots'))].filter(Boolean);
  }
  const helm = pick(['iron_helmet', 'iron_helmet', 'chainmail_helmet', 'iron_helmet', null]);
  const chest = c === 'sekire' || rnd() < 0.3 ? item(1, pick(['iron_chestplate', 'chainmail_chestplate'])) : dyed(1, 'leather_chestplate', s.color);
  if (c === 'lok') return [rnd() < 0.6 ? dyed(0, 'leather_helmet', s.color) : null, dyed(1, 'leather_chestplate', s.color), item(2, 'chainmail_leggings'), item(3, 'leather_boots')].filter(Boolean);
  return [helm && item(0, helm), chest, rnd() < 0.5 ? item(2, 'iron_leggings') : dyed(2, 'leather_leggings', s.color), item(3, 'iron_boots')].filter(Boolean);
}
const KIT = {
  mec: { hp: 120, str: 6, range: 2, weapons: () => [item(0, 'iron_sword'), item(2, 'shield')] },
  rezilo: { hp: 110, str: 7, range: 2, weapons: () => [item(0, pick(['iron_sword', 'stone_sword', 'golden_sword']))] },
  sekire: { hp: 140, str: 9, range: 2, weapons: () => [item(0, pick(['iron_axe', 'diamond_axe']))] },
  pika: { hp: 130, str: 9, range: 3, weapons: () => [item(0, 'iron_sword', ',tag:{display:{Name:"Pike"}}')] },
  lok: { hp: 45, str: 5, range: 2, ranged: true, weapons: () => [item(0, 'bow'), item(1, 'arrow')] },
  konj: { hp: 180, str: 14, range: 2, weapons: () => [item(0, 'iron_sword'), item(2, 'shield')] },
};
if (epic) {
  KIT.mec.weapons = () => [item(0, E(pick(['iron_bastardsword', 'steel_shortsword', 'iron_morgenstern', 'iron_heavymace']))), item(2, E(pick(['iron_heatershield', 'steel_roundshield', 'iron_ellipticalshield', 'steel_buckler'])))];
  KIT.rezilo.weapons = () => [item(0, E(pick(['steel_claymore', 'iron_zweihander', 'gold_estoc', 'steel_katzbalger'])))];
  KIT.sekire.weapons = () => [item(0, E(pick(['iron_lochaberaxe', 'iron_heavywarhammer', 'iron_concavehalberd', 'steel_lucernhammer'])))];
  KIT.pika.weapons = () => [item(0, E(pick(['iron_pike', 'steel_pike', 'steel_pike', 'gold_pike'])))];
  KIT.konj.weapons = () => [item(0, E(pick(['iron_chivalrylance', 'steel_bastardsword']))), item(2, E('iron_heatershield'))];
}
function man(s, c, x, z) {
  const k = KIT[c];
  const tag = [`Armor:[${armor(c, s).join(',')}]`, `Weapons:[${k.weapons().join(',')}]`, `FactionID:${s.faction}`, 'AttackOtherFactions:1b', 'ShowName:1',
    `MaxHealth:${k.hp}`, `Health:${k.hp}f`, `AttackStrenght:${k.str}`, 'AttackSpeed:26', `AttackRange:${k.range}`, 'AggroRange:20', 'SpawnCycle:3', 'MovementType:0',
    `Texture:"customnpcs:textures/entity/humanmale/${pick(FACES)}.png"`, `RwArmy:"${s.name}"`, `StartPosNew:[I;${Math.floor(x)},${Y},${Math.floor(z)}]`, "ReturnToStart:0b", `Rotation:[${s.dir < 0 ? -90 : 90}f,0f]`,
    ...(k.ranged ? ['MaxFiringRange:30', 'Accuracy:70', 'minDelay:40', 'maxDelay:60', 'FireRate:20', 'ShotCount:1'] : [])].join(',');
  // summon z delnim NBT bi manjkajoce nastavitve postavil na 0: prazen NPC na pomozni tocki, nato zdruzen NBT s polozajem.
  L(`/summon customnpcs:customnpc ${cx} ${Y} ${cz - 54}`);
  L(`/entitydata @e[type=customnpcs:customnpc,x=${cx},y=${Y},z=${cz - 54},r=3] {${tag},Pos:[${x.toFixed(2)}d,${Y}.0d,${z.toFixed(2)}d]}`);
}

L('/gamemode spectator'); L('!hud 0'); L('!render 12');
for (const s of sides) L(`/rwarmy remove ${s.name}`);
for (const e of ['customnpcs:customnpc', 'customnpcs:corpse', 'minecraft:horse', 'minecraft:item', 'customnpcs:customnpcprojectile']) L(`/kill @e[type=${e}]`);
for (const r of ['doDaylightCycle false', 'doMobSpawning false', 'commandBlockOutput false', 'maxEntityCramming 0', 'sendCommandFeedback false', 'logAdminCommands false', 'doWeatherCycle false', 'doMobLoot false']) L(`/gamerule ${r}`);
L('!fast 24'); // vec ukazov na tik
L('/time set 11200'); L('/weather clear 1000000');
L(`/tp @p ${cx} ${Y + 30} ${cz}`); L('!wait 100');
if (arena) {
  // Ravno polje z nekaj robovi: trava, pod njo zemlja, nad njo zrak.
  const x0 = cx - 88, x1 = cx + 88, z0 = cz - 56, z1 = cz + 56;
  for (let x = x0; x < x1; x += 32) for (let z = z0; z < z1; z += 32) {
    const X = Math.min(x1, x + 31), Z = Math.min(z1, z + 31);
    L(`/fill ${x} ${Y} ${z} ${X} ${Y + 30} ${Z} air`); L(`/fill ${x} ${Y - 5} ${z} ${X} ${Y - 2} ${Z} dirt`); L(`/fill ${x} ${Y - 1} ${z} ${X} ${Y - 1} ${Z} grass`);
  }
  for (let i = 0; i < 260; i++) L(`/setblock ${Math.round(x0 + rnd() * 176)} ${Y} ${Math.round(z0 + rnd() * 112)} ${pick(['tallgrass 1', 'tallgrass 1', 'tallgrass 1', 'red_flower 8', 'yellow_flower'])}`);
}
// Najprej jezdeci obeh strani, vsak na svojem mestu s svojim konjem (!mount posadi vsakega na najblizjega prostega konja).
for (const s of sides) {
  const riders = Math.round(n * 0.12), foot = n - riders - Math.round(n * 0.24), files = Math.max(8, Math.ceil(Math.sqrt(foot * 2.6)));
  for (let i = 0; i < riders; i++) {
    const x = cx + s.dir * (gap / 2 + 4 + Math.floor(i / 12) * 3.4), z = cz + (i % 2 ? 1 : -1) * (files * 0.8 + 5 + (Math.floor(i / 2) % 6) * 2.6);
    man(s, 'konj', x, z);
    L(`/summon minecraft:horse ${x.toFixed(1)} ${Y} ${z.toFixed(1)} {Tame:1b,Variant:${s.horse},SaddleItem:{id:"minecraft:saddle",Count:1b},ArmorItem:{id:"minecraft:iron_horse_armor",Count:1b},Tags:["rwCloneMount"],Attributes:[{Name:"generic.movementSpeed",Base:0.3d}],Rotation:[${s.dir < 0 ? -90 : 90}f,0f]}`);
  }
}
L('!mount 120'); L('!wait 10');
for (const s of sides) {
  const riders = Math.round(n * 0.12), bows = Math.round(n * 0.24), foot = n - riders - bows - pikes, files = Math.max(8, Math.ceil(Math.sqrt(foot * 2.6)));
  const j = () => (rnd() - 0.5) * 0.6;
  for (let i = 0; i < foot; i++) {
    const c = i % 10 < 5 ? 'mec' : i % 10 < 8 ? 'sekire' : 'rezilo';
    man(s, c, cx + s.dir * (gap / 2 + Math.floor(i / files) * 1.7) + j(), cz + (i % files - (files - 1) / 2) * 1.6 + j());
  }
  // Suličarji s pikami: bloki po 32 pred sredino.
  const blocks = Math.max(1, Math.round(pikes / 32)), wide = Math.ceil(pikes / blocks / 4);
  for (let i = 0; i < pikes; i++) {
    const b = i % blocks, k = Math.floor(i / blocks), across = (b - (blocks - 1) / 2) * (wide * 1.4 + 6) + (k % wide - (wide - 1) / 2) * 1.4;
    man(s, 'pika', cx + s.dir * (gap / 2 - 8 + Math.floor(k / wide) * 1.5), cz + across);
  }
  const back = gap / 2 + (Math.ceil(foot / files) + 2) * 1.7, bf = Math.max(6, Math.ceil(Math.sqrt(bows * 5)));
  for (let i = 0; i < bows; i++) man(s, 'lok', cx + s.dir * (back + Math.floor(i / bf) * 1.9) + j(), cz + (i % bf - (bf - 1) / 2) * 1.9 + j());
}
L('!wait 20');
for (const s of sides) { L(`/rwarmy create ${s.name}`); L(`/rwarmy assign ${s.name} @e[type=customnpcs:customnpc,r=140,rym=${s.dir < 0 ? -179 : 1},ry=${s.dir < 0 ? -1 : 179}]`); }
L('!wait 20'); L('/rwarmy list');
L('!echo pripravljeno'); L('!fast 1');
const cam = (x, y, z, yaw, pitch, t) => L(`!cam ${x} ${y} ${z} ${yaw} ${pitch} ${t}`);
let k = 0;
const shot = w => { L(`!wait ${w}`); L(`!shot spopad-${String(++k).padStart(2, '0')}`); };
const cine = film === 'kratko' || film === 'dolgo';
if (cine) {
  L(`/tp @p ${cx} ${Y + 25} ${cz + 80} 180 16`); L('!wait 40'); shot(1); // od dalec: videz moz
  L(`/tp @p ${cx} ${Y + 15} ${cz + 46} 180 18`); L('!wait 40'); shot(1); L('!rec spopad 30');
}
L(`/rwarmy move rdeci ${cx + 26} ${Y} ${cz} freeforall 1 engage`); L(`/rwarmy move modri ${cx - 26} ${Y} ${cz} freeforall 1 engage`);
if (film === 'meri') { // brez snemanja: nabor pogledov, enak z in brez RwBattle
  L(`/tp @p ${cx} ${Y + 15} ${cz + 46} 180 18`); L('!wait 140');
  for (const [name, x, y, z, yaw, pitch] of [['pregled', cx, Y + 15, cz + 46, 180, 18], ['gneca', cx, Y + 3, cz + 14, 180, 8], ['zrak', cx, Y + 25, cz + 80, 180, 16]]) {
    L(`/tp @p ${x} ${y} ${z} ${yaw} ${pitch}`); L('!wait 20'); L(`!measure ${name}`); L('!wait 200'); L('!measure'); L('/rwbattle status'); shot(1);
  }
}
if (cine) {
  const battle = (r, h, a, b, t) => L(`!battle ${r} ${h} ${a} ${b} ${t}`); // krozi okrog jedra boja
  cam(cx, Y + 3.2, cz + 26, 180, 5, 110);            // spust na tla, vojski si teceta naproti
  shot(60); shot(50);
  if (pikes) {
    cam(cx, Y + 3.3, cz + 9, 180, 12, 50); shot(52); shot(24); shot(24); shot(24);   // s strani: piki proti pikam
    cam(cx + 9, Y + 3.0, cz + 7.5, 125, 10, 40); shot(44); shot(24); shot(24);       // izza ramen prvega reda
  }
  battle(15, 3.2, 80, 100, 120); shot(30); shot(30); shot(30); shot(30);
  L('/rwbattle status'); L('!fps');
  battle(7, 2.3, 60, 100, 160); shot(50); for (let i = 0; i < 7; i++) shot(14);   // med moze
  battle(5.5, 1.7, 200, 230, 120); shot(40); for (let i = 0; i < 5; i++) shot(14);
  L('/rwbattle status'); L('!fps');
  battle(20, 7, 60, 150, 200); shot(70); shot(70); shot(60);
  battle(5, 26, 80, 90, 100); shot(60);
  L('/rwbattle status'); L('!fps');
  if (film === 'dolgo') {
    battle(8, 2.2, 300, 360, 200); for (let i = 0; i < 6; i++) shot(30);
    battle(18, 5, 0, 140, 400); shot(130); shot(130); shot(130);
    L('/rwbattle status'); L('!fps');
  }
  L('!rec stop'); L('!wait 40');
  // Kar ostane, bi se shranilo v svet in umrlo sele ob naslednjem zagonu, s pikami vred.
  for (const e of ['customnpcs:customnpc', 'customnpcs:corpse', 'minecraft:horse']) L(`/kill @e[type=${e}]`);
  L('!wait 40');
}
L('!echo konec');
writeFileSync(join(dirname(fileURLToPath(import.meta.url)), 'spopad.txt'), out.join('\n') + '\n');
console.log(`spopad.txt: ${out.length} vrstic, ${n} na stran, razmik ${gap}`);
