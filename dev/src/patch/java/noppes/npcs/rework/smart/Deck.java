package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import noppes.npcs.entity.EntityNPCInterface;
import si.ladja.npcbaritone.core.api.pathing.goals.Goal;

/**
 * M22: on board of a ship. His legs' library sees the sea where the ship is; the way over the deck is found among the ship's own blocks and kept
 * in the ship's own measure, so that it stays right while she sails, turns and heels. An errand ashore waits until she lies still; then he goes over the side.
 */
final class Deck {
    private static final int NODES = 3000;

    private final Mind m;
    private final EntityNPCInterface npc;
    private Object ship;
    private int checked = -1, since;
    /** His feet in the ship's measure. */
    private Vec3d at;
    private Vec3d mark, markWorld;
    private double speed;
    private int still;

    Deck(Mind m) { this.m = m; this.npc = m.npc; }

    boolean aboard() {
        if (checked == npc.ticksExisted) { return ship != null; }
        checked = npc.ticksExisted;
        if (!Ships.available()) { return false; }
        Object s = npc.isInWater() || npc.isRiding() ? null : Ships.under(npc);
        // In a leap, in a fall from deck to deck or on a ladder he is still on board.
        if (s == null && ship != null && !npc.isInWater() && !npc.isRiding() && leaving == null && npc.ticksExisted - lastAt < 40 && holds(npc, ship, npc.posX, npc.posZ)) { s = ship; held = true; } else { held = false; }
        if (s != ship) {
            if (Boolean.getBoolean("rwsmart.trace")) { noppes.npcs.LogWriter.info("RWTRACE DECK " + npc.getName() + (s == null ? " off" : " on") + " in water " + npc.isInWater() + " meant " + (npc.ticksExisted - leapt < 80 && leapt > 0) + " hurt " + (npc.ticksExisted - npc.getRevengeTimer() < 20) + " " + m.status()); }
            ship = s; since = npc.ticksExisted; mark = null; speed = 0; still = 0; want = ""; leaving = null; }
        if (s == null) { return false; }
        at = Ships.local(s, new Vec3d(npc.posX, npc.posY, npc.posZ));
        last = s;
        if (!held) { lastAt = npc.ticksExisted; }
        if (mark == null || mark.squareDistanceTo(at) > 64) { mark = at; } else {
            // How fast she goes: the way of one of her planks, not his.
            speed = speed * 0.9 + Ships.world(s, mark).distanceTo(markWorld) * 0.1;
        }
        markWorld = Ships.world(s, mark);
        still = speed < 0.05 ? still + 1 : 0;
        return true;
    }

    private boolean held;
    private Object last;
    private int lastAt;
    /** Where he comes back to after death on or beside his ship, or null. */
    Vec3d berth() {
        if (last == null || npc.ticksExisted - lastAt > 1200) { return null; }
        List<?> near = Ships.around(npc.world, Ships.world(last, at), 2);
        return near.contains(last) ? Ships.deck(npc.world, Ships.world(last, at), 6) : null;
    }

    /** He is under way, or she has only just stopped: whoever wants ashore waits. */
    boolean sails() { return aboard() && still < 60; }
    private int waited = -9;
    boolean waits() { return npc.ticksExisted - waited < 5; }

    // ---- where one can stand and go

    static AxisAlignedBB box(World w, BlockPos p) { return w.getBlockState(p).getCollisionBoundingBox(w, p); }
    static boolean ladder(World w, BlockPos p) { IBlockState s = w.getBlockState(p); return s.getBlock().isLadder(s, w, p, null); }
    /** Nothing in the way at the feet but perhaps a slab or a carpet. */
    static boolean open(World w, BlockPos p, boolean feet) {
        IBlockState s = w.getBlockState(p);
        if (s.getMaterial().isLiquid() || s.getMaterial() == net.minecraft.block.material.Material.FIRE) { return false; }
        AxisAlignedBB b = s.getCollisionBoundingBox(w, p);
        return b == null || feet && b.maxY <= 0.55 || s.getBlock() instanceof net.minecraft.block.BlockDoor && s.getMaterial() == net.minecraft.block.material.Material.WOOD || ladder(w, p);
    }
    static boolean stands(World w, BlockPos p) {
        if (!open(w, p, true) || !open(w, p.up(), false)) { return false; }
        if (ladder(w, p) || box(w, p) != null) { return true; }
        AxisAlignedBB b = box(w, p.down());
        return b != null && b.maxY <= 1.01 || ladder(w, p.down());
    }

