package noppes.npcs.rework.army;

/**
 * Picks the direction of one marching member. Everybody has a line of his own: straight at the goal, moved sideways into
 * his lane of the front. While that line is free he simply walks it. Where the ground gets in the way he compares a fan
 * of directions by the walking distance that is left behind each ({@link MarchField}), how much he would have to turn,
 * and whether a comrade has just walked there. Looking ahead reads {@link MarchTerrain} only; no path search.
 */
final class MarchSteer {
    /** Blocks looked ahead, and the walking distance (tenths) his own line may cost over the best way. */
    static final double LOOK = 10;
    static final int OWN_LINE = 22;
    /** From this far (blocks) he sees that his line ends at something big and turns towards the way round it. */
    static final int FAR = 30;
    /** Something this close (blocks) before him on a long way: he goes by the field, or he would dither at corners. */
    static final double NOSE = 2.5;
    /** Cosine of the angle up to which his own line and his way are the same direction. */
    static final double SAME = 0.82;
    /** Just under half the width of a man, so he can walk along a wall he touches; a horse is checked by its wide cells. */
    static final double HALF = 0.29;
    static final double STEP = 0.5;
    /** Tenths of a block per missing block of free view, per block walked over by a comrade, per full turn, and for
     * leaving his line or the way round something. */
    static final double SHORT = 5, TRODDEN = 4, WORN = 12, TURN = 12, OFF_LINE = 80, OFF_WAY = 50;
    private static final double[] FAN = {0, 14, -14, 28, -28, 45, -45, 65, -65, 90, -90, 125, -125};

    /** One member as the planner sees him. */
    static final class Body {
        int id;
        double x, z, y;
        boolean wide;
        /** Direction he walks now (0, 0 when standing). */
        double ux, uz;
        /** Point he finally wants to reach, and his sideways correction towards his lane (-1..1, along (-uz, ux)). */
        double gx, gz, shift;
        /** His place across the stream when the army goes round something (blocks, along (-uz, ux)). */
        double berth;
        /** Plans for which he goes from cell to cell, after he touched something (set by the caller). */
        int pressed;
    }

    private final MarchTerrain terrain;
    private static final int SIGHT = 24;
    private final int[] chain = new int[SIGHT * 3];
    /** Result of the last plan: direction, free blocks in it, and the walking distance left (tenths, INF unknown). */
    double ux, uz, reach;
    int left;
    /** He walks his own line, nothing in the way. */
    boolean own;
    private double rayReach;

    MarchSteer(MarchTerrain terrain) { this.terrain = terrain; }

