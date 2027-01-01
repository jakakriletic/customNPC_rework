package noppes.npcs.rework.slave;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import noppes.npcs.LogWriter;

/**
 * The mine of a crew: a hut over a shaft with stairs, and from its landings long timbered galleries with side drifts every four blocks. No water
 * and no lava gets in, no floor is missing, no hole is left in the land.
 */
final class Mine {
    static final int FIRST = 12, STEP = 6, MAIN = 66, DRIFT = 28;

    static final class Level {
        int depth, main = 1;
        boolean dead;
        final Map<Integer, Integer> drifts = new HashMap<Integer, Integer>();
        BlockPos base;
        BlockPos u, v;
        /** d along the gallery, l to its side, h above its floor. */
        BlockPos at(int d, int l, int h) { return new BlockPos(base.getX() + u.getX() * d + v.getX() * l, base.getY() + h, base.getZ() + u.getZ() * d + v.getZ() * l); }
    }

    /** A piece of a gallery (drift 0) or a drift: its number is where it leaves the gallery, negative on the other side. */
    static final class Task {
        Level level;
        int drift, at, end, fails, saved;
        Worker by;
        final List<BlockPos> vein = new ArrayList<BlockPos>();
        int taken;
    }

    private final Crew crew;
    /** Corner of the shaft at the level of the hut's floor, and how the hut is turned. */
    private BlockPos corner;
    private int turns, plan = -1;
    private boolean built, told;
    final List<Level> levels = new ArrayList<Level>();
    private final List<Task> tasks = new ArrayList<Task>();
    private List<BlockPos> tries;
    private int tried;
    private double low;
    private BlockPos best;
    private int bestTurns, bestFeet;
    private long again = -100000;
    /** Old shafts, so that the next is not dug into them. */
    private final List<BlockPos> old = new ArrayList<BlockPos>();
    BlockPos wish;
    int dug, ores;

    Mine(Crew crew) { this.crew = crew; }

    BlockPos door() { return corner; }
    /** How far x z is from the steps round the shaft's core. */
    double off(int x, int z) {
        BlockPos c = local(corner, turns, 2, 0, 2);
        int a = Math.max(0, Math.abs(x - c.getX()) - 2), b = Math.max(0, Math.abs(z - c.getZ()) - 2);
        return Math.sqrt(a * a + b * b);
    }
    boolean well(BlockPos p, int r) { BlockPos c = local(corner, turns, 2, 0, 2); return Math.abs(p.getX() - c.getX()) <= 2 + r && Math.abs(p.getZ() - c.getZ()) <= 2 + r; }
    boolean told() { boolean t = !told; told = true; return t; }
    void built() { built = true; }
    boolean exists() { return corner != null; }

    // ---- where

    static BlockPos local(BlockPos corner, int turns, int x, int y, int z) { return corner.add(new BlockPos(x, y, z).rotate(Rotation.values()[turns & 3])); }

    /** Fire from a pocket of lava or a creeper may take a piece of the shaft: the crew looks every five minutes and mends it. */
    private void mend(World w) {
        for (Plan p : crew.plans) {
            if (p.id != plan || p.state != Plan.State.DONE) { continue; }
            boolean any = false;
            for (Plan.Lot l : p.lots) {
                for (int i = l.from; i < l.to; i++) {
                    BlockPos q = p.pos(i);
                    if (p.state(i).getMaterial() == Material.AIR || !w.isBlockLoaded(q)) { continue; }
                    Material have = w.getBlockState(q).getMaterial();
                    if (have == Material.AIR || have == Material.FIRE || have == Material.LAVA) { l.done = false; l.twice = any = true; break; }
                }
            }
            if (any) { Orders.state(crew, p, Plan.State.PAUSED); Orders.state(crew, p, Plan.State.BUILD); noppes.npcs.LogWriter.info("RWSLAVE mends the mine"); }
        }
    }

