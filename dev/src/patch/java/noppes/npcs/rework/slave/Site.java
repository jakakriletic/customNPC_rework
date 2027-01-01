package noppes.npcs.rework.slave;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import net.minecraft.block.*;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.IInventory;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * One lot under construction. The ground is cleared from the top, walls grow layer by layer, scaffolds go up when a layer is too high for the
 * one below, what hangs on walls comes last, then the scaffolds go and everything is looked over once more. Nothing is left half done.
 */
final class Site {
    enum Phase { CLEAR, BUILD, FIT, STRIKE, DONE }
    enum What { DIG, PUT, FELL, RAISE, STRIKE }

    static final double REACH = 5.0;
    private static final int STOREY = 4;

    static final class Op {
        final What what;
        final BlockPos p;
        final IBlockState want;
        Woods.Tree tree;
        Worker by;
        long until;
        int fails, held;
        /** Somebody stands there: not before this time. */
        long rest;
        Op(What what, BlockPos p, IBlockState want) { this.what = what; this.p = p; this.want = want; }
    }

    final Crew crew;
    final Plan plan;
    final Plan.Lot lot;
    final World w;
    Phase phase = Phase.CLEAR;
    /** Blocks this lot needs in all and how many are still missing, for the whistle. */
    int all, left, round, far;
    private final TreeMap<Integer, Map<Long, Op>> todo = new TreeMap<Integer, Map<Long, Op>>();
    private int size;
    private final List<int[]> ring = new ArrayList<int[]>();
    /** Columns of the present platforms that stand on a pole of their own. */
    private final Set<Long> posts = new HashSet<Long>();
    /** Highest wanted block above the feet, per column, for the decks. */
    private final Map<Long, Integer> tops = new HashMap<Long, Integer>();
    private int decks, raised;
    /** As the foreman last found it: there is something to do that can be paid for. */
    boolean ready = true;
    int workers;

    Site(Crew crew, Plan plan, Plan.Lot lot) {
        this.crew = crew; this.plan = plan; this.lot = lot; this.w = crew.world();
        int high = 0;
        for (int i = lot.from; i < lot.to; i++) {
            if (plan.state(i).getBlock() == Blocks.AIR) { continue; }
            BlockPos p = plan.pos(i);
            long k = col(p.getX(), p.getZ());
            Integer t = tops.get(k);
            if (t == null || p.getY() > t) { tops.put(k, p.getY()); }
            high = Math.max(high, p.getY() - lot.feet);
        }
        decks = high <= STOREY ? 0 : (high - STOREY + STOREY - 1) / STOREY;
        for (int x = lot.x0 - 1; x <= lot.x1 + 1; x++) { for (int z = lot.z0 - 1; z <= lot.z1 + 1; z++) {
            if (tops.containsKey(col(x, z))) { continue; }
            boolean beside = false;
            for (int a = -1; a <= 1 && !beside; a++) { for (int b = -1; b <= 1; b++) { beside |= tops.containsKey(col(x + a, z + b)); } }
            if (beside) { ring.add(new int[] {x, z}); }
        } }
        begin(Phase.CLEAR);
    }

    static long col(int x, int z) { return (long) x << 32 | z & 0xFFFFFFFFL; }

    boolean loaded() { return w.isAreaLoaded(new BlockPos(lot.x0 - 2, lot.feet, lot.z0 - 2), new BlockPos(lot.x1 + 2, lot.feet, lot.z1 + 2)); }

    // ---- what is to be done

    /** Needs something to hold on to, so it comes after the walls. */
    static boolean fitting(IBlockState s) {
        Block b = s.getBlock();
        return !s.getMaterial().blocksMovement() || b instanceof BlockDoor || b instanceof BlockBed || b instanceof BlockFlowerPot || b instanceof BlockCactus || b instanceof BlockBasePressurePlate || b instanceof BlockSkull || b instanceof BlockBanner;
    }

