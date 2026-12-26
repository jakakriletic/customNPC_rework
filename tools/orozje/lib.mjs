// M24: modeli pusk. Oblike iz kock, posnetih palic in profilov -> mreza (.mesh) + pikselska tekstura (.png) + tocke.
// Koordinate: l = naprej ob cevi, y = gor (os cevi je y = 0), x = desno; 1 enota = 1 piksel teksture = 12,5 mm. Sprozilec je pri l = 0.
import { deflateSync, inflateSync } from 'node:zlib';

const hex = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)];
/** Lestvice petih tonov: sence hladne, svetlobe tople. slog: metal | poly | wood | flat | glow */
export const MAT = {
  gun:    ['metal', '#25282e', '#353a42', '#464c55', '#5a616b', '#7f8791'],
  black:  ['metal', '#17191e', '#22252b', '#2f333a', '#40454e', '#626973'],
  steel:  ['metal', '#3f444c', '#555b65', '#6c737e', '#868e99', '#aab2bc'],
  silver: ['metal', '#6a7079', '#878e98', '#a3abb5', '#bfc7cf', '#e2e8ec'],
  poly:   ['poly', '#1e2024', '#2a2d32', '#373a41', '#474b53', '#676c76'],
  grey:   ['poly', '#33363b', '#42464c', '#51565d', '#62686f', '#7b828a'],
  tan:    ['poly', '#6e5a3c', '#8a7350', '#a38a63', '#b99f77', '#d2bb95'],
  tan2:   ['poly', '#5a4a33', '#6f5d42', '#857050', '#998362', '#b39d7c'],
  olive:  ['poly', '#2f3a24', '#3d4a2e', '#4b5a39', '#5b6b46', '#74855b'],
  olive2: ['metal', '#28301f', '#343e29', '#414d33', '#4f5c3f', '#667453'],
  wood:   ['wood', '#5a2d14', '#74401d', '#8d5227', '#a56634', '#c08349'],
  wood2:  ['wood', '#42200f', '#572d17', '#6c3b20', '#814b2b', '#9c633c'],
  bake:   ['poly', '#4a1b0e', '#632612', '#7c3318', '#924222', '#b05c33'],
  brass:  ['metal', '#7a5418', '#9c7022', '#bd8d2f', '#d9ad48', '#f4d57a'],
  copper: ['metal', '#6d3219', '#8b4423', '#a85931', '#c27545', '#e09a68'],
  red:    ['flat', '#6e1512', '#8d1c17', '#ad271f', '#c8382c', '#e25a48'],
  orange: ['flat', '#8a3d0a', '#ad5210', '#cf6a18', '#e88527', '#ffa94f'],
  white:  ['flat', '#9a9a94', '#b5b5af', '#cdcdc7', '#e0e0da', '#f3f3ee'],
  bore:   ['flat', '#060608', '#08080a', '#0a0a0d', '#0d0d10', '#121216'],
  glass:  ['glass', '#15303f', '#1d4a60', '#2a6b86', '#4c9ab5', '#a5e2f0'],
  glassr: ['glass', '#3b1020', '#64182c', '#93253c', '#c4475a', '#ffa6a0'],
  rubber: ['rubber', '#131416', '#1c1d20', '#26272b', '#313237', '#404147'],
};
for (const k of Object.keys(MAT)) MAT[k] = { kind: MAT[k][0], ramp: MAT[k].slice(1).map(hex) };

const h2 = (a, b, s = 0) => { let n = Math.imul(a | 0, 374761393) + Math.imul(b | 0, 668265263) + Math.imul(s | 0, 1442695041) | 0; n = Math.imul(n ^ n >>> 13, 1274126177); return ((n ^ n >>> 16) >>> 0) / 4294967296; };
const sub = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]], dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
const unit = a => { const n = Math.hypot(...a) || 1; return a.map(v => v / n); };

export class Gun {
  constructor(id) { this.id = id; this.faces = []; this.points = {}; this.seed = 1; this.solids = []; }

  /** Tocke: grip, support, muzzle, eject, sight, mag, ... kot [l, y, x = 0]. */
  at(points) { Object.assign(this.points, points); return this; }

  /** Kocka: l0..l1, y0..y1, sirina w. o: x odmik, rx nagib v stopinjah (naprej gor) okoli p [l, y], rl zasuk okoli osi cevi, ry zasuk levo-desno, d nalepke. */
  box(part, mat, l0, l1, y0, y1, w, o = {}) { return this.bar(part, mat, l0, l1, y0, y1, w, 0, o); }

