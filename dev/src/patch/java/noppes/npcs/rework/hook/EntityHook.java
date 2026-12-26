package noppes.npcs.rework.hook;

import java.util.List;

import io.netty.buffer.ByteBuf;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.smart.Ships;

/** The claw at the end of the rope: flying, holding in a block, holding a body, or on its way back. */
public final class EntityHook extends Entity implements IEntityAdditionalSpawnData {
    public static final int FLY = 0, BLOCK = 1, YANK = 2, LEAP = 3, BACK = 4;
    public static final double SPEED = 3.4, RANGE = 48;
    private static final DataParameter<Byte> STATE = EntityDataManager.createKey(EntityHook.class, DataSerializers.BYTE);
    private static final DataParameter<Byte> FACE = EntityDataManager.createKey(EntityHook.class, DataSerializers.BYTE);
    private static final DataParameter<Integer> CAUGHT = EntityDataManager.createKey(EntityHook.class, DataSerializers.VARINT);

    /** Where it holds, exactly: the tracker's own positions lag a step behind. */
    private static final DataParameter<BlockPos> ANCHOR = EntityDataManager.createKey(EntityHook.class, DataSerializers.BLOCK_POS);
    private static final DataParameter<net.minecraft.util.math.Rotations> PART = EntityDataManager.createKey(EntityHook.class, DataSerializers.ROTATIONS);

    private int ownerId = -1;
    private EntityLivingBase owner;
    private Entity caught;
    /** The block it holds on to. */
    public BlockPos block;
    /** M22.3: the ship it holds on to and the place on her: it sails along. */
    Object hull;
    private Vec3d spot;
    public final Rope rope = new Rope();
    /** Ticks since it caught hold, for the looks and the reel. */
    public int held;
    private double flown;
    /** This side has seen the hit before the server told of it. */
    private int local = -1;

    public EntityHook(World w) { super(w); setSize(0.3F, 0.3F); ignoreFrustumCheck = true; }

    @Override protected void entityInit() { dataManager.register(STATE, (byte) FLY); dataManager.register(FACE, (byte) 1); dataManager.register(CAUGHT, -1); dataManager.register(ANCHOR, BlockPos.ORIGIN); dataManager.register(PART, new net.minecraft.util.math.Rotations(0, 0, 0)); }

    /** Throws it out of his eyes, so that it goes where the crosshair points; the rope is drawn from the hand. */
    public static EntityHook shoot(EntityLivingBase by, Vec3d way) {
        EntityHook old = Hooks.of(by);
        if (old != null) { old.setDead(); }
        EntityHook h = new EntityHook(by.world);
        h.owner = by;
        h.ownerId = by.getEntityId();
        way = way.normalize();
        h.setPosition(by.posX + way.x * 0.4, by.posY + by.getEyeHeight() - 0.15 + way.y * 0.4, by.posZ + way.z * 0.4);
        h.fly(way);
        by.world.spawnEntity(h);
        Hooks.put(by, h);
        by.world.playSound(null, by.posX, by.posY, by.posZ, SoundEvents.ENTITY_ARROW_SHOOT, SoundCategory.PLAYERS, 0.8F, 0.7F);
        by.world.playSound(null, by.posX, by.posY, by.posZ, SoundEvents.ITEM_ARMOR_EQUIP_CHAIN, SoundCategory.PLAYERS, 1F, 1.5F);
        return h;
    }

    private void fly(Vec3d way) {
        motionX = way.x * SPEED; motionY = way.y * SPEED; motionZ = way.z * SPEED;
        prevRotationYaw = rotationYaw = (float) Math.toDegrees(Math.atan2(way.x, way.z));
        prevRotationPitch = rotationPitch = (float) Math.toDegrees(Math.asin(way.y));
    }

    public int state() { int s = dataManager.get(STATE); return s == FLY && local >= 0 ? local : s; }
    void state(int s) { dataManager.set(STATE, (byte) s); }
    public boolean holds() { int s = state(); return s == BLOCK || s == LEAP || s == YANK; }
    public EnumFacing face() { return EnumFacing.getFront(dataManager.get(FACE)); }

    public EntityLivingBase owner() {
        if (owner == null && ownerId >= 0) { Entity e = world.getEntityByID(ownerId); if (e instanceof EntityLivingBase) { owner = (EntityLivingBase) e; } }
        return owner;
    }

    public Entity caught() {
        int id = dataManager.get(CAUGHT);
        if (id < 0) { return null; }
        if (caught == null || caught.getEntityId() != id) { caught = world.getEntityByID(id); }
        return caught;
    }

    /** Lets go; the claw comes back. */
    public void release() {
        if (world.isRemote) { local = BACK; return; }
        if (state() != BACK) { state(BACK); dataManager.set(CAUGHT, caught instanceof EntityItem ? caught.getEntityId() : -1); playSound(SoundEvents.ENTITY_LEASHKNOT_BREAK, 0.7F, 1.4F); }
    }

