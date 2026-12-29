package noppes.npcs.rework.slave;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.IShearable;

/** M47: the hands of one slave among beasts and on the field. Everything is real: the feed comes out of the chest, the calf grows, the meat goes back into it. */
final class Husbandry {
    private enum Do { FETCH, GATHER, SHEAR, FEED, KILL, TEND }

    private final Worker me;
    private final World w;
    private Do what;
    private Estate.Pen pen;
    private EntityAnimal beast;
    private EntityItem thing;
    private BlockPos spot;
    private ItemStack bag = ItemStack.EMPTY;
    private int since, blows, noFeed;
    private boolean leads;

    Husbandry(Worker me) { this.me = me; w = me.npc.world; }

    private Estate land() { return me.crew.estate; }
    private int now() { return me.npc.ticksExisted; }

    void drop() {
        if (leads && beast != null) { beast.clearLeashed(true, false); }
        leads = false; what = null; beast = null; thing = null; spot = null; cell = null; blows = 0;
        if (!bag.isEmpty()) { me.get(bag); bag = ItemStack.EMPTY; }
        oven = null; stands = 0;
    }

    // ---- the herds

    /** Somebody else of them is at this beast. */
    private boolean taken(EntityAnimal a) { for (Worker o : me.crew.workers) { if (o != me && o.farm != null && o.farm.beast == a) { return true; } } return false; }
    private boolean taken(EntityItem a) { for (Worker o : me.crew.workers) { if (o != me && o.farm != null && o.farm.thing == a) { return true; } } return false; }

    /** False when there is nothing to do with beasts. */
    boolean herd() {
        Estate e = land();
        if (e == null || e.pens.isEmpty()) { return false; }
        if (what == null) { choose(e); }
        if (what == null) { return false; }
        if (now() - since > 1500 || what != Do.TEND && what != Do.GATHER && (beast == null || !beast.isEntityAlive()) || what == Do.GATHER && thing.isDead) { drop(); return true; }
        switch (what) {
            case GATHER:
                me.doing = Slaves.t("pobira", "gathers");
                if (near(new BlockPos(thing), pen.small() ? 2.3 : 1.8)) { me.get(thing.getItem()); w.playSound(null, thing.posX, thing.posY, thing.posZ, SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.NEUTRAL, 0.3F, 1.2F); thing.setDead(); me.swing(); me.cool(6); drop(); }
                return true;
            case FETCH: fetch(); return true;
            case FEED: feed(); return true;
            case SHEAR:
                me.doing = Slaves.t("striže ovce", "shears the sheep");
                me.show(new ItemStack(Items.SHEARS));
                if (at(beast)) {
                    w.playSound(null, beast.posX, beast.posY, beast.posZ, SoundEvents.ENTITY_SHEEP_SHEAR, SoundCategory.NEUTRAL, 1, 1);
                    me.swing();
                    for (ItemStack s : ((IShearable) beast).onSheared(new ItemStack(Items.SHEARS), w, new BlockPos(beast), 0)) { me.get(s); }
                    me.cool(16); drop();
                }
                return true;
            case KILL: kill(e); return true;
            default:
                me.doing = Slaves.t("skrbi za živino", "tends the beasts");
                if (near(spot, pen.small() ? 2.3 : 1.2)) {
                    EntityAnimal a = nearest(pen.herd(w, false), 25);
                    if (a != null) { me.look(new BlockPos(a.posX, a.posY + a.height / 2, a.posZ)); me.swing(); a.playLivingSound(); }
                    me.show(ItemStack.EMPTY);
                    me.cool(50 + me.npc.getRNG().nextInt(70)); drop();
                }
                return true;
        }
    }
    private void set(Do d, Estate.Pen p, EntityAnimal a) { what = d; pen = p; beast = a; since = now(); blows = 0; }

