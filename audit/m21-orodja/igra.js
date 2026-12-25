// M21: a real dedicated dev server with a normal survival world for smart NPCs, faster than life.
// node igra.js <name> [seed=x] [fast=5] [sec=120] [every=20] [keep] [team=t] [set=RwSmart=1,...] [heap=3G] -- "3 smart new t 3" "4 smart t beat" ...
// The first number of a command is the second after the start. The log of the run: .overnight/smart/<name>/tek.log
const fs = require('fs'), path = require('path'), { spawn, execFileSync } = require('child_process');
const root = path.resolve(__dirname, '..', '..'), a = process.argv.slice(2), name = a.shift(), cut = a.indexOf('--');
const o = { seed: 'rework21', fast: '5', sec: '120', every: '20', team: 't', set: 'RwSmart=1,RwArmies=1', heap: '3G' };
for (const x of cut < 0 ? a : a.slice(0, cut)) { const i = x.indexOf('='); i < 0 ? o[x] = true : o[x.slice(0, i)] = x.slice(i + 1); }
const cmds = cut < 0 ? [] : a.slice(cut + 1).map(c => { const m = /^(\d+)\s+(.*)$/.exec(c); return [+m[1], m[2]]; });
const base = path.join(root, '.overnight', 'smart'), dir = path.join(base, name);
fs.mkdirSync(dir, { recursive: true });
if (!o.keep) fs.rmSync(path.join(dir, 'world'), { recursive: true, force: true });
const port = 20000 + require("crypto").createHash("md5").update(name + Date.now()).digest().readUInt16LE(0) % 20000 + Number(o.port || 0);
fs.writeFileSync(path.join(dir, 'eula.txt'), 'eula=true\n');
fs.writeFileSync(path.join(dir, 'server.properties'), fs.readFileSync(path.join(base, '_vzorec', 'server.properties'), 'utf8').replace(/level-seed=.*/, 'level-seed=' + o.seed) + '\nserver-port=' + port + '\n');
const line = fs.readFileSync(path.join(base, 'cmd.txt'), 'utf8'), args = line.match(/"[^"]*"|\S+/g).map(s => s.replace(/^"|"$/g, ''));
const java = args.shift(), jar = path.join(dir, 'runtime.jar');
fs.copyFileSync(path.join(root, 'dev/build/libs/customnpcs-dev-runtime.jar'), jar);
if (o.nolib) for (let i = 0; i < args.length; i++) args[i] = args[i].split(';').filter(s => !/barittone_for_npc_rework/.test(s)).join(';');
const run = args.map(s => s.replace(/[^;]*run-snapshots[^;]*customnpcs-dev-runtime\.jar/, () => jar)).filter(s => !/^-Drwset|^-Xmx/.test(s));
run.unshift('-Xmx' + o.heap, '-Drwset=' + o.set, '-Drwsmart.fast=' + o.fast, ...(o.d ? o.d.split(',').map(x => '-D' + x) : []));
const env = { ...process.env }; delete env.NoDefaultCurrentDirectoryInExePath;
const p = spawn(java, run, { cwd: dir, env }), log = fs.createWriteStream(path.join(dir, 'tek.log'));
let up = 0, buf = '', t0 = Date.now();
const say = c => { log.write('>>> ' + c + '\n'); p.stdin.write(c + '\n'); };
const take = d => {
  log.write(d); buf += d;
  let i; while ((i = buf.indexOf('\n')) >= 0) {
    const l = buf.slice(0, i); buf = buf.slice(i + 1);
    if (!up && /Done \(/.test(l)) { up = Date.now(); start(); }
  }
};
p.stdout.on('data', take); p.stderr.on('data', take);
// A file named 'stop' in the folder of the run ends it properly, with everything saved.
const end = path.join(dir, 'stop');
fs.rmSync(end, { force: true });
setInterval(() => { if (up && fs.existsSync(end)) { fs.rmSync(end, { force: true }); say('stop'); } }, 1000);
function start() {
  for (const [s, c] of cmds) setTimeout(() => say(c), s * 1000);
  const e = setInterval(() => say('smart info ' + o.team), o.every * 1000);
  setTimeout(() => { clearInterval(e); say('smart info ' + o.team); say('forge tps'); setTimeout(() => say('stop'), 800); }, o.sec * 1000);
}
setTimeout(() => { if (!up) { console.log('did not start'); p.kill(); } }, 90000);
p.on('exit', c => { log.end(); console.log(name + ' ended ' + c + ' after ' + Math.round((Date.now() - t0) / 1000) + ' s'); process.exit(0); });
