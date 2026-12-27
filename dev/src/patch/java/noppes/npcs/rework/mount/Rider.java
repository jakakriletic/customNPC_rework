package noppes.npcs.rework.mount;

import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.init.SoundEvents;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.army.ArmyMarches;
import noppes.npcs.rework.commandstaff.StaffOrder;
import noppes.npcs.rework.smart.RoleSmart;

/**
 * M28: any NPC on a horse he steers ({@code RwRiders}). The original gives the horse the path of a man, half as wide as the horse, so it sticks at the first
 * tree; here the horse goes its own way ({@link Reins}) to wherever the NPC wants to be. In a fight he gallops at his man, past him and round again; an archer
 * circles. Where no horse gets through (a house, dense wood) he gets off, fights on foot, and whistles for the horse afterwards. Smart NPCs have their own
 * saddle; armies steer their riders themselves and call {@link #march} for one who is stuck.
 */
public final class Rider {
    /** The horse he left standing, in the NPC's own data. */
    private static final String HORSE = "RwHorse";

    private final EntityNPCInterface npc;
    private final Reins reins;
    private AbstractHorse horse;
    private int notBefore, called, whistled = -1000, missing, noWay, pass, passAt, side = 1, homeAt;
    private double awayX, awayZ;
    /** The march asked him to find his own way, until when. */
    private int marchUntil = -1;

    private Rider(EntityNPCInterface npc) { this.npc = npc; reins = new Reins(npc); side = npc.getRNG().nextBoolean() ? 1 : -1; }

    private static Rider of(EntityNPCInterface npc) {
        if (npc.rwRider == null) { npc.rwRider = new Rider(npc); }
        return npc.rwRider;
    }

    /** After the NPC's own tick (server): the horse reads the reins in its next one. */
    public static void tick(EntityNPCInterface npc) {
        if (CustomNpcs.RwRiders != 1) { return; }
        if (!npc.isRiding()) { if (npc.getEntityData().hasKey(HORSE)) { of(npc).onFoot(); } return; }
        if (!(npc.getRidingEntity() instanceof AbstractHorse) || !npc.isEntityAlive()) { return; }
        if ((npc.ticksExisted + npc.getEntityId()) % 8 == 0) { of(npc).unwedge((AbstractHorse) npc.getRidingEntity()); }
        // A way the horse had taken up before he mounted would go on under him, against the reins and for nothing.
        AbstractHorse under = (AbstractHorse) npc.getRidingEntity();
        if (of(npc).led != under) { of(npc).led = under; Led.on(under); }
        if (!under.getNavigator().noPath()) { under.getNavigator().clearPath(); }
        over(npc, under);
        if (!ArmyMarches.rides(npc) || RoleSmart.on(npc)) { return; }
        of(npc).ride((AbstractHorse) npc.getRidingEntity());
    }

    /** In the air above an edge and at a bank a horse has hardly any push of its own: it would fall back to where it jumped, and jump again, and again. */
    private static void over(EntityNPCInterface npc, AbstractHorse h) {
        if (npc.moveForward < 0.01F) { return; }
        if (h.isInWater()) { if (h.collidedHorizontally && h.motionY < 0.42) { h.motionY = 0.42; } return; }
        if (h.onGround || h.motionY < -0.3) { return; }
        double x = -net.minecraft.util.math.MathHelper.sin(h.rotationYaw * 0.017453292F), z = net.minecraft.util.math.MathHelper.cos(h.rotationYaw * 0.017453292F);
        if (h.motionX * x + h.motionZ * z < 0.2) { h.motionX += x * 0.07; h.motionZ += z * 0.07; }
    }

    private AbstractHorse led;
    /** Keeps a horse busy with being led: only while some task runs does vanilla keep it from starting to panic or wander, and to look for a way, under its rider. */
    private static final class Led extends net.minecraft.entity.ai.EntityAIBase {
        private final AbstractHorse h;
        private Led(AbstractHorse h) { this.h = h; setMutexBits(8); }
        static void on(AbstractHorse h) {
            for (net.minecraft.entity.ai.EntityAITasks.EntityAITaskEntry e : h.tasks.taskEntries) { if (e.action instanceof Led) { return; } }
            h.tasks.addTask(-1, new Led(h));
        }
        @Override public boolean shouldExecute() { return h.getControllingPassenger() instanceof EntityNPCInterface; }
    }

