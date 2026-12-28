package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntityRabbit;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArrow;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

/** What a player who knows Minecraft knows: where things come from, what is worth keeping and what may be dug up. */
public final class Know {
    private Know() { }

    /** One way to get an item. */
    public static final class Source {
        final String how;                       // mine, smelt, kill, craft
        Block[] blocks = {};                    // mine
        int tier;                               // mine: pickaxe level needed, -1 = by hand
        int level = -1;                         // mine: the height at which to dig when none is in sight
        Item from; int fromMeta = -1;           // smelt
        Class<? extends EntityLivingBase>[] prey; // kill
        IRecipe recipe;                         // craft
        Source(String how) { this.how = how; }
    }

    /** A wanted thing: a group name (log, planks, meat ...) or one item. */
    public static final class Thing {
        public final String name;
        final Predicate<ItemStack> is;
        final List<Source> sources = new ArrayList<Source>();
        Thing(String name, Predicate<ItemStack> is) { this.name = name; this.is = is; }
        public boolean test(ItemStack s) { return !s.isEmpty() && is.test(s); }
        @Override public String toString() { return name; }
    }

    private static final Map<String, Thing> THINGS = new HashMap<String, Thing>();
    static final Set<Block> NATURAL = new HashSet<Block>();
    private static final Set<Item> FILLER = new HashSet<Item>(), JUNK = new HashSet<Item>(), KEEP = new HashSet<Item>();
    private static boolean ready;

    private static Thing thing(String name, Predicate<ItemStack> is) { Thing t = new Thing(name, is); THINGS.put(name, t); return t; }
    private static Thing item(Item i) { String n = i.getRegistryName().toString(); Thing t = THINGS.get(n); return t != null ? t : thing(n, s -> s.getItem() == i); }
    private static Thing item(Block b) { return item(Item.getItemFromBlock(b)); }
    private static void mine(Thing t, int tier, int level, Block... b) { Source s = new Source("mine"); s.blocks = b; s.tier = tier; s.level = level; t.sources.add(s); }
    private static void smelt(Thing t, Item from, int meta) { Source s = new Source("smelt"); s.from = from; s.fromMeta = meta; t.sources.add(s); }
    @SafeVarargs private static void kill(Thing t, Class<? extends EntityLivingBase>... prey) { Source s = new Source("kill"); s.prey = prey; t.sources.add(s); }
    private static void craft(Thing t, String recipe) {
        IRecipe r = CraftingManager.getRecipe(new ResourceLocation(recipe));
        if (r != null) { Source s = new Source("craft"); s.recipe = r; t.sources.add(s); }
    }