    /** Walking distance left from where a body stands: its own cell or the best of the cells around it. */
    int left(MarchField f, double x, double y, double z, boolean wide) {
        if (f == null) { return MarchField.INF; }
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z), by = terrain.floor(x, y, z, wide);
        int best = by == MarchTerrain.NONE ? MarchField.INF : f.cost(bx, by, bz);
        if (best != MarchField.INF) { return best; }
        int hy = (int) Math.floor(y + 0.05);
        for (int d = 0; d < 8; d++) {
            for (int dy = 1; dy >= -2; dy--) {
                int c = f.cost(bx + MarchField.DX[d], hy + dy, bz + MarchField.DZ[d]);
                if (c != MarchField.INF) { best = Math.min(best, c + (d < 4 ? 10 : 14)); }
            }
        }
        return best;
    }

    /** False when there is no free direction at all (the caller frees him by other means). */
    boolean plan(Body b, MarchField field, MarchCrowd crowd) { return plan(b, field, null, crowd); }

    /** With a way of his own ({@link MarchStream}) he keeps to that; the shared field only leads until there is one. */
    boolean plan(Body b, MarchField field, MarchField way, MarchCrowd crowd) {
        int by = terrain.floor(b.x, b.y, b.z, b.wide);
        if (by == MarchTerrain.NONE) { by = (int) Math.floor(b.y + 0.05); }
        left = left(field, b.x, b.y, b.z, b.wide);
        MarchField f = left == MarchField.INF ? null : field;
        double dx = b.gx - b.x, dz = b.gz - b.z, dist = Math.hypot(dx, dz);
        if (dist < 1.0E-3) { return false; }
        dx /= dist; dz /= dist;
        boolean led = way != null && follow(b, by, way);
        double wayX = ux, wayZ = uz, wayReach = reach;
        double look = Math.min(LOOK, dist);
        // His own line: at the goal, eased over into his lane.
        double ox = dx - dz * b.shift, oz = dz + dx * b.shift, ol = Math.hypot(ox, oz);
        ox /= ol; oz /= ol;
        // On open ground everybody walks his very own line as long as it goes where his way goes.
        if (led && (own ? ox * wayX + oz * wayZ < SAME : true)) { return true; }
        // Only what the ground adds to the way counts against his line, not that it is not the very shortest.
        double here = f == null ? 0 : left - f.open(b.x, b.z);
        boolean dead = f != null && deadEnd(b, by, ox, oz, here, Math.min(FAR, dist - 2), f);
        ray(b, by, ox, oz, look, f);
        if (walked >= look - 0.01 && !dead && (f == null || rayEnd - 10 * look - f.open(b.x + ox * look, b.z + oz * look) <= here + OWN_LINE)) {
            rayReach = walked;
            return take(ox, oz, true);
        }
        if (led) { rayReach = wayReach; return take(wayX, wayZ, true); }
        dead |= f != null && walked < NOSE && dist > FAR;
        double best = Double.MAX_VALUE, bx = 0, bz = 0, breach = 0;
        // Where the field leads from here (bearing of a point some way down it), eased into the lane as well.
        double wx = ox, wz = oz;
        if (f != null) {
            int n = f.descend((int) Math.floor(b.x), by, (int) Math.floor(b.z), 12, chain);
            if (n > 0) {
                int k = 0;
                for (int i = n - 1; i >= 0 && k == 0; i--) {
                    // The farthest cell of the way that is in plain view: corners are cut, not walked.
                    if (seen(b, by, chain[i * 3] + 0.5, chain[i * 3 + 2] + 0.5)) { k = i + 1; }
                }
                k = Math.max(1, k) - 1;
                double qx = chain[k * 3] + 0.5 - b.x, qz = chain[k * 3 + 2] + 0.5 - b.z, q = Math.hypot(qx, qz);
                if (q > 0.2) {
                    wx = qx / q; wz = qz / q;
                    // Not all to the same corner: each to his own place beside it, where there is room.
                    for (double off = Math.max(-0.5 * q, Math.min(0.5 * q, b.berth)); dead && Math.abs(off) > 0.7; off /= 2) {
                        double tx = qx - qz / q * off, tz = qz + qx / q * off, l = Math.hypot(tx, tz);
                        if (seen(b, by, b.x + tx, b.z + tz)) { wx = tx / l; wz = tz / l; break; }
                    }
                }
            }
        }
        for (int pass = 0; pass < 3; pass++) {
            double px = pass == 0 ? wx : pass == 1 ? ox : b.ux, pz = pass == 0 ? wz : pass == 1 ? oz : b.uz;
            if (pass == 2 && px * px + pz * pz < 0.5) { break; }
            for (int i = 0; i < (pass == 0 ? FAN.length : pass == 1 ? 5 : 1); i++) {
                double a = Math.toRadians(FAN[i]), cos = Math.cos(a), sin = Math.sin(a);
                double cx = px * cos - pz * sin, cz = px * sin + pz * cos;
                double s = ray(b, by, cx, cz, look, f);
                if (s == Double.MAX_VALUE) { continue; }
                double r = rayReach;
                s += (1 - (cx * b.ux + cz * b.uz)) * (b.ux * b.ux + b.uz * b.uz > 0.5 ? TURN : 0);
                // Round a tree he stays near his line; with something big across it the way round is the line.
                // (The field counts a step sideways as 4 tenths, so a smaller price would draw everybody onto one line.)
                s += !dead ? (1 - (cx * ox + cz * oz)) * OFF_LINE
                        : (cx * wx + cz * wz < 0 ? 2 : Math.abs(cx * wz - cz * wx)) * OFF_WAY;
                if (crowd != null) {
                    double worn = 0;
                    for (double t = 1.5; t < r && worn < WORN; t += 1) {
                        if (crowd.used(b.id, (int) Math.floor(b.x + cx * t), (int) Math.floor(b.z + cz * t))) { worn += TRODDEN; }
                    }
                    s += worn; // limited: a gate everybody has to take stays the way
                }
                if (s < best) { best = s; bx = cx; bz = cz; breach = r; }
            }
        }
        if (best == Double.MAX_VALUE) { return false; }
        rayReach = breach;
        return take(bx, bz, false);
    }

    /** Only along this way, nothing else; false when it does not lead from where he stands. */
    boolean along(Body b, MarchField way) {
        int by = terrain.floor(b.x, b.y, b.z, b.wide);
        if (by == MarchTerrain.NONE) { by = (int) Math.floor(b.y + 0.05); }
        return follow(b, by, way);
    }

    /** Along his own way: straight to its farthest cell in plain view, at his place beside it where there is room. */
    private boolean follow(Body b, int by, MarchField way) {
        int cx = (int) Math.floor(b.x), cz = (int) Math.floor(b.z), n = way.descend(cx, by, cz, SIGHT, chain);
        if (n == 0) { return false; }
        if (b.pressed > 0) { b.pressed--; }
        for (int k = b.pressed > 0 ? -1 : n - 1; k >= 0; k -= k > 8 ? 3 : 1) {
            double tx = chain[k * 3] + 0.5 - b.x, tz = chain[k * 3 + 2] + 0.5 - b.z, q = Math.hypot(tx, tz);
            if (q < 0.3 || !seen(b, by, b.x + tx, b.z + tz) || Math.abs(rayY - chain[k * 3 + 1]) > 1) { continue; }
            for (double off = Math.max(-0.3 * q, Math.min(0.3 * q, b.berth)); Math.abs(off) > 0.4; off /= 2) {
                double sx = tx - tz / q * off, sz = tz + tx / q * off;
                if (seen(b, by, b.x + sx, b.z + sz)) { tx = sx; tz = sz; q = Math.hypot(sx, sz); break; }
            }
            rayReach = q;
            return take(tx / q, tz / q, q >= LOOK);
        }
        // Pressed against a corner: to the middle of his cell first, then on to the next one.
        double mx = cx + 0.5 - b.x, mz = cz + 0.5 - b.z, m = Math.hypot(mx, mz);
        if (m < 0.2) { mx = chain[0] + 0.5 - b.x; mz = chain[2] + 0.5 - b.z; m = Math.hypot(mx, mz); }
        rayReach = 1;
        if (m < 0.05) { return false; } // straight up or down: not a step
        return take(mx / m, mz / m, false);
    }

    private boolean take(double x, double z, boolean line) { ux = x; uz = z; reach = rayReach; own = line; return true; }

    /**
     * Something big stands across his line (a wall, a cliff, a lake): from here or from a point on it the way round is
     * much longer than single trees would make it.
     */
    private boolean deadEnd(Body b, int y, double dx, double dz, double here, double to, MarchField f) {
        for (double t = 2; t <= to; t += 2) {
            int x = (int) Math.floor(b.x + dx * t), z = (int) Math.floor(b.z + dz * t), ny = terrain.near(x, y, z, 3, b.wide);
            if (ny == MarchTerrain.NONE) { continue; }
            int c = f.cost(x, ny, z);
            if (c == MarchField.INF) { continue; }
            y = ny;
            if (Math.abs(c - f.open(x + 0.5, z + 0.5) - here) > 25 + 1.2 * t) { return true; }
        }
        return false;
    }

    /** A straight walk to the point is possible from here, ending within a step of its height. */
    boolean straight(Body b, double tx, double ty, double tz) {
        int by = terrain.floor(b.x, b.y, b.z, b.wide);
        if (by == MarchTerrain.NONE) { by = (int) Math.floor(b.y + 0.05); }
        return seen(b, by, tx, tz) && Math.abs(rayY - ty) <= 1.5;
    }

    private boolean seen(Body b, int by, double tx, double tz) {
        double dx = tx - b.x, dz = tz - b.z, d = Math.hypot(dx, dz);
        if (d < 0.05) { rayY = by; return true; }
        ray(b, by, dx / d, dz / d, d, null);
        return walked >= d - 0.01;
    }

    private int rayY;
    /** How far the last ray got, and the walking distance to the goal over its far end (MAX_VALUE unknown). */
    private double walked, rayEnd;

    /**
     * Walks a straight line over the terrain. Returns the walking distance to the goal over its best point (tenths:
     * the way there, the field's distance from there, and a little for every block of view that is missing), or
     * MAX_VALUE when not even the first step is free. {@link #rayReach} is the distance of that point.
     */
    private double ray(Body b, int y, double dx, double dz, double max, MarchField f) {
        int px = (int) Math.floor(b.x), pz = (int) Math.floor(b.z);
        double cost = 0, best = Double.MAX_VALUE;
        int extra = 0, k = 0;
        boolean rose = false;
        rayReach = 0; walked = 0; rayEnd = Double.MAX_VALUE;
        for (double t = Math.min(STEP, max); ; t = Math.min(max, t + STEP)) {
            double cx = b.x + dx * t, cz = b.z + dz * t;
            int nx = (int) Math.floor(cx), nz = (int) Math.floor(cz);
            if (nx != px || nz != pz) {
                int ny = terrain.step(px, y, pz, nx, nz, f == null ? MarchTerrain.DROP + 2 : MarchTerrain.DROP, b.wide);
                if (ny == MarchTerrain.NONE) { break; }
                if (ny > y) { cost += MarchField.CLIMB; } else if (ny < y) { cost += MarchField.DESCENT[Math.min(3, y - ny)]; }
                extra = terrain.node(nx, ny, nz, b.wide) - 1;
                rose = ny > y;
                y = ny; px = nx; pz = nz;
            }
            if (!b.wide && !(edge(cx - dz * HALF, y, cz + dx * HALF, nx, nz, rose) && edge(cx + dz * HALF, y, cz - dx * HALF, nx, nz, rose))) { break; }
            double part = t - walked;
            cost += part * (10 + extra);
            walked = t;
            boolean end = t >= max - 1.0E-6;
            if (++k % 3 == 0 || end) {
                double rest = f == null ? 10 * Math.hypot(b.gx - cx, b.gz - cz) : f.cost(nx, y, nz);
                if (rest != MarchField.INF) {
                    double total = cost + rest + (max - t) * SHORT;
                    if (total < best) { best = total; rayReach = t; }
                    if (end) { rayEnd = total; }
                }
            }
            if (end) { break; }
        }
        rayY = y;
        if (best == Double.MAX_VALUE && walked > 0) {
            double rest = f == null ? 10 * Math.hypot(b.gx - b.x - dx * walked, b.gz - b.z - dz * walked) : f.cost(px, y, pz);
            if (rest != MarchField.INF) { best = cost + rest + (max - walked) * SHORT; rayReach = walked; }
        }
        return best;
    }

    /** Room for his shoulder beside the line: free, or a block he steps onto (not a second one in the same step). */
    private boolean edge(double x, int y, double z, int cx, int cz, boolean rose) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        if (bx == cx && bz == cz) { return true; }
        byte feet = terrain.cls(bx, y, bz);
        if (feet == MarchTerrain.DANGER || feet == MarchTerrain.TALL || !MarchTerrain.pass(terrain.cls(bx, y + 1, bz))) { return false; }
        return MarchTerrain.pass(feet) || !rose && MarchTerrain.pass(terrain.cls(bx, y + 2, bz));
    }
}
