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
        /** Something he set out for has ended. */
        void told(Puppet p, String event);
        /** A battle cry of his, by occasion. */
        void shout(Puppet p, String occasion);
    }
    public static Souls souls;

    public interface Done { void on(boolean ok); }
    static final class Errand { BlockPos at; double near = 3.5; int wait = 8; String text = ""; ItemStack hold; Done done;
        /** A mere way to a post: it counts only as long as he is wanted at that post. */
        BlockPos post; }

    final Mind m;
    Serve.Way way = Serve.Way.STAY;
    String whom = "";
    BlockPos post, site;
    int postDim;
    /** How far from his post he goes in his free time, and since when his present order stands. */
    int range = 22;
    long since;
    final Leisure leisure = new Leisure(this);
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
        r.wake();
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
        // People speak with their hands.
        if (m.npc.getRNG().nextInt(5) < 2 && !m.fight.busy()) { m.npc.swingArm(net.minecraft.util.EnumHand.MAIN_HAND); }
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
    public void stay(BlockPos at) { serve(); way = Serve.Way.STAY; post = at; postDim = m.npc.dimension; since = m.npc.world.getTotalWorldTime(); }
    /** Off duty round this place: he does as he likes. */
    public void free(BlockPos at, int range) { serve(); way = Serve.Way.FREE; post = at; postDim = m.npc.dimension; this.range = Math.max(6, Math.min(48, range)); }
    public boolean asleep() { return leisure.asleep(); }
    public boolean idle() { return serves() && (way == Serve.Way.FREE || way == Serve.Way.STAY) && errands.isEmpty() && !m.fight.busy(); }
    public BlockPos post() { return post; }
    /** Enough talk: he goes about what he was told. */
    public void go() { attend = null; }
    /** He is no more, and his team neither when he was all of it. */
    public void leaveWorld() { m.company.dismiss(); m.saddle.release(); Team t = m.team; m.npc.stats.spawnCycle = 3; m.npc.setDead(); if (t != null && t.members.size() <= 1) { Teams.drop(t); } }
    /** From an undertaking back to what he did before it. */
    void back() { serve(); }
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
    /** To this place, there to stay; done says whether he came there, and is not called when he is sent elsewhere meanwhile. */
    public void walk(BlockPos at, String text, Done done) {
        stay(at);
        errand(at, text, null, done);
        errands.peekLast().post = at;
    }
    public int errands() { return errands.size(); }
    public void hold(ItemStack s) { m.hands.hold(s); }

    // ---- his company

    /** Where a soldier called by a character keeps whose man he is. */
    public static final String RAISED = "RwSoulRaised";
    /** Soldiers near him who are his: they follow him, he has called them, or they belong to his lord's armies. */
    public List<EntityNPCInterface> men(double r) {
        List<EntityNPCInterface> l = new ArrayList<EntityNPCInterface>();
        for (EntityNPCInterface n : m.npc.world.getEntitiesWithinAABB(EntityNPCInterface.class, m.npc.getEntityBoundingBox().grow(r, 24, r))) { if (n != m.npc && n.isEntityAlive() && !n.isKilled() && !RoleSmart.is(n) && (n.rwVassal != null ? n.rwVassal.lord.equals(m.npc.getUniqueID()) : m.npc.getUniqueID().toString().equals(n.getEntityData().getString(RAISED)))) { l.add(n); } }
        return l;
    }
    public boolean mine(EntityNPCInterface n) { return n.rwVassal != null && n.rwVassal.lord.equals(m.npc.getUniqueID()); }
    /** Whether he could take this one along: nobody else's man, no trader, nobody at work. */
    public static boolean soldier(EntityNPCInterface n) { return n.isEntityAlive() && !n.isKilled() && !RoleSmart.is(n) && n.rwVassal == null && n.rwStaffOrder == null && !n.hasOwner() && (n.advanced.role == 0 || n.advanced.role == 2) && (n.advanced.job == 0 || n.advanced.job == 3); }
    public int company(List<EntityNPCInterface> l) { int k = 0; for (EntityNPCInterface n : l) { if (soldier(n) && m.company.add(n)) { k++; } } m.company.want = 0; if (k > 0) { m.company.cheer(4); } return k; }
    public int followers() { return m.company.size(); }
    public String companyReport() { return m.company.report(); }
    public void lead(String how, BlockPos at, float yaw) {
        m.company.order(how.equals("hold") ? Company.Order.HOLD : how.equals("line_up") ? Company.Order.LINE : Company.Order.AUTO, "", at);
        m.company.face(yaw);
    }
    /** Aboard the ship on which this player stands, or the nearest one; said in English for him who thinks. An IllegalStateException says why not. */
    public String board(EntityPlayerMP who, BlockPos near, List<EntityNPCInterface> men, java.util.function.Consumer<String> done) {
        Object s = Ferry.meant(m.npc.world, who, near);
        if (s == null) { s = Ferry.meant(m.npc.world, null, near != null ? near : new BlockPos(m.npc)); }
        if (s == null) { throw new IllegalStateException(Ships.steers() ? "there is no ship " + (near != null ? "at that place" : "within 64 blocks") : "there are no ships in this world"); }
        return m.team.ferry.board(m.npc.world, s, men, done);
    }
    public String ashore(EntityPlayerMP who, List<EntityNPCInterface> men, BlockPos to, java.util.function.Consumer<String> done) { return m.team.ferry.ashore(Ferry.meant(m.npc.world, who, null), men, to, done); }
    public int aboard(List<EntityNPCInterface> men) { return m.team.ferry.aboard(men); }
    public List<EntityNPCInterface> aboardMen() { return m.team.ferry.men(m.npc); }
    public String aboardReport() { return m.team.ferry.report(); }
    /** The ships in sight, nearest first, one line each. */
    public String ships(EntityPlayerMP who, double r) {
        StringBuilder b = new StringBuilder();
        if (!Ships.steers()) { return ""; }
        Object his = who == null || who.world != m.npc.world ? null : Ships.under(who);
        List<Object> l = new ArrayList<Object>();
        final net.minecraft.util.math.Vec3d c = m.npc.getPositionVector();
        for (Object s : Ships.all(m.npc.world)) { if (Ships.sound(s) && Fleet.gap(s, c) < r) { l.add(s); } }
        java.util.Collections.sort(l, java.util.Comparator.comparingDouble(s -> Fleet.gap(s, c)));
        for (Object s : l) {
            if (b.length() > 700) { break; }
            net.minecraft.util.math.AxisAlignedBB x = Ships.bounds(s);
            String k = Ships.captain(Ships.id(s));
            b.append(b.length() == 0 ? "" : "; ").append((int) (x.maxX - x.minX)).append("x").append((int) (x.maxZ - x.minZ)).append(" blocks at x ").append((int) ((x.minX + x.maxX) / 2)).append(" z ").append((int) ((x.minZ + x.maxZ) / 2)).append(k.isEmpty() ? "" : k.equals("ALLY") ? ", allied" : ", hostile").append(s == his ? ", " + who.getName() + " stands on it" : "").append(Ships.under(m.npc) == s ? ", you are on it" : "");
        }
        return b.toString();
    }
    public List<EntityNPCInterface> companyHere() { return m.company.here(); }
    public int dismissCompany() { int k = m.company.size(); m.company.dismiss(); return k; }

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

    net.minecraft.nbt.NBTTagCompound save() {
        net.minecraft.nbt.NBTTagCompound c = new net.minecraft.nbt.NBTTagCompound();
        c.setString("Way", way == Serve.Way.ROUNDS ? "FREE" : way.name());
        c.setString("Whom", whom);
        c.setInteger("Range", range);
        if (post != null) { c.setLong("Post", post.toLong()); c.setInteger("PostDim", postDim); }
        return c;
    }
    void load(net.minecraft.nbt.NBTTagCompound c) {
        try { way = Serve.Way.valueOf(c.getString("Way")); } catch (IllegalArgumentException odd) { way = Serve.Way.STAY; }
        whom = c.getString("Whom");
        range = Math.max(6, Math.min(48, c.getInteger("Range")));
        since = m.npc.world.getTotalWorldTime();
        if (c.hasKey("Post")) { post = BlockPos.fromLong(c.getLong("Post")); postDim = c.getInteger("PostDim"); }
    }

    /** What the men of a character call out; set by the souls. */
    public interface Voices { String[] cries(String soul); java.util.Map<String, Integer> pastimes(String soul); }
    public static Voices voices;
    static String[] cries(String soul) { String[] w = voices == null ? null : voices.cries(soul); return w == null || w.length == 0 ? Talk.sl() ? new String[] {"Na ukaz!", "S teboj, poveljnik!", "Za nami!"} : new String[] {"At your command!", "With you, commander!"} : w; }

    /** The nearest whom his people have a quarrel with. */
    public static EntityLivingBase enemy(Puppet p, double r) { return Charge.nearest(p.m, p.m.feet(), r); }
    /** Whether his men stay behind when he goes. */
    public boolean menStand() { return m.company.size() > 0 && m.company.stands(); }
    /** Whether enemies stand round this place. */
    public boolean enemies(BlockPos at) { return !m.npc.world.isBlockLoaded(at) || Charge.nearest(m, at, Charge.FIELD - 6) != null; }
    /** Where an enemy of this name stands; null when there is none, or he is no enemy, or a player. */
    public BlockPos enemyCalled(String name) { EntityLivingBase e = Goals.find(m, name); return e instanceof EntityNPCInterface && Charge.hostile(m, e) ? new BlockPos(e) : null; }

    /** Whoever strikes him or lately did. */
    public EntityLivingBase foe() { return m.npc.getRevengeTarget() != null ? m.npc.getRevengeTarget() : m.npc.getAttackTarget(); }
}
