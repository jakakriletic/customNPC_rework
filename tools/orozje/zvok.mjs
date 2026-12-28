// M24: zvoki pusk, izracunani (brez tujih posnetkov); Pixel Gun strelom iz lastnikovega moda doda udarec, telo in odmev.
// node zvok.mjs   (rabi ffmpeg na PATH) -> assets/rwguns/sounds/*.ogg in sounds.json
import { spawnSync, spawn } from 'node:child_process';
import { mkdirSync, rmSync, writeFileSync, existsSync, readFileSync } from 'node:fs';
const R = 44100, OUT = '../../dev/src/patch/resources/assets/rwguns', PG = process.env.PIXELGUN || 'C:/Users/jakak/Desktop/PIXEL GUN 3d mod/src/main/resources/assets/pixelgun';
let seed = 1; const reseed = s => { seed = [...s].reduce((a, c) => Math.imul(a, 31) + c.charCodeAt(0) | 0, 7); };
const rnd = () => { seed = seed + 0x6D2B79F5 | 0; let t = Math.imul(seed ^ seed >>> 15, 1 | seed); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; };
const noise = () => rnd() * 2 - 1, buf = s => new Float32Array(Math.ceil(s * R)), gen = (s, f) => { const b = buf(s); for (let i = 0; i < b.length; i++) b[i] = f(i / R, i); return b; };
const add = (to, from, at = 0, g = 1) => { const o = Math.round(at * R); for (let i = 0; i < from.length && o + i < to.length; i++) to[o + i] += from[i] * g; return to; };
const map = (x, f) => { const y = new Float32Array(x.length); for (let i = 0; i < x.length; i++) y[i] = f(x[i], i / R); return y; };
const peak = x => { let m = 0; for (const v of x) m = Math.max(m, Math.abs(v)); return m || 1; }, norm = (x, to = 0.92) => { const m = peak(x); return map(x, v => v * to / m); }, drive = (x, g) => map(x, v => Math.tanh(v * g));
function filt(x, type, f, q = 0.707) {
  const y = new Float32Array(x.length), F = typeof f === 'function' ? f : () => f; let x1 = 0, x2 = 0, y1 = 0, y2 = 0, b0, b1, b2, a1, a2;
  for (let i = 0; i < x.length; i++) {
    if (i % 16 === 0) { const w = 2 * Math.PI * Math.min(R * 0.45, F(i / R)) / R, c = Math.cos(w), s = Math.sin(w), al = s / (2 * q), a0 = 1 + al; if (type === 'bp') { b0 = al / a0; b1 = 0; b2 = -al / a0; } else if (type === 'lp') { b0 = (1 - c) / 2 / a0; b1 = (1 - c) / a0; b2 = b0; } else { b0 = (1 + c) / 2 / a0; b1 = -(1 + c) / a0; b2 = b0; } a1 = -2 * c / a0; a2 = (1 - al) / a0; }
    const v = b0 * x[i] + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2; x2 = x1; x1 = x[i]; y2 = y1; y1 = v; y[i] = v;
  }
  return y;
}
/** Odmev na prostem: gosti zadnji del suma, ki temni, in nekaj odbojev. */
function outdoors(x, len, wet, dark, slaps = 4) {
  const n = Math.round((x.length / R + len) * R), y = new Float32Array(n); add(y, x);
  const src = filt(x, 'lp', dark);
  for (let k = 0; k < slaps; k++) add(y, src, 0.045 + 0.07 * k * (1 + rnd() * 0.5), wet * 0.5 * Math.pow(0.62, k));
  // redko zrnato kasnjenje namesto prave konvolucije
  const tail = new Float32Array(n); for (let k = 0; k < 260; k++) { const t = 0.02 + len * Math.pow(rnd(), 1.4) * 0.8, g = Math.exp(-4.6 * t / len) * (rnd() < 0.5 ? -1 : 1); add(tail, src, t, g); }
  return add(y, filt(tail, 'lp', t => dark * Math.exp(-1.2 * t / len) + 160), 0, wet * 0.13);
}
/** Kovinski zven: nekaj neharmonicnih nihanj. */
const ring = (f, len, n = 5, g = 1) => { const fs = Array.from({ length: n }, (_, k) => [f * (1 + k * 0.73 + rnd() * 0.35), Math.pow(0.68, k), rnd() * 6.3, len * (0.5 + rnd() * 0.8) / (1 + k * 0.4)]); return gen(len * 4, t => g * fs.reduce((s, [q, a, p, d]) => s + a * Math.sin(2 * Math.PI * q * t + p) * Math.exp(-t / d), 0)); };
const tick = (f, len, g = 1) => { const b = filt(gen(len * 6, t => noise() * Math.exp(-t / len)), 'bp', f, 1.1); return map(b, v => v * g * 3); };
/** Klik mehanizma: trd rob, telo in kratek zven. */
function click(f, g = 1, body = 1) { const y = buf(0.16); add(y, tick(f, 0.0022), 0, 1.2); add(y, tick(f * 0.35, 0.007), 0.0008, 0.9 * body); add(y, ring(f * 0.8, 0.012, 4), 0.0005, 0.16); return map(y, v => v * g); }
const scrape = (len, f0, f1, g = 1) => filt(gen(len, t => noise() * Math.sin(Math.PI * Math.min(1, t / len)) ** 0.7 * (0.6 + 0.4 * noise()) * g), 'bp', t => f0 + (f1 - f0) * t / len, 1.6);

