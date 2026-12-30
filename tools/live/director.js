// The director: orders to any NPCs of the running world, for an AI (or an operator) at the other end of /rwlive. Lives in <world>/customnpcs/live/director.js
// and is read again as soon as it changes. Orders are kept in orders.json next to it, so neither a new version nor a restart loses them.
var J = {API: Java.type('noppes.npcs.api.NpcAPI').Instance(), Army: Java.type('noppes.npcs.rework.army.ArmyApi'), Puppet: Java.type('noppes.npcs.rework.smart.Puppet'),
 Log: Java.type('noppes.npcs.LogWriter'), Files: Java.type('java.nio.file.Files'), Paths: Java.type('java.nio.file.Paths'), Str: Java.type('java.lang.String')};
var D = {orders: [], events: [], next: 1, ev: 0, beat: 0, dirty: false};
var HELP = [
 'WHO: all | vikings (part of a faction name) | army:X | team:X | player:X | Kari_Longshank (part of a name); join with +, narrow with /fighters /near=x,z,r /n=8 /not=Arne,Dagny',
 'look [who]              everybody in groups, with orders and players;   who <who>   one line for each',
 'hunt <who> <whom> [speed]    go after a player or NPCs wherever they go, kill them, go home',
 'defend <who> <whom>     a hunt that is never doubled and takes no man from another order;   marks: tag:X, box: /in=x0,z0,x1,z1',
 'go <who> x y z [speed]  walk there, fight what is met, stay;   guard <who> x y z   the same;   follow <who> <whom>;   gather <who> x y z   folk too, they come and wait',
 'raid <team> <who> x y z [whom]   a smart general leads a planned attack with camp and signal',
 'recall <id|all>   everybody goes home;   drop <id|all>   let go on the spot;   orders;   log [since]',
 'say <who> <text>;   set <who> hp|damage|speed|range|aggro|size|title|faction|main|off <value>;   tp <who> x y z;   spawn <tab> <clone_name> <n> x y z',
 'ground x y z r   heights and top blocks around a spot;   post <tab> <clone_name> <army|-> <class|auto> <yaw> x,y,z;x,y,z...   one man on each spot, with his class in the army;   stand <who> [yaw]   no more strolling, back to their places at once',
 'home <who> x y z [range]   from now on a smart NPC spends his free time round this place',
 'pace [percent]   how fast all slaves walk and work, 25 to 400'].join('\n');

// ---- small things
function now() { return Number(J.API.getIWorld(0).getTotalTime()); }
function r0(n) { return Math.round(n); }
function pos(e) { return [e.getX(), e.getY(), e.getZ()]; }
function at(p) { return p.map(r0).join(' '); }
function d2(a, b) { var x = a[0] - b[0], z = a[2] - b[2]; return Math.sqrt(x * x + z * z); }
function gap(a, b) { return Math.max(d2(a, b), Math.abs(a[1] - b[1]) * 0.7); }
function nameOf(e) { return String(e.getType() === 2 ? e.getDisplay().getName() : e.getName()); }
function dimOf(e) { return e.getWorld().getDimension().getId(); }
function note(o, t) { D.events.push([++D.ev, now(), (o ? '#' + o.id + ' ' : '') + t]); if (D.events.length > 300) { D.events.shift(); } J.Log.info('RWLIVE ' + (o ? '#' + o.id + ' ' : '') + t); }
function run(cmd) { return String(J.API.executeCommand(J.API.getIWorld(0), cmd)).trim(); }
function smart(n) { return J.Puppet.smart(n.getMCEntity()); }
function team(n) { return smart(n) ? String(n.getMCEntity().roleInterface.team) : ''; }
function army(n) { return String(J.Army.armyOf(n)); }
function num(s, what) { var v = Number(s); if (s === undefined || isNaN(v)) { throw 'a number is needed for ' + what + ', not "' + s + '"'; } return v; }
function place(a, i) { return [num(a[i], 'x'), num(a[i + 1], 'y'), num(a[i + 2], 'z')]; }
function mean(l) { var m = [0, 0, 0]; l.forEach(function (p) { for (var i = 0; i < 3; i++) { m[i] += p[i] / l.length; } }); return m; }
function mode(p) { return ['survival', 'creative', 'adventure', 'spectator'][p.getGamemode()]; }
function mortal(e) { return e.getType() !== 1 || p02(e); }
function p02(p) { var g = p.getGamemode(); return g !== 1 && g !== 3; }

