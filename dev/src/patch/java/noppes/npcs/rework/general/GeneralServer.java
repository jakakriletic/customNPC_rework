package noppes.npcs.rework.general;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import noppes.npcs.controllers.data.Faction;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.army.Army;
import noppes.npcs.rework.army.ArmyActor;
import noppes.npcs.rework.army.ArmyCommandService;
import noppes.npcs.rework.army.ArmyOrder;
import noppes.npcs.rework.battle.BattleNet;
import noppes.npcs.rework.battle.Battles;
import noppes.npcs.rework.dragon.EntityIceDragon;
import noppes.npcs.rework.formation.FormationMath;

/** M29: the picture for the general and the carrying out of his orders. Server thread only. Every right is asked at the moment of the order. */
public final class GeneralServer {
    static final double SEES = 176;
    // A tactical order changes the destination and stance, not the unit's normal march pace.
    private static final double MARCH_SPEED = 1.0;
    /** Units sent against the enemy until there is none left, by army key. */
    private static final Map<String, Hunt> HUNTS = new HashMap<String, Hunt>();
    /** Armies a person led, and when: nobody else (a dragon) gives them other orders meanwhile. */
    private static final Map<String, Long> LED = new HashMap<String, Long>();
    private static final int HOURS = 20 * 60 * 5;
    private int ticks;

    private static final class Hunt {
        UUID by; String unit; int dimension, still; double x, z; Entity prey; boolean only;
    }

    public static boolean led(String army, long now) {
        Long at = LED.get(Army.key(army));
        return at != null && now >= at && now - at < HOURS;
    }

    // ---- the picture

    static Picture look(EntityPlayerMP p) {
        MinecraftServer server = p.getServer();
        if (server == null || !ArmyCommandService.enabled()) { return null; }
        ArmyActor actor = ArmyCommandService.actorFor(server, p.getUniqueID());
        WorldServer w = p.getServerWorld();
        Picture v = new Picture();
        v.time = (int) w.getTotalWorldTime(); v.x = (int) p.posX; v.y = (int) p.posY; v.z = (int) p.posZ; v.operator = actor.operator();
        Map<String, Integer> units = new HashMap<String, Integer>(), total = new HashMap<String, Integer>();
        Map<Integer, Integer> sides = new HashMap<Integer, Integer>();
        List<EntityNPCInterface> samples = new ArrayList<EntityNPCInterface>();
        for (Army a : ArmyCommandService.list(server, actor)) {
            if (!ArmyCommandService.access(server, actor, a.name()).canCommand()) { continue; }
            Picture.Unit u = new Picture.Unit();
            u.name = a.name(); u.mine = true; u.hunts = HUNTS.containsKey(a.key());
            units.put(a.key(), v.units.size()); v.units.add(u);
        }
        int own = v.units.size();
        List<EntityNPCInterface> near = new ArrayList<EntityNPCInterface>();
        for (Entity e : w.loadedEntityList) {
            if (!(e instanceof EntityNPCInterface) || !e.isEntityAlive()) { continue; }
            EntityNPCInterface npc = (EntityNPCInterface) e;
            String key = Army.key(npc.getRwArmy());
            if (!key.isEmpty()) { total.merge(key, 1, Integer::sum); }
            double dx = npc.posX - p.posX, dz = npc.posZ - p.posZ;
            if (dx * dx + dz * dz > SEES * SEES || npc.isKilled() || v.men.size() >= Picture.MAX_MEN) { continue; }
            near.add(npc);
            Picture.Man m = new Picture.Man();
            if (!key.isEmpty()) {
                Integer u = units.get(key);
                if (u == null) { units.put(key, u = v.units.size()); v.units.add(new Picture.Unit()); }
                m.unit = u;
            }
            Faction f = npc.getFaction();
            Integer s = sides.get(f.id);
            if (s == null) {
                if (v.sides.size() >= 64) { continue; }
                Picture.Side side = new Picture.Side();
                side.id = f.id; side.name = f.name == null ? "" : f.name; side.color = f.color;
                sides.put(f.id, s = v.sides.size()); v.sides.add(side); samples.add(npc);
            }
            m.id = npc.getEntityId(); m.side = s; m.kind = Battles.kind(npc);
            m.health = Math.max(0, Math.min(7, (int) Math.ceil(7 * npc.getHealth() / Math.max(1, npc.getMaxHealth()))));
            m.fights = Battles.close(npc) || npc.hurtTime > 0 && npc.getRevengeTarget() != null; m.aloft = npc.rwAloft || npc instanceof EntityIceDragon && ((EntityIceDragon) npc).aloft();
            m.x = (float) npc.posX; m.y = (float) npc.posY; m.z = (float) npc.posZ;
            v.men.add(m);
        }
        for (int i = 0; i < samples.size(); i++) {
            for (int k = 0; k < samples.size(); k++) {
                if (i != k && (samples.get(i).faction.isAggressiveToNpc(samples.get(k)) || samples.get(k).faction.isAggressiveToNpc(samples.get(i)))) { v.sides.get(i).foes |= 1L << k; }
            }
        }
        for (int i = 0; i < own; i++) {
            Picture.Unit u = v.units.get(i);
            u.total = total.getOrDefault(Army.key(u.name), 0);
            ArmyOrder o = ArmyCommandService.order(server, u.name);
            if (o == null) { continue; }
            u.state = o.state.ordinal(); u.stance = o.stance == ArmyOrder.Stance.ENGAGE ? 1 : 0; u.formation = o.translate ? -1 : Formation.of(o.shape, o.files, u.total).ordinal(); u.files = o.files; u.yaw = (float) o.yaw;
            if (o.dimension != p.dimension) { continue; }
            u.way = new float[3 + 3 * o.via.size()];
            u.way[0] = (float) o.x; u.way[1] = (float) o.y; u.way[2] = (float) o.z;
            for (int k = 0; k < o.via.size(); k++) { for (int c = 0; c < 3; c++) { u.way[3 + 3 * k + c] = (float) o.via.get(k)[c]; } }
        }
        Sight.widen(p, near);
        return v;
    }

