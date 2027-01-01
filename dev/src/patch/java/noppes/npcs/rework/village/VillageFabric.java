package noppes.npcs.rework.village;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import noppes.npcs.rework.slave.BlockSlaveChest;
import noppes.npcs.rework.slave.Foreman;
import noppes.npcs.rework.slave.Plan;

/** A structural drawing, never a copy of inventory, entities, loot or tile NBT. */
public final class VillageFabric extends WorldSavedData {
    private final Map<BlockPos,IBlockState> drawing=new LinkedHashMap<>();
    private final List<BlockPos> order=new ArrayList<>();
    private final Set<BlockPos> holes=new LinkedHashSet<>();
    private int column, cursor, plan;
    private long retry;
    private boolean interrupted;

    public VillageFabric(String name) { super(name); }
    static VillageFabric get(WorldServer w,String village) {
        String key="rwrepair_"+village;
        MapStorage storage=w.getMapStorage();
        VillageFabric data=(VillageFabric)storage.getOrLoadData(VillageFabric.class,key);
        if (data==null) { data=new VillageFabric(key); storage.setData(key,data); }
        return data;
    }

    static boolean structural(Block b) {
        if (b instanceof BlockSlaveChest) { return true; }
        if (Block.getIdFromBlock(b)>255) { return false; }
        return b instanceof BlockStairs || b instanceof BlockDoor || b instanceof BlockSlab
            || b instanceof BlockFence || b instanceof BlockFenceGate || b instanceof BlockLog
            || b==Blocks.PLANKS || b==Blocks.STONEBRICK || b==Blocks.COBBLESTONE
            || b==Blocks.MOSSY_COBBLESTONE || b==Blocks.COBBLESTONE_WALL || b==Blocks.BRICK_BLOCK
            || b==Blocks.TRAPDOOR || b==Blocks.GLASS_PANE || b==Blocks.GLASS || b==Blocks.WOOL
            || b==Blocks.LADDER || b==Blocks.IRON_BARS || b==Blocks.CHEST || b==Blocks.FURNACE
            || b==Blocks.LIT_FURNACE || b==Blocks.CRAFTING_TABLE;
    }

    boolean remember(BlockPos p,IBlockState s) {
        if (p.getY()<54 || !structural(s.getBlock())) { return false; }
        if (drawing.containsKey(p)) { return true; }
        BlockPos at=p.toImmutable();
        if (s.getBlock()==Blocks.LIT_FURNACE) { s=Blocks.FURNACE.getStateFromMeta(s.getBlock().getMetaFromState(s)); }
        drawing.put(at,s);
        order.add(at);
        markDirty();
        return true;
    }

    private boolean timber(WorldServer w,BlockPos p) {
        for (EnumFacing side : EnumFacing.VALUES) {
            Block b=w.getBlockState(p.offset(side)).getBlock();
            if (!(b instanceof BlockLog) && structural(b)) { return true; }
        }
        return false;
    }

    // Spread the survey over ticks. Revisit completed civic works but never learn a replacement wall as damage.
    void scan(WorldServer w,Village v,long t) {
        int[] a=v.land;
        int width=a[2]-a[0]+1, total=width*(a[3]-a[1]+1);
        int budget=column<total ? 24 : 4;
        for (int i=0;i<budget;i++) {
            int k=column%total;
            column=column>=total*2-1 ? total : column+1;
            int x=a[0]+k%width,z=a[1]+k/width;
            if (!w.isBlockLoaded(new BlockPos(x,64,z))) { continue; }
            int top=Math.min(135,w.getHeight(x,z));
            for (int y=54;y<=top;y++) {
                BlockPos p=new BlockPos(x,y,z);
                IBlockState state=w.getBlockState(p);
                Block b=state.getBlock();
                if (b==Blocks.AIR || !structural(b) || drawing.containsKey(p)) { continue; }
                if (b instanceof BlockLog && !timber(w,p)) { continue; }
                remember(p,state);
            }
        }
        int count=Math.min(120,order.size());
        for (int i=0;i<count;i++) {
            if (cursor>=order.size()) { cursor=0; }
            BlockPos p=order.get(cursor++);
            if (!w.isBlockLoaded(p)) { continue; }
            Block b=w.getBlockState(p).getBlock();
            if (b==Blocks.AIR || b==Blocks.FIRE || b==Blocks.SNOW_LAYER) {
                if (holes.add(p)) {
                    markDirty();
                    if (b==Blocks.FIRE || holes.size()%4==0) { v.refuge.pillage(t); }
                }
            } else if (holes.remove(p)) { markDirty(); }
        }
    }