// ---- who
function worlds(f) { var w = J.API.getIWorlds(); for (var i = 0; i < w.length; i++) { f(w[i]); } }
function people(type) { var l = []; worlds(function (w) { var a = type === 1 ? w.getAllPlayers() : w.getAllEntities(2); for (var i = 0; i < a.length; i++) { if (a[i].isAlive()) { l.push(a[i]); } } }); return l; }
// Folk with a hammer or a staff also hit back; a fighter is a soldier of an army, a guard, or somebody made for it.
function might(n) { var s = n.getStats(), m = n.getMCEntity(); return 'str ' + s.getMelee().getStrength() + ' bow ' + s.getRanged().getStrength() + ' max ' + s.getMaxHealth() + ' job ' + m.advanced.job + ' role ' + m.advanced.role + ' aggro ' + s.getAggroRange() + ' ret ' + n.getAi().getRetaliateType(); }
function fighter(n) { return smart(n) || army(n) !== '' || n.getAi().getRetaliateType() === 0 && !n.isChild() && /^[02]$/.test(String(n.getMCEntity().advanced.role)) && (Number(n.getMCEntity().advanced.job) === 3 || n.getStats().getMaxHealth() >= 50 && n.getStats().getMelee().getStrength() > 1); }
function has(text, part) { return String(text).toLowerCase().replace(/ /g, '_').indexOf(part) >= 0; }
function select(sel, wantFighters) {
 var parts = String(sel).split('/'), all = people(2), pl = null, out = [], ids = {}, named = false;
 parts[0].split('+').forEach(function (t) {
  var k = t.toLowerCase(), c = k.indexOf(':'), v = k.substring(c + 1), h = c > 0 ? k.substring(0, c) : '', f;
  if (h === 'army') { f = function (n) { return army(n).toLowerCase() === v; }; }
  else if (h === 'team') { f = function (n) { return team(n).toLowerCase() === v; }; }
  else if (h === 'player') { f = null; }
  else if (h === 'tag') { f = function (n) { return n.hasTag(v); }; }
  else if (h) { throw 'unknown kind "' + h + '"'; }
  else if (k === 'all') { f = function () { return true; }; }
  else { pl = people(1).filter(function (p) { return String(p.getName()).toLowerCase() === k; }); f = pl.length ? null : all.some(function (n) { return has(n.getFaction().getName(), k); }) ? function (n) { return has(n.getFaction().getName(), k); } : (named = true, function (n) { return has(nameOf(n), k); }); }
  (f ? (h === 'tag' ? all.concat(people(1).filter(mortal)) : all).filter(f) : pl && pl.length ? pl : people(1).filter(function (p) { return String(p.getName()).toLowerCase() === v; })).forEach(function (n) { var id = String(n.getUUID()); if (!ids[id]) { ids[id] = 1; out.push(n); } });
 });
 var fit = wantFighters && !named, nr = null, count = 0;
 parts.slice(1).forEach(function (t) {
  var e = t.indexOf('='), k = e < 0 ? t : t.substring(0, e), v = t.substring(e + 1);
  if (k === 'fighters') { fit = true; }
  else if (k === 'all') { fit = false; }
  else if (k === 'near') { nr = v.split(',').map(Number); out = out.filter(function (n) { return d2(pos(n), [nr[0], 0, nr[1]]) <= (nr[2] || 50); }); }
  else if (k === 'in') { var b = v.split(',').map(Number); out = out.filter(function (n) { return n.getX() > b[0] && n.getZ() > b[1] && n.getX() < b[2] && n.getZ() < b[3]; }); }
  else if (k === 'not') { v.toLowerCase().split(',').forEach(function (x) { out = out.filter(function (n) { return !has(nameOf(n), x) && !has(n.getType() === 2 ? n.getDisplay().getTitle() : '', x); }); }); }
  else if (k === 'n') { count = Number(v); }
  else { throw 'unknown filter "' + k + '"'; }
 });
 if (fit) { out = out.filter(function (n) { return n.getType() !== 2 || fighter(n); }); }
 if (count) { var c = nr ? [nr[0], 0, nr[1]] : null; if (c) { out.sort(function (a, b) { return d2(pos(a), c) - d2(pos(b), c); }); } out = out.slice(0, count); }
 return out;
}
function some(sel, f) { var l = select(sel, f); if (!l.length) { throw 'nobody awake fits "' + sel + '" (land that is not loaded is not seen)'; } return l; }
function npcs(sel, f) { var l = some(sel, f).filter(function (n) { return n.getType() === 2; }); if (!l.length) { throw '"' + sel + '" is no NPC'; } return l; }

