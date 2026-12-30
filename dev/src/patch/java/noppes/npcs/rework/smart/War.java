package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.army.ArmyActor;
import noppes.npcs.rework.army.ArmyCommandService;
import noppes.npcs.rework.battle.BattleNet;
import noppes.npcs.rework.smart.WarPlan.Unit;

/**
 * M22.2: the war of a team that has a general. He gathers everybody, takes them to a camp near the enemy, looks at the ground and at the defenders, gives every
 * unit its place, waits for the last one and then lets the horn sound: the foot in front, the horses into the side, the assassins from behind. When he falls, his
 * deputy goes on. What must survive a restart lies in the notes of the team.
 */
final class War {
    enum Phase { RECRUIT, MUSTER, EMBARK, SAIL, MARCH, LAND, DEPLOY, ATTACK, RETREAT, WON, LOST }

    private final Team t;
    final Fleet fleet;
    /** Whom they fight, as of the last look. */
    final Set<EntityLivingBase> foes = new HashSet<EntityLivingBase>();
    private final Map<EntityLivingBase, Integer> taken = new IdentityHashMap<EntityLivingBase, Integer>();
    /** Who fell in this assault: he waits at the camp until the next one. */
    final Set<UUID> out = new HashSet<UUID>();
    private final Set<Integer> known = new HashSet<Integer>(), felled = new HashSet<Integer>();
    List<EntityNPCInterface> men = new ArrayList<EntityNPCInterface>();
    private EntityLivingBase prize;
    private double[] centre;
    private int headless, lostSight, clear, speech, moveAge, warned;
    private long lookAt, leadAt;

    War(Team t) { this.t = t; this.fleet = new Fleet(t); }

    void clear() { fleet.clear(); foes.clear(); taken.clear(); out.clear(); known.clear(); felled.clear(); men.clear(); prize = null; headless = lostSight = clear = speech = moveAge = warned = 0; }

    // ---- what is written down

    Phase phase() { try { return Phase.valueOf(t.notes.getString("Phase")); } catch (IllegalArgumentException none) { return null; } }
    boolean on() { return t.general != null && t.task.kind == Task.Kind.RAID; }
    boolean fights() { return on() && phase() == Phase.ATTACK || on() && phase() == Phase.WON; }
    private long now() { Mind g = t.general(); return g == null ? 0 : g.npc.world.getTotalWorldTime(); }
    long since() { return now() - t.notes.getLong("Since"); }
    BlockPos at(String key) { return t.notes.hasKey(key) ? BlockPos.fromLong(t.notes.getLong(key)) : null; }
    private void at(String key, BlockPos p) { if (p == null) { t.notes.removeTag(key); } else { t.notes.setLong(key, p.toLong()); } }
    void phase(Phase p) { t.notes.setString("Phase", p.name()); t.notes.setLong("Since", now()); moveAge = 0; speech = 0; Teams.dirty(); }

    Unit unit(Mind m) {
        if (m == t.general()) { return Unit.GENERAL; }
        NBTTagCompound c = t.notes.getCompoundTag("Units");
        String k = m.npc.getUniqueID().toString();
        return c.hasKey(k) ? Unit.values()[Math.max(1, Math.min(Unit.values().length - 1, c.getInteger(k)))] : Unit.INFANTRY;
    }

    /** All of one unit who are in the field, in their order. */
    List<Mind> unit(Unit u) {
        List<Mind> l = new ArrayList<Mind>();
        for (UUID id : t.members.keySet()) { for (Mind m : t.live) { if (m.npc.getUniqueID().equals(id) && m.npc.isEntityAlive() && !out.contains(id) && unit(m) == u) { l.add(m); } } }
        return l;
    }

    // ---- the chain of command

    /** Every member asks once a tick; true for the one who leads. */
    private boolean leads(Mind m) {
        Mind g = t.general();
        if (g != null && g.npc.isEntityAlive()) { headless = 0; return g == m; }
        Mind heir = heir(t);
        if (heir != m || ++headless < (g == null ? 200 : 40)) { return false; }
        headless = 0;
        String was = "";
        Team.Member v = t.members.get(t.general);
        if (v != null) { was = v.name; }
        if (!t.notes.hasKey("First")) { t.notes.setString("First", t.general.toString()); }
        t.general = m.npc.getUniqueID();
        t.report(m.npc.getName(), was + " je padel. Poveljstvo prevzemam jaz!");
        m.talk.say(Talk.pick("command", was, m.npc.getRNG()));
        Teams.dirty();
        return true;
    }

    /** The best man alive to lead them. */
    static Mind heir(Team t) {
        Mind best = null;
        double top = -1e9;
        for (Mind m : t.live) {
            if (!m.npc.isEntityAlive() || t.war.out.contains(m.npc.getUniqueID())) { continue; }
            double s = steady(m) + m.role().skill * 0.5 + m.armour() * 0.05 + m.npc.getHealth() * 0.05 - (t.war.unit(m) == Unit.ASSASSIN ? 3 : 0) - t.index(m) * 0.01;
            if (s > top) { top = s; best = m; }
        }
        if (best == null) { for (Mind m : t.live) { if (m.npc.isEntityAlive()) { return m; } } }
        return best;
    }

    static double steady(Mind m) { return m.persona() == Persona.STERN ? 2 : m.persona() == Persona.CAREFUL ? 1.5 : m.persona() == Persona.BRAVE ? 1 : 0; }

    /** The first general is on his feet again and it is quiet: his place is his. */
    private void restore(Mind m) {
        String first = t.notes.getString("First");
        if (first.isEmpty()) { return; }
        for (Mind k : t.live) {
            if (k != m && k.npc.isEntityAlive() && k.npc.getUniqueID().toString().equals(first)) {
                t.general = k.npc.getUniqueID();
                t.notes.removeTag("First");
                t.report(k.npc.getName(), "spet sem na nogah in vodim naprej");
            }
        }
    }

    // ---- one second of a general

    /** Every member, every tick, whatever he is about: the one who leads thinks for all. */
    void tick(Mind m) { if (on() && leads(m)) { lead(m, t.task); } }

