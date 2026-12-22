// Mace Rider: the chain mace up close, a charge with the boar's tusks from farther away.
var Animators = Java.type('noppes.npcs.rework.anim.Animators');
var STRIKE = 'chain_strike', CHARGE = 'boar_charge';
var CHARGE_FROM = 5, CHARGE_TO = 9, CHARGE_EVERY = 120;     // blocks, blocks, ticks
var nextCharge = 0;

function tick(e) {
    var target = e.npc.getAttackTarget();
    if (target == null || !target.isAlive()) {
        return;
    }
    var now = e.npc.getWorld().getTotalTime();
    var x = target.getX() - e.npc.getX(), z = target.getZ() - e.npc.getZ();
    var far = Math.sqrt(x * x + z * z);
    if (now < nextCharge || far < CHARGE_FROM || far > CHARGE_TO || Math.abs(target.getY() - e.npc.getY()) > 1.5
            || !e.npc.canSeeEntity(target)) {
        return;
    }
    var animation = Animators.of(e.npc);
    if (animation.getClip() == '') {
        nextCharge = now + CHARGE_EVERY;
        animation.play(CHARGE);
    }
}

function meleeAttack(e) {
    e.setCanceled(true);
    var animation = Animators.of(e.npc);
    if (animation.getClip() == '') {
        e.npc.clearNavigation();
        animation.play(STRIKE);
    }
}