    static void gone(EntityPlayerMP p) { Sight.close(p); }

    // ---- orders

    /** "Garda-2" is a part of "Garda". */
    private static String stem(String unit) { return unit.replaceAll("-\\d+$", ""); }

    private static final class Part { String unit; List<EntityNPCInterface> men; Order.Group g; }

    static String give(EntityPlayerMP p, Order o) {
        MinecraftServer server = p.getServer();
        if (server == null || !ArmyCommandService.enabled()) { return "armies are switched off on this server"; }
        ArmyActor actor = ArmyCommandService.actorFor(server, p.getUniqueID());
        if (o.what == Order.Do.RECRUIT) { return recruit(p, actor, o); }
        if (o.what == Order.Do.DUTY) { return duty(server, actor, o); }
        // Who is meant: whole units as they are, some men of a unit become a unit of their own first.
        List<Part> parts = new ArrayList<Part>();
        String trouble = null;
        for (Order.Group g : o.groups) {
            if (!ArmyCommandService.access(server, actor, g.unit).canCommand()) { trouble = g.unit + " does not listen to you"; continue; }
            Part part = new Part();
            part.g = g; part.unit = g.unit; part.men = ArmyCommandService.members(server, g.unit);
            if (g.men != null) {
                Set<Integer> ids = new HashSet<Integer>();
                for (int id : g.men) { ids.add(id); }
                int all = part.men.size();
                part.men.removeIf(n -> !ids.contains(n.getEntityId()));
                if (part.men.isEmpty()) { continue; }
                if (part.men.size() < all && o.what != Order.Do.MERGE) {
                    ArmyCommandService.Reply r = ArmyCommandService.split(server, actor, g.unit, part.men);
                    if (!r.ok) { trouble = r.words(); continue; }
                    part.unit = r.words();
                }
            }
            if (part.men.isEmpty()) { continue; }
            parts.add(part);
        }
        if (parts.isEmpty()) { return trouble == null ? "nobody there any more" : trouble; }
        long now = server.getWorld(0).getTotalWorldTime();
        int men = 0;
        for (Part part : parts) { LED.put(Army.key(part.unit), now); men += part.men.size(); if (o.what != Order.Do.CHARGE && o.what != Order.Do.ATTACK) { HUNTS.remove(Army.key(part.unit)); } }
        String who = parts.size() == 1 ? parts.get(0).unit : parts.size() + " units";
        switch (o.what) {
            case MOVE: {
                boolean translate = (o.flags & Order.TRANSLATE) != 0;
                Formation f = Formation.of(o.formation);
                int went = 0;
                for (Part part : parts) {
                    Order.Group g = part.g;
                    if (!near(p, g.x, g.z)) { trouble = "too far away"; continue; }
                    boolean then = (o.flags & Order.THEN) != 0;
                    String r = move(server, actor, part, p.dimension, g.x, g.y, g.z, translate ? "translate" : f.word(), g.yaw, g.files, (o.flags & Order.QUIET) != 0 ? "PASSIVE" : "ENGAGE", then, p);
                    if (r == null) { went++; } else { trouble = r; }
                }
                sweep(server, actor);
                return went == 0 ? String.valueOf(trouble) : who + ": " + (translate ? "straight march" : f.title.toLowerCase(java.util.Locale.ROOT)) + ", " + men + " men";
            }
            case CHARGE: case ATTACK: {
                Entity prey = o.what == Order.Do.ATTACK ? p.world.getEntityByID(o.target) : null;
                int went = 0;
                for (Part part : parts) {
                    Hunt h = new Hunt();
                    h.by = p.getUniqueID(); h.unit = part.unit; h.dimension = p.dimension; h.prey = prey; h.only = prey != null;
                    String r = chase(server, h, part.men);
                    if (r == null) { HUNTS.put(Army.key(part.unit), h); went++; } else { trouble = r; }
                }
                if (went > 0) { Vec3d c = centre(parts.get(0).men); BattleNet.sound(p.world, BattleNet.CHARGE, c.x, c.y, c.z); }
                return went == 0 ? String.valueOf(trouble) : who + (o.what == Order.Do.ATTACK && prey != null ? " attack " + prey.getName() : " charge") + ", " + men + " men";
            }
            case HOLD:
                for (Part part : parts) {
                    Vec3d c = centre(part.men);
                    ArmyOrder old = ArmyCommandService.order(server, part.unit);
                    List<EntityLivingBase> foes = foes(part.men, 90);
                    double yaw = !foes.isEmpty() ? towards(c, foes) : old != null && !Double.isNaN(old.yaw) ? old.yaw : part.men.get(0).rotationYaw;
                    Formation f = old == null ? Formation.LINE : Formation.of(old.shape, old.files, part.men.size());
                    int files = old != null && old.files > 0 ? old.files : f.files(part.men.size());
                    String r = move(server, actor, part, p.dimension, c.x, c.y, c.z, f.word(), yaw, files, foes(part.men, 14).isEmpty() ? "PASSIVE" : "ENGAGE", false, p);
                    if (r != null) { trouble = r; }
                }
                return who + " hold this ground";
            case RETREAT:
                for (Part part : parts) {
                    Vec3d c = centre(part.men);
                    List<EntityLivingBase> foes = foes(part.men, 90);
                    double yaw = foes.isEmpty() ? part.men.get(0).rotationYaw : towards(c, foes), far = foes.isEmpty() ? 24 : 48;
                    for (EntityNPCInterface n : part.men) { Battles.leave(n); n.setAttackTarget(null); n.setRevengeTarget(null); }
                    double x = c.x - FormationMath.forwardX(yaw) * far, z = c.z - FormationMath.forwardZ(yaw) * far;
                    ArmyOrder old = ArmyCommandService.order(server, part.unit);
                    Formation f = old == null ? Formation.LINE : Formation.of(old.shape, old.files, part.men.size());
                    String r = move(server, actor, part, p.dimension, x, ground(p.getServerWorld(), x, z, c.y), z, f.word(), yaw, f.files(part.men.size()), "PASSIVE", false, p);
                    if (r != null) { trouble = r; }
                }
                { Vec3d c = centre(parts.get(0).men); BattleNet.sound(p.world, BattleNet.RETREAT, c.x, c.y, c.z); }
                return who + " fall back";
            case MERGE: {
                // Into the greatest of them; its own parts go home to it.
                Map<String, Integer> of = new HashMap<String, Integer>();
                for (Part part : parts) { of.merge(stem(part.unit), part.men.size(), Integer::sum); }
                String into = null;
                for (Part part : parts) {
                    int d = into == null ? 1 : of.get(stem(part.unit)) - of.get(stem(into));
                    if (d > 0 || d == 0 && part.unit.length() < into.length()) { into = part.unit; }
                }
                int came = 0;
                for (Part part : parts) { if (!part.unit.equals(into) && ArmyCommandService.assign(server, actor, part.men, into).ok) { came += part.men.size(); } }
                sweep(server, actor);
                return came + " men join " + into;
            }
            default: return who + " formed, " + men + " men";
        }
    }

