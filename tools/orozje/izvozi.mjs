// node izvozi.mjs : vse mreze, teksture in tocke -> assets/rwguns (meshes/*.mesh, textures/guns/*.png, points.json), ikone nabojev, imena
import { mkdirSync, rmSync, writeFileSync, readFileSync, copyFileSync, existsSync } from 'node:fs';
import { mesh, png } from './lib.mjs';
const OUT = '../../dev/src/patch/resources/assets/rwguns', all = [];
for (const f of ['./puske1.mjs', './puske2.mjs', './puske3.mjs', './pixel.mjs', './rekviziti.mjs']) all.push(...(await import(f)).guns);
rmSync(OUT + '/meshes', { recursive: true, force: true }); rmSync(OUT + '/textures/guns', { recursive: true, force: true });
mkdirSync(OUT + '/meshes', { recursive: true }); mkdirSync(OUT + '/textures/guns', { recursive: true });
const pts = {}, specs = JSON.parse(readFileSync(OUT + '/guns.json', 'utf8')).guns.map(g => g.id);
export const built = [];
for (const g0 of all) {
  const g = g0.build ? g0.build() : g0, S = Math.max(g.W, g.H), img = new Uint8Array(S * S * 4);
  for (let y = 0; y < g.H; y++) img.set(g.img.subarray(y * g.W * 4, (y + 1) * g.W * 4), y * S * 4);
  for (const q of g.quads) q.v = q.v.map(v => [v[0], v[1], v[2], v[3] * g.W / S, v[4] * g.H / S]);
  const sq = { ...g, W: S, H: S, img }; built.push(sq);
  writeFileSync(`${OUT}/meshes/${g.id}.mesh`, mesh(sq)); writeFileSync(`${OUT}/textures/guns/${g.id}.png`, png(S, S, img));
  const box = [0, 1, 2].map(k => { const v = g.quads.flatMap(q => q.v.map(p => p[k])); return [Math.min(...v), Math.max(...v)].map(e => +e.toFixed(2)); });
  const parts = {}; for (const q of g.quads) { const b = parts[q.part] ||= [1e9, -1e9, 1e9, -1e9]; for (const v of q.v) { b[0] = Math.min(b[0], v[2]); b[1] = Math.max(b[1], v[2]); b[2] = Math.min(b[2], v[1]); b[3] = Math.max(b[3], v[1]); } }
  pts[g.id] = { box, ...Object.fromEntries(Object.entries(g.points).map(([k, p]) => [k, [p[2] || 0, p[1], p[0]].map(e => +e.toFixed(3))])) };
  if (process.argv[2] === 'v') console.log(g.id.padEnd(20), Object.entries(parts).map(([k, b]) => k + '[' + b.map(e => e.toFixed(1)).join(' ') + ']').join(' '));
}
// tocke v vrstnem redu x, y, l
writeFileSync(OUT + '/points.json', '{\n' + Object.entries(pts).map(([k, v]) => ` ${JSON.stringify(k)}: ${JSON.stringify(v)}`).join(',\n') + '\n}\n');
const missing = specs.filter(id => !pts[id]); if (missing.length) throw new Error('brez modela: ' + missing);
if (process.argv[1].endsWith('izvozi.mjs')) console.log(Object.keys(pts).length, 'modelov');
