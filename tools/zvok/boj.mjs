// M19: naredi zvoke bitke v dev/src/patch/resources/assets/rwbattle/sounds in sounds.json.
// Glasovi so posnetki izvirnega moda (human/male), zmesani v mnozico; kovina, udarci, zamahi in rogovi so izracunani tu.
// Uporaba: node tools/zvok/boj.mjs <izvirni jar CustomNPCs>   (rabi ffmpeg na PATH)
import { execFileSync, spawnSync } from 'node:child_process';
import { mkdtempSync, writeFileSync, mkdirSync, readdirSync, statSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const R = 44100, here = dirname(fileURLToPath(import.meta.url)), dest = join(here, '../../dev/src/patch/resources/assets/rwbattle');
let seed = 20261224;
const rnd = () => { seed |= 0; seed = seed + 0x6D2B79F5 | 0; let t = Math.imul(seed ^ seed >>> 15, 1 | seed); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; };
const range = (a, b) => a + rnd() * (b - a), pick = a => a[Math.floor(rnd() * a.length)];
const buf = s => new Float32Array(Math.ceil(s * R));
const noise = () => rnd() * 2 - 1;

// ---- orodja
function add(to, from, at = 0, gain = 1, rate = 1) {
  const o = Math.round(at * R);
  for (let i = 0; ; i++) {
    const p = i * rate, k = Math.floor(p);
    if (k + 1 >= from.length || o + i >= to.length) break;
    if (o + i >= 0) to[o + i] += (from[k] + (from[k + 1] - from[k]) * (p - k)) * gain;
  }
  return to;
}
/** Dodaj v zanko: konec se nadaljuje na zacetku. */
function loopAdd(to, from, at, gain, rate = 1) {
  const o = Math.round(at * R);
  for (let i = 0; ; i++) {
    const p = i * rate, k = Math.floor(p);
    if (k + 1 >= from.length) break;
    to[(o + i) % to.length] += (from[k] + (from[k + 1] - from[k]) * (p - k)) * gain;
  }
}
function biquad(x, type, f, q) {
  const y = new Float32Array(x.length);
  let x1 = 0, x2 = 0, y1 = 0, y2 = 0;
  const F = typeof f === 'function' ? f : () => f;
  let b0, b1, b2, a1, a2;
  for (let i = 0; i < x.length; i++) {
    if (i % 32 === 0) {
      const w = 2 * Math.PI * Math.min(R * 0.45, F(i / R)) / R, c = Math.cos(w), s = Math.sin(w), al = s / (2 * q), a0 = 1 + al;
      if (type === 'bp') { b0 = al / a0; b1 = 0; b2 = -al / a0; }
      else if (type === 'lp') { b0 = (1 - c) / 2 / a0; b1 = (1 - c) / a0; b2 = b0; }
      else { b0 = (1 + c) / 2 / a0; b1 = -(1 + c) / a0; b2 = b0; }
      a1 = -2 * c / a0; a2 = (1 - al) / a0;
    }
    const v = b0 * x[i] + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2;
    x2 = x1; x1 = x[i]; y2 = y1; y1 = v; y[i] = v;
  }
  return y;
}
const map = (x, f) => { const y = new Float32Array(x.length); for (let i = 0; i < x.length; i++) y[i] = f(x[i], i / R); return y; };
const peak = x => { let m = 0; for (const v of x) m = Math.max(m, Math.abs(v)); return m; };
const norm = (x, to = 0.9) => { const m = peak(x) || 1; return map(x, v => v * to / m); };
const drive = (x, g) => map(x, v => Math.tanh(v * g));
/** Prostor: vzporedni glavniki in vsepropustna filtra; tail sekund odmeva. */
function space(x, wet, size = 1, tail = 1.2, dark = 0.35, loop = false) {
  const y = loop ? new Float32Array(x.length) : new Float32Array(x.length + Math.round(tail * R)), n = y.length;
  const combs = [1557, 1617, 1491, 1422, 1277, 1356].map(d => ({ d: Math.round(d * size), b: new Float32Array(Math.round(d * size)), p: 0, l: 0 }));
  const alls = [225, 556].map(d => ({ d, b: new Float32Array(d), p: 0 }));
  const g = Math.pow(0.001, 1500 * size / R / tail);
  for (let pass = 0; pass < (loop ? 2 : 1); pass++) for (let i = 0; i < n; i++) {
    const v = i < x.length ? x[i] : 0;
    let s = 0;
    for (const c of combs) { const o = c.b[c.p]; c.l = o * (1 - dark) + c.l * dark; c.b[c.p] = v + c.l * g; c.p = (c.p + 1) % c.d; s += o; }
    for (const a of alls) { const o = a.b[a.p]; const w = s + o * 0.5; a.b[a.p] = w; a.p = (a.p + 1) % a.d; s = o - w * 0.5; }
    y[i] = v * (1 - wet * 0.5) + s * wet * 0.22;
  }
  return y;
}

// ---- kovina, les, telo
/** Udarec kovine: neharmonicni delni toni, kratek pok, rahel drget dveh rezil. */
function clang(base, len, bright = 1, body = 0.4) {
  const y = buf(len + 0.05), n = 15, parts = [];
  for (let i = 0; i < n; i++) parts.push({ f: base * (1 + i * range(0.52, 0.74)) * range(0.985, 1.015), a: Math.pow(range(0.4, 1), 1) / Math.pow(1 + i, 0.55 / bright), d: len * range(0.25, 1) / (1 + i * 0.16), p: range(0, 6.28), b: range(0.5, 7) });
  for (let i = 0; i < y.length; i++) {
    const t = i / R;
    let v = 0;
    for (const p of parts) if (p.f < 17000) v += p.a * Math.exp(-t / p.d * 5) * Math.sin(6.2832 * p.f * t + p.p) * (1 + 0.3 * Math.sin(6.2832 * p.b * t));
    y[i] = v * Math.min(1, t * 3500);
  }
  const click = biquad(map(buf(0.05), (_, t) => noise() * Math.exp(-t * 160)), 'hp', 2400, 0.7);
  add(y, click, 0, 3.2);
  add(y, map(buf(0.12), (_, t) => Math.sin(6.2832 * (190 - 500 * t) * t) * Math.exp(-t * 34)), 0, body * 5);
  return y;
}
const thump = (f, len, k = 1) => { const y = map(buf(len), (_, t) => Math.sin(6.2832 * (f * t + f * 0.9 * (1 - Math.exp(-t * 28)) / 28)) * Math.exp(-t / len * 7)); add(y, biquad(map(buf(len), (_, t) => noise() * Math.exp(-t * 55)), 'lp', 900, 0.7), 0, 1.6 * k); return y; };
function whoosh(len, lo, hi, q, soft = 1) {
  const e = t => { const u = t / len; return Math.pow(Math.sin(Math.PI * Math.min(1, Math.pow(u, 0.8))), 2.2); };
  const x = map(buf(len), () => noise());
  const y = biquad(biquad(x, 'bp', t => lo + (hi - lo) * Math.pow(Math.sin(Math.PI * Math.min(1, t / len)), 1.5), q), 'hp', 160, 0.7);
  return map(y, (v, t) => v * e(t) * soft);
}
/** Oklep na tleh: nekaj majhnih zvenckov. */
function clatter(len, n, lo = 1500, hi = 4200) { const y = buf(len + 0.4); for (let i = 0; i < n; i++) { const t = Math.pow(rnd(), 1.6) * len; add(y, clang(range(lo, hi), range(0.06, 0.22), 0.8, 0.1), t, range(0.1, 0.5) * (1 - 0.6 * t / len)); } return y; }

// ---- glasovi
const jar = process.argv[2];
if (!jar) throw new Error('Manjka pot do izvirnega JAR-a');
const tmp = mkdtempSync(join(tmpdir(), 'rwboj-'));
execFileSync(process.platform === 'win32' ? 'C:/Windows/System32/tar.exe' : 'bsdtar', ['-xf', jar, '-C', tmp, 'assets/customnpcs/sounds/human/male']);
const voices = {};
const walk = d => readdirSync(d).flatMap(f => { const p = join(d, f); return statSync(p).isDirectory() ? walk(p) : [p]; });
for (const f of walk(tmp)) {
  const kind = /(attack|hurt|death|for|justice|we|yes)/.exec(f.split(/[\\/]/).pop())?.[1];
  if (!kind) continue;
  const o = spawnSync('ffmpeg', ['-v', 'error', '-i', f, '-ac', '1', '-ar', String(R), '-f', 'f32le', '-'], { maxBuffer: 1 << 28 });
  const a = new Float32Array(o.stdout.buffer.slice(o.stdout.byteOffset, o.stdout.byteOffset + (o.stdout.length & ~3)));
  // brez tisine spredaj, enaka glasnost
  let s = 0; const m = peak(a); while (s < a.length && Math.abs(a[s]) < m * 0.04) s++;
  (voices[kind] ||= []).push(norm(a.slice(s), 0.8));
}
rmSync(tmp, { recursive: true });
console.log('glasovi', Object.fromEntries(Object.entries(voices).map(([k, v]) => [k, v.length])));

// ---- rog: naravni toni, ustnice, ki jih zrak razpre (svetlost sledi glasnosti)
function blow(notes, tune = 1, players = 3, rasp = 1) {
  const total = notes.reduce((s, n) => s + n[1], 0) + 0.3, y = buf(total);
  for (let p = 0; p < players; p++) {
    const det = range(0.994, 1.006), late = p * range(0.01, 0.05);
    let at = late, prev = notes[0][0] * 0.94, ph = 0;
    for (const [f, len, vol = 1, slide = 0] of notes) {
      if (f > 0) {
        const N = Math.round(len * R), o = Math.round(at * R);
        for (let i = 0; i < N && o + i < y.length; i++) {
          const t = i / R, on = 1 - Math.exp(-t * 16), off = Math.min(1, (len - t) / 0.12), e = on * off * vol;
          const hz = (f + (prev - f) * Math.exp(-t * 22) + slide * f * t / len) * tune * det * (1 + 0.006 * Math.sin(6.2832 * 5.2 * t + p) * Math.min(1, t * 2));
          ph += hz / R;
          let v = 0;
          const cut = 5 + 15 * e * rasp;
          for (let h = 1; h <= 22; h++) v += Math.sin(6.2832 * ph * h) / Math.pow(h, 0.75) * Math.exp(-Math.pow(h / cut, 2)) * (h === 2 || h === 3 ? 1.35 : 1);
          y[o + i] += Math.tanh(v * (0.55 + 0.8 * e)) * e / players + noise() * 0.012 * e;
        }
        prev = f;
      }
      at += len;
    }
  }
  return biquad(biquad(y, 'hp', 90, 0.7), 'lp', 5200, 0.6);
}

// ---- zapis
const json = {}, tasks = [];
function save(event, sounds, o = {}) {
  json[event] = { category: 'hostile', sounds: [] };
  sounds.forEach((x, i) => {
    const name = event.replace('.', '/') + (i + 1), file = join(dest, 'sounds', name + '.ogg');
    mkdirSync(dirname(file), { recursive: true });
    const y = norm(x, o.level ?? 0.9);
    if (!o.loop) { const n = Math.min(y.length, Math.round(0.01 * R)); for (let k = 0; k < n; k++) y[y.length - 1 - k] *= k / n; }
    const r = spawnSync('ffmpeg', ['-v', 'error', '-y', '-f', 'f32le', '-ar', String(R), '-ac', '1', '-i', '-', '-map_metadata', '-1', '-fflags', '+bitexact', '-c:a', 'libvorbis', '-q:a', String(o.q ?? 4), file], { input: Buffer.from(y.buffer) });
    if (r.status) throw new Error(String(r.stderr));
    json[event].sounds.push({ name: 'rwbattle:' + name, ...(o.stream ? { stream: true } : {}), ...(o.far ? { attenuation_distance: o.far } : {}) });
    tasks.push(statSync(file).size);
  });
}
const many = (n, f) => Array.from({ length: n }, (_, i) => f(i));

save('swing', many(5, i => whoosh(range(0.2, 0.28), 380 + i * 50, 2300 + i * 260, 1.1)), { level: 0.7 });
save('swing_heavy', many(4, i => { const y = whoosh(range(0.36, 0.46), 180 + i * 20, 1050 + i * 120, 0.9); return add(y, whoosh(0.4, 90, 260, 1), 0, 1.4); }), { level: 0.8 });
save('clang', many(8, i => space(drive(clang([820, 1040, 1310, 930, 1520, 1180, 760, 1690][i], range(0.45, 0.95), 1.15), 0.5), 0.25, 0.8, 0.5)));
save('shield', many(5, i => { const y = thump([150, 118, 176, 132, 104][i], 0.24, 1.5); add(y, clang(range(520, 760), 0.16, 0.6, 0.6), 0.002, 0.16); add(y, biquad(map(buf(0.1), (_, t) => noise() * Math.exp(-t * 60)), 'bp', 1300, 0.8), 0, 1.6); return space(y, 0.18, 0.7, 0.35); }));
save('hit', many(6, i => { const y = thump(range(78, 112), 0.2, 2.2); add(y, biquad(map(buf(0.13), (_, t) => noise() * Math.exp(-t * 32) * (0.6 + 0.4 * Math.sin(t * 420))), 'bp', range(520, 900), 0.8), 0.006, 1.7); if (i % 2) add(y, clang(range(1300, 2100), 0.12, 0.7, 0.1), 0.004, 0.1); return y; }));
save('hit_hard', many(4, i => { const y = buf(0.6); add(y, thump(range(58, 74), 0.34, 2.4), 0, 1.3); add(y, clang(range(560, 840), 0.3, 0.8, 0.8), 0.003, 0.2); add(y, clatter(0.18, 4), 0.05, 0.4); return space(y, 0.2, 0.8, 0.5); }));
save('fall', many(5, () => { const y = buf(1.1); add(y, thump(range(52, 68), 0.4, 1.7), 0, 1.2); add(y, thump(range(66, 90), 0.25, 1.4), range(0.1, 0.18), 0.6); add(y, clatter(0.5, 11, 900, 3400), 0.03, 0.75); return y; }));
save('drop', many(4, i => { const y = buf(0.8); const f = range(900, 1900); [0, 0.13, 0.22, 0.28].forEach((t, k) => add(y, clang(f * range(0.97, 1.03), 0.3 / (k + 1), 1, 0.2), t + range(-0.01, 0.01), 0.7 / (k * 1.3 + 1))); return y; }), { level: 0.6 });
save('volley', many(3, () => { const y = buf(1.9); for (let i = 0; i < 26; i++) { const t = Math.pow(rnd(), 1.4) * 0.45, f = range(95, 190); add(y, map(buf(0.16), (_, s) => Math.sin(6.2832 * f * s * (1 + 0.3 * Math.exp(-s * 60))) * Math.exp(-s * 36) + noise() * Math.exp(-s * 210) * 0.9), t, range(0.2, 0.5)); add(y, whoosh(range(0.5, 1.0), 1500, range(2600, 4200), 1.6), t + 0.05, range(0.08, 0.2)); } return space(y, 0.2, 1.1, 0.6); }));
const throat = (v, rate) => { const y = add(new Float32Array(Math.ceil(v.length / rate)), v, 0, 1, rate); return drive(biquad(y, 'hp', 140, 0.7), 1.8); };
save('cry', many(8, i => space(throat(voices.attack[i % voices.attack.length], [0.86, 0.94, 1.04, 0.8, 0.9, 1.1, 0.76, 1.0][i]), 0.22, 1.2, 0.8)));
save('pain', many(6, i => throat(voices.hurt[i % voices.hurt.length], [0.86, 0.95, 1.05, 0.8, 0.9, 1.1][i])), { level: 0.75 });
save('death', many(6, i => space(throat(voices.death[i % voices.death.length], [0.84, 0.93, 1.03, 0.79, 0.9, 1.08][i]), 0.16, 1.1, 0.7)), { level: 0.85 });
/** Mnozica: isti glasovi na mnogih mestih, drugace visoki, daljni temnejsi. */
function crowd(len, n, kinds, env, loop) {
  const y = buf(len), pool = kinds.flatMap(k => voices[k]);
  for (let i = 0; i < n; i++) {
    let v = throat(pick(pool), range(0.68, 1.16));
    const far = rnd();
    v = biquad(v, 'lp', 5200 - 3900 * far, 0.7);
    const at = loop ? rnd() * len : env(rnd()) * len, g = range(0.35, 0.9) * (1 - 0.6 * far);
    if (loop) loopAdd(y, v, at, g); else add(y, v, at, g);
  }
  return y;
}
save('warcry', many(3, i => { // stotine grl, val se dvigne in izzveni
  const len = 3.6, y = crowd(len, 190, ['attack', 'justice', 'for', 'yes'], u => 0.02 + 0.62 * Math.pow(u, 0.8) * (0.8 + 0.1 * i), false);
  const roar = biquad(map(buf(len), () => noise()), 'bp', t => 520 + 260 * Math.sin(Math.min(1, t / 1.3) * 1.6), 0.8);
  add(y, map(roar, (v, t) => v * Math.min(1, t / 0.5) * Math.max(0, 1 - t / 3.4)), 0, 2.2);
  return space(drive(norm(y, 1.4), 1), 0.4, 1.5, 2.0);
}), { far: 48 });
save('cheer', many(2, () => space(drive(norm(crowd(4.2, 170, ['yes', 'attack', 'justice'], u => { const k = Math.floor(rnd() * 4); return 0.02 + k * 0.2 + u * 0.1; }, false), 1.4), 1), 0.4, 1.5, 1.8)), { far: 48 });
// trusc od blizu in od dalec: brez konca, brez siva
function din(len, far) {
  const y = buf(len);
  for (let i = 0; i < (far ? 150 : 74); i++) { const c = clang(range(700, 1900), range(0.2, 0.7), 1, 0.4); loopAdd(y, far ? biquad(c, 'lp', range(900, 2600), 0.7) : biquad(c, 'lp', range(2500, 9000), 0.7), rnd() * len, range(0.05, 0.3)); }
  for (let i = 0; i < (far ? 90 : 60); i++) loopAdd(y, thump(range(60, 150), 0.25, 1.6), rnd() * len, range(0.12, 0.5));
  const v = crowd(len, far ? 170 : 70, ['attack', 'hurt', 'death', 'attack'], null, true);
  for (let i = 0; i < y.length; i++) y[i] += v[i] * (far ? 0.55 : 0.34);
  if (far) { const w = biquad(map(buf(len), () => noise()), 'lp', 240, 0.7); for (let i = 0; i < y.length; i++) y[i] += w[i] * 0.5 * Math.sin(Math.PI * i / y.length) ** 0.5; }
  const z = space(y, far ? 0.75 : 0.35, far ? 1.7 : 1.2, far ? 2.4 : 1.2, far ? 0.6 : 0.4, true);
  return drive(norm(far ? biquad(z, 'lp', 2100, 0.6) : z, 1.7), 1);
}
save('din', [din(14, false)], { loop: true, q: 4 });
save('din_far', [din(16, true)], { loop: true, q: 3 });
// tek oborozene mnozice: stopala in zveket
{ const len = 6, y = buf(len); for (let i = 0; i < 420; i++) loopAdd(y, thump(range(48, 95), 0.12, 1.4), rnd() * len, range(0.08, 0.3)); for (let i = 0; i < 260; i++) loopAdd(y, clang(range(1900, 5200), range(0.04, 0.12), 0.8, 0.05), rnd() * len, range(0.01, 0.06)); save('rush', [drive(norm(space(y, 0.3, 1, 0.8, 0.5, true), 1.4), 1)], { loop: true }); }
// rogovi: D, A, D' (naravna vrsta)
const D = 146.8, A = 220, D2 = 293.7, F2 = 370, G = 196;
const hall = x => space(drive(norm(x, 1.2), 1), 0.55, 1.9, 3.0, 0.45);
save('horn_charge', [hall(blow([[D, 0.55], [D, 0.16, 0.8], [A, 0.5], [A, 0.16, 0.8], [D2, 1.5, 1.05, 0.004]], 1, 4, 1.15)), hall(blow([[A, 0.28], [A, 0.14, 0.8], [A, 0.14, 0.8], [D2, 0.34], [A, 0.3], [D2, 1.6, 1.05]], 0.94, 4, 1.15))], { far: 64 });
save('horn_long', [hall(blow([[D, 2.6, 1, -0.01]], 0.75, 3, 1)), hall(blow([[D, 0.7, 0.9], [A, 2.2, 1, -0.012]], 0.75, 3, 1))], { far: 64 });
save('horn_retreat', [hall(blow([[A, 0.5], [G, 0.5], [D, 0.6], [0, 0.12], [A, 0.5], [G, 0.5], [D, 1.7, 0.95, -0.03]], 0.94, 3, 0.85))], { far: 64 });
save('horn_victory', [hall(blow([[D, 0.24], [D, 0.12, 0.8], [D, 0.12, 0.8], [A, 0.36], [D2, 0.36], [F2, 0.4], [D2, 0.24], [F2, 2.1, 1.05]], 1, 5, 1.1))], { far: 64 });
writeFileSync(join(dest, 'sounds.json'), JSON.stringify(json, null, 1) + '\n');
console.log(`${tasks.length} datotek, ${(tasks.reduce((a, b) => a + b, 0) / 1024).toFixed(0)} KB`);
