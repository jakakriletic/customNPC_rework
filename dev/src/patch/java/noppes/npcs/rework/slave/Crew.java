package noppes.npcs.rework.slave;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.world.BlockEvent;

/** All slaves of one owner with their chests, their mine and their plans, and the foreman who gives out the work. */
public final class Crew {
    /** One of them, also while he is not loaded. */
    static final class Member { UUID id; String name = ""; int dim; double x, y, z; }

    final UUID owner;
    String name = "";
    int dim;
    boolean free, dirty;
    /** M28: whether new slaves live as people beside their work; the whistle says so for all of them. */
    boolean human = true;
    /** M47: herds, fields and beds of a village, null for the slaves of a player. */
    Estate estate;
    final Set<BlockPos> chests = new LinkedHashSet<BlockPos>();
    final Store store = new Store(this);
    final Woods woods = new Woods(this);
    final Mine mine = new Mine(this);
    final List<Plan> plans = new ArrayList<Plan>();
    final List<Site> sites = new ArrayList<Site>();
    final Set<Worker> workers = new LinkedHashSet<Worker>();
    final Map<UUID, Member> members = new LinkedHashMap<UUID, Member>();
    /** Scaffolds put up only to get somewhere, with the time they were last used. */
    final Map<Long, Long> trails = new HashMap<Long, Long>();
    /** What the foreman wants to say to the owner, by its kind. */
    String trouble = "";
    /** For the log: blocks placed, trees' logs, slaves set down by hand, forbidden places. */
    int placed, logs, rescued, forbidden;
    private long planned = -100;
    private FakePlayer ghost;

    Crew(UUID owner) { this.owner = owner; }

    WorldServer world() { return DimensionManager.getWorld(dim); }
    long time() { World w = world(); return w == null ? 0 : w.getTotalWorldTime(); }
    /** M27: a wood further off where they are sent to fell, or null for whatever grows round their chests. */
    BlockPos grove;
    boolean treeless() { return woods.none && woods.count() == 0; }
    BlockPos home() {
        if (!chests.isEmpty()) { return chests.iterator().next(); }
        for (Worker m : workers) { return Walker.cell(m.npc); }
        return null;
    }
    boolean covers(int x, int z, int r) { for (Plan p : plans) { if (p.dim == dim && p.state != Plan.State.DONE && p.covers(x, z, r)) { return true; } } return false; }

    // ---- who belongs to it

    void chest(World w, BlockPos p) {
        int d = w.provider.getDimension();
        if (d != dim && !chests.isEmpty()) { return; }
        if (d != dim) { dim = d; dirty = true; }
        if (chests.add(p.toImmutable())) { dirty = true; store.changed(); }
    }
    void gone(BlockPos p) { if (chests.remove(p)) { dirty = true; store.changed(); } }

    void join(Worker m) {
        for (Iterator<Worker> i = workers.iterator(); i.hasNext(); ) { Worker o = i.next(); if (o.npc == m.npc || o.npc.getUniqueID().equals(m.npc.getUniqueID())) { o.drop(); i.remove(); } }
        workers.add(m);
        if (chests.isEmpty() && workers.size() == 1) { dim = m.npc.dimension; }
        note(m.npc);
        dirty = true;
    }
    void note(noppes.npcs.entity.EntityNPCInterface n) {
        Member v = members.get(n.getUniqueID());
        if (v == null) { members.put(n.getUniqueID(), v = new Member()); v.id = n.getUniqueID(); dirty = true; }
        v.name = n.getName(); v.dim = n.dimension; v.x = n.posX; v.y = n.posY; v.z = n.posZ;
    }
    void left(UUID id) { if (members.remove(id) != null) { dirty = true; } }

