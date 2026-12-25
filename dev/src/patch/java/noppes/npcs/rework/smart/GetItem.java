package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.crafting.IShapedRecipe;

/** "I need three iron ingots": from the chest, by hand, at the table, from the furnace, out of the ground or off an animal, with every step before that. */
final class GetItem extends Act {
    final Know.Thing t;
    final int n;
    private int fails;
    private boolean fetched;

    GetItem(String thing, int n) { this(Know.thing(thing), n); }
    GetItem(Know.Thing t, int n) { this.t = t; this.n = n; }

    @Override String text() { return n + "x " + (t == null ? "?" : t.name.replace("minecraft:", "")); }

    @Override R tick(Mind m) {
        if (t == null) { return fail("nobody knows how to get it"); }
        if (busy(m)) { return R.RUN; }
        int have = m.pack.count(s -> t.test(s) && !Pack.spent(s));
        if (have >= n) { return R.DONE; }
        if (last == R.FAIL) { last = R.DONE; noppes.npcs.LogWriter.info("RWSMART " + m.npc.getName() + " no " + text() + ": " + lastWhy); if (++fails > 5) { return fail(lastWhy); } if (fails > 1) { return begin(new Acts.Wander(20)); } }
        if (!fetched) { fetched = true; BlockPos chest = Acts.Fetch.where(m, t); if (chest != null) { return begin(new Acts.Fetch(chest, t, n - have)); } }
        if (t.sources.isEmpty()) { return fail("no way to get " + t.name); }
        Know.Source s = t.sources.get(Math.min(fails, t.sources.size() - 1) % t.sources.size());
        switch (s.how) {
            case "planks": {
                int logs = (n - have + 3) / 4;
                if (m.pack.count(Know.thing("log")::test) < 1) { return begin(new GetItem("log", Math.max(1, logs))); }
                return begin(new Craft(null, "planks", logs));
            }
            case "craft": return begin(new Craft(s.recipe, t.name, (n - have + s.recipe.getRecipeOutput().getCount() - 1) / s.recipe.getRecipeOutput().getCount()));
            case "smelt": return begin(new Smelt(s.from, s.fromMeta, t, n));
            case "mine": return begin(new Mine(t, s, n));
            case "kill": return begin(new Hunt(t, s.prey, n));
            default: return fail("?");
        }
    }

    // ------------------------------------------------------------------ crafting

    /** Makes a recipe a number of times; gets what is missing first. Without a recipe: planks out of logs. */
    static final class Craft extends Act {
        private final IRecipe r;
        private final String name;
        private int times, fails, wait;
        private Station table;

        Craft(IRecipe r, String name, int times) { this.r = r; this.name = name; this.times = Math.max(1, times); }

        @Override String text() { return "izdelujem " + name.replace("minecraft:", ""); }

        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (last == R.FAIL) { last = R.DONE; if (++fails > 3) { return fail(lastWhy); } }
            if (times <= 0) { return R.DONE; }
            boolean big = r != null && !r.canFit(2, 2);
            Know.Thing lack = null;
            int lackN = 0;
            if (r == null) { if (!m.pack.has(Know.thing("log")::test)) { return R.DONE; } }
            else {
                // Ingredients that mean the same thing are counted together.
                Map<String, Know.Thing> things = new LinkedHashMap<String, Know.Thing>();
                Map<String, Integer> need = new LinkedHashMap<String, Integer>();
                for (Ingredient in : r.getIngredients()) {
                    if (in == Ingredient.EMPTY || in.getMatchingStacks().length == 0) { continue; }
                    Know.Thing t = Know.of(in, m.pack);
                    if (t == null) { return fail("no idea about an ingredient"); }
                    things.put(t.name, t);
                    Integer c = need.get(t.name);
                    need.put(t.name, (c == null ? 0 : c) + 1);
                }
                for (Map.Entry<String, Integer> e : need.entrySet()) {
                    Know.Thing t = things.get(e.getKey());
                    int want = Math.min(e.getValue() * times, 64 * 2);
                    // The most worked thing first: sticks eat planks.
                    if (m.pack.count(t::test) < want && (lack == null || !t.name.equals("planks") && !t.name.equals("log"))) { lack = t; lackN = want; }
                }
            }
            if (lack != null) { return begin(new GetItem(lack, lackN)); }
            if (big) {
                if (table == null) { table = new Station(Blocks.CRAFTING_TABLE, "crafting_table"); }
                if (table.at == null || m.at(table.at).getBlock() != Blocks.CRAFTING_TABLE || m.hands.distance(table.at) > Hands.REACH) { return begin(table = new Station(Blocks.CRAFTING_TABLE, "crafting_table")); }
                m.hands.look(table.at);
            }
            if (m.body.moving()) { m.body.halt(); }
            if (++wait < 6) { return R.RUN; }
            wait = 0;
            if (!make(m, r)) { if (++fails > 3) { return fail("the recipe does not work out"); } return R.RUN; }
            m.npc.swingArm(EnumHand.MAIN_HAND);
            m.npc.world.playSound(null, m.npc.posX, m.npc.posY, m.npc.posZ, net.minecraft.init.SoundEvents.UI_BUTTON_CLICK, net.minecraft.util.SoundCategory.NEUTRAL, 0.15F, 1.4F);
            times--;
            if (times <= 0 && table != null && table.mine) { return begin(new Acts.TakeUp(table.at)); }
            return R.RUN;
        }

