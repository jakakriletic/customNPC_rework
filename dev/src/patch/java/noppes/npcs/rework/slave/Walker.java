package noppes.npcs.rework.slave;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * The legs of a slave. He is carried along the cells of a way that was found free, so there is nothing he could get stuck at; when a cell has
 * changed meanwhile, the way is looked for anew.
 */
final class Walker {
    enum Go { MOVING, THERE, FAILED }

    /** Cells that all slaves together may look at in a tick. */
    private static final int PURSE = 5000;
    private static long purseAt = -1;
    private static int purse;

    private final Worker me;
    private final EntityNPCInterface npc;
    private String key = "";
    private Go go = Go.THERE;
    private Path.Goal goal;
    private Path search;
    private List<Path.Node> way = Collections.emptyList();
    private int at, tries, seek, failedAt;
    private boolean scaffolds;
    private double fall, fromY, long0;
    private BlockPos door;
    /** Set while he hangs on or stands where only his own legs hold him. */
    int moved;

    Walker(Worker me) { this.me = me; this.npc = me.npc; }

    World w() { return npc.world; }
    BlockPos cell() { return cell(npc); }

    /** The cell his feet are in; on a slab that is the cell of the slab. */
    static BlockPos cell(Entity e) {
        BlockPos p = new BlockPos(MathHelper.floor(e.posX), MathHelper.floor(e.posY + 0.05), MathHelper.floor(e.posZ));
        if (Floor.stands(e.world, p)) { return p; }
        // Farmland and paths are lower than their cell.
        BlockPos u = p.up();
        if (e.posY + 0.3 > u.getY() && Floor.stands(e.world, u)) { return u; }
        // He leans over an edge.
        double fx = e.posX - p.getX() - 0.5, fz = e.posZ - p.getZ() - 0.5;
        BlockPos x = p.add(fx > 0 ? 1 : -1, 0, 0), z = p.add(0, 0, fz > 0 ? 1 : -1);
        BlockPos a = Math.abs(fx) > Math.abs(fz) ? x : z, b = a == x ? z : x;
        return Floor.stands(e.world, a) ? a : Floor.stands(e.world, b) ? b : p;
    }

    boolean moving() { return !key.isEmpty() && go == Go.MOVING; }
    void halt() { if (moving()) { key = ""; search = null; way = Collections.emptyList(); at = 0; } }

    /** Asked for every tick; the same key goes on with the same way. */
    Go to(String want, Path.Goal g, boolean mayScaffold) {
        if (!want.equals(key)) {
            key = want; goal = g; scaffolds = mayScaffold; tries = parts = 0; go = Go.MOVING;
            begin();
        } else if (go == Go.FAILED && npc.ticksExisted - failedAt > 60) { tries = parts = 0; go = Go.MOVING; begin(); }
        if (go == Go.MOVING) { step(); }
        return go;
    }

    static Path.Goal near(final BlockPos p, final double r) {
        return new Path.Goal() {
            @Override public boolean at(BlockPos q) { return q.distanceSq(p) <= r * r; }
            @Override public double left(int x, int y, int z) { double dx = x - p.getX(), dy = y - p.getY(), dz = z - p.getZ(); return Math.max(0, Math.sqrt(dx * dx + dy * dy + dz * dz) - r) * 1.02; }
        };
    }
    Go near(BlockPos p, double r, boolean mayScaffold) { return to("near" + r + ":" + p.toLong(), near(p, r), mayScaffold); }

    private void begin() {
        way = Collections.emptyList();
        at = 0;
        seek = 0;
        BlockPos c = cell();
        if (!Floor.stands(w(), c)) {
            // In the air or in a block: let him fall first, then set him on his feet.
            BlockPos n = Floor.near(w(), c, 3);
            if (n != null) { put(n.getX() + 0.5, Floor.height(w(), n), n.getZ() + 0.5); c = n; }
        }
        search = new Path(w(), c, goal, scaffolds, Path.MOST);
    }

    private static int take(World w, int n) {
        long t = w.getTotalWorldTime();
        if (t != purseAt) { purseAt = t; purse = PURSE; }
        int k = Math.min(n, purse);
        purse -= k;
        return k;
    }

