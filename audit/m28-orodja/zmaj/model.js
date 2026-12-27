// M28: builds the ice dragon (model, texture) into the creature pack ice_dragon. node audit/m28-orodja/zmaj/model.js
// Own coordinates: pixels, he looks to -z, his right hand is at +x, y up; 8 pixels are one block (the pack has scale 2). Two texels a pixel.
const fs = require('fs'), zlib = require('zlib'), path = require('path');
const out = path.resolve(__dirname, '../../../dev/src/patch/resources/assets/customnpcs/rig/creatures/ice_dragon');
const D = 2, TW = 1024, TH = 512, img = new Uint8Array(TW * TH * 4);
let seed = 7; const rnd = () => (seed = (seed * 1103515245 + 12345) & 0x7fffffff) / 0x7fffffff;
const hash = (x, y, s) => { let h = Math.imul(x | 0, 374761393) + Math.imul(y | 0, 668265263) + Math.imul(s | 0, 1274126177); h = Math.imul(h ^ h >>> 13, 1103515245); return ((h ^ h >>> 16) & 0xffff) / 65535; };
const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * Math.max(0, Math.min(1, t)));
const hex = s => [1, 3, 5].map(i => parseInt(s.substr(i, 2), 16));
const smooth = (x, y, s) => { const a = Math.floor(x), b = Math.floor(y), u = x - a, v = y - b; return (hash(a, b, s) * (1 - u) + hash(a + 1, b, s) * u) * (1 - v) + (hash(a, b + 1, s) * (1 - u) + hash(a + 1, b + 1, s) * u) * v; };
// ---- materials: (face, u, v in texels, width, height, cube) -> [r, g, b, a]
const BACK = hex('#22374f'), FLANK = hex('#3f6787'), LOW = hex('#6f9fbb'), BELLY = hex('#c4dfe8'), FROST = hex('#eaf8ff'), DEEP = hex('#0f1d2e');
function scales(f, u, v, w, h, c) {
  const up = f === 'up', down = f === 'down', t = up ? 0 : down ? 1 : (v + .5) / h, y = c.o[1] + c.s[1] * (1 - t), k = c.belly == null ? t : 1 - (y - c.belly) / 18;
  let col = up ? BACK : k < .55 ? mix(BACK, FLANK, k / .55) : mix(FLANK, LOW, (k - .55) / .45);
  if (down || c.plates && k > .86) { // broad plates across the belly
    const p = down ? v : u, r = (p % 5) / 5; col = mix(BELLY, LOW, r > .75 ? .9 : r * .35); return [...col.map(x => x * (.93 + .1 * hash(u, v, 5))), 255];
  }
  const row = Math.floor(v / 3), sx = (u + (row & 1) * 2) % 4, sy = v % 3; // rows of scales, each with a light head and a dark rim
  let l = sy === 2 ? .72 : sx === 3 ? .8 : sy === 0 && sx === 1 ? 1.22 : 1.02;
  l *= .9 + .2 * hash(Math.floor((u + (row & 1) * 2) / 4), row, c.n);
  col = col.map(x => x * l);
  const frost = smooth(u / 5, v / 5, c.n) + .35 * hash(u, v, c.n + 1); // rime lies on what looks up
  if (up && frost > .82) { col = mix(col, FROST, .75); } else if (!up && t < .3 && frost > 1.0) { col = mix(col, FROST, .55); }
  return [...col, 255];
}
function ice(f, u, v, w, h, c) {
  const d = (u + v * 1.7 + c.n * 3) % 9, e = Math.min(u, w - 1 - u) === 0; let col = mix(hex('#4fb7e6'), hex('#dff8ff'), f === 'up' ? .75 : 1 - (v + .5) / h * .9);
  col = d < 1.5 ? mix(col, [255, 255, 255], .75) : d < 4 ? mix(col, hex('#2f86c4'), .22) : col; if (e && w > 2) { col = mix(col, [255, 255, 255], .35); }
  return [...col, 255];
}
function horn(f, u, v, w, h, c) { const l = h > w ? v : u, r = l % 4; return [...mix(hex('#d8e6ec'), hex('#5b7890'), (r === 3 ? .8 : r * .12) + .18 * hash(u, v, c.n)), 255]; }
function bone(f, u, v, w, h, c) { return [...mix(BACK, FLANK, f === 'up' ? .5 : .15 + .3 * hash(u >> 1, v >> 1, c.n)).map(x => x * (v % 4 === 3 ? .8 : 1.08)), 255]; }
function tooth(f, u, v) { return [...mix(hex('#f4fbff'), hex('#a9c9d8'), hash(u, v, 3) * .6), 255]; }
function claw(f, u, v, w, h) { return [...mix(hex('#9fd8ee'), hex('#1c3044'), (v + .5) / h * .8), 255]; }
function mouth(f, u, v, w, h, c) { return [...mix(hex('#1b3d5e'), hex('#2f7fa8'), .5 * hash(u >> 1, v >> 1, c.n)), 255]; }
function eye(f, u, v, w, h) { return [...(w > 2 && Math.abs(u - (w - 1) / 2) < .6 ? hex('#0a2a48') : v === 0 ? hex('#ffffff') : hex('#7ff0ff')), 255]; }
function shine(f, u, v, w, h) { const y = (v + .5) / h; return [90, 215, 255, f === 'up' ? 0 : Math.round(150 * Math.pow(f === 'down' ? 1 : y, 1.6) * (.7 + .3 * hash(u, v, 9)))]; }
/** Skin of a wing between two rays: inside(x, z) in pixels says how near the edge is (<0 outside). */
function skin(inside, veins) {
  return (f, u, v, w, h, c) => {
    if (f === 'down') { v = h - 1 - v; } const x = (f === 'down' || f === 'up' ? (c.mirror ? w - 1 - u : u) : u) / D + .25, z = v / D + .25, e = inside(x, z);
    if (e < 0) { return [0, 0, 0, 0]; }
    const far = Math.min(1, veins(x, z).out), n = smooth(x / 4, z / 4, 11), vein = veins(x, z).line;
    let col = mix(hex('#17304d'), hex('#4aa3c7'), far * .85 + n * .25 - .1);
    if (e < 1.1) { col = mix(col, FROST, .7); } else if (vein < .45) { col = mix(col, hex('#0f2338'), .65); } else if (vein < 1) { col = mix(col, hex('#8fdcf2'), .25); }
    if (far > .55 && n + .3 * hash(u, v, 12) > .85) { col = mix(col, FROST, .4); }
    if (e < 2.4 && hash(Math.floor(x / 1.5), Math.floor(z / 1.5), 21) > .86) { return [0, 0, 0, 0]; } // torn a little: he is old
    return [...col.map(k => k * (f === 'down' ? 1.12 : 1)), 255];
  };
}
// ---- atlas
let sx = 0, sy = 0, sh = 0; const seen = new Map();
const faces = [], bones = [];
function place(w, h) { if (sx + w > TW) { sx = 0; sy += sh; sh = 0; } if (sy + h > TH) { throw Error('atlas full'); } const p = [sx, sy]; sx += w; sh = Math.max(sh, h); return p; }
function B(name, parent, pivot, o = {}) { const b = { name, parent, pivot, rot: o.rot || [0, 0, 0], render: o.render, cubes: [] }; bones.push(b); return b; }
let count = 0;
/** o: corner, s: size, m: material; opt: rot [x,y,z] about piv, only: faces, belly: height where the belly begins. */
function C(b, o, s, m, opt = {}) { b.cubes.push({ o, s, m, n: ++count, ...opt }); }
function pack() {
  for (const b of bones) for (const c of b.cubes) for (const f of ['north', 'south', 'east', 'west', 'up', 'down']) {
    if (c.only && !c.only.includes(f)) { continue; }
    const [a, d] = f === 'north' || f === 'south' ? [c.s[0], c.s[1]] : f === 'up' || f === 'down' ? [c.s[0], c.s[2]] : [c.s[2], c.s[1]];
    if (a <= 0 || d <= 0) { continue; }
    faces.push({ c, f, w: Math.max(1, Math.round(a * D)), h: Math.max(1, Math.round(d * D)) });
  }
  faces.sort((p, q) => q.h - p.h || q.w - p.w);
  for (const x of faces) {
    const key = x.c.share ? x.c.share + (x.f === 'down' ? 'd' : 'u') : null; let p = key && seen.get(key);
    if (!p) { p = place(x.w, x.h); if (key) { seen.set(key, p); }
      for (let v = 0; v < x.h; v++) for (let u = 0; u < x.w; u++) { const k = x.c.m(x.f, u, v, x.w, x.h, x.c), i = ((p[1] + v) * TW + p[0] + u) * 4; for (let j = 0; j < 4; j++) { img[i + j] = Math.max(0, Math.min(255, k[j])); } } }
    (x.c.uv = x.c.uv || {})[x.f] = { uv: p, uv_size: [x.w, x.h] };
  }
}
/** A crystal: two pieces, the upper one thinner, leaning. */
function crystal(b, x, y, z, w, l, rx, rz, m = ice) { const r = { rot: [rx, 0, rz], piv: [x, y, z] }; C(b, [x - w / 2, y - 1, z - w / 2], [w, l * .6 + 1, w], m, r); C(b, [x - w * .3, y + l * .6, z - w * .3], [w * .6, l * .4, w * .6], m, r); }