/** Strel. p: crack visoki rob, body [hz zacetek, hz konec, s], thump [hz0, hz1, s, moc], tail [s, moc, temno], mech [s, hz, moc], drive. */
function shot(p) {
  const y = buf(p.len || 0.5);
  add(y, filt(gen(0.05, t => noise() * Math.exp(-t / p.crack[1])), 'hp', p.crack[0]), 0, p.crack[2]);
  add(y, filt(gen(p.body[2] * 6, t => noise() * (1 - Math.exp(-t / 0.0004)) * Math.exp(-t / p.body[2])), 'lp', t => p.body[1] + (p.body[0] - p.body[1]) * Math.exp(-t / (p.body[2] * 0.55)), 0.9), 0, 1.35);
  let ph = 0; add(y, gen(p.thump[2] * 5, t => { ph += 2 * Math.PI * (p.thump[1] + (p.thump[0] - p.thump[1]) * Math.exp(-t / (p.thump[2] * 0.35))) / R; return Math.sin(ph) * Math.exp(-t / p.thump[2]) * Math.min(1, t / 0.001); }), 0.0006, p.thump[3]);
  if (p.pipe) add(y, filt(gen(0.12, t => noise() * Math.exp(-t / 0.018)), 'bp', p.pipe, 5), 0, 1.6);
  let z = drive(y, p.drive || 2.2);
  if (p.mech) { add(z, click(p.mech[1], p.mech[2]), p.mech[0]); add(z, click(p.mech[1] * 0.8, p.mech[2] * 0.8), p.mech[0] * 2.1); }
  z = outdoors(z, p.tail[0], p.tail[1], p.tail[2]);
  return fade(norm(drive(z, 1.15)));
}
function fade(x) { const e = Math.min(x.length, Math.round(0.06 * R)); let n = x.length; const m = peak(x) * 0.0025; while (n > e && Math.abs(x[n - 1]) < m) n--; const y = x.slice(0, n); for (let i = 0; i < e; i++) y[n - 1 - i] *= i / e; return y; }
const far = (x, dark, len) => fade(norm(outdoors(filt(filt(map(x, (v, t) => v * Math.min(1, t / 0.004)), 'lp', dark), 'hp', 45), len, 1.5, dark * 0.8, 6), 0.9));

