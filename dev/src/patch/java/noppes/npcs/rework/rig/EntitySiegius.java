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
    }

    @Override public boolean attackEntityAsMob(Entity target) {
        if (CustomNpcs.EnableScripting && script.isEnabled()) { return super.attackEntityAsMob(target); }
        return !rwRigPlayer.playing() && rwRigPlayer.play(this, attack, 0);
    }
}
