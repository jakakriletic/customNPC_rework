package noppes.npcs.rework.slave;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.google.gson.JsonObject;
import net.minecraft.block.BlockLog;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** M27: what somebody with a head of his own can do with the slaves of one owner. Server thread only. */
public final class Foreman {
    /** So many may work for one owner when he has not bought them himself. */
    public static final int MOST = 32;

    private final Crew c;

    private Foreman(Crew c) { this.c = c; }

    public static Foreman of(UUID owner, String name) { Crew c = Crews.of(owner); if (name != null && !name.isEmpty()) { c.name = name; } return new Foreman(c); }

    // ---- the land

    public static int ground(World w, int x, int z) { return Floor.ground(w, x, z); }
    /** A trunk stands on the ground there. */
    public static boolean trunk(World w, int x, int y, int z) { for (int i = 0; i < 2; i++) { if (w.getBlockState(new BlockPos(x, y + i, z)).getBlock() instanceof BlockLog) { return true; } } return false; }
    public static BlockPos stand(World w, BlockPos p, int r) { return Floor.near(w, p, r); }

    // ---- people

    public List<noppes.npcs.entity.EntityNPCInterface> porters(net.minecraft.entity.Entity leader) {
        List<noppes.npcs.entity.EntityNPCInterface> out = new ArrayList<>();
        for (Worker w : c.workers) {
            if (w.alive() && w.npc.world == leader.world && w.npc.getDistanceSq(leader) <= 144 * 144
                    && (w.porterFor == null || w.porterFor.equals(leader.getUniqueID()))) { out.add(w.npc); }
        }
        out.sort(java.util.Comparator.comparingDouble(n -> n.getDistanceSq(leader)));
        return out;
    }

    /** Short lease so an unloaded leader never strands a worker in a special order. */
    public boolean carry(net.minecraft.entity.Entity leader, net.minecraft.entity.Entity n, BlockPos to, boolean release) {
        Worker w = Worker.of(n);
        if (w == null || w.crew != c || !w.alive() || w.porterFor != null && !w.porterFor.equals(leader.getUniqueID())) { return false; }
        if (w.porterFor == null && !release) { w.drop(); w.walker.halt(); }
        w.porterFor = release ? null : leader.getUniqueID();
        w.freightUntil = n.world.getTotalWorldTime() + 60;
        w.freightGoal = to;
        return true;
    }

    public int count() { return c.members.size(); }
    public int awake() { return c.workers.size(); }
    Plan commission(World w, Canvas cells, String name) {
        if (cells.empty()) { return null; }
        Plan plan = cells.plan(name, w);
        plan.drawn = true;
        Orders.take(c, w, plan);
        build(plan);
        return plan;
    }

    /** Small lots use the normal builders, scaffolds and materials but never clear a site. */
    public Plan repair(World w, Map<BlockPos,IBlockState> blocks) {
        BlockPos at=blocks.keySet().iterator().next();
        Canvas cells=new Canvas().lot("Rebuilding","repair",Math.min(at.getY(),ground(w,at.getX(),at.getZ())));
        for (Map.Entry<BlockPos,IBlockState> e:blocks.entrySet()) { cells.put(e.getKey(),e.getValue()); }
        return commission(w,cells,"Village repairs");
    }

    /** Commission bins only on the finished floor. Outlying boxes remain as overflow. */
    public void warehouse(World w, List<BlockPos> bins, boolean fit) {
        List<BlockPos> ready = new ArrayList<>();
        for (BlockPos p : bins) {
            if (!w.isBlockLoaded(p)) { continue; }
            if (fit && w.isAirBlock(p) && w.getBlockState(p.down()).getBlock() == Blocks.PLANKS) {
                chest(w, p, EnumFacing.NORTH);
            }
            if (w.getTileEntity(p) instanceof TileSlaveChest && c.owner.equals(((TileSlaveChest)w.getTileEntity(p)).owner)) {
                ready.add(p);
            }
        }
        c.store.warehouse(ready, bins.get(0));
    }

