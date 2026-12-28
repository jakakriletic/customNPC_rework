// node ikone.mjs [predogled.png] : M44, slike carovnikovega zaslona -> assets/rwstaffs/textures/{gui,items}. 60 ikon urokov 16 x 16, deli zaslona, knjiga, Srce carovnika in napitek.
// Vsak lik je narisan v masko; svetli rob zgoraj levo, temni spodaj desno in crna obroba nastanejo sami, zato so vse ikone istega kova.
import { mkdirSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { png } from '../orozje/lib.mjs';
const A = join(dirname(fileURLToPath(import.meta.url)), '../../dev/src/patch/resources/assets/rwstaffs');
for (const d of ['textures/gui', 'textures/items', 'models/item']) mkdirSync(join(A, d), { recursive: true });
let seed = 5; const rnd = () => { seed = seed + 0x6D2B79F5 | 0; let t = Math.imul(seed ^ seed >>> 15, 1 | seed); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; };
const hex = h => typeof h === 'string' ? [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16)) : h, mix = (a, b, k) => { a = hex(a); b = hex(b); return a.map((v, i) => Math.round(v + (b[i] - v) * k)); };
class Pic {
  constructor(w, h = w) { this.w = w; this.h = h; this.p = new Uint8Array(w * h * 4); }
  set(x, y, c, a = 255) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return; const i = (y * this.w + x) * 4, r = hex(c); this.p.set([r[0], r[1], r[2], a], i); }
  get(x, y) { const i = (y * this.w + x) * 4; return x < 0 || y < 0 || x >= this.w || y >= this.h ? [0, 0, 0, 0] : [...this.p.slice(i, i + 4)]; }
  put(o, X, Y) { for (let y = 0; y < o.h; y++) for (let x = 0; x < o.w; x++) { const c = o.get(x, y); if (c[3]) this.set(X + x, Y + y, c, c[3]); } }
  save(n) { writeFileSync(join(A, 'textures', n + '.png'), png(this.w, this.h, this.p)); return this; }
}
/** Lik: maska, v katero rise f. */
class Mask {
  constructor(w, h = w) { this.w = w; this.h = h; this.m = new Uint8Array(w * h); }
  dot(x, y) { x = Math.round(x); y = Math.round(y); if (x >= 0 && y >= 0 && x < this.w && y < this.h) this.m[y * this.w + x] = 1; return this; }
  at(x, y) { return x >= 0 && y >= 0 && x < this.w && y < this.h && this.m[y * this.w + x]; }
  line(x0, y0, x1, y1, t = 1) { const n = Math.ceil(Math.hypot(x1 - x0, y1 - y0) * 2) || 1; for (let i = 0; i <= n; i++) { const x = x0 + (x1 - x0) * i / n, y = y0 + (y1 - y0) * i / n; if (t <= 1) this.dot(x, y); else this.disc(x, y, t / 2); } return this; }
  path(...q) { for (let i = 0; i + 3 < q.length; i += 2) this.line(q[i], q[i + 1], q[i + 2], q[i + 3]); return this; }
  disc(cx, cy, r, q = r) { for (let y = 0; y < this.h; y++) for (let x = 0; x < this.w; x++) if (((x - cx) / r) ** 2 + ((y - cy) / q) ** 2 <= 1) this.m[y * this.w + x] = 1; return this; }
  ring(cx, cy, r, q = r, from = 0, to = 6.284) { const n = 90; for (let i = 0; i <= n; i++) { const a = from + (to - from) * i / n; this.dot(cx + Math.cos(a) * r, cy + Math.sin(a) * q); } return this; }
  rect(x, y, w, h) { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) this.dot(x + i, y + j); return this; }
  poly(...q) { const n = q.length / 2; for (let y = 0; y < this.h; y++) for (let x = 0; x < this.w; x++) { let on = false; for (let i = 0, j = n - 1; i < n; j = i++) { const xi = q[i * 2], yi = q[i * 2 + 1], xj = q[j * 2], yj = q[j * 2 + 1]; if (yi > y !== yj > y && x < (xj - xi) * (y - yi) / (yj - yi) + xi) on = !on; } if (on) this.m[y * this.w + x] = 1; } return this; }
}
const paint = (im, c, f, o = {}) => {
  const m = new Mask(im.w, im.h); f(m);
  const ink = o.ink === undefined ? mix(c, '#08040e', 0.84) : o.ink, li = o.light || mix(c, '#ffffff', 0.45), da = o.dark || mix(c, '#10081c', 0.36);
  if (ink) for (let y = 0; y < im.h; y++) for (let x = 0; x < im.w; x++) if (!m.at(x, y) && (m.at(x - 1, y) || m.at(x + 1, y) || m.at(x, y - 1) || m.at(x, y + 1))) im.set(x, y, ink);
  for (let y = 0; y < im.h; y++) for (let x = 0; x < im.w; x++) if (m.at(x, y)) im.set(x, y, o.flat ? c : !m.at(x - 1, y) && !m.at(x, y - 1) ? li : !m.at(x + 1, y) && !m.at(x, y + 1) || !m.at(x, y + 1) ? da : c);
};
const I = '#c8ccd2', F = '#ffb52e', N = null;
// barva ozadja palice, potem sest risb
const ALL = [
  ['#2f5a26', [
    s => { for (const [x, y] of [[1, 9], [5, 12], [4, 6]]) { s('#a87840', m => m.line(x, y, x + 6, y - 6).line(x, y + 1, x + 3, y - 2)); s('#7fd04a', m => m.dot(x + 1, y - 3).dot(x, y - 3), { ink: N }); } },
    s => { s('#8a5a30', m => { for (let x = 0; x < 16; x++) m.disc(x, 9 + Math.sin(x * 0.62) * 3, 1.3); }); s('#d6ff9a', m => { for (const [x, y] of [[2, 6], [3, 5], [7, 12], [8, 13], [10, 4], [9, 5], [13, 11], [14, 12]]) m.dot(x, y); }, { ink: N }); },
    s => { s('#e6f6ff', m => m.disc(5, 4, 2.2, 3).disc(9, 3.4, 2, 3)); s('#f4b81f', m => m.disc(8, 9, 5, 3)); s('#2a1a10', m => m.line(6, 7, 6, 11).line(9, 6, 9, 12).line(12, 8, 12, 10), { flat: 1, ink: N }); s('#ff5a2a', m => m.dot(4, 8), { flat: 1, ink: N }); s('#f4f0e0', m => m.line(13, 9, 15, 9), { flat: 1 }); },
    s => { s('#f58cc4', m => { for (let i = 0; i < 6; i++) m.disc(7.5 + Math.cos(i * 1.047 + 0.5) * 4.2, 7.5 + Math.sin(i * 1.047 + 0.5) * 4.2, 2.6); }); s('#ffd3ea', m => { for (let i = 0; i < 6; i++) m.dot(7.5 + Math.cos(i * 1.047 + 0.5) * 4.6, 7.5 + Math.sin(i * 1.047 + 0.5) * 4.6); }, { flat: 1, ink: N }); s('#ffd54a', m => m.disc(7.5, 7.5, 2.2)); },
    s => { s('#8a6034', m => m.rect(5, 10, 6, 6)); s('#a87840', m => m.rect(3, 3, 10, 7)); s('#5a3a1c', m => m.line(5, 3, 5, 6).line(8, 3, 8, 6).line(11, 3, 11, 6).line(3, 7, 9, 7), { flat: 1, ink: N }); s('#7fd04a', m => m.line(5, 12, 10, 11).dot(11, 11), { flat: 1, ink: N }); },
    s => { s('#8a6034', m => m.rect(7, 9, 2, 6).line(5, 15, 11, 15)); s('#5fbf3a', m => m.disc(7.5, 5, 4.4).disc(4, 8, 2.8).disc(11.5, 8, 2.8)); s('#c8ff8a', m => m.dot(5, 3).dot(8, 6).dot(12, 7).dot(4, 8), { flat: 1, ink: N }); }]],
  ['#4a4058', [
    s => { s('#a99fb4', m => m.disc(11, 6, 3.8, 2.2)); s('#f4f0e8', m => m.dot(1, 12).dot(2, 10).dot(4, 9).dot(6, 9), { flat: 1, ink: N }); s('#8a7a98', m => m.line(0, 14, 15, 14), { flat: 1, ink: N }); s('#d8d0e0', m => m.line(1, 13, 3, 13), { flat: 1, ink: N }); },
    s => { s('#8e869a', m => m.poly(0, 15, 3, 5, 6, 15)); s('#b4aac0', m => m.poly(4, 15, 8, 1, 12, 15)); s('#8e869a', m => m.poly(10, 15, 13, 6, 16, 15)); },
    s => { s('#96745a', m => m.disc(7.5, 8, 6.2, 5.8)); s('#6fae4a', m => m.poly(3, 5, 5, 2, 10, 2, 12.5, 5), { ink: N }); s('#5a4030', m => m.path(5, 7, 7, 9, 6, 12).path(10, 7, 9, 10, 11, 11), { flat: 1, ink: N }); },
    s => { s('#9a94a4', m => m.rect(1, 6, 14, 9).rect(1, 3, 3, 3).rect(6, 3, 4, 3).rect(12, 3, 3, 3)); s('#5c5668', m => m.line(1, 9, 14, 9).line(1, 12, 14, 12).dot(5, 7).dot(5, 8).dot(10, 7).dot(10, 8).dot(3, 10).dot(3, 11).dot(8, 10).dot(8, 11).dot(12, 10).dot(12, 11).dot(5, 13).dot(5, 14).dot(10, 13).dot(10, 14), { flat: 1, ink: N }); },
    s => { s('#7a6a5a', m => m.rect(0, 5, 16, 10)); s('#6fae4a', m => m.rect(0, 4, 16, 2), { ink: N }); s('#ff7a1a', m => m.poly(5, 4, 11, 4, 9.6, 8, 11, 10, 8, 16, 7, 16, 8, 11, 5.6, 9), { light: '#ffe08a', dark: '#c8300a' }); },
    s => { s('#ff8a2a', m => m.line(3, 9, 5, 14).line(12, 9, 10, 14).line(7.5, 13, 7.5, 15), { flat: 1 }); s('#a99fb4', m => m.poly(1, 5, 15, 5, 12, 9, 8.4, 13.5, 4, 9)); s('#6fae4a', m => m.rect(1, 4, 14, 2)); s('#4a8a34', m => m.disc(10, 2, 2), { ink: '#10200c' }); }]],
  ['#1f5a5c', [
    s => { s('#eaffff', m => m.poly(10, 1, 5, 8, 8, 8, 5, 15, 12, 6, 8.6, 6, 12, 1), { dark: '#7ff5ea' }); s('#7ff5ea', m => m.dot(2, 4).dot(13, 11).dot(3, 11).dot(14, 5), { flat: 1, ink: N }); },
    s => { s('#7ff5ea', m => m.ring(7.5, 7.5, 6.6), { flat: 1 }); s('#c8fffa', m => m.ring(7.5, 7.5, 4.2), { flat: 1, ink: N }); s('#ffffff', m => m.line(7.5, 5, 7.5, 10).line(5, 7.5, 10, 7.5).dot(6, 6).dot(9, 6).dot(6, 9).dot(9, 9), { flat: 1 }); },
    s => s('#eaffff', m => m.path(7, 0, 9, 4, 6, 7).path(6, 7, 3, 10, 4, 15).path(6, 7, 9, 10, 8, 15).path(9, 10, 13, 12, 12, 15), { light: '#ffffff', dark: '#7ff5ea' }),
    s => { s('#c4823a', m => m.rect(7, 6, 2, 9).rect(5, 14, 6, 2).rect(6, 8, 4, 1).rect(6, 11, 4, 1)); s('#d8ffff', m => m.disc(7.5, 4, 2)); s('#7ff5ea', m => m.path(10, 3, 12, 2, 13, 4, 15, 3).path(5, 3, 3, 4, 2, 2, 0, 3), { flat: 1, ink: N }); },
    s => { s('#2f8a90', m => m.disc(4, 3.4, 1.2).line(4, 5, 3, 9).line(3, 9, 1, 13).line(3, 9, 6, 12), { flat: 1, ink: N }); s('#eaffff', m => m.disc(11, 3, 1.6).line(10, 5, 9, 9, 2).line(9, 9, 6, 12).line(6, 12, 5, 14).line(9, 9, 12, 11).line(12, 11, 12, 14).line(10, 6, 14, 7).line(10, 6, 7, 7), { dark: '#7ff5ea' }); },
    s => { s('#eaffff', m => m.poly(9, 8, 5, 12, 8, 12, 6, 16, 11, 11, 8.4, 11, 11, 8), { dark: '#7ff5ea' }); s('#6a7280', m => m.disc(4.5, 6, 3.2).disc(9, 4.6, 3.8).disc(12.4, 6.6, 2.6).rect(3, 6, 10, 3)); }]],
  ['#454a34', [
    s => { sword(s, 3, 12, 11, 4); s('#f2f6c0', m => m.ring(8, 8, 7, 7, 0.4, 2.3).dot(1, 12).dot(2, 14).dot(4, 14), { flat: 1, ink: N }); },
    s => { s('#d8403a', m => m.ring(7.5, 7, 5.4, 5.4, 3.0, 6.42).ring(7.5, 7, 4.4, 4.4, 3.0, 6.42).ring(7.5, 7, 3.6, 3.6, 3.0, 6.42).rect(2, 7, 3, 4).rect(10, 7, 3, 4)); s('#e2e8ec', m => m.rect(2, 11, 3, 3).rect(10, 11, 3, 3)); s('#8aaaf4', m => m.dot(7, 13).dot(8, 11).dot(6, 9).dot(8, 15), { flat: 1, ink: N }); },
    s => { for (const [x, y] of [[1, 7], [14, 7], [4, 3], [11, 3]]) s(I, m => m.line(7.5, 13, x, y)); sword(s, 7.5, 14, 7.5, 1); },
    s => { for (const [x, y] of [[4, 4], [11, 11]]) s(I, m => { for (let i = 0; i < 40; i++) { const a = i * 0.157, u = Math.cos(a) * 3.4, v = Math.sin(a) * 2; m.dot(x + (u - v) * 0.7, y + (u + v) * 0.7); } }); s('#9aa2ac', m => m.line(6, 6, 9, 9, 2)); },
    s => { for (let i = 0; i < 8; i++) { const a = i * 0.785 + 0.2; s(i % 2 ? '#e2e8ec' : I, m => m.line(7.5 + Math.cos(a) * 3, 7.5 + Math.sin(a) * 3, 7.5 + Math.cos(a + 0.5) * 7.2, 7.5 + Math.sin(a + 0.5) * 7.2)); } s('#e07a20', m => m.ring(7.5, 7.5, 1.6), { flat: 1 }); },
    s => { s('#e2e8ec', m => m.poly(5, 5, 10, 5, 10, 11, 7.6, 15.4, 5, 11)); s('#9aa2ac', m => m.line(7, 6, 7, 12), { flat: 1, ink: N }); s('#e0a83a', m => m.rect(2, 4, 12, 2)); s('#7a4a22', m => m.rect(7, 0, 2, 4)); s('#8a7a68', m => m.line(0, 14, 4, 14).line(11, 14, 15, 14), { flat: 1, ink: N }); }]],
  ['#7a4310', [
    s => { for (const [x, y] of [[14, 9], [14, 4], [11, 1], [6, 1], [15, 14]]) s('#ffe27a', m => m.line(3, 12, x, y)); s('#fffbe0', m => m.disc(3, 12, 2.6), { dark: F }); },
    s => { s('#f0c8a0', m => m.disc(7.5, 11.4, 3.4)); s('#7a4a22', m => m.line(5, 9, 10, 9), { flat: 1, ink: N }); s('#ffe27a', m => m.ring(7.5, 4.4, 5.6, 2.4), { light: '#fffbe0', dark: '#f7a51e' }); s('#ff7a1a', m => m.dot(2, 1).dot(13, 1).dot(7, 0), { flat: 1, ink: N }); },
    s => { for (let i = 0; i < 8; i++) s('#ffb52e', m => m.line(7.5 + Math.cos(i * 0.785) * 5.4, 7.5 + Math.sin(i * 0.785) * 5.4, 7.5 + Math.cos(i * 0.785) * 7.4, 7.5 + Math.sin(i * 0.785) * 7.4), { flat: 1 }); s('#ffe27a', m => m.disc(7.5, 7.5, 3.9), { light: '#fffbe0', dark: '#ff9a1e' }); },
    s => { s('#ffc83a', m => m.rect(5, 7, 7, 7).rect(5, 3, 1, 5).rect(7, 1, 1, 6).rect(9, 2, 1, 6).rect(11, 4, 1, 4).line(4, 11, 1, 8, 2), { light: '#fff3c4', dark: '#c8801a' }); s('#ffffff', m => m.dot(13, 1).dot(12, 2).dot(14, 2).dot(13, 3).dot(13, 2).dot(2, 3), { flat: 1, ink: N }); },
    s => { s('#ff7a1a', m => m.poly(7.5, 7, 1, 1, 0, 6, 2, 9, 7, 11).poly(8, 7, 14.6, 1, 15.6, 6, 13.6, 9, 8.6, 11), { light: '#ffe27a', dark: '#d8380a' }); s('#ffe27a', m => m.poly(6, 5, 10, 5, 9.6, 11, 11, 16, 7.6, 13, 4.6, 16, 6, 11), { light: '#fffbe0', dark: F }); s('#ffb52e', m => m.disc(7.5, 4, 1.6)); s('#3a0a04', m => m.dot(8, 4), { flat: 1, ink: N }); },
    s => { s('#ffb52e', m => m.rect(5, 4, 6, 11), { light: '#ffe27a', dark: '#ff9a1e' }); s('#fffbe0', m => m.rect(7, 4, 2, 11), { flat: 1, ink: N }); s('#ffe27a', m => m.disc(7.5, 3.4, 3.2), { light: '#ffffff', dark: F }); s('#ff7a1a', m => m.line(1, 15, 4, 13).line(14, 15, 11, 13).dot(3, 10).dot(12, 10), { flat: 1, ink: N }); }]],
  ['#1f3c7a', [
    s => { s('#a8ecff', m => m.poly(14.6, 0.4, 13, 7, 6, 12, 3.4, 9.4, 8, 2.4), { light: '#ffffff', dark: '#4fb6e8' }); s('#ff7a8a', m => m.line(3, 12, 1, 14), { flat: 1, ink: N }); s('#ffe27a', m => m.line(5, 13, 3, 15), { flat: 1, ink: N }); s('#8affa0', m => m.line(2, 10, 0, 12), { flat: 1, ink: N }); },
    s => { for (const [x, y] of [[7.5, 3], [13, 8], [7.5, 13], [2.4, 8]]) s('#8ae4ff', m => m.poly(x, y - 3, x + 2.6, y, x, y + 3.2, x - 2.6, y), { light: '#ffffff', dark: '#3f9ad8' }); s('#ffffff', m => m.disc(7.6, 8, 0.9), { flat: 1, ink: N }); },
    s => { s('#ffffff', m => m.line(0, 10, 6, 8), { flat: 1, ink: N });['#ff5a6a', '#ffb52e', '#ffee6a', '#6af08a', '#5ab4ff', '#b07aff'].forEach((c, i) => s(c, m => m.line(9, 7, 15, 3 + i * 1.6), { flat: 1, ink: N })); s('#c8f4ff', m => m.poly(7.5, 2, 13, 13, 2, 13), { light: '#ffffff', dark: '#5ab4e8' }); },
    s => { s('#4fb6e8', m => m.poly(0, 15, 1, 7, 5, 15).poly(11, 15, 15, 7, 15.6, 15)); s('#b8a0ff', m => m.poly(3, 15, 4.4, 4, 7, 15).poly(9, 15, 12, 5, 13, 15)); s('#c8f4ff', m => m.poly(5, 15, 8, 0, 11, 15), { light: '#ffffff', dark: '#5ab4e8' }); },
    s => { const q = [...Array(5)].map((_, i) => [7.5 + Math.cos(i * 1.2566 - 1.571) * 6.6, 8 + Math.sin(i * 1.2566 - 1.571) * 6.6]); s('#8ae4ff', m => { for (let i = 0; i < 5; i++) m.line(...q[i], ...q[(i + 2) % 5]); }, { flat: 1 }); q.forEach(([x, y], i) => s(['#ff7a8a', '#ffe27a', '#8affa0', '#7ab4ff', '#c89aff'][i], m => m.disc(x, y, 1.1), { flat: 1 })); },
    s => { s('#8ae4ff', m => m.poly(4, 2, 12, 2, 15.6, 6.4, 8, 15.6, 0, 6.4), { light: '#ffffff', dark: '#3f9ad8' }); s('#ffffff', m => m.line(1, 6, 14, 6).line(5, 6, 7.5, 14).line(5, 6, 6, 3), { flat: 1, ink: N }); s('#4fa8e0', m => m.line(10, 6, 8, 14).line(10, 6, 9, 3), { flat: 1, ink: N }); }]],
  ['#145a34', [
    s => { s('#f2c84b', m => m.disc(7.5, 7.5, 6.2), { light: '#fff3c4', dark: '#b8801a' }); s('#d9a52e', m => m.ring(7.5, 7.5, 4.4), { flat: 1, ink: N }); s('#4fe08a', m => m.rect(6, 6, 4, 4)); },
    s => { s('#f2c84b', m => m.disc(7.5, 6.4, 5, 6).rect(7, 12, 2, 4)); s('#a8f4d0', m => m.disc(7.5, 6.4, 3.4, 4.4), { light: '#ffffff', dark: '#4fc08a', ink: N }); s('#1a6a44', m => m.path(9, 3, 7, 6, 9, 8, 7, 10), { flat: 1, ink: N }); },
    s => { s('#4fe08a', m => m.ring(7.5, 7.5, 5.2, 5.2, 3.4, 5.9).poly(10, 2.4, 15, 4.4, 11, 8)); s('#d98bff', m => m.ring(7.5, 7.5, 5.2, 5.2, 0.26, 2.76).poly(5.4, 12.6, 0.6, 10.6, 4.4, 7)); },
    s => { [[1, 7.5, 6.6], [4, 8, 5.4], [7, 7, 4], [10, 8.4, 2.8], [13, 7.4, 1.6]].forEach(([y, x, r], i) => s(i % 2 ? '#a8f4c0' : '#4fe08a', m => m.disc(x, y + 0.5, r, 1.4))); s('#f2c84b', m => m.dot(1, 12).dot(13, 10).dot(3, 9), { flat: 1, ink: N }); },
    s => { for (const x of [2.6, 12.4]) s('#2f9a64', m => m.disc(x, 6, 1.9).poly(x - 2.6, 15.6, x - 1.4, 8, x + 1.4, 8, x + 2.6, 15.6)); s('#a8f4d0', m => m.disc(7.5, 4.4, 2.6).poly(4, 15.6, 5, 7, 10, 7, 11.4, 15.6)); s('#d98bff', m => m.dot(6, 4).dot(9, 4), { flat: 1, ink: N }); },
    s => { s('#f2c84b', m => m.line(4, 4, 1, 0).line(7, 3, 6, 0).line(3, 8, 0, 8).line(3, 11, 0, 13)); s('#3fcf7a', m => m.poly(3, 3, 9, 3, 15.6, 7, 15.6, 9.6, 9, 9.6, 14, 12, 12, 14.6, 6, 13, 3, 11)); s('#ffffff', m => m.dot(12, 10).dot(14, 10).dot(10, 11), { flat: 1, ink: N }); s('#ffe98a', m => m.rect(7, 5, 2, 1), { flat: 1, ink: '#103a20' }); s('#f2c84b', m => m.dot(14, 7), { flat: 1, ink: N }); }]],
  ['#2c5a86', [
    s => { for (const [x, y] of [[2, 6], [6, 2], [9, 7]]) s('#c8ecff', m => m.poly(x, y, x + 3, y - 0.5, x + 6.6, y + 7.6), { light: '#ffffff', dark: '#6ab4e8' }); },
    s => { s('#a8dcff', m => m.poly(6, 2, 10, 2, 15.6, 15.6, 0, 15.6), { light: '#ffffff', dark: '#6ab4e8' }); s('#ffffff', m => m.path(7, 4, 8, 7, 5, 10, 8, 13).line(10, 9, 12, 13), { flat: 1, ink: N }); s('#eaf8ff', m => m.dot(2, 3).dot(13, 4).dot(3, 7).dot(14, 8), { flat: 1, ink: N }); },
    s => { s('#a8dcff', m => m.line(1, 14, 11, 4, 2), { light: '#ffffff', dark: '#6ab4e8' }); s('#eaf8ff', m => { for (let i = 0; i < 6; i++) m.line(11, 4.4, 11 + Math.cos(i * 1.047) * 4, 4.4 + Math.sin(i * 1.047) * 4); }, { dark: '#a8dcff' }); s('#7fc4ff', m => m.dot(11, 4), { flat: 1, ink: N }); },
    s => { s('#6a86a8', m => m.poly(0, 4, 15.6, 13, 15.6, 16, 0, 16)); s('#f4fbff', m => m.disc(4, 5, 3).disc(9, 8, 3.4).disc(13, 11, 2.4), { dark: '#b0d4ee' }); s('#ffffff', m => m.dot(9, 2).dot(12, 4).dot(14, 6).dot(7, 1), { flat: 1, ink: N }); },
    s => { s('#a8dcff', m => m.poly(1, 14.6, 0, 4, 4, 8, 5, 1, 7.6, 6, 10.4, 1, 11.4, 8, 15.6, 4, 14.6, 14.6), { light: '#ffffff', dark: '#5aa4e0' }); s('#ffffff', m => m.line(2, 12, 13, 12), { flat: 1, ink: N }); s('#5a7aff', m => m.dot(4, 10).dot(8, 9).dot(11, 10), { flat: 1, ink: N }); },
    s => s('#eaf8ff', m => { for (let i = 0; i < 6; i++) { const a = i * 1.0472 + 0.5236, x = 7.5 + Math.cos(a) * 7, y = 7.5 + Math.sin(a) * 7; m.line(7.5, 7.5, x, y); for (const q of [-0.8, 0.8]) m.line(7.5 + Math.cos(a) * 4.4, 7.5 + Math.sin(a) * 4.4, 7.5 + Math.cos(a) * 4.4 + Math.cos(a + q) * 2.6, 7.5 + Math.sin(a) * 4.4 + Math.sin(a + q) * 2.6); } }, { dark: '#8accf4' })]],
  ['#3a4a86', [
    s => { s('#f4faff', m => m.line(1, 14, 12, 3), { dark: '#8fbfff' }); s('#ffffff', m => m.poly(15.4, 0.4, 14, 6, 9.6, 1.6), { dark: '#8fbfff' }); s('#c5b2ff', m => m.line(1, 11, 3, 12).line(4, 14, 3, 12).line(3, 9, 5, 10).line(6, 12, 5, 10), { flat: 1, ink: N }); },
    s => { s('#26305e', m => m.poly(8, 0, 13, 6, 14.6, 15.6, 1, 15.6, 3, 6)); s('#0c1024', m => m.disc(8, 6.4, 2.6, 3), { flat: 1, ink: N }); s('#ffffff', m => m.dot(7, 6).dot(9, 6).dot(4, 12).dot(11, 11).dot(8, 14).dot(12, 14).dot(1, 3).dot(14, 2), { flat: 1, ink: N }); s('#8fbfff', m => m.dot(6, 10).dot(10, 13).dot(2, 8), { flat: 1, ink: N }); },
    s => { s('#d6ecff', m => m.ring(7.5, 7.5, 6.8), { flat: 1 }); s('#8fbfff', m => { for (let i = 0; i < 8; i++) m.dot(7.5 + Math.cos(i * 0.785 + 0.4) * 5, 7.5 + Math.sin(i * 0.785 + 0.4) * 5); }, { flat: 1, ink: N }); s('#ffffff', m => { for (let y = 3; y < 13; y++) for (let x = 3; x < 13; x++) if (Math.hypot(x - 7.5, y - 7.5) < 3.7 && Math.hypot(x - 9.6, y - 7) > 3) m.dot(x, y); }, { dark: '#bfd8f4' }); },
    s => { for (const [x, y, c] of [[4, 11, '#fff6d0'], [11, 13, '#ffffff'], [9, 6, '#ffffff']]) { s('#8fbfff', m => m.line(x + 1, y - 2, x + 5, y - 7), { flat: 1, ink: N }); s(c, m => m.line(x - 2, y, x + 2, y).line(x, y - 2, x, y + 2).dot(x - 1, y - 1).dot(x + 1, y + 1).dot(x + 1, y - 1).dot(x - 1, y + 1), { dark: '#bfd8f4' }); } },
    s => { s('#d8e8fa', m => m.path(5, 6, 3, 4, 3, 0).line(3, 3, 0, 2).path(10, 6, 12, 4, 12, 0).line(12, 3, 15, 2)); s('#f6fbff', m => m.poly(4.6, 6, 11, 6, 10, 11, 9, 15.4, 6.6, 15.4, 5.6, 11), { dark: '#a8c8ee' }); s('#2a4a9a', m => m.dot(6, 8).dot(9, 8), { flat: 1, ink: N }); s('#4a5a78', m => m.line(7, 14, 8, 14), { flat: 1, ink: N }); s('#d8e8fa', m => m.line(2, 7, 4, 7).line(11, 7, 13, 7), { flat: 1 }); },
    s => { s('#eef3fa', m => m.disc(7.5, 7.5, 6.8), { light: '#ffffff', dark: '#8fa4cc' }); s('#aab8d4', m => m.disc(5, 5, 1.7).disc(10, 9, 2.1).disc(5, 11, 1.2).dot(10, 4), { ink: N, light: '#8e9ec0', dark: '#cdd8ea' }); }]],
  ['#4a1420', [
    s => { s('#e8dcc8', m => m.disc(7.5, 6.4, 5.8, 5.2).rect(4, 10, 8, 4), { dark: '#a8987c' }); s('#14060a', m => m.rect(3, 6, 4, 3).rect(9, 6, 4, 3).line(8, 10, 8, 10).line(6, 12, 6, 14).line(8, 12, 8, 14).line(10, 12, 10, 14), { flat: 1, ink: N }); s('#ff2e22', m => m.rect(4, 7, 2, 1).rect(10, 7, 2, 1), { flat: 1, ink: N }); },
    s => { s('#7a5a5e', m => m.rect(5, 9, 5, 7).line(5, 9, 3, 3).line(7, 9, 6, 1).line(9, 9, 10, 1).line(10, 10, 13, 4).line(4, 11, 1, 8), { light: '#b89aa0', dark: '#4a2a34' }); s('#ff2e22', m => m.dot(3, 2).dot(6, 0).dot(10, 0).dot(13, 3).dot(1, 7), { flat: 1, ink: N }); s('#b3161a', m => m.line(1, 15, 4, 15).line(11, 15, 14, 15), { flat: 1, ink: N }); },
    s => { s('#7a5a48', m => m.line(3, 15, 11, 2)); s('#d8c8d0', m => { for (let y = 0; y < 11; y++) for (let x = 0; x < 14; x++) if (Math.hypot(x - 6, y - 7) < 7 && Math.hypot(x - 7, y - 9) > 7.2) m.dot(x, y); }, { light: '#ffffff', dark: '#ff3b2f' }); },
    s => { s('#8a2a38', m => m.ring(3, 12.4, 2.4, 1.8).ring(6.6, 9, 2.2, 1.7), { flat: 1 }); s('#ff4a3a', m => m.disc(9.2, 3.8, 2.4).disc(13, 3.8, 2.4).poly(7, 5, 15.4, 5, 11.4, 10.4), { light: '#ffb088', dark: '#8e1420' }); },
    s => { s('#3a0e18', m => m.disc(7.5, 7.5, 7.2, 6.4), { light: '#8e1420', dark: '#5a0f1c' }); s('#0a0204', m => m.disc(7.5, 7.5, 5.2, 4.2), { flat: 1, ink: N }); s('#f4e9d4', m => { for (const x of [3, 6, 9, 12]) { const h = x === 3 || x === 12 ? 0 : 1; m.line(x, 4 - h, x, 6).line(x, 11 + h, x, 9); } }, { flat: 1, ink: N }); s('#ff2e22', m => m.dot(7, 7).dot(8, 8), { flat: 1, ink: N }); },
    s => { s('#8a6a58', m => m.path(4, 5, 1, 4, 0, 1).path(11, 5, 14, 4, 15, 1).line(3, 5, 1, 3).line(12, 5, 14, 3)); s('#3a1420', m => m.poly(3, 4, 12.6, 4, 12.6, 10, 10, 15.4, 5.6, 15.4, 3, 10), { light: '#6a2a3a', dark: '#200912' }); s('#ff5a3a', m => m.line(4, 8, 6, 9).line(11, 8, 9, 9), { flat: 1, ink: N }); s('#e8dcc8', m => m.dot(6, 12).dot(7, 13).dot(9, 12).dot(8, 13).dot(6, 13).dot(9, 13), { flat: 1, ink: N }); }]],
];
function sword(s, x0, y0, x1, y1) { const l = Math.hypot(x1 - x0, y1 - y0), a = (x1 - x0) / l, b = (y1 - y0) / l; s('#e2e8ec', m => m.line(x0 + a * 3, y0 + b * 3, x1, y1, 2)); s('#e0a83a', m => m.line(x0 + a * 3 - b * 2, y0 + b * 3 + a * 2, x0 + a * 3 + b * 2, y0 + b * 3 - a * 2)); s('#7a4a22', m => m.line(x0, y0, x0 + a * 2, y0 + b * 2)); }

