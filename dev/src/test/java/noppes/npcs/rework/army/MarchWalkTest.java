package noppes.npcs.rework.army;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * A whole army walked over fake ground with the real field, steering and crowd (only the physics is simple): everybody
 * sets off at once, nobody stands still on the way, and men do not walk in each other's footsteps. Bodies are 0.6 wide
 * and slide along blocks as in the game.
 */
public class MarchWalkTest {
    private static final int Y = 64;

    private static final class Result { int arrived, longestStand; double shared, spread, own; String lost = ""; }

    /** The army has ways side by side, as in the game a moment after the order; without them only the shared field. */
    private static boolean bands = true;

    private static Result walk(FakeGround g, int n, double goalX, double goalZ, int ticks) {
        MarchTerrain t = new MarchTerrain(g);
        MarchSteer steer = new MarchSteer(t);
        MarchCrowd crowd = new MarchCrowd();
        Random random = new Random(5);
        MarchSteer.Body[] men = new MarchSteer.Body[n];
        double[] lane = new double[n], dx = new double[n], dz = new double[n];
        int[] feet = new int[3 * n], stand = new int[n];
        boolean[] there = new boolean[n], own = new boolean[n];
        int plans = 0, onLine = 0;
        double width = ArmyFreePlan.front(n, 1.8);
        double[] start = new double[n];
        for (int i = 0; i < n; i++) { start[i] = (random.nextDouble() - 0.5) * 24; }
        java.util.Arrays.sort(start); // lanes and slots are dealt in the order the men stand
        for (int i = 0; i < n; i++) {
            MarchSteer.Body b = men[i] = new MarchSteer.Body();
            b.id = i; b.x = -40 - random.nextDouble() * 12; b.z = start[i];
            b.y = g.top((int) Math.floor(b.x), (int) Math.floor(b.z)) + 1;
            b.gx = goalX; b.gz = goalZ + (i - (n - 1) / 2.0) * 0.8;
            lane[i] = (i / (n - 1.0) - 0.5) * width;
            b.berth = (i / (n - 1.0) - 0.5) * Math.min(width, 2 * ArmyFreeMarch.BERTH);
            feet[3 * i] = (int) Math.floor(b.x); feet[3 * i + 1] = (int) b.y; feet[3 * i + 2] = (int) Math.floor(b.z);
        }
        MarchField f = g.field(t, goalX, g.top((int) Math.floor(goalX), (int) Math.floor(goalZ)) + 1, goalZ, feet);
        double[] slots = new double[2 * n], ax = new double[n], az = new double[n], reach = new double[n];
        for (int i = 0; i < n; i++) { slots[2 * i] = men[i].gx; slots[2 * i + 1] = men[i].gz; }
        MarchStream stream = bands ? new MarchStream(t, f, false, feet, lane, slots) : null;
        while (stream != null && !stream.step(System.nanoTime() + 1000000L)) { }
        for (int i = 0; i < n && bands; i++) { men[i].berth = stream.rest[i]; }
        Map<Long, Set<Integer>> steps = new HashMap<Long, Set<Integer>>();
        Result r = new Result();
        for (int tick = 1; tick <= ticks; tick++) {
            crowd.begin(tick); t.time(tick);
            for (int i = 0; i < n; i++) { crowd.add(i, men[i].x, men[i].z, !there[i]); }
            double lo = 1e9, hi = -1e9;
            for (int i = 0; i < n; i++) {
                MarchSteer.Body b = men[i];
                double far = Math.hypot(b.gx - b.x, b.gz - b.z);
                if (there[i] || far < 1.5) { there[i] = true; continue; }
                if ((tick + i) % 5 == 0 || tick == 1 || Math.hypot(b.x - ax[i], b.z - az[i]) >= reach[i] - 0.15) {
                    ax[i] = b.x; az[i] = b.z; reach[i] = 99;
                    b.shift = Math.max(-0.75, Math.min(0.75, (lane[i] - b.z) / 8)) * Math.max(0, Math.min(1, (far - 16) / 24));
                    MarchField way = bands ? stream.way(i) : null;
                    if (way != null && steer.left(way, b.x, b.y, b.z, false) <= 50) { way = null; }
                    if (far < 26 && steer.straight(b, b.gx, b.y, b.gz)) { dx[i] = (b.gx - b.x) / far; dz[i] = (b.gz - b.z) / far; own[i] = true; }
                    else if (steer.plan(b, f, way, crowd)) { reach[i] = steer.reach; dx[i] = steer.ux; dz[i] = steer.uz; own[i] = steer.own; }
                    plans++; if (own[i]) { onLine++; }
                }
                double side = crowd.aside(i, b.x, b.z, dx[i], dz[i], 1.3) * (own[i] ? 0.9 : 0.3);
                double wx = dx[i] - dz[i] * side, wz = dz[i] + dx[i] * side, l = Math.max(1e-6, Math.hypot(wx, wz));
                if (!fits(t, b.x + wx / l * 0.9, (int) b.y, b.z + wz / l * 0.9)) { wx = dx[i]; wz = dz[i]; l = 1; }
                boolean moved = walk(t, b, wx / l * 0.3, wz / l * 0.3);
                stand[i] = moved ? 0 : stand[i] + 1;
                if (stand[i] == 2) { b.pressed = 4; }
                r.longestStand = Math.max(r.longestStand, stand[i]);
                if (tick == 1) { assertTrue("member " + i + " sets off at once", moved); }
                b.ux = dx[i]; b.uz = dz[i];
                if (b.x > -25 && b.x < goalX - 25) {
                    lo = Math.min(lo, b.z); hi = Math.max(hi, b.z);
                    long key = MarchTerrain.key((int) Math.floor(b.x), (int) Math.floor(b.z));
                    if (!steps.containsKey(key)) { steps.put(key, new HashSet<Integer>()); }
                    steps.get(key).add(i);
                }
            }
            r.spread = Math.max(r.spread, hi - lo);
        }
        for (int i = 0; i < n; i++) {
            if (!there[i]) { r.lost += " " + i + " at " + men[i].x + "," + men[i].y + "," + men[i].z + " to " + men[i].gx + "," + men[i].gz; }
        }
        for (boolean b : there) { if (b) { r.arrived++; } }
        double shared = 0, all = 0;
        for (Set<Integer> s : steps.values()) { all += s.size(); if (s.size() > 2) { shared += s.size(); } }
        r.shared = shared / Math.max(1, all);
        r.own = onLine / (double) plans;
        return r;
    }