        private static final Container NONE = new Container() { @Override public boolean canInteractWith(net.minecraft.entity.player.EntityPlayer p) { return true; } };

        static boolean make(Mind m, IRecipe r) {
            InventoryCrafting grid = new InventoryCrafting(NONE, 3, 3) { @Override public void setInventorySlotContents(int i, ItemStack s) { super.setInventorySlotContents(i, s); } };
            int[] used = new int[9];
            java.util.Arrays.fill(used, -1);
            if (r == null) {
                int s = m.pack.slot(Know.thing("log")::test);
                if (s < 0) { return false; }
                used[0] = s;
                grid.setInventorySlotContents(0, one(m.pack.getStackInSlot(s)));
                r = CraftingManager.findMatchingRecipe(grid, m.npc.world);
                if (r == null) { return false; }
            } else {
                int width = r instanceof IShapedRecipe ? ((IShapedRecipe) r).getRecipeWidth() : 3;
                int[] taken = new int[m.pack.getSlots()];
                List<Ingredient> in = r.getIngredients();
                for (int i = 0; i < in.size(); i++) {
                    if (in.get(i) == Ingredient.EMPTY || in.get(i).getMatchingStacks().length == 0) { continue; }
                    int cell = i / width * 3 + i % width;
                    for (int s = 0; s < taken.length && used[cell] < 0; s++) {
                        ItemStack st = m.pack.getStackInSlot(s);
                        if (!st.isEmpty() && st.getCount() > taken[s] && in.get(i).apply(st)) { used[cell] = s; taken[s]++; grid.setInventorySlotContents(cell, one(st)); }
                    }
                    if (used[cell] < 0) { return false; }
                }
                if (!r.matches(grid, m.npc.world)) { return false; }
            }
            ItemStack out = r.getCraftingResult(grid);
            if (out.isEmpty()) { return false; }
            List<ItemStack> rest = r.getRemainingItems(grid);
            for (int s : used) { if (s >= 0) { m.pack.extractItem(s, 1, false); } }
            for (ItemStack s : rest) { if (!s.isEmpty()) { m.keep(s); } }
            m.keep(out.copy());
            return true;
        }

