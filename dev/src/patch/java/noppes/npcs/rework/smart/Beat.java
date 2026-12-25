package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.block.BlockEndPortalFrame;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAreaEffectCloud;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.item.EntityEnderCrystal;
import net.minecraft.entity.item.EntityEnderEye;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import noppes.npcs.LogWriter;

/** "Beat Minecraft": from the first log to the dragon, everybody for himself where he can and all together where it takes all. */
final class Beat extends Act {
    /** Frames want twelve eyes; some go to pieces on the way. */
    static final int EYES = 15;

    private final Goals.Kit kit = new Goals.Kit();
    private int fails;

    static final Predicate<ItemStack> ROD = s -> s.getItem() == Items.BLAZE_ROD, POWDER = s -> s.getItem() == Items.BLAZE_POWDER, PEARL = s -> s.getItem() == Items.ENDER_PEARL, EYE = s -> s.getItem() == Items.ENDER_EYE;
    static final Predicate<ItemStack> TREASURE = s -> ROD.test(s) || POWDER.test(s) || PEARL.test(s) || EYE.test(s);

    @Override String text() { return "premagujem Minecraft"; }

    private static int rods(Team t) { return t.carried(ROD) * 2 + t.carried(POWDER) + t.carried(EYE); }
    /** Where rods, pearls and eyes of a fallen one lie, for the one who is nearest. */
    private static BlockPos loss(Mind m) {
        BlockPos p = m.team.fact("loss" + m.npc.dimension);
        if (p == null || m.team.taken(p, m)) { return null; }
        double d = m.npc.getDistanceSqToCenter(p);
        for (Mind x : m.team.live) { if (x != m && x.npc.dimension == m.npc.dimension && x.npc.isEntityAlive() && x.npc.getDistanceSqToCenter(p) < d) { return null; } }
        return m.team.claim(p, m) ? p : null;
    }

    static final class Fetch extends Act {
        private final BlockPos at;
        private int look;
        Fetch(BlockPos at) { this.at = at; }
        @Override String text() { return "rešujem očesa in palice"; }
        private R over(Mind m) { if (at.equals(m.team.fact("loss" + m.npc.dimension))) { m.team.fact("loss" + m.npc.dimension, null); } return R.DONE; }
        @Override R tick(Mind m) {
            if (age > 5000) { return over(m); }
            m.team.claim(at, m);
            if (m.npc.getDistanceSqToCenter(at) > 16) { return m.body.near(at, 2) == Body.Way.FAILED && ++look > 5 ? over(m) : R.RUN; }
            for (net.minecraft.entity.item.EntityItem e : m.npc.world.getEntitiesWithinAABB(net.minecraft.entity.item.EntityItem.class, new net.minecraft.util.math.AxisAlignedBB(at).grow(8, 6, 8))) {
                if (!e.isDead && TREASURE.test(e.getItem()) && ++look < 400) { m.body.near(new BlockPos(e), 0); return R.RUN; }
            }
            return over(m);
        }
    }

    private static int pearls(Team t) { return t.carried(PEARL) + t.carried(EYE); }

    @Override R tick(Mind m) {
        if (busy(m)) { return R.RUN; }
        kit.result(last);
        if (last == R.FAIL) { fails++; m.trouble = lastWhy; }
        last = R.DONE;
        Team t = m.team;
        int dim = m.npc.dimension;
        m.rules.wild = dim == -1 ? t.fact("fortress") : dim == 0 ? t.fact("stronghold") : null;
        if (t.facts.containsKey("dragon")) { return begin(dim == 1 ? new Home() : new Party()); }
        if (dim == 1) { return begin(new Dragon()); }
        if (m.grave != null && m.graveDim == dim && m.npc.world.getTotalWorldTime() - m.graveTime < 5000 && m.npc.getDistanceSqToCenter(m.grave) < 250 * 250 && !(m.night() && m.npc.getTotalArmorValue() < 10)) { return begin(new Acts.Grave()); }
        if (loss(m) != null) { return begin(new Fetch(loss(m))); }
        boolean eyes = rods(t) >= EYES && pearls(t) >= EYES || t.facts.containsKey("endportal");
        if (dim == -1) {
            note(t, "PortalN", "nether");
            if (m.pack.food() < (m.npc.getHealth() < 12 ? 12 : 6) && t.live.size() > 1 || m.pack.pickTier() < 0) { return begin(new Through(0)); }
            if (rods(t) < EYES) { return begin(new Blazes()); }
            if (pearls(t) < EYES) { return begin(new GetItem("ender_pearl", m.pack.count(PEARL) + 1)); }
            return begin(new Through(0));
        }
        Act a = kit.iron(m);
        if (a != null) { return begin(a); }
        // Water for the long falls from the towers of the End.
        if (eyes) { a = kit.water(m); return begin(a != null ? a : new Stronghold()); }
        // The bow: against blazes, crystals and the dragon.
        // A third of the team with bows is enough; string and feathers are a long walk.
        int bows = Math.max(2, (t.live.size() + 2) / 3);
        a = archers(t, m) >= bows || t.index(m) > bows ? null : kit.bow(m, 24);
        if (a != null) { return begin(a); }
        // Every wound from fire costs two steaks: provisions for the nether.
        if (m.pack.food() < (t.fact("portal0") == null ? 24 : 44) && fails % 3 != 2) { return begin(new Acts.Food(t.fact("portal0") == null ? 30 : 56)); }
        if (m.pack.count(Know::filler) < 48) { return begin(new GetItem("cobblestone", m.pack.count(Item.getItemFromBlock(Blocks.COBBLESTONE)) + 48)); }
        if (t.fact("portal0") == null) {
            if (builder(t) == m) { return begin(new Portal()); }
            a = kit.diamond(m, true);
            return begin(a != null ? a : new Acts.Wait(200, "čakam na portal"));
        }
        if (rods(t) < EYES || pearls(t) < EYES) { return begin(Muster.enough(m) ? new Through(-1) : new Muster()); }
        return R.RUN;
    }

    private static int archers(Team t, Mind but) { int n = 0; for (Mind x : t.live) { if (x != but && x.pack.canShoot() && x.pack.arrows() >= 12) { n++; } } return n; }

