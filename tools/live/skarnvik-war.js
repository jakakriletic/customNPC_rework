// Battle saves: replace the director.js tail starting at var MEN. The war command calls war().
var MEN = [["Viking Huscarl","Ulf Wallbreaker","ancientwarfare:skin_pack/custom_viking_huscarl.png","Huscarl","customnpcs:lotr/battleaxe_rohan","customnpcs:lotr/shield_rohan"],["Viking Huscarl","Ragnvald Shieldfast","ancientwarfare:skin_pack/custom_viking_thane.png","Huscarl","customnpcs:lotr/battleaxe_rohan","customnpcs:lotr/shield_rohan"],["Viking Warrior","Torvald Oakarm","ancientwarfare:skin_pack/norska_warrior_1.png","Gate guard","spartanweaponry:spear_iron","customnpcs:lotr/shield_dale"],["Viking Warrior","Skarde Bitebone","ancientwarfare:skin_pack/norska_warrior_2.png","Gate guard","spartanweaponry:spear_iron","customnpcs:lotr/shield_dale"],["Viking Warrior","Steinar Coldeye","ancientwarfare:skin_pack/norska_warrior_3.png","Gate guard","spartanweaponry:spear_iron","customnpcs:lotr/shield_dale"],["Viking Warrior","Birger Longstride","ancientwarfare:skin_pack/custom_viking_warrior.png","Warrior","spartanweaponry:battleaxe_iron","customnpcs:lotr/shield_dunland"],["Viking Warrior","Asger Halfbeard","ancientwarfare:skin_pack/norska_7.png","Warrior","spartanweaponry:battleaxe_iron","customnpcs:lotr/shield_dunland"],["Viking Warrior","Orm Snaketooth","ancientwarfare:skin_pack/norska_12.png","Warrior","spartanweaponry:battleaxe_iron","customnpcs:lotr/shield_dunland"],["Viking Shieldmaiden","Hervor Stormborn","ancientwarfare:skin_pack/custom_viking_shieldmaiden.png","Shieldmaiden","customnpcs:lotr/sword_rohan","customnpcs:lotr/shield_rohan"],["Viking Shieldmaiden","Sigrun Swanfeather","ancientwarfare:skin_pack/custom_viking_shieldmaiden_veteran.png","Shieldmaiden","customnpcs:lotr/sword_rohan","customnpcs:lotr/shield_rohan"],["Viking Shieldmaiden","Alfhild Wolfsister","ancientwarfare:skin_pack/custom_adventurer_norska_shieldmaiden.png","Shieldmaiden","customnpcs:lotr/sword_rohan","customnpcs:lotr/shield_rohan"],["Viking Berserker","Grim Bearskin","ancientwarfare:skin_pack/custom_viking_berserker.png","Berserker","spartanweaponry:battleaxe_iron",""],["Viking Berserker","Hallbjorn Mad-Eye","ancientwarfare:skin_pack/norska_berserker_4.png","Berserker","spartanweaponry:battleaxe_iron",""],["Viking Bowman","Kettil Farsight","ancientwarfare:skin_pack/norska_bowman_1.png","Bowman","spartanweaponry:longbow_iron",""],["Viking Bowman","Eyvind Quickstring","ancientwarfare:skin_pack/norska_bowman_3.png","Bowman","spartanweaponry:longbow_iron",""],["Viking Bowwoman","Hild Hawkfeather","ancientwarfare:skin_pack/norska_woman_7.png","Bowwoman","spartanweaponry:longbow_iron",""],["Viking Huscarl","Bodvar Bearjaw","ancientwarfare:skin_pack/norska_blood_jarl_1.png","Huscarl of Wolfgard","customnpcs:lotr/battleaxe_rohan","customnpcs:lotr/shield_rohan"],["Viking Huscarl","Sigmund Ironribs","ancientwarfare:skin_pack/custom_viking_ivars_guard.png","Huscarl of Wolfgard","customnpcs:lotr/battleaxe_rohan","customnpcs:lotr/shield_rohan"],["Viking Warrior","Hrafn Twoaxe","ancientwarfare:skin_pack/custom_adventurer_norska_warrior_1.png","Warrior of Wolfgard","spartanweaponry:battleaxe_iron","customnpcs:lotr/shield_dunland"],["Viking Warrior","Vidar Frostbeard","ancientwarfare:skin_pack/norska_10.png","Warrior of Wolfgard","spartanweaponry:battleaxe_iron","customnpcs:lotr/shield_dunland"],["Viking Warrior","Kari Longshank","ancientwarfare:skin_pack/custom_adventurer_norska_varangian.png","Warrior of Wolfgard","spartanweaponry:spear_iron","customnpcs:lotr/shield_dale"],["Viking Shieldmaiden","Thora Spearsinger","ancientwarfare:skin_pack/custom_viking_princess.png","Shieldmaiden of Wolfgard","customnpcs:lotr/sword_rohan","customnpcs:lotr/shield_rohan"],["Viking Berserker","Starkad Redmane","ancientwarfare:skin_pack/norska_berserker_7.png","Berserker of Wolfgard","spartanweaponry:battleaxe_iron",""],["Viking Bowman","Ivar Owlsight","ancientwarfare:skin_pack/norska_bowman_5.png","Bowman of Wolfgard","spartanweaponry:longbow_iron",""],["Viking Huscarl","Eirik Ravenbanner","ancientwarfare:skin_pack/custom_viking_huscarl.png","Huscarl of Ravnsborg","customnpcs:lotr/battleaxe_rohan","customnpcs:lotr/shield_rohan"],["Viking Huscarl","Hakon Icebreaker","ancientwarfare:skin_pack/custom_viking_thane.png","Huscarl of Ravnsborg","customnpcs:lotr/battleaxe_rohan","customnpcs:lotr/shield_rohan"],["Viking Warrior","Ulfar Greycloak","ancientwarfare:skin_pack/norska_warrior_1.png","Warrior of Ravnsborg","spartanweaponry:battleaxe_iron","customnpcs:lotr/shield_dunland"],["Viking Warrior","Snorri Halfhand","ancientwarfare:skin_pack/norska_7.png","Warrior of Ravnsborg","spartanweaponry:battleaxe_iron","customnpcs:lotr/shield_dunland"],["Viking Warrior","Dag Stormcrow","ancientwarfare:skin_pack/norska_12.png","Warrior of Ravnsborg","spartanweaponry:battleaxe_iron","customnpcs:lotr/shield_dunland"],["Viking Shieldmaiden","Ingrid Blackraven","ancientwarfare:skin_pack/custom_viking_shieldmaiden.png","Shieldmaiden of Ravnsborg","customnpcs:lotr/sword_rohan","customnpcs:lotr/shield_rohan"],["Viking Berserker","Bersi Wolfbite","ancientwarfare:skin_pack/norska_berserker_4.png","Berserker of Ravnsborg","spartanweaponry:battleaxe_iron",""],["Viking Bowman","Finn Longsight","ancientwarfare:skin_pack/norska_bowman_1.png","Bowman of Ravnsborg","spartanweaponry:longbow_iron",""],["Viking Huscarl","Bjorn Ironjaw","ancientwarfare:skin_pack/norska_blood_jarl_1.png","Huscarl of Bjornsgard","customnpcs:lotr/battleaxe_rohan","customnpcs:lotr/shield_rohan"],["Viking Huscarl","Rurik Stonewall","ancientwarfare:skin_pack/custom_viking_ivars_guard.png","Huscarl of Bjornsgard","customnpcs:lotr/battleaxe_rohan","customnpcs:lotr/shield_rohan"],["Viking Warrior","Leidolf Redaxe","ancientwarfare:skin_pack/norska_10.png","Warrior of Bjornsgard","spartanweaponry:battleaxe_iron","customnpcs:lotr/shield_dunland"],["Viking Warrior","Gorm Saltbeard","ancientwarfare:skin_pack/norska_warrior_3.png","Warrior of Bjornsgard","spartanweaponry:battleaxe_iron","customnpcs:lotr/shield_dunland"],["Viking Warrior","Hjalmar Broadback","ancientwarfare:skin_pack/custom_viking_warrior.png","Warrior of Bjornsgard","spartanweaponry:battleaxe_iron","customnpcs:lotr/shield_dunland"],["Viking Shieldmaiden","Svanhild Spearbreaker","ancientwarfare:skin_pack/custom_viking_princess.png","Shieldmaiden of Bjornsgard","customnpcs:lotr/sword_rohan","customnpcs:lotr/shield_rohan"],["Viking Berserker","Ottar Bearshirt","ancientwarfare:skin_pack/norska_berserker_7.png","Berserker of Bjornsgard","spartanweaponry:battleaxe_iron",""],["Viking Bowwoman","Eydis Swiftarrow","ancientwarfare:skin_pack/norska_woman_7.png","Bowwoman of Bjornsgard","spartanweaponry:longbow_iron",""],["Viking Warrior","Aki Gatewarden","ancientwarfare:skin_pack/custom_adventurer_norska_varangian.png","Warrior","spartanweaponry:battleaxe_iron","customnpcs:lotr/shield_dunland"],["Viking Warrior","Toki Firebeard","ancientwarfare:skin_pack/norska_warrior_1.png","Warrior","spartanweaponry:battleaxe_iron","customnpcs:lotr/shield_dunland"],["Viking Shieldmaiden","Astrun Coldblade","ancientwarfare:skin_pack/custom_viking_shieldmaiden_veteran.png","Shieldmaiden","customnpcs:lotr/sword_rohan","customnpcs:lotr/shield_rohan"],["Viking Bowman","Kolbein Farshot","ancientwarfare:skin_pack/norska_bowman_3.png","Bowman","spartanweaponry:longbow_iron",""],["Viking Warrior","Kjartan Eiriksson","ancientwarfare:skin_pack/norska_12.png","Caravan guard of Skarnvik","spartanweaponry:battleaxe_iron",""],["Viking Bowman","Lyting Gruelspoon","ancientwarfare:skin_pack/norska_bowman_6.png","Caravan guard of Skarnvik","spartanweaponry:longbow_iron",""],["Viking Warrior","Haldor Stormhand","ancientwarfare:skin_pack/custom_adventurer_norska_warrior_1.png","Warrior","spartanweaponry:battleaxe_iron","customnpcs:lotr/shield_dunland"],["Viking Shieldmaiden","Brynja Ravenhelm","ancientwarfare:skin_pack/custom_viking_princess.png","Shieldmaiden","customnpcs:lotr/sword_rohan","customnpcs:lotr/shield_rohan"],["Viking Bowman","Torbjorn Elkslayer","ancientwarfare:skin_pack/norska_bowman_5.png","Bowman","spartanweaponry:longbow_iron",""],["Viking Huscarl","Ulf Longstride","ancientwarfare:skin_pack/custom_viking_huscarl.png","Huscarl","customnpcs:lotr/battleaxe_rohan","customnpcs:lotr/shield_rohan"]];
function as(p, cmd) { try { var e = p.getMCEntity(), m = e.func_184102_h().func_71187_D(); m.func_71556_a(e, cmd); } catch (x) { note(null, cmd + ' ' + x); } }
function war() {
 var w = J.API.getIWorld(0), p = w.getAllPlayers()[0], F = J.API.getFactions(), f = null, A = 'Vikings';
 var existing = J.Army.exists(A) ? J.Army.members(A).length : 0;
 Java.from(F.list()).forEach(function (x) { if (String(x.getName()) === 'Vikings') { f = x; } });
 if (f === null) { f = F.create('Vikings', 5219271); f.setDefaultPoints(2000); f.addHostile(2); f.save(); }
 var id = f.getId(), yaw = Number(p.getRotation()), r = yaw * Math.PI / 180, fx = -Math.sin(r), fz = Math.cos(r), ok = 0;
 function spot(front, side) { var x = p.getX() + fx * front - fz * side, z = p.getZ() + fz * front + fx * side; return [x, ground(w, x, Math.floor(p.getY()), z), z]; }
 if (!J.Army.exists(A)) { J.Army.create(A, 'uuid:' + p.getUUID()); }
 for (var i = existing; i < 100; i++) {
  var m = MEN[i % MEN.length];
  var q = spot(12 + Math.floor(i / 10) * 2.5, (i % 10 - 4.5) * 2), n = w.spawnClone(q[0], q[1], q[2], 14, m[0]);
  if (n === null) { continue; }
  try { n.getMCEntity().script.setEnabled(false); } catch (x) { }
  var d = n.getDisplay(), v = n.getInventory(); d.setName(m[1]); d.setSkinTexture(m[2]); d.setTitle(m[3]);
  if (m[4]) { v.setRightHand(w.createItem(m[4], 0, 1)); } if (m[5]) { v.setLeftHand(w.createItem(m[5], 0, 1)); }
  n.setFaction(id); n.setHome(Math.floor(q[0]), q[1], Math.floor(q[2])); n.getAi().setMovingType(0); n.setRotation(yaw + 180); n.updateClient(); J.Army.assign(n, A); ok++;
 }
 as(p, 'soul reload'); as(p, 'rwcreature reload');
 var ids = ['sigurd', 'bjarngrim', 'halvdan', 'gunnar', 'hroar', 'ormund', 'ylva', 'torsten', 'astrid', 'gerda'];
 var old = {}, leaders = {}, added = {}, count = 0;
 function scan(after) {
  var list = w.getAllEntities(2);
  for (var k = 0; k < list.length; k++) {
   var n = list[k];
   if (!n.isAlive() || !smart(n)) { continue; }
   var key = String(n.getMCEntity().roleInterface.soul), uid = String(n.getUUID());
   if (ids.indexOf(key) < 0) { continue; }
   if (!after) {
    old[uid] = true;
    if (n.getFaction().getId() == id) { leaders[key] = n; }
   } else if (!old[uid] && !leaders[key]) {
    n.setFaction(id); n.updateClient(); added[key] = leaders[key] = n;
   }
  }
 }
 scan(false);
 ids.forEach(function (c, i) {
  if (leaders[c]) { return; }
  var q = spot(7, (i - 4.5) * 2);
  as(p, 'soul new ' + c + ' ' + Math.floor(q[0]) + ' ' + q[1] + ' ' + Math.floor(q[2]));
 });
 scan(true);
 ids.forEach(function (c) { if (leaders[c]) { count++; } });
 if (added.bjarngrim) {
  as(p, 'rwrig apply Bjarngrim bjarngrim.rig.json');
  added.bjarngrim.say('Winterbite is hungry!');
 }
 if (leaders.sigurd) {
  var chief = leaders.sigurd, squad = team(chief);
  if (added.sigurd || ok > 0) {
   as(p, 'smart ' + squad + ' general army ' + A);
   chief.say('Shields up! Skarnvik goes to war!');
  }
 }
 return (existing + ok) + ' Vikings, ' + count + '/' + ids.length + ' smart leaders. ' +
  (leaders.sigurd ? '/smart info ' + team(leaders.sigurd) : 'Sigurd missing');
}
