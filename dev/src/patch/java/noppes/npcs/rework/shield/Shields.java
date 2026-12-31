package noppes.npcs.rework.shield;

import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * M36: NPCs use the shield in their left hand. In peace it hangs at his side; with an enemy near he raises it, and it stops arrows and blows from the
 * front; under a rain of arrows men who stand close hold them over their heads. A shield takes only so much at a time: axes and heavy weapons beat
 * it aside. Blows between two men of a battle of armies are parried there (battle.Battle.ward), all other damage comes here.
 */
public final class Shields {
    public static final int DOWN = 0, UP = 1, OVER = 2, BROKEN = 3;

    /** What one man knows of his shield; server. */
    public static final class Arm {
        final Guard guard;
        final Item item;
        long upUntil, openUntil, rainUntil, toldAt;
        Arm(Item item, Guard guard) { this.item = item; this.guard = guard; }
    }

    private Shields() { }

    private static boolean carries(EntityNPCInterface n) {
        return CustomNpcs.RwShields == 1 && n.isEntityAlive() && !n.rwClimbs() && n.rwLadder == 0 && !noppes.npcs.rework.smart.RoleSmart.on(n);
    }

    private static Arm arm(EntityNPCInterface n) {
        ItemStack s = n.getHeldItemOffhand();
        if (s.isEmpty()) { return n.rwShieldArm = null; }
        Arm a = n.rwShieldArm;
        if (a != null && a.item == s.getItem()) { return a; }
        if (!noppes.npcs.rework.entity.RwHitbox.isShield(s, n)) { return n.rwShieldArm = null; }
        ResourceLocation id = s.getItem().getRegistryName();
        return n.rwShieldArm = new Arm(s.getItem(), new Guard(Guard.size(id == null ? "" : id.getResourcePath()), n.world.getTotalWorldTime()));
    }

    /** Server, every tick of an NPC; looks four times a second. */
    public static void tick(EntityNPCInterface n) {
        if ((n.ticksExisted + n.getEntityId()) % 5 != 0) { return; }
        Arm a = n.getHeldItemOffhand().isEmpty() || !carries(n) ? null : arm(n);
        if (a == null) { n.rwShieldArm = null; n.rwShield(DOWN); return; }
        long now = n.world.getTotalWorldTime();
        if (now < a.openUntil) { n.rwShield(BROKEN); return; }
        EntityLivingBase foe = n.getAttackTarget();
        double away = foe == null || !foe.isEntityAlive() ? 1e9 : n.getDistance(foe);
        boolean melee = noppes.npcs.rework.battle.Battles.fights(n) ? noppes.npcs.rework.battle.Battles.close(n) : away < 6;
        if (now < a.rainUntil && !melee && !n.isRiding() && a.guard.size() >= Guard.USUAL && covered(n)) { n.rwShield(OVER); return; }
        if (melee || away < 18 || now < a.rainUntil) { a.upUntil = Math.max(a.upUntil, now + 30); }
        n.rwShield(now < a.upUntil ? UP : DOWN);
    }

    /** Somebody with a shield stands before him: he may hold his own over both. */
    private static boolean covered(EntityNPCInterface n) {
        float yaw = n.renderYawOffset * 0.017453292f;
        double lx = -MathHelper.sin(yaw), lz = MathHelper.cos(yaw);
        for (EntityNPCInterface o : near(n, 2.8)) {
            double dx = o.posX - n.posX, dz = o.posZ - n.posZ, d = Math.sqrt(dx * dx + dz * dz);
            if (d > 0.3 && (dx * lx + dz * lz) / d > 0.6) { return true; }
        }
        return false;
    }

    /** His own men with a shield, within r blocks. */
    private static List<EntityNPCInterface> near(EntityNPCInterface n, double r) {
        return n.world.getEntitiesWithinAABB(EntityNPCInterface.class, n.getEntityBoundingBox().grow(r, 1.5, r),
                o -> o != n && o.rwShieldArm != null && o.faction.id == n.faction.id && o.isEntityAlive());
    }

    /** His shield was beaten aside in a battle of armies. */
    public static void open(EntityNPCInterface n, int ticks) {
        Arm a = n.rwShieldArm;
        if (a == null) { return; }
        a.openUntil = n.world.getTotalWorldTime() + ticks;
        n.rwShield(BROKEN);
        n.playSound(SoundEvents.ITEM_SHIELD_BREAK, 0.9f, 0.9f + n.getRNG().nextFloat() * 0.2f);
    }