    public boolean exchange(Foreman seller, java.util.function.Predicate<net.minecraft.item.ItemStack> goods, int count,
                            java.util.function.Predicate<net.minecraft.item.ItemStack> payment, int price) {
        return c.store.exchange(seller.c.store, goods, count, payment, price);
    }

    public int chests() { return c.chests.size(); }
    public int dim() { return c.dim; }
    public boolean free() { return c.free; }
    public void free(boolean on) { c.free = on; c.dirty = true; Net.changed(c); }
    public String trouble() { return c.trouble; }
    public BlockPos home() { return c.home(); }

    /** n new ones appear out of sight and come walking. */
    public int call(World w, BlockPos at, int n) {
        n = Math.min(n, MOST - c.members.size());
        if (n <= 0) { return 0; }
        if (c.chests.isEmpty() && c.workers.isEmpty()) { c.dim = w.provider.getDimension(); }
        double from = w.rand.nextDouble() * Math.PI * 2;
        BlockPos road = null;
        for (int k = 0; k < 16 && road == null; k++) {
            double a = from + k * Math.PI / 8;
            int x = (int) (at.getX() + Math.cos(a) * 26), z = (int) (at.getZ() + Math.sin(a) * 26);
            if (!w.isBlockLoaded(new BlockPos(x, 64, z)) || Floor.water(w, x, z)) { continue; }
            int y = Floor.ground(w, x, z);
            if (Math.abs(y - at.getY()) < 10) { road = Floor.near(w, new BlockPos(x, y, z), 2); }
        }
        return Slaves.spawn(c, w, road == null ? at : road, n);
    }
    /** Those without an owner near a place are his now. */
    public int take(World w, BlockPos at) { return Orders.recruit(c, w, at); }

    /** Sets n of them to one kind of work and leaves the others as they are; nearest to it first does not matter, they walk. */
    public String shares(int build, int mine, int wood) {
        List<Worker> l = new ArrayList<Worker>(c.workers);
        if (l.isEmpty()) { return "no slaves are here"; }
        int[] q = {Math.max(0, build), Math.max(0, mine), Math.max(0, wood)};
        RoleSlave.Order[] o = {RoleSlave.Order.BUILD, RoleSlave.Order.MINE, RoleSlave.Order.WOOD};
        // Who does it already goes on with it.
        List<Worker> over = new ArrayList<Worker>();
        for (Worker m : l) {
            int j = m.role.order == o[0] ? 0 : m.role.order == o[1] ? 1 : m.role.order == o[2] ? 2 : -1;
            if (j >= 0 && q[j] > 0) { q[j]--; } else { over.add(m); }
        }
        for (Worker m : over) {
            int j = q[0] > 0 ? 0 : q[1] > 0 ? 1 : q[2] > 0 ? 2 : -1;
            if (j >= 0) { q[j]--; }
            m.role.order = j < 0 ? RoleSlave.Order.AUTO : o[j];
        }
        Net.changed(c);
        return "done";
    }
    public int order(String who, String order) {
        try { return Orders.order(c, who == null ? "" : who, RoleSlave.Order.valueOf(order.toUpperCase(java.util.Locale.ROOT))); } catch (IllegalArgumentException bad) { return -1; }
    }
    /** The nearest slave to a place that is awake, or null; for whoever goes and looks after them. */
    public BlockPos any(int i) { if (c.workers.isEmpty()) { return null; } return new BlockPos(new ArrayList<Worker>(c.workers).get(Math.abs(i) % c.workers.size()).npc); }

    private static String kinds(int[] n) { return "wood " + n[Price.WOOD] / Price.LOG + " logs, stone " + n[Price.STONE] / Price.ROCK + ", ore and coal " + n[Price.ORE] / Price.COAL + ", earth and sand " + n[Price.EARTH] / Price.DIRT; }

