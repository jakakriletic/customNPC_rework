package noppes.npcs.rework.smart;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * M39: the hands of a character. A list of plain jobs, as a player strings them together ("get log 8", "give log 8 to Ana"), done one after another; at the end he
 * knows of each what came of it. A job that fails stops those after it, for they mostly build on it.
 */
final class Chores extends Act {
    /** Told once, when all is done or something stood in the way. */
    interface Report { void on(boolean ok, String text); }

    static final int MOST = 24, CELLS = 600, FAR = 128;

    private static final class Job { final String line; final Act act; Job(String line, Act act) { this.line = line; this.act = act; } }

    private final ArrayDeque<Job> jobs = new ArrayDeque<Job>();
    private final List<String> done = new ArrayList<String>();
    private final Report report;
    private Job now;

    private Chores(Report r) { report = r; }

    @Override String text() { return now == null ? "opravki" : now.line; }
    String left() { StringBuilder b = new StringBuilder(now == null ? "" : now.line); for (Job j : jobs) { b.append("; ").append(j.line); } return b.toString(); }

    /** Something came between (he fell, he was stuck): the same job once more, and never mistaken for done. */
    private boolean cut;
    private int cuts;
    @Override void stop(Mind m) { super.stop(m); cut = now != null; }

    @Override R tick(Mind m) {
        if (cut) { cut = false; if (++cuts > 4) { last = R.FAIL; lastWhy = "you got stuck again and again"; } else { return begin(now.act); } }
        if (busy(m)) { return R.RUN; }
        if (now != null) {
            boolean ok = last != R.FAIL;
            String note = now.act instanceof Said ? ((Said) now.act).said() : "";
            done.add(now.line + (ok ? " = done" : " = FAILED: " + lastWhy) + (note.isEmpty() ? "" : " (" + note + ")"));
            now = null;
            if (!ok) { for (Job j : jobs) { done.add(j.line + " = not begun"); } finish(false); return R.DONE; }
        }
        if (jobs.isEmpty()) { finish(true); return R.DONE; }
        now = jobs.poll();
        return begin(now.act);
    }
    private void finish(boolean ok) { StringBuilder b = new StringBuilder(); for (String s : done) { b.append(b.length() > 0 ? "; " : "").append(s); } report.on(ok, b.toString()); }

    /** A job with something to tell. */
    private abstract static class Said extends Act { String said = ""; String said() { return said; } }

    // ------------------------------------------------------------------ the list in words

    static final class Bad extends RuntimeException { Bad(String s) { super(s, null, false, false); } }

    /** Reads the whole list before the first job begins; whatever is wrong is told at once. */
    static Chores read(Mind m, String list, String speaker, boolean lord, Report r) {
        Chores c = new Chores(r);
        for (String raw : list.split("[;\\n]")) {
            String l = raw.trim().replaceAll("^[-*0-9]+[.)]\\s+", "").replaceAll("[(),]", " ").replaceAll("\\s+", " ").trim();
            if (l.isEmpty()) { continue; }
            if (c.jobs.size() >= MOST) { throw new Bad("at most " + MOST + " jobs at a time"); }
            try { c.jobs.add(new Job(l, job(m, l.split(" "), speaker, lord))); }
            catch (Bad b) { throw new Bad("\"" + l + "\": " + b.getMessage()); }
            catch (IndexOutOfBoundsException | NumberFormatException b) { throw new Bad("\"" + l + "\" is not complete; look at how that job is written"); }
        }
        if (c.jobs.isEmpty()) { throw new Bad("no jobs"); }
        return c;
    }

    static boolean number(String s) { return s.matches("-?\\d+"); }