    /** Asks the claims of other mods, in the owner's name. */
    boolean may(BlockPos p, IBlockState s) {
        // A village is master of its own land.
        if (estate != null && estate.holds(p)) { return true; }
        FakePlayer g = ghost();
        if (g == null) { return true; }
        boolean no = MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(world(), p, s, g));
        if (no) { forbidden++; }
        return !no;
    }
    private FakePlayer ghost() {
        WorldServer w = world();
        if (w == null) { return null; }
        if (ghost == null || ghost.world != w) { ghost = new FakePlayer(w, new com.mojang.authlib.GameProfile(owner, name.isEmpty() ? "[Slaves]" : name)); }
        return ghost;
    }

    // ---- scaffolds to get somewhere

    boolean trail(World w, BlockPos p) {
        if (!Floor.gives(w, p, w.getBlockState(p)) || w.getBlockState(p).getMaterial().isLiquid()) { return w.getBlockState(p).getBlock() instanceof BlockScaffold; }
        w.setBlockState(p, Slaves.scaffold.getDefaultState(), 2);
        trails.put(p.toLong(), w.getTotalWorldTime());
        return true;
    }
    boolean scaffold(BlockPos p) {
        if (trails.containsKey(p.toLong())) { return true; }
        for (Site s : sites) { if (s.holds(p)) { return true; } }
        return false;
    }
    private void sweep(World w) {
        long t = w.getTotalWorldTime();
        for (Worker m : workers) { for (BlockPos p : m.walker.cells()) { for (int y = -1; y <= 1; y++) { Long k = p.up(y).toLong(); if (trails.containsKey(k)) { trails.put(k, t); } } } BlockPos c = Walker.cell(m.npc); for (int y = -3; y <= 1; y++) { Long k = c.up(y).toLong(); if (trails.containsKey(k)) { trails.put(k, t); } } }
        List<BlockPos> old = new ArrayList<BlockPos>();
        for (Map.Entry<Long, Long> e : trails.entrySet()) { if (t - e.getValue() > 400 || t < e.getValue()) { old.add(BlockPos.fromLong(e.getKey())); } }
        for (BlockPos p : old) {
            if (!w.isBlockLoaded(p)) { continue; }
            trails.remove(p.toLong());
            if (w.getBlockState(p).getBlock() instanceof BlockScaffold) { w.playEvent(2001, p, net.minecraft.block.Block.getStateId(w.getBlockState(p))); w.setBlockState(p, Blocks.AIR.getDefaultState(), 2); }
        }
    }

    // ---- the foreman

    /** With free materials nobody needs a mine, unless somebody is told to dig there and there is nothing to build. */
    private boolean forFree() {
        for (Plan p : plans) { if (!p.service && p.state == Plan.State.BUILD && p.dim == dim) { return true; } }
        for (Worker m : workers) { if (m.role.order == RoleSlave.Order.MINE) { return false; } }
        return true;
    }
    List<Plan> building() { List<Plan> l = new ArrayList<Plan>(); for (Plan p : plans) { if (p.state == Plan.State.BUILD && p.dim == dim && !(p.service && free && forFree())) { if (p.service) { l.add(0, p); } else { l.add(p); } } } return l; }

    /** Points still to be had for everything that is to be built, less what is there. */
    int[] missing() {
        int[] need = new int[4], have = store.stock().clone();
        for (Worker m : workers) { m.worth(have); }
        for (Plan p : building()) { int[] b = p.bill(); for (int i = 0; i < 4; i++) { need[i] += b[i]; } }
        // Too much earth makes up for too little stone, and the other way about.
        int over = have[Price.EARTH] - need[Price.EARTH], rock = have[Price.STONE] - need[Price.STONE];
        for (int i = 0; i < 4; i++) { need[i] = Math.max(0, need[i] - have[i]); }
        if (over > 0) { need[Price.STONE] = Math.max(0, need[Price.STONE] - over); }
        if (rock > 0) { need[Price.EARTH] = Math.max(0, need[Price.EARTH] - rock); }
        return need;
    }

    void tick() {
        WorldServer w = world();
        if (w == null) { return; }
        for (Iterator<Worker> i = workers.iterator(); i.hasNext(); ) { Worker m = i.next(); if (m.npc.isDead || m.npc.world != w && m.npc.dimension != dim || !w.isBlockLoaded(new BlockPos(m.npc))) { m.drop(); i.remove(); m.role.worker = null; } }
        if (workers.isEmpty()) { return; }
        long t = w.getTotalWorldTime();
        if (t % 40 == 0) { sweep(w); for (Worker m : workers) { note(m.npc); } }
        woods.tick();
        mine.tick();
        for (Iterator<Site> i = sites.iterator(); i.hasNext(); ) {
            Site s = i.next();
            if (s.plan.state != Plan.State.BUILD || !plans.contains(s.plan) || s.plan.service && free && forFree()) { s.lot.done = false; i.remove(); leave(s); continue; }
            if (!s.loaded()) { continue; }
            if (!s.tick()) { i.remove(); leave(s); done(s); }
        }
        if (t % 10 == 3 && estate != null) { estate.gates(w); }
        if (t % 40 == 7) { evening(w); }
        if (Math.abs(t - planned) >= 40) { planned = t; assign(); }
    }

    /** A plan is gone, perhaps in the middle of the work: its scaffolds go with it, for nobody else would take them down. */
    void strike(Plan p) {
        if (p.state == Plan.State.DRAFT || p.state == Plan.State.DONE) { return; }
        for (Iterator<Site> i = sites.iterator(); i.hasNext(); ) { Site s = i.next(); if (s.plan == p) { i.remove(); leave(s); } }
        World w = world();
        if (w == null || p.dim != dim) { return; }
        for (Plan.Lot l : p.lots) { for (int x = l.x0 - 1; x <= l.x1 + 1; x++) { for (int z = l.z0 - 1; z <= l.z1 + 1; z++) {
            if (!w.isBlockLoaded(new BlockPos(x, l.feet, z))) { continue; }
            for (int y = Math.min(255, l.y1 + 6); y >= l.feet - 24 && y > 0; y--) {
                BlockPos q = new BlockPos(x, y, z);
                if (w.getBlockState(q).getBlock() instanceof BlockScaffold && !scaffold(q)) { w.setBlockState(q, Blocks.AIR.getDefaultState(), 2); }
            }
        } } }
    }

    private void leave(Site s) { for (Worker m : workers) { if (m.site == s) { m.op = null; m.site = null; m.walker.halt(); } } }

    private void done(Site s) {
        s.lot.done = true;
        s.lot.left = s.left;
        s.plan.recount();
        s.plan.dirty = dirty = true;
        if (estate != null && !s.plan.service) { estate.news.add(new Object[] {s.lot.kind, s.lot.middle(), s.lot.name}); while (estate.news.size() > 4) { estate.news.poll(); } }
        noppes.npcs.LogWriter.info("RWSLAVE done " + s.text() + " at " + s.lot.middle());
        if (s.plan.doneLots() < s.plan.lots.size()) { return; }
        // What could not be done while the neighbours were at work gets one more turn at the end.
        boolean more = false;
        int left = 0;
        for (Plan.Lot l : s.plan.lots) { if (l.left > 0 && !l.twice) { l.twice = true; l.done = false; more = true; } left += l.left; }
        if (more) { s.plan.recount(); return; }
        for (Plan.Lot l : s.plan.lots) { l.twice = false; }
        Site.dam(world(), s.plan, 0, s.plan.what.length);
        s.plan.state = Plan.State.DONE;
        if (s.plan.service) { mine.built(); if (mine.told()) { Slaves.tell(owner, Slaves.t("Rudnik je urejen.", "The mine is ready.")); } }
        else { Slaves.tell(owner, Slaves.t("Končano: ", "Finished: ") + s.plan.name + (left == 0 ? "!" : Slaves.t(". Kock, ki jih niso mogli postaviti: ", ". Blocks they could not place: ") + left)); }
        Net.changed(this);
    }

    /** Opens the next lots when there are hands for them. */
    private void open(int builders) {
        int most = Math.max(1, (builders + 3) / 4);
        for (Plan p : building()) {
            boolean shaft = false;
            for (Plan.Lot l : p.lots) {
                // In a village the shaft that goes ever deeper keeps no house waiting.
                int busy = sites.size();
                if (estate != null && !p.service) { for (Site s : sites) { if (s.plan.service) { busy--; } } }
                if (busy >= most + (p.service ? 1 : 0)) { if (estate != null && p.service) { break; } return; }
                if (l.done) { continue; }
                boolean active = false;
                for (Site s : sites) { active |= s.lot == l; }
                boolean deep = l.kind.equals("shaft");
                if (active) { shaft |= deep; continue; }
                if (deep && shaft) { continue; }
                shaft |= deep;
                Site s = null;
                World w = world();
                if (w.isAreaLoaded(new BlockPos(l.x0 - 2, l.feet, l.z0 - 2), new BlockPos(l.x1 + 2, l.feet, l.z1 + 2))) { s = new Site(this, p, l); sites.add(s); }
            }
        }
    }

    /** The site for a man without one: where hands are most wanted, near rather than far. */
    Site site(Worker m) {
        Site best = null;
        double low = Double.MAX_VALUE;
        for (Site s : sites) {
            if (s.open() == 0 || !s.ready || !s.loaded()) { continue; }
            int room = room(s);
            s.workers = 0;
            for (Worker o : workers) { if (o != m && o.site == s) { s.workers++; } }
            BlockPos c = s.lot.middle();
            double d = Math.sqrt(Math.pow(c.getX() - m.npc.posX, 2) + Math.pow(c.getZ() - m.npc.posZ, 2)) * 0.5 + Math.abs(s.lot.feet - m.npc.posY) * (s.lot.kind.equals("shaft") || m.npc.posY < s.lot.feet - 8 ? 2 : 0.5) + 30.0 * s.workers / room + (s.workers >= room ? 200 : 0);
            if (estate != null && s.plan.service && s.workers >= 1 && mine.open()) { d += 200; }
            if (d < low) { low = d; best = s; }
        }
        return best;
    }
    private static int room(Site s) { return Math.max(1, Math.min(s.phase == Site.Phase.STRIKE ? 3 : s.lot.kind.equals("shaft") ? 4 : 8, s.open() / 6 + 1)); }

    private void assign() {
        List<Worker> hands = new ArrayList<Worker>();
        int[] fixed = new int[4];
        for (Worker m : workers) {
            switch (m.role.order) {
                case AUTO: hands.add(m); break;
                case BUILD: m.give(Worker.Job.BUILD); fixed[1]++; break;
                // As long as the shaft of a village is not open, its miners help to dig and build it.
                case MINE: if (estate != null && !mine.open()) { hands.add(m); break; } m.give(Worker.Job.MINE); fixed[2]++; break;
                // Where nothing grows a woodcutter does whatever there is to do.
                case WOOD: if (treeless()) { hands.add(m); break; } m.give(Worker.Job.WOOD); fixed[3]++; break;
                case REST: m.give(Worker.Job.REST); break;
                case HERD: m.give(Worker.Job.HERD); break;
                case FARM: m.give(Worker.Job.FARM); break;
                default:
            }
        }
        for (Site s : sites) { s.workers = 0; }
        for (Worker m : workers) { if (m.site != null) { m.site.workers++; } }
        int n = hands.size();
        boolean plans = !building().isEmpty(), service = false, payable = free;
        for (Plan p : building()) { service |= p.service; }
        open(Math.max(n / 2, 1) + fixed[1]);
        int room = 0, serve = 0;
        boolean broke = false;
        for (Site s : sites) {
            if (!s.loaded()) { continue; }
            s.ready = s.payable();
            if (s.plan.service) { serve += room(s); continue; }
            if (!s.ready) { if (s.open() > 0) { broke = true; } continue; }
            room += room(s);
        }
        int[] miss = missing(), have = store.stock();
        boolean want = !chests.isEmpty() && !free;
        // The reserve: gathered when there is nothing better to do.
        double wood = 0, stone = 0;
        if (want) {
            wood = miss[Price.WOOD] / 7.0;
            stone = (miss[Price.STONE] + miss[Price.EARTH]) / 4.0 * 1.2;
            if (plans && wood == 0 && have[Price.WOOD] < 512) { wood = 40; }
            if (plans && stone == 0 && have[Price.STONE] < 512) { stone = 60; }
            if (!plans || room + serve == 0) {
                if (have[Price.WOOD] < 2048) { wood = Math.max(wood, (2048 - have[Price.WOOD]) / 7.0); }
                if (have[Price.STONE] < 4096) { stone = Math.max(stone, (4096 - have[Price.STONE]) / 4.0); }
            }
            if (store.freeSlots() < 2 && !broke) { stone = Math.min(stone, 1); }
        }
        if (woods.count() == 0) { if (treeless()) { stone += wood * 2; } wood = 0; }
        boolean pit = mine.open();
        if (!pit) { stone = 0; }
        int build = Math.min(n, serve > 0 ? Math.min(serve, Math.max(1, room > 0 || wood > 0 ? n / 2 : n)) : 0);
        int rest = n - build;
        if (room > 0) {
            boolean lack = wood + stone > 0.5 && want;
            int most = lack ? Math.max(1, rest - Math.max(1, (int) Math.round(rest * (broke ? 0.7 : miss[0] + miss[1] + miss[2] + miss[3] > 0 ? 0.4 : 0.15)))) : rest;
            if (rest == 1) { most = broke ? 0 : 1; }
            int more = Math.max(0, Math.min(Math.min(most, room), rest));
            build += more;
            rest -= more;
        }
        int wo = 0, st = 0;
        if (rest > 0 && wood + stone > 0) {
            wo = (int) Math.round(rest * wood / (wood + stone));
            if (wood > 0 && wo == 0 && rest > 1) { wo = 1; }
            if (stone > 0 && wo == rest && rest > 1) { wo--; }
            wo = Math.min(wo, woods.count() * 2);
            st = stone > 0 ? Math.min(rest - wo, mine.room()) : 0;
        }
        rest -= wo + st;
        // More hands for the sites instead of standing about.
        if (rest > 0 && room > 0 && !broke) { build += rest; rest = 0; }
        int[] quota = {rest, build, st, wo};
        List<Worker> over = new ArrayList<Worker>();
        for (Worker m : hands) { int j = m.job == null ? 0 : m.job.ordinal(); if (m.job != null && j < 4 && quota[j] > 0) { quota[j]--; } else { over.add(m); } }
        for (int j : new int[] {1, 2, 3, 0}) {
            while (quota[j] > 0 && !over.isEmpty()) {
                Worker best = over.get(0);
                BlockPos to = j == 1 && !sites.isEmpty() ? sites.get(0).lot.middle() : j == 2 && mine.door() != null ? mine.door() : null;
                if (to != null) { for (Worker m : over) { if (m.npc.getDistanceSq(to) < best.npc.getDistanceSq(to)) { best = m; } } }
                over.remove(best);
                best.give(Worker.Job.values()[j]);
                quota[j]--;
            }
        }
        for (Worker m : over) { m.give(Worker.Job.REST); }
        trouble = plans && chests.isEmpty() && !free ? Slaves.t("Ni skrinje za sužnje.", "There is no slave chest.") : broke && wood + stone <= 0 ? Slaves.t("Zmanjkalo je materiala.", "Out of material.") : "";
    }

    // ---- the evening of the human ones

    private BlockPos camp, fire;
    private long campAt = -99999;
    /** The place of their fire: open flat ground near the chests, where nobody builds. Null while there is none. */
    BlockPos camp() {
        World w = world();
        BlockPos h = home();
        if (w == null || h == null) { return null; }
        if (fire != null) { return fire; }
        if (time() - campAt < 600 && time() >= campAt) { return camp; }
        campAt = time();
        camp = null;
        double low = 1e9;
        // A town may lie all around: then its edge, or further out.
        for (int far = 14; far <= 42 && camp == null; far += 14) { for (int x = -far; x <= far; x++) { for (int z = -far; z <= far; z++) {
            if (x * x + z * z < 12 || far > 14 && (Math.max(Math.abs(x), Math.abs(z)) <= far - 14 || (x + z & 1) != 0)) { continue; }
            BlockPos p = new BlockPos(h.getX() + x, 0, h.getZ() + z);
            if (!w.isBlockLoaded(p) || taken(p.getX(), p.getZ(), 2)) { continue; }
            int y = Floor.ground(w, p.getX(), p.getZ()), bad = 0;
            p = new BlockPos(p.getX(), y, p.getZ());
            if (Math.abs(y - h.getY()) > 5 + far / 8 || !Floor.gives(w, p, w.getBlockState(p)) || w.getBlockState(p).getMaterial().isLiquid() || !w.getBlockState(p.down()).isFullCube() || w.getBlockState(p.down()).getMaterial() == net.minecraft.block.material.Material.LEAVES) { continue; }
            for (int i = 0; i < 8; i++) { int a = p.getX() + (int) Math.round(Math.cos(i * Math.PI / 4) * 2.6), b = p.getZ() + (int) Math.round(Math.sin(i * Math.PI / 4) * 2.6); bad += Math.abs(Floor.ground(w, a, b) - y) > 0 ? 1 : 0; }
            double k = Math.sqrt(x * x + z * z) + bad * 4;
            if (bad < 5 && k < low) { low = k; camp = p; }
        } } }
        return camp;
    }
    private boolean taken(int x, int z, int r) { for (Plan p : plans) { if (p.dim == dim && p.state != Plan.State.DRAFT && p.covers(x, z, r)) { return true; } } return false; }
    void light(World w) {
        if (fire != null || camp == null) { return; }
        fire = camp;
        w.setBlockState(fire, Slaves.campfire.getDefaultState(), 3);
        w.playSound(null, fire, net.minecraft.init.SoundEvents.ITEM_FLINTANDSTEEL_USE, net.minecraft.util.SoundCategory.BLOCKS, 0.8F, 0.9F);
        dirty = true;
    }
    boolean fire(BlockPos p) { return p.equals(fire); }
    /** Out in the morning, or when nobody is left who sits at it. */
    private void evening(World w) {
        if (fire == null || !w.isBlockLoaded(fire)) { return; }
        long t = Math.floorMod(w.getWorldTime(), 24000L);
        if (t > 11000 && t < 23600 && w.getBlockState(fire).getBlock() == Slaves.campfire) { return; }
        if (w.getBlockState(fire).getBlock() == Slaves.campfire) { w.playEvent(2001, fire, net.minecraft.block.Block.getStateId(w.getBlockState(fire))); w.setBlockToAir(fire); }
        fire = null;
        campAt = -99999;
        dirty = true;
    }
    /** 0 = no music tonight, 1 = he is the one who plays, 2 = somebody else does. The merriest of those at the fire plays, when there are three. */
    int song(Life l) {
        Life best = null;
        int n = 0;
        for (Worker m : workers) { Life o = m.life(); if (o == null || !o.byFire()) { continue; } n++; if (best == null || o.cheer > best.cheer) { best = o; } }
        return n < 3 || time() / 1200 % 3 == 2 ? 0 : best == l ? 1 : 2;
    }
    /** A bed in what they have built, the one he had or the nearest nobody has; null when there is none. */
    BlockPos bed(Life l, BlockPos had) {
        World w = world();
        BlockPos h = home(), best = null;
        java.util.Set<BlockPos> taken = new java.util.HashSet<BlockPos>();
        for (Worker m : workers) { if (m.life() != null && m.life() != l && m.life().ownBed() != null) { taken.add(m.life().ownBed()); } }
        if (had != null && !taken.contains(had) && w.isBlockLoaded(had) && w.getBlockState(had).getBlock() instanceof net.minecraft.block.BlockBed) { return had; }
        if (estate != null) { for (BlockPos q : estate.beds) { if (!taken.contains(q) && w.isBlockLoaded(q) && w.getBlockState(q).getBlock() instanceof net.minecraft.block.BlockBed && (best == null || q.distanceSq(h) < best.distanceSq(h))) { best = q; } } }
        for (Plan p : plans) {
            if (p.dim != dim) { continue; }
            for (Plan.Lot k : p.lots) {
                if (!k.done) { continue; }
                for (int i = k.from; i < k.to; i++) {
                    IBlockState s = p.state(i);
                    if (!(s.getBlock() instanceof net.minecraft.block.BlockBed) || s.getValue(net.minecraft.block.BlockBed.PART) != net.minecraft.block.BlockBed.EnumPartType.FOOT) { continue; }
                    BlockPos q = p.pos(i);
                    if (taken.contains(q) || !w.isBlockLoaded(q) || !(w.getBlockState(q).getBlock() instanceof net.minecraft.block.BlockBed)) { continue; }
                    if (best == null || q.distanceSq(h) < best.distanceSq(h)) { best = q; }
                }
            }
        }
        return best;
    }

    // ---- chunks

    boolean busy() { return !workers.isEmpty() || !members.isEmpty(); }

    void chunks(Map<Integer, LinkedHashSet<Long>> want) {
        if (members.isEmpty()) { return; }
        boolean work = !building().isEmpty();
        if (!work) { for (Worker m : workers) { work |= m.job != null && m.job != Worker.Job.REST; } }
        if (!work) { return; }
        LinkedHashSet<Long> s = want.get(dim);
        if (s == null) { want.put(dim, s = new LinkedHashSet<Long>()); }
        if (!chests.isEmpty()) { area(s, chests.iterator().next(), 4); }
        for (BlockPos p : chests) { area(s, p, 0); }
        for (Member m : members.values()) { if (m.dim == dim) { area(s, new BlockPos(m.x, m.y, m.z), 1); } }
        for (Plan p : building()) {
            int k = 0;
            for (Plan.Lot l : p.lots) { if (l.done) { continue; } if (k++ > 5) { break; } for (int x = (l.x0 >> 4) - 1; x <= (l.x1 >> 4) + 1; x++) { for (int z = (l.z0 >> 4) - 1; z <= (l.z1 >> 4) + 1; z++) { s.add(ChunkPos.asLong(x, z)); } } }
        }
        if (mine.door() != null) { area(s, mine.door(), 2); }
        if (grove != null) { area(s, grove, 3); }
    }
    private static void area(Set<Long> s, BlockPos p, int r) { for (int x = -r; x <= r; x++) { for (int z = -r; z <= r; z++) { s.add(ChunkPos.asLong((p.getX() >> 4) + x, (p.getZ() >> 4) + z)); } } }

    // ---- the disk

    NBTTagCompound write() {
        NBTTagCompound c = new NBTTagCompound();
        c.setUniqueId("Owner", owner); c.setString("Name", name); c.setInteger("Dim", dim); c.setBoolean("Free", free); c.setBoolean("Human", human); if (fire != null) { c.setLong("Fire", fire.toLong()); }
        c.setIntArray("Purse", store.purse);
        NBTTagList l = new NBTTagList();
        for (BlockPos p : chests) { l.appendTag(new net.minecraft.nbt.NBTTagLong(p.toLong())); }
        c.setTag("Chests", l);
        l = new NBTTagList();
        for (Member m : members.values()) { NBTTagCompound t = new NBTTagCompound(); t.setUniqueId("Id", m.id); t.setString("Name", m.name); t.setInteger("Dim", m.dim); t.setDouble("X", m.x); t.setDouble("Y", m.y); t.setDouble("Z", m.z); l.appendTag(t); }
        c.setTag("Members", l);
        l = new NBTTagList();
        for (long p : trails.keySet()) { l.appendTag(new net.minecraft.nbt.NBTTagLong(p)); }
        c.setTag("Trails", l);
        int[] ids = new int[plans.size()];
        for (int i = 0; i < ids.length; i++) { ids[i] = plans.get(i).id; }
        c.setIntArray("Plans", ids);
        c.setTag("Mine", mine.write());
        if (grove != null) { c.setLong("Grove", grove.toLong()); }
        return c;
    }

    static Crew read(NBTTagCompound c) {
        Crew k = new Crew(c.getUniqueId("Owner"));
        k.name = c.getString("Name"); k.dim = c.getInteger("Dim"); k.free = c.getBoolean("Free");
        int[] p = c.getIntArray("Purse");
        System.arraycopy(p, 0, k.store.purse, 0, Math.min(4, p.length));
        for (net.minecraft.nbt.NBTBase t : c.getTagList("Chests", 4)) { k.chests.add(BlockPos.fromLong(((net.minecraft.nbt.NBTTagLong) t).getLong())); }
        for (net.minecraft.nbt.NBTBase x : c.getTagList("Members", 10)) { NBTTagCompound t = (NBTTagCompound) x; Member m = new Member(); m.id = t.getUniqueId("Id"); m.name = t.getString("Name"); m.dim = t.getInteger("Dim"); m.x = t.getDouble("X"); m.y = t.getDouble("Y"); m.z = t.getDouble("Z"); k.members.put(m.id, m); }
        for (net.minecraft.nbt.NBTBase t : c.getTagList("Trails", 4)) { k.trails.put(((net.minecraft.nbt.NBTTagLong) t).getLong(), 0L); }
        k.mine.read(c.getCompoundTag("Mine"));
        // Those of before go on as they were until somebody says otherwise.
        k.human = c.hasKey("Human") ? c.getBoolean("Human") : k.members.isEmpty();
        if (c.hasKey("Fire")) { k.fire = BlockPos.fromLong(c.getLong("Fire")); }
        if (c.hasKey("Grove")) { k.grove = BlockPos.fromLong(c.getLong("Grove")); }
        return k;
    }
}
