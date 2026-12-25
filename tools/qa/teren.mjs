// QA bitka na tezkem terenu (M20): zapise tools/qa/teren-<vrsta>.txt. Vojski z zahoda in vzhoda, vmes:
//   gozd: hribi do 6 blokov in gosta drevesa | most: globoka soteska z dvema ozkima mostovoma | vas: ulice med hisami
// Uporaba: node tools/qa/teren.mjs <gozd|most|vas> [moz na stran=80] [slike|film|meri]
import { Y, L, rnd, pick, man, field, flowers, armies, shot, tp, cam, status, write } from './vojska.mjs';

const kind = process.argv[2] || 'gozd', n = Number(process.argv[3] || 80), film = process.argv[4] || 'slike';
const cx = -215, cz = 400;
field(cx - 88, cz);
const fill = (x0, y0, z0, x1, y1, z1, b) => L(`/fill ${cx + x0} ${Y + y0} ${cz + z0} ${cx + x1} ${Y + y1} ${cz + z1} ${b}`);
const BUMPS = [[-6, -14, 6, 13], [10, 12, 5, 12], [-22, 20, 4, 10], [24, -18, 4, 11], [2, 34, 5, 12], [-14, -38, 5, 12], [-48, 4, 4, 11], [50, 6, 5, 13], [-60, -30, 5, 12], [62, -32, 4, 11], [-56, 38, 5, 11], [48, 40, 4, 11]];
const height = (x, z) => kind !== 'gozd' ? 0 : Math.round(BUMPS.reduce((s, [bx, bz, h, r]) => Math.max(s, h * Math.exp(-((x - bx) ** 2 + (z - bz) ** 2) / (r * r))), 0));
const top = (X, Z) => Y + height(X - cx, Z - cz);
const spots = [];
if (kind === 'gozd') {
  for (let h = 1; h <= 6; h++) for (let z = -56; z < 56; z++) { // plast za plastjo, vrsta za vrsto
    for (let x = -86; x < 86; x++) {
      if (height(x, z) < h) continue;
      let e = x; while (e + 1 < 86 && height(e + 1, z) >= h) e++;
      fill(x, h - 1, z, e, h - 1, z, height(x, z) === h ? 'grass' : 'dirt'); x = e;
    }
  }
  for (let i = 0; i < 2600 && spots.length < 270; i++) {
    const x = Math.round(-80 + rnd() * 160), z = Math.round(-46 + rnd() * 92);
    if (spots.some(s => Math.hypot(s[0] - x, s[1] - z) < 4.2)) continue;
    spots.push([x, z]);
    const h = height(x, z), t = 5 + Math.floor(rnd() * 3), w = pick([['log 1', 'leaves 5'], ['log 0', 'leaves 4'], ['log 2', 'leaves 6']]);
    fill(x - 2, h + t - 2, z - 2, x + 2, h + t - 1, z + 2, w[1]); fill(x - 1, h + t, z - 1, x + 1, h + t + 1, z + 1, w[1]); fill(x, h, z, x, h + t - 1, z, w[0]);
  }
} else if (kind === 'most') {
  fill(-7, -9, -56, 7, -9, -1, 'stone'); fill(-7, -9, 0, 7, -9, 55, 'stone');
  for (const [a, b] of [[-56, -29], [-28, -1], [0, 27], [28, 55]]) { fill(-7, -8, a, 7, -1, b, 'air'); fill(-7, -8, a, 7, -8, b, 'water'); fill(-8, -8, a, -8, -2, b, 'stone'); fill(8, -8, a, 8, -2, b, 'stone'); }
  for (const [z, w] of [[-14, 2], [15, 3]]) { fill(-8, -1, z - w, 8, -1, z + w, 'planks 1'); for (const s of [-1, 1]) fill(-8, 0, z + s * (w + 1), 8, 0, z + s * (w + 1), 'fence'), fill(-8, -1, z + s * (w + 1), 8, -1, z + s * (w + 1), 'log 1'); }
} else {
  for (let gx = -30; gx <= 30; gx += 15) for (let gz = -42; gz <= 42; gz += 14) {
    const x = gx + Math.round(rnd() * 3), z = gz + Math.round(rnd() * 3), w = 4, d = 3, wall = pick(['planks 1', 'cobblestone', 'stonebrick', 'planks 5']), roof = pick(['brick_block', 'planks 5', 'nether_brick']);
    fill(x - w, 0, z - d, x + w, 3, z + d, wall); fill(x - w + 1, 0, z - d + 1, x + w - 1, 3, z + d - 1, 'air'); fill(x, 0, z + d, x, 1, z + d, 'air');
    L(`/setblock ${cx + x} ${Y} ${cz + z + d} wooden_door 3`); L(`/setblock ${cx + x} ${Y + 1} ${cz + z + d} wooden_door 8`);
    for (let h = 0; h <= d; h++) fill(x - w - 1, 4 + h, z - d - 1 + h, x + w + 1, 4 + h, z + d + 1 - h, roof);
  }
  fill(-40, -1, -56, 40, -1, 55, 'grass_path 0 replace grass');
}
flowers(220, cx - 84, cx + 84, cz - 52, cz + 52, top);

