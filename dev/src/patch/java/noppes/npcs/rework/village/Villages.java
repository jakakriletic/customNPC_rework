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
    @SubscribeEvent public void provisions(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        Entity source = event.getSource().getTrueSource();
        if (!(source instanceof EntityNPCInterface) || source.world.isRemote || !on()) { return; }
        EntityNPCInterface npc = (EntityNPCInterface)source;
        Village home = ALL.get(npc.getEntityData().getString(North.HOME));
        if (home != null && home.north != null && npc.faction != null && npc.faction.id == home.faction()) {
            event.setAmount(event.getAmount() * home.north.strength());
        }
    }

    @SubscribeEvent public void save(WorldEvent.Save e) { if (!e.getWorld().isRemote && e.getWorld().provider.getDimension() == 0) { for (Village v : ALL.values()) { v.save(); } } }
    public static void stopping() { for (Village v : ALL.values()) { v.save(); } }
    public static void stopped() { ALL.clear(); loaded = false; }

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
