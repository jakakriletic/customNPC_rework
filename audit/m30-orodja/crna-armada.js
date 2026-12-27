// M30: the soldiers of the Black Army (they come with the mod): node crna-armada.js
const fs = require('fs'), path = require('path'), out = path.join(__dirname, '../../dev/src/patch/resources/assets/rwsoul/clones');
const S = 'customnpcs:textures/entity/npc_war_skin_pack_new_format/', f = v => ({ type: 'float', value: v }), i = v => ({ type: 'int', value: v }), b = v => ({ type: 'byte', value: v });
const make = (file, name, skin, hp, hit, speed, reach, gear, res, more) => {
  const raw = { SpawnCycle: i(3), HideBodyWhenKilled: b(0), RwDeadBody: b(1), PersistenceRequired: b(1), AttackOtherFactions: b(1), DefendFaction: b(1), FactionID: i(0), OptionFactions1: i(-1),
    Attributes: { type: 'list', elementType: 'compound', value: [{ type: 'compound', value: { Base: { type: 'double', value: hp }, Name: { type: 'string', value: 'generic.maxHealth' } } }] }, Health: f(hp),
    Resistances: { type: 'compound', value: { Melee: f(res[0]), Arrow: f(res[1]), Knockback: f(res[2]), Explosion: f(1.2) } }, ...more };
  delete raw.OptionFactions1;
  const j = { $format: 'customnpcs-readable-clone', version: 1, defaults: 'cnpc-01oct19-v1', entity: { type: 'customnpcs:customnpc' },
    appearance: { name, texture: S + skin + '_newformat.png', skinUrl: '', skinSource: 0, nameVisibility: 1, modelSize: 5 },
    stats: { maxHealth: hp, meleeDamage: hit, attackInterval: speed, attackRange: reach, knockback: 1, aggroRange: 32, respawnTime: 0, healthRegen: 1 },
    ai: { walkingSpeed: 3, returnToStart: false, directLineOfSight: true, canSwim: true },
    inventory: { armor: [], weapons: gear.map(([slot, item]) => ({ slot, item, count: 1, damage: 0 })) },
    scripts: { language: 'ECMAScript', enabled: false, tabs: [] }, rig: {}, advanced: { role: 0 }, extensions: {}, _nbt: { raw: { type: 'compound', value: raw } } };
  fs.writeFileSync(path.join(out, file + '.json'), JSON.stringify(j, null, 1) + '\n'); console.log(file, hp, hit);
};
fs.mkdirSync(out, { recursive: true });
const M = 'magistuarmory:steel_';
make('Crni vitez', 'Črni vitez', 'knight9', 190, 13, 26, 3, [[0, M + 'bastardsword']], [1.3, 1.3, 1.5]);
make('Crni scitonosec', 'Črni ščitonosec', 'black_knight1', 240, 10, 26, 3, [[0, M + 'shortsword'], [2, M + 'heatershield']], [1.35, 1.6, 1.7]);
make('Crni helebardir', 'Črni helebardir', 'knight9', 160, 15, 32, 4, [[0, M + 'concavehalberd']], [1.25, 1.25, 1.4]);
make('Crni samostrelec', 'Črni samostrelec', 'black_knight2', 120, 7, 30, 3, [[0, 'customnpcs:lotr/uruk_crossbow'], [1, 'customnpcs:lotr/crossbow_bolt']], [1.15, 1.2, 1.2],
  { pDamage: i(17), pSpeed: i(17), pSize: i(8), pRender3D: b(1), pPhysics: b(1), minDelay: i(55), maxDelay: i(75), MaxFiringRange: i(42), Accuracy: i(92), AimWhileShooting: b(1), FireRate: i(5), BurstCount: i(1), ShotCount: i(1), FiringSound: { type: 'string', value: 'minecraft:entity.arrow.shoot' }, HitSound: { type: 'string', value: 'minecraft:entity.arrow.hit' }, FireIndirect: i(0), DistanceToMelee: i(3) });
make('Crni praporscak', 'Črni praporščak', 'knight9', 220, 11, 26, 3, [[0, M + 'shortsword'], [2, 'minecraft:banner']], [1.3, 1.4, 1.6]);
// The banner of the North: a white moon on purple, black all round.
const p = path.join(out, 'Crni praporscak.json'), j = JSON.parse(fs.readFileSync(p)), P = (c, q) => ({ type: 'compound', value: { Pattern: { type: 'string', value: q }, Color: i(c) } });
j.inventory.weapons[1]._nbt = { raw: { type: 'compound', value: { tag: { type: 'compound', value: { BlockEntityTag: { type: 'compound', value: { Base: i(5), Patterns: { type: 'list', elementType: 'compound', value: [P(0, 'ts'), P(0, 'bs'), P(15, 'mc'), P(0, 'bo')] } } } } } } } };
fs.writeFileSync(p, JSON.stringify(j, null, 1) + '\n');
