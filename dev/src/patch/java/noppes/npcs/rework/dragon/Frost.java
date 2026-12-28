package noppes.npcs.rework.dragon;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * What cold does. It gathers in whoever stands in it; first he grows slow, then he is ice: he stands still, and the first hard blow breaks the ice and hurts
 * him twice. Water under a breath freezes for a while, long enough for an army to cross. Nothing of the land is changed for good.
 */
public final class Frost {
    /** Cold in somebody, 0..100, and until when he is ice or cannot be ice again. */
    private static final class Cold { float much; int ice; int safe; Entity by; }
    private static final Map<EntityLivingBase, Cold> COLD = new HashMap<EntityLivingBase, Cold>();
    private static boolean installed;

    private Frost() { }

    public static void install() { if (!installed) { installed = true; MinecraftForge.EVENT_BUS.register(new Frost()); } }
    static void clear() { COLD.clear(); }
    /** For tests: how often somebody was breathed on, how many became ice, how much harm the cold did. */
    static int touched, iced; static double harm;

    /** Whom he may hurt: factions decide, players in creative never, monsters always. */
    public static boolean enemy(EntityNPCInterface me, Entity e) {
        if (!(e instanceof EntityLivingBase) || e == me || !e.isEntityAlive() || me.isPassenger(e) && me.getControllingPassenger() == e) { return false; }
        if (e instanceof EntityNPCInterface) {
            EntityNPCInterface o = (EntityNPCInterface) e;
            return me.faction != null && o.faction != null && !o.isKilled() && me.faction.id != o.faction.id && (me.faction.isAggressiveToNpc(o) || o.faction.isAggressiveToNpc(me) || o.getAttackTarget() == me);
        }
        if (e instanceof EntityPlayer) {
            EntityPlayer p = (EntityPlayer) e;
            return !p.isCreative() && !p.isSpectator() && me.faction != null && (me.faction.isAggressiveToPlayer(p) || me.getAttackTarget() == p || me.getRevengeTarget() == p);
        }
        // A horse is as good an enemy as its rider.
        if (e.getControllingPassenger() instanceof EntityNPCInterface) { return enemy(me, e.getControllingPassenger()); }
        return e instanceof IMob || e instanceof EntityLiving && ((EntityLiving) e).getAttackTarget() == me;
    }

    /** One moment in the breath: hurts, chills. */
    static boolean chill(EntityNPCInterface by, EntityLivingBase e, float damage, float cold) {
        if (!enemy(by, e)) { return false; }
        Cold c = COLD.get(e);
        if (c == null) { COLD.put(e, c = new Cold()); }
        c.by = by;
        if (damage > 0) {
            e.hurtResistantTime = 0;
            float had = e.getHealth();
            e.attackEntityFrom(new EntityDamageSource("mob", by).setMagicDamage(), damage);
            touched++; harm += Math.max(0, had - e.getHealth());
        }
        if (!e.isEntityAlive()) { return true; }
        if (e instanceof EntityIceDragon) { return true; }
        if (c.ice <= 0 && c.safe <= 0) {
            c.much += cold;
            if (c.much >= 100) { freeze(e, c, e instanceof EntityPlayer ? 34 : e.width > 1.2 ? 40 : 70); }
        }
        return true;
    }

    /** Ice at once, from a staff: not for the biggest, and not again so soon. @return whether he is ice now */
    public static boolean seize(Entity by, EntityLivingBase e, int ticks) {
        if (e instanceof EntityIceDragon || !e.isNonBoss() || e.width > 2.4) { return false; }
        Cold c = COLD.get(e);
        if (c == null) { COLD.put(e, c = new Cold()); }
        if (c.ice > 0 || c.safe > 0) { return false; }
        c.by = by;
        freeze(e, c, e instanceof EntityPlayer ? ticks * 2 / 3 : ticks);
        return true;
    }
    public static void freezeWater(World w, Vec3d at, int r) { for (int i = 0; i < 3; i++) { ice(w, at, r); } }

