// node naselje.js <name> <village|harbour|fort|hamlet> <size 1-3> <seed> [x z] [options of suznji.js]
// A crew of twenty builds a whole settlement in a new world; ends when it is finished, then compares every block with the plan.
const cp = require('child_process'), path = require('path');
const [name, kind, size, seed, ...rest] = process.argv.slice(2);
const at = rest.length > 1 && /^-?\d+$/.test(rest[0]) ? rest.splice(0, 2).map(Number) : null;
const chest = at ? at[0] + ' 64 ' + at[1] : '', where = at ? ' at ' + at.join(' ') : '';
const cmds = [...(at ? ['1 slave chest 2 ' + chest] : []), '2 slave town ' + kind + ' size ' + size + ' seed ' + seed + where, '3 slave picture 1', ...(at ? [] : ['3 slave chest 2']), '4 slave human ' + (process.env.CLOVEK ? 'on' : 'off'), '4 slave new 20 ' + chest, '6 slave build 1',
    'end slave info', 'end slave check 1', 'end slave check 2', 'end slave picture 1 world'];
const r = cp.spawnSync(process.execPath, [path.join(__dirname, 'suznji.js'), name, 'sec=1800', 'every=10', 'fast=8', 'until=Končano', ...rest, '--', ...cmds.map(c => c.trim())], { stdio: 'inherit' });
process.exit(r.status);
