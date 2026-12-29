// Bjarngrim Mountain-Shoulder. His mind (words, orders, whom he serves) is the character file bjarngrim.json; this is his body:
// in peace the greatsword Winterbite lies on his shoulder, in battle he fights with his own blows, and once in every fight he raises
// the blade to the sky and the Vikings around him hit harder for a while.
var CRY_EVERY = 45 * 20;           // ticks between two battle cries
var CRY_WIDE = 18;                 // how far his men hear it

var Animators = Java.type('noppes.npcs.rework.anim.Animators'), Rig = Java.type('noppes.npcs.rework.rig.RigApi'), Puppet = Java.type('noppes.npcs.rework.smart.Puppet');
var Mob = Java.type('net.minecraft.entity.monster.IMob').class;
var me, anim, pup, fight, led = false, turnTo = null, ready = 0, nextLeap = 0, nextCry = 0, last = '', mode = '', wasWar = 0, nextAct = 0, saluted = 0, blows = [], nextHunt = 0;

function init(e) {
    me = e.npc; anim = Animators.of(me);
    var melee = me.getStats().getMelee();
    melee.setStrength(34); melee.setRange(3); melee.setDelay(16);
    nextAct = me.getWorld().getTotalTime() + 200;
    raw().rwLed = false;
    // Born by a command he belongs to nobody yet: his people are the Vikings.
    var all = Java.type('noppes.npcs.api.NpcAPI').Instance().getFactions().list();
    for (var i = 0; i < all.size(); i++) { if (all.get(i).getName() == 'Vikings' && me.getFaction().getId() != all.get(i).getId()) { me.setFaction(all.get(i).getId()); } }
    me.getTimers().forceStart(1, 1, true);
}
function raw() { return me.getMCEntity(); }
function field(o, name) { var f = o.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(o); }
/** The mind that moves him; it is there a few ticks after he woke. */
function mind() {
    if (pup != null && fight != null) { return true; }
    pup = Puppet.of(raw());
    if (pup == null) { return false; }
    fight = field(field(pup, 'm'), 'fight');
    return fight != null;
}
/** While an archer keeps him away or his mind counts his wounds he still goes forward: that is why he stands beside the jarl. */
function brave() { var f = fight.getClass().getDeclaredField('fleeing'); f.setAccessible(true); if (f.getBoolean(fight)) { f.setBoolean(fight, false); } }

function hunt(o) {
    var all = fight.getClass().getDeclaredMethods();
    for (var i = 0; i < all.length; i++) { if (all[i].getName() == 'hunt') { all[i].setAccessible(true); all[i].invoke(fight, o.getMCEntity()); } }
}

// ---- every tick: the blows

function timer(e) {
    if (e.id != 1 || !me.isAlive() || !mind()) { return; }
    var now = me.getWorld().getTotalTime(), clip = anim.getClip();
    if (clip != '') {
        lead(!(clip == 'leap' && anim.getTick() > 5 && anim.getTick() < 21));
        if (turnTo != null && turnTo.isAlive() && anim.getTick() < 9) { turn(turnTo); }
        return;
    }
    lead(false);
    var t = me.getAttackTarget();
    if (t != null && !t.isAlive()) { t = null; }
    // Whom an order (the jarl's war, the horn of a tower) gave him his mind must want too, or he would stand there and stroke his beard.
    if (t != null && !pup.fights() && !own(t) && now >= nextHunt) { nextHunt = now + 20; hunt(t); }
    if (t == null) { return; }
    brave();
    if (t == null || !t.isAlive() || now < ready || !raw().field_70122_E || !me.canSeeEntity(t)) { return; }
    if (own(t)) { release(t); ready = now + 20; return; }
    var d = distance(t) - t.getWidth() / 2, up = Math.abs(t.getY() - me.getY());
    if (d > 5 && d < 14 && now >= nextCry) { nextCry = now + CRY_EVERY; strike('cry', t); return; }
    if (d < 3.4 && up < 2.4) { strike(choose(), t); }
    else if (now >= nextLeap && d > 4.5 && d < 10 && up < 3) { nextLeap = now + 160; strike('leap', t); }
}
function lead(on) { if (on) { raw().rwLed = true; led = true; } else if (led) { raw().rwLed = false; led = false; } }
function choose() {
    var n = crowd(), l = n > 2 ? ['wide', 'wide', 'storm', 'rise', 'cleave'] : n > 1 ? ['wide', 'storm', 'cleave', 'shoulder', 'rise'] : ['storm', 'cleave', 'split', 'thrust', 'shoulder', 'rise'], p;
    do { p = l[Math.floor(Math.random() * l.length)]; } while (p == last);
    return p;
}
function strike(clip, t) {
    last = clip; turnTo = t; blows.push(clip);
    turn(t); lead(true);
    ready = me.getWorld().getTotalTime() + 2;
    anim.blendTo(clip, 3) || anim.play(clip);
}