// ---- the body
const root = B('root', null, [0, 0, 0]);
const body = B('body', 'root', [0, 26, 2]);
C(body, [-8, 17, -12], [16, 16, 18], scales, { belly: 17, plates: 1 });
C(body, [-6.5, 15.5, -11], [13, 3, 16], scales, { belly: 17, plates: 1 });
C(body, [-9, 24, -10], [18, 8, 11], scales, { belly: 17 });
C(body, [-3, 32, -11], [6, 2.4, 17], scales, { belly: 17 });
const hips = B('hips', 'body', [0, 26, 6]);
C(hips, [-7, 18.5, 5], [14, 13.5, 16], scales, { belly: 17, plates: 1 });
C(hips, [-2.5, 31, 5], [5, 2, 15], scales, { belly: 17 });
const sp = B('spikes', 'body', [0, 33, 0], { render: 'glow' }), sp2 = B('spikes2', 'hips', [0, 33, 8], { render: 'glow' });
for (const [z, l] of [[-9, 6.5], [-4.5, 8], [0, 8.5], [4, 7.5]]) { crystal(sp, 0, 33.5, z, 2, l, 38, 0); }
for (const [z, l] of [[8.5, 7], [13, 6], [17.5, 5]]) { crystal(sp2, 0, 32, z, 1.8, l, 42, 0); }
for (const s of [-1, 1]) { crystal(sp, s * 6.5, 32, -7, 1.6, 6, 40, -s * 26); crystal(sp, s * 7, 31.5, -2, 1.4, 5, 44, -s * 32); }
// ---- neck and head
let up = 'body';
for (let i = 0; i < 7; i++) {
  const z = -11 - i * 7, w = 10 - i * .62, h = 10.5 - i * .6, y = 28.5, n = B('neck' + (i + 1), up, [0, y, z]); up = n.name;
  C(n, [-w / 2, y - h / 2, z - 7.6], [w, h, 8.6], scales, { belly: y - h / 2, plates: 1 });
  const g = B('nspike' + (i + 1), n.name, [0, y + h / 2, z - 4], { render: 'glow' }); crystal(g, 0, y + h / 2, z - 3, 1.6, 5.4 - i * .3, 40, 0);
  const l = B('light' + (i + 1), n.name, [0, y, z - 3.5], { render: 'add' }); C(l, [-w / 2 - .3, y - h / 2 - .3, z - 7.6], [w + .6, h * .8, 8.6], shine, { only: ['east', 'west', 'down'] });
}
const HZ = -60, HY = 28.5, head = B('head', up, [0, HY, HZ]);
C(head, [-5, HY - 2.6, HZ - 11], [10, 7.6, 12.5], scales, { belly: HY - 8 });
C(head, [-5.6, HY + 2.6, HZ - 9], [11.2, 3, 7], scales, { belly: HY - 8 });
C(head, [-3.7, HY - 2.2, HZ - 22], [7.4, 5, 12], scales, { belly: HY - 8 });
C(head, [-2.4, HY + 2, HZ - 21], [4.8, 1.8, 11], scales, { belly: HY - 8 });
C(head, [-3.2, HY + 2.2, HZ - 22.4], [2.2, 1.6, 2.6], scales, { belly: HY - 8 }); C(head, [1, HY + 2.2, HZ - 22.4], [2.2, 1.6, 2.6], scales, { belly: HY - 8 });
C(head, [-3.3, HY - 2.35, HZ - 21.5], [6.6, .3, 21], mouth, { only: ['down'] });
for (const s of [-1, 1]) {
  // brow, cheek, two horns and a fan of ice behind the jaw
  C(head, [s * 4.4 - 1.1, HY + 4, HZ - 11.6], [2.2, 1.8, 7], horn, { rot: [-14, 0, 0], piv: [s * 4.4, HY + 4, HZ - 8] });
  C(head, [s * 4.6 - 1, HY - 2.4, HZ - 6], [2, 4, 6], scales, { belly: HY - 8 });
  let y = HY + 5, z = HZ - 2.5, a = 13; for (let k = 0, w = 3, l = 8.5; k < 4; k++, w *= .74, l *= .84, a += k < 2 ? 4 : 16) { // sweeps back and curls up
    C(head, [s * (3.4 + k * .9) - w / 2, y - w / 2, z], [w, w, l + .8], horn, { rot: [-a, s * 7, 0], piv: [s * (3.4 + k * .9), y, z] });
    y += Math.sin(a * Math.PI / 180) * l; z += Math.cos(a * Math.PI / 180) * l; }
  C(head, [s * 4.6 - .8, HY + .4, HZ - .5], [1.6, 1.6, 9], horn, { rot: [6, s * 26, 0], piv: [s * 4.6, HY + 1, HZ] });
  for (let k = 0; k < 6; k++) { const l = k === 0 ? 2.8 : k === 1 ? 2.2 : 1.5; C(head, [s * 3.2 - .45, HY - 2.2 - l, HZ - 21.4 + k * 2.9], [.9, l, .9], tooth); }
}
const hc = B('crest', 'head', [0, HY + 5, HZ - 4], { render: 'glow' });
for (const s of [-1, 1]) { crystal(hc, s * 5.2, HY - .5, HZ - 1, 1.3, 6.5, 72, -s * 46); crystal(hc, s * 5, HY - 2, HZ - 2, 1.1, 5, 84, -s * 60); }
crystal(hc, 0, HY + 5.4, HZ - 3, 1.8, 6, 48, 0); crystal(hc, 0, HY + 5, HZ - 7, 1.4, 4, 40, 0);
const eyes = B('eyes', 'head', [0, HY + 2, HZ - 8], { render: 'glow' });
for (const s of [-1, 1]) { C(eyes, [s * 5.05 - .15, HY + 1.6, HZ - 10.4], [.3, 1.8, 3], eye, { rot: [-12, 0, 0], piv: [s * 5, HY + 2.4, HZ - 9] }); C(eyes, [s * 4.3 - .7, HY + 1.7, HZ - 11.12], [1.4, 1.5, .2], eye); }
const jaw = B('jaw', 'head', [0, HY - 2.4, HZ - 2]);
C(jaw, [-3.4, HY - 5, HZ - 20.6], [6.8, 2.4, 13], scales, { belly: HY - 5, plates: 1 }); C(jaw, [-4.4, HY - 5.4, HZ - 8.4], [8.8, 3, 8.4], scales, { belly: HY - 5.4, plates: 1 });
C(jaw, [-2.9, HY - 2.62, HZ - 20], [5.8, .3, 18], mouth, { only: ['up'] });
C(jaw, [-1.3, HY - 2.5, HZ - 17], [2.6, .7, 13], mouth);
for (const s of [-1, 1]) for (let k = 0; k < 5; k++) { const l = k === 0 ? 2.4 : 1.3; C(jaw, [s * 2.9 - .4, HY - 2.7, HZ - 20.2 + k * 2.9], [.8, l, .8], tooth); }
const beard = B('beard', 'jaw', [0, HY - 5, HZ - 16], { render: 'glow' });
for (const [x, z, l] of [[0, -18, 5], [-1.8, -15.5, 3.6], [1.8, -15.5, 3.6], [0, -13, 4], [-2.4, -10, 2.8], [2.4, -10, 2.8]]) { crystal(beard, x, HY - 5, HZ + z, 1, l, 166, 0); }
// ---- tail
up = 'hips';
for (let i = 0; i < 11; i++) {
  const z = 20 + i * 8, k = i / 10, w = 10.5 * (1 - k) + 2.4 * k, h = 11 * (1 - k) + 2.4 * k, y = 26, t = B('tail' + (i + 1), up, [0, y, z]); up = t.name;
  C(t, [-w / 2, y - h / 2, z - .8], [w, h, 9], scales, { belly: y - h / 2 });
  const g = B('tspike' + (i + 1), t.name, [0, y, z], { render: 'glow' }); crystal(g, 0, y + h / 2 - .3, z + 2.5, 1.7 - k * .8, 5 - k * 2.4, 46, 0);
}
const tip = B('tip', up, [0, 26, 108], { render: 'glow' });
crystal(tip, 0, 26, 108, 2.6, 13, 90, 0); for (const s of [-1, 1]) { crystal(tip, s * .8, 26, 107, 1.8, 9, 74, -s * 38); crystal(tip, 0, 26 + s * .8, 107, 1.8, 8, 90 - s * 36, 0); }
// ---- legs
for (const [q, s] of [['r', 1], ['l', -1]]) {
  const a = B('arm_' + q, 'body', [s * 7.5, 21, -7]); C(a, [s * 8.5 - 3, 9.5, -10.5], [6, 14, 7.5], scales, { belly: 6 });
  const a2 = B('fore_' + q, a.name, [s * 8.5, 11, -6]); C(a2, [s * 8.5 - 2.3, 1.5, -8.6], [4.6, 11, 5], scales, { belly: -2 }); C(a2, [s * 8.5 - .7, 9.5, -4.4], [1.4, 1.6, 4.5], horn, { rot: [-20, 0, 0], piv: [s * 8.5, 10, -4] });
  const a3 = B('hand_' + q, a2.name, [s * 8.5, 2.2, -6.2]); C(a3, [s * 8.5 - 3, 0, -10], [6, 2.8, 6.4], scales, { belly: -6 });
  for (const x of [-2.1, 0, 2.1]) { C(a3, [s * 8.5 + x - .75, .2, -13.4], [1.5, 1.7, 4], scales, { belly: -6 }); C(a3, [s * 8.5 + x - .5, -.1, -15.8], [1, 1.2, 3], claw, { rot: [-12, 0, 0], piv: [s * 8.5 + x, .5, -13.4] }); }
  const l = B('leg_' + q, 'hips', [s * 6.5, 24, 14]); C(l, [s * 8 - 3.6, 10.5, 8.5], [7.2, 16, 11.5], scales, { belly: 8 });
  const l2 = B('shin_' + q, l.name, [s * 8, 13, 17.5]); C(l2, [s * 8 - 2.6, 3.6, 13.6], [5.2, 10.5, 6], scales, { belly: 0 });
  const l3 = B('foot_' + q, l2.name, [s * 8, 4.4, 17]); C(l3, [s * 8 - 3.3, 0, 10.6], [6.6, 3.4, 8.6], scales, { belly: -6 });
  for (const x of [-2.3, 0, 2.3]) { C(l3, [s * 8 + x - .85, .2, 7.2], [1.7, 1.9, 4], scales, { belly: -6 }); C(l3, [s * 8 + x - .55, -.1, 4.4], [1.1, 1.3, 3.4], claw, { rot: [-12, 0, 0], piv: [s * 8 + x, .5, 7] }); }
}
// ---- wings, spread flat at the height of the shoulder
const Y = 31, Z = -6, X1 = 7, X2 = 31, X3 = 65, F = [[8, 62, 27], [-20, 59, 26], [-46, 53, 27], [-73, 42, 0]]; // angle to the back (negative), length, angle to the next one
const line = (d, w) => ({ out: d, line: w });
const back4 = Math.tan(17 * Math.PI / 180);
const arcs = F.slice(0, 3).map(([a, l, d], i) => { const next = F[i + 1][1], t = d * Math.PI / 180; return skin((x, z) => {
  const g = Math.atan2(z, x), r = Math.hypot(x, z); if (g > t + .02) { return -1; } const q = g / t, edge = l + (next - l) * q - 9.5 * Math.sin(Math.PI * q); return edge - r;
}, (x, z) => { const g = Math.atan2(z, x) / t, r = Math.hypot(x, z); return line(r / l, Math.min(...[.33, .66].map(p => Math.abs(g - p - .05 * Math.sin(r / 5)) * t * r))); }); });
const skin2 = skin((x, z) => { const side = X3 - X2 + z * back4 - x; if (side < 0) { return -1; } const q = x / (X3 - X2 + 12), edge = 31 + 9 * q - 9 * Math.sin(Math.PI * Math.min(1, q)); return edge - z; }, (x, z) => line(z / 38, Math.min(Math.abs((x + 40) / (z + 45) * 26 - 26), Math.abs((x + 40) / (z + 45) * 26 - 34))));
const skin1 = skin((x, z) => { const q = x / (X2 - X1), edge = 27 + 4 * q - 6 * Math.sin(Math.PI * q); return edge - z; }, (x, z) => line(z / 33, Math.abs(x - 9 - z * .1)));
for (const [q, s] of [['r', 1], ['l', -1]]) {
  const M = (b, x, y, z, w, h, d, m, o = {}) => C(b, [s > 0 ? x : -x - w, y, z], [w, h, d], m, { mirror: s < 0, ...o });
  const flat = { only: ['up', 'down'] }, P = (x, y, z) => [s * x, y, z];
  const a = B('wing_' + q, 'body', P(X1, Y, Z)); M(a, X1 - 1, Y - 2.6, Z - 2.6, X2 - X1 + 2, 5.2, 5.2, scales, { belly: Y - 8 });
  const as = B('skin1_' + q, a.name, P(X1, Y, Z)); M(as, X1, Y, Z, X2 - X1, 0, 31, skin1, { ...flat, share: 's1' + s });
  const b = B('elbow_' + q, a.name, P(X2, Y, Z)); M(b, X2 - 1, Y - 1.9, Z - 1.9, X3 - X2 + 1.5, 3.8, 3.8, bone);
  const bs = B('skin2_' + q, b.name, P(X2, Y, Z)); M(bs, X2, Y + .05, Z, X3 - X2 + 13, 0, 40, skin2, { ...flat, share: 's2' + s });
  const w = B('wrist_' + q, b.name, P(X3, Y, Z)); M(w, X3 - 1.6, Y - 1.7, Z - 2.2, 3.8, 3.4, 4, bone);
  const t = B('thumb_' + q, w.name, P(X3, Y, Z), { render: 'glow' }); C(t, [s * X3 - .9, Y - .9, Z - 8], [1.8, 1.8, 6.5], ice, { rot: [14, 0, 0], piv: P(X3, Y, Z - 1) });
  F.forEach(([an, l, d], i) => {
    const f = B('finger' + (i + 1) + '_' + q, w.name, P(X3, Y, Z), { rot: [0, s * an, 0] });
    M(f, X3, Y - 1, Z - 1, l * .5, 2, 2, bone); M(f, X3 + l * .5, Y - .65, Z - .65, l * .5, 1.3, 1.3, bone);
    if (i < 3) { const h = Math.ceil(Math.sin(d * Math.PI / 180) * l) + 1; M(f, X3, Y + .1 + i * .08, Z, l, 0, h, arcs[i], { ...flat, share: 'f' + i + s }); }
  });
}
// ---- writing
pack();
const r3 = v => Math.round(v * 1000) / 1000, neg = v => r3(v) === 0 ? 0 : r3(-v);
const file = { format_version: '1.12.0', 'minecraft:geometry': [{ description: { identifier: 'geometry.ice_dragon', texture_width: TW, texture_height: TH, visible_bounds_width: 30, visible_bounds_height: 16, visible_bounds_offset: [0, 4, 0] },
  bones: bones.map(b => ({ name: b.name, ...(b.parent ? { parent: b.parent } : {}), pivot: [neg(b.pivot[0]), r3(b.pivot[1]), r3(b.pivot[2])], ...(b.rot.some(x => x) ? { rotation: [neg(b.rot[0]), neg(b.rot[1]), r3(b.rot[2])] } : {}), ...(b.render ? { render: b.render } : {}),
    ...(b.cubes.length ? { cubes: b.cubes.map(c => ({ origin: [neg(c.o[0] + c.s[0]), r3(c.o[1]), r3(c.o[2])], size: c.s.map(r3), ...(c.rot ? { pivot: [neg(c.piv[0]), r3(c.piv[1]), r3(c.piv[2])], rotation: [neg(c.rot[0]), neg(c.rot[1]), r3(c.rot[2])] } : {}), uv: c.uv })) } : {}) })) }] };
