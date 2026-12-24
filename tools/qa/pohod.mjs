// Preizkus pohoda vojske na pravem dev strezniku: zapise polozaj vsakega vojaka, narise sledi in izmeri cakanje.
//   node tools/qa/pohod.mjs <teren> [moz=60] [hitrost=3] [koren=ta repo] [oznaka]
// teren: ukazi (raven svet: tocke poti, preusmeritev med hojo, obrat in sirina fronte, jezdeci, ujeti v ogradi) |
//   boj (raven svet: na poti stoji sovraznik, vojska z odzivom engage ga premaga in gre naprej) |
//   proga (raven svet z zidom, hribom, stebri in ribnikom) | gozd (naravni svet, gozd in hrib) | dalec (naravni, 600 blokov)
// POHOD_PONOVNO=<s>: streznik se sredi pohoda (po toliko sekundah) ustavi in zazene znova.
// Izhod: dev/run-pohod/<oznaka>.png in .json; streznik tece v dev/run-pohod/<oznaka>, svet je vedno nov izvod predloge.
import fs from 'node:fs'; import path from 'node:path'; import zlib from 'node:zlib'; import net from 'node:net';
import { spawn, execSync } from 'node:child_process'; import { fileURLToPath } from 'node:url';

const here = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..');
const [teren = 'proga', mozS = '60', hitrost = '3', koren = here, oznakaArg] = process.argv.slice(2);
const moz = Number(mozS), oznaka = oznakaArg || `${teren}-${moz}-${hitrost}`;
const root = path.resolve(koren), dir = path.join(here, 'dev/run-pohod'), run = path.join(dir, oznaka);
const SCENE = {
  proga: { flat: true, from: [0, -20], half: [45, 20], to: [0, 4, 115], box: [-60, -50, 60, 140], limit: 100 },
  ukazi: { flat: true, from: [0, -20], half: [12, 9], to: [-10, 4, -70], box: [-60, -100, 90, 80], limit: 60, riders: 10, orders: [
    { at: 0, to: [0, 50] }, { at: 0, to: [60, 50], append: true }, { at: 0, to: [60, -30], append: true },
    { at: 260, to: [-10, -70], yaw: 90, front: 30 }] },
  boj: { flat: true, from: [0, -20], half: [18, 9], to: [0, 4, 110], box: [-60, -50, 60, 140], limit: 60, stance: 'engage', enemies: 18, enemyAt: [0, 40], soldier: 'PERF_BojA.json' },
  gozd: { flat: false, from: [-202, 367], half: [14, 10], to: [-89, 0, 375], box: [-250, 310, -60, 430], limit: 90 },
  dalec: { flat: false, from: [-202, 367], half: [14, 10], to: [400, 0, 380], box: [-250, 250, 430, 500], limit: 200 },
}[teren];
if (!SCENE) { throw new Error('neznan teren ' + teren); }
const speedOver = process.env.POHOD_HOJA || '5'; // MoveSpeed vojaka (CNPC, 5 = 0.25)