    /** Whether what stands there will do. */
    static boolean same(IBlockState have, IBlockState want) {
        if (have == want) { return true; }
        Block h = have.getBlock(), b = want.getBlock();
        if (b == Blocks.AIR) { return have.getMaterial() == Material.AIR || h instanceof BlockScaffold || have.getMaterial() == Material.VINE; }
        if (b == Blocks.GRASS && h == Blocks.DIRT || b == Blocks.DIRT && h == Blocks.GRASS) { return true; }
        if (want.getMaterial() == Material.WATER) { return have.getMaterial() == Material.WATER; }
        if (h != b) { return b instanceof BlockFurnace && h instanceof BlockFurnace; }
        if (b instanceof BlockDoor || b instanceof BlockFenceGate || b instanceof BlockTrapDoor || b instanceof BlockLeaves || b instanceof BlockCrops || b instanceof BlockFarmland || b instanceof BlockVine || b instanceof BlockSapling || b instanceof BlockBed) { return true; }
        return b.getMetaFromState(have) == b.getMetaFromState(want);
    }

    private void add(Op o) {
        // Below the water nobody can stand next to his work: from the start he reaches as far as one who has tried in vain.
        if (o.what == What.PUT && o.p.getY() < lot.feet - 2 && w.getBlockState(o.p).getMaterial().isLiquid()) { o.fails = 1; }
        Map<Long, Op> m = todo.get(o.p.getY());
        if (m == null) { todo.put(o.p.getY(), m = new LinkedHashMap<Long, Op>()); }
        if (m.put(o.p.toLong(), o) == null) { size++; }
    }
    private void drop(Op o) {
        Map<Long, Op> m = todo.get(o.p.getY());
        if (m != null && m.remove(o.p.toLong()) != null) { size--; if (m.isEmpty()) { todo.remove(o.p.getY()); } }
    }

    private void fell(Woods.Tree t, Set<Long> felled) {
        for (BlockPos l : t.logs) { felled.add(l.toLong()); }
        Op o = new Op(What.FELL, t.base, null);
        o.tree = t;
        add(o);
    }

    static boolean vacant(IBlockState state) {
        return state.getBlock()==Blocks.AIR || state.getBlock()==Blocks.SNOW_LAYER || state.getBlock() instanceof BlockScaffold;
    }

    private void begin(Phase next) {
        phase = next;
        raised = 0;
        todo.clear();
        size = 0;
        if (next == Phase.CLEAR && !lot.kind.equals("repair")) {
            Set<Long> felled = new HashSet<Long>();
            for (int x = lot.x0 - 1; x <= lot.x1 + 1; x++) { for (int z = lot.z0 - 1; z <= lot.z1 + 1; z++) {
                for (int y = lot.feet - 2; y <= lot.feet + 12; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (felled.contains(p.toLong()) || !w.getBlockState(p).getBlock().isWood(w, p)) { continue; }
                    Woods.Tree t = Woods.tree(w, p);
                    if (t == null) { continue; }
                    fell(t, felled);
                }
            } }
            // So does every tree around whose crown hangs into what is to be there.
            Set<Long> room = new HashSet<Long>();
            for (int i = lot.from; i < lot.to; i++) { BlockPos p = plan.pos(i); room.add(p.toLong()); if (p.getY() <= lot.feet) { for (int y = 1; y <= 5; y++) { room.add(p.up(y).toLong()); } } }
            for (int x = lot.x0 - 6; x <= lot.x1 + 6; x++) { for (int z = lot.z0 - 6; z <= lot.z1 + 6; z++) { for (int y = lot.feet - 1; y <= lot.feet + 4; y++) {
                BlockPos p = new BlockPos(x, y, z);
                if (felled.contains(p.toLong()) || !w.isBlockLoaded(p) || !w.getBlockState(p).getBlock().isWood(w, p) || crew.covers(x, z, 0) && !lot.near(x, z, 0)) { continue; }
                Woods.Tree t = Woods.tree(w, p);
                boolean in = false;
                if (t != null) { for (BlockPos l : t.leaves) { if (room.contains(l.toLong())) { in = true; break; } } }
                if (in) { fell(t, felled); } else { felled.add(p.toLong()); if (t != null) { for (BlockPos l : t.logs) { felled.add(l.toLong()); } } }
            } } }
        }
        all = left = 0;
        // The wall of a shaft may be whatever rock is there.
        boolean loose = lot.kind.equals("shaft");
        for (int i = lot.from; i < lot.to; i++) {
            IBlockState want = plan.state(i);
            BlockPos p = plan.pos(i);
            IBlockState have = w.getBlockState(p);
            if (lot.kind.equals("repair") && !vacant(have)) { continue; }
            boolean air = want.getBlock() == Blocks.AIR;
            if (!air) { all++; }
            if (same(have, want) || loose && want.getBlock() == Blocks.COBBLESTONE && have.isFullCube() && have.getMaterial() != Material.SAND && !(have.getBlock() instanceof BlockFalling)) { continue; }
            if (!air) { left++; }
            boolean gives = Floor.gives(w, p, have) || have.getBlock() instanceof BlockScaffold;
            if (next == Phase.CLEAR) { if (!gives || air && !have.getMaterial().isLiquid() && have.getMaterial() != Material.AIR) { if (may(p, have)) { add(new Op(What.DIG, p, null)); } } }
            else if (next == Phase.BUILD) { if (!air && !fitting(want)) { add(new Op(What.PUT, p, want)); } }
            else if (next == Phase.FIT) { if (!air && fitting(want)) { add(new Op(What.PUT, p, want)); } }
        }
        if (next == Phase.STRIKE) {
            for (int[] c : ring) { for (int y = lot.y1 + 6; y >= lot.feet - 24 && y > 0; y--) { if (w.getBlockState(new BlockPos(c[0], y, c[1])).getBlock() instanceof BlockScaffold) { add(new Op(What.STRIKE, new BlockPos(c[0], lot.feet, c[1]), null)); break; } } }
        }
        raise();
    }

