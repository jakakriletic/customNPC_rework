package noppes.npcs.rework.slave;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockFurnace;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Surveyed sites in the three northern settlements. All work goes through the paid site queue. */
public final class VikingWorks {
    public final String id;
    public final BlockPos hall, square, pit, smith;
    public final List<BlockPos> bins = new ArrayList<>();
    public final List<BlockPos> ovens = new ArrayList<>();
    private final IBlockState timber = Blocks.LOG.getStateFromMeta(1), boards = Blocks.PLANKS.getStateFromMeta(1);
    private final IBlockState rock = Blocks.COBBLESTONE.getDefaultState(), stone = Blocks.STONEBRICK.getDefaultState();
    private final IBlockState air = Blocks.AIR.getDefaultState();
    private final IBlockState light = Blocks.GLOWSTONE.getDefaultState();

    public VikingWorks(String id) {
        this.id = id;
        if ("vikings".equals(id)) {
            hall = new BlockPos(-547,69,243); square = new BlockPos(-495,66,232);
            pit = new BlockPos(-421,85,292); smith = new BlockPos(-428,85,293);
        } else if ("kaldbek".equals(id)) {
            hall = new BlockPos(-984,68,-132); square = new BlockPos(-1009,68,-168);
            pit = new BlockPos(-1044,65,-87); smith = new BlockPos(-1063,66,-73);
        } else {
            hall = new BlockPos(-991,71,-597); square = new BlockPos(-1041,71,-623);
            pit = new BlockPos(-1060,66,-547); smith = new BlockPos(-1041,67,-544);
        }
        bins.add(hall.add(0,0,-3)); // central treasury between the aisles
        for (int x : new int[]{-4,-2,2,4}) {
            for (int z = -3; z <= 3; z++) { bins.add(hall.add(x,0,z)); }
        }
        for (int x : new int[]{-2,-1,1,2}) { ovens.add(smith.add(x,0,2)); }
    }

    private static boolean wild(World w, BlockPos p) {
        if (!w.isBlockLoaded(p) || w.getTileEntity(p) != null) { return false; }
        IBlockState s = w.getBlockState(p);
        Block b = s.getBlock();
        return b == Blocks.GRASS || b == Blocks.DIRT || b == Blocks.STONE || b == Blocks.GRAVEL
            || b == Blocks.SAND || b == Blocks.SNOW_LAYER || b == Blocks.SNOW || b == Blocks.SAPLING
            || s.getMaterial() == Material.AIR || s.getMaterial() == Material.PLANTS
            || s.getMaterial() == Material.LEAVES || b == Blocks.LOG || b == Blocks.LOG2;
    }

    private static IBlockState stair(Block b, EnumFacing facing) {
        return b.getDefaultState().withProperty(BlockStairs.FACING, facing);
    }

    // Deep eaves, alternating roof trim, crossed ridge ends, an open central aisle.
    private void lodge(Canvas c, BlockPos p, boolean forge) {
        int r = forge ? 4 : 5;
        for (int x = -r; x <= r; x++) {
            for (int z = -4; z <= 4; z++) {
                boolean end = Math.abs(z) == 4, side = Math.abs(x) == r;
                boolean post = side && z % 2 == 0 || end && Math.abs(x) == 2;
                c.put(p.add(x,-1,z), post || forge ? rock : boards);
                for (int y = 0; y <= 3 + r - Math.abs(x); y++) {
                    IBlockState b = air;
                    if (post && y <= 3) { b = timber; }
                    else if (side || end) {
                        if (y == 3 || y == 0 && side) { b = timber; }
                        else if (end && Math.abs(x) <= 1 && y < 3) { b = air; }
                        else if (y == 2 && side) { b = forge ? Blocks.IRON_BARS.getDefaultState() : Blocks.GLASS_PANE.getDefaultState(); }
                        else { b = boards; }
                    }
                    c.put(p.add(x,y,z), b);
                }
            }
        }
        for (int z = -5; z <= 5; z++) {
            for (int x = -r-1; x <= r+1; x++) {
                int y = 4 + r - Math.abs(x);
                Block roof = Math.abs(z) == 5 ? Blocks.SPRUCE_STAIRS : Blocks.DARK_OAK_STAIRS;
                c.put(p.add(x,y,z), x == 0 ? timber : stair(roof, x < 0 ? EnumFacing.EAST : EnumFacing.WEST));
            }
            if (Math.abs(z) == 5) {
                for (int x : new int[]{-1,1}) { c.put(p.add(x,5+r,z), timber); }
                c.put(p.add(0,3,z), light);
                for (int x : new int[]{-2,2}) { c.put(p.add(x,2,z), Blocks.WOOL.getStateFromMeta(forge ? 14 : 11)); }
            }
        }
        for (int z : new int[]{-2,2}) {
            for (int x = -r; x <= r; x++) { c.put(p.add(x,3,z), timber); }
            c.put(p.add(0,3,z), light);
        }
        if (!forge) {
            c.put(p.add(0,2,-3), Blocks.WOOL.getStateFromMeta(4));
            for (int x : new int[]{-1,1}) { c.put(p.add(x,2,-3),Blocks.IRON_BARS.getDefaultState()); }
        }
        if (forge) {
            for (BlockPos q : ovens) {
                c.put(q, Blocks.FURNACE.getDefaultState().withProperty(BlockFurnace.FACING, EnumFacing.NORTH));
                c.put(q.up(), stone);
            }
            for (int x : new int[]{-2,2}) {
                for (int y = 0; y <= r+5; y++) { c.put(p.add(x,y,3), stone); }
                c.put(p.add(x,r+6,3), Blocks.COBBLESTONE_WALL.getDefaultState());
                c.put(p.add(x,0,-2), x < 0 ? Blocks.ANVIL.getDefaultState() : Blocks.CRAFTING_TABLE.getDefaultState());
            }
        }
    }