const js = `
var A = Java.type('noppes.npcs.rework.army.ArmyApi'), Log = Java.type('noppes.npcs.LogWriter');
var BPT = Java.type('net.minecraft.util.math.BlockPos'); function BP(x, y, z) { return new BPT(java.lang.Double.valueOf(x), java.lang.Double.valueOf(y), java.lang.Double.valueOf(z)); }
var step = 0, t = 0, over = 0, orders = ${JSON.stringify(SCENE.orders || [])}, next = 0, t0 = 0;
function solid(w, x, y, z) { return w.getMCWorld().getBlockState(BP(x, y, z)).getMaterial().blocksMovement(); }
function ground(w, x, z) {
  var p = w.getMCWorld().getTopSolidOrLiquidBlock(BP(x, 0, z)), under = String(w.getBlock(x | 0, p.getY() - 1, z | 0).getName());
  return [p.getY(), under.indexOf('log') >= 0 || under.indexOf('water') >= 0 || solid(w, x, p.getY(), z) || solid(w, x, p.getY() + 1, z) ? 0 : 1];
}
function tick(e) { try { run(e); } catch (x) { Log.info('MARSH-ERROR ' + x); throw x; } }
function run(e) {
  var w = e.npc.getWorld(); t += 10;
  if (step === 0 && A.list().length && A.members('ffa').length) { step = 3; Log.info('MARSH-AGAIN members=' + A.members('ffa').length + ' ' + A.status('ffa')); }
  if (step === 0) {
    step = 1; var lines = [], b = ${JSON.stringify(SCENE.box)};
    for (var z = b[1]; z <= b[3]; z += ${teren === 'dalec' ? 4 : 1}) {
      var row = '';
      for (var x = b[0]; x <= b[2]; x += ${teren === 'dalec' ? 4 : 1}) {
        if (!w.getMCWorld().isBlockLoaded(BP(x, 0, z))) { row += '??'; continue; }
        var g = ground(w, x, z); row += String.fromCharCode(48 + Math.max(0, Math.min(70, g[0] - ${SCENE.flat ? 0 : 40}))) + g[1];
      }
      Log.info('MARSH-MAP ' + z + ' ' + row);
    }
  } else if (step === 1) {
    step = 2; A.create('ffa', 'faction:0'); var made = 0, i = 0;
    while (made < ${moz} && i < 20000) {
      var x = Math.floor(${SCENE.from[0]} - ${SCENE.half[0]} + (i * 0.754877666 % 1) * ${2 * SCENE.half[0]});
      var z = Math.floor(${SCENE.from[1]} - ${SCENE.half[1]} + (i * 0.569840291 % 1) * ${2 * SCENE.half[1]}); i++;
      var g = ground(w, x, z); if (!g[1]) { continue; }
      var n = w.spawnClone(x, g[0], z, 1, made < ${SCENE.riders || 0} ? 'FFA_R' : 'FFA_M'); if (n) { n.setPosition(x + 0.5, g[0], z + 0.5); A.assign(n, 'ffa'); made++; }
    }
${SCENE.orders ? `    [[-40, -40], [-40.6, -39], [40, -40], [40.6, -39]].forEach(function (p) { var n = w.spawnClone(p[0], 4, p[1], 1, 'FFA_M'); n.setPosition(p[0], 4, p[1]); A.assign(n, 'ffa'); });` : ''}
${SCENE.enemies ? `    for (var k = 0; k < ${SCENE.enemies}; k++) { w.spawnClone(${SCENE.enemyAt[0]} - 9 + (k % 6) * 3, 4, ${SCENE.enemyAt[1]} + Math.floor(k / 6) * 3, 1, 'FFA_B'); }` : ''}
  } else if (step === 2 && t >= 100) {
    step = 3; var gy = ${SCENE.to[1]} || (w.getMCWorld().isBlockLoaded(BP(${SCENE.to[0]}, 0, ${SCENE.to[2]})) ? ground(w, ${SCENE.to[0]}, ${SCENE.to[2]})[0] : 70);
    pos(w); t0 = t; if (orders.length) { step = 5; Log.info('MARSH-GO members=' + A.members('ffa').length + ' ok=true y=4'); }
    else Log.info('MARSH-GO members=' + A.members('ffa').length + ' ok=' + A.move('ffa', 0, ${SCENE.to[0]}, gy, ${SCENE.to[2]}, 'freeforall', ${hitrost}, '${SCENE.stance || 'passive'}') + ' y=' + gy);
  }
  while (step === 5 && next < orders.length && t - t0 >= orders[next].at) {
    var o = orders[next++], ok = A.route('ffa', 0, o.to[0], 4, o.to[1], 'freeforall', ${hitrost}, 'passive', o.yaw === undefined ? NaN : o.yaw, o.front || 0, !!o.append);
    Log.info('MARSH-ORDER ' + (t - t0) + ' ' + JSON.stringify(o) + ' ok=' + ok);
    if (next === orders.length) { step = 3; }
  }
  if (step === 5) { pos(w); }
  else if (step === 3) {
    pos(w); var s = String(A.status('ffa'));
    if (t % 200 === 0) { Log.info('MARSH-STATUS ' + s); }
${SCENE.enemies ? `    var foes = 0, all = w.getAllEntities(2); for (var k = 0; k < all.length; k++) { if (String(all[k].getName()) === 'FFA_B' && all[k].isAlive()) { foes++; } }
    Log.info('MARSH-FIGHT ' + t + ' foes=' + foes + ' men=' + A.members('ffa').length + ' ' + s.replace(/.*?(arrived=.*?unloaded=\\d+).*/, '$1'));` : ''}
    if (s.indexOf('state=ARRIVED') >= 0 || s.indexOf('state=BLOCKED') >= 0) { if (++over === 3) { step = 4; Log.info('MARSH-STATUS ' + s); face(); Log.info('MARSH-END'); } }
  }
}
function face() {
  var m = A.members('ffa'), out = 'MARSH-FACE';
  for (var i = 0; i < m.length; i++) { out += ' ' + Math.round(m[i].getX() * 10) + ',' + Math.round(m[i].getZ() * 10) + ',' + Math.round(m[i].getRotation()) + ',' + (m[i].getMCEntity().isRiding() ? 1 : 0); }
  Log.info(out);
}
function pos(w) {
  var m = A.members('ffa'), out = 'MARSH-POS ' + w.getTotalTime();
  for (var i = 0; i < m.length; i++) { var n = m[i]; out += ' ' + n.getMCEntity().getEntityId() + ',' + Math.round(n.getX() * 10) + ',' + Math.round(n.getY() * 10) + ',' + Math.round(n.getZ() * 10); }
  Log.info(out);
}`;