    private static Act job(Mind m, String[] w, String speaker, boolean lord) {
        String v = w[0].toLowerCase(Locale.ROOT);
        switch (v) {
            case "get": {
                Know.Thing t = Know.thing(clean(w[1]));
                int n = w.length > 2 ? Integer.parseInt(w[2]) : 1;
                if (t == null) { throw new Bad("no such thing; use Minecraft item names like oak planks = planks, iron_ingot, bread"); }
                if (t.sources.isEmpty() && m.pack.count(t::test) < n) { throw new Bad("nobody can make, dig or hunt that; look for it in chests"); }
                return new Get(t, Math.max(1, Math.min(256, n)));
            }
            case "give": {
                int to = Arrays.asList(w).indexOf("to");
                int n = w.length > 2 && number(w[2]) ? Integer.parseInt(w[2]) : 9999;
                String who = to > 0 ? join(w, to + 1) : speaker;
                if (who.isEmpty()) { throw new Bad("to whom?"); }
                return new Hand(what(w[1]), n, who);
            }
            case "open": return new Chest(what("all"), "anything", 0, w.length > 3 ? new BlockPos(Integer.parseInt(w[1]), Integer.parseInt(w[2]), Integer.parseInt(w[3])) : null, false);
            case "take": case "put": {
                int n = w.length > 2 && number(w[2]) ? Integer.parseInt(w[2]) : 9999, i = 0;
                for (int k = 1; k < w.length; k++) { if (w[k].equals("from") || w[k].equals("into") || w[k].equals("to") || w[k].equals("in")) { i = k + 1; } }
                BlockPos p = i > 0 && i + 2 < w.length ? new BlockPos(Integer.parseInt(w[i]), Integer.parseInt(w[i + 1]), Integer.parseInt(w[i + 2])) : null;
                return new Chest(what(w[1]), w[1], n, p, v.equals("put"));
            }
            case "build": case "place": {
                String name = clean(w[1]);
                Predicate<ItemStack> s = what(name);
                Block b = Block.REGISTRY.containsKey(new ResourceLocation(name)) ? Block.REGISTRY.getObject(new ResourceLocation(name)) : null;
                if (b == Blocks.AIR) { b = null; }
                if (b == null && Know.thing(name) == null) { throw new Bad("no such block"); }
                box(m, w, 2); return new Lay(name, b, s, w);
            }
            case "dig": box(m, w, 1); return new Dig(w, lord);
            case "field": box(m, w, 2); return new Field(clean(w[1]), w);
            case "harvest": return new Harvest(w.length > 1 && number(w[1]) ? Math.max(4, Math.min(32, Integer.parseInt(w[1]))) : 16);
            case "hunt": case "kill": {
                boolean n = number(w[w.length - 1]);
                String kind = join(Arrays.copyOf(w, n ? w.length - 1 : w.length), 1);
                boolean beasts = kind.toLowerCase(Locale.ROOT).startsWith("monster");
                return new Kill(m, kind, beasts, n ? Math.max(1, Math.min(32, Integer.parseInt(w[w.length - 1]))) : beasts ? 32 : 1, lord);
            }
            case "use": {
                int on = Arrays.asList(w).indexOf("on"), at = Arrays.asList(w).indexOf("at");
                boolean bare = w[1].equals("hand");
                if (at > 0) { return new Click(bare ? null : what(w[1]), new BlockPos(Integer.parseInt(w[at + 1]), Integer.parseInt(w[at + 2]), Integer.parseInt(w[at + 3]))); }
                if (on < 0) { throw new Bad("on what? 'use <thing|hand> on <animal or person> [how many]' or 'use <thing|hand> at x y z'"); }
                boolean n = number(w[w.length - 1]);
                return new Tend(bare ? null : what(w[1]), join(Arrays.copyOf(w, n ? w.length - 1 : w.length), on + 1), n ? Math.min(16, Integer.parseInt(w[w.length - 1])) : 1);
            }
            case "pickup": return new Glean(w.length > 1 && number(w[1]) ? Math.max(3, Math.min(24, Integer.parseInt(w[1]))) : 12);
            case "ride": return new Mount(w.length > 1 ? join(w, 1) : "horse");
            case "dismount": return new Off();
            case "sleep": return new Bed(w.length > 3 ? new BlockPos(Integer.parseInt(w[1]), Integer.parseInt(w[2]), Integer.parseInt(w[3])) : null);
            case "go": {
                int x = Integer.parseInt(w[1]), z = Integer.parseInt(w[w.length > 3 ? 3 : 2]);
                return new Goals.Arrive(new BlockPos(x, w.length > 3 && number(w[2]) ? Integer.parseInt(w[2]) : 64, z), w.length <= 3 || !number(w[2]));
            }
            case "wait": return new Acts.Wait(20 * Math.max(1, Math.min(120, Integer.parseInt(w[1]))), "čakam");
            default: throw new Bad("there is no job '" + v + "'");
        }
    }

    private static String join(String[] w, int from) { StringBuilder b = new StringBuilder(); for (int i = from; i < w.length; i++) { b.append(b.length() > 0 ? " " : "").append(w[i]); } return b.toString(); }
    private static String clean(String s) { return s.toLowerCase(Locale.ROOT).replaceFirst("^minecraft:", ""); }

    /** "all", "food", a group or an item; what no register knows is looked for in the names. */
    static Predicate<ItemStack> what(String name) {
        final String n = clean(name);
        if (n.equals("all") || n.equals("everything")) { return s -> !s.isEmpty(); }
        if (n.equals("meat")) { return s -> Know.raw(s) || s.getItem() instanceof net.minecraft.item.ItemFood && ((net.minecraft.item.ItemFood) s.getItem()).isWolfsFavoriteMeat(); }
        if (n.equals("food")) { return s -> s.getItem() instanceof net.minecraft.item.ItemFood; }
        Know.Thing t = Know.thing(n);
        if (t != null) { return t::test; }
        return s -> !s.isEmpty() && (Know.name(s).contains(n) || s.getDisplayName().toLowerCase(Locale.ROOT).replace(' ', '_').contains(n));
    }

    /** The box as the land lies when its turn comes: "g" on a pillar just built is its top. */
    static List<BlockPos> then(Mind m, String[] w, int at) { try { return box(m, w, at); } catch (Bad far) { return null; } }

