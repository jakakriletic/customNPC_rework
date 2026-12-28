package noppes.npcs.rework.air;

import java.util.List;
import java.util.Random;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.army.ArmyMarches;
import noppes.npcs.rework.battle.Battles;
import noppes.npcs.rework.dragon.EntityIceDragon;
import noppes.npcs.rework.dragon.Frost;

/**
 * M28: soldiers of the air. On the ground they are soldiers like all others; from there they go up by themselves. A man in a wingsuit is thrown high by a
 * charge of cold, sails over the lines and comes down with both feet on somebody behind them, first of all on those who shoot. With a bow he does not come
 * down: he sails round his prey, draws and shoots on the wing, and one charge after the other takes him up again. A winged one stays up, circles
 * and swoops. A wyvern rider brings his beast. Server only; the clients see {@link EntityNPCInterface#rwAir()}.
 */
public final class Flyer {
    public static final int NONE = 0, WINGSUIT = 1, WINGED = 2, WYVERN = 3;
    public static final String[] KINDS = {"none", "wingsuit", "winged", "wyvern"};
    /** What the clients see. */
    public static final int GROUND = 0, RISES = 1, GLIDES = 2, DIVES = 3, FLIES = 4, LANDS = 5, AIMS = 6;
    /** M32, archers in wingsuits: how wide they circle, from how low the next charge takes them up, how many charges they have, ticks of drawing the bow. */
    static final double ROUND = 17, LOW = 10;
    static final int CHARGES = 5, DRAW = 12;

    private final EntityNPCInterface me;
    private final Random rnd;
    private int state, since, now, ready, shootAt, shots, softUntil, swoops, idle, lookAt;
    private double vx, vy, vz, speed;
    private float yaw, pitch;
    private EntityLivingBase prey;
    private Vec3d goal;
    private int hand, charges, lost;
    private boolean looses;

    private Flyer(EntityNPCInterface me) { this.me = me; rnd = me.getRNG(); ready = me.ticksExisted + 20 + rnd.nextInt(30); hand = rnd.nextBoolean() ? 1 : -1; }

    /** Every tick of an NPC, after it has moved. */
    public static void tick(EntityNPCInterface npc) {
        if (npc.rwAirKind == NONE) { if (npc.rwFlyer != null) { npc.rwFlyer.down(); npc.rwFlyer = null; } return; }
        if (npc.rwFlyer == null) { npc.rwFlyer = new Flyer(npc); }
        npc.rwFlyer.tick();
    }
    /** Instead of walking. */
    public static boolean travels(EntityNPCInterface npc) {
        if (!npc.rwAloft || npc.rwFlyer == null || npc.rwFlyer.state == GROUND) { return false; }
        npc.rwFlyer.move();
        return true;
    }
    /** How fast he flies, per tick. */
    public double[] speed() { return state == GROUND ? new double[] {me.motionX, me.motionY, me.motionZ} : new double[] {vx, vy, vz}; }
    /** No harm from a landing. */
    public static boolean soft(EntityNPCInterface npc) { return npc.rwFlyer != null && (npc.rwAloft || npc.ticksExisted < npc.rwFlyer.softUntil); }

    public String text() { return KINDS[me.rwAirKind] + " state " + state + " for " + (now - since) + " ready in " + Math.max(0, ready - now) + " prey " + (prey == null ? "-" : prey.getName() + String.format(java.util.Locale.ROOT, " %.0f", me.getDistance(prey))) + " swoops " + swoops; }
    public static int jumps, kicks, hits, arrows;

    /** In the air only he himself looses his arrows, not the AI of a man on foot as well. A wyvern rider shoots like any rider. */
    public boolean looses() { return looses || state == GROUND || me.rwAirKind == WYVERN; }

    private boolean shooter() { return me.inventory.getProjectile() != null; }
    private void state(int s) { state = s; since = now; me.rwAir(me.rwAirKind << 4 | s); }

