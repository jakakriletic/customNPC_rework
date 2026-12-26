// M24: drzanje v prvi osebi, isti racun kot rework/guns/client/GunPose.java. node drza.mjs izhod.png "id[:ads|:run|:u0.3|:e0.8|:c0.4]" ...   (u = polnjenje, e = polnjenje praznega, c = pumpa/zaklep)
import { readFileSync, writeFileSync } from 'node:fs';
import { png } from './lib.mjs';
const A = '../../dev/src/patch/resources/assets/rwguns/', J = f => JSON.parse(readFileSync(A + f, 'utf8'));
const guns = Object.fromEntries(J('guns.json').guns.map(g => [g.id, g])), pts = J('points.json'), poses = J('poses.json'), anims = J('anims.json');
const mul = (a, b) => { const o = new Array(16).fill(0); for (let r = 0; r < 4; r++) for (let c = 0; c < 4; c++) for (let k = 0; k < 4; k++) o[r * 4 + c] += a[r * 4 + k] * b[k * 4 + c]; return o; };
const T = (x, y, z) => [1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z, 0, 0, 0, 1], S = s => [s, 0, 0, 0, 0, s, 0, 0, 0, 0, s, 0, 0, 0, 0, 1];
const rot = (k, d) => { const c = Math.cos(d * Math.PI / 180), s = Math.sin(d * Math.PI / 180); return k === 0 ? [1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0, 0, 0, 0, 1] : k === 1 ? [c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0, 0, 0, 0, 1] : [c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]; };
const ap = (m, p) => [0, 1, 2].map(r => m[r * 4] * p[0] + m[r * 4 + 1] * p[1] + m[r * 4 + 2] * p[2] + m[r * 4 + 3]), I = T(0, 0, 0);
const sm = t => t <= 0 ? 0 : t >= 1 ? 1 : t * t * (3 - 2 * t), lerp = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
/** vrednost sledi pri u */
const key = (tr, u, d) => { if (!tr) return d; if (u <= tr[0][0]) return tr[0].slice(1); for (let i = 1; i < tr.length; i++) if (u < tr[i][0]) return lerp(tr[i - 1].slice(1), tr[i].slice(1), sm((u - tr[i - 1][0]) / (tr[i][0] - tr[i - 1][0]))); return tr[tr.length - 1].slice(1); };
const gp = p => [p[0], p[1], -p[2]], neg = p => p.map(v => -v);
/** kamera za orozje: nazaj za back in priblizana zoom-krat, da blizina ne razpotegne puske in rok */
const cam = poses.view, E = 0.70 / cam.zoom, low = (y, z) => y - E * (z - cam.back);
const seen = (h, y) => { const s = poses.arm.scale, L = long(h), flat = Math.hypot(y[1], y[2]); return low(h[1] + y[1] * L * s + 2.3 * s * Math.abs(y[2]) / flat, h[2] + y[2] * L * s - 2.3 * s * Math.abs(y[1]) / flat); };
/** smer roke: proti rami, a toliko bolj navzdol, da konca (12 pik) ne vidimo */
/** roka ima dolzino: dlec od rame ne gre */
const near = (h, s) => { const v = h.map((c, i) => c - s[i]), n = Math.hypot(...v), r = poses.arm.reach; return n <= r ? h : s.map((c, i) => c + v[i] * r / n); };
export const long = hand => 10 + 4 * sm((-hand[2] - 0.6) / 0.3);
export function along(hand, shoulder) {
  const s = poses.arm.scale, L = long(hand), end = k => { const v = [shoulder[0] - hand[0], shoulder[1] - hand[1] - k, shoulder[2] - hand[2]], n = Math.hypot(...v), y = v.map(e => e / n), flat = Math.hypot(y[1], y[2]); return [y, low(hand[1] + y[1] * L * s + 2.3 * s * Math.abs(y[2]) / flat, hand[2] + y[2] * L * s - 2.3 * s * Math.abs(y[1]) / flat)]; };
  let a = 0, b = 3; if (end(0)[1] <= -0.01) return end(0)[0]; for (let i = 0; i < 14; i++) { const m = (a + b) / 2; if (end(m)[1] > -0.01) a = m; else b = m; } return end(b)[0];
}
export function pose(id, o = {}) {
  const g = guns[id], P = pts[id], K = { ...poses.types[g.type], ...poses.guns[id] }, s = K.scale, ads = o.ads || 0, run = o.run || 0;
  const sight = P.sight || [0, 4, 0], d = sight.map((v, i) => v - P.grip[i]), aim = [-d[0] * s, -d[1] * s, -K.aim + d[2] * s, 0, 0, 0];
  let h = lerp(lerp(K.hip, K.run, run), aim, sm(ads));
  const a = o.anim && anims[o.anim], u = o.u || 0; let q = key(a && a.gun, u, [0, 0, 0, 0, 0, 0]);
  if (a && a.hold) q = q.map((v, i) => v + a.hold[i] * (o.hold ?? 1));
  h = h.map((v, i) => v + q[i] * (K.low && i < 3 ? K.low : 1));
  const gun = [T(h[0], h[1], h[2]), rot(1, h[4]), rot(0, h[3]), rot(2, h[5]), S(s), T(...neg(gp(P.grip)))].reduce(mul);
  const about = (p, ...m) => [T(...gp(p)), ...m, T(...neg(gp(p)))].reduce(mul);
  const parts = {}, bolt = Math.max(o.bolt || 0, key(a && a.bolt, u, [0])[0]);
  parts.slide = T(0, 0, bolt * 4);
  parts.bolt = g.anim === 'revolver' ? about(P.bolt, rot(0, -35 * bolt)) : g.cycle === 'bolt' ? mul(T(0, 0, Math.max(0, bolt - 0.25) / 0.75 * 6.5), rot(2, -Math.min(1, bolt * 4) * 62)) : T(0, 0, bolt * 4);
  const m = key(a && a.mag, u, [0, 0, 0, 0, 1]); parts.mag = m[4] < 0.5 ? null : P.mag ? about(P.mag, T(m[0], m[1], -m[2]), rot(0, m[3])) : I;
  const mm = P.mag ? about(P.mag, T(m[0], m[1], -m[2]), rot(0, m[3])) : I;
  const b = key(a && a.belt, u, [1])[0]; parts.belt = b < 0.5 ? null : I;
  const cv = key(a && a.cover, u, [0])[0]; parts.cover = P.cover ? about(P.cover, rot(0, -68 * cv)) : I;
  parts.pump = T(0, 0, key(a && a.pump, u, [0])[0] * 7);
  const open = a && a.open === 'cyl' ? (o.hold ?? 1) : key(a && a.cyl, u, [0])[0], c = P.cyl;
  parts.cyl = c ? mul(about([c[0] - (g.type === 'launcher' ? 4.6 : 1.9), c[1] - 1.8, c[2]], rot(2, 78 * open)), about(c, rot(2, (o.turn || 0)))) : I;
  const r = key(a && a.rocket, u, [0, 0, 0, o.empty ? 0 : 1]); parts.rocket = r[3] < 0.5 ? null : T(r[0], r[1], -r[2]);
  const on = { mag: mm, bolt: parts.bolt, pump: parts.pump, cyl: parts.cyl, cover: parts.cover, rocket: T(r[0], r[1], -r[2]) };
  const rack = P.bolt && P.bolt[0] > 0.5 ? 'right' : 'left';
  const at = (side, k) => { let n = k[1]; if (n === 'off') return [side === 'left' ? -0.22 : 0.3, -0.62, -0.2]; if (n === 'rack') n = rack === side ? 'bolt' : side === 'left' ? 'support' : 'grip'; const p = P[n] || P.support, v = [p[0] + (k[2] || 0), p[1] + (k[3] || 0), p[2] + (k[4] || 0)]; const q = ap(gun, ap(on[n] || I, gp(v))), f = n === 'grip' && K.fist || poses.arm.hold[n] || [0, 0, 0], e = 2 * poses.arm.scale, x = f[0] * (side === 'left' ? -1 : 1) * e; const k2 = [0, 1, 2].map(r => (gun[r * 4] * x + gun[r * 4 + 1] * f[1] * e - gun[r * 4 + 2] * f[2] * e) / s); return q.map((c, i) => c + k2[i]); };
  const hand = side => { const tr = a && a[side]; if (!tr) return at(side, [0, side === 'left' ? 'support' : 'grip']); if (u <= tr[0][0]) return at(side, tr[0]); for (let i = 1; i < tr.length; i++) if (u < tr[i][0]) return lerp(at(side, tr[i - 1]), at(side, tr[i]), sm((u - tr[i - 1][0]) / (tr[i][0] - tr[i - 1][0]))); return at(side, tr[tr.length - 1]); };
  const p = a && a.prop; let prop = null; if (p) for (let i = 1; i < p.length; i += 2) if (u >= p[i] && u < p[i + 1]) prop = p[0];
  const left = near(hand('left'), K.left || poses.arm.left), right = near(hand('right'), K.right || poses.arm.right);
  if (a) { const low = Math.max(seen(left, along(left, K.left || poses.arm.left)), seen(right, along(right, K.right || poses.arm.right))); if (low > 0) { gun[7] -= low; left[1] -= low; right[1] -= low; } }
  return { gun, parts, left, right, prop, scale: s, h, leftArm: K.left, rightArm: K.right };
}
if (process.argv[1].endsWith('drza.mjs')) {
  const { built } = await import('./izvozi.mjs');
  const [out, ...want] = process.argv.slice(2), W = 480, H = 270, cols = 3, rows = Math.ceil(want.length / cols), IW = W * cols, IH = H * rows, img = new Uint8Array(IW * IH * 4).fill(255);
  const f = H / 2 / Math.tan(35 * Math.PI / 180), nr = 0.05, light = [0.3, 0.85, 0.42];
  // roka: 4 x 12 x 4 pik
  const armTex = new Uint8Array(16 * 16 * 4); for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const n = ((x * 7 + y * 13 + (x ^ y) * 5) % 9) / 9 * 14 - 7, c = y < 7 ? [198, 150, 122] : [60, 150, 158]; armTex.set([c[0] + n, c[1] + n, c[2] + n, 255], (y * 16 + x) * 4); }
  want.forEach((w, n) => {
    const [id, ...mode] = w.split(':'), o = {}, g = guns[id], reload = g.anim || (g.type === 'pistol' ? 'pistol' : 'mag');
    for (const m of mode) { if (m === 'ads') o.ads = 1; else if (m === 'run') o.run = 1; else if (m[0] === 'e' || m[0] === 'u') { o.anim = reload; o.u = +m.slice(1); } else if (m[0] === 'c') { o.anim = 'cycle_' + g.cycle; o.u = +m.slice(1); } else if (m[0] === 'b') o.bolt = +m.slice(1); }
    const p = pose(id, o), ox = n % cols * W, oy = Math.floor(n / cols) * H, zb = new Float32Array(W * H).fill(-1e9);
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) img.set(y < H * 0.55 ? [140, 178, 222, 255] : [112, 150, 84, 255], ((oy + y) * IW + ox + x) * 4);
    const tri = (vs, tex, TW, TH, sh) => {
      let poly = vs.map(v => [v[0] * cam.zoom, v[1] * cam.zoom, v[2] - cam.back, v[3], v[4]]), q = []; for (let i = 0; i < poly.length; i++) { const a = poly[i], b = poly[(i + 1) % poly.length], ia = a[2] < -nr, ib = b[2] < -nr; if (ia) q.push(a); if (ia !== ib) { const t = (-nr - a[2]) / (b[2] - a[2]); q.push(a.map((v, k) => v + (b[k] - v) * t)); } } if (q.length < 3) return;
      const s = q.map(v => [W / 2 + v[0] / -v[2] * f, H / 2 - v[1] / -v[2] * f, 1 / -v[2], v[3] / -v[2], v[4] / -v[2]]);
      for (let i = 1; i + 1 < s.length; i++) { const a = s[0], b = s[i], c = s[i + 1], ar = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]); if (Math.abs(ar) < 1e-9) continue;
        for (let y = Math.max(0, Math.floor(Math.min(a[1], b[1], c[1]))); y <= Math.min(H - 1, Math.ceil(Math.max(a[1], b[1], c[1]))); y++) for (let x = Math.max(0, Math.floor(Math.min(a[0], b[0], c[0]))); x <= Math.min(W - 1, Math.ceil(Math.max(a[0], b[0], c[0]))); x++) {
          const w1 = ((x + 0.5 - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (y + 0.5 - a[1])) / ar, w2 = ((b[0] - a[0]) * (y + 0.5 - a[1]) - (x + 0.5 - a[0]) * (b[1] - a[1])) / ar, w0 = 1 - w1 - w2; if (w0 < 0 || w1 < 0 || w2 < 0) continue;
          const z = w0 * a[2] + w1 * b[2] + w2 * c[2], k = y * W + x; if (z <= zb[k]) continue; const tu = (w0 * a[3] + w1 * b[3] + w2 * c[3]) / z, tv = (w0 * a[4] + w1 * b[4] + w2 * c[4]) / z, e = (Math.min(TH - 1, Math.max(0, Math.floor(tv * TH))) * TW + Math.min(TW - 1, Math.max(0, Math.floor(tu * TW)))) * 4; if (tex[e + 3] < 30) continue; zb[k] = z; for (let j = 0; j < 3; j++) img[((oy + y) * IW + ox + x) * 4 + j] = Math.min(255, tex[e + j] * sh);
        } }
    };
    const shade = (m, nn) => { const v = [0, 1, 2].map(r => m[r * 4] * nn[0] + m[r * 4 + 1] * nn[1] + m[r * 4 + 2] * nn[2]), k = Math.hypot(...v); return 0.6 + 0.42 * Math.max(0, (v[0] * light[0] + v[1] * light[1] + v[2] * light[2]) / k) + 0.1 * Math.max(0, -v[0] / k); };
    const drawMesh = (b, mats) => { for (const q of b.quads) { const pm = mats(q.part); if (!pm) continue; tri(q.v.map(v => [...ap(pm, [v[0], v[1], -v[2]]), v[3], v[4]]), b.img, b.W, b.H, shade(pm, [q.n[0], q.n[1], -q.n[2]])); } };
    drawMesh(built.find(b => b.id === id), part => part in p.parts ? p.parts[part] && mul(p.gun, p.parts[part]) : p.gun);
    if (p.prop) drawMesh(built.find(b => b.id === p.prop), () => [T(p.left[0], p.left[1] + 2.3 * poses.arm.scale, p.left[2] - poses.arm.scale), S(p.scale)].reduce(mul));
    const as = poses.arm.scale; for (const side of ['right', 'left']) { const hnd = p[side], sh = p[side + 'Arm'] || poses.arm[side], u3 = v => { const k = Math.hypot(...v); return v.map(e => e / k); }, cr = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]; const Y = along(hnd, sh), X = u3(cr([0, 1, 0.001], Y)), Z = cr(X, Y);
      const M = [X[0], Y[0], Z[0], hnd[0], X[1], Y[1], Z[1], hnd[1], X[2], Y[2], Z[2], hnd[2], 0, 0, 0, 1], w2 = 2 * as, y0 = -2 * as, y1 = long(hnd) * as, c = [[-w2, y0, -w2], [w2, y0, -w2], [w2, y0, w2], [-w2, y0, w2], [-w2, y1, -w2], [w2, y1, -w2], [w2, y1, w2], [-w2, y1, w2]];
      for (const [i, nn, side2] of [[[0, 1, 2, 3], [0, -1, 0], 0], [[0, 1, 5, 4], [0, 0, -1], 1], [[1, 2, 6, 5], [1, 0, 0], 1], [[2, 3, 7, 6], [0, 0, 1], 1], [[3, 0, 4, 7], [-1, 0, 0], 1]]) tri(i.map((k, j) => [...ap(M, c[k]), j === 1 || j === 2 ? 0.25 : 0, side2 ? (j > 1 ? 1 : 0) : j > 1 ? 0.2 : 0]), armTex, 16, 16, shade(M, nn)); }
    for (let a = -4; a < 5; a++) for (const [i, j] of [[a, 0], [0, a]]) img.set([255, 255, 255, 255], ((oy + H / 2 + j) * IW + ox + W / 2 + i) * 4);
  });
  writeFileSync(out, png(IW, IH, img));
}