    /** M31: they stay in their unit and in their place, only what they are changes. */
    private static String duty(MinecraftServer server, ArmyActor actor, Order o) {
        List<EntityNPCInterface> men = new ArrayList<EntityNPCInterface>();
        for (Order.Group g : o.groups) {
            if (!ArmyCommandService.access(server, actor, g.unit).canCommand()) { continue; }
            List<EntityNPCInterface> all = ArmyCommandService.members(server, g.unit);
            if (g.men != null) { Set<Integer> ids = new HashSet<Integer>(); for (int id : g.men) { ids.add(id); } all.removeIf(n -> !ids.contains(n.getEntityId())); }
            men.addAll(all);
        }
        return ArmyCommandService.duty(actor, server, men, noppes.npcs.rework.battle.Duty.of(o.target), o.look.equals("-") ? null : o.look).words();
    }

    private static String recruit(EntityPlayerMP p, ArmyActor actor, Order o) {
        if (!actor.operator()) { return "only an operator can take NPCs into an army"; }
        List<EntityNPCInterface> men = new ArrayList<EntityNPCInterface>();
        for (Order.Group g : o.groups) {
            if (g.men == null) { continue; }
            for (int id : g.men) {
                Entity e = p.world.getEntityByID(id);
                if (e instanceof EntityNPCInterface && e.isEntityAlive() && ((EntityNPCInterface) e).getRwArmy().isEmpty() && near(p, e.posX, e.posZ)) { men.add((EntityNPCInterface) e); }
            }
        }
        if (men.isEmpty()) { return "nobody without an army there"; }
        MinecraftServer server = p.getServer();
        Faction f = men.get(0).getFaction();
        String base = (f.name == null ? "" : f.name).replaceAll("[^A-Za-z0-9_]", "");
        if (base.isEmpty()) { base = "Unit"; }
        if (base.length() > 26) { base = base.substring(0, 26); }
        for (int i = 1; i < 200; i++) {
            String name = base + "_" + i;
            if (ArmyCommandService.get(server, name) != null) { continue; }
            ArmyCommandService.Reply r = ArmyCommandService.create(server, actor, name, "uuid:" + p.getUniqueID());
            if (r.ok) { r = ArmyCommandService.assign(server, actor, men, name); }
            return r.ok ? men.size() + " men now serve as " + name : r.words();
        }
        return "no free name for a new unit";
    }