    static synchronized void init() {
        if (ready) { return; }
        ready = true;
        Thing log = thing("log", s -> s.getItem() == Item.getItemFromBlock(Blocks.LOG) || s.getItem() == Item.getItemFromBlock(Blocks.LOG2));
        mine(log, -1, -1, Blocks.LOG, Blocks.LOG2);
        Thing planks = thing("planks", s -> s.getItem() == Item.getItemFromBlock(Blocks.PLANKS));
        planks.sources.add(new Source("planks"));
        mine(item(Blocks.COBBLESTONE), 0, 40, Blocks.STONE, Blocks.COBBLESTONE);
        mine(item(Blocks.DIRT), -1, -1, Blocks.DIRT, Blocks.GRASS);
        mine(item(Blocks.SAND), -1, -1, Blocks.SAND);
        mine(item(Items.FLINT), -1, -1, Blocks.GRAVEL);
        Thing coal = thing("coal", s -> s.getItem() == Items.COAL);
        mine(coal, 0, 40, Blocks.COAL_ORE);
        mine(item(Blocks.IRON_ORE), 1, 14, Blocks.IRON_ORE);
        mine(item(Blocks.GOLD_ORE), 2, 14, Blocks.GOLD_ORE);
        mine(item(Items.DIAMOND), 2, 11, Blocks.DIAMOND_ORE);
        mine(item(Items.REDSTONE), 2, 11, Blocks.REDSTONE_ORE, Blocks.LIT_REDSTONE_ORE);
        mine(item(Items.EMERALD), 2, 14, Blocks.EMERALD_ORE);
        mine(item(Blocks.OBSIDIAN), 3, -1, Blocks.OBSIDIAN);
        mine(item(Blocks.NETHERRACK), 0, -1, Blocks.NETHERRACK);
        mine(item(Items.QUARTZ), 0, -1, Blocks.QUARTZ_ORE);
        mine(item(Items.GLOWSTONE_DUST), -1, -1, Blocks.GLOWSTONE);
        mine(item(Items.REEDS), -1, -1, Blocks.REEDS);
        smelt(item(Items.IRON_INGOT), Item.getItemFromBlock(Blocks.IRON_ORE), -1);
        smelt(item(Items.GOLD_INGOT), Item.getItemFromBlock(Blocks.GOLD_ORE), -1);
        smelt(item(Blocks.GLASS), Item.getItemFromBlock(Blocks.SAND), -1);
        Thing raw = thing("rawmeat", s -> s.getItem() == Items.BEEF || s.getItem() == Items.PORKCHOP || s.getItem() == Items.MUTTON || s.getItem() == Items.CHICKEN || s.getItem() == Items.RABBIT);
        kill(raw, EntityCow.class, EntityPig.class, EntitySheep.class, EntityChicken.class, EntityRabbit.class);
        kill(item(Items.FEATHER), EntityChicken.class);
        kill(item(Items.LEATHER), EntityCow.class);
        kill(thing("wool", s -> s.getItem() == Item.getItemFromBlock(Blocks.WOOL)), EntitySheep.class);
        kill(item(Items.STRING), EntitySpider.class);
        kill(item(Items.BONE), EntitySkeleton.class);
        kill(item(Items.ENDER_PEARL), EntityEnderman.class);
        kill(item(Items.BLAZE_ROD), EntityBlaze.class);
        for (String r : new String[] {"stick", "crafting_table", "furnace", "chest", "torch", "ladder", "wooden_pickaxe", "wooden_axe", "wooden_sword", "stone_pickaxe", "stone_axe", "stone_sword", "stone_shovel",
                "iron_pickaxe", "iron_axe", "iron_sword", "iron_shovel", "diamond_pickaxe", "diamond_sword", "bucket", "shield", "bow", "arrow", "flint_and_steel", "ender_eye", "blaze_powder", "wooden_door", "bread", "golden_apple",
                "iron_helmet", "iron_chestplate", "iron_leggings", "iron_boots", "diamond_helmet", "diamond_chestplate", "diamond_leggings", "diamond_boots", "leather_helmet", "leather_chestplate", "leather_leggings", "leather_boots", "red_bed->bed", "tnt", "paper", "book"}) {
            String[] p = r.split("->");
            Item i = Item.REGISTRY.getObject(new ResourceLocation(p[p.length - 1]));
            if (i != null) { craft(item(i), p[0]); }
        }
        NATURAL.addAll(Arrays.asList(Blocks.STONE, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.DIRT, Blocks.GRASS, Blocks.GRASS_PATH, Blocks.MYCELIUM, Blocks.SAND, Blocks.GRAVEL, Blocks.SANDSTONE, Blocks.RED_SANDSTONE, Blocks.CLAY,
                Blocks.HARDENED_CLAY, Blocks.STAINED_HARDENED_CLAY, Blocks.LEAVES, Blocks.LEAVES2, Blocks.TALLGRASS, Blocks.DOUBLE_PLANT, Blocks.DEADBUSH, Blocks.YELLOW_FLOWER, Blocks.RED_FLOWER, Blocks.BROWN_MUSHROOM, Blocks.RED_MUSHROOM,
                Blocks.BROWN_MUSHROOM_BLOCK, Blocks.RED_MUSHROOM_BLOCK, Blocks.VINE, Blocks.WATERLILY, Blocks.CACTUS, Blocks.REEDS, Blocks.SNOW, Blocks.SNOW_LAYER, Blocks.ICE, Blocks.PACKED_ICE, Blocks.WEB, Blocks.NETHERRACK, Blocks.SOUL_SAND,
                Blocks.MAGMA, Blocks.GLOWSTONE, Blocks.QUARTZ_ORE, Blocks.NETHER_BRICK, Blocks.NETHER_BRICK_FENCE, Blocks.NETHER_BRICK_STAIRS, Blocks.END_STONE, Blocks.OBSIDIAN, Blocks.MONSTER_EGG, Blocks.TORCH, Blocks.SAPLING,
                Blocks.COAL_ORE, Blocks.IRON_ORE, Blocks.GOLD_ORE, Blocks.DIAMOND_ORE, Blocks.REDSTONE_ORE, Blocks.LIT_REDSTONE_ORE, Blocks.LAPIS_ORE, Blocks.EMERALD_ORE, Blocks.FIRE));
        for (Block b : new Block[] {Blocks.COBBLESTONE, Blocks.DIRT, Blocks.NETHERRACK, Blocks.STONE}) { FILLER.add(Item.getItemFromBlock(b)); }
        for (Block b : new Block[] {Blocks.GRAVEL, Blocks.SAND, Blocks.SAPLING, Blocks.YELLOW_FLOWER, Blocks.RED_FLOWER, Blocks.BROWN_MUSHROOM, Blocks.RED_MUSHROOM, Blocks.CLAY, Blocks.MOSSY_COBBLESTONE, Blocks.SOUL_SAND, Blocks.SANDSTONE, Blocks.CACTUS, Blocks.END_STONE, Blocks.NETHER_BRICK, Blocks.WATERLILY}) { JUNK.add(Item.getItemFromBlock(b)); }
        JUNK.addAll(Arrays.asList(Items.WHEAT_SEEDS, Items.POISONOUS_POTATO, Items.SNOWBALL, Items.CLAY_BALL, Items.EGG, Items.DYE, Items.REDSTONE, Items.NETHERBRICK, Items.SPIDER_EYE, Items.GUNPOWDER, Items.BONE, Items.GOLD_NUGGET, Items.RABBIT_HIDE, Items.QUARTZ, Items.GLOWSTONE_DUST, Items.MAGMA_CREAM, Items.GHAST_TEAR));
    }

