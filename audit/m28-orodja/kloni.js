// M28: new kinds of Elza's soldiers out of the ones she has: node kloni.js <clones/11 to read> <clones/11 to write>
const fs = require('fs'), [from, to] = process.argv.slice(2), KIND = { wingsuit: 1, winged: 2, wyvern: 3 };
const make = (base, name, kind, f) => {
  const j = JSON.parse(fs.readFileSync(`${from}/${base}.json`, 'utf8')); j.appearance.name = name;
  const raw = j._nbt.raw.value; raw.RwAir = { type: 'int', value: KIND[kind] }; if (f) { f(j, raw); }
  const hp = j.stats.maxHealth; if (raw.Attributes) { raw.Attributes.value[0].value.Base.value = hp; } if (raw.Health) { raw.Health.value = hp; }
  fs.writeFileSync(`${to}/${name}.json`, JSON.stringify(j, null, 2) + '\n'); console.log(name, hp, j.stats.meleeDamage);
};
make('Winter Berserker', 'Winter Wingsuit', 'wingsuit', j => { j.stats.maxHealth = 160; });
make('Winter Archer', 'Winter Wingsuit Archer', 'wingsuit');
make('Winter Soldier', 'Winter Winged Guard', 'winged', j => { j.stats.maxHealth = Math.min(j.stats.maxHealth, 140); });
make('Winter Archer', 'Winter Winged Archer', 'winged', j => { j.stats.maxHealth = Math.min(j.stats.maxHealth, 110); });
make('Winter Archer', 'Winter Wyvern Rider', 'wyvern');
