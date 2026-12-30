package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import noppes.npcs.entity.EntityNPCInterface;
import net.minecraftforge.fml.common.FMLCommonHandler;

/** Friends who share one task: what they know, where they live and who does what. Saved with the world. */
public final class Team {
    /** The last known state of a member, also when his chunk sleeps. */
    static final class Member {
        String name = "", doing = "";
        int dim;
        double x, y, z;
        float health;
        long seen;
        boolean gone;
        /** His whole self as of the last save, for the day the server crashes between saving the place he left and the place he went to. */
        NBTTagCompound soul;
        /** So many seconds his land has been there and he has not. */
        int missed;
        /** Seen on his feet since the server started: whoever is not there after that sleeps in his chunk or was sent away, he is not lost. */
        boolean met;
    }

    public final String name;
    Task task = Task.FREE;
    /** Goes up with every new order. */
    int order;
    UUID giver;
    BlockPos base;
    int baseDim;
    final Map<UUID, Member> members = new LinkedHashMap<UUID, Member>();
    /** Things found once that all may use: portals, a fortress, the stronghold. */
    final Map<String, Long> facts = new HashMap<String, Long>();
    /** What lies in the team's chests: chest -> its contents by item name. */
    final Map<Long, Map<String, Integer>> chests = new LinkedHashMap<Long, Map<String, Integer>>();
    /** Blocks the team placed itself, by dimension; path threads look too. */
    final Map<Integer, Set<Long>> own = new ConcurrentHashMap<Integer, Set<Long>>();
    /** Who works on what right now, so that two do not run for the same block. */
    private final Map<Long, UUID> claims = new HashMap<Long, UUID>();
    private final Map<Long, Long> claimed = new HashMap<Long, Long>();
    /** Free notes of the plans (watch journal, raid state). */
    NBTTagCompound notes = new NBTTagCompound();
    boolean done;
    /** M22.2: who commands them in a war, and the army that was put under him; null and "" without. */
    UUID general;
    String army = "";
    /** M22.3: "" = the general takes ships when there is a sea between, "on" always, "off" never. */
    String ships = "";
    final transient War war = new War(this);
    final transient Ferry ferry = new Ferry(this);
    /** Whom somebody of the team has asked already. */
    final transient Set<UUID> said = new java.util.HashSet<UUID>();
    /** Members in the world right now. */
    final transient List<Mind> live = new ArrayList<Mind>();
    long started;

    Team(String name) { this.name = name; }

    Mind leader() {
        for (UUID id : members.keySet()) { for (Mind m : live) { if (m.npc.getUniqueID().equals(id)) { return m; } } }
        return live.isEmpty() ? null : live.get(0);
    }

    /** The commander, if he is awake. */
    Mind general() { if (general != null) { for (Mind m : live) { if (m.npc.getUniqueID().equals(general)) { return m; } } } return null; }

    int index(Mind m) {
        int i = 0;
        for (UUID id : members.keySet()) { if (id.equals(m.npc.getUniqueID())) { return i; } i++; }
        return i;
    }

    int size() { int n = 0; for (Member m : members.values()) { if (!m.gone) { n++; } } return Math.max(1, n); }

    void order(Task t, UUID from) {
        if (general() != null && "harry".equals(general().role().soul) && t.kind != Task.Kind.SERVE && t.kind != Task.Kind.STOP) { return; }
        task = t;
        order++;
        done = false;
        if (from != null) { giver = from; }
        if (notes.hasKey("First")) { general = UUID.fromString(notes.getString("First")); }
        war.clear();
        notes = new NBTTagCompound();
        ferry.save(notes);
        said.clear();
        for (Mind m : live) { m.newOrder(); }
        Teams.dirty();
    }

    BlockPos fact(String key) { Long l = facts.get(key); return l == null ? null : BlockPos.fromLong(l); }
    void fact(String key, BlockPos p) { if (p == null) { facts.remove(key); } else { facts.put(key, p.toLong()); } Teams.dirty(); }