    public String people() {
        StringBuilder b = new StringBuilder();
        b.append(c.members.size()).append(" slaves (").append(c.workers.size()).append(" awake), ").append(c.chests.size()).append(" slave chests");
        if (!c.chests.isEmpty()) { BlockPos p = c.chests.iterator().next(); b.append(" at x ").append(p.getX()).append(" z ").append(p.getZ()).append(", ").append(c.store.freeSlots()).append(" free slots"); }
        b.append(". Mine: ").append(c.mine.exists() ? "x " + c.mine.door().getX() + " z " + c.mine.door().getZ() : "none yet, they choose a place when there is a chest").append('.');
        if (c.free) { b.append(" Materials are free (creative)."); }
        b.append("\nIn store: ").append(kinds(c.store.stock())).append(". Still missing for what is being built: ").append(kinds(c.missing())).append('.');
        b.append("\nTrees: ").append(c.treeless() && !c.woods.looking() ? "NONE within " + Woods.RADIUS + " blocks of " + (c.grove == null ? "the chests" : "the wood they were sent to") + "; every log is paid with three stones from the mine, which is slow. Better send the woodcutters to a wood (scout, fell_trees)" : c.woods.count() + " known so far" + (c.woods.looking() ? " (they still look round)" : "") + (c.grove == null ? " round the chests" : " in the wood at x " + c.grove.getX() + " z " + c.grove.getZ())).append('.');
        if (!c.trouble.isEmpty()) { b.append("\nTrouble: ").append(c.trouble); }
        for (Worker m : c.workers) { b.append("\n- ").append(m.npc.getName()).append(" [").append(m.role.order.name().toLowerCase(java.util.Locale.ROOT)).append("] ").append(m.doing.isEmpty() ? "idle" : m.doing).append(" at x ").append((int) m.npc.posX).append(" z ").append((int) m.npc.posZ); }
        return b.toString();
    }

    // ---- chests and the mine

    /** A dry flat spot near a place where a chest is in nobody's way. */
    public BlockPos chestSpot(World w, BlockPos near, int r) {
        BlockPos best = null;
        double low = Double.MAX_VALUE;
        for (int x = -r; x <= r; x++) { for (int z = -r; z <= r; z++) {
            int px = near.getX() + x, pz = near.getZ() + z;
            if (!w.isBlockLoaded(new BlockPos(px, 64, pz)) || c.covers(px, pz, 2)) { continue; }
            BlockPos p = new BlockPos(px, Floor.ground(w, px, pz), pz);
            IBlockState under = w.getBlockState(p.down());
            if (!under.isFullCube() || under.getMaterial().isLiquid() || !Floor.gives(w, p, w.getBlockState(p)) || !w.isAirBlock(p.up())) { continue; }
            double d = Math.abs(x) + Math.abs(z) + Math.abs(p.getY() - near.getY()) * 3;
            int open = 0;
            for (EnumFacing f : EnumFacing.HORIZONTALS) { if (Floor.stands(w, p.offset(f)) || Floor.gives(w, p.offset(f), w.getBlockState(p.offset(f)))) { open++; } if (w.getTileEntity(p.offset(f)) != null) { d += 3; } }
            if (open < 2) { continue; }
            if (d < low) { low = d; best = p; }
        } }
        return best;
    }
    public static net.minecraft.item.ItemStack chestItem() { return new net.minecraft.item.ItemStack(net.minecraft.item.Item.getItemFromBlock(Slaves.chest)); }
    public boolean chest(World w, BlockPos p, EnumFacing front) {
        if (!Floor.gives(w, p, w.getBlockState(p)) || !c.may(p, w.getBlockState(p))) { return false; }
        w.setBlockState(p, Slaves.chest.getDefaultState().withProperty(BlockSlaveChest.FACING, front.getAxis() == EnumFacing.Axis.Y ? EnumFacing.NORTH : front));
        ((TileSlaveChest) w.getTileEntity(p)).own(c.owner);
        w.playSound(null, p, net.minecraft.block.SoundType.WOOD.getPlaceSound(), net.minecraft.util.SoundCategory.BLOCKS, 1, 0.8F);
        Net.changed(c);
        return true;
    }
    public String mine(World w, int x, int z) {
        if (c.home() == null) { return "place a slave chest first"; }
        if (c.dim != w.provider.getDimension()) { return "the slaves are in another dimension"; }
        c.mine.wish = new BlockPos(x, Floor.ground(w, x, z), z);
        return "the mine will be dug at x " + x + " z " + z;
    }

