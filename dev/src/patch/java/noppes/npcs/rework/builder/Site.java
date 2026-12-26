package noppes.npcs.rework.builder;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;

/** Side-independent survey. Both sides calculate the same anchor, cuts and footings. */
final class Site {
    interface Ground {
        IBlockState at(BlockPos p);
        boolean loaded(BlockPos p);
    }

    private static final IBlockState AIR = Blocks.AIR.getDefaultState();
    final Map<BlockPos,IBlockState> changes = new LinkedHashMap<>();
    final Map<BlockPos,Integer> footing = new LinkedHashMap<>();
    BlockPos origin;
    String error;
    int cut, fill;

    private static boolean soft(Block b) {
        return b == Blocks.AIR || b == Blocks.TALLGRASS || b == Blocks.SNOW_LAYER
                || b == Blocks.YELLOW_FLOWER || b == Blocks.RED_FLOWER || b == Blocks.DEADBUSH;
    }

    private static boolean earth(Block b) {
        return b == Blocks.GRASS || b == Blocks.DIRT || b == Blocks.STONE || b == Blocks.GRAVEL
                || b == Blocks.SAND || b == Blocks.SNOW || b == Blocks.MYCELIUM || b == Blocks.GRASS_PATH;
    }

    private static boolean water(Block b) { return b == Blocks.WATER || b == Blocks.FLOWING_WATER; }

    Site(Ground ground, Blueprint plan, BlockPos target, Rotation turn, boolean smart, int maxHeight) {
        this(ground,plan,target,turn,smart,maxHeight,true);
    }

    Site(Ground ground, Blueprint plan, BlockPos target, Rotation turn, boolean smart, int maxHeight, boolean collect) {
        origin = target.up();
        if (target.getY()<1 || target.getY()>=maxHeight || !ground.loaded(target)) {
            error = "Cilj je izven sveta";
            return;
        }
        Block hit = ground.at(target).getBlock();
        if (hit==Blocks.AIR) { error = "Izberi tla"; return; }
        if (soft(hit)) { target = target.down(); origin = target.up(); }

        int[] levels = new int[smart ? plan.columns.size() : 0];
        int count = 0;
        if (smart) for (BlockPos local : plan.columns.keySet()) {
            if (!plan.blocks.containsKey(local)) { continue; }
            BlockPos q = target.add(local.rotate(turn));
            if (!ground.loaded(q)) { error = "Nenaloženo območje"; return; }
            for (int dy=3; dy>=-6; dy--) {
                BlockPos pos = q.up(dy);
                if (pos.getY()<0 || pos.getY()>=maxHeight) { continue; }
                Block b = ground.at(pos).getBlock();
                if (soft(b) || water(b)) { continue; }
                if (earth(b)) { levels[count++] = dy; }
                break;
            }
        }
        if (smart && count>0) {
            Arrays.sort(levels,0,count);
            origin = target.up(Math.max(-2,Math.min(2,levels[count/2])));
        }
        if (origin.getY()<1 || origin.getY()+plan.height>maxHeight) {
            error = "Premalo višine"; return;
        }
        for (Map.Entry<BlockPos,Integer> column : plan.columns.entrySet()) {
            BlockPos local = column.getKey();
            BlockPos bottom = origin.add(local.rotate(turn));
            if (!ground.loaded(bottom)) { error = "Nenaloženo območje"; return; }
            boolean floor = plan.blocks.containsKey(local);
            if (smart && floor) {
                int depth = 1;
                while (true) {
                    BlockPos below = bottom.down(depth);
                    if (below.getY()<0) { error = "Ni opore"; return; }
                    IBlockState support = ground.at(below);
                    if (support.isFullCube()) { break; }
                    if (depth>6 || !soft(support.getBlock()) && !water(support.getBlock())) {
                        error = "Ni opore do 6 blokov"; return;
                    }
                    if (collect) { changes.put(below,plan.theme.base); }
                    fill++;
                    depth++;
                }
                if (depth>1) { footing.put(bottom,depth-1); }
            }
            int top = column.getValue();
            // Include headroom over the yard and through the doors, but leave bridge spans open.
            int limit = Math.min(maxHeight-origin.getY()-1,Math.max(top, floor ? 4 : 0));
            for (int y=0; y<=limit; y++) {
                IBlockState next = plan.blocks.get(local.up(y));
                if (!floor && next==null) { continue; }
                BlockPos pos = bottom.up(y);
                IBlockState old = ground.at(pos);
                Block b = old.getBlock();
                if (next==null && b==Blocks.AIR) { continue; }
                if (!soft(b)) {
                    if (!smart || !floor || y>3 || !earth(b) && !(y==0 && water(b))) {
                        error = "Ovira pri " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
                        return;
                    }
                    if (y>0) { cut++; }
                }
                if (collect) {
                    IBlockState state = next==null ? AIR : next.withRotation(turn);
                    if (state!=old) { changes.put(pos,state); }
                }
            }
        }
    }
}
