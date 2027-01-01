package noppes.npcs.rework.village;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EntityList;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.controllers.FactionController;
import noppes.npcs.controllers.ServerCloneController;
import noppes.npcs.controllers.data.Faction;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.slave.Foreman;
import noppes.npcs.rework.slave.Plan;
import noppes.npcs.rework.smart.Puppet;
import noppes.npcs.rework.soul.Souls;

/** One village: who lives there and where, how it was founded, what its leaders have decided. */
final class Village {
    /** One of those who lead it. */
    static final class Officer { String id = "", office = "", name = ""; BlockPos at; int range = 14; UUID body; }

    final String id, name;
    final UUID crew;
    final JsonObject recipe;
    final int dim;
    final int[] land;
    final boolean sole;
    final List<Officer> officers = new ArrayList<Officer>();
    /** What changes: how far the founding is, numbers fixed by the lord, places chosen since. */
    JsonObject state = new JsonObject();
    private final File file;
    private final Steward steward;
    final North north;
    final Refuge refuge;
    private int stage, step;
    private long failedAt = -1000, ready = -1;
    boolean dirty;

    Village(String id, File f) throws IOException {
        this.id = id;
        recipe = read(f);
        name = recipe.get("name").getAsString();
        // M50: a settlement of slaves that somebody owns already, under one overseer who is there already.
        sole = recipe.has("sole") && recipe.get("sole").getAsBoolean();
        crew = recipe.has("crew") ? UUID.fromString(recipe.get("crew").getAsString()) : UUID.nameUUIDFromBytes(("rwvillage:" + id).getBytes(StandardCharsets.UTF_8));
        dim = recipe.has("dim") ? recipe.get("dim").getAsInt() : 0;
        JsonArray l = recipe.getAsJsonArray("land");
        land = new int[] {l.get(0).getAsInt(), l.get(1).getAsInt(), l.get(2).getAsInt(), l.get(3).getAsInt()};
        for (JsonElement e : recipe.getAsJsonArray("officers")) {
            JsonObject o = e.getAsJsonObject();
            Officer q = new Officer();
            q.id = o.get("id").getAsString(); q.office = o.get("office").getAsString(); q.at = pos(o.get("at")); q.name = o.get("name").getAsString();
            if (o.has("range")) { q.range = o.get("range").getAsInt(); }
            officers.add(q);
        }
        file = new File(f.getParentFile(), id + ".state.json");
        if (file.exists()) { state = read(file); }
        stage = state.has("stage") ? state.get("stage").getAsInt() : 0;
        step = state.has("step") ? state.get("step").getAsInt() : 0;
        if (state.has("officers")) { for (Officer q : officers) { JsonObject o = state.getAsJsonObject("officers"); if (o.has(q.id)) { q.body = UUID.fromString(o.get(q.id).getAsString()); } } }
        north = North.of(this);
        refuge = north == null ? null : new Refuge(this);
        steward = new Steward(this);
        estate();
    }
    /** After its file was read again. */
    void adopt() { }

