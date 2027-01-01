package noppes.npcs.rework.village;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.AbstractMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import noppes.npcs.LogWriter;
import noppes.npcs.controllers.data.Line;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.slave.Foreman;
import noppes.npcs.rework.slave.Plan;
import noppes.npcs.rework.smart.Puppet;

/**
 * How the leaders run their village. The sums are done here: what is in the stores, how the herds and the fields stand, who is needed where. But nothing
 * changes by itself: one of the leaders walks to the thrall and tells him, sees to the mine, sets down the chest, and in the morning they hold council.
 */
final class Steward {
    static final List<String> WORK = Arrays.asList("HERD", "FARM", "MINE", "WOOD", "BUILD");
    private final Village v;
    private final Map<String, List<String>> book = new HashMap<String, List<String>>();
    private long t, nextOrder = 200, nextAlarm, nextCook;
    private boolean errand;
    private long errandAt;
    private final Map<String, Long> rounds = new HashMap<String, Long>();

    Steward(Village v) {
        this.v = v;
        String n = v.recipe.has("book") ? v.recipe.get("book").getAsString().replaceAll("[^a-z0-9_]", "") : "vikings";
        try (InputStream in = Steward.class.getResourceAsStream("/assets/rwvillage/" + n + ".json")) {
            for (Map.Entry<String, JsonElement> e : new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().entrySet()) { List<String> l = new ArrayList<String>(); for (JsonElement q : e.getValue().getAsJsonArray()) { l.add(q.getAsString()); } book.put(e.getKey(), l); }
        } catch (Exception bad) { LogWriter.error("RWVILLAGE book " + n, bad); }
    }

    void tick(WorldServer w) {
        t = w.getTotalWorldTime();
        if (meeting != null) { meet(w); }
        if (t % 20 != 0) { return; }
        long hour = Math.floorMod(w.getWorldTime(), 24000L), day = w.getWorldTime() / 24000L;
        boolean light = hour < 11600;
        if (errand && t - errandAt > 2600) { errand = false; }
        if (t >= nextAlarm) { alarm(w); }
        if (v.sole) { sole(w, light); }
        if (v.north != null) { v.north.tick(w,t,light); }
        if (t >= nextCook) { nextCook = t + 400; if (!v.recipe.has("bakes")) { cook(); } }
        if (meeting == null && hour > 900 && hour < 2600 && last("council") != day) { mark("council", day); council(w, false); }
        if (meeting != null) { return; }
        if (hour > 11900 && hour < 12600 && last("evening") != day) { mark("evening", day); Puppet p = v.puppet(v.officer("chief")); if (free(p)) { say(p.npc(), line("evening", w)); } }
        if (!light) { return; }
        if (v.sole) { return; }
        if (!errand && t >= nextOrder) { nextOrder = t + 300; if (!affairs(w)) { nextOrder = t + 700; } }
        for (Village.Officer q : v.officers) { if (t >= rounds.getOrDefault(q.id, 0L)) { rounds.put(q.id, t + (q.office.equals("chief") ? 3600 : 1600) + w.rand.nextInt(2200)); round(w, q); } }
    }
    private long last(String k) { return v.state.has(k) ? v.state.get(k).getAsLong() : -1; }
    private void mark(String k, long n) { v.state.addProperty(k, n); v.dirty = true; }
    /** Whether one of them may be sent: at home, off duty, not in a fight or a talk, and not taken along by the lord. */
    private static boolean free(Puppet p) { return p != null && p.ready() && p.npc().isEntityAlive() && p.idle() && p.how().equals("free") && !p.asleep() && p.working().isEmpty(); }

    // ---- M50: one man over them all

