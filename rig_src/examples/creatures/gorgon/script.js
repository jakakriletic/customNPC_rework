// Vitez Gorgon. His mind (words, orders, whom he serves) is the character file gorgon.json; this is his body and his madness:
// he fights with his own blows, seizes heads with his bare hand, is always hungry, and now and then his temper snaps at the low folk around him.
var RAGE_EVERY = 6 * 60 * 20;      // ticks between two outbursts at the usual temper; calm (set in his window) = never, lively = three times as often
var KILL_TOWNSFOLK = false;        // slaves of the whistle come back after 20 s and may die; villagers and other people's slaves are left with their last breath
var SEEN = 44;                     // he loses his temper only while a player is this near

var Animators = Java.type('noppes.npcs.rework.anim.Animators'), Rig = Java.type('noppes.npcs.rework.rig.RigApi'), Puppet = Java.type('noppes.npcs.rework.smart.Puppet');
var Roles = Java.type('noppes.npcs.rework.slave.RoleSlave'), Mob = Java.type('net.minecraft.entity.monster.IMob').class, Pig = Java.type('net.minecraft.entity.passive.EntityPig').class;
var Ender = Java.type('net.minecraft.entity.monster.EntityEnderman').class, PigMan = Java.type('net.minecraft.entity.monster.EntityPigZombie').class;
var me, anim, pup, fight, held = null, hold = '', from = 0, led = false, lay = 0, turnTo = null;
var ready = 0, nextLeap = 0, last = '', mode = '', wasWar = 0, killed = 0;
var hunger = 40, rage = 0, nextFit = 0, truce = 0, orders = [], slain = [], ordered = false, warned = 0, prey = null, preyUntil = 0, nextAct = 0, nextBark = 0, nextGrunt = 0, saluted = {}, patted = {};

var SAY = {
    hungry: ["Hungry. HUNGRY! Who has a pig?", "My belly growls louder than I do.", "I smell bacon. Where is it. WHERE IS IT.", "One ham a day, they said. One! I bit the man who said it."],
    eat: ["Mmmh. Knuckle. Best part of the pig.", "Crunch. That was bone. Also good.", "This pig died a hero.", "Shhh. I am having a moment with this chop."],
    low: ["What are you looking at, turnip?", "Faster, worm, or I use you as a nail.", "You breathe too loud.", "Your head... looks so very... soft.", "Do not stand there. I get ideas when they stand there."],
    warn: ["My eye twitches. That is never good. For you.", "No. No no no. Gorgon is calm. Gorgon is CALM.", "Somebody... take this little man away from me..."],
    snap: ["THAT IS IT! COME HERE!", "RAAAH! YOUR HEAD! GIVE IT TO ME!", "YOU! YES, YOU! WALNUT!"],
    after: ["...Oops.", "Hah! Like a ripe melon!", "Hm. He was looking at me wrong. Ask anybody. Anybody left.", "There. Now it is quiet. Lovely."],
    war: ["HAHAHA! YES! MORE OF THEM!", "COME, COME! LULLABY WANTS TO SING!", "FINALLY! SOMETHING THAT SCREAMS!", "I WILL WEAR YOUR HAT!"],
    won: ["All flat. Now, food.", "Is that all? IS THAT ALL?", "Good killing. Makes hungry."],
    lord: ["My king! Whom shall I flatten?", "My king. I saved you some ham. ...I ate it. But I saved it first."],
    mate: ["Ha! Good lad! Eat more, you are thin.", "Brother! If anybody hurts you, I hurt his whole village.", "Nice helmet. Mine has a better dent."],
    pig: ["PIIIIG! COME TO GORGON!", "Little pig, little pig..."]
};

function init(e) {
    me = e.npc; anim = Animators.of(me);
    var melee = me.getStats().getMelee();
    melee.setStrength(26); melee.setRange(3); melee.setDelay(16);
    var d = me.getStoreddata();
    if (d.has('hunger')) { hunger = d.get('hunger'); }
    var now = me.getWorld().getTotalTime();
    nextFit = now + 1200; nextAct = now + 100; nextBark = now + 200;
    raw().rwLed = false;
    me.getTimers().forceStart(1, 1, true);
}