// ---- orders
function save() {
 var p = J.Paths.get(DIR, 'orders.json');
 if (!D.orders.length) { J.Files.deleteIfExists(p); return; }
 J.Files.write(p, new J.Str(JSON.stringify({next: D.next, orders: D.orders})).getBytes('UTF-8'));
}
(function () {
 var p = J.Paths.get(DIR, 'orders.json');
 if (J.Files.exists(p)) { var s = JSON.parse(String(new J.Str(J.Files.readAllBytes(p), 'UTF-8'))); D.next = s.next; D.orders = s.orders; }
})();
function holder(id) { for (var i = 0; i < D.orders.length; i++) { for (var k = 0; k < D.orders[i].who.length; k++) { if (D.orders[i].who[k].id === id) { return D.orders[i]; } } } return null; }
function enlist(o, n, old) {
 var id = String(n.getUUID()), h = holder(id), m = old;
 if (h) { h.who = h.who.filter(function (x) { if (x.id === id) { m = m || x; } return x.id !== id; }); } // a new order replaces the old one; home stays where it was
 if (!m) { m = {id: id, name: nameOf(n), team: team(n), from: pos(n), dim: dimOf(n), prev: army(n)}; }
 m.at = pos(n); m.t = now(); m.stuck = 0; m.gone = 0;
 if (!m.team) { J.Army.assign(n, o.army); }
 o.who.push(m);
}
function order(kind, l, more) {
 var id = D.next++, o = {id: id, kind: kind, army: 'Live' + id, who: [], began: now(), sent: 0, goal: null, lost: [], dim: dimOf(l[0])};
 for (var k in more) { o[k] = more[k]; }
 if (l.some(function (n) { return dimOf(n) !== o.dim; })) { throw 'they are not all in one dimension'; }
 if (!J.Army.create(o.army, 'faction:' + l[0].getFaction().getId())) { throw 'the army ' + o.army + ' could not be made'; }
 l.forEach(function (n) { enlist(o, n); });
 D.orders = D.orders.filter(function (x) { if (!x.who.length) { J.Army.remove(x.army); } return x.who.length > 0; });
 D.orders.push(o); D.dirty = true;
 return o;
}
function find(m) { var w = J.API.getIWorld(m.dim), e = w === null ? null : w.getEntity(m.id); return e; }
function release(m, n) {
 if (m.team) { run('smart ' + m.team + ' serve'); return; }
 if (n === null) { return; }
 if (m.prev && J.Army.exists(m.prev)) { J.Army.assign(n, m.prev); } else { J.Army.unassign(n); }
}
function finish(o, why) {
 if (o.kind === 'raid') { run('smart ' + o.team + ' general off'); run('smart ' + o.team + ' serve'); }
 o.who.forEach(function (m) { release(m, find(m)); });
 J.Army.remove(o.army);
 D.orders = D.orders.filter(function (x) { return x !== o; }); D.dirty = true;
 note(o, why);
}
// Home are the places where they stood when they were called, so men of two villages part again.
function goHome(o, why) {
 var groups = [], live = [];
 note(o, why + '; they go home');
 o.who.forEach(function (m) { var n = find(m); if (n === null || !n.isAlive()) { return; } live.push(n); for (var i = 0; i < groups.length; i++) { if (d2(groups[i].m.from, m.from) < 40) { groups[i].l.push([m, n]); return; } } groups.push({m: m, l: [[m, n]]}); });
 live.forEach(function (n) { n.setAttackTarget(null); });
 if (o.kind === 'raid') { run('smart ' + o.team + ' general off'); run('smart ' + o.team + ' serve'); }
 o.who = [];
 groups.forEach(function (g) {
  var h = {id: D.next++, kind: 'home', who: [], began: now(), sent: 0, goal: null, lost: [], dim: o.dim, speed: 1, spot: mean(g.l.map(function (x) { return x[0].from; })), of: o.id};
  h.army = 'Live' + h.id;
  J.Army.create(h.army, 'faction:' + g.l[0][1].getFaction().getId());
  g.l.forEach(function (x) { enlist(h, x[1], x[0]); });
  D.orders.push(h);
 });
 J.Army.remove(o.army);
 D.orders = D.orders.filter(function (x) { return x !== o; }); D.dirty = true;
}
function send(o, g, t) {
 o.goal = g; o.sent = t; D.dirty = true;
 if (o.who.some(function (m) { return !m.team; })) { if (!J.Army.move(o.army, o.dim, g[0], g[1], g[2], 'freeforall', o.speed || 1.3, 'engage')) { note(o, 'the march to ' + at(g) + ' was refused: ' + J.Army.status(o.army)); } }
 o.who.forEach(function (m) { if (m.team) { run('smart ' + m.team + ' go ' + g.map(Math.floor).join(' ')); } });
}
function targets(o) { try { return select(o.whom).filter(function (e) { return e.isAlive() && dimOf(e) === o.dim && !o.who.some(function (m) { return m.id === String(e.getUUID()); }); }); } catch (x) { return []; } }
function near(p, l) { var b = null, d = 1e9; l.forEach(function (e) { var k = gap(p, pos(e)); if (k < d) { d = k; b = e; } }); return b; }