    private void tick() {
        now = me.ticksExisted;
        if (me.rwAirKind == WYVERN) { beast(); return; }
        if (!me.isEntityAlive() || me.isKilled() || me.rwFrozen > 0 || me.isRiding() || me.rwClimb != null) { if (state != GROUND) { down(); } return; }
        if (state == GROUND) {
            if ((now + me.getEntityId()) % 10 == 0 && now >= ready && !me.rwLed && me.rwSiege == null && !me.isInWater()) { think(); }
            return;
        }
        me.fallDistance = 0; me.rwAloft = true;
        if (now % 10 == 0) { me.getNavigator().clearPath(); if (prey != null && (!prey.isEntityAlive() || prey.world != me.world)) { prey = null; } }
        me.rotationYaw = me.renderYawOffset = me.rotationYawHead = yaw; me.rotationPitch = pitch;
        if (state == AIMS && prey != null) {
            // The body flies on, the bow looks at the prey: the clients take its direction from the head.
            me.rotationYawHead = turn(prey.getPositionVector());
            me.rotationPitch = (float) Math.toDegrees(Math.atan2(me.posY + me.getEyeHeight() - prey.posY - prey.height / 2, Math.max(.1, Math.hypot(prey.posX - me.posX, prey.posZ - me.posZ))));
        }
        if (me.rwAirKind == WINGSUIT) { suit(); } else { wings(); }
        if (me.world.isBlockLoaded(new BlockPos(me))) { return; }
        down();
    }

    private void up(EntityLivingBase p, Vec3d g) {
        prey = p; goal = g; jumps++;
        Battles.leave(me);
        me.rwAloft = true; shots = 0; lost = 0; charges = CHARGES; shootAt = now + 20;
        yaw = p == null && g == null ? me.rotationYaw : turn(p == null ? g : p.getPositionVector());
        vx = vz = 0; vy = me.rwAirKind == WINGSUIT ? 1.3 : .62; speed = .3;
        me.onGround = false; me.setPosition(me.posX, me.posY + .1, me.posZ);
        me.getNavigator().clearPath();
        sound(me.rwAirKind == WINGSUIT ? SoundEvents.ENTITY_FIREWORK_LAUNCH : SoundEvents.ENTITY_ENDERDRAGON_FLAP, me.rwAirKind == WINGSUIT ? 2 : 1, me.rwAirKind == WINGSUIT ? .7F : 1.5F);
        state(RISES);
    }
    /** Back to being a soldier on foot, wherever he is. */
    private void down() {
        if (state == GROUND) { return; }
        me.rwAloft = false; softUntil = me.ticksExisted + 60; me.fallDistance = 0; prey = null;
        ready = me.ticksExisted + (me.rwAirKind == WINGSUIT ? shooter() ? 140 + rnd.nextInt(100) : 360 + rnd.nextInt(260) : 60 + rnd.nextInt(60));
        me.motionX = vx * .3; me.motionY = Math.min(0, vy * .3); me.motionZ = vz * .3;
        me.rotationPitch = 0;
        state(GROUND);
    }
    private void sound(SoundEvent s, float volume, float p) { me.world.playSound(null, me.posX, me.posY, me.posZ, s, SoundCategory.HOSTILE, volume, p * (.9F + rnd.nextFloat() * .2F)); }

    // ---- where to

