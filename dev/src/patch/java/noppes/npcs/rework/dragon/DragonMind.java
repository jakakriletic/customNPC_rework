package noppes.npcs.rework.dragon;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.army.ArmyActor;
import noppes.npcs.rework.army.ArmyCommandService;
import noppes.npcs.rework.army.ArmyMarches;
import noppes.npcs.rework.battle.Battles;

/**
 * An old, sly mind. He looks before he strikes: from behind and out of the sun, along the longest row of men, first those who can hurt him. He leads his
 * army with what he sees from above, lures a stronger enemy out of his order, lets himself fall as if dead when it goes badly, and is gone before it is
 * his end. Server only.
 */
public final class DragonMind {
    enum Do { REST, SLEEP, CIRCLE, STRAFE, HOVER, STOMP, GROUND, SNATCH, CARRY, FEIGN, RETREAT, RIDDEN }
    /** What a person told him. */
    enum Order { NONE, GUARD, FOLLOW, ATTACK, LAND, SLEEP, BREATHE, AWAY }

    private static final int SEES = 120;
    private final EntityIceDragon me;
    private final Wings wings;
    Do does = Do.REST;
    private int now, since, step, seenAt = -99, breathAt, stompAt, snatchAt, landedAt, buffetAt, blowAt, breath, idleAt, saidAt = -9999, soarUntil, calmSince;
    private boolean feigned, coming;
    private float groundHurt, shot;
    private Vec3d a = Vec3d.ZERO, b = Vec3d.ZERO, sweep, aim;
    private EntityLivingBase prey;
    Entity holds;
    private EntityLivingBase dropped;
    private int droppedAt;
    private final List<EntityLivingBase> foes = new ArrayList<EntityLivingBase>();
    private final List<EntityNPCInterface> own = new ArrayList<EntityNPCInterface>();
    private Vec3d foesAt, ownAt;
    private int shooters;

    // what he was told and what he keeps
    Order order = Order.NONE;
    Vec3d place;
    UUID lord;
    String whom = "";
    public boolean leads = true;

    // the army
    private enum War { NONE, HOLD, LURE, CHARGE }
    private War war = War.NONE;
    private int warAt, lastFoe = -9999;
    private boolean struck;
    private double luredFrom;
    private int charges;

    DragonMind(EntityIceDragon me) { this.me = me; this.wings = me.wings; }

    // ---- what stays when he sleeps on the disk

    NBTTagCompound write() {
        NBTTagCompound c = new NBTTagCompound();
        c.setString("Order", order.name()); c.setString("Whom", whom); c.setBoolean("Leads", leads); c.setBoolean("Feigned", feigned);
        if (lord != null) { c.setUniqueId("Lord", lord); }
        if (place != null) { c.setDouble("PX", place.x); c.setDouble("PY", place.y); c.setDouble("PZ", place.z); }
        return c;
    }
    void read(NBTTagCompound c) {
        if (!c.hasKey("Order")) { return; }
        try { order = Order.valueOf(c.getString("Order")); } catch (IllegalArgumentException e) { order = Order.NONE; }
        whom = c.getString("Whom"); leads = c.getBoolean("Leads"); feigned = c.getBoolean("Feigned");
        lord = c.hasUniqueId("Lord") ? c.getUniqueId("Lord") : null;
        place = c.hasKey("PX") ? new Vec3d(c.getDouble("PX"), c.getDouble("PY"), c.getDouble("PZ")) : null;
    }
    void fresh() { does = Do.REST; feigned = false; since = me.ticksExisted; holds = null; }

    private static String at(Vec3d v) { return v == null ? "-" : (int) v.x + "/" + (int) v.y + "/" + (int) v.z; }
    String text() { return does + " step " + step + " foesAt " + at(foesAt) + " post " + at(post()) + " a " + at(a) + " id " + me.getEntityId() + " mode " + me.mode() + " order " + order + " war " + war + "/" + charges + " foes " + foes.size() + " shooters " + shooters + " own " + own.size() + " hp " + (int) me.getHealth() + String.format(java.util.Locale.ROOT, " v %.2f over %.0f", wings.speed, me.posY - Wings.ground(me.world, me.posX, me.posZ)) + " breath in " + Math.max(0, breathAt - now) + " did " + java.util.Arrays.toString(did) + " touched " + Frost.touched + " iced " + Frost.iced + " harm " + (int) Frost.harm; }

    // ---- every tick

    void tick() {
        now = me.ticksExisted;
        if (now < 5) { return; }
        shot *= .985F;
        if ((now + me.getEntityId()) % 10 == 0 || now - seenAt > 10) { look(); }
        dropped();
        strikes();
        Entity r = me.getControllingPassenger();
        if (me.lesser()) { beast(); if (!me.isEntityAlive()) { return; } }
        if (r instanceof EntityPlayerMP && r != holds) { if (does != Do.RIDDEN) { stop(); begin(Do.RIDDEN); } ridden((EntityPlayerMP) r); return; }
        if (does == Do.RIDDEN) { stop(); begin(me.aloft() ? Do.CIRCLE : Do.REST); }
        if (now % 20 == 0) { heal(); lead(); }
        switch (does) {
            case REST: rest(); break;
            case SLEEP: sleeps(); break;
            case CIRCLE: circle(); break;
            case STRAFE: strafe(); break;
            case HOVER: hover(); break;
            case STOMP: stomp(); break;
            case GROUND: ground(); break;
            case SNATCH: snatch(); break;
            case CARRY: carry(); break;
            case FEIGN: feign(); break;
            case RETREAT: retreat(); break;
            default: begin(Do.CIRCLE);
        }
    }

    private boolean ridden;
    private int riderShot;
    /** He lives and dies with his rider, who shoots from his back. */
    private void beast() {
        EntityNPCInterface r = me.rider();
        if (r == null) { if (ridden && now % 20 == 0) { me.attackEntityFrom(DamageSource.GENERIC, me.getMaxHealth() * 3); } return; }
        ridden = true;
        apart();
        if (!r.isEntityAlive() || r.isKilled()) { r.dismountRidingEntity(); return; }
        r.renderYawOffset = me.rotationYaw;
        if (now >= riderShot && !foes.isEmpty() && r.inventory.getProjectile() != null) {
            EntityLivingBase t = near(me.getPositionVector(), Math.max(24, r.stats.ranged.getRange()));
            riderShot = now + Math.max(18, r.stats.ranged.getDelayMin());
            if (t != null && r.canEntityBeSeen(t)) { r.getLookHelper().setLookPositionWithEntity(t, 60, 60); r.attackEntityWithRangedAttack(t, 1); r.swingArm(net.minecraft.util.EnumHand.MAIN_HAND); }
        }
    }