fs.mkdirSync(out, { recursive: true });
fs.writeFileSync(out + '/model.geo.json', JSON.stringify(file));
const png = img => {
const raw = Buffer.alloc((TW * 4 + 1) * TH); for (let y = 0; y < TH; y++) { Buffer.from(img.buffer, y * TW * 4, TW * 4).copy(raw, y * (TW * 4 + 1) + 1); }
const crc = b => { let c = -1; for (const x of b) { c ^= x; for (let k = 0; k < 8; k++) { c = c >>> 1 ^ (c & 1 ? 0xedb88320 : 0); } } return (c ^ -1) >>> 0; };
const chunk = (t, d) => { const n = Buffer.alloc(4), e = Buffer.alloc(4), b = Buffer.concat([Buffer.from(t), d]); n.writeUInt32BE(d.length); e.writeUInt32BE(crc(b)); return Buffer.concat([n, b, e]); };
const hd = Buffer.alloc(13); hd.writeUInt32BE(TW, 0); hd.writeUInt32BE(TH, 4); hd[8] = 8; hd[9] = 6;
return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', hd), chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]); };
fs.writeFileSync(out + '/texture.png', png(img));
// One still picture as a clip: everything else is worked out while he moves (rework/dragon/DragonPose).
fs.writeFileSync(out + '/animations.json', JSON.stringify({ format_version: '1.8.0', animations: { idle: { loop: true, animation_length: 4, bones: { root: { position: { '0.0': [0, 0, 0] } } } } } }));
fs.writeFileSync(out + '/creature.json', JSON.stringify({ name: 'Mrazgaur', idle: 'idle', walk: '', hurt: '', death: '', scale: 2 }));
fs.writeFileSync(out + '/script.js', '// The ice dragon thinks in Java (noppes.npcs.rework.dragon); scripts may be added here.\n');
// The wyverns of his riders: the same bones, pale as snow, younger.
const pale = out.replace(/ice_dragon$/, 'ice_wyvern'), light = Uint8ClampedArray.from(img);
for (let i = 0; i < light.length; i += 4) { const l = (light[i] * .3 + light[i + 1] * .5 + light[i + 2] * .2) / 255, c = mix(mix([74, 84, 112], [176, 190, 212], Math.min(1, l * 2.1)), [250, 253, 255], Math.max(0, l * 1.6 - .5)); if (light[i + 2] - light[i] > 105) { continue; } for (let k = 0; k < 3; k++) { light[i + k] = c[k]; } }
fs.mkdirSync(pale, { recursive: true });
for (const f of ['model.geo.json', 'animations.json', 'script.js']) { fs.copyFileSync(out + '/' + f, pale + '/' + f); }
fs.writeFileSync(pale + '/texture.png', png(light));
fs.writeFileSync(pale + '/creature.json', JSON.stringify({ name: 'Ice Wyvern', idle: 'idle', walk: '', hurt: '', death: '', scale: .95 }));
console.log(bones.length, 'bones', count, 'cubes', faces.length, 'faces; atlas to', sy + sh, 'json', fs.statSync(out + '/model.geo.json').size);
