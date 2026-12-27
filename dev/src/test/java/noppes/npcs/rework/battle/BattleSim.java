package noppes.npcs.rework.battle;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * A battle without the game: the real {@link Battle}, flat ground, simple bodies. Used by {@link BattleTest}, and by hand
 * to look at a battle from above: {@code BattleSim <out.png> <men per side> <seconds,seconds,...> [seed]}.
 */
class BattleSim implements Battle.World {
    final Battle battle;
    final List<double[]> dead = new ArrayList<double[]>();
    final Random rnd;
    final double[] hp = new double[8192], full = new double[8192];
    final int[][] done = new int[2][Move.Kind.values().length];
    int strikes, wards, shots, hits;
    /** Man against man on foot: nobody wards a blow while he rides, and riders seek out those without a shield. */
    int onFoot, onFootWarded;
    double damage = 8;
    final List<double[]> arrows = new ArrayList<double[]>();

    BattleSim(Moves moves, long seed) { battle = new Battle(this, moves, seed); rnd = new Random(seed); }

    static Moves moves() {
        int blade = 1 | 2, any = 31;
        List<Move> m = new ArrayList<Move>();
        String[] names = {"slash", "back", "chop", "thrust", "bash", "heavy", "poke", "leap", "ride", "shoot", "block", "hurt", "feint", "taunt", "cheer", "down", "pike", "shove"};
        Move.Kind[] k = {Move.Kind.ATTACK, Move.Kind.ATTACK, Move.Kind.ATTACK, Move.Kind.ATTACK, Move.Kind.ATTACK, Move.Kind.ATTACK, Move.Kind.ATTACK, Move.Kind.CHARGE,
                Move.Kind.RIDE, Move.Kind.SHOOT, Move.Kind.BLOCK, Move.Kind.HURT, Move.Kind.FEINT, Move.Kind.TAUNT, Move.Kind.CHEER, Move.Kind.DOWN, Move.Kind.ATTACK, Move.Kind.SHOVE};
        int[] arms = {blade, blade, blade | 4 | 16, blade, 2, 4, 8, any, 63, 32, 127, 127, any, any, 127, 127, 64, 64};
        int[] hit = {7, 7, 9, 7, 6, 12, 8, 9, 6, 16, 0, 0, 0, 0, 0, 0, 10, 8}, len = {15, 15, 18, 15, 14, 24, 17, 18, 14, 24, 9, 8, 12, 24, 40, 34, 22, 18};
        for (int i = 0; i < k.length; i++) { m.add(new Move(i, names[i], k[i], arms[i], 1, hit[i], len[i], 0.5, i == 5 || i == 7 ? 0.32 : 0.16, 1, i == 2 || i == 5)); }
        return new Moves(m);
    }

    Fighter man(int side, Arms arms, double x, double z, boolean mounted) {
        Fighter f = new Fighter();
        f.id = battle.bodies.size(); f.side = side; f.arms = arms; f.x = x; f.z = z; f.mounted = mounted;
        f.bold = rnd.nextDouble(); f.wild = rnd.nextDouble(); f.hand = rnd.nextBoolean() ? 1 : -1;
        f.wild = rnd.nextDouble(); f.tempo = Tempo.of(f.id); f.delay = 30; f.lookX = side == 0 ? 1 : -1;
        if (arms == Arms.BOW) { f.range = 28; f.shotDelay = 50; }
        if (arms == Arms.SPEAR) { f.reach = 3; } else if (arms == Arms.PIKE) { f.reach = 5; }
        hp[f.id] = full[f.id] = arms == Arms.BOW ? 45 : mounted ? 160 : 100;
        battle.bodies.add(f); battle.fighters.add(f);
        return f;
    }

    /** Ranks facing each other: foot in front, archers behind, riders on the wings. */
    void armies(int n, double gap) { armies(n, gap, 0); }

    /** Pikes: so many of the foot stand as a block before the middle. */
    void armies(int n, double gap, int pikes) {
        for (int side = 0; side < 2; side++) {
            int riders = n * 12 / 100, bows = n * 24 / 100, foot = n - riders - bows - pikes, files = (int) Math.ceil(Math.sqrt(foot * 3.0));
            double dir = side == 0 ? -1 : 1;
            for (int i = 0; i < foot; i++) {
                Arms a = i % 10 < 5 ? Arms.SHIELD : i % 10 < 7 ? Arms.HEAVY : i % 10 < 9 ? Arms.BLADE : Arms.SPEAR;
                man(side, a, dir * (gap / 2 + i / files * 1.6) + jitter(), (i % files - files / 2.0) * 1.6 + jitter(), false);
            }
            int pf = Math.max(1, (pikes + 3) / 4);
            for (int i = 0; i < pikes; i++) { man(side, Arms.PIKE, dir * (gap / 2 - 9 + i / pf * 1.6) + jitter(), (i % pf - pf / 2.0) * 1.5 + (i % pf / 8 - (pf / 8 - 1) / 2.0) * 5 + jitter(), false); }
            double back = gap / 2 + (foot / files + 3) * 1.6;
            int bf = (int) Math.ceil(Math.sqrt(bows * 5.0));
            for (int i = 0; i < bows; i++) { man(side, Arms.BOW, dir * (back + i / bf * 1.8) + jitter(), (i % bf - bf / 2.0) * 1.8 + jitter(), false); }
            for (int i = 0; i < riders; i++) {
                double wing = (i % 2 == 0 ? 1 : -1) * (files * 0.8 + 6 + (i / 2 % 6) * 2.6);
                man(side, Arms.BLADE, dir * (gap / 2 + 4 + i / 12 * 3.2), wing, true);
            }
        }
    }
    private double jitter() { return (rnd.nextDouble() - 0.5) * 0.5; }

