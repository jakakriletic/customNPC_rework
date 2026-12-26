// M26: a real dedicated dev server with a normal survival world for slaves, faster than life.
// node suznji.js <name> [seed=x] [fast=5] [sec=300] [every=15] [keep] [set=RwSlaves=1,...] [until=text] -- "3 slave chest 2" "4 slave new 20" ...
// The first number of a command is the second after the start. "end ..." commands run when the log shows the text of until, or at the end.
const fs = require('fs'), path = require('path'), { spawn } = require('child_process');
const root = path.resolve(__dirname, '..', '..'), main = path.basename(path.dirname(root)) === '.overnight' ? path.resolve(root, '..', '..') : root;
const a = process.argv.slice(2), name = a.shift(), cut = a.indexOf('--');
const o = { seed: 'rework26', fast: '6', sec: '300', every: '15', set: 'RwSmart=1,RwSlaves=1', heap: '3G', until: '' };
for (const x of cut < 0 ? a : a.slice(0, cut)) { const i = x.indexOf('='); i < 0 ? o[x] = true : o[x.slice(0, i)] = x.slice(i + 1); }
const all = cut < 0 ? [] : a.slice(cut + 1), cmds = all.filter(c => /^\d/.test(c)).map(c => { const m = /^(\d+)\s+(.*)$/.exec(c); return [+m[1], m[2]]; }), ends = all.filter(c => /^end /.test(c)).map(c => c.slice(4));
const smart = path.join(main, '.overnight', 'smart'), dir = path.join(main, '.overnight', 'slaves', name);
fs.mkdirSync(dir, { recursive: true });
if (!o.keep) fs.rmSync(path.join(dir, 'world'), { recursive: true, force: true });
const port = 41000 + require('crypto').createHash('md5').update(name + Date.now()).digest().readUInt16LE(0) % 15000;
fs.writeFileSync(path.join(dir, 'eula.txt'), 'eula=true\n');
fs.writeFileSync(path.join(dir, 'server.properties'), fs.readFileSync(path.join(smart, '_vzorec', 'server.properties'), 'utf8').replace(/level-seed=.*/, 'level-seed=' + o.seed) + (o.flat ? '\nlevel-type=FLAT\n' : '') + '\nserver-port=' + port + '\n');
const args = fs.readFileSync(path.join(smart, 'cmd.txt'), 'utf8').match(/"[^"]*"|\S+/g).map(s => s.replace(/^"|"$/g, ''));
const java = args.shift(), jar = path.join(dir, 'runtime.jar');
fs.copyFileSync(path.join(root, 'dev/build/libs/customnpcs-dev-runtime.jar'), jar);
const run = args.map(s => s.replace(/[^;]*run-snapshots[^;]*customnpcs-dev-runtime\.jar/, () => jar)).filter(s => !/^-Drwset|^-Xmx/.test(s));
run.unshift('-Xmx' + o.heap, '-Drwset=' + o.set, '-Drwsmart.fast=' + o.fast);
const env = { ...process.env }; delete env.NoDefaultCurrentDirectoryInExePath;
const p = spawn(java, run, { cwd: dir, env }), log = fs.createWriteStream(path.join(dir, 'tek.log'));
let up = 0, buf = '', over = false; const t0 = Date.now();
const say = c => { log.write('>>> ' + Math.round((Date.now() - up) / 1000) + ' ' + c + '\n'); p.stdin.write(c + '\n'); };
const finish = () => { if (over) return; over = true; let i = 0; for (const c of ends) setTimeout(() => say(c), 1000 * i++); setTimeout(() => say('forge tps'), 1000 * i++); setTimeout(() => say('stop'), 1000 * i + 1500); };
const take = d => { log.write(d); buf += d; let i; while ((i = buf.indexOf('\n')) >= 0) { const l = buf.slice(0, i); buf = buf.slice(i + 1); if (!up && /Done \(/.test(l)) { up = Date.now(); start(); } if (up && o.until && l.includes(o.until)) finish(); } };
p.stdout.on('data', take); p.stderr.on('data', take);
const end = path.join(dir, 'stop'); fs.rmSync(end, { force: true });
setInterval(() => { if (up && fs.existsSync(end)) { fs.rmSync(end, { force: true }); finish(); } }, 1000);
function start() { for (const [s, c] of cmds) setTimeout(() => say(c), s * 1000); if (+o.every) setInterval(() => over || say('slave info'), o.every * 1000); setTimeout(finish, o.sec * 1000); }
setTimeout(() => { if (!up) { console.log('did not start'); p.kill(); } }, 120000);
p.on('exit', c => { log.end(); console.log(name + ' ended ' + c + ' after ' + Math.round((Date.now() - t0) / 1000) + ' s'); process.exit(0); });
