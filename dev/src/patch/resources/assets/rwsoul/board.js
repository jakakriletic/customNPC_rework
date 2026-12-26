// The words an architect draws with. x east, z south, y up; y 0 is where feet stand in the middle of the area. Everything lands on the board through one door.
(function (G) {
    var door = G.__op;
    function raw(w, a, b, c, d, e, f, g) {
        try { return door.op(w, a, b, c, d, e, f, g); } catch (x) { throw new Error(x && x.getMessage ? String(x.getMessage()) : String(x)); }
    }
    var fl = Math.floor, seed = 7;
    function def(n, f) { Object.defineProperty(G, n, { value: f, writable: false, configurable: false }); }
    function rnd(n) { seed = (seed * 16807) % 2147483647; var r = (seed - 1) / 2147483646; return n === undefined ? r : fl(r * n); }
    function pick(b) { return typeof b === 'function' ? b() : b; }
    /** mix({cobblestone: 5, stone: 2}) or mix('a', 'b'): another one of them each time. */
    function mix(o) {
        var k = [], w = [], n = 0;
        if (typeof o === 'string') { for (var i = 0; i < arguments.length; i++) { k.push(arguments[i]); w.push(1); n++; } } else { for (var q in o) { k.push(q); w.push(o[q]); n += o[q]; } }
        return function () { var r = rnd() * n; for (var i = 0; i < k.length; i++) { r -= w[i]; if (r < 0) { return k[i]; } } return k[k.length - 1]; };
    }
    function set(x, y, z, b) { b = pick(b); if (b === null || b === undefined) { return; } raw('set', x, y, z, b); }
    function fill(x0, y0, z0, x1, y1, z1, b) {
        if (typeof b !== 'function') { raw('fill', x0, y0, z0, x1, y1, z1, b); return; }
        for (var y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) { for (var x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) { for (var z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) { set(x, y, z, b); } } }
    }
    function clear(x0, y0, z0, x1, y1, z1) { raw('fill', x0, y0, z0, x1 === undefined ? x0 : x1, y1 === undefined ? y0 : y1, z1 === undefined ? z0 : z1, 'air'); }
    function erase(x, y, z) { raw('erase', x, y, z); }
    /** Four walls without floor and ceiling. */
    function walls(x0, y0, z0, x1, y1, z1, b) { fill(x0, y0, z0, x1, y1, z0, b); fill(x0, y0, z1, x1, y1, z1, b); fill(x0, y0, z0, x0, y1, z1, b); fill(x1, y0, z0, x1, y1, z1, b); }
    function line(x0, y0, z0, x1, y1, z1, b) { var n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0), Math.abs(z1 - z0)); for (var i = 0; i <= n; i++) { var t = n ? i / n : 0; set(Math.round(x0 + (x1 - x0) * t), Math.round(y0 + (y1 - y0) * t), Math.round(z0 + (z1 - z0) * t), b); } }
    function round(cx, cz, r, f) { for (var x = -Math.ceil(r); x <= Math.ceil(r); x++) { for (var z = -Math.ceil(r); z <= Math.ceil(r); z++) { if (x * x + z * z <= (r + 0.35) * (r + 0.35)) { f(cx + x, cz + z, Math.sqrt(x * x + z * z)); } } } }
    function disc(cx, y, cz, r, b) { round(cx, cz, r, function (x, z) { set(x, y, z, b); }); }
    /** A round wall h blocks high; {solid: true} fills it. */
    function cylinder(cx, y, cz, r, h, b, o) {
        var solid = o && o.solid;
        round(cx, cz, r, function (x, z) {
            var edge = false;
            [[1, 0], [-1, 0], [0, 1], [0, -1]].forEach(function (d) { var a = x + d[0] - cx, c = z + d[1] - cz; if (a * a + c * c > (r + 0.35) * (r + 0.35)) { edge = true; } });
            if (solid || edge) { fill(x, y, z, x, y + h - 1, z, b); }
        });
    }
    function cone(cx, y, cz, r, h, b) { for (var i = 0; i < h; i++) { var q = r * (1 - i / h); cylinder(cx, y + i, cz, Math.max(0, q), 1, b); if (r / h > 1) { cylinder(cx, y + i, cz, Math.max(0, q - 1), 1, b); } } }
    function dome(cx, y, cz, r, b) { for (var i = 0; i <= r; i++) { var q = Math.sqrt(r * r - i * i), n = i < r ? Math.sqrt(Math.max(0, r * r - (i + 1) * (i + 1))) : 0; round(cx, cz, q, function (x, z, d) { if (d >= n - 0.9 || i === fl(r)) { set(x, y + i, z, b); } }); } }

    // ---- the land
    function g(x, z) { return raw('g', x, z); }
    function wet(x, z) { return raw('wet', x, z); }
    function built(x, z) { return raw('built', x, z); }
    function tree(x, z) { return raw('tree', x, z); }
    function at(x, y, z) { return String(raw('at', x, y, z)); }
    /** Something stands there; a field or a path does not count. */
    function taken(x, z) { return built(x, z) && !(/^(farmland|grass_path|gravel|dirt|grass|sand|water|flowing_water)$/.test(at(x, g(x, z) - 1, z)) && !/planks|stairs|slab|fence|wall|stone|door|log|glass|wool|brick/.test(at(x, g(x, z), z))); }
    /** Like g, but the bottom where there is water: whatever stands there has to reach it. */
    function deep(x, z) { var y = g(x, z); if (wet(x, z)) { for (var i = 0; i < 14 && /water/.test(at(x, y - 1, z)); i++) { y--; } } return y; }
    /** {low, high, mid} of the ground under a rectangle. */
    function level(x0, z0, x1, z1) { var a = []; for (var x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) { for (var z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) { a.push(g(x, z)); } } a.sort(function (p, q) { return p - q; }); return { low: a[0], high: a[a.length - 1], mid: a[a.length >> 1] }; }
    var houses = JSON.parse(raw('houses')).map(function (h) { return { x0: h[0], z0: h[1], x1: h[2], z1: h[3], floor: h[4], top: h[5] }; });
    /** From y-1 down to the ground under a rectangle; only what shows at the rim is of b, inside it is earth. */
    function foundation(x0, z0, x1, z1, y, b) { for (var x = x0; x <= x1; x++) { for (var z = z0; z <= z1; z++) { for (var k = y - 1; k >= deep(x, z) - 1; k--) { set(x, k, z, x === x0 || x === x1 || z === z0 || z === z1 ? b : 'dirt'); } } } }
    function lot(name, kind) { raw('lot', String(name), kind === undefined ? 'house' : String(kind)); }
    function print() { raw('print', Array.prototype.slice.call(arguments).map(function (a) { return typeof a === 'object' ? JSON.stringify(a) : String(a); }).join(' ')); }

    // ---- directions and things with a side
    var D = { north: [0, -1], south: [0, 1], east: [1, 0], west: [-1, 0] }, OPP = { north: 'south', south: 'north', east: 'west', west: 'east' }, SIDES = ['north', 'east', 'south', 'west'];
    function dir(f) { var s = { n: 'north', s: 'south', e: 'east', w: 'west' }[f] || f; if (!D[s]) { throw new Error("a side is north, south, east or west, not '" + f + "'"); } return s; }
    function right(f) { return SIDES[(SIDES.indexOf(dir(f)) + 1) % 4]; }
    function stem(w) { return String(w).replace(/_(planks|stairs|slab|log)$/, ''); }
    var STAIRS = { stonebrick: 'stone_brick', stone_bricks: 'stone_brick', bricks: 'brick', brick_block: 'brick', cobble: 'cobblestone', quartz_block: 'quartz', nether_bricks: 'nether_brick' }, SLABS = { stonebrick: 'stone_brick', stone_bricks: 'stone_brick', bricks: 'brick', brick_block: 'brick', cobble: 'cobblestone', quartz_block: 'quartz' };
    var WOODS = { oak: 1, spruce: 1, birch: 1, jungle: 1, acacia: 1, dark_oak: 1 };
    /** Stairs whose high side is towards f. Material: a wood, cobblestone, stone_brick, brick, sandstone, quartz, nether_brick. */
    function stairs(x, y, z, m, f, upside) { m = stem(m); set(x, y, z, (STAIRS[m] || m) + '_stairs[facing=' + dir(f) + ',half=' + (upside ? 'top' : 'bottom') + ']'); }
    function slab(x, y, z, m, top) { m = stem(m); set(x, y, z, (SLABS[m] || m) + '_slab[half=' + (top ? 'top' : 'bottom') + ']'); }
    function slabOf(m, top) { m = stem(m); return (SLABS[m] || m) + '_slab[half=' + (top ? 'top' : 'bottom') + ']'; }
    function full(m) { m = stem(m); return WOODS[m] ? m + '_planks' : { stone_brick: 'stonebrick', brick: 'brick_block', quartz: 'quartz_block', nether_brick: 'nether_brick' }[m] || m; }
    function log(w, axis) { return stem(w) + '_log[axis=' + (axis || 'y') + ']'; }
    /** A door in a wall; f is the side one comes from. Both halves and the room are cut into the wall. */
    function doorway(x, y, z, f, w, hinge) { f = dir(f); var d = (w || 'oak') + '_door[facing=' + OPP[f] + ',hinge=' + (hinge || 'left'); set(x, y, z, d + ',half=lower]'); set(x, y + 1, z, d + ',half=upper]'); }
    function doubleDoor(x, y, z, f, w) { f = dir(f); var r = D[right(f)]; doorway(x, y, z, f, w, 'right'); doorway(x + r[0], y, z + r[1], f, w, 'left'); }
    /** On a wall: f is the way it looks, so the wall is behind it. 'up' stands on the ground. */
    function torch(x, y, z, f) { set(x, y, z, 'torch[facing=' + (f === undefined || f === 'up' ? 'up' : dir(f)) + ']'); }
    function ladder(x, y0, z, y1, f) { for (var y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) { set(x, y, z, 'ladder[facing=' + dir(f) + ']'); } }
    function bed(x, y, z, f, c) { f = dir(f); set(x, y, z, 'bed[facing=' + f + ',part=foot]'); set(x + D[f][0], y, z + D[f][1], 'bed[facing=' + f + ',part=head]'); }
    /** A trapdoor flat against the wall it hangs on; f is the way it looks. */
    function shutter(x, y, z, f) { set(x, y, z, 'trapdoor[facing=' + dir(f) + ',open=true]'); }

    // ---- roofs; y is the height of the eaves
    function gableRoof(x0, z0, x1, z1, y, o) {
        o = o || {};
        var m = o.material || 'spruce', over = o.over === undefined ? 1 : o.over, along = o.axis || (x1 - x0 >= z1 - z0 ? 'x' : 'z'), ax = along === 'x', a0 = (ax ? x0 : z0) - over, a1 = (ax ? x1 : z1) + over, b0 = (ax ? z0 : x0) - 1, b1 = (ax ? z1 : x1) + 1, h = 0;
        while (b0 + h <= b1 - h) {
            var p = b0 + h, q = b1 - h;
            for (var a = a0; a <= a1; a++) {
                var e = (a === a0 || a === a1) && o.edge ? o.edge : m;
                if (p === q) { if (ax) { slab(a, y + h, p, e); } else { slab(p, y + h, a, e); } if (o.ridge) { set(ax ? a : p, y + h, ax ? p : a, o.ridge); } continue; }
                stairs(ax ? a : p, y + h, ax ? p : a, e, ax ? 'south' : 'east'); stairs(ax ? a : q, y + h, ax ? q : a, e, ax ? 'north' : 'west');
                // Closed from below, so that no light falls through.
                if (h > 0 && a > a0 && a < a1) { set(ax ? a : p, y + h - 1, ax ? p : a, full(m)); set(ax ? a : q, y + h - 1, ax ? q : a, full(m)); }
            }
            if (o.gable && q - p > 1) { [ax ? x0 : z0, ax ? x1 : z1].forEach(function (a) { for (var b = p + 1; b < q; b++) { set(ax ? a : b, y + h, ax ? b : a, o.gable); } }); }
            h++;
        }
        return y + h - 1;
    }
    function hipRoof(x0, z0, x1, z1, y, o) {
        o = o || {};
        var m = o.material || 'spruce', over = o.over === undefined ? 1 : o.over, h = 0;
        x0 -= over; z0 -= over; x1 += over; z1 += over;
        while (x0 + h <= x1 - h && z0 + h <= z1 - h) {
            var a0 = x0 + h, a1 = x1 - h, b0 = z0 + h, b1 = z1 - h, x, z;
            if (a0 === a1 || b0 === b1) { for (x = a0; x <= a1; x++) { for (z = b0; z <= b1; z++) { slab(x, y + h, z, m); } } h++; break; }
            for (x = a0; x <= a1; x++) { stairs(x, y + h, b0, m, 'south'); stairs(x, y + h, b1, m, 'north'); }
            for (z = b0 + 1; z < b1; z++) { stairs(a0, y + h, z, m, 'east'); stairs(a1, y + h, z, m, 'west'); }
            // Corners read better as blocks of the full kind only from below.
            if (h > 0) { walls(a0, y + h - 1, b0, a1, y + h - 1, b1, full(m)); }
            h++;
        }
        return y + h - 1;
    }

    // ---- lines over the land
    /** Cells from point to point, each with a side in common with the next. */
    function along(pts, closed) {
        var out = [], n = closed ? pts.length : pts.length - 1;
        for (var i = 0; i < n; i++) {
            var a = pts[i], b = pts[(i + 1) % pts.length], x = Math.round(a[0]), z = Math.round(a[1]), ex = Math.round(b[0]), ez = Math.round(b[1]), dx = Math.abs(ex - x), dz = Math.abs(ez - z), sx = ex > x ? 1 : -1, sz = ez > z ? 1 : -1, ix = 0, iz = 0;
            out.push([x, z]);
            while (ix < dx || iz < dz) { if ((1 + 2 * ix) * dz < (1 + 2 * iz) * dx) { x += sx; ix++; } else { z += sz; iz++; } out.push([x, z]); }
        }
        var clean = [];
        out.forEach(function (p) { var l = clean[clean.length - 1]; if (!l || l[0] !== p[0] || l[1] !== p[1]) { clean.push(p); } });
        if (closed && clean.length > 1 && clean[0][0] === clean[clean.length - 1][0] && clean[0][1] === clean[clean.length - 1][1]) { clean.pop(); }
        return clean;
    }
    function inside(pts, x, z) { var c = false; for (var i = 0, j = pts.length - 1; i < pts.length; j = i++) { var a = pts[i], b = pts[j]; if ((a[1] > z) !== (b[1] > z) && x < (b[0] - a[0]) * (z - a[1]) / (b[1] - a[1]) + a[0]) { c = !c; } } return c; }
    /** Where a wall round everything people have built (or round given boxes) runs best: an eight-sided ring, every side moved out to where there is least water, slope and wood. */
    function ring(margin, o) {
        o = o || {};
        margin = margin || 8;
        var hs = o.around || houses;
        if (!hs.length) { throw new Error('nothing is built here to put a ring around; give points yourself'); }
        var x0 = 999, z0 = 999, x1 = -999, z1 = -999;
        hs.forEach(function (h) { x0 = Math.min(x0, h.x0); z0 = Math.min(z0, h.z0); x1 = Math.max(x1, h.x1); z1 = Math.max(z1, h.z1); });
        var R = -raw('limit') + 6, lim = function (v) { return Math.max(R, Math.min(-R, v)); };
        function cost(horizontal, k, a, b) { var s = 0, last = null; for (var i = a; i <= b; i += 2) { var x = horizontal ? i : k, z = horizontal ? k : i, h = g(x, z); s += (wet(x, z) ? 5 : 0) + (built(x, z) ? 20 : 0) + (tree(x, z) ? 1 : 0) + (last === null ? 0 : Math.abs(h - last) * 1.5); last = h; } return s; }
        function best(horizontal, k, step, a, b) { var low = 1e9, at = k; for (var i = 0; i <= 10; i++) { var q = lim(k + step * i), c = cost(horizontal, q, a, b) + i * 0.8; if (c < low) { low = c; at = q; } } return at; }
        x0 = lim(x0 - margin); z0 = lim(z0 - margin); x1 = lim(x1 + margin); z1 = lim(z1 + margin);
        var n = best(true, z0, -1, x0, x1), s = best(true, z1, 1, x0, x1), w = best(false, x0, -1, z0, z1), e = best(false, x1, 1, z0, z1), c = Math.max(3, Math.min(o.corner === undefined ? 9 : o.corner, fl((e - w) / 4), fl((s - n) / 4)));
        return [[w + c, n], [e - c, n], [e, n + c], [e, s - c], [e - c, s], [w + c, s], [w, s - c], [w, n + c]];
    }
    /** The middle of every long straight side of a ring, with the way out: good for gates. [{x, z, out, length}] */
    function sides(pts) { var r = []; for (var i = 0; i < pts.length; i++) { var a = pts[i], b = pts[(i + 1) % pts.length]; if (a[0] !== b[0] && a[1] !== b[1]) { continue; } var mx = fl((a[0] + b[0]) / 2), mz = fl((a[1] + b[1]) / 2), len = Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]); r.push({ x: mx, z: mz, length: len, out: a[1] === b[1] ? (inside(pts, mx + 0.5, mz + 2.5) ? 'north' : 'south') : inside(pts, mx + 2.5, mz + 0.5) ? 'west' : 'east' }); } return r; }

    /** The top line of a wall over uneven ground: at least h above it, never more than a step at a time. */
    function crest(cells, h, closed) {
        var n = cells.length, t = [], i, k;
        for (i = 0; i < n; i++) { var m = -999; for (k = -2; k <= 2; k++) { var j = closed ? (i + k + n) % n : Math.max(0, Math.min(n - 1, i + k)); m = Math.max(m, g(cells[j][0], cells[j][1])); } t.push(m + h); }
        for (var pass = 0; pass < 3; pass++) { for (i = closed ? 0 : 1; i < n; i++) { t[i] = Math.max(t[i], t[(i - 1 + n) % n] - 1); } for (i = n - (closed ? 1 : 2); i >= 0; i--) { t[i] = Math.max(t[i], t[(i + 1) % n] - 1); } }
        // One little step up and down again is no step.
        for (i = 0; i < n; i++) { var p = closed || i > 0 ? t[(i - 1 + n) % n] : t[i], q = closed || i < n - 1 ? t[(i + 1) % n] : t[i]; if (p === q && t[i] === p - 1) { t[i] = p; } }
        return t;
    }
    function near(m, x, z, r) { var b = null, l = 1e9; for (var i = -r; i <= r; i++) { for (var j = -r; j <= r; j++) { var v = m[(x + i) + ',' + (z + j)]; if (v !== undefined && i * i + j * j < l) { l = i * i + j * j; b = v; } } } return b === null ? null : { i: b, d: Math.sqrt(l) }; }

    /**
     * A wall over the land along points (a closed ring by default). {type: 'wood'|'stone', wood, stone, height, walk: true, lamps: true, closed: true, name}
     * wood: a palisade of pointed trunks with buttresses, a walk for the guard inside and ladders up. stone: two thick, with merlons.
     */
    function wall(pts, o) {
        o = o || {};
        var closed = o.closed !== false, stone = o.type === 'stone', w = o.wood || 'spruce', h = o.height || (stone ? 6 : 5), cells = along(pts, closed), t = crest(cells, h, closed), idx = {}, i, walk = o.walk !== false && closed, lamps = o.lamps !== false, body = o.stone ? pick0(o.stone) : mix({ stonebrick: 6, cobblestone: 3, andesite: 1, mossy_stone_bricks: 1 });
        function pick0(s) { return s; }
        lot(o.name || (stone ? 'Obzidje' : 'Palisada'), 'wall');
        cells.forEach(function (c, i) { idx[c[0] + ',' + c[1]] = i; });
        var reach = stone ? 4 : 2, band = [];
        if (walk) {
            var seen = {};
            cells.forEach(function (c) { for (var a = -reach; a <= reach; a++) { for (var b = -reach; b <= reach; b++) { var x = c[0] + a, z = c[1] + b, k = x + ',' + z; if (seen[k] || idx[k] !== undefined || !inside(pts, x + 0.01, z + 0.01)) { continue; } seen[k] = 1; var n = near(idx, x, z, reach); if (n && n.d <= reach + 0.3) { band.push([x, z, n.i, n.d]); } } } });
        }
        for (i = 0; i < cells.length; i++) {
            var x = cells[i][0], z = cells[i][1], b = deep(x, z), sharp = i % 2 === 0;
            if (taken(x, z)) { continue; }
            if (stone) {
                for (var y = b - 1; y <= t[i]; y++) { set(x, y, z, y === t[i] ? full('stone_brick') : body); }
                if (i % 3 !== 2) { set(x, t[i] + 1, z, i % 3 === 0 ? full('stone_brick') : 'cobblestone_wall'); }
            } else {
                for (var y2 = b - 1; y2 <= t[i] + (sharp ? 1 : 0); y2++) { set(x, y2, z, log(w)); }
                if (sharp) { set(x, t[i] + 2, z, w + '_fence'); }
            }
        }
        if (!walk) { return { cells: cells, top: t }; }
        // The guard walks two below the points and looks over them.
        var drop = stone ? 1 : 1, posts = {};
        band.forEach(function (c) {
            var x = c[0], z = c[1], y = t[c[2]] - drop, i = c[2], b = deep(x, z);
            if (taken(x, z)) { return; }
            if (stone) {
                if (c[3] < 1.5) { for (var q = b - 1; q < y; q++) { set(x, q, z, body); } set(x, y, z, full('stone_brick')); return; }
                if (c[3] < 3.2) { set(x, y, z, c[3] < 2.3 ? full('stone_brick') : slabOf('stone_brick', true)); if (c[3] > 2.3 && i % 5 === 0) { for (var q2 = b - 1; q2 < y; q2++) { set(x, q2, z, body); } } }
                return;
            }
            if (c[3] > 2.3) { return; }
            set(x, y, z, slabOf(w, true));
            if (c[3] >= 1.9 && i % 5 === 0 && !posts[i]) { posts[i] = 1; for (var p = b - 1; p < y; p++) { set(x, p, z, p < b ? 'cobblestone' : w + '_fence'); } set(x, y, z, full(w)); }
        });
        // Ladders and lights on the inside.
        for (i = 0; i < cells.length; i++) {
            var up = i % 26 === 13, light = lamps && i % 9 === 4;
            if (!up && !light) { continue; }
            var cx = cells[i][0], cz = cells[i][1];
            if (taken(cx, cz)) { continue; }
            for (var s = 0; s < 4; s++) {
                var f = SIDES[s], ix = cx + D[f][0] * (stone ? 2 : 1), iz = cz + D[f][1] * (stone ? 2 : 1);
                if (idx[(cx + D[f][0]) + ',' + (cz + D[f][1])] !== undefined || !inside(pts, ix + 0.01, iz + 0.01) || idx[ix + ',' + iz] !== undefined) { continue; }
                if (up && !stone) { ladder(ix, g(ix, iz), iz, t[i] - drop, f); }
                else if (up) { ladder(ix, g(ix, iz), iz, t[i] - drop, f); }
                else if (stone) { torch(ix, t[i] - drop - 2, iz, f); }
                else { torch(ix, g(ix, iz) + 1, iz, f); }
                break;
            }
        }
        return { cells: cells, top: t };
    }

    /** A gate in a wall at x z, with towers on both sides; f is the way out. Draw it after the wall. {type, wood, stone, width: 3, height, name} */
    function gate(x, z, f, o) {
        o = o || {};
        f = dir(f);
        var stone = o.type === 'stone', w = o.wood || 'spruce', q = o.width || 3, half = fl(q / 2), out = D[f], r = D[right(f)], h = o.height || (stone ? 7 : 6), body = o.stone || mix({ stonebrick: 6, cobblestone: 3, mossy_stone_bricks: 1 }), y = level(x - 2, z - 2, x + 2, z + 2).mid;
        function P(a, d) { return [x + r[0] * a + out[0] * d, z + r[1] * a + out[1] * d]; }
        function S(a, yy, d, b) { var p = P(a, d); set(p[0], yy, p[1], b); }
        lot(o.name || 'Vrata', 'house');
        var a, d, k, W = half + 4;
        for (a = -W; a <= W; a++) { for (d = -2; d <= 2; d++) {
            var tower = Math.abs(a) > half, p = P(a, d), low = deep(p[0], p[1]);
            if (tower) {
                var rim = Math.abs(a) === half + 1 || Math.abs(a) === W || Math.abs(d) === 2, corner = (Math.abs(a) === half + 1 || Math.abs(a) === W) && Math.abs(d) === 2;
                for (k = Math.min(low, y) - 1; k <= y + h + 1; k++) { if (corner) { S(a, k, d, stone ? body : log(w)); } else if (rim) { S(a, k, d, k < y + 2 || stone ? body : full(w)); } else { S(a, k, d, k < y ? 'dirt' : 'air'); } }
                S(a, y - 1, d, rim ? body : full(w)); S(a, y + h + 1, d, corner ? stone ? body : log(w) : full(w));
            } else {
                for (k = y; k <= y + h + 1; k++) { S(a, k, d, 'air'); }
                for (k = low - 1; k < y - 1; k++) { S(a, k, d, 'dirt'); }
                S(a, y - 1, d, stone ? body : mix({ gravel: 2, cobblestone: 3 }));
                // A bridge from tower to tower above the way.
                S(a, y + 5, d, full(w)); if (Math.abs(d) === 2) { S(a, y + 6, d, w + '_fence'); S(a, y + 5, d, log(w, r[0] ? 'x' : 'z')); }
            }
        } }
        // The leaves of the gate stand open, the portcullis is up.
        for (a = -half; a <= half; a++) { S(a, y + 4, 0, w + '_fence'); }
        // Rails, roofs, ladders, doors and lights of the towers.
        [-1, 1].forEach(function (s) {
            var m = s * (half + 2.5), i0 = s > 0 ? half + 1 : -W, i1 = s > 0 ? W : -half - 1, top = y + h + 2;
            for (a = i0; a <= i1; a++) { for (d = -2; d <= 2; d++) { var e = a === i0 || a === i1 || Math.abs(d) === 2, cr = (a === i0 || a === i1) && Math.abs(d) === 2; if (cr) { for (k = top; k < top + 3; k++) { S(a, k, d, log(w)); } } else if (e) { S(a, top, d, w + '_fence'); } else { S(a, top, d, 'air'); } } }
            var c0 = P(i0, -2), c1 = P(i1, 2);
            hipRoof(Math.min(c0[0], c1[0]), Math.min(c0[1], c1[1]), Math.max(c0[0], c1[0]), Math.max(c0[1], c1[1]), top + 3, { material: o.roof || 'dark_oak', over: 1 });
            // Inside a ladder on the back wall, a door to the town.
            var li = s > 0 ? W - 1 : -W + 1, lp = P(li, 1), out2 = s > 0 ? OPP[right(f)] : right(f);
            for (k = y; k <= y + h + 1; k++) { S(li, k, 1, 'ladder[facing=' + out2 + ']'); }
            var da = s * (half + 2), dp = P(da, -2); doorway(dp[0], y, dp[1], OPP[f], w); S(da, y, -1, 'air'); S(da, y + 1, -1, 'air');
            S(s * (half + 1), y + 2, 3 - 0, 'air'); var tp = P(s * (half + 2), 3); torch(tp[0], y + 3, tp[1], f); tp = P(s * (half + 3), -3); torch(tp[0], y + 3, tp[1], OPP[f]);
            // A way from the tower to the bridge.
            S(s * (half + 1), y + 6, 0, 'air'); S(s * (half + 1), y + 7, 0, 'air');
            S(s * (half + 2), y + 5, 0, full(w)); S(s * (half + 2), y + 5, -1, full(w)); S(s * (half + 2), y + 5, 1, full(w));
            S(s * (half + 3), y + 5, 0, full(w)); S(s * (half + 3), y + 5, -1, full(w));
        });
        return y;
    }

    /** A watchtower with its middle at x z. {wood, height: 11 (the floor of the lookout above the ground), stone, facing, roof, flag: 'red', name} */
    function watchtower(x, z, o) {
        o = o || {};
        var w = o.wood || 'spruce', r = o.roof || 'dark_oak', h = o.height || 11, base = o.stone || mix({ cobblestone: 5, stonebrick: 3, mossy_cobblestone: 1 }), f = dir(o.facing || 'south'), b = OPP[f], q = D[f], s = D[right(f)], lv = level(x - 2, z - 2, x + 2, z + 2), y = lv.mid, i, k;
        function S(a, yy, d, bl) { set(x + s[0] * a + q[0] * d, yy, z + s[1] * a + q[1] * d, bl); }
        lot(o.name || 'Stražni stolp', 'house');
        foundation(x - 2, z - 2, x + 2, z + 2, y, base);
        clear(x - 2, y, z - 2, x + 2, y + h + 6, z + 2);
        fill(x - 2, y - 1, z - 2, x + 2, y - 1, z + 2, base);
        fill(x - 1, y - 1, z - 1, x + 1, y - 1, z + 1, full(w));
        // The foot of stone, then a frame of trunks with planks and, above, open to the wind.
        walls(x - 2, y, z - 2, x + 2, y + 2, z + 2, base);
        var solid = fl(h * 0.55);
        walls(x - 2, y + 3, z - 2, x + 2, y + solid, z + 2, full(w));
        [[-2, -2], [2, -2], [-2, 2], [2, 2]].forEach(function (c) { fill(x + c[0], y, z + c[1], x + c[0], y + h + 3, z + c[1], log(w)); });
        for (k = solid + 1; k < h; k++) { if ((k - solid) % 3 === 0) { walls(x - 2, y + k, z - 2, x + 2, y + k, z + 2, w + '_fence'); [[-2, -2], [2, -2], [-2, 2], [2, 2]].forEach(function (c) { set(x + c[0], y + k, z + c[1], log(w)); }); } }
        for (i = -1; i <= 1; i++) { S(i, y + solid + 1, 2, log(w, s[0] ? 'x' : 'z')); S(i, y + solid + 1, -2, log(w, s[0] ? 'x' : 'z')); S(2, y + solid + 1, i, log(w, q[0] ? 'x' : 'z')); S(-2, y + solid + 1, i, log(w, q[0] ? 'x' : 'z')); }
        // A mast of trunks at the back carries the ladder all the way.
        for (k = 0; k < h; k++) { S(0, y + k, -2, k < 3 ? base : log(w)); }
        // The lookout, one wider than the tower, on brackets.
        for (i = -3; i <= 3; i++) { for (k = -3; k <= 3; k++) { S(i, y + h, k, Math.max(Math.abs(i), Math.abs(k)) === 3 ? log(w, Math.abs(k) === 3 ? (s[0] ? 'x' : 'z') : q[0] ? 'x' : 'z') : full(w)); } }
        for (i = -2; i <= 2; i++) { var u = y + h - 1; stairs(x + i, u, z - 3, w, 'south', true); stairs(x + i, u, z + 3, w, 'north', true); stairs(x - 3, u, z + i, w, 'east', true); stairs(x + 3, u, z + i, w, 'west', true); }
        for (i = -3; i <= 3; i++) { S(i, y + h + 1, 3, w + '_fence'); S(i, y + h + 1, -3, w + '_fence'); S(3, y + h + 1, i, w + '_fence'); S(-3, y + h + 1, i, w + '_fence'); }
        // The corner posts of the roof stand on the corners of the tower.
        for (k = 0; k <= h; k++) { S(0, y + k, -1, 'ladder[facing=' + f + ']'); }
        var t = hipRoof(x - 2, z - 2, x + 2, z + 2, y + h + 4, { material: r, over: 2 });
        walls(x - 2, y + h + 4, z - 2, x + 2, y + h + 4, z + 2, log(w)); 
        set(x, y + h + 4, z, w + '_fence'); set(x, y + h + 3, z, 'glowstone'); set(x, y + h + 5, z, full(w));
        fill(x, t + 1, z, x, t + 3, z, w + '_fence');
        if (o.flag !== false) { var c = o.flag || 'red'; S(1, t + 3, 0, c + '_wool'); S(1, t + 2, 0, c + '_wool'); S(2, t + 3, 0, c + '_wool'); }
        // The door, narrow windows, a light over the door.
        doorway(x + q[0] * 2, y, z + q[1] * 2, f, w);
        torch(x + q[0] * 3 + s[0], y + 2, z + q[1] * 3 + s[1], f);
        S(0, y + 4, 2, 'glass_pane'); S(2, y + 4, 0, 'glass_pane'); S(-2, y + 4, 0, 'glass_pane');
        set(x + s[0], y, z + s[1], 'crafting_table'); set(x - s[0], y, z - s[1], 'chest[facing=' + f + ']'); 
        return { y: y, top: t + 3, floor: y + h + 1 };
    }

    /** A street of width w along points; it follows the ground, clears what grows on it and bridges small water. */
    function road(pts, w, b) {
        b = b || mix({ grass_path: 5, gravel: 2, cobblestone: 1 });
        w = w || 3;
        var done = {}, lo = -fl((w - 1) / 2), hi = fl(w / 2);
        along(pts, false).forEach(function (c) { for (var i = lo; i <= hi; i++) { for (var j = lo; j <= hi; j++) { var x = c[0] + i, z = c[1] + j, k = x + ',' + z; if (done[k] || built(x, z)) { continue; } done[k] = 1; var y = g(x, z); if (wet(x, z)) { slab(x, y, z, 'spruce'); } else { set(x, y - 1, z, b); clear(x, y, z, x, y + 2, z); } } } });
    }
    /** A post with a light. */
    function lamp(x, z, w) { w = w || 'spruce'; var y = g(x, z); if (wet(x, z) || built(x, z)) { return; } set(x, y, z, 'cobblestone_wall'); set(x, y + 1, z, w + '_fence'); set(x, y + 2, z, w + '_fence'); set(x, y + 3, z, 'glowstone'); slab(x, y + 4, z, 'dark_oak'); }
    /** A tree somebody planted. */
    function plant(x, z, w, h) { w = w || 'oak'; h = h || 5; var y = g(x, z); round(x, z, 2, function (a, b, d) { for (var k = h - 3; k <= h; k++) { if (d <= (k > h - 2 ? 1.2 : 2.3) && !(d > 2 && rnd() < 0.4)) { set(a, y + k, b, w + '_leaves'); } } }); fill(x, y, z, x, y + h - 1, z, log(w)); }
    /**
     * A ready-made building of the slaves with its middle at x z: cottage, townhouse, tavern, warehouse, smithy, chapel, lighthouse, windmill, barn, hall, stall, well, fountain, field, garden.
     * {facing: where its door looks, theme: 'village'|'harbour'|'nordic'|'south'|'desert', seed, y, name}
     */
    function ready(kind, x, z, o) {
        o = o || {};
        var f = dir(o.facing || 'south'), t = SIDES.indexOf(f), s = String(raw('size', kind)).split(','), a = +s[t % 2 ? 1 : 0], b = +s[t % 2 ? 0 : 1], l = level(x - fl(a / 2), z - fl(b / 2), x + fl(a / 2), z + fl(b / 2)), y = o.y === undefined ? l.mid : o.y;
        lot(o.name || kind, 'house');
        clear(x - fl(a / 2), y, z - fl(b / 2), x + fl(a / 2), y + 5, z + fl(b / 2));
        raw('ready', kind, o.theme || 'village', x, y, z, t, o.seed === undefined ? rnd(100000) : o.seed);
        return { y: y, width: a, depth: b };
    }

    var all = { set: set, fill: fill, clear: clear, erase: erase, walls: walls, line: line, disc: disc, cylinder: cylinder, cone: cone, dome: dome, round: round, mix: mix, rnd: rnd, g: g, wet: wet, built: built, tree: tree, at: at, level: level, houses: houses, foundation: foundation, lot: lot, print: print, right: right, opposite: function (f) { return OPP[dir(f)]; }, step: function (f) { return D[dir(f)].slice(); }, stairs: stairs, slab: slab, log: log, door: doorway, doorway: doorway, doubleDoor: doubleDoor, torch: torch, ladder: ladder, bed: bed, shutter: shutter, gableRoof: gableRoof, hipRoof: hipRoof, along: along, inside: inside, ring: ring, sides: sides, crest: crest, wall: wall, gate: gate, watchtower: watchtower, road: road, lamp: lamp, plant: plant, ready: ready };
    for (var k in all) { def(k, all[k]); }
})(this);
