// node kot.mjs <izhod.png> id ... : veliki boki z mrezo na 10 enot in tockami, za merjenje delov
import { writeFileSync } from 'node:fs';
import { draw, png } from './lib.mjs';
const [out, ...ids] = process.argv.slice(2), all = [];
for (const f of ['./puske1.mjs', './puske2.mjs', './puske3.mjs', './pixel.mjs']) all.push(...(await import(f)).guns);
const ms = ids.map(i => all.find(g => g.id === i)).map(g => g.build ? g.build() : g), cw = 760, ch = 330, cols = 2, W = cw * cols, H = ch * Math.ceil(ms.length / cols), img = new Uint8Array(W * H * 4).fill(255), zb = new Float32Array(W * H).fill(1e9), tint = { body: null, barrels: [255, 120, 0], mag: [255, 0, 0], bolt: [0, 200, 0], scope: [0, 0, 255] };
ms.forEach((m, n) => {
  const ox = n % cols * cw + cw / 2, oy = Math.floor(n / cols) * ch + ch / 2, k = 6.6, cl = m.box ? (m.box[2][0] + m.box[2][1]) / 2 : 5, cy = m.box ? (m.box[1][0] + m.box[1][1]) / 2 : -4;
  for (let y = Math.floor(n / cols) * ch; y < (Math.floor(n / cols) + 1) * ch; y++) for (let x = n % cols * cw; x < (n % cols + 1) * cw; x++) { const l = Math.floor((x - ox) / k + cl), yy = Math.floor(cy - (y - oy) / k), g = (Math.floor(l / 10) + Math.floor(yy / 10)) & 1; img.set(l === 0 || yy === 0 ? [255, 160, 160, 255] : g ? [214, 224, 236, 255] : [240, 244, 250, 255], (y * W + x) * 4); }
  for (const q of m.quads) { const c = tint[q.part]; if (c) { q.tint = c; } }
  draw(img, W, H, zb, m, v => [ox + (v[2] - cl) * k, oy - (v[1] - cy) * k, -v[0]]);
  for (const [name, p] of Object.entries(m.points)) { const x = Math.round(ox + (p[0] - cl) * k), y = Math.round(oy - (p[1] - cy) * k); for (let a = -4; a < 5; a++) for (const [i, j] of [[a, 0], [0, a]]) if (x + i >= 0 && x + i < W && y + j >= 0 && y + j < H) img.set(name === 'muzzle' ? [255, 0, 0, 255] : name === 'grip' ? [0, 220, 0, 255] : [255, 0, 255, 255], ((y + j) * W + x + i) * 4); }
  console.log(m.id, m.quads.length, m.box && m.box.map(b => b.map(e => e.toFixed(1)).join('..')).join('  '), m.W + 'x' + m.H, JSON.stringify(m.points));
});
writeFileSync(out, png(W, H, img));