const spells = new Pic(256);
ALL.forEach(([back, six], r) => six.forEach((f, c) => {
  const im = new Pic(16);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const d = Math.hypot(x - 7.5, y - 7.5) / 10.6; im.set(x, y, mix(mix(back, '#ffffff', 0.10 + c * 0.012), '#0a0612', Math.min(1, 0.12 + Math.round(d * 6) / 6 * 0.72))); }
  f((col, m, o) => paint(im, col, m, o));
  spells.put(im, c * 16, r * 16);
}));
spells.save('gui/spells');

// ---- deli zaslona
const P = new Pic(256);
{ // reza 18 x 18
  for (let y = 0; y < 18; y++) for (let x = 0; x < 18; x++) { const e = x === 0 || y === 0 || x === 17 || y === 17, k = (x === 0 || x === 17) && (y === 0 || y === 17); if (!k) P.set(x, y, e ? x === 0 || y === 0 ? '#120a1a' : '#5a4a68' : '#1c1226', e ? 235 : 200); }
  // okvir izbranega 22 x 22, bel (barvo dobi v igri)
  for (let y = 0; y < 22; y++) for (let x = 0; x < 22; x++) { const d = Math.min(x, y, 21 - x, 21 - y), c = Math.min(x, 21 - x) + Math.min(y, 21 - y); if (c < 2) continue; if (d === 0) P.set(20 + x, y, '#140a1c'); else if (d === 1) P.set(20 + x, y, y < 11 ? '#ffffff' : '#d0d0d0'); else if (d === 2 && c < 7) P.set(20 + x, y, '#ffffff'); }
  // manin kristal: poln, pol, prazen, blisk, maska
  const SH = ['....o....', '...oao...', '..oabbo..', '.oabbbco.', '.oabbbco.', '.oabbcco.', '..obcco..', '...oco...', '....o....'];
  const G = { o: '#0c1a3a', a: '#d8f6ff', b: '#4fb0f4', c: '#2a62c8' };
  SH.forEach((l, y) => [...l].forEach((k, x) => { if (k === '.') return; P.set(54 + x, y, G[k]); P.set(63 + x, y, x < 5 || k === 'o' ? G[k] : '#20283e'); P.set(72 + x, y, k === 'o' ? G.o : k === 'a' ? '#38425e' : '#20283e'); if (k !== 'o') { P.set(81 + x, y, '#ffffff'); P.set(90 + x, y, '#ffffff'); } }));
  // kljucavnica 8 x 10
  ['..####..', '.#gggg#.', '.#g##g#.', '########', '#yyyyyy#', '#yyddyy#', '#yyddyy#', '#yoddoo#', '#oooooo#', '########'].forEach((l, y) => [...l].forEach((k, x) => { const c = { '#': '#140a1c', g: '#c8ccd2', y: '#f2c84b', o: '#b8801a', d: '#3a2408' }[k]; if (c) P.set(100 + x, y, c); }));
}
const heartIn = (x, y, s) => { const u = x / s, v = -y / s + 0.18; return (u * u + v * v - 0.62) ** 3 - u * u * v * v * v * 1.35 < 0; };
function heart(size, full) {
  const im = new Pic(size), c = (size - 1) / 2, s = size / 2 * 0.92, on = (x, y) => heartIn(x - c, y - c + size * 0.02, s);
  const ramp = full ? ['#3a1060', '#6a1f9a', '#a836c8', '#e05ad8', '#ff94e4', '#ffe0fa'] : ['#17131c', '#1e1924', '#26202e', '#2e2738', '#372f42', '#453b52'];
  for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) {
    if (!on(x, y)) { if (on(x - 1, y) || on(x + 1, y) || on(x, y - 1) || on(x, y + 1)) im.set(x, y, full ? '#1a0630' : '#6a5c74', full ? 255 : 200); continue; }
    const h = Math.hypot(x - c + s * 0.42, y - c + s * 0.45) / s, e = !on(x + 1, y + 1) || !on(x, y + 1);
    let k = 4.4 - h * 3.3 + ((x + y) % 2 ? 0.22 : -0.22) - (e ? 1 : 0);
    if (h < 0.17) k = 5;
    im.set(x, y, ramp[Math.max(0, Math.min(5, Math.round(k)))], full ? 255 : 170);
  }
  return im;
}
{
  const h = heart(32, true), gold = '#ffe9a0', c = 15.5;
  // v srcu gori zvezda, od nje gredo zile
  const v = (x, y, a, l) => { for (let i = 0; i < l; i++) { if (i % 3 === 0) a += (rnd() - 0.5) * 0.9; x += Math.cos(a); y += Math.sin(a); if (h.get(Math.round(x), Math.round(y))[3] === 255 && h.get(Math.round(x), Math.round(y))[0] > 40) h.set(Math.round(x), Math.round(y), i < l * 0.4 ? '#ffc8f4' : '#e07ae8'); } };
  for (let i = 0; i < 7; i++) v(c, c + 1, i * 0.9 + 0.3, 9);
  for (let y = -6; y <= 6; y++) for (let x = -6; x <= 6; x++) { const a = Math.abs(x), b = Math.abs(y); if (a * b < 2 && a + b < 6 || a + b < 3) h.set(Math.round(c + x), Math.round(c + y + 1), a + b < 2 ? '#ffffff' : a + b < 4 ? gold : '#ffb8e8'); }
  P.put(h, 0, 64); P.put(heart(32, false), 32, 64);
  for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) { const d = Math.hypot(x - 31.5, y - 31.5) / 32, a = d >= 1 ? 0 : (1 - d) ** 1.8; if (a > 0.01) P.set(64 + x, 64 + y, '#ffffff', Math.round(a * 170)); }
}
P.save('gui/wizard');