    private void ride(AbstractHorse h) {
        if (horse != h) { horse = h; reins.take(); pass = 0; }
        if (marchUntil >= npc.ticksExisted) { hold(); return; }
        // The battle, the march and the command staff steer him.
        if (npc.rwFighter != null || npc.rwMarching || npc.rwStaffOrder != null && StaffOrder.active(npc)) { reins.yaw(npc.rotationYaw); reins.drop(); return; }
        EntityLivingBase t = npc.getAttackTarget();
        reins.halt();
        if (t != null && t.isEntityAlive() && npc.ais.onAttack == 0 && npc.ais.movementType == 0) { fight(h, t); }
        else { pass = 0; travel(h); }
        hold();
    }

    /**
     * A horse that stands partly inside a block (put there by a clone, a mounting, a blow against a slope) can neither step up nor walk out of it:
     * the game stops it at every edge. Up onto the block, or to the nearest place with room.
     */
    private void unwedge(AbstractHorse h) {
        boolean still = Math.abs(h.posX - wasX) + Math.abs(h.posZ - wasZ) < 0.1;
        wasX = h.posX; wasZ = h.posZ;
        if (!still && npc.ticksExisted > 20 || h.isRiding()) { return; }
        net.minecraft.util.math.AxisAlignedBB own = h.getEntityBoundingBox().shrink(0.02);
        if (h.world.getCollisionBoxes(null, own).isEmpty()) { return; }
        for (int r = 0; r <= 4; r++) { for (int up = 0; up < 5; up++) { for (int i = 0; i < (r == 0 ? 1 : 8); i++) {
            double a = i * Math.PI / 4, x = Math.cos(a) * r * 0.4, z = Math.sin(a) * r * 0.4, y = up * 0.5;
            if (r == 0 && up == 0 || !h.world.getCollisionBoxes(null, own.offset(x, y, z)).isEmpty()) { continue; }
            h.setPosition(h.posX + x, h.posY + y, h.posZ + z);
            h.motionY = 0;
            return;
        } } }
    }
    private double wasX, wasZ;

    /** What the horse sees of him. */
    private void hold() {
        float[] k = reins.keys();
        npc.moveStrafing = k[0];
        npc.moveForward = k[1];
    }

    // ---- in peace

    private void travel(AbstractHorse h) {
        double speed = npc.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue();
        Path p = npc.getNavigator().getPath();
        PathPoint end = p == null || npc.getNavigator().noPath() ? null : p.getFinalPathPoint();
        if (end != null) {
            double d = Math.hypot(end.x + 0.5 - h.posX, end.z + 0.5 - h.posZ);
            if (d < 1.2) { npc.getNavigator().clearPath(); return; }
            // At a walk where he strolls, at a canter where he has far to go.
            float v = (float) MathHelper.clamp(speed * (d > 14 ? 2.2 : 1.3), 0.2, 0.75);
            if (!reins.go(h, "path" + (end.x >> 2) + "," + (end.z >> 2), end.x + 0.5, end.z + 0.5, 1.5, v)) { npc.getNavigator().clearPath(); }
            return;
        }
        // Home again after a fight or a stroll; the original leaves riders where they are.
        if (npc.ais.returnToStart && !npc.hasOwner() && !npc.isInteracting() && npc.ais.getMovingType() == 0 && npc.ais.movementType == 0 && npc.ticksExisted > homeAt) {
            double x = npc.getStartXPos(), z = npc.getStartZPos(), d = Math.hypot(x - h.posX, z - h.posZ);
            if (d > (reins.moves() ? 1.5 : 4) && d < 160) { if (!reins.go(h, "home", x, z, 1.5, d > 12 ? 0.5F : 0.3F)) { homeAt = npc.ticksExisted + 400; reins.drop(); } return; }
            if (d <= 4) { npc.rotationYaw = reins.yaw(); return; }
        }
        reins.drop();
    }

    // ---- in a fight