const S = {
  glock17: { crack: [2600, 0.004, 1.1], body: [7000, 700, 0.022], thump: [210, 85, 0.03, 0.8], mech: [0.03, 3600, 0.16], tail: [0.5, 0.5, 1900] },
  deagle: { crack: [2000, 0.007, 1.2], body: [6200, 420, 0.042], thump: [170, 55, 0.07, 1.3], mech: [0.045, 2700, 0.16], tail: [0.95, 0.75, 1700], drive: 3 },
  r8: { crack: [1700, 0.008, 1.25], body: [5600, 360, 0.048], thump: [150, 48, 0.08, 1.4], tail: [1.1, 0.8, 1500], drive: 3.2 },
  mp5: { crack: [2800, 0.003, 0.9], body: [6000, 800, 0.017], thump: [230, 95, 0.026, 0.8], mech: [0.024, 3200, 0.26], tail: [0.4, 0.4, 1800] },
  p90: { crack: [3400, 0.003, 1.1], body: [7600, 1000, 0.014], thump: [260, 110, 0.022, 0.65], mech: [0.022, 4100, 0.2], tail: [0.4, 0.4, 2300] },
  vector: { crack: [2300, 0.003, 0.8], body: [4800, 620, 0.016], thump: [200, 80, 0.028, 0.95], mech: [0.02, 2600, 0.3], tail: [0.35, 0.36, 1500] },
  ak47: { crack: [1900, 0.006, 1.2], body: [5600, 480, 0.036], thump: [165, 60, 0.055, 1.25], mech: [0.034, 2300, 0.24], tail: [0.8, 0.65, 1600], drive: 2.8, pipe: 900 },
  m4a1: { crack: [2900, 0.005, 1.25], body: [7200, 640, 0.026], thump: [190, 75, 0.04, 0.95], mech: [0.028, 3500, 0.2], tail: [0.7, 0.6, 2100], drive: 2.5 },
  scar: { crack: [2100, 0.007, 1.25], body: [6000, 430, 0.04], thump: [150, 54, 0.065, 1.35], mech: [0.04, 2700, 0.18], tail: [0.95, 0.72, 1700], drive: 3 },
  aug: { crack: [2600, 0.005, 1.1], body: [6500, 560, 0.027], thump: [185, 70, 0.042, 1], mech: [0.03, 2900, 0.22], tail: [0.65, 0.55, 1800], drive: 2.4, pipe: 1300 },
  m870: { crack: [1300, 0.009, 1], body: [4200, 260, 0.06], thump: [130, 42, 0.095, 1.7], tail: [1.1, 0.8, 1200], drive: 3.4 },
  spas12: { crack: [1500, 0.008, 1], body: [4600, 300, 0.052], thump: [140, 46, 0.085, 1.6], mech: [0.05, 2200, 0.24], tail: [1, 0.72, 1300], drive: 3.2 },
  aa12: { crack: [1400, 0.007, 0.9], body: [4000, 300, 0.042], thump: [145, 50, 0.07, 1.5], mech: [0.045, 1900, 0.32], tail: [0.75, 0.6, 1200], drive: 3 },
  m249: { crack: [2300, 0.005, 1.15], body: [6000, 560, 0.028], thump: [175, 66, 0.046, 1.15], mech: [0.026, 2500, 0.34], tail: [0.7, 0.58, 1700], drive: 2.7 },
  minigun: { crack: [2200, 0.004, 1], body: [5400, 640, 0.02], thump: [185, 72, 0.034, 1.1], mech: [0.018, 2900, 0.2], tail: [0.55, 0.5, 1600], drive: 2.7 },
  peacemaker: { crack: [1900, 0.005, 1.15], body: [5200, 420, 0.03], thump: [170, 52, 0.055, 1.55], mech: [0.03, 2100, 0.3], tail: [0.6, 0.5, 1500], drive: 3.2, pipe: 620 },
  svd: { crack: [2400, 0.007, 1.4], body: [6600, 400, 0.046], thump: [155, 50, 0.075, 1.3], mech: [0.05, 2500, 0.17], tail: [1.5, 0.9, 1900], drive: 3 },
  awp: { crack: [1900, 0.01, 1.4], body: [5800, 300, 0.065], thump: [135, 40, 0.11, 1.7], tail: [2, 1.05, 1600], drive: 3.6 },
  barrett: { crack: [1500, 0.013, 1.35], body: [5000, 220, 0.09], thump: [115, 33, 0.15, 2.1], mech: [0.08, 1700, 0.18], tail: [2.3, 1.15, 1300], drive: 4.2 },
  mgl: { crack: [1200, 0.004, 0.35], body: [1500, 190, 0.05], thump: [190, 58, 0.08, 1.9], tail: [0.5, 0.4, 800], drive: 2, pipe: 330 },
};
const files = {}, put = (n, x) => { files[n] = x; };
for (const [n, p] of Object.entries(S)) { reseed(n); for (let k = 1; k < 4; k++) put(n + '_' + k, shot({ ...p, body: [p.body[0] * (0.94 + rnd() * 0.12), p.body[1] * (0.92 + rnd() * 0.16), p.body[2] * (0.94 + rnd() * 0.12)] })); }
for (const [n, from, dark, len] of [['far_small', 'mp5_1', 750, 1], ['far_rifle', 'ak47_1', 620, 1.6], ['far_shotgun', 'm870_1', 460, 1.7], ['far_sniper', 'awp_1', 520, 2.6]]) { reseed(n); put(n, far(files[from], dark, len)); }