    private void court(Canvas c) {
        for (int x=-3; x<=3; x++) { for (int z=-3; z<=3; z++) {
            BlockPos p = square.add(x,0,z);
            int r = Math.max(Math.abs(x), Math.abs(z));
            c.put(p.down(), r == 2 ? boards : stone);
            if (r == 1) { c.put(p, stair(Blocks.STONE_BRICK_STAIRS, EnumFacing.getFacingFromVector(-x,0,-z))); }
            if (r == 0) { c.put(p, light); c.put(p.up(), Blocks.IRON_BARS.getDefaultState()); }
            if (Math.abs(x)==3 && Math.abs(z)==3) {
                for (int i=0;i<4;i++) { c.put(p.up(i), timber); }
                c.put(p.up(4), light); c.put(p.up(5), Blocks.WOODEN_SLAB.getStateFromMeta(1));
            } else if (Math.abs(x)==3 && Math.abs(z)<=1) {
                c.put(p, stair(Blocks.SPRUCE_STAIRS, x<0 ? EnumFacing.WEST : EnumFacing.EAST));
            }
        } }
        for (int x=-2;x<=2;x++) {
            c.put(square.add(x,3,-3),timber);
            c.put(square.add(x,2,-3),Blocks.WOOL.getStateFromMeta(x==0 ? 4 : 11));
        }
    }

    private boolean ground(World w, Canvas c, BlockPos p, int r, int s, int height) {
        if (!w.isAreaLoaded(p,Math.max(r,s))) { return false; }
        for (int x=-r;x<=r;x++) { for (int z=-s;z<=s;z++) {
            BlockPos q = p.add(x,0,z);
            for (int y=-1;y<=height;y++) {
                if (!wild(w,q.up(y))) { return false; }
                if (y>=0 && !w.isAirBlock(q.up(y))) { c.put(q.up(y),air); }
            }
            for (int y=1;y<=5 && !w.getBlockState(q.down(y)).isFullCube();y++) {
                if (!wild(w,q.down(y))) { return false; }
                c.put(q.down(y),rock);
            }
        } }
        return true;
    }

    private void paths(World w, Canvas c) {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                VikingWorks.class.getResourceAsStream("/assets/rwvillage/"+id+".roads"), StandardCharsets.US_ASCII))) {
            for (String line; (line=in.readLine())!=null;) {
                int i = 0;
                for (String point : line.split(" ")) {
                    String[] a = point.split(",");
                    BlockPos p = new BlockPos(Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]));
                    if (i++ % 28 == 0) { c.lot("Village lane","road",p.getY()+1); }
                    pave(w,c,p);
                    pave(w,c,p.east());
                    if (i%3 != 0) { pave(w,c,p.south()); }
                }
            }
        } catch (java.io.IOException bad) { throw new IllegalStateException(bad); }
    }

    private void pave(World w, Canvas c, BlockPos p) {
        if (!w.isBlockLoaded(p) || c.taken(p) || w.getTileEntity(p)!=null) { return; }
        Block b = w.getBlockState(p).getBlock();
        if (b!=Blocks.GRASS && b!=Blocks.DIRT && b!=Blocks.SAND && b!=Blocks.GRAVEL) { return; }
        if (!w.isAirBlock(p.up()) && w.getBlockState(p.up()).getBlock()!=Blocks.SNOW_LAYER
                && w.getBlockState(p.up()).getMaterial()!=Material.PLANTS) { return; }
        if (w.getBlockState(p.up()).getBlock()==Blocks.SNOW_LAYER) { c.put(p.up(),air); }
        int k = Math.floorMod(31*p.getX()+17*p.getZ()+p.getX()*p.getZ(), 11);
        c.put(p, k<3 && w.getBlockState(p.down()).isFullCube() ? Blocks.GRAVEL.getDefaultState()
            : k==4 ? rock : Blocks.DIRT.getStateFromMeta(1));
    }

    public Plan order(Foreman f, World w, int phase) {
        Canvas c = new Canvas();
        String name = new String[]{"Great storehouse","Mining guild and smelter","Thing square","Village lanes"}[phase];
        for (Plan old : f.plans()) { if (old.name.equals(name)) { return old; } }
        if (phase==3) { paths(w,c); }
        else {
            BlockPos at = phase==0 ? hall : phase==1 ? smith : square;
            c.lot(name,"house",at.getY());
            if (!ground(w,c,at,phase==0 ? 6 : phase==1 ? 5 : 3, phase==2 ? 3 : 5,phase==2 ? 5 : 10)) { return null; }
            if (phase==2) { court(c); } else { lodge(c,at,phase==1); }
        }
        return f.commission(w,c,name);
    }
}
