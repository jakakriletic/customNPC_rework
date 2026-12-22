// Mysterious Man: a magic ball from afar, a whirl with the staff when enemies close in.
var Animators = Java.type('noppes.npcs.rework.anim.Animators');
var BALL = 'cast_bolt', WHIRL = 'staff_whirl';
var WHIRL_RANGE = 3.2;      // blocks, to the edge of the enemy

function gap(npc, target) {
    var x = target.getX() - npc.getX(), z = target.getZ() - npc.getZ();
    return Math.sqrt(x * x + z * z) - target.getWidth() / 2;
}

function meleeAttack(e) {
    e.setCanceled(true);
    var animation = Animators.of(e.npc);
    if (animation.getClip() == '') {
        e.npc.clearNavigation();
        animation.play(gap(e.npc, e.target) < WHIRL_RANGE ? WHIRL : BALL);
    }
}