    boolean clear() { return holes.isEmpty() && plan==0; }
    int missing() { return holes.size(); }

    void works(WorldServer w,Village v,long t,boolean unsafe) {
        if (clear()) { return; }
        Foreman f=v.foreman();
        Plan active=plan==0 ? null : f.plan(plan);
        if (active!=null && active.state!=Plan.State.DONE) {
            if (unsafe && active.state==Plan.State.BUILD) { f.pause(active); interrupted=true; markDirty(); }
            if (!unsafe && interrupted) { f.build(active); interrupted=false; markDirty(); }
            return;
        }
        if (plan!=0) {
            if (active!=null) { f.remove(active); }
            plan=0; retry=t+400; interrupted=false; markDirty();
        }
        if (unsafe || t<retry || f.hands().isEmpty() || holes.isEmpty()) { return; }
        // A completely looted crew needs an empty receiving chest before it can bring materials home.
        if (f.chests()==0) {
            for (BlockPos p : holes) {
                if (drawing.get(p).getBlock() instanceof BlockSlaveChest && w.isBlockLoaded(p)
                        && w.isAirBlock(p) && f.chest(w,p,EnumFacing.NORTH)) { break; }
            }
            if (f.chests()==0) { return; }
        }
        Map<BlockPos,IBlockState> batch=new LinkedHashMap<>();
        BlockPos origin=null;
        for (BlockPos p : holes) {
            if (origin!=null && (Math.abs(origin.getX()-p.getX())>7 || Math.abs(origin.getZ()-p.getZ())>7)) { continue; }
            if (!w.isBlockLoaded(p) || w.getTileEntity(p)!=null) { continue; }
            Block b=w.getBlockState(p).getBlock();
            if (b!=Blocks.AIR && b!=Blocks.SNOW_LAYER) { continue; }
            if (origin==null) { origin=p; }
            batch.put(p,drawing.get(p));
            if (batch.size()>=256) { break; }
        }
        if (batch.isEmpty()) { return; }
        Plan q=f.repair(w,batch);
        if (q!=null) { plan=q.id; markDirty(); }
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        // Palette stores registry names, never mod-specific numeric IDs.
        Map<IBlockState,Integer> palette=new LinkedHashMap<>();
        NBTTagList states=new NBTTagList();
        int[] cells=new int[order.size()*3];
        int i=0;
        for (BlockPos p : order) {
            IBlockState s=drawing.get(p);
            if (!palette.containsKey(s)) {
                NBTTagCompound entry=new NBTTagCompound();
                entry.setString("block",s.getBlock().getRegistryName().toString());
                entry.setInteger("meta",s.getBlock().getMetaFromState(s));
                palette.put(s,palette.size()+1);
                states.appendTag(entry);
            }
            cells[i++]=(int)(p.toLong()>>32);
            cells[i++]=(int)p.toLong();
            cells[i++]=palette.get(s)*(holes.contains(p) ? -1 : 1);
        }
        tag.setTag("states",states); tag.setIntArray("cells",cells);
        tag.setInteger("plan",plan); tag.setBoolean("interrupted",interrupted);
        return tag;
    }

    @Override public void readFromNBT(NBTTagCompound tag) {
        order.clear(); drawing.clear(); holes.clear();
        NBTTagList states=tag.getTagList("states",10);
        List<IBlockState> palette=new ArrayList<>();
        for (int i=0;i<states.tagCount();i++) {
            NBTTagCompound entry=states.getCompoundTagAt(i);
            Block b=Block.getBlockFromName(entry.getString("block"));
            palette.add(b==null || !structural(b) ? null : b.getStateFromMeta(entry.getInteger("meta")));
        }
        int[] cells=tag.getIntArray("cells");
        for (int i=0;i+2<cells.length;i+=3) {
            BlockPos p=BlockPos.fromLong(((long)cells[i]<<32)|(cells[i+1]&0xffffffffL));
            IBlockState s=palette.get(Math.abs(cells[i+2])-1);
            if (s==null) { continue; }
            order.add(p); drawing.put(p,s);
            if (cells[i+2]<0) { holes.add(p); }
        }
        plan=tag.getInteger("plan"); interrupted=tag.getBoolean("interrupted");
    }
}