    /** Null when they go, otherwise why not. A dragon of the unit flies there by himself. */
    private static String move(MinecraftServer server, ArmyActor actor, Part part, int dimension, double x, double y, double z, String shape, double yaw, int files, String stance, boolean then, EntityPlayerMP by) {
        boolean dragon = dragons(part.men, false, new Vec3d(x, y, z), by);
        ArmyCommandService.Reply r = ArmyCommandService.submitMove(server, actor, part.unit, dimension, x, Math.max(16 * noppes.npcs.rework.core.Floor.section(), Math.min(255, y)), z, shape, MARCH_SPEED, stance, yaw, files > 0 ? -files : 0, then);
        return r.ok || dragon ? null : r.words();
    }

    private static boolean dragons(List<EntityNPCInterface> men, boolean attack, Vec3d at, EntityPlayerMP by) {
        boolean any = false;
        for (EntityNPCInterface n : men) { if (n instanceof EntityIceDragon && !((EntityIceDragon) n).lesser()) { ((EntityIceDragon) n).mind.command(attack, at, by); any = true; } }
        return any;
    }

    private static boolean near(EntityPlayerMP p, double x, double z) { return Math.hypot(x - p.posX, z - p.posZ) <= 256; }

    private static Vec3d centre(List<EntityNPCInterface> men) {
        double x = 0, y = 0, z = 0;
        for (EntityNPCInterface n : men) { x += n.posX; y += n.getLowestRidingEntity().posY; z += n.posZ; }
        int k = Math.max(1, men.size());
        // The man nearest to the middle stands on real ground; the middle itself may be a pond or a roof.
        Vec3d c = new Vec3d(x / k, y / k, z / k), best = c;
        double d = Double.MAX_VALUE;
        for (EntityNPCInterface n : men) { double q = n.getDistanceSq(c.x, n.posY, c.z); if (!n.rwAloft && q < d) { d = q; best = new Vec3d(c.x, n.getLowestRidingEntity().posY, c.z); } }
        return best;
    }