  /** Palica s posnetimi robovi: c ali [c zgoraj, c spodaj]. */
  bar(part, mat, l0, l1, y0, y1, w, c = 0, o = {}) {
    const [t, b] = Array.isArray(c) ? c : [c, c], h = w / 2, ring = [];
    const push = (x, y) => { const q = ring[ring.length - 1]; if (!q || Math.abs(q[0] - x) + Math.abs(q[1] - y) > 1e-6) ring.push([x, y]); };
    // od spodaj desno okrog (gledano od spredaj nazaj: x desno, y gor)
    push(h - b, y0); push(h, y0 + b); push(h, y1 - t); push(h - t, y1); push(-h + t, y1); push(-h, y1 - t); push(-h, y0 + b); push(-h + b, y0);
    if (Math.abs(ring[0][0] - ring[ring.length - 1][0]) + Math.abs(ring[0][1] - ring[ring.length - 1][1]) < 1e-6) ring.pop();
    return this.loft(part, mat, ring.map(([x, y]) => [x, y, l0]), ring.map(([x, y]) => [x, y, l1]), o);
  }

  /** Cev: osemkotnik s polmerom r. */
  tube(part, mat, l0, l1, y, r, o = {}) { return this.cone(part, mat, l0, l1, y, r, r, o); }
  cone(part, mat, l0, l1, y, r0, r1, o = {}) {
    const n = o.n || 8, ring = r => Array.from({ length: n }, (_, i) => { const a = -Math.PI / 2 + (i + 0.5) * 2 * Math.PI / n, k = r / Math.cos(Math.PI / n); return [Math.cos(a) * k, y + Math.sin(a) * k]; });
    return this.loft(part, mat, ring(r0).map(([x, y]) => [x, y, l0]), ring(r1).map(([x, y]) => [x, y, l1]), { ...o, round: true });
  }

  /** Profil s strani: izbocen mnogokotnik [[l, y], ...], sirina w. o.t = posnetek sirine zunanjega roba. */
  prof(part, mat, pts, w, o = {}) {
    let area = 0; for (let i = 0; i < pts.length; i++) { const a = pts[i], b = pts[(i + 1) % pts.length]; area += a[0] * b[1] - b[0] * a[1]; }
    const p = area < 0 ? pts.slice().reverse() : pts, h = w / 2;
    return this.loft(part, mat, p.map(([l, y]) => [-h, y, l]), p.map(([l, y]) => [h, y, l]), o);
  }

  /** Dva obroca enako mnogo tock (x, y, l), med njima pas stiric; konca zaprta. */
  loft(part, mat, a, b, o) {
    const id = this.seed++, turn = this.turn(o);
    a = a.map(turn); b = b.map(turn);
    const mid = [0, 1, 2].map(k => [...a, ...b].reduce((s, p) => s + p[k], 0) / (a.length + b.length)), n = a.length;
    const put = (v, kind) => { let nn = unit(cross(sub(v[1], v[0]), sub(v[2], v[0]))); if (!isFinite(nn[0]) || Math.hypot(...nn) < 0.5) return; if (dot(nn, sub(v[0], mid)) < 0) { v = v.slice().reverse(); nn = nn.map(x => -x); } this.faces.push({ part, mat, v, n: nn, id, kind, o }); };
    for (let i = 0; i < n; i++) { const j = (i + 1) % n; put([a[i], a[j], b[j], b[i]], 'rim'); }
    put(a, 'cap'); put(b, 'cap');
    return this;
  }

  turn(o) {
    const s = [], x = o.x || 0, p = o.p || [0, 0];
    if (o.rl) s.push(v => { const c = Math.cos(o.rl * Math.PI / 180), q = Math.sin(o.rl * Math.PI / 180), cy = o.cy || 0; return [v[0] * c - (v[1] - cy) * q, cy + v[0] * q + (v[1] - cy) * c, v[2]]; });
    if (o.rx) s.push(v => { const c = Math.cos(o.rx * Math.PI / 180), q = Math.sin(o.rx * Math.PI / 180), l = v[2] - p[0], y = v[1] - p[1]; return [v[0], p[1] + y * c + l * q, p[0] + l * c - y * q]; });
    if (o.ry) s.push(v => { const c = Math.cos(o.ry * Math.PI / 180), q = Math.sin(o.ry * Math.PI / 180), l = v[2] - p[0]; return [v[0] * c + l * q, v[1], p[0] + l * c - v[0] * q]; });
    return v => { for (const f of s) v = f(v); return [v[0] + x, v[1], v[2]]; };
  }