    private int wet;
    private long nextRound = 400, seenLord = -99999;
    /** His day: he sees to one matter after another, and in between he goes about among them. */
    private void sole(WorldServer w, boolean light) {
        Foreman f = v.foreman();
        Puppet p = v.puppet(v.officer(""));
        f.boss(p == null ? null : p.npc());
        // Out of a harbour with walls all round no way leads: after a while he climbs ashore at the nearest place.
        wet = p != null && p.npc().isInWater() ? wet + 1 : 0;
        if (wet > (w.isAnyPlayerWithinRangeAt(p == null ? 0 : p.npc().posX, 64, p == null ? 0 : p.npc().posZ, 32) ? 40 : 15)) {
            wet = 0;
            BlockPos b = Foreman.dry(w, new BlockPos(p.npc().posX, Foreman.ground(w, (int) Math.floor(p.npc().posX), (int) Math.floor(p.npc().posZ)), p.npc().posZ), 24);
            if (b != null) { p.npc().getNavigator().clearPath(); p.npc().setPositionAndUpdate(b.getX() + 0.5, b.getY(), b.getZ() + 0.5); LogWriter.info("RWVILLAGE " + p.npc().getName() + " climbs ashore at " + b); }
        }
        // A hull aground lies in no map of his: where one bars the way he would push against it all day.
        if (p == null || !errand || errandTo == null || p.npc().getDistanceSq(stoodAt) > 2.5) { stood = 0; if (p != null) { stoodAt = new BlockPos(p.npc()); } }
        else if (++stood > 25 && p.npc().getDistanceSq(errandTo) > 36) {
            stood = 0;
            boolean seen = w.isAnyPlayerWithinRangeAt(p.npc().posX, p.npc().posY, p.npc().posZ, 48) || w.isAnyPlayerWithinRangeAt(errandTo.getX(), errandTo.getY(), errandTo.getZ(), 48);
            BlockPos b = free(w, seen ? new BlockPos(p.npc()) : errandTo);
            if (b != null) { p.npc().getNavigator().clearPath(); p.npc().setPositionAndUpdate(b.getX() + 0.5, b.getY(), b.getZ() + 0.5); LogWriter.info("RWVILLAGE " + p.npc().getName() + " could not get on at " + stoodAt + ", goes round to " + b); }
        }
        while (!later.isEmpty() && (Long) later.peek()[0] <= t) { Object[] o = later.poll(); if (p != null) { f.told((Entity) o[1], p.npc(), (String) o[2], (Boolean) o[3]); } }
        if (!light || !free(p) || errand) { return; }
        if (t >= nextOrder) { nextOrder = t + 100; if (matters(w, f, p)) { return; } nextOrder = t + 300; }
        if (t >= nextRound) { nextRound = t + 360 + w.rand.nextInt(500); goAbout(w, f, p); }
    }
    private BlockPos errandTo, stoodAt = BlockPos.ORIGIN;
    private int stood;
    /** The nearest dry place with no ship at it. */
    private static BlockPos free(WorldServer w, BlockPos a) {
        for (int k = 0; k <= 24; k += 4) { for (int i = 0; i < (k == 0 ? 1 : 8); i++) {
            int x = a.getX() + (int) Math.round(Math.cos(i * Math.PI / 4) * k), z = a.getZ() + (int) Math.round(Math.sin(i * Math.PI / 4) * k);
            BlockPos s = new BlockPos(x, a.getY(), z);
            BlockPos b = w.isBlockLoaded(s) ? Foreman.dry(w, s, 2) : null;
            if (b != null && Foreman.stands(w, b) && noppes.npcs.rework.smart.Ships.clear(w, b, 2)) { return b; }
        } }
        return null;
    }
    private boolean matters(final WorldServer w, final Foreman f, final Puppet p) {
        // The stores first: he sets the chests down himself.
        JsonArray c = v.list("chests");
        if (f.chests() < c.size() || f.room() < 8 && f.chests() < c.size() + 6) {
            for (int i = 0; i < c.size() + 6; i++) {
                JsonArray a = c.get(Math.min(i, c.size() - 1)).getAsJsonArray();
                final BlockPos at = new BlockPos(a.get(0).getAsInt() + Math.max(0, i - c.size() + 1) * 2, a.get(1).getAsInt(), a.get(2).getAsInt());
                final EnumFacing face = EnumFacing.byName(a.get(3).getAsString());
                if (w.getTileEntity(at) != null || !w.getBlockState(at).getBlock().isReplaceable(w, at)) { continue; }
                send(p, at, "set down a chest", Foreman.chestItem(), ok -> {
                    if (!f.chest(w, at, face == null ? EnumFacing.NORTH : face)) { return; }
                    p.npc().swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
                    if (f.chests() == 1 || w.rand.nextInt(3) == 0) { say(p.npc(), line("chest", w)); }
                    if (!v.state.has("stocked")) { mark("stocked", 1); for (JsonElement e : v.list("stock")) { ItemStack s = Village.thing(e.getAsString()); while (!s.isEmpty()) { f.put(s.splitStack(s.getMaxStackSize())); } } }
                });
                return true;
            }
        }
        if (f.chests() == 0) { return false; }
        if (f.mine() == 0 && affairs(w)) { return true; }
        if (v.list("works").size() > (int) last("work") + 1) { JsonObject n = v.list("works").get((int) last("work") + 1).getAsJsonObject(); if ((!f.builds() || n.has("also")) && project(w, false)) { return true; } }
        if (f.woodless(w) && last("grove") + 1 < v.list("groves").size()) {
            int i = (int) last("grove") + 1;
            mark("grove", i);
            JsonArray g = v.list("groves").get(i).getAsJsonArray();
            f.fell(w, new BlockPos(g.get(0).getAsInt(), 64, g.get(1).getAsInt()));
            say(p.npc(), line("grove", w));
            return true;
        }
        if (last("seeds") != w.getWorldTime() / 24000L) {
            String crop = f.seedless(w);
            if (crop != null) { mark("seeds", w.getWorldTime() / 24000L); f.seeds(crop, 40); say(p.npc(), line("seeds", w).replace("{crop}", crop)); return true; }
        }
        // What has been finished he looks over himself.
        final Object[] n = f.news();
        if (n != null) {
            BlockPos at = (BlockPos) n[1], to = Foreman.stand(w, at, 9);
            final String x = line("finished", w).replace("{lot}", ((String) n[2]).startsWith("the ") ? ((String) n[2]).substring(4).replace("General's ", "") : kind((String) n[0]));
            send(p, to == null ? at : to, "look over what is finished", null, ok -> { if (ok) { say(p.npc(), x); for (Entity e : near(f, p.npc(), 14)) { f.told(e, p.npc(), "praised", false); break; } } });
            return true;
        }
        // Those who still stand where the king has left them: he calls them together, once.
        if (!v.state.has("mustered")) {
            Entity first = null;
            for (Map.Entry<Entity, String> e : f.hands().entrySet()) { if (e.getValue().equals("STAY") || e.getValue().equals("REST")) { if (first == null || e.getKey().getDistanceSq(p.npc()) < first.getDistanceSq(p.npc())) { first = e.getKey(); } } }
            if (first == null) { if (f.hands().size() > 0) { mark("mustered", 1); } return false; }
            final Entity him = first;
            send(p, new BlockPos(him), "call the slaves together", null, ok -> {
                mark("mustered", 1);
                face(p, him);
                say(p.npc(), line("muster", w));
                int i = 0;
                for (Map.Entry<Entity, String> e : f.hands().entrySet()) { if (e.getValue().equals("STAY") || e.getValue().equals("REST")) { f.order(e.getKey(), "AUTO"); later.add(new Object[] {t + 30 + i++ * 7, e.getKey(), "ack_good", true}); } }
            });
            return true;
        }
        // So many hands for field and hearth; the others go where the work is, one man at a time gets another order.
        Map<Entity, String> l = f.hands();
        int farm = 0, want = 0;
        for (String o : l.values()) { if (o.equals("FARM")) { farm++; } }
        if (v.list("fields").size() > 0) { int[] k = f.fields(w); want = Math.min(Math.max(1, (l.size() + 3) / 6), 1 + k[0] / 25 + (f.seedless(w) == null ? k[2] / 30 : 0)); }
        if (v.state.has("fixed") && v.state.getAsJsonObject("fixed").has("farm")) { want = v.state.getAsJsonObject("fixed").get("farm").getAsInt(); }
        want = Math.min(want, l.size());
        if (farm == want) {
            // Whoever stands about because his trade has nothing for him goes where the work is.
            for (Map.Entry<Entity, String> e : l.entrySet()) {
                if (!f.spare(e.getKey()) || f.asleep(e.getKey())) { continue; }
                final Entity him = e.getKey();
                send(p, new BlockPos(him), "find " + him.getName() + " something to do", null, ok -> {
                    f.order(him, "AUTO");
                    face(p, him);
                    say(p.npc(), line("order_spare", w).replace("{thrall}", him.getName()));
                    later.add(new Object[] {t + 45, him, "ack_good", false});
                });
                return true;
            }
            return false;
        }
        final String to = farm < want ? "FARM" : "AUTO";
        Entity best = null;
        int rank = 9;
        for (Map.Entry<Entity, String> e : l.entrySet()) {
            // For the field first those without a trade, then woodcutters and builders.
            int r = farm > want ? e.getValue().equals("FARM") ? 0 : -1 : e.getValue().equals("AUTO") ? 0 : e.getValue().equals("WOOD") ? 1 : e.getValue().equals("BUILD") ? 2 : -1;
            if (r < 0 || r > rank || f.asleep(e.getKey()) || Math.abs(e.getKey().posY - p.npc().posY) > 12) { continue; }
            if (best == null || r < rank || e.getKey().getDistanceSq(p.npc()) < best.getDistanceSq(p.npc())) { best = e.getKey(); rank = r; }
        }
        if (best == null) { return false; }
        final Entity him = best;
        send(p, new BlockPos(him), "tell " + him.getName() + " his work", null, ok -> {
            f.order(him, to);
            face(p, him);
            say(p.npc(), line(to.equals("FARM") ? "order_farm" : "order_build", w).replace("{thrall}", him.getName()));
            later.add(new Object[] {t + 45, him, "ack_good", false});
        });
        return true;
    }
    private static String kind(String k) { return k.equals("street") ? "street" : k.equals("well") ? "well" : k.equals("church") ? "church" : k.equals("tower") ? "tower" : k.equals("quay") ? "quay" : k.equals("pier") ? "pier" : k.equals("wall") ? "wall" : k.equals("house") ? "house" : "work"; }
    private static void face(Puppet p, Entity e) { p.npc().getLookHelper().setLookPositionWithEntity(e, 30, 30); p.npc().swingArm(net.minecraft.util.EnumHand.MAIN_HAND); }
    private static List<Entity> near(Foreman f, Entity to, double r) { List<Entity> l = new ArrayList<Entity>(); for (Entity e : f.hands().keySet()) { if (e.getDistanceSq(to) < r * r && !f.asleep(e)) { l.add(e); } } l.sort((x, y) -> Double.compare(x.getDistanceSq(to), y.getDistanceSq(to))); return l; }