    @Override public void onUpdate() {
        prevPosX = lastTickPosX = posX; prevPosY = lastTickPosY = posY; prevPosZ = lastTickPosZ = posZ;
        prevRotationYaw = rotationYaw; prevRotationPitch = rotationPitch;
        firstUpdate = false;
        ticksExisted++;
        EntityLivingBase o = owner();
        if (o == null) { if (!world.isRemote || ticksExisted > 40) { setDead(); } return; }
        if (Hooks.of(o) != this) { if (Hooks.of(o) == null || world.isRemote) { Hooks.put(o, this); } else { setDead(); return; } }
        if (!world.isRemote && (!o.isEntityAlive() || o.world != world || !HookItem.is(Hooks.in(o)) || o.getDistanceSq(this) > 72 * 72 || o instanceof EntityPlayer && ((EntityPlayer) o).isSpectator())) { setDead(); return; }
        int s = state();
        if (world.isRemote && local == BACK && dataManager.get(STATE) == FLY && ticksExisted < 3) { local = -1; }
        switch (s) {
            case FLY: flight(o); break;
            case BLOCK:
                held++;
                if (world.isRemote) { anchored(o); }
                if (hull != null) {
                    if (block == null || Ships.of(world, block) != hull) { release(); break; }
                    Vec3d at = Ships.world(hull, spot);
                    setPosition(at.x, at.y, at.z);
                    rope.anchor(at);
                }
                if (!world.isRemote && (block == null || !grips(world, block))) { release(); break; }
                rope.follow(world, getPositionVector(), Hooks.grip(o));
                if (world.isRemote && (Hooks.keys == null || !Hooks.keys.mine(o))) { rope.seen(Hooks.grip(o), !o.onGround); }
                break;
            case YANK: held++; yank(o); break;
            case LEAP: held++; leap(o); break;
            default: back(o);
        }
    }

    private void anchored(EntityLivingBase o) {
        BlockPos p = dataManager.get(ANCHOR);
        if (dataManager.get(STATE) != BLOCK || p.equals(BlockPos.ORIGIN)) { return; }
        net.minecraft.util.math.Rotations q = dataManager.get(PART);
        Vec3d at = new Vec3d(p.getX() + q.getX(), p.getY() + q.getY(), p.getZ() + q.getZ());
        if (hull != null && p.equals(block)) { return; }
        block = p;
        Object ship = p.distanceSq(o.posX, o.posY, o.posZ) > 1e6 ? Ships.of(world, p) : null;
        if (ship != null) { hull = ship; spot = at; rope.start(Ships.world(ship, at), Hooks.grip(o)); return; }
        if (p.distanceSq(o.posX, o.posY, o.posZ) > 1e6) { return; }
        if (at.squareDistanceTo(getPositionVector()) > 0.0025) { setPosition(at.x, at.y, at.z); rope.start(at, Hooks.grip(o)); }
    }

    public static boolean grips(World w, BlockPos p) { return !w.isBlockLoaded(p) || w.getBlockState(p).getCollisionBoundingBox(w, p) != Block.NULL_AABB; }

    private void flight(EntityLivingBase o) {
        Vec3d a = getPositionVector(), b = a.addVector(motionX, motionY, motionZ);
        RayTraceResult r = world.rayTraceBlocks(a, b, false, true, false);
        if (r != null && r.typeOfHit == RayTraceResult.Type.BLOCK) { b = r.hitVec; } else { r = null; }
        RayTraceResult s = Ships.trace(world, a, b);
        if (s != null) { r = s; b = s.hitVec; }
        if (!world.isRemote) {
            Entity best = null;
            double low = 1e9;
            for (Entity e : world.getEntitiesWithinAABBExcludingEntity(this, new AxisAlignedBB(a.x, a.y, a.z, b.x, b.y, b.z).grow(1.2))) {
                if (!prey(o, e)) { continue; }
                AxisAlignedBB box = e.getEntityBoundingBox().grow(0.35);
                RayTraceResult c = box.calculateIntercept(a, b);
                double d = box.contains(a) ? 0 : c == null ? 1e9 : a.squareDistanceTo(c.hitVec);
                if (d < low) { low = d; best = e; }
            }
            if (best != null) { bite(o, best); return; }
        }
        setPosition(b.x, b.y, b.z);
        flown += a.distanceTo(b);
        if (r != null) {
            block = r.getBlockPos();
            motionX = motionY = motionZ = 0;
            rope.start(b, Hooks.grip(o));
            Vec3d in = b;
            if (r == s) { hull = Ships.of(world, block); in = spot = Ships.local(hull, b); }
            if (world.isRemote) { local = BLOCK; return; }
            dataManager.set(FACE, (byte) r.sideHit.getIndex());
            dataManager.set(PART, new net.minecraft.util.math.Rotations((float) (in.x - block.getX()), (float) (in.y - block.getY()), (float) (in.z - block.getZ())));
            dataManager.set(ANCHOR, block);
            state(BLOCK);
            IBlockState at = world.getBlockState(block);
            playSound(at.getBlock().getSoundType(at, world, block, this).getHitSound(), 1.2F, 0.8F);
            playSound(SoundEvents.BLOCK_ANVIL_LAND, 0.35F, 1.9F);
            WorldServer w = (WorldServer) world;
            w.spawnParticle(EnumParticleTypes.BLOCK_CRACK, posX, posY, posZ, 14, 0.1, 0.1, 0.1, 0.08, Block.getStateId(at));
            w.spawnParticle(EnumParticleTypes.CRIT, posX, posY, posZ, 9, 0.05, 0.05, 0.05, 0.35);
        } else if (flown > RANGE) { if (!world.isRemote) { release(); } else { local = BACK; } }
    }

