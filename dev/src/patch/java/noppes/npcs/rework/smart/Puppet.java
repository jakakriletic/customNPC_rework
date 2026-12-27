package noppes.npcs.rework.smart;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import noppes.npcs.controllers.data.Line;
import noppes.npcs.entity.EntityNPCInterface;

/** M27: a smart NPC as somebody with a soul moves him: his legs, his voice, his team and his war. Server thread only. */
public final class Puppet {
    /** The souls themselves live elsewhere; without them nothing here is used. */
    public interface Souls {
        /** Somebody spoke to him. False when the soul is not there: then he understands the plain words he always did. */
        boolean heard(Puppet p, EntityPlayerMP from, String text);
        /** Something was written in the chat. True when it was, or may be, for one with a soul. */
        boolean chat(EntityPlayerMP from, String text);
        /** They think; then they know themselves who is meant. */
        boolean awake();
        /** A player greeted him with a click. */
        void greeted(Puppet p, EntityPlayerMP from);
        void hurt(Puppet p, Entity by, String how);
        void died(Puppet p, String how);
    }
    public static Souls souls;

    public interface Done { void on(boolean ok); }
    static final class Errand { BlockPos at; double near = 3.5; int wait = 8; String text = ""; ItemStack hold; Done done; }

    final Mind m;
    Serve.Way way = Serve.Way.STAY;
    String whom = "";
    BlockPos post, site;
    int postDim;
    /** Head over a drawing: he stays where he is. */
    public boolean busy;
    Entity attend;
    long attendUntil;
    Supplier<BlockPos> round;
    final ArrayDeque<Errand> errands = new ArrayDeque<Errand>();
    private final ArrayDeque<Object[]> words = new ArrayDeque<Object[]>();
    private int nextWord;

    Puppet(Mind m) { this.m = m; }

    // ---- who there is

    public static List<Puppet> all() { List<Puppet> l = new ArrayList<Puppet>(); for (Team t : Teams.all()) { for (Mind m : t.live) { if (!m.role().soul.isEmpty()) { l.add(m.puppet()); } } } return l; }
    public EntityNPCInterface npc() { return m.npc; }
    public String name() { return m.npc.getName(); }
    public String soul() { return m.role().soul; }
    public void soul(String id) { m.role().soul = id; if (m.team != null && !id.isEmpty()) { m.newOrder(); } }
    public boolean ready() { return m.team != null && m.body != null; }
    /** A new body for a character, in a team of his own. */
    public static EntityNPCInterface spawn(World w, BlockPos at, String soul, String name, String skin, int skill, UUID lord) {
        String team = name.replaceAll("[^\\p{L}\\p{N}_]", "");
        for (int i = 2; Teams.get(team) != null; i++) { team = name.replaceAll("[^\\p{L}\\p{N}_]", "") + i; }
        Team t = Teams.make(team);
        t.giver = lord;
        noppes.npcs.entity.EntityCustomNpc n = Teams.spawn(w, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, t, Persona.STERN, name);
        RoleSmart r = (RoleSmart) n.roleInterface;
        r.soul = soul;
        r.skill = Math.max(1, Math.min(3, skill));
        t.task = new Task(Task.Kind.SERVE, "", 0);
        t.general = n.getUniqueID();
        if (skin != null && !skin.isEmpty()) { n.display.setSkinTexture(skin); }
        n.updateClient = true;
        return n;
    }
    /** The one a player looks at, or null; also one without a soul. */
    public static Puppet of(EntityNPCInterface n) { Mind m = Teams.mind(n); return m == null ? null : m.puppet(); }
    public static boolean smart(EntityNPCInterface n) { return RoleSmart.on(n); }

    public UUID lord() { return m.team == null ? null : m.team.giver; }
    public void lord(UUID who) { if (m.team != null) { m.team.giver = who; Teams.dirty(); } }

    public void give(ItemStack s) { m.keep(s); }
    public void dress() { m.dress(); }

    // ---- his voice

    /** Long speeches come sentence by sentence, as fast as one can read them. */
    public void say(String text) { say(text, java.util.Collections.<UUID>emptySet()); }
    /** listeners: they hear his voice, so nothing goes to their chat; over his head they can still read it. */
    public void say(String text, java.util.Set<UUID> listeners) {
        text = text.replaceAll("[\\p{Cntrl}\u00a7]", " ").replaceAll("\\s+", " ").trim();
        while (text.length() > 190) {
            int c = -1;
            for (int i = 60; i < 190; i++) { if (".!?".indexOf(text.charAt(i)) >= 0 && i + 1 < text.length() && text.charAt(i + 1) == ' ') { c = i + 1; } }
            if (c < 0) { for (int i = 60; i < 190; i++) { if (",;:".indexOf(text.charAt(i)) >= 0 && i + 1 < text.length() && text.charAt(i + 1) == ' ') { c = i + 1; } } }
            if (c < 0) { c = text.lastIndexOf(' ', 190); }
            if (c < 40) { c = 190; }
            words.add(new Object[] {text.substring(0, c).trim(), listeners});
            text = text.substring(c).trim();
        }
        if (!text.isEmpty()) { words.add(new Object[] {text, listeners}); }
    }
    void tick() {
        if (words.isEmpty() || m.npc.ticksExisted < nextWord && nextWord - m.npc.ticksExisted < 200) { return; }
        Object[] o = words.poll();
        String s = (String) o[0];
        nextWord = m.npc.ticksExisted + 20 + s.length();
        @SuppressWarnings("unchecked") java.util.Set<UUID> l = (java.util.Set<UUID>) o[1];
        m.npc.saySurrounding(new Line(s), l);
    }
    /** He was interrupted. */
    public void hush() { words.clear(); }
    /** Names of smart NPCs without a soul who could hear this player. */
    public static List<String> others(EntityPlayerMP p) { List<String> l = new ArrayList<String>(); for (Team t : Teams.all()) { for (Mind m : t.live) { if (m.role().soul.isEmpty() && m.npc.isEntityAlive() && m.npc.world == p.world && m.npc.getDistanceSq(p) < 48 * 48) { l.add(m.npc.getName()); } } } return l; }
    /** One of those was called with the voice. */
    public static void other(EntityPlayerMP p, String text) { Talk.nearest(p, text); }