    @Override public boolean hostile(int a, int b) { return a != b; }
    @Override public boolean free(Fighter f, double dx, double dz) { return true; }
    @Override public void act(Fighter f, Move m) { done[f.side][m.kind.ordinal()]++; }
    @Override public void strike(Fighter f, Body foe, Move m, boolean warded) {
        strikes++;
        if (!f.mounted && !foe.mounted) { onFoot++; if (warded) { onFootWarded++; } }
        if (warded) { wards++; return; }
        hits++; if (f.mounted) { ridden++; on[((Fighter) foe).arms == Arms.BOW ? 0 : foe.mounted ? 1 : 2]++; } harm(foe, damage * (m.heavy ? 1.2 : 1));
    }
    int shied;
    @Override public void shy(Fighter f) { shied++; }
    @Override public void shoot(Fighter f, Body foe, boolean high) {
        shots++;
        double d = f.distance(foe);
        arrows.add(new double[] {f.x, f.z, foe.x + (rnd.nextDouble() - 0.5) * d * 0.12, foe.z + (rnd.nextDouble() - 0.5) * d * 0.12, battle.now, battle.now + Math.max(4, d / 1.4), f.side});
    }
    private void harm(Body b, double much) {
        hp[b.id] -= much;
        if (hp[b.id] <= 0 && b.alive) { b.alive = false; dead.add(new double[] {b.x, b.z, b.side}); }
    }

    void tick() {
        for (Body b : battle.bodies) { ((Fighter) b).health = hp[b.id] / full[b.id]; }
        battle.tick();
        for (int i = arrows.size() - 1; i >= 0; i--) {
            double[] a = arrows.get(i);
            if (battle.now < a[5]) { continue; }
            arrows.remove(i);
            for (Body b : battle.bodies) { if (b.alive && b.side != a[6] && Math.hypot(b.x - a[2], b.z - a[3]) < 0.5) { harm(b, damage); battle.hurt((Fighter) b, 5, false); break; } }
        }
        for (Body b : battle.bodies) {
            if (!b.alive) { continue; }
            Fighter f = (Fighter) b;
            b.vx = f.wx + f.shoveX; b.vz = f.wz + f.shoveZ;
            b.x += b.vx; b.z += b.vz;
        }
        // bodies push each other apart like the game does
        for (Body b : battle.bodies) {
            if (!b.alive) { continue; }
            for (Body o : battle.bodies) {
                if (o.id <= b.id || !o.alive || Math.abs(o.x - b.x) > 0.6 || Math.abs(o.z - b.z) > 0.6) { continue; }
                double dx = o.x - b.x, dz = o.z - b.z, d = Math.max(0.05, Math.hypot(dx, dz)), p = 0.03 / d;
                b.x -= dx * p; b.z -= dz * p; o.x += dx * p; o.z += dz * p;
            }
        }
    }

    /** Living archers, riders, pikemen, others; and how many blows of the riders struck. */
    String kinds() {
        int[] left = new int[4];
        for (Fighter f : battle.fighters) { if (f.alive) { left[f.arms == Arms.BOW ? 0 : f.mounted ? 1 : f.arms == Arms.PIKE ? 2 : 3]++; } }
        return "lokov " + left[0] + ", jezdecev " + left[1] + ", pik " + left[2] + ", pescev " + left[3] + ", udarcev s konja " + ridden + " (na lok, konja, pesca " + java.util.Arrays.toString(on) + ")";
    }
    int ridden;
    final int[] on = new int[3];

    int living(int side) { int n = 0; for (Body b : battle.bodies) { if (b.alive && b.side == side) { n++; } } return n; }
    int count(Fighter.State s) { int n = 0; for (Fighter f : battle.fighters) { if (f.alive && f.state == s) { n++; } } return n; }

    /** Distance to the next living body, sorted. */
    double[] gaps() {
        List<Double> out = new ArrayList<Double>();
        for (Body b : battle.bodies) {
            if (!b.alive) { continue; }
            double best = 99;
            for (Body o : battle.bodies) { if (o != b && o.alive) { best = Math.min(best, b.distance(o)); } }
            out.add(best);
        }
        double[] d = new double[out.size()];
        for (int i = 0; i < d.length; i++) { d[i] = out.get(i); }
        Arrays.sort(d);
        return d;
    }

