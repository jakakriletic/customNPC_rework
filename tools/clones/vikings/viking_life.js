// Life of the Viking settlement: work, meals in the hall, beds, watches, talk. Needs viking_plan.js and viking_text.js.
// One shared copy serves them all; the script tab of each NPC only forwards its events (see the "Viking ..." clones).
// After editing: /noppes script reload
var VIKINGS = (function () {
 var CFG = {audience: 28, talkChance: 0.25, reach: 90};
 var Line = Java.type('noppes.npcs.controllers.data.Line');
 var S = {}, recent = [], stats = {talks: 0, lines: 0, jumps: 0}, factionId = -1;

 function rnd(n) { return Math.floor(Math.random() * n); }
 function pick(a) { return a[rnd(a.length)]; }
 function dist2(npc, x, z) { var a = npc.getX() - x, b = npc.getZ() - z; return a * a + b * b; }
 function face(npc, x, z) { npc.setRotation(Math.atan2(-(x - npc.getX()), z - npc.getZ()) * 180 / Math.PI); }
 function near(npc, r, type) { return npc.getWorld().getNearbyEntities(Math.floor(npc.getX()), Math.floor(npc.getY()), Math.floor(npc.getZ()), r, type); }
 function players(npc, r) { return near(npc, r, 1); }
 // Whoever is in creative or spectator mode is not there for them.
 function seen(p) { var g = p.getGamemode(); return g !== 1 && g !== 3; }
 // Speech bubble only, so that a lively village does not flood the chat.
 function bubble(npc, text) { var l = new Line(text); l.hideText = true; npc.getMCEntity().saySurrounding(l); }
 function fill(t, a, b, o) { return t.replace(/\{a\}/g, a).replace(/\{b\}/g, b).replace(/\{o\}/g, o).replace(/\{j\}/g, PLAN.jarl); }

 // The people of the village are a faction of their own; it is made when the first of them appears.
 function faction() {
  if (factionId >= 0) { return factionId; }
  var fc = Java.type('noppes.npcs.controllers.FactionController').instance, f = fc.getFactionFromName('Vikings');
  if (f == null) {
   f = fc.create('Vikings', 0x4FA3C7);
   f.setDefaultPoints(0);
   PLAN.foes.forEach(function (id) { if (fc.get(id) != null) { f.addHostile(id); } });
   f.save();
  }
  return factionId = f.getId();
 }

 function init(e) {
  var npc = e.npc, d = npc.getStoreddata(), disp = npc.getDisplay(), c = PLAN.cast[String(disp.getName())];
  if (npc.getFaction().getId() !== faction()) { npc.setFaction(faction()); }
  if (c && !d.has('vik')) {
   d.put('vik', 1);
   disp.setSkinTexture(PLAN.skins + c.skin + '.png');
   disp.setTitle(c.title);
   if (c.size) { disp.setSize(c.size); }
   var inv = npc.getInventory(), w = npc.getWorld();
   if (c.right) { inv.setRightHand(w.createItem(c.right, 0, 1)); }
   if (c.left) { inv.setLeftHand(w.createItem(c.left, 0, 1)); }
  }
  // the women of the first day came with a body of half its size, and a shield of the full one
  for (var small = true, i = 0; i < 6 && small; i++) { small = disp.getModelScale(i)[1] <= 0.5; }
  if (small) { for (i = 0; i < 6; i++) { disp.setModelScale(i, 1, 1, 1); } }
  npc.getAi().setReturnsHome(false);
  npc.getAi().setAnimation(0);
  npc.updateClient();
  delete S[String(npc.getUUID())];
 }

 function state(npc) {
  var id = String(npc.getUUID()), s = S[id];
  if (!s) {
   var name = String(npc.getDisplay().getName()), c = PLAN.cast[name];
   s = S[id] = {id: id, name: name, c: c, first: name.split(' ')[0], late: rnd(600) - 300, route: null, ri: 0, until: 0, leg: 0, stuck: 0, talk: 0, conv: null, nextTalk: 0, nextBark: 0, greeted: {}, mate: null, npc: npc, now: 0, pose: 0, hops: 0};
   s.fighter = !!(c && c.fighter);
   if (c && c.child) { npc.getAi().setRetaliateType(2); } // children run, whoever comes
   s.outside = !c || !inside(npc); // summoned somewhere else: just wanders about there
   if (s.outside) { npc.getAi().setMovingType(1); }
  }
  s.npc = npc;
  return s;
 }
 function inside(npc) { var b = PLAN.box; return npc.getX() > b[0] && npc.getX() < b[2] && npc.getZ() > b[1] && npc.getZ() < b[3]; }

 function dayTime(w) { return Number(w.getTime()) % 24000; }
 function phase(w) {
  if (w.isRaining()) { return 'rain'; }
  var t = dayTime(w);
  return t >= 14500 && t < 23000 ? 'night' : t >= 11300 && t < 14500 ? 'evening' : 'day';
 }

 // ---- beds and benches
 function pose(npc, s, n) {
  if (s.pose === n) { return; }
  s.pose = n;
  npc.getAi().setAnimation(n);
  if (n === 0 && s.from) { npc.setPosition(s.from[0], s.from[1], s.from[2]); s.from = null; }
  npc.updateClient();
 }
 function lie(npc, s, bed) { // bed: foot x y z, direction to the head 0 S 1 W 2 N 3 E
  var d = bed[3], x = d === 3 ? 0.5 : d === 1 ? -0.5 : 0, z = d === 0 ? 0.5 : d === 2 ? -0.5 : 0;
  s.from = [npc.getX(), npc.getY(), npc.getZ()];
  npc.getMCEntity().ais.orientation = [90, 0, 270, 180][d];
  npc.setPosition(bed[0] + 0.5 + x, bed[1] + 0.57, bed[2] + 0.5 + z);
  pose(npc, s, 2);
 }
 function sit(npc, s, seat) { // seat: x y z and the yaw he looks to
  s.from = [npc.getX(), npc.getY(), npc.getZ()];
  npc.setPosition(seat[0] + 0.5, seat[1] + PLAN.bench, seat[2] + 0.5);
  npc.setRotation(seat[3]);
  npc.getMCEntity().ais.orientation = seat[3];
  pose(npc, s, 1);
 }
 function seatFree(k, me) { for (var i in S) { if (S[i].seat === k && i !== me && S[i].now + 1200 > S[me].now) { return false; } } return true; }

 // ---- walking: along the ways of viking_plan.js, each from the middle of one place to the middle of another
 function way(a, b) { var r = PLAN.ways[a + '>' + b]; if (r) { return r; } r = PLAN.ways[b + '>' + a]; return r ? r.slice().reverse() : null; }
 function go(npc, s, place, spot, dwell, act) {
  var best = null, bd = 1e9, x = npc.getX(), y = npc.getY(), z = npc.getZ(), here = PLAN.places[place].s[0], route = [];
  var a = here[0] + 0.5 - x, b = here[2] + 0.5 - z, straight = a * a + b * b;
  if (straight > 36 || Math.abs(here[1] - y) > 2) {
   for (var o in PLAN.places) {
    var r = o === place ? null : way(o, place);
    if (!r) { continue; }
    for (var i = 0; i < r.length; i++) {
     var dx = r[i][0] + 0.5 - x, dz = r[i][2] + 0.5 - z, dy = (r[i][1] - y) * 3, d = dx * dx + dy * dy + dz * dz;
     if (d < bd - 0.01) { bd = d; best = [r, i]; }
    }
   }
   if (best) { for (var k = best[1]; k < best[0].length; k++) { route.push(best[0][k]); } }
  }
  if (!route.length) { route.push(here); }
  if (spot) { route.push(spot); }
  s.route = route; s.ri = 0; s.leg = 0; s.dwell = dwell; s.act = act || null; s.at = place; s.seat = act && act.sit !== undefined ? act.sit : -1;
 }
 function visit(npc, s, place, dwell) { go(npc, s, place, pick(PLAN.places[place].s), dwell); }
 function hall(npc, s, dwell) {
  var free = [], k = s.seat;
  if (k < 0) { for (var i = 0; i < PLAN.seats.length; i++) { if (seatFree(i, s.id)) { free.push(i); } } k = free.length ? pick(free) : -1; }
  if (k >= 0) { go(npc, s, 'hall', PLAN.seats[k].slice(4, 7), dwell, {sit: k}); } else { visit(npc, s, 'hall', dwell); }
 }
 function night(npc, s, t) {
  var left = (23300 - t + 24000) % 24000;
  if (s.c.bed !== undefined) { var b = PLAN.beds[s.c.bed]; go(npc, s, b[7], b.slice(4, 7), Math.min(left, 6000) + rnd(300), {bed: s.c.bed}); }
  else { hall(npc, s, 1500 + rnd(1500)); }
 }

 function nextGoal(npc, s) {
  var c = s.c, w = npc.getWorld(), t = (dayTime(w) + s.late + 24000) % 24000, r = Math.random();
  if (s.fighter) {
   var duty = c.shift === 'night' ? t >= 11500 || t < 1000 : c.shift === 'day' ? t < 12500 : true;
   if (duty && c.post) { // holds his post, looking out
    var p = PLAN.places[c.post], at = p.s[(c.spot || 0) % p.s.length];
    if (dist2(npc, at[0] + 0.5, at[2] + 0.5) < 4) { npc.setRotation(p.yaw + rnd(70) - 35); s.until = s.now + 100 + rnd(240); }
    else { go(npc, s, c.post, at, 0); }
    return;
   }
   if (duty && c.beat) { s.leap = ((s.leap === undefined ? rnd(c.beat.length) : s.leap) + 1) % c.beat.length; visit(npc, s, c.beat[s.leap], 60 + rnd(160)); return; }
   if (t >= 11300 && t < 15500) { hall(npc, s, 500 + rnd(900)); return; }
   if (t >= 14500 && t < 23300) { night(npc, s, t); return; }
   if (r < 0.45) { visit(npc, s, 'drill', 200 + rnd(400)); } else if (r < 0.7) { hall(npc, s, 300 + rnd(400)); } else { visit(npc, s, pick(PLAN.stroll), 100 + rnd(200)); }
   return;
  }
  if (c.child) {
   if (t >= 13000 && t < 23600) { night(npc, s, t); } else { visit(npc, s, pick(PLAN.stroll), 30 + rnd(120)); }
   return;
  }
  if (t >= 14700 && t < 23300) { night(npc, s, t); }
  else if (t >= 11300 && t < 14700) { if (r < 0.85) { hall(npc, s, 600 + rnd(900)); } else { visit(npc, s, pick(PLAN.stroll), 200 + rnd(200)); } }
  else if (t >= 5600 && t < 7000 && r < 0.6) { hall(npc, s, 400 + rnd(400)); }
  else if (r < 0.7) { visit(npc, s, c.work, 400 + rnd(600)); }
  else if (r < 0.95) { visit(npc, s, pick(PLAN.stroll), 120 + rnd(240)); }
  else { visit(npc, s, c.home || 'hall', 200 + rnd(300)); }
 }

 function step(npc, s, p) { npc.navigateTo(p[0] + 0.5, p[1], p[2] + 0.5, (s.c && s.c.child ? 9 : 6) / Math.max(1, npc.getAi().getWalkingSpeed())); }
 function arrived(npc, s, now) {
  s.route = null; s.until = now + s.dwell; npc.clearNavigation();
  if (s.act && s.act.bed !== undefined) { lie(npc, s, PLAN.beds[s.act.bed]); }
  else if (s.act && s.act.sit !== undefined) { sit(npc, s, PLAN.seats[s.act.sit]); }
 }
 function walk(npc, s, now) {
  if (!s.route) { if (now >= s.until) { pose(npc, s, 0); nextGoal(npc, s); } return; }
  var p = s.route[s.ri], last = s.ri === s.route.length - 1, d = dist2(npc, p[0] + 0.5, p[2] + 0.5);
  if (d < (last ? 1.4 : p[3] ? 0.5 : 3.5) && Math.abs(npc.getY() - p[1]) < 2.5) {
   s.ri++; s.leg = 0; s.hops++; s.stuck = 0;
   if (last) { arrived(npc, s, now); return; }
   step(npc, s, s.route[s.ri]);
   return;
  }
  if (!s.leg) { s.leg = s.seen = now; s.px = npc.getX(); s.pz = npc.getZ(); }
  if (now - s.seen >= 60) {
   if (dist2(npc, s.px, s.pz) < 0.4) { npc.setMotionY(0.42); step(npc, s, p); } // over a drift of snow or a sill
   s.seen = now; s.px = npc.getX(); s.pz = npc.getZ();
  }
  if (now - s.leg > 260) { // no progress: plan again from here; the last resort is a step to the next point while nobody looks
   s.leg = 0; s.stuck++;
   s.lastStuck = [Math.round(npc.getX()), Math.round(npc.getY()), Math.round(npc.getZ())].join(',') + ' to ' + p.join(',');
   if (s.stuck >= 2 && (s.stuck >= 6 || players(npc, 20).length === 0)) { npc.setPosition(p[0] + 0.5, p[1], p[2] + 0.5); s.stuck = 0; stats.jumps++; return; }
   if (s.stuck >= 4) { s.route = null; s.until = now + 40; return; }
   step(npc, s, p);
   return;
  }
  if (!npc.isNavigating()) { step(npc, s, p); }
 }

 // ---- talking
 function free(o, now) { return !o.conv && o.talk <= now && o.nextTalk <= now && now - o.now < 40 && o.pose !== 2 && o.c && o.npc.isAlive() && o.npc.getAttackTarget() == null; }
 function startTalk(npc, s, now) {
  var list = near(npc, 5, 2), i, o = null;
  for (i = 0; i < list.length; i++) {
   var c = S[String(list[i].getUUID())];
   if (c && c.id !== s.id && !c.c.child && free(c, now) && Math.abs(c.npc.getY() - npc.getY()) < 1.5 && npc.canSeeEntity(c.npc)) { o = c; break; }
  }
  if (!o) { return false; }
  if (s.fighter && !o.fighter) { var swap = s; s = o; o = swap; }
  var who = s.fighter ? 'FF' : o.fighter ? 'CF' : 'CC', ph = phase(npc.getWorld()), opts = [], C = TEXT.talks;
  for (i = 0; i < C.length; i++) {
   if (C[i].who === who && (C[i].when === 'any' || C[i].when === ph) && recent.indexOf(i) < 0) { opts.push(i); if (C[i].when === ph) { opts.push(i); } }
  }
  if (!opts.length) { recent = recent.slice(-3); return false; }
  var id = pick(opts), names = Object.keys(PLAN.cast), third = pick(names).split(' ')[0];
  while (third === s.first || third === o.first) { third = pick(names).split(' ')[0]; }
  recent.push(id); if (recent.length > 18) { recent.shift(); }
  s.conv = {lines: C[id].l.map(function (t) { return fill(t, s.first, o.first, third); }), i: 0, next: now + 10, mate: o};
  s.talk = o.talk = now + 80; s.mate = o; o.mate = s;
  s.npc.clearNavigation(); o.npc.clearNavigation();
  stats.talks++;
  return true;
 }
 function converse(npc, s, now) {
  var c = s.conv, o = c.mate;
  if (!o.npc.isAlive() || o.npc.getAttackTarget() != null || dist2(npc, o.npc.getX(), o.npc.getZ()) > 64) { endTalk(s, o, now); return; }
  if (now < c.next) { return; }
  if (c.i >= c.lines.length) { endTalk(s, o, now); return; }
  var t = c.lines[c.i], wait = 35 + Math.round(t.length * 0.9);
  bubble(c.i % 2 === 0 ? npc : o.npc, t);
  stats.lines++;
  c.i++; c.next = now + wait;
  s.talk = o.talk = now + wait + 40;
 }
 function endTalk(s, o, now) {
  s.conv = null; o.conv = null; s.talk = o.talk = 0; s.mate = o.mate = null; s.leg = o.leg = 0;
  s.nextTalk = now + 500 + rnd(900); o.nextTalk = now + 500 + rnd(900);
 }
 function bark(npc, s, now) {
  var ph = phase(npc.getWorld()), b = TEXT.barks, job = s.c.job;
  s.nextBark = now + 500 + rnd(1100);
  if (s.pose === 2) { if (Math.random() < 0.3) { bubble(npc, 'Zzz...'); } }
  else if (s.fighter) { bubble(npc, pick(ph === 'night' ? b.guardNight : ph === 'evening' ? b.guardEvening : b.guardDay)); }
  else if (TEXT.jobs[job] && (s.c.child || Math.random() < 0.6)) { bubble(npc, fill(pick(TEXT.jobs[job]), s.first, '', '')); }
  else { bubble(npc, pick(b[ph])); }
 }
 function greet(npc, s, now, pls) {
  if (s.pose === 2) { return false; }
  for (var i = 0; i < pls.length; i++) {
   var p = pls[i], n = String(p.getName());
   if (!seen(p) || dist2(npc, p.getX(), p.getZ()) > 20 || (s.greeted[n] || 0) > now || Math.random() > 0.3) { continue; }
   s.greeted[n] = now + 3600; s.nextBark = now + 400;
   var g = TEXT.greet, nt = phase(npc.getWorld()) === 'night';
   if (!s.pose) { face(npc, p.getX(), p.getZ()); }
   bubble(npc, pick(s.fighter ? (nt ? g.guardNight : g.guard) : (nt ? g.folkNight : g.folk)).replace(/\{p\}/g, n));
   return true;
  }
  return false;
 }

 function tick(e) {
  var npc = e.npc;
  if (!npc.isAlive()) { return; }
  var s = state(npc), now = Number(npc.getWorld().getTotalTime());
  s.now = now;
  if (PLAN.log && now >= (stats.logged || 0)) { stats.logged = now + PLAN.log; Java.type('noppes.npcs.LogWriter').info('VIKINGS ' + dayTime(npc.getWorld()) + '\n' + report()); }
  if (npc.getAttackTarget() != null) { // a fight: that is the business of the CustomNPCs AI
   if (s.conv) { endTalk(s, s.conv.mate, now); }
   pose(npc, s, 0);
   s.route = null; s.talk = 0; s.until = now + 60;
   return;
  }
  if (String(npc.getMCEntity().getRwArmy()) !== '') { // called to arms: his general moves him now, not the day of the village
   if (s.conv) { endTalk(s, s.conv.mate, now); }
   if (!s.war) { s.war = true; npc.getAi().setMovingType(0); }
   pose(npc, s, 0);
   s.route = null; s.talk = 0; s.until = now + 40;
   return;
  }
  if (s.war) { s.war = false; s.outside = !s.c || !inside(npc); if (s.outside) { npc.getAi().setMovingType(1); } }
  if (!s.c) { return; }
  if (s.talk > now) {
   if (npc.isNavigating()) { npc.clearNavigation(); }
   if (s.mate && !s.pose) { face(npc, s.mate.npc.getX(), s.mate.npc.getZ()); }
   if (s.conv) { converse(npc, s, now); }
   return;
  }
  if (s.conv) { endTalk(s, s.conv.mate, now); }
  if (!s.outside) { walk(npc, s, now); }
  if (s.nextTalk > now && s.nextBark > now) { return; }
  var pls = players(npc, CFG.audience);
  if (pls.length === 0) { return; } // nobody around to hear it
  if (greet(npc, s, now, pls)) { return; }
  if (s.nextTalk <= now && s.pose !== 2 && !s.c.child && Math.random() < CFG.talkChance && startTalk(npc, s, now)) { return; }
  if (s.nextBark <= now && Math.random() < 0.05) { bark(npc, s, now); }
 }
 function interact(e) {
  if (!seen(e.player)) { return; }
  var npc = e.npc, s = state(npc), p = e.player, d = s.c && s.c.child ? TEXT.chat.child : s.fighter ? TEXT.chat.guard : TEXT.chat.folk;
  if (s.talkIx === undefined) { s.talkIx = rnd(d.length); }
  if (s.pose === 2) { npc.sayTo(p, 'Mmmh... five more minutes, mother...'); return; }
  if (!s.mate) { if (!s.pose) { face(npc, p.getX(), p.getZ()); } npc.clearNavigation(); s.talk = Number(npc.getWorld().getTotalTime()) + 80; }
  npc.sayTo(p, fill(d[s.talkIx++ % d.length], s.first, '', ''));
 }
 function damaged(e) {
  var npc = e.npc, s = state(npc), now = Number(npc.getWorld().getTotalTime());
  if (s.mate) { endTalk(s, s.mate, now); }
  s.talk = 0;
  pose(npc, s, 0);
  if ((s.nextCry || 0) > now) { return; }
  s.nextCry = now + 60;
  bubble(npc, pick(s.fighter ? TEXT.barks.guardHurt : TEXT.barks.hurt));
 }
 // For a test: with PLAN.log = n every n ticks into the log.
 function report() {
  var out = [];
  for (var i in S) { var s = S[i]; out.push(s.name + ' ' + Math.round(s.npc.getX()) + ' ' + Math.round(s.npc.getY()) + ' ' + Math.round(s.npc.getZ()) + ' ' + (s.pose === 2 ? 'sleeps' : s.pose === 1 ? 'sits' : s.route ? 'walks to ' + s.at + ' ' + s.ri + '/' + s.route.length : 'at ' + s.at) + (s.lastStuck ? ' stuck ' + s.lastStuck : '')); }
  return out.join('\n') + '\ntalks ' + stats.talks + ' lines ' + stats.lines + ' jumps ' + stats.jumps;
 }
 return {init: init, tick: tick, interact: interact, damaged: damaged, cfg: CFG, states: S, stats: stats, report: report};
})();
VIKINGS;