    private void choose(Estate e) {
        int first = me.npc.getRNG().nextInt(e.pens.size());
        for (Do d : new Do[] {Do.FETCH, Do.GATHER, Do.KILL, Do.SHEAR, Do.FEED}) {
            for (int i = 0; i < e.pens.size(); i++) {
                Estate.Pen p = e.pens.get((first + i) % e.pens.size());
                if (!p.loaded(w)) { continue; }
                if (d == Do.GATHER) {
                    for (EntityItem t : w.getEntitiesWithinAABB(EntityItem.class, p.box().grow(1, 1, 1))) { if (!t.isDead && !t.cannotPickup() && !taken(t)) { thing = t; set(d, p, null); return; } }
                    continue;
                }
                if (d == Do.FETCH) { EntityAnimal a = nearest(p.herd(w, true), 1e9); if (a != null) { set(d, p, a); return; } continue; }
                List<EntityAnimal> l = p.herd(w, false);
                int grown = 0, lambs = 0;
                for (EntityAnimal a : l) { if (!a.getEntityData().getBoolean(Estate.TAG)) { a.getEntityData().setBoolean(Estate.TAG, true); a.enablePersistence(); } if (a.isChild()) { lambs++; } else { grown++; } }
                if (d == Do.KILL && grown > p.keep) { EntityAnimal a = nearest(free(l, false), 1e9); if (a != null) { set(d, p, a); return; } }
                if (d == Do.SHEAR) { for (EntityAnimal a : l) { if (a instanceof IShearable && !taken(a) && ((IShearable) a).isShearable(new ItemStack(Items.SHEARS), w, new BlockPos(a))) { set(d, p, a); return; } } }
                // More beasts than the pen can hold are not bred, only as many as are eaten.
                if (d == Do.FEED && now() > noFeed && lambs < 2 + p.keep / 3) { List<EntityAnimal> ready = free(l, true); if (ready.size() > 1 || !ready.isEmpty() && courting(l)) { set(d, p, nearest(ready, 1e9)); return; } }
            }
        }
        Estate.Pen p = e.pens.get(first);
        if (!p.loaded(w)) { return; }
        spot = p.middle(w);
        set(Do.TEND, p, null);
    }
    private boolean courting(List<EntityAnimal> l) { for (EntityAnimal a : l) { if (a.isInLove()) { return true; } } return false; }
    /** Grown ones nobody is busy with; love = only such as can be fed for a young one now. */
    private List<EntityAnimal> free(List<EntityAnimal> l, boolean love) { List<EntityAnimal> r = new java.util.ArrayList<EntityAnimal>(); for (EntityAnimal a : l) { if (!a.isChild() && !a.isInLove() && !taken(a) && (!love || a.getGrowingAge() == 0)) { r.add(a); } } return r; }
    private EntityAnimal nearest(List<EntityAnimal> l, double most) { EntityAnimal b = null; for (EntityAnimal a : l) { double d = a.getDistanceSq(me.npc); if (d < most && !taken(a)) { most = d; b = a; } } return b; }

    private int asked;
    private BlockPos to;
    /** Beside a beast, which goes on walking about. */
    private boolean at(EntityAnimal a) {
        if (a.getDistanceSq(me.npc) < 5.5) { me.walker.halt(); me.walker.stand(); me.look(new BlockPos(a.posX, a.posY + a.height / 2, a.posZ)); to = null; return true; }
        if (to == null || now() - asked > 30 && to.distanceSq(new BlockPos(a)) > 4) { to = new BlockPos(a); asked = now(); }
        Walker.Go g = me.reach(to, pen != null && pen.small() && pen.in(a) ? 2.3 : 1.6);
        if (g != Walker.Go.MOVING) { to = null; if (g == Walker.Go.FAILED && ++lost > 3) { lost = 0; since = -9999; } }
        return false;
    }
    private int lost;
    private boolean near(BlockPos p, double r) {
        Walker.Go g = me.reach(p, r);
        if (g == Walker.Go.FAILED) { since = -9999; }
        return g == Walker.Go.THERE;
    }

