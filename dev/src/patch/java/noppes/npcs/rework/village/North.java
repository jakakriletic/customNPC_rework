package noppes.npcs.rework.village;

import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLog;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.slave.Foreman;
import noppes.npcs.rework.slave.Plan;
import noppes.npcs.rework.slave.RoleSlave;
import noppes.npcs.rework.slave.VikingWorks;
import noppes.npcs.rework.smart.Puppet;

/** One reeve per settlement. Goods, fuel and money are real stacks in the crew's stores. */
final class North {
    static final String HOME = "RwNorseHome";
    final Village v;
    final VikingWorks sites;
    private long next;
    private int people;
    private String priority = "";
    private static final Predicate<ItemStack> GOLD = s -> s.getItem()==Items.GOLD_INGOT && !s.hasTagCompound();
    private static final Predicate<ItemStack> FUEL = s -> s.getItem()==Items.COAL;
    private static final Predicate<ItemStack> MEAL = s -> s.getItem() instanceof ItemFood
        && s.getItem()!=Items.GOLDEN_APPLE && s.getItem()!=Items.ROTTEN_FLESH && s.getItem()!=Items.SPIDER_EYE
        && s.getItem()!=Items.POISONOUS_POTATO && s.getItem()!=Items.FISH && s.getItem()!=Items.CHICKEN
        && s.getItem()!=Items.BEEF && s.getItem()!=Items.PORKCHOP && s.getItem()!=Items.RABBIT && s.getItem()!=Items.MUTTON;

    private enum Good {
        FOOD(MEAL,16), WOOD(s -> Block.getBlockFromItem(s.getItem()) instanceof BlockLog,16),
        STONE(s -> Block.getBlockFromItem(s.getItem())==Blocks.COBBLESTONE,32),
        COAL(FUEL,12), IRON(s -> s.getItem()==Items.IRON_INGOT,4);
        final Predicate<ItemStack> match;
        final int load;
        Good(Predicate<ItemStack> match,int load) { this.match=match; this.load=load; }
    }

    static North of(Village v) {
        if (v.sole || v.dim!=0 || !v.recipe.has("book") || !"vikings".equals(v.recipe.get("book").getAsString())
                || !v.id.matches("vikings|kaldbek|frostholt") || v.officer("larder")==null) { return null; }
        VikingWorks sites = new VikingWorks(v.id);
        for (BlockPos p : new BlockPos[]{sites.hall, sites.smith, sites.square, sites.pit}) {
            if (p.getX()<v.land[0] || p.getZ()<v.land[1] || p.getX()>v.land[2] || p.getZ()>v.land[3]) { return null; }
        }
        return new North(v,sites);
    }
    private North(Village v,VikingWorks sites) { this.v=v; this.sites=sites; }
    private int value(String key) { return v.state.has(key) ? v.state.get(key).getAsInt() : 0; }
    private void set(String key,long n) { v.state.addProperty(key,n); v.dirty=true; }
    private boolean due(String key,long now) { return !v.state.has(key) || v.state.get(key).getAsLong()<=now; }
    boolean slow() { return "frostholt".equals(v.id); }
    boolean hungry() { return !v.state.has("hunger") || v.state.get("hunger").getAsBoolean(); }
    static int debt(int before, int need, int got) {
        return Math.max(0,Math.min(4,before+(got>=need ? -1 : got*2<need ? 2 : 1)));
    }
    static float strength(int debt) { return 1F - 0.1F * Math.max(0,Math.min(4,debt)); }
    float strength() { return hungry() && !v.off() ? strength(value("missedMeals")) : 1; }