function raw() { return me.getMCEntity(); }
function field(o, name) { var f = o.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(o); }
/** The mind that moves him; it is there a few ticks after he woke. */
function mind() {
    if (pup != null && fight != null) { return true; }
    pup = Puppet.of(raw());
    if (pup == null) { return false; }
    var m = field(pup, 'm'); fight = field(m, 'fight');
    // A new character is born calm; he is not. Whoever calms him in his window later keeps him calm.
    if (fight != null && !me.getStoreddata().has('born')) { me.getStoreddata().put('born', 1); pup.temper(1); }
    return fight != null;
}
function hunt(o) {
    var all = fight.getClass().getDeclaredMethods();
    for (var i = 0; i < all.length; i++) { if (all[i].getName() == 'hunt') { all[i].setAccessible(true); all[i].invoke(fight, o.getMCEntity()); } }
}
/** The mood is over; with mercy he also forgets for two minutes whom he had in his fist. */
function drop(mercy) { var l = fight.getClass().getDeclaredMethod(mercy ? 'drop' : 'leave'); l.setAccessible(true); l.invoke(fight); }
function brave() { var f = fight.getClass().getDeclaredField('fleeing'); f.setAccessible(true); if (f.getBoolean(fight)) { f.setBoolean(fight, false); } }

// ---- every tick: the blows

function timer(e) {
    if (e.id != 1 || !me.isAlive() || !mind()) { return; }
    var w = me.getWorld(), now = w.getTotalTime(), clip = anim.getClip();
    if (held != null) { carry(clip); }
    if (clip != '') {
        var air = clip == 'leap' && anim.getTick() > 5 && anim.getTick() < 21;
        lead(!air);
        if (turnTo != null && turnTo.isAlive() && anim.getTick() < 9) { turn(turnTo); }
        return;
    }
    if (now < truce) { lead(true); calm(); return; }
    lead(false);
    // Whom he wants in his fist is seized before his mind can spoil it with a common blow.
    if (prey != null && prey.isAlive() && raw().field_70122_E && distance(prey) - prey.getWidth() / 2 < 3.8 && Math.abs(prey.getY() - me.getY()) < 1.6 && me.canSeeEntity(prey)) { fit(prey); return; }
    if (!pup.fights()) { return; }
    brave();
    var t = me.getAttackTarget();
    if (t == null || !t.isAlive() || now < ready || !raw().field_70122_E) { return; }
    // Men of his own side who came to blows with him over a peasant: both let go.
    if (own(t)) { me.setAttackTarget(null); drop(true); truce = now + 40; calm(); return; }
    var d = distance(t) - t.getWidth() / 2, up = Math.abs(t.getY() - me.getY());
    // Through a wall no blow goes home: then his mind has to find the way round first.
    if (!me.canSeeEntity(t)) { return; }
    if (prey != null && t.getUUID() == prey.getUUID()) { return; }
    if (d < 3.1 && up < 2.4) { strike(choose(t), t); }
    else if (now >= nextLeap && d > 4.5 && d < 11 && up < 3 && me.canSeeEntity(t)) { nextLeap = now + 120; strike('leap', t); }
}

function lead(on) { if (on) { raw().rwLed = true; led = true; } else if (led) { raw().rwLed = false; led = false; } }

function choose(t) {
    var c = crowd(), small = t.getWidth() <= 1 && t.getHeight() <= 2.5 && t.getType() != 1, l;
    if (small && c.all < 4 && t.getHealth() <= 70 && last != 'crush' && last != 'headslam' && Math.random() < .5) { return Math.random() < .5 ? 'crush' : 'headslam'; }
    if (c.aside > 1) { l = ['sweep', 'sweep', 'leap', 'smash']; }
    else if (c.all > 2) { l = ['sweep', 'smash', 'upper', 'pound']; }
    else { l = ['smash', 'smash', 'upper', 'pound', 'headbutt', 'backhand', 'boot', 'sweep']; }
    var p;
    do { p = l[Math.floor(Math.random() * l.length)]; } while (p == last && l.length > 1 && Math.random() < .85);
    return p;
}