// ---- knjiga 252 x 214
{
  const B = new Pic(256), W = 252, H = 214, GOLD = ['#7a5418', '#bd8d2f', '#f4d57a'];
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
    const d = Math.min(x, y, W - 1 - x, H - 1 - y), cx = Math.min(x, W - 1 - x), cy = Math.min(y, H - 1 - y);
    if (cx + cy < 4) continue;
    const n = rnd();
    let c = mix('#2a1c38', '#1a1024', Math.min(1, Math.hypot(x - W / 2, y - H / 2) / 170)); c = mix(c, '#4a3460', n < 0.06 ? 0.22 : n < 0.3 ? 0.06 : 0);
    if (d === 0) c = '#0c0612'; else if (d === 1) c = GOLD[x < W / 2 !== y > H / 2 ? 2 : 1]; else if (d === 2) c = GOLD[1]; else if (d === 3) c = GOLD[0]; else if (d === 4) c = '#0c0612'; else if (d === 5) c = '#3c2850';
    B.set(x, y, c, 250);
  }
  // levi stolpec za srce
  for (let y = 9; y < H - 9; y++) for (let x = 7; x < 86; x++) { const e = x === 7 || x === 85 || y === 9 || y === H - 10; B.set(x, y, e ? x === 7 || y === 9 ? '#0c0612' : '#5a4270' : mix('#170d20', '#2c1a40', Math.max(0, 1 - Math.hypot(x - 46, y - 55) / 60)), 255); }
  const ring = (r, c, g) => { for (let i = 0; i < 360; i++) { const a = i * Math.PI / 180; if (!g || g(i)) B.set(Math.round(46 + Math.cos(a) * r), Math.round(55 + Math.sin(a) * r), c); } };
  ring(29, '#5a3a78'); ring(27, '#43295c', i => i % 12 < 7); for (let i = 0; i < 12; i++) { const a = i * Math.PI / 6; B.set(Math.round(46 + Math.cos(a) * 31), Math.round(55 + Math.sin(a) * 31), '#bd8d2f'); }
  for (const [sx, sy] of [[0, 0], [1, 0], [0, 1], [1, 1]]) ['gggggg..', 'gyyyyg..', 'gyggyg..', 'gyggyyg.', 'gyyyggg.', 'gggyg...', '..ggg...', '........'].forEach((l, j) => [...l].forEach((k, i) => { if (k !== '.') B.set(sx ? W - 2 - i : 1 + i, sy ? H - 2 - j : 1 + j, k === 'y' ? '#ffe9a0' : '#9c7022'); }));
  // vrste
  for (let r = 0; r < 10; r++) for (let x = 95; x < 245; x++) for (let y = 0; y < 18; y++) if (r % 2 === 0) B.set(x, 19 + r * 19 + y, mix(B.get(x, 19 + r * 19 + y).slice(0, 3), '#5a4078', 0.16), 250);
  B.save('gui/book'); globalThis.B0 = B;
}