  /** Zrcalno na obeh straneh: klice f z x = +d in x = -d. */
  both(d, f) { f(d); f(-d); return this; }

  /** Teksture in stirice. */
  build() {
    const quads = [], rects = [];
    for (const f of this.faces) {
      // ravnina: s ob najbolj vodoravni osi ploskve, t navzdol
      const n = f.n, side = Math.abs(n[0]) > 0.6;
      let S, T;
      const e = f.v.map((p, i) => sub(f.v[(i + 1) % f.v.length], p)).sort((p, q) => Math.hypot(...q) - Math.hypot(...p));
      if (f.kind === 'cap' && side) { S = [0, 0, -1]; T = unit(cross(n, S)); S = unit(cross(T, n)); if (T[1] > 0) { T = T.map(v => -v); } }
      else { S = unit(e[0]); T = unit(cross(n, S)); if (T[1] > 0.01 || Math.abs(T[1]) <= 0.01 && T[2] < 0) T = T.map(v => -v); if (S[2] > 0.01 || Math.abs(S[2]) <= 0.01 && S[0] < 0) S = S.map(v => -v); }
      const c = f.v.map(p => [dot(p, S), dot(p, T)]), s0 = Math.min(...c.map(p => p[0])), t0 = Math.min(...c.map(p => p[1])), W = Math.max(...c.map(p => p[0])) - s0, H = Math.max(...c.map(p => p[1])) - t0;
      if (W < 1e-3 || H < 1e-3) continue;
      const w = Math.max(1, Math.round(W)), h = Math.max(1, Math.round(H)), o0 = f.v[0], a0 = c[0];
      const px = new Uint8Array(w * h * 4);
      for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
        const s = s0 + (i + 0.5) * W / w - a0[0], t = t0 + (j + 0.5) * H / h - a0[1], m = [0, 1, 2].map(k => o0[k] + S[k] * s + T[k] * t);
        px.set(this.texel(f, m, i, j, w, h, side), (j * w + i) * 4);
      }
      const key = w + 'x' + h + ':' + Buffer.from(px).toString('base64');
      let r = rects.find(q => q.key === key);
      if (!r) rects.push(r = { key, w, h, px });
      const uv = c.map(p => [(p[0] - s0) / W * w, (p[1] - t0) / H * h]);
      // mnogokotnik v stirice
      const q = f.v.map((p, i) => ({ p, uv: uv[i] }));
      for (let i = 1; i + 1 < q.length; i += 2) quads.push({ part: f.part, n, r, v: [q[0], q[i], q[i + 1], q[Math.min(i + 2, q.length - 1)]], glow: MAT[f.mat].kind === 'glow' });
    }
    // zlaganje na polico, okrog vsake ploskve en ponovljen piksel
    rects.sort((a, b) => b.h - a.h || b.w - a.w);
    let W = 64, H = 64;
    for (;;) {
      let x = 0, y = 0, row = 0, ok = true;
      for (const r of rects) { if (x + r.w + 2 > W) { x = 0; y += row; row = 0; } if (y + r.h + 2 > H || r.w + 2 > W) { ok = false; break; } r.x = x + 1; r.y = y + 1; x += r.w + 2; row = Math.max(row, r.h + 2); }
      if (ok) break;
      if (W <= H) W *= 2; else H *= 2;
    }
    const img = new Uint8Array(W * H * 4);
    for (const r of rects) for (let j = -1; j <= r.h; j++) for (let i = -1; i <= r.w; i++) { const a = Math.min(r.h - 1, Math.max(0, j)) * r.w + Math.min(r.w - 1, Math.max(0, i)); img.set(r.px.subarray(a * 4, a * 4 + 4), ((r.y + j) * W + r.x + i) * 4); }
    return { id: this.id, W, H, img, points: this.points, quads: quads.map(q => ({ part: q.part, n: q.n, v: q.v.map(k => [k.p[0], k.p[1], k.p[2], (q.r.x + k.uv[0]) / W, (q.r.y + k.uv[1]) / H]) })) };
  }

  texel(f, m, i, j, w, h, side) {
    let mat = MAT[f.mat], tone = 2, o = f.o;
    const [x, y, l] = m, id = f.id;
    let mul = 1;
    if (side || Math.abs(f.n[0]) > 0.35) for (const d of o.d || []) {
      // nalepka [l0, l1, y0, y1, material ali ton, stran]
      if (l >= d[0] && l < d[1] && y >= d[2] && y < d[3] && (!d[5] || Math.sign(x) === d[5])) { if (typeof d[4] === 'string') { mat = MAT[d[4]]; tone = 2; } else { tone += d[4]; } mul = 0; }
    }
    if (f.n[1] > 0.6) for (const d of o.u || []) if (l >= d[0] && l < d[1] && Math.abs(x) <= d[2]) { if (typeof d[3] === 'string') { mat = MAT[d[3]]; } else { tone += d[3]; } mul = 0; }
    const li = Math.floor(l), yi = Math.floor(y * 1.0), k = h2(li, yi, id), up = f.n[1];
    if (mul) {
      if (mat.kind === 'wood') { const row = side ? Math.floor(y) : Math.floor(x); tone += h2(row, id, 5) > 0.6 ? 0.7 : h2(row, id, 5) < 0.25 ? -0.8 : 0; if (h2(Math.floor((l + h2(row, 2, id) * 9) / 5), row, id) > 0.74) tone -= 0.9; }
      else if (mat.kind === 'metal') { if (k > 0.93) tone += 0.6; else if (k < 0.06) tone -= 0.5; }
      else if (mat.kind === 'poly') { if (k > 0.88) tone += 0.5; else if (k < 0.12) tone -= 0.5; }
      else if (mat.kind === 'rubber') tone += j % 2 ? 0.7 : -0.7;
      // rebra: 'l' prek dolzine, 'y' po visini, 'x' pike
      if (o.s === 'l') tone += ((li % (o.q || 2)) + (o.q || 2)) % (o.q || 2) ? 0.3 : -1.1;
      if (o.s === 'y') tone += ((yi % 2) + 2) % 2 ? 0.4 : -0.9;
      if (o.s === 'x') tone += (li + yi & 1) ? 0.45 : -0.75;
    }
    if (mat.kind === 'glass') tone = i + j < Math.max(w, h) * 0.55 ? 3.6 : i + j < Math.max(w, h) * 0.8 ? 2.6 : 1.4;
    if (mat.kind === 'metal' || mat.kind === 'poly' || mat.kind === 'wood' || mat.kind === 'flat') {
      if (side) {
        // rob svetlobe zgoraj, sence spodaj
        if (j === 0 && h > 1) tone += 1; if (j === h - 1 && h > 2) tone -= 1;
        if (h > 5) tone += j < h * 0.35 ? 0.35 : j > h * 0.7 ? -0.35 : 0;
        if (w > 4 && (i === 0 || i === w - 1)) tone -= 0.45;
      } else if (up > 0.5) { tone += 0.9; if (w > 4 && (i === 0 || i === w - 1)) tone += 0.3; }
      else if (up < -0.5) tone -= 1.2;
      else if (Math.abs(f.n[2]) > 0.6) { tone += j === 0 ? 0.6 : -0.2; }
    }
    tone = Math.max(0, Math.min(4, tone));
    const a = Math.floor(tone), b = Math.min(4, a + 1), t = Math.round((tone - a) * 2) / 2, c = mat.ramp;
    return [0, 1, 2].map(q => Math.round(c[a][q] + (c[b][q] - c[a][q]) * t)).concat(255);
  }
}