function strike(clip, t) {
    last = clip; turnTo = t;
    turn(t);
    lead(true);
    ready = me.getWorld().getTotalTime() + (me.getHealth() < me.getMaxHealth() / 2 ? 0 : 3);
    anim.blendTo(clip, 2) || anim.play(clip);
}

// ---- the hand round a head: seconds, blocks ahead, to his left, height of the hand

var PATH = {
    crush: [[.3, 1.15, .1, 1.5], [.75, .85, .4, 2.15], [1.2, .75, .35, 2.0], [1.65, .85, .3, 2.05], [2.1, .9, .3, 2.05]],
    headslam: [[.3, 1.15, .1, 1.5], [.72, .85, .4, 2.15], [.85, .85, .4, 2.15], [1.0, 1.0, .25, .55], [1.06, 1.0, .25, .55], [1.3, .85, .35, 1.9], [1.5, 1.0, .25, .5], [2.1, 1.0, .1, .4]]
};
function carry(clip) {
    if (clip != hold || !held.isAlive() || distance(held) > 5) { letGo(); return; }
    var s = anim.getTick() / 20, p = PATH[clip], i = 0;
    while (i < p.length - 2 && s > p[i + 1][0]) { i++; }
    var a = p[i], b = p[i + 1], k = Math.max(0, Math.min(1, (s - a[0]) / (b[0] - a[0]))), yaw = me.getRotation() * Math.PI / 180;
    var ahead = a[1] + (b[1] - a[1]) * k, left = a[2] + (b[2] - a[2]) * k, high = a[3] + (b[3] - a[3]) * k;
    var y = Math.max(me.getY() - 1.0, me.getY() + high - held.getHeight() + .3);
    if (k > 0 && clip == 'crush' && s > 1.65) { left += (anim.getTick() % 2 ? .05 : -.05); }
    // The first moments he is drawn in, not there at once.
    var x = me.getX() - Math.sin(yaw) * ahead + Math.cos(yaw) * left, z = me.getZ() + Math.cos(yaw) * ahead + Math.sin(yaw) * left, pull = Math.min(1, .35 + Math.max(0, s - .34) * 3);
    held.setPosition(held.getX() + (x - held.getX()) * pull, held.getY() + (y - held.getY()) * pull, held.getZ() + (z - held.getZ()) * pull);
    held.setMotionX(0); held.setMotionY(0); held.setMotionZ(0);
    held.setRotation(me.getRotation() + 180);
}
function letGo() {
    var h = held; held = null; hold = '';
    if (h != null && h.isAlive() && h.getY() < me.getY()) { h.setPosition(h.getX(), me.getY() + .05, h.getZ()); }
}
function gore(o, y, n) {
    var w = me.getWorld();
    w.spawnParticle('reddust', o.getX(), y, o.getZ(), .22, .2, .22, 0, n * 2);
    crumbs('BLOCK_CRACK', o.getX(), y, o.getZ(), .15, .18, n, 152);
}

/** Pieces of a block or a thing; world.spawnParticle of the scripts loses their number and would throw every player out. */
function crumbs(kind, x, y, z, wide, speed, n, a, b) {
    var type = Java.type('net.minecraft.util.EnumParticleTypes').valueOf(kind);
    raw().field_70170_p.func_175739_a(type, x, y, z, n, wide, wide, wide, speed, Java.to(b === undefined ? [a] : [a, b], 'int[]'));
}