    private void lead(Mind g, Task task) {
        // By the clock and not by his own ticks: whoever is thinned out far from players (novaperf) may never see a round number.
        long now = g.npc.world.getTotalWorldTime();
        if (now >= lookAt || lookAt > now + 10) { lookAt = now + 10; look(g, task); }
        if (now < leadAt && leadAt <= now + 20) { return; }
        leadAt = now + 20;
        Phase p = phase();
        EntityLivingBase x = prize(g, task);
        if (p == null) { start(g, task); return; }
        BlockPos goal = goal(g, task, x), muster = at("Muster");
        int want = want(task);
        switch (p) {
            case RECRUIT:
                if (men.size() >= want || t.notes.getInteger("Dry") >= t.live.size() * 2 && !men.isEmpty() || t.notes.getInteger("Dry") >= t.live.size() * 6) { units(); assemble(muster, goal, 14, "legion", "passive"); phase(Phase.MUSTER); t.report(g.npc.getName(), "imamo " + men.size() + " mož; zbor!"); }
                break;
            case MUSTER: muster(g, task, goal, muster); break;
            case EMBARK: embark(g, task, muster); break;
            case SAIL: sail(g, task, goal, x); break;
            case LAND: ashore(g, task, goal); break;
            case MARCH: march(g, task, goal, x); break;
            case DEPLOY: deploy(g, task, goal); break;
            case ATTACK: attack(g, task, goal, x); break;
            case RETREAT: {
                BlockPos camp = at("Camp");
                restore(g);
                if (t.notes.getBoolean("Held")) { break; }
                if (since() > 1200 || since() > 300 && here(camp, 26) >= 0.8) {
                    int n = t.notes.getInteger("Try") + 1, up = 0;
                    for (Mind m : t.live) { if (m.npc.isEntityAlive()) { up++; } }
                    t.notes.setInteger("Try", n);
                    if (n >= 3 || up < 2) { phase(Phase.LOST); t.done = true; t.report(g.npc.getName(), task.arg + " je premočan. Ostalo nas je " + (men.size() + up) + "."); if (fleet.any()) { home(g, Phase.LOST); } break; }
                    out.clear();
                    t.notes.setDouble("Start", strength());
                    t.report(g.npc.getName(), "še enkrat, z druge strani");
                    phase(Phase.DEPLOY);
                }
                break;
            }
            default: restore(g);
        }
    }

    private int want(Task task) { return task.n > 0 ? task.n : t.army.isEmpty() ? 20 : 0; }

    private void start(Mind g, Task task) {
        at("Muster", g.feet());
        if (prize(g, task) instanceof EntityNPCInterface && Teams.get(task.arg) == null) { t.notes.setIntArray("Foes", new int[] {((EntityNPCInterface) prize).faction.id}); }
        men = Raid.men(g, Raid.army(t));
        boolean ready = men.size() >= want(task);
        units();
        phase(ready ? Phase.MUSTER : Phase.RECRUIT);
        if (ready) { assemble(at("Muster"), goal(g, task, prize(g, task)), 14, "legion", "passive"); }
        t.report(g.npc.getName(), ready ? "zbor! Pod mojim poveljstvom: " + men.size() + " mož in " + (t.live.size() - 1) + " elitnih" : "zbiramo vojsko za " + task.arg);
    }

    /** Gives everybody his task. */
    private void units() {
        List<Mind> l = new ArrayList<Mind>();
        List<WarPlan.Soldier> s = new ArrayList<WarPlan.Soldier>();
        for (Mind m : t.live) {
            if (m == t.general()) { continue; }
            l.add(m);
            s.add(new WarPlan.Soldier(m.role().cavalry || m.saddle.has(), (m.persona() == Persona.SNEAKY ? 2 : 0) + (Swing.has(m) ? 1.5 : 0) + (m.pack.canShoot() ? 0.2 : 0), steady(m)));
        }
        WarPlan.split(s);
        NBTTagCompound c = new NBTTagCompound();
        for (int i = 0; i < l.size(); i++) { c.setInteger(l.get(i).npc.getUniqueID().toString(), s.get(i).unit.ordinal()); }
        t.notes.setTag("Units", c);
        LogWriter.info("RWWAR " + t.name + " units " + describe());
    }

    String describe() {
        StringBuilder b = new StringBuilder();
        for (Unit u : Unit.values()) {
            List<Mind> l = unit(u);
            if (l.isEmpty()) { continue; }
            b.append(b.length() == 0 ? "" : " | ").append(u.text()).append(' ');
            for (int i = 0; i < l.size(); i++) { b.append(i == 0 ? "" : ", ").append(l.get(i).npc.getName()); }
        }
        return b.append(" | ").append(Talk.sl() ? "vojska " : "army ").append(men.size()).toString();
    }

    // ---- who is who

    /** The one they were sent for; null when they were sent for a place. */
    private EntityLivingBase prize(Mind g, Task task) {
        if (task.place() != null) { return null; }
        // A chunk that went to sleep and woke up again has another object for the same man.
        if (prize != null && prize.isEntityAlive() && prize.world == g.npc.world && prize.world.getEntityByID(prize.getEntityId()) == prize) { return prize; }
        EntityLivingBase x = Goals.find(g, task.arg);
        if (x != null) { prize = x; }
        return x;
    }

    private BlockPos goal(Mind g, Task task, EntityLivingBase x) {
        int[] p = task.place();
        BlockPos was = at("Goal");
        if (x != null) { BlockPos n = new BlockPos(x); if (was == null || was.distanceSq(n) > 12 * 12) { at("Goal", n); return n; } return was; }
        if (was == null && p != null) { was = Places.given(g.npc.world, p); at("Goal", was); }
        return was;
    }

