package noppes.npcs.rework.battle;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * M19: how armies fight. Every man has a will of his own; there is no plan of the whole, only a few habits that make a
 * battle out of a crowd:
 * <ul>
 * <li>they come on at a walk, fall into a trot and run only the last few steps, each in his own measure; who has struck
 * often grows tired: slower steps, longer breath between the blows;</li>
 * <li>at most two go for one enemy; who finds no free man waits behind, or goes round the side with fewer comrades;</li>
 * <li>in front of his man he keeps at arm's length, circles, steps in to strike and steps back;</li>
 * <li>courage comes and goes in patches along the front ({@link #heat}): here they press, there they draw breath behind
 * their shields, so the line bends, breaks and mixes instead of standing straight;</li>
 * <li>the badly hurt give up their place to the man behind them, a few hotheads run in through the gaps;</li>
 * <li>pikemen form blocks ({@link Blocks}) and go forward together; nobody runs into their points but the wild ones, the
 * others stop before them or go round;</li>
 * <li>archers stay back and shoot over the others in volleys; riders go through, wheel and come again.</li>
 * </ul>
 * Pure arithmetic: positions in, wishes out ({@link World} does the rest). One step costs no path search.
 */
final class Battle {
    /** What the battle needs from the game. */
    interface World {
        boolean hostile(int side, int other);
        /** He can walk a step in this direction (unit vector). */
        boolean free(Fighter f, double dx, double dz);
        /** Everybody who watches sees him do this. */
        void act(Fighter f, Move move);
        /** The blow lands now, or is warded off. */
        void strike(Fighter f, Body foe, Move move, boolean warded);
        void shoot(Fighter f, Body foe, boolean high);
        /** How far a horse can go this way (unit vector), up to {@code most} blocks. */
        default double clear(Fighter f, double dx, double dz, double most) { return most; }
        /** Off his horse, to fight on foot. False when he has to stay on it. */
        default boolean dismount(Fighter f) { return false; }
        /** His horse will not go into the pikes. */
        void shy(Fighter f);

        // ---- the ground; on an open field nobody needs any of this

        /** Straight to him (or over the next ten blocks) there is nothing in the way. */
        default boolean open(Fighter f, Body foe) { return true; }
        /** The way round what is in the way, into wayX, wayZ, wayLeft: one of the codes of {@link Fighter#way}. */
        default int way(Fighter f) { return Fighter.UNKNOWN; }
        /** The same for a man who has a ladder to raise: LED, or WAITS while he raises it. */
        default int bear(Fighter f) { return Fighter.UNKNOWN; }
        /** 1 on open ground, less where walls are close about him. */
        default double space(Fighter f) { return 1; }
        /** One step in this direction it goes down deep. */
        default boolean brink(Fighter f, double dx, double dz) { return false; }
        /** Off the ladder he is on. */
        default void drop(Fighter f) { }
        /** Head of an enemy ladder within this distance (x, y, z), or null. */
        default double[] post(Fighter f, double reach) { return null; }
        /** The ladder before him goes over. */
        default boolean topple(Fighter f) { return false; }
        /** Height at which a man can stand there, near this height; NaN when nobody can. */
        default double stand(double x, double y, double z) { return y; }
    }

    /** How far a man looks for an enemy; from where he has his man before him. */
    static final double SIGHT = 34, FACE = 4.2;
    /** Elbow room between comrades, distance between two who fight. */
    static final double ROOM = 2.3, GUARD = 2.5;
    static final double WALK = 0.115, JOG = 0.155, RUN = 0.215, GALLOP = 0.37;

    final List<Body> bodies = new ArrayList<Body>();
    final List<Fighter> fighters = new ArrayList<Fighter>();
    final World world;
    private final Moves moves;
    private final Swarm swarm = new Swarm();
    private final Random rnd;
    private final Pick pick = new Pick();
    private final Elbows elbows = new Elbows();
    private final Crowded crowded = new Crowded();
    final Blocks blocks = new Blocks(this);
    int now;

    Battle(World world, Moves moves, long seed) { this.world = world; this.moves = moves; this.rnd = new Random(seed); }

    void tick() {
        now++;
        for (Body b : bodies) { b.claims = 0; }
        for (Fighter f : fighters) {
            if (f.claimed && (!f.alive || f.foe == null || !f.foe.alive)) { f.claimed = false; }
            if (f.claimed) { f.foe.claims++; }
        }
        swarm.build(bodies);
        blocks.tick();
        for (Fighter f : fighters) {
            if (!f.alive) { continue; }
            f.tired = Math.max(0, f.tired - (f.state == Fighter.State.DUEL ? 0.0015 : 0.004));
            if (now < f.fearUntil && !f.climbs && f.block == null) { flees(f); continue; }
            if (f.climbs) { hang(f); continue; }
            if (f.bears) { bear(f); continue; }
            if (f.block != null) { ranked(f); continue; }
            if (now >= f.thinkAt || f.foe != null && !f.foe.alive) { think(f); }
            if (f.arms == Arms.BOW && !f.mounted) { archer(f); } else if (f.mounted) { rider(f); } else { foot(f); }
        }
    }

    /** Away from it, everybody his own way, until the fright is over. */
    private void flees(Fighter f) {
        double dx = f.x - f.fearX, dz = f.z - f.fearZ, d = Math.max(0.1, Body.len(dx, dz)), t = (f.wild - 0.5) * 1.2, c = Math.cos(t), s = Math.sin(t);
        dx /= d; dz /= d;
        f.hitAt = -1; f.runs = true; f.thinkAt = Math.max(f.thinkAt, f.fearUntil);
        double ux = dx * c - dz * s, uz = dx * s + dz * c, v = f.mounted ? GALLOP * 0.8 : RUN;
        f.lookX = ux; f.lookZ = uz;
        go(f, ux * v, uz * v, 0.05, ROOM - 0.8);
    }
    /** Something terrible comes down there: those near it run, the boldest stay. */
    void scare(int side, double x, double z, double r, int ticks) {
        for (Fighter f : fighters) {
            if (!f.alive || f.side != side || f.bold > 0.93 || Body.len(f.x - x, f.z - z) > r) { continue; }
            f.fearX = x; f.fearZ = z; f.fearUntil = now + ticks / 2 + rnd.nextInt(Math.max(1, ticks));
        }
    }
    void freeze(Fighter f, int ticks) { f.reelUntil = f.busyUntil = now + ticks; f.readyAt = Math.max(f.readyAt, now + ticks + 8); f.hitAt = -1; f.fearUntil = -1; }

    /** On a ladder: both hands on the rungs, he goes up and hopes. */
    private void hang(Fighter f) {
        if (f.block != null) { f.block.remove(f); f.loose = now + 300; }
        f.wx = f.wz = f.shoveX = f.shoveZ = 0; f.hitAt = -1; f.runs = false; f.lostAt = -1; f.wayAt = 0; f.thinkAt = now;
        state(f, Fighter.State.CHARGE);
    }

    /** With a ladder to the wall: he looks neither right nor left. */
    private void bear(Fighter f) {
        if (f.block != null) { f.block.remove(f); f.loose = now + 600; }
        leave(f); f.lostAt = -1; f.hitAt = -1;
        state(f, Fighter.State.CHARGE);
        int k = world.bear(f);
        double v = k == Fighter.LED && now >= f.reelUntil ? JOG * 1.1 : 0;
        f.runs = v > 0;
        if (k != Fighter.UNKNOWN) { f.lookX = f.wayX; f.lookZ = f.wayZ; }
        f.led = true;
        go(f, f.wayX * v, f.wayZ * v, 0.05, k == Fighter.WAITS ? 0.8 : ROOM - 0.6);
    }

    /** No living enemy of this side so near: neither on the ground nor above it, where a blade does not reach. */
    boolean clear(int side, double x, double z, double r) {
        for (Body b : bodies) { if (b.alive && Math.abs(b.x - x) < r && Math.abs(b.z - z) < r && world.hostile(side, b.side)) { return false; } }
        return true;
    }

    /** One of the ways to be glad. */
    Move cheer(Fighter f) {
        if (rnd.nextInt(12) != 0) { return null; }
        Move m = moves.pick(Move.Kind.CHEER, f.arms, f.last, 0, rnd);
        if (m != null) { f.last = f.move = m; f.busyUntil = now + ticks(f, m.length); }
        return m;
    }

    // ---- courage

    /** 0..1: how hot it goes at this place now. Changes over about eleven blocks and five seconds. */
    double heat(double x, double z) { return wave(x, z, 0); }

    /** -1..1: how much this side presses the other one here and now. One gives way, the other follows. */
    double press(Fighter f, Body foe) { return wave(f.x, f.z, 1000 + 37 * f.side) - wave(f.x, f.z, 1000 + 37 * foe.side); }

    private double wave(double x, double z, int which) {
        double u = x / 11 + which * 5, v = z / 11, w = now / 100.0;
        int a = (int) Math.floor(u), b = (int) Math.floor(v), c = (int) Math.floor(w);
        double fu = ease(u - a), fv = ease(v - b), fw = ease(w - c), sum = 0;
        for (int i = 0; i < 8; i++) {
            double k = ((i & 1) == 0 ? 1 - fu : fu) * ((i & 2) == 0 ? 1 - fv : fv) * ((i & 4) == 0 ? 1 - fw : fw);
            sum += k * hash(a + (i & 1), b + (i >> 1 & 1), c + (i >> 2));
        }
        return Math.max(0, Math.min(1, 0.5 + (sum - 0.5) * 1.6));
    }
    private static double ease(double t) { return t * t * (3 - 2 * t); }
    private static double hash(int a, int b, int c) {
        int h = a * 374761393 + b * 668265263 + c * 1274126177;
        h = (h ^ h >>> 13) * 1103515245;
        return ((h ^ h >>> 16) & 0xffff) / 65535.0;
    }

    // ---- whom to fight

    /** Men who may go for one enemy at the same time: mostly man against man; who has waited long joins in. */
    private int room(Fighter f, Body b) {
        if (b.giant) { return f.arms == Arms.BOW ? 60 : 14; }
        int n = (b.mounted ? 3 : b.id % 4 == 0 ? 2 : 1) + (pick.wide ? 1 : 0);
        return Math.min(3, f.state == Fighter.State.WAIT && now - f.since > 90 ? n + 1 : n);
    }

    private final class Pick implements Swarm.Search {
        Fighter f;
        /** They have the upper hand here: he looks past the men in front, as far as he sees. */
        boolean wide;
        Body best, nearest;
        double score, bestAway, nearestAway;
        void go(Fighter who, double sight) {
            f = who; best = nearest = null; score = bestAway = nearestAway = 1e9;
            swarm.rings(who, sight, this);
        }
        @Override public void see(Body b, double dx, double dz, double d) {
            if (!world.hostile(f.side, b.side)) { return; }
            double up = Math.abs(b.y - f.y);
            if (b == f.shun && now < f.shunUntil) { return; }
            if (b.aloft && f.arms != Arms.BOW && up > 3.2) { return; } // nothing a blade can reach
            if (d + up < nearestAway) { nearestAway = d + up; nearest = b; }
            int taken = b.claims - (f.claimed && f.foe == b ? 1 : 0);
            if (taken >= room(f, b)) { return; }
            double s = d + 2 * up + 2.2 * taken - (b == f.foe ? 1.5 : 0);
            // While they run, everybody keeps to what is straight before him: the lines meet along their whole length.
            if (d > 6) { double l = Body.len(f.lookX, f.lookZ); if (l > 0) { s += 0.7 * Math.abs(dx * f.lookZ - dz * f.lookX) / l; } }
            if (b instanceof Fighter && ((Fighter) b).block != null && ((Fighter) b).block.legion == null && !dives(f) && Blocks.before(((Fighter) b).block, f.x, f.z, 14)) { s += 5; } // rather somebody without a pike in his hands
            // A hothead wants the man behind the first one.
            if (f.wild > 0.82 && d > 3 && d < 12) { s -= 3; }
            if (s < score) { score = s; best = b; bestAway = up > 2.2 ? Math.max(d, FACE + 2) : d; }
        }
        @Override public boolean enough(double beyond) { return best != null && score < beyond || !wide && nearest != null && beyond > nearestAway + 12; }
    }

    private void think(Fighter f) {
        f.thinkAt = now + 6 + rnd.nextInt(6);
        pick.go(f, Math.max(SIGHT, f.range + 6));
        Body foe = pick.best;
        if (pick.nearest == null) {
            leave(f);
            if (f.lostAt < 0) { f.lostAt = now; }
            state(f, now - f.lostAt > 25 + (f.id & 31) && clear(f.side, f.x, f.z, 96) ? Fighter.State.CHEER : Fighter.State.IDLE);
            return;
        }
        f.lostAt = -1;
        f.space = world.space(f);
        f.line = world.open(f, foe != null ? foe : pick.nearest);
        if (f.mounted) { thinkRider(f); return; }
        if (f.arms == Arms.BOW) { thinkArcher(f); return; }
        if (f.state == Fighter.State.BACK && now < f.backUntil) { if (f.foe == null || !f.foe.alive) { f.foe = pick.nearest; } return; }
        post(f);
        // Badly hurt: once in a while he lets the next man have his place.
        if (f.health < 0.35 && f.state == Fighter.State.DUEL && now - f.retired > 500 && f.bold < 0.7 && !f.busy(now)) {
            f.retired = now; f.backUntil = now + 50 + rnd.nextInt(50);
            Body from = f.foe != null ? f.foe : pick.nearest;
            leave(f); f.foe = from;
            state(f, Fighter.State.BACK);
            return;
        }
        // The first line is between him and the next free enemy: he waits behind it unless he is wild enough.
        boolean behind = foe == null || pick.bestAway > 5 && pick.nearestAway < pick.bestAway - 2.5 && pick.nearestAway < 7
                && !(f.wild > 0.82 || heat(f.x, f.z) > 0.8 && f.bold > 0.5);
        if (behind) {
            // Many of his own about and few of the enemy: nobody stands and watches, on to the next ones (their archers).
            crowded.count(f, f.x, f.z, 13);
            if (crowded.mates > 3 * crowded.foes + 3) {
                Body near = pick.nearest;
                pick.wide = true;
                pick.go(f, SIGHT + 8);
                pick.wide = false;
                foe = pick.best;
                behind = foe == null;
                if (pick.nearest == null) { pick.nearest = near; }
                if (foe != null) { f.line = world.open(f, foe); }
            }
        }
        // Round the corner there is nobody to wait behind: on, as far as the way goes.
        if (behind && foe != null && !f.line) { behind = false; }
        if (behind) {
            leave(f);
            f.foe = pick.nearest;
            state(f, Fighter.State.WAIT);
            return;
        }
        take(f, foe);
        state(f, !f.line || pick.bestAway > (f.state == Fighter.State.DUEL ? FACE + 1.2 : FACE) ? Fighter.State.CHARGE : Fighter.State.DUEL);
    }

    private void state(Fighter f, Fighter.State s) { if (f.state != s) { f.state = s; f.since = now; } }

    private void take(Fighter f, Body foe) {
        if (f.claimed && f.foe == foe) { return; }
        if (f.claimed && f.foe != null) { f.foe.claims--; }
        f.foe = foe; f.claimed = true; foe.claims++;
        f.bestAway = 1e9; f.bestAt = now;
    }

    void leave(Fighter f) {
        if (f.claimed && f.foe != null) { f.foe.claims--; }
        f.claimed = false; f.foe = null;
    }

    // ---- on foot

    private void foot(Fighter f) {
        double tx = 0, tz = 0, quick = 0.032;
        f.runs = false;
        blows(f);
        Body foe = f.foe;
        if (foe == null || !foe.alive) { go(f, 0, 0, 0.05, ROOM); return; }
        double dx = foe.x - f.x, dz = foe.z - f.z, d = Math.max(0.01, Body.len(dx, dz)), nx = dx / d, nz = dz / d;
        double heat = heat(f.x, f.z), press = press(f, foe);
        f.lookX = nx; f.lookZ = nz;
        if (now < f.postUntil && (d > 3.2 || Math.abs(foe.y - f.y) > 2.2)) { guard(f); return; }
        f.led = false;
        if (!f.line && (f.state == Fighter.State.CHARGE || f.state == Fighter.State.WAIT)) { round(f, d, nx, nz); return; }
        switch (f.state) {
            case CHARGE: {
                if (f.holds && d > 9) { break; } // an army that holds its ground lets them come
                // The bold break into a run earlier than the others.
                double rush = 4.5 + 7 * f.bold, v = d > rush + 9 ? WALK : d > rush ? JOG : RUN;
                f.runs = v > WALK;
                tx = nx * v; tz = nz * v;
                if (d < 2.9 && f.readyAt <= now + 12 && !f.busy(now)) { begin(f, moves.pick(Move.Kind.CHARGE, f.arms, f.edge, f.last, 1, rnd)); state(f, Fighter.State.DUEL); }
                nearer(f, d);
                break;
            }
            case DUEL: {
                boolean lunging = f.hitAt >= now;
                // Where it is hot he goes in and the other gives way; where it is not both stay behind their guard.
                double g = GUARD - 0.5 * press + (heat < 0.3 ? 0.6 : 0);
                if (f.arms == Arms.SPEAR) { g += 0.5; } else if (f.arms == Arms.PIKE) { g += 1.6; }
                double r = d - g, in = r > 0 ? Math.min(0.10, 0.02 + r * 0.08) : Math.max(-0.065, r * 0.08);
                if (press < -0.12 && d < GUARD + 1.2) { in += press * 0.075; } // step by step back
                if (lunging) { in = d > strikes(f) ? 0.05 + 0.08 * f.move.step : 0; quick = 0.065; }
                if (now >= f.turnAt) { f.turnAt = now + 25 + rnd.nextInt(55); if (rnd.nextInt(5) < 3) { f.hand = -f.hand; } }
                double side = lunging ? 0 : f.hand * (0.014 + 0.024 * f.wild) * (heat > 0.33 ? 1 : 0.6);
                tx = nx * in - nz * side; tz = nz * in + nx * side;
                if (f.hitAt < 0 && !f.busy(now) && now >= f.reelUntil && now >= f.readyAt && d <= f.reach + 1.1) {
                    begin(f, moves.pick(Move.Kind.ATTACK, f.arms, f.edge, f.last, heat, rnd));
                } else if (!f.busy(now) && now + 14 < f.readyAt && rnd.nextInt(60) == 0) {
                    show(f, moves.pick(Move.Kind.FEINT, f.arms, f.edge, null, heat, rnd));
                }
                nearer(f, d);
                break;
            }
            case WAIT: {
                // Behind the first line, a little nearer where it is hot; round the end where there are fewer comrades.
                double keep = f.arms == Arms.SPEAR ? 3.0 : 3.9 + 6 * (1 - f.bold) - 0.8 * press, r = d - keep;
                double in = r > 0 ? Math.min(r > 7 ? JOG : 0.105, r * 0.05) : Math.max(-0.07, r * 0.06);
                f.runs = in > WALK;
                if (now >= f.turnAt) { f.turnAt = now + 24 + rnd.nextInt(24); drift(f, nx, nz); }
                double side = f.drift * (0.035 + 0.075 * f.wild) * (r > 3 ? 0.5 : 1);
                tx = nx * in - nz * side; tz = nz * in + nx * side;
                if ((f.arms == Arms.SPEAR || f.arms == Arms.PIKE) && f.hitAt < 0 && !f.busy(now) && now >= f.readyAt && d <= f.reach + 1.0) {
                    begin(f, moves.pick(Move.Kind.ATTACK, f.arms, f.edge, f.last, heat, rnd)); // between the two before him
                } else if (!f.busy(now) && rnd.nextInt(170) == 0) { show(f, moves.pick(Move.Kind.TAUNT, f.arms, null, heat, rnd)); }
                break;
            }
            case BACK: {
                double v = d < 6.5 ? 0.085 : 0;
                tx = -nx * v; tz = -nz * v;
                break;
            }
            default: break;
        }
        points(f, tx, tz);
        go(f, px, pz, quick, f.state == Fighter.State.CHARGE ? ROOM - 0.35 : f.state == Fighter.State.WAIT ? ROOM + 0.5 : ROOM);
    }

    /** Something is in the way: along the way of his side, up a ladder, or, where there is no way, out of their reach until there is one. */
    private void round(Fighter f, double d, double nx, double nz) {
        if (now >= f.wayAt) { f.way = world.way(f); f.wayAt = now + (f.way == Fighter.WAITS ? 2 : 3 + (f.id & 3)); f.packed = f.way == Fighter.LED && crowded.count(f, f.x + f.wayX * 1.6, f.z + f.wayZ * 1.6, 2) >= 5; }
        double tx = 0, tz = 0;
        boolean above = f.keeps && f.y - f.foe.y > 2.2 && d > 4;
        if ((f.holds || above && f.way == Fighter.LED && f.wayLeft > 30) && d > 9 && f.way != Fighter.UNKNOWN) { go(f, 0, 0, 0.05, ROOM); return; }
        switch (f.way) {
            case Fighter.LED: {
                double v = f.wayLeft > 16 + 7 * f.bold ? WALK : f.wayLeft > 5 + 7 * f.bold ? JOG : RUN;
                if (f.packed) { v = 0.045; } // no use pushing
                f.led = true; f.runs = v > WALK;
                tx = f.wayX * v; tz = f.wayZ * v;
                f.lookX = f.wayX; f.lookZ = f.wayZ;
                nearer(f, f.wayLeft);
                break;
            }
            case Fighter.WAITS: f.led = true; f.bestAt = now; break;
            case Fighter.CUT: {
                // Under a wall without a ladder: not so near that everything thrown from it hits him.
                if (f.keeps) { f.bestAt = now; f.stuck = false; break; }
                double keep = 13 + 8 * f.bold, r = d - keep, v = r > 1 ? Math.min(WALK, r * 0.05) : r < -2 ? -0.075 : 0;
                tx = nx * v; tz = nz * v;
                f.bestAt = now; f.stuck = false;
                if (!f.busy(now) && rnd.nextInt(260) == 0) { show(f, moves.pick(Move.Kind.TAUNT, f.arms, null, 0.5, rnd)); }
                break;
            }
            default: {
                double v = d > 6 ? WALK : 0.05;
                tx = nx * v; tz = nz * v;
                nearer(f, d);
            }
        }
        go(f, tx, tz, 0.05, f.packed && f.led ? ROOM - 0.1 : f.led ? ROOM - 0.7 : ROOM);
    }

    /** Their ladder leans at his wall: a few men go to its head, wait there for the first one up, or push it over. */
    private void post(Fighter f) {
        if (f.mounted || f.arms == Arms.BOW || f.health < 0.2) { return; }
        double[] p = world.post(f, now < f.postUntil ? 16 : 13);
        if (p == null) { f.postUntil = 0; return; }
        double d = Body.len(p[0] - f.x, p[2] - f.z);
        if (d > 3.5 && now >= f.postUntil && crowded.count(f, p[0], p[2], 3) >= 5) { return; }
        f.postX = p[0]; f.postZ = p[2]; f.postUntil = now + 22;
    }

    private void guard(Fighter f) {
        double dx = f.postX - f.x, dz = f.postZ - f.z, d = Math.max(0.01, Body.len(dx, dz)), v = d > 5 ? JOG : d > 1.5 ? 0.08 : d < 1 ? -0.04 : 0;
        f.runs = v > WALK; f.bestAt = now;
        if (d < 8) { f.lookX = dx / d; f.lookZ = dz / d; }
        if (d < 1.9 && !f.busy(now) && now >= f.readyAt && rnd.nextInt(480) == 0 && world.topple(f)) {
            Move m = moves.pick(Move.Kind.SHOVE, Arms.PIKE, null, 1, rnd);
            if (m != null) { show(f, m); }
            f.readyAt = now + 60;
        }
        go(f, dx / d * v, dz / d * v, 0.04, 1.3);
    }

    /** Wild enough to jump in between the pikes. */
    private boolean dives(Fighter f) { return f.wild > 0.86 || f.wild > 0.6 && heat(f.x, f.z) > 0.8; }

    private double px, pz;
    /** Pikes before him: he does not walk into the points but along them, to the end of the block. His own men make room for them. */
    private void points(Fighter f, double tx, double tz) {
        px = tx; pz = tz;
        for (Block b : blocks.all) {
            if (!b.level) { continue; }
            double a = b.ahead(f.x, f.z), s = b.beside(f.x, f.z), wide = b.half() + 1.2;
            if (a > Block.POINTS + 2 || Math.abs(s) > wide) { continue; }
            double way = s == 0 ? f.hand : Math.signum(s);
            if (b.side == f.side) {
                // His own pikes: round their end into the fight, not through the ranks and not under the points.
                if (a > Block.POINTS || a < -b.ranks * Block.RANK - 2.5 || f.state == Fighter.State.DUEL && a > 1) { continue; }
                double on = px * b.fx + pz * b.fz, k = f.state == Fighter.State.WAIT ? 0.05 : 0.12;
                if (on > 0) { px -= b.fx * on * 0.85; pz -= b.fz * on * 0.85; }
                px -= b.fz * way * k; pz += b.fx * way * k;
                continue;
            }
            if (a < 0.4) { continue; }
            if (!world.hostile(f.side, b.side) || dives(f) || a < 1.9) { continue; } // already inside: now they cannot reach him
            double in = -(px * b.fx + pz * b.fz), room = a - Block.POINTS;
            if (room < 0) { px += b.fx * (Math.max(0, in) + 0.05); pz += b.fz * (Math.max(0, in) + 0.05); }
            else if (in > 0) { double k = in * (1 - room / 2); px += b.fx * k; pz += b.fz * k; }
            if (f.state != Fighter.State.DUEL || f.foe instanceof Fighter && ((Fighter) f.foe).block == b) { px -= b.fz * way * 0.045; pz += b.fx * way * 0.045; }
        }
    }

    // ---- pikes

    private Body aim;
    private double aimed;
    private final class Aim implements Swarm.Visit {
        Fighter f; double fx, fz;
        /** Around a place before him: the one most in line with his pike, near its point. */
        @Override public void see(Body b, double dx, double dz, double d) {
            if (b.side == f.side || Math.abs(b.y - f.y) > 2.5 || !world.hostile(f.side, b.side)) { return; }
            double ox = b.x - f.x, oz = b.z - f.z, a = ox * fx + oz * fz, s = Math.abs(-ox * fz + oz * fx);
            if (a < 1.2 || a > f.reach + 0.35 || s > 0.5 + a * 0.24) { return; }
            double k = s + 0.35 * Math.abs(a - 3.8) - (b.mounted ? 1.5 : 0);
            if (k < aimed) { aimed = k; aim = b; }
        }
    }
    private final Aim aiming = new Aim();

    /** Prefer a nearby attacker, keeping a current duel unless a closer threat intervenes. */
    private final class Sword implements Swarm.Visit {
        Fighter f;
        @Override public void see(Body o, double dx, double dz, double distance) {
            if (!o.alive || o.side == f.side || Math.abs(o.y - f.y) > 2.2 || !world.hostile(f.side, o.side)) { return; }
            Block b = f.block;
            double front = dx * b.fx + dz * b.fz;
            double score = distance + .16 * Math.abs(dx * b.fz - dz * b.fx) - .08 * front;
            if (o == f.foe) { score -= .32; }
            if (o instanceof Fighter && ((Fighter) o).foe == f) { score -= .42; }
            if (distance > f.reach) { score += 1.2; }
            if (score < aimed && world.open(f, o)) { aim = o; aimed = score; }
        }
    }
    private final Sword sword = new Sword();

    /** At his place in the block. */
    private void ranked(Fighter f) {
        Block b = f.block;
        state(f, Fighter.State.BLOCK);
        f.lostAt = -1; f.stuck = false;
        double sx = b.slotX(f.rank, f.file), sz = b.slotZ(f.rank, f.file), dx = sx - f.x, dz = sz - f.z, d = Body.len(dx, dz);
        double v = d < 0.05 ? 0 : Math.min(d * 0.22, d > 4 ? JOG : WALK);
        f.runs = d > 5;
        blows(f);
        f.lookX = b.fx; f.lookZ = b.fz;
        if (d > 4 && !b.level) { f.lookX = dx / d; f.lookZ = dz / d; }
        else if (f.hitAt >= 0 && f.foe != null) { // the point follows the man, a little
            double ox = f.foe.x - f.x, oz = f.foe.z - f.z, o = Math.max(0.1, Body.len(ox, oz)), c = (ox * b.fx + oz * b.fz) / o;
            if (b.legion != null || c > 0.9) { f.lookX = ox / o; f.lookZ = oz / o; }
        }
        if (b.legion != null) {
            // Look at the opponent between swings, including during recovery. Never retarget a wind-up.
            if (f.hitAt < 0 && now >= f.thinkAt) {
                aim = null; aimed = Double.MAX_VALUE; sword.f = f;
                swarm.around(f, f.x, f.z, f.reach + 1.1, sword);
                f.foe = aim;
                f.thinkAt = now + 3 + rnd.nextInt(3);
            }
            Body threat = f.foe;
            if (threat != null && threat.alive && world.hostile(f.side, threat.side)
                    && Math.abs(threat.y - f.y) <= 2.2 && f.distance(threat) <= f.reach + 1.2) {
                double distance = Math.max(.01, f.distance(threat));
                double ux = (threat.x - f.x) / distance, uz = (threat.z - f.z) / distance;
                f.lookX = ux; f.lookZ = uz;
                if (f.hitAt < 0 && !f.busy(now) && now >= f.reelUntil && now >= f.readyAt
                        && distance <= f.reach && world.open(f, threat)) {
                    begin(f, moves.pick(Move.Kind.ATTACK, f.arms, f.edge, f.last, heat(f.x, f.z), rnd));
                }
                // A short step out of line is enough to meet a flanker. Ease back when he moves on.
                if (ux * b.fx + uz * b.fz < .65 && now >= f.reelUntil && !f.holds && world.open(f, threat)) {
                    double step = Math.min(1.25, Math.max(0, distance - strikes(f)));
                    double tx = ux * step - dx, tz = uz * step - dz;
                    double leash = Math.min(1, 1.25 / Math.max(.01, Body.len(tx, tz)));
                    dx += leash * tx; dz += leash * tz;
                    d = Body.len(dx, dz);
                    v = Math.min(.09, d * .18);
                }
            }
        } else if (b.level && f.rank < 3 && d < 1.8 && f.hitAt < 0 && !f.busy(now) && now >= f.reelUntil && now >= f.readyAt) {
            aim = null; aimed = 9; aiming.f = f; aiming.fx = b.fx; aiming.fz = b.fz;
            swarm.around(f, f.x + b.fx * 3, f.z + b.fz * 3, 2.9, aiming);
            if (aim != null) {
                f.foe = aim;
                begin(f, moves.pick(f.distance(aim) < 2 ? Move.Kind.SHOVE : Move.Kind.ATTACK, Arms.PIKE, f.last, heat(f.x, f.z), rnd));
            } else { f.readyAt = now + 3 + rnd.nextInt(4); }
        }
        go(f, d < 0.05 ? 0 : dx / d * v, d < 0.05 ? 0 : dz / d * v, 0.03, 1.05);
    }

    /** At this distance he does not step in any further. */
    private static double strikes(Fighter f) { return Math.max(1.35, Math.min(f.reach - 0.35, 1.7)); }

    /** He gets nowhere with his man for some seconds: a way round, or another man. */
    private void nearer(Fighter f, double d) {
        if (d <= f.reach + 0.6 || d < f.bestAway - 0.7) { f.bestAway = d; f.bestAt = now; f.stuck = false; return; }
        int since = now - f.bestAt;
        f.stuck = since > 25;
        if (since > 140) { f.shun = f.foe; f.shunUntil = now + 200; f.stuck = false; leave(f); f.thinkAt = now; }
    }

    private final class Crowded implements Swarm.Visit {
        int side, mates, foes;
        int count(Fighter f, double x, double z, double r) { side = f.side; mates = foes = 0; swarm.around(f, x, z, r, this); return mates; }
        @Override public void see(Body b, double dx, double dz, double d) { if (b.side == side) { mates++; } else { foes++; } }
    }

    /** Which way round: to the side with fewer comrades, and on in that direction once he has begun. */
    private void drift(Fighter f, double nx, double nz) {
        double fx = f.x + nx * 1.2, fz = f.z + nz * 1.2, s = 3.6;
        int left = crowded.count(f, fx - nz * s, fz + nx * s, 2.6), right = crowded.count(f, fx + nz * s, fz - nx * s, 2.6);
        int by = left - right;
        if (Math.abs(by) >= 2) { f.drift = by > 0 ? -1 : 1; }
        else if (left >= 5 && right >= 5) { f.drift = 0; }
        else if (f.drift == 0 && rnd.nextInt(3) == 0) { f.drift = f.hand; }
    }

    private final class Elbows implements Swarm.Visit {
        Fighter f; double room, px, pz;
        /** Where he wants to go, and the comrade in his way there. */
        double wx, wz, near;
        @Override public void see(Body b, double dx, double dz, double d) {
            boolean mate = b.side == f.side;
            if (mate && d < near && dx * wx + dz * wz > 0.72 * d) { near = d; }
            double r = (mate ? room : b == f.foe ? 1.5 : 2.1) + (b.mounted || f.mounted ? 0.9 : 0);
            if (d >= r) { return; }
            if (d < 0.05) { double a = (f.id * 7 + b.id) * 0.9; dx = Math.cos(a) * 0.05; dz = Math.sin(a) * 0.05; d = 0.05; }
            double w = (r - d) / r;
            w = (f.block != null ? 0.1 : 0.3) * w * (1 + 2 * w) / d;
            px -= dx * w; pz -= dz * w;
        }
    }

    /** From wish to step: elbow room, weight of the body, ground. */
    private void go(Fighter f, double tx, double tz, double quick, double room) {
        room *= f.space;
        elbows.f = f; elbows.room = room; elbows.px = elbows.pz = 0;
        double want = Body.len(tx, tz);
        elbows.near = f.block != null || f.mounted ? 0 : 1e9; elbows.wx = want < 1e-6 ? 0 : tx / want; elbows.wz = want < 1e-6 ? 0 : tz / want;
        swarm.around(f, f.x, f.z, f.mounted ? room + 0.9 : room, elbows);
        // Nobody walks into the back of the man before him.
        if (elbows.near > 0 && elbows.near < room) { double k = Math.max(0, (elbows.near - 1.2) / (room - 1.2)); tx *= k; tz *= k; }
        double pace = f.block != null ? 1 : f.pace * f.tempo * (1 - 0.25 * f.tired) * (1 + 0.1 * Math.sin(now * 0.05 + f.id * 1.7));
        if (f.mounted) {
            // A horse does not step aside: the others only bend its way a little, and never turn one that stands.
            double push = Body.len(elbows.px, elbows.pz), may = 0.4 * want;
            if (push > may) { elbows.px *= may / push; elbows.pz *= may / push; }
        }
        double most = f.runs ? RUN * 1.25 : 0.135, wx = tx * pace + elbows.px, wz = tz * pace + elbows.pz, l = Body.len(wx, wz);
        if (l > most && !f.mounted) { wx *= most / l; wz *= most / l; }
        if (now < f.reelUntil) { wx *= 0.15; wz *= 0.15; }
        double ax = wx - f.wx, az = wz - f.wz, a = Body.len(ax, az);
        if (a > quick) { ax *= quick / a; az *= quick / a; }
        wx = f.wx + ax; wz = f.wz + az;
        l = Body.len(wx, wz);
        if (l > 0.012 && !world.free(f, wx / l, wz / l)) {
            boolean found = false;
            for (int i = 0; i < 4 && !found; i++) {
                double t = Math.toRadians(i < 2 ? 40 : 80) * ((i & 1) == 0 ? f.hand : -f.hand), c = Math.cos(t), s = Math.sin(t);
                double ux = (wx * c - wz * s) / l, uz = (wx * s + wz * c) / l;
                if (world.free(f, ux, uz)) { wx = ux * l * c; wz = uz * l * c; if (i >= 2) { wx = ux * l * 0.5; wz = uz * l * 0.5; } found = true; }
            }
            if (!found) { wx = wz = 0; }
        }
        f.wx = wx; f.wz = wz;
        if (now < f.overUntil) { f.wx = f.wz = 0; return; } // over the edge
        if (f.shoveX != 0 || f.shoveZ != 0) {
            double s = Body.len(f.shoveX, f.shoveZ);
            if (s < 0.02 || !world.free(f, f.shoveX / s, f.shoveZ / s)) { f.shoveX = f.shoveZ = 0; }
            else { f.shoveX *= 0.72; f.shoveZ *= 0.72; }
        }
    }

    // ---- blows

    private void show(Fighter f, Move m) {
        if (m == null) { return; }
        f.move = m; f.busyUntil = now + ticks(f, m.length);
        world.act(f, m);
    }

    /** As long as it takes this man. */
    private static int ticks(Fighter f, int n) { return Math.max(1, (int) Math.round(n / f.tempo)); }

    private void begin(Fighter f, Move m) {
        if (m == null) { return; }
        show(f, m);
        f.last = m; f.hitAt = now + ticks(f, m.hit); f.wardAt = f.hitAt - 4; f.warded = false;
        // Then he gets his breath back: longer when he is tired and where it is not hot.
        double wait = f.delay * (1.1 + 0.5 * rnd.nextDouble()) * (1 + 0.5 * f.tired) * (heat(f.x, f.z) < 0.33 ? 1.35 : 1);
        f.readyAt = now + Math.max(ticks(f, m.length) + 4 + rnd.nextInt(10), (int) Math.round(wait));
        f.tired = Math.min(1, f.tired + (m.heavy ? 0.12 : 0.08));
    }

    /** Carries out the blow he has begun. */
    private void blows(Fighter f) {
        if (f.hitAt < 0) { return; }
        Body foe = f.foe;
        boolean there = foe != null && foe.alive && f.distance(foe) <= f.reach + (f.mounted ? 0.9 : 0.45) && Math.abs(foe.y - f.y) < 2.2;
        if (now == f.wardAt && there && foe instanceof Fighter) { f.warded = ward(f, (Fighter) foe); }
        if (now < f.hitAt) { return; }
        f.hitAt = -1;
        if (!there) { return; }
        // The wind-up gave the attacker four ticks to get behind the guard.
        if (f.warded && foe instanceof Fighter && !canWard(f, (Fighter) foe)) { f.warded = false; }
        world.strike(f, foe, f.move, f.warded);
        double d = Math.max(0.1, f.distance(foe)), push = f.move.push * (f.warded ? 0.6 : 1);
        if (foe instanceof Fighter && !foe.mounted) {
            Fighter o = (Fighter) foe;
            if (o.climbs) { // hands off the rungs
                if (!f.warded && rnd.nextInt(100) < (f.move.heavy ? 80 : 45)) { world.drop(o); }
                return;
            }
            if (!f.warded && (o.block == null || o.block.legion != null) && rnd.nextInt(100) < (f.move.heavy ? 55 : 14) && world.brink(o, (o.x - f.x) / d, (o.z - f.z) / d)) {
                o.overUntil = now + 14; o.shoveX = (o.x - f.x) / d * 0.27; o.shoveZ = (o.z - f.z) / d * 0.27; o.hitAt = -1; o.reelUntil = now + 20;
                return;
            }
            o.shoveX += (foe.x - f.x) / d * push; o.shoveZ += (foe.z - f.z) / d * push;
            if (!f.warded) {
                if (now >= o.reelUntil && rnd.nextInt(100) < (f.mounted ? Body.len(f.vx, f.vz) > 0.2 ? 45 : 15 : f.move.heavy ? 22 : 0)) { fell(o); } else { hurt(o, f.move.heavy ? 14 : 8, f.move.heavy); }
            }
        }
    }

    /** Hit: he staggers; a light hit does not stop a blow that is under way. */
    void hurt(Fighter o, int ticks, boolean hard) {
        if (!o.alive || o.mounted) { return; }
        if (o.hitAt >= now && !hard) { return; }
        o.hitAt = -1; o.reelUntil = now + ticks;
        show(o, moves.pick(Move.Kind.HURT, o.arms, null, hard ? 1 : 0, rnd));
    }

    /** Thrown to the ground: he lies, rolls over and gets up again. */
    private void fell(Fighter o) {
        Move m = moves.pick(Move.Kind.DOWN, o.arms, null, 0, rnd);
        if (m == null || !o.alive || o.mounted) { return; }
        o.hitAt = -1; o.reelUntil = now + ticks(o, m.length);
        show(o, m);
    }

    static boolean canWard(Fighter by, Fighter o) {
        double facing = noppes.npcs.rework.shield.Guard.facing(o.lookX, o.lookZ, by.x - o.x, by.z - o.z);
        return o.shield || o.arms == Arms.SHIELD ? noppes.npcs.rework.shield.Guard.covers(facing) : facing >= 0.2;
    }

    /** Shield or blade in the way in time. Not from behind, not in the middle of his own blow. */
    private boolean ward(Fighter by, Fighter o) {
        if (now < o.reelUntil || o.mounted || o.climbs) { return false; }
        if (!canWard(by, o)) { return false; }
        boolean armed = o.arms != Arms.BOW && o.arms != Arms.FISTS;
        if (o.hitAt >= now) { // both strike at once: the blades meet, and neither blow gets through
            if (!armed || o.foe != by || rnd.nextInt(100) >= 40) { return false; }
            o.hitAt = -1;
            return true;
        }
        double chance = o.arms == Arms.SHIELD ? now < o.openUntil ? 0.1 : 0.66 : armed ? 0.34 : 0.05;
        if (rnd.nextDouble() > chance * by.move.ward) { return false; }
        if (o.arms == Arms.SHIELD) { // so many blows, and the arm gives in: he stands open for a while
            o.guard = Math.min(1, o.guard + (now - o.guardAt) / 260.0); o.guardAt = now;
            o.guard -= by.move.heavy || by.arms == Arms.HEAVY ? 0.36 : by.edge == Edge.AXE ? 0.24 : by.edge == Edge.BLUNT ? 0.19 : 0.13;
            if (o.guard <= 0) { o.guard = 0.6; o.openUntil = now + 50; }
        }
        show(o, moves.pick(Move.Kind.BLOCK, o.arms, null, 0, rnd));
        return true;
    }

    // ---- bow

    private void thinkArcher(Fighter f) {
        leave(f);
        state(f, Fighter.State.SHOOT);
        f.foe = pick.nearest;
    }

    private Body mark;
    private int seen;
    private final class Marks implements Swarm.Search {
        Fighter f;
        @Override public void see(Body b, double dx, double dz, double d) {
            if (d > f.range || !world.hostile(f.side, b.side)) { return; }
            if (d < 5 && seen > 0) { return; }
            // Any of them, all alike; their archers are worth more than one in the melee between his own men.
            int worth = b instanceof Fighter && ((Fighter) b).arms == Arms.BOW ? 3 : 1;
            seen += worth;
            if (rnd.nextInt(seen) < worth) { mark = b; }
        }
        @Override public boolean enough(double beyond) { return false; }
    }
    private final Marks marks = new Marks();

    private void archer(Fighter f) {
        f.runs = false;
        Body foe = f.foe;
        if (foe == null || !foe.alive) { shots(f); go(f, 0, 0, 0.05, ROOM + 0.2); return; }
        double dx = foe.x - f.x, dz = foe.z - f.z, d = Math.max(0.01, Body.len(dx, dz)), nx = dx / d, nz = dz / d;
        f.lookX = nx; f.lookZ = nz;
        double stand = Math.max(8, Math.min(18, f.range * 0.62)), v = 0;
        boolean apart = Math.abs(foe.y - f.y) > 3; // one of them stands on a wall: he shoots from where he is
        if (d < stand - 2.5 && !apart) { v = d < 6 ? -0.13 : -0.075; } else if (d > Math.min(stand + (apart ? 9 : 5), f.range * 0.9)) { v = f.holds ? 0 : WALK; }
        double tx = nx, tz = nz;
        if (v > 0 && !f.line) {
            if (now >= f.wayAt) { f.wayAt = now + 5; f.way = world.way(f); }
            if (f.way == Fighter.LED) { tx = f.wayX; tz = f.wayZ; f.led = true; } else if (f.way != Fighter.UNKNOWN) { v = 0; }
        } else { f.led = false; }
        if (f.busy(now)) { v *= 0.15; }
        shots(f);
        if (d < 2.6) { // they are upon him
            if (f.hitAt < 0 && !f.busy(now) && now >= f.readyAt - f.shotDelay / 2) { begin(f, moves.pick(Move.Kind.ATTACK, Arms.FISTS, f.last, 0.5, rnd)); }
        } else if (f.hitAt < 0 && !f.busy(now) && now >= f.readyAt && now >= f.reelUntil) {
            mark = null; seen = 0; marks.f = f;
            swarm.rings(f, f.range, marks);
            if (mark != null) {
                Move m = moves.pick(Move.Kind.SHOOT, Arms.BOW, null, 0, rnd);
                if (m != null) {
                    f.foe = mark; show(f, m); f.last = m; f.hitAt = now + ticks(f, m.hit); f.wardAt = -1;
                    // The company looses together: everybody waits for the same beat, a few hands are slower.
                    int beat = Math.max((int) (m.length / 0.85) + 4, f.shotDelay);
                    f.readyAt = (now / beat + 1) * beat + rnd.nextInt(9);
                }
            } else { f.readyAt = now + 10; }
        }
        go(f, tx * v, tz * v, 0.05, d < 6 ? ROOM + 0.2 : ROOM + 1.1); // a loose line shoots better than a knot
    }

    private void shots(Fighter f) {
        if (f.hitAt < 0) { return; }
        if (f.move == null || f.move.kind != Move.Kind.SHOOT) { blows(f); return; }
        if (now < f.hitAt) { return; }
        f.hitAt = -1;
        Body foe = f.foe;
        if (foe == null || !foe.alive) { return; }
        double dx = foe.x - f.x, dz = foe.z - f.z, d = Math.max(0.01, Body.len(dx, dz));
        // Over the heads of those before him, or far: in a high arc.
        boolean high = d > 20 || crowded.count(f, f.x + dx / d * 3, f.z + dz / d * 3, 2.2) > 0 || d > 12 && crowded.count(f, f.x + dx / d * 7, f.z + dz / d * 7, 2.2) > 0;
        world.shoot(f, foe, high);
    }

    // ---- on horseback

    private void thinkRider(Fighter f) {
        if (f.state == Fighter.State.WHEEL && now - f.since < 70) { return; }
        if (f.state == Fighter.State.RIDE && now >= f.tightUntil && f.foe != null && f.foe.alive && now - f.since < 90) { return; }
        // Not the next one but one he can gallop at, and right through. Once he has been through them, many a one goes for the archers.
        Body goal = pick.best != null ? pick.best : pick.nearest;
        if ((f.hunts || f.bold > 0.7) && now >= f.tightUntil) {
            bow = null; bowAway = 1e9; bows.f = f;
            swarm.rings(f, 60, bows);
            if (bow != null) { goal = bow; }
        }
        leave(f);
        f.foe = goal; f.bestAt = now;
        double dx = goal.x - f.x, dz = goal.z - f.z, d = Math.max(0.01, Body.len(dx, dz));
        f.lookX = dx / d; f.lookZ = dz / d;
        state(f, Fighter.State.RIDE);
        f.since = now;
    }

    private Body bow;
    private double bowAway;
    private final class Bows implements Swarm.Search {
        Fighter f;
        @Override public void see(Body b, double dx, double dz, double d) {
            if (d >= bowAway || !(b instanceof Fighter) || ((Fighter) b).arms != Arms.BOW || b.mounted || !world.hostile(f.side, b.side)) { return; }
            bow = b; bowAway = d;
        }
        @Override public boolean enough(double beyond) { return bow != null && beyond > bowAway; }
    }
    private final Bows bows = new Bows();

    private Body beside;
    private double besideAway;
    private final class Reach implements Swarm.Visit {
        Fighter f; double x, z;
        @Override public void see(Body b, double dx, double dz, double d) {
            if (b.side == f.side || !world.hostile(f.side, b.side) || d >= besideAway) { return; }
            if ((dx + x) * f.lookX + (dz + z) * f.lookZ > -0.3) { beside = b; besideAway = d; }
        }
    }
    private final Reach reaching = new Reach();

    private void rider(Fighter f) {
        f.runs = true;
        if (f.hitAt >= 0) { blows(f); }
        if (f.hitAt < 0 && now >= f.readyAt) {
            // The blow lands a good while after it begins: he strikes at the man he will be beside by then.
            Move m = moves.pick(Move.Kind.RIDE, f.arms, f.edge, f.last, 1, rnd);
            double lead = m == null ? 0 : Body.len(f.vx, f.vz) * ticks(f, m.hit);
            beside = null; besideAway = 1e9; reaching.f = f; reaching.x = f.lookX * lead; reaching.z = f.lookZ * lead;
            swarm.around(f, f.x + reaching.x, f.z + reaching.z, f.reach + 0.4, reaching);
            if (beside != null) {
                f.foe = beside;
                // In world coordinates a rider facing +Z has his right hand towards -X.
                double right = f.lookX * (beside.z - f.z) - f.lookZ * (beside.x - f.x);
                begin(f, moves.riding(m, f.arms, f.edge, right));
            }
        }
        // A horse at a gallop does not go round a man on foot: it throws him down, and loses some of its way.
        if (Body.len(f.vx, f.vz) > 0.22 && now >= f.trampleAt) {
            beside = null; besideAway = 1e9; reaching.f = f; reaching.x = f.lookX; reaching.z = f.lookZ;
            swarm.around(f, f.x + f.lookX, f.z + f.lookZ, 0.95, reaching);
            if (beside instanceof Fighter && !beside.mounted && Math.abs(beside.y - f.y) < 1.6) {
                Fighter o = (Fighter) beside;
                f.trampleAt = now + 7;
                double side = o.id % 2 == 0 ? 1 : -1;
                o.shoveX += f.vx * 0.9 - f.lookZ * side * 0.12; o.shoveZ += f.vz * 0.9 + f.lookX * side * 0.12;
                if (now >= o.reelUntil && (o.block == null || o.block.legion != null)) { fell(o); }
            }
        }
        double wx = f.lookX, wz = f.lookZ, v = GALLOP;
        // No horse runs into a wall of points: it shies, and he turns away along them. A few are too fast to stop.
        for (Block b : blocks.all) {
            if (!b.level || !world.hostile(f.side, b.side) || !Blocks.before(b, f.x, f.z, Block.POINTS + 4.5) || f.lookX * b.fx + f.lookZ * b.fz > -0.3) { continue; }
            if (f.shyAt > now) { v *= 0.45; break; }
            if (f.wild > 0.85 && b.ahead(f.x, f.z) < Block.POINTS + 3) { break; }
            f.shyAt = now + 40;
            double way = b.beside(f.x, f.z) >= 0 ? 1 : -1, out = b.half() + 7 + rnd.nextInt(8);
            f.outX = b.x - b.fz * way * out + b.fx * 9; f.outZ = b.z + b.fx * way * out + b.fz * 9;
            state(f, Fighter.State.WHEEL); f.since = now;
            world.shy(f);
            break;
        }
        Body foe = f.foe;
        double going = Body.len(f.vx, f.vz);
        if (f.state == Fighter.State.RIDE && foe != null) {
            double dx = foe.x - f.x, dz = foe.z - f.z, d = Math.max(0.01, Body.len(dx, dz));
            if (f.holds && d > 16) { go(f, 0, 0, 0.03, 1.8); return; }
            if (!f.line) {
                // Trees, houses, a wall: at a trot along the way horses can take; none there: he gets off, or stays out of bowshot.
                if (now >= f.wayAt) { f.wayAt = now + 4; f.way = world.way(f); f.line = world.open(f, foe); }
                f.led = f.way == Fighter.LED;
                if (f.way != Fighter.CUT) { f.cutSince = -1; } else if (f.cutSince < 0) { f.cutSince = now; }
                else if (now - f.cutSince > 50 && d < 26 && !f.busy(now) && world.dismount(f)) { f.cutSince = -1; f.line = true; leave(f); f.thinkAt = now; go(f, 0, 0, 0.05, ROOM); return; }
                if (now - f.since > 80) { f.thinkAt = now; f.since = now - 100; }
                ride(f, f.led ? f.wayX : -dx / d, f.led ? f.wayZ : -dz / d, f.led ? GALLOP * 0.7 : d < 24 ? GALLOP * 0.35 : 0);
                return;
            }
            f.cutSince = -1;
            if (now < f.tightUntil) {
                // No room to gallop: he keeps beside his man and strikes down from the saddle.
                double keep = Math.max(1.5, f.reach - 0.5), in = d - keep;
                if (in > 0.2) { ride(f, dx / d, dz / d, Math.min(GALLOP * 0.5, 0.04 + in * 0.08)); }
                else { turn(f, dx / d, dz / d, 0.2); go(f, 0, 0, 0.05, 1.4); }
                return;
            }
            if (d > 3.5 && f.hitAt < 0) { wx = dx / d; wz = dz / d; }
            // Through them, or stopped in the press: out on the far side, where there is room.
            if (d < 3 || now - f.since > 95 || now - f.since > 25 && going < 0.08) { wheel(f, wx, wz); }
        } else if (f.state == Fighter.State.WHEEL) {
            double dx = f.outX - f.x, dz = f.outZ - f.z, d = Math.max(0.01, Body.len(dx, dz));
            wx = dx / d; wz = dz / d;
            if (d < 3 || now - f.since > 85 || now - f.since > 20 && going < 0.05) { f.thinkAt = now; f.since = now - 100; }
        } else { v = 0; }
        if (now < f.shyAt - 28) { v = 0.03; }
        ride(f, wx, wz, v);
    }

    /** Out of the press: the open side nearest to straight on. Where there is none he stays and fights. */
    private void wheel(Fighter f, double wx, double wz) {
        double most = 15 + rnd.nextInt(8), bias = (rnd.nextDouble() - 0.5) * 0.9, best = 0, outX = 0, outZ = 0;
        for (int i = 0; i < 12; i++) {
            double a = bias + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * 0.5, c = Math.cos(a), s = Math.sin(a), ux = wx * c - wz * s, uz = wx * s + wz * c;
            double far = world.clear(f, ux, uz, most), k = far * (1 - 0.13 * ((i + 1) / 2));
            if (k > best) { best = k; outX = f.x + ux * far; outZ = f.z + uz * far; }
            if (far >= most) { break; }
        }
        if (best < 5) { f.tightUntil = now + 60; f.since = now; return; }
        f.hunts = f.bold > 0.45;
        f.outX = outX; f.outZ = outZ;
        state(f, Fighter.State.WHEEL);
    }

    /** A horse goes where there is room: the open direction nearest to the wished one, slower where it is tight and in a sharp turn. */
    private void ride(Fighter f, double wx, double wz, double v) {
        if (v <= 0) { go(f, 0, 0, 0.03, 1.8); return; }
        if (now >= f.headAt || f.clear < 2) {
            f.headAt = now + 2 + (f.id & 1);
            double best = -9;
            f.headX = wx; f.headZ = wz; f.clear = 0;
            for (int i = 0; i < 16; i++) {
                double a = (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * Math.PI / 8, c = Math.cos(a), s = Math.sin(a), ux = wx * c - wz * s, uz = wx * s + wz * c;
                double far = world.clear(f, ux, uz, 7);
                if (far < 1.2) { continue; }
                double k = 0.9 * c + far / 7 + 0.3 * (ux * f.lookX + uz * f.lookZ);
                if (k > best) { best = k; f.headX = ux; f.headZ = uz; f.clear = far; }
                if (i == 0 && far >= 7) { break; }
            }
        }
        boolean lost = f.clear == 0; // squeezed in on all sides: straight on, the game's own collision decides
        double going = Body.len(f.vx, f.vz);
        turn(f, f.headX, f.headZ, going > 0.2 ? 0.17 : 0.33);
        double on = f.lookX * f.headX + f.lookZ * f.headZ;
        v = Math.min(v, lost ? 0.12 : 0.1 + f.clear * 0.05);
        if (on < 0.5 && f.clear < 7) { v = Math.min(v, on < -0.3 ? 0.05 : 0.12); } // on open ground he gallops through the bend
        go(f, f.lookX * v, f.lookZ * v, 0.04, 1.8);
    }

    /** A horse turns in a bend, not on the spot. */
    private static void turn(Fighter f, double wx, double wz, double most) {
        double l = Body.len(f.lookX, f.lookZ);
        if (l < 0.5) { f.lookX = wx; f.lookZ = wz; return; }
        double a = Math.atan2(f.lookX * wz - f.lookZ * wx, f.lookX * wx + f.lookZ * wz);
        a = Math.max(-most, Math.min(most, a));
        double c = Math.cos(a), s = Math.sin(a), x = f.lookX * c - f.lookZ * s;
        f.lookZ = f.lookX * s + f.lookZ * c; f.lookX = x;
    }
}
