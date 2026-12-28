// node teksture.mjs [predogled.png] : slicice in talni krogi urokov (M41) -> assets/rwstaffs/textures/fx. Vse je narisano po pikslih, brez tujih slik.
// Alfa talnih krogov ni samo prosojnost: 255 se izrise prvi, 140 zadnji, zato se krog med zacetkom pise in ob koncu odpise.
import { mkdirSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { png } from '../orozje/lib.mjs';
const A = join(dirname(fileURLToPath(import.meta.url)), '../../dev/src/patch/resources/assets/rwstaffs'), OUT = A + '/textures/fx';
mkdirSync(OUT, { recursive: true });
let seed = 11; const rnd = () => { seed = seed + 0x6D2B79F5 | 0; let t = Math.imul(seed ^ seed >>> 15, 1 | seed); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; };
const hex = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)];
class Img {
  constructor(w, h = w) { this.w = w; this.h = h; this.p = new Uint8Array(w * h * 4); }
  set(x, y, c, a = 255) { x = Math.round(x); y = Math.round(y); if (x < 0 || y < 0 || x >= this.w || y >= this.h) return; const i = (y * this.w + x) * 4, r = typeof c === 'string' ? hex(c) : c; this.p.set([r[0], r[1], r[2], a], i); }
  get(x, y) { return x < 0 || y < 0 || x >= this.w || y >= this.h ? 0 : this.p[(y * this.w + x) * 4 + 3]; }
  line(x0, y0, x1, y1, c, a = 255) { const n = Math.ceil(Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0))) || 1; for (let i = 0; i <= n; i++) this.set(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n, c, a); }
  ring(cx, cy, r, c, a = 255, gap = null) { const n = Math.ceil(r * 8); for (let i = 0; i < n; i++) { const t = i / n * 2 * Math.PI; if (!gap || gap(t)) this.set(cx + Math.cos(t) * r, cy + Math.sin(t) * r, c, a); } }
  rows(x, y, art, pal) { art.forEach((l, j) => [...l].forEach((k, i) => { if (pal[k]) { const q = pal[k]; this.set(x + i, y + j, Array.isArray(q) ? q[0] : q, Array.isArray(q) ? q[1] : 255); } })); }
  each(f) { for (let y = 0; y < this.h; y++) for (let x = 0; x < this.w; x++) f(x, y, this.get(x, y)); }
  /** vrstni red pisanja: f(x, y) 0 najprej .. 1 nazadnje */
  order(f) { this.each((x, y, a) => { if (a) this.p[(y * this.w + x) * 4 + 3] = Math.round(255 - 115 * Math.max(0, Math.min(1, f(x, y)))); }); return this; }
  save(n) { writeFileSync(`${OUT}/${n}.png`, png(this.w, this.h, this.p)); all.push([n, this]); return this; }
}
const all = [];

// ---- lastne crke (kot mesecna pisava: lok, pokonci, pike), 6 x 9
const GLYPHS = [
  ['..##..', '.#..#.', '.#....', '.#....', '.###..', '.#..#.', '.#..#.', '.#....', '#.....'], ['#..#..', '#..#..', '#..##.', '#..#.#', '#..#.#', '.##..#', '.....#', '.....#', '...##.'],
  ['.#..#.', '......', '.####.', '#...#.', '#...#.', '#...#.', '.####.', '....#.', '....##'], ['..#...', '..#...', '.###..', '#.#.#.', '#.#.#.', '#.#.#.', '..#...', '..#...', '.#....'],
  ['###...', '...#..', '...#..', '.###..', '#..#..', '#..#..', '.##.#.', '......', '.#.#..'], ['.#....', '.#....', '.#.##.', '.##..#', '.#...#', '.#...#', '.#..#.', '......', '..##..'],
  ['....#.', '...#..', '..#...', '.####.', '#...#.', '#...#.', '.#..#.', '..##..', '......'], ['#...#.', '#...#.', '#...#.', '.####.', '....#.', '....#.', '#..#..', '.##...', '......'],
  ['..#...', '......', '.##...', '#..#..', '#..#.#', '#..#.#', '.##.#.', '....#.', '...#..'], ['.###..', '#...#.', '....#.', '...#..', '..#...', '.#....', '#...#.', '.###..', '......']];