// ---- raketa in eksplozija
reseed('rpg'); { const y = buf(1.5); add(y, shot(S.mgl), 0, 0.8); add(y, filt(gen(1.4, t => noise() * Math.min(1, t / 0.02) * Math.exp(-t / 0.42)), 'bp', t => 300 + 2300 * Math.exp(-t / 0.2), 0.7), 0.02, 2.1); put('rpg7_1', fade(norm(outdoors(drive(y, 1.8), 0.9, 0.6, 1300)))); }
put('rocket_fly', (() => { const n = Math.round(1.2 * R), a = filt(gen(1.6, () => noise()), 'bp', 700, 0.8), b = filt(gen(1.6, () => noise()), 'lp', 190), y = new Float32Array(n), c = 0.3 * R; for (let i = 0; i < n; i++) { const v = k => (a[k] * 1.4 + b[k] * 2.2) * (1 + 0.25 * Math.sin(2 * Math.PI * 25 * i / R)); y[i] = i < c ? v(i) * (i / c) + v(i + n) * (1 - i / c) : v(i); } return norm(y, 0.7); })());
for (let k = 1; k < 4; k++) { reseed('boom' + k); const y = buf(1.4); add(y, filt(gen(0.2, t => noise() * Math.exp(-t / 0.014)), 'hp', 900), 0, 1.3); add(y, filt(gen(1.3, t => noise() * Math.exp(-t / 0.17)), 'lp', t => 130 + 3800 * Math.exp(-t / 0.07)), 0, 2); let ph = 0; add(y, gen(1.2, t => { ph += 2 * Math.PI * (28 + 70 * Math.exp(-t / 0.09)) / R; return Math.sin(ph) * Math.exp(-t / 0.3); }), 0, 2.2); for (let i = 0; i < 26; i++) add(y, tick(500 + rnd() * 2600, 0.004 + rnd() * 0.01), 0.12 + rnd() * 1, 0.24 * rnd()); put('blast_' + k, fade(norm(outdoors(drive(y, 3), 2.2, 1, 900, 5)))); }