const riders = kind === 'gozd' ? Math.round(n * 0.1) : 0, bows = Math.round(n * 0.2), pikes = Math.round(n * 0.2 / 16) * 16, foot = n - riders - bows - pikes, files = Math.max(8, Math.ceil(Math.sqrt(foot * 2.8)));
for (const [name, d] of [['rdeci', -1], ['modri', 1]]) {
  const start = kind === 'most' ? 24 : 42;
  const at = (row, across) => { // ne v deblo
    let X = d * (start + row), Z = across + (rnd() - 0.5) * 0.4;
    for (let t = 0; t < 9 && spots.some(s => Math.hypot(s[0] + 0.5 - X, s[1] + 0.5 - Z) < 1.2); t++) { X += (rnd() - 0.5) * 3; Z += (rnd() - 0.5) * 3; }
    return [cx + X, top(Math.floor(cx + X), Math.floor(cz + Z)) + (kind === 'gozd' ? 0.5 : 0), cz + Z];
  };
  for (let i = 0; i < riders; i++) man(name, 'konj', ...at(4 + Math.floor(i / 8) * 3.4, (i % 2 ? 1 : -1) * (files * 0.8 + 6 + (Math.floor(i / 2) % 4) * 2.8)));
  const wide = Math.max(4, Math.ceil(pikes / 4));
  for (let i = 0; i < pikes; i++) man(name, 'pika', ...at(-3 + Math.floor(i / wide) * 1.5, (i % wide - (wide - 1) / 2) * 1.4));
  for (let i = 0; i < foot; i++) man(name, i % 3 ? 'mec' : 'sekira', ...at(5 + Math.floor(i / files) * 1.7, (i % files - (files - 1) / 2) * 1.6));
  const back = 8 + Math.ceil(foot / files) * 1.7, bf = Math.max(6, Math.ceil(Math.sqrt(bows * 5)));
  for (let i = 0; i < bows; i++) man(name, 'lok', ...at(back + Math.floor(i / bf) * 1.9, (i % bf - (bf - 1) / 2) * 1.9));
}
const over = () => tp(cx - 6, Y + 23, cz + (kind === 'vas' ? 16 : 34), 180, kind === 'vas' ? 58 : 34); // cez strehe in krosnje
armies({ rdeci: [cx - 60, Y, cz, 52], modri: [cx + 60, Y, cz, 52] });
over(); L('!wait 40'); shot(1, kind);
if (film === 'film') { tp(cx, Y + 14, cz + 44, 180, 18); L('!wait 20'); L(`!rec ${kind} 30`); }
L(`/rwarmy move rdeci ${cx + 52} ${Y} ${cz} freeforall 2 engage`); L(`/rwarmy move modri ${cx - 52} ${Y} ${cz} freeforall 2 engage`);
const battle = (r, h, a, b, t) => L(`!battle ${r} ${h} ${a} ${b} ${t}`);
if (film === 'meri') {
  L('!wait 260'); battle(18, 9, 80, 81, 600); L('!wait 20'); L(`!measure ${kind}`); L('!wait 200'); L('!measure'); status(); shot(1, kind); L('!wait 60'); status();
} else {
  for (let t = 0; t < 3; t++) { shot(50, kind); status(); }
  for (let t = 0; t < 4; t++) { battle(...(kind === 'vas' ? [9, 17] : kind === 'gozd' ? [7, 3.5] : [13, 6]), 60 + 50 * t, 85 + 50 * t, 90); shot(60, kind); shot(28, kind); over(); shot(4, kind); status(); }
  if (film === 'film') { L('!rec stop'); L('!wait 40'); }
}
write(import.meta.url, 'teren-' + kind);
