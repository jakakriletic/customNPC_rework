// QA boj: zapise factions.dat sveta (gzip NBT), v katerem se Friendly (0) in Aggressive (2) napadata.
// Uporaba: node tools/qa/sovrazni-frakciji.mjs "dev/run-qa/saves/QA Bojisce/customnpcs/factions.dat" (pred zagonom sveta).
import { gzipSync } from 'node:zlib';
import { writeFileSync } from 'node:fs';
const out = [];
const u8 = v => out.push(Buffer.from([v & 255]));
const i16 = v => { const b = Buffer.alloc(2); b.writeInt16BE(v); out.push(b); };
const i32 = v => { const b = Buffer.alloc(4); b.writeInt32BE(v); out.push(b); };
const str = s => { const b = Buffer.from(s, 'utf8'); i16(b.length); out.push(b); };
const tag = (t, name) => { u8(t); str(name); };
const int = (n, v) => { tag(3, n); i32(v); };
const byte = (n, v) => { tag(1, n); u8(v); };
const string = (n, v) => { tag(8, n); str(v); };
function faction(slot, name, color, def, hostile) {
  int('Slot', slot); string('Name', name); int('Color', color); int('NeutralPoints', 500);
  int('FriendlyPoints', 1500); int('DefaultPoints', def); byte('HideFaction', 0); byte('GetsAttacked', 0);
  tag(9, 'AttackFactions'); u8(10); i32(hostile.length);
  for (const h of hostile) { int('Integer', h); u8(0); }
  u8(0);
}
tag(10, '');
tag(9, 'NPCFactions'); u8(10); i32(3);
const barve = process.argv[3] === 'barve'; // rdeci in modri prapori (spopad)
faction(0, 'Friendly', barve ? 0xB02E26 : 56576, 2000, [2]);
faction(1, 'Neutral', 15916288, 1000, []);
faction(2, 'Aggressive', barve ? 0x3C44AA : 0xDD0000, 0, [0]);
u8(0);
writeFileSync(process.argv[2], gzipSync(Buffer.concat(out)));
