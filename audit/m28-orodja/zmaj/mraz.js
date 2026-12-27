// M28: the sprites of the breath: four puffs of cold, two crystals of snow, a glow, a shard. 256 x 64, 32 each, two rows.
const fs = require('fs'), zlib = require('zlib'), path = require('path'), W = 256, H = 64, img = Buffer.alloc(W * H * 4);
const hash = (x, y, s) => { let h = Math.imul(x, 374761393) + Math.imul(y, 668265263) + Math.imul(s, 1274126177); h = Math.imul(h ^ h >>> 13, 1103515245); return ((h ^ h >>> 16) & 0xffff) / 65535; };
const noise = (x, y, s) => { const a = Math.floor(x), b = Math.floor(y), u = x - a, v = y - b, e = t => t * t * (3 - 2 * t); return (hash(a, b, s) * (1 - e(u)) + hash(a + 1, b, s) * e(u)) * (1 - e(v)) + (hash(a, b + 1, s) * (1 - e(u)) + hash(a + 1, b + 1, s) * e(u)) * e(v); };
const put = (i, x, y, r, g, b, a) => { const k = ((i >> 3) * 32 + y) * W + (i & 7) * 32 + x; img[k * 4] = r; img[k * 4 + 1] = g; img[k * 4 + 2] = b; img[k * 4 + 3] = Math.max(0, Math.min(255, a)); };
for (let i = 0; i < 16; i++) for (let y = 0; y < 32; y++) for (let x = 0; x < 32; x++) {
  const dx = (x - 15.5) / 15.5, dy = (y - 15.5) / 15.5, r = Math.hypot(dx, dy), w = Math.atan2(dy, dx); let a = 0;
  if (i < 4) { const n = noise(x / 6, y / 6, i) * .6 + noise(x / 3, y / 3, i + 9) * .4; a = Math.max(0, 1 - r * (1 + .5 * (1 - n))) * (.45 + n * .75) * 235; }
  else if (i < 6) { const k = Math.abs(((w / (Math.PI / 3)) % 1 + 1.5) % 1 - .5) * Math.PI / 3 * r, twig = Math.abs(((r * 4 - k * 6) % 1 + 1) % 1 - .5); a = r < .95 && (k < .055 || i === 5 && r > .3 && k < .22 && twig < .1) ? 255 : r < .12 ? 255 : 0; }
  else if (i === 6) { a = Math.pow(Math.max(0, 1 - r), 2.2) * 255; }
  else if (i === 7) { const q = Math.abs(dx) * 3.2 + Math.abs(dy); a = q < .95 ? 255 - 90 * (dx > 0) : 0; }
  else if (i === 8) { const n = noise(x / 5, y / 5, 31) * .7 + noise(x / 2, y / 2, 32) * .3; a = Math.max(0, Math.min(1, (1.02 - r + (n - .5) * .7) * 3)) * (150 + 90 * n); } // rime on the ground
  put(i, x, y, 255, 255, 255, a);
}
const raw = Buffer.alloc((W * 4 + 1) * H); for (let y = 0; y < H; y++) { img.copy(raw, y * (W * 4 + 1) + 1, y * W * 4, (y + 1) * W * 4); }
const crc = b => { let c = -1; for (const x of b) { c ^= x; for (let k = 0; k < 8; k++) { c = c >>> 1 ^ (c & 1 ? 0xedb88320 : 0); } } return (c ^ -1) >>> 0; };
const chunk = (t, d) => { const n = Buffer.alloc(4), e = Buffer.alloc(4), b = Buffer.concat([Buffer.from(t), d]); n.writeUInt32BE(d.length); e.writeUInt32BE(crc(b)); return Buffer.concat([n, b, e]); };
const hd = Buffer.alloc(13); hd.writeUInt32BE(W, 0); hd.writeUInt32BE(H, 4); hd[8] = 8; hd[9] = 6;
fs.writeFileSync(path.resolve(__dirname, '../../../dev/src/patch/resources/assets/rwdragon/textures/frost.png'), Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', hd), chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]));
