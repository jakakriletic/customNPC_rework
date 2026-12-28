package noppes.npcs.rework.army;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.block.SoundType;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.climb.Climbs;
import noppes.npcs.rework.siege.EntitySiegeLadder;

/**
 * M20: the siege ladders of one side in one world. A march or a battle that is cut off by a wall calls {@link #want} with
 * its men and its field; bearers (men whose weapon is a ladder) get places along the wall ({@link SiegePlan}), run there,
 * raise their ladder, and from then on it is a way like any other for every field ({@link MarchTerrain.Link}). A ladder
 * whose bearer falls is taken up by the next man; one thrown down lies for a while and is raised again; when nobody has
 * needed them for a minute they are taken down. Server thread only.
 */
public final class Siege {
    /** Ticks a ladder that was thrown down lies, and after which an unused one is taken away. */
    static final int LIES = 130, IDLE = 1200;
    /** A ladder that has just been raised is held from below: so long nobody pushes it over. */
    static final int HELD = 100;
    private static final long NANOS = 350000L;
    private static final Map<World, List<Siege>> ALL = new IdentityHashMap<World, List<Siege>>();
    private static boolean installed;

    enum Step { GO, RAISE, UP, DOWN }

    /** One ladder: from the plan to the end of its use. */
    public static final class Job {
        final Siege siege;
        final MarchTerrain.Link link;
        final double[] line;
        /** The man whose ladder it is, and the one who works on it now. */
        final EntityNPCInterface owner;
        EntityNPCInterface npc;
        Step step = Step.GO;
        int since, idle;
        MarchField way;
        MarchSteer.Body body = new MarchSteer.Body();
        EntitySiegeLadder ladder;
        Job(Siege siege, MarchTerrain.Link link, EntityNPCInterface owner) { this.siege = siege; this.link = link; this.owner = owner; line = link.way(); }
        long key() { return Climbs.key(link.fx, link.fy, link.fz); }
    }

    private final World world;
    private final int faction;
    private final MarchTerrain terrain;
    private final MarchSteer steer;
    private final List<Job> jobs = new ArrayList<Job>();
    /** The last call for ladders. */
    private List<EntityNPCInterface> men = new ArrayList<EntityNPCInterface>();
    private MarchField goal, near;
    private LongOpenHashSet chunks;
    private SiegePlan plan;
    private int called = -10000, planAt;

    private Siege(World world, int faction) {
        this.world = world; this.faction = faction; terrain = ArmyGround.of(world); steer = new MarchSteer(terrain);
    }

    public static void install() {
        if (installed) { return; }
        installed = true;
        MinecraftForge.EVENT_BUS.register(new Siege.Events());
    }

    public static final class Events {
        @SubscribeEvent public void tick(TickEvent.WorldTickEvent e) {
            if (e.world.isRemote || e.phase != TickEvent.Phase.END || ALL.isEmpty()) { return; }
            List<Siege> all = ALL.get(e.world);
            if (all == null) { return; }
            for (Iterator<Siege> it = all.iterator(); it.hasNext();) { Siege s = it.next(); s.tick(); if (s.over()) { it.remove(); } }
            if (all.isEmpty()) { ALL.remove(e.world); }
        }
        @SubscribeEvent public void unload(WorldEvent.Unload e) { ALL.remove(e.getWorld()); }
    }

    static void clear() {
        for (List<Siege> l : ALL.values()) { for (Siege s : l) { for (Job j : s.jobs) { s.free(j); if (j.ladder != null) { j.ladder.setDead(); } } } }
        ALL.clear();
    }

    static Siege of(World world, int faction, boolean make) {
        List<Siege> all = ALL.get(world);
        if (all == null) { if (!make) { return null; } ALL.put(world, all = new ArrayList<Siege>()); }
        for (Siege s : all) { if (s.faction == faction) { return s; } }
        if (!make) { return null; }
        Siege s = new Siege(world, faction);
        all.add(s);
        return s;
    }