function step(o, t) {
 var live = [], i;
 o.who = o.who.filter(function (m) {
  var n = find(m);
  if (n !== null && n.isAlive()) { m.gone = 0; live.push([m, n]); return true; }
  if (n !== null || (m.gone = (m.gone || 0) + 1) > 60) { o.lost.push(m.name); note(o, m.name + (n !== null ? ' has fallen' : ' is gone from the loaded land') + ' at ' + at(m.at) + ', ' + (o.who.length - 1) + ' left'); D.dirty = true; if (m.team && n === null) { release(m, null); } return false; }
  return true;
 });
 if (!o.who.length) { finish(o, 'nobody is left'); return; }
 if (!live.length) { return; }
 var mid = mean(live.map(function (x) { return pos(x[1]); })), foes = null, g = o.spot, fights = 0;
 if (o.kind === 'home') {
  live.forEach(function (x) { if ((gap(pos(x[1]), x[0].from) < 22 || gap(pos(x[1]), o.spot) < 16) && x[1].getAttackTarget() === null) { release(x[0], x[1]); o.who.splice(o.who.indexOf(x[0]), 1); D.dirty = true; } });
  if (!o.who.length) { finish(o, 'everybody is home'); return; }
 }
 if (o.whom) {
  foes = targets(o);
  // Enemies in land that is not loaded are not beaten: only who is not found where he was last seen is.
  if (!foes.length && o.last && d2(mid, o.last) > 60) { g = o.last; }
  else if (!foes.length) {
   o.none = (o.none || 0) + 1;
   if (o.kind === 'hunt' && o.none >= (o.seen ? 6 : 30)) { goHome(o, o.whom + (o.seen ? ' is dead or gone' : ' is nowhere to be found')); }
   if (o.kind !== 'raid') { return; }
  } else {
   o.none = 0; o.seen = true;
   if (foes.length !== o.left) { if (o.left !== undefined && d2(mid, pos(near(mid, foes))) < 60) { note(o, foes.length + ' of the enemy left'); } o.left = foes.length; }
   var f = near(mid, foes); o.last = pos(f);
   if (o.kind !== 'raid') { g = o.last; if (f.getType() === 1 && !mortal(f) && !o.told) { o.told = true; note(o, nameOf(f) + ' is in ' + mode(f) + ' mode: they follow but cannot harm'); } }
  }
 }
 live.forEach(function (x) {
  var m = x[0], n = x[1], p = pos(n), v = n.getAttackTarget();
  if ((v === null || !v.isAlive()) && foes && foes.length && o.kind !== 'follow') { var e = near(p, foes), d = gap(p, pos(e)); if (mortal(e) && (d < 14 || d < 44 && n.canSeeEntity(e))) { n.setAttackTarget(e); v = e; } }
  if (v !== null) { fights++; m.t = t; m.at = p; m.stuck = 0; return; }
  if (t - m.t < 200) { return; }
  if (g && gap(p, g) > 14 && d2(p, m.at) < 2 && o.kind !== 'raid') {
   m.stuck++;
   var k = Math.min(1, 14 / d2(p, g)); n.navigateTo(p[0] + (g[0] - p[0]) * k, p[1], p[2] + (g[2] - p[2]) * k, 1.2);
   if (m.stuck === 2) { note(o, m.name + ' does not get on at ' + at(p)); }
  } else { m.stuck = 0; }
  m.t = t; m.at = p;
 });
 if (fights && !o.fight) { note(o, 'the fight begins at ' + at(mid)); }
 if (fights) { o.fight = o.last2 = t; } else if (o.fight && t - o.fight > 200) { o.fight = 0; }
 o.fights = fights; o.mid = mid;
 if (o.kind === 'raid') { if (o.seen && o.none >= 20 && !fights) { goHome(o, 'the enemy is beaten'); } return; }
 // defenders do not besiege for ever whom they cannot reach
 if (o.patience && !fights && t - (o.last2 || o.began) > o.patience) { (foes || []).forEach(function (e) { e.removeTag(String(o.whom).split('/')[0].substring(4)); }); goHome(o, 'they cannot get at ' + (o.left || 'the') + ' of the enemy'); return; }
 if (!g) { return; }
 var far = gap(mid, g), idle = live.filter(function (x) { return x[0].stuck > 0; }).length * 3 > live.length;
 if (!o.goal || t - o.sent > 60 && gap(o.goal, g) > (far > 80 ? 24 : 8) || t - o.sent > 400 && idle) { send(o, g, t); }
 if (!o.there && far < 14) { o.there = true; note(o, 'they are there, after ' + r0((t - o.began) / 20) + ' s'); }
}
function tick() {
 D.beat++;
 if (D.beat % 2 === 0) { var t = now(); D.orders.slice().forEach(function (o) { try { step(o, t); o.bad = ''; } catch (x) { if (o.bad !== String(x)) { o.bad = String(x); note(o, 'ERROR ' + x); } } }); }
 if (D.dirty || D.beat % 40 === 0 && D.orders.length) { D.dirty = false; save(); }
 return D.orders.length > 0;
}

