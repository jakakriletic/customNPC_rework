// Behemoth: smashes the log down in front of him; when enemies stand all round, he rams it into the ground.
var Animators = Java.type('noppes.npcs.rework.anim.Animators');
var SWING = 'log_swing', SLAM = 'log_slam';
var SLAM_RANGE = 5, SLAM_EVERY = 140;      // blocks, ticks
var nextSlam = 0;

function init(e) {
    var npc = e.npc, stats = npc.getStats();
    if (!npc.getStoreddata().has('behemoth_initialized')) {
        stats.setMaxHealth(500);
        npc.setHealth(500);
        npc.getDisplay().setTitle('Gallic Tribes');
        stats.getMelee().setStrength(50);
        stats.getMelee().setRange(5);
        stats.getMelee().setDelay(36);
        npc.getAi().setWalkingSpeed(2);
        npc.getStoreddata().put('behemoth_initialized', 1);
        npc.updateClient();
    }
}

function tick(e) {
    var clip = Animators.of(e.npc).getClip();
    if (clip == SWING || clip == SLAM) {
        e.npc.clearNavigation();
    }
}

function meleeAttack(e) {
    e.setCanceled(true);
    var animation = Animators.of(e.npc);
    if (animation.getClip() != '') {
        return;
    }
    e.npc.clearNavigation();
    var now = e.npc.getWorld().getTotalTime();
    if (now >= nextSlam && surrounded(e.npc)) {
        nextSlam = now + SLAM_EVERY;
        animation.play(SLAM);
    } else {
        animation.play(SWING);
    }
}

/** Two or more enemies close by, at least one of them beside or behind him, where the swing does not reach. */
function surrounded(npc) {
    var near = npc.getWorld().getNearbyEntities(npc.getPos(), SLAM_RANGE, 5), yaw = npc.getRotation() * Math.PI / 180;
    var count = 0, aside = 0;
    for (var i = 0; i < near.length; i++) {
        var x = near[i].getX() - npc.getX(), z = near[i].getZ() - npc.getZ(), far = Math.sqrt(x * x + z * z);
        if (far <= SLAM_RANGE && near[i].isAlive() && enemies(npc, near[i])) {
            count++;
            if (z * Math.cos(yaw) - x * Math.sin(yaw) < far * .5) {
                aside++;
            }
        }
    }
    return count > 1 && aside > 0;
}

function enemies(npc, other) {
    if (other.getUUID() == npc.getUUID()) {
        return false;
    }
    if (other.getType() == 1) {     // a player
        return npc.getFaction().playerStatus(other) < 0;
    }
    var mine = npc.getAttackTarget(), his = other.getAttackTarget();
    return mine != null && mine.getUUID() == other.getUUID() || his != null && his.getUUID() == npc.getUUID();
}
