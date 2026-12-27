package noppes.npcs.rework.dragon;

import net.minecraft.command.CommandException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityMultiPart;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.MultiPartEntityPart;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.rework.rig.CommandRwCreature;

/**
 * M28: the ice dragon. An NPC like any other for the editor, clones, factions and armies, but with a body, wings and a mind of its own:
 * {@link Wings} carry him, {@link DragonMind} decides, {@link Frost} is what his breath does, {@link DragonPose} is how he looks doing it.
 */
public final class EntityIceDragon extends EntityCustomNpc implements IEntityMultiPart {
    public static final ResourceLocation ID = new ResourceLocation("customnpcs", "ice_dragon");
    public static final int STANDS = 0, FLIES = 1, HOVERS = 2, DIVES = 3, SLEEPS = 4, FALLS = 5, LIES = 6;
    /** Bits beside the way he moves: his throat fills, he breathes, he looks at a place, wings open on the ground. */
    public static final int CHARGES = 8, BREATHES = 16, LOOKS = 32, SPREADS = 64;
    private static final DataParameter<Integer> STATE = EntityDataManager.createKey(EntityIceDragon.class, DataSerializers.VARINT);
    /** What he does now (low four bits) and how many times he has done something, so that the same act twice is seen twice. */
    private static final DataParameter<Integer> ACT = EntityDataManager.createKey(EntityIceDragon.class, DataSerializers.VARINT);
    private static final DataParameter<BlockPos> AIM = EntityDataManager.createKey(EntityIceDragon.class, DataSerializers.BLOCK_POS);
    private static final float WIDTH = 3.4F, HEIGHT = 3.6F;

    private final MultiPartEntityPart[] parts;
    /** Forward, to the right, up (blocks at his full size), for every part. */
    private static final double[][] PLACES = {{8.6, 0, 3.6}, {5, 0, 2.6}, {-4.6, 0, 1.8}, {-8.6, 0, 1.2}, {-.6, 4.4, 3.2}, {-.6, -4.4, 3.2}};
    final Wings wings;
    public final DragonMind mind;
    /** Server: the act going on and the tick it began. */
    int act, actAt;
    private int lies, crash;
    /** Client: everything between two pictures belongs to the renderer. */
    public Object look;

    public EntityIceDragon(World world) {
        super(world);
        parts = new MultiPartEntityPart[] {part("head", 2.2F, 2F), part("neck", 2F, 2F), part("tail", 2.2F, 1.8F), part("tail2", 1.8F, 1.4F), part("wing_r", 4F, 1.6F), part("wing_l", 4F, 1.6F)};
        wings = new Wings(this);
        mind = new DragonMind(this);
        rwRig.model = "ice_dragon";
        rwRig.scale = 2;
        display.setName("Mrazgaur");
        display.setTitle(noppes.npcs.CustomNpcs.RwSmartLanguage.equalsIgnoreCase("en") ? "The Old One of the Ice" : "Stari iz ledu");
        ignoreFrustumCheck = true;
        stepHeight = 1.6F;
        isImmuneToFire = false;
        updateHitbox();
        if (world.isRemote) { return; }
        stats.setMaxHealth(1600);
        setHealth(1600);
        stats.melee.setStrength(26);
        stats.melee.setRange(6);
        stats.melee.setDelay(24);
        stats.setAggroRange(64);
        stats.healthRegen = 1;
        stats.spawnCycle = 3;
        stats.rwDeadBody = false;
        stats.resistances.knockback = 2;
        stats.resistances.arrow = 1.35F;
        stats.resistances.explosion = 1.3F;
        ais.setWalkingSpeed(5);
        ais.movementType = 1; // no march and no line of battle for him: he goes his own way
        ais.setReturnsHome(false);
        ais.setStopOnInteract(false);
        display.setBossbar(2);
        display.setBossColor(1);
        setFaction(2);
        faction = getFaction();
        advanced.attackOtherFactions = true;
        advanced.defendFaction = true;
    }