    private void step() {
        if (search != null) {
            int n = take(w(), 1200);
            if (n > 0) { purse += n - search.run(n); }
            if (search.state == Path.State.RUNNING) { seek++; stand(); return; }
            if (search.state == Path.State.NONE) { search = null; go = Go.FAILED; failedAt = npc.ticksExisted; stand(); return; }
            way = search.way();
            part = search.part;
            search = null;
            at = 1;
            fall = 0;
            fromY = npc.posY;
            long0 = way.size();
        }
        double left = pace();
        for (int guard = 0; guard < 4 && left > 1.0E-3; guard++) {
            if (at >= way.size() && part) { if (++parts > 6) { go = Go.FAILED; failedAt = npc.ticksExisted; stand(); } else { begin(); } return; }
            if (at >= way.size()) { go = Go.THERE; stand(); shut(true); return; }
            left = carry(way.get(at - 1), way.get(at), left);
            if (left < 0) { if (++tries > 8) { go = Go.FAILED; failedAt = npc.ticksExisted; } else { begin(); } return; }
        }
    }

    /** Slowed slaves walk as much slower as they work; hurried ones gain less with their legs than with their hands. */
    static double legs(double haste) { return haste < 1 ? haste : Math.min(1.6, Math.sqrt(haste)); }
    private double pace() {
        double v = (way.size() - at > 14 ? 0.25 : 0.205) * legs(me.haste()) * (me.life() == null ? 1 : me.life().walk());
        npc.setSprinting(false);
        return v;
    }

    /** Moves him towards the next cell; what is left of the step, or -1 when the way is no longer good. */
    private boolean part;
    private int parts;
    private String why = "";
    private double bad(String s, BlockPos p) { why = s + " " + p.getX() + " " + p.getY() + " " + p.getZ() + " " + w().getBlockState(p).getBlock().getRegistryName().getResourcePath() + " over " + w().getBlockState(p.down()).getBlock().getRegistryName().getResourcePath(); return -1; }
    private double carry(Path.Node a, Path.Node b, double v) {
        World w = w();
        BlockPos p = b.p;
        if (b.how == Path.RISE) {
            // The scaffold goes into the cell he stands in, and lifts him.
            BlockPos under = a.p;
            if (Floor.kind(w, under) == Floor.OPEN) { if (!me.crew.trail(w, under)) { return bad("rise", under); } npc.swingArm(net.minecraft.util.EnumHand.MAIN_HAND); }
        } else if (b.how == Path.SHAFT) {
            BlockPos top = new BlockPos(p.getX(), a.p.getY(), p.getZ());
            for (BlockPos q = p; q.getY() < top.getY(); q = q.up()) { if (Floor.kind(w, q) == Floor.OPEN && !me.crew.trail(w, q)) { return bad("shaft", q); } }
        } else if (!Floor.stands(w, p)) { return bad("walk", p); }
        open(p);
        double tx = p.getX() + 0.5, tz = p.getZ() + 0.5, ty = Floor.height(w, p), dx = tx - npc.posX, dz = tz - npc.posZ, flat = Math.sqrt(dx * dx + dz * dz), dy = ty - npc.posY;
        boolean same = a.p.getX() == p.getX() && a.p.getZ() == p.getZ();
        if (same || Floor.kind(w, p) == Floor.CLIMB && Math.abs(dy) > 0.6 && flat < 0.3) {
            double c = 0.62 * v, s = Math.signum(dy) * Math.min(c * (dy < 0 ? 1.5 : 1), Math.abs(dy)), k = flat < 1.0E-4 ? 0 : Math.min(1, v / flat);
            put(npc.posX + dx * k, npc.posY + s, npc.posZ + dz * k);
            if (Math.abs(ty - npc.posY) < 0.01) { next(); return v * 0.2; }
            return 0;
        }
        face(tx, tz);
        double full = Math.max(1.0E-3, Math.sqrt((tx - a.p.getX() - 0.5) * (tx - a.p.getX() - 0.5) + (tz - a.p.getZ() - 0.5) * (tz - a.p.getZ() - 0.5)));
        if (Floor.kind(w, npc.world.isBlockLoaded(p) ? cell0() : p) == Floor.WATER) { v *= 0.55; }
        double go = Math.min(v, flat), nx = flat < 1.0E-6 ? tx : npc.posX + dx / flat * go, nz = flat < 1.0E-6 ? tz : npc.posZ + dz / flat * go;
        double t = MathHelper.clamp(1 - (flat - go) / full, 0, 1), rise = ty - fromY;
        boolean slope = Floor.kind(w, p) == Floor.HALF || Floor.kind(w, a.p) == Floor.HALF;
        double y;
        if (rise > 0.7 && !slope) { y = fromY + rise * Math.min(1, t * 2.4) + Math.sin(Math.PI * t) * 0.22; }
        else if (rise >= -0.7 || slope && rise > -1.2) { y = fromY + rise * t; }
        else {
            // Over the edge first, then down.
            y = npc.posY;
            if (t > 0.6 || flat < 0.4) { fall = Math.min(0.9, fall + 0.08); y = Math.max(ty, npc.posY - fall); }
            put(nx, y, nz);
            if (flat - go < 1.0E-3 && y <= ty + 1.0E-3) { next(); }
            return 0;
        }
        put(nx, y, nz);
        if (flat - go < 1.0E-3) { put(tx, ty, tz); next(); return v - go; }
        return 0;
    }
    private BlockPos cell0() { return new BlockPos(npc.posX, npc.posY + 0.05, npc.posZ); }

