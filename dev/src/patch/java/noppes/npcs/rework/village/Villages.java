package noppes.npcs.rework.village;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.ExplosionEvent;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;

/** M47: villages that run themselves. Each is a file in the world's customnpcs/villages; what happens in it is kept beside it. Server thread only. */
public final class Villages {
    private Villages() { }

    private static final Map<String, Village> ALL = new LinkedHashMap<String, Village>();
    private static boolean installed, loaded;

    public static void install() { if (!installed) { installed = true; MinecraftForge.EVENT_BUS.register(new Villages()); } }
    static boolean on() { return CustomNpcs.RwVillage == 1 && CustomNpcs.RwSlaves == 1 && CustomNpcs.RwSmart >= 1; }

    static File dir() { File f = CustomNpcs.getWorldSaveDirectory("villages"); return f; }
    static List<Village> all() { return new ArrayList<Village>(ALL.values()); }
    static Village get(String name) { Village v = ALL.get(name.toLowerCase(Locale.ROOT)); if (v == null && ALL.size() == 1 && name.isEmpty()) { v = ALL.values().iterator().next(); } return v; }

    /** Reads the files; a village that runs already goes on as it is. */
    static List<String> load() {
        List<String> said = new ArrayList<String>();
        loaded = true;
        File[] l = dir().listFiles();
        if (l == null) { return said; }
        for (File f : l) {
            String n = f.getName().toLowerCase(Locale.ROOT);
            if (!n.endsWith(".json") || n.endsWith(".state.json")) { continue; }
            String id = n.substring(0, n.length() - 5);
            try { Village v = new Village(id, f); Village old = ALL.put(id, v); if (old != null) { old.save(); v.adopt(); } said.add(v.name + (v.founded() ? "" : ": is being founded")); }
            catch (Exception bad) { LogWriter.error("RWVILLAGE " + f, bad); said.add(f.getName() + ": " + bad); }
        }
        return said;
    }