    private double asideX, asideY, asideZ;
    /** Wing to wing, not one in the other. */
    private void apart() {
        if (!me.aloft()) { return; }
        if ((now + me.getEntityId()) % 4 == 0) {
            asideX = asideY = asideZ = 0;
            for (EntityIceDragon o : me.world.getEntitiesWithinAABB(EntityIceDragon.class, me.getEntityBoundingBox().grow(13, 9, 13))) {
                if (o == me || !o.aloft()) { continue; }
                double dx = me.posX - o.posX, dy = me.posY - o.posY, dz = me.posZ - o.posZ, d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (d < .5) { double q = me.getEntityId() * 2.4; dx = Math.cos(q); dy = me.getEntityId() % 3 - 1; dz = Math.sin(q); d = 1; }
                double f = Math.max(0, 1 - d / 16) * .3 / d;
                asideX += dx * f; asideY += dy * f * .6; asideZ += dz * f;
            }
        }
        if (asideX != 0 || asideZ != 0) { double g = Wings.ground(me.world, me.posX, me.posZ); me.setPosition(me.posX + asideX, Double.isNaN(g) ? me.posY : Math.max(Math.min(g + 2, me.posY), me.posY + asideY), me.posZ + asideZ); }
    }

    private void begin(Do d) { does = d; since = now; step = 0; me.aim(null); }
    private int lasts() { return now - since; }
    private void stop() { breath = 0; me.bit(EntityIceDragon.CHARGES, false); me.bit(EntityIceDragon.BREATHES, false); me.bit(EntityIceDragon.SPREADS, false); if (holds != null) { let(); } }
    void ended() { stop(); say("dies"); Battles.scare(me, me.posX, me.posZ, 0, 0); }
    private float health() { return me.getHealth() / me.getMaxHealth(); }
    private void heal() {
        // Cold and quiet mend him.
        if ((does == Do.REST || does == Do.SLEEP) && me.getHealth() < me.getMaxHealth() && now - lastFoe > 60) { me.heal(me.getMaxHealth() * (does == Do.SLEEP ? .015F : .01F)); }
        if (health() > .9F) { feigned = false; }
    }

    /** What is about: enemies, who of them shoots, his own. */
    private void look() {
        seenAt = now;
        foes.clear(); own.clear(); shooters = 0;
        String army = me.getRwArmy();
        double fx = 0, fy = 0, fz = 0, ox = 0, oy = 0, oz = 0;
        boolean calm = ArmyMarches.isPassive(me) || order == Order.LAND || order == Order.SLEEP || order == Order.AWAY;
        double far = order == Order.ATTACK ? SEES : Math.min(SEES, Math.max(me.lesser() ? 75 : 40, me.stats.aggroRange * 1.4));
        for (Entity e : me.world.loadedEntityList) {
            if (!(e instanceof EntityLivingBase) || e == me || e.isDead) { continue; }
            double dx = e.posX - me.posX, dz = e.posZ - me.posZ, d = dx * dx + dz * dz;
            if (d > SEES * SEES) { continue; }
            if (e instanceof EntityNPCInterface) {
                EntityNPCInterface n = (EntityNPCInterface) e;
                if (n.isKilled() || !n.isEntityAlive()) { continue; }
                if (n.faction != null && me.faction != null && n.faction.id == me.faction.id) { if (army.isEmpty() || army.equals(n.getRwArmy())) { if (!n.rwAloft && !(n instanceof EntityIceDragon) && !(n.getRidingEntity() instanceof EntityIceDragon)) { own.add(n); ox += n.posX; oy += n.posY; oz += n.posZ; } } continue; } // flyers are no place to be at
            }
            if (d > far * far || !Frost.enemy(me, e) || calm && ((EntityLivingBase) e).getRevengeTarget() != me && !(e instanceof net.minecraft.entity.EntityLiving && ((net.minecraft.entity.EntityLiving) e).getAttackTarget() == me)) { continue; }
            // Vanilla monsters are beneath him unless they come for him.
            if (!(e instanceof EntityNPCInterface) && !(e instanceof EntityPlayer) && !(e instanceof net.minecraft.entity.EntityLiving && ((net.minecraft.entity.EntityLiving) e).getAttackTarget() == me)) { continue; }
            if (order == Order.ATTACK && !whom.isEmpty() && !e.getName().toLowerCase(java.util.Locale.ROOT).contains(whom) && foes.size() > 200) { continue; }
            foes.add((EntityLivingBase) e); fx += e.posX; fy += e.posY; fz += e.posZ;
            if (shoots((EntityLivingBase) e)) { shooters++; }
        }
        foesAt = foes.isEmpty() ? null : new Vec3d(fx / foes.size(), fy / foes.size(), fz / foes.size());
        ownAt = own.isEmpty() ? null : new Vec3d(ox / own.size(), oy / own.size(), oz / own.size());
        if (!foes.isEmpty()) { if (now - lastFoe > 600 && does != Do.RIDDEN) { say(own.size() > 5 ? "sees" : "seesAlone", foes.size()); } lastFoe = now; }
        me.setAttackTarget(prey != null && prey.isEntityAlive() ? prey : foes.isEmpty() ? null : near(me.getPositionVector(), 400));
    }
    static boolean shoots(EntityLivingBase e) {
        if (e instanceof EntityNPCInterface) { return ((EntityNPCInterface) e).inventory.getProjectile() != null; }
        net.minecraft.item.Item i = e.getHeldItemMainhand().getItem();
        return i instanceof net.minecraft.item.ItemBow || e instanceof net.minecraft.entity.IRangedAttackMob;
    }
    private EntityLivingBase near(Vec3d p, double r) {
        EntityLivingBase best = null; double least = r * r;
        for (EntityLivingBase e : foes) { double d = e.getDistanceSq(p.x, p.y, p.z); if (e.isEntityAlive() && d < least) { least = d; best = e; } }
        return best;
    }
    /** Where they stand closest; who shoots counts double. */
    private Vec3d thick(double r) {
        Vec3d best = null; double most = 0;
        int jump = Math.max(1, foes.size() / 50);
        for (int i = 0; i < foes.size(); i += jump) {
            EntityLivingBase c = foes.get(i);
            double n = 0, x = 0, y = 0, z = 0;
            for (EntityLivingBase e : foes) {
                double dx = e.posX - c.posX, dz = e.posZ - c.posZ;
                if (dx * dx + dz * dz < r * r && e.isEntityAlive()) { double w = shoots(e) ? 2 : 1; n += w; x += e.posX * w; y += e.posY * w; z += e.posZ * w; }
            }
            double v = me.lesser() ? n * (.4 + me.getRNG().nextDouble()) : n; // each beast its own prey
            if (v > most) { most = v; best = new Vec3d(x / n, y / n, z / n); }
        }
        thickness = most;
        return best;
    }
    private double thickness, swing;
    /** For tests: rows breathed on, stood and breathed, came down on them, carried off. */
    private final int[] did = new int[4];

    // ---- what next