    /** x y z [x y z]; a y written as g, g+1, g-2 counts from the first free block over the ground of that very column. Top layer first. */
    static List<BlockPos> box(Mind m, String[] w, int at) {
        int x1 = Integer.parseInt(w[at]), z1 = Integer.parseInt(w[at + 2]), x2 = x1, z2 = z1;
        String a = w[at + 1], b = a;
        if (w.length > at + 3) { x2 = Integer.parseInt(w[at + 3]); b = w[at + 4]; z2 = Integer.parseInt(w[at + 5]); }
        World o = m.npc.world;
        int dx = Math.abs(x2 - x1) + 1, dz = Math.abs(z2 - z1) + 1;
        if ((long) dx * dz > CELLS) { throw new Bad("too large; at most " + CELLS + " blocks in one job"); }
        List<BlockPos> l = new ArrayList<BlockPos>();
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) { for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
            BlockPos c = new BlockPos(x, m.npc.posY, z);
            if (c.distanceSq(m.feet()) > FAR * FAR || !o.isBlockLoaded(c)) { throw new Bad("that is too far; first 'go' there and give this job when you are there"); }
            int g = a.startsWith("g") || b.startsWith("g") ? earth(o, x, z) : 0, p = height(a, g), q = height(b, g);
            for (int y = Math.max(p, q); y >= Math.min(p, q); y--) { if (y > 0 && y < 255) { l.add(new BlockPos(x, y, z)); } }
            if (l.size() > CELLS) { throw new Bad("too large; at most " + CELLS + " blocks in one job"); }
        } }
        l.sort((p, q) -> q.getY() - p.getY());
        return l;
    }
    static int height(String y, int ground) { return !y.startsWith("g") ? Integer.parseInt(y) : ground + (y.length() == 1 ? 0 : Integer.parseInt(y.substring(1).replace("+", ""))); }
    /** The first free block over the ground, under trees and through grass. */
    private static int earth(World w, int x, int z) {
        BlockPos p = Places.surface(w, x, z);
        while (p.getY() > 1) {
            IBlockState s = w.getBlockState(p.down());
            if (s.getMaterial().blocksMovement() && !(s.getBlock() instanceof net.minecraft.block.BlockLog) && !(s.getBlock() instanceof net.minecraft.block.BlockLeaves)) { break; }
            p = p.down();
        }
        return p.getY();
    }

    // ------------------------------------------------------------------ the jobs

    /** By whatever way there is, with proper tools for larger amounts. */
    private static final class Get extends Said {
        private final Know.Thing t; private final int n; private final Goals.Kit kit = new Goals.Kit(); private int fails;
        Get(Know.Thing t, int n) { this.t = t; this.n = n; }
        @Override String text() { return "iščem " + n + "x " + t.name.replace("minecraft:", ""); }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (last == R.FAIL) { last = R.DONE; if (++fails > 2) { return fail(lastWhy); } }
            if (m.pack.count(t::test) >= n) { said = "you carry " + m.pack.count(t::test); return R.DONE; }
            Know.Source s = t.sources.get(0);
            Act a = s.how.equals("mine") && (s.tier > 1 || s.tier >= 0 && n > 4 || n > 24) ? kit.basics(m) : null;
            return begin(a != null ? a : new GetItem(t, n));
        }
    }

    private static final class Hand extends Said {
        private final Predicate<ItemStack> what; private final int n; private final String who;
        Hand(Predicate<ItemStack> what, int n, String who) { this.what = what; this.n = n; this.who = who; }
        @Override String text() { return "nesem " + who; }
        @Override R tick(Mind m) {
            Entity e = Goals.find(m, who);
            if (e == null) { e = near(m, who, 64, null); }
            if (e == null || age > 3600) { return fail(who + " is not here"); }
            int have = m.pack.count(what);
            if (have == 0) { return fail("you have none of it"); }
            if (m.npc.getDistanceSq(e) > 9 || !m.hands.sees(e)) { BlockPos p = new BlockPos(e); return m.body.near(new BlockPos(p.getX() & ~1, p.getY(), p.getZ() & ~1), 2) == Body.Way.FAILED && age > 400 ? fail("cannot get to " + who) : R.RUN; }
            m.body.halt();
            int k = 0;
            Mind o = e instanceof EntityNPCInterface ? Teams.mind((EntityNPCInterface) e) : null;
            for (ItemStack s : m.pack.take(what, Math.min(n, have))) { k += s.getCount(); if (o != null) { o.keep(s); } else { m.hands.toss(s, e); } }
            m.npc.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
            m.dress();
            said = k + " handed over" + (n < 9999 && k < n ? ", you had no more" : "");
            return R.DONE;
        }
    }

    /** Any chest, barrel or box; without a place the nearest one. */
    private static final class Chest extends Said {
        private final Predicate<ItemStack> what; private final String name; private final int n; private final boolean in; private BlockPos p; private int fails;
        Chest(Predicate<ItemStack> what, String name, int n, BlockPos p, boolean in) { this.what = what; this.name = name; this.n = n; this.p = p; this.in = in; }
        @Override String text() { return in ? "spravljam v skrinjo" : "jemljem iz skrinje"; }
        @Override R tick(Mind m) {
            World w = m.npc.world;
            if (p == null) {
                double low = 48 * 48;
                for (TileEntity t : w.loadedTileEntityList) { if (t instanceof IInventory && ((IInventory) t).getSizeInventory() >= 9 && !t.isInvalid() && t.getPos().distanceSq(m.feet()) < low && (in || stock((IInventory) t) > 0)) { low = t.getPos().distanceSq(m.feet()); p = t.getPos(); } }
                if (p == null) { return fail(in ? "there is no chest near" : "no chest near here has " + name); }
            }
            TileEntity t = w.getTileEntity(p);
            if (!(t instanceof IInventory)) { return fail("there is no chest at " + p.getX() + " " + p.getY() + " " + p.getZ()); }
            if (!reach(m, p)) { if (m.body.nextTo(p) == Body.Way.FAILED) { if (++fails > 3) { return fail("cannot reach the chest"); } m.body.halt(); } return age > 2400 ? fail("cannot reach the chest") : R.RUN; }
            m.body.halt();
            m.hands.look(p);
            IInventory v = t instanceof net.minecraft.tileentity.TileEntityChest && w.getBlockState(p).getBlock() instanceof net.minecraft.block.BlockChest ? ((net.minecraft.block.BlockChest) w.getBlockState(p).getBlock()).getContainer(w, p, true) : (IInventory) t;
            if (v == null) { v = (IInventory) t; }
            int k = 0;
            if (in) {
                for (int i = 0; i < m.pack.getSlots() && k < n; i++) {
                    ItemStack s = m.pack.getStackInSlot(i);
                    if (s.isEmpty() || !what.test(s)) { continue; }
                    ItemStack some = s.copy(); some.setCount(Math.min(s.getCount(), n - k));
                    ItemStack rest = net.minecraftforge.items.ItemHandlerHelper.insertItemStacked(new net.minecraftforge.items.wrapper.InvWrapper(v), some.copy(), false);
                    int went = some.getCount() - rest.getCount();
                    k += went;
                    ItemStack stay = s.copy(); stay.shrink(went);
                    m.pack.setStackInSlot(i, stay.isEmpty() ? ItemStack.EMPTY : stay);
                }
                m.pack.version++;
            } else {
                for (int i = 0; i < v.getSizeInventory() && k < n; i++) { ItemStack s = v.getStackInSlot(i); if (s.isEmpty() || !what.test(s)) { continue; } ItemStack got = v.decrStackSize(i, Math.min(n - k, s.getCount())); k += got.getCount(); m.keep(got); }
            }
            if (n > 0) { v.markDirty(); }
            w.playSound(null, p, net.minecraft.init.SoundEvents.BLOCK_CHEST_OPEN, net.minecraft.util.SoundCategory.BLOCKS, 0.4F, 1);
            m.npc.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
            said = (n == 0 ? "" : k + (in ? " put in" : " taken") + "; ") + "now in it: " + inside(v);
            if (n == 0) { return R.DONE; }
            return k == 0 ? fail(in ? m.pack.has(what) ? "the chest is full" : "you carry none of it" : "it has none; in it: " + inside(v)) : R.DONE;
        }
        private int stock(IInventory v) { int k = 0; for (int i = 0; i < v.getSizeInventory(); i++) { if (what.test(v.getStackInSlot(i))) { k++; } } return k; }
    }
    static String inside(IInventory v) {
        LinkedHashMap<String, Integer> c = new LinkedHashMap<String, Integer>();
        for (int i = 0; i < v.getSizeInventory(); i++) { ItemStack s = v.getStackInSlot(i); if (!s.isEmpty()) { c.merge(Know.name(s), s.getCount(), Integer::sum); } }
        return c.isEmpty() ? "nothing" : c.toString().replaceAll("[{}]", "").replace('=', ' ');
    }

    /** Blocks into a box. What runs out he gets himself. */
    private static final class Lay extends Said {
        private final String name; private final Block b; private final Predicate<ItemStack> item; private final String[] where; private List<BlockPos> cells; private int fetched, walls;
        Lay(String name, Block b, Predicate<ItemStack> item, String[] where) { this.name = name; this.b = b; this.item = item; this.where = where; }
        @Override String text() { return "gradim"; }
        private boolean stands(IBlockState s) { return b != null ? s.getBlock() == b : item.test(new ItemStack(Item.getItemFromBlock(s.getBlock()), 1, s.getBlock().damageDropped(s))); }
        private int open(Mind m) { int k = 0; for (BlockPos p : cells) { if (!stands(m.at(p))) { k++; } } return k; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (cells == null && (cells = then(m, where, 2)) == null) { return fail("you are too far from there; go there first"); }
            int open = open(m);
            if (open == 0) { said = cells.size() + " in place"; return R.DONE; }
            if (last == R.FAIL && !lastWhy.equals(Acts.Build.SHORT) && ++walls > 1) { return fail(lastWhy + "; " + open + " of " + cells.size() + " are missing"); }
            if (!m.pack.has(s -> item.test(s) && s.getItem() instanceof ItemBlock)) {
                Know.Thing t = Know.thing(name);
                if (t == null || t.sources.isEmpty() || ++fetched > 4) { return fail("no more " + name + "; " + open + " of " + cells.size() + " are missing"); }
                return begin(new Get(t, Math.min(64, open)));
            }
            if (age > 2 && last == R.DONE && ++walls > 2) { return fail(open + " of " + cells.size() + " could not be placed"); }
            LinkedHashMap<BlockPos, Acts.Build.Cell> plan = new LinkedHashMap<BlockPos, Acts.Build.Cell>();
            Acts.Build.Cell c = new Acts.Build.Cell(s -> item.test(s) && s.getItem() instanceof ItemBlock, this::stands);
            for (int i = cells.size() - 1; i >= 0; i--) { plan.put(cells.get(i), c); }
            return begin(new Acts.Build(name, plan));
        }
    }

    /** A box out of the earth, layer by layer, so that he goes down with it. */
    private static final class Dig extends Said {
        private final String[] where; private List<BlockPos> cells; private final boolean lord; private int tries, left0 = -1, solid = -1; private boolean armed;
        Dig(String[] where, boolean lord) { this.where = where; this.lord = lord; }
        @Override String text() { return "kopljem"; }
        private static boolean gone(IBlockState s) { return !s.getMaterial().blocksMovement() && s.getMaterial() != net.minecraft.block.material.Material.PLANTS && s.getMaterial() != net.minecraft.block.material.Material.VINE || s.getMaterial().isLiquid(); }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (cells == null && (cells = then(m, where, 1)) == null) { return fail("you are too far from there; go there first"); }
            if (left0 < 0 && lord) { for (BlockPos p : cells) { IBlockState s = m.at(p); if (m.npc.world.getTileEntity(p) == null && s.getBlockHardness(m.npc.world, p) >= 0) { m.rules.granted.add(p.toLong()); } } }
            if (!armed) {
                // Stone with bare hands takes for ever: a pick first, as anybody would.
                armed = true;
                int rock = 0;
                for (BlockPos p : cells) { if (m.at(p).getMaterial() == net.minecraft.block.material.Material.ROCK) { rock++; } }
                if (rock > 2 && m.pack.pickTier() < 0) { return begin(new GetItem("wooden_pickaxe", 1)); }
            }
            if (solid < 0) { solid = 0; for (BlockPos p : cells) { if (!gone(m.at(p))) { solid++; } } }
            BlockPos best = null; double low = Double.MAX_VALUE; int left = 0, top = -1;
            for (BlockPos p : cells) {
                if (gone(m.at(p)) || m.banned(p)) { continue; }
                left++;
                if (top < 0) { top = p.getY(); }
                double d = p.distanceSq(m.feet().down()) + (p.equals(m.feet().down()) ? 40 : 0);
                if (p.getY() == top && d < low) { low = d; best = p; }
            }
            if (best == null) { int k = 0; for (BlockPos p : cells) { if (!gone(m.at(p))) { k++; } } said = solid == 0 ? "there was nothing but air" : solid - k + " blocks taken out, " + k + " left"; return k > 0 && k * 4 > cells.size() ? fail("could not dig " + k + " of " + cells.size() + "; perhaps they belong to somebody or cannot be reached") : R.DONE; }
            if (left == left0) { if (++tries > 2) { m.ban(best, 2400); tries = 0; } } else { tries = 0; left0 = left; }
            if (!m.rules.mayBreak(best, m.at(best))) { m.ban(best, 2400); return R.RUN; }
            return begin(new Acts.Remove(best));
        }
        @Override void stop(Mind m) { super.stop(m); if (cells == null) { return; } for (BlockPos p : cells) { m.rules.granted.remove(p.toLong()); } left0 = -1; }
    }

    /** Till, sow, and leave the rest to the rain. */
    private static final class Field extends Said {
        private final String seed; private final List<BlockPos> ground = new ArrayList<BlockPos>(); private final List<BlockPos> bad = new ArrayList<BlockPos>(); private int wait, sown, slow; private boolean looked; private BlockPos aim;
        private final String[] where; private List<BlockPos> asked;
        Field(String seed, String[] where) { this.seed = seed.equals("wheat") || seed.equals("seeds") ? "wheat_seeds" : seed.equals("carrots") ? "carrot" : seed.equals("potatoes") ? "potato" : seed; this.where = where; }
        @Override String text() { return "sejem"; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            World w = m.npc.world;
            if (asked == null && (asked = then(m, where, 2)) == null) { return fail("you are too far from there; go there first"); }
            if (ground.isEmpty()) { java.util.Set<Long> had = new java.util.HashSet<Long>(); for (BlockPos p : asked) { if (had.add(new BlockPos(p.getX(), 0, p.getZ()).toLong())) { ground.add(new BlockPos(p.getX(), earth(w, p.getX(), p.getZ()) - 1, p.getZ())); } } }
            if (!looked) {
                looked = true;
                java.util.Map<String, Integer> no = new java.util.TreeMap<String, Integer>();
                for (BlockPos p : ground) { Block b = w.getBlockState(p).getBlock(); if (w.getBlockState(p.up()).getMaterial().isLiquid()) { b = Blocks.WATER; } if (b != Blocks.GRASS && b != Blocks.DIRT && b != Blocks.GRASS_PATH && b != Blocks.FARMLAND) { bad.add(p); no.merge(b.getRegistryName().getResourcePath(), 1, Integer::sum); } }
                if (bad.size() * 3 > ground.size()) { return fail("only grass and dirt can be tilled, and here is " + no + " among the " + ground.size() + " blocks; choose another place"); }
            }
            Predicate<ItemStack> seeds = what(seed), hoe = s -> s.getItem() instanceof ItemHoe;
            if (sub == null && last == R.FAIL) { return fail(lastWhy); }
            if (!m.pack.has(hoe)) { return begin(new GetItem("wooden_hoe", 1)); }
            if (wait-- > 0) { return R.RUN; }
            BlockPos next = null; double low = Double.MAX_VALUE; int left = 0;
            for (BlockPos p : ground) { if (bad.contains(p) || w.getBlockState(p.up()).getBlock() instanceof net.minecraftforge.common.IPlantable && w.getBlockState(p).getBlock() == Blocks.FARMLAND) { continue; } left++; double d = p.distanceSq(m.feet()); if (d < low) { low = d; next = p; } }
            if (next == null) { said = sown + " sown" + (bad.isEmpty() ? "" : ", " + bad.size() + " spots were no good"); return sown == 0 ? fail("nothing could be sown there") : R.DONE; }
            if (!m.pack.has(seeds)) {
                // Seeds hide in the high grass.
                if (seed.equals("wheat_seeds")) { BlockPos g = grass(m); if (g != null) { return begin(new Acts.Remove(g)); } }
                said = sown + " sown"; return sown > 0 ? R.DONE : fail("you have no " + seed);
            }
            if (!next.equals(aim)) { aim = next; slow = 0; }
            if (++slow > 400) { bad.add(next); return R.RUN; }
            if (m.hands.distance(next.up()) > Hands.REACH) { if (m.body.nextTo(next.up()) != Body.Way.MOVING && slow > 20) { bad.add(next); m.body.halt(); } return age > 6000 ? fail("it takes too long") : R.RUN; }
            m.body.halt();
            IBlockState s = m.at(next), over = m.at(next.up());
            if (!over.getBlock().isAir(over, w, next.up())) { if (over.getMaterial().blocksMovement() && !m.rules.mayBreak(next.up(), over)) { bad.add(next); return R.RUN; } return m.hands.dig(next.up()) || true ? R.RUN : R.RUN; }
            m.hands.look(next);
            if (s.getBlock() != Blocks.FARMLAND) {
                if (s.getBlock() != Blocks.GRASS && s.getBlock() != Blocks.DIRT && s.getBlock() != Blocks.GRASS_PATH || !m.hands.apply(m.pack.slot(hoe), next, null) || m.at(next).getBlock() != Blocks.FARMLAND) { bad.add(next); return R.RUN; }
                wait = 5;
                return R.RUN;
            }
            if (m.hands.apply(m.pack.slot(seeds), next, null) && !w.isAirBlock(next.up())) { sown++; } else { bad.add(next); }
            wait = 5;
            return R.RUN;
        }
        private static BlockPos grass(Mind m) { BlockPos best = null; double low = Double.MAX_VALUE; for (BlockPos p : BlockPos.getAllInBox(m.feet().add(-12, -3, -12), m.feet().add(12, 3, 12))) { if (m.at(p).getBlock() == Blocks.TALLGRASS && !m.banned(p) && p.distanceSq(m.feet()) < low) { low = p.distanceSq(m.feet()); best = p; } } return best; }
    }

    /** Ripe crops round about; what he pulls out he sows again. */
    private static final class Harvest extends Said {
        private final int r; private BlockPos at, middle; private Item seed; private int n, wait; private final java.util.Set<BlockPos> bad = new java.util.HashSet<BlockPos>();
        Harvest(int r) { this.r = r; }
        @Override String text() { return "žanjem"; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (middle == null) { middle = m.feet(); }
            if (wait-- > 0) { return R.RUN; }
            if (at != null && m.npc.world.isAirBlock(at)) { final Item i = seed; int k = m.pack.slot(s -> s.getItem() == i); if (k >= 0) { m.hands.apply(k, at.down(), null); } at = null; wait = 4; return R.RUN; }
            if (at == null) {
                double low = Double.MAX_VALUE;
                for (BlockPos p : BlockPos.getAllInBox(middle.add(-r, -4, -r), middle.add(r, 4, r))) { IBlockState s = m.at(p); if (s.getBlock() instanceof BlockCrops && ((BlockCrops) s.getBlock()).isMaxAge(s) && !bad.contains(p) && p.distanceSq(m.feet()) < low) { low = p.distanceSq(m.feet()); at = p; } }
                if (at == null) { if (n == 0) { return fail("nothing ripe within " + r + " blocks"); } if (!gleaned) { gleaned = true; return begin(new Glean(Math.min(24, r))); } said = n + " harvested and sown again"; return R.DONE; }
                Block b = m.at(at).getBlock();
                seed = b == Blocks.CARROTS ? Items.CARROT : b == Blocks.POTATOES ? Items.POTATO : b == Blocks.BEETROOTS ? Items.BEETROOT_SEEDS : Items.WHEAT_SEEDS;
            }
            if (m.hands.distance(at) > Hands.REACH - 1) { if (m.body.nextTo(at) == Body.Way.FAILED) { bad.add(at); at = null; m.body.halt(); } return R.RUN; }
            m.body.halt();
            if (m.hands.dig(at)) { n++; wait = 6; }
            return R.RUN;
        }
        private boolean gleaned;
    }

    /** Near enough and nothing between; right beside it a corner in the way does not matter. */
    private static boolean reach(Mind m, BlockPos p) { double d = m.hands.distance(p); return d <= 2.3 || d <= Hands.REACH && m.hands.sight(p).equals(p); }

    static boolean called(Entity e, String name) {
        String n = name.toLowerCase(Locale.ROOT).replace('_', ' ').trim(), k = String.valueOf(net.minecraft.entity.EntityList.getEntityString(e)).toLowerCase(Locale.ROOT);
        return e.getName().equalsIgnoreCase(n) || k.equals(n.replace(" ", "")) || k.equals(n.replace(" ", "").replaceAll("s$", "")) || Talk.same(e.getName(), n) || n.startsWith("zombie") && e instanceof net.minecraft.entity.monster.EntityZombie || n.startsWith("skeleton") && e instanceof net.minecraft.entity.monster.AbstractSkeleton || n.equals("animal") && e instanceof EntityAnimal;
    }
    static Entity near(Mind m, String name, double r, Predicate<Entity> also) {
        Entity best = null; double low = r * r;
        for (Entity e : m.npc.world.getEntitiesWithinAABB(Entity.class, m.npc.getEntityBoundingBox().grow(r, 24, r))) { if (e != m.npc && e.isEntityAlive() && called(e, name) && (also == null || also.test(e)) && e.getDistanceSq(m.npc) < low) { low = e.getDistanceSq(m.npc); best = e; } }
        return best;
    }

    /** Beasts and monsters. People are a matter for a fight, not for a chore. */
    private static final class Kill extends Said {
        private final String kind; private final boolean monsters; private final int n; private final boolean lord; private EntityLivingBase prey; private int down, since; private final int kills; private boolean gleaned; private BlockPos fell;
        Kill(Mind m, String kind, boolean monsters, int n, boolean lord) { kills = m.fight.kills; this.kind = kind; this.monsters = monsters; this.n = n; this.lord = lord; }
        @Override String text() { return "lovim " + kind; }
        private boolean fits(Mind m, Entity e) {
            if (!(e instanceof EntityLivingBase) || e instanceof EntityNPCInterface || e instanceof net.minecraft.entity.player.EntityPlayer || m.fight.hopeless(e)) { return false; }
            if (!lord && !(e instanceof IMob) && (e instanceof AbstractHorse && ((AbstractHorse) e).isTame() || e instanceof net.minecraft.entity.passive.EntityTameable && ((net.minecraft.entity.passive.EntityTameable) e).isTamed() || e.hasCustomName())) { return false; }
            return monsters ? e instanceof IMob : called(e, kind);
        }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (prey != null && (prey.isDead || prey.getHealth() <= 0)) { down++; fell = new BlockPos(prey); prey = null; m.fight.leave(); }
            if (prey != null && since++ > 900) { m.fight.drop(); m.fight.leave(); prey = null; }
            if (prey == null) {
                if (down < n) { double low = 64 * 64; for (Entity e : m.npc.world.getEntitiesWithinAABB(EntityLivingBase.class, m.npc.getEntityBoundingBox().grow(64, 24, 64))) { if (fits(m, e) && ((EntityLivingBase) e).isEntityAlive() && e.getDistanceSq(m.npc) < low) { low = e.getDistanceSq(m.npc); prey = (EntityLivingBase) e; } } since = 0; }
                if (prey == null) {
                    if (down > 0 && !gleaned) { gleaned = true; return begin(new Glean(12)); }
                    if (monsters && !m.fight.busy()) { said = Math.max(down, m.fight.kills - kills) + " killed by you, none is left within 64 blocks"; return R.DONE; }
                    // Those that came at him first fell before he went looking for them.
                    if (down == 0 && m.fight.kills > kills) { down = m.fight.kills - kills; if (!gleaned) { gleaned = true; return begin(new Glean(12)); } }
                    said = down + " killed" + (down < n ? ", no more about" : "");
                    return down == 0 ? fail("no " + kind + " within 64 blocks that you could get at") : R.DONE;
                }
            }
            m.fight.hunt(prey);
            return R.RUN;
        }
        @Override void stop(Mind m) { super.stop(m); if (prey != null) { m.fight.leave(); } }
    }

    /** What lies about. */
    private static final class Glean extends Said {
        private final int r; private BlockPos middle; private int had = -1; private final java.util.Set<Integer> bad = new java.util.HashSet<Integer>();
        Glean(int r) { this.r = r; }
        @Override String text() { return "pobiram"; }
        @Override R tick(Mind m) {
            if (middle == null) { middle = m.feet(); had = total(m); }
            if (age < 12) { return R.RUN; }
            EntityItem best = null; double low = Double.MAX_VALUE;
            for (EntityItem e : m.npc.world.getEntitiesWithinAABB(EntityItem.class, new AxisAlignedBB(middle).grow(r, 6, r))) { if (!e.isDead && !bad.contains(e.getEntityId()) && e.getDistanceSq(m.npc) < low) { low = e.getDistanceSq(m.npc); best = e; } }
            if (best == null || age > 1200) { said = Math.max(0, total(m) - had) + " things picked up"; return R.DONE; }
            Body.Way w = m.body.near(new BlockPos(best), 0);
            if (w == Body.Way.FAILED) { bad.add(best.getEntityId()); m.body.halt(); }
            else if (w == Body.Way.THERE && ++stood > 30) { bad.add(best.getEntityId()); stood = 0; }
            else if (w == Body.Way.MOVING) { stood = 0; }
            return R.RUN;
        }
        private int stood;
        private static int total(Mind m) { return m.pack.count(s -> !s.isEmpty()); }
    }

    /** A right click on a block. */
    private static final class Click extends Said {
        private final Predicate<ItemStack> what; private final BlockPos p; private int fails;
        Click(Predicate<ItemStack> what, BlockPos p) { this.what = what; this.p = p; }
        @Override String text() { return "nekaj delam"; }
        @Override R tick(Mind m) {
            if (!m.npc.world.isBlockLoaded(p) || p.distanceSq(m.feet()) > FAR * FAR) { return fail("that is too far"); }
            if (!reach(m, p)) { if (m.body.nextTo(p) == Body.Way.FAILED && ++fails > 3) { return fail("cannot get there"); } return age > 1800 ? fail("cannot get there") : R.RUN; }
            m.body.halt();
            m.hands.look(p);
            int i = what == null ? -1 : m.pack.slot(what);
            if (what != null && i < 0) { return fail("you have none of it"); }
            return m.hands.apply(i, p, null) ? R.DONE : fail("nothing happened");
        }
    }

    /** A right click on somebody: shears on sheep, a bucket on a cow, wheat for the cattle. Each beast once. */
    private static final class Tend extends Said {
        private final Predicate<ItemStack> what; private final String kind; private final int n; private int done, wait; private final java.util.Set<Integer> had = new java.util.HashSet<Integer>(); private boolean gleaned;
        Tend(Predicate<ItemStack> what, String kind, int n) { this.what = what; this.kind = kind; this.n = n; }
        @Override String text() { return "pri " + kind; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (wait-- > 0) { return R.RUN; }
            Entity e = done >= n ? null : near(m, kind, 48, x -> !had.contains(x.getEntityId()));
            int i = what == null ? -1 : m.pack.slot(what);
            if (e != null && what != null && i < 0) { if (done == 0) { return fail("you have none of it"); } e = null; }
            if (e == null || age > 2400) {
                if (done > 0 && !gleaned) { gleaned = true; return begin(new Glean(8)); }
                said = done + " served";
                return done == 0 ? fail(had.isEmpty() ? "no " + kind + " near" : "nothing happened with any of them") : R.DONE;
            }
            if (m.npc.getDistanceSq(e) > 6.5) { BlockPos p = new BlockPos(e); if (m.body.near(p, 1) == Body.Way.FAILED) { had.add(e.getEntityId()); } return R.RUN; }
            m.body.halt();
            m.hands.look(e.posX, e.posY + e.height * 0.6, e.posZ);
            had.add(e.getEntityId());
            if (m.hands.apply(i, new BlockPos(e), e)) { done++; }
            wait = 12;
            return R.RUN;
        }
    }

    /** Into the saddle of a horse, a boat or whatever carries him. */
    private static final class Mount extends Said {
        private final String kind; private Entity e; private int fails;
        Mount(String kind) { this.kind = kind; }
        @Override String text() { return "sedam na " + kind; }
        @Override R tick(Mind m) {
            if (m.npc.isRiding()) { said = "you ride " + m.npc.getRidingEntity().getName(); return R.DONE; }
            if (e == null || !e.isEntityAlive() || e.isBeingRidden()) {
                e = near(m, kind, 48, x -> !x.isBeingRidden() && (x instanceof AbstractHorse && ((AbstractHorse) x).isTame() || x instanceof net.minecraft.entity.item.EntityBoat || x instanceof net.minecraft.entity.item.EntityMinecart));
                if (e == null) { return fail("no free, tame " + kind + " near"); }
            }
            if (m.npc.getDistanceSq(e) > 7) { if (m.body.near(new BlockPos(e), 1) == Body.Way.FAILED && ++fails > 3) { return fail("cannot get to it"); } return age > 1200 ? fail("cannot get to it") : R.RUN; }
            m.body.halt();
            if (e instanceof AbstractHorse) {
                AbstractHorse h = (AbstractHorse) e;
                if (!h.isHorseSaddled() && m.pack.has(s -> s.getItem() == Items.SADDLE)) { m.pack.takeOne(s -> s.getItem() == Items.SADDLE); h.replaceItemInInventory(400, new ItemStack(Items.SADDLE)); }
                if (!m.saddle.adopt(h)) { return fail("it does not let you up" + (h.isHorseSaddled() ? "" : "; it has no saddle")); }
            } else if (!m.npc.startRiding(e, true)) { return fail("you cannot get in"); }
            return R.RUN;
        }
    }
    private static final class Off extends Said {
        @Override String text() { return "razjaham"; }
        @Override R tick(Mind m) { if (!m.npc.isRiding()) { return R.DONE; } if (m.saddle.mounted()) { m.saddle.leave(); } else { m.npc.dismountRidingEntity(); } return age > 40 ? fail("you cannot get off here") : R.RUN; }
    }

    /** To bed; he sleeps till morning or till somebody wants him. */
    private static final class Bed extends Said {
        private BlockPos p; private int fails;
        Bed(BlockPos p) { this.p = p; }
        @Override String text() { return "grem spat"; }
        @Override R tick(Mind m) {
            World w = m.npc.world;
            if (p == null || !(m.at(p).getBlock() instanceof BlockBed)) {
                BlockPos from = p == null ? m.feet() : p; int r = p == null ? 24 : 3; double low = Double.MAX_VALUE; BlockPos best = null;
                for (BlockPos q : BlockPos.getAllInBox(from.add(-r, -6, -r), from.add(r, 6, r))) { if (w.isBlockLoaded(q) && w.getBlockState(q).getBlock() instanceof BlockBed && q.distanceSq(m.feet()) < low) { low = q.distanceSq(m.feet()); best = q; } }
                if (best == null) { return fail("there is no bed near"); }
                p = best;
            }
            IBlockState s = m.at(p);
            if (s.getValue(BlockBed.PART) == BlockBed.EnumPartType.HEAD) { BlockPos foot = p.offset(s.getValue(BlockBed.FACING).getOpposite()); if (m.at(foot).getBlock() instanceof BlockBed) { p = foot; s = m.at(p); } }
            if (m.npc.getDistanceSqToCenter(p) > 6) { if (m.body.nextTo(p) == Body.Way.FAILED && ++fails > 3) { return fail("cannot get to the bed"); } return age > 1200 ? fail("cannot get to the bed") : R.RUN; }
            m.body.halt();
            m.puppet().lie(p, s.getValue(BlockBed.FACING).getHorizontalAngle());
            said = "you lie in bed and fall asleep now; no word more, call quiet";
            return R.DONE;
        }
    }
}