    /** Use the body carrying the shield, not the head tracking the last attacker. */
    public static double facing(EntityNPCInterface n, DamageSource source) {
        Entity by = source.getImmediateSource();
        double dx, dz;
        if (by != null && !source.isExplosion() && (source.isProjectile() || by != source.getTrueSource())
                && (by.motionX != 0 || by.motionZ != 0)) {
            dx = -by.motionX; dz = -by.motionZ;
        } else {
            net.minecraft.util.math.Vec3d at = source.getDamageLocation();
            if (at == null && by == null) { return -1; }
            dx = (at == null ? by.posX : at.x) - n.posX;
            dz = (at == null ? by.posZ : at.z) - n.posZ;
        }
        double yaw = Math.toRadians(n.renderYawOffset);
        return Guard.facing(-Math.sin(yaw), Math.cos(yaw), dx, dz);
    }

    /** What is left of this damage behind his shield; 0 = he feels nothing of it. */
    public static float behind(EntityNPCInterface n, DamageSource source, float damage) {
        if (damage <= 0 || !carries(n) || n.getHeldItemOffhand().isEmpty()) { return damage; }
        Entity by = source.getImmediateSource(), who = source.getTrueSource();
        if (by == null || source.isUnblockable() || source.isMagicDamage()) { return damage; }
        boolean shot = source.isProjectile() || by != who;
        if (!shot && n.rwFighter != null && by instanceof EntityNPCInterface && ((EntityNPCInterface) by).rwFighter != null) { return damage; }
        Arm a = arm(n);
        if (a == null) { return damage; }
        long now = n.world.getTotalWorldTime();
        int raised = now < a.openUntil ? BROKEN : n.rwShield() == BROKEN || n.rwFighter != null && n.rwShield() == DOWN ? UP : n.rwShield();
        // From where: a shot from where it flies, a blow from where its man stands.
        double dx = by.posX - n.posX, dz = by.posZ - n.posZ, v = Math.sqrt(by.motionX * by.motionX + by.motionZ * by.motionZ);
        double d = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
        double facing = facing(n, source);
        boolean falling = shot && by.motionY < 0 && -by.motionY > v * 0.45;
        if (source.isExplosion()) { return raised != DOWN && raised != BROKEN && Guard.covers(facing) ? damage * 0.55f : damage; }
        List<EntityNPCInterface> friends = shot && now > a.toldAt + 15 || Guard.chance(a.guard.size(), raised, shot, facing, falling, 2) > 0 ? near(n, shot ? 4 : 1.8) : java.util.Collections.<EntityNPCInterface>emptyList();
        if (shot) { // arrows are coming: he and those about him take cover
            a.rainUntil = now + 100;
            if (now > a.toldAt + 15) { a.toldAt = now; for (EntityNPCInterface o : friends) { o.rwShieldArm.rainUntil = now + 80; } }
        }
        int wall = 0;
        for (EntityNPCInterface o : friends) { if (o.getDistanceSq(n) < 3.3) { wall++; } }
        if (n.getRNG().nextFloat() >= Guard.chance(a.guard.size(), raised, shot, facing, falling, wall)) { return damage; }
        a.upUntil = now + 40;
        boolean heavy = !shot && who instanceof EntityLivingBase && heavy(((EntityLivingBase) who).getHeldItemMainhand());
        if (!a.guard.take(damage, shot, heavy, wall, now)) { open(n, 50); return damage * 0.5f; }
        n.playSound(SoundEvents.ITEM_SHIELD_BLOCK, shot ? 0.6f : 0.9f, 0.8f + n.getRNG().nextFloat() * 0.35f);
        if (n.rwShield() == DOWN) { n.rwShield(UP); }
        if (!shot && who instanceof EntityLivingBase && n.rwFighter == null && n.getRNG().nextInt(100) < 30 && n.getDistanceSq(who) < 9) { // pushes him off with the boss
            n.swingArm(EnumHand.OFF_HAND);
            ((EntityLivingBase) who).knockBack(n, 0.7f, -dx / d, -dz / d);
        }
        return 0;
    }

    private static boolean heavy(ItemStack s) {
        ResourceLocation id = s.isEmpty() ? null : s.getItem().getRegistryName();
        if (id == null) { return false; }
        String p = id.getResourcePath();
        return p.endsWith("axe") && !p.endsWith("pickaxe") || p.contains("axe_") || p.contains("hammer") || p.contains("mace") || p.contains("zweih") || p.contains("greatsword") || p.contains("halberd") || p.contains("club");
    }
}