    private static double ground(WorldServer w, double x, double z, double y) {
        net.minecraft.util.math.BlockPos at = new net.minecraft.util.math.BlockPos(x, y, z);
        return w.isBlockLoaded(at) ? Math.max(1, w.getTopSolidOrLiquidBlock(at).getY()) : y;
    }

    private static double towards(Vec3d c, List<EntityLivingBase> foes) {
        double x = 0, z = 0;
        for (EntityLivingBase f : foes) { x += f.posX; z += f.posZ; }
        double yaw = FormationMath.yawOf(x / foes.size() - c.x, z / foes.size() - c.z);
        return Double.isNaN(yaw) ? 0 : yaw;
    }

    /** Enemies of these men within so many blocks of their middle, the nearest first. */
    private static List<EntityLivingBase> foes(List<EntityNPCInterface> men, double r) {
        List<EntityLivingBase> out = new ArrayList<EntityLivingBase>();
        if (men.isEmpty()) { return out; }
        final Vec3d c = centre(men);
        EntityNPCInterface one = men.get(0);
        for (Entity e : one.world.loadedEntityList) {
            if (!(e instanceof EntityNPCInterface) || !e.isEntityAlive() || ((EntityNPCInterface) e).isKilled()) { continue; }
            EntityNPCInterface n = (EntityNPCInterface) e;
            double dx = n.posX - c.x, dz = n.posZ - c.z;
            if (dx * dx + dz * dz <= r * r && Math.abs(n.posY - c.y) < 60 && (one.faction.isAggressiveToNpc(n) || n.faction.isAggressiveToNpc(one) && !n.getRwArmy().isEmpty())) { out.add(n); }
        }
        out.sort((a, b) -> Double.compare(a.getDistanceSq(c.x, c.y, c.z), b.getDistanceSq(c.x, c.y, c.z)));
        return out;
    }

