package noppes.npcs.rework.battle;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Pikemen and legionaries find each other before the clash, form blocks and lead them against the enemy. Part of {@link Battle}. */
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
            for (int k = b.men.size() - 1; k >= 0; k--) {
                Fighter f = b.men.get(k);
                boolean matches = b.legion == null ? f.arms == Arms.PIKE : b.legion.equals(f.legion);
                if (!f.alive || f.mounted || !matches) { b.remove(f); }
            }
            if ((now + i) % 5 == 0) { look(b); if (b.shut >= 8 || b.torn >= 6) { disband(b); for (Fighter f : battle.fighters) { if (f.loose == now + 600) { f.loose = now + 300; } } all.remove(i); continue; } }
            boolean depleted = b.legion == null ? b.men.size() < 5 || b.men.size() * 100 < b.most * 30 : b.men.size() < 2;
            if (depleted || !b.sees) { disband(b); all.remove(i); continue; }
            if ((now + i) % 8 == 0) { b.close(); }
            // Thinned out: a shorter front again, now and then.
            if (now - b.dressedAt > 160 && (b.men.size() <= b.files * (b.ranks - 1) || b.wide >= Block.natural(b.men.size()) && Block.ranks(b.men.size()) < b.ranks)) { b.dress(now); }
            lead(b);
        }
        if (now % 10 == 3) { muster(); }
    }

    private void disband(Block b) {
        for (Fighter f : new ArrayList<Fighter>(b.men)) { b.remove(f); f.loose = battle.now + (b.legion != null ? 20 : b.sees ? 600 : 40); f.thinkAt = battle.now; }
    }

    private void muster() {
        Map<Object, List<Fighter>> loose = new HashMap<>();
        for (Fighter f : battle.fighters) {
            if (!f.alive || (f.arms != Arms.PIKE && f.legion == null) || f.mounted || f.block != null || battle.now < f.loose || f.climbs || f.bears) { continue; }
            Object group = f.legion == null ? Integer.valueOf(f.side) : f.side + ":" + f.legion;
            loose.computeIfAbsent(group, k -> new ArrayList<Fighter>()).add(f);
        }
        for (List<Fighter> men : loose.values()) {
            // Late ones join the block they stand near, at its back.
            for (int i = men.size() - 1; i >= 0; i--) {
                Fighter f = men.get(i);
                for (Block b : all) {
                    if (b.side != f.side || !java.util.Objects.equals(b.legion, f.legion) || b.men.size() >= MOST + 8 || Math.abs(b.beside(f.x, f.z)) > b.half() + 8 || Math.abs(b.ahead(f.x, f.z)) > 12) { continue; }
                    b.men.add(f); f.block = b; f.rank = f.file = 1 << 12;
                    if (b.legion != null) { battle.leave(f); join(b, f); }
                    else if (!b.level) { b.dress(battle.now); } else { join(b, f); }
                    b.most = Math.max(b.most, b.men.size());
                    men.remove(i);
                    break;
                }
            }
            if (men.isEmpty() || men.size() < (men.get(0).legion == null ? LEAST : 3)) { continue; }
            double x = 0, z = 0;
            for (Fighter f : men) { x += f.x; z += f.z; }
            double[] to = enemy(men.get(0).side, x / men.size(), z / men.size(), 90);
            if (to == null) { continue; }
            // Do not pull two separate detachments into the empty ground between them.
            if (men.get(0).legion != null) {
                men.sort(java.util.Comparator.comparingDouble(f -> f.x * to[0] + f.z * to[1]));
                int first = 0;
                for (int i = 1; i < men.size(); i++) {
                    Fighter a = men.get(i - 1), b = men.get(i);
                    if ((b.x - a.x) * to[0] + (b.z - a.z) * to[1] > 8) {
                        split(men.subList(first, i), to);
                        first = i;
                    }
                }
                split(men.subList(first, men.size()), to);
            } else { split(men, to); }
        }
    }

    private void split(List<Fighter> men, double[] to) {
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

    private void join(Block b, Fighter f) {
        for (int i = 0; i < b.places.length; i++) { if (b.places[i] == null) { b.places[i] = f; f.rank = i / b.files; f.file = i % b.files; return; } }
        b.dress(battle.now);
    }

    private void form(List<Fighter> men) {
        if (men.isEmpty() || men.size() < (men.get(0).legion == null ? LEAST : 3)) { return; }
        Block b = new Block(men.get(0).side);
        b.legion = men.get(0).legion;
        for (Fighter f : men) { b.x += f.x; b.z += f.z; }
        b.x /= men.size(); b.z /= men.size();
        for (Fighter f : men) { b.y += f.y / men.size(); }
        double[] to = enemy(b.side, b.x, b.z, 90);
        if (to == null) { return; }
        b.fx = to[0]; b.fz = to[1];
        double forward = (Block.ranks(men.size()) - 1) / 2.0 * Block.RANK;
        b.x += b.fx * forward; b.z += b.fz * forward;
        for (Fighter f : men) { battle.leave(f); f.block = b; b.men.add(f); }
        b.most = men.size();
        b.dress(battle.now);
        look(b);
        if (b.sees && plain(b)) { all.add(b); } else { disband(b); }
    }

    /** Room for a block here: hardly a tree or a wall within a few steps. */
    private boolean plain(Block b) {
        int bad = 0;
        for (int i = -2; i <= 2; i++) { for (int k = -2; k <= 2; k++) { if (Double.isNaN(battle.world.stand(b.x + i * 2.2, b.y, b.z + k * 2.2))) { bad++; } } }
        if (bad > 7) { return false; }
        return true;
    }

    /** What the ground lets through: narrower and deeper into a gate or a pass, broad again behind it; the way there when it is not straight on. */
    private void ground(Block b) {
        double y = 0, rep = 1e9;
        Fighter middle = null;
        int bad = 0;
        for (Fighter f : b.men) {
            y += f.y;
            double d = Body.len(f.x - b.x, f.z - b.z);
            if (d < rep) { rep = d; middle = f; }
            if (Double.isNaN(battle.world.stand(b.slotX(f.rank, f.file), f.y, b.slotZ(f.rank, f.file)))) { bad++; }
        }
        b.y = y / Math.max(1, b.men.size());
        b.torn = bad * 4 > b.men.size() ? b.torn + 1 : 0;
        if (middle == null) { return; }
        if (b.near > 5 && nearest != null && !battle.world.open(middle, nearest)) {
            int k = battle.world.way(middle);
            if (k == Fighter.LED) { b.toX = middle.wayX; b.toZ = middle.wayZ; } else if (k != Fighter.UNKNOWN) { b.shut += 3; return; }
        }
        int natural = Block.natural(b.men.size()), most = natural / 2 + 1, left = most, right = most;
        for (double a = 1.2; a < 4; a += 1.9) {
            for (int s = 0; s <= most; s++) { if (blocked(b, a, s)) { right = Math.min(right, s - 1); break; } }
            for (int s = 0; s <= most; s++) { if (blocked(b, a, -s)) { left = Math.min(left, s - 1); break; } }
        }
        if (left < 0 || right < 0) { // the middle itself runs into something: a step to the freer side
            int r = 0, l = 0;
            while (r < 5 && !blocked(b, 1.2, r + 1)) { r++; }
            while (l < 5 && !blocked(b, 1.2, -l - 1)) { l++; }
            double way = r >= l ? 0.35 : -0.35;
            b.x -= b.fz * way; b.z += b.fx * way;
            b.shut += r + l < 2 ? 2 : 0;
            return;
        }
        int wide = left + right + 1;
        if (wide < 3) { b.shut++; return; }
        b.shut = 0;
        if (left != right && wide < natural) { double way = (right - left) * 0.12; b.x -= b.fz * way; b.z += b.fx * way; }
        if (wide < b.files || wide > b.files + 1 && b.files < natural && battle.now - b.dressedAt > 90) { b.wide = Math.min(wide, natural); b.dress(battle.now); }
        else if (wide >= natural) { b.wide = 99; }
    }
    private boolean blocked(Block b, double a, int files) {
        double s = files * Block.FILE;
        return Double.isNaN(battle.world.stand(b.x + b.fx * a - b.fz * s, b.y, b.z + b.fz * a + b.fx * s));
    }
    private Body nearest;

    /** Where the enemy is from here, near ones count more: unit vector and distance of the nearest. Null when there is none. */
    private double[] enemy(int side, double x, double z, double sight) {
        double sx = 0, sz = 0, near = 1e9;
        nearest = null;
        for (Body o : battle.bodies) {
            if (!o.alive || o.side == side || !battle.world.hostile(side, o.side)) { continue; }
            double dx = o.x - x, dz = o.z - z, d = Body.len(dx, dz);
            if (d > sight) { continue; }
            if (d < near) { near = d; nearest = o; }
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
        if (to == null) {
            if (b.legion == null || nearest == null) { return; }
            // Opposite threats can cancel out. Keep the line alive between them.
            b.sees = true;
            to = new double[] {b.fx, b.fz, Body.len(nearest.x - b.x, nearest.z - b.z)};
        }
        b.toX = to[0]; b.toZ = to[1];
        b.front = 1e9; b.near = to[2]; b.pressed = 0;
        ground(b);
        for (Body o : battle.bodies) {
            if (!o.alive || !battle.world.hostile(b.side, o.side)) { continue; }
            double a = b.ahead(o.x, o.z), s = Math.abs(b.beside(o.x, o.z));
            if (b.legion != null) {
                // Distance to the footprint, including rounded corners. Do not lock onto
                // someone diagonally beyond the flank guard's reach.
                double sideGap = Math.max(0, s - b.half());
                double endGap = Math.max(0, Math.max(a, -a - (b.ranks - 1) * Block.RANK));
                if (Math.abs(o.y - b.y) <= 2.2 && sideGap * sideGap + endGap * endGap <= 2.75 * 2.75) {
                    b.pressed++;
                }
                if (a > -0.5 && s < b.half() + 0.9 && Math.abs(o.y - b.y) <= 2.2) { b.front = Math.min(b.front, a); }
                continue;
            }
            if (a > -1 && s < b.half() + 1.5) { b.front = Math.min(b.front, a); if (a < Block.POINTS) { b.pressed++; } }
        }
        b.level = b.legion == null && b.near < (b.level ? 17 : 13);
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
        // Once swords meet, individuals turn to cover their flanks. Do not pivot the ranks.
        if (b.legion != null && (b.pressed > 0 || holds || Math.abs(a) < 0.09)) { most = 0; }
        a = Math.max(-most, Math.min(most, a));
        double c = Math.cos(a), s = Math.sin(a), nx = b.fx * c - b.fz * s;
        b.fz = b.fx * s + b.fz * c; b.fx = nx;
        double v = b.front > 24 ? Battle.WALK : b.level ? 0.072 : 0.095;
        // Push of pike: as long as there is room before them they go on, step by step.
        if (b.front < Block.POINTS + 1) { v = b.front < 2.2 ? -0.012 : 0.042 * (1 - Math.min(0.8, b.pressed / (b.files + 1.0))) * (0.3 + battle.heat(b.x, b.z)); }
        else if (b.front > 1e8) { v *= 0.6; }
        if (b.legion != null) {
            // Stop at sword reach. With only a flank in contact let its defenders finish the fight.
            double contact = b.front;
            v = Math.min(0.095, Math.max(0, (contact - 1.45) * 0.08));
            if ((b.pressed > 0 && contact > 3.2) || (a != 0 && b.fx * b.toX + b.fz * b.toZ < .65)) { v = b.speed = 0; }
            if (contact < 2.5) { b.speed = Math.min(b.speed, v); }
        }
        if (holds) { v = Math.min(v, 0); if (b.legion != null) { b.speed = 0; } }
        if (lag > 0.8) { v *= Math.max(0, 1.6 - lag) / 0.8; }
        b.speed += Math.max(-0.006, Math.min(0.004, v - b.speed));
        b.x += b.fx * b.speed; b.z += b.fz * b.speed;
        // A lane between two blocks, for the others to pass through.
        for (Block o : all) {
            if (o == b || o.side != b.side || Math.abs(b.ahead(o.x, o.z)) > 9) { continue; }
            double by = b.beside(o.x, o.z), gap = Math.abs(by) - b.half() - o.half();
            if (gap >= (b.legion == null ? LANE : 1.3)) { continue; }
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
