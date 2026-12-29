// Sužnji orjak: slams his club into the ground or swings it once all round; roars when he is badly hurt. In an army or alone.
// Damage and knockback come from the hit events of the clips and are measured by his own melee strength.
var Animators = Java.type('noppes.npcs.rework.anim.Animators');
var NEAR = 5, last = '', wave = 0;

function strike(npc, clip) {
    npc.clearNavigation();
    last = clip;
    if (Animators.of(npc).play(clip) && clip == 'slam') { wave = 0; npc.getTimers().forceStart(10, 16, false); }
}

function busy(npc) {
    var clip = Animators.of(npc).getClip();
    return clip == 'slam' || clip == 'whirl' || clip == 'roar';
}

function tick(e) {
    if (busy(e.npc)) { e.npc.clearNavigation(); }
}

function meleeAttack(e) {
    e.setCanceled(true);
    var npc = e.npc;
    if (busy(npc)) { return; }
    var c = crowd(npc), whirl = c.aside > 0 ? .75 : c.all > 1 ? .5 : .25;
    if (last == 'whirl') { whirl *= .4; }
    strike(npc, Math.random() < whirl ? 'whirl' : 'slam');
}

/** Below 60 % of his health and again below 30 %. */
function damaged(e) {
    var npc = e.npc, data = npc.getStoreddata(), left = (npc.getHealth() - e.damage) / npc.getMaxHealth();
    if (left <= 0 || left > .6) { return; }
    var stage = left > .3 ? 1 : 2;
    if (data.has('orjak') && data.get('orjak') >= stage) { return; }
    data.put('orjak', stage);
    strike(npc, 'roar');
}

/** The slam throws dust up in rings that run outward from where the club landed. */
function timer(e) {
    if (e.id != 10 || last != 'slam') { return; }
    var npc = e.npc, w = npc.getWorld(), yaw = npc.getRotation() * Math.PI / 180;
    var x = npc.getX() - Math.sin(yaw) * 2.6, z = npc.getZ() + Math.cos(yaw) * 2.6, y = npc.getY() + .15, r = .6 + wave * 1.2, n = 8 + wave * 5;
    if (wave == 0) { w.spawnParticle('largeexplode', x, y + .3, z, .3, .1, .3, 0, 1); }
    for (var i = 0; i < n; i++) {
        var a = i * 2 * Math.PI / n;
        w.spawnParticle(i % 3 == 0 ? 'cloud' : 'explode', x + Math.cos(a) * r, y, z + Math.sin(a) * r, .1, .12, .1, .03, 1);
    }
    if (++wave < 4) { npc.getTimers().forceStart(10, 2, false); }
}

/** Enemies within reach, and how many of them are beside or behind him. */
function crowd(npc) {
    var near = npc.getWorld().getNearbyEntities(npc.getPos(), 5, 5), yaw = npc.getRotation() * Math.PI / 180, all = 0, aside = 0;
    for (var i = 0; i < near.length; i++) {
        var o = near[i], x = o.getX() - npc.getX(), z = o.getZ() - npc.getZ(), far = Math.sqrt(x * x + z * z);
        if (far > NEAR || !o.isAlive() || !enemy(npc, o)) { continue; }
        all++;
        if (z * Math.cos(yaw) - x * Math.sin(yaw) < far * .3) { aside++; }
    }
    return { all: all, aside: aside };
}

function enemy(npc, o) {
    if (o.getUUID() == npc.getUUID()) { return false; }
    if (o.getType() == 1) { return npc.getFaction().playerStatus(o) < 0; }
    if (o.getType() == 2) { return o.getFaction().getId() != npc.getFaction().getId() && (npc.getFaction().hostileToNpc(o) || o.getFaction().hostileToNpc(npc)); }
    var t = o.getAttackTarget();
    return t != null && t.getUUID() == npc.getUUID();
}