    private void choose() {
        if (order == Order.LAND || order == Order.SLEEP) { settle(place); return; }
        if (order == Order.AWAY) { begin(Do.RETREAT); return; }
        if (order == Order.BREATHE && place != null && now >= breathAt) { a = place; prey = null; begin(Do.HOVER); return; }
        if (foes.isEmpty()) { begin(Do.CIRCLE); return; }
        if (!me.lesser() && health() < .34F && !feigned && me.aloft() && foes.size() > 2) { feigned = true; say("falls"); me.growl(7, .6F); me.mode(EntityIceDragon.FALLS); begin(Do.FEIGN); return; }
        if (health() < .22F) { say("leaves"); begin(Do.RETREAT); return; }
        Vec3d g = thick(9);
        if (g == null) { begin(Do.CIRCLE); return; }
        // An army that holds or gives way waits for his first blow.
        boolean ready = now >= breathAt;
        if (ready && thickness >= 4) { line(g); begin(Do.STRAFE); return; }
        EntityLivingBase p = me.lesser() ? null : morsel();
        if (p != null && now >= snatchAt && (thickness >= 4 || me.getRNG().nextInt(3) == 0)) { prey = p; begin(Do.SNATCH); return; }
        if (ready) { prey = strong(); a = prey.getPositionVector(); begin(Do.HOVER); return; }
        // Down among them only when few of them can shoot, or when he is still whole.
        if (!me.lesser() && now >= stompAt && (health() > .5F || foes.size() < 6) && shot < 60) { a = g; begin(Do.STOMP); return; }
        soarUntil = now + 40 + me.getRNG().nextInt(50);
        begin(Do.CIRCLE);
    }
    /** Somebody he can carry: rather one who shoots or stands apart. */
    private EntityLivingBase morsel() {
        EntityLivingBase best = null; double most = 0;
        for (EntityLivingBase e : foes) {
            if (e.width > 1 || e.height > 2.4 || e.isRiding() || !e.isEntityAlive() || !me.world.canSeeSky(new BlockPos(e.posX, e.posY + e.height, e.posZ))) { continue; }
            double v = (shoots(e) ? 2 : 1) + (e instanceof EntityPlayer ? 1.5 : 0) + me.getRNG().nextDouble() - e.getDistance(me) / 60;
            if (v > most) { most = v; best = e; }
        }
        return best;
    }
    private EntityLivingBase strong() {
        EntityLivingBase best = foes.get(0); double most = -1;
        for (EntityLivingBase e : foes) { double v = e.getHealth() / (12 + e.getDistance(me) * .5) + (e instanceof EntityPlayer ? 1 : 0); if (e.isEntityAlive() && v > most) { most = v; best = e; } }
        return best;
    }

    // ---- a row of men

    /** The best line through them: many men on it, from behind, out of the sun. */
    private void line(Vec3d g) {
        double sun = me.world.getCelestialAngleRadians(1), sx = -Math.sin(sun), best = -1e9; // the sun stands in the east in the morning
        boolean day = me.world.isDaytime();
        Vec3d back = ownAt == null ? null : new Vec3d(g.x - ownAt.x, 0, g.z - ownAt.z).normalize();
        for (int i = 0; i < 16; i++) {
            double w = i * Math.PI / 8, dx = Math.cos(w), dz = Math.sin(w), v = 0;
            for (EntityLivingBase e : foes) {
                double ex = e.posX - g.x, ez = e.posZ - g.z, on = ex * dx + ez * dz, by = Math.abs(ex * dz - ez * dx);
                if (Math.abs(on) < 24 && by < 4.5) { v += 1 - Math.abs(on) / 60; }
            }
            double n = Math.max(3, v);
            if (back != null) { v += n * .3 * -(dx * back.x + dz * back.z); }     // comes from behind them, towards his own
            if (day) { v += n * .16 * -(dx * Math.signum(sx)) * Math.min(1, Math.abs(sx) * 1.5); }
            v -= n * .12 * Math.max(0, new Vec3d(g.x - dx * 50 - me.posX, 0, g.z - dz * 50 - me.posZ).lengthVector() - 60) / 60; // not once round the world
            if (v > best) { best = v; b = new Vec3d(dx, 0, dz); }
        }
        a = g;
    }

    private void strafe() {
        double on = (me.posX - a.x) * b.x + (me.posZ - a.z) * b.z, by = Math.abs((me.posX - a.x) * b.z - (me.posZ - a.z) * b.x);
        if (step == 0) {
            Vec3d s = new Vec3d(a.x - b.x * 56, a.y + 24, a.z - b.z * 56);
            wings.fly(s, Wings.FAST, 13);
            if (Math.hypot(me.posX - s.x, me.posZ - s.z) < 16 || lasts() > 260) {
                Vec3d g = thick(9);
                if (g == null || lasts() > 300) { choose(); return; }
                a = g; step = 1; since = now; swing = 0;
                if (by > 24) { b = new Vec3d(a.x - me.posX, 0, a.z - me.posZ).normalize(); }
                me.growl(7, .8F); say("strikes");
            }
            return;
        }
        if (step == 1) {
            wings.dive(new Vec3d(a.x + b.x * 34, a.y + 8.5, a.z + b.z * 34), Wings.FAST);
            me.bit(EntityIceDragon.CHARGES, on > -52);
            if (on > -40 && breath == 0) { Battles.scare(me, a.x, a.z, 11, 50); }
            if (on > -47 && breath < 74) {
                // Ahead of him along the row, and his head goes after those who jump aside.
                Vec3d m = me.mouth();
                double most = 1e9, side = 0, h = 0;
                for (EntityLivingBase e : foes) {
                    double ex = e.posX - m.x, ez = e.posZ - m.z, far = ex * b.x + ez * b.z, off = ez * b.x - ex * b.z;
                    if (e.isEntityAlive() && far > 7 && far < 21 && Math.abs(off) < 10 && Math.abs(far - 13) + Math.abs(off - swing) * .5 < most) { most = Math.abs(far - 13) + Math.abs(off - swing) * .5; side = off; h = e.posY - a.y; }
                }
                swing += MathHelper.clamp((most < 1e9 ? side : 0) - swing, -1.1, 1.1);
                double x = m.x + b.x * 13 - b.z * swing, z = m.z + b.z * 13 + b.x * swing, g = Wings.ground(me.world, x, z);
                breathe(new Vec3d(x, most < 1e9 ? a.y + h + .3 : Double.isNaN(g) ? a.y : Math.min(g, a.y + 3), z), 4, 34, me.lesser() ? 2.8 : 4.6);
            }
            if (on > 22 || breath >= 74 || lasts() > 170) { stop(); step = 2; since = now; breathAt = now + 150 + me.getRNG().nextInt(60); struck = true; did[0]++; }
            return;
        }
        wings.fly(new Vec3d(me.posX + b.x * 40, a.y + 34, me.posZ + b.z * 40), Wings.CRUISE, 16);
        if (lasts() > 45) { choose(); }
    }

