// M28: wings.png 256 x 128: cloth of a wingsuit (outer 0..1/4, inner 1/4..1/2, between the legs 1/2..3/4, upper half), feathers (inner 0..1/4, outer 1/4..1/2, lower half), frame, charge.
const fs = require('fs'), zlib = require('zlib'), path = require('path'), W = 256, H = 128, img = Buffer.alloc(W * H * 4);
const hash = (x, y, s) => { let h = Math.imul(x, 374761393) + Math.imul(y, 668265263) + Math.imul(s, 1274126177); h = Math.imul(h ^ h >>> 13, 1103515245); return ((h ^ h >>> 16) & 0xffff) / 65535; };
const mix = (a, b, t) => a.map((x, i) => x + (b[i] - x) * Math.max(0, Math.min(1, t))), put = (x, y, c, a = 255) => { const k = (y * W + x) * 4; for (let i = 0; i < 3; i++) img[k + i] = Math.max(0, Math.min(255, c[i])); img[k + 3] = a; };
const CLOTH = [214, 232, 240], DARK = [46, 74, 104], LIGHT = [250, 254, 255];
for (let i = 0; i < 3; i++) for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
  const u = x / 63, v = y / 63, seam = i === 2 ? Math.abs(u - .5) * 64 < 1.2 || Math.abs(u - .25) * 64 < .8 || Math.abs(u - .75) * 64 < .8 : x % 21 < 1.6, waves = i === 2 ? .97 - .06 * Math.abs(Math.sin(u * Math.PI * 4)) : .93 + .07 * Math.cos((x % 21) / 21 * 6.283) - .02;
  let c = mix(CLOTH, DARK, v < .12 ? .85 : seam ? .7 : .12 + .14 * hash(x >> 1, y >> 1, i)); // dark band in front, seams, weave
  if (v > .3 && v < .38) { c = mix(c, DARK, .55); }
  if (v > .93) { c = mix(c, LIGHT, .7); }
  const edge = i === 2 ? .96 : 1 - .1 * Math.abs(Math.sin((x % 21) / 21 * Math.PI)); // scalloped behind
  put(i * 64 + x, y, c.map(k => k * (seam ? 1 : .92 + .12 * hash(x, y, 7)) * waves), v > edge ? 0 : 255);
}
for (let i = 0; i < 2; i++) for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
  const n = i ? 9 : 8, w = 64 / n, k = Math.floor(x / w), f = (x / w) % 1, long = i ? .97 - .02 * k : .82 + .02 * k, v = y / 63, round = long - .07 * Math.pow(Math.abs(f - .5) * 2, 3);
  const cover = .3 + .05 * Math.sin(x * .8), rows = v < cover; let c;
  if (rows) { const r = Math.floor(v * 64 / 5), g = ((x + (r & 1) * 3) % 6) / 6; c = mix([236, 246, 252], [150, 190, 214], (v * 64 % 5) / 5 * .7 + Math.abs(g - .5) * .4); }
  else { c = mix([226, 241, 250], [104, 154, 190], (v - cover) * 1.05); if (Math.abs(f - .5) < .09) { c = mix(c, [250, 254, 255], .6); } if (f < .1) { c = mix(c, [40, 66, 94], .6); } c = c.map(q => q * (.94 + .1 * hash(x, y >> 1, 3))); }
  put(i * 64 + x, 64 + y, v < .05 ? DARK : c, v > round ? 0 : 255);
}
for (let y = 0; y < 8; y++) for (let x = 0; x < 64; x++) { put(128 + x, 64 + y, mix([120, 140, 158], [52, 66, 84], y / 8 + .2 * hash(x, y, 5))); }
for (let y = 0; y < 40; y++) for (let x = 0; x < 64; x++) { const rim = y % 31 < 3 || x % 32 < 3 || x % 32 > 28, core = !rim && Math.abs(x % 32 - 16) < 6 && y > 6 && y < 26; put(192 + x, 64 + y, core ? mix([110, 220, 255], [235, 252, 255], hash(x, y, 8)) : rim ? [40, 52, 68] : [84, 100, 118]); }
const raw = Buffer.alloc((W * 4 + 1) * H); for (let y = 0; y < H; y++) { img.copy(raw, y * (W * 4 + 1) + 1, y * W * 4, (y + 1) * W * 4); }
const crc = b => { let c = -1; for (const x of b) { c ^= x; for (let k = 0; k < 8; k++) { c = c >>> 1 ^ (c & 1 ? 0xedb88320 : 0); } } return (c ^ -1) >>> 0; };
const chunk = (t, d) => { const n = Buffer.alloc(4), e = Buffer.alloc(4), b = Buffer.concat([Buffer.from(t), d]); n.writeUInt32BE(d.length); e.writeUInt32BE(crc(b)); return Buffer.concat([n, b, e]); };
const hd = Buffer.alloc(13); hd.writeUInt32BE(W, 0); hd.writeUInt32BE(H, 4); hd[8] = 8; hd[9] = 6;
fs.writeFileSync(path.resolve(__dirname, '../../../dev/src/patch/resources/assets/rwdragon/textures/wings.png'), Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', hd), chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]));