    private void census(WorldServer w,Foreman f,long t) {
        int faction=v.faction();
        if (faction<0) { return; }
        int[] a=v.land;
        people=0;
        for (EntityNPCInterface n : w.getEntitiesWithinAABB(EntityNPCInterface.class,
                new AxisAlignedBB(a[0],0,a[1],a[2]+1,256,a[3]+1))) {
            if (!n.isEntityAlive() || n.rwCorpseLook!=null || n.roleInterface instanceof RoleSlave
                    || n.faction==null || n.faction.id!=faction) { continue; }
            if (!n.getEntityData().hasKey(HOME)) { n.getEntityData().setString(HOME,v.id); }
            if (v.id.equals(n.getEntityData().getString(HOME)) || n.getEntityData().hasKey(Refuge.GUEST)) { people++; }
        }
        if (!hungry() || people==0 || !due("nextMeal",t)) { return; }
        int want=(people+2)/3, got=0;
        // A serving feeds three. Mixed dishes are taken one compatible stack at a time.
        while (got<want) {
            ItemStack dish=f.take(MEAL,want-got);
            if (dish.isEmpty()) { break; }
            got+=dish.getCount();
        }
        set("missedMeals",debt(value("missedMeals"),want,got));
        set("nextMeal",t+12000);
    }

    private int reserve(Good g) {
        switch (g) {
            case FOOD: return Math.max(48,people*2);
            case WOOD: return 128;
            case STONE: return 192;
            case COAL: return 48;
            default: return 16;
        }
    }

    static boolean surplus(int stock,int reserve,int shipment) { return stock>=reserve+shipment; }

    private void trade(Foreman buyer,long t) {
        for (Good need : Good.values()) {
            int stock=buyer.holds(need.match);
            if (stock>=reserve(need)) { continue; }
            for (Village other : Villages.all()) {
                North seller=other.north;
                if (seller==null || other==v || other.off() || !other.founded() || seller.people==0 || other.refuge.unsafe(t)
                        || !seller.due("nextTrade",t) || !seller.manager()) { continue; }
                Foreman f=other.foreman();
                if (!surplus(f.holds(need.match),seller.reserve(need),need.load)) { continue; }
                boolean relief=need==Good.FOOD && stock<reserve(need)/4;
                Good barter=null;
                if (!relief) {
                    for (Good offer : Good.values()) {
                        if (offer!=need && surplus(buyer.holds(offer.match),reserve(offer),offer.load)
                                && f.holds(offer.match)<seller.reserve(offer)) { barter=offer; break; }
                    }
                }
                int cost=relief ? 0 : barter==null ? 1 : barter.load;
                if (!buyer.exchange(f,need.match,need.load,barter==null ? GOLD : barter.match,cost)) { continue; }
                String deal=other.name+" -> "+v.name+": "+need.load+" "+need+" for "
                    +(relief ? "famine relief" : barter==null ? "1 gold" : cost+" "+barter);
                for (North side : new North[]{this,seller}) {
                    side.v.state.addProperty("lastTrade",deal);
                    side.set("nextTrade",t+2400);
                }
                LogWriter.info("RWVILLAGE "+deal);
                return;
            }
        }
        set("nextTrade",t+600);
    }

    private boolean manager() {
        Puppet p=v.puppet(v.officer("larder"));
        return p!=null && p.npc().isEntityAlive() && !p.fights() && !p.asleep();
    }

    private void smelt(WorldServer w,Foreman f) {
        for (BlockPos p : sites.ovens) {
            if (!w.isBlockLoaded(p) || !(w.getTileEntity(p) instanceof TileEntityFurnace)) { continue; }
            TileEntityFurnace oven=(TileEntityFurnace)w.getTileEntity(p);
            ItemStack out=oven.getStackInSlot(2);
            if (!out.isEmpty() && (out.getItem()==Items.IRON_INGOT || out.getItem()==Items.GOLD_INGOT)) {
                oven.setInventorySlotContents(2,f.put(out));
                oven.markDirty();
            }
            if (!oven.getStackInSlot(2).isEmpty()) { continue; }
            if (oven.getStackInSlot(0).isEmpty()) {
                ItemStack ore=f.take(s -> Block.getBlockFromItem(s.getItem())==Blocks.GOLD_ORE
                        || Block.getBlockFromItem(s.getItem())==Blocks.IRON_ORE,8);
                if (!ore.isEmpty()) { oven.setInventorySlotContents(0,ore); oven.markDirty(); }
            }
            Block b=Block.getBlockFromItem(oven.getStackInSlot(0).getItem());
            if ((b==Blocks.IRON_ORE || b==Blocks.GOLD_ORE) && oven.getStackInSlot(1).isEmpty()
                    && !oven.isBurning() && f.holds(FUEL)>4) {
                oven.setInventorySlotContents(1,f.take(FUEL,1));
                oven.markDirty();
            }
        }
    }

