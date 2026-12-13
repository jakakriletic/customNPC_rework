var Animators = Java.type('noppes.npcs.rework.anim.Animators');
var ATTACK = 'chain_strike';

function tick(e) {
    if (Animators.of(e.npc).getClip() == ATTACK) {
        e.npc.clearNavigation();
    }
}

function meleeAttack(e) {
    e.setCanceled(true);
    var animation = Animators.of(e.npc);
    if (animation.getClip() == '') {
        e.npc.clearNavigation();
        animation.play(ATTACK);
    }
}
