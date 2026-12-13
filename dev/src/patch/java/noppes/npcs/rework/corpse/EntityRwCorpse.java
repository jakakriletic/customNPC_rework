package noppes.npcs.rework.corpse;

import io.netty.buffer.ByteBuf;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import noppes.npcs.CustomNpcs;

/**
 * Dead body (13. 12. 2026, owner): what a fallen NPC with "Dead body" leaves on the ground. Not an NPC on
 * the server: no AI, no navigation, no health, no collision, no hitbox, never pushed or hurt; its tick only
 * checks its age every two seconds ({@link CustomNpcs#RwCorpseSeconds}). It carries the NPC's look (the same
 * spawn data a real NPC sends: skin or URL, model parts, size, armour, held items, rig) and a client draws a
 * stand-in NPC from it, lying as {@link CorpseLook} of its seed says. Saved with the chunk.
 */
public class EntityRwCorpse extends Entity implements IEntityAdditionalSpawnData {
    /** NBT of the look (EntityNPCInterface.writeSpawnData without role, job and clip). */
    public NBTTagCompound look = new NBTTagCompound();
    /** Registry name of the NPC's entity type (its renderer). */
    public String type = "customnpcs:customnpc";
    public int seed;
    /** World time it fell; the client plays the fall only for a fresh body. */
    public long born;
    public float yaw;
    /** NPC size 1..30, kept outside the look for the render box. */
    public int size = 5;
    /** Client: the stand-in NPC (created on first draw). */
    @SideOnly(Side.CLIENT)
    public Object standIn;

    public EntityRwCorpse(World world) {
        super(world);
        this.setSize(0.6F, 0.3F);
        this.noClip = true;
        this.isImmuneToFire = true;
    }

    @Override
    protected void entityInit() {
    }

    @Override
    public void onUpdate() {
        // No physics, no fire or water, no movement: lastTickPos is set by the world before this call.
        if (!this.world.isRemote && this.ticksExisted % 40 == 0 && expired(this.world.getTotalWorldTime(), CustomNpcs.RwCorpseSeconds)) {
            this.setDead();
        }
    }

    boolean expired(long now, int seconds) {
        return seconds > 0 && now - this.born > seconds * 20L;
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public boolean canBePushed() {
        return false;
    }

    @Override
    public void applyEntityCollision(Entity entityIn) {
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBox() {
        return null;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean canBeAttackedWithItem() {
        return false;
    }

    @Override
    public boolean isImmuneToExplosions() {
        return true;
    }

    @Override
    public boolean doesEntityNotTriggerPressurePlate() {
        return true;
    }

    @Override
    public EnumPushReaction getPushReaction() {
        return EnumPushReaction.IGNORE;
    }

    @Override
    public void move(net.minecraft.entity.MoverType type, double x, double y, double z) {
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound compound) {
        this.look = compound.getCompoundTag("Look");
        this.type = compound.hasKey("NpcType", 8) ? compound.getString("NpcType") : "customnpcs:customnpc";
        this.seed = compound.getInteger("Seed");
        this.born = compound.getLong("Born");
        this.yaw = compound.getFloat("BodyYaw");
        this.size = MathHelper.clamp(compound.getInteger("Size"), 1, 30);
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound compound) {
        compound.setTag("Look", this.look);
        compound.setString("NpcType", this.type);
        compound.setInteger("Seed", this.seed);
        compound.setLong("Born", this.born);
        compound.setFloat("BodyYaw", this.yaw);
        compound.setInteger("Size", this.size);
    }

    @Override
    public void writeSpawnData(ByteBuf buffer) {
        NBTTagCompound tag = new NBTTagCompound();
        this.writeEntityToNBT(tag);
        ByteBufUtils.writeTag(buffer, tag);
    }

    @Override
    public void readSpawnData(ByteBuf buffer) {
        NBTTagCompound tag = ByteBufUtils.readTag(buffer);
        if (tag != null) {
            this.readEntityFromNBT(tag);
        }
    }

    /** Client: the whole lying body, about two NPC heights around its feet (frustum test). */
    @Override
    @SideOnly(Side.CLIENT)
    public AxisAlignedBB getRenderBoundingBox() {
        double r = 2.1 * this.size / 5.0;
        return new AxisAlignedBB(this.posX - r, this.posY - 0.2, this.posZ - r, this.posX + r, this.posY + 0.3 + r * 0.6, this.posZ + r);
    }

    /** Client: seen as far as {@value #VIEW} blocks (times the entity distance option). */
    @Override
    @SideOnly(Side.CLIENT)
    public boolean isInRangeToRenderDist(double distanceSq) {
        double d = VIEW * getRenderDistanceWeight();
        return distanceSq < d * d;
    }

    public static final double VIEW = 128;
}