    private BlockPos feet() {
        BlockPos p = new BlockPos(at.x, at.y + 0.3, at.z);
        for (BlockPos q : new BlockPos[] {p, p.down(), p.up()}) { if (stands(npc.world, q)) { return q; } }
        // Half over an edge or at a wall.
        BlockPos best = p;
        double low = 9;
        for (BlockPos q : BlockPos.getAllInBox(p.add(-1, -1, -1), p.add(1, 0, 1))) { double d = q.distanceSqToCenter(at.x, at.y + 0.5, at.z); if (d < low && stands(npc.world, q)) { low = d; best = q.toImmutable(); } }
        return best;
    }

    private static final EnumFacing[] SIDES = EnumFacing.HORIZONTALS;

    private static final class Node {
        final BlockPos p, from;
        final double cost;
        Node(BlockPos p, BlockPos from, double cost) { this.p = p; this.from = from; this.cost = cost; }
    }
    /** Places where he got stuck, until when. */
    private final Map<BlockPos, Integer> bad = new HashMap<BlockPos, Integer>();

    /** Every place he can walk to, the nearest first, with the way there. */
    private Map<BlockPos, BlockPos> reach(BlockPos from, List<BlockPos> order) { return reach(npc.world, from, order, bad, npc.ticksExisted, false); }

    /** Every place that can be reached from here, each with the one before it; or, the other way, every place from which one gets here, each with the next one. */
    static Map<BlockPos, BlockPos> reach(World w, BlockPos from, List<BlockPos> order, Map<BlockPos, Integer> bad, int now, boolean here) {
        Walk v = new Walk(w, bad, now);
        Map<BlockPos, BlockPos> back = new HashMap<BlockPos, BlockPos>();
        PriorityQueue<Node> open = new PriorityQueue<Node>(64, Comparator.comparingDouble(n -> n.cost));
        open.add(new Node(from, from, 0));
        while (!open.isEmpty() && order.size() < NODES) {
            Node n = open.poll();
            BlockPos p = n.p;
            if (back.containsKey(p)) { continue; }
            back.put(p, n.from);
            order.add(p);
            v.cost = n.cost;
            boolean up = ladder(w, p), head = open(w, p.up(2), false);
            if (up && open(w, p.up(2), false)) { v.add(back, open, p, p.up()); }
            if (up || ladder(w, p.down())) { if (open(w, p.down(), false)) { v.add(back, open, p, p.down()); } }
            for (EnumFacing f : SIDES) {
                BlockPos q = p.offset(f);
                if (stands(w, q)) { v.add(back, open, p, q); continue; }
                if (here) {
                    // One step up to here, or down from as much as three.
                    if (open(w, q.up(), false) && stands(w, q.down())) { v.add(back, open, p, q.down()); }
                    for (int i = 1; i < 4 && open(w, p.up(i + 1), false); i++) { if (stands(w, q.up(i))) { v.add(back, open, p, q.up(i)); break; } }
                    continue;
                }
                if (head && stands(w, q.up())) { v.add(back, open, p, q.up()); continue; }
                if (!open(w, q, false) || !open(w, q.up(), false)) { continue; }
                for (int i = 1; i < 4; i++) { if (stands(w, q.down(i))) { v.add(back, open, p, q.down(i)); break; } if (!open(w, q.down(i), false)) { break; } }
            }
        }
        return back;
    }
    private static final class Walk {
        final World w;
        final Map<BlockPos, Integer> bad;
        final int now;
        double cost;
        Walk(World w, Map<BlockPos, Integer> bad, int now) { this.w = w; this.bad = bad; this.now = now; }
        void add(Map<BlockPos, BlockPos> back, PriorityQueue<Node> open, BlockPos p, BlockPos q) {
            if (back.containsKey(q)) { return; }
            Integer until = bad.get(q);
            if (until != null) { if (until > now) { return; } bad.remove(q); }
            // Rather over free planks than over guns, chests and through the shrouds.
            boolean clear = w.isAirBlock(q) || ladder(w, q), planks = w.getBlockState(q.down()).isFullCube() || !clear;
            open.add(new Node(q, p, cost + 1 + (clear ? 0 : 3) + (planks ? 0 : 2) + (q.getY() > p.getY() ? 1 : 0)));
        }
    }

