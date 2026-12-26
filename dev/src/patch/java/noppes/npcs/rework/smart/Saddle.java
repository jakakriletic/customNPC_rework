package noppes.npcs.rework.smart;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityLlama;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.WorldServer;
import net.minecraft.world.World;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.mount.CloneMounts;
import si.ladja.npcbaritone.core.api.pathing.goals.Goal;

/**
 * M22.1: a horse under him. He catches and breaks one in if he has a saddle, or gets his own as a man of the cavalry; long ways he rides, he comes at the
 * enemy at a gallop, past him and round again, and gets off where a horse cannot go. The horse itself is the game's: he holds the keys a player would.
 */
final class Saddle {
    /** Farther than this he does not walk if he has a horse. */
    private static final double FAR = 40;
    private static final boolean TRACE = Boolean.getBoolean("rwsmart.trace");

    private final Mind m;
    private final EntityNPCInterface npc;
    private UUID id;
    private boolean issued;
    /** M22.2: he fights on foot today; he stays in the saddle also where he only waits. */
    boolean foot, stay;

    Saddle(Mind m) { this.m = m; this.npc = m.npc; }

    void save(NBTTagCompound c) { if (id != null) { c.setString("Horse", id.toString()); c.setBoolean("HorseIssued", issued); } }
    void load(NBTTagCompound c) { id = null; try { if (c.hasKey("Horse")) { id = UUID.fromString(c.getString("Horse")); issued = c.getBoolean("HorseIssued"); } } catch (IllegalArgumentException none) { id = null; } }

    // ---- his horse

    /** The horse he sits on, or null. */
    AbstractHorse mount() { Entity e = npc.getRidingEntity(); return e instanceof AbstractHorse && e.isEntityAlive() ? (AbstractHorse) e : null; }
    boolean mounted() { return mount() != null; }

    private AbstractHorse own;
    /** Whether the world still knows it: a horse whose land went to sleep is a copy that never moves again, and whoever sits on it does not either. */
    static boolean real(Entity e) { return !(e.world instanceof WorldServer) || ((WorldServer) e.world).getEntityFromUuid(e.getUniqueID()) == e; }
    /** His own horse, if it is somewhere about. */
    private AbstractHorse own() {
        if (own != null && own.isEntityAlive() && !own.isDead && own.world == npc.world && own.getUniqueID().equals(id) && real(own)) { return own; }
        own = null;
        if (id == null || !(npc.world instanceof WorldServer) || npc.ticksExisted % 10 != 0) { return null; }
        Entity e = ((WorldServer) npc.world).getEntityFromUuid(id);
        if (e instanceof AbstractHorse && e.isEntityAlive()) { own = (AbstractHorse) e; missing = 0; }
        else if (m.team.war.fleet.any()) { missing = 0; }
        else if ((missing += 10) > 1200) { id = null; missing = 0; }
        return own;
    }
    private int missing;

    private void mine(AbstractHorse h) { id = h.getUniqueID(); own = h; issued = false; missing = 0; Teams.dirty(); }

