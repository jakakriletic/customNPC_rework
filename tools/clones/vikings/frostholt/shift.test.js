const fs = require('fs'), assert = require('node:assert/strict');
const code = fs.readFileSync(__dirname + '/shift.js', 'utf8');
const data = new Map(), commands = [];
let hour = 2000, W = {};
const npc = {getWorld: () => ({getStoreddata: () => data})};
data.put = data.set;
const shift = new Function('W', 'dayTime', 'run', code + '\nreturn frostholtShift;')(
 W, () => hour, (_, cmd) => { commands.push(cmd); return 'fixed: OK'; }
);
shift(npc, 100000);
shift(npc, 100400);
assert.equal(commands.length, 1);
assert.match(commands[0], /wood 0 build 2/);
hour = 14500;
shift(npc, 196000);
assert.equal(commands.length, 1);
hour = 1000;
shift(npc, 197000);
assert.match(commands[1], /wood 1 build 1/);
delete W.frostCutting;
shift(npc, 198000);
assert.equal(commands[1], commands[2]);
shift(npc, 199400);
assert.equal(commands[3], commands[0]);
shift(npc, 292700);
assert.equal(commands.length, 4);
shift(npc, 293000);
assert.equal(commands[4], commands[1]);