    /** Sends the woodcutters to a wood; null: back to whatever grows round the chests. */
    public void fell(World w, BlockPos p) { c.grove = p; c.woods.afresh(); c.dirty = true; Net.changed(c); }
    /** No tree far and wide, though the work wants wood. */
    public boolean woodless() { return c.treeless() && c.missing()[Price.WOOD] > Price.LOG * 48; }
    public int trees() { return c.woods.count(); }
    public static final int WOODS = Woods.RADIUS;

    // ---- plans

    /** A piece of a drawing: its name, its kind (house, wall, street, pier, decor) and its blocks in the order they were drawn. */
    public static final class Part {
        public final String name, kind;
        public final List<Map.Entry<BlockPos, IBlockState>> cells = new ArrayList<Map.Entry<BlockPos, IBlockState>>();
        public Part(String name, String kind) { this.name = name; this.kind = kind; }
    }

    /** A drawing becomes a plan, standing pale in the world; in the place of an older version of it when there is one. */
    public Plan plan(World w, String name, List<Part> parts, int instead) {
        Canvas k = new Canvas();
        for (Part p : parts) {
            if (p.cells.isEmpty()) { continue; }
            int[] low = new int[p.cells.size()];
            for (int i = 0; i < low.length; i++) { BlockPos q = p.cells.get(i).getKey(); low[i] = Floor.ground(w, q.getX(), q.getZ()); }
            java.util.Arrays.sort(low);
            k.lot(p.name, p.kind, low[low.length / 2]);
            for (Map.Entry<BlockPos, IBlockState> e : p.cells) { k.put(e.getKey(), e.getValue()); }
        }
        if (k.empty()) { return null; }
        Plan q = k.plan(name);
        q.drawn = true;
        Terrain.settle(w, q);
        if (q.at.length == 0) { return null; }
        Plan old = instead > 0 ? Orders.plan(c, instead) : null;
        if (old != null && old.state == Plan.State.DRAFT) {
            old.name = name; old.lots.clear(); old.lots.addAll(q.lots); old.palette.clear(); old.palette.addAll(q.palette); old.at = q.at; old.what = q.what; old.drawn = true;
            old.bounds(); old.recount(); old.version++; old.dirty = c.dirty = true;
            Net.changed(c);
            return old;
        }
        Orders.take(c, w, q);
        return q;
    }

    public Plan plan(int id) { Plan p = Orders.plan(c, id); return p == null || p.service ? null : p; }
    public List<Plan> plans() { List<Plan> l = new ArrayList<Plan>(); for (Plan p : c.plans) { if (!p.service) { l.add(p); } } return l; }

    public Plan town(World w, BlockPos at, JsonObject o, List<String> out) {
        Town.Wish q = Words.parse(o.has("wish") ? o.get("wish").getAsString() : "");
        Words.read(o, q);
        return Orders.town(c, w, at, q, out);
    }
    public static List<String> kinds() { return Collections.unmodifiableList(java.util.Arrays.asList(Town.KINDS)); }

    /** One of the ready-made buildings, drawn with its middle at 0 0 0 and its door to the north turned by quarters; for a drawing board of somebody else. */
    public static List<Map.Entry<BlockPos, IBlockState>> ready(World w, String kind, String theme, int turns, long seed, int floors, BlockPos at) {
        Style.Theme t;
        try { t = Style.Theme.valueOf(theme.toUpperCase(java.util.Locale.ROOT)); } catch (IllegalArgumentException bad) { t = Style.Theme.VILLAGE; }
        java.util.Random r = new java.util.Random(seed);
        Style s = Style.of(t, r);
        int[] z = Town.size(kind);
        Canvas k = new Canvas();
        k.lot(kind, "house", at.getY());
        Frame f = new Frame(k, w, at, turns).move(-z[0] / 2, 0, -z[1] / 2);
        Town.draw(kind, f, s, r, z[0], z[1], Math.max(1, Math.min(3, floors)));
        Plan p = k.plan(kind);
        List<Map.Entry<BlockPos, IBlockState>> l = new ArrayList<Map.Entry<BlockPos, IBlockState>>();
        for (int i = 0; i < p.at.length; i++) { l.add(new java.util.AbstractMap.SimpleEntry<BlockPos, IBlockState>(p.pos(i), p.state(i))); }
        return l;
    }
    public static int[] size(String kind) { return Town.size(kind); }