// ---- mehanizmi
const mix = (len, ...l) => { const y = buf(len); for (const [x, at, g] of l) add(y, x, at, g); return y; }, room = (x, w = 0.18) => fade(norm(outdoors(x, 0.12, w, 3200, 1), 0.85)), mech = (n, f) => { reseed(n); put(n, room(f())); };
mech('empty', () => mix(0.12, [click(3900, 0.9, 0.6), 0], [click(2600, 0.5), 0.028]));
mech('mag_out', () => mix(0.34, [click(2700, 0.7), 0], [scrape(0.13, 900, 1900, 1.1), 0.02], [click(1700, 0.5), 0.15]));
mech('mag_in', () => mix(0.34, [scrape(0.09, 1700, 1000, 0.9), 0], [click(1500, 1.3, 1.5), 0.09], [click(3100, 0.7), 0.105]));
mech('bolt_back', () => mix(0.3, [scrape(0.1, 1400, 2600, 1), 0], [click(2300, 1.1, 1.2), 0.095]));
mech('bolt_fwd', () => mix(0.3, [scrape(0.05, 2600, 1500, 0.8), 0], [click(1900, 1.4, 1.5), 0.05], [ring(1500, 0.03), 0.05, 0.12]));
mech('slide', () => mix(0.3, [scrape(0.05, 2000, 3000, 0.8), 0], [click(3000, 0.9), 0.05], [click(2400, 1.2, 1.2), 0.13]));
mech('pump_back', () => mix(0.3, [scrape(0.09, 800, 1500, 1.2), 0], [click(1300, 1.3, 1.6), 0.085], [click(2500, 0.5), 0.1]));
mech('pump_fwd', () => mix(0.3, [scrape(0.07, 1500, 900, 1.1), 0], [click(1500, 1.5, 1.6), 0.07], [click(2800, 0.6), 0.085]));
mech('shell_in', () => mix(0.24, [scrape(0.06, 1100, 700, 0.9), 0], [click(1800, 1, 1.2), 0.06], [click(3300, 0.4), 0.09]));
mech('cyl_open', () => mix(0.3, [click(2600, 0.9), 0], [scrape(0.08, 2400, 1700, 0.5), 0.02], [ring(2900, 0.05), 0.09, 0.14]));
mech('cyl_close', () => mix(0.3, [scrape(0.05, 1800, 2400, 0.5), 0], [click(2000, 1.3, 1.3), 0.05], [ring(2500, 0.04), 0.05, 0.12]));
mech('casings', () => mix(0.6, ...Array.from({ length: 9 }, (_, i) => [ring(3600 + rnd() * 2600, 0.03, 4), 0.02 + rnd() * 0.42, 0.2 + rnd() * 0.25])));
mech('casing', () => mix(0.4, [ring(4300, 0.028, 4), 0, 0.5], [ring(4700, 0.022, 4), 0.09, 0.26], [ring(4500, 0.018, 4), 0.15, 0.14]));
mech('belt', () => mix(0.6, ...Array.from({ length: 11 }, (_, i) => [click(2600 + rnd() * 1600, 0.35 + rnd() * 0.4), 0.02 + i * 0.045 + rnd() * 0.015])));
mech('cover_open', () => mix(0.3, [click(2000, 1), 0], [scrape(0.1, 900, 1500, 0.6), 0.02], [click(1300, 0.8, 1.4), 0.13]));
mech('cover_close', () => mix(0.3, [click(1200, 1.5, 1.8), 0], [click(2500, 0.8), 0.02]));
mech('rocket_in', () => mix(0.6, [scrape(0.3, 500, 1000, 1), 0], [click(1000, 1.4, 1.8), 0.31], [scrape(0.07, 1500, 1200, 0.5), 0.36], [click(2300, 0.8), 0.43]));
mech('draw', () => mix(0.34, [map(filt(gen(0.24, t => noise() * Math.sin(Math.PI * t / 0.24) ** 2), 'bp', 1500, 0.6), v => v * 1.5), 0], [click(2300, 0.4), 0.13], [click(3000, 0.3), 0.19]));
mech('aim', () => mix(0.16, [map(filt(gen(0.13, t => noise() * Math.sin(Math.PI * t / 0.13) ** 2), 'bp', 1200, 0.6), v => v * 1.2), 0], [click(2700, 0.16), 0.07]));
mech('hammer', () => mix(0.14, [click(2900, 0.8), 0], [click(3700, 0.5), 0.035]));
reseed('hit'); put('hit', fade(norm(mix(0.12, [tick(2600, 0.005), 0, 1], [gen(0.05, t => Math.sin(2 * Math.PI * 1500 * t) * Math.exp(-t / 0.011)), 0, 0.6]), 0.8)));
put('head', fade(norm(mix(0.3, [tick(3600, 0.004), 0, 0.8], [ring(2350, 0.055, 4), 0, 0.7]), 0.85))); put('kill', fade(norm(mix(0.4, [tick(1800, 0.008), 0, 1], [ring(1250, 0.07, 3), 0, 0.6], [ring(1870, 0.06, 3), 0.07, 0.6]), 0.85)));
reseed('spin'); { const loop = (len, f) => { const n = Math.round(len * R), y = new Float32Array(n); for (let i = 0; i < n; i++) { const t = i / R; y[i] = [1, 2, 3, 4.02, 6].reduce((s, k, j) => s + Math.sin(2 * Math.PI * Math.round(f * k * len) / len * t + j) * Math.pow(0.62, j), 0) * (0.8 + 0.2 * Math.sin(2 * Math.PI * Math.round(20 * len) / len * t)); } const h = filt(gen(len * 2, () => noise()), 'bp', 2100, 0.8), c = Math.round(0.1 * R); for (let i = 0; i < n; i++) y[i] += 0.55 * (i < c ? h[i] * i / c + h[i + n] * (1 - i / c) : h[i]); return norm(drive(y, 0.7), 0.75); }; put('spin', loop(1, 172)); }
// energija
mech('cell_out', () => mix(0.5, [click(2100, 0.9), 0], [gen(0.4, t => Math.sin(2 * Math.PI * (900 * t - 850 * t * t)) * Math.exp(-t / 0.12)), 0.02, 0.5], [filt(gen(0.3, t => noise() * Math.exp(-t / 0.09)), 'hp', 3000), 0.02, 0.35]));
mech('cell_in', () => mix(0.8, [click(1700, 1.2, 1.4), 0], [gen(0.7, t => (Math.sin(2 * Math.PI * (300 * t + 620 * t * t)) + 0.4 * Math.sin(2 * Math.PI * (600 * t + 1240 * t * t))) * Math.sin(Math.PI * Math.min(1, t / 0.7)) ** 0.6), 0.05, 0.34], [click(3300, 0.5), 0.66]));