// ---- predmeta
{
  const h = heart(16, true); for (const [x, y, c] of [[7, 7, '#ffffff'], [8, 7, '#ffffff'], [7, 8, '#ffffff'], [8, 8, '#ffe9a0'], [7, 5, '#ffe9a0'], [7, 6, '#ffe9a0'], [8, 9, '#ffe9a0'], [8, 10, '#ffb8e8'], [5, 7, '#ffb8e8'], [6, 7, '#ffe9a0'], [9, 8, '#ffe9a0'], [10, 8, '#ffb8e8']]) h.set(x, y, c); h.save('items/heart_of_wizard');
  const e = new Pic(16), T = ['.....occo.......', '.....occo.......', '....ogggo.......', '.....ogwo.......', '.....ogwo.......', '....oggwwo......', '...ogvvvwwo.....', '..ogvvpvvvwo....', '..ogvppsvvvo....', '..ovvpssspvo....', '..ovvvpspvvo....', '..ovdvvpvvdo....', '...oddvvvdo.....', '....oddddo......', '.....oooo.......', '................'], C = { o: '#1a0630', c: '#a87840', g: '#a8c8e8', w: '#f0faff', v: '#a836e8', p: '#ff7ae0', s: '#ffffff', d: '#5a1a9a' };
  T.forEach((l, y) => [...l].forEach((k, x) => { if (C[k]) e.set(x + 1, y, C[k]); })); e.save('items/elixir_of_wizardry');
  for (const n of ['heart_of_wizard', 'elixir_of_wizardry']) writeFileSync(join(A, 'models/item', n + '.json'), JSON.stringify({ parent: 'item/generated', textures: { layer0: 'rwstaffs:items/' + n } }) + '\n');
  if (process.argv[2]) {
    const z = 7, O = new Pic(16 * 6 * z + 260 * 3, 640);
    for (let i = 0; i < O.p.length; i += 4) O.p.set([70, 74, 82, 255], i);
    const draw = (im, X, Y, z, x0 = 0, y0 = 0, w = im.w, hh = im.h) => { for (let y = 0; y < hh * z; y++) for (let x = 0; x < w * z; x++) { const c = im.get(x0 + Math.floor(x / z), y0 + Math.floor(y / z)); if (c[3]) { const o = O.get(X + x, Y + y); O.set(X + x, Y + y, mix(o.slice(0, 3), c.slice(0, 3), c[3] / 255)); } } };
    draw(spells, 0, 0, 5.5, 0, 0, 96, 112); draw(spells, 550, 0, 5.5, 0, 112, 96, 48); draw(P, 550, 280, 4, 0, 0, 110, 24); draw(P, 550, 380, 3, 0, 64, 64, 32); draw(h, 760, 380, 6); draw(e, 860, 380, 6); draw(B0, 1090, 0, 1);
    writeFileSync(process.argv[2], png(O.w, O.h, O.p));
  }
}