    public String build(Plan p) { Orders.state(c, p, Plan.State.BUILD); return c.members.isEmpty() ? "ordered, but there are no slaves yet" : c.chests.isEmpty() && !c.free ? "ordered, but there is no slave chest yet" : "the slaves build it"; }
    public void pause(Plan p) { Orders.state(c, p, Plan.State.PAUSED); }
    public void remove(Plan p) { Crews.remove(c, p); }
    /** Work that is done or under way does not walk. */
    public boolean move(World w, Plan p, int dx, int dy, int dz, int turns) {
        if (p.state != Plan.State.DRAFT) { return false; }
        p.move(dx, dy, dz, turns);
        Terrain.settle(w, p);
        c.dirty = true;
        Net.changed(c);
        return true;
    }
    public void show(EntityPlayerMP p, int seconds) { Net.show(p, c.owner, seconds); }

    /** How much of a plan stands, 0 to 1. */
    public double part(Plan p) {
        double n = 0;
        for (Plan.Lot k : p.lots) { n += k.done ? k.to - k.from : 0; }
        for (Site s : c.sites) { if (s.plan == p && s.all > 0) { n += (s.lot.to - s.lot.from) * 0.95 * (s.all - s.left) / s.all; } }
        return p.state == Plan.State.DONE ? 1 : n / Math.max(1, p.what.length);
    }

    public String about(Plan p) {
        StringBuilder b = new StringBuilder();
        b.append("Plan ").append(p.id).append(" \"").append(p.name).append("\" ").append(p.state == Plan.State.DRAFT ? "only a preview, not ordered" : p.state == Plan.State.BUILD ? "under construction, " + (int) (part(p) * 100) + " %" : p.state == Plan.State.PAUSED ? "paused at " + (int) (part(p) * 100) + " %" : "finished")
                .append(", x ").append(p.x0).append("..").append(p.x1).append(" z ").append(p.z0).append("..").append(p.z1).append(", ").append(p.lots.size()).append(" parts, ").append(p.what.length).append(" blocks");
        if (p.state != Plan.State.DONE) { b.append(", costs ").append(kinds(p.bill())); }
        return b.toString();
    }
    /** For looking after it from the console. */
    public void picture(net.minecraft.world.WorldServer w, int id, boolean world, java.io.File f) throws java.io.IOException { Picture.write(w, plan(id), world, 0, f); }
    public void check(net.minecraft.command.ICommandSender s, net.minecraft.world.WorldServer w, int id) { CommandSlave.check(s, w, c, plan(id)); }
    public String sites() {
        StringBuilder b = new StringBuilder();
        for (Site s : c.sites) { if (b.length() > 0) { b.append("; "); } int n = 0; for (Worker m : c.workers) { if (m.site == s) { n++; } } b.append(s.lot.name).append(" ").append(s.all == 0 ? 0 : 100 * (s.all - s.left) / s.all).append(" % (").append(n).append(" men)"); }
        return b.toString();
    }
    /** Where somebody who watches over the work would stand: beside a site they are at. */
    public BlockPos watch(World w, int i) {
        List<Site> l = new ArrayList<Site>();
        for (Site s : c.sites) { if (!s.plan.service) { l.add(s); } }
        if (l.isEmpty()) { return null; }
        Plan.Lot k = l.get(Math.abs(i) % l.size()).lot;
        for (int t = 0; t < 12; t++) {
            double a = w.rand.nextDouble() * Math.PI * 2;
            int x = (int) ((k.x0 + k.x1) / 2 + Math.cos(a) * ((k.x1 - k.x0) / 2 + 4)), z = (int) ((k.z0 + k.z1) / 2 + Math.sin(a) * ((k.z1 - k.z0) / 2 + 4));
            if (!w.isBlockLoaded(new BlockPos(x, 64, z)) || c.covers(x, z, 1) || Floor.water(w, x, z)) { continue; }
            BlockPos p = Floor.near(w, new BlockPos(x, Floor.ground(w, x, z), z), 2);
            if (p != null) { return p; }
        }
        return null;
    }