    /** Among his people: first to whoever idles, then to whoever starves, else to anybody at his work or to a place he likes to see. */
    private void goAbout(final WorldServer w, final Foreman f, final Puppet p) {
        Entity idle = null, thin = null, any = null;
        int seen = 0;
        for (Entity e : f.hands().keySet()) {
            if (f.asleep(e) || Math.abs(e.posY - p.npc().posY) > 14 || e.getDistanceSq(p.npc()) > 90 * 90) { continue; }
            if (f.idles(e) == 2 && (idle == null || e.getDistanceSq(p.npc()) < idle.getDistanceSq(p.npc()))) { idle = e; }
            if (f.belly(e) < 18 && (thin == null || f.belly(e) < f.belly(thin))) { thin = e; }
            if (w.rand.nextInt(++seen) == 0) { any = e; }
        }
        if (thin != null && f.hungers() && food() > 0) {
            final Entity him = thin;
            send(p, new BlockPos(him), "give " + him.getName() + " to eat", new ItemStack(Items.BREAD), ok -> { if (him.getDistanceSq(p.npc()) > 100) { return; } face(p, him); if (f.feed(him, p.npc())) { say(p.npc(), line("feed", w).replace("{thrall}", him.getName())); } });
            return;
        }
        if (idle != null) {
            final Entity him = idle;
            // From afar his voice is enough to make the man look up; he comes all the same.
            send(p, new BlockPos(him), "call " + him.getName() + " to order", null, ok -> {
                if (him.getDistanceSq(p.npc()) > 144) { return; }
                face(p, him);
                say(p.npc(), line("scold", w).replace("{thrall}", him.getName()));
                later.add(new Object[] {t + 12, him, "whipped", true});
            });
            return;
        }
        JsonArray places = v.recipe.has("rounds") && v.recipe.getAsJsonObject("rounds").has("overseer") ? v.recipe.getAsJsonObject("rounds").getAsJsonArray("overseer") : new JsonArray();
        if (any != null && (places.size() == 0 || w.rand.nextInt(3) > 0)) {
            final Entity him = any;
            final String job = f.job(him).toLowerCase(Locale.ROOT);
            send(p, new BlockPos(him), "look after " + him.getName(), null, ok -> {
                if (him.getDistanceSq(p.npc()) > 144) { return; }
                boolean good = w.rand.nextInt(3) == 0;
                String x = line(good ? "praise" : "watch_" + job, w);
                if (x.isEmpty()) { x = line("watch_build", w); }
                face(p, him);
                say(p.npc(), x.replace("{thrall}", him.getName()).replace("{doing}", f.doing(him)));
                later.add(new Object[] {t + 40, him, good ? "praised" : "ack_good", false});
            });
            return;
        }
        if (places.size() == 0) { return; }
        JsonArray s = places.get(w.rand.nextInt(places.size())).getAsJsonArray();
        final String topic = s.get(3).getAsString();
        send(p, new BlockPos(s.get(0).getAsInt(), s.get(1).getAsInt(), s.get(2).getAsInt()), "rounds: " + topic, null, ok -> { if (ok) { String x = line(topic, w); if (!x.isEmpty()) { say(p.npc(), x); } } });
    }