// ---- reports
function state(o) {
 var t = now(), far = o.goal && o.mid ? r0(gap(o.mid, o.goal)) : null;
 return '#' + o.id + ' ' + o.kind + (o.whom ? ' ' + o.whom : '') + ': ' + o.who.length + ' men' + (o.lost.length ? ', ' + o.lost.length + ' lost' : '') + (o.mid ? ', at ' + at(o.mid) : '') + (far !== null ? ', ' + far + ' from the goal ' + at(o.goal) : '') +
  (o.fights ? ', ' + o.fights + ' fight' : '') + (o.whom && o.left !== undefined ? ', enemies ' + o.left : '') + ', ' + r0((t - o.began) / 20) + ' s';
}
function doing(n) { var v = n.getAttackTarget(), h = holder(String(n.getUUID())); return v !== null ? 'fights ' + nameOf(v) : h ? 'order #' + h.id : n.isNavigating() ? 'walks' : 'stands'; }
function line(n) { return nameOf(n) + ' <' + n.getDisplay().getTitle() + '> ' + at(pos(n)) + ' hp ' + r0(n.getHealth()) + '/' + r0(n.getMaxHealth()) + (army(n) ? ' army ' + army(n) : '') + (team(n) ? ' team ' + team(n) : '') + (fighter(n) ? '' : ' (no fighter)') + ' ' + doing(n); }
function look(sel) {
 var g = {}, out = [];
 people(1).forEach(function (p) { out.push('PLAYER ' + p.getName() + ' ' + at(pos(p)) + ' dim ' + dimOf(p) + ' ' + mode(p) + ' hp ' + r0(p.getHealth())); });
 (sel ? some(sel) : people(2)).forEach(function (n) { if (n.getType() !== 2) { return; } var k = n.getFaction().getName() + (army(n) ? ' / army ' + army(n) : ''); (g[k] = g[k] || []).push(n); });
 Object.keys(g).sort().forEach(function (k) {
  var l = g[k], hp = 0, max = 0, f = 0, w = 0, box = [1e9, 1e9, -1e9, -1e9];
  l.forEach(function (n) { hp += n.getHealth(); max += n.getMaxHealth(); if (n.getAttackTarget() !== null) { f++; } if (fighter(n)) { w++; } box = [Math.min(box[0], n.getX()), Math.min(box[1], n.getZ()), Math.max(box[2], n.getX()), Math.max(box[3], n.getZ())]; });
  out.push(k + ': ' + l.length + ' (' + w + ' fighters), hp ' + r0(hp / max * 100) + ' %, x ' + r0(box[0]) + '..' + r0(box[2]) + ' z ' + r0(box[1]) + '..' + r0(box[3]) + (f ? ', ' + f + ' fight' : ''));
 });
 return out.concat(D.orders.map(state)).join('\n');
}
function log(since) { var t = now(); return D.events.filter(function (e) { return e[0] > since; }).map(function (e) { return e[0] + ' (' + r0((t - e[1]) / 20) + ' s ago) ' + e[2]; }).join('\n') || 'nothing new'; }
function pickOrders(id) { var l = D.orders.filter(function (o) { return id === 'all' || String(o.id) === String(id).replace('#', '') || String(o.of) === id; }); if (!l.length) { throw 'no such order: ' + id; } return l; }

