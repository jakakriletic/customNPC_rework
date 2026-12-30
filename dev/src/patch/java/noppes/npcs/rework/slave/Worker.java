package noppes.npcs.rework.slave;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;

/** One slave at work: what the foreman gave him, what he carries and what his hands do. */
final class Worker {
    enum Job { REST, BUILD, MINE, WOOD, HERD, FARM }

    private static final int LOAD = 64, BAG = 224;

    final EntityNPCInterface npc;
    final Crew crew;
    final RoleSlave role;
    final Walker walker;
    /** Null while he follows, stays or is not at work. */
    Job job;
    Site site;
    Site.Op op;
    Woods.Tree tree;
    Mine.Task task;
    /** M47: his work among beasts and on the field, null until he has some. */
    Husbandry farm;
    private final List<ItemStack> goods = new ArrayList<ItemStack>();
    private int goodsCount, load, cool, failures, waits, noChest;
    private double breath;
    private BlockPos digs, aside;
    private Site asideOf;
    private double dug;
    private final List<BlockPos> fall = new ArrayList<BlockPos>();
    private int asideFor, felled, chops, restless, stuckTicks;
    private BlockPos rest;
    String doing = "";

    Worker(EntityNPCInterface npc, Crew crew, RoleSlave role) { this.npc = npc; this.crew = crew; this.role = role; this.walker = new Walker(this); }

    static Worker of(Entity e) { return e instanceof EntityNPCInterface && ((EntityNPCInterface) e).roleInterface instanceof RoleSlave ? ((RoleSlave) ((EntityNPCInterface) e).roleInterface).worker : null; }

    boolean alive() { return !npc.isDead && npc.isEntityAlive() && npc.world == crew.world(); }
    /** How fast the owner of the server wants them all. */
    double haste() { return MathHelper.clamp(CustomNpcs.RwSlavePace, 25, 400) / 100.0; }
    double pace() { return life == null ? haste() : haste() * life.pace(); }
    /** M28: his own life, null for one who only works. */
    private Life life;
    Life life() { return life; }
    boolean busyTree() { return felled > 0 || chops > 0; }
    boolean asideNow() { return asideFor > 0; }
    /** A place outside the mine, wherever he is now. */
    Walker.Go reach(BlockPos p, double r) { return leg(p, false, 0) ? Walker.Go.MOVING : walker.near(p, r, true); }
    private boolean human() {
        if (role.human && life == null) { life = new Life(this); life.read(role.lived); }
        else if (!role.human && life != null) { life.quit(); role.lived = life.write(); life = null; }
        return life != null;
    }
    void cool(double ticks) { if (life != null && npc.getRNG().nextInt(16) == 0) { ticks += 4 + npc.getRNG().nextInt(12); } breath += ticks / pace(); int n = (int) breath; cool += n; breath -= n; }

    // ---- hands

