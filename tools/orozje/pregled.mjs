// node pregled.mjs <izhod.png> [id ...] : list slik modelov, brez igre
import { writeFileSync } from 'node:fs';
import { sheet } from './lib.mjs';
const [out, ...ids] = process.argv.slice(2), all = [];
for (const f of ['./puske1.mjs', './puske2.mjs', './puske3.mjs', './pixel.mjs']) { try { all.push(...(await import(f)).guns); } catch (e) { if (e.code !== 'ERR_MODULE_NOT_FOUND') throw e; } }
const m = all.filter(g => !ids.length || ids.includes(g.id)).map(g => g.build ? g.build() : g);
for (const g of m) console.log(g.id, g.quads.length, 'stiric', g.W + 'x' + g.H);
writeFileSync(out, sheet(m));
