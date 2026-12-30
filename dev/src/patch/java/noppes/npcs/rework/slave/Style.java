package noppes.npcs.rework.slave;

import java.util.Random;

import net.minecraft.block.*;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;

/** What a house is made of. Every house of a town picks its own out of what goes well together there. */
final class Style {
    enum Theme { HARBOUR, VILLAGE, NORDIC, SOUTH, DESERT }

    static final class Wood {
        final IBlockState planks, log, slab;
        final Block stairs, fence, gate, door;
        Wood(BlockPlanks.EnumType t, Block stairs, Block fence, Block gate, Block door) {
            planks = Blocks.PLANKS.getDefaultState().withProperty(BlockPlanks.VARIANT, t);
            log = t.getMetadata() < 4 ? Blocks.LOG.getDefaultState().withProperty(BlockOldLog.VARIANT, t) : Blocks.LOG2.getDefaultState().withProperty(BlockNewLog.VARIANT, t);
            slab = Blocks.WOODEN_SLAB.getDefaultState().withProperty(BlockWoodSlab.VARIANT, t);
            this.stairs = stairs; this.fence = fence; this.gate = gate; this.door = door;
        }
    }
    static final Wood OAK = new Wood(BlockPlanks.EnumType.OAK, Blocks.OAK_STAIRS, Blocks.OAK_FENCE, Blocks.OAK_FENCE_GATE, Blocks.OAK_DOOR), SPRUCE = new Wood(BlockPlanks.EnumType.SPRUCE, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_FENCE, Blocks.SPRUCE_FENCE_GATE, Blocks.SPRUCE_DOOR),
            BIRCH = new Wood(BlockPlanks.EnumType.BIRCH, Blocks.BIRCH_STAIRS, Blocks.BIRCH_FENCE, Blocks.BIRCH_FENCE_GATE, Blocks.BIRCH_DOOR), JUNGLE = new Wood(BlockPlanks.EnumType.JUNGLE, Blocks.JUNGLE_STAIRS, Blocks.JUNGLE_FENCE, Blocks.JUNGLE_FENCE_GATE, Blocks.JUNGLE_DOOR),
            ACACIA = new Wood(BlockPlanks.EnumType.ACACIA, Blocks.ACACIA_STAIRS, Blocks.ACACIA_FENCE, Blocks.ACACIA_FENCE_GATE, Blocks.ACACIA_DOOR), DARK = new Wood(BlockPlanks.EnumType.DARK_OAK, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_FENCE, Blocks.DARK_OAK_FENCE_GATE, Blocks.DARK_OAK_DOOR);

    Theme theme;
    Wood frame, trim;
    IBlockState base, wall, upper, roofFull, roofSlab;
    Block roof, edge, baseStairs, baseWall;
    boolean flat;
    /** As the Vikings build: lattice in place of panes, no shutters, no flower boxes. */
    boolean norse;
    IBlockState pane() { return norse ? SPRUCE.fence.getDefaultState() : Blocks.GLASS_PANE.getDefaultState(); }
    EnumDyeColor colour;

    static IBlockState stone(BlockStoneSlab.EnumType t) { return Blocks.STONE_SLAB.getDefaultState().withProperty(BlockStoneSlab.VARIANT, t); }
    static IBlockState clay(EnumDyeColor c) { return Blocks.STAINED_HARDENED_CLAY.getDefaultState().withProperty(BlockColored.COLOR, c); }
    static IBlockState concrete(EnumDyeColor c) { return Blocks.CONCRETE.getDefaultState().withProperty(BlockColored.COLOR, c); }
    static IBlockState wool(EnumDyeColor c) { return Blocks.WOOL.getDefaultState().withProperty(BlockColored.COLOR, c); }
    static IBlockState carpet(EnumDyeColor c) { return Blocks.CARPET.getDefaultState().withProperty(BlockCarpet.COLOR, c); }
    static IBlockState brick(BlockStoneBrick.EnumType t) { return Blocks.STONEBRICK.getDefaultState().withProperty(BlockStoneBrick.VARIANT, t); }

    @SafeVarargs static <T> T one(Random r, T... of) { return of[r.nextInt(of.length)]; }

    private void roof(Wood w) { roof = w.stairs; roofFull = w.planks; roofSlab = w.slab; }
    private void bricks() { roof = Blocks.BRICK_STAIRS; roofFull = Blocks.BRICK_BLOCK.getDefaultState(); roofSlab = stone(BlockStoneSlab.EnumType.BRICK); }
    private void slate() { roof = Blocks.STONE_BRICK_STAIRS; roofFull = Blocks.STONEBRICK.getDefaultState(); roofSlab = stone(BlockStoneSlab.EnumType.SMOOTHBRICK); }