    /** Into the nether goes a band, not one after the other: they wait for each other at the portal. */
    static final class Muster extends Act implements Mind.Patient {
        private boolean gone;
        @Override String text() { return "zbiramo se pri portalu"; }
        static boolean enough(Mind m) {
            Team t = m.team;
            BlockPos p = t.fact("portal0");
            int here = 1, size = 0;
            for (Mind x : t.live) {
                size++;
                if (x == m || !x.npc.isEntityAlive()) { continue; }
                if (x.npc.dimension == -1 || p != null && x.npc.dimension == 0 && x.npc.getDistanceSq(p) < 30 * 30 && x.armour() >= 10) { here++; }
            }
            return here >= Math.min(4, (size + 1) / 2);
        }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            BlockPos p = m.team.fact("portal0");
            if (gone || p == null || enough(m) && age > 40) { return R.DONE; }
            if (age > 6000) { gone = true; return begin(new Through(-1)); }
            if (m.npc.getDistanceSq(p) > 14 * 14) { return m.body.near(p, 8) == Body.Way.FAILED ? R.DONE : R.RUN; }
            if (m.body.moving()) { m.body.halt(); }
            return R.RUN;
        }
    }

    private static void note(Team t, String key, String text) { if (!t.notes.getBoolean(key)) { t.notes.setBoolean(key, true); t.report("*", "prišli smo: " + text); } }

    /** The first of those who have an iron pickaxe builds the portal. */
    private static Mind builder(Team t) {
        for (Mind m : t.live) { if (m.npc.dimension == 0 && m.pack.pickTier() >= 3) { return m; } }
        for (Mind m : t.live) { if (m.npc.dimension == 0 && m.pack.pickTier() >= 2) { return m; } }
        return t.leader();
    }

    // ------------------------------------------------------------------ the way into the nether

    /** Fills a bucket with water. */
    static final class Water extends Act {
        private BlockPos p;
        private int fails;
        @Override String text() { return "vedro vode"; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (m.pack.has(s -> s.getItem() == Items.WATER_BUCKET)) { return R.DONE; }
            if (last == R.FAIL && ++fails > 4) { return fail(lastWhy); }
            last = R.DONE;
            if (!m.pack.has(s -> s.getItem() == Items.BUCKET)) { return begin(new GetItem("bucket", 1)); }
            if (p == null) {
                Atlas a = Atlas.of(m.npc.world);
                p = a.best(m.npc.world, m.feet(), 3, new Block[] {Blocks.WATER}, q -> m.banned(q) || !m.npc.world.isAirBlock(q.up()) ? Double.POSITIVE_INFINITY : Math.sqrt(q.distanceSq(m.feet())));
                if (p == null) { return a.complete ? begin(new Acts.Explore("water")) : R.RUN; }
            }
            if (m.hands.distance(p) <= Hands.REACH) { m.body.halt(); if (!m.hands.scoop(p)) { m.ban(p); } p = null; return R.RUN; }
            Body.Way w = m.body.near(p, 3);
            if (w != Body.Way.MOVING) { m.ban(p); p = null; if (++fails > 8) { return fail("no water"); } }
            return R.RUN;
        }
    }

    /** Water on lava, a diamond pickaxe, patience. */
    static final class Obsidian extends Act {
        private final int n;
        private BlockPos lava, water;
        private int wait, fails, tunnel;
        private BlockPos from;
        Obsidian(int n) { this.n = n; }
        @Override String text() { return "obsidian"; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (last == R.FAIL && !"walled in".equals(lastWhy) && ++fails > 8) { return fail(lastWhy); }
            last = R.DONE;
            World w = m.npc.world;
            if (wait > 0) { wait--; return R.RUN; }
            if (water != null) {
                // The water comes back into the bucket before he digs.
                if (m.hands.distance(water) > Hands.REACH + 1) { if (m.body.near(water, 3) == Body.Way.MOVING) { return R.RUN; } water = null; return R.RUN; }
                m.hands.scoop(water);
                water = null;
                wait = 30;
                return R.RUN;
            }
            if (m.pack.count(Item.getItemFromBlock(Blocks.OBSIDIAN)) >= n) { return R.DONE; }
            if (m.pack.pickTier() < 3) { return begin(new GetItem("diamond_pickaxe", 1)); }
            BlockPos o = near(m, Blocks.OBSIDIAN, 5);
            if (o != null) { m.rules.granted.add(o.toLong()); return begin(new Acts.Remove(o)); }
            if (!m.pack.has(s -> s.getItem() == Items.WATER_BUCKET)) { return begin(new Water()); }
            if (lava == null) {
                Atlas a = Atlas.of(w);
                BlockPos far = a.best(w, m.feet(), 3, new Block[] {Blocks.OBSIDIAN}, q -> m.banned(q) || !Atlas.open(w, q) ? Double.POSITIVE_INFINITY : Math.sqrt(q.distanceSq(m.feet())));
                if (far != null) { m.rules.granted.add(far.toLong()); m.ban(far, 1200); return begin(new Acts.Remove(far)); }
                lava = a.best(w, m.feet(), 3, new Block[] {Blocks.LAVA}, q -> m.banned(q) || !w.isAirBlock(q.up()) ? Double.POSITIVE_INFINITY : Math.sqrt(q.distanceSq(m.feet())) + Math.abs(q.getY() - m.npc.posY) * 0.5);
                if (lava == null) {
                    if (!a.complete) { return R.RUN; }
                    // Lava lies in the deep: along at height 11 until there is some.
                    if (m.npc.posY > 14) { Body.Way y = m.body.level(11); if (y == Body.Way.FAILED) { return begin(new Acts.Wander(16)); } return R.RUN; }
                    if (from == null) { from = m.feet(); }
                    BlockPos to = from.offset(EnumFacing.getHorizontal(tunnel & 3), 16);
                    Body.Way b = m.body.near(to, 1);
                    if (b == Body.Way.THERE) { from = to; }
                    if (b == Body.Way.FAILED) { from = null; if (++tunnel > 16) { return fail("no lava anywhere"); } }
                    return R.RUN;
                }
            }
            if (w.getBlockState(lava).getBlock() != Blocks.LAVA) { lava = null; return R.RUN; }
            if (m.hands.distance(lava.up()) <= Hands.REACH && m.npc.onGround && m.hands.sight(lava.up()).equals(lava.up())) {
                m.body.halt();
                if (m.hands.pour(lava.up(), Items.WATER_BUCKET)) { water = lava.up(); wait = 40; } else { m.ban(lava); }
                lava = null;
                return R.RUN;
            }
            Body.Way b = m.body.near(lava.up(), 3);
            if (b != Body.Way.MOVING) { m.ban(lava); lava = null; if (++fails > 12) { return fail("cannot get to the lava"); } }
            return R.RUN;
        }

        private static BlockPos near(Mind m, Block b, int r) {
            BlockPos best = null;
            double low = 1e9;
            for (BlockPos p : BlockPos.getAllInBox(m.feet().add(-r, -r, -r), m.feet().add(r, r, r))) {
                if (m.at(p).getBlock() != b || m.banned(p) || m.own(p.toLong()) || !Atlas.open(m.npc.world, p)) { continue; }
                double d = p.distanceSq(m.feet());
                if (d < low) { low = d; best = p; }
            }
            return best;
        }
    }

    /** Ten obsidian in a frame, the corners of cobblestone as thrifty people do it, and a spark. */
    static final class Portal extends Act {
        private BlockPos o;
        private EnumFacing.Axis axis;
        private int fails;
        private boolean built;
        @Override String text() { return "portal"; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (last == R.FAIL) { if (++fails > 6) { return fail(lastWhy); } built = false; }
            last = R.DONE;
            if (m.team.fact("portal0") != null) { return R.DONE; }
            Predicate<ItemStack> obsidian = s -> s.getItem() == Item.getItemFromBlock(Blocks.OBSIDIAN);
            if (o == null) {
                if (m.pack.count(obsidian) < 10) { return begin(new Obsidian(10)); }
                if (!m.pack.has(s -> s.getItem() == Items.FLINT_AND_STEEL)) { return begin(new GetItem("flint_and_steel", 1)); }
                if (m.pack.count(Know::filler) < 12) { return begin(new GetItem("cobblestone", 16)); }
                site(m);
                if (o == null) { return begin(new Acts.Wander(14)); }
            }
            EnumFacing along = axis == EnumFacing.Axis.X ? EnumFacing.EAST : EnumFacing.SOUTH, front = along.rotateY();
            BlockPos in = o.offset(along).up();
            if (!built) {
                LinkedHashMap<BlockPos, Acts.Build.Cell> c = new LinkedHashMap<BlockPos, Acts.Build.Cell>();
                for (int i = 0; i < 4; i++) { c.put(o.offset(along, i).offset(front), Acts.Build.WALL); }
                for (int y = 1; y < 4; y++) { for (int i = 0; i < 4; i++) { c.put(o.offset(along, i).offset(front).up(y), Acts.Build.AIR); } }
                for (int y = 0; y < 5; y++) { for (int i = 0; i < 4; i++) {
                    boolean side = i == 0 || i == 3, end = y == 0 || y == 4;
                    c.put(o.offset(along, i).up(y), side && end ? Acts.Build.WALL : side || end ? Acts.Build.of(Blocks.OBSIDIAN) : Acts.Build.AIR);
                } }
                built = true;
                return begin(new Acts.Build("portal", c));
            }
            if (m.at(in).getBlock() == Blocks.PORTAL) {
                m.team.fact("portal0", in);
                m.team.report(m.npc.getName(), "portal v nether gori na " + in.getX() + " " + in.getY() + " " + in.getZ());
                return R.DONE;
            }
            BlockPos stand = in.offset(front);
            if (m.npc.getDistanceSqToCenter(stand) > 5) { if (m.body.at(stand) == Body.Way.FAILED) { return begin(new Acts.Wander(5)); } return R.RUN; }
            m.body.halt();
            if (m.at(in).getBlock() == Blocks.FIRE) { return R.RUN; }
            if (!m.hands.use(in.down(), EnumFacing.UP, s -> s.getItem() == Items.FLINT_AND_STEEL) || age % 40 == 0) { built = false; if (++fails > 6) { return fail("it does not light"); } }
            return R.RUN;
        }

        private void site(Mind m) {
            World w = m.npc.world;
            for (int i = 0; i < 300 && o == null; i++) {
                BlockPos p = m.feet().add(m.npc.getRNG().nextInt(17) - 8, m.npc.getRNG().nextInt(5) - 3, m.npc.getRNG().nextInt(17) - 8);
                EnumFacing.Axis a = m.npc.getRNG().nextBoolean() ? EnumFacing.Axis.X : EnumFacing.Axis.Z;
                EnumFacing along = a == EnumFacing.Axis.X ? EnumFacing.EAST : EnumFacing.SOUTH, front = along.rotateY();
                boolean ok = true;
                for (int s = -1; s < 5 && ok; s++) { for (int y = -1; y < 6 && ok; y++) { for (int f = -1; f < 3 && ok; f++) {
                    BlockPos q = p.offset(along, s).offset(front, f).up(y);
                    IBlockState b = w.getBlockState(q);
                    ok = !b.getMaterial().isLiquid() && w.getTileEntity(q) == null && (!b.getMaterial().blocksMovement() || m.rules.mayBreak(q, b)) && !(b.getBlock() instanceof net.minecraft.block.BlockFalling) && b.getBlock() != Blocks.BEDROCK;
                } } }
                if (ok && Places.floor(w, p.offset(front).down())) { o = p; axis = a; }
            }
        }
    }

    /** Through the team's portal; stands in it until it takes him. */
    static final class Through extends Act {
        private final int dim;
        private BlockPos p;
        private int inside, fails;
        Through(int dim) { this.dim = dim; }
        @Override String text() { return dim == -1 ? "v nether" : "nazaj v svet"; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            String key = m.npc.dimension == 0 ? "portal0" : "portalN";
            if (p == null || m.at(p).getBlock() != Blocks.PORTAL) {
                BlockPos k = m.team.fact(key);
                if (k == null || m.npc.world.isBlockLoaded(k) && m.at(k).getBlock() != Blocks.PORTAL) {
                    Atlas a = Atlas.of(m.npc.world);
                    k = a.best(m.npc.world, m.feet(), 3, new Block[] {Blocks.PORTAL}, q -> Math.sqrt(q.distanceSq(m.feet())));
                    if (k == null) { if (!a.complete) { return R.RUN; } m.team.fact(key, null); return fail("the portal is gone"); }
                    while (m.at(k.down()).getBlock() == Blocks.PORTAL) { k = k.down(); }
                    m.team.fact(key, k);
                }
                p = k;
            }
            double d = m.npc.getDistanceSqToCenter(p);
            if (m.at(m.feet()).getBlock() == Blocks.PORTAL || m.npc.world.isMaterialInBB(m.npc.getEntityBoundingBox(), net.minecraft.block.material.Material.PORTAL)) {
                if (m.body.moving()) { m.body.halt(); }
                if (inside == 0) { m.npc.world.playSound(null, p, SoundEvents.BLOCK_PORTAL_TRIGGER, SoundCategory.BLOCKS, 0.4F, 1); }
                if (++inside > 80 && m.npc.timeUntilPortal <= 0) { m.npc.world.playSound(null, p, SoundEvents.BLOCK_PORTAL_TRAVEL, SoundCategory.BLOCKS, 0.2F, 1); Travel.through(m.npc, dim); }
                return R.RUN;
            }
            if (d < 7 && Math.abs(m.npc.posY - p.getY()) < 1.5) { if (m.body.moving()) { m.body.halt(); } m.npc.getMoveHelper().setMoveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0.8); if (++fails > 200) { fails = 0; return begin(new Acts.Wander(4)); } return R.RUN; }
            Body.Way w = d > 90 * 90 ? m.body.column(p.getX(), p.getZ(), 40) : m.body.near(p, 2);
            if (w == Body.Way.FAILED) { if (++fails > 6) { return fail("cannot get to the portal"); } return begin(new Acts.Wander(14)); }
            return R.RUN;
        }
    }

    // ------------------------------------------------------------------ in the nether

    /** To the fortress and at its fire people. */
    static final class Blazes extends Act {
        private EntityLivingBase now;
        private int fails, loot, rest, patience;
        private BlockPos spot;
        @Override String text() { return "blaze"; }
        @Override void stop(Mind m) { super.stop(m); m.fight.leave(); m.seeking = null; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (last == R.FAIL && ++fails > 8) { return fail(lastWhy); }
            // Under the sea of lava there is no way up: back to where he came in, and over it.
            BlockPos gate = last == R.FAIL && m.npc.posY < 31 ? m.team.fact("portalN") : null;
            last = R.DONE;
            if (gate != null && gate.getY() > 31) { return begin(new Acts.Go(gate, 6)); }
            m.seeking = EntityBlaze.class;
            Team t = m.team;
            if (rods(t) >= EYES) { return R.DONE; }
            if (now != null) { if (now.isEntityAlive() && m.fight.hunting(now)) { spot = new BlockPos(now); return R.RUN; } loot = now.isEntityAlive() ? 0 : 60; now = null; }
            if (loot > 0) {
                loot--;
                for (net.minecraft.entity.item.EntityItem e : m.npc.world.getEntitiesWithinAABB(net.minecraft.entity.item.EntityItem.class, m.npc.getEntityBoundingBox().grow(10, 6, 10))) { if (!e.isDead && ROD.test(e.getItem()) && m.body.near(new BlockPos(e), 0) == Body.Way.MOVING) { return R.RUN; } }
            }
            for (EntityBlaze b : m.npc.world.getEntitiesWithinAABB(EntityBlaze.class, m.npc.getEntityBoundingBox().grow(28, 14, 28))) { if (b.isEntityAlive() && !m.fight.hopeless(b) && m.hands.sees(b)) { now = b; m.fight.hunt(b); return R.RUN; } }
            BlockPos f = t.fact("fortress");
            if (f == null) {
                f = ((WorldServer) m.npc.world).findNearestStructure("Fortress", m.feet(), false);
                if (f == null) { return begin(new Acts.Explore("fortress")); }
                t.fact("fortress", f);
                t.report(m.npc.getName(), "trdnjava v netherju bo okoli " + f.getX() + " " + f.getZ());
            }
            BlockPos s = t.fact("spawner");
            if (s == null) {
                for (TileEntity e : m.npc.world.loadedTileEntityList) { if (e instanceof TileEntityMobSpawner && "minecraft:blaze".equals(id((TileEntityMobSpawner) e))) { s = e.getPos(); t.fact("spawner", s); t.report(m.npc.getName(), "našel sem gnezdo blazov"); break; } }
            }
            if (s != null) {
                double far = m.npc.getDistanceSqToCenter(s);
                // Hurt or hungry: out of their sight until he is well again.
                if (m.npc.getHealth() < 17 && m.pack.has(Know::edible) && rest++ < 900) {
                    if (far < 24 * 24) { m.body.away(26, "nest" + rest / 300, s); } else if (m.body.moving()) { m.body.halt(); }
                    if (!m.body.moving() && m.hunger.wants(m)) { m.hunger.eat(m); }
                    return R.RUN;
                }
                if (m.npc.getHealth() > 18) { rest = 0; }
                // Nobody goes in alone while others are on their way.
                if (far > 20 * 20 && far < 36 * 36 && patience < 700) {
                    int coming = 0;
                    for (Mind x : t.live) { if (x != m && x.npc.dimension == -1 && x.npc.isEntityAlive() && x.npc.getDistanceSq(m.npc) > 14 * 14 && x.npc.getDistanceSqToCenter(s) > 20 * 20) { coming++; } }
                    if (coming > 0) { patience++; if (m.body.moving()) { m.body.halt(); } return R.RUN; }
                }
                if (far > 64) { return begin(new Acts.Go(s, far > 32 * 32 ? 24 : 4)); }
                // They are there, behind a wall or a floor: up to them.
                EntityBlaze near = null;
                for (EntityBlaze b : m.npc.world.getEntitiesWithinAABB(EntityBlaze.class, m.npc.getEntityBoundingBox().grow(24, 14, 24))) { if (b.isEntityAlive() && !m.fight.hopeless(b) && (near == null || m.npc.getDistanceSq(b) < m.npc.getDistanceSq(near))) { near = b; } }
                if (near != null) { now = near; m.fight.hunt(near); return R.RUN; }
                // Nobody in the open: on top of the nest, not under it.
                BlockPos top = m.npc.posY < s.getY() - 1 ? Places.stand(m.npc.world, s.add(m.npc.getRNG().nextInt(5) - 2, 0, m.npc.getRNG().nextInt(5) - 2), 2) : null;
                if (top != null && top.getY() >= s.getY() - 1) { return begin(new Acts.Go(top, 1)); }
                return begin(new Acts.Wait(40, "čakam blaze"));
            }
            if (m.npc.getDistanceSq(f.getX(), m.npc.posY, f.getZ()) > 40 * 40 && !t.notes.getBoolean("Fort")) { return begin(new Acts.Go(new BlockPos(f.getX(), 64, f.getZ()), 8)); }
            t.notes.setBoolean("Fort", true);
            // Along the corridors until the nest is in sight.
            List<BlockPos> bricks = Atlas.of(m.npc.world).all(m.npc.world, m.feet(), 3, Blocks.NETHER_BRICK);
            if (bricks.isEmpty()) { return begin(new Acts.Explore("fortress")); }
            BlockPos b = bricks.get(m.npc.getRNG().nextInt(bricks.size())), st = Places.stand(m.npc.world, b.up(), 3);
            return st == null ? R.RUN : begin(new Acts.Go(st, 2));
        }

        static String id(TileEntityMobSpawner e) { net.minecraft.nbt.NBTTagCompound c = e.getSpawnerBaseLogic().writeToNBT(new net.minecraft.nbt.NBTTagCompound()); return c.getCompoundTag("SpawnData").getString("id"); }
    }

    // ------------------------------------------------------------------ the stronghold

    /** Everybody's pearls and rods to one, eyes out of them, after the eyes, into the deep, and the ring is closed. */
    static final class Stronghold extends Act implements Mind.Patient {
        private int fails, ring, wait, still;
        @Override public boolean waiting() { return sub == null && age - still < 5; }
        private BlockPos aim, edge;
        private boolean jump;
        private int jumps;
        @Override String text() { return "utrdba"; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (last == R.FAIL && ++fails > 10) { return fail(lastWhy); }
            last = R.DONE;
            Team t = m.team;
            Mind boss = null;
            for (Mind x : t.live) { if (x.npc.dimension == 0 && (boss == null || x.pack.count(TREASURE) > boss.pack.count(TREASURE))) { boss = x; } }
            BlockPos end = t.fact("endportal");
            if (end != null) { return enter(m, end); }
            if (loss(m) != null) { return begin(new Fetch(loss(m))); }
            if (boss != m) {
                still = age;
                if (boss == null) { return R.RUN; }
                if (m.pack.has(TREASURE)) { return m.npc.getDistanceSq(boss.npc) > 90 * 90 ? begin(new Acts.Go(new BlockPos(boss.npc), 6)) : begin(new Acts.Give(boss, TREASURE, 0)); }
                double d = m.npc.getDistanceSq(boss.npc);
                if (d > 90 * 90) { return begin(new Acts.Go(new BlockPos(boss.npc), 8)); }
                if (d > 36) { BlockPos p = new BlockPos(boss.npc); m.body.near(new BlockPos(p.getX() & ~3, p.getY(), p.getZ() & ~3), 4); }
                return R.RUN;
            }
            int eyes = m.pack.count(EYE);
            BlockPos s = t.fact("stronghold");
            if (s == null) {
                if (eyes < EYES) {
                    int can = Math.min(m.pack.count(ROD) * 2 + m.pack.count(POWDER), m.pack.count(PEARL));
                    if (can > 0) { return begin(new GetItem("ender_eye", eyes + can)); }
                    if (rods(t) < EYES || pearls(t) < EYES) { return R.DONE; }
                    return begin(new Acts.Wait(100, "čakam na bisere"));
                }
                if (m.npc.posY < 60 && !m.npc.world.canSeeSky(m.feet())) { return begin(new Acts.Surface()); }
                s = ((WorldServer) m.npc.world).findNearestStructure("Stronghold", m.feet(), false);
                if (s == null) { return fail("no stronghold in this world"); }
                t.fact("stronghold", s);
                shot(m, s);
                t.report(m.npc.getName(), "oko leti! utrdba je proti " + s.getX() + " " + s.getZ());
                return begin(new Acts.Wait(60, "gledam za očesom"));
            }
            BlockPos frame = Atlas.of(m.npc.world).best(m.npc.world, m.feet(), 3, new Block[] {Blocks.END_PORTAL_FRAME}, q -> Math.sqrt(q.distanceSq(m.feet())));
            if (frame != null) { return fill(m, frame, eyes); }
            double d = Math.sqrt(Math.pow(m.npc.posX - s.getX(), 2) + Math.pow(m.npc.posZ - s.getZ(), 2));
            if (d > 30 && ring == 0) {
                if (d > 400 && ++wait > 6 && m.npc.world.canSeeSky(m.feet())) { wait = 0; shot(m, s); }
                double k = Math.min(1, 160 / d);
                return begin(new Acts.Go(new BlockPos(m.npc.posX + (s.getX() - m.npc.posX) * k, 64, m.npc.posZ + (s.getZ() - m.npc.posZ) * k), 6));
            }
            // Here it is, somewhere below: around the place at the depth of its halls.
            if (aim == null) { double a = ring * 0.9; int r = ring == 0 ? 0 : 16 + ring * 7; aim = new BlockPos(s.getX() + Math.cos(a) * r, 30, s.getZ() + Math.sin(a) * r); ring++; }
            Body.Way w = m.body.near(aim, 5);
            if (w != Body.Way.MOVING) { aim = null; if (ring > 24) { t.fact("stronghold", null); return fail("empty halls"); } }
            return R.RUN;
        }

        /** Throws an eye; one in five breaks. */
        private static void shot(Mind m, BlockPos to) {
            EntityEnderEye e = new EntityEnderEye(m.npc.world, m.npc.posX, m.npc.posY + 1, m.npc.posZ);
            e.moveTowards(to);
            net.minecraftforge.fml.common.ObfuscationReflectionHelper.setPrivateValue(EntityEnderEye.class, e, true, "field_70221_f");
            m.npc.world.spawnEntity(e);
            m.hands.look(to.getX(), m.npc.posY + 30, to.getZ());
            m.npc.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
            m.npc.world.playSound(null, m.npc.posX, m.npc.posY, m.npc.posZ, SoundEvents.ENTITY_ENDEREYE_LAUNCH, SoundCategory.NEUTRAL, 0.5F, 0.5F);
            if (m.npc.getRNG().nextInt(5) == 0) { m.pack.takeOne(EYE); }
        }

        private R fill(Mind m, BlockPos any, int eyes) {
            List<BlockPos> frames = new ArrayList<BlockPos>();
            for (BlockPos p : BlockPos.getAllInBox(any.add(-5, 0, -5), any.add(5, 0, 5))) { if (m.at(p).getBlock() == Blocks.END_PORTAL_FRAME) { frames.add(p); } }
            BlockPos next = null;
            int empty = 0;
            double low = 1e9, x = 0, z = 0;
            for (BlockPos p : frames) { x += p.getX(); z += p.getZ(); if (!m.at(p).getValue(BlockEndPortalFrame.EYE)) { empty++; double d = m.hands.distance(p); if (d < low) { low = d; next = p; } } }
            BlockPos mid = new BlockPos(Math.round(x / frames.size()), any.getY(), Math.round(z / frames.size()));
            if (next == null) {
                if (m.at(mid).getBlock() == Blocks.END_PORTAL) { m.team.fact("endportal", mid); m.team.report(m.npc.getName(), "portal v End je odprt!"); m.talk.on("end", ""); return R.RUN; }
                return fail("the ring is full and nothing opens");
            }
            if (empty > eyes) {
                m.team.report(m.npc.getName(), "manjka nam " + (empty - eyes) + " očes");
                m.team.notes.setInteger("Short", empty - eyes);
                return begin(new Acts.Wait(400, "premalo očes"));
            }
            if (low > Hands.REACH) { return m.body.nextTo(next) == Body.Way.FAILED ? begin(new Acts.Wander(5)) : R.RUN; }
            m.body.halt();
            if (wait-- > 0) { return R.RUN; }
            wait = 8;
            m.hands.use(next, EnumFacing.UP, EYE);
            return R.RUN;
        }

        /** Waits for the others at the edge, then jumps. */
        private R enter(Mind m, BlockPos p) {
            Team t = m.team;
            double d = Math.sqrt(m.npc.getDistanceSqToCenter(p));
            if (d > 90) { return begin(new Acts.Go(p, 5)); }
            boolean gone = t.facts.containsKey("inEnd");
            int here = 0, alive = 0;
            for (Mind x : t.live) { if (x.npc.dimension == 0) { alive++; if (x.npc.getDistanceSqToCenter(p) < 14 * 14) { here++; } } }
            if (!gone && d < 8 && here < alive && ++wait < 3600) {
                still = age;
                if (here > alive * 0.7) { wait += 3; }
                return R.RUN;
            }
            // The ring stands on a step: from its corners below there is no way up, only from the top of the stairs.
            if (edge == null) {
                double low = 1e9;
                for (EnumFacing f : EnumFacing.HORIZONTALS) { for (int side = -1; side <= 1; side++) { for (int y = 1; y >= 0; y--) {
                    BlockPos q = p.offset(f, 3).offset(f.rotateY(), side).up(y);
                    if (!m.npc.world.getBlockState(q.down()).isSideSolid(m.npc.world, q.down(), EnumFacing.UP) || !m.npc.world.isAirBlock(q) || !m.npc.world.isAirBlock(q.up())) { continue; }
                    double k = m.npc.getDistanceSqToCenter(q) + (y == 0 ? 6 : 0);
                    if (k < low) { low = k; edge = q; }
                } } }
                if (edge == null) { edge = p.up(); }
            }
            if (!jump) {
                Body.Way way = m.body.near(edge, 0);
                if (way == Body.Way.MOVING) { return R.RUN; }
                if (way == Body.Way.FAILED) { edge = null; return begin(new Acts.Wander(6)); }
                jump = true; wait = 0;
            }
            if (++jumps > 100) { jumps = 0; jump = false; edge = null; return begin(new Acts.Wander(4)); }
            m.body.halt();
            m.npc.getMoveHelper().setMoveTo(p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 1);
            if (m.npc.ticksExisted % 10 == 0 && m.npc.onGround) { m.npc.getJumpHelper().setJumping(); }
            if (m.npc.world.getBlockState(new BlockPos(m.npc.posX, m.npc.posY - 0.1, m.npc.posZ)).getBlock() == Blocks.END_PORTAL || m.at(m.feet()).getBlock() == Blocks.END_PORTAL) {
                t.fact("inEnd", p);
                Travel.through(m.npc, 1);
            }
            return R.RUN;
        }
    }

    // ------------------------------------------------------------------ the End

    /** The dragon: archers break the crystals, all fall upon it when it sits. */
    static final class Dragon extends Act {
        private int seen, shots;
        private EntityEnderCrystal crystal;
        private final java.util.Set<Integer> hard = new java.util.HashSet<Integer>();
        private BlockPos stand, hop;
        private int standTicks;
        private String how = "";
        @Override String text() { return "zmaj" + how; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            last = R.DONE;
            World w = m.npc.world;
            Team t = m.team;
            EntityDragon d = null;
            for (Entity e : w.loadedEntityList) { if (e instanceof EntityDragon) { d = (EntityDragon) e; } }
            if (d != null && (d.getHealth() <= 0 || d.deathTicks > 0)) {
                if (!t.notes.getBoolean("Slain")) { t.notes.setBoolean("Slain", true); t.report(m.npc.getName(), "ZMAJ JE PADEL!"); m.talk.on("dragon", ""); }
                return R.RUN;
            }
            if (d == null && t.notes.getBoolean("Slain")) { t.fact("dragon", new BlockPos(0, 64, 0)); return R.DONE; }
            if (d != null) { seen++; if (seen % 20 == 1) { how = " (" + (int) d.getHealth() + "/" + (int) d.getMaxHealth() + ", kristalov " + crystals(w) + ")"; } }
            // Out of the breath.
            for (EntityAreaEffectCloud c : w.getEntitiesWithinAABB(EntityAreaEffectCloud.class, m.npc.getEntityBoundingBox().grow(c0(), 3, c0()))) {
                if (m.npc.getDistanceSq(c) < Math.pow(c.getRadius() + 1.5, 2)) { out(m, c.posX, c.posZ); return R.RUN; }
            }
            double mid = Math.sqrt(m.npc.posX * m.npc.posX + m.npc.posZ * m.npc.posZ);
            if (mid > 62) {
                // From the platform to the island in hops: a bridge at first, then up through the stone.
                if (hop == null || m.npc.getDistanceSqToCenter(hop) < 20) {
                    double k = Math.max(40, mid - 22) / mid;
                    int x = (int) (m.npc.posX * k), z = (int) (m.npc.posZ * k), top = w.getHeight(x, z);
                    hop = new BlockPos(x, top > 20 ? top : m.npc.posY, z);
                }
                if (m.body.near(hop, 3) == Body.Way.FAILED) { hop = null; if (m.npc.getRNG().nextInt(3) == 0) { return begin(new Acts.Wander(4)); } }
                return R.RUN;
            }
            boolean sits = d != null && d.getPhaseManager().getCurrentPhase().getIsStationary();
            if (sits && m.npc.getHealth() > 7) {
                m.hands.draw = 0;
                net.minecraft.entity.boss.dragon.phase.PhaseList<?> now = d.getPhaseManager().getCurrentPhase().getType();
                boolean breath = now == net.minecraft.entity.boss.dragon.phase.PhaseList.SITTING_ATTACKING || now == net.minecraft.entity.boss.dragon.phase.PhaseList.SITTING_FLAMING;
                // It draws breath: whoever stands before its mouth goes round to the flank.
                double hx = d.dragonPartHead.posX - d.posX, hz = d.dragonPartHead.posZ - d.posZ;
                if (breath && m.npc.getDistanceSq(d.dragonPartHead) < 64 && hx * (m.npc.posX - d.posX) + hz * (m.npc.posZ - d.posZ) > 0) { out(m, d.dragonPartHead.posX + hx * 0.3, d.dragonPartHead.posZ + hz * 0.3); return R.RUN; }
                Entity part = breath ? d.dragonPartBody : d.dragonPartHead;
                double gap = m.hands.gap(part);
                for (Entity x : d.getParts()) { if (breath && x == d.dragonPartHead) { continue; } double g = m.hands.gap(x); if (g < gap - 1.5) { gap = g; part = x; } }
                if (gap > 2.8) {
                    if (m.npc.getDistanceSq(part) < 60 && m.hands.sees(part)) { if (m.body.moving()) { m.body.halt(); } m.npc.getMoveHelper().setMoveTo(part.posX, part.posY, part.posZ, 1.4); }
                    else { m.body.near(new BlockPos(d.posX, w.getHeight((int) d.posX, (int) d.posZ), d.posZ), 4); }
                } else { m.hands.look(part.posX, part.posY + 0.5, part.posZ); m.hands.strike(part); }
                return R.RUN;
            }
            if (m.pack.canShoot()) {
                if (crystal == null || crystal.isDead) {
                    crystal = null;
                    shots = 0;
                    double low = 1e9;
                    for (Entity e : w.loadedEntityList) {
                        if (!(e instanceof EntityEnderCrystal) || e.isDead || hard.contains(e.getEntityId()) || t.taken(new BlockPos(e.getEntityId(), 1, 7), m)) { continue; }
                        double k = e.getDistanceSq(m.npc);
                        if (k < low) { low = k; crystal = (EntityEnderCrystal) e; }
                    }
                    if (crystal != null) { t.claim(new BlockPos(crystal.getEntityId(), 1, 7), m); stand = null; }
                }
                if (crystal != null) { return crystal(m, crystal); }
                if (d != null && m.hands.sees(d) && m.npc.getDistanceSq(d) < 45 * 45 && m.pack.arrows() > 6) { if (m.body.moving()) { m.body.halt(); } m.hands.shoot(d); return R.RUN; }
            }
            else if (m.npc.getHealth() > 12 && m.pack.count(Know::filler) > 40 && !sits) {
                EntityEnderCrystal low = null;
                for (Entity e : w.loadedEntityList) {
                    if (e instanceof EntityEnderCrystal && !e.isDead && !hard.contains(e.getEntityId()) && !t.taken(new BlockPos(e.getEntityId(), 2, 7), m) && (low == null || e.posY < low.posY)) { low = (EntityEnderCrystal) e; }
                }
                if (low != null && t.claim(new BlockPos(low.getEntityId(), 2, 7), m)) { hard.add(low.getEntityId()); return begin(new Climb(low)); }
                if (low == null && m.npc.ticksExisted % 1200 == 0) { hard.clear(); }
            }
            if (hard.size() > 0 && m.pack.canShoot() && crystals(w) > 0 && m.team.index(m) % 2 == 0) { for (Entity e : w.loadedEntityList) { if (e instanceof EntityEnderCrystal && !e.isDead && hard.contains(e.getEntityId()) && t.claim(new BlockPos(e.getEntityId(), 2, 7), m)) { hard.remove(e.getEntityId()); return begin(new Cage((EntityEnderCrystal) e)); } } }
            // Around the fountain, not on it.
            double a = Math.atan2(m.npc.posZ, m.npc.posX) + (m.npc.ticksExisted % 400 == 0 ? 0.6 : 0);
            if (mid > 20 || mid < 8) { if (stand == null || standTicks++ > 200) { standTicks = 0; stand = new BlockPos(Math.cos(a) * 14, 64, Math.sin(a) * 14); } m.body.column(stand.getX(), stand.getZ(), 3); }
            else if (d != null) { m.hands.look(d.posX, d.posY, d.posZ); }
            return R.RUN;
        }

        /** On his feet, at once, away from there. */
        private static void out(Mind m, double x, double z) {
            double dx = m.npc.posX - x, dz = m.npc.posZ - z, l = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
            if (m.body.moving()) { m.body.halt(); }
            m.hands.draw = 0;
            m.hands.look(m.npc.posX + dx / l * 5, m.npc.posY + 1.5, m.npc.posZ + dz / l * 5);
            m.body.keys(1, 0, true);
            if (m.npc.collidedHorizontally && m.npc.onGround) { m.npc.getJumpHelper().setJumping(); }
        }

        private static double c0() { return 6; }
        private static int crystals(World w) { int n = 0; for (Entity e : w.loadedEntityList) { if (e instanceof EntityEnderCrystal && !e.isDead) { n++; } } return n; }

        private R crystal(Mind m, EntityEnderCrystal c) {
            double flat = Math.sqrt(Math.pow(c.posX - m.npc.posX, 2) + Math.pow(c.posZ - m.npc.posZ, 2));
            if (flat > 9 && flat < 48 && !m.body.moving() | m.npc.ticksExisted % 40 == 0) {
                int off = m.hands.lob(c);
                if (off >= 0) {
                    if (m.body.moving()) { m.body.halt(); }
                    if (off > 0 && ++shots > 14) { hard.add(c.getEntityId()); crystal = null; }
                    return R.RUN;
                }
            }
            if (stand == null || standTicks++ > 260) {
                standTicks = 0;
                if (stand != null && ++shots > 5) { hard.add(c.getEntityId()); crystal = null; return R.RUN; }
                double a = Math.atan2(-c.posZ, -c.posX) + (m.npc.getRNG().nextDouble() - 0.5) * 2.4, r = 24 + m.npc.getRNG().nextInt(12);
                stand = new BlockPos(c.posX + Math.cos(a) * r, 64, c.posZ + Math.sin(a) * r);
            }
            if (m.body.column(stand.getX(), stand.getZ(), 3) != Body.Way.MOVING) { stand = null; shots++; if (shots > 8) { hard.add(c.getEntityId()); crystal = null; } }
            return R.RUN;
        }
    }

    /** No arrows: up beside the tower, a stone between his legs and the crystal, and one blow over it. */
    static final class Climb extends Act {
        private final EntityEnderCrystal c;
        private int side = -1, tried;
        private boolean down;
        Climb(EntityEnderCrystal c) { this.c = c; }
        @Override String text() { return "na stolp po kristal"; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            BlockPos k = new BlockPos(c.posX, c.posY - 1, c.posZ);
            if (c.isDead) { down = true; }
            if (down) { return m.npc.posY > 70 && age < 5000 && m.body.away(16, "tower" + k.toLong(), k) == Body.Way.MOVING ? R.RUN : R.DONE; }
            if (age > 4000) { return fail("too long"); }
            m.team.claim(new BlockPos(c.getEntityId(), 2, 7), m);
            if (side < 0) { side = net.minecraft.util.EnumFacing.getFacingFromVector((float) (m.npc.posX - c.posX), 0, (float) (m.npc.posZ - c.posZ)).getHorizontalIndex() & 3; }
            net.minecraft.util.EnumFacing f = net.minecraft.util.EnumFacing.getHorizontal(side);
            BlockPos feet = k.offset(f, 3), wall = k.offset(f, 2);
            if (!new BlockPos(m.npc.posX, m.npc.posY + 0.1, m.npc.posZ).equals(feet) || !m.npc.onGround) {
                if (m.body.at(feet) == Body.Way.FAILED) { side = (side + 1) & 3; if (++tried > 5) { return fail("cannot climb there"); } }
                return R.RUN;
            }
            if (m.body.moving()) { m.body.halt(); }
            for (BlockPos p : new BlockPos[]{wall, wall.up()}) {
                if (m.at(p).getBlock() == Blocks.IRON_BARS) { m.rules.granted.add(p.toLong()); m.hands.dig(p); return R.RUN; }
            }
            if (!m.at(wall).getMaterial().blocksMovement()) { if (m.npc.ticksExisted % 4 == 0) { m.hands.place(wall, Know::filler); } return R.RUN; }
            // The blast costs him half of his life even so: up there he first gets his breath back.
            if (m.npc.getHealth() < Math.min(17, m.npc.getMaxHealth() * 0.85) && age < 3000) { return R.RUN; }
            m.hands.look(c.posX, c.posY + 1.5, c.posZ);
            if (m.hands.sees(c)) { m.hands.strike(c); }
            return R.RUN;
        }
    }

    /** A crystal behind bars: up the tower, a bar out of the cage, down again; the arrows do the rest. */
    static final class Cage extends Act {
        private final EntityEnderCrystal c;
        private int fails;
        private boolean open;
        Cage(EntityEnderCrystal c) { this.c = c; }
        @Override String text() { return "kletka"; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (c.isDead || age > 3600) { return R.DONE; }
            BlockPos k = new BlockPos(c.posX, c.posY, c.posZ);
            if (open) { return m.body.away(16, "cage" + k.toLong(), k) == Body.Way.MOVING ? R.RUN : R.DONE; }
            BlockPos bar = null;
            double low = 1e9;
            for (BlockPos p : BlockPos.getAllInBox(k.add(-3, -1, -3), k.add(3, 3, 3))) { if (m.at(p).getBlock() == Blocks.IRON_BARS) { double d = m.hands.distance(p); if (d < low) { low = d; bar = p; } } }
            if (bar == null) { open = true; return R.RUN; }
            if (low <= Hands.REACH) {
                if (m.body.moving()) { m.body.halt(); }
                m.rules.granted.add(bar.toLong());
                if (m.hands.dig(bar) && ++fails > 5) { open = true; }
                return R.RUN;
            }
            if (m.body.near(bar, 3) == Body.Way.FAILED) { return fail("cannot climb there"); }
            return R.RUN;
        }
    }

    /** Through the fountain, back into the world. */
    static final class Home extends Act {
        private int fails;
        @Override String text() { return "domov"; }
        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            BlockPos p = null;
            for (int y = 80; y > 40 && p == null; y--) { for (int x = -2; x <= 2 && p == null; x++) { for (int z = -2; z <= 2; z++) { if (m.at(new BlockPos(x, y, z)).getBlock() == Blocks.END_PORTAL) { p = new BlockPos(x, y, z); break; } } } }
            if (p == null) { return age > 1200 ? fail("no way back") : R.RUN; }
            if (m.npc.getDistanceSqToCenter(p) > 12) { if (m.body.near(p, 2) == Body.Way.FAILED && ++fails > 3) { fails = 0; return begin(new Acts.Wander(6)); } return R.RUN; }
            m.body.halt();
            m.npc.getMoveHelper().setMoveTo(p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 1);
            if (m.npc.onGround && m.npc.ticksExisted % 8 == 0) { m.npc.getJumpHelper().setJumping(); }
            if (m.npc.world.isMaterialInBB(m.npc.getEntityBoundingBox().grow(0.1), net.minecraft.block.material.Material.PORTAL)) { LogWriter.info("RWSMART " + m.npc.getName() + " leaves the End"); Travel.through(m.npc, 0); }
            return R.RUN;
        }
    }

    /** It is done. */
    static final class Party extends Act implements Mind.Patient {
        @Override String text() { return "zmaga"; }
        @Override R tick(Mind m) {
            if (!m.team.done) { m.team.done = true; m.team.report(m.npc.getName(), "Minecraft je premagan."); Teams.dirty(); }
            if (m.npc.ticksExisted % 40 == 0 && m.npc.onGround) { m.npc.getJumpHelper().setJumping(); m.npc.swingArm(net.minecraft.util.EnumHand.MAIN_HAND); }
            return age > 400 ? R.DONE : R.RUN;
        }
    }
}