    // ---- who works where

    /** Shares of the work for so many hands: beasts and field first, for they feed all; then what the building sites lack; then the stores. */
    Map<String, Integer> shares(WorldServer w, int n) {
        Foreman f = v.foreman();
        int[] have = f.goods(), lack = f.lacks(), field = f.fields(w);
        int food = food();
        double[] want = new double[5];
        boolean herds = v.list("pens").size() > 0, fields = v.list("fields").size() > 0, builds = f.builds();
        want[0] = herds ? 2 + (food < n * 4 ? 0.8 : 0) : 0;
        want[1] = fields ? 1.6 + (field[0] > 30 || field[2] > 30 ? 1 : 0) + (food < n * 4 ? 0.8 : 0) : 0;
        want[2] = f.mine() == 0 ? 0 : 1.2 + (lack[1] + lack[2] > 0 ? 1.6 : have[1] < 600 || have[2] < 150 ? 1.2 : 0);
        want[3] = f.woodless(w) ? 0 : 1 + (lack[0] > 0 ? 1.8 : have[0] < 250 ? 1 : 0);
        want[4] = builds ? 3 : 0;
        JsonObject fixed = v.state.has("fixed") ? v.state.getAsJsonObject("fixed") : new JsonObject();
        Map<String, Integer> r = new LinkedHashMap<String, Integer>();
        int left = n;
        double sum = 0;
        for (int i = 0; i < 5; i++) { String k = WORK.get(i).toLowerCase(Locale.ROOT); if (fixed.has(k)) { int m = Math.min(left, fixed.get(k).getAsInt()); r.put(WORK.get(i), m); left -= m; } else { sum += want[i]; } }
        // The largest remainders get what is over.
        double[] rest = new double[5];
        int over = left;
        for (int i = 0; i < 5; i++) { if (r.containsKey(WORK.get(i))) { rest[i] = -1; continue; } double x = sum <= 0 ? 0 : left * want[i] / sum; int m = (int) x; r.put(WORK.get(i), m); rest[i] = want[i] > 0 ? x - m : -1; over -= m; }
        while (over > 0) { int b = -1; for (int i = 0; i < 5; i++) { if (rest[i] >= 0 && (b < 0 || rest[i] > rest[b])) { b = i; } } if (b < 0) { break; } r.put(WORK.get(b), r.get(WORK.get(b)) + 1); rest[b] = 0; if (--over > 0 && rest[0] <= 0 && rest[1] <= 0 && rest[2] <= 0 && rest[3] <= 0 && rest[4] <= 0) { break; } }
        if (v.north != null) { v.north.adjust(r,f,w); }
        return r;
    }
    /** At the founding everybody has his work at once. */
    void first() { WorldServer w = v.world(); if (v.list("groves").size() > 0) { JsonArray g = v.list("groves").get(0).getAsJsonArray(); v.foreman().fell(w, new BlockPos(g.get(0).getAsInt(), 64, g.get(1).getAsInt())); mark("grove", 0); } Foreman f = v.foreman(); Map<Entity, String> l = f.hands(); Map<String, Integer> q = shares(w, l.size()); for (Entity e : l.keySet()) { for (String k : WORK) { if (q.get(k) > 0) { q.put(k, q.get(k) - 1); f.order(e, k); break; } } } }

    private static String overseer(String work) { return work.equals("HERD") || work.equals("FARM") ? "larder" : work.equals("WOOD") ? "scout" : "works"; }