function animationEvent(e) {
    if (e.type != 'script') { return; }
    var a = JSON.parse(e.data)['do'];
    if (a == 'wave') { wave(); return; }
    if (a == 'ham' || a == 'chop') {
        var yaw = me.getRotation() * Math.PI / 180;
        crumbs('ITEM_CRACK', me.getX() - Math.sin(yaw) * .55, me.getY() + 1.6, me.getZ() + Math.cos(yaw) * .55, .1, .06, 9, 319, 0);
        hunger = Math.max(0, hunger - 14); rage = Math.max(0, rage - 8);
        if (me.getHealth() < me.getMaxHealth()) { me.setHealth(Math.min(me.getMaxHealth(), me.getHealth() + 8)); }
        return;
    }
    if (a == 'grab') {
        if (turnTo != null && turnTo.isAlive() && distance(turnTo) < 5) { held = turnTo; hold = e.clip; }
        return;
    }
    if (held == null) { return; }
    var h = held, strength = me.getStats().getMelee().getStrength(), fitting = prey != null && h.getUUID() == prey.getUUID();
    if (a == 'slam') {
        gore(h, me.getY() + .3, 14);
        if (!fitting) { hurt(h, strength * .6); }
        return;
    }
    if (a == 'crush') {
        letGo();
        gore(h, h.getY() + h.getHeight() * .85, 60);
        if (fitting) {
            var name = h.getName(), told = ordered, dies = told || (h.getType() != 2 || slave(h) ? slave(h) || KILL_TOWNSFOLK || pig(h) : false);
            ordered = false;
            prey = null; drop(!dies);
            if (dies) { h.damage(h.getMaxHealth() * 20 + 100); } else { me.setAttackTarget(null); h.setHealth(Math.min(h.getHealth(), 1)); push(h, 1.2, .5); }
            hunger = Math.min(100, hunger + 15);
            if (told) { bark('after', true); slain.push(name); if (!orders.length) { report(dead('')); } }
            else if (!pig(h)) {
                bark('after', true);
                if (Puppet.souls != null) { Puppet.souls.told(pup, 'You lost your temper over nothing and ' + (dies ? 'crushed the head of ' : 'nearly crushed the head of ') + name + ' with your bare hand. It is done; now you feel splendid. One short remark at most, or none.'); }
            } else { h.dropItem(me.getWorld().createItem('minecraft:porkchop', 0, 1)); hunger = 10; }
        } else { hurt(h, Math.max(strength * 2.4, h.getHealth() <= 70 ? h.getHealth() + 5 : 0)); }
    }
}
/** As a blow of his own, so that armour, factions and his count of the dead are what they always are. */
function hurt(o, n) {
    var Source = Java.type('noppes.npcs.NpcDamageSource'), r = o.getMCEntity();
    r.field_70172_ad = 0;
    r.func_70097_a(new Source('mob', raw()), n);
}
function push(o, speed, up) {
    var yaw = me.getRotation() * Math.PI / 180;
    o.setMotionX(-Math.sin(yaw) * speed); o.setMotionZ(Math.cos(yaw) * speed); o.setMotionY(up);
}

function wave() {
    var w = me.getWorld(), yaw = me.getRotation() * Math.PI / 180, ahead = last == 'leap' ? 1.4 : 2.0, x = me.getX() - Math.sin(yaw) * ahead, z = me.getZ() + Math.cos(yaw) * ahead, y = me.getY() + .15;
    w.spawnParticle('explode', x, y, z, .5, .1, .5, .05, 10);
    for (var r = 1; r < 3; r++) { for (var i = 0; i < 10 * r; i++) { var a = i * Math.PI / 5 / r; w.spawnParticle('cloud', x + Math.cos(a) * r, y, z + Math.sin(a) * r, .05, .05, .05, .02, 1); } }
}

// ---- twice a second: his belly, his temper, his company