    // ---- M47: for whoever leads a village

    /** Its herds, fields, beds and people; see {@link Estate}. */
    public void estate(JsonObject o, int faction) { Estate old = c.estate; c.estate = Estate.read(o); c.estate.faction = faction; c.human = true; if (old != null) { c.estate.born = old.born; c.estate.slain = old.slain; c.estate.reaped = old.reaped; c.estate.sown = old.sown; } }
    /** M50: no longer a settlement: its slaves are what they were before. */
    public void leave() { c.estate = null; }
    /** M50: whom they fear; null when he is not there. */
    public void boss(net.minecraft.entity.EntityLivingBase e) { if (c.estate != null) { c.estate.boss = e; } }
    /** What was finished last: kind, place, name; null when there is nothing new. */
    public Object[] news() { return c.estate == null ? null : c.estate.news.poll(); }
    public int[] hearth() { return new int[] {c.estate.baked, c.estate.smelted}; }
    public boolean hungers() { return c.estate != null && c.estate.hunger; }
    /** 0 = at work or asleep, 1 = has nothing to do, 2 = idles though there is work. */
    public int idles(net.minecraft.entity.Entity e) { Worker m = Worker.of(e); return m == null || m.crew != c || m.life() == null || m.life().sleeps() ? 0 : m.life().slacks() ? 2 : m.life().does == Life.Does.WORKS && m.doing.equals(Slaves.t("čaka na delo", "waits for work")) ? 1 : 0; }
    /** What he works at now: BUILD, MINE, WOOD, HERD, FARM or REST. */
    public String job(net.minecraft.entity.Entity e) { Worker m = Worker.of(e); return m == null || m.job == null ? "REST" : m.job.name(); }
    /** He was given a trade for which there is nothing to do just now. */
    public boolean spare(net.minecraft.entity.Entity e) { Worker m = Worker.of(e); return m != null && (m.role.order == RoleSlave.Order.WOOD || m.role.order == RoleSlave.Order.MINE || m.role.order == RoleSlave.Order.BUILD) && m.idles; }
    public int belly(net.minecraft.entity.Entity e) { Worker m = Worker.of(e); return m == null || m.life() == null ? 100 : (int) m.life().food; }
    /** The overseer speaks to him; hard = he bows his head and hurries. */
    public void told(net.minecraft.entity.Entity e, net.minecraft.entity.Entity by, String pool, boolean hard) { Worker m = Worker.of(e); if (m == null || m.life() == null) { return; } boolean was = Slaves.tongue(c); try { m.life().told(by, pool, hard); } finally { Slaves.foreign = was; } }
    /** He gets something to eat out of the stores. */
    public boolean feed(net.minecraft.entity.Entity e, net.minecraft.entity.Entity by) { Worker m = Worker.of(e); if (m == null || m.life() == null || !c.store.food()) { return false; } net.minecraft.item.ItemStack s = c.store.bite(); if (s.isEmpty()) { return false; } m.life().given(s, by); return true; }
    /** M50: a plan kept as a file, drawn for this place. */
    public Plan file(World w, String name, BlockPos at) throws java.io.IOException { Plan q = Files.load(w, name, at, new ArrayList<String>()); if (q != null) { Orders.take(c, w, q); } return q; }
    public void dim(int d) { if (c.chests.isEmpty() && c.workers.isEmpty()) { c.dim = d; } }
    /** Grown and young ones of a kind in their pen, and how many are to stay. */
    public int[] herd(World w, String beast) {
        int[] n = new int[3];
        // Switched off while somebody was still on his way: no land, no fields.
        if (c.estate == null) { return n; }
        for (Estate.Pen p : c.estate.pens) { if (p.beast.equals(beast)) { for (net.minecraft.entity.passive.EntityAnimal a : p.herd(w, false)) { n[a.isChild() ? 1 : 0]++; } n[2] += p.keep; } }
        return n;
    }
    /** A beast of its own for a pen. */
    public boolean beast(World w, String kind, int n) {
        for (Estate.Pen p : c.estate.pens) {
            if (!p.beast.equals(kind)) { continue; }
            for (int i = 0; i < n; i++) {
                net.minecraft.entity.Entity e = net.minecraft.entity.EntityList.createEntityByIDFromName(new net.minecraft.util.ResourceLocation(kind), w);
                if (!(e instanceof net.minecraft.entity.passive.EntityAnimal)) { return false; }
                BlockPos q = p.middle(w);
                e.setLocationAndAngles(q.getX() + 0.5, q.getY(), q.getZ() + 0.5, w.rand.nextFloat() * 360, 0);
                e.getEntityData().setBoolean(Estate.TAG, true);
                ((net.minecraft.entity.passive.EntityAnimal) e).onInitialSpawn(w.getDifficultyForLocation(q), null);
                ((net.minecraft.entity.passive.EntityAnimal) e).setGrowingAge(0);
                ((net.minecraft.entity.passive.EntityAnimal) e).enablePersistence();
                w.spawnEntity(e);
            }
            return true;
        }
        return false;
    }
    /** The crop of a field that lies bare because nobody has a seed for it, or null. */
    public String seedless(World w) {
        if (c.estate == null) { return null; }
        for (Estate.Field f : c.estate.fields) {
            final net.minecraft.item.Item i = Estate.seed(f.crop);
            if (!f.loaded(w) || c.store.has(s -> s.getItem() == i)) { continue; }
            int n = 0;
            for (int x = f.x0; x <= f.x1; x++) { for (int z = f.z0; z <= f.z1; z++) { if (w.isAirBlock(new BlockPos(x, f.y, z)) && w.getBlockState(new BlockPos(x, f.y - 1, z)).getBlock() == net.minecraft.init.Blocks.FARMLAND) { n++; } } }
            if (n >= 6) { return f.crop; }
        }
        return null;
    }
    public void seeds(String crop, int n) { put(new net.minecraft.item.ItemStack(Estate.seed(crop), n)); }
    /** The place itself, or the nearest on dry land within r when it lies in the water; null when there is none. */
    public static BlockPos dry(World w, BlockPos p, int r) {
        if (dry(w, p)) { return p; }
        for (int k = 1; k <= r; k++) { for (int x = -k; x <= k; x++) { for (int z = -k; z <= k; z++) {
            if (Math.max(Math.abs(x), Math.abs(z)) != k || !w.isBlockLoaded(p.add(x, 0, z))) { continue; }
            BlockPos q = new BlockPos(p.getX() + x, Floor.ground(w, p.getX() + x, p.getZ() + z), p.getZ() + z);
            if (Math.abs(q.getY() - p.getY()) <= 6 && Floor.stands(w, q) && Floor.kind(w, q) == Floor.OPEN && dry(w, q)) { return q; }
        } } }
        return null;
    }
    public static boolean stands(World w, BlockPos p) { return Floor.stands(w, p); }
    private static boolean dry(World w, BlockPos p) { return !w.getBlockState(p).getMaterial().isLiquid() && !w.getBlockState(p.down()).getMaterial().isLiquid(); }
    /** Of all fields: cells ripe, growing, bare. */
    public int[] fields(World w) {
        int[] n = new int[3];
        // Switched off while somebody was still on his way: no land, no fields.
        if (c.estate == null) { return n; }
        for (Estate.Field f : c.estate.fields) { if (!f.loaded(w)) { continue; } for (int x = f.x0; x <= f.x1; x++) { for (int z = f.z0; z <= f.z1; z++) {
            if (f.wet(x, z)) { continue; }
            IBlockState s = w.getBlockState(new BlockPos(x, f.y, z));
            n[!(s.getBlock() instanceof net.minecraft.block.BlockCrops) ? 2 : ((net.minecraft.block.BlockCrops) s.getBlock()).isMaxAge(s) ? 0 : 1]++;
        } } }
        return n;
    }
    public int[] done() { Estate e = c.estate; if (e == null) { return new int[4]; } int[] n = {e.born, e.slain, e.reaped, e.sown}; e.born = e.slain = e.reaped = e.sown = 0; return n; }
    /** Logs, stones, ore and coal, earth in the chests. */
    public int[] goods() { int[] s = c.store.stock(); return new int[] {s[Price.WOOD] / Price.LOG, s[Price.STONE] / Price.ROCK, s[Price.ORE] / Price.COAL, s[Price.EARTH] / Price.DIRT}; }
    /** The same for what the buildings under way still want. */
    public int[] lacks() { int[] s = c.missing(); return new int[] {s[Price.WOOD] / Price.LOG, s[Price.STONE] / Price.ROCK, s[Price.ORE] / Price.COAL, s[Price.EARTH] / Price.DIRT}; }
    public boolean builds() { for (Plan p : c.building()) { if (!p.service) { return true; } } return false; }
    public int room() { return c.store.freeSlots(); }
    public int holds(java.util.function.Predicate<net.minecraft.item.ItemStack> f) { return c.store.count(f); }
    public net.minecraft.item.ItemStack take(java.util.function.Predicate<net.minecraft.item.ItemStack> f, int n) { return c.store.some(f, n); }
    public net.minecraft.item.ItemStack put(net.minecraft.item.ItemStack s) { BlockPos h = c.home(); return h == null ? s : c.store.put(s, h); }
    /** 0 = none, 1 = being dug, 2 = stone and ore come out of it. */
    public int mine() { return c.mine.wish != null ? 1 : c.mine.door() == null ? 0 : c.mine.open() ? 2 : 1; }
    public void deepen(World w) { c.mine.deepen(w); }
    public boolean mineFits(World w, int x, int z) { return c.mine.fits(w, x, z); }
    public BlockPos mineAt() { return c.mine.door(); }
    public boolean woodless(World w) { return c.treeless(); }