    private static void sweep(MinecraftServer server, ArmyActor actor) { ArmyCommandService.sweep(server, actor); }

    // ---- the chase

    private static final String NOBODY = "no enemy in sight";

    /** Sends them after their prey, or the nearest enemy when it is gone. Null when they go, otherwise why not. */
    private static String chase(MinecraftServer server, Hunt h, List<EntityNPCInterface> men) {
        if (men.isEmpty()) { return "nobody there any more"; }
        if (h.prey == null || !h.prey.isEntityAlive() || h.prey.world != men.get(0).world) {
            List<EntityLivingBase> foes = foes(men, h.only ? 40 : SEES);
            if (foes.isEmpty()) { return NOBODY; }
            // Not one straggler but the crowd: the middle of the nearest few.
            h.prey = foes.get(Math.min(foes.size() - 1, foes.size() / 8));
            h.only = false;
        }
        ArmyActor actor = ArmyCommandService.actorFor(server, h.by);
        Vec3d c = centre(men);
        Part part = new Part(); part.unit = h.unit; part.men = men;
        h.x = h.prey.posX; h.z = h.prey.posZ;
        double y = h.prey instanceof EntityNPCInterface && ((EntityNPCInterface) h.prey).rwAloft || h.prey instanceof EntityIceDragon ? ground((WorldServer) h.prey.world, h.x, h.z, h.prey.posY) : h.prey.getLowestRidingEntity().posY;
        double yaw = FormationMath.yawOf(h.x - c.x, h.z - c.z);
        boolean dragon = dragons(men, true, new Vec3d(h.x, y, h.z), null);
        ArmyOrder old = ArmyCommandService.order(server, h.unit);
        Formation f = old == null ? Formation.LINE : Formation.of(old.shape, old.files, men.size());
        ArmyCommandService.Reply r = ArmyCommandService.submitMove(server, actor, h.unit, h.dimension, h.x, Math.max(16 * noppes.npcs.rework.core.Floor.section(), Math.min(255, y)), h.z, f.word(), MARCH_SPEED, "ENGAGE", Double.isNaN(yaw) ? 0 : yaw, -Math.max(1, f.files(men.size())), false);
        return r.ok || dragon ? null : r.words();
    }