function ground(w, x, y, z) { for (var k = 0; k < 24; k++) { var s = [y - k, y + k]; for (var i = 0; i < 2; i++) { var b = w.getBlock(Math.floor(x), s[i] - 1, Math.floor(z)), a = w.getBlock(Math.floor(x), s[i], Math.floor(z)); if (!b.isAir() && !/water|lava|snow_layer|tallgrass/.test(String(b.getName())) && (a.isAir() || /snow_layer|tallgrass/.test(String(a.getName())))) { return s[i]; } } } return y; }
var SET = {
 hp: function (n, v) { n.getStats().setMaxHealth(num(v, 'hp')); n.setHealth(num(v, 'hp')); }, damage: function (n, v) { n.getStats().getMelee().setStrength(num(v, 'damage')); },
 speed: function (n, v) { n.getAi().setWalkingSpeed(num(v, 'speed')); }, range: function (n, v) { n.getStats().getMelee().setRange(num(v, 'range')); }, aggro: function (n, v) { n.getStats().setAggroRange(num(v, 'aggro')); },
 size: function (n, v) { n.getDisplay().setSize(num(v, 'size')); }, title: function (n, v) { n.getDisplay().setTitle(v); }, faction: function (n, v) { n.setFaction(num(v, 'faction')); },
 main: function (n, v) { n.getInventory().setRightHand(v === 'none' ? null : n.getWorld().createItem(v, 0, 1)); }, off: function (n, v) { n.getInventory().setLeftHand(v === 'none' ? null : n.getWorld().createItem(v, 0, 1)); }};