    /** One matter that wants seeing to; false when all is well. */
    private boolean affairs(final WorldServer w) {
        final Foreman f = v.foreman();
        final Puppet works = v.puppet(v.officer("works")), scout = v.puppet(v.officer("scout"));
        if (f.chests() > 0 && f.chests() < 8 && f.room() < 8 && free(works)) {
            final BlockPos home = f.home();
            for (int i = 1; i < 9; i++) {
                final BlockPos at = Foreman.stand(w, home.add(i % 3 * 2 - 2, 0, i / 3 * 2 - 2), 2);
                if (at == null || at.equals(home) || !w.isAirBlock(at) || w.getTileEntity(at) != null) { continue; }
                send(works, at, "set down a chest", Foreman.chestItem(), ok -> { if (f.chest(w, at, EnumFacing.getDirectionFromEntityLiving(at, works.npc()))) { say(works.npc(), line("chest", w)); } });
                return true;
            }
        }
        if (f.mine() == 0 && free(works)) {
            JsonArray m = v.list("mines");
            BlockPos at = null;
            // First the places of the list, then ever wider rings round the last of them, one place at a time.
            int i = (int) Math.max(-1, last("mine")) + 1;
            if (i < m.size()) { JsonArray p = m.get(i).getAsJsonArray(); at = new BlockPos(p.get(0).getAsInt(), 0, p.get(1).getAsInt()); }
            else if (m.size() > 0) { JsonArray p = m.get(m.size() - 1).getAsJsonArray(); int k = (i - m.size()) % 60; double r = 30 + k * 1.5, o = k * 2.4; at = new BlockPos(p.get(0).getAsInt() + Math.cos(o) * r, 0, p.get(1).getAsInt() + Math.sin(o) * r); }
            if (at != null && !f.mineFits(w, at.getX(), at.getZ())) { mark("mine", i); at = null; }
            if (at != null && w.isBlockLoaded(new BlockPos(at.getX(), 64, at.getZ()))) {
                mark("mine", i);
                final BlockPos p = new BlockPos(at.getX(), Foreman.ground(w, at.getX(), at.getZ()), at.getZ());
                send(works, p, "choose a place for the mine", new ItemStack(Items.IRON_PICKAXE), ok -> { f.mine(w, p.getX(), p.getZ()); say(works.npc(), line("mine_new", w)); });
                return true;
            }
        }
        if (v.sole) { return false; }
        if (f.woodless(w) && last("grove") + 1 < v.list("groves").size() && free(scout)) {
            int i = (int) last("grove") + 1;
            mark("grove", i);
            JsonArray p = v.list("groves").get(i).getAsJsonArray();
            f.fell(w, new BlockPos(p.get(0).getAsInt(), 64, p.get(1).getAsInt()));
            say(scout.npc(), line("grove", w));
            return true;
        }
        if (!f.builds() && project(w, false)) { return true; }
        // A pen that has died out: the trader brings a pair.
        for (JsonElement e : v.list("pens")) {
            String k = e.getAsJsonObject().get("beast").getAsString();
            int[] h = f.herd(w, k);
            Puppet p = v.puppet(v.officer("larder"));
            long day = w.getWorldTime() / 24000L;
            if (h[0] + h[1] < 2 && free(p) && last("trade_" + k) != day) { mark("trade_" + k, day); f.beast(w, k, 2); say(p.npc(), line("trade", w).replace("{beast}", beast(k))); return true; }
        }
        // Seed that ran out she buys, once a day.
        Puppet larder = v.puppet(v.officer("larder"));
        if (last("seeds") != w.getWorldTime() / 24000L && free(larder)) {
            String crop = f.seedless(w);
            if (crop != null) { mark("seeds", w.getWorldTime() / 24000L); f.seeds(crop, 40); say(larder.npc(), line("seeds", w).replace("{crop}", crop)); return true; }
        }
        // And one thrall at a time gets other work.
        Map<Entity, String> l = f.hands();
        Map<String, Integer> want = shares(w, l.size()), is = new HashMap<String, Integer>();
        for (String k : l.values()) { is.merge(k, 1, Integer::sum); }
        for (final String k : WORK) {
            if (is.getOrDefault(k, 0) >= want.get(k)) { continue; }
            Entity best = null;
            for (Map.Entry<Entity, String> e : l.entrySet()) {
                boolean idle = !WORK.contains(e.getValue());
                if (e.getValue().equals("FOLLOW") || e.getValue().equals("STAY") || f.asleep(e.getKey())) { continue; }
                if (idle || is.getOrDefault(e.getValue(), 0) > want.get(e.getValue())) { best = e.getKey(); if (idle) { break; } }
            }
            if (best == null) { continue; }
            final Entity him = best;
            Puppet p = v.puppet(v.north == null ? v.officer(overseer(k)) : v.north.overseer(k));
            if (!free(p)) { p = v.puppet(v.officer("chief")); }
            if (!free(p)) { f.order(him, k); return true; }
            final Puppet who = p;
            send(p, new BlockPos(him), "tell " + him.getName() + " his work", null, ok -> {
                f.order(him, k);
                who.npc().getLookHelper().setLookPositionWithEntity(him, 30, 30);
                say(who.npc(), line("order_" + k.toLowerCase(Locale.ROOT), w).replace("{thrall}", him.getName()));
                later.add(new Object[] {t + 50, him});
            });
            return true;
        }
        return false;
    }
    private final ArrayDeque<Object[]> later = new ArrayDeque<Object[]>();

    private interface Then { void on(boolean ok); }
    private void send(Puppet p, BlockPos to, String text, ItemStack hold, final Then done) {
        // He does not go into the water after anybody: from the bank he is heard as well. Boats and piers he looks at from there too.
        final BlockPos at = Foreman.dry(p.npc().world, to, 12);
        if (at == null) { done.on(p.npc().getDistanceSq(to) < 900); return; }
        errand = true; errandAt = t; errandTo = at; stood = 0; p.errand(at, text, hold, ok -> { errand = false; done.on(ok); });
    }

    /** The next building of the list, or false when all stand. */
    boolean project(WorldServer w, boolean quiet) {
        JsonArray l = v.list("works");
        int i = (int) last("work") + 1;
        if (i >= l.size()) { return false; }
        Puppet p = v.puppet(v.officer("works"));
        if (!quiet && !free(p)) { return false; }
        mark("work", i);
        JsonObject o = l.get(i).getAsJsonObject();
        if (o.has("file")) {
            try {
                Plan q = v.foreman().file(w, o.get("file").getAsString(), Village.pos(o.get("at")));
                if (q == null) { return false; }
                v.foreman().build(q);
                LogWriter.info("RWVILLAGE " + v.name + " builds: " + v.foreman().about(q));
                if (!quiet) { say(p.npc(), line("project", w).replace("{work}", o.get("name").getAsString())); }
                return true;
            } catch (java.io.IOException bad) { LogWriter.info("RWVILLAGE " + v.name + ": " + bad.getMessage()); return false; }
        }
        List<IBlockState> pal = new ArrayList<IBlockState>();
        for (JsonElement e : o.getAsJsonArray("palette")) { String[] a = e.getAsString().split(" "); Block b = Block.getBlockFromName(a[0]); if (b == null) { LogWriter.info("RWVILLAGE no such block " + a[0]); return false; } pal.add(b.getStateFromMeta(Integer.parseInt(a[1]))); }
        Foreman.Part part = new Foreman.Part(o.get("name").getAsString(), "house");
        for (JsonElement e : o.getAsJsonArray("cells")) { JsonArray a = e.getAsJsonArray(); part.cells.add(new AbstractMap.SimpleEntry<BlockPos, IBlockState>(new BlockPos(a.get(1).getAsInt(), a.get(2).getAsInt(), a.get(3).getAsInt()), pal.get(a.get(0).getAsInt()))); }
        Plan q = v.foreman().plan(w, part.name, java.util.Collections.singletonList(part), 0);
        if (q == null) { return false; }
        v.foreman().build(q);
        LogWriter.info("RWVILLAGE " + v.name + " builds: " + v.foreman().about(q));
        if (!quiet) { say(p.npc(), line("project", w).replace("{work}", part.name)); }
        return true;
    }

