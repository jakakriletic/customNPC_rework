// QA obleganje (M20): zapise tools/qa/obleganje.txt - grad z obzidjem, branilci na njem, napadalci z enotami z lestvami.
// Rdeci (napad) = frakcija 0, modri (obramba) = frakcija 2, kot v spopad.mjs. Pogon: datoteko skopiraj v <klient>/qa/ukazi.txt.
// Uporaba: node tools/qa/obleganje.mjs [napadalcev=120] [branilcev=60] [lestev=8] [posnetek: slike|film|meri] [vrata: zaprta|odprta]
import { Y, L, rnd, pick, man, field, flowers, armies, shot, tp as goTo, cam as glide, status, write } from './vojska.mjs';

const red = Number(process.argv[2] || 120), blue = Number(process.argv[3] || 60), ladders = Number(process.argv[4] || 8), film = process.argv[5] || 'slike', open = process.argv[6] === 'odprta';
const cx = -190, cz = 400, R = 20, H = 7; // sredisce gradu, zunanji rob obzidja, visina hodnika
const fill = (x0, y0, z0, x1, y1, z1, b) => L(`/fill ${cx + x0} ${Y + y0} ${cz + z0} ${cx + x1} ${Y + y1} ${cz + z1} ${b}`);
const set = (x, y, z, b) => L(`/setblock ${cx + x} ${Y + y} ${cz + z} ${b}`);

field(cx - 113, cz);
fill(-R, -1, -R, R, H - 1, R, 'stonebrick'); fill(-R + 3, 0, -R + 3, R - 3, H - 1, R - 3, 'air'); fill(-R + 3, -1, -R + 3, R - 3, -1, R - 3, 'gravel');
for (const sx of [-1, 1]) for (const sz of [-1, 1]) { // vogalni stolpi
  const a = sx * (R - 1), b = sz * (R - 1);
  fill(a - 3, 0, b - 3, a + 3, H - 1, b + 3, 'stonebrick');
  for (let i = -3; i <= 3; i += 2) for (const k of [-3, 3]) { if (sz * k > 0 || Math.abs(i) === 3) set(a + i, H, b + k, 'stonebrick'); if (sx * k > 0) set(a + k, H, b + i, 'stonebrick'); }
  for (const i of [-3, 3]) for (const k of [-3, 3]) fill(a + i, H, b + k, a + i, H + 3, b + k, 'cobblestone');
  for (let h = 0; h < 4; h++) fill(a - 3 + h, H + 4 + h, b - 3 + h, a + 3 - h, H + 4 + h, b + 3 - h, 'brick_block');
}
for (let i = -R + 4; i <= R - 4; i++) if (i % 3 !== 0) { set(-R, H, i, 'stonebrick'); set(R, H, i, 'stonebrick'); set(i, H, -R, 'stonebrick'); set(i, H, R, 'stonebrick'); } // zobci, skoznje vrzeli po en blok
for (let i = 0; i < 420; i++) { // zid ni povsod enak
  const a = Math.round((rnd() * 2 - 1) * R), y = Math.floor(rnd() * H), s = rnd() < 0.5 ? -R : R, b = pick(['stonebrick 1', 'stonebrick 2', 'cobblestone', 'mossy_cobblestone']);
  if (rnd() < 0.5) set(s, y, a, b); else set(a, y, s, b);
}
// Stopnice z dvorisca na hodnik ob severni in juzni steni, notranja lestev na vzhodu.
for (let k = 0; k < H; k++) for (const w of [0, 1]) {
  for (const s of [-1, 1]) { fill(-6 + k, 0, s * (R - 3 - w), -6 + k, k, s * (R - 3 - w), 'stonebrick'); set(-6 + k, k, s * (R - 3 - w), 'stone_brick_stairs 0'); }
}
for (let y = 0; y < H; y++) set(R - 3, y, 0, 'ladder 4');
// Vrata v zahodni steni.
fill(-R, 0, -1, -R + 2, 3, 1, 'air'); if (!open) fill(-R + 1, 0, -1, -R + 1, 3, 1, 'iron_bars');
// Dvorisce: stolp in dve hisi.
fill(6, 0, -9, 13, 5, -3, 'planks 1'); fill(7, 0, -8, 12, 4, -4, 'air'); fill(6, 0, -6, 6, 1, -6, 'air'); for (let h = 0; h < 4; h++) fill(5, 6 + h, -10 + h, 14, 6 + h, -2 - h, 'brick_block');
fill(6, 0, 4, 12, 4, 10, 'cobblestone'); fill(7, 0, 5, 11, 3, 9, 'air'); fill(6, 0, 7, 6, 1, 7, 'air'); for (let h = 0; h < 4; h++) fill(5, 5 + h, 3 + h, 13, 5 + h, 11 - h, 'planks 5');
flowers(200, cx - 110, cx - 26, cz - 54, cz + 54);