    /** What he holds is a ladder to him: the block, one of another mod, or anything named so. */
    public static boolean bearer(EntityNPCInterface npc) {
        if (CustomNpcs.RwSiege <= 0 || CustomNpcs.RwArmies < 1 || npc.getRwArmy().isEmpty()) { return false; }
        if (npc.rwDuty != noppes.npcs.rework.battle.Duty.AUTO) { return npc.rwDuty == noppes.npcs.rework.battle.Duty.LADDER; }
        ItemStack s = npc.getHeldItemMainhand();
        if (s.isEmpty() || s.getItem().getRegistryName() == null) { return false; }
        Boolean ladder = LADDERS.get(s.getItem());
        if (ladder == null) { LADDERS.put(s.getItem(), ladder = named(s.getItem().getRegistryName().getResourcePath())); }
        return ladder || s.hasDisplayName() && named(s.getDisplayName());
    }
    private static final java.util.Map<net.minecraft.item.Item, Boolean> LADDERS = new java.util.concurrent.ConcurrentHashMap<net.minecraft.item.Item, Boolean>();
    static boolean named(String name) { String n = name.toLowerCase(Locale.ROOT); return n.contains("ladder") || n.contains("lestev") || n.contains("lojtr"); }

    /** For the clients: 0 no ladder, 1 he carries one, 2 it stands at a wall. */
    public static int carries(EntityNPCInterface npc) { return !bearer(npc) ? 0 : npc.rwLadderUp ? 2 : 1; }

    private static boolean able(EntityNPCInterface npc, World world) { return npc != null && npc.isEntityAlive() && !npc.isKilled() && npc.world == world && !npc.isRiding() && npc.addedToChunk; }
    private int now() { return (int) world.getTotalWorldTime(); }

    /**
     * They cannot get on, or only a long way round. Called again and again while that is so.
     * @param men all who can walk and carry; @param goal ready field to where they want
     */
    void want(List<EntityNPCInterface> men, MarchField goal, LongOpenHashSet chunks) {
        called = now();
        this.men = men;
        if (near == null && plan == null) { this.goal = goal; this.chunks = chunks; }
    }

    /** Ladders are on their way or going up: worth waiting for. */
    static boolean coming(World world, int faction) {
        Siege s = of(world, faction, false);
        if (s == null) { return false; }
        if (s.near != null || s.plan != null) { return true; }
        for (Job j : s.jobs) { if (j.step == Step.GO || j.step == Step.RAISE) { return true; } }
        return false;
    }
    static boolean has(List<EntityNPCInterface> men) { for (EntityNPCInterface n : men) { if (n.rwSiege == null && !n.rwLadderUp && bearer(n)) { return true; } } return false; }

    private boolean over() { return jobs.isEmpty() && near == null && plan == null && now() - called > 200; }

    // ---- one tick

    private void tick() {
        int now = now();
        long until = System.nanoTime() + NANOS;
        for (int i = jobs.size() - 1; i >= 0; i--) { if (!work(jobs.get(i), now, until)) { end(jobs.remove(i)); } }
        if (now - called > 100) { near = null; plan = null; return; }
        if (plan != null) {
            if (!plan.step(until)) { return; }
            deal(now);
            plan = null; near = null;
            planAt = now + 100;
            return;
        }
        if (near != null) { if (near.step(until)) { plan = new SiegePlan(terrain, near, goal); } return; }
        if (now < planAt || goal == null) { return; }
        if (standing() >= CustomNpcs.RwSiege || !has(men)) { planAt = now + 10; return; }
        int[] feet = new int[men.size() * 3];
        int n = 0;
        for (EntityNPCInterface m : men) {
            if (!able(m, world) || m.rwClimb != null) { continue; }
            int y = terrain.floor(m.posX, m.posY, m.posZ, false);
            if (y == MarchTerrain.NONE) { continue; }
            feet[n++] = (int) Math.floor(m.posX); feet[n++] = y; feet[n++] = (int) Math.floor(m.posZ);
        }
        planAt = now + 100;
        if (n > 0) { near = MarchField.toNearest(terrain, false, java.util.Arrays.copyOf(feet, n), chunks, new int[0], 0, 40000); }
    }