    // Before the slaves and the smart ones: they find their village ready.
    @SubscribeEvent(priority = EventPriority.HIGH) public void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.START || !on()) { return; }
        if (!loaded) { load(); }
        for (Village v : ALL.values()) { try { v.tick(); } catch (RuntimeException bad) { v.stumbled(bad); } }
    }
    private static Village at(World w,BlockPos pos) {
        if (!(w instanceof WorldServer) || !on()) { return null; }
        for (Village v : ALL.values()) {
            int[] a=v.land;
            if (v.refuge!=null && v.founded() && !v.off() && v.dim==w.provider.getDimension()
                    && pos.getX()>=a[0] && pos.getZ()>=a[1] && pos.getX()<=a[2] && pos.getZ()<=a[3]) { return v; }
        }
        return null;
    }

    private static Village hometown(EntityNPCInterface n) {
        if (!on() || n.faction==null || n.rwCorpseLook!=null) { return null; }
        Village v=ALL.get(n.getEntityData().getString(North.HOME));
        if (v==null) { v=at(n.world,new BlockPos(n)); }
        return v!=null && v.refuge!=null && !v.off() && v.founded() && v.faction()==n.faction.id ? v : null;
    }

    public static void fallen(EntityNPCInterface n) {
        Village v=hometown(n);
        if (v!=null) { v.refuge.fallen(n,n.world.getTotalWorldTime()); }
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void breach(BlockEvent.BreakEvent e) {
        if (e.getPlayer() instanceof net.minecraftforge.common.util.FakePlayer) { return; }
        Village v=at(e.getWorld(),e.getPos());
        if (v!=null) { v.refuge.damage((WorldServer)e.getWorld(),e.getPos(),e.getState()); }
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void blast(ExplosionEvent.Detonate e) {
        if (e.getWorld().isRemote || !on()) { return; }
        for (BlockPos p:e.getAffectedBlocks()) {
            Village v=at(e.getWorld(),p);
            if (v!=null) { v.refuge.damage((WorldServer)e.getWorld(),p,e.getWorld().getBlockState(p)); }
        }
    }

    /** Mere inspection is harmless. Check both inventories because workers also use the store. */
    private static final class Loot {
        final Village village;
        final Map<Item,Integer> before, carried;
        Loot(Village v,IInventory chest,IInventory player) {
            village=v; before=counts(chest); carried=counts(player);
        }
        static Map<Item,Integer> counts(IInventory inv) {
            Map<Item,Integer> result=new java.util.HashMap<>();
            for (int i=0;i<inv.getSizeInventory();i++) {
                ItemStack s=inv.getStackInSlot(i);
                if (!s.isEmpty()) { result.merge(s.getItem(),s.getCount(),Integer::sum); }
            }
            return result;
        }
    }

    static boolean taken(int before,int after,int carried,int now) {
        return after<before && now>carried;
    }

    private static final Map<ContainerChest,Loot> OPEN=new java.util.WeakHashMap<>();
    @SubscribeEvent public void opened(PlayerContainerEvent.Open e) {
        if (!(e.getContainer() instanceof ContainerChest) || e.getEntityPlayer().world.isRemote || !on()) { return; }
        ContainerChest c=(ContainerChest)e.getContainer();
        IInventory chest=c.getLowerChestInventory();
        if (!(chest instanceof net.minecraft.tileentity.TileEntityChest)
                && !(chest instanceof noppes.npcs.rework.slave.TileSlaveChest)
                && !(chest instanceof net.minecraft.inventory.InventoryLargeChest)) { return; }
        Village v=at(e.getEntityPlayer().world,chest instanceof TileEntity ? ((TileEntity)chest).getPos() : new BlockPos(e.getEntityPlayer()));
        if (v!=null) { OPEN.put(c,new Loot(v,chest,e.getEntityPlayer().inventory)); }
    }
    @SubscribeEvent public void closed(PlayerContainerEvent.Close e) {
        if (e.getEntityPlayer().world.isRemote) { return; }
        Loot l=OPEN.remove(e.getContainer());
        if (l==null) { return; }
        Map<Item,Integer> after=Loot.counts(((ContainerChest)e.getContainer()).getLowerChestInventory());
        Map<Item,Integer> now=Loot.counts(e.getEntityPlayer().inventory);
        for (Item item:l.before.keySet()) {
            if (taken(l.before.get(item),after.getOrDefault(item,0),l.carried.getOrDefault(item,0),now.getOrDefault(item,0))) {
                l.village.refuge.pillage(e.getEntityPlayer().world.getTotalWorldTime());
                return;
            }
        }
    }

    @SubscribeEvent public void provisions(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        Entity source = event.getSource().getTrueSource();
        if (source instanceof EntityLivingBase && event.getEntityLiving() instanceof EntityNPCInterface && !source.world.isRemote) {
            EntityNPCInterface victim=(EntityNPCInterface)event.getEntityLiving();
            Village attacked=hometown(victim);
            if (attacked!=null && attacked.within(victim)) { attacked.refuge.harm(source.world.getTotalWorldTime()); }
        }
        if (!(source instanceof EntityNPCInterface) || source.world.isRemote || !on()) { return; }
        EntityNPCInterface npc = (EntityNPCInterface)source;
        Village home = ALL.get(npc.getEntityData().getString(North.HOME));
        if (home != null && home.north != null && npc.faction != null && npc.faction.id == home.faction()) {
            event.setAmount(event.getAmount() * home.north.strength());
        }
    }

    @SubscribeEvent public void save(WorldEvent.Save e) { if (!e.getWorld().isRemote && e.getWorld().provider.getDimension() == 0) { for (Village v : ALL.values()) { v.save(); } } }
    public static void stopping() { for (Village v : ALL.values()) { v.save(); } }
    public static void stopped() { OPEN.clear(); ALL.clear(); loaded = false; }

    /** The crew of thralls of the village somebody leads, null when he leads none. */
    public static net.minecraft.util.math.BlockPos post(UUID leader) {
        for (Village v : ALL.values()) {
            for (Village.Officer q : v.officers) { if (leader.equals(q.body)) { return q.at; } }
        }
        return null;
    }

    public static UUID crew(UUID leader) { if (!on()) { return null; } for (Village v : ALL.values()) { if (v.leads(leader)) { return v.crew; } } return null; }
    /** Whether somebody leads a village that has sworn to nobody: then no player gives him orders, not even an operator. */
    public static boolean free(UUID leader) { if (!on()) { return false; } for (Village v : ALL.values()) { if (v.free() && v.leads(leader)) { return true; } } return false; }
    /** The people of a free village do not see who builds or watches: a player in creative or spectator mode is not there for them. */
    public static boolean blind(EntityNPCInterface n, Entity e) {
        if (!(e instanceof EntityPlayer) || !(((EntityPlayer) e).capabilities.isCreativeMode || ((EntityPlayer) e).isSpectator()) || ALL.isEmpty() || n.faction == null || !on()) { return false; }
        for (Village v : ALL.values()) { if (v.free() && (v.faction() == n.faction.id || v.leads(n.getUniqueID()))) { return true; } }
        return false;
    }
    /** Whether a leader of a free village fights this one at sight: a player or NPC his faction hates, or a soldier of somebody's army on his land. */
    public static boolean foe(EntityNPCInterface n, EntityLivingBase e) {
        if (ALL.isEmpty() || !on()) { return false; }
        for (Village v : ALL.values()) { if (v.free() && v.leads(n.getUniqueID())) { return v.foe(e); } }
        return false;
    }
    public static boolean office(UUID who) { for (Village v : ALL.values()) { if (v.leads(who)) { return true; } } return false; }
    /** A plain order of one of its leaders. */
    public static String order(UUID leader, String text) { for (Village v : ALL.values()) { if (v.leads(leader)) { return v.order(text); } } return null; }
    public static void chunks(Map<Integer, LinkedHashSet<Long>> want) { if (on()) { for (Village v : ALL.values()) { v.chunks(want); } } }
}