    /** Not to be taken away: bedrock, chests with things in them, and what somebody else has put there on purpose. */
    private boolean may(BlockPos p, IBlockState s) { return s.getBlockHardness(w, p) >= 0 && !(w.getTileEntity(p) instanceof IInventory); }

    // ---- the scaffold

    /** The lowest layer with something other than old scaffolds to take away. */
    private int low() { for (Map.Entry<Integer, Map<Long, Op>> e : todo.entrySet()) { for (Op o : e.getValue().values()) { if (o.what != What.STRIKE) { return e.getKey(); } } } return Integer.MAX_VALUE; }

    /** M50: the next storey, once everything that can be reached from the one below stands. Only where hands are wanted up there a small platform on a pole
        goes up; one that is of no more use comes down at the same time. */
    private void raise() {
        if (phase != Phase.BUILD && phase != Phase.FIT || todo.isEmpty()) { return; }
        int low = low();
        while (low < Integer.MAX_VALUE && raised < decks && low > lot.feet + STOREY + raised * STOREY) {
            int k = ++raised, y = lot.feet + k * STOREY - 1;
            Set<Long> wanted = towers(y);
            for (int[] c : ring) {
                BlockPos p = new BlockPos(c[0], y, c[1]);
                if (wanted.contains(col(c[0], c[1]))) {
                    // They are at the height of layers that are done, so they are the first in the list.
                    if (Floor.gives(w, p, w.getBlockState(p)) && !w.getBlockState(p).getMaterial().isLiquid()) { add(new Op(What.RAISE, p, null)); }
                } else if (scaffolded(c[0], c[1])) { add(new Op(What.STRIKE, p, null)); }
            }
        }
    }
    private boolean scaffolded(int x, int z) { for (int y = lot.y1 + 6; y >= lot.feet - 24 && y > 0; y--) { if (w.getBlockState(new BlockPos(x, y, z)).getBlock() instanceof BlockScaffold) { return true; } } return false; }