// ---- Pixel Gun: laserji. Kot v igri: trd elektricni pok, ton, ki pade ("pju"), pod njim udarec; brez posnetkov iz igre.
/** f: [hz0, hz1, s], n: visji toni, fm: hrapavost, sizzle: iskrenje, thump kot pri strelu, tail: odmev */
function laser(p) {
  const y = buf(p.f[2] * 6 + 0.05); let a = 0, h = 0;
  add(y, gen(p.f[2] * 6, t => { a += 2 * Math.PI * (p.f[1] + (p.f[0] - p.f[1]) * Math.exp(-t / (p.f[2] * 0.45))) / R; const s = Math.sin(a + p.fm * Math.sin(a * 1.5)); return (0.62 * s + 0.38 * Math.sign(s) * Math.min(1, Math.abs(s) * 3) + 0.3 * Math.sin(2.01 * a)) * Math.exp(-t / p.f[2]) * Math.min(1, t / 0.0008); }), 0, 1);
  add(y, filt(gen(0.06, t => noise() * Math.exp(-t / 0.0035)), 'hp', 2600), 0, 0.9);
  add(y, filt(gen(p.f[2] * 4, t => noise() * (rnd() < 0.35 ? 1 : 0.25) * Math.exp(-t / (p.f[2] * 0.9))), 'bp', t => 1800 + 4200 * Math.exp(-t / p.f[2]), 0.9), 0, p.sizzle);
  add(y, gen(p.thump[2] * 5, t => { h += 2 * Math.PI * (p.thump[1] + (p.thump[0] - p.thump[1]) * Math.exp(-t / (p.thump[2] * 0.35))) / R; return Math.sin(h) * Math.exp(-t / p.thump[2]) * Math.min(1, t / 0.001); }), 0, p.thump[3]);
  return fade(norm(drive(outdoors(drive(y, p.drive || 1.7), p.tail[0], p.tail[1], p.tail[2]), 1.1)));
}
const Z = {
  laser_minigun: { f: [2500, 210, 0.055], fm: 0.9, sizzle: 0.9, thump: [170, 62, 0.05, 0.9], tail: [0.35, 0.35, 2600] },
  laser_cannon: { f: [1900, 420, 0.034], fm: 0.6, sizzle: 0.5, thump: [220, 90, 0.03, 0.7], tail: [0.28, 0.3, 2300] },
  prototype: { f: [3300, 95, 0.15], fm: 1.4, sizzle: 1.3, thump: [150, 40, 0.13, 1.5], tail: [1.3, 0.75, 2000], drive: 2.3 },
  antihero: { f: [2300, 70, 0.19], fm: 1.8, sizzle: 1.5, thump: [135, 34, 0.16, 1.8], tail: [1.6, 0.85, 1700], drive: 2.6 },
};
for (const [n, p] of Object.entries(Z)) for (let k = 1; k < 4; k++) { reseed(n + k); const v = 1 + (k - 2) * 0.03; put(n + '_' + k, laser({ ...p, f: [p.f[0] * v, p.f[1] * v, p.f[2]] })); }
/** Zanka brez sivov: vsi toni imajo celo stevilo nihajev, sum se prelije sam vase. */
const loop = (len, tone, nf, nq, ng, d = 1) => { const n = Math.round(len * R), h = filt(gen(len * 1.3, () => noise()), 'bp', nf, nq), c = Math.round(0.2 * R), y = new Float32Array(n); for (let i = 0; i < n; i++) y[i] = tone(i / R, f => 2 * Math.PI * Math.round(f * len) / len * i / R) + ng * (i < c ? h[i] * i / c + h[i + n] * (1 - i / c) : h[i]); return norm(drive(y, d), 0.78); };
// cevi Peacemakerja: motor, zobniki in stiri cevi, ki udarjajo mimo; visino doda igra, ko se zavrtijo
reseed('peacemaker_spin'); put('peacemaker_spin', loop(1, (t, w) => { const k = 0.5 + 0.5 * Math.cos(w(32)); return (0.7 * Math.sin(w(118)) + 0.45 * Math.sin(w(236)) + 0.3 * Math.sin(w(531)) + 0.16 * Math.sin(w(1062))) * (0.65 + 0.35 * k) + 0.7 * k ** 9 * Math.sin(w(860)); }, 2400, 0.8, 0.8, 1.1));
// Laser Minigun nima motorja, le tok v kroglah
reseed('laser_hum'); put('laser_hum', loop(1, (t, w) => 0.6 * Math.sin(w(110) + 0.8 * Math.sin(w(7))) + 0.4 * Math.sin(w(220)) + 0.22 * Math.sin(w(662) + 2 * Math.sin(w(9))) + 0.1 * Math.sin(w(1326)), 4200, 1.4, 0.3, 0.9));