    void tick() {
        World w = crew.world();
        BlockPos home = crew.home();
        if (w == null || home == null || crew.chests.isEmpty() && wish == null) { return; }
        if (wish != null) {
            BlockPos p = wish;
            wish = null;
            if (corner != null) { shut(); }
            place(w, p.getX(), p.getZ(), Floor.ground(w, p.getX(), p.getZ()), turnsTo(p, home));
            return;
        }
        if (corner != null) { if (built && w.getTotalWorldTime() % 6000 == 0) { mend(w); } if (built && spent()) { LogWriter.info("RWSLAVE the mine at " + corner + " is worked out"); shut(); } return; }
        // In a village its steward says where the ground may be opened.
        if (crew.estate != null) { return; }
        if (tries == null) {
            if (crew.time() - again < 1200 && crew.time() >= again) { return; }
            boolean asked = false;
            for (Worker m : crew.workers) { asked |= m.role.order == RoleSlave.Order.MINE; }
            if (crew.free && !asked) { return; }
            tries = new ArrayList<BlockPos>();
            for (int r = 16; r <= 64; r += 4) { for (int a = 0; a < r; a++) { double k = Math.PI * 2 * a / r; tries.add(new BlockPos(home.getX() + Math.cos(k) * r, 0, home.getZ() + Math.sin(k) * r)); } }
            tried = 0; low = Double.MAX_VALUE; best = null;
        }
        for (int i = 0; i < 6 && tried < tries.size(); i++) { rate(w, tries.get(tried++), home); }
        if (tried < tries.size() && !(best != null && low < 8)) { return; }
        tries = null;
        again = crew.time();
        if (best != null) { place(w, best.getX(), best.getZ(), bestFeet, bestTurns); }
        else { LogWriter.info("RWSLAVE no place for a mine near " + home); Slaves.tell(crew.owner, Slaves.t("Za rudnik ni primernega kraja. S piščalko (počep + klik na tla) ga pokaži.", "No place for a mine nearby. Show one with the whistle (sneak and click the ground).")); }
    }