    private Vec3d middle(BlockPos p) { return new Vec3d(p.getX() + 0.5, p.getY(), p.getZ() + 0.5); }
    private BlockPos seen(Vec3d local) { Vec3d v = Ships.world(ship, local); return new BlockPos(v.x, v.y + 0.3, v.z); }

    // ---- the way

    private String want = "";
    private final List<BlockPos> way = new ArrayList<BlockPos>();
    private int step, planned, closer, stuck;
    private double least;
    private BlockPos goalAt;
    /** Over the side, this way. */
    private EnumFacing leaving;
    private int leapt;

    /** One tick of a walk on board, or of waiting to go ashore. */
    Body.Way go(String key, Goal goal) {
        if (leaving != null && npc.ticksExisted - leapt < 50) { over(); return Body.Way.MOVING; }
        leaving = null;
        if (goal.isInGoal(MathHelper.floor(npc.posX), MathHelper.floor(npc.posY + 0.3), MathHelper.floor(npc.posZ)) && npc.onGround) { want = ""; return Body.Way.THERE; }
        if (!key.equals(want) || npc.ticksExisted - planned > 60 || step >= way.size() && npc.ticksExisted - planned > 20) {
            boolean fresh = !key.equals(want);
            want = key;
            planned = npc.ticksExisted;
            if (!plan(goal, fresh)) { return Body.Way.FAILED; }
        }
        if (goalAt == null) { waited = npc.ticksExisted; m.body.keys(0, 0, false); return Body.Way.MOVING; }
        if (step >= way.size()) {
            if (shore != null) { leaving = shore; leapt = npc.ticksExisted; over(); return Body.Way.MOVING; }
            want = "";
            return Body.Way.THERE;
        }
        return follow();
    }

    private EnumFacing shore;

    /** The place on board that serves the goal; if there is none, the side to leave her by; goalAt = null when that has to wait. */
    private boolean plan(Goal goal, boolean fresh) {
        List<BlockPos> all = new ArrayList<BlockPos>();
        BlockPos from = feet();
        Map<BlockPos, BlockPos> back = reach(from, all);
        BlockPos in = null, near = null;
        double low = 1e18;
        for (BlockPos p : all) {
            // A rung is no place to stay.
            if (box(npc.world, p.down()) == null && box(npc.world, p) == null || ladder(npc.world, p) && box(npc.world, p.down()) == null) { continue; }
            BlockPos q = seen(middle(p));
            if (goal.isInGoal(q.getX(), q.getY(), q.getZ())) { in = p; break; }
            double h = goal.heuristic(q.getX(), q.getY(), q.getZ());
            if (h < low) { low = h; near = p; }
        }
        shore = null;
        // A plank more or less: she heels, and a goal is measured in whole blocks of the world.
        if (in == null && low < 20) { in = near; if (near.equals(from)) { goalAt = from; way.clear(); step = 0; return true; } }
        if (in == null) {
            if (still < 60) { goalAt = null; return true; }
            // Into the sea only if that brings him nearer.
            in = side(goal, all, low);
            if (in == null) { m.body.why = "no way on board or off the ship"; return false; }
        }
        if (fresh) { stuck = 0; }
        if (fresh || !in.equals(goalAt)) { closer = npc.ticksExisted; least = 1e9; }
        goalAt = in;
        way.clear();
        step = 0;
        for (BlockPos p = in; !p.equals(from); p = back.get(p)) { way.add(0, p); }
        return true;
    }