    private int standing() { int n = 0; for (Job j : jobs) { if (j.step != Step.DOWN) { n++; } } return n; }

    /** The places go to the nearest bearers. */
    private void deal(int now) {
        List<EntityNPCInterface> free = new ArrayList<EntityNPCInterface>();
        for (EntityNPCInterface m : men) { if (able(m, world) && m.rwSiege == null && !m.rwLadderUp && bearer(m)) { free.add(m); } }
        List<MarchTerrain.Link> taken = new ArrayList<MarchTerrain.Link>();
        for (Job j : jobs) { taken.add(j.link); }
        List<SiegePlan.Spot> spots = plan.best(Math.min(free.size(), CustomNpcs.RwSiege - standing()), taken);
        LogWriter.info("RWSIEGE plan faction=" + faction + " edges=" + plan.found() + " places=" + spots.size() + " bearers=" + free.size());
        for (SiegePlan.Spot s : spots) {
            EntityNPCInterface who = nearest(free, s.link);
            free.remove(who);
            Job j = new Job(this, s.link, who);
            j.npc = who; who.rwSiege = j; j.since = now;
            jobs.add(j);
        }
    }

    private static EntityNPCInterface nearest(List<EntityNPCInterface> of, MarchTerrain.Link l) {
        EntityNPCInterface best = null;
        double d = 1e18;
        for (EntityNPCInterface m : of) { double k = m.getDistanceSq(l.fx + 0.5, l.fy, l.fz + 0.5); if (k < d) { d = k; best = m; } }
        return best;
    }

    /** The next man for a ladder without one: somebody near who is not busy with another. */
    private EntityNPCInterface helper(Job j, double reach) {
        List<EntityNPCInterface> can = new ArrayList<EntityNPCInterface>();
        double x = j.ladder != null ? j.link.fx + 0.5 : j.npc != null ? j.npc.posX : j.link.fx + 0.5, z = j.ladder != null ? j.link.fz + 0.5 : j.npc != null ? j.npc.posZ : j.link.fz + 0.5;
        for (EntityNPCInterface m : men) {
            if (able(m, world) && m.rwSiege == null && m.rwClimb == null && Math.abs(m.posY - j.link.fy) < 4 && Math.hypot(m.posX - x, m.posZ - z) < reach && m.inventory.getProjectile() == null) { can.add(m); }
        }
        return nearest(can, j.link);
    }