    /** The columns that get a deck at height y: as few platforms as reach all that is still to be done from there. Their poles are left in posts. */
    private Set<Long> towers(int y) {
        List<BlockPos> high = new ArrayList<BlockPos>();
        for (Map<Long, Op> m : todo.subMap(y + 2, raised >= decks ? 256 : y + 6).values()) { for (Op o : m.values()) { if (o.what == What.PUT) { high.add(o.p); } } }
        Set<Long> r = new HashSet<Long>();
        posts.clear();
        if (high.isEmpty()) { return r; }
        Map<Long, java.util.BitSet> sees = new LinkedHashMap<Long, java.util.BitSet>();
        for (int[] c : ring) {
            BlockPos p = new BlockPos(c[0], y, c[1]);
            IBlockState s = w.getBlockState(p);
            if (s.getMaterial().isLiquid() || !(Floor.gives(w, p, s) || s.getBlock() instanceof BlockScaffold)) { continue; }
            java.util.BitSet b = new java.util.BitSet(high.size());
            for (int i = 0; i < high.size(); i++) { BlockPos q = high.get(i); double dx = q.getX() - c[0], dz = q.getZ() - c[1], dy = q.getY() + 0.5 - (y + 1 + 1.62); if (dx * dx + dy * dy + dz * dz <= REACH * REACH) { b.set(i); } }
            if (!b.isEmpty()) { sees.put(col(c[0], c[1]), b); }
        }
        // A pole with a plank to either side of it.
        Map<Long, java.util.BitSet> decks = new LinkedHashMap<Long, java.util.BitSet>();
        for (Map.Entry<Long, java.util.BitSet> e : sees.entrySet()) {
            java.util.BitSet b = (java.util.BitSet) e.getValue().clone();
            for (long n : beside(e.getKey())) { if (sees.containsKey(n)) { b.or(sees.get(n)); } }
            decks.put(e.getKey(), b);
        }
        java.util.BitSet left = new java.util.BitSet(high.size());
        left.set(0, high.size());
        while (!left.isEmpty()) {
            long best = 0;
            double top = 0;
            for (Map.Entry<Long, java.util.BitSet> e : decks.entrySet()) {
                java.util.BitSet b = (java.util.BitSet) e.getValue().clone();
                b.and(left);
                if (b.isEmpty()) { continue; }
                int x = (int) (e.getKey() >> 32), z = (int) (long) e.getKey();
                // Rather a storey more on a pole that stands than a new one.
                double g = b.cardinality() * (w.getBlockState(new BlockPos(x, y - 1, z)).getBlock() instanceof BlockScaffold ? 1.5 : 1);
                if (g > top) { top = g; best = e.getKey(); }
            }
            if (top == 0) { break; }
            left.andNot(decks.get(best));
            posts.add(best);
            r.add(best);
            for (long n : beside(best)) { if (sees.containsKey(n)) { r.add(n); } }
        }
        return r;
    }
    private static long[] beside(long c) { int x = (int) (c >> 32), z = (int) c; return new long[] {col(x + 1, z), col(x - 1, z), col(x, z + 1), col(x, z - 1)}; }

    private void raiseAt(BlockPos p) {
        if (lot.kind.equals("repair") && !vacant(w.getBlockState(p))) { return; }
        put(p, true);
        if (!posts.contains(col(p.getX(), p.getZ()))) { return; }
        for (BlockPos q = p.down(); q.getY() > 1 && p.getY() - q.getY() < 40; q = q.down()) {
            IBlockState s = w.getBlockState(q);
            if (s.getBlock() instanceof BlockScaffold) { break; }
            if (!Floor.gives(w, q, s) || s.getMaterial().isLiquid() || lot.kind.equals("repair") && !vacant(s)) { break; }
            put(q, false);
        }
    }
    private void put(BlockPos p, boolean deck) { w.setBlockState(p, Slaves.scaffold.getDefaultState().withProperty(BlockScaffold.DECK, deck), 2); }

    boolean holds(BlockPos p) { return phase != Phase.DONE && lot.near(p.getX(), p.getZ(), 1) && p.getY() <= lot.y1 + 6 && p.getY() >= lot.feet - 24; }

    // ---- handing out work

    int open() { return size; }

    /** Water or lava that runs in from outside, where the bank was dug away, gets a new bank. */
    static void dam(World w, Plan plan, int from, int to) {
        Set<Long> mine = null;
        List<BlockPos> wet = new ArrayList<BlockPos>();
        for (int i = from; i < to; i++) {
            if (plan.state(i).getBlock() != Blocks.AIR) { continue; }
            BlockPos p = plan.pos(i);
            if (!w.isBlockLoaded(p) || !w.getBlockState(p).getMaterial().isLiquid()) { continue; }
            wet.add(p);
            if (mine == null) { mine = new HashSet<Long>(); for (int k = 0; k < plan.what.length; k++) { mine.add(plan.pos(k).toLong()); } }
            for (EnumFacing f : EnumFacing.VALUES) {
                BlockPos q = p.offset(f);
                if (f == EnumFacing.DOWN || mine.contains(q.toLong()) || !w.isBlockLoaded(q) || !w.getBlockState(q).getMaterial().isLiquid()) { continue; }
                w.setBlockState(q, (w.getBlockState(q.up()).getMaterial() == Material.AIR ? Blocks.GRASS : Blocks.DIRT).getDefaultState(), 3);
            }
        }
        // What ran in before has no spring any more; if it has, it comes back by itself.
        for (BlockPos p : wet) { w.setBlockState(p, Blocks.AIR.getDefaultState(), 3); }
    }