    private void breathe(Vec3d at, float force, double reach, double wide) {
        if (breath == 0) { me.sound(SoundEvents.ENTITY_ENDERDRAGON_SHOOT, 6, .55F); }
        breath++;
        if (breath % 14 == 1) { me.sound(SoundEvents.ENTITY_PLAYER_BREATH, 5, .5F); me.sound(SoundEvents.ENTITY_BLAZE_SHOOT, 3, .5F); }
        me.bit(EntityIceDragon.CHARGES, true); me.bit(EntityIceDragon.BREATHES, true); me.aim(at);
        aim = Frost.breathe(me, me.mouth(), at, me.stats.melee.getStrength() * .28F * force, 12 + 9 * force, reach, wide, now);
    }

    /** Stands in the air before him and breathes until nothing moves. */
    private void hover() {
        if (prey != null) { if (!prey.isEntityAlive()) { stop(); choose(); return; } a = prey.getPositionVector(); }
        double dx = me.posX - a.x, dz = me.posZ - a.z, d = Math.max(1, Math.hypot(dx, dz));
        Vec3d post = new Vec3d(a.x + dx / d * 15, a.y + 9.5, a.z + dz / d * 15);
        if (step == 0) {
            if (d > 34) { wings.fly(post.addVector(0, 4, 0), Wings.FAST, 9); } else { wings.hover(post, a); step = 1; since = now; }
            if (lasts() > 300) { choose(); }
            return;
        }
        wings.hover(post, a); me.aim(a.addVector(0, 1, 0));
        if (lasts() < 26) { me.bit(EntityIceDragon.CHARGES, lasts() > 4); sweep = a; return; }
        if (breath < 64) {
            Vec3d to = prey == null ? a.addVector(Math.sin(lasts() * .13) * 4, 0, Math.cos(lasts() * .13) * 4) : a.addVector(prey.motionX * 5, .6, prey.motionZ * 5);
            sweep = sweep.add(to.subtract(sweep).scale(.17));
            breathe(sweep, me.lesser() ? 1.8F : 1.15F, 28, me.lesser() ? 1.8 : 2.6);
            return;
        }
        stop(); me.aim(null);
        breathAt = now + 140 + me.getRNG().nextInt(60);
        struck = true;
        did[1]++;
        if (order == Order.BREATHE) { order = Order.NONE; }
        choose();
    }

    private void stomp() {
        if (step == 0) {
            // High up first: what falls on them must not be seen coming.
            double up = me.posY - a.y;
            wings.fly(new Vec3d(a.x, a.y + 32, a.z), Wings.FAST, 14);
            Vec3d g = thick(8); if (g != null) { a = g; }
            if (up > 17 && Math.hypot(me.posX - a.x, me.posZ - a.z) < 34 || lasts() > 130) { step = 1; since = now; b = null; }
            return;
        }
        if (b == null) { b = Wings.room(me.world, a.x, a.z, 12); if (b == null) { stompAt = now + 160; did[2] += 100; choose(); return; } me.growl(6, .9F); Battles.scare(me, b.x, b.z, 8, 26); }
        coming = true;
        wings.drop(b);
        if (lasts() > 120) { coming = false; choose(); }
    }

    /** His feet are on the ground. */
    void landed() {
        landedAt = now; groundHurt = 0;
        if (coming || does == Do.STOMP) {
            coming = false;
            stompAt = now + 300; did[2]++;
            me.act = DragonPose.NONE; me.act(DragonPose.STOMP);
            Frost.burst(me, me.posX, me.posY, me.posZ, 8.5 * me.size(), me.stats.melee.getStrength() * 1.3F, .9);
            me.sound(SoundEvents.ENTITY_GENERIC_EXPLODE, 4, .6F); me.sound(SoundEvents.BLOCK_GLASS_BREAK, 4, .5F);
            begin(Do.GROUND);
        } else { me.sound(SoundEvents.ENTITY_IRONGOLEM_STEP, 4, .5F); begin(foes.isEmpty() || order == Order.LAND || order == Order.SLEEP ? Do.REST : Do.GROUND); if (order == Order.SLEEP) { sleep(); } }
    }

    // ---- among them

