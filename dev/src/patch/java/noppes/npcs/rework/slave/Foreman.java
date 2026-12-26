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

    public int count() { return c.members.size(); }
    public int awake() { return c.workers.size(); }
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
}