    /** Goes on to the next phase when nothing is left of this one. True while the lot is not done. */
    boolean tick() {
        int guard = 0;
        while (phase != Phase.DONE && todo.isEmpty() && guard++ < 8) {
            switch (phase) {
                case CLEAR: dam(w, plan, lot.from, lot.to); begin(Phase.BUILD); break;
                case BUILD: begin(Phase.FIT); break;
                case FIT: begin(Phase.STRIKE); break;
                case STRIKE:
                    dam(w, plan, lot.from, lot.to);
                    begin(Phase.CLEAR);
                    if (todo.isEmpty() && left == 0 || round++ >= 3) { phase = Phase.DONE; todo.clear(); }
                    break;
                default:
            }
        }
        return phase != Phase.DONE;
    }

    private boolean free(Op o, Worker m, long now) { return now >= o.rest && (o.by == null || o.by == m || now > o.until || o.by.job == null || !o.by.alive()); }

    /** The cells that may be worked at now. */
    private List<Op> window() {
        List<Op> l = new ArrayList<Op>();
        if (todo.isEmpty()) { return l; }
        if (phase == Phase.CLEAR) {
            // Trees first, then from the top down.
            int n = 0;
            for (Map<Long, Op> m : todo.values()) { for (Op o : m.values()) { if (o.what == What.FELL) { l.add(o); } } }
            if (!l.isEmpty()) { return l; }
            for (Map<Long, Op> m : todo.descendingMap().values()) { l.addAll(m.values()); if (++n >= 2) { break; } }
            return l;
        }
        if (phase == Phase.STRIKE) { for (Map<Long, Op> m : todo.values()) { l.addAll(m.values()); } return l; }
        int n = 0, low = low();
        for (Map.Entry<Integer, Map<Long, Op>> e : todo.entrySet()) {
            // Taking away an old scaffold keeps nobody waiting.
            if (e.getKey() < low) { l.addAll(e.getValue().values()); continue; }
            // Whoever is ahead of the scaffold waits for it.
            if (n > 0 && (e.getKey() > low + 1 || raised < decks && e.getKey() > lot.feet + STOREY + raised * STOREY)) { break; }
            l.addAll(e.getValue().values());
            boolean decksOnly = false;
            for (Op o : e.getValue().values()) { decksOnly |= o.what == What.RAISE; }
            if (decksOnly || ++n >= 2) { break; }
        }
        return l;
    }

    /** How far a cell is from the building, on the map. */
    double away(BlockPos p) { return away(p.getX(), p.getZ()); }
    double away(int x, int z) { double dx = Math.max(0, Math.max(lot.x0 - x, x - lot.x1)), dz = Math.max(0, Math.max(lot.z0 - z, z - lot.z1)); return Math.sqrt(dx * dx + dz * dz); }

    static double reach(Op o) { return o.fails > 4 ? 400 : REACH + o.fails * 4; }

    boolean reaches(Op o, BlockPos stand, double feet) {
        double dx = o.p.getX() - stand.getX(), dz = o.p.getZ() - stand.getZ(), dy = o.p.getY() + 0.5 - (feet + 1.62), r = reach(o);
        switch (o.what) {
            case STRIKE: return dx * dx + dz * dz <= r * r && !scaffold(stand);
            case FELL: return Math.abs(dx) + Math.abs(dz) <= 2 + o.fails * 4 && Math.abs(o.p.getY() - feet) <= 3 + o.fails * 4;
            case RAISE: return dx * dx + dz * dz <= r * r && dy <= 6 && dy >= -6;
            case PUT: if (dx == 0 && dz == 0 && (o.p.getY() == stand.getY() || o.p.getY() == stand.getY() + 1) && o.want.getMaterial().blocksMovement() && o.fails < 5) { return false; }
            default: return dx * dx + dy * dy + dz * dz <= r * r;
        }
    }
    private boolean scaffold(BlockPos p) { return w.getBlockState(p).getBlock() instanceof BlockScaffold || w.getBlockState(p.down()).getBlock() instanceof BlockScaffold; }