    private static int turnsTo(BlockPos p, BlockPos home) {
        // Local north, where the door is, should point home.
        int dx = home.getX() - p.getX(), dz = home.getZ() - p.getZ();
        return Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? 1 : 3) : dz < 0 ? 0 : 2;
    }

    private void rate(World w, BlockPos p, BlockPos home) {
        int turns = turnsTo(p, home);
        int[] h = new int[20];
        int n = 0;
        for (int x = -3; x <= 13; x += 4) { for (int z = -3; z <= 7; z += 3) {
            BlockPos q = middle(p, turns, x, z);
            if (!w.isBlockLoaded(q)) { return; }
            int y = Floor.ground(w, q.getX(), q.getZ());
            IBlockState s = w.getBlockState(new BlockPos(q.getX(), y - 1, q.getZ()));
            if (s.getMaterial().isLiquid() || !natural(s) || crew.covers(q.getX(), q.getZ(), 5)) { return; }
            h[n++] = y;
        } }
        for (BlockPos o : old) { if (Math.abs(o.getX() - p.getX()) + Math.abs(o.getZ() - p.getZ()) < 90) { return; } }
        for (BlockPos c : crew.chests) { if (c.distanceSq(p.getX(), c.getY(), p.getZ()) < 13 * 13) { return; } }
        Arrays.sort(h, 0, n);
        double d = (h[n - 1] - h[0]) * 4 + Math.sqrt(p.distanceSq(home.getX(), 0, home.getZ())) * 0.25;
        if (h[n / 2] < FIRST + 12 || h[n - 1] - h[0] > 7) { return; }
        if (d < low) { low = d; best = p; bestTurns = turns; bestFeet = h[n / 2]; }
    }
    /** Whether the hut with everything round it finds free, fairly flat land with its middle at x z, and touches nobody's house. */
    boolean fits(World w, int x, int z) {
        int turns = turnsTo(new BlockPos(x, 0, z), crew.home() == null ? new BlockPos(x, 0, z - 1) : crew.home()), low = 999, high = 0;
        for (int a = -4; a <= 14; a++) { for (int b = -6; b <= 8; b++) {
            BlockPos q = middle(new BlockPos(x, 0, z), turns, a, b);
            if (!w.isBlockLoaded(q)) { return false; }
            int y = Floor.ground(w, q.getX(), q.getZ());
            IBlockState s = w.getBlockState(new BlockPos(q.getX(), y - 1, q.getZ()));
            // A roof is as good as a wall: what lies highest here has to be the ground itself, or a tree.
            BlockPos t = new BlockPos(q.getX(), Math.max(y, w.getHeight(q.getX(), q.getZ()) - 1), q.getZ());
            while (t.getY() > y && (w.isAirBlock(t) || w.getBlockState(t).getMaterial() == Material.LEAVES || w.getBlockState(t).getMaterial() == Material.SNOW)) { t = t.down(); }
            if (t.getY() > y && !w.getBlockState(t).getBlock().isWood(w, t) || s.getMaterial().isLiquid() || !natural(s) || crew.covers(q.getX(), q.getZ(), 2)) { return false; }
            low = Math.min(low, y); high = Math.max(high, y);
        } }
        return high - low <= 5 && low >= FIRST + 12;
    }

    /** The hut's middle at p. */
    private static BlockPos middle(BlockPos p, int turns, int x, int z) { return p.add(new BlockPos(x - 5, 0, z - 2).rotate(Rotation.values()[turns & 3])); }

    // Anvil 1.12 has no negative sections. Leave space below the lowest gallery for its floor.
    static int levelsToBedrock(int feet) { return Math.floorDiv(feet - 7 - FIRST, STEP) + 1; }

    private void place(World w, int x, int z, int feet, int turns) {
        boolean north = crew.estate != null && crew.estate.phrases.equals("vikings");
        int n = north ? levelsToBedrock(feet) : Math.min(9, (feet - 11 - FIRST) / STEP + 1);
        if (n < 1) { Slaves.tell(crew.owner, Slaves.t("Tu je do dna premalo zemlje za rudnik.", "There is too little ground here for a mine.")); again = crew.time(); return; }
        this.turns = turns;
        BlockPos m = middle(new BlockPos(x, feet, z), turns, 0, 0);
        corner = m;
        built = false;
        levels.clear();
        tasks.clear();
        for (int i = 0; i < n; i++) { Level l = new Level(); l.depth = FIRST + STEP * i; levels.add(l); }
        lay();
        Canvas c = new Canvas();
        Houses.mine(new Frame(c, w, corner, turns), n, crew.estate != null && crew.estate.phrases.equals("vikings"));
        Plan p = c.plan(Slaves.t("Rudnik", "Mine"), w);
        p.service = true;
        p.state = Plan.State.BUILD;
        Crews.add(crew, p);
        plan = p.id;
        LogWriter.info("RWSLAVE mine of " + crew.name + " at " + corner + " turned " + turns + " levels " + n);
        crew.dirty = true;
    }

    /** Reuse the old shaft and each gallery's progress. Only new sections below the last
     * landing are opened, so a saved mine never has its surface or old tunnels rebuilt. */
    void deepen(World w) {
        if (corner == null || !built || levels.isEmpty() || !w.isAreaLoaded(corner, 14)) { return; }
        int n = levelsToBedrock(corner.getY());
        if (levels.size() >= n) { return; }
        int former = levels.get(levels.size()-1).depth;
        Canvas c = new Canvas();
        Houses.mine(new Frame(c,w,corner,turns),n,true);
        Plan extension = c.plan("Deep galleries",w);
        int depth = 0;
        for (Plan.Lot lot : extension.lots) {
            if ("shaft".equals(lot.kind)) { depth += STEP; }
            lot.done = depth <= former;
        }
        extension.service = true;
        extension.state = Plan.State.BUILD;
        extension.recount();
        Crews.add(crew,extension);
        for (int i=levels.size();i<n;i++) {
            Level level = new Level();
            level.depth = FIRST+STEP*i;
            levels.add(level);
        }
        lay();
        built = false;
        plan = extension.id;
        crew.dirty = true;
    }

    /** Where the galleries begin and lead. */
    private void lay() {
        Rotation r = Rotation.values()[turns & 3];
        for (Level l : levels) {
            boolean a = l.depth % 12 == 0;
            l.base = local(corner, turns, a ? 0 : 4, -l.depth, a ? 0 : 4);
            l.u = new BlockPos(a ? -1 : 1, 0, 0).rotate(r);
            l.v = new BlockPos(0, 0, 1).rotate(r);
        }
    }

    private void shut() {
        if (corner != null) { old.add(corner); }
        for (Plan p : new ArrayList<Plan>(crew.plans)) { if (p.id == plan && p.state != Plan.State.DONE) { Crews.remove(crew, p); } }
        for (Worker m : crew.workers) { m.task = null; }
        corner = null; plan = -1; built = false;
        levels.clear();
        tasks.clear();
        crew.dirty = true;
    }

    // ---- who digs where

    /** How many lots of the shaft are done. */
    private int shaft() {
        if (built) { return 99; }
        for (Plan p : crew.plans) { if (p.id == plan) { int n = 0; for (Plan.Lot l : p.lots) { if (l.kind.equals("shaft")) { if (!l.done) { return n; } n++; } } return n; } }
        return 99;
    }
    private boolean open(Level l, int shaft) { return !l.dead && shaft * STEP >= l.depth; }

    private boolean spent() { return choices(null).isEmpty() && tasks.isEmpty(); }

    private List<Task> choices(Worker m) {
        List<Task> all = new ArrayList<Task>();
        int s = shaft();
        for (Level l : levels) {
            if (!open(l, s)) { continue; }
            if (l.main < MAIN && !taken(l, 0)) { Task t = new Task(); t.level = l; t.at = l.main + 1; t.end = Math.min(MAIN, l.main + 8); all.add(t); }
            for (int d = 8; d + 1 < l.main; d += 4) { for (int side = -1; side <= 1; side += 2) {
                Integer got = l.drifts.get(d * side);
                if (got != null && got >= DRIFT || taken(l, d * side)) { continue; }
                Task t = new Task();
                t.level = l; t.drift = d * side; t.at = got == null ? 1 : got + 1; t.end = DRIFT;
                all.add(t);
            } }
        }
        return all;
    }
    private boolean taken(Level l, int drift) {
        for (int i = tasks.size() - 1; i >= 0; i--) { Task t = tasks.get(i); if (t.by == null || t.by.task != t || !t.by.alive()) { tasks.remove(i); } else if (t.level == l && t.drift == drift) { return true; } }
        return false;
    }

    boolean open() { return corner != null && !(choices(null).isEmpty() && tasks.isEmpty()); }
    int room() { return Math.min(16, choices(null).size() + tasks.size()); }

    Task take(Worker m) {
        Task best = null;
        double low = Double.MAX_VALUE;
        for (Task t : choices(m)) {
            BlockPos p = t.drift == 0 ? t.level.at(t.at, 0, 0) : t.level.at(Math.abs(t.drift), 0, 0);
            double d = Math.abs(p.getX() - m.npc.posX) + Math.abs(p.getZ() - m.npc.posZ) + Math.abs(p.getY() - m.npc.posY) * 2 - (t.drift == 0 ? 14 : 0);
            if (d < low) { low = d; best = t; }
        }
        if (best != null) { best.by = m; tasks.add(best); }
        return best;
    }

    // ---- digging

    private static BlockPos cell(Task t, int d, int l, int h) { return t.drift == 0 ? t.level.at(d, l, h) : t.level.at(Math.abs(t.drift), (t.drift > 0 ? 1 : -1) * (1 + d), h); }

    private static final Map<Block, Boolean> NATURAL = new IdentityHashMap<Block, Boolean>();
    /** Nothing that somebody has built. */
    static boolean natural(IBlockState s) {
        Block b = s.getBlock();
        Boolean k = NATURAL.get(b);
        if (k == null) {
            Material m = s.getMaterial();
            boolean yes = m == Material.GROUND || m == Material.GRASS || m == Material.SAND || m == Material.CLAY || m == Material.SNOW || m == Material.CRAFTED_SNOW || m == Material.ICE || m == Material.PACKED_ICE || Price.ore(s);
            if (m == Material.ROCK && !yes) {
                String n = String.valueOf(b.getRegistryName());
                yes = !(b == Blocks.STONEBRICK || b == Blocks.MOSSY_COBBLESTONE || b == Blocks.OBSIDIAN || b == Blocks.END_STONE || b instanceof net.minecraft.block.BlockSlab || b instanceof net.minecraft.block.BlockStairs || b instanceof net.minecraft.block.BlockWall || b.hasTileEntity(s) || n.contains("brick") || n.contains("polished") || n.contains("smooth") || n.contains("chisel") || n.contains("pillar") || n.contains("concrete") || n.contains("tile"));
            }
            NATURAL.put(b, k = yes);
        }
        return k;
    }

    private boolean stop(World w, BlockPos p) {
        if (!w.isBlockLoaded(p) || p.getY() < 6) { return true; }
        IBlockState s = w.getBlockState(p);
        return s.getMaterial() != Material.AIR && !s.getMaterial().isLiquid() && !Floor.gives(w, p, s) && (s.getBlockHardness(w, p) < 0 || !natural(s) || w.getTileEntity(p) != null);
    }

    /** What is wet or loose around a cell is stopped up before it is opened. True when something had to be done. */
    boolean seal(Worker m, BlockPos p) {
        World w = crew.world();
        boolean did = false;
        IBlockState in = w.getBlockState(p);
        for (EnumFacing f : EnumFacing.VALUES) {
            BlockPos q = p.offset(f);
            if (!w.isBlockLoaded(q)) { continue; }
            IBlockState s = w.getBlockState(q);
            if (s.getMaterial().isLiquid() || f == EnumFacing.UP && s.getBlock() instanceof BlockFalling) { m.look(q); w.setBlockState(q, Blocks.COBBLESTONE.getDefaultState(), 2); did = true; }
        }
        if (in.getMaterial().isLiquid()) { w.setBlockState(p, Blocks.COBBLESTONE.getDefaultState(), 2); did = true; }
        if (did) { m.show(new ItemStack(Blocks.COBBLESTONE)); m.swing(); m.sound(p, SoundType.STONE, true); m.cool(5); }
        return did;
    }

    private void veins(Task t, BlockPos p) {
        World w = crew.world();
        for (EnumFacing f : EnumFacing.VALUES) { BlockPos q = p.offset(f); if (t.vein.size() + t.taken < 24 && w.isBlockLoaded(q) && Price.ore(w.getBlockState(q)) && !t.vein.contains(q)) { t.vein.add(q); } }
    }

    /** A tick of digging. True when this piece is done with. */
    boolean work(Worker m, Task t) {
        World w = crew.world();
        Level l = t.level;
        BlockPos stand = cell(t, t.at - 1, 0, 0);
        boolean late = m.npc.ticksExisted - m.held > Worker.PATIENCE;
        if (late) { t.fails = 3; m.held = m.npc.ticksExisted; }
        if (!late && m.leg(stand, true, 2)) { return false; }
        Walker.Go g = late ? Walker.Go.FAILED : m.walker.near(stand, 0.5, true);
        if (g == Walker.Go.MOVING) { return false; }
        if (g == Walker.Go.FAILED) {
            if (++t.fails > 2) { crew.rescued++; noppes.npcs.LogWriter.info("RWSLAVE rescue mine " + m.text()); t.fails = 0; if (++t.saved > 2 || !m.walker.rescue(stand, 3)) { finish(t, true); return true; } m.deep = true; }
            m.cool(20);
            return false;
        }
        m.held = m.npc.ticksExisted;
        t.saved = 0;
        m.walker.stand();
        int wide = t.drift == 0 ? 1 : 0, high = t.drift == 0 ? 2 : 1;
        // Ores beside what was dug.
        while (!t.vein.isEmpty()) {
            BlockPos p = t.vein.get(t.vein.size() - 1);
            if (!w.isBlockLoaded(p) || !Price.ore(w.getBlockState(p)) || p.distanceSq(m.npc.posX, m.npc.posY + 1, m.npc.posZ) > 25) { t.vein.remove(p); continue; }
            if (seal(m, p)) { return false; }
            if (!m.dig(p)) { return false; }
            t.vein.remove(p);
            t.taken++;
            ores++;
            if (w.getBlockState(p).getMaterial() == Material.AIR) { veins(t, p); }
            // No holes in the floor.
            if (p.getY() == l.base.getY() - 1) { w.setBlockState(p, Blocks.COBBLESTONE.getDefaultState(), 2); }
            return false;
        }
        for (int h = high; h >= 0; h--) { for (int s = -wide; s <= wide; s++) {
            BlockPos p = cell(t, t.at, s, h);
            if (stop(w, p)) { IBlockState b = w.isBlockLoaded(p) ? w.getBlockState(p) : null; if (b != null && done(b)) { continue; } finish(t, true); return true; }
            IBlockState b = w.getBlockState(p);
            boolean open = Floor.gives(w, p, b) && !b.getMaterial().isLiquid();
            if (open && !wet(w, p)) { continue; }
            if (seal(m, p)) { return false; }
            if (open) { continue; }
            if (!m.dig(p)) { return false; }
            dug++;
            if (w.getBlockState(p).getMaterial() == Material.AIR) { veins(t, p); } else if (!(w.getBlockState(p).getBlock() instanceof BlockFalling)) { finish(t, true); return true; }
            return false;
        } }
        for (int s = -wide; s <= wide; s++) {
            BlockPos p = cell(t, t.at, s, -1);
            IBlockState b = w.getBlockState(p);
            if (Floor.kind(w, p, b) != Floor.BLOCK || b.getBlock() instanceof BlockFalling) {
                if (b.getMaterial() == Material.AIR || Floor.gives(w, p, b) || b.getBlock() instanceof BlockFalling) {
                    boolean deep = Floor.gives(w, p.down(), w.getBlockState(p.down()));
                    IBlockState put = (deep ? Blocks.PLANKS : Blocks.COBBLESTONE).getDefaultState();
                    m.look(p); m.show(new ItemStack(put.getBlock())); m.swing(); m.sound(p, deep ? SoundType.WOOD : SoundType.STONE, true);
                    w.setBlockState(p, put, 2);
                    m.cool(4);
                    return false;
                }
            }
        }
        fit(m, t);
        t.taken = 0;
        if (t.drift == 0) { l.main = Math.max(l.main, t.at); } else { l.drifts.put(t.drift, t.at); }
        crew.dirty = true;
        if (t.at++ >= t.end) { finish(t, false); return true; }
        return false;
    }
    private static boolean done(IBlockState b) { return b.getBlock() == Blocks.OAK_FENCE || b.getBlock() instanceof BlockLog || b.getBlock() instanceof BlockTorch || b.getBlock() == Blocks.RAIL; }
    private static boolean wet(World w, BlockPos p) { for (EnumFacing f : EnumFacing.VALUES) { if (w.isBlockLoaded(p.offset(f)) && w.getBlockState(p.offset(f)).getMaterial().isLiquid()) { return true; } } return false; }

    /** Timber, light and rails. */
    private void fit(Worker m, Task t) {
        World w = crew.world();
        int d = t.at;
        EnumFacing side = EnumFacing.getFacingFromVector(t.level.v.getX(), 0, t.level.v.getZ()), along = EnumFacing.getFacingFromVector(t.level.u.getX(), 0, t.level.u.getZ());
        if (t.drift != 0) {
            if (d % 8 == 3) { torch(w, cell(t, d, 0, 1), along, cell(t, d, 0, 0)); }
            return;
        }
        if (d % 4 == 2) {
            IBlockState beam = Blocks.LOG.getDefaultState().withProperty(BlockLog.LOG_AXIS, side.getAxis() == EnumFacing.Axis.X ? BlockLog.EnumAxis.X : BlockLog.EnumAxis.Z);
            for (int s = -1; s <= 1; s += 2) { for (int h = 0; h < 2; h++) { set(w, t.level.at(d, s, h), Blocks.OAK_FENCE.getDefaultState()); } }
            for (int s = -1; s <= 1; s++) { set(w, t.level.at(d, s, 2), beam); }
            m.show(new ItemStack(Blocks.LOG)); m.swing(); m.sound(t.level.at(d, 0, 1), SoundType.WOOD, true);
            m.cool(10);
        }
        if (d % 8 == 5) { torch(w, t.level.at(d, 1, 1), side.getOpposite(), t.level.at(d, 1, 0)); }
        if (d > 2) { set(w, t.level.at(d, 0, 0), Blocks.RAIL.getDefaultState().withProperty(net.minecraft.block.BlockRail.SHAPE, along.getAxis() == EnumFacing.Axis.X ? net.minecraft.block.BlockRailBase.EnumRailDirection.EAST_WEST : net.minecraft.block.BlockRailBase.EnumRailDirection.NORTH_SOUTH)); }
    }
    private static void set(World w, BlockPos p, IBlockState s) { if (Floor.gives(w, p, w.getBlockState(p))) { w.setBlockState(p, s, 2); } }
    private static void torch(World w, BlockPos p, EnumFacing f, BlockPos floor) {
        for (EnumFacing k : new EnumFacing[] {f, f.getOpposite()}) { if (w.isAirBlock(p) && w.getBlockState(p.offset(k.getOpposite())).isSideSolid(w, p.offset(k.getOpposite()), k)) { w.setBlockState(p, Blocks.TORCH.getDefaultState().withProperty(BlockTorch.FACING, k), 3); return; } }
        if (w.isAirBlock(floor) && w.getBlockState(floor.down()).isSideSolid(w, floor.down(), EnumFacing.UP)) { w.setBlockState(floor, Blocks.TORCH.getDefaultState(), 3); }
    }

    private void finish(Task t, boolean dead) {
        tasks.remove(t);
        if (!dead) { return; }
        if (t.drift == 0) { if (t.level.main < 9) { t.level.dead = t.level.drifts.isEmpty(); } t.level.main = MAIN + Math.max(0, 0); ends.put(t.level, t.at); } else { t.level.drifts.put(t.drift, DRIFT); }
        // A gallery that ends early has no drifts beyond its end.
        if (t.drift == 0) { for (int d = 8; d < MAIN; d += 4) { if (d + 1 >= t.at) { t.level.drifts.put(d, DRIFT); t.level.drifts.put(-d, DRIFT); } } }
        crew.dirty = true;
    }
    private final Map<Level, Integer> ends = new IdentityHashMap<Level, Integer>();

    String text() {
        if (corner == null) { return tries == null ? "none" : "looking for a place"; }
        StringBuilder b = new StringBuilder("at " + corner.getX() + " " + corner.getY() + " " + corner.getZ() + " shaft " + (built ? "done" : shaft() * STEP) + " dug " + dug + " ores " + ores + " free tasks " + choices(null).size() + " |");
        for (Level l : levels) { b.append(" -").append(l.depth).append(":").append(l.dead ? "dead" : "" + Math.min(l.main, ends.containsKey(l) ? ends.get(l) : MAIN)); }
        return b.toString();
    }

    NBTTagCompound write() {
        NBTTagCompound c = new NBTTagCompound();
        if (corner != null) {
            c.setLong("Corner", corner.toLong()); c.setInteger("Turns", turns); c.setInteger("Plan", plan); c.setBoolean("Built", built);
            NBTTagList ls = new NBTTagList();
            for (Level l : levels) {
                NBTTagCompound t = new NBTTagCompound();
                t.setInteger("Depth", l.depth); t.setInteger("Main", l.main); t.setBoolean("Dead", l.dead);
                int[] d = new int[l.drifts.size() * 2];
                int i = 0;
                for (Map.Entry<Integer, Integer> e : l.drifts.entrySet()) { d[i++] = e.getKey(); d[i++] = e.getValue(); }
                t.setIntArray("Drifts", d);
                ls.appendTag(t);
            }
            c.setTag("Levels", ls);
        }
        NBTTagList o = new NBTTagList();
        for (BlockPos p : old) { o.appendTag(new net.minecraft.nbt.NBTTagLong(p.toLong())); }
        c.setTag("Old", o);
        c.setBoolean("Told", told); c.setInteger("Dug", dug); c.setInteger("Ores", ores);
        return c;
    }
    void read(NBTTagCompound c) {
        told = c.getBoolean("Told"); dug = c.getInteger("Dug"); ores = c.getInteger("Ores");
        for (net.minecraft.nbt.NBTBase t : c.getTagList("Old", 4)) { old.add(BlockPos.fromLong(((net.minecraft.nbt.NBTTagLong) t).getLong())); }
        if (!c.hasKey("Corner")) { return; }
        corner = BlockPos.fromLong(c.getLong("Corner")); turns = c.getInteger("Turns"); plan = c.getInteger("Plan"); built = c.getBoolean("Built");
        for (net.minecraft.nbt.NBTBase x : c.getTagList("Levels", 10)) {
            NBTTagCompound t = (NBTTagCompound) x;
            Level l = new Level();
            l.depth = t.getInteger("Depth"); l.main = t.getInteger("Main"); l.dead = t.getBoolean("Dead");
            int[] d = t.getIntArray("Drifts");
            for (int i = 0; i + 1 < d.length; i += 2) { l.drifts.put(d[i], d[i + 1]); }
            levels.add(l);
        }
        lay();
    }
}