    BufferedImage picture(int w, int h, double scale) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x5b7a45)); g.fillRect(0, 0, w, h);
        for (double[] d : dead) {
            g.setColor(d[2] == 0 ? new Color(0x5a2a22) : new Color(0x252c50));
            g.fillOval((int) (w / 2 + d[0] * scale - 2), (int) (h / 2 + d[1] * scale - 2), 4, 4);
        }
        for (Fighter f : battle.fighters) {
            if (!f.alive) { continue; }
            double px = w / 2.0 + f.x * scale, pz = h / 2.0 + f.z * scale, r = Math.max(1.5, (f.mounted ? 0.62 : 0.34) * scale);
            Color c = f.side == 0 ? new Color(0xff5a3c) : new Color(0x59a7ff);
            if (f.arms == Arms.BOW) { c = f.side == 0 ? new Color(0xffc24a) : new Color(0x9ff3ff); }
            if (f.arms == Arms.PIKE) {
                c = f.side == 0 ? new Color(0xffd0c0) : new Color(0xd0e6ff);
                g.setColor(new Color(0x3a2a18)); g.setStroke(new BasicStroke(1f));
                double len = f.block != null && f.block.level && f.rank < 3 ? 4.6 : 0.8;
                g.drawLine((int) px, (int) pz, (int) (px + f.lookX * len * scale), (int) (pz + f.lookZ * len * scale));
            }
            if (f.state == Fighter.State.DUEL && f.foe != null) {
                g.setColor(new Color(255, 255, 255, 110)); g.setStroke(new BasicStroke(0.8f));
                g.drawLine((int) px, (int) pz, (int) (w / 2.0 + f.foe.x * scale), (int) (h / 2.0 + f.foe.z * scale));
            }
            g.setColor(c);
            g.fillOval((int) (px - r), (int) (pz - r), (int) (2 * r), (int) (2 * r));
            g.setColor(f.hitAt >= 0 ? Color.WHITE : Color.BLACK);
            g.setStroke(new BasicStroke(1.2f));
            g.drawLine((int) px, (int) pz, (int) (px + f.lookX * r * 1.8), (int) (pz + f.lookZ * r * 1.8));
        }
        g.setColor(Color.WHITE); g.setStroke(new BasicStroke(0.7f));
        for (double[] a : arrows) {
            double t = (battle.now - a[4]) / (a[5] - a[4]), x = a[0] + (a[2] - a[0]) * t, z = a[1] + (a[3] - a[1]) * t, d = Math.hypot(a[2] - a[0], a[3] - a[1]);
            g.drawLine((int) (w / 2 + x * scale), (int) (h / 2 + z * scale), (int) (w / 2 + (x + (a[2] - a[0]) / d) * scale), (int) (h / 2 + (z + (a[3] - a[1]) / d) * scale));
        }
        System.out.println(battle.now / 20 + " s " + kinds());
        double[] d = gaps();
        g.setFont(new Font("SansSerif", Font.BOLD, 13)); g.setColor(Color.WHITE);
        g.drawString(String.format("%.0f s   %d : %d   dvoboj %d  caka %d  naskok %d  nazaj %d   razmik p5 %.2f p50 %.2f", battle.now / 20.0, living(0), living(1), count(Fighter.State.DUEL),
                count(Fighter.State.WAIT), count(Fighter.State.CHARGE), count(Fighter.State.BACK), d.length == 0 ? 0 : d[d.length / 20], d.length == 0 ? 0 : d[d.length / 2]), 8, 16);
        g.dispose();
        return img;
    }

    public static void main(String[] a) throws Exception {
        int n = Integer.parseInt(a[1]);
        String[] at = a[2].split(",");
        BattleSim s = new BattleSim(moves(), a.length > 3 ? Long.parseLong(a[3]) : 1);
        s.armies(n, a.length > 4 ? 40 : 30, a.length > 4 ? Integer.parseInt(a[4]) : 0);
        int cols = 3, rows = (at.length + cols - 1) / cols, w = 620, h = 520;
        double scale = n > 300 ? 5.6 : 8;
        BufferedImage all = new BufferedImage(w * cols, h * rows, BufferedImage.TYPE_INT_RGB);
        long nanos = 0, worst = 0;
        int k = 0;
        for (int t = 1; k < at.length; t++) {
            long t0 = System.nanoTime();
            s.battle.tick(); // timed alone; the bodies move below
            long dt = System.nanoTime() - t0; nanos += dt; if (t > 200) { worst = Math.max(worst, dt); }
            s.battle.now--; // the full tick counts it
            s.tick();
            if (t == Math.round(Double.parseDouble(at[k]) * 20)) { all.getGraphics().drawImage(s.picture(w - 2, h - 2, scale), k % cols * w, k / cols * h, null); k++; }
        }
        javax.imageio.ImageIO.write(all, "png", new File(a[0]));
        System.out.printf("tick povprecno %.3f ms, najvec %.2f ms; udarci %d, ubranjeni %d, streli %d, ostalo %d : %d%n", nanos / 1e6 / s.battle.now, worst / 1e6, s.strikes, s.wards, s.shots, s.living(0), s.living(1));
        System.out.println(Arrays.toString(Move.Kind.values()) + " " + Arrays.toString(s.done[0]));
    }
}