    /** The world once over: my men and everybody who stands against us. */
    private void look(Mind g, Task task) {
        men = Raid.men(g, Raid.army(t));
        centre = null;
        for (EntityNPCInterface n : men) { if (centre == null) { centre = new double[2]; } centre[0] += n.posX / men.size(); centre[1] += n.posZ / men.size(); }
        Phase p = phase();
        BlockPos goal = at("Goal");
        if (goal == null || p == null || p.ordinal() < Phase.MARCH.ordinal() || p == Phase.LOST) { foes.clear(); return; }
        World w = g.npc.world;
        Set<Integer> factions = new HashSet<Integer>();
        for (int f : t.notes.getIntArray("Foes")) { factions.add(f); }
        Team rival = task.place() == null ? Teams.get(task.arg) : null;
        int faith = men.isEmpty() ? g.npc.faction.id : men.get(0).faction.id, had = factions.size();
        List<EntityNPCInterface> near = new ArrayList<EntityNPCInterface>();
        Set<EntityLivingBase> l = new HashSet<EntityLivingBase>();
        for (Entity e : w.loadedEntityList) {
            if (e == prize) { if (e.isEntityAlive() && !(e instanceof EntityPlayer && ((EntityPlayer) e).capabilities.disableDamage)) { l.add(prize); } if (e instanceof EntityNPCInterface && rival == null) { factions.add(((EntityNPCInterface) e).faction.id); } continue; }
            boolean hot = e instanceof EntityLiving && ours(((EntityLiving) e).getAttackTarget());
            if (e instanceof EntityPlayer) { if (e.isEntityAlive() && !((EntityPlayer) e).capabilities.disableDamage && known.contains(e.getEntityId())) { l.add((EntityPlayer) e); } continue; }
            if (!(e instanceof EntityNPCInterface)) { continue; }
            EntityNPCInterface n = (EntityNPCInterface) e;
            if (!n.isEntityAlive() || n.isKilled() || ours(n)) { continue; }
            double d = n.getDistanceSqToCenter(goal);
            if (rival != null && Teams.belongs(n, rival.name)) { l.add(n); continue; }
            if (d > 90 * 90 && !hot) { continue; }
            if (hot) { l.add(n); if (d < 90 * 90 && p == Phase.ATTACK) { factions.add(n.faction.id); } continue; }
            // Traders, bankers, postmen: nobody lays a hand on them.
            if (n.advanced.role == 1 || n.advanced.role >= 3 && n.advanced.role <= 5 || n.advanced.role == 7) { continue; }
            near.add(n);
        }
        // Sent for a place: whoever holds it is an enemy of ours, or at least armed.
        if (factions.isEmpty() && task.place() != null && p.ordinal() >= Phase.DEPLOY.ordinal()) {
            for (EntityNPCInterface n : near) { if (n.getDistanceSqToCenter(goal) < 60 * 60 && (n.faction.isAggressiveToNpc(g.npc) || g.npc.faction.isAggressiveToNpc(n) || !men.isEmpty() && men.get(0).faction.isAggressiveToNpc(n))) { factions.add(n.faction.id); } }
            if (factions.isEmpty()) { for (EntityNPCInterface n : near) { if (n.getDistanceSqToCenter(goal) < 60 * 60 && !n.getHeldItemMainhand().isEmpty() && n.faction.id != faith) { factions.add(n.faction.id); } } }
        }
        for (EntityNPCInterface n : near) { if (factions.contains(n.faction.id)) { l.add(n); } }
        for (Mind m : t.live) { EntityLivingBase r = m.npc.getRevengeTarget(); if (r instanceof EntityPlayer && r.isEntityAlive() && !ours(r) && !((EntityPlayer) r).capabilities.disableDamage) { l.add(r); known.add(r.getEntityId()); } }
        for (EntityLivingBase e : foes) { if (!e.isEntityAlive() || e instanceof EntityNPCInterface && ((EntityNPCInterface) e).isKilled()) { felled.add(e.getEntityId()); } }
        foes.clear();
        foes.addAll(l);
        if (factions.size() != had) { int[] a = new int[factions.size()]; int i = 0; for (int f : factions) { a[i++] = f; } Arrays.sort(a); t.notes.setIntArray("Foes", a); }
        taken.clear();
        for (Mind m : t.live) { EntityLivingBase e = m.fight.target(); if (e != null) { Integer n = taken.get(e); taken.put(e, n == null ? 1 : n + 1); } }
        if (p == Phase.ATTACK || p == Phase.WON) { urge(goal); }
    }

    private boolean ours(Entity e) { return e instanceof EntityNPCInterface ? Teams.belongs((EntityNPCInterface) e, t.name) : e != null && e.getUniqueID().equals(t.giver); }

    /** The men know only the enemies of their faction; the general shows them the others. */
    private void urge(BlockPos goal) {
        for (EntityNPCInterface n : men) {
            if (n.getAttackTarget() != null && n.getAttackTarget().isEntityAlive() || n.rwFighter != null) { continue; }
            EntityLivingBase best = null;
            double low = 26 * 26;
            for (EntityLivingBase e : foes) { double d = n.getDistanceSq(e); if (d < low && Math.abs(e.posY - n.posY) < 8) { low = d; best = e; } }
            if (best != null) { n.setAttackTarget(best); }
        }
    }

    /** Whether he lifts his hand against this one now, unasked. */
    boolean against(Mind m, EntityLivingBase e) {
        if (on() && (phase() == Phase.MARCH || phase() == Phase.LAND) && foes.contains(e)) { return e instanceof EntityLiving && ours(((EntityLiving) e).getAttackTarget()) && m.npc.getDistanceSq(e) < 18 * 18; }
        if (!fights() || !foes.contains(e) || out.contains(m.npc.getUniqueID())) { return false; }
        Unit u = unit(m);
        if (u == Unit.ASSASSIN) { return !m.fight.quiet; }
        if (u != Unit.GENERAL && u != Unit.GUARD || phase() == Phase.WON) { return true; }
        Mind g = t.general();
        return g != null && g.npc.getDistanceSq(e) < 14 * 14;
    }

    /** The enemy for him: near, not in the hands of many already, and what his unit is there for. */
    EntityLivingBase pick(Mind m, Unit u) {
        EntityLivingBase best = null;
        double low = 1e9;
        for (EntityLivingBase e : foes) {
            if (!e.isEntityAlive() || m.fight.hopeless(e)) { continue; }
            double d = m.npc.getDistance(e);
            Integer n = taken.get(e);
            d += (n == null || m.fight.target() == e ? 0 : n) * 5;
            if (m.fight.hunting(e)) { d -= 6; }
            if (u == Unit.ASSASSIN) { d -= e == prize ? 60 : Math.min(30, e.getMaxHealth() * 0.15) + (archer(e) ? 8 : 0); }
            else if (u == Unit.CAVALRY) { d -= archer(e) ? 14 : 0; }
            else if (e == prize) { d -= 10; }
            if (d < low) { low = d; best = e; }
        }
        return best;
    }

    static boolean archer(EntityLivingBase e) { return e instanceof EntityNPCInterface && ((EntityNPCInterface) e).inventory.getProjectile() != null || e.getHeldItemMainhand().getItem() instanceof net.minecraft.item.ItemBow; }

    /** Men count one, elite three; whoever has much more life than a man counts more. */
    private double strength() { double s = men.size(); for (Mind m : t.live) { if (m.npc.isEntityAlive() && !out.contains(m.npc.getUniqueID())) { s += 3; } } return s; }
    private double theirs(BlockPos goal) { double s = 0; for (EntityLivingBase e : foes) { if (e.getDistanceSqToCenter(goal) < 80 * 80) { s += e instanceof EntityPlayer ? 6 : Math.max(1, Math.min(8, e.getHealth() / 20)); } } return s; }

