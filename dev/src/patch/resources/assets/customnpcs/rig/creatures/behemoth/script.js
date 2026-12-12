var Animators = Java.type('noppes.npcs.rework.anim.Animators');
var ATTACK = 'log_swing';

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
