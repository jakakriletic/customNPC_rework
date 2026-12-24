// M19: zvok k posnetku QA konzole. Konzola zapise, kateri zvoki so v igri zares igrali (ime.zvok); tu se zmesajo
// enako kot v igri: glasnost, visina, oddaljenost, smer, zanke. Rezultat: <ime>-zvok.mp4 in <ime>.wav.
// Uporaba: node tools/zvok/zmesaj.mjs <mapa qa/video> <ime> [mapa z assets moda ...]   (rabi ffmpeg na PATH)
import { spawnSync } from 'node:child_process';
import { readFileSync, writeFileSync, existsSync } from 'node:fs';
import { join } from 'node:path';

const [dir, name, ...roots] = process.argv.slice(2), R = 44100;
const index = JSON.parse(readFileSync(join(process.env.USERPROFILE, '.gradle/caches/minecraft/assets/indexes/1.12.json'), 'utf8')).objects;
const cache = new Map();
function pcm(loc) {
  if (cache.has(loc)) return cache.get(loc);
  const [dom, path] = loc.replace(/\|/g, ' ').split(':');
  let file = roots.map(r => join(r, 'assets', dom, path)).find(existsSync);
  if (!file) { const o = index[`${dom}/${path}`]; if (o) file = join(process.env.USERPROFILE, '.gradle/caches/minecraft/assets/objects', o.hash.slice(0, 2), o.hash); }
  let out = null;
  if (file && existsSync(file)) {
    const o = spawnSync('ffmpeg', ['-v', 'error', '-i', file, '-ac', '1', '-ar', String(R), '-f', 'f32le', '-'], { maxBuffer: 1 << 29 });
    out = new Float32Array(o.stdout.buffer.slice(o.stdout.byteOffset, o.stdout.byteOffset + (o.stdout.length & ~3)));
  }
  cache.set(loc, out);
  return out;
}
const ticks = [], sounds = new Map();
let cur = null;
for (const l of readFileSync(join(dir, name + '.zvok'), 'utf8').split('\n')) {
  const a = l.split(' ');
  if (a[0] === 'T') { cur = { t: a[1] / 1e9, x: +a[2], y: +a[3], z: +a[4], yaw: a[5] * Math.PI / 180 }; ticks.push(cur); }
  else if (a[0] === 'S') {
    let s = sounds.get(a[1]);
    if (!s) sounds.set(a[1], s = { loc: a[2], pitch: +a[4], loop: a[9] === '1', at: [] });
    const vol = Math.min(1, +a[3]), dx = a[6] - cur.x, dy = a[7] - cur.y, dz = a[8] - cur.z, d = Math.hypot(dx, dy, dz), far = +a[5];
    const g = far ? vol * Math.max(0, 1 - d / (far * Math.max(1, +a[3]))) : vol;
    // desno od pogleda je (-cos yaw, -sin yaw)
    const pan = d < 0.01 ? 0 : (-dx * Math.cos(cur.yaw) - dz * Math.sin(cur.yaw)) / d;
    s.at.push([cur.t, g, pan]);
  }
}
const total = ticks[ticks.length - 1].t + 1, L = new Float32Array(Math.ceil(total * R)), RR = new Float32Array(L.length);
let used = 0, missing = new Set(), most = 0;
for (const s of sounds.values()) {
  const p = pcm(s.loc);
  if (!p || !p.length) { missing.add(s.loc); continue; }
  used++;
  const start = Math.round(s.at[0][0] * R), end = s.loop ? Math.round((s.at[s.at.length - 1][0] + 0.05) * R) : start + Math.floor(p.length / s.pitch);
  let k = 0;
  for (let i = start; i < end && i < L.length; i++) {
    const t = i / R;
    while (k + 1 < s.at.length && s.at[k + 1][0] <= t) k++;
    const a = s.at[k], b = s.at[Math.min(k + 1, s.at.length - 1)], f = b[0] > a[0] ? Math.min(1, (t - a[0]) / (b[0] - a[0])) : 0;
    const g = a[1] + (b[1] - a[1]) * f, pan = a[2] + (b[2] - a[2]) * f, q = (i - start) * s.pitch, n = Math.floor(q);
    const v = (p[n % p.length] + (p[(n + 1) % p.length] - p[n % p.length]) * (q - n)) * g;
    L[i] += v * Math.sqrt((1 - pan * 0.8) / 2) * 1.2; RR[i] += v * Math.sqrt((1 + pan * 0.8) / 2) * 1.2;
  }
}
for (let i = 0; i < L.length; i++) most = Math.max(most, Math.abs(L[i]), Math.abs(RR[i]));
const both = new Float32Array(L.length * 2), g = 0.8;
for (let i = 0; i < L.length; i++) { both[2 * i] = Math.tanh(L[i] * g); both[2 * i + 1] = Math.tanh(RR[i] * g); }
const wav = join(dir, name + '.wav');
spawnSync('ffmpeg', ['-v', 'error', '-y', '-f', 'f32le', '-ar', String(R), '-ac', '2', '-i', '-', wav], { input: Buffer.from(both.buffer) });
const r = spawnSync('ffmpeg', ['-v', 'error', '-y', '-i', join(dir, name + '.mp4'), '-i', wav, '-map', '0:v', '-map', '1:a', '-c:v', 'copy', '-c:a', 'aac', '-b:a', '160k', '-shortest', join(dir, name + '-zvok.mp4')]);
const names = {};
for (const s of sounds.values()) { const n = s.loc.replace(/\d*\.ogg$/, '').replace('sounds/', ''); names[n] = (names[n] || 0) + 1; }
console.log(`${used} zvokov, vrh ${most.toFixed(2)}, ${total.toFixed(1)} s, manjka: ${[...missing].join(', ') || 'nic'} ${String(r.stderr)}`);
console.log(Object.entries(names).sort((a, b) => b[1] - a[1]).map(e => e.join(' ')).join('; '));
