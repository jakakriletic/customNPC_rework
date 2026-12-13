package noppes.npcs.rework.rig;

import net.minecraft.command.CommandException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.IMob;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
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
        if (!world.isRemote && attack.equals(rwRigPlayer.clip())) { getNavigator().clearPath(); }
        if (!orbs.isEmpty() && world instanceof net.minecraft.world.WorldServer) {
            orbs.removeIf(o -> !o.tick(this, (net.minecraft.world.WorldServer) world));
        }
        if ("cast_bolt".equals(attack) && world instanceof net.minecraft.world.WorldServer && !isKilled()) {
            aura((net.minecraft.world.WorldServer) world);
        }
    }

    // Coordinates in the same model frame as GeoMesh. Older/custom packs may omit the marker.
    private double[] orbTip(String name, float time, double forward, double side, double up) {
        AnimClip clip = rwRig.library().clipOrNull(name);
        float[] marker = new float[Pose.POS + 3];
        if (clip != null && clip.samplePosition("orb_tip", time, marker)) {
            side = -marker[Pose.POS] / 16;
            up = marker[Pose.POS + 1] / 16;
            forward = -marker[Pose.POS + 2] / 16;
        }
        double scale = rwRig.scale * display.getSize() / 5.0;
        double[] xz = RigEvents.local(this, forward * scale, side * scale);
        return new double[]{xz[0], posY + up * scale, xz[1]};
    }

    /** The mage's aura: the staff orb glows and sparks, a violet haze rises round his feet. */
    private void aura(net.minecraft.world.WorldServer world) {
        double k = rwRig.scale * display.getSize() / 5.0;
        if (ticksExisted % 4 == 0) {
            boolean casting = attack.equals(rwRigPlayer.clip());
            double[] orb = orbTip(casting ? attack : rwRig.idle,
                    (casting ? rwRigPlayer.age() : ticksExisted) / 20F, .47, -.36, 2.4 * .77);
            MagicOrb.ball(world, orb[0], orb[1], orb[2], 2, .2 * k);
        }
        if (ticksExisted % 9 == 0) {
            world.spawnParticle(net.minecraft.util.EnumParticleTypes.SPELL_WITCH, posX, posY + .2, posZ, 2,
                    width * .5, .1, width * .5, 0);
        }
    }

    /** Casts a magic ball from the staff tip (in front and above the right hand) at the target. */
    void launchOrb(net.minecraft.entity.EntityLivingBase target, float damage, float releaseTime) {
        double[] tip = orbTip(attack, releaseTime, .95, .15, 2.4 * .62);
        orbs.add(new MagicOrb(tip[0], tip[1], tip[2], target, damage));
    }

    @Override public boolean attackEntityAsMob(Entity target) {
        if (CustomNpcs.EnableScripting && script.isEnabled()) { return super.attackEntityAsMob(target); }
        return !rwRigPlayer.playing() && rwRigPlayer.play(this, attack, 0);
    }
}