    private void next() { at++; fall = 0; fromY = npc.posY; shut(false); }

    void face(double x, double z) {
        double dx = x - npc.posX, dz = z - npc.posZ;
        if (dx * dx + dz * dz < 1.0E-4) { return; }
        float yaw = (float) (MathHelper.atan2(dz, dx) * 57.29577951308232) - 90;
        npc.rotationYaw += MathHelper.clamp(MathHelper.wrapDegrees(yaw - npc.rotationYaw), -28, 28);
        npc.rotationYawHead = npc.renderYawOffset = npc.rotationYaw;
        npc.rotationPitch *= 0.7F;
    }

    private void put(double x, double y, double z) {
        npc.setPosition(x, y, z);
        still();
    }
    /** Holds him where he is for this tick; without it he falls and drifts as everybody. */
    void stand() { still(); }
    private void still() {
        npc.motionX = npc.motionY = npc.motionZ = 0;
        npc.fallDistance = 0;
        npc.onGround = true;
        npc.rwLed = true;
        moved = npc.ticksExisted;
    }

    // ---- doors: opened before him, closed behind him

    private void open(BlockPos p) {
        for (BlockPos q : new BlockPos[] {p, p.up()}) {
            IBlockState s = w().getBlockState(q);
            if (s.getBlock() instanceof BlockDoor) {
                if (!BlockDoor.isOpen(w(), q)) { ((BlockDoor) s.getBlock()).toggleDoor(w(), q, true); door = q; }
                return;
            }
            if (s.getBlock() instanceof BlockFenceGate && !s.getValue(BlockFenceGate.OPEN)) {
                w().setBlockState(q, s.withProperty(BlockFenceGate.OPEN, true), 10);
                w().playEvent(null, 1008, q, 0);
                door = q;
            }
        }
    }

    private void shut(boolean end) {
        if (door == null || npc.getDistanceSqToCenter(door) < (end ? 1.2 : 2.6)) { return; }
        BlockPos q = door;
        door = null;
        if (!w().isBlockLoaded(q)) { return; }
        for (Entity e : w().getEntitiesWithinAABB(net.minecraft.entity.EntityLivingBase.class, new net.minecraft.util.math.AxisAlignedBB(q).grow(0.8))) { if (e != npc) { return; } }
        IBlockState s = w().getBlockState(q);
        if (s.getBlock() instanceof BlockDoor) { ((BlockDoor) s.getBlock()).toggleDoor(w(), q, false); }
        else if (s.getBlock() instanceof BlockFenceGate && s.getValue(BlockFenceGate.OPEN)) { w().setBlockState(q, s.withProperty(BlockFenceGate.OPEN, false), 10); w().playEvent(null, 1014, q, 0); }
    }

    /** Words for the log. */
    String text() { return key + "/" + go + " " + at + "/" + way.size() + (search == null ? "" : " seeking " + search.count) + (why.isEmpty() ? "" : " last " + why); }

    /** Out of a place without a way out: set down at the nearest good cell to p. */
    boolean rescue(BlockPos p, int r) {
        BlockPos n = Floor.near(w(), p, r);
        if (n == null) { return false; }
        w().playEvent(2003, cell(), 0);
        put(n.getX() + 0.5, Floor.height(w(), n), n.getZ() + 0.5);
        key = "";
        return true;
    }

    List<BlockPos> cells() { List<BlockPos> l = new ArrayList<BlockPos>(); for (Path.Node n : way) { l.add(n.p); } return l; }
}