function tick(e) {
    stature();
    if (!mind()) { return; }
    obey();
    var w = me.getWorld(), now = w.getTotalTime(), war = pup.fights(), asleep = pup.asleep();
    dress(war ? 'war' : asleep ? 'sleep' : raw().currentAnimation == 1 ? 'sit' : 'peace');
    if (war) {
        if (wasWar == 0 && prey == null) { bark('war', false); sound('rwrig:troll.roar', 1.4, .62); }
        wasWar = now;
    }
    if (prey != null && (!prey.isAlive() || now > preyUntil || distance(prey) > (ordered ? 96 : 26))) { if (ordered) { report(prey.isAlive() ? 'You did not get at ' + prey.getName() + ', who still lives. Say so honestly.' : dead(prey.getName())); } prey = null; ordered = false; drop(); }
    if (anim.getClip() != '' || held != null) { return; }
    if (!war && wasWar > 0) {
        if (now - wasWar < 15) { return; }
        wasWar = 0; nextAct = now + 60;
        if (killed > 0) { killed = 0; hunger = Math.min(100, hunger + 20); play(Math.random() < .5 ? 'laugh' : 'feast'); bark('won', false); }
        return;
    }
    if (war || prey != null) { return; }
    if (asleep) { if (now >= nextGrunt) { nextGrunt = now + 80; sound('minecraft:entity.pig.ambient', .7, .5); } return; }
    if (now % 200 < 10) { hunger = Math.max(0, Math.min(100, hunger + (raw().currentAnimation == 1 ? -8 : 2.5))); me.getStoreddata().put('hunger', hunger); }
    var watcher = w.getClosestEntity(me.getPos(), SEEN, 1);
    if (watcher == null) { return; }
    var near = w.getNearbyEntities(me.getPos(), 14, 5), low = [], pigs = [], foe = null, best = 200, lord = null, mate = null;
    for (var i = 0; i < near.length; i++) {
        var o = near[i], d = distance(o);
        if (!o.isAlive() || o.getUUID() == me.getUUID()) { continue; }
        if (o.getType() == 1) { if (pup.lord() != null && o.getUUID() == pup.lord().toString() && d < 7) { lord = o; } continue; }
        if (lowly(o)) { low.push(o); continue; }
        if (pig(o)) { pigs.push(o); continue; }
        if (Mob.isInstance(o.getMCEntity()) && o.getType() != 2) {
            if (!Ender.isInstance(o.getMCEntity()) && !PigMan.isInstance(o.getMCEntity()) && d < best && me.canSeeEntity(o)) { best = d; foe = o; }
            continue;
        }
        if (o.getType() == 2 && d < 3.2 && Puppet.soldier(o.getMCEntity()) && o.getFaction().getId() == me.getFaction().getId()) { mate = o; }
    }
    // A monster in sight is a present.
    if (foe != null && free()) { hunt(foe); return; }
    rage = Math.max(0, Math.min(100, rage + (low.length ? .25 * Math.min(3, low.length) : -.3) + (hunger > 70 ? .15 : 0) - (lord ? .15 : 0)));
    var temper = pup.temper(), wait = temper == 2 ? RAGE_EVERY / 3 : RAGE_EVERY;
    if (temper > 0 && low.length && rage > 60 && now >= nextFit && free()) {
        if (warned == 0) { warned = now; turnTo = low[0]; bark('warn', true); play('twitch'); return; }
        if (now - warned > 80 && (rage >= 85 || Math.random() < .02)) { snap(low, now, wait); return; }
    }
    if (hunger > 82 && pigs.length && free()) { prey = pigs[0]; ordered = false; preyUntil = now + 400; bark('pig', true); hunt(prey); return; }
    if (now >= nextGrunt) {
        nextGrunt = now + 140 + Math.floor(Math.random() * 200);
        var g = [['rwrig:troll.idle', .7, .55], ['minecraft:entity.pig.ambient', .9, .5], ['rwrig:warg.growl', .6, .5], ['rwrig:troll.grunt', .7, .55]][Math.floor(Math.random() * 4)];
        sound(g[0], g[1], g[2]);
    }
    if (now < nextAct || Math.abs(me.getMotionX()) + Math.abs(me.getMotionZ()) > .03) { return; }
    nextAct = now + 160 + Math.floor(Math.random() * 260);
    if (lord && !(now - (saluted[lord.getUUID()] || -99999) < 9000)) { saluted[lord.getUUID()] = now; turnTo = lord; play('salute'); bark('lord', true); return; }
    if (mate && !(now - (patted[mate.getUUID()] || -99999) < 6000)) { patted[mate.getUUID()] = now; turnTo = mate; play('pat'); bark('mate', false); return; }
    var x = Math.random();
    if (raw().currentAnimation == 1) { bark(hunger > 70 ? 'hungry' : 'eat', false); return; }
    turnTo = null;
    if (hunger > 60 || x < .55) { play(x < .3 ? 'chop' : 'feast'); bark(hunger > 70 ? 'hungry' : 'eat', false); }
    else if (x < .75) { play('twitch'); if (low.length) { turnTo = low[0]; bark('low', false); } }
    else if (x < .88) { play('laugh'); }
}

