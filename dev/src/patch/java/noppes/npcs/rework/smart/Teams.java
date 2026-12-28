package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.DimensionManager;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.entity.EntityNPCInterface;

/** All teams of the world. Server thread only. */
public final class Teams extends WorldSavedData {
    private static final String KEY = "rwsmart_teams";
    private static Teams data;

    private final Map<String, Team> teams = new LinkedHashMap<String, Team>();

    public Teams(String key) { super(key); }

    private static Teams data() {
        if (data == null) {
            WorldServer w = DimensionManager.getWorld(0);
            if (w == null) { return new Teams(KEY); }
            data = (Teams) w.getMapStorage().getOrLoadData(Teams.class, KEY);
            if (data == null) { data = new Teams(KEY); w.getMapStorage().setData(KEY, data); }
        }
        return data;
    }

    /** Only after a crash may somebody be missing whose chunk was saved without him. */
    private boolean crashed, open = true;
    /** The server closes in good order: everybody is saved where he stands. */
    static void close() { if (data != null) { data.open = false; data.markDirty(); } }

    static void dirty() { if (data != null) { data.markDirty(); } }
    /** The server stops: the next world has its own teams. */
    static void forget() { data = null; }

    static Collection<Team> all() { return data().teams.values(); }
    static Team get(String name) { return data().teams.get(key(name)); }
    private static String key(String name) { return name.trim().toLowerCase(Locale.ROOT); }

    static Team make(String name) {
        Team t = get(name);
        if (t == null) { data().teams.put(key(name), t = new Team(name.trim())); dirty(); }
        return t;
    }

    static void drop(Team t) { data().teams.remove(key(t.name)); dirty(); }

    static String freeName() { for (int i = 1; ; i++) { if (get("ekipa" + i) == null) { return "ekipa" + i; } } }

    @Override public void readFromNBT(NBTTagCompound c) {
        teams.clear();
        // Still open: the server went down without closing the book.
        crashed = c.getBoolean("Open");
        NBTTagList l = c.getTagList("Teams", 10);
        for (int i = 0; i < l.tagCount(); i++) { Team t = Team.load(l.getCompoundTagAt(i)); teams.put(key(t.name), t); }
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound c) {
        NBTTagList l = new NBTTagList();
        for (Team t : teams.values()) { l.appendTag(t.save()); }
        c.setTag("Teams", l);
        c.setBoolean("Open", open);
        return c;
    }

    // ---- people

    private static final String[] MEN = {"Luka", "Miha", "Tine", "Jure", "Matic", "Anže", "Rok", "Gašper", "Blaž", "Urban", "Domen", "Nejc", "Primož", "Klemen",
        "Andraž", "Jakob", "Žiga", "Tadej", "Gregor", "Vid", "Aljaž", "Bor", "Jernej", "Lovro", "Peter", "Simon", "Tomaž", "Matevž", "Štefan", "Martin", "Jan", "Filip", "Tilen", "Erazem", "Črt", "Izak", "Oton", "Bine", "Florjan", "Valentin"};
    private static final String[] WOMEN = {"Maja", "Nika", "Eva", "Tjaša", "Zala", "Neža", "Ajda", "Lara",
        "Ana", "Katja", "Urška", "Manca", "Špela", "Brina", "Živa", "Hana", "Petra", "Tina", "Meta", "Julija", "Klara", "Polona", "Rozalija", "Veronika"};
    private static final String[] MEN_SKINS = {"bodyguardsteve", "camosteve", "casualsteve", "guardsteve", "knightsteve", "mercenarysteve", "minersteve", "townsmansteve", "arcticsteve", "tribehunter1", "steampunksteve"};
    private static final String[] WOMEN_SKINS = {"minerstephanie", "townsmanstephanie", "stephanie", "camoradiostephanie", "tribewoman1"};

    /** Puts a new smart NPC into the world. */
    static EntityCustomNpc spawn(World w, double x, double y, double z, Team team, Persona persona, String name) {
        Random r = w.rand;
        EntityCustomNpc npc = new EntityCustomNpc(w);
        boolean woman = name == null && r.nextInt(3) == 0;
        if (name == null) { name = freeName(team, woman ? WOMEN : MEN, r); }
        npc.display.setName(name);
        npc.display.setSkinTexture("customnpcs:textures/entity/" + (woman ? "humanfemale/" + WOMEN_SKINS[r.nextInt(WOMEN_SKINS.length)] : "humanmale/" + MEN_SKINS[r.nextInt(MEN_SKINS.length)]) + ".png");
        npc.setLocationAndAngles(x, y, z, r.nextFloat() * 360, 0);
        npc.ais.setStartPos(new BlockPos(x, y, z));
        npc.advanced.setRole(RoleSmart.ID);
        RoleSmart role = (RoleSmart) npc.roleInterface;
        role.setUp();
        role.team = team.name;
        role.persona = persona != null ? persona : Persona.values()[r.nextInt(Persona.values().length)];
        npc.setHealth(npc.getMaxHealth());
        // A new one is a cube of one block until somebody asks for his true size.
        npc.updateHitbox();
        w.spawnEntity(npc);
        npc.updateClient = true;
        team.member(npc);
        return npc;
    }