    private boolean prey(EntityLivingBase o, Entity e) {
        if (e == o || e.isDead || e == o.getRidingEntity() || e.isPassenger(o) || e instanceof EntityHook) { return false; }
        if (e instanceof EntityItem) { return true; }
        if (!(e instanceof EntityLivingBase) || !e.isEntityAlive() || !e.canBeCollidedWith()) { return false; }
        if (e instanceof EntityPlayer) {
            EntityPlayer p = (EntityPlayer) e;
            if (p.isSpectator() || p.capabilities.disableDamage) { return false; }
            if (o instanceof EntityPlayer && (!((WorldServer) world).getMinecraftServer().isPVPEnabled() || !((EntityPlayer) o).canAttackPlayer(p))) { return false; }
        }
        if (e instanceof EntityNPCInterface) {
            EntityNPCInterface n = (EntityNPCInterface) e;
            if (n.isKilled() || o instanceof EntityNPCInterface && !Hooks.foes((EntityNPCInterface) o, n)) { return false; }
        }
        return true;
    }

    /** Too much of him to be pulled: then he is the anchor. */
    private static boolean heavy(Entity e) { return e.width * e.width * e.height > 5 || !e.isNonBoss() || e instanceof EntityLivingBase && ((EntityLivingBase) e).getMaxHealth() > 250; }