const glyph = (im, k, cx, cy, ang, c, sc = 1) => GLYPHS[k % GLYPHS.length].forEach((l, j) => [...l].forEach((q, i) => { if (q === '#') { const x = (i - 2.5) * sc, y = (j - 4) * sc; im.set(cx + x * Math.cos(ang) - y * Math.sin(ang), cy + x * Math.sin(ang) + y * Math.cos(ang), c); } }));

// ---- list slicic 128 x 128, polja 16 x 16
const S = new Img(128), cell = i => [i % 8 * 16, Math.floor(i / 8) * 16];
const at = (i, f) => { const [x, y] = cell(i); f(x, y); };
at(0, (X, Y) => { for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) S.set(X + x, Y + y, '#ffffff'); });
at(1, (X, Y) => { for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const r = Math.hypot(x - 7.5, y - 7.5) / 8, a = r > 1 ? 0 : Math.round((1 - r) ** 1.6 * 6) / 6; if (a > 0) S.set(X + x, Y + y, '#ffffff', Math.round(a * 235)); } });
at(2, (X, Y) => { for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const r = Math.hypot(x - 7.5, y - 7.5) / 7.4 + (rnd() - 0.5) * 0.28, c = 200 + Math.floor(rnd() * 4) * 18; if (r < 1) S.set(X + x, Y + y, [c, c, c], r > 0.7 ? 90 : r > 0.4 ? 165 : 215); } });
const LEAF = { d: '#8c8c8c', m: '#c4c4c4', l: '#ffffff' };
at(3, (X, Y) => S.rows(X + 3, Y + 3, ['......dd', '...mmmld', '..mllmm.', '.mllmmd.', 'dmlmmd..', 'dlmmd...', 'ddd.....', 'd.......'], LEAF));
at(4, (X, Y) => S.rows(X + 4, Y + 4, ['..dd..', '.dlmd.', 'dllmmd', '.dmmd.', '..dd..', '...d..'], LEAF));
at(5, (X, Y) => S.rows(X + 2, Y + 2, ['.....l.....', '...l.l.l...', '....lll....', '.l...l...l.', '..l..l..l..', 'lllllwlllll', '..l..l..l..', '.l...l...l.', '....lll....', '...l.l.l...', '.....l.....'], { l: ['#dff2ff', 235], w: '#ffffff' }));
at(6, (X, Y) => S.rows(X + 5, Y + 5, ['..l..', '.l.l.', 'l.w.l', '.l.l.', '..l..'], { l: ['#dff2ff', 220], w: '#ffffff' }));
at(7, (X, Y) => S.rows(X + 3, Y + 3, ['....a....', '....a....', '....b....', '...bwb...', 'aabwwwbaa', '...bwb...', '....b....', '....a....', '....a....'], { a: ['#ffffff', 120], b: ['#ffffff', 210], w: '#ffffff' }));
const SOUL = { o: ['#5b1220', 150], s: ['#d8c8c4', 225], w: ['#fff6ee', 245], e: ['#1a0408', 255], r: ['#ff4a3c', 255] };
at(8, (X, Y) => S.rows(X + 2, Y + 1, ['...oooooo...', '..oswwwwso..', '.oswwwwwwso.', '.oswwwwwwso.', '.oeewwwweeo.', '.oerewwerеo.'.replace('е', 'e'), '.oeewwwweeo.', '.osswwwwsso.', '..oswеewso..'.replace('е', 'e'), '..osseesso..', '...osssso...', '...ossso....', '....osso....', '.....oo.....'], SOUL));
at(9, (X, Y) => S.rows(X + 2, Y + 1, ['...oooooo...', '..oswwwwso..', '.oswwwwwwso.', '.oswwwwwwso.', '.oeewwwweeo.', '.oerewwereo.', '.oeewwwweeo.', '.osswwwwsso.', '..osseesso..', '..oseeeeso..', '...oseeso...', '....ossso...', '....osso....', '.....oo.....'], SOUL));
at(10, (X, Y) => S.rows(X + 5, Y + 5, ['.aba.', 'abwba', 'bwwwb', 'abwba', '.aba.'], { a: ['#ffffff', 90], b: ['#ffffff', 190], w: '#ffffff' }));
at(11, (X, Y) => S.rows(X + 6, Y + 6, ['.ll.', 'lmml', '.mm.', '..d.'], LEAF));
at(12, (X, Y) => { S.ring(X + 7.5, Y + 7.5, 7, '#ffffff', 230); S.ring(X + 7.5, Y + 7.5, 6, '#ffffff', 110); });
at(13, (X, Y) => S.rows(X + 4, Y + 2, ['...bb...', '..bllb..', '.bllmmb.', 'bllwmmmb', 'bllwmmmb', 'bllwmmmb', 'bmmmmddb', '.bmmddb.', '..bmdb..', '...bb...'], { b: '#6a6a6a', l: '#ffffff', w: '#ffffff', m: '#cfcfcf', d: '#9a9a9a' }));
at(14, (X, Y) => { for (let x = 0; x < 16; x++) for (let y = 0; y < 16; y++) S.set(X + x, Y + y, '#ffffff', Math.round((15 - y) / 15 * 5) * 51); });
at(15, (X, Y) => { for (let x = 0; x < 16; x++) { const h = 0.45 + 0.55 * rnd(); for (let y = 0; y < 16; y++) { const v = (15 - y) / 15; S.set(X + x, Y + 15 - Math.round(v * 15), '#ffffff', v > h ? 0 : Math.round((1 - v / h) ** 0.8 * 7) * 30); } } });
for (let k = 0; k < 10; k++) at(16 + k, (X, Y) => glyph(S, k, X + 7.5, Y + 7.5, 0, '#ffffff', 1.35));
// zarek: jedro in rob po dolzini
at(26, (X, Y) => { for (let x = 0; x < 16; x++) for (let y = 0; y < 16; y++) { const d = Math.abs(y - 7.5) / 8; S.set(X + x, Y + y, '#ffffff', Math.round((1 - d) ** 1.3 * 5) * 48); } });
at(27, (X, Y) => { for (let i = 0; i < 26; i++) { const a = rnd() * 6.28, r = rnd() ** 0.6 * 6.5; S.set(X + 7.5 + Math.cos(a) * r, Y + 7.5 + Math.sin(a) * r, '#ffffff', 120 + Math.floor(rnd() * 3) * 60); } });
S.save('sheet');