    private void fight(AbstractHorse h, EntityLivingBase t) {
        if (StaffOrder.guarding(npc)) { return; }
        double dx = t.posX - h.posX, dz = t.posZ - h.posZ, d = Math.max(0.1, Math.hypot(dx, dz));
        Ride ride = new Ride(npc.world, false);
        int y = MathHelper.floor(h.posY + 0.2), melee = npc.stats.ranged.getMeleeRange();
        boolean bow = npc.inventory.getProjectile() != null && !(melee > 0 && d <= melee), open = d <= 26 && Math.abs(t.posY - h.posY) < 5 && ride.straight(h.posX, y, h.posZ, t.posX, t.posZ) >= 0;
        if (bow && d < npc.stats.ranged.getRange() * 0.85 && (npc.getEntitySenses().canSee(t))) {
            // Round him at a distance, shooting out of the turn.
            double a = MathHelper.atan2(h.posZ - t.posZ, h.posX - t.posX) + side * 0.5, r = MathHelper.clamp(d, 11, Math.max(12, npc.stats.ranged.getRange() * 0.6));
            if (!reins.free(ride, h, y, t.posX + Math.cos(a) * r, t.posZ + Math.sin(a) * r, 0.55F)) { side = -side; }
            noWay = 0;
            return;
        }
        if (pass == 0 && !open) {
            // Something in between: the way of a horse, or on foot from here.
            String key = "at" + t.getEntityId() + ":" + ((int) t.posX >> 3) + "," + ((int) t.posZ >> 3);
            boolean way = reins.go(h, key, t.posX, t.posZ, 2.5, 0.8F);
            if (!way || d < 16 && ++noWay > 160 || t.isInWater() && d < 6) {
                noWay = 0;
                if (d < 24) { down(200); } else { reins.drop(); npc.setAttackTarget(null); }
            }
            return;
        }
        if (d < 4) { noWay = 0; }
        double reach = Math.max(1.6, npc.stats.melee.getRange());
        if (pass == 0) {
            // At him, past his shoulder.
            double x = dx + (t.posX - t.prevPosX) * 4, z = dz + (t.posZ - t.prevPosZ) * 4, l = Math.max(0.5, Math.hypot(x, z)), off = Math.min(1.1, reach * 0.5) * side;
            boolean room = ride.run(h.posX, y, h.posZ, dx / d, dz / d, d + 4) > d + 2;
            reins.steer(h, h.posX + x - z / l * off, h.posZ + z + x / l * off, room || d > 6 ? 0.68F : d > reach ? 0.35F : 0.08F);
            if (++passAt > 120) { side = -side; passAt = 0; pass = 1; }
            else if (d < reach * 0.9 && room) { pass = 1; }
            if (pass == 1) { passAt = 0; awayX = x / l; awayZ = z / l; }
            return;
        }
        // Through and out, then round again.
        if (++passAt > 30 || d > 13) { pass = 0; passAt = 0; side = npc.getRNG().nextBoolean() ? 1 : -1; return; }
        if (!reins.free(ride, h, y, h.posX + awayX * 8, h.posZ + awayZ * 8, 0.68F)) { pass = 0; }
    }

    // ---- off and on

    /** Off the horse; it waits here. */
    public static void down(EntityNPCInterface npc, int ticks) { if (CustomNpcs.RwRiders == 1 && ArmyMarches.rides(npc)) { of(npc).horse = (AbstractHorse) npc.getRidingEntity(); of(npc).down(ticks); } }

    private void down(int ticks) {
        AbstractHorse h = horse;
        npc.getEntityData().setString(HORSE, h.getUniqueID().toString());
        npc.dismountRidingEntity();
        npc.updateHitbox();
        npc.stepHeight = 0.6F;
        npc.getNavigator().clearPath();
        h.getNavigator().clearPath();
        h.enablePersistence();
        h.setHomePosAndDistance(new BlockPos(h), 5);
        reins.drop();
        pass = 0;
        notBefore = npc.ticksExisted + ticks;
    }

    private AbstractHorse left() {
        if (horse != null && horse.isEntityAlive() && !horse.isDead && horse.world == npc.world && horse.getUniqueID().toString().equals(npc.getEntityData().getString(HORSE))) { return horse; }
        horse = null;
        if (npc.ticksExisted % 20 != 0 || !(npc.world instanceof WorldServer)) { return null; }
        try {
            Entity e = ((WorldServer) npc.world).getEntityFromUuid(UUID.fromString(npc.getEntityData().getString(HORSE)));
            if (e instanceof AbstractHorse && e.isEntityAlive()) { horse = (AbstractHorse) e; missing = 0; return horse; }
        } catch (IllegalArgumentException e) { missing = 99999; }
        if ((missing += 20) > 2400) { npc.getEntityData().removeTag(HORSE); missing = 0; }
        return null;
    }