    /** Takes a place for a minute; false when a friend already has it. */
    boolean claim(BlockPos p, Mind m) {
        long k = p.toLong(), now = m.npc.world.getTotalWorldTime();
        UUID who = claims.get(k);
        if (who != null && !who.equals(m.npc.getUniqueID()) && now - claimed.get(k) < 1200) { return false; }
        claims.put(k, m.npc.getUniqueID());
        claimed.put(k, now);
        if (claims.size() > 2000) { claims.clear(); claimed.clear(); }
        return true;
    }

    boolean taken(BlockPos p, Mind m) {
        UUID who = claims.get(p.toLong());
        return who != null && !who.equals(m.npc.getUniqueID()) && m.npc.world.getTotalWorldTime() - claimed.get(p.toLong()) < 1200;
    }

    /** How many of a thing all members carry together. */
    int carried(Predicate<ItemStack> what) { int n = 0; for (Mind m : live) { n += m.pack.count(what); } return n; }

    Set<Long> own(int dim) {
        Set<Long> s = own.get(dim);
        if (s == null) { own.put(dim, s = java.util.Collections.newSetFromMap(new ConcurrentHashMap<Long, Boolean>())); }
        return s;
    }

    /** Tells the one who gave the order. */
    void report(String who, String text) {
        net.minecraft.server.MinecraftServer s = FMLCommonHandler.instance().getMinecraftServerInstance();
        noppes.npcs.LogWriter.info("RWSMART [" + name + "] " + who + ": " + text);
        if (s == null || giver == null) { return; }
        EntityPlayerMP p = s.getPlayerList().getPlayerByUUID(giver);
        if (p != null) { p.sendMessage(new TextComponentString(TextFormatting.GOLD + "[" + name + "] " + TextFormatting.YELLOW + who + TextFormatting.GRAY + ": " + text)); }
    }

    NBTTagCompound save() {
        NBTTagCompound c = new NBTTagCompound();
        c.setString("Name", name);
        c.setString("Task", task.toString());
        c.setInteger("Order", order);
        c.setBoolean("Done", done);
        c.setLong("Started", started);
        if (giver != null) { c.setUniqueId("Giver", giver); }
        if (general != null) { c.setUniqueId("General", general); }
        if (!army.isEmpty()) { c.setString("Army", army); }
        if (!ships.isEmpty()) { c.setString("Ships", ships); }
        if (base != null) { c.setLong("Base", base.toLong()); c.setInteger("BaseDim", baseDim); }
        NBTTagList l = new NBTTagList();
        for (Map.Entry<UUID, Member> e : members.entrySet()) {
            NBTTagCompound m = new NBTTagCompound();
            Member v = e.getValue();
            m.setUniqueId("Id", e.getKey());
            m.setString("Name", v.name); m.setString("Doing", v.doing); m.setInteger("Dim", v.dim);
            m.setDouble("X", v.x); m.setDouble("Y", v.y); m.setDouble("Z", v.z); m.setFloat("Health", v.health); m.setLong("Seen", v.seen); m.setBoolean("Gone", v.gone);
            for (Mind x : live) { if (x.npc.getUniqueID().equals(e.getKey()) && !x.npc.isDead) { v.soul = x.npc.writeToNBT(new NBTTagCompound()); v.soul.setString("id", "customnpcs:customnpc"); } }
            if (v.soul != null && !v.gone) { m.setTag("Soul", v.soul); }
            l.appendTag(m);
        }
        c.setTag("Members", l);
        NBTTagCompound f = new NBTTagCompound();
        for (Map.Entry<String, Long> e : facts.entrySet()) { f.setLong(e.getKey(), e.getValue()); }
        c.setTag("Facts", f);
        NBTTagList ch = new NBTTagList();
        for (Map.Entry<Long, Map<String, Integer>> e : chests.entrySet()) {
            NBTTagCompound one = new NBTTagCompound(), in = new NBTTagCompound();
            for (Map.Entry<String, Integer> i : e.getValue().entrySet()) { in.setInteger(i.getKey(), i.getValue()); }
            one.setLong("At", e.getKey()); one.setTag("In", in);
            ch.appendTag(one);
        }
        c.setTag("Chests", ch);
        NBTTagCompound o = new NBTTagCompound();
        for (Map.Entry<Integer, Set<Long>> e : own.entrySet()) {
            NBTTagList ls = new NBTTagList();
            int n = 0;
            for (Long p : e.getValue()) { if (++n > 20000) { break; } ls.appendTag(new NBTTagLong(p)); }
            o.setTag(String.valueOf(e.getKey()), ls);
        }
        c.setTag("Own", o);
        if (!war.fleet.ships.isEmpty()) { war.fleet.save(notes); }
        if (ferry.any()) { ferry.save(notes); }
        c.setTag("Notes", notes);
        return c;
    }

