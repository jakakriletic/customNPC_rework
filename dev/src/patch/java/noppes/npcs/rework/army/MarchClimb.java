package noppes.npcs.rework.army;

/**
 * A climb on the way a {@link MarchField} leads: from the cell where he takes hold (the foot of a ladder, or the edge above
 * one) to the firm ground at its other end. Found cell by cell, so it needs no path search.
 */
final class MarchClimb {
    /** Longest ladder (blocks) climbed in one go. */
    static final int LONGEST = 90;
    /** Cell where he takes hold. */
    int x, y, z;
    /** Column and lowest rung: the name of the ladder. */
    int kx, ky, kz;
    /** Points he passes (x, y, z), the last one is firm ground. */
    double[] way;
    /** From the ladder to the wall, for looking at it. */
    double toX, toZ;
    /** Set when it is a ladder leaned against a wall. */
    MarchTerrain.Link link;
    /** The way still counts on a ladder that has been thrown over or taken away: he waits here for a new way. */
    boolean gone;
    /** Firm ground at the other end. */
    int ex, ey, ez;

    /** Where he takes hold. */
    double sx() { return link != null && way.length == 9 ? way[0] : x + 0.5; }
    double sz() { return link != null && way.length == 9 ? way[2] : z + 0.5; }

    /** Above an occupied ladder he stops well before the edge, so far from where he would take hold. */
    boolean early(noppes.npcs.entity.EntityNPCInterface npc, double far) {
        return ey < y && far < 1.7 && !noppes.npcs.rework.climb.Climbs.free(npc, noppes.npcs.rework.climb.Climbs.key(kx, ky, kz), false);
    }

    /** He takes hold; false while the ladder is full. */
    boolean mount(noppes.npcs.entity.EntityNPCInterface npc) {
        float yaw = link != null ? (float) Math.toDegrees(Math.atan2(-toX, toZ))
                : noppes.npcs.rework.climb.Climbs.facing(npc.world, kx, Math.max(y, ey) - 1, kz, toX, toZ);
        return noppes.npcs.rework.climb.Climbs.mount(npc, noppes.npcs.rework.climb.Climbs.key(kx, ky, kz), way, yaw, 1);
    }

    private static final int[] BUF = new int[(LONGEST + 4) * 3];

    /** Between these neighbouring cells of a way he climbs. */
    static boolean climbs(MarchTerrain t, int ax, int ay, int az, int bx, int by, int bz) {
        return ax == bx && az == bz || by - ay > 1 || Math.max(Math.abs(ax - bx), Math.abs(az - bz)) > 1 || t.hangs(bx, by, bz)
                || ay - by > MarchTerrain.DROP || by < ay && link(t, ax, ay, az, bx, by, bz) != null;
    }

    private static MarchTerrain.Link link(MarchTerrain t, int ax, int ay, int az, int bx, int by, int bz) {
        for (MarchTerrain.Link l : t.links()) {
            if (l.fx == ax && l.fy == ay && l.fz == az && l.tx == bx && l.ty == by && l.tz == bz
                    || l.tx == ax && l.ty == ay && l.tz == az && l.fx == bx && l.fy == by && l.fz == bz) { return l; }
        }
        return null;
    }

    /** The climb that begins in this cell or in the next one of the way; null when he walks on. */
    static MarchClimb ahead(MarchTerrain t, MarchField f, int x, int y, int z) {
        int n = f.descend(x, y, z, 2, BUF);
        if (n == 0) { return null; }
        if (!climbs(t, x, y, z, BUF[0], BUF[1], BUF[2])) {
            if (n < 2 || !climbs(t, BUF[0], BUF[1], BUF[2], BUF[3], BUF[4], BUF[5])) { return null; }
            x = BUF[0]; y = BUF[1]; z = BUF[2];
        }
        MarchClimb c = new MarchClimb();
        c.x = x; c.y = y; c.z = z;
        n = f.descend(x, y, z, LONGEST, BUF);
        c.link = link(t, x, y, z, BUF[0], BUF[1], BUF[2]);
        if (c.link != null) {
            boolean up = c.link.ty == BUF[1];
            c.ex = BUF[0]; c.ey = BUF[1]; c.ez = BUF[2];
            c.kx = c.link.fx; c.ky = c.link.fy; c.kz = c.link.fz;
            double[] w = c.link.way();
            c.way = up ? new double[] {w[0], w[1], w[2], w[3], w[4], w[5], c.ex + 0.5, c.ey, c.ez + 0.5} : new double[] {w[3], w[4], w[5], w[0], w[1], w[2]};
            c.toX = c.link.tx + 0.5 - w[3]; c.toZ = c.link.tz + 0.5 - w[5];
            return c;
        }
        if (BUF[0] != x || BUF[2] != z) {
            int up = BUF[1] - y;
            if (Math.max(Math.abs(BUF[0] - x), Math.abs(BUF[2] - z)) > 1 || (up > 1 || up < -MarchTerrain.DROP) && !t.hangs(BUF[0], BUF[1], BUF[2])) {
                c.gone = true; c.ex = x; c.ey = y; c.ez = z;
                return c;
            }
        }
        // Along the rungs to the first cell with ground under it.
        int hx = x, hz = z, hy = y, k = 0;
        boolean low = false;
        if (BUF[0] != x || BUF[2] != z) { hx = BUF[0]; hy = BUF[1]; hz = BUF[2]; k = 1; low = true; } // over the edge
        while (k < n && BUF[k * 3] == hx && BUF[k * 3 + 2] == hz) {
            hy = BUF[k * 3 + 1];
            if (!t.hangs(hx, hy, hz)) { break; }
            k++;
        }
        if (k >= n) { return null; }
        c.ex = BUF[k * 3]; c.ey = BUF[k * 3 + 1]; c.ez = BUF[k * 3 + 2];
        boolean same = c.ex == hx && c.ez == hz;
        double mx = hx + 0.5, mz = hz + 0.5;
        if (low) { c.way = same ? new double[] {mx, y, mz, mx, c.ey, mz} : new double[] {mx, y, mz, mx, Math.max(hy, c.ey), mz, c.ex + 0.5, c.ey, c.ez + 0.5}; }
        else { c.way = same ? new double[] {mx, y, mz, mx, c.ey, mz} : new double[] {mx, y, mz, mx, Math.max(hy, c.ey), mz, c.ex + 0.5, c.ey, c.ez + 0.5}; }
        c.toX = low ? x - hx : c.ex - hx; c.toZ = low ? z - hz : c.ez - hz;
        c.kx = hx; c.kz = hz; c.ky = Math.min(y, c.ey);
        while (c.ky > 1 && t.hangs(hx, c.ky - 1, hz)) { c.ky--; }
        if (t.cls(hx, c.ky - 1, hz) == MarchTerrain.LADDER) { c.ky--; }
        return c;
    }
}