/** Taller than a door he finds no way at all: whatever size the wand gave him, only his looks take it and not the room he needs. 6 is 6, however often it is set. */
function stature() {
    var size = me.getDisplay().getSize();
    if (size > 5) { me.getDisplay().setSize(5); Rig.setScale(me, size / 5); }
}
function dead(name) { if (name) { slain.push(name); } var all = slain.join(', '); slain = []; return all + (all.indexOf(',') > 0 ? ' are' : ' is') + ' dead by your hand, as you were told. If your lord named others too, give yourself the next order at once, all of them in one: team_order "kill <name>, <name>". Else one short remark.'; }
function report(text) { if (Puppet.souls != null) { Puppet.souls.told(pup, text); } }

/**
 * "kill <name>" from his lord: whoever stands there under that name dies now, villager, beast or man. His mind alone knows only players and
 * soldiers, and would first go for wood and watch them for days. Players and names nobody near bears are left to it.
 */
function obey() {
    var task = String(pup.task()).match(/^(?:kill|fight) ([^@].*)$/);
    if (task != null) {
        var all = me.getWorld().getNearbyEntities(me.getPos(), 48, 5), names = task[1].toLowerCase().split(/ *, *| and | & /), found = [];
        for (var i = 0; i < all.length; i++) {
            var o = all[i], name = String(o.getName()).toLowerCase(), kind = String(o.getMCEntity().getClass().getSimpleName()).toLowerCase();
            if (!o.isAlive() || o.getType() == 1 || o.getUUID() == me.getUUID() || comrade(o)) { continue; }
            for (var k = 0; k < names.length; k++) { var n = names[k].replace(/^(the|all) /, ''), one = n.replace(/s$/, ''); if (n && (name == n || name == one || kind == 'entity' + one)) { found.push(o); break; } }
        }
        if (found.length) {
            var back = pup.getClass().getDeclaredMethod('serve'); back.setAccessible(true); back.invoke(pup);
            found.sort(function (a, b) { return distance(a) - distance(b); });
            orders = found.slice(0, 12); prey = null; ordered = false;
        }
    }
    while (prey == null && held == null && orders.length) {
        var next = orders.shift();
        if (!next.isAlive()) { continue; }
        prey = next; ordered = true; preyUntil = me.getWorld().getTotalTime() + 1200;
        drop(); hunt(prey);
    }
}
function comrade(o) { return o.getType() == 2 && !slave(o) && o.getFaction().getId() == me.getFaction().getId() && (Puppet.of(o.getMCEntity()) != null || Puppet.soldier(o.getMCEntity())); }

/** Nobody has sent him anywhere: only then he follows his moods. */
function free() { return pup.idle() || pup.how() == 'follow'; }

function snap(low, now, wait) {
    var best = low[0];
    for (var i = 1; i < low.length; i++) { if (distance(low[i]) < distance(best)) { best = low[i]; } }
    prey = best; ordered = false; preyUntil = now + 300; nextFit = now + wait; rage = 10; warned = 0;
    turnTo = best;
    bark('snap', true);
    play('roar');
    hunt(best);
}
function fit(t) { strike(pig(t) || Math.random() < .6 ? 'crush' : 'headslam', t); }