    /** Where to go over the side: the nearest to what he wants, not onto stones far below. */
    private BlockPos side(Goal goal, List<BlockPos> all, double low) {
        World w = npc.world;
        BlockPos best = null;
        for (int i = 0; i < all.size(); i++) {
            BlockPos p = all.get(i);
            for (EnumFacing f : SIDES) {
                // Past the rail, if there is one, and what bulges below, in one leap.
                BlockPos r = outside(w, p, f);
                if (r == null) { continue; }
                Vec3d out = Ships.world(ship, middle(r));
                BlockPos o = new BlockPos(out);
                double h = goal.heuristic(o.getX(), o.getY(), o.getZ()) + i * 0.02;
                if (h >= low || !soft(w, o)) { continue; }
                low = h;
                best = p;
                shore = f;
            }
        }
        return best;
    }
    /** The column beside the ship over which one gets when he climbs over the rail here, or null. */
    static BlockPos outside(World w, BlockPos p, EnumFacing f) {
        AxisAlignedBB rail = box(w, p.offset(f));
        if (rail != null && rail.maxY > 1.5) { return null; }
        for (int k = 1; k < 5; k++) {
            BlockPos q = p.offset(f, k);
            if (k > 1 && !open(w, q, false) || !open(w, q.up(), false) || !open(w, q.up(2), false)) { return null; }
            if (!deckBelow(w, q, 40)) { return q; }
        }
        return null;
    }
    private static boolean deckBelow(World w, BlockPos p, int deep) { for (int i = 0; i <= deep; i++) { if (box(w, p.down(i)) != null) { return true; } } return false; }
    /** Water, or ground not far down. */
    private static boolean soft(World w, BlockPos p) {
        for (int i = 0; i < 40; i++) {
            IBlockState s = w.getBlockState(p.down(i));
            if (s.getMaterial() == net.minecraft.block.material.Material.WATER) { return true; }
            if (s.getMaterial().blocksMovement() || s.getMaterial().isLiquid()) { return i > 0 && i < 5; }
        }
        return false;
    }

    private void over() {
        Vec3d to = Ships.world(ship, at.addVector(leaving.getFrontOffsetX() * 3, 0, leaving.getFrontOffsetZ() * 3));
        steer(to, true);
        // Over the rail with a hand on it; a fence is too high for a jump.
        if (npc.onGround && holds(npc.posX, npc.posZ)) { npc.motionY = 0.56; npc.onGround = false; npc.isAirBorne = true; }
    }

    private void steer(Vec3d to, boolean run) {
        m.hands.look(to.x, npc.posY + npc.getEyeHeight() * 0.95, to.z);
        npc.rotationYaw = npc.rotationYawHead;
        m.body.toward(to.x, to.z, run);
    }