    Path.Goal goal(final Op o) {
        return new Path.Goal() {
            @Override public boolean at(BlockPos q) { return reaches(o, q, q.getY()) && (o.fails > 0 || Floor.kind(w, q) != Floor.WATER); }
            @Override public double left(int x, int y, int z) {
                double dx = x - o.p.getX(), dz = z - o.p.getZ(), dy = o.what == What.STRIKE ? 0 : y + 1 - o.p.getY();
                return Math.max(0, Math.sqrt(dx * dx + dy * dy + dz * dz) - reach(o)) * 1.05;
            }
        };
    }

    /** Whether anything can be done here with what is in the chests. */
    boolean payable() {
        if (plan.service || crew.free) { return size > 0; }
        for (Op o : window()) { if (o.what != What.PUT || crew.store.can(o.want)) { return true; } }
        return false;
    }

    /** The next cell for him: one within reach from where he stands, or else the one nearest to him. */
    Op take(Worker m) {
        long now = w.getTotalWorldTime();
        BlockPos stand = m.walker.cell();
        Op best = null;
        double low = Double.MAX_VALUE;
        boolean paid = plan.service || crew.free;
        for (Op o : window()) {
            if (!free(o, m, now)) { continue; }
            if (o.what == What.PUT && !paid && !crew.store.can(o.want)) { continue; }
            double d = o.p.distanceSq(m.npc.posX, m.npc.posY + 1, m.npc.posZ) + o.fails * 60;
            if (o.what == What.PUT || o.what == What.DIG) {
                if (reaches(o, stand, m.npc.posY)) { d = d * 0.02 + (o.want == null ? 0 : o.p.getY() - lot.feet) * 0.01; }
                // Blocks go next to blocks.
                if (o.what == What.PUT && d < low && !leans(o.p)) { d += 40; }
            }
            if (d < low) { low = d; best = o; }
        }
        if (best != null) { best.by = m; best.until = now + 300; }
        return best;
    }

    private boolean leans(BlockPos p) { for (net.minecraft.util.EnumFacing f : net.minecraft.util.EnumFacing.VALUES) { if (w.getBlockState(p.offset(f)).getMaterial().blocksMovement()) { return true; } } return false; }

    void give(Op o) { if (o != null) { o.by = null; } }
    void failed(Op o) { o.by = null; o.fails++; if (o.fails > 2) { far++; } }
    void done(Op o) { drop(o); if (o.what == What.PUT) { left = Math.max(0, left - 1); } if (o.what == What.RAISE || o.what == What.STRIKE) { return; } raise(); }