    /** A man of the cavalry is given a horse, saddled and in armour; it goes the way of the horses of clone riders when he falls. */
    private AbstractHorse issue() {
        BlockPos p = spot(4);
        if (p == null) { return null; }
        EntityHorse h = new EntityHorse(npc.world);
        java.util.Random r = npc.getRNG();
        h.setHorseVariant(r.nextInt(7) | r.nextInt(5) << 8);
        h.setHorseTamed(true);
        h.setOwnerUniqueId(npc.getUniqueID());
        h.enablePersistence();
        h.addTag(CloneMounts.TAG);
        int skill = m.role().skill;
        h.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(22 + skill * 3);
        h.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.24 + skill * 0.02 + r.nextDouble() * 0.02);
        h.getEntityAttribute(JUMP).setBaseValue(0.72);
        h.setHealth(h.getMaxHealth());
        h.replaceItemInInventory(400, new ItemStack(Items.SADDLE));
        h.replaceItemInInventory(401, new ItemStack(skill > 2 ? Items.DIAMOND_HORSE_ARMOR : skill > 1 ? Items.IRON_HORSE_ARMOR : Items.GOLDEN_HORSE_ARMOR));
        h.setLocationAndAngles(p.getX(), p.getY(), p.getZ(), npc.rotationYaw, 0);
        if (!npc.world.spawnEntity(h)) { return null; }
        mine(h);
        issued = true;
        return h;
    }
    private static final net.minecraft.entity.ai.attributes.IAttribute JUMP = net.minecraftforge.fml.relauncher.ReflectionHelper.getPrivateValue(AbstractHorse.class, null, "JUMP_STRENGTH", "field_110271_bv");

    /** Room for a horse near him, rather behind his back. */
    private BlockPos spot(int r) {
        Ride ride = new Ride(npc.world, false);
        double back = Math.toRadians(npc.rotationYaw - 90);
        for (int i = 0; i < 24; i++) {
            double a = back + (i % 2 == 0 ? 1 : -1) * (i / 2 % 6) * 0.5, d = r - i / 12;
            int x = (int) Math.round(npc.posX + Math.cos(a) * d), z = (int) Math.round(npc.posZ + Math.sin(a) * d), y = ride.level(x, MathHelper.floor(npc.posY + 0.1), z);
            if (y >= 0 && npc.world.getBlockState(new BlockPos(x, y, z)).getMaterial() != Material.WATER && Math.abs(y - npc.posY) < 4) { return new BlockPos(x, y, z); }
        }
        return null;
    }

    /** Under the sky, or under nothing but trees. */
    private boolean outside() { return npc.world.provider.isSurfaceWorld() && npc.posY > Places.surface(npc.world, MathHelper.floor(npc.posX), MathHelper.floor(npc.posZ)).getY() - 2.5; }

    boolean has() { return id != null; }
    /** His horse, whether he sits on it or not. */
    AbstractHorse horse() {
        AbstractHorse h = mount();
        if (h != null) { return h; }
        if (own != null && own.isEntityAlive() && !own.isDead && own.world == npc.world && own.getUniqueID().equals(id) && real(own)) { return own; }
        Entity e = id == null || !(npc.world instanceof WorldServer) ? null : ((WorldServer) npc.world).getEntityFromUuid(id);
        return e instanceof AbstractHorse && e.isEntityAlive() ? (AbstractHorse) e : null;
    }
    /** Before the ships: a man of the cavalry has his horse by him, for it goes on board too. */
    void ready() {
        if (id == null && m.role().cavalry && outside()) { issue(); }
        AbstractHorse h = horse();
        if (h != null && h != mount() && h.getDistanceSq(npc) > 24 * 24) { bring(h); }
    }
    /** Into the saddle, if the horse is this near. */
    void seat(double r) {
        AbstractHorse h = mounted() || id == null || npc.ticksExisted < notBefore ? null : own();
        if (h == null || h.isBeingRidden() || h.isRiding() || !h.isHorseSaddled() || h.getDistanceSq(npc) > r * r) { return; }
        if (h.getDistanceSq(npc) < 4 * 4) { up(h); } else { call(h); }
    }

    private int called, near, notBefore, sat;

    /** The horse comes when he whistles. */
    private void call(AbstractHorse h) {
        double d = h.getDistanceSq(npc);
        if (npc.ticksExisted - called > 200) { near = npc.ticksExisted; if (d < 60 * 60) { npc.world.playSound(null, npc.posX, npc.posY, npc.posZ, SoundEvents.ENTITY_HORSE_AMBIENT, net.minecraft.util.SoundCategory.NEUTRAL, 0.8F, 1.3F); } }
        called = npc.ticksExisted;
        h.detachHome();
        if (npc.ticksExisted % 10 == 0) { h.getNavigator().tryMoveToEntityLiving(npc, 1.8); }
        if (npc.ticksExisted - near > 140 || d > 48 * 48 && npc.ticksExisted - near > 40) { near = npc.ticksExisted; bring(h); }
    }
    /** As a wolf does: he turns up behind his master. */
    private void bring(AbstractHorse h) {
        if (h.isBeingRidden() || h.isRiding() || m.team.war.fleet.busy() || m.team.war.fleet.any() && h.getDistanceSq(npc) > 120 * 120) { return; }
        BlockPos p = spot(5);
        if (p != null) { h.getNavigator().clearPath(); h.setPositionAndUpdate(p.getX(), p.getY(), p.getZ()); h.fallDistance = 0; }
    }

    private boolean up(AbstractHorse h) {
        if (h.isBeingRidden() || npc.isInWater() && !npc.onGround) { return false; }
        m.body.halt();
        m.hands.guard(false);
        m.hands.draw = 0;
        h.getNavigator().clearPath();
        if (!npc.startRiding(h)) { return false; }
        yaw = npc.rotationYaw;
        side = npc.getRNG().nextBoolean() ? 1 : -1;
        way.clear();
        step = 0;
        asked = sat = npc.ticksExisted;
        if (TRACE) { LogWriter.info("RWTRACE RIDE " + npc.getName() + " up at " + new BlockPos(npc)); }
        return true;
    }

    void down(String why) {
        AbstractHorse h = mount();
        if (h == null) { return; }
        npc.dismountRidingEntity();
        npc.setSprinting(false);
        ahead = 0;
        way.clear();
        h.setHomePosAndDistance(new BlockPos(h), 6);
        if (TRACE) { LogWriter.info("RWTRACE RIDE " + npc.getName() + " down at " + new BlockPos(npc) + ": " + why); }
    }

    // ---- every tick

    private int asked;
    /** What dies with him: the horse he sat on a moment ago. */
    private AbstractHorse last;
    private int lastAt;

    /** Before anything else is thought of. */
    void tick() {
        if (npc.isRiding() && !real(npc.getRidingEntity())) { npc.dismountRidingEntity(); own = null; }
        AbstractHorse h = mount();
        ahead = 0;
        if (h != null) {
            last = h;
            lastAt = npc.ticksExisted;
            if (!h.isTame()) { breakIn(h); return; }
            // Nobody wanted to ride for a while: he has work to do.
            if (stay) { asked = npc.ticksExisted; } else if (npc.ticksExisted - asked > (npc.isHandActive() ? 200 : 60)) { down("nothing to ride for"); }
            else if (h.isInLava() || h.isBurning() && h.getHealth() < 8) { notBefore = npc.ticksExisted + 200; down("fire"); }
            return;
        }
        if (m.role().cavalry && id == null && npc.ticksExisted % 40 == 0 && !m.team.war.fleet.any() && npc.onGround && !m.fight.busy() && !m.deck.aboard() && outside()) { issue(); }
        if (npc.ticksExisted % 40 != 7) { return; }
        if (m.role().cavalry && npc.ticksExisted % 400 == 7) { sweep(); }
        AbstractHorse o = own();
        if (o == null || o.isBeingRidden() || npc.ticksExisted - called < 60 || m.team.war.fleet.busy()) { return; }
        // It grazes where he works.
        double d = o.getDistanceSq(npc);
        if (d < 14 * 14) { o.setHomePosAndDistance(new BlockPos(npc), 10); }
        else if (outside() && !m.deck.aboard() && !npc.isInWater()) { if (d > 40 * 40) { bring(o); } else { o.detachHome(); o.getNavigator().tryMoveToEntityLiving(npc, 1.5); } }
    }

    /** He fell. His horse falls with him if he rode it, as with all riders. */
    void died() {
        AbstractHorse h = last;
        last = null;
        if (h == null || npc.ticksExisted - lastAt > 5) { return; }
        if (h.isEntityAlive()) { h.onKillCommand(); }
        id = null;
        own = null;
    }

    /** He is taken out of the world: what he was given goes too. */
    void release() { AbstractHorse h = own(); if (h == null && id != null) { npc.ticksExisted -= npc.ticksExisted % 10; h = own(); } if (h != null && h.getTags().contains(CloneMounts.TAG)) { npc.dismountRidingEntity(); h.setDead(); } id = null; }

    /** Horses he was given once and lost sight of. */
    private void sweep() { for (AbstractHorse h : npc.world.getEntitiesWithinAABB(AbstractHorse.class, npc.getEntityBoundingBox().grow(32, 16, 32))) { if (!h.isBeingRidden() && h.getTags().contains(CloneMounts.TAG) && npc.getUniqueID().equals(h.getOwnerUniqueId()) && !h.getUniqueID().equals(id)) { h.setDead(); } } }

    // ---- breaking in

    private int throwAt;
    private AbstractHorse wild;
    private int wildUntil, nextWild;

    private void breakIn(AbstractHorse h) {
        asked = npc.ticksExisted;
        if (throwAt < npc.ticksExisted - 100) { throwAt = npc.ticksExisted + 20 + npc.getRNG().nextInt(40); }
        if (npc.ticksExisted < throwAt) { return; }
        throwAt = 0;
        if (npc.getRNG().nextInt(Math.max(1, h.getMaxTemper())) < h.getTemper() + 5) {
            h.setHorseTamed(true);
            h.setOwnerUniqueId(npc.getUniqueID());
            h.enablePersistence();
            npc.world.setEntityState(h, (byte) 7);
            saddle(h);
            mine(h);
            wild = null;
            m.team.report(npc.getName(), "ukrotil sem konja");
            return;
        }
        h.increaseTemper(5);
        npc.dismountRidingEntity();
        h.makeMad();
        npc.world.setEntityState(h, (byte) 6);
    }

    private void saddle(AbstractHorse h) {
        if (h.isHorseSaddled()) { return; }
        ItemStack s = m.pack.takeOne(i -> i.getItem() == Items.SADDLE);
        if (s.isEmpty()) { return; }
        h.replaceItemInInventory(400, s);
        npc.world.playSound(null, h.posX, h.posY, h.posZ, SoundEvents.ENTITY_HORSE_SADDLE, net.minecraft.util.SoundCategory.NEUTRAL, 0.5F, 1);
        ItemStack a = h instanceof EntityHorse ? m.pack.takeOne(i -> net.minecraft.entity.passive.HorseArmorType.isHorseArmor(i.getItem())) : ItemStack.EMPTY;
        if (!a.isEmpty()) { h.replaceItemInInventory(401, a); }
    }

    /** A horse nobody owns, for whoever carries a saddle. True while he is after it. */
    private boolean hunt() {
        if (wild != null && (!wild.isEntityAlive() || wild.isBeingRidden() && wild.getControllingPassenger() != npc || wild.isTame() || npc.ticksExisted > wildUntil)) { wild = null; nextWild = npc.ticksExisted + 400; }
        if (wild == null) {
            if (id != null || npc.ticksExisted < nextWild || !m.pack.has(s -> s.getItem() == Items.SADDLE)) { return false; }
            nextWild = npc.ticksExisted + 200;
            double low = 1e9;
            for (AbstractHorse h : npc.world.getEntitiesWithinAABB(AbstractHorse.class, npc.getEntityBoundingBox().grow(48, 16, 48))) {
                if (h.isTame() || h.isChild() || h instanceof EntityLlama || h.isBeingRidden() || h.isInWater()) { continue; }
                boolean taken = false;
                for (Mind o : m.team.live) { taken |= o != m && o.saddle.wild == h; }
                if (!taken && h.getDistanceSq(npc) < low) { low = h.getDistanceSq(npc); wild = h; }
            }
            if (wild == null) { return false; }
            wildUntil = npc.ticksExisted + 2400;
        }
        if (npc.getDistanceSq(wild) < 9) { if (npc.ticksExisted % 10 == 0) { up(wild); } return true; }
        if (m.body.foot("horse" + new BlockPos(wild).toLong(), new BlockPos(wild), 2) == Body.Way.FAILED) { wild = null; nextWild = npc.ticksExisted + 600; return false; }
        return true;
    }

    // ---- riding somewhere

    private final List<Ride.Spot> way = new ArrayList<Ride.Spot>();
    private final List<int[]> dead = new ArrayList<int[]>();
    private String want = "";
    private int step, stuckAt, fails, planned;
    private boolean whole;
    private double least;
    private static long planTick;
    private static int plans;

    /** A walk somebody asked for: null = on foot, or not yet. */
    Body.Way ride(String key, Goal goal, double tx, double tz, double r) {
        if (Double.isNaN(tx)) { if (mounted()) { down("on foot from here"); } return null; }
        AbstractHorse h = mount();
        double dx = tx - npc.posX, dz = tz - npc.posZ, d = Math.sqrt(dx * dx + dz * dz);
        if (h == null) {
            if (foot || d < (npc.ticksExisted - called < 100 ? 16 : FAR) || npc.ticksExisted < notBefore || npc.isInWater() || m.deck.aboard()) { return null; }
            if (id == null && wild == null && (npc.ticksExisted < nextWild || !m.pack.has(s -> s.getItem() == Items.SADDLE)) || !outside()) { return null; }
            if (id == null) { return hunt() ? Body.Way.MOVING : null; }
            h = own();
            if (h == null || h.isBeingRidden()) { return null; }
            if (h.getHealth() < h.getMaxHealth() * 0.3) { if (npc.ticksExisted % 40 == 0) { h.heal(1); } return null; }
            saddle(h);
            if (!h.isHorseSaddled()) { return null; }
            if (h.getDistanceSq(npc) < 4 * 4 && up(h)) { return Body.Way.MOVING; }
            call(h);
            return null;
        }
        asked = npc.ticksExisted;
        if (!h.isTame()) { return Body.Way.MOVING; }
        if (!h.isHorseSaddled()) { saddle(h); if (!h.isHorseSaddled()) { notBefore = npc.ticksExisted + 600; down("no saddle"); return null; } }
        if (goal.isInGoal(MathHelper.floor(h.posX), MathHelper.floor(h.posY + 0.1), MathHelper.floor(h.posZ)) && (h.onGround || h.isInWater())) { return Body.Way.THERE; }
        if (d < Math.max(5, r)) { if (stay) { return Body.Way.THERE; } down("there"); return null; }
        if (!key.equals(want)) { want = key; way.clear(); step = 0; fails = 0; dead.clear(); }
        if (!go(h, tx, tz, Math.max(4, r))) { notBefore = npc.ticksExisted + 300; down("no way for a horse to " + (int) tx + " " + (int) tz + " looked " + looked); return null; }
        return Body.Way.MOVING;
    }
    private int looked, joined, joins;

    private boolean jumper(AbstractHorse h) { return h.getHorseJumpStrength() >= 0.62; }

    /** One tick along the way, planning on when it runs out. False = give it up. */
    private boolean go(AbstractHorse h, double tx, double tz, double r) {
        World w = npc.world;
        if (npc.ticksExisted - planned > 1200) { dead.clear(); }
        boolean out = step >= way.size();
        if ((out || !whole && way.size() - step < 16) && (h.onGround || h.isInWater()) && npc.ticksExisted - planned > (out ? 5 : 20) && turn()) {
            planned = npc.ticksExisted;
            // Goes on from the end of the known way, so that he never has to stop and think.
            Ride.Spot end = out ? null : way.get(way.size() - 1);
            Ride ride = new Ride(w, jumper(h));
            ride.taste = npc.getEntityId();
            BlockPos from = end == null ? ride.start(h.posX, h.posY, h.posZ) : new BlockPos(end.x, end.y, end.z);
            if (from == null) { looked = -1; return ++fails < 6; }
            int x = from.getX(), y = from.getY(), z = from.getZ();
            List<Ride.Spot> next = ride.find(x, y, z, tx, tz, r, fails == 0 ? 2500 : 9000, dead);
            looked = ride.looked;
            whole = ride.whole;
            double won = next.size() < 2 ? 0 : Math.hypot(tx - x, tz - z) - Math.hypot(tx - next.get(next.size() - 1).x, tz - next.get(next.size() - 1).z);
            if (TRACE) { LogWriter.info("RWTRACE RIDE " + npc.getName() + " at " + x + " " + y + " " + z + " way " + next.size() + " won " + (int) won + (whole ? " whole" : "") + " looked " + looked + " fails " + fails); }
            if (!whole && won < 6) {
                // Inside a house, behind a wall: the last stretch is for his own feet.
                if (out && Math.hypot(tx - h.posX, tz - h.posZ) < 18) { return false; }
                if (!edge(w, tx, tz, x, z)) { dead.add(new int[] {x, z}); if (++fails > 5) { return false; } }
            } else { fails = Math.max(0, fails - 1); }
            if (out) { way.clear(); step = 0; stuckAt = npc.ticksExisted; least = 1e9; }
            // What lies behind is forgotten.
            else if (step > 64) { way.subList(0, step - 4).clear(); step = 4; }
            way.addAll(out || next.isEmpty() ? next : next.subList(1, next.size()));
        }
        if (step >= way.size()) { ahead = 0; return true; }
        return follow(h);
    }

    /** The land that way is not loaded yet: that is no dead end. */
    private static boolean edge(World w, double tx, double tz, int x, int z) {
        double d = Math.max(1, Math.hypot(tx - x, tz - z));
        return !Ride.ready(w, (int) (x + (tx - x) / d * Math.min(d, 20)), (int) (z + (tz - z) / d * Math.min(d, 20)));
    }

    /** Not more than two searches a tick, whoever they are for. */
    private boolean turn() {
        long t = npc.world.getTotalWorldTime();
        if (planTick != t) { planTick = t; plans = 0; }
        return plans++ < 2;
    }

    private boolean follow(AbstractHorse h) {
        while (step < way.size()) {
            Ride.Spot s = way.get(step);
            double x = s.x - h.posX, z = s.z - h.posZ;
            if (x * x + z * z < (step + 1 < way.size() && way.get(step + 1).jump ? 0.08 : h.isInWater() ? 1.5 : 0.2) && Math.abs(s.y - h.posY) < 1.3) { step++; stuckAt = npc.ticksExisted; least = 1e9; if (step > 4) { joins = 0; } } else { break; }
        }
        if (step >= way.size()) { return true; }
        Ride.Spot s = way.get(step);
        double d = Math.hypot(s.x - h.posX, s.z - h.posZ) + Math.abs(s.y - h.posY);
        if (d < least - 0.2) { least = d; stuckAt = npc.ticksExisted; }
        int stuck = npc.ticksExisted - stuckAt;
        // Thrown off the way, down a slope or by a blow: think again from here.
        if (stuck > 70 || stuck > 8 && h.onGround && Math.abs(s.y - h.posY) > 1.6 && d < 6 && !s.jump) {
            if (TRACE) { LogWriter.info("RWTRACE RIDE " + npc.getName() + " stuck at " + h.getPositionVector() + " before " + s.x + " " + s.y + " " + s.z + " jump " + s.jump); }
            way.clear();
            step = 0;
            if (stuck > 70) { dead.add(new int[] {s.x, s.z}); ++fails; }
            return fails < 6;
        }
        // Straight over open ground, a good length ahead.
        if (!s.jump && (h.onGround || h.isInWater() && npc.ticksExisted % 5 == 0)) {
            Ride ride = new Ride(npc.world, false);
            int y = MathHelper.floor(h.posY + 0.2);
            int most = step;
            while (most < way.size() - 1 && most < step + 12 && !way.get(most + 1).jump) { most++; }
            for (int i = most; i > step; i = i - step > 4 ? i - 3 : i - 1) {
                if (ride.straight(h.posX, y, h.posZ, way.get(i).x, way.get(i).z) == way.get(i).y) { step = i; s = way.get(i); least = 1e9; break; }
            }
        }
        // Pushed aside, so that a corner is in between now: back onto the way.
        if (!s.jump && h.onGround && npc.ticksExisted - joined > 12 && new Ride(npc.world, false).straight(h.posX, MathHelper.floor(h.posY + 0.2), h.posZ, s.x, s.z) < 0 && (stuck > 3 || h.collidedHorizontally)) {
            joined = npc.ticksExisted;
            Ride ride = new Ride(npc.world, false);
            BlockPos from = ride.start(h.posX, h.posY, h.posZ);
            int j = Math.min(step + 6, way.size() - 1);
            while (j > step && way.get(j).jump) { j--; }
            List<Ride.Spot> in = from == null ? new ArrayList<Ride.Spot>() : ride.find(from.getX(), from.getY(), from.getZ(), way.get(j).x, way.get(j).z, 0.5, 400, new ArrayList<int[]>());
            if (ride.whole && !in.isEmpty()) { way.subList(0, j + 1).clear(); way.addAll(0, in); step = 0; s = way.get(0); if (++joins > 5) { joins = 0; way.clear(); fails++; return fails < 6; } }
        }
        steer(h, s.x, s.z, 1);
        // Head up in the water, and out of it at the bank.
        if (h.isInWater() && s.y > h.posY - 0.3) { h.motionY = Math.min(h.motionY + 0.07, h.collidedHorizontally ? 0.36 : 0.12); }
        if (TRACE && stuck > 20 && npc.ticksExisted % 7 == 0) { LogWriter.info("RWTRACE HOOF " + npc.getName() + " " + h.getPositionVector() + " my " + h.motionY + " to " + s.x + " " + s.y + " " + s.z + " yaw " + yaw + "/" + h.rotationYaw + " ahead " + ahead + "/" + npc.moveForward + " ground " + h.onGround + " col " + h.collidedHorizontally + " rear " + h.isRearing() + " eat " + h.isEatingHaystack() + " speed " + h.getAIMoveSpeed() + " step " + h.stepHeight); }
        if (s.jump && h.onGround && Math.abs(MathHelper.wrapDegrees(yaw - toward(h, s.x, s.z))) < 12) { jump(h, s.y - h.posY > 1.2 ? 0.7 : 0.62); }
        else if (stuck > 30 && stuck % 20 == 0 && h.onGround) { jump(h, 0.5); }
        return true;
    }

    // ---- the reins

    private float yaw, ahead;
    private final float[] keys = new float[2];

    private static float toward(Entity h, double x, double z) { return (float) (MathHelper.atan2(z - h.posZ, x - h.posX) * 57.29577951308232) - 90; }

    /** Turns the horse towards a place and lets it run; a sharp turn takes the speed out of it. */
    private void steer(AbstractHorse h, double x, double z, float speed) {
        float off = MathHelper.wrapDegrees(toward(h, x, z) - yaw);
        yaw += MathHelper.clamp(off, -22, 22);
        double near = Math.hypot(x - h.posX, z - h.posZ);
        ahead = Math.abs(off) > 100 ? 0.15F : Math.abs(off) > 45 ? 0.45F * speed : near < 1.6 ? Math.min(speed, 0.7F) : speed;
        if (!m.hands.busy()) { m.hands.look(h.posX - MathHelper.sin(yaw * 0.017453292F) * 12, npc.posY + npc.getEyeHeight() - 0.5, h.posZ + MathHelper.cos(yaw * 0.017453292F) * 12); }
    }

    private void jump(AbstractHorse h, double lift) {
        h.motionY = Math.min(h.getHorseJumpStrength(), lift);
        h.setHorseJumping(true);
        h.isAirBorne = true;
        h.motionX -= MathHelper.sin(yaw * 0.017453292F) * 0.3;
        h.motionZ += MathHelper.cos(yaw * 0.017453292F) * 0.3;
        h.playSound(SoundEvents.ENTITY_HORSE_JUMP, 0.4F, 1);
    }

    /** What the horse reads off him, last thing in his tick: the way he faces and how he holds the reins. */
    float[] reins() {
        npc.rotationYaw = yaw;
        npc.renderYawOffset = yaw;
        keys[0] = 0;
        keys[1] = ahead * 0.98F;
        return keys;
    }

    // ---- from the saddle

    /** To horse, while the enemy is still some way off. True when that takes the tick. */
    boolean arm(EntityLivingBase t, double d) {
        if (id == null || foot || npc.ticksExisted < notBefore || npc.isInWater() || m.deck.aboard() || t.isInWater() || Math.abs(t.posY - npc.posY) > 6 || !outside()) { return false; }
        AbstractHorse h = own();
        if (h == null || h.isBeingRidden() || !h.isHorseSaddled() || h.getHealth() < h.getMaxHealth() * 0.4) { return false; }
        double q = h.getDistance(npc);
        if (q > 20 || q > d * 0.8) { return false; }
        if (q < 4 && up(h)) { pass = 0; return true; }
        call(h);
        return m.body.foot("horse" + new BlockPos(h).toLong(), new BlockPos(h), 2) == Body.Way.MOVING;
    }

    private int pass, side = 1, passAt, noWay;
    private double awayX, awayZ;

    /** A tick of fighting on horseback; false = he gets off and fights on foot. */
    boolean fight(EntityLivingBase t, double d, double gap, boolean sees) {
        AbstractHorse h = mount();
        if (h == null || !h.isTame() || !h.isHorseSaddled()) { return false; }
        asked = npc.ticksExisted;
        if (h.getHealth() < h.getMaxHealth() * 0.25) { notBefore = npc.ticksExisted + 600; down("the horse is hurt"); return false; }
        if (Math.abs(t.posY - h.posY) > 4.5 && d < 14 || t.isInWater() && d < 8 || h.isInWater()) { notBefore = npc.ticksExisted + 200; down("not from a horse"); return false; }
        trample(h);
        Ride ride = new Ride(npc.world, false);
        int y = MathHelper.floor(h.posY + 0.2);
        boolean bow = m.pack.canShoot() && sees && d < 40 && (d > 7 || t instanceof EntityCreeper);
        if (bow && (d > 11 || t instanceof EntityCreeper || m.persona() == Persona.CAREFUL)) {
            // Round him at a distance, shooting out of the turn.
            m.hands.guard(false);
            m.hands.shoot(t);
            double a = MathHelper.atan2(h.posZ - t.posZ, h.posX - t.posX) + side * 0.5, r = MathHelper.clamp(d, 13, 20);
            if (!free(ride, h, y, t.posX + Math.cos(a) * r, t.posZ + Math.sin(a) * r)) { side = -side; }
            pass = 0;
            return true;
        }
        m.hands.draw = 0;
        // Too far, or something in between: along the way of a horse.
        boolean open = pass != 0 || d <= 26 && ride.straight(h.posX, y, h.posZ, t.posX, t.posZ) >= 0;
        if (!open && d <= 7 && gap > 3) {
            // Close, but over a bump or round a trunk: as near as the horse gets.
            if (++noWay > 90) { noWay = 0; notBefore = npc.ticksExisted + 200; down("cannot get at " + t.getName()); return false; }
            m.hands.guard(sees);
            free(ride, h, y, t.posX, t.posZ);
            return true;
        }
        if (!open && d > 7) {
            m.hands.guard(sees && d < 24);
            String key = "charge" + t.getEntityId() + ":" + ((int) t.posX >> 3) + "," + ((int) t.posZ >> 3);
            if (!key.equals(want)) { want = key; way.clear(); step = 0; fails = 0; dead.clear(); }
            if (!go(h, t.posX, t.posZ, 3) || d < 16 && ++noWay > 200) { noWay = 0; notBefore = npc.ticksExisted + 200; down("no way for a horse to " + t.getName()); return false; }
            return true;
        }
        way.clear();
        want = "";
        if (pass == 0) {
            // At him, past his shoulder.
            double x = t.posX - h.posX + (t.posX - t.prevPosX) * 4, z = t.posZ - h.posZ + (t.posZ - t.prevPosZ) * 4, l = Math.max(0.5, Math.hypot(x, z)), off = 1.15 * side;
            steer(h, h.posX + x - z / l * off, h.posZ + z + x / l * off, 1);
            m.hands.guard(d > 5 && d < 24 && npc.ticksExisted >= m.hands.nextBlow);
            if (++passAt > 120) { side = -side; passAt = 0; pass = 1; }
            if (gap <= 3.0 && npc.ticksExisted >= m.hands.nextBlow) {
                m.hands.guard(false);
                // The weight of the horse is behind the blow: it throws back like one out of a run.
                npc.setSprinting(Math.hypot(h.posX - h.prevPosX, h.posZ - h.prevPosZ) > 0.18);
                m.hands.look(t.posX, t.posY + t.height * 0.7, t.posZ);
                if (m.hands.strike(t)) { m.fight.hit(t); noWay = 0; }
                npc.setSprinting(false);
                pass = 1;
            } else if (d < 1.6) { pass = 1; }
            if (pass == 1) { passAt = 0; double c = Math.max(0.5, Math.hypot(x, z)); awayX = x / c; awayZ = z / c; }
            return true;
        }
        // Through and out, then round again.
        int turnAt = m.role().skill == 1 ? 34 : 24;
        boolean room = ride.run(h.posX, y, h.posZ, awayX, awayZ, 3) > 2;
        if (++passAt > turnAt || d > 11 || !room && d > 4) { pass = 0; passAt = 0; side = npc.getRNG().nextBoolean() ? 1 : -1; return true; }
        if (!free(ride, h, y, h.posX + awayX * 8, h.posZ + awayZ * 8)) { pass = 0; }
        if (gap <= 3.0 && npc.ticksExisted >= m.hands.nextBlow && m.hands.strike(t)) { m.fight.hit(t); }
        return true;
    }

    /** At full speed: the weight of the horse is behind his blow. */
    boolean gallops() { AbstractHorse h = mount(); return h != null && Math.hypot(h.posX - h.prevPosX, h.posZ - h.prevPosZ) > 0.2; }

    private final java.util.Map<Integer, Integer> ridden = new java.util.HashMap<Integer, Integer>();
    /** Whoever stands in the way of a galloping horse is thrown aside. */
    private void trample(AbstractHorse h) {
        if (!gallops()) { return; }
        double vx = h.posX - h.prevPosX, vz = h.posZ - h.prevPosZ, v = Math.max(0.01, Math.hypot(vx, vz));
        for (EntityLivingBase e : m.fight.around()) {
            if (!e.isEntityAlive() || e.isRiding() || e.width * e.width * e.height > 2 || !e.getEntityBoundingBox().intersects(h.getEntityBoundingBox().grow(0.2, 0, 0.2).offset(vx, 0, vz))) { continue; }
            Integer at = ridden.get(e.getEntityId());
            if (at != null && npc.ticksExisted - at < 25) { continue; }
            if (ridden.size() > 40) { ridden.clear(); }
            ridden.put(e.getEntityId(), npc.ticksExisted);
            double left = (e.posX - h.posX) * vz - (e.posZ - h.posZ) * vx > 0 ? 1 : -1;
            if (e.attackEntityFrom(m.hands.source(e, ItemStack.EMPTY), (float) Math.min(4, 1 + v * 6))) { e.knockBack(h, 0.75F, -vx / v - vz / v * left * 0.9, -vz / v + vx / v * left * 0.9); }
        }
    }

    /** Rides in a direction, or in the nearest one that is open. */
    private boolean free(Ride ride, AbstractHorse h, int y, double x, double z) {
        double a = MathHelper.atan2(z - h.posZ, x - h.posX), best = 0, at = a;
        for (int i = 0; i < 9; i++) {
            double b = a + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * 0.45, r = ride.run(h.posX, y, h.posZ, Math.cos(b), Math.sin(b), 6);
            if (r > best + 0.5) { best = r; at = b; }
            if (r >= 6) { break; }
        }
        if (best < 1) { ahead = 0; return false; }
        steer(h, h.posX + Math.cos(at) * 6, h.posZ + Math.sin(at) * 6, 1);
        return Math.abs(at - a) < 1;
    }

    String text() { AbstractHorse h = mount(); return h == null ? wild != null ? "lovim konja" : "" : h.isTame() ? "na konju" : "krotim konja"; }
    String state() { AbstractHorse h = mount(); return h == null ? "" : " riding " + step + "/" + way.size() + (whole ? " whole" : "") + " fails " + fails + " speed " + Math.round(Math.hypot(h.posX - h.prevPosX, h.posZ - h.prevPosZ) * 2000) / 100.0; }
}