    private static void freeze(EntityLivingBase e, Cold c, int ticks) {
        c.much = 0; c.ice = ticks; iced++;
        e.world.playSound(null, e.posX, e.posY, e.posZ, SoundEvents.BLOCK_GLASS_PLACE, SoundCategory.HOSTILE, 1.2F, .5F + e.getRNG().nextFloat() * .2F);
        if (e instanceof EntityNPCInterface) { ((EntityNPCInterface) e).rwFrozen = ticks; noppes.npcs.rework.battle.Battles.freeze((EntityNPCInterface) e, ticks); }
        DragonNet.frozen(e, ticks);
    }
    /** The ice round him is gone; broken it takes a piece of him along. */
    private static void thaw(EntityLivingBase e, Cold c, boolean broken) {
        c.ice = 0; c.safe = 130; c.much = 0;
        if (e instanceof EntityNPCInterface) { ((EntityNPCInterface) e).rwFrozen = 0; }
        if (broken) { e.world.playSound(null, e.posX, e.posY, e.posZ, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.HOSTILE, 1.4F, .7F + e.getRNG().nextFloat() * .3F); }
        DragonNet.frozen(e, broken ? -1 : 0);
    }

    @SubscribeEvent public void hurt(LivingHurtEvent e) {
        Cold c = COLD.get(e.getEntityLiving());
        if (c == null || c.ice <= 0 || e.getSource().isMagicDamage() || e.getAmount() < 2) { return; }
        e.setAmount(e.getAmount() * 2);
        thaw(e.getEntityLiving(), c, true);
    }

