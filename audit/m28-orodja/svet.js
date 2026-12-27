// M27: a dedicated dev server that stays up and takes commands from a file, so one world serves many small tests.
// node svet.js <name> [seed=x] [fast=1] [min=60] [keep] [set=A=1,B=2]   -> .overnight/um/<name>; "node svet.js <name> do 5 'cmd' 'cmd'" sends commands, waits 5 s and prints what came.
const fs = require('fs'), path = require('path'), { spawn } = require('child_process');
const root = path.resolve(__dirname, '..', '..'), main = path.basename(path.dirname(root)) === '.overnight' ? path.resolve(root, '..', '..') : root;
const a = process.argv.slice(2), name = a.shift(), dir = path.join(main, '.overnight', 'm28', name), box = path.join(dir, 'ukazi'), log = path.join(dir, 'tek.log');
if (a[0] === 'do') {
  const wait = +a[1], from = fs.statSync(log).size, until = /^until=/.test(a[2] || '') ? a.splice(2, 1)[0].slice(6) : '';
  if (a.length > 2) { fs.writeFileSync(box + '.new', a.slice(2).join('\n') + '\n'); fs.renameSync(box + '.new', box); }
  const t0 = Date.now(), show = () => { const b = fs.readFileSync(log).slice(from).toString('utf8'); return b; };
  const i = setInterval(() => { const s = show(); if (Date.now() - t0 > wait * 1000 || until && s.includes(until)) { clearInterval(i); console.log(s.replace(/^\[[\d:]+\] \[[^\]]*\] \[[^\]]*\]: /gm, '')); } }, 250);
  return;
}
const o = { seed: 'rework27', fast: '1', min: '60', set: 'RwSmart=1,RwSlaves=1,RwSmartClaude=1,RwArmies=1', heap: '3G' };
for (const x of a) { const i = x.indexOf('='); i < 0 ? o[x] = true : o[x.slice(0, i)] = x.slice(i + 1); }
const smart = path.join(main, '.overnight', 'smart');
fs.mkdirSync(dir, { recursive: true });
if (!o.keep) fs.rmSync(path.join(dir, 'world'), { recursive: true, force: true });
{ const C = path.join(dir, 'world', 'customnpcs', 'clones'), N = o.clones || 'C:/Users/jakak/curseforge/minecraft/Instances/Giga Advantura/customnpcs/clones/11', v = (type, value) => ({ type, value });
  for (const [t, x] of [[2, {}], [3, { RwArmy: v('string', 'Elza') }], [4, { RwArmy: v('string', 'Stara'), FactionID: v('int', 0) }], [5, { FactionID: v('int', 0) }]]) { fs.mkdirSync(path.join(C, '' + t), { recursive: true });
    for (const f of fs.readdirSync(N).filter(f => f.endsWith('.json'))) { const j = JSON.parse(fs.readFileSync(path.join(N, f), 'utf8')); Object.assign(j._nbt.raw.value, x); fs.writeFileSync(path.join(C, '' + t, f.replace(/ /g, '')), JSON.stringify(j)); } }
  require('child_process').execFileSync(process.execPath, [path.join(main, 'tools/qa/sovrazni-frakciji.mjs'), path.join(dir, 'world', 'customnpcs', 'factions.dat'), 'barve']); }
const port = 20000 + (process.pid * 7 + Date.now()) % 12000; // below the ports Windows gives to others
fs.writeFileSync(path.join(dir, 'eula.txt'), 'eula=true\n');
fs.writeFileSync(path.join(dir, 'server.properties'), fs.readFileSync(path.join(smart, '_vzorec', 'server.properties'), 'utf8').replace(/level-seed=.*/, 'level-seed=' + o.seed).replace(/level-type=.*/, 'level-type=' + (o.flat ? 'FLAT' : o.biome ? 'CUSTOMIZED' : 'DEFAULT')) + (o.biome ? '\ngenerator-settings=' + (o.biome ? '{"fixedBiome":' + o.biome + '}' : '') : '') + '\nserver-port=' + (o.port || port) + '\nserver-ip=127.0.0.1\nonline-mode=false\n');
const args = fs.readFileSync(path.join(smart, 'cmd.txt'), 'utf8').match(/"[^"]*"|\S+/g).map(s => s.replace(/^"|"$/g, ''));
const java = args.shift(), jar = path.join(dir, 'runtime.jar');
fs.copyFileSync(path.join(root, 'dev/build/libs/customnpcs-dev-runtime.jar'), jar);
const run = args.map(s => s.replace(/[^;]*run-snapshots[^;]*customnpcs-dev-runtime\.jar/, () => jar)).filter(s => !/^-Drwset|^-Xmx/.test(s));
run.unshift('-Xmx' + o.heap, '-Dfile.encoding=UTF-8', '-Drwset=' + o.set, '-Drwsoul.prelude=' + path.join(root, 'dev/src/patch/resources/assets/rwsoul/board.js'), '-Drwsmart.fast=' + o.fast, '-Drwsmart.trace=' + !!o.trace);
const env = { ...process.env }; delete env.NoDefaultCurrentDirectoryInExePath;
const p = spawn(java, run, { cwd: dir, env }), out = fs.createWriteStream(log);
p.stdout.on('data', d => out.write(d)); p.stderr.on('data', d => out.write(d));
fs.rmSync(box, { force: true });
let up = false, seen = ''; p.stdout.on('data', d => { if (up) return; seen = (seen + d).slice(-4000); if (/Done \(/.test(seen)) { up = true; for (const c of ['gamerule doMobSpawning false', 'gamerule doDaylightCycle false', 'gamerule sendCommandFeedback true', 'time set 3000', 'weather clear 100000', 'gamerule maxEntityCramming 0']) p.stdin.write(c + '\n'); console.log('up'); } });
setInterval(() => { try { if (fs.existsSync(box)) { const t = fs.readFileSync(box, 'utf8'); fs.rmSync(box); for (const c of t.split('\n').filter(Boolean)) { out.write('>>> ' + c + '\n'); p.stdin.write(c + '\n'); } } } catch (e) { } }, 200);
setTimeout(() => p.stdin.write('stop\n'), o.min * 60000);
p.on('exit', c => { out.end(); console.log(name + ' ended ' + c); process.exit(0); });