// ---- PNG
const CRC = Array.from({ length: 256 }, (_, n) => { for (let k = 0; k < 8; k++) n = n & 1 ? 0xEDB88320 ^ n >>> 1 : n >>> 1; return n >>> 0; });
const crc = b => { let c = ~0; for (const v of b) c = CRC[(c ^ v) & 255] ^ c >>> 8; return ~c >>> 0; };
const chunk = (t, d) => { const b = Buffer.concat([Buffer.from(t), d]), o = Buffer.alloc(d.length + 12); o.writeUInt32BE(d.length, 0); b.copy(o, 4); o.writeUInt32BE(crc(b), d.length + 8); return o; };
export function png(W, H, px) {
  const raw = Buffer.alloc(H * (W * 4 + 1)), head = Buffer.alloc(13);
  for (let y = 0; y < H; y++) Buffer.from(px.buffer, px.byteOffset + y * W * 4, W * 4).copy(raw, y * (W * 4 + 1) + 1);
  head.writeUInt32BE(W, 0); head.writeUInt32BE(H, 4); head[8] = 8; head[9] = 6;
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]);
}
export function unpng(b) {
  let p = 8, W, H, ct, bd, pal, trns, dat = [];
  while (p < b.length) { const n = b.readUInt32BE(p), t = b.toString('latin1', p + 4, p + 8), d = b.subarray(p + 8, p + 8 + n); if (t === 'IHDR') { W = d.readUInt32BE(0); H = d.readUInt32BE(4); bd = d[8]; ct = d[9]; } else if (t === 'PLTE') pal = d; else if (t === 'tRNS') trns = d; else if (t === 'IDAT') dat.push(d); p += n + 12; }
  const raw = inflateSync(Buffer.concat(dat)), ch = { 0: 1, 2: 3, 3: 1, 4: 2, 6: 4 }[ct], bits = ch * bd, line = Math.ceil(W * bits / 8), bp = Math.max(1, bits >> 3), out = new Uint8Array(W * H * 4), rows = Buffer.alloc(line * H);
  for (let y = 0; y < H; y++) { const f = raw[y * (line + 1)]; for (let x = 0; x < line; x++) { const a = x >= bp ? rows[y * line + x - bp] : 0, u = y ? rows[(y - 1) * line + x] : 0, c = x >= bp && y ? rows[(y - 1) * line + x - bp] : 0; let v = raw[y * (line + 1) + 1 + x]; if (f === 1) v += a; else if (f === 2) v += u; else if (f === 3) v += a + u >> 1; else if (f === 4) { const q = a + u - c, pa = Math.abs(q - a), pb = Math.abs(q - u), pc = Math.abs(q - c); v += pa <= pb && pa <= pc ? a : pb <= pc ? u : c; } rows[y * line + x] = v; } }
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { const o = (y * W + x) * 4, g = k => bd === 8 ? rows[y * line + x * ch + k] : (rows[y * line + (x * bd >> 3)] >> 8 - bd - (x * bd & 7) & (1 << bd) - 1); if (ct === 3) { const i = g(0); out.set([pal[i * 3], pal[i * 3 + 1], pal[i * 3 + 2], trns && i < trns.length ? trns[i] : 255], o); } else if (ct === 2) out.set([g(0), g(1), g(2), 255], o); else if (ct === 6) out.set([g(0), g(1), g(2), g(3)], o); else { const v = bd === 8 ? g(0) : g(0) * 255 / ((1 << bd) - 1); out.set([v, v, v, ct === 4 ? g(1) : 255], o); } }
  return { W, H, px: out };
}