// ---- mithril: krog z mesecevimi crkami, 128 px za 8 blokov
{
  const w = new Img(128), c = 63.5, hi = '#f4fbff', mid = '#bfe0ff', lo = '#86b4ea';
  w.ring(c, c, 62, mid); w.ring(c, c, 61, lo); w.ring(c, c, 47, mid); w.ring(c, c, 45, lo);
  const n = 26; for (let i = 0; i < n; i++) { const a = i / n * 2 * Math.PI; glyph(w, (i * 7 + (i >> 2)) % 10, c + Math.cos(a) * 54, c + Math.sin(a) * 54, a + Math.PI / 2, i % 13 === 0 ? hi : mid); }
  for (const s of [0, Math.PI / 4]) for (let i = 0; i < 4; i++) { const a = s + i * Math.PI / 2, b = a + Math.PI / 2; w.line(c + Math.cos(a) * 44, c + Math.sin(a) * 44, c + Math.cos(b) * 44, c + Math.sin(b) * 44, s ? lo : mid); }
  w.ring(c, c, 24, mid); w.ring(c, c, 22.6, lo, 255, t => Math.floor(t * 12 / Math.PI) % 2 === 0);
  for (let i = 0; i < 8; i++) { const a = i * Math.PI / 4 + Math.PI / 8; for (const [q, k] of [[27, hi], [28, mid], [29, lo]]) w.set(c + Math.cos(a) * q, c + Math.sin(a) * q, k); }
  // polmesec in sedem zvezd
  for (let y = -11; y <= 11; y++) for (let x = -11; x <= 11; x++) if (Math.hypot(x, y) < 10.5 && Math.hypot(x - 5, y - 1) > 9) w.set(c + x, c + y, Math.hypot(x, y) > 9 ? mid : hi);
  for (let i = 0; i < 7; i++) { const a = -1.25 + i * 0.42, x = c + 2 + Math.cos(a) * 12.5, y = c + Math.sin(a) * 13; w.set(x, y, hi); for (const [p, q] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) w.set(x + p, y + q, lo); }
  w.order((x, y) => { const a = (Math.atan2(y - c, x - c) + Math.PI * 2.5) % (Math.PI * 2) / (Math.PI * 2), r = Math.hypot(x - c, y - c); return r > 44.5 ? a * 0.62 : r > 25 ? 0.4 + a * 0.4 : 0.75 + 0.25 * r / 25; }).save('ward');
}
// ---- zlato: soncni krog
{
  const w = new Img(96), c = 47.5;
  w.ring(c, c, 30, '#ffd45e'); w.ring(c, c, 29, '#f7a51e'); w.ring(c, c, 26, '#ffeaa0');
  for (let i = 0; i < 16; i++) { const a = i * Math.PI / 8, big = i % 2 === 0, l = big ? 45 : 38, h = big ? 0.085 : 0.06; for (const s of [-1, 1]) w.line(c + Math.cos(a + s * h) * 31, c + Math.sin(a + s * h) * 31, c + Math.cos(a) * l, c + Math.sin(a) * l, big ? '#ffd45e' : '#f7a51e'); if (big) w.line(c + Math.cos(a) * 32, c + Math.sin(a) * 32, c + Math.cos(a) * 41, c + Math.sin(a) * 41, '#fff3c4'); }
  for (let i = 0; i < 8; i++) { const a = i * Math.PI / 4 + Math.PI / 8; w.ring(c + Math.cos(a) * 19, c + Math.sin(a) * 19, 3, '#f7a51e'); w.set(c + Math.cos(a) * 19, c + Math.sin(a) * 19, '#fff3c4'); }
  w.ring(c, c, 11, '#ffd45e'); w.ring(c, c, 9, '#f7a51e', 255, t => Math.floor(t * 8 / Math.PI) % 2 === 0);
  w.order((x, y) => Math.hypot(x - c, y - c) / 46).save('sun');
}
// ---- led: praprot mraza
{
  const w = new Img(112), c = 55.5, put = (x, y, k) => w.set(x, y, k);
  for (let y = 0; y < 112; y++) for (let x = 0; x < 112; x++) { const a = Math.atan2(y - c, x - c), r = Math.hypot(x - c, y - c), edge = 41 + 7 * Math.cos(a * 6) + 4 * Math.sin(a * 11 + 1) + rnd() * 5; if (r < edge && rnd() < 0.92 - 0.55 * r / edge) put(x, y, rnd() < 0.5 ? '#bfe3fa' : rnd() < 0.5 ? '#a6d4f4' : '#d9f1ff'); }
  const arm = (x, y, a, l, d) => { for (let i = 0; i < l; i++) { x += Math.cos(a); y += Math.sin(a); put(x, y, d === 0 ? '#ffffff' : '#eefaff'); if (d === 0) put(x + 0.6, y + 0.6, '#eefaff'); if (d < 2 && i > 5 && i % (d ? 4 : 6) === 0) for (const s of [-1, 1]) arm(x, y, a + s * 1.02, (l - i) * (d ? 0.4 : 0.42), d + 1); } };
  for (let i = 0; i < 6; i++) arm(c, c, i * Math.PI / 3 + 0.2, 50, 0);
  w.order((x, y) => Math.hypot(x - c, y - c) / 54 + (rnd() - 0.5) * 0.12).save('frost');
}
// ---- demonsko: razpoke
{
  const w = new Img(64), c = 31.5;
  const crack = (x, y, a, l, t) => { for (let i = 0; i < l; i++) { a += (rnd() - 0.5) * 0.9; x += Math.cos(a); y += Math.sin(a); const hot = i / l; w.set(x, y, hot < 0.35 ? '#ffd08a' : hot < 0.7 ? '#ff5a2a' : '#b3161a'); for (const [p, q] of [[1, 0], [0, 1], [-1, 0], [0, -1]]) if (!w.get(Math.round(x + p), Math.round(y + q))) w.set(x + p, y + q, t && hot < 0.5 ? '#7a0d14' : '#24060c'); if (t && rnd() < 0.13) crack(x, y, a + (rnd() < 0.5 ? 1 : -1), l * 0.45, 0); } };
  for (let i = 0; i < 7; i++) crack(c, c, i * 0.9 + rnd() * 0.4, 22 + rnd() * 8, 1);
  w.order((x, y) => Math.hypot(x - c, y - c) / 31).save('crack');
}
// ---- smaragd: sestokraka zvezda
{
  const w = new Img(64), c = 31.5, k = ['#eaffd8', '#4fe08a', '#17a854'];
  w.ring(c, c, 30, k[1]); w.ring(c, c, 28.6, k[2], 255, t => Math.floor(t * 18 / Math.PI) % 3 > 0); w.ring(c, c, 14, k[1]);
  for (const s of [0, Math.PI / 3]) for (let i = 0; i < 3; i++) { const a = s + i * 2 * Math.PI / 3 - Math.PI / 2, b = a + 2 * Math.PI / 3; w.line(c + Math.cos(a) * 28, c + Math.sin(a) * 28, c + Math.cos(b) * 28, c + Math.sin(b) * 28, s ? k[1] : k[0]); }
  for (let i = 0; i < 6; i++) { const a = i * Math.PI / 3; w.ring(c + Math.cos(a) * 21, c + Math.sin(a) * 21, 1.6, '#f0b8ff'); }
  for (let y = -5; y <= 5; y++) for (let x = -4; x <= 4; x++) if (Math.abs(x) * 1.3 + Math.abs(y) < 6) w.set(c + x, c + y, Math.abs(x) * 1.3 + Math.abs(y) > 4.6 ? k[2] : x < 0 ? k[0] : k[1]);
  w.order((x, y) => (Math.atan2(y - c, x - c) + Math.PI) / (2 * Math.PI)).save('mirror');
}
// ---- bron: ozganina strele
{
  const w = new Img(48), c = 23.5;
  for (let y = 0; y < 48; y++) for (let x = 0; x < 48; x++) { const r = Math.hypot(x - c, y - c) / 13 + (rnd() - 0.5) * 0.6; if (r < 1) w.set(x, y, r < 0.5 ? '#17130f' : '#2c241c'); }
  const vein = (x, y, a, l) => { for (let i = 0; i < l; i++) { if (i % 3 === 0) a += (rnd() - 0.5) * 1.6; x += Math.cos(a); y += Math.sin(a); w.set(x, y, i < l * 0.5 ? '#e9ffff' : '#6fe8e2'); if (rnd() < 0.12 && l > 8) vein(x, y, a + 0.9, l * 0.4); } };
  for (let i = 0; i < 7; i++) vein(c, c, i * 0.9 + rnd() * 0.5, 13 + rnd() * 8);
  w.order((x, y) => Math.hypot(x - c, y - c) / 23).save('scorch');
}
// ---- les: venec trnja
{
  const w = new Img(64), c = 31.5;
  for (let i = 0; i < 520; i++) { const t = i / 520 * 2 * Math.PI, r = 25 + 2.6 * Math.sin(t * 9), q = 25 - 2.6 * Math.sin(t * 9); w.set(c + Math.cos(t) * q, c + Math.sin(t) * q, '#3f7a28'); w.set(c + Math.cos(t) * r, c + Math.sin(t) * r, Math.sin(t * 9) > 0 ? '#86d94a' : '#5fb236'); }
  for (let i = 0; i < 18; i++) { const t = (i + 0.5) / 18 * 2 * Math.PI, s = i % 2 ? 1 : -1; for (let k = 0; k < 4; k++) w.set(c + Math.cos(t + 0.02 * k) * (25 + s * (3 + k)), c + Math.sin(t + 0.02 * k) * (25 + s * (3 + k)), k > 2 ? '#d6ff9a' : '#86d94a'); }
  w.order((x, y) => (Math.atan2(y - c, x - c) + Math.PI) / (2 * Math.PI)).save('briar');
}
// ---- M44: krog in znak za visje uroke, bela; barvo dobita v igri
{
  const w = new Img(96), c = 47.5, hi = '#ffffff', mid = '#dcdcdc', lo = '#a8a8a8';
  w.ring(c, c, 46, mid); w.ring(c, c, 45, lo); w.ring(c, c, 34, mid);
  for (let i = 0; i < 18; i++) { const a = i / 18 * 2 * Math.PI; glyph(w, (i * 3 + (i >> 1)) % 10, c + Math.cos(a) * 39.5, c + Math.sin(a) * 39.5, a + Math.PI / 2, i % 6 === 0 ? hi : mid); }
  for (let i = 0; i < 3; i++) { const a = i * 2 * Math.PI / 3 - Math.PI / 2, b = a + 2 * Math.PI / 3; w.line(c + Math.cos(a) * 33, c + Math.sin(a) * 33, c + Math.cos(b) * 33, c + Math.sin(b) * 33, hi); w.ring(c + Math.cos(a) * 33, c + Math.sin(a) * 33, 3.4, hi); }
  w.ring(c, c, 16, mid); w.ring(c, c, 14, lo, 255, t => Math.floor(t * 9 / Math.PI) % 2 === 0);
  for (let i = 0; i < 6; i++) { const a = i * Math.PI / 3; w.line(c + Math.cos(a) * 16, c + Math.sin(a) * 16, c + Math.cos(a) * 21, c + Math.sin(a) * 21, mid); }
  w.order((x, y) => (Math.atan2(y - c, x - c) + Math.PI * 2.5) % (Math.PI * 2) / (Math.PI * 2)).save('circle');
}
{
  const w = new Img(160), c = 79.5, hi = '#ffffff', mid = '#dcdcdc', lo = '#a0a0a0';
  for (const [r, k] of [[78, mid], [77, lo], [64, mid], [63, lo], [40, mid], [28, mid], [27, lo]]) w.ring(c, c, r, k);
  for (let i = 0; i < 34; i++) { const a = i / 34 * 2 * Math.PI; glyph(w, (i * 7 + (i >> 2)) % 10, c + Math.cos(a) * 70.5, c + Math.sin(a) * 70.5, a + Math.PI / 2, i % 17 === 0 ? hi : mid); }
  for (let i = 0; i < 7; i++) { const a = i * 2 * Math.PI / 7 - Math.PI / 2, b = a + 6 * Math.PI / 7; w.line(c + Math.cos(a) * 62, c + Math.sin(a) * 62, c + Math.cos(b) * 62, c + Math.sin(b) * 62, hi); w.ring(c + Math.cos(a) * 62, c + Math.sin(a) * 62, 4.6, hi); w.ring(c + Math.cos(a) * 62, c + Math.sin(a) * 62, 3.2, mid); glyph(w, i, c + Math.cos(a + 0.449) * 50, c + Math.sin(a + 0.449) * 50, a + 0.449 + Math.PI / 2, mid, 1.2); }
  for (let i = 0; i < 12; i++) { const a = i / 12 * 2 * Math.PI; glyph(w, (i * 3) % 10, c + Math.cos(a) * 34, c + Math.sin(a) * 34, a + Math.PI / 2, mid, 0.9); }
  for (let i = 0; i < 4; i++) for (const s of [0, Math.PI / 4]) { const a = s + i * Math.PI / 2, b = a + Math.PI / 2; w.line(c + Math.cos(a) * 26, c + Math.sin(a) * 26, c + Math.cos(b) * 26, c + Math.sin(b) * 26, s ? lo : mid); }
  w.ring(c, c, 9, hi); for (let i = 0; i < 8; i++) { const a = i * Math.PI / 4; w.line(c + Math.cos(a) * 3, c + Math.sin(a) * 3, c + Math.cos(a) * 8, c + Math.sin(a) * 8, hi); }
  w.order((x, y) => { const r = Math.hypot(x - c, y - c), a = (Math.atan2(y - c, x - c) + Math.PI * 2.5) % (Math.PI * 2) / (Math.PI * 2); return r > 62.5 ? a * 0.6 : r > 41 ? 0.3 + a * 0.4 : 0.7 + 0.3 * r / 41; }).save('sigil');
}
for (const [n] of all) if (n !== 'sheet') writeFileSync(`${OUT}/${n}.png.mcmeta`, '{"texture":{"blur":false,"clamp":true}}\n');
if (process.argv[2]) {
  const k = 4, W = 128 * k * 4, P = new Img(W, 128 * k * 2 + 0); P.p.fill(90);
  all.forEach(([n, im], i) => { const ox = i % 4 * 128 * k, oy = Math.floor(i / 4) * 128 * k, z = Math.floor(128 * k / im.w); for (let y = 0; y < im.h * z; y++) for (let x = 0; x < im.w * z; x++) { const s = (Math.floor(y / z) * im.w + Math.floor(x / z)) * 4, a = im.p[s + 3] / 255, d = ((oy + y) * W + ox + x) * 4; if (oy + y < P.h) for (let q = 0; q < 3; q++) P.p[d + q] = P.p[d + q] * (1 - a) + im.p[s + q] * a; } });
  for (let i = 3; i < P.p.length; i += 4) P.p[i] = 255;
  writeFileSync(process.argv[2], png(P.w, P.h, P.p));
}