    private void onFoot() {
        if (!npc.isEntityAlive() || RoleSmart.on(npc)) { return; }
        AbstractHorse h = left();
        if (h == null || npc.ticksExisted < notBefore) { return; }
        if (h.isBeingRidden() || h.isRiding()) { npc.getEntityData().removeTag(HORSE); return; }
        double d = h.getDistance(npc);
        EntityLivingBase t = npc.getAttackTarget();
        // Not while somebody is at him, nor for a man he will have reached on foot before that.
        if (npc.rwFighter != null || npc.rwClimb != null || t != null && t.isEntityAlive() && npc.getDistance(t) < 14 || npc.isInWater()) { return; }
        if (d < 2.6 && Math.abs(h.posY - npc.posY) < 2) {
            h.getNavigator().clearPath();
            if (npc.startRiding(h, true)) { npc.getEntityData().removeTag(HORSE); npc.getNavigator().clearPath(); h.detachHome(); horse = null; }
            return;
        }
        if (npc.ticksExisted - called > 100) { whistled = npc.ticksExisted; if (d < 60) { npc.world.playSound(null, npc.posX, npc.posY, npc.posZ, SoundEvents.ENTITY_HORSE_AMBIENT, net.minecraft.util.SoundCategory.NEUTRAL, 0.8F, 1.3F); } }
        called = npc.ticksExisted;
        h.detachHome();
        if (npc.ticksExisted % 10 == 0) { h.getNavigator().tryMoveToEntityLiving(npc, 1.8); }
        // As a wolf does: it turns up behind its master.
        if (npc.ticksExisted - whistled > 160 || d > 48 && npc.ticksExisted - whistled > 40) {
            whistled = npc.ticksExisted;
            BlockPos p = spot(4);
            if (p != null) { h.getNavigator().clearPath(); h.setPositionAndUpdate(p.getX(), p.getY(), p.getZ()); h.fallDistance = 0; }
        }
    }

    private BlockPos spot(int r) {
        Ride ride = new Ride(npc.world, false);
        double back = Math.toRadians(npc.rotationYaw - 90);
        for (int i = 0; i < 24; i++) {
            double a = back + (i % 2 == 0 ? 1 : -1) * (i / 2 % 6) * 0.5, d = r - i / 12;
            int x = (int) Math.round(npc.posX + Math.cos(a) * d), z = (int) Math.round(npc.posZ + Math.sin(a) * d), y = ride.level(x, MathHelper.floor(npc.posY + 0.1), z);
            if (y >= 0 && Math.abs(y - npc.posY) < 4 && !npc.world.getBlockState(new BlockPos(x, y, z)).getMaterial().isLiquid()) { return new BlockPos(x, y, z); }
        }
        return null;
    }

    /** The horse he left standing somewhere, for {@link CloneMounts#riderGone}. */
    static AbstractHorse waiting(EntityNPCInterface npc) {
        if (!npc.getEntityData().hasKey(HORSE) || !(npc.world instanceof WorldServer)) { return null; }
        try {
            Entity e = ((WorldServer) npc.world).getEntityFromUuid(UUID.fromString(npc.getEntityData().getString(HORSE)));
            return e instanceof AbstractHorse && !e.isBeingRidden() ? (AbstractHorse) e : null;
        } catch (IllegalArgumentException e) { return null; }
    }

    // ---- for a march that has lost him

    /** One tick of his own way to there; false when no horse finds one. */
    public static boolean march(EntityNPCInterface npc, double x, double z, float speed) {
        if (CustomNpcs.RwRiders != 1 || !ArmyMarches.rides(npc)) { return false; }
        Rider r = of(npc);
        AbstractHorse h = (AbstractHorse) npc.getRidingEntity();
        if (r.horse != h) { r.horse = h; r.reins.take(); }
        if (r.marchUntil < npc.ticksExisted - 1) { r.reins.yaw(npc.rotationYaw); }
        r.reins.halt();
        boolean ok = r.reins.go(h, "march" + ((int) x >> 3) + "," + ((int) z >> 3), x, z, 1.5, speed);
        r.marchUntil = ok ? npc.ticksExisted : -1;
        if (!ok) { r.reins.drop(); }
        return ok;
    }

    public static Vec3d where(EntityNPCInterface npc) { return (npc.isRiding() ? npc.getRidingEntity() : npc).getPositionVector(); }
}