    private int near(BlockPos goal) { int n = 0; for (EntityLivingBase e : foes) { if (flat(e, goal) < 80 * 80) { n++; } } return n; }

    // ---- gathering

    /** The part of all of us that is at this place. */
    private double here(BlockPos p, double r) {
        if (p == null) { return 0; }
        int n = 0, all = 0;
        for (EntityNPCInterface e : men) { all++; if (flat(e, p) < r * r) { n++; } }
        for (Mind m : t.live) { if (m.npc.isEntityAlive()) { all++; if (flat(m.npc, p) < r * r) { n++; } } }
        return all == 0 ? 0 : n / (double) all;
    }

    static double flat(Entity e, BlockPos p) { double x = e.posX - p.getX() - 0.5, z = e.posZ - p.getZ() - 0.5; return x * x + z * z; }

    /** From here to there, one block long. */
    static double[] dir(BlockPos a, BlockPos b) {
        double x = b.getX() - a.getX(), z = b.getZ() - a.getZ(), l = Math.sqrt(x * x + z * z);
        return l < 1 ? new double[] {1, 0} : new double[] {x / l, z / l};
    }

    /** The men line up behind this point, their faces to the goal. */
    private void assemble(BlockPos p, BlockPos goal, double back, String shape, String stance) {
        if (p == null) { return; }
        double[] d = goal == null ? new double[] {1, 0} : dir(p, goal);
        send(Places.surface(world(), (int) Math.floor(p.getX() - d[0] * back), (int) Math.floor(p.getZ() - d[1] * back)), shape, stance, d);
    }

    private World world() { return t.general().npc.world; }

    private void send(BlockPos p, String shape, String stance, double[] look) {
        if (men.isEmpty()) { return; }
        if (CustomNpcs.RwArmies < 1) { Raid.drive(men, p); return; }
        double yaw = look == null ? Double.NaN : Math.toDegrees(Math.atan2(-look[0], look[1]));
        ArmyCommandService.Reply r = ArmyCommandService.submitMove(world().getMinecraftServer(), ArmyActor.SYSTEM, Raid.army(t), world().provider.getDimension(), p.getX() + 0.5, p.getY(), p.getZ() + 0.5, shape.equals("wall") ? "legion" : shape, 1, stance, yaw, shape.equals("wall") ? Math.max(12, men.size()) : 0, false);
        LogWriter.info("RWWAR " + t.name + " " + r.message);
    }

    private void muster(Mind g, Task task, BlockPos goal, BlockPos muster) {
        if (CustomNpcs.RwArmies < 1 && since() % 60 < 20) { assemble(muster, goal, 14, "legion", "passive"); }
        if (goal == null) { if (since() % 1200 < 20) { t.report(g.npc.getName(), "ne vem, kje je " + task.arg + "; povej mi kraj: /smart " + t.name + " raid x y z"); } return; }
        double in = here(muster, 34);
        if (speech == 0 && (since() > 100 && in >= 0.85 || since() > 1800)) {
            units();
            speech = 1;
            t.notes.setInteger("Men", men.size());
            t.notes.setDouble("Start", strength());
            g.talk.say(Talk.pick("speech", task.arg, g.npc.getRNG()));
            t.report(g.npc.getName(), describe());
        } else if (speech > 0 && ++speech > 7) {
            if (bySea(goal, muster)) {
                // No ship, no war: he asks for one and looks again.
                if (speech % 60 != 8) { return; }
                String no = fleet.gather(g, muster);
                if (no != null) { if (speech == 8 || speech % 300 == 8) { t.report(g.npc.getName(), no); } return; }
                phase(Phase.EMBARK);
                return;
            }
            at("Camp", camp(goal, muster));
            phase(Phase.MARCH);
            assemble(at("Camp"), goal, 0, "legion", "engage");
            g.talk.on("strike", task.arg);
        }
    }

    // ---- over the sea

    private boolean bySea(BlockPos goal, BlockPos muster) {
        if (t.ships.equals("off")) { return false; }
        if (t.ships.equals("on")) { return true; }
        if (!t.notes.hasKey("Sea")) { t.notes.setBoolean("Sea", Fleet.across(world(), muster, goal)); }
        return t.notes.getBoolean("Sea");
    }

    /** Where the ships are bound for: the goal, or home. */
    BlockPos shoreGoal() { return at(t.notes.hasKey("Home") ? "Muster" : "Goal"); }

    /** Back over the sea; what the war has come to is written down for the day they land. */
    private void home(Mind g, Phase end) {
        t.notes.setString("Home", end.name());
        for (EntityNPCInterface n : men) { n.setAttackTarget(null); }
        for (Mind m : t.live) { m.fight.leave(); m.fight.quiet = false; }
        out.clear();
        fleet.homeward();
        BattleNet.sound(g.npc.world, BattleNet.RETREAT, g.npc.posX, g.npc.posY, g.npc.posZ);
        t.report(g.npc.getName(), "na ladje, gremo domov");
        phase(Phase.EMBARK);
    }

    private BlockPos sent;

    private void embark(Mind g, Task task, BlockPos muster) {
        if (fleet.sunk()) { drowned(g); return; }
        BlockPos q = fleet.quay();
        moveAge += 20;
        if (q != null && (speech == 0 || moveAge > 300 && (sent == null || sent.distanceSq(q) > 400) || moveAge > 900)) { speech = 1; moveAge = 0; sent = q; send(q, "freeforall", "passive", null); }
        if (!fleet.embark(g, muster, t.notes.hasKey("Home"))) { return; }
        if (CustomNpcs.RwArmies >= 1) { ArmyCommandService.cancel(world().getMinecraftServer(), ArmyActor.SYSTEM, Raid.army(t)); }
        phase(Phase.SAIL);
        fleet.sail(shoreGoal());
        t.report(g.npc.getName(), "vsi so na krovu. Odplujemo!");
        BattleNet.sound(g.npc.world, BattleNet.CHARGE, g.npc.posX, g.npc.posY, g.npc.posZ);
    }

    private void sail(Mind g, Task task, BlockPos goal, EntityLivingBase x) {
        if (fleet.sunk()) { drowned(g); return; }
        if (!fleet.voyage(g, task.arg)) { return; }
        fleet.landing();
        at("Camp", inland(fleet.beach()));
        phase(Phase.LAND);
        t.report(g.npc.getName(), "obala! Čez bok in na kopno!");
        g.talk.on("strike", task.arg);
        BattleNet.sound(g.npc.world, BattleNet.CHARGE, g.npc.posX, g.npc.posY, g.npc.posZ);
    }