    private void ground() {
        if (me.aloft()) { return; }
        int here = 0, front = 0, behind = 0, ahead = 0;
        EntityLivingBase t = null; double least = 1e9;
        double r = Math.toRadians(wings.yaw), fx = -Math.sin(r), fz = Math.cos(r);
        for (EntityLivingBase e : foes) {
            if (!e.isEntityAlive()) { continue; }
            double dx = e.posX - me.posX, dz = e.posZ - me.posZ, d = Math.max(.1, Math.hypot(dx, dz) - e.width / 2), on = (dx * fx + dz * fz) / d;
            if (Math.abs(e.posY - me.posY) > 7) { continue; }
            if (d < 8.5) { here++; if (on > .45) { front++; } else if (on < -.1) { behind++; } } else if (d < 26 && on > .5) { ahead++; }
            double v = d - (e instanceof EntityPlayer ? 4 : 0) - (on > .3 ? 2 : 0); if (v < least) { least = v; t = e; }
        }
        boolean free = me.act == DragonPose.NONE;
        // Long enough, or it hurts: a storm from his wings and he is gone.
        if (free && breath == 0 && (groundHurt > .09F * me.getMaxHealth() || now - landedAt > 260 || t == null || least > 34 || wings.stuck > 25)) {
            if (here > 1 && now >= buffetAt) { me.bit(EntityIceDragon.SPREADS, true); me.act(DragonPose.BUFFET); buffetAt = now + 60; return; }
            up(); return;
        }
        if (breath > 0) { breathOnFoot(t); return; }
        if (!free || t == null) { wings.stand(t == null ? null : t.getPositionVector()); return; }
        double d = Math.hypot(t.posX - me.posX, t.posZ - me.posZ) - t.width / 2, on = ((t.posX - me.posX) * fx + (t.posZ - me.posZ) * fz) / Math.max(.1, d);
        prey = t; me.aim(t.getPositionVector().addVector(0, 1, 0));
        if (now >= blowAt) {
            int pause = Math.max(6, me.stats.melee.getDelay() / 3);
            if (behind >= 2 && behind >= front) { me.act(DragonPose.TAIL_SWEEP); me.sound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 4, .5F); blowAt = now + 26 + pause; return; }
            if (here >= 7 && now >= buffetAt) { me.bit(EntityIceDragon.SPREADS, true); me.act(DragonPose.BUFFET); buffetAt = now + 160; blowAt = now + 28 + pause; return; }
            if (now >= breathAt && front + ahead >= 2) { breath = 1; sweep = t.getPositionVector(); since = now; return; }
            if (d < 9.2 && on > .75) { me.act(front >= 3 && d < 6.5 ? DragonPose.CLAW : DragonPose.BITE); me.sound(SoundEvents.ENTITY_ENDERDRAGON_AMBIENT, 2.5F, .8F); blowAt = now + 18 + pause; return; }
        }
        if (d > 6.5) { wings.walk(t.getPositionVector(), d > 14 ? .34 : .22); } else { wings.stand(t.getPositionVector()); }
    }
    private void breathOnFoot(EntityLivingBase t) {
        int k = now - since;
        if (t != null) { sweep = sweep.add(t.getPositionVector().subtract(sweep).scale(.1)); }
        if (k < 18) { me.bit(EntityIceDragon.CHARGES, true); wings.stand(sweep); return; }
        double dx = sweep.x - me.posX, dz = sweep.z - me.posZ, d = Math.max(9, Math.hypot(dx, dz)), w = Math.atan2(dz, dx) + Math.sin((k - 18) * .085) * .62;
        breathe(new Vec3d(me.posX + Math.cos(w) * d, sweep.y + .5, me.posZ + Math.sin(w) * d), 1.7F, 24, 2.8);
        if (breath > 72) { stop(); breathAt = now + 170; }
    }
    private void up() { me.bit(EntityIceDragon.SPREADS, false); wings.takeOff(); me.sound(SoundEvents.ENTITY_ENDERDRAGON_FLAP, 6, .6F); soarUntil = now + 45; stompAt = Math.max(stompAt, now + 200); begin(Do.CIRCLE); }

    /** The moment in every act at which it strikes. */
    private void strikes() {
        if (me.act == DragonPose.NONE || now - me.actAt != DragonPose.STRIKES[me.act]) { return; }
        float s = me.stats.melee.getStrength();
        switch (me.act) {
            case DragonPose.BITE: hit(me.at(7.4, 0, 1.6), 2.9, s * 1.6F, .5, 1, false); me.sound(SoundEvents.EVOCATION_FANGS_ATTACK, 3, .5F); break;
            case DragonPose.CLAW: hit(me.at(4.4, 1.2, 1), 4, s, .9, 9, false); me.sound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 3, .6F); break;
            case DragonPose.TAIL_SWEEP: hit(me.at(-6.5, 0, 1), 7, s * .9F, 1.5, 99, true); break;
            case DragonPose.BUFFET: {
                for (EntityLivingBase e : Frost.around(me, me.getPositionVector(), 13 * me.size())) { double dx = e.posX - me.posX, dz = e.posZ - me.posZ, d = Math.max(.5, Math.hypot(dx, dz)); Frost.throwBack(e, dx / d, dz / d, 1.7 * (1.2 - d / 16), .42); Frost.chill(me, e, s * .15F, 14); }
                Battles.scare(me, me.posX, me.posZ, 13, 24);
                me.sound(SoundEvents.ENTITY_ENDERDRAGON_FLAP, 7, .5F);
                break;
            }
            default: break;
        }
    }
    private void hit(Vec3d at, double r, float damage, double back, int most, boolean behind) {
        double k = me.size();
        for (EntityLivingBase e : Frost.around(me, at, r * k + 1)) {
            double dx = e.posX - me.posX, dz = e.posZ - me.posZ, d = Math.max(.3, Math.hypot(dx, dz)), y = Math.toRadians(wings.yaw);
            if (behind && (dx * -Math.sin(y) + dz * Math.cos(y)) / d > .35) { continue; }
            if (most-- <= 0) { break; }
            e.hurtResistantTime = 0;
            if (e.attackEntityFrom(Frost.blow(me), damage)) { Frost.throwBack(e, dx / d, dz / d, back, back * .35); }
        }
    }

    // ---- one of them

    private void snatch() {
        if (prey == null || !prey.isEntityAlive() || prey.isRiding() || lasts() > 170) { snatchAt = now + 200; prey = null; choose(); return; }
        Vec3d p = prey.getPositionVector();
        double d = Math.hypot(p.x - me.posX, p.z - me.posZ);
        if (step == 0) { // some way off first, to come in flat
            wings.fly(p.addVector((me.posX - p.x) / Math.max(1, d) * 40, 17, (me.posZ - p.z) / Math.max(1, d) * 40), Wings.FAST, 10);
            if (d > 24 || lasts() > 60) { step = 1; say("snatches"); }
            return;
        }
        wings.dive(p.addVector((p.x - prey.lastTickPosX) * d * .8, 2, (p.z - prey.lastTickPosZ) * d * .8), Wings.FAST);
        if (d < 9) { me.act(DragonPose.SNATCH); }
        if (d < 5.2 && Math.abs(me.posY - p.y) < 7) {
            if (prey.startRiding(me, true)) {
                holds = prey; DragonNet.held(me, prey); did[3]++;
                prey.attackEntityFrom(Frost.blow(me), me.stats.melee.getStrength() * .6F);
                me.growl(5, 1.1F);
                b = thick(8);
                begin(Do.CARRY);
            } else { snatchAt = now + 100; choose(); }
        } else if (d < 6 && step++ > 12) { snatchAt = now + 120; choose(); }
    }
    private void carry() {
        if (holds == null || !holds.isEntityAlive() || holds.getRidingEntity() != me) { let(); choose(); return; }
        // Up, and back over his own comrades.
        Vec3d over = b == null ? me.getPositionVector() : b;
        double d = Math.hypot(over.x - me.posX, over.z - me.posZ);
        wings.fly(new Vec3d(over.x, over.y + 34, over.z), Wings.FAST, 22);
        if (now % 20 == 0) { holds.attackEntityFrom(Frost.blow(me), me.stats.melee.getStrength() * .15F); }
        if (me.posY - Wings.ground(me.world, me.posX, me.posZ) > 21 && d < 9 || lasts() > 170) { let(); say("drops"); snatchAt = now + 320; choose(); }
    }
    private void let() {
        Entity e = holds;
        holds = null; DragonNet.held(me, null);
        if (e == null) { return; }
        e.dismountRidingEntity();
        Vec3d v = me.at(1, 0, -2);
        e.setPositionAndUpdate(v.x, v.y - e.height, v.z);
        e.motionX = wings.vx * .5; e.motionZ = wings.vz * .5; e.velocityChanged = true;
        if (e instanceof EntityLivingBase) { dropped = (EntityLivingBase) e; droppedAt = now; }
        prey = null;
    }
    private void dropped() {
        if (dropped == null) { return; }
        if (!dropped.isEntityAlive() || now - droppedAt > 200) { dropped = null; return; }
        if (now - droppedAt > 6 && (dropped.onGround || dropped.isInWater())) {
            EntityLivingBase e = dropped; dropped = null;
            if (e.isInWater()) { return; }
            // Whoever stands under him falls too.
            for (EntityLivingBase x : Frost.around(me, e.getPositionVector(), 3)) { if (x != e) { x.attackEntityFrom(Frost.blow(me), me.stats.melee.getStrength() * .5F); Frost.throwBack(x, x.posX - e.posX, x.posZ - e.posZ, .5, .3); } }
            e.hurtResistantTime = 0; e.fallDistance = 0;
            e.attackEntityFrom(DamageSource.FALL, me.stats.melee.getStrength() * 1.5F);
        }
    }

    // ---- his oldest trick

    void crashed() {
        if (!me.isEntityAlive()) { Frost.burst(me, me.posX, me.posY, me.posZ, 7 * me.size(), 0, 0); me.sound(SoundEvents.ENTITY_GENERIC_EXPLODE, 5, .5F); return; }
        me.sound(SoundEvents.ENTITY_GENERIC_EXPLODE, 4, .5F);
        Frost.burst(me, me.posX, me.posY, me.posZ, 5 * me.size(), 0, 0);
        step = 1; since = now;
    }
    private void feign() {
        if (step == 0) { if (me.mode() != EntityIceDragon.FALLS && lasts() > 5 || lasts() > 300) { me.mode(EntityIceDragon.STANDS); begin(Do.GROUND); landedAt = now; } return; }
        int close = 0;
        for (EntityLivingBase e : foes) { if (e.isEntityAlive() && e.getDistance(me) < 9) { close++; } }
        if (now % 20 == 0) { me.heal(me.getMaxHealth() * .012F); }
        if (lasts() > 45 && close >= 4 || lasts() > 220) {
            me.mode(EntityIceDragon.STANDS);
            say("rises");
            me.growl(9, .7F);
            Frost.burst(me, me.posX, me.posY, me.posZ, 12 * me.size(), me.stats.melee.getStrength() * 2, 1.3);
            Battles.scare(me, me.posX, me.posZ, 18, 70);
            me.sound(SoundEvents.BLOCK_GLASS_BREAK, 6, .4F);
            me.act = DragonPose.NONE; me.act(DragonPose.TAIL_SWEEP);
            breathAt = Math.min(breathAt, now + 30);
            landedAt = now; groundHurt = 0;
            begin(Do.GROUND);
        }
    }

    private void retreat() {
        if (step == 0) {
            if (!me.aloft()) { wings.takeOff(); since = now; step = 1; return; }
            step = 1;
        }
        if (step == 1) {
            if (lasts() < 25 && me.mode() == EntityIceDragon.HOVERS) { return; }
            Vec3d from = foesAt == null ? me.getPositionVector() : foesAt;
            Vec3d away = order == Order.AWAY && place != null ? place : ownAt != null && foesAt != null ? ownAt.add(ownAt.subtract(from).normalize().scale(70)) : new Vec3d(me.getStartXPos(), me.getStartYPos(), me.getStartZPos());
            if (away.distanceTo(from) < 60 && foesAt != null) { away = me.getPositionVector().add(me.getPositionVector().subtract(from).normalize().scale(110)); }
            a = away; step = 2; since = now;
        }
        wings.fly(a.addVector(0, 30, 0), Wings.FAST, 18);
        if (Math.hypot(me.posX - a.x, me.posZ - a.z) < 14 || lasts() > 400) { settle(a); }
    }

    // ---- quiet

    /** Down to rest near there; round and round while there is no room. */
    private void settle(Vec3d at) {
        if (!me.aloft()) { begin(Do.REST); return; }
        Vec3d p = at == null ? me.getPositionVector() : at;
        if (me.lesser()) { double q = me.getEntityId() * 2.4, w = 12 + me.getEntityId() % 4 * 5; p = p.addVector(Math.cos(q) * w, 0, Math.sin(q) * w); } // not one on top of the other
        Vec3d r = Wings.room(me.world, p.x, p.z, 16);
        if (r == null) { soarUntil = now + 100; a = p; begin(Do.CIRCLE); return; }
        a = r; begin(Do.CIRCLE); step = 5;
    }

    private void circle() {
        if (me.mode() == EntityIceDragon.STANDS || me.mode() == EntityIceDragon.SLEEPS || me.mode() == EntityIceDragon.LIES) { wings.takeOff(); return; }
        if (me.mode() == EntityIceDragon.HOVERS && lasts() < 26 && step != 5) { return; }
        if (step == 5) { // to a place to land
            double d = Math.hypot(me.posX - a.x, me.posZ - a.z);
            if (d > 30 && me.mode() != EntityIceDragon.HOVERS) { wings.fly(a.addVector(0, 13, 0), Wings.CRUISE, 9); } else { wings.land(a); }
            if (lasts() > 500) { step = 0; since = now; }
            return;
        }
        boolean busy = !foes.isEmpty() || order == Order.ATTACK || order == Order.BREATHE;
        Vec3d c = busy && foesAt != null ? foesAt : post();
        if (me.lesser()) { double q = me.getEntityId() * 2.4; c = c.addVector(Math.cos(q) * 14, me.getEntityId() % 5 * 2, Math.sin(q) * 14); }
        double high = busy ? shooters > 3 ? 34 : 24 : 27, round = busy ? 38 : own.size() > 8 ? 40 : 30;
        if (me.lesser()) { high *= .6; round *= .75; }
        double w = Math.atan2(me.posZ - c.z, me.posX - c.x), d = Math.hypot(me.posX - c.x, me.posZ - c.z);
        // Ahead on the ring; from far away straight there.
        double next = w + 14 / round * 1.6;
        Vec3d to = d > round * 2.2 ? c.addVector(0, high, 0) : new Vec3d(c.x + Math.cos(next) * round, c.y + high + Math.sin(now * .011) * 5, c.z + Math.sin(next) * round);
        wings.fly(to, busy ? Wings.FAST * .9 : Wings.CRUISE, 15);
        if (order == Order.ATTACK && place != null && foes.isEmpty() && Math.hypot(me.posX - place.x, me.posZ - place.z) < 45 && lasts() > 200) { order = Order.NONE; say("done"); }
        if (now < soarUntil) { return; }
        if (busy && !foes.isEmpty() && now % 5 == 0) { choose(); return; }
        if (!busy && lasts() > 300 && now % 20 == 0) {
            boolean marching = !me.lesser() && own.size() > 8 && marching();
            if (me.lesser() && Math.hypot(me.posX - post().x, me.posZ - post().z) > 45) { return; }
            if (order == Order.LAND || order == Order.SLEEP || !marching && (order != Order.FOLLOW || lordStands()) && (order == Order.GUARD ? lasts() > 1400 : lasts() > 700)) { settle(post()); }
        }
        if (me.ticksExisted % 26 == 0 && !me.world.isRemote && wings.pitch > 4) { me.sound(SoundEvents.ENTITY_ENDERDRAGON_FLAP, 4, .7F); }
    }
    private boolean marching() { int n = 0, k = 0; for (EntityNPCInterface e : own) { if (++k > 40) { break; } if (ArmyMarches.hasActiveOrder(e)) { n++; } } return n * 3 > k; }
    private EntityPlayer lordHere() { return lord == null ? null : me.world.getPlayerEntityByUUID(lord); }
    private boolean lordStands() { EntityPlayer p = lordHere(); return p == null || p.motionX * p.motionX + p.motionZ * p.motionZ < .003; }

    /** Where he belongs now. */
    private Vec3d post() {
        EntityPlayer p = order == Order.FOLLOW ? lordHere() : null;
        if (p != null) { return p.getPositionVector(); }
        if (me.lesser() && me.rider() != null) { Vec3d g = ArmyMarches.goal(me.rider()); if (g != null) { return g; } }
        if (order != Order.NONE && order != Order.FOLLOW && place != null) { return place; }
        if (own.size() > 5 && ownAt != null) { return ownAt; }
        return new Vec3d(me.getStartXPos(), me.getStartYPos(), me.getStartZPos());
    }

    private void rest() {
        if (!foes.isEmpty() && order != Order.LAND && order != Order.SLEEP && !(health() < .6F && foesAt != null && foesAt.distanceTo(me.getPositionVector()) > 60)) { roar(); return; }
        if (order == Order.ATTACK || order == Order.BREATHE || order == Order.AWAY) { up(); if (order == Order.AWAY) { begin(Do.RETREAT); } return; }
        Vec3d p = post();
        double d = Math.hypot(p.x - me.posX, p.z - me.posZ);
        if (d > (order == Order.FOLLOW || me.lesser() ? 34 : 60) || !me.lesser() && own.size() > 8 && marching()) { up(); return; }
        // A look at whoever is there; once in a while he stretches or flies a round.
        EntityPlayer q = me.world.getClosestPlayerToEntity(me, 22);
        me.aim(q == null ? null : new Vec3d(q.posX, q.posY + 1.5, q.posZ));
        wings.stand(q != null && off(q) > 95 ? q.getPositionVector() : null);
        if (now >= idleAt) {
            idleAt = now + 500 + me.getRNG().nextInt(900);
            if (lasts() > 300 && order != Order.LAND) {
                int k = me.getRNG().nextInt(4);
                if (k == 0) { me.bit(EntityIceDragon.SPREADS, true); me.act(DragonPose.ROAR); me.growl(5, .75F); }
                else if (k == 1 && !me.world.isDaytime() && order != Order.GUARD) { sleep(); }
                else if (k == 2) { up(); }
            }
        }
        if (me.act == DragonPose.NONE && me.is(EntityIceDragon.SPREADS)) { me.bit(EntityIceDragon.SPREADS, false); }
        if (order == Order.SLEEP) { sleep(); }
    }
    private double off(Entity e) { return Math.abs(MathHelper.wrapDegrees((MathHelper.atan2(e.posZ - me.posZ, e.posX - me.posX) * 180 / Math.PI) - 90 - wings.yaw)); }
    private void roar() {
        if (step == 0) { step = 1; since = now; me.bit(EntityIceDragon.SPREADS, true); me.act = DragonPose.NONE; me.act(DragonPose.ROAR); me.growl(10, .65F); Battles.scare(me, me.posX, me.posZ, 16, 40); }
        if (lasts() > 40) { up(); }
    }
    private void sleep() { me.mode(EntityIceDragon.SLEEPS); begin(Do.SLEEP); wings.stand(null); }
    private void sleeps() {
        boolean woken = !foes.isEmpty() && foesAt.distanceTo(me.getPositionVector()) < 55;
        if (woken || order != Order.SLEEP && (order != Order.NONE || me.world.isDaytime() && lasts() > 200 || own.size() > 8 && marching())) {
            me.mode(EntityIceDragon.STANDS); begin(Do.REST);
            if (woken) { say("woken"); }
        }
    }

    // ---- what is done to him

    void hurt(DamageSource s, float amount) {
        groundHurt += amount;
        if (s.isProjectile()) { shot += amount; }
        if (does == Do.SLEEP) { me.mode(EntityIceDragon.STANDS); if (order == Order.SLEEP) { order = Order.NONE; } begin(Do.REST); seenAt = -99; say("woken"); }
        if (s.getTrueSource() instanceof EntityPlayer && now - saidAt > 400) { say("hurt"); }
        // Let go: a strong blow opens his claws.
        if (holds != null && amount > me.getMaxHealth() * .03F) { let(); }
    }

    // ---- the general

    /** What he sees from above becomes an order for his men, unless a person leads them. */
    private void lead() {
        // M29: a person leads the army himself.
        if (noppes.npcs.rework.general.GeneralServer.led(me.getRwArmy(), me.world.getMinecraftServer().getWorld(0).getTotalWorldTime())) { war = War.NONE; return; }
        if (me.lesser() || !leads || me.getRwArmy().isEmpty() || !ArmyCommandService.enabled() || foes.isEmpty() || ownAt == null || own.size() < 6) { if (war != War.NONE && now - lastFoe > 400) { if (war == War.CHARGE) { say("won"); } war = War.NONE; struck = false; } return; }
        double d = Math.hypot(ownAt.x - foesAt.x, ownAt.z - foesAt.z);
        int fighting = 0;
        for (EntityNPCInterface n : own) { if (Battles.fights(n)) { fighting++; } }
        MinecraftServer server = me.world.getMinecraftServer();
        switch (war) {
            case NONE:
                if (fighting * 3 > own.size() || marching() || d > 110) { return; }
                struck = false; warAt = now;
                if (!lure(server, d)) { war = War.HOLD; say("holds"); }
                break;
            case HOLD:
                // From the ground he saw only the first of them; from above he counts again.
                if (!struck && fighting == 0 && now - warAt < 300 && lure(server, d)) { warAt = now; return; }
                if (struck || now - warAt > 500 || fighting > 0) { charge(server); }
                break;
            case LURE:
                if (now - warAt > 160 && (struck || d < luredFrom * .7) || now - warAt > 420) { charge(server); }
                break;
            default:
                if (fighting == 0 && d > 20 && now - warAt > 300) { charge(server); }
        }
    }
    /** Too many: they shall come after his men, and lose their order on the way. */
    private boolean lure(MinecraftServer server, double d) {
        if (foes.size() <= own.size() * 1.15 || d <= 26) { return false; }
        Vec3d back = ownAt.subtract(foesAt).normalize();
        if (!move(server, ownAt.x + back.x * 36, ownAt.z + back.z * 36, "PASSIVE", foesAt)) { return false; }
        war = War.LURE; luredFrom = d; say("lures");
        return true;
    }
    private void charge(MinecraftServer server) {
        warAt = now; charges++;
        boolean first = war != War.CHARGE;
        war = War.CHARGE;
        if (move(server, foesAt.x, foesAt.z, "ENGAGE", foesAt) && first) { say("charges"); me.growl(9, .7F); }
    }
    private boolean move(MinecraftServer server, double x, double z, String stance, Vec3d face) {
        double g = Wings.ground(me.world, x, z);
        if (Double.isNaN(g)) { return false; }
        double yaw = Math.toDegrees(Math.atan2(face.z - z, face.x - x)) - 90;
        ArmyCommandService.Reply r = ArmyCommandService.submitMove(server, ArmyActor.SYSTEM, me.getRwArmy(), me.world.provider.getDimension(), x, g, z, "freeforall", 1.1, stance, yaw, 0, false);
        if (!r.ok) { noppes.npcs.LogWriter.info("RWDRAGON order: " + r); }
        return r.ok;
    }

    // ---- people

    /** Whether he listens to this one. */
    boolean obeys(EntityPlayer p) {
        if (me.faction != null && me.faction.isAggressiveToPlayer(p)) { return false; }
        if (p.isCreative() || p.canUseCommand(2, "rwdragon") || p.getUniqueID().equals(lord)) { return true; }
        MinecraftServer s = me.world.getMinecraftServer();
        return me.faction != null && me.faction.isFriendlyToPlayer(p) || s != null && !me.getRwArmy().isEmpty() && ArmyCommandService.enabled() && ArmyCommandService.access(s, ArmyCommandService.actorFor(s, p.getUniqueID()), me.getRwArmy()).canCommand();
    }

    String order(Order o, Vec3d at, EntityPlayer p, String name) {
        if (p != null && !obeys(p)) { say("refuses"); return "refused"; }
        order = o; place = at; whom = name == null ? "" : name.toLowerCase(java.util.Locale.ROOT);
        if (p != null) { lord = p.getUniqueID(); }
        seenAt = -99;
        if (does == Do.STRAFE || does == Do.HOVER || does == Do.STOMP || does == Do.SNATCH) { stop(); }
        if (o == Order.LAND || o == Order.SLEEP) { if (at == null && p != null) { place = p.getPositionVector(); } if (me.aloft()) { stop(); settle(place); } else if (o == Order.SLEEP) { sleep(); } else { begin(Do.REST); } }
        else if (o == Order.GUARD && at == null) { place = p != null ? p.getPositionVector() : me.getPositionVector(); }
        else if (o == Order.AWAY) { begin(Do.RETREAT); }
        else if (o != Order.NONE && me.aloft() && does != Do.FEIGN) { begin(Do.CIRCLE); if (at != null) { a = at; } }
        if (does == Do.SLEEP && o != Order.SLEEP) { me.mode(EntityIceDragon.STANDS); begin(Do.REST); }
        return "ok";
    }

    /** M29: an order of the general, who had the right to give it: guard this place, or go for the enemies there. */
    public void command(boolean attack, Vec3d at, EntityPlayer by) {
        if (does == Do.RIDDEN) { return; }
        if (attack && order == Order.ATTACK && place != null && place.distanceTo(at) < 24) { place = at; return; }
        if (by != null) { lord = by.getUniqueID(); }
        order(attack ? Order.ATTACK : Order.GUARD, at, null, "");
    }

    boolean mounts(EntityPlayer p) {
        if (!me.getPassengers().isEmpty() || me.aloft() || does == Do.FEIGN || does == Do.GROUND) { return false; }
        if (!obeys(p)) { say("refuses"); return true; }
        if (me.mode() == EntityIceDragon.SLEEPS) { me.mode(EntityIceDragon.STANDS); }
        p.rotationYaw = me.rotationYaw;
        if (p.startRiding(me)) { lord = p.getUniqueID(); say("carries"); return true; }
        return false;
    }

    private static Field jumps;
    private static boolean jumps(EntityLivingBase e) {
        try {
            if (jumps == null) { jumps = ReflectionHelper.findField(EntityLivingBase.class, "isJumping", "field_70703_bu"); }
            return jumps.getBoolean(e);
        } catch (IllegalAccessException x) { return false; }
    }
    private void ridden(EntityPlayerMP p) {
        double y = Math.toRadians(p.rotationYaw), q = Math.toRadians(-p.rotationPitch), f = Math.cos(q);
        Vec3d look = new Vec3d(-Math.sin(y) * f, Math.sin(q), Math.cos(y) * f);
        boolean jump = jumps(p), on = p.moveForward > 0, back = p.moveForward < 0;
        double g = Wings.ground(me.world, me.posX, me.posZ), over = me.posY - (Double.isNaN(g) ? 0 : g);
        if (!me.aloft()) {
            if (jump) { wings.takeOff(); me.sound(SoundEvents.ENTITY_ENDERDRAGON_FLAP, 6, .6F); since = now; }
            else { wings.walk(me.getPositionVector().add(new Vec3d(look.x, 0, look.z).scale(12)), on ? .3 : back ? 0 : 0); }
        } else if (me.mode() == EntityIceDragon.HOVERS && lasts() < 18) { /* up first */ }
        else if (back) {
            if (over < 9 && !jump) { Vec3d r = Wings.room(me.world, me.posX, me.posZ, 5); if (r != null) { wings.land(r); } }
            else { wings.hover(me.getPositionVector().addVector(0, jump ? 6 : p.rotationPitch > 30 ? -6 : 0, 0), me.getPositionVector().add(look.scale(20))); }
        } else if (on || jump || me.mode() != EntityIceDragon.HOVERS) {
            Vec3d t = me.getPositionVector().add(look.scale(40)).addVector(0, jump ? 25 : 0, 0);
            if (p.rotationPitch > 28) { wings.dive(t, Wings.DIVE); } else { wings.fly(t, on ? Wings.FAST * 1.1 : Wings.CRUISE * .8, 2.5); }
        }
        // His fist forwards: breathe.
        if (p.isSwingInProgress && now >= breathAt) { blowAt = now + 34; }
        if (now < blowAt && breath < 120) {
            Vec3d m = me.mouth();
            net.minecraft.util.math.RayTraceResult hit = me.world.rayTraceBlocks(m, m.add(look.scale(40)), true);
            breathe(hit == null ? m.add(look.scale(40)) : hit.hitVec, 1.1F, 40, 2.8);
        } else if (breath > 0) { breathAt = now + breath / 2 + 10; stop(); me.aim(null); }
        else { me.aim(m(look)); }
        p.fallDistance = 0;
    }
    private Vec3d m(Vec3d look) { return me.mouth().add(look.scale(24)); }

    void say(String key, Object... with) {
        if (me.lesser()) { return; }
        boolean war = key.equals("strikes") || key.equals("snatches") || key.equals("drops");
        if (war && (now - saidAt < 260 || me.getRNG().nextInt(3) > 0) || key.equals("refuses") && now - saidAt < 60) { return; }
        saidAt = now;
        DragonTalk.line(me, key, with);
    }
    List<EntityLivingBase> foes() { return foes; }
    int own() { return own.size(); }
    int shooters() { return shooters; }
    Vec3d foesAt() { return foesAt; }
}
