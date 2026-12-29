package noppes.npcs.rework.village;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;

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
    @SubscribeEvent public void save(WorldEvent.Save e) { if (!e.getWorld().isRemote && e.getWorld().provider.getDimension() == 0) { for (Village v : ALL.values()) { v.save(); } } }
    public static void stopping() { for (Village v : ALL.values()) { v.save(); } }
    public static void stopped() { ALL.clear(); loaded = false; }

    /** The crew of thralls of the village somebody leads, null when he leads none. */
    public static UUID crew(UUID leader) { if (!on()) { return null; } for (Village v : ALL.values()) { if (v.leads(leader)) { return v.crew; } } return null; }
    /** A plain order of one of its leaders. */
    public static String order(UUID leader, String text) { for (Village v : ALL.values()) { if (v.leads(leader)) { return v.order(text); } } return null; }
    public static void chunks(Map<Integer, LinkedHashSet<Long>> want) { if (on()) { for (Village v : ALL.values()) { v.chunks(want); } } }
}
