package noppes.npcs.rework.battle;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Pikemen find each other before the clash, form blocks and lead them against the enemy. Part of {@link Battle}. */
final class Blocks {
    static final int LEAST = 8, MOST = 40;
    static final double LANE = 5.5;
    private static final double SEES = 46, TURN = Math.toRadians(0.9), TURN_CLOSE = Math.toRadians(0.35);

    final List<Block> all = new ArrayList<Block>();
    private final Battle battle;

    Blocks(Battle battle) { this.battle = battle; }

    void tick() {
        int now = battle.now;
        for (int i = all.size() - 1; i >= 0; i--) {
            Block b = all.get(i);
            for (int k = b.men.size() - 1; k >= 0; k--) { Fighter f = b.men.get(k); if (!f.alive || f.arms != Arms.PIKE || f.mounted) { b.remove(f); } }
            if ((now + i) % 5 == 0) { look(b); }
            if (b.men.size() < 5 || b.men.size() * 100 < b.most * 30 || !b.sees) { disband(b); all.remove(i); continue; }
            if ((now + i) % 8 == 0) { b.close(); }
            // Thinned out: a shorter front again, now and then.
            if (now - b.dressedAt > 160 && (b.men.size() <= b.files * (b.ranks - 1) || Block.ranks(b.men.size()) < b.ranks)) { b.dress(now); }
            lead(b);
        }
        if (now % 10 == 3) { muster(); }
    }

    private void disband(Block b) {
        for (Fighter f : new ArrayList<Fighter>(b.men)) { b.remove(f); f.loose = battle.now + (b.sees ? 600 : 40); f.thinkAt = battle.now; }
    }

    private void muster() {
        Map<Integer, List<Fighter>> loose = new HashMap<Integer, List<Fighter>>();
        for (Fighter f : battle.fighters) {
            if (!f.alive || f.arms != Arms.PIKE || f.mounted || f.block != null || battle.now < f.loose) { continue; }
            loose.computeIfAbsent(f.side, k -> new ArrayList<Fighter>()).add(f);
        }
        for (Map.Entry<Integer, List<Fighter>> e : loose.entrySet()) {
            List<Fighter> men = e.getValue();
            // Late ones join the block they stand near, at its back.
            for (int i = men.size() - 1; i >= 0; i--) {
                Fighter f = men.get(i);
                for (Block b : all) {
                    if (b.side != f.side || b.men.size() >= MOST + 8 || Math.abs(b.beside(f.x, f.z)) > b.half() + 8 || Math.abs(b.ahead(f.x, f.z)) > 12) { continue; }
                    b.men.add(f); f.block = b; f.rank = f.file = 1 << 12;
                    if (!b.level) { b.dress(battle.now); } else { join(b, f); }
                    b.most = Math.max(b.most, b.men.size());
                    men.remove(i);
                    break;
                }
            }
            if (men.size() < LEAST) { continue; }
            double x = 0, z = 0;
            for (Fighter f : men) { x += f.x; z += f.z; }
            double[] to = enemy(e.getKey(), x / men.size(), z / men.size(), 90);
            if (to == null) { continue; }
            // Along the front, cut where there is a gap or the block is wide enough.
            for (Fighter f : men) { f.key = -f.x * to[1] + f.z * to[0]; }
            men.sort((a, b) -> a.key != b.key ? Double.compare(a.key, b.key) : Integer.compare(a.id, b.id));
            int parts = Math.max(1, (int) Math.ceil(men.size() / (double) MOST)), each = (men.size() + parts - 1) / parts;
            List<Fighter> part = new ArrayList<Fighter>();
            for (int i = 0; i < men.size(); i++) {
                Fighter f = men.get(i);
                if (!part.isEmpty() && (part.size() >= each || f.key - part.get(part.size() - 1).key > 6)) { form(part); part.clear(); }
                part.add(f);
            }
            form(part);
        }
    }

    private void join(Block b, Fighter f) {
        for (int i = 0; i < b.places.length; i++) { if (b.places[i] == null) { b.places[i] = f; f.rank = i / b.files; f.file = i % b.files; return; } }
        b.dress(battle.now);
    }