    void tick(WorldServer w,long t,boolean light) {
        if (t<next) { return; }
        next=t+200;
        Foreman f=v.foreman();
        if (f.home()==null || !w.isBlockLoaded(f.home())) { return; }
        int phase=value("civic");
        if (phase>0 && !v.refuge.unsafe(t)) {
            boolean first=value("storeFitted")==0;
            f.warehouse(w,sites.bins,first);
            if (first && w.isAreaLoaded(sites.hall,5)) { set("storeFitted",1); }
        }
        if (phase>1) { smelt(w,f); }
        if (value("giftedGold")<48 && f.room()>0) {
            int n=48-value("giftedGold");
            set("giftedGold",48-f.put(new ItemStack(Items.GOLD_INGOT,n)).getCount());
        }
        census(w,f,t);
        if (v.refuge.unsafe(t) || !light || !manager()) { return; }
        if (due("nextTrade",t)) { trade(f,t); }
        int[] goods=f.goods(), lacks=f.lacks();
        String work=f.holds(MEAL)<reserve(Good.FOOD) ? "FARM" : goods[0]<96 || lacks[0]>0 ? "WOOD"
            : goods[1]<160 || goods[2]<32 || lacks[1]>0 ? "MINE" : "";
        if (work.equals("FARM") && value("reserveField")==0 && arable(w)) {
            set("reserveField",1);
            v.estate();
            Steward.say(v.puppet(v.officer("larder")).npc(),"Break the reserve ground for wheat. Dig a well in the middle.");
        }
        if (!work.equals(priority)) {
            priority=work;
            if (!work.isEmpty()) {
                Village.Officer officer=overseer(work);
                Steward.say(v.puppet(v.officer("larder")).npc(),officer.name+", we are short. Send more hands to the "
                    +(work.equals("FARM") ? "fields." : work.equals("WOOD") ? "woodlot." : "mine."));
            }
        }
        if (!due("nextWorks",t) || f.hands().isEmpty() || f.builds()) { return; }
        Puppet master=v.puppet(overseer("BUILD"));
        if (master==null || !master.npc().isEntityAlive() || master.fights() || master.asleep()) { return; }
        if (phase>=4) { return; }
        if (phase==1 && !w.isAreaLoaded(sites.pit,10)) { return; }
        if (phase==1 && f.mine()!=0) { f.deepen(w); }
        if (phase==1 && f.mine()==0 && !"vikings".equals(v.id) && f.mineFits(w,sites.pit.getX(),sites.pit.getZ())) {
            f.mine(w,sites.pit.getX(),sites.pit.getZ());
            Steward.say(master.npc(),"Open the shaft. Timber every landing.");
        }
        if (phase==3 && !w.isAreaLoaded(new BlockPos(v.land[0],64,v.land[1]),new BlockPos(v.land[2],64,v.land[3]))) { return; }
        Plan q=sites.order(f,w,phase);
        if (q==null) { set("nextWorks",t+2400); return; }
        if (q.state==Plan.State.DONE) {
            set("civic",phase+1);
            set("nextWorks",t+(slow()?48000:6000));
        } else {
            Steward.say(master.npc(),"Bring beams and stone for the "+q.name+".");
            set("nextWorks",t+2400);
        }
    }

    Village.Officer overseer(String job) {
        // The reeve reports to the chief, who can call in extra field hands.
        Village.Officer o=v.officer(job.equals("FARM") ? "chief" : job.equals("HERD") ? "larder"
                : job.equals("WOOD") ? "scout" : "works");
        if (o==null) { o=v.officer("guard"); }
        return o==null ? v.officer("chief") : o;
    }

