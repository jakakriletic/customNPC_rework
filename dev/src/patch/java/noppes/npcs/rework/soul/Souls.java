package noppes.npcs.rework.soul;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.smart.Puppet;

/**
 * M27: the ones with a soul. A smart NPC whose role names a character thinks with a Claude session of his own: he hears people, remembers, and has the
 * army and the slaves of his lord in his hands. The world never waits for him; without Claude he understands the plain words every smart NPC knows.
 */
public final class Souls implements Puppet.Souls {
    public static boolean viking(String id) {
        Character c = Character.get(id);
        return c != null && "vikings".equalsIgnoreCase(c.realm);
    }
    private Souls() { }
    private static final Souls ONE = new Souls();
    private static final Map<UUID, Soul> ALL = new HashMap<UUID, Soul>();
    private static final ConcurrentLinkedQueue<Runnable> LATER = new ConcurrentLinkedQueue<Runnable>();
    private static final ArrayDeque<Long> SPENT = new ArrayDeque<Long>();
    private static final Map<String, String> TEXTS = new HashMap<String, String>();
    private static volatile Thread server;
    static final List<Architect> ARCHITECTS = new ArrayList<Architect>();
    private static boolean installed;

    /** Sound of a voice for what he says; set when there is one. */
    interface Mouth { void say(EntityNPCInterface who, Character c, String text, Runnable failed); }
    static Mouth mouth;

    public static void install() {
        if (installed || CustomNpcs.RwSoul < 1) { return; }
        installed = true;
        Puppet.souls = ONE;
        Puppet.voices = new Puppet.Voices() { @Override public Map<String, Integer> pastimes(String soul) { Character c = Character.get(soul); return c == null ? java.util.Collections.<String, Integer>emptyMap() : c.pastimes; } @Override public String[] cries(String soul) { Character c = Character.get(soul); return c == null ? null : c.answers.toArray(new String[0]); } };
        MinecraftForge.EVENT_BUS.register(ONE);
        MinecraftForge.EVENT_BUS.register(Awe.events());
        Voice.install();
        Stage.install();
        Window.install();
    }
    public static void stopping() {
        for (Soul s : ALL.values()) { s.save(); s.end(); }
        for (Architect a : ARCHITECTS) { a.cancel(); }
        ARCHITECTS.clear();
        Mcp.stop();
        Voice.stop();
    }
    public static void stopped() { Stage.stopped(); Address.clear(); Gossip.clear(); Window.clear(); ALL.clear(); LATER.clear(); server = null; }

    static boolean on() { return installed && CustomNpcs.RwSoul >= 1 && CustomNpcs.RwSmartClaude >= 1; }
    static MinecraftServer mc() { return FMLCommonHandler.instance().getMinecraftServerInstance(); }

    // ---- from the threads of the sessions to that of the world

