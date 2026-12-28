// Teptač: a brute with a flat maul. Most of his blows go into the ground; he picks them by who stands where, leaps into a crowd that is out of reach,
// and at half health he roars and rages. Damage and knockback come from the hit events of the clips.
var Animators = Java.type('noppes.npcs.rework.anim.Animators');
var NEAR = 4.5, LEAP_FROM = 5.5, LEAP_TO = 13, LEAP_EVERY = 130;    // blocks, ticks
var LANDS = { smash: [15], pound: [10, 21, 33], quake: [18], trample: [13], leap: [23] };    // ticks of the clip in which the ground is struck
var nextLeap = 0, last = '', waves = [], reach = 0, slams = 0;

function init(e) {
    var npc = e.npc;
    if (!npc.getStoreddata().has('teptac') && npc.getMaxHealth() <= 20) {    // made straight from the creature list, not from his clone
        npc.getStats().setMaxHealth(800);
        npc.setHealth(800);
        npc.getDisplay().setSize(9);
        npc.getStats().getMelee().setStrength(22);
        npc.getStats().getMelee().setRange(4);
        npc.getStats().getMelee().setDelay(16);
        npc.getAi().setWalkingSpeed(3);
        npc.updateClient();
    }
    npc.getStoreddata().put('teptac', 1);
}

function strike(npc, clip) {
    npc.clearNavigation();
    last = clip;
    Animators.of(npc).play(clip);
    if (LANDS[clip]) {
        waves = [];
        reach = clip == 'leap' || clip == 'quake' ? 5 : 3.4;
        for (var i = 0; i < LANDS[clip].length; i++) {
            waves.push(0);
            npc.getTimers().forceStart(10 + i, LANDS[clip][i], false);
        }
    }
}

function tick(e) {
    var npc = e.npc, target = npc.getAttackTarget(), clip = Animators.of(npc).getClip();
    if (target == null) { return; }
    if (clip != '') {
        if (clip != 'walk' && clip != 'idle') { npc.clearNavigation(); }
        return;
    }
    var now = npc.getWorld().getTotalTime(), far = distance(npc, target);
    if (now >= nextLeap && far > LEAP_FROM && far < LEAP_TO && Math.abs(target.getY() - npc.getY()) < 4) {
        nextLeap = now + LEAP_EVERY;
        turn(npc, target);
        strike(npc, 'leap');
    }
}

function meleeAttack(e) {
    e.setCanceled(true);
    var npc = e.npc;
    if (Animators.of(npc).getClip() != '') { return; }
    var c = crowd(npc), blows;
    if (slams > 1 && Math.random() < .5) {                                      // after two slams or more, something else for a change
        slams = 0;
        blows = c.all > 2 ? ['sweep', 'trample'] : ['boot', 'trample', 'sweep'];
    } else {
        slams++;
        blows = c.aside > 1 ? ['quake', 'quake', 'pound'] : c.all > 2 ? ['pound', 'smash', 'quake'] : ['smash', 'pound'];
    }
    var pick = blows[Math.floor(Math.random() * blows.length)];
    strike(npc, pick);
}

/** Once, at half health. */
function damaged(e) {
    var npc = e.npc, data = npc.getStoreddata();
    if (data.has('teptac_rage') || npc.getHealth() - e.damage > npc.getMaxHealth() * .5 || npc.getHealth() <= e.damage) { return; }
    data.put('teptac_rage', 1);
    var melee = npc.getStats().getMelee();
    melee.setDelay(Math.max(12, melee.getDelay() - 12));
    npc.getAi().setWalkingSpeed(npc.getAi().getWalkingSpeed() + 1);
    strike(npc, 'roar');
}

/** The shock waves: dust thrown up in rings that run outward from where each blow landed. */
function timer(e) {
    if (e.id < 10 || e.id >= 10 + waves.length) { return; }
    var npc = e.npc, w = npc.getWorld(), yaw = npc.getRotation() * Math.PI / 180, wave = waves[e.id - 10]++;
    var ahead = last == 'trample' ? .7 : last == 'leap' ? 1.8 : last == 'quake' ? 1.4 : 3;
    var x = npc.getX() - Math.sin(yaw) * ahead, z = npc.getZ() + Math.cos(yaw) * ahead, y = npc.getY() + .15;
    var r = .6 + wave * reach / 3, n = 8 + wave * 5;
    if (wave == 0) { w.spawnParticle('largeexplode', x, y + .3, z, .3, .1, .3, 0, last == 'leap' || last == 'quake' ? 3 : 1); }
    for (var i = 0; i < n; i++) {
        var a = i * 2 * Math.PI / n;
        w.spawnParticle(i % 3 == 0 ? 'cloud' : 'explode', x + Math.cos(a) * r, y, z + Math.sin(a) * r, .1, .12, .1, .03, 1);
    }
    if (wave < 3) { npc.getTimers().forceStart(e.id, 2, false); }
}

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

function distance(a, b) {
    var x = a.getX() - b.getX(), z = a.getZ() - b.getZ();
    return Math.sqrt(x * x + z * z);
}

function turn(npc, o) {
    npc.setRotation(Math.atan2(o.getZ() - npc.getZ(), o.getX() - npc.getX()) * 180 / Math.PI - 90);
}