    /** One stroke at a cell in reach. True when it is finished, false when he has to go on or try again. */
    boolean work(Worker m, Op o) {
        o.until = w.getTotalWorldTime() + 200;
        switch (o.what) {
            case FELL: if (m.fell(o.tree, false)) { done(o); return true; } return false;
            case DIG: {
                IBlockState s = w.getBlockState(o.p);
                if (lot.kind.equals("shaft") && crew.mine.seal(m, o.p)) { return false; }
                if (s.getMaterial() == Material.AIR || s.getMaterial().isLiquid() || s.getBlock() instanceof BlockScaffold || m.dig(o.p)) { if (w.getBlockState(o.p).getMaterial() == Material.AIR || !may(o.p, w.getBlockState(o.p)) || w.getBlockState(o.p).getMaterial().isLiquid() || o.fails++ > 8) { done(o); return true; } }
                return false;
            }
            case RAISE: m.look(o.p); m.swing(); m.show(new net.minecraft.item.ItemStack(Slaves.scaffold)); raiseAt(o.p); m.sound(o.p, SoundType.WOOD, true); done(o); return true;
            case STRIKE: {
                int n = 0;
                m.look(o.p.up(2)); m.swing(); m.show(net.minecraft.item.ItemStack.EMPTY);
                for (int y = lot.y1 + 6; y >= lot.feet - 24 && y > 0; y--) {
                    BlockPos p = new BlockPos(o.p.getX(), y, o.p.getZ());
                    if (!(w.getBlockState(p).getBlock() instanceof BlockScaffold)) { continue; }
                    if (n++ == 0) { w.playEvent(2001, p, Block.getStateId(w.getBlockState(p))); }
                    w.setBlockState(p, Blocks.AIR.getDefaultState(), 2);
                    if (n >= 5) { return false; }
                }
                done(o);
                return true;
            }
            default: {
                IBlockState have = w.getBlockState(o.p);
                if (same(have, o.want) || lot.kind.equals("repair") && !vacant(have)) { done(o); return true; }
                if (!(Floor.gives(w, o.p, have) || have.getBlock() instanceof BlockScaffold)) {
                    // Something fell or grew into the place.
                    if (!may(o.p, have)) { done(o); return true; }
                    m.dig(o.p);
                    return false;
                }
                if (o.want.getMaterial().blocksMovement() && occupied(o)) { give(o); o.until = 0; o.rest = w.getTotalWorldTime() + 12; return true; }
                if (!plan.service && !crew.store.pay(o.want)) { give(o); ready = false; return true; }
                m.look(o.p);
                // He brings the raw thing; under his hand it turns into the block of the drawing.
                IBlockState raw = Price.raw(o.want);
                m.show(Price.item(raw == null ? o.want : raw));
                m.swing();
                w.setBlockState(o.p, o.want, 2);
                if (raw != null && raw.getBlock() != o.want.getBlock() && w instanceof net.minecraft.world.WorldServer) { ((net.minecraft.world.WorldServer) w).spawnParticle(net.minecraft.util.EnumParticleTypes.BLOCK_CRACK, o.p.getX() + 0.5, o.p.getY() + 0.5, o.p.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.02, Block.getStateId(raw)); }
                plan.dress(w, o.p);
                net.minecraft.tileentity.TileEntity t = w.getTileEntity(o.p);
                if (t instanceof TileSlaveChest) { ((TileSlaveChest) t).own(crew.owner); }
                m.sound(o.p, o.want.getBlock().getSoundType(o.want, w, o.p, null), true);
                crew.placed++;
                done(o);
                return true;
            }
        }
    }

    private boolean occupied(Op op) {
        for (EntityLivingBase e : w.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(op.p).shrink(0.05))) {
            Worker o = Worker.of(e);
            // One of ours steps aside; an animal that will not move is led away.
            if (o != null) { o.aside(this); }
            else if (++op.held > 4 && !(e instanceof net.minecraft.entity.player.EntityPlayer)) { lead(e, op); }
            return true;
        }
        return false;
    }
    private void lead(EntityLivingBase e, Op op) {
        for (int r = 2; r < 9; r++) { for (int k = 0; k < 8; k++) {
            double a = (k + op.held) * Math.PI / 4;
            BlockPos to = Floor.near(w, new BlockPos(op.p.getX() + 0.5 + Math.cos(a) * r, lot.feet, op.p.getZ() + 0.5 + Math.sin(a) * r), 2);
            if (to != null && !to.equals(op.p) && !to.up().equals(op.p) && !wants(to) && !wants(to.up())) { e.dismountRidingEntity(); e.setPositionAndUpdate(to.getX() + 0.5, to.getY(), to.getZ() + 0.5); return; }
        } }
    }
    /** Something solid is still to come here. */
    boolean wants(BlockPos p) {
        Map<Long, Op> m = todo.get(p.getY());
        Op o = m == null ? null : m.get(p.toLong());
        return o != null && o.what == What.PUT && o.want.getMaterial().blocksMovement();
    }

    String text() { return lot.name + " " + phase.name().toLowerCase(java.util.Locale.ROOT) + " " + (all - left) + "/" + all + " open " + size + " decks " + raised + "/" + decks + " hands " + workers + (far > 0 ? " far " + far : "") + (round > 0 ? " round " + round : "") + next(); }
    /** What the next cells wait for. */
    private String next() {
        StringBuilder b = new StringBuilder();
        int n = 0;
        for (Op o : window()) {
            if (n++ > 2) { break; }
            b.append(" | ").append(o.what).append(' ').append(o.p.getX()).append(' ').append(o.p.getY()).append(' ').append(o.p.getZ()).append(o.want == null ? "" : " " + o.want.getBlock().getRegistryName().getResourcePath() + (crew.store.can(o.want) ? "" : " UNPAID")).append(" x").append(o.fails).append(o.held > 0 ? " held " + o.held : "").append(o.by == null ? "" : " by " + o.by.npc.getName() + " " + (o.until - w.getTotalWorldTime()));
        }
        return b.toString();
    }
}