    // ---- the larder

    int food() { return v.foreman().holds(s -> s.getItem() instanceof ItemFood && s.getItem() != Items.ROTTEN_FLESH && s.getItem() != Items.SPIDER_EYE); }
    /** The women at the hearth: raw meat over the coals, three sheaves to a loaf. */
    private void cook() {
        Foreman f = v.foreman();
        if (f.room() < 1) { return; }
        ItemStack raw = f.take(s -> s.getItem() instanceof ItemFood && FurnaceRecipes.instance().getSmeltingResult(s).getItem() instanceof ItemFood && !(s.getItem() == Items.POTATO), 8);
        if (!raw.isEmpty()) {
            ItemStack coal = f.take(s -> s.getItem() == Items.COAL, 1);
            if (coal.isEmpty()) { coal = f.take(s -> Block.getBlockFromItem(s.getItem()) instanceof net.minecraft.block.BlockLog, 1); }
            if (coal.isEmpty()) { f.put(raw); return; }
            ItemStack done = FurnaceRecipes.instance().getSmeltingResult(raw).copy();
            done.setCount(raw.getCount() * done.getCount());
            f.put(done);
        }
        // Half a chest of wheat stays for the beasts.
        if (f.holds(s -> s.getItem() == Items.WHEAT) > 96) { ItemStack x = f.take(s -> s.getItem() == Items.WHEAT, 24); if (x.getCount() >= 3) { f.put(new ItemStack(Items.BREAD, x.getCount() / 3)); } if (x.getCount() % 3 > 0) { f.put(new ItemStack(Items.WHEAT, x.getCount() % 3)); } }
    }

    // ---- their rounds

    private void round(final WorldServer w, final Village.Officer q) {
        final Puppet p = v.puppet(q);
        if (!free(p) || !v.recipe.has("rounds")) { return; }
        // With a guest before him he does not walk away.
        if (!v.free() && w.isAnyPlayerWithinRangeAt(p.npc().posX, p.npc().posY, p.npc().posZ, 9)) { return; }
        JsonObject all = v.recipe.getAsJsonObject("rounds");
        if (!all.has(q.office)) { return; }
        JsonArray l = all.getAsJsonArray(q.office);
        // Every other time to somebody at his work, not to a place.
        final Foreman f = v.foreman();
        if (w.rand.nextInt(q.office.equals("chief") ? 4 : 2) == 0 && !q.office.equals("guard")) {
            List<Entity> own = new ArrayList<Entity>();
            for (Map.Entry<Entity, String> e : f.hands().entrySet()) { if ((q.office.equals("chief") || overseer(e.getValue()).equals(q.office)) && !f.asleep(e.getKey()) && Math.abs(e.getKey().posY - q.at.getY()) < 14) { own.add(e.getKey()); } }
            if (!own.isEmpty()) {
                final Entity him = own.get(w.rand.nextInt(own.size()));
                p.errand(new BlockPos(him), "look after " + him.getName(), null, ok -> { if (ok && him.getDistanceSq(p.npc()) < 100) { say(p.npc(), line("watch_" + q.office, w).replace("{thrall}", him.getName()).replace("{doing}", f.doing(him))); later.add(new Object[] {t + 55, him}); } });
                return;
            }
        }
        JsonArray s = l.get(w.rand.nextInt(l.size())).getAsJsonArray();
        final String topic = s.get(3).getAsString();
        p.errand(new BlockPos(s.get(0).getAsInt(), s.get(1).getAsInt(), s.get(2).getAsInt()), "rounds: " + topic, null, ok -> { if (ok) { String x = line(topic, w); if (!x.isEmpty()) { say(p.npc(), x); } } });
    }