/** .mesh: 'RWG1', stevilo delov, za vsak del ime, stevilo stiric in za vsako 4 x (x, y, l v 1/256 enote; u, v v 1/65535) in normala. */
export function mesh(m) {
  const parts = [...new Set(m.quads.map(q => q.part))], out = [Buffer.from('RWG1'), Buffer.from([parts.length])];
  for (const p of parts) {
    const qs = m.quads.filter(q => q.part === p), name = Buffer.from(p), b = Buffer.alloc(1 + name.length + 2 + qs.length * 43);
    b[0] = name.length; name.copy(b, 1); let o = 1 + name.length; b.writeUInt16BE(qs.length, o); o += 2;
    for (const q of qs) { for (const k of q.n) o = b.writeInt8(Math.round(k * 127), o); for (const v of q.v) { for (let i = 0; i < 3; i++) o = b.writeInt16BE(Math.round(v[i] * 256), o); o = b.writeUInt16BE(Math.round(Math.min(1, Math.max(0, v[3])) * 65535), o); o = b.writeUInt16BE(Math.round(Math.min(1, Math.max(0, v[4])) * 65535), o); } }
    out.push(b);
  }
  return Buffer.concat(out);
}

// ---- predogled: programski izris z globino
/** view: funkcija tocke (x, y, l) -> [sx, sy, globina]. light v prostoru modela. */
export function draw(img, IW, IH, zb, m, view, light = unit([0.45, 0.8, 0.35]), hide = () => false) {
  for (const q of m.quads) {
    if (hide(q.part)) continue;
    const p = q.v.map(v => [...view(v), v[3], v[4]]), sh = 0.62 + 0.38 * Math.max(0, dot(q.n, light)) + 0.12 * Math.max(0, dot(q.n, [-light[0], light[1], -light[2]]));
    for (const [a, b, c] of [[p[0], p[1], p[2]], [p[0], p[2], p[3]]]) {
      const ar = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]);
      if (Math.abs(ar) < 1e-9 || !isFinite(ar)) continue;
      for (let y = Math.max(0, Math.floor(Math.min(a[1], b[1], c[1]))); y <= Math.min(IH - 1, Math.ceil(Math.max(a[1], b[1], c[1]))); y++) for (let x = Math.max(0, Math.floor(Math.min(a[0], b[0], c[0]))); x <= Math.min(IW - 1, Math.ceil(Math.max(a[0], b[0], c[0]))); x++) {
        const w1 = ((x + 0.5 - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (y + 0.5 - a[1])) / ar, w2 = ((b[0] - a[0]) * (y + 0.5 - a[1]) - (x + 0.5 - a[0]) * (b[1] - a[1])) / ar, w0 = 1 - w1 - w2;
        if (w0 < -1e-6 || w1 < -1e-6 || w2 < -1e-6) continue;
        const z = w0 * a[2] + w1 * b[2] + w2 * c[2], i = y * IW + x; if (z >= zb[i]) continue;
        // perspektivno pravilno, ce pogled poda 1/w v globini (a[5])
        const u = w0 * a[3] + w1 * b[3] + w2 * c[3], v = w0 * a[4] + w1 * b[4] + w2 * c[4];
        const tx = Math.min(m.W - 1, Math.max(0, Math.floor(u * m.W))), ty = Math.min(m.H - 1, Math.max(0, Math.floor(v * m.H))), k = (ty * m.W + tx) * 4;
        if (m.img[k + 3] < 30) continue;
        zb[i] = z; for (let e = 0; e < 3; e++) img[i * 4 + e] = Math.min(255, (q.tint ? m.img[k + e] * 0.45 + q.tint[e] * 0.55 : m.img[k + e]) * sh); img[i * 4 + 3] = 255;
      }
    }
  }
}