    private void think() {
        if (!me.world.canSeeSky(new BlockPos(me.posX, me.posY + me.height + .5, me.posZ))) { return; }
        boolean suit = me.rwAirKind == WINGSUIT;
        EntityLivingBase p = pick(suit && !shooter() ? 13 : 0, suit ? 62 : 46);
        if (p != null) { if (rnd.nextInt(suit ? 4 : 2) == 0) { up(p, null); } return; }
        Vec3d g = ArmyMarches.goal(me);
        if (g != null && Math.hypot(g.x - me.posX, g.z - me.posZ) > 48 && rnd.nextInt(4) == 0) {
            int id = me.getEntityId();
            up(null, g.addVector((id % 9 - 4) * 1.6, 0, (id / 9 % 7 - 3) * 1.6));
        }
    }
    /** Not everybody the same one; archers before others. */
    private EntityLivingBase pick(double near, double far) {
        List<EntityLivingBase> all = Battles.foes(me, far);
        EntityLivingBase t = me.getAttackTarget();
        if (all.isEmpty() && t == null && !ArmyMarches.isPassive(me) && now >= lookAt) {
            // No battle yet: from up there he sees further than the others.
            lookAt = now + 40;
            double r = Math.min(far, Math.max(44, me.stats.aggroRange * 2));
            for (EntityLivingBase e : me.world.getEntitiesWithinAABB(EntityLivingBase.class, me.getEntityBoundingBox().grow(r, 30, r))) { if (e.isEntityAlive() && Frost.enemy(me, e) && (e instanceof EntityNPCInterface || e instanceof EntityPlayer)) { all.add(e); } }
        }
        if (all.isEmpty() && t != null && t.isEntityAlive() && Frost.enemy(me, t)) { double d = me.getDistance(t); return d >= near && d <= far ? t : null; }
        EntityLivingBase best = null; double least = 1e9;
        int jump = Math.max(1, all.size() / 40);
        for (int i = rnd.nextInt(jump); i < all.size(); i += jump) {
            EntityLivingBase e = all.get(i);
            double d = me.getDistance(e);
            if (d < near || d > far || !e.isEntityAlive() || e.height > 5) { continue; }
            double v = Math.abs(d - (near + far) / 2) * .25 + rnd.nextDouble() * 16 - (e instanceof EntityNPCInterface && ((EntityNPCInterface) e).inventory.getProjectile() != null ? 12 : 0) - (e instanceof EntityPlayer ? 5 : 0);
            if (v < least) { least = v; best = e; }
        }
        return best;
    }
    private float turn(Vec3d p) { return (float) (MathHelper.atan2(p.z - me.posZ, p.x - me.posX) * 180 / Math.PI) - 90; }
    private void steer(Vec3d p, float most) { yaw += MathHelper.clamp(MathHelper.wrapDegrees(turn(p) - yaw), -most, most); }
    private static double ground(World w, double x, double z) { BlockPos p = new BlockPos(x, 64, z); return w.isBlockLoaded(p) ? w.getHeight(p.getX(), p.getZ()) : 0; }
    private double over() { return me.posY - ground(me.world, me.posX, me.posZ); }
    /** Speed along his nose. */
    private void ahead(double y) { double r = Math.toRadians(yaw); vx += (-Math.sin(r) * speed - vx) * .3; vz += (Math.cos(r) * speed - vz) * .3; vy += (y - vy) * .25; }
    /** How far the ground before him rises above what he needs. */
    private double wall() {
        double r = Math.toRadians(yaw), sx = -Math.sin(r), sz = Math.cos(r), top = 0;
        for (int d = 0; d <= 14; d += 4) { top = Math.max(top, ground(me.world, me.posX + sx * d, me.posZ + sz * d)); }
        return top + 2.6 - me.posY;
    }

    private void move() {
        me.motionX = vx; me.motionY = vy; me.motionZ = vz;
        me.move(MoverType.SELF, vx, vy, vz);
        me.prevLimbSwingAmount = me.limbSwingAmount; me.limbSwingAmount *= .7F;
    }

    // ---- wingsuit