    /** Without a mind he goes by the words every smart NPC knows. */
    public void plain(EntityPlayerMP p, String text) { m.talk.plainly(p, text); }

    // ---- his body

    public String status() { return m.status(); }
    public int health() { return (int) (100 * m.npc.getHealth() / Math.max(1, m.npc.getMaxHealth())); }
    public String trouble() { return m.trouble; }
    public boolean fights() { return m.fight.busy(); }
    public String carries() { return m.pack.summary(); }
    public boolean serves() { return m.team != null && m.team.task.kind == Task.Kind.SERVE; }

    /** Turns to him for so long. */
    public void attend(Entity e, int ticks) { attend = e; attendUntil = m.npc.world.getTotalWorldTime() + ticks; }

    private void serve() { if (m.team != null && !serves()) { m.team.order(new Task(Task.Kind.SERVE, "", 0), null); } }
    public void stay(BlockPos at) { serve(); way = Serve.Way.STAY; post = at; postDim = m.npc.dimension; }
    public void follow(String who) { serve(); way = Serve.Way.FOLLOW; whom = who; }
    public void guard(BlockPos at) { serve(); way = Serve.Way.GUARD; post = at; postDim = m.npc.dimension; }
    /** Among the men at work; where they are, next says each time, and site what he looks at there. */
    public void rounds(Supplier<BlockPos> next) { serve(); way = Serve.Way.ROUNDS; round = next; }
    public void look(BlockPos at) { site = at; }
    public boolean onRounds() { return serves() && way == Serve.Way.ROUNDS; }
    public String how() { return way.name().toLowerCase(Locale.ROOT); }

    /** Goes there and does something with his hands. */
    public void errand(BlockPos at, String text, ItemStack hold, Done done) {
        serve();
        Errand e = new Errand();
        e.at = at; e.text = text; e.hold = hold; e.done = done;
        errands.add(e);
    }
    public int errands() { return errands.size(); }
    public void hold(ItemStack s) { m.hands.hold(s); }

    // ---- his team

    /** An order for the whole team in the words of /smart. Null when it is understood, else what is wrong. */
    public String order(String text) {
        Task t = Task.parse(text);
        if (t == null) { return "unknown order"; }
        if ((t.kind == Task.Kind.KILL || t.kind == Task.Kind.RAID || t.kind == Task.Kind.GATHER || t.kind == Task.Kind.FIGHT) && t.arg.isEmpty()) { return "say whom or what"; }
        m.team.order(t, m.team.giver);
        return null;
    }
    public String war(String text) { return m.team.war.order(text); }
    public boolean company(String text) { return Talk.company(m, text, m.npc); }
    public String company() { return m.company.text(); }
    public String team() {
        StringBuilder b = new StringBuilder(m.team.name + ", task: " + (serves() ? "none, they stand by" : m.team.task.toString()) + (m.team.done ? " (done)" : "") + m.team.war.line());
        for (Mind o : m.team.live) { if (o != m) { b.append("\n- ").append(o.npc.getName()).append(", ").append((int) o.npc.getHealth()).append("/").append((int) o.npc.getMaxHealth()).append(" health, ").append(o.status()); } }
        return b.toString();
    }
    public String task() { return m.team == null ? "" : m.team.task.toString(); }
    public boolean done() { return m.team != null && m.team.done; }
    public String army() { return m.team == null ? "" : m.team.army; }
    public void army(String name) { m.team.army = name; if (m.team.general == null) { m.team.general = m.npc.getUniqueID(); } Teams.dirty(); }
    /** More of his kind for the team, without souls of their own. */
    public int companions(int n) {
        int k = 0;
        for (; k < n && Teams.minds().size() < Teams.max(); k++) {
            double a = m.npc.getRNG().nextDouble() * Math.PI * 2;
            BlockPos p = Places.stand(m.npc.world, new BlockPos(m.npc.posX + Math.cos(a) * 9, m.npc.posY, m.npc.posZ + Math.sin(a) * 9), 5);
            if (p == null) { p = m.feet(); }
            Teams.spawn(m.npc.world, p.getX() + 0.5, p.getY(), p.getZ() + 0.5, m.team, null, null);
        }
        return k;
    }

    /** Whoever strikes him or lately did. */
    public EntityLivingBase foe() { return m.npc.getRevengeTarget() != null ? m.npc.getRevengeTarget() : m.npc.getAttackTarget(); }
}