    @SubscribeEvent public void tick(TickEvent.ServerTickEvent t) {
        if (t.phase != TickEvent.Phase.END || COLD.isEmpty()) { return; }
        for (Iterator<Map.Entry<EntityLivingBase, Cold>> i = COLD.entrySet().iterator(); i.hasNext(); ) {
            Map.Entry<EntityLivingBase, Cold> x = i.next();
            EntityLivingBase e = x.getKey();
            Cold c = x.getValue();
            if (!e.isEntityAlive()) { if (c.ice > 0) { DragonNet.frozen(e, -1); } i.remove(); continue; }
            if (c.ice > 0) {
                e.motionX = e.motionZ = 0; if (e.motionY > 0) { e.motionY = 0; }
                e.velocityChanged = e instanceof EntityPlayer;
                if (e instanceof EntityPlayer && c.ice % 10 == 0) { e.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 12, 6, false, false)); e.addPotionEffect(new PotionEffect(MobEffects.MINING_FATIGUE, 12, 3, false, false)); }
                if (e instanceof EntityLiving && !(e instanceof EntityNPCInterface)) { ((EntityLiving) e).getNavigator().clearPath(); }
                if (--c.ice == 0) { thaw(e, c, false); }
                continue;
            }
            if (c.safe > 0) { c.safe--; }
            if (c.much > 0) {
                if (c.much > 25 && e.ticksExisted % 10 == 0) { e.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 25, c.much > 60 ? 2 : 1, false, false)); }
                c.much -= .55F;
            } else if (c.safe <= 0) { i.remove(); }
        }
    }

    // ---- the breath

    /**
     * One tick of breath from the mouth towards a point. Everything along it is hurt; where it strikes the ground crystals grow.
     * @return where it struck
     */
    static Vec3d breathe(EntityNPCInterface me, Vec3d from, Vec3d to, float damage, float cold, double reach, double wide, int tick) {
        Vec3d d = to.subtract(from).normalize(), end = from.add(d.scale(reach));
        net.minecraft.util.math.RayTraceResult hit = me.world.rayTraceBlocks(from, end, true, true, false);
        if (hit != null && hit.hitVec != null) { end = hit.hitVec; }
        double l = Math.max(1, end.distanceTo(from));
        if (tick % 3 == 0) {
            AxisAlignedBB b = new AxisAlignedBB(from.x, from.y, from.z, end.x, end.y, end.z).grow(wide + 1);
            for (EntityLivingBase e : me.world.getEntitiesWithinAABB(EntityLivingBase.class, b)) {
                double ex = e.posX - from.x, ey = e.posY + e.height / 2 - from.y, ez = e.posZ - from.z, t = Math.max(0, Math.min(l, ex * d.x + ey * d.y + ez * d.z));
                double ax = ex - d.x * t, ay = ey - d.y * t, az = ez - d.z * t, r = .9 + wide * t / Math.max(8, l), in = t >= l - .5 ? wide * 1.5 : r;
                if (ax * ax + ay * ay + az * az < (in + e.width / 2) * (in + e.width / 2)) { chill(me, e, damage, e.width > 1.2 ? cold * .55F : cold); }
            }
        }
        if (hit != null && tick % 2 == 0) {
            DragonNet.spikes(me.world, end.x, end.y, end.z, (float) wide, 2 + me.getRNG().nextInt(2));
            ice(me.world, end, (int) Math.ceil(wide));
        }
        return end;
    }

    /** Water becomes ice that melts again by itself. */
    private static void ice(World w, Vec3d at, int r) {
        BlockPos c = new BlockPos(at.x, at.y, at.z);
        r++;
        for (int k = 0; k < 34; k++) {
            int dx = w.rand.nextInt(2 * r + 1) - r, dz = w.rand.nextInt(2 * r + 1) - r;
            if (dx * dx + dz * dz > r * r + 1) { continue; }
            BlockPos p = c.add(dx, 0, dz);
            for (int y = 1; y >= -1; y--) {
                BlockPos q = p.up(y);
                IBlockState s = w.getBlockState(q);
                if ((s.getBlock() == Blocks.WATER || s.getBlock() == Blocks.FLOWING_WATER) && s.getValue(net.minecraft.block.BlockLiquid.LEVEL) == 0 && w.isAirBlock(q.up())) {
                    // Nobody is shut in, and the neighbours are not told: a single block of this ice would melt at once.
                    if (!w.checkNoEntityCollision(new AxisAlignedBB(q))) { break; }
                    w.setBlockState(q, Blocks.FROSTED_ICE.getDefaultState(), 2);
                    w.scheduleUpdate(q, Blocks.FROSTED_ICE, 500 + w.rand.nextInt(300));
                    break;
                }
            }
        }
    }

    /** Cold breaks out all round: his landing, his rage, his end. */
    static int burst(EntityNPCInterface me, double x, double y, double z, double r, float damage, double lift) {
        DragonNet.burst(me.world, x, y, z, (float) r);
        int n = 0;
        for (EntityLivingBase e : me.world.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(x - r, y - 4, z - r, x + r, y + 5, z + r))) {
            double dx = e.posX - x, dz = e.posZ - z, d = Math.sqrt(dx * dx + dz * dz);
            if (d > r + e.width / 2 || damage <= 0 || !enemy(me, e)) { continue; }
            double k = 1 - .6 * d / r;
            chill(me, e, (float) (damage * k), (float) (60 * k));
            throwBack(e, dx / Math.max(.3, d), dz / Math.max(.3, d), lift * (.5 + k * .6), lift * .55 * k);
            n++;
        }
        return n;
    }

    public static void throwBack(EntityLivingBase e, double x, double z, double much, double up) {
        if (much <= 0 || !e.isEntityAlive()) { return; }
        if (e instanceof EntityNPCInterface && noppes.npcs.rework.battle.Battles.shoved((EntityNPCInterface) e, -x, -z, much * 1.6)) { if (up > .1) { e.motionY = Math.max(e.motionY, up); } return; }
        e.motionX = x * much; e.motionZ = z * much; e.motionY = Math.max(e.motionY, up); e.isAirBorne = true; e.velocityChanged = true;
    }

    /** Everybody hostile within so many blocks. */
    static List<EntityLivingBase> around(EntityNPCInterface me, Vec3d at, double r) {
        List<EntityLivingBase> l = me.world.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(at.x - r, at.y - r, at.z - r, at.x + r, at.y + r, at.z + r));
        for (Iterator<EntityLivingBase> i = l.iterator(); i.hasNext(); ) { EntityLivingBase e = i.next(); if (e.getPositionVector().squareDistanceTo(at) > r * r || !enemy(me, e)) { i.remove(); } }
        return l;
    }
    static DamageSource blow(EntityNPCInterface me) { return new EntityDamageSource("mob", me); }
}