const HORSE = { Type: 'skeleton', Texture: 'customnpcs:textures/entity/lotr/ice_skeleton_horse.png' };
function clone(source, name, code, rider) {
  let s = fs.readFileSync(path.join(root, 'dev/testworld/customnpcs/clones/1', source), 'utf8');
  s = s.replace(/^    "Name": "[^"]*"/m, `    "Name": "${name}"`).replace(/^    "MoveSpeed": \d+/m, `    "MoveSpeed": ${speedOver}`)
    .replace(/("Base": )0\.25d(,\s*"Name": "generic\.movementSpeed")/, `$1${(Number(speedOver) / 20).toFixed(2)}d$2`);
  if (rider) { s = s.replace(/^\{/, `{\n    "RwCloneHorse": {\n        "Type": "${HORSE.Type}",\n        "Texture": "${HORSE.Texture}",\n        "Health": 100.0f,\n        "Armor": 8.0d,\n        "Speed": 0.275d\n    },`); }
  if (code) { s = s.replace(/"Script"\s*:\s*"(?:\\.|[^"\\])*"/, () => '"Script": "' + code.replace(/\\/g, '\\\\').replace(/"/g, '\\"') + '"'); }
  return s;
}
const freePort = () => new Promise(r => { const s = net.createServer(); s.listen(0, '127.0.0.1', () => { const p = s.address().port; s.close(() => r(p)); }); });

const main = path.resolve(here, fs.existsSync(path.join(here, 'dev/run/config')) ? '.' : '../..');
let log = '', server;
const wait = async (text, sec) => { const until = Date.now() + sec * 1000; while (Date.now() < until) { if (log.includes(text)) { return true; } if (log.includes('MARSH-ERROR')) { throw new Error(log.match(/MARSH-ERROR.*/)[0]); } if (server.exitCode !== null) { throw new Error('streznik je koncal pred: ' + text + '\n' + log.slice(-3000)); } await new Promise(r => setTimeout(r, 200)); } return false; };
const send = async c => { server.stdin.write(c + '\n'); await new Promise(r => setTimeout(r, 5)); };
async function start(world) {
  log = '';
  const env = { ...process.env, JAVA_HOME: path.join(main, '.tools/jdk8') }; delete env.NoDefaultCurrentDirectoryInExePath;
  server = spawn('cmd.exe', ['/c', 'gradlew.bat', 'runServer', '--offline', '--no-daemon', '--console=plain', `-PrwRunDir=${run}`, `-PrwWorld=${world}`,
    '-PrwSet=RwArmies=1' + (process.env.POHOD_STIKALA ? ',' + process.env.POHOD_STIKALA : '')], { cwd: path.join(root, 'dev'), env });
  server.stdout.on('data', d => { log += d; }); server.stderr.on('data', d => { log += d; });
  if (!await wait('Done (', 300)) { throw new Error('streznik se ni zagnal\n' + log.slice(-3000)); }
}
async function stop() { await send('stop'); const until = Date.now() + 60000; while (server.exitCode === null && Date.now() < until) { await new Promise(r => setTimeout(r, 200)); } if (server.exitCode === null) { execSync(`taskkill /PID ${server.pid} /T /F`); } }

fs.rmSync(run, { recursive: true, force: true }); fs.mkdirSync(run, { recursive: true });
fs.cpSync(path.join(main, 'dev/run/config'), path.join(run, 'config'), { recursive: true });
fs.copyFileSync(path.join(main, 'dev/run/eula.txt'), path.join(run, 'eula.txt'));
let props = fs.readFileSync(path.join(main, 'dev/run/server.properties'), 'utf8').replace(/^server-port=.*$/m, 'server-port=' + await freePort()).replace(/^level-name=.*$/m, 'level-name=svet').replace(/^spawn-animals=.*$/m, 'spawn-animals=true');
if (!SCENE.flat) { props = props.replace(/^level-type=.*$/m, 'level-type=DEFAULT').replace(/^level-seed=.*$/m, 'level-seed=' + (process.env.POHOD_SEME || '3051024567547162272')).replace(/^generate-structures=.*$/m, 'generate-structures=false'); }
fs.writeFileSync(path.join(run, 'server.properties'), props);
const template = path.join(dir, '_svet-' + (SCENE.flat ? 'raven' : 'naraven')), world = path.join(run, 'svet');
if (!fs.existsSync(template)) {
  await start('svet');
  await send(SCENE.flat ? 'setworldspawn 0 4 40' : `setworldspawn ${SCENE.from[0] + 60} 70 ${SCENE.from[1]}`);
  await send('gamerule doMobSpawning false'); await send('gamerule spawnRadius 0'); await stop();
  await start('svet'); await stop(); // spawn area of the new spawn point is generated and saved
  fs.cpSync(world, template, { recursive: true });
}
fs.rmSync(world, { recursive: true, force: true });
fs.cpSync(template, world, { recursive: true });
const clones = path.join(world, 'customnpcs/clones/1'); fs.mkdirSync(clones, { recursive: true });
fs.writeFileSync(path.join(clones, 'FFA_M.json'), clone(SCENE.soldier || 'M36_Stand.json', 'FFA_M'));
if (SCENE.enemies) { // factions that attack each other, mortal soldiers who stay dead
  execSync(`node "${path.join(here, 'tools/qa/sovrazni-frakciji.mjs')}" "${path.join(world, 'customnpcs/factions.dat')}"`);
  const mortal = (name, from, health) => fs.writeFileSync(path.join(clones, name + '.json'), clone(from, name).replace(/"MaxHealth": \d+/, '"MaxHealth": ' + health).replace(/"AttackStrenght": \d+/, '"AttackStrenght": 6').replace(/"SpawnCycle": \d+/, '"SpawnCycle": 3').replace(/"FactionID": \d+/, '"FactionID": ' + (name === 'FFA_M' ? 0 : 2)));
  mortal('FFA_M', SCENE.soldier, 60); mortal('FFA_B', 'PERF_BojB.json', 40);
}
fs.writeFileSync(path.join(clones, 'FFA_R.json'), clone('M36_Stand.json', 'FFA_R', null, true));
fs.writeFileSync(path.join(clones, 'FFA_K.json'), clone('PERF_Kontrola.json', 'FFA_K', js));
let failure = null;
try {
  await start('svet');
  await send('gamerule doMobSpawning false'); await send('time set 1000');
  if (teren === 'proga') {
    for (const c of ['-50 4 30 50 6 30 minecraft:stone', '18 4 30 22 6 30 minecraft:air', '-24 4 30 -20 6 30 minecraft:air', '-50 4 45 50 4 60 minecraft:stone', '-50 5 48 50 5 57 minecraft:stone', '-50 6 51 50 6 54 minecraft:stone', '-15 3 84 15 3 90 minecraft:water']) { await send('fill ' + c); }
    for (const z of [66, 71, 76]) { for (let x = -45; x <= 45; x += 6) { const px = x + (z / 5 % 3 | 0); await send(`fill ${px} 4 ${z} ${px} 6 ${z} minecraft:cobblestone`); } }
  }
  if (teren === 'ukazi') { // two pens: over the wall of three they climb, the wall of four keeps them in
    for (const [x, h] of [[-40, 6], [40, 7]]) { await send(`fill ${x - 3} 4 -43 ${x + 2} ${h} -37 minecraft:stone 0 hollow`); await send(`fill ${x - 2} 4 -42 ${x + 1} 9 -38 minecraft:air`); }
  }
  await send(SCENE.flat ? 'noppes clone spawn FFA_K 1 0,4,40' : `noppes clone spawn FFA_K 1 ${SCENE.from[0] + 60},120,${SCENE.from[1]}`);
  await send('rwdiag chunks on 1');
  if (!await wait('MARSH-GO', 60)) { throw new Error('vojska ni krenila\n' + log.slice(-2500)); }
  if (process.env.POHOD_PONOVNO) {
    await new Promise(r => setTimeout(r, Number(process.env.POHOD_PONOVNO) * 1000)); await stop(); const before = log;
    await start('svet'); if (!await wait('MARSH-AGAIN', 60)) { throw new Error('po ponovnem zagonu ni vojske\n' + log.slice(-2500)); }
    await wait('MARSH-END', SCENE.limit); log = before + log;
  } else { await wait('MARSH-END', SCENE.limit); }
} catch (e) { failure = e; }
try { await stop(); } catch (e) { failure = failure || e; }
fs.writeFileSync(path.join(dir, oznaka + '.log'), log);
if (failure) { console.error(String(failure)); process.exitCode = 1; }

// ---- meritve
const go = /MARSH-GO members=(\d+) ok=(\w+) y=(\S+)/.exec(log), men = new Map(), times = [];
for (const m of log.matchAll(/MARSH-POS (\d+)((?: -?\d+,-?\d+,-?\d+,-?\d+)+)/g)) {
  const time = Number(m[1]); times.push(time);
  for (const p of m[2].trim().split(' ')) { const [id, x, y, z] = p.split(',').map(Number); if (!men.has(id)) { men.set(id, []); } men.get(id).push([time, x / 10, y / 10, z / 10]); }
}
const goal = [SCENE.to[0], SCENE.to[2]], t0 = times[0], res = [], cells = new Map(); let spread = 0; const q = (a, f) => { const s = [...a].sort((x, y) => x - y); return s.length ? s[Math.min(s.length - 1, Math.floor(f * s.length))] : 0; };
const start0 = [...men.values()].map(p => [p[0][1], p[0][3]]), mid0 = [0, 1].map(k => start0.reduce((s, p) => s + p[k], 0) / start0.length);
const D = Math.hypot(goal[0] - mid0[0], goal[1] - mid0[1]), ux = (goal[0] - mid0[0]) / D, uz = (goal[1] - mid0[1]) / D;
let n = 0; const lat = new Map();
for (const [id, p] of men) {
  let first = null, pause = 0, worst = 0, len = 0, arrive = null, waits = 0;
  const end = p[p.length - 1], isNear = q2 => Math.hypot(q2[1] - end[1], q2[3] - end[3]) < 1.2;
  for (let i = 1; i < p.length; i++) {
    const d = Math.hypot(p[i][1] - p[i - 1][1], p[i][3] - p[i - 1][3]); len += d;
    if (first === null && Math.hypot(p[i][1] - p[0][1], p[i][3] - p[0][3]) > 0.4) { first = p[i][0] - t0; }
    if (arrive === null && isNear(p[i]) && p.slice(i).every(isNear)) { arrive = p[i][0] - t0; }
    if (arrive === null) { if (d < 0.25) { pause += p[i][0] - p[i - 1][0]; waits += p[i][0] - p[i - 1][0]; worst = Math.max(worst, pause); } else { pause = 0; } }
    const along = (p[i][1] - mid0[0]) * ux + (p[i][3] - mid0[1]) * uz;
    if (along > D * 0.25 && along < D * 0.75) {
      const steps = Math.max(1, Math.ceil(d));
      for (let k = 0; k < steps; k++) { const c = Math.floor(p[i - 1][1] + (p[i][1] - p[i - 1][1]) * k / steps) + ',' + Math.floor(p[i - 1][3] + (p[i][3] - p[i - 1][3]) * k / steps); if (!cells.has(c)) { cells.set(c, new Set()); } cells.get(c).add(id); }
      if (along > D * 0.45 && along < D * 0.55 && !lat.has(id)) { lat.set(id, -(p[i][1] - mid0[0]) * uz + (p[i][3] - mid0[1]) * ux); }
    }
  }
  res.push({ id, first, worst, waits, len, arrive, left: Math.hypot(end[1] - goal[0], end[3] - goal[1]) }); n++;
}
const visits = [...cells.values()].reduce((s, c) => s + c.size, 0), busy = [...cells.values()].reduce((s, c) => s + (c.size > 2 ? c.size : 0), 0), lats = [...lat.values()];
const near = res.filter(r => r.left < 8 + 2.2 * Math.sqrt(n)), out = {
  teren, moz: n, hitrost: Number(hitrost), hoja: Number(speedOver), razdalja: Math.round(D), ukaz: go && go[2],
  prispeli: near.length, casVseh_s: Math.max(...near.map(r => r.arrive ?? 1e9)) / 20, casPolovice_s: q(near.map(r => r.arrive ?? 1e9), 0.5) / 20,
  prviKorak_s: { srednji: q(res.map(r => r.first ?? 1e9), 0.5) / 20, zadnji: Math.max(...res.map(r => r.first ?? 1e9)) / 20 },
  najdaljsePostanek_s: { srednji: q(res.map(r => r.worst), 0.5) / 20, p95: q(res.map(r => r.worst), 0.95) / 20, najvec: Math.max(...res.map(r => r.worst)) / 20 },
  skupajStanja_s: q(res.map(r => r.waits), 0.5) / 20, blokovNaSekundo: +(q(near.map(r => r.len / ((r.arrive || 1) / 20)), 0.5)).toFixed(2), ovinek: +(q(near.map(r => r.len), 0.5) / D).toFixed(2),
  sirinaCete_b: lats.length ? Math.round(q(lats, 0.98) - q(lats, 0.02)) : 0, istiKoraki: +(busy / Math.max(1, visits)).toFixed(2), najvecNaIstemBloku: Math.max(0, ...[...cells.values()].map(c => c.size)),
  boj: SCENE.enemies ? (log.match(/MARSH-FIGHT .*/g) || []).filter((v, i, a) => i === 0 || i === a.length - 1 || v.split(' ')[2] !== a[i - 1].split(' ')[2]).slice(0, 30) : undefined,
  konec: (() => { const m = /MARSH-FACE ((?:\S+ ?)+)/.exec(log); if (!m) { return undefined; } const a = m[1].trim().split(' ').map(v => v.split(',').map(Number)).filter(v => Math.hypot(v[0] / 10 - goal[0], v[1] / 10 - goal[1]) < 40), y = {}; for (const v of a) { const k = ((v[2] % 360) + 360) % 360; y[k] = (y[k] || 0) + 1; } const w = k => (Math.max(...a.map(v => v[k])) - Math.min(...a.map(v => v[k]))) / 10; return { naCilju: a.length, jezdecev: a.filter(v => v[3]).length, smeri: y, sirinaX: w(0), sirinaZ: w(1) }; })(),
  stanje: (log.match(/MARSH-STATUS .*/g) || []).pop(), napake: (log.match(/Exception|script errored/g) || []).length };
fs.writeFileSync(path.join(dir, oznaka + '.json'), JSON.stringify(out, null, 1));
console.log(JSON.stringify(out, null, 1));

// ---- slika
const [bx, bz, ex, ez] = SCENE.box, S = teren === 'dalec' ? 2 : 7, W = (ex - bx + 1) * S, H = (ez - bz + 1) * S, img = Buffer.alloc(W * H * 3, 235);
const put = (x, y, c, a = 1) => { if (x < 0 || y < 0 || x >= W || y >= H) { return; } const i = (y * W + x) * 3; for (let k = 0; k < 3; k++) { img[i + k] = img[i + k] * (1 - a) + c[k] * a; } };
const cell = teren === 'dalec' ? 4 : 1;
for (const m of log.matchAll(/MARSH-MAP (-?\d+) (\S+)/g)) {
  for (let k = 0; k * 2 < m[2].length; k++) {
    const h = m[2].charCodeAt(2 * k), ok = m[2][2 * k + 1], v = ok === '?' ? 250 : Math.max(120, Math.min(245, 150 + (h - 48 - (SCENE.flat ? 0 : 20)) * (SCENE.flat ? 14 : 3)));
    const c = ok === '1' ? [v, v, v - 18] : ok === '?' ? [250, 250, 250] : SCENE.flat || true ? [90, 120, 90] : [0, 0, 0];
    for (let a = 0; a < S * cell; a++) { for (let b = 0; b < S * cell; b++) { put(k * cell * S + a, (Number(m[1]) - bz) * S + b, c); } }
  }
}
const hue = h => { const f = k => { const a = (k + h / 30) % 12; return Math.round(255 * (0.42 - 0.38 * Math.max(-1, Math.min(a - 3, 9 - a, 1)))); }; return [f(0), f(8), f(4)]; };
let idx = 0;
for (const p of men.values()) {
  const c = hue(idx++ * 137 % 360);
  for (let i = 1; i < p.length; i++) {
    const x0 = (p[i - 1][1] - bx) * S, y0 = (p[i - 1][3] - bz) * S, x1 = (p[i][1] - bx) * S, y1 = (p[i][3] - bz) * S, L = Math.max(1, Math.ceil(Math.hypot(x1 - x0, y1 - y0) * 2));
    if (Math.hypot(x1 - x0, y1 - y0) > 40 * S) { continue; }
    for (let k = 0; k <= L; k++) { const x = x0 + (x1 - x0) * k / L, y = y0 + (y1 - y0) * k / L; put(Math.floor(x), Math.floor(y), c, 0.8); put(Math.floor(x + 0.7), Math.floor(y), c, 0.45); put(Math.floor(x), Math.floor(y + 0.7), c, 0.45); }
  }
  const e = p[p.length - 1]; for (let a = -2; a <= 2; a++) { for (let b = -2; b <= 2; b++) { put(Math.floor((e[1] - bx) * S) + a, Math.floor((e[3] - bz) * S) + b, [20, 20, 20]); } }
}
const crcT = Array.from({ length: 256 }, (_, i) => { let c = i; for (let k = 0; k < 8; k++) { c = c & 1 ? 0xedb88320 ^ c >>> 1 : c >>> 1; } return c >>> 0; });
const crc = b => { let c = 0xffffffff; for (const v of b) { c = crcT[(c ^ v) & 255] ^ c >>> 8; } return (c ^ 0xffffffff) >>> 0; };
const chunk = (t, d) => { const b = Buffer.concat([Buffer.from(t), d]), o = Buffer.alloc(8 + b.length); o.writeUInt32BE(d.length, 0); b.copy(o, 4); o.writeUInt32BE(crc(b), 4 + b.length); return o; };
const raw = Buffer.alloc(H * (W * 3 + 1)); for (let y = 0; y < H; y++) { img.copy(raw, y * (W * 3 + 1) + 1, y * W * 3, (y + 1) * W * 3); }
const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(W, 0); ihdr.writeUInt32BE(H, 4); ihdr[8] = 8; ihdr[9] = 2;
fs.writeFileSync(path.join(dir, oznaka + '.png'), Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]));