    private static JsonObject read(File f) throws IOException { String t = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8); return new JsonParser().parse(t.startsWith("\uFEFF") ? t.substring(1) : t).getAsJsonObject(); }
    void save() {
        if (!dirty) { return; }
        dirty = false;
        state.addProperty("stage", stage); state.addProperty("step", step);
        JsonObject o = new JsonObject();
        for (Officer q : officers) { if (q.body != null) { o.addProperty(q.id, q.body.toString()); } }
        state.add("officers", o);
        try {
            File n = new File(file.getPath() + ".new");
            Files.write(n.toPath(), new GsonBuilder().setPrettyPrinting().create().toJson(state).getBytes(StandardCharsets.UTF_8));
            Files.move(n.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException bad) { LogWriter.error("RWVILLAGE cannot save " + file, bad); }
    }
    void stumbled(RuntimeException bad) { long t = System.currentTimeMillis(); if (t - failedAt > 60000) { failedAt = t; LogWriter.error("RWVILLAGE " + name + " stumbled", bad); } }

    static BlockPos pos(JsonElement e) { JsonArray a = e.getAsJsonArray(); return new BlockPos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()); }
    JsonArray list(String k) { return recipe.has(k) ? recipe.getAsJsonArray(k) : new JsonArray(); }
    WorldServer world() { return DimensionManager.getWorld(dim); }
    Foreman foreman() { return Foreman.of(crew, recipe.has("crew") ? "" : name); }
    /** M50: switched off, it stays as it is and its slaves are ordinary ones again. */
    boolean off() { return state.has("off"); }
    boolean founded() { return stage >= STAGES; }
    boolean leads(UUID who) { for (Officer q : officers) { if (who != null && who.equals(q.body)) { return true; } } return false; }
    Officer officer(String office) { if (sole) { return officers.get(0); } for (Officer q : officers) { if (q.office.equals(office)) { return q; } } return null; }
    Puppet puppet(Officer q) { if (q == null || q.body == null) { return null; } WorldServer w = world(); Entity e = w == null ? null : w.getEntityFromUuid(q.body); return e instanceof EntityNPCInterface ? Puppet.of((EntityNPCInterface) e) : null; }

    /** Herds, fields and beds for the thralls, with what has been changed since the founding. */
    void estate() {
        JsonObject o = new JsonParser().parse(recipe.toString()).getAsJsonObject();
        if (state.has("keep")) { for (JsonElement e : o.getAsJsonArray("pens")) { JsonObject p = e.getAsJsonObject(); String k = p.get("beast").getAsString(); if (state.getAsJsonObject("keep").has(k)) { p.add("keep", state.getAsJsonObject("keep").get(k)); } } }
        if (state.has("crops")) { int i = 1; for (JsonElement e : o.getAsJsonArray("fields")) { String k = "" + i++; if (state.getAsJsonObject("crops").has(k)) { e.getAsJsonObject().add("crop", state.getAsJsonObject("crops").get(k)); } } }
        if (north != null) { o.addProperty("hunger", true); north.estate(o); }
        if (state.has("hunger")) { o.add("hunger", state.get("hunger")); }
        if (off()) { foreman().leave(); return; }
        foreman().estate(o, faction());
    }
    /** The player whom the leaders have sworn to, by his name. */
    private UUID lord(WorldServer w) {
        if (!recipe.has("lord") || recipe.get("lord").getAsString().isEmpty()) { return null; }
        com.mojang.authlib.GameProfile p = w.getMinecraftServer().getPlayerProfileCache().getGameProfileForUsername(recipe.get("lord").getAsString());
        return p == null ? null : p.getId();
    }
    /** Sworn to nobody: it goes its own way, and players are what its faction makes of them. */
    boolean free() { return !recipe.has("lord") || recipe.get("lord").getAsString().isEmpty(); }
    /** The faction by its name; one that is described in the recipe is made when the world does not know it. */
    int faction() {
        if (!recipe.has("faction") || FactionController.instance == null) { return -1; }
        JsonElement e = recipe.get("faction");
        JsonObject o = e.isJsonObject() ? e.getAsJsonObject() : null;
        String n = o == null ? e.getAsString() : o.get("name").getAsString();
        for (Faction f : FactionController.instance.factions.values()) { if (f.name.equalsIgnoreCase(n)) { return f.id; } }
        if (o == null || FactionController.instance.factions.isEmpty()) { return -1; }
        Faction f = new Faction(-1, n, o.get("color").getAsInt(), o.get("points").getAsInt());
        for (JsonElement x : o.getAsJsonArray("foes")) { if (FactionController.instance.factions.containsKey(x.getAsInt())) { f.attackFactions.add(x.getAsInt()); } }
        FactionController.instance.saveFaction(f);
        LogWriter.info("RWVILLAGE " + name + ": faction " + f.name + " made, number " + f.id);
        return f.id;
    }
    boolean within(Entity e) { return e.dimension == dim && e.posX >= land[0] && e.posX <= land[2] + 1 && e.posZ >= land[1] && e.posZ <= land[3] + 1; }
    boolean foe(EntityLivingBase e) {
        int id = faction();
        if (id < 0 || !e.isEntityAlive()) { return false; }
        Faction f = FactionController.instance.getFaction(id);
        if (e instanceof EntityPlayer) { EntityPlayer p = (EntityPlayer) e; return !p.capabilities.disableDamage && !p.isSpectator() && f.isAggressiveToPlayer(p); }
        if (!(e instanceof EntityNPCInterface)) { return false; }
        EntityNPCInterface n = (EntityNPCInterface) e;
        if (n.faction == null || n.faction.id == id || n.isKilled() || leads(n.getUniqueID())) { return false; }
        return f.isAggressiveToNpc(n) || free() && n.getRwArmy() != null && !n.getRwArmy().isEmpty() && within(n);
    }

    // ---- the land stays awake

    /** The chief keeps the village awake: as long as it has one. */
    void chunks(Map<Integer, LinkedHashSet<Long>> want) {
        if (off() || founded() && (officers.isEmpty() || officers.get(0).body == null)) { return; }
        LinkedHashSet<Long> s = want.get(dim);
        if (s == null) { want.put(dim, s = new LinkedHashSet<Long>()); }
        if (refuge != null) { refuge.chunks(s); }
        int m = recipe.has("margin") ? recipe.get("margin").getAsInt() : 1;
        if (recipe.has("awake")) { JsonArray a = recipe.getAsJsonArray("awake"); for (int x = a.get(0).getAsInt() >> 4; x <= a.get(2).getAsInt() >> 4; x++) { for (int z = a.get(1).getAsInt() >> 4; z <= a.get(3).getAsInt() >> 4; z++) { s.add(ChunkPos.asLong(x, z)); } } }
        for (int x = (land[0] >> 4) - m; x <= (land[2] >> 4) + m; x++) { for (int z = (land[1] >> 4) - m; z <= (land[3] >> 4) + m; z++) { s.add(ChunkPos.asLong(x, z)); } }
        BlockPos p = foreman().mineAt();
        if (p != null) { for (int x = -2; x <= 2; x++) { for (int z = -2; z <= 2; z++) { s.add(ChunkPos.asLong((p.getX() >> 4) + x, (p.getZ() >> 4) + z)); } } }
    }

    // ---- the day

    void tick() {
        WorldServer w = world();
        if (w == null || off()) { return; }
        if (founded()) {
            if (refuge != null) { refuge.tick(w,w.getTotalWorldTime()); }
            steward.tick(w);
            return;
        }
        if (w.getTotalWorldTime() % 5 != 0) { return; }
        if (!w.isAreaLoaded(new BlockPos(land[0] - 16, 64, land[1] - 16), new BlockPos(land[2] + 16, 64, land[3] + 16))) { ready = -1; return; }
        if (ready < 0) { ready = w.getTotalWorldTime(); LogWriter.info("RWVILLAGE " + name + ": the land is awake, founding from stage " + stage); }
        if (w.getTotalWorldTime() - ready < 60) { return; }
        dirty = true;
        if (!found(w)) { stage++; step = 0; if (founded()) { estate(); LogWriter.info("RWVILLAGE " + name + " is founded: " + order("report").replace('\n', ' ')); } }
    }

    private static final int STAGES = 8;
    /** One small step of the founding; false when this stage is complete. A stop in the middle loses nothing: the steps are saved together with the world. */
    private boolean found(WorldServer w) {
        Foreman f = foreman();
        switch (stage) {
            case 0: { // the ground: a door here, a fence there
                JsonArray l = list("blocks");
                for (int i = 0; i < 40 && step < l.size(); i++, step++) { JsonArray b = l.get(step).getAsJsonArray(); block(w, b.get(0).getAsString(), b.get(1).getAsInt(), new BlockPos(b.get(2).getAsInt(), b.get(3).getAsInt(), b.get(4).getAsInt())); }
                return step < l.size();
            }
            case 1: { // the people
                JsonArray l = list("people");
                if (step >= l.size()) { return false; }
                JsonArray p = l.get(step++).getAsJsonArray();
                clone(w, p.get(0).getAsString(), recipe.get("tab").getAsInt(), new BlockPos(p.get(1).getAsInt(), p.get(2).getAsInt(), p.get(3).getAsInt()), p.get(4).getAsString());
                return true;
            }
            case 2: { // those who lead them; their faction is there now
                if (step == 0) { Souls.reread(); estate(); }
                if (step >= officers.size()) { return false; }
                Officer q = officers.get(step++);
                BlockPos p = Foreman.stand(w, q.at, 3);
                EntityNPCInterface n = sole ? there(w, q) : null;
                boolean known = n != null;
                if (n == null) { n = Souls.bring(w, p == null ? q.at : p, q.id, lord(w)); }
                if (n == null) { n = Puppet.spawn(w, p == null ? q.at : p, q.id, q.name, "", 3, lord(w)); }
                if (known) { LogWriter.info("RWVILLAGE " + name + ": " + n.getName() + " takes charge"); }
                if (faction() >= 0 && !known) { n.setFaction(faction()); }
                n.ais.setStartPos(q.at);
                q.body = n.getUniqueID();
                Puppet u = Puppet.of(n);
                if (u != null) { u.free(q.at, q.range); }
                return true;
            }
            case 3: { // the stores
                f.dim(dim);
                // An overseer sets his chests down himself.
                if (sole) { return false; }
                JsonArray l = list("chests");
                if (step < l.size()) { JsonArray c = l.get(step++).getAsJsonArray(); BlockPos p = new BlockPos(c.get(0).getAsInt(), c.get(1).getAsInt(), c.get(2).getAsInt()); w.setBlockToAir(p); if (!f.chest(w, p, EnumFacing.byName(c.get(3).getAsString()))) { LogWriter.info("RWVILLAGE no room for the chest at " + p); } return true; }
                for (JsonElement e : list("stock")) { ItemStack s = thing(e.getAsString()); while (!s.isEmpty()) { ItemStack t = s.splitStack(s.getMaxStackSize()); f.put(t); } }
                return false;
            }
            case 4: { // the beasts
                for (JsonElement e : list("pens")) { JsonObject p = e.getAsJsonObject(); int[] had = f.herd(w, p.get("beast").getAsString()); int n = p.has("start") ? p.get("start").getAsInt() - had[0] : 0; if (n > 0) { f.beast(w, p.get("beast").getAsString(), n); } }
                for (JsonElement e : list("horses")) { horse(w, pos(e), step++); }
                return false;
            }
            case 5: { // the thralls
                if (!recipe.has("thralls")) { return false; }
                JsonObject t = recipe.getAsJsonObject("thralls");
                int left = t.get("count").getAsInt() - f.count();
                if (left <= 0) { return false; }
                f.call(w, pos(t.get("at")), Math.min(2, left));
                return true;
            }
            case 6: { // the mine and the first building
                JsonArray m = list("mines");
                if (m.size() > 0 && !sole) { JsonArray p = m.get(0).getAsJsonArray(); if (!f.mineFits(w, p.get(0).getAsInt(), p.get(1).getAsInt())) { LogWriter.info("RWVILLAGE the first mine does not fit"); } else f.mine(w, p.get(0).getAsInt(), p.get(1).getAsInt()); }
                // Under an overseer they go where the work is, but for those he sends to the field.
                if (!sole) { steward.first(); }
                return false;
            }
            default: steward.project(w, true); return false;
        }
    }

    /** M50: the character himself when he is near his post already: there is only one of him. */
    private EntityNPCInterface there(WorldServer w, Officer q) {
        EntityNPCInterface best = null;
        for (Puppet p : Puppet.all()) { if (p.npc().world == w && q.id.equals(p.soul()) && p.npc().getDistanceSq(q.at) < 96 * 96 && (best == null || p.npc().getDistanceSq(q.at) < best.getDistanceSq(q.at))) { best = p.npc(); } }
        return best;
    }
    private static void block(World w, String n, int meta, BlockPos p) {
        Block b = Block.getBlockFromName(n);
        if (b == null) { LogWriter.info("RWVILLAGE no such block " + n); return; }
        w.setBlockState(p, b.getStateFromMeta(meta), 2);
    }
    static ItemStack thing(String s) {
        String[] a = s.trim().split("\\s+");
        Item i = Item.getByNameOrId(a[0]);
        return i == null ? ItemStack.EMPTY : new ItemStack(i, a.length > 1 ? Integer.parseInt(a[1]) : 1, a.length > 2 ? Integer.parseInt(a[2]) : 0);
    }
    private static void clone(World w, String clone, int tab, BlockPos p, String called) {
        NBTTagCompound c = ServerCloneController.Instance.getCloneData(null, clone, tab);
        Entity e = c == null ? null : EntityList.createEntityFromNBT(c, w);
        if (!(e instanceof EntityNPCInterface)) { LogWriter.info("RWVILLAGE no clone " + clone + " in tab " + tab); return; }
        EntityNPCInterface n = (EntityNPCInterface) e;
        n.setPosition(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
        n.ais.setStartPos(p);
        n.display.setName(called);
        w.spawnEntity(n);
    }
    private static void horse(World w, BlockPos p, int i) {
        net.minecraft.entity.passive.EntityHorse h = new net.minecraft.entity.passive.EntityHorse(w);
        h.setLocationAndAngles(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0, 0);
        h.onInitialSpawn(w.getDifficultyForLocation(p), null);
        h.setGrowingAge(0);
        h.setHorseTamed(true);
        h.enablePersistence();
        w.spawnEntity(h);
    }

    // ---- plain orders

    String order(String text) {
        String[] a = text.trim().toLowerCase(Locale.ROOT).split("[\\s,=]+");
        Foreman f = foreman();
        WorldServer w = world();
        if (w == null) { return "the village sleeps"; }
        if (a[0].equals("on") || a[0].equals("off")) { if (a[0].equals("on")) { state.remove("off"); } else { state.addProperty("off", true); } dirty = true; estate(); return name + " is " + a[0]; }
        if (off()) { return name + " is switched off; \"on\" wakes it"; }
        if (a[0].equals("hunger") && a.length > 1) { state.addProperty("hunger", a[1].equals("on")); dirty = true; estate(); return a[1].equals("on") ? "they eat from the stores and go hungry when these are empty" : "they need no food from the stores"; }
        try {
            switch (a[0]) {
                case "": case "report": return steward.report(w);
                case "detail": return f.detail(w);
                case "picture": { File p = new File(w.getMinecraftServer().getDataDirectory(), "village-" + id + "-" + a[1] + (a.length > 2 ? "-world" : "") + ".png"); try { f.picture(w, Integer.parseInt(a[1]), a.length > 2, p); } catch (IOException bad) { return bad.toString(); } return p.getAbsolutePath(); }
                case "council": return steward.council(w, true);
                case "thralls": {
                    if (a.length > 1 && a[1].equals("auto")) { state.remove("fixed"); dirty = true; return "the steward shares out the thralls again as he sees fit"; }
                    JsonObject o = state.has("fixed") ? state.getAsJsonObject("fixed") : new JsonObject();
                    int n = 0;
                    for (int i = 1; i + 1 < a.length; i += 2) { String k = a[i].replaceAll("^(herd|farm|mine|wood|build).*", "$1"); if (!Steward.WORK.contains(k.toUpperCase(Locale.ROOT))) { return "no such work: " + a[i] + "; herd, farm, mine, wood, build"; } o.addProperty(k, Math.max(0, Math.min(32, Integer.parseInt(a[i + 1])))); n++; }
                    if (n == 0) { return "how many? thralls herd 3 farm 2 mine 3 wood 2"; }
                    state.add("fixed", o); dirty = true;
                    return "fixed: " + o + "; the leaders tell the thralls one after another";
                }
                case "mine": { int x = Integer.parseInt(a[1]), z = Integer.parseInt(a[2]); if (!w.isBlockLoaded(new BlockPos(x, 64, z))) { return "that is too far off"; } if (!f.mineFits(w, x, z)) { return "no mine can be opened there: the ground is not level or free over some 20 by 15 blocks"; } return f.mine(w, x, z); }
                case "grove": if (a[1].equals("near")) { f.fell(w, null); return "they fell what grows near the chests"; } f.fell(w, new BlockPos(Integer.parseInt(a[1]), 64, Integer.parseInt(a[2]))); return "the woodcutters go there";
                case "herd": {
                    String k = a[1].contains(":") ? a[1] : "minecraft:" + a[1].replaceAll("s$", "").replaceAll("^hen$", "chicken");
                    if (f.herd(w, k)[2] == 0 && !(state.has("keep") && state.getAsJsonObject("keep").has(k))) { return "there is no pen for " + a[1]; }
                    if (!state.has("keep")) { state.add("keep", new JsonObject()); }
                    state.getAsJsonObject("keep").addProperty(k, Math.max(2, Math.min(24, Integer.parseInt(a[2])))); dirty = true; estate();
                    return "from now on " + a[2] + " grown " + a[1] + " are kept";
                }
                case "crop": {
                    int i = Integer.parseInt(a[1]);
                    if (i < 1 || i > list("fields").size()) { return "there are " + list("fields").size() + " fields"; }
                    if (!a[2].matches("wheat|carrot|potato|beetroot")) { return "wheat, carrot, potato or beetroot"; }
                    if (!state.has("crops")) { state.add("crops", new JsonObject()); }
                    state.getAsJsonObject("crops").addProperty("" + i, a[2]); dirty = true; estate();
                    return "field " + i + " bears " + a[2] + " after the next harvest";
                }
                default: return "report | on | off | hunger <on|off> | council | thralls <herd|farm|mine|wood|build> <n> ... | thralls auto | mine <x> <z> | grove <x> <z> | grove near | herd <beast> <n> | crop <field> <wheat|carrot|potato|beetroot>";
            }
        } catch (RuntimeException bad) { return "that is not understood: " + text; }
    }
}