    private void suit() {
        int k = now - since;
        Vec3d t = prey != null ? prey.getPositionVector() : goal;
        if (state == RISES) {
            vy *= .968; vx *= .95; vz *= .95; pitch = -70;
            double top = Math.max(me.posY - over(), t == null ? 0 : t.y);
            if (t != null) { steer(t, 12); }
            if (vy < .4 || me.posY > top + (goal != null ? 34 : 25) || me.collidedVertically && k > 2) { speed = .55; state(GLIDES); }
            return;
        }
        if (shooter() && state != LANDS) { circle(); return; }
        if (t == null) { if (state != LANDS) { prey = pick(8, 40); if (prey == null) { state(LANDS); } } }
        if (state == GLIDES && t != null) {
            double flat = Math.hypot(t.x - me.posX, t.z - me.posZ), dy = me.posY - t.y;
            steer(t, 5);
            speed = Math.min(goal != null ? 1.15 : 1.0, speed + .035);
            double w = wall();
            ahead(w > 0 ? Math.min(.3, .1 + w * .05) : -.2);
            if (w > 0) { speed = Math.max(.35, speed - .05); }
            pitch = w > 0 ? -8 : 14;
            if (goal != null) { if (flat < 5) { state(LANDS); } else if (over() < 3 && k > 20) { again(); } }
            else if (flat < 7 || dy / Math.max(1, flat) > 1.25) { state(DIVES); sound(SoundEvents.ITEM_ELYTRA_FLYING, .5F, 1.7F); }
            if (k > 240 || me.onGround && k > 3) { if (me.onGround) { touch(); } else if (state == GLIDES) { state(LANDS); } }
            if (me.collidedHorizontally) { vx = vz = 0; state(LANDS); }
            return;
        }
        if (state == DIVES && prey != null) {
            double dx = prey.posX + (prey.posX - prey.lastTickPosX) * 4 - me.posX, dy = prey.posY + prey.height * .55 - me.posY, dz = prey.posZ + (prey.posZ - prey.lastTickPosZ) * 4 - me.posZ, d = Math.max(.1, Math.sqrt(dx * dx + dy * dy + dz * dz));
            speed = Math.min(1.5, speed + .07);
            double v = Math.min(speed, d);
            vx += (dx / d * v - vx) * .45; vy += (dy / d * v - vy) * .45; vz += (dz / d * v - vz) * .45;
            yaw = turn(prey.getPositionVector()); pitch = (float) Math.toDegrees(Math.atan2(-dy, Math.hypot(dx, dz)));
            if (d < 1.6 + prey.width / 2) { kick(); return; }
            if (me.onGround || me.collidedHorizontally && k > 4) { touch(); } else if (k > 70) { state(LANDS); }
            return;
        }
        if (state != LANDS) { state(LANDS); }
        land();
    }
    /** M32: the archer. Round his prey in a slow sinking circle, the bow drawn towards it again and again; low over the ground the next charge. */
    private void circle() {
        if (state == RISES) { return; }
        if (ArmyMarches.isPassive(me)) { prey = null; }
        if (prey == null && (now + me.getEntityId()) % 10 == 0) {
            prey = pick(0, 62);
            if (prey != null) { goal = null; lost = 0; }
            else if (goal == null && (lost += 10) >= 60) { state(LANDS); return; }
        }
        if (prey == null && state == AIMS) { state(GLIDES); }
        Vec3d t = prey != null ? prey.getPositionVector() : goal;
        double w = wall(), low = LOW;
        if (t != null) {
            double flat = Math.hypot(t.x - me.posX, t.z - me.posZ);
            if (prey == null) {
                steer(t, 5); low = 4;
                if (flat < 5) { goal = null; state(LANDS); return; }
            } else {
                boolean far = flat > ROUND * 2;
                double a = Math.atan2(me.posZ - t.z, me.posX - t.x) + hand * .5;
                steer(far ? t : new Vec3d(t.x + Math.cos(a) * ROUND, 0, t.z + Math.sin(a) * ROUND), 5);
                aim(flat);
            }
        }
        double most = prey != null ? .62 : goal != null ? 1.1 : .5;
        speed += MathHelper.clamp(most - speed, -.03, .035);
        ahead(w > 0 ? Math.min(.35, .12 + w * .05) : -.075);
        pitch = w > 0 ? -8 : 8;
        if (me.collidedHorizontally) { hand = -hand; yaw += 90; vx = vz = 0; vy = .4; }
        if (me.onGround && now - since > 3 || me.isInWater()) { touch(); return; }
        if (over() < low && (state == GLIDES || prey == null)) {
            if (prey != null && charges-- <= 0) { state(LANDS); return; }
            again();
        }
    }
    /** Draws in time for the next arrow, holds, looses, spreads the suit again. */
    private void aim(double flat) {
        if (state == GLIDES) {
            if (now >= shootAt - DRAW && flat < Math.max(20, me.stats.ranged.getRange()) && flat > 3) {
                if (me.canEntityBeSeen(prey)) { state(AIMS); } else { shootAt = now + DRAW + 10; }
            }
        } else {
            if (now - since == DRAW) { loose(); }
            if (now - since >= DRAW + 4) { shootAt = now + Math.max(18, me.stats.ranged.getDelayMin() * 2 / 3) - 4 + rnd.nextInt(8); state(GLIDES); }
        }
    }
    /** Where his prey will be when the arrow comes down: from above and flat, not the high shot of a man on the ground. */
    public Vec3d ahead(EntityLivingBase e, float arrow) {
        double t = Math.min(30, me.getDistance(e) / Math.max(.3, arrow)), dx = e.posX - e.prevPosX, dz = e.posZ - e.prevPosZ;
        return dx * dx + dz * dz > 1 ? e.getPositionVector() : e.getPositionVector().addVector(dx * t, 0, dz * t);
    }
    private void loose() {
        shots++; arrows++;
        looses = true;
        try { me.attackEntityWithRangedAttack(prey, 0); } finally { looses = false; }
    }
    /** One more charge on the way to a far goal, or to stay up. */
    private void again() { vy = 1.1; sound(SoundEvents.ENTITY_FIREWORK_LAUNCH, 2, .7F); state(RISES); }
    private void land() {
        speed *= .93;
        ahead(Math.max(-.5, -.16 - over() * .05));
        pitch = -30;
        if (me.onGround || me.isInWater()) { touch(); } else if (now - since > 200) { down(); }
    }
    private void touch() { sound(SoundEvents.ENTITY_PLAYER_SMALL_FALL, 1, 1); down(); }