    private boolean work(Job j, int now, long until) {
        if (j.ladder != null && j.ladder.isDead && j.step != Step.GO) { return false; }
        if ((now + j.link.fx) % 40 == 0 && (terrain.node(j.link.tx, j.link.ty, j.link.tz, false) <= 0 || terrain.node(j.link.fx, j.link.fy, j.link.fz, false) <= 0)) { return false; }
        switch (j.step) {
            case GO: {
                if (!able(j.npc, world)) {
                    if (now % 10 != 0) { return now - j.since < 900; }
                    EntityNPCInterface next = helper(j, 24);
                    if (j.npc != null && j.npc.rwSiege == j) { j.npc.rwSiege = null; }
                    if (next == null) { return now - j.since < 900; }
                    j.npc = next; next.rwSiege = j; j.way = null;
                }
                if (now - j.since > 1500) { return false; }
                if (j.way == null) {
                    int y = terrain.floor(j.npc.posX, j.npc.posY, j.npc.posZ, false);
                    LongOpenHashSet in = new LongOpenHashSet();
                    int ax = (int) Math.floor(j.npc.posX) >> 4, az = (int) Math.floor(j.npc.posZ) >> 4, bx = j.link.fx >> 4, bz = j.link.fz >> 4;
                    for (int cx = Math.min(ax, bx) - 2; cx <= Math.max(ax, bx) + 2; cx++) {
                        for (int cz = Math.min(az, bz) - 2; cz <= Math.max(az, bz) + 2; cz++) { if (in.size() < 300 && terrain.tile(cx, cz) != null) { in.add(MarchTerrain.key(cx, cz)); } }
                    }
                    if (y == MarchTerrain.NONE || in.isEmpty()) { return now - j.since < 900; }
                    j.way = MarchField.toNearest(terrain, false, new int[] {j.link.fx, j.link.fy, j.link.fz}, in, new int[] {(int) Math.floor(j.npc.posX), y, (int) Math.floor(j.npc.posZ)}, 80, 30000);
                }
                if (!j.way.ready()) { j.way.step(until); return true; }
                if (Math.hypot(j.npc.posX - j.line[0], j.npc.posZ - j.line[2]) < 1.1 && Math.abs(j.npc.posY - j.link.fy) < 1.3) {
                    j.step = Step.RAISE; j.since = now;
                    if (j.ladder == null) {
                        j.ladder = new EntitySiegeLadder(world, j.line);
                        world.spawnEntity(j.ladder);
                        j.owner.rwLadderUp = true; j.owner.updateClient = true;
                    } else { j.ladder.state(EntitySiegeLadder.RAISING); }
                    world.playSound(null, j.line[0], j.line[1], j.line[2], SoundEvents.ENTITY_IRONGOLEM_STEP, SoundCategory.BLOCKS, 0.7F, 0.6F);
                }
                return true;
            }
            case RAISE: {
                if (!able(j.npc, world)) { // it falls back before it stands
                    fall(j, now);
                    return true;
                }
                if (now - j.since < EntitySiegeLadder.RAISE) { return true; }
                j.step = Step.UP; j.idle = 0; j.since = now;
                j.ladder.state(EntitySiegeLadder.UP);
                free(j);
                terrain.link(j.link);
                world.playSound(null, j.line[3], j.line[4], j.line[5], SoundType.WOOD.getPlaceSound(), SoundCategory.BLOCKS, 1.6F, 0.55F);
                return true;
            }
            case UP: {
                if (Climbs.used(world, j.key()) || now - called < 60) { j.idle = 0; } else { j.idle++; }
                return j.idle < IDLE;
            }
            default: {
                if (now - j.since < LIES || now % 10 != 0) { return true; }
                EntityNPCInterface next = now - called < 200 ? helper(j, 14) : null;
                if (next == null) { return now - j.since < IDLE; }
                j.npc = next; next.rwSiege = j; j.way = null; j.step = Step.GO; j.since = now;
                return true;
            }
        }
    }

    /** Thrown down: whoever is on it falls with it. */
    private void fall(Job j, int now) {
        free(j);
        terrain.unlink(j.link);
        Climbs.shake(world, j.key(), 0.28);
        j.ladder.state(EntitySiegeLadder.FALLING);
        j.step = Step.DOWN; j.since = now;
        world.playSound(null, j.line[3], j.line[4], j.line[5], SoundType.WOOD.getBreakSound(), SoundCategory.BLOCKS, 1.4F, 0.5F);
        if (world instanceof WorldServer) { ((WorldServer) world).playSound(null, j.line[0], j.line[1], j.line[2], SoundEvents.ENTITY_ZOMBIE_ATTACK_DOOR_WOOD, SoundCategory.BLOCKS, 0.8F, 0.6F); }
    }

    private void free(Job j) { if (j.npc != null && j.npc.rwSiege == j) { j.npc.rwSiege = null; } j.npc = null; }

    private void end(Job j) {
        free(j);
        terrain.unlink(j.link);
        if (j.ladder != null) { Climbs.shake(world, j.key(), 0.1); j.ladder.setDead(); }
        if (j.owner.rwLadderUp) { j.owner.rwLadderUp = false; j.owner.updateClient = true; }
    }

    // ---- for those who move the men