    /** The slaves at hand with the order each has. */
    public Map<net.minecraft.entity.Entity, String> hands() { Map<net.minecraft.entity.Entity, String> m = new java.util.LinkedHashMap<net.minecraft.entity.Entity, String>(); for (Worker o : c.workers) { m.put(o.npc, o.role.order.name()); } return m; }
    /** What one of them does now, in words; empty when he is none of them. */
    public String doing(net.minecraft.entity.Entity e) { Worker m = Worker.of(e); return m == null || m.crew != c ? "" : m.doing; }
    /** Everything about everybody, for looking for faults. */
    public String detail(World w) {
        StringBuilder b = new StringBuilder();
        for (Worker m : c.workers) { b.append(m.npc.getName()).append(" ").append(m.role.order).append(" at ").append(m.npc.getPosition().getX()).append(" ").append(m.npc.getPosition().getY()).append(" ").append(m.npc.getPosition().getZ()).append(": ").append(m.text()).append("\n"); }
        for (Estate.Pen p : c.estate.pens) {
            b.append(p.beast).append(" out:");
            for (net.minecraft.entity.passive.EntityAnimal a : p.herd(w, true)) { b.append(" ").append(a.getPosition().getX()).append(" ").append(a.getPosition().getY()).append(" ").append(a.getPosition().getZ()).append(a.getLeashed() ? " led;" : ";"); }
            b.append("\n");
        }
        return b.append(sites()).toString();
    }
    public boolean asleep(net.minecraft.entity.Entity e) { Worker m = Worker.of(e); return m != null && m.life() != null && m.life().sleeps(); }
    /** A new order to one of them, and his answer to whoever gave it. */
    public boolean order(net.minecraft.entity.Entity e, String order) {
        Worker m = Worker.of(e);
        if (m == null || m.crew != c) { return false; }
        try { m.role.order = RoleSlave.Order.valueOf(order); } catch (IllegalArgumentException bad) { return false; }
        Net.changed(c);
        return true;
    }
    public void answer(net.minecraft.entity.Entity e, String pool) { Worker m = Worker.of(e); if (m != null && m.life() != null && !m.life().sleeps()) { m.life().say(pool, 1); } }
}
