package noppes.npcs.rework.rig;

import net.minecraft.command.CommandException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.roles.JobGuard;

// Constructor defaults precede saved NBT so editor changes survive.
public abstract class EntitySiegius extends EntityCustomNpc {
    private final String attack;
    /** Magic balls in flight (server only). */
    private final java.util.List<MagicOrb> orbs = new java.util.ArrayList<MagicOrb>();
    private final float baseWidth, baseHeight;
    /** Ticks of an attack in which it still turns after its enemy (every one is released after 7). */
    private static final int TURN_TICKS = 7;

    protected EntitySiegius(World world, String model, String name, String title, String attack,
                            float width, float height, int health, int strength, int range, int delay, int speed) {
        super(world);
        this.attack = attack;
        baseWidth = width;
        baseHeight = height;
        rwRig.model = model;
        display.setName(name);
        display.setTitle(title);
        stepHeight = 1.1F;
        ignoreFrustumCheck = true;
        updateHitbox();
        if (world.isRemote) { return; }
        stats.setMaxHealth(health);
        setHealth(health);
        stats.melee.setStrength(strength);
        stats.melee.setRange(range);
        stats.melee.setDelay(delay);
        stats.setAggroRange(32);
        ais.setWalkingSpeed(speed);
        ais.setRetaliateType(0);
        ais.setStopOnInteract(false);
        setFaction(2);
        faction = getFaction();
        advanced.attackOtherFactions = true;
        advanced.defendFaction = true;
        advanced.setJob(3);
        JobGuard guard = (JobGuard) jobInterface;
        for (EntityEntry entry : ForgeRegistries.ENTITIES.getValuesCollection()) {
            if (IMob.class.isAssignableFrom(entry.getEntityClass())) {
                guard.targets.add("entity." + entry.getName() + ".name");
            }
        }
        RigCreatureAssets.Pack pack = RigCreatureAssets.server().packs.get(model);
        if (pack != null) {
            try {
                CommandRwCreature.configure(this, pack, model);
            } catch (CommandException ex) {
                LogWriter.error(model + " pack rejected", ex);
            }
        }
    }

    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        // Vanilla /summon reads a sparse tag after construction. Start with the pack defaults
        // only for a new summon. Saved entities and clone data must retain editor changes.
        if (!tag.hasKey("ModRev") && !tag.hasKey("Pos") && !tag.hasKey("NpcJob") && !tag.hasKey("RwRig")) {
            NBTTagCompound defaults = new NBTTagCompound();
            writeEntityToNBT(defaults);
            defaults.merge(tag);
            tag = defaults;
        }
        super.readEntityFromNBT(tag);
    }

    @Override public void updateHitbox() {
        if (baseWidth == 0) { super.updateHitbox(); return; }
        float size = (display == null ? 1 : display.getSize() / 5F) * (rwRig == null ? 1 : rwRig.scale);
        width = display != null && !display.getHasHitbox() ? 1.0E-5F : baseWidth * size;
        height = baseHeight * size;
        World.MAX_ENTITY_RADIUS = Math.max(World.MAX_ENTITY_RADIUS, width / 2);
        setPosition(posX, posY, posZ);
    }

    @Override public void onUpdate() {
        // World.updateEntityWithOptionalForce increments ticksExisted before the first onUpdate.
        if (!world.isRemote && ticksExisted <= 1 && BlockPos.ORIGIN.equals(ais.startPos())) {
            ais.setStartPos(new BlockPos(this));
        }
        super.onUpdate();
        if (!world.isRemote && attacking()) {
            // An attack is made standing (or by its own lunge) and turned to the enemy until it is released.
            getNavigator().clearPath();
            EntityLivingBase enemy = getAttackTarget();
            if (enemy != null && rwRigPlayer.age() < turnTicks() && !isKilled()) { faceEntity(enemy, 40, 40); }
        }
        if (!orbs.isEmpty() && world instanceof WorldServer) {
            orbs.removeIf(o -> !o.tick(this, (WorldServer) world));
        }
        if (world.isRemote && casts() && !isKilled()) { aura(); }
    }

    private boolean casts() { return "cast_bolt".equals(attack); }

    /** Whether the clip being played can hurt someone (a wave or a taunt may be played on the move). */
    private boolean attacking() {
        AnimClip clip = rwRigPlayer.playing() ? rwRig.library().clipOrNull(rwRigPlayer.clip()) : null;
        if (clip == null) { return false; }
        for (AnimEvent e : clip.events) {
            if (e.type.equals("hit") || e.type.equals("magic_bolt")) { return true; }
        }
        return false;
    }

    /** With several balls in one clip it turns after its enemy until the last has left. */
    private int turnTicks() {
        int balls = 0;
        float last = 0;
        AnimClip clip = rwRig.library().clipOrNull(rwRigPlayer.clip());
        if (clip == null) { return TURN_TICKS; }
        for (AnimEvent e : clip.events) { if (e.type.equals("magic_bolt")) { balls++; last = Math.max(last, e.time); } }
        return balls > 1 ? (int) (last * 20) : TURN_TICKS;
    }

    /** The attack against this enemy when scripts are off (with scripts on the pack's script.js decides). */
    protected String attackOn(Entity target) { return attack; }

    /**
     * World place of the crystal: the marker {@code orb_tip} the model's builder bakes into every clip.
     * Null for a pack without it. Clients follow the drawn body, the server the direction of the attack.
     */
    private double[] crystal(String name, float time, float yaw) {
        AnimClip clip = rwRig.library(world.isRemote).clipOrNull(name);
        float[] marker = new float[Pose.POS + 3];
        if (clip == null || !clip.samplePosition("orb_tip", time, marker)) { return null; }
        double k = rwRig.scale * display.getSize() / 5.0 / 16, a = yaw * 0.017453292F;
        double side = -marker[Pose.POS] * k, up = marker[Pose.POS + 1] * k, forward = -marker[Pose.POS + 2] * k;
        return new double[]{posX - Math.sin(a) * forward - Math.cos(a) * side, posY + up,
                posZ + Math.cos(a) * forward - Math.sin(a) * side};
    }

    /** The crystal as this client draws it now, or null. */
    public double[] crystal(float partial) {
        boolean acting = rwRigPlayer.playing();
        return crystal(acting ? rwRigPlayer.clip() : rwRig.idle, ((acting ? rwRigPlayer.age() : ticksExisted) + partial) / 20F, renderYawOffset);
    }

    /** Client: motes rise from the crystal, a violet haze creeps round his feet. */
    private void aura() {
        double k = rwRig.scale * display.getSize() / 5.0;
        double[] orb = crystal(1);
        if (orb != null && (rwRigPlayer.playing() || rand.nextInt(3) == 0)) {
            boolean bright = rand.nextInt(3) == 0;
            world.spawnParticle(EnumParticleTypes.REDSTONE, orb[0] + rand.nextGaussian() * .16 * k, orb[1] + rand.nextGaussian() * .16 * k,
                    orb[2] + rand.nextGaussian() * .16 * k, bright ? .45 : .02, bright ? 1 : .72, bright ? 1 : .85);
        }
        if (orb != null && rand.nextInt(14) == 0) {
            world.spawnParticle(EnumParticleTypes.END_ROD, orb[0], orb[1], orb[2], rand.nextGaussian() * .012, .02, rand.nextGaussian() * .012);
        }
        if (rand.nextInt(4) == 0) {
            double a = rand.nextDouble() * Math.PI * 2, r = width * (.5 + rand.nextDouble() * .5);
            world.spawnParticle(EnumParticleTypes.SPELL_MOB, posX + Math.cos(a) * r, posY + .1, posZ + Math.sin(a) * r, .30, .03, .52);
        }
    }

    /** Casts a magic ball from the crystal at the target. */
    void launchOrb(EntityLivingBase target, float damage, float releaseTime, float splash) {
        double[] tip = crystal(rwRigPlayer.playing() ? rwRigPlayer.clip() : attack, releaseTime, rotationYaw);
        if (tip == null) {      // an older or custom pack: in front and above the right hand
            double k = rwRig.scale * display.getSize() / 5.0;
            double[] xz = RigEvents.local(this, .95 * k, .15 * k);
            tip = new double[]{xz[0], posY + 1.5 * k, xz[1]};
        }
        orbs.add(new MagicOrb(tip[0], tip[1], tip[2], target, damage, splash));
        RigNet.sendOrb(this, MagicOrb.encode(getEntityId(), target.getEntityId(), tip[0], tip[1], tip[2]));
    }

    @Override public boolean attackEntityAsMob(Entity target) {
        if (CustomNpcs.EnableScripting && script.isEnabled()) { return super.attackEntityAsMob(target); }
        return !rwRigPlayer.playing() && rwRigPlayer.play(this, attackOn(target), 0);
    }
}