    private static boolean walk(MarchTerrain t, MarchSteer.Body b, double dx, double dz) {
        double x = b.x, z = b.z;
        slide(t, b, dx, 0); slide(t, b, 0, dz);
        while (b.y > Y - 10 && !stands(t, b)) { b.y--; }
        return Math.hypot(b.x - x, b.z - z) > 0.03;
    }

    private static boolean fits(MarchTerrain t, double x, int y, double z) {
        for (int cx = (int) Math.floor(x - 0.3); cx <= (int) Math.floor(x + 0.2999); cx++) {
            for (int cz = (int) Math.floor(z - 0.3); cz <= (int) Math.floor(z + 0.2999); cz++) {
                if (!MarchTerrain.pass(t.cls(cx, y, cz)) || !MarchTerrain.pass(t.cls(cx, y + 1, cz))) { return false; }
            }
        }
        return true;
    }

    private static boolean stands(MarchTerrain t, MarchSteer.Body b) {
        for (int cx = (int) Math.floor(b.x - 0.3); cx <= (int) Math.floor(b.x + 0.2999); cx++) {
            for (int cz = (int) Math.floor(b.z - 0.3); cz <= (int) Math.floor(b.z + 0.2999); cz++) {
                if (!MarchTerrain.pass(t.cls(cx, (int) b.y - 1, cz))) { return true; }
            }
        }
        return false;
    }

    private static void slide(MarchTerrain t, MarchSteer.Body b, double dx, double dz) {
        for (int k = 0; k < 2; k++) {
            int y = (int) b.y + k;
            if (fits(t, b.x, y, b.z) && fits(t, b.x + dx, y, b.z + dz)) { b.x += dx; b.z += dz; b.y = y; return; }
        }
        if (Math.abs(dx) + Math.abs(dz) > 0.02) { slide(t, b, dx / 2, dz / 2); }
    }

    @Test public void onOpenGroundEverybodyKeepsALineOfHisOwn() {
        Result r = walk(new FakeGround() { @Override int top(int x, int z) { return Y - 1; } }, 60, 110, 0, 900);
        assertEquals("lost:" + r.lost, 60, r.arrived);
        assertTrue("stood " + r.longestStand, r.longestStand <= 2);
        assertTrue("on his own line " + r.own, r.own > 0.9);
        assertTrue("walked by three or more: " + r.shared, r.shared < 0.15);
        assertTrue("front " + r.spread, r.spread > 35);
    }

    @Test public void housesAndALakeAreWalkedRoundWithoutDithering() {
        Result r = walk(new FakeGround() {
            @Override int top(int x, int z) {
                return x >= 10 && x <= 22 && z >= -9 && z <= 5 || x >= 45 && x <= 52 && z >= -2 && z <= 22 ? Y + 5
                        : lake(x, z) ? Y - 2 : Y - 1;
            }
            boolean lake(int x, int z) { return x >= 76 && x <= 82 && Math.abs(z) <= 15; }
            @Override byte above(int x, int z, int h) { return lake(x, z) && h == 1 ? MarchTerrain.WATER : 0; }
        }, 120, 110, 0, 900);
        assertEquals("lost:" + r.lost, 120, r.arrived);
        assertTrue("stood " + r.longestStand, r.longestStand <= 12);
    }

    @Test public void aForestSplitsTheArmyInsteadOfQueueingIt() {
        // A trunk in about every 26th column, crowns above head height, gentle hills.
        Result r = walk(new FakeGround() {
            @Override int top(int x, int z) { return Y - 1 + (int) Math.round(2.2 * Math.sin(x / 11.0) + 2.2 * Math.cos(z / 14.0)); }
            @Override byte above(int x, int z, int h) {
                long s = x * 341873128712L + z * 132897987541L; s = (s ^ s >>> 17) * 0x9E3779B97F4A7C15L;
                boolean trunk = (s >>> 40) % 26 == 0 && x > -30 && x < 95;
                return trunk && h <= 5 ? MarchTerrain.SOLID : h >= 4 && h <= 6 && x > -30 && x < 95 ? MarchTerrain.LEAVES : MarchTerrain.AIR;
            }
        }, 60, 110, 0, 1100);
        assertEquals("lost:" + r.lost, 60, r.arrived);
        assertTrue("stood " + r.longestStand, r.longestStand <= 20);
        assertTrue("walked by three or more: " + r.shared, r.shared < 0.6);
        assertTrue("front " + r.spread, r.spread > 30);
    }

    @Test public void aWallWithTwoGatesIsPassed() {
        Result r = walk(new FakeGround() {
            @Override int top(int x, int z) { return x >= 30 && x <= 31 && Math.abs(Math.abs(z) - 15) > 2 ? Y + 3 : Y - 1; }
        }, 60, 110, 0, 1300);
        assertEquals("lost:" + r.lost, 60, r.arrived);
        assertTrue("stood " + r.longestStand, r.longestStand <= 20);
    }
}