    private void bite(EntityLivingBase o, Entity e) {
        caught = e;
        dataManager.set(CAUGHT, e.getEntityId());
        middle(e);
        motionX = motionY = motionZ = 0;
        rope.start(getPositionVector(), Hooks.grip(o));
        if (e instanceof EntityItem) { state(BACK); playSound(SoundEvents.ENTITY_LEASHKNOT_PLACE, 1F, 1.3F); return; }
        EntityLivingBase t = (EntityLivingBase) e;
        // A shield turned to him throws the claw off.
        if (t.isActiveItemStackBlocking() && t.getLookVec().dotProduct(Hooks.grip(o).subtract(getPositionVector()).normalize()) > 0.3) {
            playSound(SoundEvents.ITEM_SHIELD_BLOCK, 1F, 0.9F);
            dataManager.set(CAUGHT, -1);
            caught = null;
            release();
            return;
        }
        boolean friend = o instanceof EntityPlayer && t instanceof EntityNPCInterface && ((EntityNPCInterface) t).faction.isFriendlyToPlayer((EntityPlayer) o);
        if (!friend) { t.attackEntityFrom(new EntityDamageSourceIndirect("arrow", this, o).setProjectile(), 2); }
        playSound(SoundEvents.ENTITY_LEASHKNOT_PLACE, 1.2F, 0.7F);
        playSound(SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 0.8F, 0.8F);
        if (heavy(t) || o.isSneaking() && o instanceof EntityPlayer) { state(LEAP); return; }
        state(YANK);
        if (t.isRiding()) { t.dismountRidingEntity(); }
        if (t.isElytraFlying() && t instanceof EntityPlayerMP) { ((EntityPlayerMP) t).clearElytraFlying(); }
        t.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 30, 2, false, false));
    }

    private void middle(Entity e) { setPosition(e.posX, e.posY + e.height * 0.6, e.posZ); }

    /** He comes flying: up out of cover, down from the wall, off his feet. */
    private void yank(EntityLivingBase o) {
        Entity e = caught();
        if (e != null) { middle(e); rope.follow(world, getPositionVector(), Hooks.grip(o)); }
        if (world.isRemote) { return; }
        if (e == null || !e.isEntityAlive() || e.world != world || held > 45) { release(); return; }
        Vec3d to = Hooks.grip(o).subtract(e.posX, e.posY + e.height * 0.6, e.posZ);
        double d = Math.sqrt(to.x * to.x + to.z * to.z), all = to.lengthVector();
        if (all < 2.3 || held > 6 && d < 2) { e.motionX *= 0.3; e.motionZ *= 0.3; e.velocityChanged = true; release(); return; }
        double v = Math.min(1.25, 0.35 + held * 0.14) * Math.min(1, all / 5 + 0.25);
        to = to.scale(1 / all);
        e.motionX = to.x * v;
        e.motionZ = to.z * v;
        // A little over the straight line, so that no step stops him.
        e.motionY = to.y * v + (held < 4 ? 0.16 : e.collidedHorizontally ? 0.35 : 0.07);
        e.fallDistance = Math.min(e.fallDistance, 3);
        e.velocityChanged = true;
        if (held % 4 == 0) { world.playSound(null, posX, posY, posZ, SoundEvents.BLOCK_TRIPWIRE_CLICK_ON, SoundCategory.PLAYERS, 0.5F, 1F + held * 0.02F); }
    }

    private void leap(EntityLivingBase o) {
        Entity e = caught();
        if (e != null) { middle(e); rope.anchor(getPositionVector()); rope.follow(world, getPositionVector(), Hooks.grip(o)); }
        if (!world.isRemote && (e == null || !e.isEntityAlive() || held > 60 || o.getDistanceSq(e) < Math.pow(2 + e.width / 2, 2))) { release(); }
    }

    private void back(EntityLivingBase o) {
        Vec3d to = Hooks.grip(o).subtract(getPositionVector());
        double d = to.lengthVector(), v = 3.2;
        rope.clear();
        if (d < v || ticksExisted > 400) {
            if (!world.isRemote) {
                if (caught instanceof EntityItem && !caught.isDead) { caught.setPosition(o.posX, o.posY + 0.3, o.posZ); ((EntityItem) caught).setNoPickupDelay(); }
                setDead();
            } else { setPosition(posX + to.x * 0.8, posY + to.y * 0.8, posZ + to.z * 0.8); }
            return;
        }
        to = to.scale(v / d);
        setPosition(posX + to.x, posY + to.y, posZ + to.z);
        if (!world.isRemote && caught instanceof EntityItem) { caught.setPosition(posX, posY, posZ); caught.motionX = caught.motionZ = 0; caught.motionY = 0.05; caught.velocityChanged = true; }
    }

    /** Half in the wall it holds on to, it would be black. */
    @Override @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT) public int getBrightnessForRender() {
        EntityLivingBase o = owner();
        Vec3d p = getPositionVector(), to = o == null ? p : Hooks.grip(o).subtract(p);
        double l = to.lengthVector();
        if (state() == BLOCK && l > 0.5) { p = p.add(to.scale(0.45 / l)); }
        return world.getCombinedLight(new BlockPos(p), 0);
    }

    @Override public void setDead() {
        super.setDead();
        if (owner != null && Hooks.of(owner) == this) { Hooks.put(owner, null); }
    }

    // ---- both sides fly it themselves; only where it holds counts from the server

    @Override public void setPositionAndRotationDirect(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        if (dataManager.get(STATE) == FLY && local < 0 && getDistanceSq(x, y, z) > 100) { setPosition(x, y, z); }
    }
    @Override public void setVelocity(double x, double y, double z) { }
    @Override public void notifyDataManagerChange(DataParameter<?> key) {
        super.notifyDataManagerChange(key);
        if (world.isRemote && STATE.equals(key) && dataManager.get(STATE) != FLY) { local = -1; if (rope.empty() && owner() != null) { rope.start(getPositionVector(), Hooks.grip(owner)); } }
    }

    @Override public void writeSpawnData(ByteBuf b) { b.writeInt(ownerId); b.writeFloat((float) (motionX / SPEED)); b.writeFloat((float) (motionY / SPEED)); b.writeFloat((float) (motionZ / SPEED)); }
    @Override public void readSpawnData(ByteBuf b) { ownerId = b.readInt(); Vec3d v = new Vec3d(b.readFloat(), b.readFloat(), b.readFloat()); if (v.lengthSquared() > 0.5) { fly(v); } }

    @Override public boolean writeToNBTOptional(NBTTagCompound n) { return false; }
    @Override public boolean writeToNBTAtomically(NBTTagCompound n) { return false; }
    @Override protected void readEntityFromNBT(NBTTagCompound n) { setDead(); }
    @Override protected void writeEntityToNBT(NBTTagCompound n) { }
    @Override protected boolean canTriggerWalking() { return false; }
    @Override public boolean canBeCollidedWith() { return false; }
    @Override public boolean isInRangeToRenderDist(double d) { return d < 160 * 160; }
}
