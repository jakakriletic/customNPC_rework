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
  var npc = e.npc, d = npc.getStoreddata(), disp = npc.getDisplay(), c = castOf(String(disp.getName()), npc.getWorld());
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
   var name = String(npc.getDisplay().getName()), c = castOf(name, npc.getWorld());
   s = S[id] = {id: id, name: name, c: c, first: name.split(' ')[0], late: rnd(600) - 300, route: null, ri: 0, until: 0, leg: 0, stuck: 0, talk: 0, conv: null, nextTalk: 0, nextBark: 0, greeted: {}, mate: null, npc: npc, now: 0, pose: 0, hops: 0};
   s.fighter = !!(c && c.fighter);
   if (c && c.child) { npc.getAi().setRetaliateType(2); } // children run, whoever comes
   s.outside = !c || !!c.roam || !inside(npc, c); // summoned somewhere else: just wanders about there
   if (s.outside) { npc.getAi().setMovingType(1); }
  }
  s.npc = npc;
  return s;
 }
 function inside(npc, c) { if (c.tower) { return true; } var b = c.zone ? PLAN.zones[c.zone] : PLAN.box; return npc.getX() > b[0] && npc.getX() < b[2] && npc.getZ() > b[1] && npc.getZ() < b[3]; }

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
 // Who stands before the palisade of his camp goes in through the gate, not to the nearest way behind the wall.
 function shutOut(npc, s) { var f = s.c.zone === 'camp' && PLAN.fence, a, b; if (!f) { return false; } a = (npc.getX() - f[0]) / f[2]; b = (npc.getZ() - f[1]) / f[3]; return a * a + b * b > 1; }
 // The second village and the road have one tree of points instead: each knows the one before it, up to the square.
 function net(npc, to) {
  var N = PLAN.net, x = npc.getX(), y = npc.getY(), z = npc.getZ(), a = 0, bd = 1e12, i, up = {}, l = [], back = [], k = 0;
  for (i = 0; i < N.length; i++) { var dx = N[i][0] + 0.5 - x, dz = N[i][2] + 0.5 - z, dy = (N[i][1] - y) * 3, d = dx * dx + dy * dy + dz * dz; if (d < bd) { bd = d; a = i; } }
  for (i = a; i >= 0; i = N[i][3]) { up[i] = l.length; l.push(i); }
  for (i = to; up[i] === undefined; i = N[i][3]) { back.push(i); }
  l = l.slice(0, up[i] + 1).concat(back.reverse());
  // he is between two points already: not back to the nearer one first
  if (l.length > 1 && !N[l[0]][4] && !N[l[1]][4]) { var q = N[l[1]], p = N[l[0]], u = q[0] - p[0], v = q[2] - p[2]; if ((x - p[0] - 0.5) * u + (z - p[2] - 0.5) * v > 0) { l.shift(); } }
  return l.map(function (j) { var q = N[j]; return q[4] ? [q[0], q[1], q[2], 1] : [q[0], q[1], q[2]]; });
 }
 function go(npc, s, place, spot, dwell, act) {
  var best = null, bd = 1e9, x = npc.getX(), y = npc.getY(), z = npc.getZ(), here = PLAN.places[place].s[0], route = [];
  var a = here[0] + 0.5 - x, b = here[2] + 0.5 - z, straight = a * a + b * b;
  if (PLAN.places[place].n !== undefined) {
   if (straight > 20 || Math.abs(here[1] - y) > 2) { route = net(npc, PLAN.places[place].n); }
  } else if (shutOut(npc, s)) {
   route = PLAN.gateway.concat(way('campgate', place) || []);
  } else if (straight > 36 || Math.abs(here[1] - y) > 2) {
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
 // The hall of the village; for the men of the camp it is the fire.
 function hall(npc, s, dwell) {
  var free = [], k = s.seat, where = s.c.hall || 'hall';
  if (k === undefined || k < 0) { for (var i = 0; i < PLAN.seats.length; i++) { if ((PLAN.seats[i][7] || 'hall') === where && seatFree(i, s.id)) { free.push(i); } } k = free.length ? pick(free) : -1; }
  if (k >= 0) { go(npc, s, where, PLAN.seats[k].slice(4, 7), dwell, {sit: k}); } else { visit(npc, s, where, dwell); }
 }
 function night(npc, s, t) {
  var left = (23300 - t + 24000) % 24000;
  if (s.c.bed !== undefined) { var b = PLAN.beds[s.c.bed]; go(npc, s, b[7], b.slice(4, 7), Math.min(left, 6000) + rnd(300), {bed: s.c.bed}); }
  else { hall(npc, s, 1500 + rnd(1500)); }
 }

 function nextGoal(npc, s) {
  var c = s.c, w = npc.getWorld(), t = (dayTime(w) + s.late + 24000) % 24000, r = Math.random(), stroll = c.stroll || PLAN.stroll;
  if (c.caravan) { travel(npc, s); return; }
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
   if (r < 0.45) { visit(npc, s, c.drill || 'drill', 200 + rnd(400)); } else if (r < 0.7) { hall(npc, s, 300 + rnd(400)); } else { visit(npc, s, pick(stroll), 100 + rnd(200)); }
   return;
  }
  if (c.child) {
   if (t >= 13000 && t < 23600) { night(npc, s, t); } else { visit(npc, s, pick(stroll), 30 + rnd(120)); }
   return;
  }
  if (t >= 14700 && t < 23300) { night(npc, s, t); }
  else if (t >= 11300 && t < 14700) { if (r < 0.85) { hall(npc, s, 600 + rnd(900)); } else { visit(npc, s, pick(stroll), 200 + rnd(200)); } }
  else if (t >= 5600 && t < 7000 && r < 0.6) { hall(npc, s, 400 + rnd(400)); }
  else if (r < 0.7) { visit(npc, s, c.work, 400 + rnd(600)); }
  else if (r < 0.95) { visit(npc, s, pick(stroll), 120 + rnd(240)); }
  else { visit(npc, s, c.home || c.hall || 'hall', 200 + rnd(300)); }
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
 function free(o, now) { return !(o.c && (o.c.beast || o.c.caravan && walking(o.c.caravan))) && !o.conv && o.talk <= now && o.nextTalk <= now && now - o.now < 40 && o.pose !== 2 && o.c && o.npc.isAlive() && o.npc.getAttackTarget() == null; }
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
  var id = pick(opts), names = Object.keys(PLAN.cast).filter(function (n) { return PLAN.cast[n].town === s.c.town && !PLAN.cast[n].beast; }), third = pick(names).split(' ')[0];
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
  var ph = phase(npc.getWorld()), b = TEXT.barks, job = s.c.job, lost;
  s.nextBark = now + 500 + rnd(1100);
  if (s.pose === 2) { if (Math.random() < 0.3) { bubble(npc, 'Zzz...'); } }
  else if (Math.random() < 0.4 && (lost = mourned(now, s.c.town || 's')) !== null) { bubble(npc, fill(pick(s.fighter ? TEXT.funeral.guard : TEXT.funeral.day), s.first, lost.n.split(' ')[0], '')); }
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
  if (now >= W.next) { W.next = now + 20; direct(npc, now); hearth(npc, now); defend(npc, now); grow(npc, now); funerals(npc, now); renew(npc, now); trades(npc, now); }
  if (s.c && s.c.tower) { look(npc, s, now); } else if (s.fighter) { patrol(npc, s, now); }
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
  if (s.war) { s.war = false; s.outside = !s.c || !!s.c.roam || !inside(npc, s.c); if (s.outside) { npc.getAi().setMovingType(1); } }
  if (!s.c) { return; }
  if (s.talk > now) {
   if (npc.isNavigating()) { npc.clearNavigation(); }
   if (s.mate && !s.pose) { face(npc, s.mate.npc.getX(), s.mate.npc.getZ()); }
   if (s.conv) { converse(npc, s, now); }
   return;
  }
  if (s.conv) { endTalk(s, s.conv.mate, now); }
  if (s.c.tower) { watch(npc, s, now); } else if (!s.outside) { walk(npc, s, now); }
  if (s.c.beast || s.nextTalk > now && s.nextBark > now) { return; }
  var pls = players(npc, CFG.audience);
  if (pls.length === 0) { return; } // nobody around to hear it
  if (greet(npc, s, now, pls)) { return; }
  if (s.nextTalk <= now && s.pose !== 2 && !s.c.child && Math.random() < CFG.talkChance && startTalk(npc, s, now)) { return; }
  if (s.nextBark <= now && Math.random() < 0.05) { bark(npc, s, now); }
 }
 // ---- the watch on the towers, and the men of the camp who are called when there is war
 // Two on each tower look over the land day and night. Who is seen three looks in a row is told: the horn sounds, the camp answers it and its
 // general rides out. When the jarl goes to war (an army Skarnvik) they all go with him; a host that sits down in the land is a war of the jarl himself.
 var W = {next: 0, last: null, alert: null, phase: '', known: {}, ids: {}, since: 0};
 var Log = Java.type('noppes.npcs.LogWriter'), Puppet = Java.type('noppes.npcs.rework.smart.Puppet'), API = Java.type('noppes.npcs.api.NpcAPI');
 var CAMP = 'Wolfgard', HOST = 'Skarnvik';
 function log(t) { Log.info('VIKINGS war: ' + t); }
 function army(npc) { return String(npc.getMCEntity().getRwArmy()); }
 function run(npc, cmd) { try { var r = String(npc.executeCommand(cmd)).trim(); if (PLAN.log) { log('/' + cmd + ' -> ' + r.replace(/\s+/g, ' ')); } return r; } catch (x) { log('/' + cmd + ' failed: ' + x); return ''; } }
 function horn(npc, at, which) { npc.getWorld().playSoundAt(API.Instance().getIPos(at[0], at[1], at[2]), 'rwbattle:' + which, 7, 1); }
 function round(p) { return [Math.floor(p[0]), Math.floor(p[1]), Math.floor(p[2])].join(' '); }
 function bearing(dx, dz) { return ['north', 'north-east', 'east', 'south-east', 'south', 'south-west', 'west', 'north-west'][Math.round(Math.atan2(dx, -dz) / Math.PI * 4 + 8) % 8]; }

 // Their land: village, camp, both towers and the snow around them. Nobody who is not of theirs may set foot on it, whatever his faction is.
 var LAND = [-715, 120, -300, 440], CHASE = 60, FOE = 'vik_foe';
 function nameOf(e) { return String(e.getDisplay().getName()); }
 function inLand(x, z) { return x > LAND[0] && z > LAND[1] && x < LAND[2] && z < LAND[3]; }
 // Every village and every camp on the road looks after its own stretch; PLAN.lands: box, or whatever lies near the road and nearest to that camp.
 var LANDS = [{k: 's', tag: FOE, box: LAND, who: 'vikings/near=-500,250,260/not=tower,gate,road,caravan,donkey,kaldbek,sigurd,astrid,torsten,ylva'}].concat(PLAN.lands || []);
 LANDS.forEach(function (L) { L.trespass = 0; L.next = 0; });
 function landAt(x, z) {
  for (var i = 0; i < LANDS.length; i++) { var b = LANDS[i].box; if (b && x > b[0] && z > b[1] && x < b[2] && z < b[3]) { return LANDS[i]; } }
  var R = PLAN.road || [], best = null, bd = 1e12;
  if (!R.some(function (p) { return (p[0] - x) * (p[0] - x) + (p[1] - z) * (p[1] - z) < 900; })) { return null; }
  LANDS.forEach(function (L) { if (L.near) { var d = (L.near[0] - x) * (L.near[0] - x) + (L.near[2] - z) * (L.near[2] - z); if (d < bd) { bd = d; best = L; } } });
  return best;
 }
 function onLand(e) { return landAt(e.getX(), e.getZ()) !== null; }
 // Close to the village nobody gets by unseen, whether a guard looks his way or not: dogs, tracks, children. Under the open sky only, not down in a cave.
 function open(w, x, y, z) { for (var k = 0; k < 20; k += 2) { var b = w.getBlock(x, y + k, z); if (!b.isAir() && !/leaves/.test(String(b.getName()))) { return false; } } return true; }
 var HEART = [[-460, 215, 100], [-550, 265, 100]].concat((PLAN.lands || []).filter(function (L) { return L.heart; }).map(function (L) { return L.heart; }));
 function hearth(npc, now) {
  if (now < (W.nextHearth || 0)) { return; }
  W.nextHearth = now + 100;
  var w = npc.getWorld();
  HEART.forEach(function (h) { for (var t = 1; t < 3; t++) { for (var l = w.getNearbyEntities(h[0], 70, h[1], h[2], t), i = 0; i < l.length; i++) { var e = l[i]; if (t === 2 && e.getFaction().getId() === faction()) { if (!LANDS.some(function (L) { return e.hasTag(L.tag) && (e.removeTag(L.tag), true); })) { continue; } if (e.getAttackTarget() !== null) { e.setAttackTarget(null); } continue; } if (enemy(npc, e) && onLand(e) && open(w, Math.floor(e.getX()), Math.floor(e.getY()) + 2, Math.floor(e.getZ()))) { mark(e, now); } } } });
 }
 function enemy(npc, e) {
  if (!e.isAlive()) { return false; }
  if (e.getType() === 1) { return seen(e) && npc.getFaction().playerStatus(e) < 0; }
  if (e.getFaction().getId() === faction()) { return false; }
  return onLand(e) || army(e) !== '' || Puppet.smart(e.getMCEntity()) || npc.getFaction().hostileToNpc(e);
 }
 // How far off they make somebody out: less at night and in the rain, less when he creeps, more when he carries a light in the dark.
 function sight(e, dark) {
  var r = dark ? 60 : 110;
  if (e.getType() !== 1) { return r; }
  if (e.getPotionEffect(14) >= 0) { return 10; }
  var hand = e.getMainhandItem(), off = e.getOffhandItem(), light = /torch|lantern|glowstone/;
  if (dark && (light.test(String(hand && hand.getName())) || light.test(String(off && off.getName())))) { r = 95; }
  return e.isSneaking() ? r * 0.55 : r;
 }
 // Whoever is seen on the land is marked; all who can be spared hunt the marked ones (/rwlive defend) until the land is clean, and a little beyond its border.
 function mark(e, now) { if (e.getAge() > 100 && onLand(e) && !(e.getType() === 2 && castOf(nameOf(e), e.getWorld()))) { var L = landAt(e.getX(), e.getZ()); if (!e.hasTag(L.tag)) { e.addTag(L.tag); } L.trespass = now; if (L.k === 's') { W.trespass = now; } } }
 function patrol(npc, s, now) { // everybody who bears arms has eyes too, not only the towers
  if (now < (s.nextLook || 0)) { return; }
  s.nextLook = now + 40;
  for (var t = 1; t < 3; t++) { for (var l = near(npc, 40, t), i = 0; i < l.length; i++) { if (enemy(npc, l[i]) && onLand(l[i]) && npc.canSeeEntity(l[i])) { mark(l[i], now); } } }
 }
 function defend(npc, now) {
  LANDS.forEach(function (L) {
   if (!L.trespass || now - L.trespass > 100 || now < L.next || L.k === 's' && W.phase === 'war') { return; }
   L.next = now + 60;
   var b = L.box || [-1110, -110, -480, 310], r = run(npc, 'rwlive defend ' + L.who + ' tag:' + L.tag + '/in=' + [b[0] - CHASE, b[1] - CHASE, b[2] + CHASE, b[3] + CHASE].join(','));
   if (/hunt/.test(r)) { log('strangers on the land ' + L.k + ': ' + r); horn(npc, L.k === 's' ? PLAN.gate : L.heart ? [L.heart[0], 75, L.heart[1]] : L.near, 'horn_charge'); }
  });
 }
 // The land grows: when Torsten's thralls have finished a camp or a house, the people for it come. Each building brings them once.
 function grow(npc, now) {
  if (!PLAN.growth || now < (W.nextGrow || 0)) { return; }
  W.nextGrow = now + 600;
  var w = npc.getWorld(), d = w.getStoreddata(), said = null;
  PLAN.growth.forEach(function (g) {
   if (d.has('vik ' + g.work)) { return; }
   if (said === null) { said = run(npc, 'rwvillage vikings report'); }
   if (said.indexOf('"' + g.work + '" finished') < 0) { return; }
   d.put('vik ' + g.work, 1);
   g.men.forEach(function (m) {
    var n = w.spawnClone(m[2] + 0.5, m[3], m[4] + 0.5, 14, m[0]);
    if (n == null) { log('no clone ' + m[0]); return; }
    n.getDisplay().setName(m[1]); n.setFaction(faction()); n.setHome(m[2], m[3], m[4]);
    n.getAi().setWanderingRange(m[5]); n.getAi().setMovingType(1); n.updateClient();
   });
   log(g.work + ' is finished, ' + g.men.length + ' move in');
  });
 }
 function look(npc, s, now) {
  if (now < (s.nextLook || 0)) { return; }
  s.nextLook = now + 20; s.looks = (s.looks || 0) + 1;
  var dark = phase(npc.getWorld()) === 'night' || phase(npc.getWorld()) === 'rain', all = [], found = [], spot = {}, i, l, id;
  for (l = near(npc, 112, 1), i = 0; i < l.length; i++) { all.push(l[i]); }
  if (s.looks % 2 === 0) { for (l = near(npc, 112, 2), i = 0; i < l.length; i++) { all.push(l[i]); } }
  for (i = 0; i < all.length; i++) {
   var e = all[i], r = sight(e, dark);
   if (!enemy(npc, e) || dist2(npc, e.getX(), e.getZ()) > r * r || !npc.canSeeEntity(e)) { continue; }
   id = String(e.getUUID());
   var k = W.known[id];
   // Whoever has been standing there since the last alarm is no news, as long as he is a soldier and stays where he is.
   if (k && e.getType() !== 1 && !onLand(e) && !W.alert && now < k[2] && Math.abs(k[0] - e.getX()) + Math.abs(k[1] - e.getZ()) < 20) { continue; }
   mark(e, now);
   if (npc.getAttackTarget() == null && dist2(npc, e.getX(), e.getZ()) < 2700) { npc.setAttackTarget(e); }
   spot[id] = ((s.spot || {})[id] || 0) + 1;
   found.push(e);
  }
  if (s.looks % 2 === 1) { for (id in s.spot || {}) { if (!spot[id] && s.soldiers && s.soldiers[id]) { spot[id] = s.spot[id]; } } }
  else { s.soldiers = {}; found.forEach(function (e) { if (e.getType() !== 1) { s.soldiers[String(e.getUUID())] = 1; } }); }
  s.spot = spot;
  if (!found.length) { s.sees = null; return; }
  var f = found[0], sure = found.filter(function (e) { return spot[String(e.getUUID())] >= (e.getType() === 1 ? 3 : 2); });
  s.sees = {x: f.getX(), z: f.getZ(), t: now};
  if (s.c.town) { if (sure.length && now > (s.told || 0)) { s.told = now + 1200; npc.say(pick(TEXT.trade.watch).replace(/\{way\}/g, bearing(f.getX() - npc.getX(), f.getZ() - npc.getZ()))); horn(npc, [npc.getX(), npc.getY(), npc.getZ()], 'horn_long'); log(s.name + ' sees strangers at ' + round([f.getX(), f.getY(), f.getZ()])); } return; }
  if (!sure.length) { if (!W.alert && (s.nextBark || 0) < now + 200) { s.nextBark = now + 300; bubble(npc, pick(TEXT.watch.doubt)); } return; }
  tell(npc, s, sure, now);
 }
 function tell(npc, s, who, now) {
  var p = null, i;
  for (i = 0; i < who.length; i++) { W.known[String(who[i].getUUID())] = [who[i].getX(), who[i].getZ(), now + 12000]; if (who[i].getType() === 1) { p = who[i]; } }
  var e = p || who[0], n = who.length;
  var o = W.last;
  W.last = {x: e.getX(), y: e.getY(), z: e.getZ(), t: now, n: n, player: !!p, name: p ? String(p.getName()) : 'soldiers', still: o && now - o.t < 200 && Math.abs(o.x - e.getX()) + Math.abs(o.z - e.getZ()) < 30 ? o.still : now};
  if (W.alert) { W.alert.n = Math.max(W.alert.n, n); return; }
  W.alert = {t: now, n: n, by: s.name, answered: false};
  var way = bearing(e.getX() - npc.getX(), e.getZ() - npc.getZ()), far = Math.round(Math.sqrt(dist2(npc, e.getX(), e.getZ())) / 10) * 10;
  npc.say(pick(p ? TEXT.watch.one : n >= 6 ? TEXT.watch.host : TEXT.watch.few).replace(/\{way\}/g, way).replace(/\{n\}/g, n).replace(/\{p\}/g, W.last.name).replace(/\{far\}/g, far));
  horn(npc, [npc.getX(), npc.getY(), npc.getZ()], 'horn_long');
  log(s.name + ' sees ' + (p ? W.last.name : n + ' soldiers') + ' at ' + round([W.last.x, W.last.y, W.last.z]) + ', ' + far + ' blocks ' + way);
 }
 function watch(npc, s, now) {
  var t = PLAN.towers[s.c.tower], y = t.s[0][1];
  if (Math.abs(npc.getY() - y) > 2 || dist2(npc, t.at[0] + 0.5, t.at[1] + 0.5) > 36) { // he fell off or was drawn away: up the ladder again
   if (!s.down) { s.down = now; }
   if (now - s.down > 200 && (players(npc, 24).length === 0 || now - s.down > 1200)) { var h = t.s[s.c.spot * 2]; npc.setPosition(h[0] + 0.5, h[1], h[2] + 0.5); s.down = 0; }
   return;
  }
  s.down = 0;
  if (s.sees && now - s.sees.t < 60) { npc.clearNavigation(); face(npc, s.sees.x, s.sees.z); s.until = now + 60; return; }
  var at = t.s[s.c.spot * 2 + (s.side || 0)];
  if (now >= s.until) { s.side = s.side ? 0 : 1; s.until = now + 200 + rnd(300); s.leg = now; return; }
  if (dist2(npc, at[0] + 0.5, at[2] + 0.5) > 0.6 && now - (s.leg || 0) < 160) { if (!npc.isNavigating()) { npc.navigateTo(at[0] + 0.5, at[1], at[2] + 0.5, 0.7); } return; }
  if (now >= (s.turn || 0)) { s.turn = now + 50 + rnd(80); npc.setRotation(at[3] + rnd(90) - 45); }
 }

 function men(now, zone) { var l = []; for (var i in S) { var s = S[i]; if (s.fighter && !s.c.tower && !/^Live\d/.test(army(s.npc)) && (zone ? s.c.zone === zone : !s.c.zone) && now - s.now < 200 && s.npc.isAlive()) { l.push(s); } } return l; }
 function chief(npc, name) {
  var w = npc.getWorld(), e = W.ids[name] ? w.getEntity(W.ids[name]) : null;
  if (e != null && e.isAlive()) { return e; }
  var c = PLAN.chiefs[name], l = w.getNearbyEntities(c.at[0], c.at[1], c.at[2], 160, 2);
  for (var i = 0; i < l.length; i++) { if (l[i].isAlive() && String(l[i].getDisplay().getName()) === c.name && l[i].getFaction().getId() === faction()) { W.ids[name] = String(l[i].getUUID()); return l[i]; } }
  return null;
 }
 // The gate of the camp opens for no NPC by itself, and one that is shut stops them all: as long as they live there it stands open and is guarded.
 function gate(npc, now) {
  if (now < (W.gateAt || 0)) { return; }
  W.gateAt = now + 200;
  var g = PLAN.gate, l = npc.getWorld().getNearbyEntities(g[0], g[1], g[2], 4, -1);
  for (var i = 0; i < l.length; i++) { var m = l[i].getMCEntity(); if (/EntityGate$/.test(m.getClass().getName())) { if (m.isClosed()) { m.activateGate(); log('the gate is opened'); } return; } }
 }
 function enlist(npc, l, name) { run(npc, 'rwarmy create ' + name + ' faction:' + faction()); l.forEach(function (s) { if (army(s.npc) !== name) { run(npc, 'rwarmy assign ' + name + ' ' + s.id); } }); }
 function dismiss(npc, l, name) { l.forEach(function (s) { if (army(s.npc) === name) { run(npc, 'rwarmy unassign ' + s.id); } }); run(npc, 'rwarmy remove ' + name); }
 function march(npc, p, stance) {
  W.goal = p;
  run(npc, 'rwarmy move ' + CAMP + ' ' + round(p) + ' freeforall 1 ' + stance);
  var h = chief(npc, 'war');
  if (h) { run(npc, 'effect ' + h.getUUID() + ' minecraft:night_vision 120 0 true'); run(npc, 'smart ' + PLAN.chiefs.war.team + ' go ' + round(p)); }
 }
 function shout(npc, which) { var h = chief(npc, 'war'); if (h) { h.say(pick(TEXT.watch[which])); } }
 function step2(npc, phase, now) { W.phase = phase; W.since = now; log('camp: ' + phase); }

 function direct(npc, now) {
  if (!PLAN.chiefs) { return; }
  var camp = men(now, 'camp'); if (camp.length) { gate(npc, now); }
  var home = men(now, ''), a = W.alert, l = W.last, i;
  var called = home.some(function (s) { return army(s.npc) === HOST; }), h, j;
  var busy = camp.some(function (s) { return s.npc.getAttackTarget() != null; });
  if (busy) { W.fought = now; }
  if (a && now - l.t > 1200 && !busy && !W.great) { W.alert = a = null; log('nobody is seen any more'); }
  // the server was stopped in the middle of a war: whoever is still under arms goes on or goes home
  if (called && !W.great) { W.great = now; }
  // a war that nobody has followed is none, and must not keep the others from defending the land
  if (W.great && !called && W.phase !== 'war' && now - W.great > 200) { run(npc, 'smart ' + PLAN.chiefs.jarl.team + ' general off'); run(npc, 'smart ' + PLAN.chiefs.jarl.team + ' serve'); W.great = 0; log('the war of the jarl is off, nobody follows'); }
  if (!W.phase && !a && !called && camp.some(function (s) { return army(s.npc) === CAMP; })) { enlist(npc, camp, CAMP); march(npc, PLAN.camp, 'engage'); step2(npc, 'home', now); return; }
  // the jarl calls: everybody of the camp goes with him, whatever else there is
  if (called && W.phase !== 'war' && camp.length) {
   if (W.phase) { dismiss(npc, camp, CAMP); }
   horn(npc, PLAN.gate, 'horn_charge'); shout(npc, 'called');
   camp.forEach(function (s) { run(npc, 'rwarmy assign ' + HOST + ' ' + s.id); });
   step2(npc, 'war', now); W.follow = 0;
  }
  if (W.phase === 'war') {
   if (W.great && (now - W.great > 14400 || now - W.great > 4800 && (!l || now - l.t > 1200) && now - (W.fought || 0) > 900 && !home.some(function (s) { return s.npc.getAttackTarget() != null; }))) {
    run(npc, 'smart ' + PLAN.chiefs.jarl.team + ' general off'); run(npc, 'smart ' + PLAN.chiefs.jarl.team + ' serve');
    dismiss(npc, home.concat(camp), HOST); W.great = 0; called = false; log('the jarl goes home');
   }
   if (!called) { // the war is over: home in good order
    enlist(npc, camp, CAMP); march(npc, PLAN.camp, 'engage'); shout(npc, 'home'); step2(npc, 'home', now); W.alert = null;
   } else if (now >= W.follow) {
    W.follow = now + 200; h = chief(npc, 'war'); j = chief(npc, 'jarl');
    if (h && j && h.getAttackTarget() == null && dist2(h, j.getX(), j.getZ()) > 64) { run(npc, 'effect ' + h.getUUID() + ' minecraft:night_vision 120 0 true'); run(npc, 'smart ' + PLAN.chiefs.war.team + ' go ' + round([j.getX() + 2, j.getY(), j.getZ() + 2])); }
   }
   return;
  }
  if (a && !W.great && home.length && l.n >= 6 && !inLand(l.x, l.z) && now - l.t < 100 && now - l.still > 800) { // a host that has sat down in the land
   j = chief(npc, 'jarl');
   if (j && home.length > 5) {
    var go = home.filter(function (s) { return s.c.post !== 'gate' && s.c.post !== 'southgate' && s.npc.getAttackTarget() == null; });
    W.great = now; enlist(npc, go, HOST);
    run(npc, 'effect ' + j.getUUID() + ' minecraft:night_vision 1000 0 true');
    run(npc, 'smart ' + PLAN.chiefs.jarl.team + ' general army ' + HOST); run(npc, 'smart ' + PLAN.chiefs.jarl.team + ' raid ' + round([l.x, l.y, l.z]));
    log('the jarl goes to war with ' + go.length + ' and the camp');
    return;
   }
  }
  if (!camp.length) { return; }
  if (a && (!W.phase || W.phase === 'home') && now - a.t > 60 && now - l.t < 600) { // the camp has heard the horn
   horn(npc, PLAN.gate, 'horn_charge'); shout(npc, 'out');
   if (!W.phase) { enlist(npc, camp, CAMP); }
   march(npc, [l.x, l.y, l.z], 'engage'); step2(npc, 'out', now); W.follow = now + 200;
   return;
  }
  if (W.phase === 'out') {
   if (now >= W.follow) {
    W.follow = now + 200;
    if (now - l.t < 200 && Math.abs(W.goal[0] - l.x) + Math.abs(W.goal[2] - l.z) > 12) { march(npc, [l.x, l.y, l.z], 'engage'); }
   }
   if (!a && now - (W.fought || 0) > 300 || now - W.since > 12000) { W.alert = null; march(npc, PLAN.camp, 'engage'); shout(npc, 'home'); step2(npc, 'home', now); }
   return;
  }
  if (W.phase === 'home') {
   var far = camp.filter(function (s) { return dist2(s.npc, PLAN.camp[0], PLAN.camp[2]) > 400; }).length;
   if (far === 0 || now - W.since > 4800) {
    dismiss(npc, camp, CAMP); h = chief(npc, 'war');
    if (h) { run(npc, 'smart ' + PLAN.chiefs.war.team + ' serve'); }
    W.phase = ''; log('camp: everybody is home, ' + camp.length + ' men');
   }
  }
 }


 // ---- the dead: nobody is forgotten. Whoever falls is written down, buried by day in the graveyard before the south gate, and mourned for a day.
 var F = null;
 function dead(npc) {
  if (!W.dead) { var v = npc.getWorld().getStoreddata().get('vik dead'); W.dead = v ? JSON.parse(String(v)) : (PLAN.fallen || []).map(function (f) { return {n: f[0], t: f[1], at: 0, grave: -1}; }); }
  return W.dead;
 }
 function keep(npc) { npc.getWorld().getStoreddata().put('vik dead', JSON.stringify(W.dead)); }
 function funerals(npc, now) {
  if (!PLAN.yard) { return; }
  var i, towns = {s: PLAN.yard}, tw; for (i in PLAN.yards || {}) { towns[i] = PLAN.yards[i]; }
  var l = dead(npc), s;
  for (i in S) {
   s = S[i];
   if (s.c && !s.fell && s.npc.getHealth() <= 0) { s.fell = true; if (s.c.lead) { robbed(npc, s); } l.push({n: s.name, t: s.c.title, at: now, grave: -1, town: s.c.town || 's'}); keep(npc); W.wept = now; log(s.name + ' has fallen'); }
  }
  if (F) { rite(npc, now); return; }
  if (now < (W.nextRite || 0)) { return; }
  W.nextRite = now + 200;
  tw = l.filter(function (d) { return d.grave < 0 && towns[d.town || 's']; })[0]; tw = W.turn = tw ? (tw.town || 's') : 's';
  if (tw === 's' && W.waits && l.some(function (d) { return d.grave < 0 && d.town === 'k'; })) { tw = 'k'; }
  var open = l.filter(function (d) { return d.grave < 0 && (d.town || 's') === tw; }).slice(0, 5), t = dayTime(npc.getWorld()), a = towns[tw].at, q = [], id;
  if (!open.length || t < 1000 || t > 9500 || trouble(now, tw) || now - (W.wept || 0) < 1200) { return; }
  if (tw === 's' && !npc.getWorld().getStoreddata().has('vik yard')) {
   if (run(npc, 'rwvillage vikings report').indexOf('"' + PLAN.yard.work + '" finished') < 0) { W.nextRite = now + 600; W.waits = true; return; }
   W.waits = false;
   npc.getWorld().getStoreddata().put('vik yard', 1);
  }
  for (i in S) { s = S[i]; if (s.c && (s.c.town || 's') === tw && !s.c.caravan && !s.c.tower && !s.c.child && !/gate/.test(s.c.post || '') && now - s.now < 200 && s.npc.isAlive() && army(s.npc) === '' && dist2(s.npc, a[0], a[2]) < 90000) { q.push([/Groa|Egil/.test(s.name) ? -1e9 : dist2(s.npc, a[0], a[2]) + (s.fighter ? 4000 : 0), s]); } }
  q.sort(function (x, y) { return x[0] - y[0]; }); q = q.slice(0, 14).map(function (x) { return x[1]; });
  if (q.length < 4) { return; }
  q.forEach(function (s) { if (s.conv) { endTalk(s, s.conv.mate, now); } pose(s.npc, s, 0); });
  var kept = npc.getWorld().getStoreddata(); // a burial cut short by a reload or a restart still holds its people
  if (kept.has('vik rite')) { run(npc, 'rwlive recall ' + kept.get('vik rite')); kept.remove('vik rite'); }
  id = /#(\d+)/.exec(run(npc, 'rwlive gather ' + q.map(function (s) { return s.name.replace(/ /g, '_'); }).join('+') + ' ' + a.join(' ') + ' 1'));
  if (!id) { W.nextRite = now + 1200; return; }
  kept.put('vik rite', id[1]);
  F = {town: tw, yard: towns[tw], id: id[1], who: q.map(function (s) { return s.id; }), t: now, open: open, lines: null, next: 0, k: 0};
  horn(npc, tw === 's' ? [-484, 72, 205] : a, 'horn_long');
  bubble(q[0].npc, pick(TEXT.funeral.call));
  log('a funeral for ' + open.map(function (d) { return d.n; }).join(', ') + ' with ' + q.length + ' mourners');
 }
 function trouble(now, tw) { tw = tw || 's'; return tw === 's' && (!!W.phase || !!W.great) || LANDS.some(function (L) { return L.k === tw && L.trespass && now - L.trespass < 400; }); }
 function part(npc, now, wait) { run(npc, 'rwlive recall ' + F.id); npc.getWorld().getStoreddata().remove('vik rite'); F = null; W.nextRite = now + wait; }
 function rite(npc, now) {
  var a = F.yard.at, X = TEXT.funeral, l = F.who.map(function (i) { return S[i]; }).filter(function (s) { return s && s.npc.isAlive() && now - s.now < 200; }), here;
  if (trouble(now, F.town) || l.length < 2) { log('the funeral is broken off'); part(npc, now, 1200); return; }
  here = l.filter(function (s) { return dist2(s.npc, a[0], a[2]) < 150; });
  if (!F.lines) {
   if (here.length < l.length * 0.8 && now - F.t < 2400) { return; }
   if (here.length < 3) { log('too few came to the graveyard'); part(npc, now, 6000); return; }
   F.who = here.map(function (s) { return s.id; });
   F.lines = [['w', ''], ['p', pick(X.open)]];
   F.open.forEach(function (d) { F.lines.push(['g', d], ['s', pick(/Child|wife|Weaver|Smith|Farmer|Horse|Ship|Elder|Mead|Trader|Fish|Tanner|Wood/.test(d.t) ? X.folk : X.warrior), d], ['m', pick(X.weep), d]); });
   F.lines.push(['p', pick(X.close)], ['a', ''], ['w', '']);
   log('the rite begins, ' + here.length + ' are there');
  }
  var g = F.at || [a[0], a[1], a[2]], priest = here.filter(function (s) { return s.first === 'Groa'; })[0] || here[0], skald = here.filter(function (s) { return s.first === 'Egil'; })[0] || here[here.length - 1];
  here.forEach(function (s, i) { // they stand on the path in a half circle and look at the grave
   var u = a[0] + 0.5 + (i % 3 - 1) * 1.2, v = g[2] + 0.5 + (i < 3 ? 0 : Math.ceil((i - 2) / 3) * (i % 2 ? 1.3 : -1.3));
   if (dist2(s.npc, u, v) > 2.5) { s.npc.navigateTo(u, s.npc.getY(), v, 0.8); } else { s.npc.clearNavigation(); face(s.npc, g[0] + 0.5, g[2] + 0.5); }
  });
  if (now < F.next) { return; }
  if (F.k >= F.lines.length) { W.mourned = F.open.map(function (d) { return d.n; }); log('the dead are buried: ' + W.mourned.join(', ')); part(npc, now, 2400); return; }
  var o = F.lines[F.k++], other = here.filter(function (s) { return s !== priest && s !== skald; });
  F.next = now + 90;
  if (o[0] === 'g') { grave(npc, o[1], now); F.next = now + 50; }
  else if (o[0] === 'p') { bubble(priest.npc, F.town === 's' ? o[1] : o[1].replace(/Skarnvik/g, 'Kaldbek')); }
  else if (o[0] === 's') { bubble(skald.npc, fill(o[1], '', o[2].n, '')); }
  else if (o[0] === 'm') { if (other.length) { bubble(pick(other).npc, fill(o[1], '', o[2].n.split(' ')[0], '')); } }
  else if (o[0] === 'a') { horn(npc, a, 'horn_long'); here.forEach(function (s, i) { if (i % 2 === 0) { bubble(s.npc, F.town === 's' ? pick(X.all) : pick(X.all).replace(/Skarnvik/g, 'Kaldbek')); } }); }
 }
 // A mound, a stone at its head and the name on it.
 function grave(npc, d, now) {
  var l = dead(npc), used = {}, P = F.yard.plots, i, p, n = d.n.split(' '), txt = function (s) { return '"{\\"text\\":\\"' + s + '\\"}"'; };
  l.forEach(function (x) { if (x.grave >= 0 && (x.town || 's') === F.town) { used[x.grave] = 1; } });
  for (i = 0; i < P.length && used[i]; i++) { }
  if (i >= P.length) { i = P.length - 1; }
  p = P[i]; F.at = [p[0], p[1], p[2] - 1];
  run(npc, 'setblock ' + [p[0], p[3] - 1, p[2] - 1].join(' ') + ' dirt 1'); run(npc, 'setblock ' + [p[0], p[4] - 1, p[2] - 2].join(' ') + ' dirt 1');
  run(npc, 'setblock ' + [p[0], p[1], p[2]].join(' ') + ' stone 5'); run(npc, 'setblock ' + [p[0], p[1] + 1, p[2]].join(' ') + ' stone 6'); run(npc, 'setblock ' + [p[0], p[1] + 2, p[2]].join(' ') + ' stone_slab 3');
  run(npc, 'setblock ' + [p[0], p[1] + 1, p[2] - 1].join(' ') + ' wall_sign 2 replace {Text1:' + txt(n[0]) + ',Text2:' + txt(n.slice(1).join(' ')) + ',Text3:' + txt(d.t) + ',Text4:' + txt('rests here') + '}');
  run(npc, 'setblock ' + [p[0], p[4], p[2] - 2].join(' ') + ' red_flower ' + pick([0, 3, 8]));
  npc.getWorld().playSoundAt(API.Instance().getIPos(p[0], p[1], p[2]), 'minecraft:block.gravel.place', 1.5, 0.7);
  l.forEach(function (x) { if (x.n === d.n && x.grave < 0) { x.grave = i; x.laid = now; } }); keep(npc);
 }
 // ---- the living: a day after somebody has fallen, kin of his come from the north and take over his house and his work, under their own names.
 var KIN = {
  m: 'Alrik Snowfoot,Brand Ashbeard,Dagfinn Long-Oar,Einar Quietstep,Fridleif Barley,Geir Thornfinger,Halli Whitebrow,Isleif Drybones,Jorund Hearthborn,Kalf Driftwood,Ljot Crowsfoot,Mord Emptyhorn,Njal Redcheek,Odd Threefinger,Ragnfrid Oakback,Skapti Fairhand,Steinn Moss-Shoulder,Thrain Icebeard,Ubbe Barrelchest,Vagn Lowlander,Vermund Saltlip,Yngvar Greyhound,Asmund Kettlehelm,Bork Flatnose,Erlend Farwalker,Grettir Half-Asleep,Hogni Blackthumb,Kari Hailstone,Ospak Lefthand,Sigvat Sootface'.split(','),
  w: 'Asa Winterborn,Bera Honeybraid,Dalla Snowlight,Embla Softstep,Finna Goosefeather,Gyda Firekeeper,Helga Longbraid,Idunn Applecheek,Jorunn Sharptongue,Katla Bluehands,Liv Morningsong,Marta Woolcap,Nanna Birchbark,Oddny Threadgold,Rannveig Clearwater,Signy Lastword,Thora Milkpail,Unn Deepwell,Vigdis Coldnose,Ylfa Nightowl'.split(',')};
 function heirs(w) { if (!W.heirs) { var v = w.getStoreddata().get('vik heirs'); W.heirs = v ? JSON.parse(String(v)) : {}; } return W.heirs; }
 function castOf(name, w) {
  if (PLAN.cast[name]) { return PLAN.cast[name]; }
  var h = heirs(w)[name], c = h && PLAN.cast[h.of];
  if (!c) { return c; }
  if (!h.c) { var o = {}; for (var k in c) { o[k] = c[k]; } o.skin = h.skin; Object.defineProperty(h, 'c', {value: o, enumerable: false}); }
  return h.c;
 }
 function renew(npc, now) {
  if (!PLAN.clones || now < (W.nextKin || 0)) { return; }
  W.nextKin = now + 300;
  var w = npc.getWorld(), l = dead(npc), H = heirs(w), n = 0;
  if (trouble(now) || F) { return; }
  l.forEach(function (d) {
   if (d.heir || n >= 3 || d.at && now - d.at < 24000) { return; }
   var of = H[d.n] ? H[d.n].of : d.n, c = PLAN.cast[of], clone = PLAN.clones[of];
   d.heir = 1;
   if (!c || !clone) { return; }
   var she = /woman|maiden/i.test(clone), used = {}, skins = {};
   l.forEach(function (x) { used[x.n] = 1; });
   var names = KIN[she ? 'w' : 'm'].filter(function (x) { return !used[x] && !H[x] && !PLAN.cast[x]; });
   if (!names.length) { var K = KIN[she ? 'w' : 'm'], g = 0, nn; do { nn = pick(K).split(' ')[0] + ' ' + pick(K).split(' ')[1]; } while ((used[nn] || H[nn]) && g++ < 40); names = [nn]; }
   for (var i in PLAN.cast) { if (PLAN.clones[i] === clone) { skins[PLAN.cast[i].skin] = 1; } }
   var other = Object.keys(skins).filter(function (x) { return x !== c.skin; }), name = pick(names);
   var at = c.zone === 'camp' ? PLAN.camp : c.tower ? PLAN.towers[c.tower].s[(c.spot || 0) * 2] : PLAN.spots && PLAN.spots[of] || [-484, 70, 205];
   var x = at[0] + (c.tower ? 0 : rnd(5) - 2), z = at[2] + (c.tower ? 0 : rnd(5) - 2);
   H[name] = {of: of, skin: other.length ? pick(other) : c.skin};
   w.getStoreddata().put('vik heirs', JSON.stringify(H));
   var k = w.spawnClone(x + 0.5, at[1], z + 0.5, 14, clone);
   if (k === null) { delete H[name]; log('no clone ' + clone); return; }
   k.getDisplay().setName(name); k.setFaction(faction()); k.removeTag(FOE); k.setHome(x, at[1], z); k.updateClient();
   n++; if (c.beast) { return; }
   bubble(k, fill(pick(TEXT.funeral.kin), '', d.n.split(' ')[0], ''));
   log(name + ' comes for ' + d.n);
  });
  if (n) { keep(npc); }
 }
 // ---- the caravans: what one village has too much of goes down the road to the other, out of real chests and into real chests, and never empty back.
 function car(k, w) {
  W.car = W.car || {};
  if (!W.car[k]) { var v = w.getStoreddata().get('vik car ' + k); W.car[k] = v ? JSON.parse(String(v)) : {phase: 'rest', t: 0, load: []}; }
  return W.car[k];
 }
 function walking(k) { var c = W.car && W.car[k]; return !!c && (c.phase === 'out' || c.phase === 'back'); }
 function travel(npc, s) {
  var T = PLAN.trade[s.c.caravan], c = car(s.c.caravan, npc.getWorld()), at = c.phase === 'out' || c.phase === 'sell' ? T.far : T.home, P = PLAN.places[at], q = P.s[(s.c.spot || 0) % P.s.length];
  if (dist2(npc, q[0] + 0.5, q[2] + 0.5) > 30) { go(npc, s, at, q, 60); } else { s.until = s.now + 60 + rnd(60); if (rnd(3) === 0 && !s.pose) { npc.setRotation(rnd(360)); } }
 }
 function slots(w, list, f) { for (var i = 0; i < list.length; i++) { var b = w.getBlock(list[i][0], list[i][1], list[i][2]), c = b.isContainer() ? b.getContainer() : null; if (!c) { continue; } for (var k = 0; k < c.getSize(); k++) { if (f(c, k, c.getSlot(k))) { return; } } } }
 function nameId(it) { return String(it.getName()); }
 function take(w, T) { // of each kind only what is left above the reserve
  var load = [], has = {};
  slots(w, T.chests, function (c, k, it) { if (it && !it.isEmpty()) { has[nameId(it)] = (has[nameId(it)] || 0) + it.getStackSize(); } });
  T.sell.forEach(function (g) {
   var want = Math.min(g[2], (has[g[0]] || 0) - g[1]);
   if (want < 4) { return; }
   slots(w, T.chests, function (c, k, it) {
    if (!it || it.isEmpty() || nameId(it) !== g[0]) { return want <= 0; }
    var n = Math.min(want, it.getStackSize()), d = it.getItemDamage();
    want -= n; load.push([g[0], d, n]);
    if (n === it.getStackSize()) { c.setSlot(k, null); } else { it.setStackSize(it.getStackSize() - n); c.setSlot(k, it); }
    return want <= 0;
   });
  });
  return load;
 }
 function store(w, chests, load) { // what finds no room stays on the donkeys
  return load.filter(function (g) {
   var left = g[2];
   slots(w, chests, function (c, k, it) {
    if (it && !it.isEmpty()) { if (nameId(it) === g[0] && it.getItemDamage() === g[1] && it.getStackSize() < 64 && it.getMaxStackSize() > 1) { var n = Math.min(left, it.getMaxStackSize() - it.getStackSize()); it.setStackSize(it.getStackSize() + n); c.setSlot(k, it); left -= n; } }
    return left <= 0;
   });
   if (left > 0) { slots(w, chests, function (c, k, it) { if (it && !it.isEmpty()) { return false; } var o = w.createItem(g[0], g[1], 1), n = Math.min(left, o.getMaxStackSize()); o.setStackSize(n); c.setSlot(k, o); left -= n; return left <= 0; }); }
   g[2] = left; return left > 0;
  });
 }
 function wares(load) { var h = {}; load.forEach(function (g) { var n = g[0].split(':')[1].replace(/_/g, ' '); h[n] = (h[n] || 0) + g[2]; }); return Object.keys(h).map(function (n) { return h[n] + ' ' + n; }).join(', ') || 'nothing'; }
 function robbed(npc, s) { // the trader is dead: his goods lie in the snow
  var c = car(s.c.caravan, s.npc.getWorld()), w = s.npc.getWorld(), n = 0;
  c.load.forEach(function (g) { for (var left = g[2]; left > 0 && n < 24; n++) { var o = w.createItem(g[0], g[1], 1), k = Math.min(left, o.getMaxStackSize()); o.setStackSize(k); left -= k; s.npc.dropItem(o); } });
  if (c.load.length) { log('the caravan ' + s.c.caravan + ' is robbed of ' + wares(c.load)); }
  c.load = []; c.phase = 'back'; c.t = Number(w.getTotalTime()); w.getStoreddata().put('vik car ' + s.c.caravan, JSON.stringify(c));
 }
 function trades(npc, now) {
  if (!PLAN.trade || now < (W.nextTrade || 0)) { return; }
  W.nextTrade = now + 40;
  var w = npc.getWorld(), t = dayTime(w), key;
  for (key in PLAN.trade) {
   var T = PLAN.trade[key], c = car(key, w), l = [], i, lead = null, far = PLAN.places[T.far].s[0], home = PLAN.places[T.home].s[0], X = TEXT.trade;
   for (i in S) { var s = S[i]; if (s.c && s.c.caravan === key && now - s.now < 200 && s.npc.isAlive()) { l.push(s); if (s.c.lead) { lead = s; } } }
   if (!lead) { continue; }
   var there = function (p) { return l.filter(function (s) { return dist2(s.npc, p[0], p[2]) < 200; }).length; }, on = function (phase) { c.phase = phase; c.t = now; w.getStoreddata().put('vik car ' + key, JSON.stringify(c)); l.forEach(function (s) { if (s.conv) { endTalk(s, s.conv.mate, now); } s.route = null; s.until = now + 20 * (s.c.spot || 0); }); };
   if (c.phase === 'rest') {
    if (t < T.leave || t > T.leave + 3000 || l.length < 3 || there(home) < l.length * 0.6 || now - c.t < 2400 || LANDS.some(function (L) { return L.trespass && now - L.trespass < 1200; })) { continue; }
    c.load = take(w, T); c.began = now; on('out'); bubble(lead.npc, pick(X.go)); log('the caravan ' + key + ' leaves with ' + wares(c.load));
   } else if (c.phase === 'out') {
    if (dist2(lead.npc, far[0], far[2]) > 200 || there(far) < l.length * 0.7 && now - c.t < 12000) { continue; }
    var brought = wares(c.load); c.load = store(w, PLAN.trade[key === 'k' ? 's' : 'k'].chests, c.load); on('sell'); c.said = 0; bubble(lead.npc, pick(X.arrive));
    log('the caravan ' + key + ' is there after ' + Math.round((now - (c.began || now)) / 20) + ' s and brings ' + brought);
   } else if (c.phase === 'sell') {
    if (now - c.t > 100 * ((c.said || 0) + 1) && (c.said || 0) < 4) { c.said = (c.said || 0) + 1; var o = Java.from(near(lead.npc, 10, 2)).map(function (e) { return S[String(e.getUUID())]; }).filter(function (s) { return s && s.c && !s.c.beast && s.c.caravan !== key; })[0]; if (c.said % 2 === 0) { bubble(lead.npc, pick(X.sell)); } else if (o) { face(o.npc, lead.npc.getX(), lead.npc.getZ()); bubble(o.npc, pick(X.buy)); } }
    if (now - c.t < 700) { continue; }
    c.load = c.load.concat(take(w, PLAN.trade[key === 'k' ? 's' : 'k'])); on('back'); bubble(lead.npc, pick(X.back)); log('the caravan ' + key + ' goes home with ' + wares(c.load));
   } else if (dist2(lead.npc, home[0], home[2]) < 200) {
    var got = wares(c.load); c.load = store(w, T.chests, c.load); on('rest'); bubble(lead.npc, pick(X.home)); log('the caravan ' + key + ' is home and brings ' + got);
   }
  }
 }
 // For a day after the burial, and as long as somebody lies unburied, they talk of the dead.
 function mourned(now, tw) { var l = (W.dead || []).filter(function (d) { return (d.town || 's') === tw && (d.grave < 0 || now - (d.laid || -99999) < 24000); }); return l.length ? pick(l) : null; }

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
 // One slip must not stop a man for good (the mod switches a script off after its first error): it is written down once and life goes on.
 var slips = {};
 function safe(f, what) {
  return function (e) {
   try { return f(e); } catch (x) {
    var t = what + ': ' + x + ' ' + String(x.stack || (x.getStackTrace ? x.getStackTrace()[0] : '')).split('\n').slice(0, 4).join(' < ');
    if (!slips[t]) { slips[t] = 1; log('SLIP of ' + nameOf(e.npc) + ' ' + t); }
   }
  };
 }
 return {init: safe(init, 'init'), tick: safe(tick, 'tick'), interact: safe(interact, 'interact'), damaged: safe(damaged, 'damaged'), cfg: CFG, states: S, stats: stats, war: W, report: report};
})();
VIKINGS;