    private static String freeName(Team t, String[] pool, Random r) {
        // First a name nobody in the world bears, then at least one that is free in his own team.
        java.util.Set<String> all = new java.util.HashSet<String>();
        for (Team o : all()) { for (Team.Member m : o.members.values()) { all.add(m.name); } for (Mind m : o.live) { all.add(m.npc.getName()); } }
        for (int i = 0; i < 80; i++) {
            String n = pool[r.nextInt(pool.length)];
            boolean used = i < 60 && all.contains(n);
            for (Team.Member m : t.members.values()) { used |= m.name.equals(n); }
            for (Mind m : t.live) { used |= m.npc.getName().equals(n); }
            if (!used) { return n; }
        }
        return pool[r.nextInt(pool.length)] + (2 + r.nextInt(97));
    }

    static List<Mind> minds() { List<Mind> l = new ArrayList<Mind>(); for (Team t : all()) { l.addAll(t.live); } return l; }

    static Mind mind(EntityNPCInterface npc) { return npc.roleInterface instanceof RoleSmart ? ((RoleSmart) npc.roleInterface).mind : null; }

    /** The same team, so no blow counts. */
    static boolean friends(EntityNPCInterface a, EntityNPCInterface b) {
        String t = team(a);
        return t != null && belongs(b, t);
    }

    /** The team he is of, or serves; null for everybody else. */
    static String team(EntityNPCInterface n) {
        if (n.roleInterface instanceof RoleSmart) { return ((RoleSmart) n.roleInterface).team; }
        if (n.rwVassal != null) { return n.rwVassal.team; }
        // An army under the general of a team.
        String a = n.getRwArmy();
        if (a != null && !a.isEmpty() && !n.world.isRemote) { for (Team t : all()) { if (t.army.equalsIgnoreCase(a)) { return t.name; } } }
        return null;
    }
    static boolean belongs(EntityNPCInterface n, String team) { return team.equalsIgnoreCase(team(n)); }

    // ---- the tick of the whole

    static void tick(MinecraftServer server) {
        long now = server.getTickCounter();
        for (Team t : all()) {
            t.war.fleet.tick();
            t.ferry.tick();
            for (int i = t.live.size() - 1; i >= 0; i--) { if (t.live.get(i).lost()) { t.live.remove(i); } }
            if (now % 20 == 0) {
                for (Mind m : t.live) {
                    Team.Member v = t.members.get(m.npc.getUniqueID());
                    if (v == null) { t.members.put(m.npc.getUniqueID(), v = new Team.Member()); }
                    v.name = m.npc.getName(); v.doing = m.status(); v.dim = m.npc.dimension; v.x = m.npc.posX; v.y = m.npc.posY; v.z = m.npc.posZ;
                    v.health = m.npc.getHealth(); v.seen = m.npc.world.getTotalWorldTime(); v.gone = false; v.met = true;
                }
                // After a crash: his land is loaded and for a minute nobody is there. He comes back as he was at the last save.
                // At any other time he sleeps in a chunk near by, and a second one of him would wake up beside him.
                for (Map.Entry<UUID, Team.Member> e : t.members.entrySet()) {
                    Team.Member v = e.getValue();
                    if (!data().crashed || v.met) { continue; }
                    net.minecraft.world.WorldServer w = v.gone ? null : net.minecraftforge.common.DimensionManager.getWorld(v.dim);
                    if (w == null || !w.isBlockLoaded(new net.minecraft.util.math.BlockPos(v.x, v.y, v.z))) { if (v.missed > 0) { v.missed--; } continue; }
                    if (w.getEntityFromUuid(e.getKey()) != null) { v.missed = 0; continue; }
                    boolean live = false;
                    for (Mind m : t.live) { live |= m.npc.getUniqueID().equals(e.getKey()) && Travel.here(m.npc); }
                    if (live) { v.missed = 0; continue; }
                    // He may have walked on since: the land around must be awake before he is called lost.
                    if (++v.missed == 50) { for (int x = -5; x <= 5; x++) { for (int z = -5; z <= 5; z++) { w.getChunkProvider().provideChunk(((int) Math.floor(v.x) >> 4) + x, ((int) Math.floor(v.z) >> 4) + z); } } }
                    if (v.missed < 60) { continue; }
                    v.met = true;
                    v.missed = 0;
                    v.gone = true;
                    net.minecraft.entity.Entity back = v.soul == null ? null : net.minecraft.entity.EntityList.createEntityFromNBT(v.soul, w);
                    if (back instanceof EntityNPCInterface) {
                        back.dimension = v.dim;
                        back.setLocationAndAngles(v.x, v.y + 0.1, v.z, back.rotationYaw, 0);
                        v.gone = !w.spawnEntity(back);
                    }
                    noppes.npcs.LogWriter.info("RWSMART " + v.name + " of " + t.name + (v.gone ? " is nowhere to be found" : " was lost and is back from the last save"));
                }
            }
        }
        if (now % 200 == 0) { dirty(); }
        Tickets.tick(server);
        Nature.tick(server);
        Claude.tick();
    }

    static int max() { return Math.max(1, CustomNpcs.RwSmartMax); }
}