    void look(BlockPos p) {
        double dx = p.getX() + 0.5 - npc.posX, dy = p.getY() + 0.5 - (npc.posY + npc.getEyeHeight()), dz = p.getZ() + 0.5 - npc.posZ, flat = Math.sqrt(dx * dx + dz * dz);
        if (flat > 0.3) { npc.rotationYaw = npc.rotationYawHead = npc.renderYawOffset = (float) (MathHelper.atan2(dz, dx) * 57.29577951308232) - 90; }
        npc.rotationPitch = (float) -(MathHelper.atan2(dy, flat) * 57.29577951308232);
    }
    void swing() { npc.swingArm(EnumHand.MAIN_HAND); }
    void show(ItemStack s) {
        ItemStack now = npc.getHeldItemMainhand();
        if (s.isEmpty() ? now.isEmpty() : ItemStack.areItemsEqual(now, s)) { return; }
        ItemStack c = s.copy();
        if (!c.isEmpty()) { c.setCount(1); }
        npc.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, c);
    }
    void sound(BlockPos p, SoundType t, boolean place) { npc.world.playSound(null, p, place ? t.getPlaceSound() : t.getHitSound(), SoundCategory.BLOCKS, (t.getVolume() + 1) / (place ? 2F : 6F), t.getPitch() * (place ? 0.8F : 0.5F)); }

    private static final ItemStack PICK = new ItemStack(Items.IRON_PICKAXE), SPADE = new ItemStack(Items.IRON_SHOVEL), AXE = new ItemStack(Items.IRON_AXE);
    private static ItemStack tool(IBlockState s) {
        Material m = s.getMaterial();
        return m == Material.WOOD || m == Material.GOURD ? AXE : m == Material.GROUND || m == Material.GRASS || m == Material.SAND || m == Material.CLAY || m == Material.SNOW || m == Material.CRAFTED_SNOW ? SPADE : PICK;
    }

    /** Digs at a block; true when it is out. */
    boolean dig(BlockPos p) {
        World w = npc.world;
        IBlockState s = w.getBlockState(p);
        float hard = s.getBlockHardness(w, p);
        if (hard < 0) { return true; }
        if (!p.equals(digs)) { stopDig(); digs = p; dug = 0; }
        look(p);
        show(tool(s));
        double ticks = hard == 0 ? 1 : MathHelper.clamp(3 + hard * 3.6, 3, 40);
        dug += pace();
        if (npc.ticksExisted % 5 == 0 || dug <= pace()) { swing(); sound(p, s.getBlock().getSoundType(s, w, p, npc), false); }
        if (dug < ticks) { if (ticks > 5) { w.sendBlockBreakProgress(npc.getEntityId(), p, (int) (dug / ticks * 10)); } return false; }
        stopDig();
        if (!crew.may(p, s)) { return true; }
        out(p, s, true);
        cool(1);
        return true;
    }
    private void stopDig() { if (digs != null) { npc.world.sendBlockBreakProgress(npc.getEntityId(), digs, -1); digs = null; } }

    private void out(BlockPos p, IBlockState s, boolean loud) {
        World w = npc.world;
        NonNullList<ItemStack> drops = NonNullList.create();
        try { s.getBlock().getDrops(drops, w, p, s, 0); } catch (RuntimeException odd) { /* some mod wants a tile entity or a player */ }
        if (loud) { w.playEvent(2001, p, Block.getStateId(s)); }
        w.setBlockState(p, Blocks.AIR.getDefaultState(), 3);
        for (ItemStack d : drops) { get(d); }
    }
    void get(ItemStack d) {
        if (d.isEmpty()) { return; }
        goodsCount += d.getCount();
        for (ItemStack g : goods) { if (ItemStack.areItemsEqual(g, d) && ItemStack.areItemStackTagsEqual(g, d)) { g.grow(d.getCount()); return; } }
        goods.add(d.copy());
    }
    private void rescued() { deep = false; crew.rescued++; noppes.npcs.LogWriter.info("RWSLAVE rescue " + text()); }
    /** Adds the worth of what he carries. */
    void worth(int[] to) { for (ItemStack g : goods) { int[] v = Price.value(g); if (v != null) { to[v[0]] += v[1] * g.getCount(); } } }
    boolean full() { return goodsCount >= BAG; }
    /** M50: what he has goes to the chest before anything else. */
    void bring() { bringing = true; }
    private boolean bringing;

    /** Fells a tree he stands at: some blows with the axe, then it comes down from the top. */
    boolean fell(Woods.Tree t, boolean plant) {
        World w = npc.world;
        look(t.base.up());
        show(AXE);
        if (chops < 10 + Math.min(30, t.logs.size() * 1.5)) {
            chops++;
            cool(1);
            if (chops % 4 == 1) { swing(); IBlockState s = w.getBlockState(t.base); sound(t.base, SoundType.WOOD, false); w.playEvent(2001, t.base.up(), Block.getStateId(s)); }
            return false;
        }
        if (felled == 0) {
            if (!crew.may(t.base, w.getBlockState(t.base))) { chops = 0; crew.woods.gone(t); return true; }
            fall.clear();
            fall.addAll(t.leaves);
            fall.addAll(t.logs);
            fall.sort((a, b) -> Integer.compare(b.getY(), a.getY()));
            w.playSound(null, t.base, SoundEvents.ENTITY_ZOMBIE_BREAK_DOOR_WOOD, SoundCategory.BLOCKS, 0.25F, 0.6F);
        }
        for (int i = 0; i < 9 && felled < fall.size(); i++, felled++) { take(w, fall.get(felled), i == 0); }
        if (felled < fall.size()) { cool(1); return false; }
        felled = chops = 0;
        if (plant && t.sapling != null && w.isAirBlock(t.base) && !crew.covers(t.base.getX(), t.base.getZ(), 3)) {
            Block soil = w.getBlockState(t.base.down()).getBlock();
            if (soil == Blocks.DIRT || soil == Blocks.GRASS) { w.setBlockState(t.base, t.sapling, 3); }
        }
        crew.woods.gone(t);
        cool(4);
        return true;
    }
    private void take(World w, BlockPos p, boolean loud) {
        if (!w.isBlockLoaded(p)) { return; }
        IBlockState s = w.getBlockState(p);
        boolean wood = s.getBlock().isWood(w, p);
        if (!wood && s.getMaterial() != Material.LEAVES) { return; }
        if (loud) { w.playEvent(2001, p, Block.getStateId(s)); }
        w.setBlockState(p, Blocks.AIR.getDefaultState(), 2);
        if (wood) { get(new ItemStack(s.getBlock(), 1, s.getBlock().damageDropped(s))); crew.logs++; }
    }

    // ---- the day

    void drop() {
        if (op != null && site != null) { site.give(op); }
        op = null; site = null;
        if (tree != null) { tree.by = null; tree = null; }
        if (task != null) { task.by = null; task = null; }
        if (farm != null) { farm.drop(); }
        felled = chops = 0;
        stopDig();
    }

    void give(Job j) { if (job != j) { drop(); job = j; waits = 0; load = 0; rest = null; } }

    /** Out of a place where a wall is to be. */
    void aside(Site s) { if (!walker.moving() && asideFor <= 0) { asideFor = 60; aside = null; asideOf = s; if (op != null && site != null) { site.give(op); op = null; } } }

    long freightUntil;
    BlockPos freightGoal;
    java.util.UUID porterFor;

    void tick() {
        if (porterFor != null && npc.world.getTotalWorldTime() <= freightUntil) {
            npc.fallDistance = 0;
            if (!npc.isRiding() && !npc.rwLed && freightGoal != null) {
                if (npc.getDistanceSq(freightGoal) > 12) { walker.near(freightGoal, 2.5, false); }
                else { walker.halt(); }
            }
            return;
        }
        porterFor = null;
        npc.rwLed = false;
        npc.fallDistance = 0;
        if (npc.getAir() < 300) { npc.setAir(300); }
        if (npc.isBurning()) { npc.extinguish(); }
        if (npc.isRiding()) { doing = ""; return; }
        RoleSlave.Order o = role.order;
        human();
        if (o == RoleSlave.Order.FOLLOW || o == RoleSlave.Order.STAY) {
            if (job != null) { if (life != null) { life.quit(); } give(null); }
            show(ItemStack.EMPTY);
            if (o == RoleSlave.Order.STAY) { walker.halt(); doing = Slaves.t("stoji", "stays"); settle(); return; }
            EntityPlayer p = npc.world.getPlayerEntityByUUID(crew.owner);
            doing = Slaves.t("sledi", "follows");
            if (p == null || p.getDistanceSq(npc) > 96 * 96) { settle(); return; }
            if (p.getDistanceSq(npc) > (walker.moving() ? 9 : 25)) {
                BlockPos c = Walker.cell(p);
                // A new goal only now and then, or he would think and never walk.
                if (rest == null || !walker.moving() || rest.distanceSq(c) > 25) { rest = c; }
                walker.near(rest, 2.5, false);
            } else { walker.halt(); settle(); if (npc.ticksExisted % 10 == 0) { look(new BlockPos(p.posX, p.posY + 1, p.posZ)); } }
            return;
        }
        if (life != null && asideFor <= 0 && life.tick()) { return; }
        if (cool > 0) { cool--; walker.stand(); return; }
        if (asideFor > 0) {
            asideFor--;
            if (aside == null) { aside = walker.cell(); }
            final BlockPos from = aside;
            final Site of = asideOf;
            Walker.Go g = walker.to("aside" + from.toLong(), new Path.Goal() {
                @Override public boolean at(BlockPos q) { return q.distanceSq(from) >= 2 && !of.wants(q) && !of.wants(q.up()) && Floor.kind(npc.world, q) != Floor.WATER; }
                @Override public double left(int x, int y, int z) { return 0; }
            }, true);
            if (g != Walker.Go.MOVING) { asideFor = 0; }
            return;
        }
        if (job == null) { job = Job.REST; }
        idles = false;
        switch (job) {
            case BUILD: build(); break;
            case WOOD: wood(); break;
            case MINE: mine(); break;
            case HERD: case FARM: land(); break;
            default: rest();
        }
    }

    /** Stands on his feet, or falls onto them. */
    private void settle() { if (Floor.stands(npc.world, walker.cell()) && npc.posY - Floor.height(npc.world, walker.cell()) < 0.1) { walker.stand(); } }

    // ---- through the shaft

    private long noLeg;
    /** The part of the way through the shaft he is on; it is always walked to its end, or he would turn back at every border. */
    private String part = "";
    private Path.Goal partGoal;
    private boolean partMine, led, noLegMine;
    /** Whoever has not come to his work, or to the chest, for so long never will: nobody else may wait for him. */
    static final int PATIENCE = 1600;
    int held;
    private int chestAt, chestSeen;

    /** Whether he is down in the mine: he is once he has gone down the shaft, until he stands under the sky again. Rock overhead alone says nothing, there are overhangs and houses. */
    Boolean deep;
    private boolean under(BlockPos p) {
        BlockPos d = crew.mine.door();
        int ground = Floor.ground(npc.world, p.getX(), p.getZ());
        if (p.getY() < d.getY() - 4 && crew.mine.well(p, 1)) { deep = true; }
        else if (p.getY() >= ground - 1 || p.getY() >= d.getY() - 4 && crew.mine.well(p, 1)) { deep = false; }
        else if (deep == null) { deep = p.getY() < d.getY() - 10 && p.getY() < ground - 6; }
        return deep;
    }
    /** Between the ground and the galleries, and from one gallery to another, the way goes by the shaft, a few steps at a time. True while he walks this part.
        mine: whether the place he wants to is one of the mine's; near: how far above or below it he may leave the shaft. */
    boolean leg(BlockPos to, boolean mine, int near) {
        if (crew.mine.door() == null || !mine && npc.posY > crew.mine.door().getY()) { part = ""; return false; }
        if (npc.ticksExisted < noLeg && noLegMine == mine) { return false; }
        if (part.isEmpty() || partMine != mine) { part = ""; if (!next(to, mine, near)) {
            // Out of the shaft: from here on the ordinary way, and no turning back.
            if (led) { led = false; noLeg = npc.ticksExisted + 300; noLegMine = mine; }
            return false;
        } }
        Walker.Go g = walker.to(part, partGoal, true);
        if (g == Walker.Go.MOVING) { return true; }
        part = "";
        if (g == Walker.Go.THERE) { led = true; return true; }
        led = false;
        noLeg = npc.ticksExisted + 300;
        noLegMine = mine;
        return false;
    }
    private boolean next(BlockPos to, boolean mine, int near) {
        final Mine m = crew.mine;
        final BlockPos d = m.door(), c = walker.cell();
        boolean in = m.well(c, 1), low = under(c);
        if (!low && !mine) { return false; }
        partMine = mine;
        if (!in) {
            if (!low) { part = "door"; partGoal = Walker.near(d, 1.9); return c.distanceSq(d) > 4; }
            if (mine && Math.abs(c.getY() - to.getY()) <= Math.max(4, near)) { return false; }
            part = "well";
            partGoal = new Path.Goal() {
                @Override public boolean at(BlockPos q) { return m.well(q, 0); }
                @Override public double left(int x, int y, int z) { return m.off(x, z); }
            };
            return true;
        }
        int goal = mine ? to.getY() : d.getY(), rise = goal - c.getY();
        if (Math.abs(rise) <= (mine ? near : 0)) { return false; }
        final boolean up = rise > 0;
        final int y = up ? Math.min(goal, c.getY() + 8) : Math.max(goal, c.getY() - 8);
        part = (up ? "up" : "down") + y;
        partGoal = new Path.Goal() {
            @Override public boolean at(BlockPos q) { return m.well(q, 0) && (up ? q.getY() >= y : q.getY() <= y); }
            @Override public double left(int x, int h, int z) { return m.off(x, z) + Math.max(0, up ? y - h : h - y); }
        };
        return true;
    }

    /** To the nearest chest: rubble in, material out. True when he has been there or there is none. */
    private boolean chest() {
        BlockPos c = crew.store.nearest(walker.cell());
        if (c == null) { goods.clear(); goodsCount = 0; return true; }
        doing = Slaves.t("nese v skrinjo", "carries to the chest");
        int now = npc.ticksExisted;
        if (now - chestSeen > 20) { chestAt = now; }
        chestSeen = now;
        boolean late = now - chestAt > PATIENCE;
        if (late) { chestAt = now; noChest = 3; } else { held = now; }
        if (!late && leg(c, false, 0)) { return false; }
        Walker.Go g = late ? Walker.Go.FAILED : walker.near(c, 2.3, true);
        if (g == Walker.Go.MOVING) { return false; }
        if (g == Walker.Go.FAILED) {
            // Nothing to bring and nothing to pay with: not worth being carried over.
            if (crew.free && goodsCount == 0) { noChest = 0; return true; }
            if (++noChest < 3) { cool(20); return false; }
            noChest = 0;
            rescued();
            if (!walker.rescue(c, 3)) { return true; }
        }
        noChest = 0;
        look(c);
        swing();
        npc.world.playSound(null, c, SoundEvents.BLOCK_CHEST_CLOSE, SoundCategory.BLOCKS, 0.3F, 1.1F);
        for (ItemStack s : goods) {
            ItemStack left = crew.store.put(s, c);
            // Full chests: common rubble goes, so that nobody has to stop.
            if (!left.isEmpty() && Price.value(left) != null && Price.value(left)[0] != Price.STONE && Price.value(left)[0] != Price.EARTH && crew.store.clear()) { crew.store.put(left, c); }
        }
        goods.clear();
        goodsCount = 0;
        cool(8);
        return true;
    }

    /** Nobody asks what it costs, and the chest is a long way off: then nobody walks there. */
    private boolean gratis() {
        if (site.plan.service || crew.chests.isEmpty()) { return true; }
        BlockPos c = crew.free ? crew.store.nearest(walker.cell()) : null;
        return c != null && c.distanceSq(walker.cell()) > 32 * 32;
    }
    private int noCome;
    private BlockPos comes;
    /** With his hands full to the building site. Only there does he choose a cell: one kept for a man who is still far away would hold up all the others. */
    private boolean come() {
        if (site.lot.kind.equals("shaft") || npc.ticksExisted < noCome) { return false; }
        BlockPos mid = site.lot.middle();
        if (!mid.equals(comes)) { comes = mid; held = npc.ticksExisted; }
        boolean late = npc.ticksExisted - held > PATIENCE;
        if (!late && load <= 0 && site.phase != Site.Phase.CLEAR && site.phase != Site.Phase.STRIKE) {
            doing = site.lot.name;
            if (gratis()) { load = LOAD; } else { if (chest()) { load = LOAD; } return true; }
        }
        if (site.away(walker.cell()) <= 16) { comes = null; return false; }
        doing = site.lot.name;
        if (!late && leg(mid, false, 9)) { return true; }
        final Site s = site;
        if (!late && walker.to("site" + mid.toLong(), new Path.Goal() {
            @Override public boolean at(BlockPos q) { return s.away(q) <= 8; }
            @Override public double left(int x, int y, int z) { return Math.max(0, s.away(x, z) - 8); }
        }, true) == Walker.Go.MOVING) { return true; }
        // No way there: he tries it the old way, straight to a cell, and is carried over in the end.
        comes = null;
        noCome = npc.ticksExisted + 400;
        return false;
    }

    private void build() {
        if (full() && crew.free && site != null && gratis()) { goods.clear(); goodsCount = 0; }
        if (full()) { chest(); return; }
        if (site == null || site.phase == Site.Phase.DONE) { if (op != null) { op = null; } site = crew.site(this); if (site == null) { idle(); return; } }
        if (op == null) {
            // One who wants to stop comes down first and takes no new block.
            if (life != null && life.wantsOut() && down()) { return; }
            if (come()) { return; }
            op = site.take(this);
            held = npc.ticksExisted;
            if (op == null) {
                doing = site.lot.name;
                if (++waits % 4 == 0) { site = null; }
                if (waits > 3 && goodsCount > 0) { chest(); return; }
                walker.halt();
                settle();
                cool(6);
                return;
            }
        }
        waits = 0;
        if (op.what == Site.What.PUT && load <= 0) {
            if (gratis()) { load = LOAD; }
            else { if (!chest()) { op.until = npc.world.getTotalWorldTime() + 300; return; } load = LOAD; if (cool > 0) { return; } }
        }
        doing = site.lot.name;
        if (!site.reaches(op, walker.cell(), npc.posY) || walker.moving()) {
            boolean late = npc.ticksExisted - held > PATIENCE;
            if (late) { failures = 6; }
            if (!late && leg(op.p, site.lot.kind.equals("shaft"), 9)) { op.until = npc.world.getTotalWorldTime() + 200; return; }
            // While he can reach something else from here, he need not walk to the end of the way.
            Walker.Go g = late ? Walker.Go.FAILED : walker.to("op" + op.p.toLong() + op.what + op.fails, site.goal(op), true);
            if (g == Walker.Go.MOVING) { op.until = npc.world.getTotalWorldTime() + 200; if (site.reaches(op, walker.cell(), npc.posY) && Math.abs(npc.posY - Floor.height(npc.world, walker.cell())) < 0.05) { walker.halt(); } return; }
            if (g == Walker.Go.FAILED) {
                site.failed(op);
                if (++failures >= 6) { failures = 0; rescued(); BlockPos p = op.p; boolean open = Math.abs(Floor.ground(npc.world, p.getX(), p.getZ()) - p.getY()) <= 3; walker.rescue(new BlockPos(p.getX(), open ? p.getY() : Math.min(p.getY(), site.lot.feet), p.getZ()), 6); }
                op = null;
                cool(4);
                return;
            }
        }
        walker.stand();
        failures = 0;
        held = npc.ticksExisted;
        Site.What what = op.what;
        Site.Op was = op;
        if (site.work(this, op)) {
            op = null;
            if (was.by == null) { cool(4); } else if (what == Site.What.PUT) { load--; cool(5); } else if (what == Site.What.RAISE) { cool(5); } else if (what == Site.What.STRIKE) { cool(3); }
            // The next one right away: he turns while his hand comes back.
        } else if (what == Site.What.STRIKE) { cool(3); }
    }

    private void wood() {
        if (full()) { chest(); return; }
        if (life != null && tree == null && life.wantsOut() && down()) { return; }
        if (tree != null && !Woods.stands(npc.world, tree) && felled == 0) { crew.woods.gone(tree); tree = null; chops = 0; }
        if (tree == null) {
            tree = crew.woods.take(this);
            if (tree == null) { if (goodsCount > 0) { chest(); } else { idle(); } return; }
        }
        doing = Slaves.t("seka drevo", "fells a tree");
        tree.until = crew.time() + 400;
        BlockPos b = tree.base, c = walker.cell();
        if (felled == 0 && (Math.abs(c.getX() - b.getX()) + Math.abs(c.getZ() - b.getZ()) > 2 || Math.abs(c.getY() - b.getY()) > 3)) {
            final BlockPos base = b;
            Walker.Go g = walker.to("tree" + b.toLong(), new Path.Goal() {
                @Override public boolean at(BlockPos q) { return Math.abs(q.getX() - base.getX()) + Math.abs(q.getZ() - base.getZ()) <= 2 && Math.abs(q.getY() - base.getY()) <= 3; }
                @Override public double left(int x, int y, int z) { double dx = x - base.getX(), dy = y - base.getY(), dz = z - base.getZ(); return Math.max(0, Math.sqrt(dx * dx + dy * dy + dz * dz) - 3); }
            }, true);
            if (g == Walker.Go.FAILED) { crew.woods.failed(tree); tree = null; cool(10); return; }
            if (g == Walker.Go.MOVING) { return; }
        }
        walker.stand();
        if (fell(tree, true)) { tree = null; }
    }

    private void mine() {
        if (full()) { chest(); return; }
        if (life != null && task == null && life.wantsOut() && down()) { return; }
        if (task == null) {
            task = crew.mine.take(this);
            held = npc.ticksExisted;
            if (task == null) { if (goodsCount > 0) { chest(); } else { idle(); } return; }
        }
        doing = Slaves.t("koplje v rudniku", "digs in the mine");
        if (crew.mine.work(this, task)) { task = null; }
    }

    /** Whoever keeps the herd helps on the field when the beasts want nothing, and the other way round. */
    private void land() {
        if (goodsCount == 0) { bringing = false; }
        if (goodsCount >= 48 || bringing) { chest(); return; }
        if (life != null && life.wantsOut() && (farm == null || farm.text().isEmpty()) && down()) { return; }
        if (farm == null) { farm = new Husbandry(this); }
        if (job == Job.HERD ? farm.herd() : farm.till()) { return; }
        if (goodsCount > 0) { chest(); return; }
        if (job == Job.HERD ? farm.till() : farm.herd()) { return; }
        idle();
    }

    private int downFrom, downNot;
    /** Down from the scaffold and up out of the pit, onto the open ground; true while he is on his way. */
    private boolean down() {
        World w = npc.world;
        BlockPos c = walker.cell();
        // Nobody rests in the water (Life.may): who stands in it goes on until he is on dry land, or he would wait there for good.
        boolean wet = npc.isInWater() || Floor.stands(w, c) && Floor.kind(w, c) == Floor.WATER;
        if (!wet && Floor.stands(w, c) && Floor.kind(w, c) != Floor.CLIMB && !(w.getBlockState(c.down()).getBlock() instanceof BlockScaffold) && (site == null || !site.wants(c)) && Math.abs(c.getY() - Floor.ground(w, c.getX(), c.getZ())) <= 1) { downFrom = 0; walker.stand(); return true; }
        if (npc.ticksExisted < downNot) { return false; }
        if (downFrom == 0) { downFrom = npc.ticksExisted; }
        if (npc.ticksExisted - downFrom > 700) { downFrom = 0; downNot = npc.ticksExisted + 1200; return false; }
        held = npc.ticksExisted;
        BlockPos home = crew.home();
        if (home != null && leg(home, false, 0)) { return true; }
        final Site s = site;
        Walker.Go g = walker.to("down", new Path.Goal() {
            @Override public boolean at(BlockPos q) { return Math.abs(q.getY() - Floor.ground(npc.world, q.getX(), q.getZ())) <= 1 && Floor.stands(npc.world, q) && Floor.kind(npc.world, q) == Floor.OPEN && !(npc.world.getBlockState(q.down()).getBlock() instanceof BlockScaffold) && (s == null || !s.wants(q)); }
            @Override public double left(int x, int y, int z) { return 0; }
        }, true);
        if (g == Walker.Go.FAILED) {
            downFrom = 0;
            if (wet && home != null) { rescued(); if (walker.rescue(home, 3)) { return true; } }
            downNot = npc.ticksExisted + 600;
            return false;
        }
        return true;
    }

    /** Whether he had nothing to do in his trade the last time he looked for work. */
    boolean idles;
    private void idle() { idles = true; doing = Slaves.t("čaka na delo", "waits for work"); rest(); }

    /** Nothing to do: home to the chests, a few steps now and then. */
    private void rest() {
        if (goodsCount > 0) { chest(); return; }
        if (job == Job.REST) { doing = Slaves.t("počiva", "rests"); }
        show(ItemStack.EMPTY);
        BlockPos home = crew.home();
        if (home == null) { settle(); return; }
        if (restless-- > 0) {
            if (rest != null && walker.near(rest, 1, false) == Walker.Go.MOVING) { return; }
            walker.halt();
            settle();
            return;
        }
        restless = 120 + npc.getRNG().nextInt(300);
        BlockPos at = home.add(npc.getRNG().nextInt(15) - 7, 0, npc.getRNG().nextInt(15) - 7);
        if (npc.world.isBlockLoaded(at)) { at = new BlockPos(at.getX(), Floor.ground(npc.world, at.getX(), at.getZ()), at.getZ()); rest = Math.abs(at.getY() - home.getY()) > 6 ? null : Floor.near(npc.world, at, 2); }
    }

    String text() { return (life == null ? "" : life.text() + " | ") + npc.getName() + " " + (job == null ? role.order : job) + " | " + doing + (farm == null ? "" : " " + farm.text()) + " | bag " + goodsCount + " load " + load + (cool > 0 ? " cool " + cool : "") + " | " + walker.text() + " | " + Walker.cell(npc) + (op == null ? "" : " | " + op.what + " " + op.p + " x" + op.fails); }
}