    private MultiPartEntityPart part(String name, float w, float h) { return new MultiPartEntityPart(this, name, w, h); }

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(STATE, STANDS);
        dataManager.register(ACT, 0);
        dataManager.register(AIM, BlockPos.ORIGIN);
    }

    // ---- what the clients see

    public int mode() { return dataManager.get(STATE) & 7; }
    public boolean is(int bit) { return (dataManager.get(STATE) & bit) != 0; }
    public int actNow() { return dataManager.get(ACT); }
    public Vec3d aim() { BlockPos p = dataManager.get(AIM); return new Vec3d(p.getX() + .5, p.getY() + .5, p.getZ() + .5); }
    void mode(int m) { dataManager.set(STATE, dataManager.get(STATE) & ~7 | m); }
    void bit(int bit, boolean on) { int s = dataManager.get(STATE); dataManager.set(STATE, on ? s | bit : s & ~bit); }
    void aim(Vec3d v) { bit(LOOKS, v != null); if (v != null) { dataManager.set(AIM, new BlockPos(v.x, v.y, v.z)); } }
    /** Starts an act; nothing when another is still going on. */
    boolean act(int a) {
        if (act != DragonPose.NONE) { return false; }
        act = a; actAt = ticksExisted;
        dataManager.set(ACT, ((dataManager.get(ACT) >> 4) + 1 & 0xffffff) << 4 | a);
        return true;
    }
    public boolean aloft() { int m = mode(); return m == FLIES || m == HOVERS || m == DIVES || m == FALLS; }
    /** How big he is against the one the numbers were made for. */
    public double size() { return (display == null ? 1 : display.getSize() / 5.0) * (rwRig == null ? 1 : rwRig.scale / 2.0); }

    // ---- his body

    @Override public void updateHitbox() {
        if (parts == null) { super.updateHitbox(); return; }
        float k = (float) size();
        width = display != null && !display.getHasHitbox() ? 1.0E-5F : WIDTH * k;
        height = HEIGHT * k;
        World.MAX_ENTITY_RADIUS = Math.max(World.MAX_ENTITY_RADIUS, width / 2 + 1);
        setPosition(posX, posY, posZ);
    }
    @Override public Entity[] getParts() { return parts; }
    @Override public World getWorld() { return world; }
    @Override public boolean attackEntityFromPart(MultiPartEntityPart part, DamageSource source, float damage) {
        // His wings are tough skin, his skull is bone; under the neck the scales are thin.
        String n = part.partName;
        return attackEntityFrom(source, n.startsWith("wing") ? damage * .6F : n.equals("neck") ? damage * 1.4F : damage);
    }
    @Override public float getEyeHeight() { return height * .95F; }

    /** A place of his body in the world: forward, to the right, up, at his own size; turned with his nose. */
    public Vec3d at(double forward, double right, double up) {
        double k = size(), yaw = Math.toRadians(rotationYaw), pitch = aloft() ? Math.toRadians(-rotationPitch) : 0;
        double f = (forward * Math.cos(pitch) - (up - 3) * Math.sin(pitch)) * k, u = (3 + (up - 3) * Math.cos(pitch) + forward * Math.sin(pitch)) * k, r = right * k;
        return new Vec3d(posX - Math.sin(yaw) * f - Math.cos(yaw) * r, posY + u, posZ + Math.cos(yaw) * f - Math.sin(yaw) * r);
    }
    public Vec3d mouth() { int m = mode(); return m == HOVERS ? at(7.2, 0, 6.2) : aloft() ? at(9.4, 0, 3.6) : at(8.4, 0, 6.2); }

    private void parts() {
        boolean air = aloft();
        for (int i = 0; i < parts.length; i++) {
            MultiPartEntityPart p = parts[i];
            double[] q = PLACES[i];
            boolean wing = i > 3, off = isKilled() || wing && !air;
            Vec3d v = off ? new Vec3d(posX, posY + .5, posZ) : at(q[0], q[1], q[2] + (!air && i < 2 ? 2.2 - i : 0));
            p.prevPosX = p.lastTickPosX = p.posX; p.prevPosY = p.lastTickPosY = p.posY; p.prevPosZ = p.lastTickPosZ = p.posZ;
            p.setLocationAndAngles(v.x, v.y - p.height / 2 + .4, v.z, 0, 0);
        }
    }

    // ---- his ticks

    @Override public void onUpdate() {
        if (!world.isRemote && ticksExisted <= 1 && BlockPos.ORIGIN.equals(ais.startPos())) { ais.setStartPos(new BlockPos(this)); }
        super.onUpdate();
        if (!world.isRemote) {
            rotationYaw = wings.yaw; rotationPitch = -wings.pitch;
            rwAloft = aloft();
            if (act != DragonPose.NONE && ticksExisted - actAt >= DragonPose.LENGTH[act]) { act = DragonPose.NONE; }
            fallDistance = 0;
            extinguishInCold();
        }
        renderYawOffset = rotationYaw; prevRenderYawOffset = prevRotationYaw;
        rotationYawHead = rotationYaw; prevRotationYawHead = prevRotationYaw;
        parts();
    }
    private void extinguishInCold() { if (isBurning() && ticksExisted % 20 == 0) { extinguish(); } }

    @Override public void onLivingUpdate() {
        if (!world.isRemote && isEntityAlive()) { mind.tick(); }
        super.onLivingUpdate();
    }

    /** Neither the keys of other mods nor the walking of vanilla move him. */
    @Override public void travel(float strafe, float vertical, float forward) {
        if (world.isRemote) { return; }
        if (rwFrozen > 0) { rwFrozen = 0; } // ice does not hold him
        wings.tick();
    }
    void push(double x, double y, double z) { move(MoverType.SELF, x, y, z); }

    @Override public boolean attackEntityFrom(DamageSource source, float amount) {
        if (source == DamageSource.FALL || source == DamageSource.IN_WALL || source == DamageSource.CRAMMING) { return false; }
        if (source.isFireDamage()) { amount *= 1.5F; }
        Entity by = source.getTrueSource();
        if (by != null && (isPassenger(by) || by == this)) { return false; }
        boolean did = super.attackEntityFrom(source, amount);
        if (did && !world.isRemote) { mind.hurt(source, amount); }
        return did;
    }
    @Override public void knockBack(Entity source, float strength, double x, double z) { }
    @Override public boolean canBePushed() { return false; }
    @Override protected void collideWithEntity(Entity e) { }
    @Override public void fall(float distance, float modifier) { }
    @Override public boolean isOnLadder() { return false; }
    @Override public boolean canBreatheUnderwater() { return true; }
    @Override public boolean isPotionApplicable(PotionEffect e) { return false; }
    @Override protected boolean canDespawn() { return false; }
    @Override public void setAttackTarget(EntityLivingBase e) { super.setAttackTarget(e != null && !Frost.enemy(this, e) ? null : e); }

    // ---- his voice

    /** A wyvern: the beast of a rider, without a will of its own. */
    public boolean lesser() { return rwRig != null && "ice_wyvern".equals(rwRig.model); }
    /** The beast for this rider, already in the world beside him; null when there is no room. */
    public static EntityIceDragon wyvern(EntityNPCInterface rider) {
        EntityIceDragon d = new EntityIceDragon(rider.world);
        d.rwRig.model = "ice_wyvern"; d.rwRig.scale = .95F;
        d.display.setName("en".equalsIgnoreCase(noppes.npcs.CustomNpcs.RwSmartLanguage) ? "Ice Wyvern" : "Ledeni wyvern"); d.display.setTitle(""); d.display.setBossbar(0);
        d.stats.setMaxHealth(200); d.setHealth(200); d.stats.melee.setStrength(8); d.stats.resistances.knockback = 1.6F; d.stats.resistances.arrow = .5F; // archers are what they have to fear
        d.setFaction(rider.getFaction().id); d.faction = d.getFaction();
        d.setLocationAndAngles(rider.posX, rider.posY, rider.posZ, rider.rotationYaw, 0);
        d.ais.setStartPos(new BlockPos(rider));
        d.updateHitbox();
        return rider.world.spawnEntity(d) ? d : null;
    }
    public EntityNPCInterface rider() { Entity e = getPassengers().isEmpty() ? null : getPassengers().get(0); return e instanceof EntityNPCInterface && !held(e) ? (EntityNPCInterface) e : null; }
    void sound(SoundEvent s, float volume, float pitch) { if (lesser()) { volume *= .35F; pitch *= 1.6F; } world.playSound(null, posX, posY + 3, posZ, s, SoundCategory.HOSTILE, volume, pitch * (.94F + rand.nextFloat() * .12F)); }
    void growl(float volume, float pitch) { sound(SoundEvents.ENTITY_ENDERDRAGON_GROWL, volume, pitch); }
    @Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.ENTITY_ENDERDRAGON_HURT; }
    @Override public SoundEvent getDeathSound() { return null; }
    @Override protected float getSoundVolume() { return 5; }

    // ---- riders

    @Override public boolean processInteract(EntityPlayer p, EnumHand hand) {
        if (hand == EnumHand.MAIN_HAND && p.getHeldItemMainhand().isEmpty() && !p.isSneaking() && !p.isRiding() && !isKilled()) {
            if (world.isRemote) { return true; }
            if (mind.mounts(p)) { return true; }
        }
        return super.processInteract(p, hand);
    }
    @Override public Entity getControllingPassenger() { return getPassengers().isEmpty() ? null : getPassengers().get(0); }
    @Override public boolean canPassengerSteer() { return false; }
    @Override public void updatePassenger(Entity e) {
        if (!isPassenger(e)) { return; }
        Vec3d v = held(e) ? at(1.2, 0, .2).addVector(0, -e.height, 0) : at(.9, 0, 4.55);
        e.setPosition(v.x, v.y + e.getYOffset(), v.z);
        e.fallDistance = 0;
    }
    /** Carried in his claws, not on his back. */
    public boolean held(Entity e) { return world.isRemote ? DragonNet.holds(this, e) : mind.holds == e; }
    @Override public double getMountedYOffset() { return 4.4 * size(); }
    @Override public boolean shouldRiderSit() { return true; }
    @Override public boolean canRiderInteract() { return true; }
    @Override public boolean shouldDismountInWater(Entity rider) { return false; }

    // ---- his end: he falls out of the sky, lies there, and the ice in him breaks

    @Override public void onDeath(DamageSource s) {
        if (!world.isRemote) {
            mind.ended();
            removePassengers();
            growl(8, .55F);
            mode(aloft() ? FALLS : LIES);
            bit(CHARGES, false); bit(BREATHES, false); bit(LOOKS, false); bit(SPREADS, false);
        }
        super.onDeath(s);
    }
    @Override public void onDeathUpdate() {
        if (world.isRemote) { deathTime = Math.min(deathTime + 1, 18); return; }
        int m = mode();
        if (m == FALLS && ++crash < 400) { deathTime = 1; return; }
        if (m != LIES) { mode(LIES); }
        if (++lies < 170) { deathTime = 1; return; }
        if (lies == 170) {
            Frost.burst(this, posX, posY + 1.5, posZ, 9 * size(), 0, 0);
            sound(SoundEvents.BLOCK_GLASS_BREAK, 6, .5F);
        }
        deathTime = Math.max(deathTime, 19);
        super.onDeathUpdate();
    }
    @Override public void reset() { lies = crash = 0; super.reset(); if (!world.isRemote && mind != null) { mode(STANDS); mind.fresh(); } }

    // ---- keeping him

    @Override public void readEntityFromNBT(NBTTagCompound c) {
        // A sparse tag of /summon starts from what he is by nature.
        if (!c.hasKey("ModRev") && !c.hasKey("Pos") && !c.hasKey("NpcJob") && !c.hasKey("RwRig")) {
            NBTTagCompound d = new NBTTagCompound();
            writeEntityToNBT(d);
            d.merge(c);
            c = d;
        }
        super.readEntityFromNBT(c);
        if (!"ice_dragon".equals(rwRig.model) && !lesser()) { rwRig.model = "ice_dragon"; rwRig.scale = 2; }
        rwRig.idle = "idle"; rwRig.walk = rwRig.hurt = rwRig.death = "";
        if (!world.isRemote) {
            wings.yaw = rotationYaw;
            mind.read(c.getCompoundTag("RwDragon"));
            int m = c.getCompoundTag("RwDragon").getInteger("Mode");
            mode(isEntityAlive() ? m == SLEEPS ? SLEEPS : m >= FLIES && m <= DIVES ? HOVERS : STANDS : LIES);
        }
        updateHitbox();
    }
    @Override public void writeEntityToNBT(NBTTagCompound c) {
        super.writeEntityToNBT(c);
        if (mind != null) { NBTTagCompound d = mind.write(); d.setInteger("Mode", mode()); c.setTag("RwDragon", d); }
    }
    @Override public void setLocationAndAngles(double x, double y, double z, float yaw, float pitch) { super.setLocationAndAngles(x, y, z, yaw, pitch); if (wings != null) { wings.yaw = yaw; } }

    @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    @Override public boolean isInRangeToRenderDist(double d) { return d < 320 * 320; }
    @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    @Override public AxisAlignedBB getRenderBoundingBox() { return getEntityBoundingBox().grow(12 * size(), 9 * size(), 12 * size()); }
}