    private BlockPos inland(BlockPos beach) {
        BlockPos to = shoreGoal();
        if (beach == null) { return to; }
        double[] d = dir(beach, to);
        for (int r = 14; r > 2; r -= 3) { BlockPos p = ground(beach.getX() + d[0] * r, beach.getZ() + d[1] * r, true); if (p != null && Math.abs(p.getY() - beach.getY()) < 10) { return p; } }
        return beach;
    }

    private void ashore(Mind g, Task task, BlockPos goal) {
        boolean all = fleet.land(g, shoreGoal());
        if (!all && since() < 6000) { return; }
        BlockPos camp = at("Camp");
        if (t.notes.hasKey("Home")) {
            Phase end = Phase.valueOf(t.notes.getString("Home"));
            t.notes.removeTag("Home");
            assemble(at("Muster"), goal, 0, "legion", "passive");
            phase(end);
            t.report(g.npc.getName(), "doma smo");
            return;
        }
        t.report(g.npc.getName(), "na kopnem nas je " + (men.size() + t.live.size()) + "; ladje čakajo");
        for (EntityNPCInterface n : men) { n.setAttackTarget(null); }
        if (Math.sqrt(flat(g.npc, goal)) < 135) { phase(Phase.DEPLOY); }
        else { at("Camp", camp(goal, camp)); phase(Phase.MARCH); assemble(at("Camp"), goal, 0, "legion", "engage"); }
    }

    private void drowned(Mind g) {
        phase(Phase.LOST);
        t.done = true;
        t.report(g.npc.getName(), "ladij ni več; napad je končan");
        fleet.clear();
        if (at("Muster") != null) { assemble(at("Muster"), at("Goal"), 0, "freeforall", "passive"); }
    }

    /** Dry land some way before the goal, on the side they come from. */
    private BlockPos camp(BlockPos goal, BlockPos from) {
        double[] d = dir(goal, from);
        double far = Math.sqrt(goal.distanceSq(from.getX(), goal.getY(), from.getZ()));
        if (far < 115) { return from; }
        for (double a : new double[] {0, 0.25, -0.25, 0.5, -0.5, 0.8, -0.8}) {
            for (int r : new int[] {95, 105, 85}) {
                double x = d[0] * Math.cos(a) - d[1] * Math.sin(a), z = d[0] * Math.sin(a) + d[1] * Math.cos(a);
                BlockPos p = ground(goal.getX() + x * r, goal.getZ() + z * r, true);
                if (p != null) { return p; }
            }
        }
        return new BlockPos(goal.getX() + d[0] * 95, goal.getY(), goal.getZ() + d[1] * 95);
    }