    private void alarm(WorldServer w) {
        nextAlarm = t + 60;
        while (!v.sole && !later.isEmpty() && (Long) later.peek()[0] <= t) { v.foreman().answer((Entity) later.poll()[1], "ack_good"); }

        // A fallen leader of a free village lies long before he stands again.
        if (v.free()) { for (Village.Officer q : v.officers) { Puppet x = v.puppet(q); if (x != null && x.npc().stats.respawnTime < 1200) { x.npc().stats.respawnTime = 1200; } } }
        Puppet p = v.puppet(v.officer("guard"));
        BlockPos home = v.officer("guard") == null ? new BlockPos((v.land[0] + v.land[2]) / 2, 64, (v.land[1] + v.land[3]) / 2) : v.officer("guard").at;
        EntityLivingBase foe = null;
        double low = 1e9;
        int[] l = v.land;
        List<EntityNPCInterface> men = new ArrayList<EntityNPCInterface>();
        int id = v.faction();
        for (EntityLivingBase e : w.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(l[0], 50, l[1], l[2] + 1, 130, l[3] + 1))) {
            if (!e.isEntityAlive()) { continue; }
            if (e instanceof EntityNPCInterface && ((EntityNPCInterface) e).faction.id == id) { EntityNPCInterface n = (EntityNPCInterface) e; if (!n.isKilled() && n.advanced.attackOtherFactions && !n.getEntityData().hasKey(Refuge.GUEST) && !v.leads(n.getUniqueID())) { men.add(n); } continue; }
            if (!(e instanceof IMob) && !v.foe(e) && !(e instanceof EntityNPCInterface && p != null && ((EntityNPCInterface) e).faction.isAggressiveToNpc(p.npc()))) { continue; }
            // What hides in a cave under the houses troubles nobody.
            if (!w.canSeeSky(new BlockPos(e.posX, e.posY + 1, e.posZ)) && (e instanceof IMob || !seen(w, e, id))) { continue; }
            double d = e.getDistanceSq(home);
            if (d < low) { low = d; foe = e; }
        }
        if (foe == null) { return; }
        boolean raid = !(foe instanceof IMob);
        // An enemy among the houses has to be seen by somebody first; then the horn calls every free axe near by.
        if (raid && !seen(w, foe, id)) { return; }
        nextAlarm = t + (raid ? 100 : 1200);
        if (raid) {
            if (v.refuge != null) { v.refuge.harm(t); }
            final EntityLivingBase f = foe;
            men.sort((x, y) -> Double.compare(x.getDistanceSq(f), y.getDistanceSq(f)));
            int sent = 0;
            for (EntityNPCInterface n : men) { if (sent >= 14 || n.getDistanceSq(f) > 70 * 70) { break; } sent++; if (n.getAttackTarget() == null) { n.setAttackTarget(f); } }
            if (t - horn > 1200) { horn = t; w.playSound(null, foe.getPosition(), net.minecraft.init.SoundEvents.EVOCATION_ILLAGER_CAST_SPELL, net.minecraft.util.SoundCategory.HOSTILE, 5, 0.5F); noppes.npcs.LogWriter.info("RWVILLAGE " + v.name + ": alarm, " + foe.getName() + " at " + new BlockPos(foe) + ", " + sent + " men"); }
            else { return; }
        }
        if (!free(p)) { return; }
        say(p.npc(), line("alarm", w).replace("{foe}", foe.getName()));
        p.errand(new BlockPos(foe), "drive off " + foe.getName(), null, ok -> { });
    }
    private long horn = -99999;
    /** Whether one of the village has him before his eyes. */
    private static boolean seen(WorldServer w, EntityLivingBase e, int faction) {
        for (EntityNPCInterface n : w.getEntitiesWithinAABB(EntityNPCInterface.class, e.getEntityBoundingBox().grow(36, 16, 36))) { if (n.faction.id == faction && !n.isKilled() && n.isEntityAlive() && n.canEntityBeSeen(e)) { return true; } }
        return false;
    }

    // ---- the council

    private static final class Meeting { final List<Village.Officer> who = new ArrayList<Village.Officer>(); final List<Object[]> lines = new ArrayList<Object[]>(); int came, i; long since, next; boolean begun; }
    private Meeting meeting;

    /** All leaders come together; what they say is how it is. */
    String council(WorldServer w, boolean asked) {
        if (meeting != null) { return "they are in council already"; }
        JsonArray seats = v.list("council");
        final Meeting m = new Meeting();
        for (int i = 0; i < v.officers.size() && i < seats.size(); i++) {
            Puppet p = v.puppet(v.officers.get(i));
            if (!free(p)) { continue; }
            m.who.add(v.officers.get(i));
            BlockPos seat = Village.pos(seats.get(i));
            p.errand(v.north == null ? seat : v.north.seat(i,seat), "council", null, ok -> m.came++);
        }
        if (m.who.size() < 2) { return "too few of the leaders are free"; }
        m.since = t = w.getTotalWorldTime();
        meeting = m;
        return m.who.size() + " leaders go to council";
    }
    private void meet(WorldServer w) {
        final Meeting m = meeting;
        if (!m.begun) {
            if (m.came < m.who.size() && t - m.since < 1800) { return; }
            m.begun = true;
            Village.Officer chief = m.who.get(0);
            add(m, chief, line("council_open", w));
            for (Village.Officer q : m.who) { if (q != chief) { add(m, chief, line("ask_" + q.office, w)); add(m, q, line("tell_" + q.office, w)); String more = decision(w, q.office); if (!more.isEmpty()) { add(m, chief, more); } } }
            if (v.north != null && m.who.contains(v.officer("larder"))) {
                add(m, v.officer("larder"), v.north.council(v.foreman()));
            }
            add(m, chief, line("council_close", w));
            m.next = t + 20;
        }
        for (Village.Officer q : m.who) { Puppet p = v.puppet(q); if (p == null) { continue; } if (p.fights()) { meeting = null; return; } p.go(); if (m.i > 0 && m.i <= m.lines.size() && t % 5 == 0) { Puppet s = v.puppet((Village.Officer) m.lines.get(m.i - 1)[0]); Puppet to = s == p ? v.puppet(m.who.get(0) == q && m.who.size() > 1 ? next(m) : m.who.get(0)) : s; if (to != null && to != p) { p.attend(to.npc(), 40); } } }
        if (t < m.next) { return; }
        if (m.i >= m.lines.size()) { for (Village.Officer q : m.who) { Puppet p = v.puppet(q); if (p != null) { p.go(); } } meeting = null; nextOrder = t + 60; return; }
        Object[] l = m.lines.get(m.i++);
        Puppet p = v.puppet((Village.Officer) l[0]);
        if (p != null) { say(p.npc(), (String) l[1]); if (w.rand.nextInt(3) > 0) { p.npc().swingArm(net.minecraft.util.EnumHand.MAIN_HAND); } }
        m.next = t + 45 + (int) (((String) l[1]).length() * 1.1);
    }
    /** Whom the chief speaks to: the one who has the next word. */
    private Village.Officer next(Meeting m) { for (int i = m.i; i < m.lines.size(); i++) { if (m.lines.get(i)[0] != m.who.get(0)) { return (Village.Officer) m.lines.get(i)[0]; } } return m.who.get(1); }
    private static void add(Meeting m, Village.Officer who, String s) { if (!s.isEmpty()) { m.lines.add(new Object[] {who, s}); } }
    /** What the chief makes of a report. */
    private String decision(WorldServer w, String office) {
        Foreman f = v.foreman();
        int n = f.hands().size();
        int[] have = f.goods(), lack = f.lacks();
        if (office.equals("larder")) { return line(food() < n * 4 ? "decide_hunger" : "decide_fed", w); }
        if (office.equals("works")) { return line(lack[0] > 0 ? "decide_wood" : lack[1] + lack[2] > 0 ? "decide_stone" : have[2] < 150 ? "decide_ore" : "decide_rich", w); }
        return line("decide_" + office, w);
    }

    // ---- words

    private static String beast(String k) { return k.substring(k.indexOf(':') + 1); }
    private final Map<String, Integer> lastLine = new HashMap<String, Integer>();
    /** A line of the book with the numbers of this hour in it. */
    private String line(String pool, WorldServer w) {
        List<String> l = book.get(pool);
        if (l == null || l.isEmpty()) { return ""; }
        int i = w.rand.nextInt(l.size());
        if (l.size() > 1 && lastLine.getOrDefault(pool, -1) == i) { i = (i + 1) % l.size(); }
        lastLine.put(pool, i);
        String s = l.get(i);
        Foreman f = v.foreman();
        // Nothing is said of a work that is not under way, nor of a mine that is not there.
        if (pool.equals("site") && !f.builds() || pool.equals("mine") && f.mine() == 0) { return ""; }
        if (s.indexOf('{') < 0 || pool.equals("project")) { return s; }
        int[] g = f.goods(), c = f.fields(w);
        s = s.replace("{village}", v.name).replace("{logs}", "" + g[0]).replace("{stone}", "" + g[1]).replace("{ore}", "" + g[2]).replace("{ripe}", "" + c[0]).replace("{growing}", "" + c[1]).replace("{food}", "" + food()).replace("{thralls}", "" + f.hands().size());
        for (String b : new String[] {"cow", "sheep", "pig", "chicken", "rabbit"}) { if (s.contains("{" + b + "}")) { int[] h = f.herd(w, "minecraft:" + b); s = s.replace("{" + b + "}", "" + (h[0] + h[1])); } if (s.contains("{young}")) { int k = 0; for (JsonElement e : v.list("pens")) { k += f.herd(w, e.getAsJsonObject().get("beast").getAsString())[1]; } s = s.replace("{young}", "" + k); } }
        if (s.contains("{work}") && f.builds()) { for (Plan p : f.plans()) { if (p.state == Plan.State.BUILD) { s = s.replace("{work}", p.name).replace("{part}", "" + percent(f.about(p))); break; } } }
        for (Village.Officer q : v.officers) { s = s.replace("{" + q.office + "}", q.name.split(" ")[0]); }
        return s.replace("{work}", "the next house").replace("{part}", "0");
    }
    private static String percent(String about) { java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+) %").matcher(about); return m.find() ? m.group(1) : "0"; }

    /** Over his head, for whoever stands near; the talk of the village does not fill the chat. */
    static void say(EntityNPCInterface n, String s) { if (n == null || s.isEmpty()) { return; } LogWriter.info("RWVILLAGE " + n.getName() + ": " + s); Line l = new Line(s); l.hideText = true; n.saySurrounding(l); }

    String report(WorldServer w) {
        Foreman f = v.foreman();
        int[] g = f.goods(), k = f.lacks(), c = f.fields(w);
        StringBuilder b = new StringBuilder(v.name);
        b.append(v.founded() ? "" : " (being founded)").append(": ").append(food()).append(" meals, ").append(g[0]).append(" logs, ").append(g[1]).append(" stone, ").append(g[2]).append(" ore and coal in ").append(f.chests()).append(" chests, ").append(f.room()).append(" slots free");
        if (k[0] + k[1] + k[2] > 0) { b.append("; the buildings still want ").append(k[0]).append(" logs, ").append(k[1]).append(" stone, ").append(k[2]).append(" ore"); }
        b.append("\nbeasts (grown + young, kept):");
        for (JsonElement e : v.list("pens")) { String q = e.getAsJsonObject().get("beast").getAsString(); int[] h = f.herd(w, q); b.append(" ").append(beast(q)).append(" ").append(h[0]).append("+").append(h[1]).append(" (").append(h[2]).append(")"); }
        b.append("\nfields: ").append(c[0]).append(" ripe, ").append(c[1]).append(" growing, ").append(c[2]).append(" bare; mine: ").append(f.mine() == 0 ? "none" : (f.mine() == 1 ? "being dug" : "open") + (f.mineAt() == null ? "" : " at x " + f.mineAt().getX() + " z " + f.mineAt().getZ())).append("; trees known: ").append(f.trees());
        if (v.north != null) { b.append(v.north.report(f)).append(v.refuge.report()); }
        b.append("\nthralls:");
        Map<String, Integer> want = shares(w, f.hands().size());
        for (Map.Entry<Entity, String> e : f.hands().entrySet()) { b.append(" ").append(e.getKey().getName()).append(" ").append(e.getValue().toLowerCase(Locale.ROOT)).append(" [").append(f.asleep(e.getKey()) ? "sleeps" : f.doing(e.getKey())).append("];"); }
        b.append(" wanted ").append(want).append(v.state.has("fixed") ? " fixed " + v.state.get("fixed") : "");
        for (Plan p : f.plans()) { b.append("\n").append(f.about(p)); }
        b.append("\nleaders:");
        for (Village.Officer q : v.officers) { Puppet p = v.puppet(q); b.append(" ").append(q.name).append(" (").append(q.office).append(") ").append(p == null ? "away" : p.npc().getPosition().getX() + " " + p.npc().getPosition().getY() + " " + p.npc().getPosition().getZ() + " " + p.status()).append(";"); }
        return b.toString();
    }
}