    static Style of(Theme t, Random r) {
        Style s = new Style();
        s.theme = t;
        s.colour = one(r, EnumDyeColor.RED, EnumDyeColor.BLUE, EnumDyeColor.GREEN, EnumDyeColor.YELLOW, EnumDyeColor.ORANGE, EnumDyeColor.CYAN);
        s.base = Blocks.COBBLESTONE.getDefaultState();
        s.baseStairs = Blocks.STONE_STAIRS;
        s.baseWall = Blocks.COBBLESTONE_WALL;
        switch (t) {
            case HARBOUR:
                s.frame = one(r, SPRUCE, DARK, SPRUCE, OAK);
                s.trim = s.frame == DARK ? SPRUCE : one(r, DARK, SPRUCE);
                s.wall = one(r, clay(EnumDyeColor.WHITE), concrete(EnumDyeColor.WHITE), BIRCH.planks, clay(EnumDyeColor.WHITE), Blocks.BRICK_BLOCK.getDefaultState(), clay(EnumDyeColor.YELLOW), clay(EnumDyeColor.LIGHT_BLUE));
                s.upper = s.wall.getBlock() == Blocks.BRICK_BLOCK ? one(r, clay(EnumDyeColor.WHITE), BIRCH.planks) : r.nextInt(3) == 0 ? OAK.planks : s.wall;
                if (r.nextInt(3) == 0) { s.base = Blocks.STONEBRICK.getDefaultState(); s.baseStairs = Blocks.STONE_BRICK_STAIRS; }
                switch (r.nextInt(5)) { case 0: s.roof(DARK); break; case 1: s.roof(s.frame == SPRUCE ? DARK : SPRUCE); break; case 2: case 3: s.bricks(); break; default: s.slate(); }
                break;
            case VILLAGE:
                s.frame = one(r, OAK, SPRUCE, OAK);
                s.trim = one(r, OAK, SPRUCE, DARK);
                s.wall = one(r, clay(EnumDyeColor.WHITE), OAK.planks, Blocks.COBBLESTONE.getDefaultState(), clay(EnumDyeColor.WHITE), BIRCH.planks);
                s.upper = s.wall.getBlock() == Blocks.COBBLESTONE ? one(r, OAK.planks, clay(EnumDyeColor.WHITE)) : s.wall;
                s.roof(one(r, SPRUCE, DARK, SPRUCE));
                break;
            case NORDIC:
                s.frame = one(r, DARK, SPRUCE);
                s.trim = s.frame == DARK ? SPRUCE : DARK;
                s.wall = one(r, SPRUCE.planks, SPRUCE.planks, Blocks.COBBLESTONE.getDefaultState());
                s.upper = SPRUCE.planks;
                if (r.nextInt(3) == 0) { s.slate(); } else { s.roof(s.frame == DARK ? SPRUCE : DARK); }
                break;
            case SOUTH:
                s.frame = one(r, OAK, SPRUCE);
                s.trim = one(r, OAK, SPRUCE);
                s.base = Blocks.STONEBRICK.getDefaultState();
                s.baseStairs = Blocks.STONE_BRICK_STAIRS;
                s.wall = one(r, clay(EnumDyeColor.WHITE), concrete(EnumDyeColor.WHITE), clay(EnumDyeColor.YELLOW), clay(EnumDyeColor.ORANGE), clay(EnumDyeColor.PINK));
                s.upper = s.wall;
                s.bricks();
                break;
            default:
                s.frame = one(r, ACACIA, JUNGLE);
                s.trim = one(r, ACACIA, JUNGLE, OAK);
                s.base = Blocks.SANDSTONE.getDefaultState();
                s.baseStairs = Blocks.SANDSTONE_STAIRS;
                s.baseWall = Blocks.SANDSTONE_STAIRS;
                s.wall = one(r, Blocks.SANDSTONE.getDefaultState().withProperty(BlockSandStone.TYPE, BlockSandStone.EnumType.SMOOTH), Blocks.SANDSTONE.getDefaultState(), clay(EnumDyeColor.WHITE), clay(EnumDyeColor.ORANGE));
                s.upper = s.wall;
                s.roof = Blocks.SANDSTONE_STAIRS;
                s.roofFull = Blocks.SANDSTONE.getDefaultState().withProperty(BlockSandStone.TYPE, BlockSandStone.EnumType.SMOOTH);
                s.roofSlab = stone(BlockStoneSlab.EnumType.SAND);
                s.flat = true;
        }
        s.edge = s.trim.stairs;
        if (s.edge == s.roof) { s.edge = s.frame.stairs; }
        if (s.edge == s.roof) { s.edge = s.roof == Blocks.DARK_OAK_STAIRS ? Blocks.SPRUCE_STAIRS : Blocks.DARK_OAK_STAIRS; }
        return s;
    }

    /** One block of a street. */
    static IBlockState street(Theme t, Random r, boolean fine) {
        int k = r.nextInt(10);
        switch (t) {
            case DESERT: return k < 6 ? Blocks.SANDSTONE.getDefaultState().withProperty(BlockSandStone.TYPE, BlockSandStone.EnumType.SMOOTH) : k < 8 ? Blocks.SANDSTONE.getDefaultState() : Blocks.SAND.getDefaultState();
            case HARBOUR: case SOUTH: return fine ? k < 5 ? Blocks.STONEBRICK.getDefaultState() : k < 7 ? Blocks.STONE.getDefaultState().withProperty(BlockStone.VARIANT, BlockStone.EnumType.ANDESITE_SMOOTH) : k < 9 ? Blocks.COBBLESTONE.getDefaultState() : brick(BlockStoneBrick.EnumType.CRACKED)
                    : k < 4 ? Blocks.COBBLESTONE.getDefaultState() : k < 7 ? Blocks.GRAVEL.getDefaultState() : k < 9 ? Blocks.STONE.getDefaultState().withProperty(BlockStone.VARIANT, BlockStone.EnumType.ANDESITE) : Blocks.STONEBRICK.getDefaultState();
            default: return fine ? k < 6 ? Blocks.COBBLESTONE.getDefaultState() : k < 8 ? Blocks.GRAVEL.getDefaultState() : Blocks.STONEBRICK.getDefaultState() : k < 7 ? Blocks.GRASS_PATH.getDefaultState() : k < 9 ? Blocks.GRAVEL.getDefaultState() : Blocks.COBBLESTONE.getDefaultState();
        }
    }
}
