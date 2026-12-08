// M4.14c: one-shot boundary probe; never present in the timed window.
var done = false;
function tick(e) {
    if (done) return;
    done = true;
    var mode = '__PHASE__';
    var expected = __N__;
    var all = e.npc.getWorld().getAllEntities(2);
    var members = [];
    var other = 0;
    for (var i = 0; i < all.length; i++) {
        if (all[i].getUUID() == e.npc.getUUID()) continue;
        if (all[i].getName() == 'PERF_Idle') members.push(all[i]);
        else other++;
    }
    members.sort(function(a, b) { return String(a.getUUID()).localeCompare(String(b.getUUID())); });
    var shape = Java.type('noppes.npcs.rework.formation.FormationShape');
    var math = Java.type('noppes.npcs.rework.formation.FormationMath');
    if (mode == 'setup') {
        if (members.length != expected || other != 0) throw 'M414C setup count';
        var slots = shape.legion(expected, 10);
        for (var j = 0; j < members.length; j++) {
            var x = math.worldX(60.5, 0, slots[j]);
            var z = math.worldZ(0.5, 0, slots[j]);
            members[j].clearNavigation();
            members[j].setPosition(x, 4, z);
            members[j].setHome(Math.floor(x), 4, Math.floor(z));
        }
    }
    var targets = 0, hurt = 0, flying = 0;
    for (var k = 0; k < members.length; k++) {
        var n = members[k];
        if (n.getAttackTarget() != null) targets++;
        if (n.getHealth() < n.getMaxHealth()) hurt++;
        if (n.getAi().getNavigationType() != 0) flying++;
        e.npc.executeCommand('/say M414C-M phase=' + mode + ' uuid=' + n.getUUID() +
            ' x=' + n.getX().toFixed(4) + ' z=' + n.getZ().toFixed(4) +
            ' age=' + n.getMCEntity().ticksExisted);
    }
    e.npc.executeCommand('/say M414C-P phase=' + mode + ' n=' + members.length +
        ' other=' + other + ' targets=' + targets + ' hurt=' + hurt + ' flying=' + flying);
    e.npc.despawn();
}
