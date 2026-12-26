// node ucinki.mjs : teksture bliska, sija, luknje in dima -> assets/rwguns/textures/fx, imena in zasluge
import { mkdirSync, writeFileSync, copyFileSync, existsSync } from 'node:fs';
import { png } from './lib.mjs';
const A = '../../dev/src/patch/resources/assets/rwguns', OUT = A + '/textures/fx';
mkdirSync(OUT, { recursive: true }); mkdirSync(A + '/lang', { recursive: true });
let seed = 7; const rnd = () => { seed = seed + 0x6D2B79F5 | 0; let t = Math.imul(seed ^ seed >>> 15, 1 | seed); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; };
const tex = (W, H, f) => { const p = new Uint8Array(W * H * 4); for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) p.set(f(x, y), (y * W + x) * 4); return png(W, H, p); };
// zvezda bliska: stirje razlicni, robovi po pikslih
const stars = Array.from({ length: 4 }, () => Array.from({ length: 5 + Math.floor(rnd() * 3) }, (_, i, a) => [rnd() * 0.7 + i * 1.05, 0.62 + rnd() * 0.38, 0.16 + rnd() * 0.12]));
writeFileSync(OUT + '/flash.png', tex(96, 24, (x, y) => { const s = stars[Math.floor(x / 24)], dx = (x % 24 - 11.5) / 12, dy = (y - 11.5) / 12, r = Math.hypot(dx, dy), a = Math.atan2(dy, dx); let k = r < 0.3 ? 1 : 0; for (const [q, len, w] of s) { const d = Math.abs(Math.atan2(Math.sin(a - q), Math.cos(a - q))), h = w * (1 - r / len) * 1.6; if (r < len && d * r < h * 0.5) k = Math.max(k, r < len * 0.55 ? 0.95 : 0.6); } return [255, 255, r < 0.35 ? 255 : 225, Math.round(k * 255)]; }));
writeFileSync(OUT + '/glow.png', tex(16, 16, (x, y) => { const r = Math.hypot(x - 7.5, y - 7.5) / 8; return [255, 255, 255, Math.round(255 * Math.max(0, 1 - r) ** 1.7)]; }));
writeFileSync(OUT + '/hole.png', tex(8, 8, (x, y) => { const r = Math.hypot(x - 3.5, y - 3.5) + (rnd() - 0.5) * 0.7; return r < 1.4 ? [8, 7, 7, 255] : r < 2.5 ? [30, 27, 25, 215] : r < 3.7 ? [60, 56, 52, 90] : [0, 0, 0, 0]; }));
writeFileSync(OUT + '/smoke.png', tex(64, 16, (x, y) => { const dx = x % 16 - 7.5, dy = y - 7.5, r = Math.hypot(dx, dy) / 7.6 + (rnd() - 0.5) * 0.22, c = 205 + Math.floor(rnd() * 5) * 10; return [c, c, c, r > 1 ? 0 : r > 0.72 ? 110 : r > 0.45 ? 185 : 235]; }));
writeFileSync(A + '/lang/en_us.lang', 'itemGroup.rwguns=Varied Commodities: Guns\nenchantment.rwguns.high_caliber=High Caliber\n');
const P = process.env.PIXELGUN || 'C:/Users/jakak/Desktop/PIXEL GUN 3d mod/src/main/resources/assets/pixelgun'; if (existsSync(P + '/MODEL_CREDITS.txt')) copyFileSync(P + '/MODEL_CREDITS.txt', A + '/PIXEL_GUN_CREDITS.txt');
const { appendFileSync } = await import('node:fs');
if (existsSync(A + '/PIXEL_GUN_CREDITS.txt')) appendFileSync(A + '/PIXEL_GUN_CREDITS.txt', '\nIn CustomNPCs Rework the same shapes and textures are used, written as `assets/rwguns/meshes/*.mesh` with\nmagazines and barrels as parts of their own (`tools/orozje/pixel.mjs`); animations, sounds and behaviour are new.\n`head_hunter_rifle` came with the same mod without a named author.\n');