    /** Where a man with a ladder goes: 0 he has none to raise, 1 in direction out[0], out[1], 2 he stands and raises it, looking there. */
    public static int guide(EntityNPCInterface npc, double[] out) {
        if (!(npc.rwSiege instanceof Job)) { return 0; }
        Job j = (Job) npc.rwSiege;
        double fx = j.line[0] - npc.posX, fz = j.line[2] - npc.posZ, d = Math.hypot(fx, fz);
        if (j.step == Step.RAISE) {
            // At the foot, on the outer side.
            out[0] = j.line[3] - j.line[0] + 1e-3; out[1] = j.line[5] - j.line[2];
            double l = Math.hypot(out[0], out[1]);
            out[0] /= l; out[1] /= l;
            return 2;
        }
        if (d < 2.5 || j.way == null || !j.way.ready()) { out[0] = fx / Math.max(0.01, d); out[1] = fz / Math.max(0.01, d); return 1; }
        MarchSteer.Body b = j.body;
        b.x = npc.posX; b.y = npc.posY; b.z = npc.posZ;
        if (!j.siege.steer.along(b, j.way)) { out[0] = fx / d; out[1] = fz / d; if (npc.ticksExisted % 40 == 0) { j.way = null; } return 1; }
        out[0] = j.siege.steer.ux; out[1] = j.siege.steer.uz;
        return 1;
    }

    /** Head of an enemy ladder near this place (x, y, z, how many climb it), for those who defend the wall; null when there is none. */
    public static double[] head(World world, double x, double y, double z, double reach, java.util.function.IntPredicate enemy) {
        List<Siege> all = ALL.get(world);
        if (all == null) { return null; }
        double[] out = null;
        double best = reach;
        for (Siege s : all) {
            if (!enemy.test(s.faction)) { continue; }
            for (Job j : s.jobs) {
                if (j.step != Step.UP && j.step != Step.RAISE || Math.abs(j.link.ty - y) > 2.5) { continue; }
                double d = Math.hypot(j.link.tx + 0.5 - x, j.link.tz + 0.5 - z);
                if (d < best) { best = d; out = new double[] {j.link.tx + 0.5, j.link.ty, j.link.tz + 0.5, j.step == Step.UP ? 1 : 0}; }
            }
        }
        return out;
    }

    /** A quarter of their ladders lie already: an army that loses all of them at once would only stand below the wall. */
    private boolean shaken() {
        int all = 0, lie = 0;
        for (Job j : jobs) { if (j.ladder != null) { all++; if (j.step != Step.UP) { lie++; } } }
        return lie >= Math.max(1, all / 4);
    }

    /** A man on the wall pushes an enemy ladder that stands before him over. */
    public static boolean topple(World world, double x, double y, double z, java.util.function.IntPredicate enemy) {
        List<Siege> all = ALL.get(world);
        if (all == null) { return false; }
        for (Siege s : all) {
            if (!enemy.test(s.faction)) { continue; }
            for (Job j : s.jobs) {
                if (j.step == Step.UP && s.now() - j.since > HELD && Math.abs(j.link.ty - y) < 1.3 && Math.hypot(j.link.tx + 0.5 - x, j.link.tz + 0.5 - z) < 1.9) {
                    // Men on it make it heavy.
                    int on = Climbs.on(world, j.key());
                    if (s.shaken() || on > 0 && world.rand.nextInt(1 + 2 * on) != 0) { return false; }
                    s.fall(j, s.now());
                    return true;
                }
            }
        }
        return false;
    }

    public static String status() {
        StringBuilder b = new StringBuilder();
        for (List<Siege> l : ALL.values()) {
            for (Siege s : l) {
                int[] n = new int[Step.values().length];
                for (Job j : s.jobs) { n[j.step.ordinal()]++; }
                b.append(" ladders faction=").append(s.faction).append(" go=").append(n[0]).append(" raise=").append(n[1]).append(" up=").append(n[2]).append(" down=").append(n[3]);
            }
        }
        return b.toString();
    }
}