var DO = {
 help: function () { return HELP; },
 look: function (a) { return look(a[0]); },
 might: function (a) { return npcs(a[0]).slice(0, 80).map(function (n) { return nameOf(n) + ' ' + might(n); }).join('\n'); },
 who: function (a) { return npcs(a[0] || 'all').slice(0, 80).map(line).join('\n'); },
 orders: function () { return D.orders.map(state).join('\n') || 'no orders'; },
 log: function (a) { return log(Number(a[0] || 0)); },
 hunt: function (a) { some(a[1]); var o = order('hunt', npcs(a[0], true), {whom: a[1], speed: Number(a[2] || 1.3)}); return started(o); },
 defend: function (a) {
  if (D.orders.some(function (o) { return o.kind === 'hunt' && o.whom === a[1]; })) { return 'they are at it'; }
  some(a[1]);
  var l = npcs(a[0], true).filter(function (n) { var h = holder(String(n.getUUID())); return !h || h.kind === 'home' || h.kind === 'gather'; });
  return l.length ? started(order('hunt', l, {whom: a[1], speed: 1.4, patience: 2400})) : 'nobody is free';
 },
 go: function (a) { return started(order('go', npcs(a[0], true), {spot: place(a, 1), speed: Number(a[4] || 1.3)})); },
 guard: function (a) { return DO.go(a); },
 gather: function (a) { return started(order('gather', npcs(a[0]), {spot: place(a, 1), speed: Number(a[4] || 1)})); },
 follow: function (a) { some(a[1]); return started(order('follow', npcs(a[0], true), {whom: a[1]})); },
 raid: function (a) {
  var p = place(a, 2), o = order('raid', npcs(a[1], true).filter(function (n) { return !smart(n); }), {team: a[0], spot: p, goal: p, whom: a[5] || ''});
  note(o, 'raid: ' + run('smart ' + a[0] + ' general army ' + o.army) + ' ' + run('smart ' + a[0] + ' raid ' + p.map(Math.floor).join(' ')));
  return started(o);
 },
 recall: function (a) { return pickOrders(a[0]).map(function (o) { if (o.kind !== 'home') { goHome(o, 'recalled'); } return '#' + o.id + ' goes home'; }).join('\n'); },
 drop: function (a) { return pickOrders(a[0]).map(function (o) { finish(o, 'let go'); return '#' + o.id + ' is free'; }).join('\n'); },
 say: function (a) { var l = npcs(a[0]), t = a.slice(1).join(' '); l.forEach(function (n) { n.say(t); }); return l.length + ' said it'; },
 set: function (a) { if (!SET[a[1]]) { throw 'set what? ' + Object.keys(SET).join(' '); } var l = npcs(a[0]), v = a.slice(2).join(' '); l.forEach(function (n) { SET[a[1]](n, v); n.updateClient(); }); return l.length + ' changed'; },
 pace: function (a) { var C = Java.type('noppes.npcs.CustomNpcs'), was = C.RwSlavePace; if (a.length) { var v = num(a[0], 'percent'); if (v < 25 || v > 400) { throw 'percent from 25 to 400'; } C.RwSlavePace = v | 0; } return 'slaves at ' + C.RwSlavePace + ' percent (before ' + was + '); for good: RwSlavePace in config/CustomNpcs.cfg'; },
 home: function (a) { var l = npcs(a[0]).filter(smart), p = place(a, 1), r = a[4] ? num(a[4], 'range') : 22; if (!l.length) { throw 'only smart NPCs have such a home'; } l.forEach(function (n) { var u = J.Puppet.of(n.getMCEntity()), was = u.post(); u.free(new (Java.type('net.minecraft.util.math.BlockPos'))(p[0], p[1], p[2]), r); note(null, nameOf(n) + ' lives at ' + at(p) + ', before ' + was); }); return l.length + ' live round ' + at(p) + ' within ' + r; },
 tp: function (a) { var l = npcs(a[0]), p = place(a, 1); l.forEach(function (n, i) { var r = Math.sqrt(i) * 1.4, x = p[0] + 0.5 + Math.cos(i * 2.4) * r, z = p[2] + 0.5 + Math.sin(i * 2.4) * r; n.clearNavigation(); n.setPosition(x, ground(n.getWorld(), x, p[1], z), z); }); return l.length + ' moved to ' + at(p); },
 ground: function (a) {
  var w = J.API.getIWorld(0), p = place(a, 0).map(Math.floor), R = Math.min(num(a[3], 'radius'), 40), key = [], out = [];
  for (var z = p[2] - R; z <= p[2] + R; z++) { var row = [];
   for (var x = p[0] - R; x <= p[0] + R; x++) { var y = p[1] + 20; while (y > p[1] - 20 && w.getBlock(x, y, z).isAir()) { y--; } var b = String(w.getBlock(x, y, z).getName()), k = key.indexOf(b); if (k < 0) { k = key.push(b) - 1; } row.push((y - p[1]) + ':' + k); }
   out.push(row.join(' ')); }
  return 'KEY ' + key.join(' ') + '\n' + out.join('\n');
 },
 stand: function (a) {
  var l = npcs(a[0]);
  l.forEach(function (n) { n.getAi().setMovingType(0); n.clearNavigation(); var m = n.getMount(); (m === null ? n : m).setPosition(n.getHomeX() + 0.5, n.getHomeY(), n.getHomeZ() + 0.5); if (a.length > 1) { n.setRotation(num(a[1], 'yaw')); } n.updateClient(); });
  return l.length + ' stand in their places';
 },
 post: function (a) {
  var w = J.API.getIWorld(0), tab = num(a[0], 'tab'), name = a[1].replace(/_/g, ' '), duty = Java.type('noppes.npcs.rework.battle.Duty').find(a[3]), yaw = num(a[4], 'yaw'), ok = 0;
  if (duty === null) { throw 'no class ' + a[3]; }
  a[5].split(';').forEach(function (t) { var q = t.split(',').map(Number), n = w.spawnClone(q[0] + 0.5, q[1], q[2] + 0.5, tab, name); if (n === null) { return; } n.setRotation(yaw); if (a[2] !== '-') { if (!J.Army.assign(n, a[2])) { throw 'no army ' + a[2] + ' after ' + ok; } n.getMCEntity().setRwDuty(duty, ''); } ok++; });
  return ok + ' ' + name;
 },
 spawn: function (a) {
  var w = J.API.getIWorld(0), n = num(a[2], 'count'), p = place(a, 3), name = a[1].replace(/_/g, ' '), ok = 0;
  if (n > 200) { throw 'at most 200 at once'; }
  for (var i = 0; i < n; i++) { var r = Math.sqrt(i) * 1.6, x = p[0] + 0.5 + Math.cos(i * 2.4) * r, z = p[2] + 0.5 + Math.sin(i * 2.4) * r; if (w.spawnClone(x, ground(w, x, p[1], z), z, num(a[0], 'tab'), name) !== null) { ok++; } }
  return ok + ' of ' + n + ' ' + name + ' at ' + at(p);
 }
};
function started(o) { step(o, now()); save(); return '#' + o.id + ' ' + o.kind + ': ' + o.who.length + ' men: ' + o.who.map(function (m) { return m.name; }).join(', '); }
function command(args) {
 var a = Java.from(args).map(String), f = DO[a.length ? a[0].toLowerCase() : 'look'];
 if (!f) { return 'unknown: ' + a[0] + '\n' + HELP; }
 try { return String(f(a.slice(1))); } catch (x) { return 'ERROR ' + x; }
}
