// QA bitka: zapise tools/qa/bitka.txt, scenarij QA konzole za dve vojski po 200 vitezov.
// Vsaka stran ima stiri cete (vsaka je svoja vojska): pehota z mecem in scitom (80), tezka pehota s sekiro (40),
// lokostrelci (50) in konjenica na oklepnih konjih (30). Rdeci = frakcija Friendly (0), modri = Aggressive (2);
// qa-igra.ps1 pred zagonom naredi frakciji sovrazni. Uporaba: node tools/qa/bitka.mjs [cx cz razmik]
import { writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';

const [cx = -215, cz = 400, gap = 70] = process.argv.slice(2).map(Number);
const out = [];
const L = s => out.push(s);
const item = (slot, id, extra = '') => `{Slot:${slot}b,id:"minecraft:${id}",Count:1b${extra}}`;
const dyed = (slot, id, color) => item(slot, id, `,tag:{display:{color:${color}}}`);

const sides = [
  { name: 'rdeci', faction: 0, color: 0xB02E26, x: cx - gap / 2, dir: 1, horse: 3 },
  { name: 'modri', faction: 2, color: 0x3C44AA, x: cx + gap / 2, dir: -1, horse: 4 },
];
// back = blocks behind the front line, side = blocks along z from the centre line.
const companies = [
  { id: 'pehota', n: 80, back: 0, side: 0, hp: 45, str: 6,
    armor: s => [item(0, 'iron_helmet'), dyed(1, 'leather_chestplate', s.color), item(2, 'iron_leggings'), item(3, 'iron_boots')],
    weapons: () => [item(0, 'iron_sword'), item(2, 'shield')] },
  { id: 'sekire', n: 40, back: 18, side: 0, hp: 60, str: 9,
    armor: s => [item(0, 'iron_helmet'), item(1, 'iron_chestplate'), dyed(2, 'leather_leggings', s.color), item(3, 'iron_boots')],
    weapons: () => [item(0, 'iron_axe')] },
  { id: 'lokostrelci', n: 50, back: 30, side: 0, hp: 26, str: 3, ranged: true,
    armor: s => [dyed(0, 'leather_helmet', s.color), dyed(1, 'leather_chestplate', s.color), item(2, 'chainmail_leggings'), dyed(3, 'leather_boots', s.color)],
    weapons: () => [item(0, 'bow'), item(1, 'arrow')] },
  { id: 'konjenica', n: 30, back: 6, side: 30, hp: 60, str: 8, horse: true,
    armor: s => [item(0, 'iron_helmet'), dyed(1, 'leather_chestplate', s.color), item(2, 'iron_leggings'), item(3, 'iron_boots')],
    weapons: () => [item(0, 'iron_sword'), item(2, 'shield')] },
];

L('# QA bitka (ustvari tools/qa/bitka.mjs): 2 x 200 vitezov, stiri cete na stran, konjenica na konjih.');
L('# Vrstica = en ukaz QA konzole (docs/QA-OKOLJE.md). Vrstice z # se preskocijo.');
L('/kill @e[type=customnpcs:customnpc]');
L('/kill @e[type=minecraft:horse]');
for (const old of ['rdeci', 'modri', 'modri-2', 'rdeci-2', 'rezerva', 'poskus', 'konjenica', 'lokostrelci']) L(`/rwarmy remove ${old}`);
for (const s of sides) for (const c of companies) L(`/rwarmy remove ${s.name}-${c.id}`);
L('/time set 1000');
L('/gamerule doDaylightCycle false');
L('/gamerule doMobSpawning false');
L('/gamerule commandBlockOutput false');
L('/gamerule maxEntityCramming 0');
L('/gamerule sendCommandFeedback false');
L('/weather clear 1000000');
L('/gamemode spectator');
L('!render 12');
for (const s of sides) {
  for (const c of companies) {
    const army = `${s.name}-${c.id}`;
    const x = Math.round(s.x - s.dir * c.back), z = cz + c.side;
    L(`# ${army}: ${c.n}`);
    L(`!ground ${x} ${z}`);
    L('!wait 10');
    if (c.horse) {
      // QA bitka 3: 30 horses on one block wedged each other; a 6 x 5 grid, 2.5 blocks apart.
      for (let i = 0; i < c.n; i++) {
        const gx = ((i % 6) - 2.5) * 2.5, gz = (Math.floor(i / 6) - 2) * 2.5;
        L(`/summon minecraft:horse ~${gx} ~1 ~${gz} {Tame:1b,Variant:${s.horse},SaddleItem:{id:"minecraft:saddle",Count:1b},ArmorItem:{id:"minecraft:iron_horse_armor",Count:1b},Attributes:[{Name:"generic.movementSpeed",Base:0.3d}]}`);
      }
    }
    for (let i = 0; i < c.n; i++) L('/summon customnpcs:customnpc ~ ~ ~');
    L('!wait 10');
    const tag = [
      `Armor:[${c.armor(s).join(',')}]`, `Weapons:[${c.weapons(s).join(',')}]`,
      `FactionID:${s.faction}`, 'AttackOtherFactions:1b', 'ShowName:1', `MaxHealth:${c.hp}`, `Health:${c.hp}f`,
      `AttackStrenght:${c.str}`, 'AggroRange:24',
      // QA: CNPC brings the fallen back after 20 s at home (SpawnCycle 0), so a battle never ended; 3 = never.
      'SpawnCycle:3',
      ...(c.ranged ? ['MaxFiringRange:28', 'Accuracy:70', 'FireRate:30'] : []),
    ].join(',');
    L(`/entitydata @e[type=customnpcs:customnpc,r=12] {${tag}}`);
    if (c.horse) { L('!mount 12'); L('!wait 20'); }
    L(`/rwarmy create ${army}`);
    L('!wait 5');
    L(`/rwarmy assign ${army} @e[type=customnpcs:customnpc,r=12]`);
  }
}
L('!wait 40');
// Deploy: every company forms its formation a few blocks toward the enemy, so it faces the enemy.
for (const s of sides) {
  for (const c of companies) {
    const x = Math.round(s.x - s.dir * c.back + s.dir * 4), z = cz + c.side;
    const shape = c.ranged ? 'legion' : c.horse ? 'freeforall' : 'legion';
    L(`/rwarmy move ${s.name}-${c.id} ${x} ~ ${z} ${shape} 1 ${c.ranged ? 'engage' : 'passive'}`);
  }
}
L('/gamerule sendCommandFeedback true');
L(`/tp @p ${cx} 110 ${cz + 60} 180 35`);
L('/rwarmy list');
L('!echo bitka-pripravljena');
writeFileSync(join(dirname(fileURLToPath(import.meta.url)), 'bitka.txt'), out.join('\n') + '\n');
console.log(`bitka.txt: ${out.length} vrstic, centre ${cx},${cz}, razmik ${gap}`);