// ---- Pixel Gun: izvirni strel + nov udarec in odmev
const pcm = f => { const o = spawnSync('ffmpeg', ['-v', 'error', '-i', f, '-ac', '1', '-ar', String(R), '-f', 'f32le', '-'], { maxBuffer: 1 << 28 }); return new Float32Array(o.stdout.buffer.slice(o.stdout.byteOffset, o.stdout.byteOffset + (o.stdout.length & ~3))); };
const P = { head_hunter: ['head_hunter_fire', { thump: [130, 40, 0.12, 1.5], tail: [1.7, 0.95, 1600], crack: 1 }], predator: ['predator_fire', { thump: [130, 42, 0.1, 1.6], tail: [1, 0.7, 1200], crack: 0.8 }], freeze_ray: ['freeze_ray_fire', { thump: [260, 120, 0.03, 0.4], tail: [0.35, 0.4, 3200], zap: [5200, 2400, 0.03] }],  };
for (const [n, [f, p]] of Object.entries(P)) for (let k = 1; k < 4; k++) {
  const file = [`${PG}/sounds/${f}_${k}.ogg`, `${PG}/sounds/${f}.ogg`].find(existsSync); if (!file || !file.includes('_' + k + '.') && k > 1) continue;
  reseed(n + k); const x = norm(pcm(file)), y = new Float32Array(x.length); add(y, x, 0, 1);
  let ph = 0; add(y, gen(p.thump[2] * 5, t => { ph += 2 * Math.PI * (p.thump[1] + (p.thump[0] - p.thump[1]) * Math.exp(-t / (p.thump[2] * 0.35))) / R; return Math.sin(ph) * Math.exp(-t / p.thump[2]); }), 0, p.thump[3] * 0.55);
  if (p.crack) add(y, filt(gen(0.05, t => noise() * Math.exp(-t / 0.006)), 'hp', 1900), 0, p.crack * 0.6);
  if (p.zap) { let q = 0; add(y, gen(p.zap[2] * 5, t => { q += 2 * Math.PI * (p.zap[1] + (p.zap[0] - p.zap[1]) * Math.exp(-t / p.zap[2])) / R; return Math.sin(q + 0.8 * Math.sin(q * 0.5)) * Math.exp(-t / p.zap[2]); }), 0, 0.28); }
  put(n + '_' + k, fade(norm(drive(outdoors(drive(y, 1.3), p.tail[0], p.tail[1], p.tail[2]), 1.1))));
}
// zmajev dih: po igri brni kot motorna zaga (88 vzigov na sekundo), za njim plamen
reseed('dragon'); { const n = Math.round(1.5 * R), src = existsSync(`${PG}/sounds/dragon_breath_fire_1.ogg`) ? norm(pcm(`${PG}/sounds/dragon_breath_fire_1.ogg`)) : buf(0.1), a = filt(gen(2.4, () => noise()), 'bp', t => 620 + 160 * Math.sin(2 * Math.PI * 3 * t), 0.7), b = filt(gen(2.4, () => noise()), 'lp', 240), y = new Float32Array(n), c = Math.round(0.4 * R), saw = t => { let s = 0; for (let k = 1; k < 14; k++) s += Math.sin(2 * Math.PI * 88 * k * t + 0.6 * Math.sin(2 * Math.PI * 22 * t) + k * k * 0.7) / k ** 0.75; return 0.55 * s * (0.8 + 0.2 * Math.sin(2 * Math.PI * 44 * t)); }; for (let i = 0; i < n; i++) { const t = i / R, v = k => a[k] * 1.5 + b[k] * 2.4; y[i] = (i < c ? v(i) * i / c + v(i + n) * (1 - i / c) : v(i)) + saw(t); } put('dragon_breath_loop', norm(drive(y, 1.2), 0.8)); put('dragon_breath_1', fade(norm(outdoors(add(map(new Float32Array(Math.round(0.5 * R)), () => 0), src), 0.5, 0.5, 1800)))); }