    private void form(List<Fighter> men) {
        if (men.size() < LEAST) { return; }
        Block b = new Block(men.get(0).side);
        for (Fighter f : men) { b.x += f.x; b.z += f.z; }
        b.x /= men.size(); b.z /= men.size();
        double[] to = enemy(b.side, b.x, b.z, 90);
        if (to == null) { return; }
        b.fx = to[0]; b.fz = to[1];
        double forward = (Block.ranks(men.size()) - 1) / 2.0 * Block.RANK;
        b.x += b.fx * forward; b.z += b.fz * forward;
        for (Fighter f : men) { battle.leave(f); f.block = b; b.men.add(f); }
        b.most = men.size();
        b.dress(battle.now);
        look(b);
        if (b.sees) { all.add(b); } else { disband(b); }
    }

    /** Where the enemy is from here, near ones count more: unit vector and distance of the nearest. Null when there is none. */
    private double[] enemy(int side, double x, double z, double sight) {
        double sx = 0, sz = 0, near = 1e9;
        for (Body o : battle.bodies) {
            if (!o.alive || o.side == side || !battle.world.hostile(side, o.side)) { continue; }
            double dx = o.x - x, dz = o.z - z, d = Body.len(dx, dz);
            if (d > sight) { continue; }
            near = Math.min(near, d);
            double w = 1 / ((d + 4) * (d + 4) * (d + 0.01));
            sx += dx * w; sz += dz * w;
        }
        double l = Body.len(sx, sz);
        return l < 1e-9 ? null : new double[] {sx / l, sz / l, near};
    }

    /** Every quarter of a second: who is before the block, who stands under the points. */
    private void look(Block b) {
        double[] to = enemy(b.side, b.x, b.z, SEES + b.half());
        b.sees = to != null;
        if (to == null) { return; }
        b.toX = to[0]; b.toZ = to[1];
        b.front = 1e9; b.near = to[2]; b.pressed = 0;
        for (Body o : battle.bodies) {
            if (!o.alive || !battle.world.hostile(b.side, o.side)) { continue; }
            double a = b.ahead(o.x, o.z), s = Math.abs(b.beside(o.x, o.z));
            if (a > -1 && s < b.half() + 1.5) { b.front = Math.min(b.front, a); if (a < Block.POINTS) { b.pressed++; } }
        }
        b.level = b.near < (b.level ? 17 : 13);
    }

    /** One step of the whole block. */
    private void lead(Block b) {
        boolean holds = false;
        double lag = 0;
        for (Fighter f : b.men) { holds |= f.holds; if (f.rank < b.ranks) { lag += Body.len(b.slotX(f.rank, f.file) - f.x, b.slotZ(f.rank, f.file) - f.z); } }
        lag /= b.men.size();
        double a = Math.atan2(b.fx * b.toZ - b.fz * b.toX, b.fx * b.toX + b.fz * b.toZ), most = b.front < 7 ? TURN_CLOSE : TURN;
        // It wheels about its middle; a wide one slower than a narrow one.
        most *= 6 / (6 + b.half());
        a = Math.max(-most, Math.min(most, a));
        double c = Math.cos(a), s = Math.sin(a), nx = b.fx * c - b.fz * s;
        b.fz = b.fx * s + b.fz * c; b.fx = nx;
        double v = b.front > 24 ? Battle.WALK : b.level ? 0.072 : 0.095;
        // Push of pike: as long as there is room before them they go on, step by step.
        if (b.front < Block.POINTS + 1) { v = b.front < 2.2 ? -0.012 : 0.042 * (1 - Math.min(0.8, b.pressed / (b.files + 1.0))) * (0.3 + battle.heat(b.x, b.z)); }
        else if (b.front > 1e8) { v *= 0.6; }
        if (holds) { v = Math.min(v, 0); }
        if (lag > 0.8) { v *= Math.max(0, 1.6 - lag) / 0.8; }
        b.speed += Math.max(-0.006, Math.min(0.004, v - b.speed));
        b.x += b.fx * b.speed; b.z += b.fz * b.speed;
        // A lane between two blocks, for the others to pass through.
        for (Block o : all) {
            if (o == b || o.side != b.side || Math.abs(b.ahead(o.x, o.z)) > 9) { continue; }
            double by = b.beside(o.x, o.z), gap = Math.abs(by) - b.half() - o.half();
            if (gap >= LANE) { continue; }
            double way = by > 0 ? -0.03 : 0.03;
            b.x -= b.fz * way; b.z += b.fx * way;
        }
    }

    /** The points are before him: is this man under or before them? */
    static boolean before(Block b, double x, double z, double deep) {
        double a = b.ahead(x, z);
        return a > 0.2 && a < deep && Math.abs(b.beside(x, z)) < b.half() + 0.9;
    }
}