    /** The thing by name: a group, a full registry name or a short one. Null when nobody knows how to get it. */
    static Thing thing(String name) {
        init();
        name = name.toLowerCase(java.util.Locale.ROOT).trim().replaceFirst("^minecraft:", "");
        if (!Item.REGISTRY.containsKey(new ResourceLocation(name)) && !THINGS.containsKey(name)) { name = plain(name); }
        Thing t = THINGS.get(name);
        if (t == null) { t = THINGS.get("minecraft:" + name); }
        if (t == null && name.equals("grappling_hook") && noppes.npcs.rework.hook.HookItem.item != null) { return of(noppes.npcs.rework.hook.HookItem.item); }
        if (t != null) { return t; }
        Item i = Item.REGISTRY.getObject(new ResourceLocation(name));
        return i == null || i == Items.AIR ? null : of(i);
    }

    /** Names of newer games and of plain speech. */
    static String plain(String n) {
        String s = n.replaceFirst("^(oak|spruce|birch|jungle|acacia|dark_oak)_(log|planks|sapling)s?$", "$2");
        switch (s) {
            case "wood": case "logs": case "tree": case "trees": return "log";
            case "plank": return "planks";
            case "cobble": case "stones": return "cobblestone";
            case "meat": case "raw_meat": return "rawmeat";
            case "steak": return "cooked_beef";
            case "seeds": case "wheat_seed": return "wheat_seeds";
            case "iron": return "iron_ingot";
            case "gold": return "gold_ingot";
            case "workbench": return "crafting_table";
            case "sugar_cane": return "reeds";
            case "white_wool": return "wool";
            case "door": case "oak_door": return "wooden_door";
            case "oak_fence": return "fence";
            default: break;
        }
        return s.endsWith("s") && (Item.REGISTRY.containsKey(new ResourceLocation(s.substring(0, s.length() - 1))) || THINGS.containsKey(s.substring(0, s.length() - 1))) ? s.substring(0, s.length() - 1) : s;
    }