    /** A stray comes back on the rope. */
    private void fetch() {
        me.doing = Slaves.t("lovi ubežno žival", "fetches a stray");
        me.show(new ItemStack(Items.LEAD));
        if (!leads) { if (at(beast)) { beast.setLeashHolder(me.npc, true); leads = true; spot = pen.middle(w); w.playSound(null, beast.posX, beast.posY, beast.posZ, SoundEvents.ENTITY_LEASHKNOT_PLACE, SoundCategory.NEUTRAL, 0.6F, 1); me.cool(10); } return; }
        // The fence between them, or the rope is torn: he lifts the beast over it.
        boolean there = near(spot, pen.small() ? 2.3 : 1), torn = !beast.getLeashed() || now() - since > 900;
        if (!there && !torn) { return; }
        if (!pen.in(beast)) { beast.setPositionAndUpdate(spot.getX() + 0.5, spot.getY() + 0.1, spot.getZ() + 0.5); }
        beast.clearLeashed(true, false);
        leads = false;
        me.swing(); me.cool(20); drop();
    }

    private void feed() {
        me.doing = Slaves.t("krmi živino", "feeds the beasts");
        if (bag.isEmpty() || !beast.isBreedingItem(bag)) {
            if (!bag.isEmpty()) { me.get(bag); bag = ItemStack.EMPTY; }
            BlockPos c = me.crew.store.nearest(me.walker.cell());
            if (c == null || !me.crew.store.has(s -> beast.isBreedingItem(s))) { noFeed = now() + 1200; drop(); return; }
            if (!near(c, 2.3)) { return; }
            bag = me.crew.store.some(s -> beast.isBreedingItem(s), 8);
            me.look(c); me.swing();
            w.playSound(null, c, SoundEvents.BLOCK_CHEST_OPEN, SoundCategory.BLOCKS, 0.3F, 1.1F);
            me.cool(12);
            return;
        }
        me.show(bag);
        if (!at(beast)) { return; }
        ItemStack kept = bag;
        kept.shrink(1);
        me.swing();
        beast.setInLove(null);
        land().born++;
        me.cool(14);
        // The next one of the same kind, so that there are two of them.
        EntityAnimal a = nearest(free(pen.herd(w, false), true), 1e9);
        if (a != null && !kept.isEmpty()) { beast = a; since = now(); return; }
        drop();
    }

    private void kill(Estate e) {
        me.doing = Slaves.t("kolje za kuhinjo", "slaughters for the kitchen");
        me.show(new ItemStack(Items.IRON_AXE));
        if (!at(beast)) { return; }
        me.swing();
        if (++blows < 2) { me.cool(10); return; }
        beast.captureDrops = true;
        beast.capturedDrops.clear();
        beast.attackEntityFrom(DamageSource.causeMobDamage(me.npc), beast.getMaxHealth() * 20);
        beast.captureDrops = false;
        for (EntityItem i : beast.capturedDrops) { me.get(i.getItem()); }
        beast.capturedDrops.clear();
        if (!beast.isEntityAlive()) { e.slain++; }
        me.cool(24);
        drop();
    }

    // ---- the field

    private BlockPos cell;
    private Estate.Field field;
    private int looked = -999;

    private static final int NONE = 0, WATER = 1, REAP = 2, SOW = 3, TILL = 4, CLEAR = 5;
    private int need(Estate.Field f, BlockPos p, boolean seeds) {
        IBlockState soil = w.getBlockState(p.down()), on = w.getBlockState(p);
        Block b = soil.getBlock();
        if (f.wet(p.getX(), p.getZ())) { return soil.getMaterial() == net.minecraft.block.material.Material.WATER ? NONE : WATER; }
        if (on.getBlock() instanceof net.minecraft.block.BlockCrops) { return b == Blocks.FARMLAND && ((net.minecraft.block.BlockCrops) on.getBlock()).isMaxAge(on) ? REAP : NONE; }
        boolean plant = on.getMaterial() == net.minecraft.block.material.Material.PLANTS || on.getMaterial() == net.minecraft.block.material.Material.VINE;
        if (!w.isAirBlock(p)) { return plant || on.getMaterial() == net.minecraft.block.material.Material.SNOW ? CLEAR : NONE; }
        if (b == Blocks.FARMLAND) { return seeds ? SOW : NONE; }
        return b == Blocks.GRASS || b == Blocks.DIRT || b == Blocks.GRASS_PATH ? TILL : NONE;
    }
    private boolean kept(BlockPos p) { for (Worker o : me.crew.workers) { if (o != me && o.farm != null && p.equals(o.farm.cell)) { return true; } } return false; }