    private Body.Way follow() {
        World w = npc.world;
        while (step < way.size()) {
            BlockPos p = way.get(step);
            double x = p.getX() + 0.5 - at.x, z = p.getZ() + 0.5 - at.z, y = p.getY() - at.y;
            boolean last = step == way.size() - 1, rung = ladder(w, p);
            if (x * x + z * z < (last ? 0.12 : 0.2) + (rung ? 0.3 : 0) && Math.abs(y) < (rung ? 0.35 : 1.2)) { step++; closer = npc.ticksExisted; least = 1e9; continue; }
            // Straight over open deck instead of along the seams.
            if (!last && way.get(step + 1).getY() == p.getY() && Math.abs(y) < 0.6 && straight(way.get(step + 1))) { step++; least = 1e9; continue; }
            break;
        }
        if (step >= way.size()) { return Body.Way.MOVING; }
        BlockPos p = way.get(step);
        double x = p.getX() + 0.5 - at.x, z = p.getZ() + 0.5 - at.z, y = p.getY() - at.y, d = Math.sqrt(x * x + z * z);
        if (d + Math.abs(y) < least - 0.15) { least = d + Math.abs(y); closer = npc.ticksExisted; }
        else if (npc.ticksExisted - closer > 50) {
            bad.put(p, npc.ticksExisted + 600);
            closer = npc.ticksExisted;
            least = 1e9;
            planned = -99;
            if (++stuck > 6) { stuck = 0; m.body.why = "stuck on deck"; want = ""; return Body.Way.FAILED; }
            return Body.Way.MOVING;
        }
        BlockPos here = new BlockPos(at.x, at.y + 0.1, at.z);
        boolean rung = ladder(w, here);
        // Off at the top only when the feet are over the edge.
        if (rung && d < 1.6 && (y > 0.02 || y < -0.3 && d < 0.9)) {
            // Hand over hand; against the ladder, so that he does not swing off it.
            IBlockState s = w.getBlockState(here);
            EnumFacing f = s.getPropertyKeys().contains(BlockHorizontal.FACING) ? s.getValue(BlockHorizontal.FACING).getOpposite() : null;
            Vec3d to = Ships.world(ship, new Vec3d(p.getX() + 0.5 + (f == null ? 0 : f.getFrontOffsetX() * 0.6), at.y, p.getZ() + 0.5 + (f == null ? 0 : f.getFrontOffsetZ() * 0.6)));
            if (y > 0) { steer(to, false); npc.motionY = Math.max(npc.motionY, 0.2); } else { m.body.keys(0, 0, false); npc.motionY = Math.max(npc.motionY, -0.2); }
            return Body.Way.MOVING;
        }
        steer(Ships.world(ship, middle(p)), way.size() - step > 4);
        if (npc.onGround && (y > 0.6 && d < 1.5 || npc.collidedHorizontally && npc.ticksExisted - closer > 6)) { npc.getJumpHelper().setJumping(); }
        return Body.Way.MOVING;
    }

    /** Level planks all the way for the width of a man. */
    private boolean straight(BlockPos to) {
        double x = to.getX() + 0.5 - at.x, z = to.getZ() + 0.5 - at.z, d = Math.sqrt(x * x + z * z);
        if (d < 0.1) { return true; }
        double sx = -z / d * 0.36, sz = x / d * 0.36;
        for (double s = 0; s <= d; s += 0.3) {
            for (int i = -1; i < 2; i += 2) {
                BlockPos p = new BlockPos(at.x + x / d * s + sx * i, to.getY(), at.z + z / d * s + sz * i);
                if (!stands(npc.world, p) || box(npc.world, p) != null) { return false; }
            }
        }
        return true;
    }

    // ---- for fights: the edge of the deck

    /** Planks to stand on at a place of the world, within three blocks below. */
    static boolean holds(EntityNPCInterface n, Object ship, double x, double z) {
        Vec3d v = Ships.local(ship, new Vec3d(x, n.posY, z));
        BlockPos p = new BlockPos(v.x, v.y + 0.3, v.z);
        for (int i = 0; i < 4; i++) { if (box(n.world, p.down(i)) != null || ladder(n.world, p.down(i))) { return true; } }
        return false;
    }
    boolean holds(double x, double z) { return holds(npc, ship, x, z); }
    /** He means to go over the side. */
    boolean leaves() { return leaving != null; }

    String state() { return !aboard() ? "" : " aboard " + new BlockPos(at.x, at.y + 0.3, at.z).toString().replaceAll("BlockPos|[{}]", "") + " v " + Math.round(speed * 100) / 100.0 + (waits() ? " waits" : "") + (leaving != null ? " leaves" : "") + " " + step + "/" + way.size(); }
}
