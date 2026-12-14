package noppes.npcs.rework.mount;

import javax.annotation.Nullable;
import net.minecraft.entity.passive.EntitySkeletonHorse;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

/**
 * Clone mount (14. 12. 2026, owner): the horse a clone rider spawns on when its clone has
 * {@code RwCloneHorse {Type:"skeleton"}}. A skeleton horse with its own texture (vanilla skeleton by default;
 * the Elza army rider uses the LOTR-gear ice skeleton horse), health, speed and armour from the clone. It is a
 * war mount, not loot: its death drops nothing (no saddle, bones or experience), and it dies with its rider
 * ({@link CloneMounts}).
 */
public class EntityRwMount extends EntitySkeletonHorse {
    public static final String DEFAULT_TEXTURE = "minecraft:textures/entity/horse/horse_skeleton.png";
    private static final DataParameter<String> TEXTURE = EntityDataManager.createKey(EntityRwMount.class, DataSerializers.STRING);

    public EntityRwMount(World world) {
        super(world);
        this.experienceValue = 0;
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(TEXTURE, DEFAULT_TEXTURE);
    }

    public String getTexture() {
        return this.dataManager.get(TEXTURE);
    }

    public void setTexture(String texture) {
        this.dataManager.set(TEXTURE, texture == null || texture.isEmpty() ? DEFAULT_TEXTURE : texture);
    }

    @Override
    public void onDeath(DamageSource cause) {
        if (!this.world.isRemote && this.horseChest != null) {
            this.horseChest.clear();
        }
        super.onDeath(cause);
    }

    @Nullable
    @Override
    protected ResourceLocation getLootTable() {
        return null;
    }

    @Override
    protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound compound) {
        super.writeEntityToNBT(compound);
        compound.setString("RwMountTexture", this.getTexture());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound compound) {
        super.readEntityFromNBT(compound);
        this.setTexture(compound.getString("RwMountTexture"));
    }
}
