package noppes.npcs.rework.slave;

import static org.junit.Assert.*;

import java.util.HashSet;
import java.util.Set;

import com.google.gson.JsonParser;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import org.junit.BeforeClass;
import org.junit.Test;

public class SlaveTest {
    @BeforeClass public static void start() { Bootstrap.register(); }


    private static Plan hut() {
        Canvas c = new Canvas();
        c.lot("Koča", "cottage", 64);
        for (int x = -3; x <= 4; x++) { for (int z = 10; z <= 14; z++) { c.put(x, 63, z, Blocks.STONE.getDefaultState()); } }
        c.put(-3, 64, 10, Blocks.OAK_STAIRS.getDefaultState().withProperty(BlockStairs.FACING, EnumFacing.EAST));
        c.lot("Luč", "decor", 64);
        c.put(-3, 63, 10, Blocks.DIRT.getDefaultState());
        c.put(8, 64, 10, Blocks.TORCH.getDefaultState());
        return c.plan("Dom", null);
    }

    @Test public void slowedSlavesWalkAsSlowlyAsTheyWork() {
        assertEquals(0.7, Walker.legs(0.7), 1.0E-9);
        assertEquals(1, Walker.legs(1), 1.0E-9);
        assertEquals(1.6, Walker.legs(4), 1.0E-9);
    }

    @Test public void everythingIsBuiltFromRawThings() {
        for (net.minecraft.block.Block b : net.minecraft.block.Block.REGISTRY) { for (IBlockState s : b.getBlockState().getValidStates()) {
            int[] c = Price.cost(s);
            assertTrue(s + " asks for ore", c[0] != Price.ORE);
            IBlockState raw = Price.raw(s);
            assertEquals(s.toString(), c[1] == 0, raw == null);
            if (raw != null) { int[] v = Price.value(Price.item(raw)); assertNotNull(s.toString(), v); assertEquals(s.toString(), c[0], v[0]); }
        } }
        for (net.minecraft.block.Block b : new net.minecraft.block.Block[] {Blocks.OAK_DOOR, Blocks.GLASS, Blocks.GLASS_PANE, Blocks.SEA_LANTERN, Blocks.IRON_BARS, Blocks.TORCH, Blocks.BED, Blocks.WOOL, Blocks.CHEST, Blocks.LADDER}) { assertEquals(b.toString(), 0, Price.cost(b.getDefaultState())[1]); }
        assertArrayEquals(new int[] {Price.STONE, 2}, Price.cost(Blocks.QUARTZ_BLOCK.getDefaultState()));
        assertArrayEquals(new int[] {Price.STONE, 2}, Price.cost(Blocks.CONCRETE.getDefaultState()));
        assertArrayEquals(new int[] {Price.WOOD, 2}, Price.cost(Blocks.SPRUCE_FENCE.getDefaultState()));
        assertTrue(Price.cost(Blocks.GOLD_BLOCK.getDefaultState())[1] > 0);
    }

    @Test public void aBedKeepsItsColour() {
        Plan p = hut();
        net.minecraft.nbt.NBTTagCompound bed = new net.minecraft.nbt.NBTTagCompound(), chest = new net.minecraft.nbt.NBTTagCompound();
        bed.setString("id", "minecraft:bed"); bed.setInteger("color", 11); chest.setString("id", "minecraft:chest");
        p.extra(new BlockPos(-3, 64, 10), bed); p.extra(new BlockPos(8, 64, 10), chest);
        assertEquals(1, p.extra.size());
        p.move(5, 2, -3, 1);
        long at = 0;
        for (int i = 0; i < p.at.length; i++) { if (p.state(i).getBlock() == Blocks.OAK_STAIRS) { at = p.at[i]; } }
        Plan q = Plan.read(p.write(true));
        assertEquals(11, q.extra.get(at).getInteger("color"));
    }

    @Test public void aCellBelongsToWhoDrewItFirst() {
        Plan p = hut();
        assertEquals(2, p.lots.size());
        assertEquals(42, p.at.length);
        Set<Long> seen = new HashSet<Long>();
        for (int i = 0; i < p.at.length; i++) { assertTrue(seen.add(p.at[i])); if (p.pos(i).equals(new BlockPos(-3, 63, 10))) { assertSame(Blocks.STONE, p.state(i).getBlock()); } }
    }

    @Test public void aWallTakesTheRoomOfAStreetButNotItsStones() {
        Canvas c = new Canvas();
        BlockPos room = new BlockPos(0, 65, 0), stone = new BlockPos(0, 64, 0);
        c.lot("Ulica", "street", 65); c.put(stone, Blocks.GRAVEL.getDefaultState()); c.put(room, Blocks.AIR.getDefaultState());
        c.lot("Drevesa", "decor", 65); c.put(room, Blocks.LEAVES.getDefaultState());
        assertSame(Blocks.AIR, c.get(room).getBlock());
        c.lot("Fontana", "fountain", 65); c.put(room, Blocks.STONE.getDefaultState()); c.put(stone, Blocks.STONE.getDefaultState());
        assertSame(Blocks.STONE, c.get(room).getBlock());
        assertSame(Blocks.GRAVEL, c.get(stone).getBlock());
        assertEquals(2, c.plan("Test").at.length);
    }