// ---- zapis
rmSync(OUT + '/sounds', { recursive: true, force: true }); mkdirSync(OUT + '/sounds', { recursive: true });
const jobs = Object.entries(files), run = ([n, x]) => new Promise((ok, no) => { const p = spawn('ffmpeg', ['-v', 'error', '-y', '-f', 'f32le', '-ar', String(R), '-ac', '1', '-i', '-', '-c:a', 'libvorbis', '-q:a', '4', '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact', `${OUT}/sounds/${n}.ogg`], { stdio: ['pipe', 'inherit', 'inherit'] }); p.on('exit', c => c ? no(new Error(n)) : ok()); p.stdin.end(Buffer.from(x.buffer, x.byteOffset, x.byteLength)); });
await Promise.all(Array.from({ length: 4 }, async () => { while (jobs.length) await run(jobs.shift()); }));
const ids = {}; for (const n of Object.keys(files)) { const b = n.replace(/_\d$/, ''); (ids[b] = ids[b] || []).push('rwguns:' + n); }
writeFileSync(OUT + '/sounds.json', '{\n' + Object.entries(ids).map(([k, v]) => ` "${k}": {"category": "player", "sounds": ${JSON.stringify(v)}}`).join(',\n') + '\n}\n');
const rms = x => Math.sqrt(x.reduce((s, v) => s + v * v, 0) / x.length); for (const [n, x] of Object.entries(files)) if (/_1$|^[a-z_]+$/.test(n)) console.log(n.padEnd(20), (x.length / R).toFixed(2) + ' s', 'rms', rms(x).toFixed(3), [...x].some(v => !isFinite(v)) ? 'NAPAKA' : '');