function slave(o) { return o.getType() == 2 && Roles.on(o.getMCEntity()); }
function pig(o) { return Pig.isInstance(o.getMCEntity()); }
/** Slaves of every kind, farmers and villagers; never a child, nobody with a soul, no soldier, no trader, no player. Cooks and butchers he loves. */
function lowly(o) {
    if (slave(o)) { return true; }
    if (o.getType() == 2 || o.getType() == 1) { return false; }
    var raw = o.getMCEntity(), c = String(raw.getClass().getName());
    if (!/(davincisvessels.*EntitySlave|tektopia\.entities\.Entity(Farmer|Lumberjack|Miner|Rancher|Nitwit|Nomad|Blacksmith)|mca\.entity\.EntityVillagerMCA|entity\.passive\.EntityVillager)$/.test(c)) { return false; }
    return !raw.func_70631_g_();
}

function kill(e) { killed++; rage = Math.max(0, rage - 20); }

function damaged(e) {
    rage = Math.min(100, rage + 4);
    var d = me.getStoreddata(), left = me.getHealth() - e.damage;
    if (left > me.getMaxHealth() * .9) { d.remove('mad'); }
    if (d.has('mad') || left > me.getMaxHealth() * .5 || left <= 0 || held != null) { return; }
    d.put('mad', 1);
    turnTo = null;
    play('roar');
}
function died(e) { lead(false); letGo(); prey = null; orders = []; ordered = false; mode = ''; }

function dress(m) {
    if (m == mode) { return; }
    mode = m;
    Rig.bind(me, 'idle', m == 'war' ? 'guard' : m == 'peace' ? 'idle' : m);
    Rig.bind(me, 'walk', m == 'war' ? 'run' : 'walk');
}
function play(clip) { lead(true); anim.blendTo(clip, 4) || anim.play(clip); }
function sound(s, volume, pitch) { me.getWorld().playSoundAt(me.getPos(), s, volume, pitch); }
function bark(what, always) {
    var now = me.getWorld().getTotalTime();
    if (!always && (now < nextBark || me.getWorld().getClosestEntity(me.getPos(), 14, 1) == null)) { return; }
    nextBark = now + (pup.temper() == 0 ? 2400 : 900) + Math.floor(Math.random() * 500);
    var l = SAY[what];
    pup.say(l[Math.floor(Math.random() * l.length)]);
}

function crowd() {
    var near = me.getWorld().getNearbyEntities(me.getPos(), 4, 5), yaw = me.getRotation() * Math.PI / 180, all = 0, aside = 0;
    for (var i = 0; i < near.length; i++) {
        var o = near[i], x = o.getX() - me.getX(), z = o.getZ() - me.getZ(), far = Math.sqrt(x * x + z * z);
        if (far > 4 || !o.isAlive() || !enemy(o)) { continue; }
        all++;
        if (z * Math.cos(yaw) - x * Math.sin(yaw) < far * .3) { aside++; }
    }
    return { all: all, aside: aside };
}
/** Whoever of his own side is after him forgets it. */
function calm() {
    var near = me.getWorld().getNearbyEntities(me.getPos(), 24, 2);
    for (var i = 0; i < near.length; i++) {
        var r = near[i].getMCEntity();
        if (near[i].getUUID() != me.getUUID() && own(near[i]) && (r.func_70638_az() == raw() || r.func_70643_av() == raw())) { r.func_70624_b(null); r.func_70604_c(null); }
    }
}
function own(o) {
    if (o.getType() != 2 || prey != null && o.getUUID() == prey.getUUID()) { return false; }
    return o.getFaction().getId() == me.getFaction().getId() && !o.getFaction().hostileToNpc(me);
}
function enemy(o) {
    if (o.getUUID() == me.getUUID()) { return false; }
    if (o.getType() == 1) { return me.getFaction().playerStatus(o) < 0; }
    if (o.getType() == 2) { return o.getFaction().getId() != me.getFaction().getId() && (me.getFaction().hostileToNpc(o) || o.getFaction().hostileToNpc(me)); }
    return Mob.isInstance(o.getMCEntity());
}
function distance(o) { var x = o.getX() - me.getX(), z = o.getZ() - me.getZ(); return Math.sqrt(x * x + z * z); }
function turn(o) { me.setRotation(Math.atan2(o.getZ() - me.getZ(), o.getX() - me.getX()) * 180 / Math.PI - 90); }
