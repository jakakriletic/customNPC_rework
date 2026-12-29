package noppes.npcs.rework.slave;

import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.block.*;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

/** What a block costs and what a thing in the chest is worth, in quarters of a raw block. Any building can be paid with wood, stone and earth. */
final class Price {
    private Price() { }

    static final int WOOD = 0, STONE = 1, ORE = 2, EARTH = 3;
    /** What one log, stone, piece of coal or dirt is worth. */
    static final int LOG = 8, ROCK = 4, COAL = 4, DIRT = 4;

    private static final Map<IBlockState, int[]> COSTS = new IdentityHashMap<IBlockState, int[]>();

    /** {kind, points} */
    static int[] cost(IBlockState s) {
        int[] c = COSTS.get(s);
        if (c == null) { COSTS.put(s, c = ask(s)); }
        return c;
    }

    private static int[] c(int kind, int points) { return new int[] {kind, points}; }

    /**
     * M46: nobody crafts anything. Whatever is wood is paid with any wood, whatever is masonry with any stone, ground with earth or sand;
     * what only furnishes a house (doors, glass, lamps, iron bars, beds, cloth, chests, plants) comes with it. No block ever asks for ore.
     */
    private static int[] ask(IBlockState s) {
        Block b = s.getBlock();
        Material m = s.getMaterial();
        if (m == Material.AIR || m.isLiquid()) { return FREE; }
        if (m == Material.GROUND || m == Material.GRASS || m == Material.SAND || m == Material.CLAY || m == Material.SNOW || m == Material.CRAFTED_SNOW) { return c(EARTH, 4); }
        if (b instanceof BlockLog) { return c(WOOD, LOG); }
        if (b instanceof BlockSlab) { boolean two = ((BlockSlab) b).isDouble(); return m == Material.WOOD ? c(WOOD, two ? 2 : 1) : c(STONE, two ? 4 : 2); }
        if (b instanceof BlockStairs) { return m == Material.WOOD ? c(WOOD, 2) : c(STONE, 4); }
        if (b instanceof BlockFence || b instanceof BlockWall) { return m == Material.WOOD ? c(WOOD, 2) : c(STONE, 4); }
        // A solid block of metal or gems is no furniture: it is worth a good heap of stone.
        if ((m == Material.IRON || m == Material.ANVIL) && s.isFullCube()) { return c(STONE, 36); }
        boolean wood = m == Material.WOOD;
        if (!wood && m != Material.ROCK && m != Material.PISTON || b instanceof BlockContainer || b instanceof BlockWorkbench || b instanceof BlockTorch || b instanceof BlockDoor || b instanceof BlockTrapDoor
                || b instanceof BlockFenceGate || b instanceof BlockLadder || b instanceof BlockButton || b instanceof BlockBasePressurePlate || b instanceof BlockRailBase || b instanceof BlockFlowerPot) { return FREE; }
        return wood ? c(WOOD, 2) : c(STONE, s.isFullCube() ? 4 : 2);
    }
    private static final int[] FREE = {EARTH, 0};

    /** The raw thing a block is made of, as the slave carries it in his hand, or null for what costs nothing. */
    static IBlockState raw(IBlockState s) {
        int[] c = cost(s);
        if (c[1] == 0) { return null; }
        return c[0] == WOOD ? Blocks.LOG.getDefaultState() : c[0] == STONE ? Blocks.COBBLESTONE.getDefaultState() : s.getMaterial() == Material.SAND ? Blocks.SAND.getDefaultState() : Blocks.DIRT.getDefaultState();
    }

    /** What one piece of it is worth, or null when it is not to be used up for building. */
    static int[] value(ItemStack s) {
        Item i = s.getItem();
        if (i == Items.COAL) { return c(ORE, COAL); }
        if (i == Items.IRON_INGOT) { return c(ORE, 8); }
        if (i == Items.REDSTONE || i == Items.FLINT) { return c(ORE, 1); }
        if (i == Items.STICK) { return c(WOOD, 1); }
        if (i == Items.CLAY_BALL || i == Items.BRICK) { return c(EARTH, 1); }
        if (!(i instanceof ItemBlock)) { return null; }
        Block b = ((ItemBlock) i).getBlock();
        if (b == Blocks.IRON_ORE) { return c(ORE, 8); }
        if (b == Blocks.COAL_ORE) { return c(ORE, COAL); }
        if (b instanceof BlockLog || is(s, "logWood")) { return c(WOOD, LOG); }
        if (b instanceof BlockPlanks || is(s, "plankWood")) { return c(WOOD, 2); }
        if (b == Blocks.DIRT || b == Blocks.GRASS || b == Blocks.SAND || b == Blocks.GRAVEL || b == Blocks.CLAY) { return c(EARTH, DIRT); }
        if (b == Blocks.COBBLESTONE || b == Blocks.STONE || b == Blocks.MOSSY_COBBLESTONE || b == Blocks.NETHERRACK || b == Blocks.SANDSTONE || is(s, "cobblestone") || is(s, "stone")) { return c(STONE, ROCK); }
        return null;
    }

    private static boolean is(ItemStack s, String name) {
        int want = OreDictionary.getOreID(name);
        for (int id : OreDictionary.getOreIDs(s)) { if (id == want) { return true; } }
        return false;
    }

    private static final Map<IBlockState, Boolean> ORES = new IdentityHashMap<IBlockState, Boolean>();
    static boolean ore(IBlockState s) {
        Boolean o = ORES.get(s);
        if (o != null) { return o; }
        boolean yes = s.getBlock() instanceof BlockOre || s.getBlock() instanceof BlockRedstoneOre;
        if (!yes && s.getMaterial() == Material.ROCK) {
            try {
                ItemStack i = new ItemStack(s.getBlock(), 1, s.getBlock().damageDropped(s));
                if (!i.isEmpty()) { for (int id : OreDictionary.getOreIDs(i)) { yes |= OreDictionary.getOreName(id).startsWith("ore"); } }
            } catch (RuntimeException odd) { yes = false; }
        }
        ORES.put(s, yes);
        return yes;
    }

    /** The thing one would place to get this block, or an empty stack. */
    static ItemStack item(IBlockState s) {
        Item i = Item.getItemFromBlock(s.getBlock());
        if (i == Items.AIR) { return ItemStack.EMPTY; }
        try { return new ItemStack(i, 1, s.getBlock().damageDropped(s)); } catch (RuntimeException odd) { return new ItemStack(i); }
    }
}