        private static ItemStack one(ItemStack s) { ItemStack c = s.copy(); c.setCount(1); return c; }
    }

    // ------------------------------------------------------------------ table and furnace

    /** A table or furnace within reach: one that stands near, or one he puts down. */
    static final class Station extends Act {
        private final Block block;
        private final String item;
        BlockPos at;
        /** He put it there himself and may take it along again. */
        boolean mine;
        private int fails;

        Station(Block block, String item) { this.block = block; this.item = item; }
        @Override String text() { return "delam pri " + item; }

        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (last == R.FAIL) { last = R.DONE; if (++fails > 3) { return fail(lastWhy); } }
            if (at != null) {
                Block b = m.at(at).getBlock();
                if (b != block && !(block == Blocks.FURNACE && b == Blocks.LIT_FURNACE)) { at = null; return R.RUN; }
                if (m.hands.distance(at) <= Hands.REACH - 0.3) { m.body.halt(); return R.DONE; }
                Body.Way w = m.body.nextTo(at);
                if (w != Body.Way.MOVING) { m.ban(at); at = null; if (++fails > 3) { return fail("cannot get to the " + item); } }
                return R.RUN;
            }
            at = Atlas.of(m.npc.world).best(m.npc.world, m.feet(), 1, new Block[] {block}, p -> m.banned(p) || !m.own(p.toLong()) || p.distanceSq(m.feet()) > 20 * 20 || block == Blocks.FURNACE && !idle(m, p) ? Double.POSITIVE_INFINITY : Math.sqrt(p.distanceSq(m.feet())));
            if (at != null) { return R.RUN; }
            Item it = Item.getItemFromBlock(block);
            if (!m.pack.has(s -> s.getItem() == it)) { return begin(new GetItem(item, 1)); }
            BlockPos spot = spot(m);
            if (spot == null) { if (++fails > 4) { return fail("no room for the " + item); } return begin(new Acts.Wander(6)); }
            if (m.body.moving()) { m.body.halt(); }
            if (m.at(spot).getMaterial() != net.minecraft.block.material.Material.AIR && !m.at(spot).getBlock().isReplaceable(m.npc.world, spot)) { m.hands.digTo(spot); return age > 400 ? fail("cannot clear a spot") : R.RUN; }
            if (m.hands.place(spot, s -> s.getItem() == it)) { at = spot; mine = true; }
            else { m.ban(spot, 200); if (++fails > 6) { return fail("cannot place the " + item); } }
            return R.RUN;
        }

        private boolean idle(Mind m, BlockPos p) { TileEntity t = m.npc.world.getTileEntity(p); return t instanceof TileEntityFurnace && ((TileEntityFurnace) t).isEmpty(); }

        static BlockPos spot(Mind m) {
            BlockPos f = m.feet();
            World w = m.npc.world;
            BlockPos dig = null;
            for (int r = 1; r <= 2; r++) { for (int y = 0; y >= -1; y--) { for (int x = -r; x <= r; x++) { for (int z = -r; z <= r; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) != r) { continue; }
                BlockPos p = f.add(x, y, z);
                if (m.banned(p) || !w.getBlockState(p.down()).isOpaqueCube()) { continue; }
                IBlockState s = w.getBlockState(p);
                if (s.getMaterial().isLiquid()) { continue; }
                if (s.getBlock().isReplaceable(w, p) && w.checkNoEntityCollision(new net.minecraft.util.math.AxisAlignedBB(p)) && m.hands.sight(p).equals(p)) { return p; }
                if (dig == null && y == 0 && r == 1 && x * z == 0 && m.rules.mayBreak(p, s)) { dig = p; }
            } } } }
            return dig;
        }
    }

    // ------------------------------------------------------------------ smelting

    static final class Smelt extends Act implements Mind.Patient {
        @Override public boolean waiting() { return full && sub == null; }
        private final Item from;
        private final int meta;
        private final Know.Thing out;
        private final int n;
        private final List<BlockPos> ovens = new ArrayList<BlockPos>();
        private final List<BlockPos> toTake = new ArrayList<BlockPos>();
        private Station station;
        private int fails, waited, loaded;
        private boolean full;

        Smelt(Item from, int meta, Know.Thing out, int n) { this.from = from; this.meta = meta; this.out = out; this.n = n; }
        @Override String text() { return "talim " + out.name.replace("minecraft:", ""); }

        private boolean raw(ItemStack s) { return s.getItem() == from && (meta < 0 || s.getMetadata() == meta); }

        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (last == R.FAIL) { last = R.DONE; if (++fails > 3) { return fail(lastWhy); } }
            if (station != null && station.at != null) { if (!ovens.contains(station.at)) { ovens.add(station.at); if (station.mine) { toTake.add(station.at); } } station = null; }
            int missing = n - m.pack.count(out::test);
            if (!full) {
                if (missing <= 0) { return clear(m); }
                if (m.pack.count(this::raw) < missing) { return begin(new GetItem(Know.of(from), missing)); }
                double burn = fuel(m);
                if (burn < missing) {
                    // Coal when there is a pickaxe, wood otherwise.
                    if (m.pack.pickTier() >= 0 && fails == 0) { return begin(new GetItem("coal", m.pack.count(Know.thing("coal")::test) + (missing - (int) burn + 7) / 8)); }
                    return begin(new GetItem("log", m.pack.count(Know.thing("log")::test) + (int) Math.ceil((missing - burn) / 1.5)));
                }
                int wantOvens = missing >= 16 ? 2 : 1;
                if (ovens.size() < wantOvens) {
                    if (ovens.size() == 1 && m.pack.count(Item.getItemFromBlock(Blocks.COBBLESTONE)) < 8 && !m.pack.has(s -> s.getItem() == Item.getItemFromBlock(Blocks.FURNACE))) { /* one will do */ }
                    else { return begin(station = new Station(Blocks.FURNACE, "furnace")); }
                }
                int each = (missing + ovens.size() - 1) / ovens.size();
                for (BlockPos p : ovens) {
                    TileEntityFurnace f = oven(m, p);
                    if (f == null || m.hands.distance(p) > Hands.REACH + 1) { ovens.remove(p); return R.RUN; }
                    int k = Math.min(each, Math.min(64, m.pack.count(this::raw)));
                    if (k <= 0) { continue; }
                    ItemStack in = join(m.pack.take(this::raw, k));
                    f.setInventorySlotContents(0, in);
                    loaded += in.getCount();
                    ItemStack fu = fuelFor(m, in.getCount());
                    f.setInventorySlotContents(1, fu);
                    f.markDirty();
                }
                m.npc.swingArm(EnumHand.MAIN_HAND);
                full = true;
                waited = 0;
                return R.RUN;
            }
            // Waiting by the fire.
            waited++;
            boolean left = false;
            for (BlockPos p : new ArrayList<BlockPos>(ovens)) {
                TileEntityFurnace f = oven(m, p);
                if (f == null) { ovens.remove(p); continue; }
                if (!f.getStackInSlot(0).isEmpty()) {
                    left = true;
                    if (!f.isBurning() && f.getStackInSlot(1).isEmpty() && waited > 20) { ItemStack fu = fuelFor(m, f.getStackInSlot(0).getCount()); if (fu.isEmpty()) { full = false; pull(m, f); return R.RUN; } f.setInventorySlotContents(1, fu); }
                }
                if (m.hands.distance(p) > Hands.REACH) { if (m.body.nextTo(p) == Body.Way.FAILED && waited > 600) { return fail("lost the furnace"); } return R.RUN; }
            }
            if (!ovens.isEmpty() && waited % 40 == 0) { m.hands.look(ovens.get(waited / 40 % ovens.size())); }
            if (left && waited < loaded * 210 + 400) { return R.RUN; }
            for (BlockPos p : ovens) { TileEntityFurnace f = oven(m, p); if (f != null) { pull(m, f); } }
            full = false;
            return R.RUN;
        }

        private R clear(Mind m) { if (!toTake.isEmpty()) { return begin(new Acts.TakeUp(toTake.remove(0))); } return R.DONE; }

        private void pull(Mind m, TileEntityFurnace f) { for (int i = 0; i < 3; i++) { ItemStack s = f.removeStackFromSlot(i); if (!s.isEmpty()) { m.keep(s); } } f.markDirty(); }

        private TileEntityFurnace oven(Mind m, BlockPos p) { TileEntity t = m.npc.world.getTileEntity(p); return t instanceof TileEntityFurnace ? (TileEntityFurnace) t : null; }

        private static ItemStack join(List<ItemStack> l) { ItemStack a = ItemStack.EMPTY; for (ItemStack s : l) { if (a.isEmpty()) { a = s; } else { a.grow(s.getCount()); } } return a; }

        private static double worth(ItemStack s) { return Know.thing("coal").test(s) ? 8 : Know.thing("log").test(s) || Know.thing("planks").test(s) ? 1.5 : 0; }
        private static double fuel(Mind m) { double b = 0; for (ItemStack s : m.pack.all()) { b += worth(s) * s.getCount(); } return b; }

        private static ItemStack fuelFor(Mind m, int items) {
            for (String kind : new String[] {"coal", "log", "planks"}) {
                Know.Thing t = Know.thing(kind);
                if (!m.pack.has(t::test)) { continue; }
                ItemStack first = m.pack.find(t::test).copy();
                int k = (int) Math.ceil(items / worth(first));
                List<ItemStack> l = m.pack.take(s -> ItemStack.areItemsEqual(s, first), Math.min(64, k));
                return join(l);
            }
            return ItemStack.EMPTY;
        }

        static boolean cooks(ItemStack s) { return !FurnaceRecipes.instance().getSmeltingResult(s).isEmpty(); }
    }

    // ------------------------------------------------------------------ mining

    static final class Mine extends Act {
        private static final String[] PICK = {"wooden_pickaxe", "stone_pickaxe", "iron_pickaxe", "diamond_pickaxe"};
        private final Know.Thing t;
        private final Know.Source s;
        private final int n;
        private BlockPos goal;
        private int fails, digging, tunnel, turn, tunnelFails, surface;

        Mine(Know.Thing t, Know.Source s, int n) { this.t = t; this.s = s; this.n = n; }
        @Override String text() { return "kopljem " + t.name.replace("minecraft:", ""); }

        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            if (last == R.FAIL) { last = R.DONE; if (++fails > 8) { return fail(lastWhy); } }
            if (m.pack.count(t::test) >= n) { return R.DONE; }
            if (s.tier >= 0 && m.pack.pickTier() < s.tier) { return begin(new GetItem(PICK[s.tier], 1)); }
            if (goal != null) {
                IBlockState b = m.at(goal);
                if (!wanted(b.getBlock())) { goal = null; digging = 0; m.body.halt(); return R.RUN; }
                if (m.hands.distance(goal) <= Hands.REACH && (m.npc.onGround || m.npc.isInWater() || m.npc.isOnLadder())) {
                    BlockPos hit = m.hands.sight(goal);
                    if (hit.equals(goal) || m.rules.mayBreak(hit, m.at(hit))) {
                        if (m.body.moving()) { m.body.halt(); }
                        if (danger(m, goal)) { m.ban(goal, 24000); goal = null; return R.RUN; }
                        if (m.hands.digTo(goal)) { goal = null; digging = 0; }
                        else if (++digging > 900) { m.ban(goal); goal = null; digging = 0; }
                        return R.RUN;
                    }
                }
                Body.Way w = m.body.nextTo(goal);
                if (w == Body.Way.MOVING) { return R.RUN; }
                if (w == Body.Way.THERE && ++digging < 40) { m.hands.look(goal); return R.RUN; }
                m.ban(goal);
                goal = null;
                digging = 0;
                return R.RUN;
            }
            boolean all = true;
            goal = find(m);
            all = known;
            if (goal != null) { m.team.claim(goal, m); return R.RUN; }
            if (!all) { return R.RUN; }
            // None in sight. Things of the surface: walk on. Things of the deep: go down and drive a tunnel.
            if (s.level < 0) {
                if (m.npc.posY < 58 && m.npc.world.provider.isSurfaceWorld() && surface++ < 3) { return begin(new Acts.Surface()); }
                return begin(new Acts.Explore(t.name));
            }
            if (m.npc.world.provider.getDimension() != 0) { return begin(new Acts.Explore(t.name)); }
            if (s.level < 30 && tunnel == 0) {
                // A long time below: what one cannot make there comes along.
                if (m.pack.pickTier() < 1) { return begin(new GetItem("stone_pickaxe", 1)); }
                if (m.pack.count(Items.STICK) < 6 && fails < 3) { return begin(new GetItem("stick", 8)); }
                if (m.pack.count(Know.thing("planks")::test) < 4 && !m.pack.has(x -> x.getItem() == Item.getItemFromBlock(Blocks.CRAFTING_TABLE)) && fails < 3) { return begin(new GetItem("planks", 6)); }
            }
            int level = s.level + (int) (m.npc.getEntityId() % 3) - 1;
            if (s.blocks[0] == Blocks.STONE) { level = Math.max(12, Math.min(level, (int) m.npc.posY - 6)); }
            if (m.npc.posY > level + 3 || m.npc.posY < level - 8) {
                Body.Way w = m.body.level(level);
                if (w == Body.Way.FAILED) { if (++tunnelFails > 3) { return fail("no way down"); } return begin(new Acts.Wander(16)); }
                if (w == Body.Way.MOVING) { return R.RUN; }
            }
            // Main tunnel straight on, a new direction when it ends at water, lava or a player's wall.
            int dir = (m.team.index(m) + turn) & 3;
            net.minecraft.util.EnumFacing f = net.minecraft.util.EnumFacing.getHorizontal(dir);
            if (from == null) { from = new BlockPos(m.npc.posX, level, m.npc.posZ); }
            BlockPos to = from.offset(f, 12);
            Body.Way w = m.body.near(to, 1);
            tunnel++;
            if (w == Body.Way.THERE) { from = to; }
            else if (w == Body.Way.FAILED) { from = null; turn++; if (++tunnelFails > 12) { return fail("tunnel after tunnel and nothing"); } }
            return R.RUN;
        }

        private BlockPos from;

        private static boolean name(ItemStack s, String item) { return String.valueOf(s.getItem().getRegistryName()).equals("minecraft:" + item); }

        private boolean wanted(Block b) { for (Block k : s.blocks) { if (k == b) { return true; } } return false; }

        /** Behind it is lava, or it holds up what he stands on over an abyss. */
        private static boolean danger(Mind m, BlockPos p) {
            for (net.minecraft.util.EnumFacing f : net.minecraft.util.EnumFacing.values()) {
                if (m.at(p.offset(f)).getMaterial() == net.minecraft.block.material.Material.LAVA && (f == net.minecraft.util.EnumFacing.UP || p.getY() >= m.feet().getY())) {
                    return m.at(p).getBlock() != Blocks.DIAMOND_ORE && m.at(p).getBlock() != Blocks.OBSIDIAN;
                }
            }
            return false;
        }

        private boolean known = true;

        private BlockPos find(Mind m) {
            known = true;
            BlockPos me = m.feet();
            World w = m.npc.world;
            if (!Atlas.RARE.contains(s.blocks[0])) { return around(m, me, 6); }
            Atlas a = Atlas.of(w);
            BlockPos b = a.best(w, me, 3, s.blocks, p -> score(m, me, p));
            known = a.complete;
            return b;
        }

        private double score(Mind m, BlockPos me, BlockPos p) {
            double d = Math.sqrt(p.distanceSq(me)) + Math.abs(p.getY() - me.getY()) * 0.6;
            if (d > 60 || m.banned(p) || m.team.taken(p, m)) { return Double.POSITIVE_INFINITY; }
            IBlockState b = m.at(p);
            if (b.getBlock() instanceof net.minecraft.block.BlockLog) { if (!tree(m, p)) { return Double.POSITIVE_INFINITY; } d += Math.max(0, p.getY() - me.getY() - 5) * 4; }
            else if (!m.rules.mayBreak(p, b)) { return Double.POSITIVE_INFINITY; }
            // Ore in the open one sees from afar; behind stone only a miner's nose for a few blocks helps.
            else if (d > 6 && !Atlas.open(m.npc.world, p)) { return Double.POSITIVE_INFINITY; }
            // A pit full of water or lava is no place to dig sand.
            if (m.at(p.up()).getMaterial().isLiquid()) { d += 25; }
            return d;
        }

        private BlockPos around(Mind m, BlockPos me, int r) {
            BlockPos best = null;
            double low = Double.MAX_VALUE;
            World w = m.npc.world;
            for (int y = -4; y <= 4; y++) { for (int x = -r; x <= r; x++) { for (int z = -r; z <= r; z++) {
                BlockPos p = me.add(x, y, z);
                double d = x * x + y * y + z * z + (y < 0 ? 3 : 0);
                if (d >= low || !wanted(w.getBlockState(p).getBlock()) || m.banned(p) || x == 0 && z == 0 && y < 0 || !Atlas.open(w, p) || !m.rules.mayBreak(p, w.getBlockState(p))) { continue; }
                low = d; best = p;
            } } }
            return best;
        }

        /** A log that grew: leaves at its top, and nobody of ours built it. */
        static boolean tree(Mind m, BlockPos p) {
            if (m.rules.granted.contains(p.toLong())) { return true; }
            BlockPos q = p;
            for (int i = 0; i < 14 && m.at(q.up()).getBlock() instanceof net.minecraft.block.BlockLog; i++) { q = q.up(); }
            int leaves = 0;
            for (BlockPos l : BlockPos.getAllInBoxMutable(q.add(-1, -1, -1), q.add(1, 1, 1))) {
                IBlockState b = m.at(l);
                if (b.getBlock() instanceof net.minecraft.block.BlockLeaves && b.getValue(net.minecraft.block.BlockLeaves.DECAYABLE)) { leaves++; }
            }
            if (leaves < 3) { return false; }
            m.rules.granted.add(p.toLong());
            return true;
        }
    }

    // ------------------------------------------------------------------ hunting

    /** Kills animals or monsters for what they drop. */
    static final class Hunt extends Act {
        private final Know.Thing t;
        private final Class<? extends EntityLivingBase>[] prey;
        private final int n;
        private EntityLivingBase now;
        private BlockPos fell;
        private int loot, nothing;

        Hunt(Know.Thing t, Class<? extends EntityLivingBase>[] prey, int n) { this.t = t; this.prey = prey; this.n = n; }
        @Override String text() { return "lovim za " + t.name.replace("minecraft:", ""); }
        @Override void stop(Mind m) { super.stop(m); if (now != null) { m.fight.leave(); } m.seeking = null; }

        @Override R tick(Mind m) {
            if (busy(m)) { return R.RUN; }
            m.seeking = prey[0];
            if (now != null) {
                if (now.isEntityAlive() && m.fight.hunting(now)) { fell = new BlockPos(now); return R.RUN; }
                if (!now.isEntityAlive()) { loot = 80; }
                now = null;
            }
            if (loot > 0) {
                loot--;
                EntityItem e = lying(m, fell == null ? m.feet() : fell);
                if (e != null) { if (m.body.near(new BlockPos(e), 0) != Body.Way.FAILED) { return R.RUN; } loot = 0; }
                else if (loot < 50) { loot = 0; }
                return R.RUN;
            }
            if (m.pack.count(t::test) >= n) { return R.DONE; }
            EntityLivingBase best = null;
            double low = Double.MAX_VALUE;
            for (EntityLivingBase e : m.npc.world.getEntitiesWithinAABB(EntityLivingBase.class, m.npc.getEntityBoundingBox().grow(56, 24, 56))) {
                if (!e.isEntityAlive() || !is(e) || m.fight.hopeless(e) || e.isChild() || e.hasCustomName() || m.team.taken(new BlockPos(e.getEntityId(), 0, 7), m)) { continue; }
                double d = m.npc.getDistanceSq(e) + Math.pow(e.posY - m.npc.posY, 2) * 3;
                if (e instanceof EntityEnderman && m.npc.getHealth() < 14) { d += 4000; }
                if (d < low) { low = d; best = e; }
            }
            if (best != null) {
                nothing = 0;
                now = best;
                m.team.claim(new BlockPos(now.getEntityId(), 0, 7), m);
                m.fight.hunt(now);
                return R.RUN;
            }
            if (++nothing < 20) { return R.RUN; }
            nothing = 0;
            return begin(new Acts.Explore(t.name));
        }

        private boolean is(EntityLivingBase e) { for (Class<?> c : prey) { if (c.isInstance(e)) { return true; } } return false; }

        private EntityItem lying(Mind m, BlockPos p) {
            EntityItem best = null;
            double low = Double.MAX_VALUE;
            for (EntityItem e : m.npc.world.getEntitiesWithinAABB(EntityItem.class, new net.minecraft.util.math.AxisAlignedBB(p).grow(7, 4, 7))) {
                if (e.isDead || Know.junk(e.getItem()) && !t.test(e.getItem())) { continue; }
                double d = e.getDistanceSq(m.npc);
                if (d < low) { low = d; best = e; }
            }
            return best;
        }
    }
}