    /** Both feet and all his weight. */
    private void kick() {
        kicks++;
        EntityLivingBase p = prey;
        me.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
        p.hurtResistantTime = 0;
        p.attackEntityFrom(new EntityDamageSource("mob", me), me.stats.melee.getStrength() * 1.7F);
        for (Entity e : me.world.getEntitiesWithinAABBExcludingEntity(me, me.getEntityBoundingBox().grow(2, 1, 2))) {
            if (!(e instanceof EntityLivingBase) || !Frost.enemy(me, e)) { continue; }
            double dx = e.posX - me.posX + vx * 2, dz = e.posZ - me.posZ + vz * 2, d = Math.max(.2, Math.hypot(dx, dz));
            if (e != p) { e.attackEntityFrom(new EntityDamageSource("mob", me), me.stats.melee.getStrength() * .5F); }
            Frost.throwBack((EntityLivingBase) e, dx / d, dz / d, e == p ? 1.1 : .6, .28);
        }
        sound(SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.5F, .7F);
        vx *= .15; vz *= .15; vy = .22; speed = .1;
        state(LANDS);
        me.setAttackTarget(p.isEntityAlive() ? p : null);
    }
    private void shoot(Vec3d t, double flat) {
        if (now < shootAt || flat > Math.max(20, me.stats.ranged.getRange()) || flat < 3 || !me.canEntityBeSeen(prey)) { return; }
        shootAt = now + Math.max(16, me.stats.ranged.getDelayMin());
        loose();
        me.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
    }

    // ---- wings of his own