    /** False when nothing is to be done on any field. */
    boolean till() {
        Estate e = land();
        if (e == null || e.fields.isEmpty() && !e.bakes) { return false; }
        if (cell == null && e.bakes && bake(e)) { return true; }
        if (e.fields.isEmpty()) { return false; }
        if (cell == null) {
            if (now() - looked < 60 && looked <= now()) { return false; }
            double low = 1e9;
            for (Estate.Field f : e.fields) {
                if (!f.loaded(w)) { continue; }
                boolean seeds = seeds(f);
                for (int x = f.x0; x <= f.x1; x++) { for (int z = f.z0; z <= f.z1; z++) {
                    BlockPos p = new BlockPos(x, f.y, z);
                    int n = need(f, p, seeds);
                    if (n == NONE || kept(p)) { continue; }
                    double d = Math.sqrt(p.distanceSq(me.walker.cell())) + (n == WATER ? -50 : n == REAP ? -8 : 0);
                    if (d < low) { low = d; cell = p; field = f; }
                } }
            }
            if (cell == null) { looked = now(); return false; }
            since = now();
        }
        int n = need(field, cell, seeds(field));
        if (n == NONE || now() - since > 1200) { if (now() - since > 1200) { looked = now(); } cell = null; return true; }
        me.doing = n == REAP ? Slaves.t("žanje", "reaps") : n == SOW ? Slaves.t("seje", "sows") : n == WATER ? Slaves.t("koplje vodnjak na polju", "leads water to the field") : Slaves.t("orje", "tills the soil");
        if (n == SOW && !holds(field)) {
            BlockPos c = me.crew.store.nearest(me.walker.cell());
            if (c == null) { cell = null; looked = now(); return true; }
            if (!near(c, 2.3)) { if (since < 0) { cell = null; looked = now(); } return true; }
            if (!bag.isEmpty()) { me.get(bag); }
            final net.minecraft.item.Item i = Estate.seed(field.crop);
            bag = me.crew.store.some(s -> s.getItem() == i, 16);
            me.look(c); me.swing(); me.cool(10); since = now();
            if (bag.isEmpty()) { cell = null; looked = now(); }
            return true;
        }
        me.show(n == SOW ? bag : n == WATER ? new ItemStack(Items.WATER_BUCKET) : new ItemStack(Items.IRON_HOE));
        Walker.Go g = me.walker.near(cell, 2.2, false);
        if (g == Walker.Go.MOVING) { return true; }
        if (g == Walker.Go.FAILED) { cell = null; looked = now(); return true; }
        me.walker.stand();
        me.look(cell);
        me.swing();
        BlockPos under = cell.down();
        switch (n) {
            case WATER:
                w.setBlockState(under, Blocks.WATER.getDefaultState(), 3);
                // Under a board it does not freeze.
                w.setBlockState(cell, Blocks.WOODEN_SLAB.getStateFromMeta(1), 3);
                w.playSound(null, under, SoundEvents.ITEM_BUCKET_EMPTY, SoundCategory.BLOCKS, 1, 1);
                me.cool(30);
                break;
            case CLEAR: w.playEvent(2001, cell, Block.getStateId(w.getBlockState(cell))); w.setBlockToAir(cell); me.cool(6); return true;
            case TILL:
                w.setBlockState(under, Blocks.FARMLAND.getDefaultState().withProperty(net.minecraft.block.BlockFarmland.MOISTURE, 7), 3);
                w.playSound(null, under, SoundEvents.ITEM_HOE_TILL, SoundCategory.BLOCKS, 1, 1);
                me.cool(12);
                break;
            case SOW:
                bag.shrink(1);
                w.setBlockState(cell, Estate.plant(field.crop).getDefaultState(), 3);
                me.sound(cell, SoundType.PLANT, true);
                land().sown++;
                me.cool(8);
                break;
            case REAP: {
                IBlockState s = w.getBlockState(cell);
                NonNullList<ItemStack> l = NonNullList.create();
                s.getBlock().getDrops(l, w, cell, s, 0);
                w.playEvent(2001, cell, Block.getStateId(s));
                // One seed goes back into the ground at once.
                net.minecraft.item.Item seed = ((net.minecraft.block.BlockCrops) s.getBlock()).getItem(w, cell, ((net.minecraft.block.BlockCrops) s.getBlock()).withAge(0)).getItem();
                boolean back = false;
                for (ItemStack d : l) { if (!back && d.getItem() == seed && !d.isEmpty()) { d.shrink(1); back = true; } }
                if (back) { w.setBlockState(cell, ((net.minecraft.block.BlockCrops) s.getBlock()).withAge(0), 3); } else { w.setBlockToAir(cell); }
                for (ItemStack d : l) { me.get(d); }
                ((WorldServer) w).spawnParticle(EnumParticleTypes.VILLAGER_HAPPY, cell.getX() + 0.5, cell.getY() + 0.5, cell.getZ() + 0.5, 3, 0.3, 0.2, 0.3, 0);
                land().reaped++;
                me.cool(9);
                break;
            }
            default:
        }
        cell = null;
        return true;
    }
    // ---- M50: the hearth