    static Team load(NBTTagCompound c) {
        Team t = new Team(c.getString("Name"));
        Task k = Task.parse(c.getString("Task"));
        t.task = k == null ? Task.FREE : k;
        t.order = c.getInteger("Order");
        t.done = c.getBoolean("Done");
        t.started = c.getLong("Started");
        if (c.hasUniqueId("Giver")) { t.giver = c.getUniqueId("Giver"); }
        if (c.hasUniqueId("General")) { t.general = c.getUniqueId("General"); }
        t.army = c.getString("Army");
        t.ships = c.getString("Ships");
        if (c.hasKey("Base")) { t.base = BlockPos.fromLong(c.getLong("Base")); t.baseDim = c.getInteger("BaseDim"); }
        NBTTagList l = c.getTagList("Members", 10);
        for (int i = 0; i < l.tagCount(); i++) {
            NBTTagCompound m = l.getCompoundTagAt(i);
            Member v = new Member();
            v.name = m.getString("Name"); v.doing = m.getString("Doing"); v.dim = m.getInteger("Dim");
            v.x = m.getDouble("X"); v.y = m.getDouble("Y"); v.z = m.getDouble("Z"); v.health = m.getFloat("Health"); v.seen = m.getLong("Seen"); v.gone = m.getBoolean("Gone");
            if (m.hasKey("Soul", 10)) { v.soul = m.getCompoundTag("Soul"); }
            t.members.put(m.getUniqueId("Id"), v);
        }
        NBTTagCompound f = c.getCompoundTag("Facts");
        for (String k2 : f.getKeySet()) { t.facts.put(k2, f.getLong(k2)); }
        NBTTagList ch = c.getTagList("Chests", 10);
        for (int i = 0; i < ch.tagCount(); i++) {
            NBTTagCompound one = ch.getCompoundTagAt(i), in = one.getCompoundTag("In");
            Map<String, Integer> m = new HashMap<String, Integer>();
            for (String k2 : in.getKeySet()) { m.put(k2, in.getInteger(k2)); }
            t.chests.put(one.getLong("At"), m);
        }
        NBTTagCompound o = c.getCompoundTag("Own");
        for (String d : o.getKeySet()) {
            NBTTagList ls = o.getTagList(d, 4);
            Set<Long> s = t.own(Integer.parseInt(d));
            for (int i = 0; i < ls.tagCount(); i++) { s.add(((NBTTagLong) ls.get(i)).getLong()); }
        }
        t.notes = c.getCompoundTag("Notes");
        return t;
    }

    /** Known from now on, awake or not. */
    void member(EntityNPCInterface npc) {
        if (members.containsKey(npc.getUniqueID())) { return; }
        Member v = new Member();
        v.name = npc.getName(); v.dim = npc.dimension; v.x = npc.posX; v.y = npc.posY; v.z = npc.posZ;
        members.put(npc.getUniqueID(), v);
        Teams.dirty();
    }
}
