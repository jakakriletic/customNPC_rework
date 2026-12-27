// node svet-za-klienta.js <world folder>: a world of a dedicated server opens in the client with commands allowed and in creative.
const fs = require('fs'), z = require('zlib'), f = process.argv[2] + '/level.dat', b = z.gunzipSync(fs.readFileSync(f));
const at = n => b.indexOf(Buffer.concat([Buffer.from([0, n.length]), Buffer.from(n)])) + 2 + n.length;
b[at('allowCommands')] = 1; b.writeInt32BE(1, at('GameType'));
fs.writeFileSync(f, z.gzipSync(b));