    private BlockPos oven;
    private int stands, idleHearth;
    private ItemStack done = ItemStack.EMPTY;
    private static boolean ore(ItemStack s) { net.minecraft.item.Item i = net.minecraft.item.crafting.FurnaceRecipes.instance().getSmeltingResult(s).getItem(); return i == Items.IRON_INGOT || i == Items.GOLD_INGOT; }
    private static boolean raw(ItemStack s) { return s.getItem() instanceof net.minecraft.item.ItemFood && s.getItem() != Items.POTATO && net.minecraft.item.crafting.FurnaceRecipes.instance().getSmeltingResult(s).getItem() instanceof net.minecraft.item.ItemFood; }
    /** Three sheaves make a loaf, raw meat gets over the fire, and when all have bread the ore becomes iron. One of them at a time; true while he is at it. */
    private boolean bake(Estate e) {
        if (oven == null) {
            if (now() < idleHearth) { return false; }
            idleHearth = now() + 100;
            for (Worker o : me.crew.workers) { if (o != me && o.farm != null && o.farm.oven != null) { return false; } }
            Store s = me.crew.store;
            int bread = s.count(x -> x.getItem() == Items.BREAD), wheat = s.count(x -> x.getItem() == Items.WHEAT), men = Math.max(4, me.crew.members.size());
            java.util.function.Predicate<ItemStack> f = wheat >= 3 && bread < men * 4 ? x -> x.getItem() == Items.WHEAT : s.has(Husbandry::raw) ? Husbandry::raw : s.count(Husbandry::ore) >= 8 && s.has(x -> x.getItem() == Items.COAL) ? Husbandry::ore : null;
            if (f == null) { return false; }
            wants = f;
            oven = e.hearth != null && w.isBlockLoaded(e.hearth) ? e.hearth : s.nearest(me.walker.cell());
            if (oven == null) { return false; }
            stands = 0; since = now(); done = ItemStack.EMPTY;
            if (!bag.isEmpty()) { me.get(bag); bag = ItemStack.EMPTY; }
        }
        if (now() - since > 1600) { drop(); idleHearth = now() + 1200; return true; }
        me.doing = done.isEmpty() ? Slaves.t("gre po zaloge za ognjišče", "fetches for the hearth") : done.getItem() == Items.BREAD ? Slaves.t("peče kruh", "bakes bread") : done.getItem() instanceof net.minecraft.item.ItemFood ? Slaves.t("kuha", "cooks") : Slaves.t("tali rudo", "smelts ore");
        if (bag.isEmpty()) {
            BlockPos c = me.crew.store.nearest(oven);
            if (c == null) { drop(); return true; }
            if (!near(c, 2.3)) { return true; }
            bag = me.crew.store.some(wants, 24);
            me.look(c); me.swing(); me.cool(10);
            w.playSound(null, c, SoundEvents.BLOCK_CHEST_OPEN, SoundCategory.BLOCKS, 0.3F, 1.1F);
            if (bag.isEmpty() || bag.getItem() == Items.WHEAT && bag.getCount() < 3) { drop(); return true; }
            if (bag.getItem() == Items.WHEAT) { done = new ItemStack(Items.BREAD, bag.getCount() / 3); int over = bag.getCount() % 3; if (over > 0) { bag.shrink(over); me.get(new ItemStack(Items.WHEAT, over)); } }
            else { done = net.minecraft.item.crafting.FurnaceRecipes.instance().getSmeltingResult(bag).copy(); done.setCount(done.getCount() * bag.getCount()); if (ore(bag)) { me.crew.store.some(x -> x.getItem() == Items.COAL, Math.max(1, bag.getCount() / 8)); } }
            return true;
        }
        me.show(bag);
        if (stands == 0 && !near(oven, 2.3)) { return true; }
        me.walker.halt(); me.walker.stand(); me.look(oven);
        stands++;
        if (stands % 14 == 1) { me.swing(); w.playSound(null, oven, done.getItem() == Items.BREAD && stands < 90 ? SoundEvents.BLOCK_CLOTH_HIT : SoundEvents.BLOCK_FURNACE_FIRE_CRACKLE, SoundCategory.BLOCKS, 0.8F, 0.9F + me.npc.getRNG().nextFloat() * 0.2F); }
        if (stands % 6 == 0) { ((WorldServer) w).spawnParticle(stands < 90 && done.getItem() == Items.BREAD ? EnumParticleTypes.CLOUD : EnumParticleTypes.SMOKE_NORMAL, oven.getX() + 0.5, oven.getY() + 1.1, oven.getZ() + 0.5, 2, 0.2, 0.1, 0.2, 0.01); if (stands > 90) { ((WorldServer) w).spawnParticle(EnumParticleTypes.FLAME, oven.getX() + 0.5, oven.getY() + 0.5, oven.getZ() + 0.5, 1, 0.3, 0.2, 0.3, 0.01); } }
        if (stands < 200) { return true; }
        if (done.getItem() == Items.IRON_INGOT || done.getItem() == Items.GOLD_INGOT) { e.smelted += done.getCount(); } else { e.baked += done.getCount(); }
        noppes.npcs.LogWriter.info("RWSLAVE hearth " + me.npc.getName() + ": " + done);
        bag = ItemStack.EMPTY;
        me.get(done);
        me.show(done);
        w.playSound(null, oven, SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.NEUTRAL, 0.5F, 1);
        if (me.life() != null) { me.life().say(e.smelted > 0 && !(done.getItem() instanceof net.minecraft.item.ItemFood) ? "smelted" : "baked", 0.8F); }
        done = ItemStack.EMPTY;
        // To the chest with it at once, for somebody is hungry.
        me.bring();
        drop();
        return true;
    }
    private java.util.function.Predicate<ItemStack> wants;

    private boolean holds(Estate.Field f) { return !bag.isEmpty() && bag.getItem() == Estate.seed(f.crop); }
    private boolean seeds(final Estate.Field f) { return holds(f) || me.crew.store.has(s -> s.getItem() == Estate.seed(f.crop)); }

    String text() { return oven != null ? "hearth " + stands : what != null ? what + (pen == null ? "" : " " + pen.beast) : cell != null ? "field " + cell : ""; }
}