// Branilci: loki in mecevalci na zahodni, severni in juzni steni, rezerva na dvoriscu.
let made = 0;
for (let i = 0; made < Math.round(blue * 0.6); i++, made++) {
  const c = i % 5 < 3 ? 'lok' : 'mec', k = Math.floor(i / 3), side = i % 3, a = ((k * 3.0) % 31) - 15.5, in_ = Math.floor(k * 3 / 31) % 2;
  if (side === 0 || side === 1 && k % 2) man('modri', c, cx - R + 1.5 + in_, Y + H, cz + a);
  else man('modri', c, cx + a, Y + H, cz + (side === 1 ? -1 : 1) * (R - 0.5 - in_));
}
for (; made < blue; made++) man('modri', made % 3 ? 'mec' : 'sekira', cx - 12 + (made % 8) * 1.8, Y, cz - 6 + Math.floor(made / 8 % 8) * 1.8);
// Napadalci: lestve spredaj, za njimi moze, loki zadaj.
const files = Math.max(10, Math.ceil(Math.sqrt(red * 2.2))), bows = Math.round(red * 0.2);
for (let i = 0; i < red; i++) {
  const c = i < ladders ? 'lestev' : i >= red - bows ? 'lok' : i % 3 ? 'mec' : 'sekira';
  const row = i < ladders ? -2 : Math.floor((i - ladders) / files), across = i < ladders ? (i - (ladders - 1) / 2) * 3.4 : ((i - ladders) % files - (files - 1) / 2) * 1.6;
  man('rdeci', c, cx - 62 - row * 1.8 + (rnd() - 0.5) * 0.6, Y, cz + across + (rnd() - 0.5) * 0.6);
}
armies({ rdeci: [cx - 75, Y, cz, 48], modri: [cx, Y, cz, 34] });
const tp = (x, y, z, yaw, pitch) => goTo(cx + x, Y + y, cz + z, yaw, pitch), cam = (x, y, z, yaw, pitch, t) => glide(cx + x, Y + y, cz + z, yaw, pitch, t);
tp(-52, 16, 46, -140, 14); L('!wait 40'); shot(1);
tp(-46, 9, 20, -125, 10); shot(10);
if (film === 'film') { tp(-74, 4, 14, -105, 0); L('!wait 20'); L('!rec obleganje 30'); }
L(`/rwarmy move rdeci ${cx} ${Y} ${cz} freeforall 3 engage`);
if (film === 'film') {
  cam(-40, 5, 22, -130, 2, 160); for (let i = 0; i < 4; i++) shot(40); status();
  cam(-27, 5, 13, -150, 2, 140); for (let i = 0; i < 5; i++) shot(40); status();
  cam(-27, 11, 9, -125, 22, 120); for (let i = 0; i < 6; i++) shot(40); status();
  cam(-12, 14, 16, 130, 35, 160); for (let i = 0; i < 6; i++) shot(40); status();
  cam(8, 16, 22, 140, 32, 200); for (let i = 0; i < 6; i++) shot(40); status();
  L('!rec stop'); L('!wait 40');
} else if (film === 'slike') {
  for (let t = 0; t < 3; t++) { tp(-40, 5, 22, -130, 2); shot(60); tp(-31, 6, 12, -140, 5); shot(30); status(); }
  for (let t = 0; t < 6; t++) { tp(-29, 7, 10, -130, 8); shot(36); tp(-24.5, 9, 6.5, 180, 25); shot(12); tp(-10, 15, 14, 125, 35); shot(12); tp(-60, 24, 40, -130, 25); shot(12); status(); }
} else {
  L('!wait 300'); tp(-46, 14, 30, -130, 14); L('!wait 20'); L('!measure obleganje'); L('!wait 200'); L('!measure'); status(); shot(1);
  tp(-26, 9, 8, -140, 12); L('!wait 20'); L('!measure zid'); L('!wait 200'); L('!measure'); status(); shot(1);
}
write(import.meta.url, 'obleganje');