    static Thing of(Item i) {
        init();
        ItemStack one = new ItemStack(i);
        for (String g : new String[] {"log", "planks", "coal"}) { if (THINGS.get(g).test(one)) { return THINGS.get(g); } }
        Thing t = item(i);
        if (t.sources.isEmpty()) { learn(t, i); }
        return t;
    }

    /** Anything not in the table: a recipe of the game (or a mod) that ends in it, a furnace, or the block itself. */
    private static void learn(Thing t, Item want) {
        for (Map.Entry<ItemStack, ItemStack> e : FurnaceRecipes.instance().getSmeltingList().entrySet()) {
            if (e.getValue().getItem() == want && e.getKey().getItem() != want) { smelt(t, e.getKey().getItem(), e.getKey().getMetadata() == 32767 ? -1 : e.getKey().getMetadata()); return; }
        }
        IRecipe best = null;
        for (IRecipe r : ForgeRegistries.RECIPES) {
            if (r.isDynamic() || r.getRecipeOutput().getItem() != want || r.getIngredients().isEmpty()) { continue; }
            boolean loop = false;
            for (Ingredient in : r.getIngredients()) { for (ItemStack s : in.getMatchingStacks()) { loop |= s.getItem() == want; } }
            if (!loop && (best == null || r.getIngredients().size() < best.getIngredients().size())) { best = r; }
        }
        if (best != null) { Source s = new Source("craft"); s.recipe = best; t.sources.add(s); return; }
        Block b = Block.getBlockFromItem(want);
        if (b != Blocks.AIR && NATURAL.contains(b)) { mine(t, 0, -1, b); }
    }

    /** What an ingredient asks for: a known group first, then the first stack with a source. */
    static Thing of(Ingredient in, Pack pack) {
        init();
        for (String g : new String[] {"log", "planks", "coal", "wool"}) { for (ItemStack s : in.getMatchingStacks()) { if (THINGS.get(g).test(s)) { return THINGS.get(g); } } }
        ItemStack[] all = in.getMatchingStacks();
        for (ItemStack s : all) {
            if (!pack.has(p -> p.getItem() == s.getItem() && in.apply(p))) { continue; }
            Thing t = of(s.getItem()), here = new Thing(name(s), p -> in.apply(p));
            here.sources.addAll(t.sources);
            return here;
        }
        for (ItemStack s : all) { Thing t = of(s.getItem()); if (!t.sources.isEmpty()) { return t; } }
        return all.length == 0 ? null : of(all[0].getItem());
    }

    static String name(ItemStack s) { return String.valueOf(s.getItem().getRegistryName()).replace("minecraft:", ""); }

    static boolean arrow(ItemStack s) { return s.getItem() instanceof ItemArrow; }
    static boolean filler(ItemStack s) { init(); return FILLER.contains(s.getItem()); }
    static boolean junk(ItemStack s) { init(); return JUNK.contains(s.getItem()); }

    static boolean edible(ItemStack s) {
        Item i = s.getItem();
        return !s.isEmpty() && i instanceof ItemFood && i != Items.ROTTEN_FLESH && i != Items.SPIDER_EYE && i != Items.POISONOUS_POTATO && i != Items.CHICKEN && i != Items.CHORUS_FRUIT
                && i != Items.GOLDEN_APPLE && !(i == Items.FISH && s.getMetadata() == 3);
    }

    /** Raw meat that is worth a furnace. */
    static boolean raw(ItemStack s) { init(); return THINGS.get("rawmeat").test(s); }

    static boolean natural(IBlockState s) { init(); return NATURAL.contains(s.getBlock()); }

    /** Shorthand used by the goals: name -> how many. */
    static LinkedHashMap<String, Integer> list(Object... pairs) {
        LinkedHashMap<String, Integer> m = new LinkedHashMap<String, Integer>();
        for (int i = 0; i < pairs.length; i += 2) { m.put((String) pairs[i], (Integer) pairs[i + 1]); }
        return m;
    }
}
