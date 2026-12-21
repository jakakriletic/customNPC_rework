// M4.11.1 live safety fixture. Controller-only, dev dedicated server, one fixed scene.
// Positions are reset ONLY before each 0/1/0 window. No movement/healing during a window.
var API = Java.type('noppes.npcs.api.NpcAPI').Instance();
var Log = Java.type('noppes.npcs.LogWriter');
var S = Java.type('noppes.npcs.CustomNpcs');
var RCon = Java.type('net.minecraft.network.rcon.RConConsoleSource');
var Pos = Java.type('net.minecraft.util.math.BlockPos');
var Box = Java.type('net.minecraft.util.math.AxisAlignedBB');
var Point = Java.type('net.minecraft.pathfinding.PathPoint');
var Walk = Java.type('net.minecraft.pathfinding.WalkNodeProcessor');
var RwWalk = Java.type('noppes.npcs.rework.nav.RwWalkNodeProcessor');
var D = Java.type('noppes.npcs.rework.nav.PathDiagonal');
var Soft = Java.type('noppes.npcs.rework.nav.PathFollowSoft');
var names = ['flat', 'corner', 'fence', 'danger', 'narrow', 'wideNarrow', 'wideFlat'];
var actors = [], baseline = {}, age = 0, pass = -1, elapsed = 0, checks = 0, failed = 0, done = false;
var terrain = null, world = null;
function check(key, ok, detail) {
    checks++; if (!ok) { failed++; }
    Log.info('DIAGONAL CHECK i=' + checks + ' key=' + key + ' ok=' + (ok ? 1 : 0) + ' detail=' + detail);
}
function command(text) {
    var r = new RCon(S.Server); S.Server.getCommandManager().executeCommand(r, text);
    return String(r.getLogContents());
}
function signature(p) {
    var out = [];
    if (p !== null) { for (var i = 0; i < p.getCurrentPathLength(); i++) {
        var q = p.getPathPointFromIndex(i); out.push(q.x + ',' + q.y + ',' + q.z);
    } }
    return out.join(';');
}
function terrainSignature() {
    // Include air, support, wall and ceiling cells of every fixture, not just its markers.
    var h = new (Java.type('java.util.zip.CRC32'))();
    for (var i = 0; i < names.length; i++) {
        var x = -72 + i * 24;
        for (var bx = x - 5; bx <= x + 14; bx++) {
            for (var y = 3; y <= 10; y++) { for (var z = -6; z <= 15; z++) {
                var b = String(world.getBlockState(new Pos(bx,y,z)));
                h.update(new (Java.type('java.lang.String'))(b).getBytes('UTF-8'));
            } }
        }
    }
    return String(h.getValue());
}
function setup(npc) {
    world = npc.getMCEntity().world;
    for (var i = 0; i < names.length; i++) {
        var x = -72 + i * 24, name = names[i], throat = name === 'narrow' || name === 'wideNarrow';
        command('fill ' + (x-5) + ' 3 -6 ' + (x+14) + ' 3 15 minecraft:stone');
        command('fill ' + (x-5) + ' 4 -6 ' + (x+14) + ' 10 15 minecraft:air');
        if (name === 'corner') {
            command('fill ' + (x+1) + ' 4 0 ' + (x+1) + ' 7 0 minecraft:stone');
            command('fill ' + x + ' 4 1 ' + x + ' 7 1 minecraft:stone');
        } else if (name === 'fence') { command('setblock ' + (x+1) + ' 4 0 minecraft:oak_fence');
        } else if (name === 'danger') { command('setblock ' + (x+1) + ' 3 0 minecraft:magma');
        } else if (throat) {
            command('fill ' + x + ' 4 0 ' + x + ' 10 8 minecraft:stone');
            command('fill ' + (x+2) + ' 4 0 ' + (x+2) + ' 10 8 minecraft:stone');
        }
        var sx = x + (throat ? 1.5 : 0.5), sz = throat ? -3.5 : 0.5;
        var n = API.spawnNPC(world, sx, 4, sz);
        n.setName('DIAG_' + name); n.setHome(sx,4,sz); n.getAi().setMovingType(0);
        n.getAi().setInteractWithNPCs(false); n.getAi().setStopOnInteract(false);
        if (name.indexOf('wide') === 0) { n.getDisplay().setSize(12); }
        n.getMCEntity().updateHitbox();
        actors.push({name:name, n:n, x:x, sx:sx, sz:sz, gx:throat ? sx : x+8.5, gz:throat ? 12.5 : 8.5});
        check('fixture-' + name, String(n.getMCEntity().getNavigator().getClass().getName()) ===
            'noppes.npcs.rework.nav.RwPathNavigateGround', n.getMCEntity().getNavigator().getClass().getName());
    }
    command('rwdiag chunks on 1');
    terrain = terrainSignature();
}
function begin() {
    pass++; elapsed = 0;
    var mode = pass === 1 ? 1 : 0;
    command('rwpath diagonala ' + mode);
    check('p'+pass+'-mode', D.mode() === mode && Soft.mode() === 1, 'diagonal='+D.mode()+' soft='+Soft.mode());
    check('p'+pass+'-terrain-before', terrainSignature() === terrain, terrain);
    for (var i = 0; i < actors.length; i++) {
        var a = actors[i], mc = a.n.getMCEntity();
        mc.getNavigator().clearPath();
        a.n.setPosition(a.sx,4,a.sz); a.n.setMotionX(0); a.n.setMotionY(0); a.n.setMotionZ(0);
        a.hp = a.n.getHealth(); a.samples = 0; a.badBox = 0; a.badDanger = 0; a.badDiagonal = 0;
        a.diagonals = 0; a.maxStep = 0; a.last = [a.sx,a.sz]; a.arrived = false; a.inThroat = false;
    }
}
// Independent oracle: sample the FULL moving hitbox at 1/8 block increments for
// every diagonal edge returned by the real navigator, checking world collisions
// and vanilla/Forge path types. This does not call production safeDiagonal.
function validate(a, path) {
    if (path === null || pass !== 1) { return; }
    var mc = a.n.getMCEntity(), proc = new Walk(); proc.init(world,mc);
    try { for (var i = 1; i < path.getCurrentPathLength(); i++) {
        var u = path.getPathPointFromIndex(i-1), v = path.getPathPointFromIndex(i);
        if (u.x === v.x || u.z === v.z) { continue; }
        a.diagonals++;
        var offset = Math.floor(Number(mc.width) + 1) * 0.5, half = Number(mc.width)/2;
        for (var t = 0; t <= 8; t++) {
            var x = u.x + offset + (v.x-u.x)*t/8, z = u.z + offset + (v.z-u.z)*t/8;
            var y = u.y + (v.y-u.y)*t/8;
            var box = new Box(x-half+1e-6,y+1e-6,z-half+1e-6,x+half-1e-6,y+mc.height-1e-6,z+half-1e-6);
            if (!world.getCollisionBoxes(mc,box).isEmpty()) { a.badDiagonal++; }
            for (var bx = Math.floor(box.minX); bx <= Math.floor(box.maxX); bx++) {
                for (var bz = Math.floor(box.minZ); bz <= Math.floor(box.maxZ); bz++) {
                    var type = proc.getPathNodeType(world,bx,Math.floor(y),bz,mc,1,1,1,false,true);
                    if (String(type) !== 'WALKABLE' || Number(mc.getPathPriority(type)) !== 0) { a.badDiagonal++; }
                }
            }
        }
    } } finally { proc.postProcess(); }
}
function startPaths() {
    for (var i = 0; i < actors.length; i++) {
        var a = actors[i], mc = a.n.getMCEntity(), nav = mc.getNavigator();
        check('p'+pass+'-'+a.name+'-size', a.name.indexOf('wide') === 0 ? mc.width > 1.4 : mc.width < 1,
            'width='+mc.width+' height='+mc.height);
        var p = nav.getPathToPos(new Pos(a.gx,4,a.gz)), sig = signature(p);
        if (pass === 0) { baseline[a.name] = sig; }
        if (pass === 2) { check('roundtrip-'+a.name, sig === baseline[a.name], sig); }
        validate(a,p);
        Log.info('DIAGONAL PATH pass='+pass+' name='+a.name+' points='+sig);
        if (a.name === 'flat' || a.name === 'wideFlat' || a.name === 'narrow') {
            check('p'+pass+'-'+a.name+'-path', p !== null, sig);
        }
        // Local graph test in the actual fixed world; factory configures the same
        // processor used by AI. Cardinal/diagonal assertions don't rely on arrival.
        if (a.name === 'flat' || a.name === 'corner' || a.name === 'fence' || a.name === 'danger') {
            var proc = new RwWalk(); proc.setCanEnterDoors(true);
            D.finder(proc,true).findPath(world,mc,new Pos(a.gx,4,a.gz),32);
            proc.init(world,mc);
            try {
                var from = proc.getStart(), values = Java.to(new Array(32).fill(null),'net.minecraft.pathfinding.PathPoint[]');
                var count = proc.findPathOptions(values,from,new Point(a.x+8,4,8),32), northeast = false;
                for (var j = 0; j < count; j++) { if (values[j].x === from.x+1 && values[j].z === from.z+1) { northeast = true; } }
                check('p'+pass+'-'+a.name+'-local-edge', northeast === (pass === 1 && a.name === 'flat'), 'edge='+northeast);
            } finally { proc.postProcess(); }
        }
        a.n.navigateTo(a.gx,4,a.gz,1);
    }
}
function sample() {
    for (var i = 0; i < actors.length; i++) {
        var a = actors[i], mc = a.n.getMCEntity(), x = a.n.getX(), z = a.n.getZ();
        a.samples++;
        if (!world.getCollisionBoxes(mc,mc.getEntityBoundingBox().grow(-1e-5)).isEmpty()) { a.badBox++; }
        if (a.name === 'danger' && Math.floor(x) === a.x+1 && Math.floor(z) === 0) { a.badDanger++; }
        a.maxStep = Math.max(a.maxStep,Math.sqrt(Math.pow(x-a.last[0],2)+Math.pow(z-a.last[1],2)));
        a.last = [x,z];
        if (z > 0.5 && z < 8.5 && x > a.x+1 && x < a.x+2) { a.inThroat = true; }
        if (Math.sqrt(Math.pow(x-a.gx,2)+Math.pow(z-a.gz,2)) < 1.5) { a.arrived = true; }
        validate(a,mc.getNavigator().getPath());
        if (!a.arrived) { a.n.navigateTo(a.gx,4,a.gz,1); }
    }
}
function finish() {
    for (var i = 0; i < actors.length; i++) {
        var a = actors[i], key = 'p'+pass+'-'+a.name;
        check(key+'-sampled', a.samples === 40, a.samples);
        check(key+'-no-collision', a.badBox === 0, a.badBox);
        check(key+'-no-damage', a.n.getHealth() === a.hp && a.badDanger === 0, a.n.getHealth()+'/'+a.hp);
        check(key+'-no-jump', isFinite(a.maxStep) && a.maxStep <= 6, a.maxStep);
        if (pass === 1) { check(key+'-safe-edges', a.badDiagonal === 0, 'edges='+a.diagonals+' violations='+a.badDiagonal); }
        if (a.name === 'flat' || a.name === 'wideFlat' || a.name === 'narrow') { check(key+'-arrived', a.arrived, a.last); }
        if (a.name === 'narrow') { check(key+'-used-throat', a.inThroat, a.inThroat); }
        if (a.name === 'wideNarrow') { check(key+'-no-throat-shortcut', !a.inThroat, a.inThroat); }
        if (pass === 1 && (a.name === 'flat' || a.name === 'wideFlat')) { check(key+'-used-diagonals', a.diagonals > 0, a.diagonals); }
        Log.info('DIAGONAL METRIC pass='+pass+' name='+a.name+' arrived='+a.arrived+' diagonals='+a.diagonals+' x='+a.last[0]+' z='+a.last[1]);
        a.n.getMCEntity().getNavigator().clearPath();
    }
    check('p'+pass+'-terrain-after', terrainSignature() === terrain, terrain);
    if (pass === 2) {
        done = true;
        Log.info('DIAGONAL DONE passes=3 checks='+checks+' failed='+failed+' terrain='+terrain);
    } else { begin(); }
}
function tick(e) {
    if (done) { return; }
    age += 10;
    if (age === 20) { setup(e.npc); begin(); return; }
    if (pass < 0) { return; }
    elapsed += 10;
    if (elapsed === 20) { startPaths(); return; }
    if (elapsed > 20 && elapsed <= 420) { sample(); }
    if (elapsed === 420) { finish(); }
}