function animationEvent(e) {
    if (e.type != 'script') { return; }
    var a = JSON.parse(e.data)['do'];
    if (a == 'snow') { snow(); }
    if (a == 'cry') { cry(); }
}
/** Where the blade meets the ground snow and earth fly up. */
function snow() {
    var w = me.getWorld(), yaw = me.getRotation() * Math.PI / 180, x = me.getX() - Math.sin(yaw) * 2.3, z = me.getZ() + Math.cos(yaw) * 2.3, y = me.getY() + .15;
    var type = Java.type('net.minecraft.util.EnumParticleTypes').BLOCK_CRACK;
    raw().field_70170_p.func_175739_a(type, x, y, z, 34, .5, .1, .5, .15, Java.to([80], 'int[]'));
    w.spawnParticle('cloud', x, y, z, .6, .05, .6, .04, 10);
}
function cry() {
    var near = me.getWorld().getNearbyEntities(me.getPos(), CRY_WIDE, 2);
    for (var i = 0; i < near.length; i++) { if (near[i].isAlive() && own(near[i])) { near[i].addPotionEffect(5, 12, 0, true); near[i].addPotionEffect(1, 12, 0, true); } }
}

// ---- twice a second: how he stands, and what he does when nothing happens

function tick(e) {
    if (!mind()) { return; }
    var now = me.getWorld().getTotalTime(), target = me.getAttackTarget(), war = pup.fights() || target != null && target.isAlive() && !own(target);
    dress(war ? 'war' : pup.asleep() ? 'sleep' : raw().currentAnimation == 1 ? 'sit' : 'peace');
    if (war) { wasWar = now; return; }
    if (anim.getClip() != '') { return; }
    if (wasWar > 0) { if (now - wasWar > 30) { if (blows.length) { Java.type('noppes.npcs.LogWriter').info('BJARNGRIM fought: ' + blows.join(' ')); blows = []; } wasWar = 0; nextAct = now + 40; } return; }
    if (mode != 'peace' || now < nextAct || Math.abs(me.getMotionX()) + Math.abs(me.getMotionZ()) > .03) { return; }
    nextAct = now + 300 + Math.floor(Math.random() * 400);
    var near = me.getWorld().getNearbyEntities(me.getPos(), 7, 2);
    for (var i = 0; i < near.length; i++) { if (near[i].getName() == 'Sigurd' && now - saluted > 9000) { saluted = now; turnTo = near[i]; play('salute'); return; } }
    turnTo = null;
    play(Math.random() < .6 ? 'ponder' : 'beard');
}
/** In the press of a fight a blade of his own side may graze him, and his another: that starts no quarrel. */
function release(o) {
    me.setAttackTarget(null);
    var l = fight.getClass().getDeclaredMethod('drop'); l.setAccessible(true); l.invoke(fight);
    var r = o.getMCEntity(), p = Puppet.of(r);
    if (p != null) { var f = field(field(p, 'm'), 'fight'), d = f.getClass().getDeclaredMethod('drop'); d.setAccessible(true); d.invoke(f); }
    if (r.func_70643_av() == raw()) { r.func_70604_c(null); }
}
function meleeAttack(e) { if (e.target != null && own(e.target)) { e.setCanceled(true); } }
function damaged(e) {
    if (e.source != null && own(e.source)) { e.setCanceled(true); return; }
    if (me.getHealth() - e.damage < me.getMaxHealth() / 2) { nextCry = Math.min(nextCry, me.getWorld().getTotalTime() + 60); }
}
function died(e) { lead(false); mode = ''; }
function dress(m) {
    if (m == mode) { return; }
    mode = m;
    Rig.bind(me, 'idle', m == 'war' ? 'guard' : m == 'peace' ? 'idle' : m);
    Rig.bind(me, 'walk', m == 'war' ? 'run' : 'walk');
}
function play(clip) { lead(true); anim.blendTo(clip, 6) || anim.play(clip); }
function crowd() {
    var near = me.getWorld().getNearbyEntities(me.getPos(), 4, 5), n = 0;
    for (var i = 0; i < near.length; i++) { if (near[i].isAlive() && enemy(near[i])) { n++; } }
    return n;
}
function own(o) { return o.getType() == 2 && o.getUUID() != me.getUUID() && o.getFaction().getId() == me.getFaction().getId(); }
function enemy(o) {
    if (o.getUUID() == me.getUUID()) { return false; }
    if (o.getType() == 1) { return me.getFaction().playerStatus(o) < 0; }
    if (o.getType() == 2) { return !own(o) && (me.getFaction().hostileToNpc(o) || o.getFaction().hostileToNpc(me)); }
    return Mob.isInstance(o.getMCEntity());
}
function distance(o) { var x = o.getX() - me.getX(), z = o.getZ() - me.getZ(); return Math.sqrt(x * x + z * z); }
function turn(o) { me.setRotation(Math.atan2(o.getZ() - me.getZ(), o.getX() - me.getX()) * 180 / Math.PI - 90); }