    @Test public void aPlanComesBackFromItsFile() {
        Plan p = hut();
        p.id = 7; p.state = Plan.State.BUILD; p.lots.get(1).done = true; p.wish = new Town.Wish().write();
        Plan q = Plan.read(p.write(true));
        assertArrayEquals(p.at, q.at);
        for (int i = 0; i < p.at.length; i++) { assertSame(p.state(i), q.state(i)); }
        assertEquals(Plan.State.BUILD, q.state);
        assertTrue(q.lots.get(1).done);
        assertFalse(q.lots.get(0).done);
        assertEquals(p.wish, q.wish);
        assertEquals("Koča", q.lots.get(0).name);
        assertEquals(p.x1, q.x1);
    }

    @Test public void fourQuarterTurnsBringItBack() {
        Plan p = hut();
        Set<Long> was = new HashSet<Long>();
        for (long l : p.at) { was.add(l); }
        int width = p.x1 - p.x0, depth = p.z1 - p.z0;
        p.move(0, 0, 0, 1);
        assertEquals(depth, p.x1 - p.x0);
        for (int i = 0; i < p.at.length; i++) { if (p.state(i).getBlock() == Blocks.OAK_STAIRS) { assertEquals(EnumFacing.SOUTH, p.state(i).getValue(BlockStairs.FACING)); } }
        p.move(5, 3, -2, 0);
        assertEquals(67, p.lots.get(0).feet);
        p.move(-5, -3, 2, 0);
        assertEquals(width, p.z1 - p.z0);
    }

    @Test public void whatWouldFallOrWitherIsDrawnOtherwise() {
        Canvas c = new Canvas();
        c.lot("a", "street", 64);
        c.put(0, 63, 0, Blocks.GRASS_PATH.getDefaultState());
        c.put(0, 64, 0, Blocks.STONE.getDefaultState());
        c.put(1, 63, 0, Blocks.GRASS_PATH.getDefaultState());
        c.put(2, 63, 0, Blocks.WATER.getDefaultState());
        c.put(2, 64, 0, Blocks.GRAVEL.getDefaultState());
        c.put(5, 65, 0, Blocks.TORCH.getDefaultState().withProperty(BlockTorch.FACING, EnumFacing.EAST));
        c.put(5, 65, 1, Blocks.STONE.getDefaultState());
        c.put(9, 65, 0, Blocks.TORCH.getDefaultState().withProperty(BlockTorch.FACING, EnumFacing.EAST));
        c.plan("x", null);
        assertSame(Blocks.DIRT, c.get(new BlockPos(0, 63, 0)).getBlock());
        assertSame(Blocks.GRASS_PATH, c.get(new BlockPos(1, 63, 0)).getBlock());
        assertSame(Blocks.COBBLESTONE, c.get(new BlockPos(2, 64, 0)).getBlock());
        assertEquals(EnumFacing.NORTH, c.get(new BlockPos(5, 65, 0)).getValue(BlockTorch.FACING));
        assertNull(c.get(new BlockPos(9, 65, 0)));
    }

    @Test public void wordsMakeATown() {
        Town.Wish q = Words.parse("Obalno pristaniško mesto z majhnimi hišami, svetilnikom in tržnico");
        assertEquals(Town.Kind.HARBOUR, q.kind);
        assertEquals(2, q.size);
        assertTrue(q.lighthouse);
        assertTrue(q.market);
        q = Words.parse("a small nordic village with 5 houses and a mill");
        assertEquals(Town.Kind.VILLAGE, q.kind);
        assertEquals(Style.Theme.NORDIC, q.theme);
        assertEquals(5, q.houses);
        assertEquals(1, q.size);
        assertTrue(q.extra.contains("windmill"));
    }

    @Test public void aWishComesBackAndTakesNoNonsense() {
        Town.Wish q = new Town.Wish();
        Words.read(new JsonParser().parse("{\"kind\":\"fort\",\"theme\":\"none\",\"size\":99,\"houses\":-4,\"name\":\"\\u00a7cZlo\\n mesto\",\"walls\":true,\"boats\":\"da\",\"extra\":[\"tavern\",\"bomb\",3]}").getAsJsonObject(), q);
        assertEquals(Town.Kind.FORT, q.kind);
        assertNull(q.theme);
        assertEquals(3, q.size);
        assertEquals(0, q.houses);
        assertFalse(q.name.contains("\u00a7") || q.name.contains("\n"));
        assertEquals(java.util.Collections.singletonList("tavern"), q.extra);
        assertNull(q.boats);
        Town.Wish r = Town.Wish.read(q.write());
        assertEquals(q.write(), r.write());
        assertEquals(Boolean.TRUE, r.walls);
    }

    @Test public void namesOfFilesStayInTheFolder() {
        assertEquals("evil", Files.clean("../evil"));
        assertEquals("Mali Čez-1", Files.clean("Mali Čez-1"));
    }
}
