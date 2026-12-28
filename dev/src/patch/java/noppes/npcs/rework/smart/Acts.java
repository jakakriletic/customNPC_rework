package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;

/** Small acts everything else is made of. */
final class Acts {
    private Acts() { }

    /** To a place, within r blocks. Tries a few times from other sides. */
    static final class Go extends Act {
        private final BlockPos to;
        private final int r;
        private int fails;
        Go(BlockPos to, int r) { this.to = to; this.r = r; }
        @Override String text() { return "grem na " + to.getX() + " " + to.getY() + " " + to.getZ(); }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            double d = Math.sqrt(m.npc.getDistanceSqToCenter(to));
            // Far away only the direction counts; the height comes when the land is there.
            Body.Way w = d > 90 || !m.npc.world.isBlockLoaded(to) && m.npc.dimension != -1 ? m.body.column(to.getX(), to.getZ(), 40) : m.body.near(to, r);
            if (w == Body.Way.MOVING) { return R.RUN; }
            if (w == Body.Way.THERE) { return d > r + 3 ? R.RUN : R.DONE; }
            if (++fails > 6) { return fail("no way to " + to); }
            return begin(new Wander(14));
        }
    }

    /** Some steps to somewhere else, to get out of whatever did not work. */
    static final class Wander extends Act {
        private final int far;
        private BlockPos to;
        private int tries;
        Wander(int far) { this.far = far; }
        @Override String text() { return "iščem drugo pot"; }
        @Override R tick(Mind m) {
            if (to == null) {
                double a = m.npc.getRNG().nextDouble() * Math.PI * 2;
                to = new BlockPos(m.npc.posX + Math.cos(a) * far, m.npc.posY, m.npc.posZ + Math.sin(a) * far);
            }
            Body.Way w = m.body.column(to.getX(), to.getZ(), 3);
            if (w == Body.Way.MOVING && age < 500) { return R.RUN; }
            if (w == Body.Way.FAILED && ++tries < 4) { to = null; return m.body.why.startsWith("stalled") || m.npc.isInWater() || !Places.stands(m.npc.world, m.feet()) ? begin(new Clamber()) : R.RUN; }
            return R.DONE;
        }
    }

    /** Out of a pit or a pool with his own hands: a step in the wall, and up. */
    static final class Clamber extends Act {
        private BlockPos f;
        private net.minecraft.util.EnumFacing d;
        @Override String text() { return "plezam ven"; }
        @Override R tick(Mind m) {
            if (age > 300) { return R.DONE; }
            net.minecraft.world.World w = m.npc.world;
            if (d == null) {
                f = m.feet();
                int from = m.npc.getRNG().nextInt(4);
                double low = 1e9;
                for (int i = 0; i < 4; i++) {
                    net.minecraft.util.EnumFacing x = net.minecraft.util.EnumFacing.getHorizontal(from + i);
                    double k = 0;
                    for (BlockPos p : new BlockPos[] {f.offset(x).up(), f.offset(x).up(2), f.up(2)}) { if (!Places.free(w, p)) { k += m.at(p).getMaterial().isLiquid() ? 50 : m.rules.mayBreak(p, m.at(p)) ? 1 : 500; } }
                    if (Places.free(w, f.offset(x)) && !Places.floor(w, f.offset(x).down())) { k += 20; }
                    if (k < low) { low = k; d = x; }
                }
                if (low >= 500) { return R.DONE; }
            }
            boolean step = !Places.free(w, f.offset(d));
            for (BlockPos p : step ? new BlockPos[] {f.up(2), f.offset(d).up(), f.offset(d).up(2)} : new BlockPos[] {f.offset(d).up()}) {
                if (!Places.free(w, p) && !m.at(p).getMaterial().isLiquid()) { m.hands.digTo(p); return R.RUN; }
            }
            BlockPos to = f.offset(d);
            if (m.npc.onGround && m.npc.getDistanceSq(to.getX() + 0.5, m.npc.posY, to.getZ() + 0.5) < 0.3) { return R.DONE; }
            m.npc.rotationYaw = m.npc.rotationYawHead = d.getHorizontalAngle();
            m.body.keys(1, 0, false);
            if (m.npc.onGround && step || m.npc.isInWater()) { m.npc.getJumpHelper().setJumping(); }
            return R.RUN;
        }
    }

    /** Up to the daylight. */
    static final class Surface extends Act {
        private int fails;
        private BlockPos to;
        @Override String text() { return "grem na površje"; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (m.npc.world.canSeeSky(m.feet().up()) || m.npc.posY >= 62) { return R.DONE; }
            if (to == null) { to = Places.surface(m.npc.world, (int) m.npc.posX + m.npc.getRNG().nextInt(17) - 8, (int) m.npc.posZ + m.npc.getRNG().nextInt(17) - 8); }
            Body.Way w = m.body.near(to, 2);
            if (w == Body.Way.MOVING) { return R.RUN; }
            if (w == Body.Way.THERE) { return R.DONE; }
            to = null;
            return ++fails > 5 ? fail("cannot get up") : begin(new Wander(12));
        }
    }

    /** One leg into land where the wanted thing may be. He looks at the land ahead and keeps out of the sea. */
    static final class Explore extends Act {
        private static final double LEG = 56;
        private final String what;
        private BlockPos to;
        private int fails;
        Explore(String what) { this.what = what; }
        @Override String text() { return "raziskujem (" + what.replace("minecraft:", "") + ")"; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (to == null) {
                if (m.npc.world.provider.isSurfaceWorld() && m.npc.posY < 56 && !m.npc.world.canSeeSky(m.feet()) && fails == 0) { fails++; return begin(new Surface()); }
                double best = -1e9, dir = m.heading;
                // Not to the end of the world for a feather: beyond this he turns back towards his own.
                BlockPos home = m.team.base != null && m.team.baseDim == m.npc.dimension ? m.team.base : m.npc.world.provider.isSurfaceWorld() ? new BlockPos(m.npc.getStartXPos(), m.npc.getStartYPos(), m.npc.getStartZPos()) : null;
                double hx = home == null ? 0 : home.getX() - m.npc.posX, hz = home == null ? 0 : home.getZ() - m.npc.posZ, far = Math.sqrt(hx * hx + hz * hz);
                if (far > 420) { m.heading = Math.atan2(hz, hx) + (m.npc.getRNG().nextDouble() - 0.5) * 1.6; }
                for (int i = -3; i <= 3; i++) {
                    double a = m.heading + i * 0.5, s = -Math.abs(i) * 0.7 + m.npc.getRNG().nextDouble();
                    for (int k = 1; k <= 3; k++) { s += worth(m.npc.world.getBiomeProvider().getBiome(new BlockPos(m.npc.posX + Math.cos(a) * LEG * k, 64, m.npc.posZ + Math.sin(a) * LEG * k)), what) / k; }
                    if (s > best) { best = s; dir = a; }
                }
                m.heading = dir;
                to = new BlockPos(m.npc.posX + Math.cos(dir) * LEG, 64, m.npc.posZ + Math.sin(dir) * LEG);
            }
            Body.Way w = m.body.column(to.getX(), to.getZ(), 6);
            if (w == Body.Way.MOVING && age < 2400) { return R.RUN; }
            if (w == Body.Way.FAILED) { m.heading += 1.3 + m.npc.getRNG().nextDouble(); to = null; if (++fails > 5) { return fail("no way on from here"); } return R.RUN; }
            return R.DONE;
        }

        private static double worth(Biome b, String what) {
            if (BiomeDictionary.hasType(b, BiomeDictionary.Type.OCEAN)) { return -9; }
            if (b == Biomes.HELL || b == Biomes.SKY) { return 0; }
            double s = BiomeDictionary.hasType(b, BiomeDictionary.Type.MOUNTAIN) ? -0.7 : 0;
            if (what.equals("log") && BiomeDictionary.hasType(b, BiomeDictionary.Type.FOREST)) { s += 3; }
            if (what.equals("log") && BiomeDictionary.hasType(b, BiomeDictionary.Type.SANDY)) { s -= 3; }
            if ((what.equals("rawmeat") || what.contains("feather") || what.contains("leather") || what.equals("wool")) && BiomeDictionary.hasType(b, BiomeDictionary.Type.PLAINS)) { s += 1.5; }
            if ((what.equals("rawmeat")) && BiomeDictionary.hasType(b, BiomeDictionary.Type.SANDY)) { s -= 2; }
            return s;
        }
    }

    /** Takes a block he put down along again. */
    static final class TakeUp extends Act {
        private final BlockPos p;
        TakeUp(BlockPos p) { this.p = p; }
        @Override String text() { return "pospravljam"; }
        @Override R tick(Mind m) {
            if (age > 300 || m.npc.world.isAirBlock(p) || m.team.base != null && m.team.baseDim == m.npc.dimension && m.team.base.distanceSq(p) < 100) { return R.DONE; }
            if (m.hands.distance(p) > Hands.REACH) { return m.body.nextTo(p) == Body.Way.MOVING ? R.RUN : R.DONE; }
            if (m.body.moving()) { m.body.halt(); }
            return m.hands.dig(p) ? R.DONE : R.RUN;
        }
    }

    /** Digs one block away, wherever it is. */
    static final class Remove extends Act {
        private final BlockPos p;
        private int fails, still;
        private boolean loose;
        private double x, y, z;
        /** The next step up; it stands till he is there, for in water he bobs up and down. */
        private BlockPos aim;
        Remove(BlockPos p) { this.p = p; }
        @Override String text() { return "podiram"; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (m.at(p).getMaterial() == net.minecraft.block.material.Material.AIR) { return R.DONE; }
            if (age > 2400) { return fail("too long"); }
            if (m.hands.distance(p) <= Hands.REACH) { if (m.body.moving()) { m.body.halt(); } if (m.hands.digTo(p)) { return R.DONE; } if (m.hands.walled) { m.ban(p, 2400); return fail("walled in"); } return R.RUN; }
            // High up on a pillar there is no place beside it: near enough will do.
            if (m.npc.getDistanceSq(x, y, z) > 0.04) { still = 0; } else if (++still > 60) { still = -200; loose = !loose; m.body.halt(); return R.RUN; }
            x = m.npc.posX; y = m.npc.posY; z = m.npc.posZ;
            // Up a tower step by step, as when building one.
            int up = p.getY() - m.feet().getY();
            if (aim == null && up > 4) { aim = new BlockPos(p.getX(), m.feet().getY() + 4, p.getZ()); }
            Body.Way w = aim != null ? m.body.near(aim, 3) : loose ? m.body.near(p, 3) : m.body.nextTo(p);
            if (aim != null) { if (w != Body.Way.MOVING) { aim = null; m.body.halt(); if (w == Body.Way.FAILED && ++fails > 6) { return fail("cannot get up there"); } } return R.RUN; }
            if (loose && w == Body.Way.THERE) { loose = false; }
            if (w == Body.Way.FAILED) { loose = !loose; return ++fails > 3 ? fail("cannot reach it") : loose ? R.RUN : begin(new Wander(6)); }
            return R.RUN;
        }
    }

    /** A plan of blocks: each cell a kind of block, or air. Lowest first, one block at a time, with what he carries. */
    static class Build extends Act {
        /** What belongs into a cell. */
        static final class Cell {
            final Predicate<ItemStack> item;
            final Predicate<IBlockState> right;
            Cell(Predicate<ItemStack> item, Predicate<IBlockState> right) { this.item = item; this.right = right; }
        }
        static final Cell AIR = new Cell(null, s -> !s.getMaterial().blocksMovement() && !s.getMaterial().isLiquid() || s.getBlock() instanceof net.minecraft.block.BlockDoor);
        static Cell of(Block b) { final Item i = Item.getItemFromBlock(b); return new Cell(s -> s.getItem() == i, s -> s.getBlock() == b); }
        /** Any solid cheap block. */
        static final Cell WALL = new Cell(s -> Know.filler(s) || Know.thing("planks").test(s), s -> s.isOpaqueCube());

        /** No failure, only a reason to fetch more. */
        static final String SHORT = "ran out of material";
        private final String name;
        private final LinkedHashMap<BlockPos, Cell> plan;
        private final Map<BlockPos, Integer> tries = new HashMap<BlockPos, Integer>();
        private BlockPos now;
        private int wait, walkFails;
        int left;

        Build(String name, LinkedHashMap<BlockPos, Cell> plan) { this.name = name; this.plan = plan; }
        @Override String text() { return "gradim " + name + (now == null ? " (" + left + ")" : " (" + left + ": " + now.getX() + " " + now.getY() + " " + now.getZ() + ")"); }

        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (last == R.FAIL) { return fail(lastWhy); }
            if (wait > 0) { wait--; return R.RUN; }
            if (now == null) {
                left = 0;
                boolean lacks = false;
                Map<Cell, Boolean> have = new java.util.IdentityHashMap<Cell, Boolean>();
                for (Map.Entry<BlockPos, Cell> e : plan.entrySet()) {
                    Integer t = tries.get(e.getKey());
                    if (e.getValue().right.test(m.at(e.getKey())) || t != null && t > 5) { continue; }
                    left++;
                    if (now != null || m.team.taken(e.getKey(), m)) { continue; }
                    Cell c = e.getValue();
                    if (c.item != null) {
                        Boolean h = have.get(c);
                        if (h == null) { have.put(c, h = m.pack.has(c.item)); }
                        if (!h) { lacks |= c == WALL || m == m.team.leader(); continue; }
                    }
                    now = e.getKey();
                }
                if (left == 0) { return R.DONE; }
                if (now == null && lacks) { return fail(SHORT); }
                if (now == null) { wait = 20; return R.RUN; }
                m.team.claim(now, m);
            }
            Cell c = plan.get(now);
            if (c.right.test(m.at(now))) { now = null; return R.RUN; }
            if (m.hands.distance(now) > Hands.REACH || !m.npc.onGround && !m.npc.isInWater()) {
                Body.Way w = m.body.near(now, 3);
                if (w == Body.Way.FAILED) { again(); if (++walkFails > 25) { return fail("cannot reach the site"); } return begin(new Wander(5)); }
                if (w == Body.Way.THERE && m.hands.distance(now) > Hands.REACH) { if (m.body.nextTo(now) != Body.Way.MOVING) { again(); } }
                return R.RUN;
            }
            if (m.body.moving()) { m.body.halt(); }
            IBlockState at = m.at(now);
            if (c.item == null || !at.getBlock().isReplaceable(m.npc.world, now)) {
                if (at.getMaterial().isLiquid()) { m.hands.place(now, Know::filler); again(); return R.RUN; }
                if (!m.rules.mayBreak(now, at) && !(at.getBlock() instanceof net.minecraft.block.BlockLog && GetItem.Mine.tree(m, now))) { tries.put(now, 99); now = null; return R.RUN; }
                if (m.hands.digTo(now)) { if (c.item == null) { now = null; } }
                return R.RUN;
            }
            if (!m.pack.has(c.item)) { now = null; return R.RUN; }
            if (m.npc.getEntityBoundingBox().intersects(new net.minecraft.util.math.AxisAlignedBB(now))) { return begin(new StepOff(now)); }
            if (m.hands.place(now, c.item)) { now = null; wait = 3; } else { again(); wait = 10; }
            return R.RUN;
        }

        private void again() { Integer t = tries.get(now); tries.put(now, t == null ? 1 : t + 1); now = null; }
    }

    /** Out of a cell something has to stand in. */
    static final class StepOff extends Act {
        private final BlockPos p;
        StepOff(BlockPos p) { this.p = p; }
        @Override String text() { return "se umaknem"; }
        @Override R tick(Mind m) { return m.body.away(2.2, "off" + p.toLong(), p) == Body.Way.MOVING && age < 100 ? R.RUN : R.DONE; }
    }

    /** Puts what he does not need into a chest of the team. */
    static final class Store extends Act {
        private final BlockPos chest;
        private final Predicate<ItemStack> what;
        Store(BlockPos chest, Predicate<ItemStack> what) { this.chest = chest; this.what = what; }
        @Override String text() { return "spravljam v skrinjo"; }
        @Override R tick(Mind m) {
            if (m.hands.distance(chest) > Hands.REACH) { return m.body.nextTo(chest) == Body.Way.FAILED ? fail("cannot reach the chest") : R.RUN; }
            m.body.halt();
            IInventory inv = open(m, chest);
            if (inv == null) { m.team.chests.remove(chest.toLong()); return fail("the chest is gone"); }
            for (int i = 0; i < m.pack.getSlots(); i++) {
                ItemStack s = m.pack.getStackInSlot(i);
                if (!s.isEmpty() && what.test(s)) { m.pack.setStackInSlot(i, net.minecraftforge.items.ItemHandlerHelper.insertItem(new net.minecraftforge.items.wrapper.InvWrapper(inv), s.copy(), false)); }
            }
            count(m, chest, inv);
            m.npc.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
            return R.DONE;
        }
    }

    private static IInventory open(Mind m, BlockPos p) {
        TileEntity t = m.npc.world.getTileEntity(p);
        if (!(t instanceof TileEntityChest)) { return null; }
        m.npc.world.playSound(null, p, net.minecraft.init.SoundEvents.BLOCK_CHEST_OPEN, net.minecraft.util.SoundCategory.BLOCKS, 0.4F, 1);
        return (TileEntityChest) t;
    }

    private static void count(Mind m, BlockPos p, IInventory inv) {
        Map<String, Integer> c = new HashMap<String, Integer>();
        for (int i = 0; i < inv.getSizeInventory(); i++) { ItemStack s = inv.getStackInSlot(i); if (!s.isEmpty()) { Integer k = c.get(Know.name(s)); c.put(Know.name(s), (k == null ? 0 : k) + s.getCount()); } }
        m.team.chests.put(p.toLong(), c);
        Teams.dirty();
    }

    static final class Fetch extends Act {
        private final BlockPos chest;
        private final Know.Thing t;
        private final int n;
        Fetch(BlockPos chest, Know.Thing t, int n) { this.chest = chest; this.t = t; this.n = n; }
        @Override String text() { return "jemljem iz skrinje"; }

        /** The nearest team chest that has some of it, if it is worth the walk. */
        static BlockPos where(Mind m, Know.Thing t) {
            if (m.team.base == null || m.team.baseDim != m.npc.dimension || m.team.base.distanceSq(m.feet()) > 80 * 80) { return null; }
            for (Map.Entry<Long, Map<String, Integer>> e : m.team.chests.entrySet()) {
                for (String name : e.getValue().keySet()) {
                    Item i = Item.REGISTRY.getObject(new net.minecraft.util.ResourceLocation(name));
                    if (i != null && t.test(new ItemStack(i))) { return BlockPos.fromLong(e.getKey()); }
                }
            }
            return null;
        }

        @Override R tick(Mind m) {
            if (m.hands.distance(chest) > Hands.REACH) { return m.body.nextTo(chest) == Body.Way.FAILED ? fail("cannot reach the chest") : R.RUN; }
            m.body.halt();
            IInventory inv = open(m, chest);
            if (inv == null) { m.team.chests.remove(chest.toLong()); return fail("the chest is gone"); }
            int left = n;
            for (int i = 0; i < inv.getSizeInventory() && left > 0; i++) {
                ItemStack s = inv.getStackInSlot(i);
                if (!t.test(s)) { continue; }
                ItemStack got = inv.decrStackSize(i, Math.min(left, s.getCount()));
                left -= got.getCount();
                m.keep(got);
            }
            count(m, chest, inv);
            return R.DONE;
        }
    }

    /** Gives things to a friend: goes to him and throws them over. */
    static final class Give extends Act {
        private final Mind to;
        private final Predicate<ItemStack> what;
        private final int keep;
        Give(Mind to, Predicate<ItemStack> what, int keep) { this.to = to; this.what = what; this.keep = keep; }
        @Override String text() { return "nesem prijatelju " + to.npc.getName(); }
        @Override R tick(Mind m) {
            if (to.npc.isDead || to.npc.world != m.npc.world || age > 3600) { return fail("friend is gone"); }
            if (m.pack.count(what) <= keep) { return R.DONE; }
            if (m.npc.getDistanceSq(to.npc) > 9) { BlockPos p = new BlockPos(to.npc); return m.body.near(new BlockPos(p.getX() & ~1, p.getY(), p.getZ() & ~1), 2) == Body.Way.FAILED && age > 600 ? fail("cannot reach him") : R.RUN; }
            m.body.halt();
            // Hand to hand, so nothing rolls into the lava.
            for (ItemStack s : m.pack.take(what, m.pack.count(what) - keep)) { to.keep(s); }
            m.hands.look(to.npc.posX, to.npc.posY + 1.4, to.npc.posZ);
            m.npc.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
            m.npc.world.playSound(null, to.npc.posX, to.npc.posY, to.npc.posZ, net.minecraft.init.SoundEvents.ENTITY_ITEM_PICKUP, net.minecraft.util.SoundCategory.PLAYERS, 0.4F, 1);
            m.talk.on("give", to.npc.getName());
            return R.DONE;
        }
    }

    /** Stands and does nothing, on purpose. */
    static final class Wait extends Act implements Mind.Patient {
        private final int ticks;
        private final String text;
        Wait(int ticks, String text) { this.ticks = ticks; this.text = text; }
        @Override String text() { return text; }
        @Override R tick(Mind m) { return age > ticks ? R.DONE : R.RUN; }
    }

    /** After a death: back for his things while they still lie there. */
    static final class Grave extends Act {
        @Override String text() { return "grem po svoje stvari"; }
        @Override R tick(Mind m) {
            if (m.grave == null || m.graveDim != m.npc.dimension || age > 3000) { m.grave = null; return R.DONE; }
            if (m.npc.getDistanceSqToCenter(m.grave) > 9) { if (m.body.near(m.grave, 1) == Body.Way.FAILED) { m.grave = null; return fail("cannot get back there"); } return R.RUN; }
            for (EntityItem e : m.npc.world.getEntitiesWithinAABB(EntityItem.class, m.npc.getEntityBoundingBox().grow(5, 3, 5))) { if (!e.isDead && m.body.near(new BlockPos(e), 0) == Body.Way.MOVING) { return R.RUN; } }
            m.grave = null;
            return R.DONE;
        }
    }

    /** Food for so many points of hunger; meat is cooked when there is something to cook with. */
    static final class Food extends Act {
        private final int points;
        private int fails;
        Food(int points) { this.points = points; }
        @Override String text() { return "hrana"; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (last == R.FAIL) { last = R.DONE; if (++fails > 3) { return fail(lastWhy); } }
            Know.Thing raw = Know.thing("rawmeat");
            int have = m.pack.count(raw::test);
            if (have > 0 && m.pack.food() + have * 5 >= points && m.pack.pickTier() >= 0) {
                ItemStack s = m.pack.find(raw::test);
                Item done = net.minecraft.item.crafting.FurnaceRecipes.instance().getSmeltingResult(s).getItem();
                Know.Thing t = Know.of(done);
                int same = m.pack.count(x -> x.getItem() == s.getItem());
                if (fails < 2) { return begin(new GetItem.Smelt(s.getItem(), -1, t, m.pack.count(t::test) + same)); }
            }
            if (m.pack.food() >= points) { return R.DONE; }
            return begin(new GetItem("rawmeat", have + 3));
        }
    }

    /** With a friend, a player or anyone. */
    static final class Follow extends Act {
        private final String who;
        private boolean walks;
        Follow(String who) { this.who = who; }
        @Override String text() { return "sledim " + who; }
        @Override R tick(Mind m) {
            Entity e = Goals.find(m, who);
            if (e == null) { return age > 200 ? fail(who + " ni tu") : R.RUN; }
            double d = m.npc.getDistance(e);
            if (e instanceof EntityLivingBase) {
                EntityLivingBase foe = ((EntityLivingBase) e).getLastAttackedEntity(), by = ((EntityLivingBase) e).getRevengeTarget();
                for (EntityLivingBase x : new EntityLivingBase[] {by, foe}) { if (x != null && x != m.npc && x.isEntityAlive() && x.world == m.npc.world && m.npc.getDistanceSq(x) < 400 && !(x instanceof noppes.npcs.entity.EntityNPCInterface && Teams.friends(m.npc, (noppes.npcs.entity.EntityNPCInterface) x))) { m.fight.hunt(x); } }
            }
            boolean soul = !m.role().soul.isEmpty(), calm = soul && m.role().temper < 2;
            // Not at his heels: he sets off when the other is some steps away, and strolls as long as nobody runs.
            if (calm && !walks && d < 7.5) { if ((m.npc.ticksExisted + m.npc.getEntityId() * 31) % 220 < 80) { m.hands.look(e.posX, e.posY + 1.5, e.posZ); } age = 0; return R.RUN; }
            walks = d > (calm ? 4 : 5);
            if (calm && d < 9 && !e.isSprinting()) { m.body.easy(); } else if (e.isSprinting() || d > 24) { m.body.haste(); }
            if (d > (calm ? 4 : 5)) { BlockPos p = new BlockPos(e); m.body.near(d > 16 ? new BlockPos(p.getX() & ~3, p.getY(), p.getZ() & ~3) : p, 3); }
            else { m.hands.look(e.posX, e.posY + 1.5, e.posZ); }
            age = 0;
            return R.RUN;
        }
    }

    /** Stays around a place and fights what comes. */
    static final class Guard extends Act implements Mind.Patient {
        private final BlockPos p;
        private BlockPos step;
        private int rest;
        Guard(BlockPos p) { this.p = p; }
        @Override String text() { return "varujem"; }
        @Override R tick(Mind m) {
            for (EntityLivingBase e : m.npc.world.getEntitiesWithinAABB(EntityLivingBase.class, new net.minecraft.util.math.AxisAlignedBB(p).grow(20, 8, 20))) { if (e instanceof net.minecraft.entity.monster.IMob && e.isEntityAlive() && m.hands.sees(e) && !(e instanceof net.minecraft.entity.monster.EntityEnderman)) { m.fight.hunt(e); return R.RUN; } }
            if (rest-- > 0) { return R.RUN; }
            if (step == null) { step = Places.stand(m.npc.world, p.add(m.npc.getRNG().nextInt(17) - 8, 0, m.npc.getRNG().nextInt(17) - 8), 3); if (step == null) { step = p; } }
            if (m.body.near(step, 1) != Body.Way.MOVING) { step = null; rest = 60 + m.npc.getRNG().nextInt(140); }
            return R.RUN;
        }
    }

}