/** List slik: za vsak model bok, sprednji in zadnji cetrt-pogled. */
export function sheet(models, { cols = 2, cw = 620, ch = 230, s = 5.2 } = {}) {
  const rows = Math.ceil(models.length / cols), W = cols * cw, H = rows * ch, img = new Uint8Array(W * H * 4), zb = new Float32Array(W * H).fill(1e9);
  for (let i = 0; i < W * H; i++) img.set((Math.floor(i / W / ch) + Math.floor(i % W / cw)) % 2 ? [120, 158, 204, 255] : [132, 170, 214, 255], i * 4);
  models.forEach((m, n) => {
    const ox = n % cols * cw, oy = Math.floor(n / cols) * ch, all = m.quads.flatMap(q => q.v), lo = Math.min(...all.map(v => v[2])), hi = Math.max(...all.map(v => v[2])), ylo = Math.min(...all.map(v => v[1])), yhi = Math.max(...all.map(v => v[1]));
    const k = Math.min(s, (cw * 0.52) / (hi - lo), (ch * 0.9) / (yhi - ylo)), cl = (lo + hi) / 2, cy = (ylo + yhi) / 2;
    const clip = f => v => { const p = f(v); return p; };
    // desni bok: naprej = desno
    draw(img, W, H, zb, m, clip(v => [ox + cw * 0.275 + (v[2] - cl) * k, oy + ch * 0.5 - (v[1] - cy) * k, -v[0]]));
    // cetrt-pogled od spredaj levo in kot v prvi osebi od zadaj
    const rot = (yaw, pitch, kk, X, Y) => v => { const a = yaw * Math.PI / 180, b = pitch * Math.PI / 180, l = v[2] - cl, x = v[0], y = v[1] - cy; const X1 = x * Math.cos(a) + l * Math.sin(a), Z1 = -x * Math.sin(a) + l * Math.cos(a), Y1 = y * Math.cos(b) + Z1 * Math.sin(b), Z2 = Z1 * Math.cos(b) - y * Math.sin(b); return [ox + cw * X + X1 * kk, oy + ch * Y - Y1 * kk, Z2]; };
    draw(img, W, H, zb, m, rot(-52, 22, k * 0.82, 0.77, 0.32));
    draw(img, W, H, zb, m, rot(140, -20, k * 0.82, 0.77, 0.72));
  });
  return png(W, H, img);
}
