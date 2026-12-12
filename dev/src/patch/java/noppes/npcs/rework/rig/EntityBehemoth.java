package noppes.npcs.rework.rig;

import net.minecraft.command.CommandException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.IMob;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.roles.JobGuard;

/** Native CustomNPCs giant. Constructor defaults precede saved NBT so editor changes survive. */
public final class EntityBehemoth extends EntityCustomNpc {
    public static final ResourceLocation ID = new ResourceLocation("customnpcs", "behemoth");

    public EntityBehemoth(World world) {
        super(world);
        rwRig.model = "behemoth";
        display.setName("Behemoth");
        display.setTitle("Gallic Tribes");
        display.setBossbar(2);
        display.setBossColor(2);
        stepHeight = 1.1F;
        ignoreFrustumCheck = true;
        updateHitbox();
        if (world.isRemote) { return; }
        stats.setMaxHealth(500);
        setHealth(500);
        stats.melee.setStrength(50);
        stats.melee.setRange(5);
        stats.melee.setDelay(36);
        stats.setAggroRange(32);
        ais.setWalkingSpeed(2);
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
        RigCreatureAssets.Pack pack = RigCreatureAssets.server().packs.get("behemoth");
        if (pack != null) {
            try {
                CommandRwCreature.configure(this, pack, "behemoth");
            } catch (CommandException ex) {
                LogWriter.error("Behemoth pack rejected", ex);
            }
        }
    }

    @Override public void updateHitbox() {
        float size = (display == null ? 1 : display.getSize() / 5F) * (rwRig == null ? 1 : rwRig.scale);
        width = display != null && !display.getHasHitbox() ? 1.0E-5F : 2.8F * size;
        height = 5.75F * size;
        World.MAX_ENTITY_RADIUS = Math.max(World.MAX_ENTITY_RADIUS, width / 2);
        setPosition(posX, posY, posZ);
    }

    @Override public void knockBack(Entity source, float strength, double x, double z) {
        // Like the troll, the giant stands its ground.
    }

    @Override public void onUpdate() {
        if (!world.isRemote && ticksExisted == 0 && BlockPos.ORIGIN.equals(ais.startPos())) {
            ais.setStartPos(new BlockPos(this));
        }
        super.onUpdate();
        if (!world.isRemote && "log_swing".equals(rwRigPlayer.clip())) { getNavigator().clearPath(); }
    }

    @Override public boolean attackEntityAsMob(Entity target) {
        if (CustomNpcs.EnableScripting && script.isEnabled()) { return super.attackEntityAsMob(target); }
        return !rwRigPlayer.playing() && rwRigPlayer.play(this, "log_swing", 0);
    }
}
