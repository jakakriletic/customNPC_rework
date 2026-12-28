// Mysterious Man: magic balls, one or three in a row, at any distance. The whirl with the staff is his last resort:
// only against an enemy right beside him, and not again for a while.
var Animators = Java.type('noppes.npcs.rework.anim.Animators');
var BALL = 'cast_bolt', VOLLEY = 'cast_volley', WHIRL = 'staff_whirl';
var WHIRL_RANGE = 2;        // blocks, to the edge of the enemy
var WHIRL_EVERY = 240;      // ticks between two whirls
var VOLLEY_CHANCE = .4;
var nextWhirl = 0;

function gap(npc, target) {
    var x = target.getX() - npc.getX(), z = target.getZ() - npc.getZ();
    return Math.sqrt(x * x + z * z) - target.getWidth() / 2;
}

function meleeAttack(e) {
    e.setCanceled(true);
    var npc = e.npc, animation = Animators.of(npc), now = npc.getWorld().getTotalTime();
    if (animation.getClip() != '') { return; }
    npc.clearNavigation();
    if (now >= nextWhirl && gap(npc, e.target) < WHIRL_RANGE) {
        nextWhirl = now + WHIRL_EVERY;
        animation.play(WHIRL);
    } else {
        animation.play(Math.random() < VOLLEY_CHANCE ? VOLLEY : BALL);
    }
}