    @SubscribeEvent public void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) { return; }
        ticks++;
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (server == null) { return; }
        if (ticks % 20 == 0) { Sight.tick(server); }
        if (HUNTS.isEmpty() || ticks % 20 != 7) { return; }
        for (Iterator<Map.Entry<String, Hunt>> i = new LinkedHashMap<String, Hunt>(HUNTS).entrySet().iterator(); i.hasNext();) {
            Map.Entry<String, Hunt> x = i.next();
            Hunt h = x.getValue();
            ArmyOrder o = ArmyCommandService.order(server, h.unit);
            List<EntityNPCInterface> men = ArmyCommandService.members(server, h.unit);
            men.removeIf(n -> n.dimension != h.dimension);
            boolean dragon = false;
            for (EntityNPCInterface n : men) { dragon |= n instanceof EntityIceDragon; }
            // Somebody told them something else, or they are gone.
            if (men.isEmpty() || !dragon && (o == null || Math.abs(o.x - h.x) > 0.01 || Math.abs(o.z - h.z) > 0.01 || o.stance != ArmyOrder.Stance.ENGAGE || o.state == ArmyOrder.State.CANCELLED) || DimensionManager.getWorld(h.dimension) == null) { HUNTS.remove(x.getKey()); continue; }
            int fighting = 0;
            for (EntityNPCInterface n : men) { if (Battles.fights(n)) { fighting++; } }
            boolean moved = h.prey == null || !h.prey.isEntityAlive() || Math.hypot(h.prey.posX - h.x, h.prey.posZ - h.z) > 7;
            h.still = o != null && !o.active() && fighting == 0 ? h.still + 1 : 0;
            if (!moved && h.still < 3 || fighting * 2 > men.size()) { continue; }
            if (h.still >= 3) { h.prey = null; h.still = 0; }
            String r = chase(server, h, men);
            if (r != null) {
                HUNTS.remove(x.getKey());
                GeneralNet.words(server.getPlayerList().getPlayerByUUID(h.by), h.unit + ": " + (r == NOBODY ? "no enemy left, the field is ours" : r));
            }
        }
    }

    @SubscribeEvent public void out(FMLNetworkEvent.ServerDisconnectionFromClientEvent e) { Sight.stale = true; }

    public static void clear() { HUNTS.clear(); LED.clear(); Sight.clear(); }

    /**
     * The general sees his men as far as the ground is loaded, not only 64 blocks round his body: while he is up, the NPCs round him are told to
     * his client from farther away. Afterwards everything is as it was.
     */
    private static final class Sight {
        private static final int FAR = 160;
        private static final Map<UUID, Long> UP = new HashMap<UUID, Long>();
        private static final Map<net.minecraft.entity.EntityTrackerEntry, Integer> WIDE = new IdentityHashMap<net.minecraft.entity.EntityTrackerEntry, Integer>();
        private static java.lang.reflect.Field table, range;
        private static boolean broken, stale;

        static void widen(EntityPlayerMP p, List<EntityNPCInterface> men) {
            UP.put(p.getUniqueID(), p.getServer().getWorld(0).getTotalWorldTime());
            if (broken) { return; }
            try {
                if (table == null) {
                    table = net.minecraftforge.fml.relauncher.ReflectionHelper.findField(net.minecraft.entity.EntityTracker.class, "trackedEntityHashTable", "field_72794_c");
                    range = net.minecraftforge.fml.relauncher.ReflectionHelper.findField(net.minecraft.entity.EntityTrackerEntry.class, "range", "field_73130_b");
                }
                net.minecraft.util.IntHashMap<?> all = (net.minecraft.util.IntHashMap<?>) table.get(p.getServerWorld().getEntityTracker());
                for (EntityNPCInterface n : men) {
                    one(p, (net.minecraft.entity.EntityTrackerEntry) all.lookup(n.getEntityId()));
                    Entity v = n.getRidingEntity();
                    if (v != null) { one(p, (net.minecraft.entity.EntityTrackerEntry) all.lookup(v.getEntityId())); }
                }
            } catch (ReflectiveOperationException | RuntimeException x) { broken = true; noppes.npcs.LogWriter.error("RWGENERAL sight", x instanceof Exception ? (Exception) x : new Exception(x)); }
        }

        private static void one(EntityPlayerMP p, net.minecraft.entity.EntityTrackerEntry t) throws IllegalAccessException {
            if (t == null) { return; }
            int r = range.getInt(t);
            if (r < FAR) { WIDE.put(t, r); range.setInt(t, FAR); }
            t.updatePlayerEntity(p);
        }

        static void close(EntityPlayerMP p) { UP.remove(p.getUniqueID()); stale = true; }

        static void tick(MinecraftServer server) {
            long now = server.getWorld(0).getTotalWorldTime();
            if (UP.values().removeIf(at -> now - at > 60 || now < at)) { stale = true; }
            if (!UP.isEmpty() || WIDE.isEmpty() || !stale) { return; }
            stale = false;
            for (Map.Entry<net.minecraft.entity.EntityTrackerEntry, Integer> x : WIDE.entrySet()) {
                try { range.setInt(x.getKey(), x.getValue()); } catch (IllegalAccessException y) { broken = true; }
                Entity e = x.getKey().getTrackedEntity();
                if (e != null && !e.isDead && e.world instanceof WorldServer) { x.getKey().updatePlayerEntities(e.world.playerEntities); }
            }
            WIDE.clear();
        }

        static void clear() { UP.clear(); WIDE.clear(); stale = false; }
    }
}
