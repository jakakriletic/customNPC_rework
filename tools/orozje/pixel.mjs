// M24: Pixel Gun modeli iz lastnikovega moda (CC BY 4.0, glej assets/rwguns/PIXEL_GUN_CREDITS.txt). Oblika in tekstura ostaneta; mreza se le razdeli na premicne dele.
import { readFileSync, existsSync } from 'node:fs';
import { unpng } from './lib.mjs';
const ROOT = process.env.PIXELGUN || 'C:/Users/jakak/Desktop/PIXEL GUN 3d mod/src/main/resources/assets/pixelgun';
export const guns = [];
/** len: dolzina v blokih kot v izvirnem modu; tocke [l, y, x] v enotah, sredisce modela v 0; cut(l, y, x): del za vsako ploskev. */
function load(id, len, pts, cut = () => null, whole = true) {
  const v = [], t = [], faces = []; let o = 'body';
  for (const s of readFileSync(`${ROOT}/models/gun/${id}.obj`, 'utf8').split(/\r?\n/)) { const a = s.trim().split(/\s+/); if (a[0] === 'v') v.push(a.slice(1, 4).map(Number)); else if (a[0] === 'vt') t.push(a.slice(1, 3).map(Number)); else if (a[0] === 'o' || a[0] === 'g') o = a[1]; else if (a[0] === 'f') faces.push([o, a.slice(1).map(q => q.split('/').map(Number))]); }
  const lo = [0, 1, 2].map(k => Math.min(...v.map(p => p[k]))), hi = [0, 1, 2].map(k => Math.max(...v.map(p => p[k]))), k = len * 64 / Math.max(...hi.map((h, i) => h - lo[i])), mid = lo.map((a, i) => (a + hi[i]) / 2);
  const at = p => [(p[0] - mid[0]) * k, (p[1] - mid[1]) * k, -(p[2] - mid[2]) * k], tex = unpng(readFileSync(`${ROOT}/textures/gun/${id}.png`)), quads = [];
  for (const [o, f] of faces) {
    const q = f.map(i => { const p = at(v[i[0] - 1]), u = t[i[1] - 1] || [0, 0]; return [p[0], p[1], p[2], u[0], u[1]]; });
    for (let i = 1; i + 1 < q.length; i += 2) {
      const c = [q[0], q[i], q[i + 1], q[Math.min(i + 2, q.length - 1)]], a = [0, 1, 2].map(e => c[1][e] - c[0][e]), b = [0, 1, 2].map(e => c[2][e] - c[0][e]); let n = [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]; const m = Math.hypot(...n); if (m < 1e-9) continue; n = n.map(e => -e / m);
      // zrcaljenje osi z obrne vrstni red
      quads.push({ part: o, n, v: c.slice().reverse() });
    }
  }
  const mm = [0, 1, 2].map(e => [Math.min(...quads.flatMap(q => q.v.map(p => p[e]))), Math.max(...quads.flatMap(q => q.v.map(p => p[e])))]);
  for (const q of quads) { const c = [0, 1, 2].map(e => (q.v[0][e] + q.v[1][e] + q.v[2][e] + q.v[3][e]) / 4); const part = cut(c[2], c[1], c[0]); q.part = q.part === 'barrels' ? 'barrels' : part && (!whole || q.v.every(p => cut(p[2] + Math.sign(c[2] - p[2]) * 0.4, p[1] + Math.sign(c[1] - p[1]) * 0.4, p[0]) === part)) ? part : q.part; }
  const P = {}; for (const [n, p] of Object.entries(pts)) P[n] = p;
  guns.push({ id, W: tex.W, H: tex.H, img: tex.px, quads, points: P, box: mm, pixel: true });
}
if (existsSync(ROOT)) {
  load('prototype', 1.55, { muzzle: [50.4, 1.6], grip: [-17, -10], support: [17, -8.6], sight: [-26, 18], mag: [-4, -15], eject: [0, 0], bolt: [0, 0] }, (l, y) => l > -9 && l < 1 && y < -10.4 ? 'mag' : null, false);
  load('laser_cannon', 1.05, { muzzle: [34.3, 4.9], grip: [-21, -7], support: [-10.4, -10], sight: [-15, 18], mag: [-6, 14], eject: [0, 0], bolt: [0, 0] });
  load('antihero_rifle', 1.65, { muzzle: [53.6, 0.4], grip: [-30, -11], support: [5, -8], sight: [-33, 14.7], mag: [-10.6, -13], eject: [-14, 4, 5], bolt: [0, 0] }, (l, y) => l > -18.6 && l < -3 && y < -7.4 ? 'mag' : null);
  load('freeze_ray_rifle', 1.45, { muzzle: [47.2, -1.4], grip: [-19.5, -13], support: [3, -12], sight: [-25, 22], mag: [-9, 14], eject: [0, 0], bolt: [0, 0] }, (l, y) => y > 8.3 && l > -25.6 && l < 7.6 ? 'mag' : null);
  load('predator', 1.5, { muzzle: [48.4, 9.3], grip: [-22.5, -5.5], support: [16, -6.5], sight: [5, 17.4], mag: [-1.5, -5], eject: [-6, 9, 4], bolt: [0, 0] }, (l, y, x) => l > -7.4 && l < 4.5 && (y < 3.6 || Math.abs(x) > 4.4) ? 'mag' : null);
  load('automatic_peacemaker', 1.4, { muzzle: [45.4, 3.5], grip: [-43,4], support: [4,2,-9], sight: [-14, 40], barrels: [20.3, 3.5], mag: [-17, -13], eject: [-12, 0, 7], bolt: [0, 0] }, (l, y) => y < (l < -20.8 ? -6.9 : -4.6) ? 'mag' : null, false);
  load('laser_minigun', 1.35, { muzzle: [43.9, -1.7, -1], grip: [-41,6,-1.4], support: [4,2,-13], sight: [-16, 38], barrels: [28.6, -1.9, -1.1], mag: [-3, 13], eject: [0, 0], bolt: [0, 0] });
  load('dragon_breath', 1.5, { muzzle: [49, 1.9], grip: [-26, -15], support: [6, -13], sight: [-10, 24], mag: [-42, 2], eject: [0, 0], bolt: [0, 0] }, l => l < -34.6 ? 'mag' : null);
  load('head_hunter_rifle', 1.6, { muzzle: [52.4, -0.4], grip: [-27, -9], support: [3, -7], sight: [-27.5, 8.6], mag: [-13, -8], eject: [-12, 0, 4], bolt: [0, 0] }, (l, y) => l > -19.2 && l < -7.2 && y < -5 ? 'mag' : null);
}