    private void wings() {
        int k = now - since;
        if (prey == null && goal == null && now % 10 == 0) { prey = pick(0, 48); idle = prey == null ? idle + 10 : 0; if (idle > 50 && state != LANDS) { state(LANDS); idle = 0; } }
        Vec3d t = prey != null ? prey.getPositionVector() : goal != null ? goal : me.getPositionVector();
        double flat = Math.hypot(t.x - me.posX, t.z - me.posZ);
        if (state == RISES) { vy = .5; vx *= .9; vz *= .9; pitch = -35; if (flat > 1) { steer(t, 10); } if (over() > 7 || k > 40) { state(FLIES); } return; }
        if (state == DIVES && prey != null) {
            double dx = prey.posX + (prey.posX - prey.lastTickPosX) * 3 - me.posX, dy = prey.posY + prey.height * .7 - me.posY, dz = prey.posZ + (prey.posZ - prey.lastTickPosZ) * 3 - me.posZ, d = Math.max(.1, Math.sqrt(dx * dx + dy * dy + dz * dz));
            speed = Math.min(1.15, speed + .06);
            double v = Math.min(speed, d);
            vx += (dx / d * v - vx) * .4; vy += (dy / d * v - vy) * .4; vz += (dz / d * v - vz) * .4;
            yaw = turn(prey.getPositionVector()); pitch = (float) Math.toDegrees(Math.atan2(-dy, Math.hypot(dx, dz)));
            if (d < 2 + prey.width / 2) {
                hits++; swoops++;
                me.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
                prey.hurtResistantTime = 0;
                prey.attackEntityFrom(new EntityDamageSource("mob", me), me.stats.melee.getStrength() * 1.3F);
                Frost.throwBack(prey, vx, vz, .7, .2);
                sound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1, .9F);
                if (rnd.nextInt(3) == 0) { prey = null; }
                state(FLIES); vy = .2; hand = -hand;
            } else if (k > 60 || me.collidedHorizontally || me.onGround) { state(FLIES); vy = .4; }
            return;
        }
        if (state == LANDS) { if (prey != null && k > 20) { state(FLIES); return; } land(); return; }
        if (state != FLIES) { state(FLIES); }
        double high = goal != null && prey == null ? 13 : shooter() ? 11 : 8, w = wall();
        double up = MathHelper.clamp((Math.max(ground(me.world, me.posX, me.posZ), t.y) + high + Math.sin(now * .06 + me.getEntityId()) - me.posY) * .08, -.35, .42);
        if (w > 0) { up = Math.max(up, .4); }
        if (prey != null) {
            // Round him, a little nearer when too far, away when too near.
            double round = shooter() ? 15 : 10, a = Math.atan2(me.posZ - t.z, me.posX - t.x) + hand * .55;
            steer(flat > round * 1.8 ? t : new Vec3d(t.x + Math.cos(a) * round, 0, t.z + Math.sin(a) * round), 7);
            speed += MathHelper.clamp((flat > round * 1.8 ? .8 : .5) - speed, -.03, .03);
            if (shooter()) { shoot(t, flat); } else if (k > 28 + (me.getEntityId() & 31) && flat < 26 && me.canEntityBeSeen(prey)) { state(DIVES); return; }
        } else if (goal != null) { steer(t, 6); speed = Math.min(.8, speed + .02); if (flat < 5) { goal = null; state(LANDS); } }
        else { speed *= .95; }
        ahead(up);
        pitch = (float) (speed * 18);
        if (me.collidedHorizontally) { vy = .4; }
        if (now % 14 == 0) { sound(SoundEvents.ENTITY_ENDERDRAGON_FLAP, .45F, 1.7F); }
    }

    // ---- a beast of his own

    private void beast() {
        if (me.getRidingEntity() instanceof EntityIceDragon) {
            boolean up = ((EntityIceDragon) me.getRidingEntity()).aloft();
            if (up && !me.rwAloft) { Battles.leave(me); }
            me.rwAirHad = true; me.rwAloft = up;
            return;
        }
        if (me.rwAloft) { me.rwAloft = false; softUntil = now + 100; }
        if (noppes.npcs.CustomNpcs.RwAnimCore != 1 || me.rwAirHad || now < 10 || now % 10 != 0 || !me.isEntityAlive() || me.isKilled() || me.isRiding() || !me.addedToChunk) { return; }
        EntityIceDragon d = EntityIceDragon.wyvern(me);
        if (d != null && me.startRiding(d, true)) { me.rwAirHad = true; }
    }
}
