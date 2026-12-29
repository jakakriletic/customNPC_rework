package noppes.npcs.rework.slave;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.UUID;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.DimensionManager;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;

/** All crews of the world, and their files in customnpcs/slaves. */
public final class Crews {
    private Crews() { }

    static final UUID NOBODY = new UUID(0, 0);
    private static final Map<UUID, Crew> ALL = new LinkedHashMap<UUID, Crew>();
    private static File dir;
    private static int next = 1;

    static Collection<Crew> all() { load(); return ALL.values(); }

    static Crew of(UUID who) {
        load();
        Crew c = ALL.get(who);
        if (c == null) { ALL.put(who, c = new Crew(who)); if (who.equals(NOBODY)) { c.name = "Server"; c.human = false; } }
        return c;
    }

    static boolean scaffold(World w, BlockPos p) { for (Crew c : ALL.values()) { if (c.dim == w.provider.getDimension() && c.scaffold(p)) { return true; } } return false; }

    /** Fires others keep burning. */
    public interface Fires { boolean burns(World w, BlockPos p); }
    public static Fires fires;
    static boolean fire(World w, BlockPos p) { if (fires != null && fires.burns(w, p)) { return true; } for (Crew c : ALL.values()) { if (c.dim == w.provider.getDimension() && c.fire(p)) { return true; } } return false; }

    /** Chunks that have to stay awake for the work; asked for by the tickets of the smart NPCs. */
    public static void chunks(Map<Integer, LinkedHashSet<Long>> want) { if (CustomNpcs.RwSlaves == 1 && CustomNpcs.RwSlaveLoad == 1) { for (Crew c : ALL.values()) { c.chunks(want); } } }

    static void add(Crew c, Plan p) { load(); p.id = next++; p.owner = c.owner; p.dim = c.dim; p.dirty = true; c.plans.add(p); c.dirty = true; Net.changed(c); }
    static void remove(Crew c, Plan p) { c.plans.remove(p); c.strike(p); c.dirty = true; File f = file(p); if (f != null && f.exists()) { f.delete(); } Net.changed(c); }

    static void tick() { for (Crew c : new ArrayList<Crew>(ALL.values())) { boolean was = Slaves.tongue(c); try { c.tick(); } finally { Slaves.foreign = was; } } }

    private static File file(Plan p) { return dir == null ? null : new File(dir, "plan-" + p.id + ".dat"); }

    static void load() {
        if (dir != null || DimensionManager.getCurrentSaveRootDirectory() == null) { return; }
        dir = new File(DimensionManager.getCurrentSaveRootDirectory(), "customnpcs/slaves");
        File[] fs = dir.listFiles();
        if (fs == null) { return; }
        for (File f : fs) { if (f.getName().startsWith("plan-") && f.getName().endsWith(".dat")) { try { next = Math.max(next, Integer.parseInt(f.getName().substring(5, f.getName().length() - 4)) + 1); } catch (NumberFormatException other) { /* not one of ours */ } } }
        for (File f : fs) {
            if (!f.getName().startsWith("crew-") || !f.getName().endsWith(".dat")) { continue; }
            try {
                NBTTagCompound c = read(f);
                Crew k = Crew.read(c);
                for (int id : c.getIntArray("Plans")) {
                    File pf = new File(dir, "plan-" + id + ".dat");
                    if (!pf.exists()) { continue; }
                    try { k.plans.add(Plan.read(read(pf))); } catch (Exception e) { LogWriter.error("RWSLAVE " + pf, e); }
                }
                ALL.put(k.owner, k);
            } catch (Exception e) { LogWriter.error("RWSLAVE " + f, e); }
        }
    }
    private static NBTTagCompound read(File f) throws IOException { try (FileInputStream in = new FileInputStream(f)) { return CompressedStreamTools.readCompressed(in); } }

    static void save() {
        if (dir == null) { return; }
        for (Crew c : ALL.values()) {
            boolean any = !c.plans.isEmpty() || !c.members.isEmpty() || !c.chests.isEmpty() || c.dirty;
            if (!any) { continue; }
            dir.mkdirs();
            try {
                for (Plan p : c.plans) { if (p.dirty) { write(file(p), p.write(true)); p.dirty = false; } }
                write(new File(dir, "crew-" + c.owner + ".dat"), c.write());
                c.dirty = false;
            } catch (IOException e) { LogWriter.error("RWSLAVE cannot save", e); }
        }
    }
    /** First beside it, then over it: a crash leaves the old one. */
    private static void write(File f, NBTTagCompound c) throws IOException {
        File t = new File(f.getParentFile(), f.getName() + ".tmp");
        try (FileOutputStream o = new FileOutputStream(t)) { CompressedStreamTools.writeCompressed(c, o); }
        java.nio.file.Files.move(t.toPath(), f.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    static void forget() { ALL.clear(); dir = null; next = 1; }
}