    /** The ground there, or null for water and land that is not there yet. */
    private BlockPos ground(double x, double z, boolean load) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        World w = world();
        if (!load && !w.isBlockLoaded(new BlockPos(bx, 64, bz))) { return null; }
        BlockPos p = Places.surface(w, bx, bz);
        return w.getBlockState(p.down()).getMaterial().isLiquid() ? null : p;
    }

    private void march(Mind g, Task task, BlockPos goal, EntityLivingBase x) {
        BlockPos camp = at("Camp");
        moveAge += 20;
        if (goal != null && x != null && Math.sqrt(goal.distanceSq(camp)) > 150 && moveAge > 400) { camp = camp(goal, g.feet()); at("Camp", camp); assemble(camp, goal, 0, "legion", "engage"); moveAge = 0; }
        if (CustomNpcs.RwArmies < 1 && since() % 40 < 20) { assemble(camp, goal, 0, "legion", "engage"); }
        double in = here(camp, 34);
        if (flat(g.npc, camp) < 30 * 30) { lostSight += 20; } else { lostSight = 0; }
        if (since() > 60 && (in >= 0.85 || lostSight > 2400 && in >= 0.5 || lostSight > 6000)) {
            lostSight = 0;
            phase(Phase.DEPLOY);
            t.report(g.npc.getName(), "tabor pri " + camp.getX() + " " + camp.getZ() + "; ogledujem si " + task.arg);
        }
    }

    // ---- the plan of the battle

    private void deploy(Mind g, Task task, BlockPos goal) {
        if (!t.notes.getBoolean("Planned" + t.notes.getInteger("Try"))) {
            boolean there = true;
            for (int x = -64; x <= 64; x += 32) { for (int z = -64; z <= 64; z += 32) { there &= world().isBlockLoaded(goal.add(x, 0, z)); } }
            if (since() < 60 || !there && since() < 600) { return; }
            plan(g, task, goal);
            return;
        }
        int all = 0, in = 0;
        String late = "";
        for (Unit u : new Unit[] {Unit.INFANTRY, Unit.CAVALRY, Unit.ASSASSIN}) {
            List<Mind> l = unit(u);
            for (int i = 0; i < l.size(); i++) { all++; if (flat(l.get(i).npc, place(u, i, l.size())) < 7 * 7) { in++; } else { late += " " + l.get(i).npc.getName(); } }
        }
        BlockPos line = at("Line");
        int foot = 0;
        for (EntityNPCInterface n : men) { if (flat(n, line) < 24 * 24) { foot++; } }
        boolean seen = false;
        for (EntityLivingBase e : foes) { seen |= e instanceof EntityLiving && ours(((EntityLiving) e).getAttackTarget()) && e.getDistance(((EntityLiving) e).getAttackTarget()) < 24; }
        long age = now() - t.notes.getLong("PlanAt");
        if (seen && age > 60) { signal(g, task, "odkrili so nas; naprej!"); }
        else if (in >= all * 0.85 && foot >= men.size() * 0.8 && age > 100) { signal(g, task, "vsi so na mestih. Naprej!"); }
        else if (age % 400 < 20) { LogWriter.info("RWWAR " + t.name + " waiting: elite " + in + "/" + all + late + " men " + foot + "/" + men.size()); }
        if (phase() == Phase.DEPLOY && age > 1800) { signal(g, task, "ne čakamo več. Naprej!"); }
    }

    /** Where each unit forms up: the men between camp and goal, the horses where the ground is smoothest, the assassins behind. */
    private void plan(Mind g, Task task, BlockPos goal) {
        BlockPos camp = at("Camp");
        int turn = t.notes.getInteger("Try");
        double[] d = dir(goal, camp);
        List<double[]> f = new ArrayList<double[]>();
        int bows = 0, all = 0;
        for (EntityLivingBase e : foes) { if (flat(e, goal) < 75 * 75) { f.add(new double[] {e.posX, e.posZ}); all++; if (archer(e)) { bows++; } } }
        BlockPos front = null, flank = null, rear = null;
        double best = 1e9;
        // Straight on is best, but not through a lake or up a cliff if there is a way beside it.
        for (double a : new double[] {0, 0.3, -0.3, 0.6, -0.6, 0.9, -0.9}) {
            BlockPos p = stand(goal, d, a, f);
            double s = p == null ? 1e9 : rough(p, goal) + Math.abs(a) * 8;
            if (s < best) { best = s; front = p; }
        }
        if (front == null) { front = camp; }
        double[] h = dir(goal, front);
        double low = 60;
        for (double a : new double[] {1.55, -1.55, 1.2, -1.2, 1.9, -1.9}) {
            BlockPos p = stand(goal, h, a, f);
            if (p == null) { continue; }
            double s = rough(p, goal) + rough(front, p) * 0.3 + (turn % 2 == (a > 0 ? 1 : 0) ? 3 : 0);
            if (s < low) { low = s; flank = p; }
        }
        for (double a : new double[] {3.14, 2.7, -2.7, 2.3, -2.3}) { if (rear == null) { rear = stand(goal, h, a, f); } }
        at("Front", front);
        at("Line", new BlockPos(front.getX() + h[0] * 8, front.getY(), front.getZ() + h[1] * 8));
        at("Flank", flank == null ? new BlockPos(front.getX() - h[1] * 16, front.getY(), front.getZ() + h[0] * 16) : flank);
        at("Rear", rear == null ? front : rear);
        at("Post", post(front, h));
        t.notes.setBoolean("Planned" + turn, true);
        t.notes.setLong("PlanAt", now());
        send(ground(at("Line").getX(), at("Line").getZ(), true) == null ? front : ground(at("Line").getX(), at("Line").getZ(), true), "wall", "engage", new double[] {-h[0], -h[1]});
        String side = flank == null ? "" : unit(Unit.CAVALRY).isEmpty() ? "" : "; konjenica z " + compass(goal, flank);
        t.report(g.npc.getName(), all == 0 ? "tam ni nikogar; zasedemo ga" : "branilcev je " + all + (bows > 0 ? ", lokostrelcev " + bows : "") + ". Pehota z " + compass(goal, front) + side + (unit(Unit.ASSASSIN).isEmpty() ? "" : rear == null ? "" : "; asasini z " + compass(goal, rear)));
        g.talk.say(Talk.pick("plan", task.arg, g.npc.getRNG()));
        for (EntityNPCInterface n : men) { for (EntityLivingBase e : foes) { if (e instanceof EntityNPCInterface && ((EntityNPCInterface) e).faction.id == n.faction.id && warned == 0) { warned = 1; t.report(g.npc.getName(), "pazi: moji možje in branilci so ista frakcija"); } } }
        LogWriter.info("RWWAR " + t.name + " plan goal " + goal + " camp " + camp + " front " + front + " flank " + flank + " (" + low + ") rear " + rear + " post " + at("Post") + " foes " + all);
    }

    private static String compass(BlockPos from, BlockPos to) {
        double a = Math.atan2(to.getZ() - from.getZ(), to.getX() - from.getX());
        return new String[] {"vzhoda", "jugovzhoda", "juga", "jugozahoda", "zahoda", "severozahoda", "severa", "severovzhoda"}[(int) Math.round(a / (Math.PI / 4)) & 7];
    }

    private BlockPos stand(BlockPos goal, double[] d, double turn, List<double[]> f) {
        double x = d[0] * Math.cos(turn) - d[1] * Math.sin(turn), z = d[0] * Math.sin(turn) + d[1] * Math.cos(turn), r = WarPlan.reach(f, goal.getX(), goal.getZ(), x, z);
        for (double k : new double[] {0, 5, 10, -5}) {
            BlockPos p = ground(goal.getX() + x * (r + k), goal.getZ() + z * (r + k), false);
            if (p != null && Math.abs(p.getY() - goal.getY()) < 28) { return p; }
        }
        return null;
    }

    private double rough(BlockPos a, BlockPos b) {
        double n = Math.max(1, Math.sqrt(a.distanceSq(b.getX(), a.getY(), b.getZ())) / 4);
        double[] h = new double[(int) n + 1];
        for (int i = 0; i < h.length; i++) { double k = Math.min(1, i / n) * 0.85; BlockPos p = ground(a.getX() + (b.getX() - a.getX()) * k, a.getZ() + (b.getZ() - a.getZ()) * k, false); h[i] = p == null ? Double.NaN : p.getY(); }
        return WarPlan.rough(h);
    }

    /** A higher spot behind the line, from which he sees it all. */
    private BlockPos post(BlockPos front, double[] h) {
        BlockPos best = null;
        double top = -1e9;
        for (int b = 18; b <= 30; b += 4) { for (int s = -12; s <= 12; s += 4) {
            BlockPos p = ground(front.getX() + h[0] * b - h[1] * s, front.getZ() + h[1] * b + h[0] * s, false);
            if (p == null || !Places.stands(world(), p)) { continue; }
            double v = Math.min(8, p.getY() - front.getY()) - Math.abs(s) * 0.12 - b * 0.08;
            if (v > top) { top = v; best = p; }
        } }
        return best == null ? front : best;
    }

    /** Where one of a unit stands in this phase. */
    BlockPos place(Unit u, int i, int n) {
        Phase p = phase();
        BlockPos goal = at("Goal"), c = p == Phase.DEPLOY || p == Phase.ATTACK ? at("Front") : p == Phase.EMBARK ? fleet.quay() : p == Phase.MUSTER || p == Phase.RECRUIT ? at("Muster") : at("Camp");
        if (c == null) { c = at("Camp"); }
        if (c == null) { c = at("Muster"); }
        double[] d = goal == null ? new double[] {1, 0} : dir(c, goal), s;
        if (p == Phase.DEPLOY || p == Phase.ATTACK) {
            BlockPos k = u == Unit.CAVALRY ? at("Flank") : u == Unit.ASSASSIN ? at("Rear") : u == Unit.INFANTRY ? c : at("Post");
            if (k == null) { k = c; }
            double[] e = goal == null ? d : dir(k, goal);
            s = u == Unit.GENERAL ? new double[] {k.getX(), k.getZ()} : u == Unit.GUARD ? new double[] {k.getX() + (i % 2 == 0 ? 2.5 : -2.5) * -e[1], k.getZ() + (i % 2 == 0 ? 2.5 : -2.5) * e[0]}
                    : WarPlan.slot(i, n, u == Unit.CAVALRY ? 5 : 10, u == Unit.CAVALRY ? 3 : u == Unit.ASSASSIN ? 4 : 2, k.getX(), k.getZ(), e[0], e[1]);
            c = k;
        } else {
            // On parade: the general before them, the foot in the middle, riders on the right, the assassins on the left.
            double f = u == Unit.GENERAL ? 7 : u == Unit.GUARD ? 8 : 0, r = u == Unit.CAVALRY ? 16 : u == Unit.ASSASSIN ? -15 : u == Unit.GUARD ? i % 2 == 0 ? 3 : -3 : 0;
            double x = c.getX() + d[0] * f - d[1] * r, z = c.getZ() + d[1] * f + d[0] * r;
            s = u == Unit.GENERAL || u == Unit.GUARD ? new double[] {x, z} : WarPlan.slot(i, n, u == Unit.CAVALRY ? 4 : u == Unit.ASSASSIN ? 3 : 8, u == Unit.CAVALRY ? 2.8 : 2, x, z, d[0], d[1]);
        }
        BlockPos q = new BlockPos(Math.floor(s[0]), c.getY(), Math.floor(s[1]));
        World w = world();
        if (!w.isBlockLoaded(q)) { return q; }
        BlockPos g = Places.surface(w, q.getX(), q.getZ());
        // Nobody waits in the water: nearer to the middle there is dry land.
        for (double k = 0.8; k > -0.1 && w.getBlockState(g.down()).getMaterial().isLiquid(); k -= 0.2) { g = Places.surface(w, (int) Math.floor(c.getX() + (s[0] - c.getX()) * k), (int) Math.floor(c.getZ() + (s[1] - c.getZ()) * k)); }
        if (Math.abs(g.getY() - c.getY()) > 12) { g = q; }
        BlockPos b = Places.stand(w, g, 3);
        return b == null ? g : b;
    }

    // ---- the battle

    void signal(Mind g, Task task, String why) {
        if (phase() != Phase.DEPLOY) { return; }
        phase(Phase.ATTACK);
        clear = 0;
        t.report(g.npc.getName(), why);
        g.npc.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
        g.talk.on("strike", task.arg);
        BattleNet.sound(g.npc.world, BattleNet.CHARGE, g.npc.posX, g.npc.posY, g.npc.posZ);
        send(at("Goal"), "freeforall", "engage", null);
    }

    /** The horses wait until the foot has the defenders in its hands. */
    boolean engaged() {
        if (since() > 260) { return true; }
        for (EntityLivingBase e : foes) {
            for (EntityNPCInterface n : men) { if (n.getDistanceSq(e) < 7 * 7) { return true; } }
            for (Mind m : t.live) { if (m.npc.getDistanceSq(e) < 7 * 7) { return true; } }
        }
        return false;
    }

    private void attack(Mind g, Task task, BlockPos goal, EntityLivingBase x) {
        moveAge += 20;
        double us = strength(), them = theirs(goal);
        boolean dead = x == null && prize != null && (!prize.isEntityAlive() || prize instanceof EntityNPCInterface && ((EntityNPCInterface) prize).isKilled());
        if (dead) { won(g, task.arg + " je mrtev"); return; }
        // Nobody left to fight, and one of us stands there.
        boolean in = false;
        for (EntityNPCInterface n : men) { in |= flat(n, goal) < 16 * 16; }
        for (Mind m : t.live) { in |= m.npc.isEntityAlive() && flat(m.npc, goal) < 16 * 16; }
        if (them == 0 && x == null && in) { clear += 20; if (clear >= 160) { won(g, task.place() != null ? "kraj je naš" : task.arg + " je izginil"); return; } } else { clear = 0; }
        if (since() > 300 && WarPlan.lost(us, t.notes.getDouble("Start"), them, 1 - g.persona().retreat * 1.5)) {
            t.report(g.npc.getName(), "umik v tabor! Premočni so; še " + near(goal) + " jih stoji");
            retreat(g, task);
            return;
        }
        // Whoever has nothing to do goes where they still fight.
        if (moveAge >= 200) {
            moveAge = 0;
            int idle = 0;
            for (EntityNPCInterface n : men) { if (n.getAttackTarget() == null && n.rwFighter == null) { idle++; } }
            BlockPos to = goal;
            double low = 1e9;
            for (EntityLivingBase e : foes) { double d = flat(e, goal); if (d < low) { low = d; to = new BlockPos(e); } }
            if (idle * 2 > men.size()) { send(to, "freeforall", "engage", null); }
        }
    }

    void retreat(Mind g, Task task) {
        g.talk.on("retreat", task.arg);
        BattleNet.sound(g.npc.world, BattleNet.RETREAT, g.npc.posX, g.npc.posY, g.npc.posZ);
        for (EntityNPCInterface n : men) { n.setAttackTarget(null); }
        for (Mind m : t.live) { m.fight.leave(); m.fight.quiet = false; }
        phase(Phase.RETREAT);
        assemble(at("Camp"), at("Goal"), 0, "legion", "passive");
    }

    private void won(Mind g, String how) {
        int left = 0;
        for (Mind m : t.live) { if (m.npc.isEntityAlive() && !out.contains(m.npc.getUniqueID())) { left++; } }
        t.report(g.npc.getName(), how + ". Zmaga! Padlo je " + felled.size() + " njihovih, naših " + (Math.max(0, t.notes.getInteger("Men") - men.size()) + out.size()) + "; stoji nas " + (men.size() + left) + ".");
        phase(Phase.WON);
        t.done = true;
        out.clear();
        g.talk.on("won", t.task.arg);
        BattleNet.sound(g.npc.world, BattleNet.VICTORY, g.npc.posX, g.npc.posY, g.npc.posZ);
        for (Mind m : t.live) { m.fight.quiet = false; }
        send(at("Goal"), "freeforall", "engage", null);
        Teams.dirty();
    }

    /** The middle of the battlefield while there is a war under way, else null. */
    BlockPos field() { Phase p = on() && t.general() != null ? phase() : null; return p == null || p.ordinal() < Phase.MARCH.ordinal() || p.ordinal() > Phase.RETREAT.ordinal() ? null : at("Goal"); }

    /** On the march he keeps with the men: so many blocks he is nearer to the camp than they are. */
    double ahead(Mind m) {
        BlockPos c = at("Camp");
        if (c == null || centre == null) { return 0; }
        double a = Math.hypot(centre[0] - c.getX(), centre[1] - c.getZ());
        return a < 30 ? 0 : a - Math.sqrt(flat(m.npc, c));
    }

    // ---- orders from outside

    String line() { return t.general == null ? "" : on() && phase() != null ? "  " + phase().name().toLowerCase(java.util.Locale.ROOT) : ""; }
    String info() {
        Mind g = t.general();
        Team.Member v = t.members.get(t.general);
        return "general " + (g != null ? g.npc.getName() : v != null ? v.name : "?") + (t.army.isEmpty() ? "" : ", army " + t.army) + (on() && phase() != null ? "  " + phase() + " " + since() / 20 + " s, foes " + foes.size() + ", " + describe() + (fleet.ships.isEmpty() ? "" : " | " + fleet.state()) : "");
    }

    /** What a player says that only a general understands: the order in one word, or null. */
    static String words(String text) {
        String s = Talk.fold(text).replaceAll("[^a-z ]", " ").replaceAll(" +", " ").trim();
        if (s.matches("(zdaj( ti si| si)?|ti si( zdaj)?|bodi|postani|prevzemi|be|you are( the| our)?|take) ?(nas |the |our )?(general|poveljnik|poveljstvo|command)")) { return "me"; }
        if (s.matches("(z ladjami|z ladjo|na ladje|na ladjo|vkrcajte se|to the ships|take the ships|by ship)")) { return "ships on"; }
        if (s.matches("(domov|gremo domov|nazaj domov|plujte domov|home|go home|sail home)")) { return "home"; }
        if (s.matches("(umik|umaknite se|umakni se|nazaj|retreat|fall back|pull back)")) { return "retreat"; }
        if (s.matches("(zdaj|naprej|juris|napad|v napad|daj znak|znak|now|charge|attack|go)")) { return "now"; }
        return null;
    }

    /** "", a name, "off", "army x", "now", "retreat", "ships on|off|auto" or "home"; the answer is for the player. */
    String order(String text) {
        if (t.general() != null && "harry".equals(t.general().role().soul)) { return "Harry ne poveljuje vojski."; }
        String[] w = text.trim().split("\\s+", 2);
        String rest = w.length > 1 ? w[1].trim() : "";
        Mind g = t.general();
        boolean sl = Talk.sl();
        switch (w[0].toLowerCase(java.util.Locale.ROOT)) {
            case "off": case "none":
                t.general = null; t.army = ""; renew();
                return sl ? "brez generala" : "no general";
            case "army": case "vojska": {
                if (rest.isEmpty() || rest.equalsIgnoreCase("off")) { t.army = ""; }
                else {
                    noppes.npcs.rework.army.Army a = ArmyCommandService.get(net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance(), rest);
                    if (a == null) { return (sl ? "ni vojske " : "no army ") + rest; }
                    for (Team o : Teams.all()) { if (o != t && o.army.equalsIgnoreCase(a.name())) { return a.name() + (sl ? " že služi ekipi " : " already serves ") + o.name; } }
                    t.army = a.name();
                }
                if (t.general == null) { appoint(heir(t)); }
                Teams.dirty();
                return t.general == null ? (sl ? "nihče ni buden" : "nobody is awake") : info();
            }
            case "now": case "zdaj": case "znak": {
                if (g == null || !on() || phase() == null) { return sl ? "ni napada" : "no attack"; }
                t.notes.setBoolean("Held", false);
                switch (phase()) {
                    case RECRUIT: t.notes.setInteger("Dry", 10000); return sl ? "Dovolj nas je. Zbor!" : "We are enough. Fall in!";
                    case MUSTER: case RETREAT: t.notes.setLong("Since", now() - 5000); return sl ? "Razumem. Gremo." : "Understood. We go.";
                    case DEPLOY: signal(g, t.task, "na povelje. Naprej!"); return sl ? "Naprej!" : "Forward!";
                    default: return info();
                }
            }
            case "ships": case "ladje":
                t.ships = rest.equalsIgnoreCase("off") || rest.equalsIgnoreCase("auto") ? rest.equalsIgnoreCase("off") ? "off" : "" : "on";
                t.notes.removeTag("Sea");
                Teams.dirty();
                return t.ships.equals("on") ? (sl ? "Gremo z ladjami." : "We take the ships.") : t.ships.isEmpty() ? (sl ? "Z ladjami, kadar je vmes morje." : "By ship when there is a sea between.") : (sl ? "Brez ladij." : "No ships.");
            case "home": case "domov":
                if (g == null || !on() || phase() == null || !fleet.any() || phase().ordinal() < Phase.DEPLOY.ordinal()) { return sl ? "nimamo ladij, ki bi nas čakale" : "no ships are waiting for us"; }
                home(g, phase() == Phase.WON ? Phase.WON : Phase.LOST);
                return sl ? "Na ladje, gremo domov!" : "To the ships, we go home!";
            case "retreat": case "umik":
                if (g == null || !on() || phase() != Phase.DEPLOY && phase() != Phase.ATTACK) { return sl ? "ni se od kod umakniti" : "nothing to retreat from"; }
                retreat(g, t.task);
                t.notes.setBoolean("Held", true);
                return sl ? "Umik! V taboru čakamo na povelje." : "Back! We wait at the camp for your word.";
            case "":
                if (t.general == null) { appoint(heir(t)); }
                return t.general == null ? (sl ? "nihče ni buden" : "nobody is awake") : info();
            default:
                for (Mind m : t.live) { if (Talk.same(m.npc.getName(), text.trim())) { appoint(m); return info(); } }
                return (sl ? "v ekipi ni " : "nobody here is called ") + text.trim();
        }
    }

    private void appoint(Mind m) {
        if (m == null) { return; }
        boolean had = t.general != null;
        t.general = m.npc.getUniqueID();
        t.notes.removeTag("First");
        if (!had) { renew(); }
        Teams.dirty();
    }
    /** A raid that already runs becomes a war, or the other way round. */
    private void renew() { if (t.task.kind == Task.Kind.RAID && !t.done) { t.order(t.task, null); } }

    /** Somebody of the team has fallen. */
    void fell(Mind m) { if (on() && phase() == Phase.ATTACK) { out.add(m.npc.getUniqueID()); } }
}