    void adjust(Map<String,Integer> jobs,Foreman f,WorldServer w) {
        String target=priority;
        if ("MINE".equals(target) && f.mine()!=2 || "WOOD".equals(target) && f.woodless(w)) { target=""; }
        if (f.builds() || f.mine()==1) { assign(jobs,"BUILD",1); }
        if (!target.isEmpty()) { assign(jobs,target,slow()?1:Math.max(2,f.hands().size()/3)); }
        if (f.mine()==2 && jobs.get("MINE")==0 && !f.builds() && !"FARM".equals(target)) { assign(jobs,"MINE",1); }
    }

    static void assign(Map<String,Integer> jobs,String target,int count) {
        while (jobs.get(target)<count) {
            String from=null;
            for (String k : jobs.keySet()) {
                if (target.equals(k) || jobs.get(k)<=("BUILD".equals(k) || "FARM".equals(k) ? 1 : 0)) { continue; }
                if (from==null || jobs.get(k)>jobs.get(from)) { from=k; }
            }
            if (from==null) { return; }
            jobs.put(from,jobs.get(from)-1);
            jobs.put(target,jobs.get(target)+1);
        }
    }

    private BlockPos reserveField() {
        return "vikings".equals(v.id) ? new BlockPos(-590,69,216)
            : slow() ? new BlockPos(-995,70,-613) : new BlockPos(-928,74,-151);
    }

    private boolean arable(WorldServer w) {
        BlockPos p=reserveField();
        if (!w.isAreaLoaded(p,6)) { return false; }
        for (int x=-4;x<=4;x++) { for (int z=-4;z<=4;z++) {
            BlockPos q=p.add(x,0,z);
            Block b=w.getBlockState(q.down()).getBlock();
            if (b!=Blocks.DIRT && b!=Blocks.GRASS || w.getTileEntity(q)!=null || w.getTileEntity(q.down())!=null) { return false; }
            if (!w.isAirBlock(q) && w.getBlockState(q).getBlock()!=Blocks.SNOW_LAYER
                    && w.getBlockState(q).getMaterial()!=net.minecraft.block.material.Material.PLANTS) { return false; }
        } }
        return true;
    }

    void estate(com.google.gson.JsonObject recipe) {
        if (value("reserveField")==0) { return; }
        BlockPos p=reserveField();
        com.google.gson.JsonObject field=new com.google.gson.JsonObject();
        field.addProperty("crop","wheat");
        com.google.gson.JsonArray box=new com.google.gson.JsonArray(), water=new com.google.gson.JsonArray(), well=new com.google.gson.JsonArray();
        for (int n : new int[]{p.getX()-4,p.getY(),p.getZ()-4,p.getX()+4,p.getZ()+4}) { box.add(n); }
        well.add(p.getX()); well.add(p.getZ()); water.add(well);
        field.add("box",box); field.add("water",water);
        recipe.getAsJsonArray("fields").add(field);
    }

    BlockPos seat(int i,BlockPos previous) {
        if (value("civic")<3 || i>=5) { return previous; }
        int[][] seats={{0,-2},{-2,0},{2,0},{-1,2},{1,2}};
        return sites.square.add(seats[i][0],0,seats[i][1]);
    }

    String council(Foreman f) {
        return "We have "+f.holds(MEAL)+" portions and "+f.holds(GOLD)+" gold in store. "
            +(priority.isEmpty() ? "Our neighbours can buy the surplus." : "We need more hands at the "
                +("WOOD".equals(priority) ? "woodlot." : "MINE".equals(priority) ? "mine." : "fields."));
    }

    String report(Foreman f) {
        return "\nStores: "+v.officer("larder").name+", "+f.holds(GOLD)+" gold, "+f.holds(MEAL)+" ready meals, "
            +Math.round(strength()*100)+"% combat strength, priority "+(priority.isEmpty()?"routine":priority)
            +", works "+value("civic")+"/4"+(v.state.has("lastTrade") ? ", last trade "+v.state.get("lastTrade").getAsString() : "");
    }
}