    static void later(Runnable r) { LATER.add(r); }
    static <T> T sync(Callable<T> c) throws Exception {
        if (Thread.currentThread() == server) { return c.call(); }
        FutureTask<T> f = new FutureTask<T>(c);
        LATER.add(f);
        try { return f.get(30, TimeUnit.SECONDS); }
        catch (ExecutionException bad) { if (bad.getCause() instanceof Exception) { throw (Exception) bad.getCause(); } throw bad; }
        catch (TimeoutException slow) { f.cancel(false); throw new Mcp.Refused("the world did not answer in time; try again"); }
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) { return; }
        server = Thread.currentThread();
        long until = System.nanoTime() + 15000000L;
        for (Runnable r; System.nanoTime() < until && (r = LATER.poll()) != null; ) { try { r.run(); } catch (RuntimeException bad) { LogWriter.error("RWSOUL", bad); } }
        for (Iterator<Architect> i = ARCHITECTS.iterator(); i.hasNext(); ) { Architect a = i.next(); boolean go; try { go = a.tick(); } catch (RuntimeException bad) { LogWriter.error("RWSOUL architect", bad); a.cancel(); go = false; } if (!go) { i.remove(); } }
        MinecraftServer s = mc();
        if (s != null) { Awe.tick(s.getTickCounter()); }
        if (s == null || s.getTickCounter() % 10 != 0) { return; }
        Address.tick();
        Gossip.tick();
        Window.tick();
        Voice.tick(s.getTickCounter());
        for (Puppet p : Puppet.all()) { if (p.ready()) { Soul q = of(p); if (q != null) { q.tick(p); } } }
        for (Iterator<Soul> i = ALL.values().iterator(); i.hasNext(); ) { Soul q = i.next(); if (q.gone(s.getTickCounter())) { q.save(); q.end(); i.remove(); } }
    }

    static Soul of(Puppet p) {
        UUID id = p.npc().getUniqueID();
        Soul s = ALL.get(id);
        if (s != null && s.who.id.equals(p.soul())) { return s; }
        Character c = Character.get(p.soul());
        if (c == null) { return null; }
        if (s != null) { s.close(); }
        s = new Soul(id, c, p); Voice.warm(s.who);
        ALL.put(id, s);
        return s;
    }
    static Iterable<Soul> all() { return new ArrayList<Soul>(ALL.values()); }
    /** By name, or the only one. */
    static Soul find(String name) {
        Soul only = null;
        int n = 0;
        for (Puppet p : Puppet.all()) { Soul s = of(p); if (s == null) { continue; } if (p.name().equalsIgnoreCase(name) || s.who.id.equalsIgnoreCase(name)) { return s; } only = s; n++; }
        return name.isEmpty() && n == 1 ? only : null;
    }

    @Override public boolean heard(Puppet p, EntityPlayerMP from, String text) { return heard(p, from, text, false); }
    static boolean heard(Puppet p, EntityPlayerMP from, String text, boolean voice) {
        Soul s = on() ? of(p) : null;
        return s != null && s.hear(p, from, text, voice, "");
    }
    @Override public boolean awake() { return on(); }
    @Override public boolean chat(EntityPlayerMP from, String text) { if (!on()) { return false; } Address.For f = Address.say(from, text, false, null); return f == Address.For.SOUL || f == Address.For.PERHAPS; }
    @Override public void greeted(Puppet p, EntityPlayerMP from) { if (on()) { Address.greeted(p, from); } if (!from.isSneaking()) { Window.open(p, from); } }
    @Override public void hurt(Puppet p, Entity by, String how) { Soul s = ALL.get(p.npc().getUniqueID()); if (s != null) { s.hurt(p, by, how); } }
    @Override public void died(Puppet p, String how) { Soul s = ALL.get(p.npc().getUniqueID()); if (s != null) { s.event("You were killed (" + how + ").", false); } }

    /** The hourly purse. */
    static boolean spend() {
        long now = System.currentTimeMillis();
        while (!SPENT.isEmpty() && now - SPENT.peek() > 3600000L) { SPENT.poll(); }
        if (SPENT.size() >= CustomNpcs.RwSoulPerHour) { return false; }
        SPENT.add(now);
        return true;
    }
    static int spent() { return SPENT.size(); }
    /** Not everybody's mind stays open: the one that rested longest closes. */
    static void room() {
        List<Soul> l = new ArrayList<Soul>();
        for (Soul s : ALL.values()) { if (s.open()) { l.add(s); } }
        while (l.size() >= Math.max(1, CustomNpcs.RwSoulLive)) {
            Soul old = null;
            for (Soul s : l) { if (!s.busy() && (old == null || s.lastWord() < old.lastWord())) { old = s; } }
            if (old == null) { return; }
            old.close();
            l.remove(old);
        }
    }

    static synchronized String text(String name) throws IOException {
        String s = TEXTS.get(name);
        if (s != null) { return s; }
        try (InputStream in = Souls.class.getResourceAsStream("/assets/rwsoul/" + name)) {
            if (in == null) { throw new IOException("no " + name); }
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) { o.write(b, 0, n); }
            s = new String(o.toByteArray(), StandardCharsets.UTF_8);
        }
        TEXTS.put(name, s);
        return s;
    }

    private static void body(EntityNPCInterface n, Character c) {
        if (!c.cloak.isEmpty()) { n.display.setCapeTexture(c.cloak); }
        noppes.npcs.rework.smart.RoleSmart r = (noppes.npcs.rework.smart.RoleSmart) n.roleInterface;
        r.bare = c.bare;
        r.might = c.strength;
        n.stats.setMaxHealth(c.health);
        n.stats.resistances.melee = n.stats.resistances.arrow = (float) (1 + c.armour);
        n.stats.resistances.knockback = (float) (1 + c.armour);
        n.setHealth(n.getMaxHealth());
    }
    static void cry(Puppet p, String occasion) { ONE.shout(p, occasion); }
    /** What he calls out by himself on such an occasion, without a thought. */
    @Override public void shout(Puppet p, String occasion) {
        Soul s = on() ? of(p) : null;
        Character c = Character.get(p.soul());
        List<String> l = c == null ? null : c.cries.get(occasion);
        if (l == null || l.isEmpty()) { return; }
        String t = l.get(p.npc().getRNG().nextInt(l.size()));
        if (s != null) { s.say(t); } else { p.say(t); }
    }
    @Override public void broke(Puppet p, String what, String left) {
        Soul s = on() ? of(p) : null;
        if (s == null) { return; }
        s.event("Your " + what + " broke in your hand. " + (left.isEmpty() ? "You have no other weapon for close fighting left; ask for one." : "You go on with " + left + "."), true, Soul.sl() ? "Zlomilo se mu je: " + what + (left.isEmpty() ? ". Nima drugega orožja!" : ". Naprej z: " + left + ".") : "His " + what + " broke. " + (left.isEmpty() ? "He has no other weapon!" : "On with " + left + "."));
    }
    @Override public void told(Puppet p, String event) { Soul s = on() ? of(p) : null; if (s != null) { s.event(event, true); } }

    /** M47: a character by the name of his file, for others who bring him into the world; null when there is no such one. */
    public static EntityNPCInterface bring(World w, BlockPos at, String id, UUID lord) { Character c = Character.get(id); return c == null ? null : spawn(w, at, c, lord); }
    /** Files that came into the folder while the server ran. */
    public static void reread() { Character.load(); Realm.reload(); }

    /** A character comes into the world. */
    static EntityNPCInterface spawn(World w, BlockPos at, Character c, UUID lord) {
        EntityNPCInterface n = Puppet.spawn(w, at, c.id, c.name, c.skin, c.skill, lord);
        n.display.setTitle(c.title);
        Puppet p = Puppet.of(n);
        body(n, c);
        if (p != null) { for (net.minecraft.item.ItemStack s : c.things()) { p.give(s); } p.dress(); p.free(at, c.wander); }
        return n;
    }
}
