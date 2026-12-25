package noppes.npcs.rework.siege;

import io.netty.buffer.ByteBuf;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData;

/**
 * M20: a siege ladder leaned against a wall ({@code customnpcs:siege_ladder}). A picture with a place: no blocks, no
 * collision; who climbs it and when is decided by {@link noppes.npcs.rework.army.Siege}. Players climb it by walking against it.
 * Never saved: after a restart the army raises its ladders anew.
 */
public class EntitySiegeLadder extends Entity implements IEntityAdditionalSpawnData {
    public static final int RAISING = 0, UP = 1, FALLING = 2;
    /** Ticks it takes to raise it, and to hit the ground. */
    public static final int RAISE = 38, FALL = 24;
    private static final DataParameter<Byte> STATE = EntityDataManager.createKey(EntitySiegeLadder.class, DataSerializers.BYTE);
    /** Line of a climber's feet from the ground (this entity's place) to the top, relative to it. */
    public float dx, dy, dz;
    /** Client: when the state changed. */
    public int since;
    private byte seen = -1;
    /** Client: what a standing ladder does for the player and the men at its foot. */
    public static java.util.function.Consumer<EntitySiegeLadder> client;

    public EntitySiegeLadder(World world) {
        super(world);
        setSize(0.5F, 0.5F);
        noClip = true; isImmuneToFire = true; ignoreFrustumCheck = false;
    }

    public EntitySiegeLadder(World world, double[] way) {
        this(world);
        setPosition(way[0], way[1], way[2]);
        dx = (float) (way[3] - way[0]); dy = (float) (way[4] - way[1]); dz = (float) (way[5] - way[2]);
    }

    @Override protected void entityInit() { dataManager.register(STATE, (byte) RAISING); }
    public int state() { return dataManager.get(STATE); }
    public void state(int s) { dataManager.set(STATE, (byte) s); }
    /** Horizontal direction to the wall, in degrees as an entity's yaw. */
    public float wall() { return (float) Math.toDegrees(Math.atan2(-dx, dz)); }

    @Override public void onUpdate() {
        if (!world.isRemote) {
            if (state() == UP) { for (EntityPlayer p : world.playerEntities) { if (holds(p)) { p.fallDistance = 0; } } }
            return;
        }
        if (seen != state()) { since = ticksExisted < 5 && state() == UP ? -1000 : ticksExisted; seen = (byte) state(); }
        if (client != null) { client.accept(this); }
    }

    /** Client, the player himself: he stands against the rungs and walks at the wall. */
    public boolean holds(EntityPlayer p) {
        double up = p.getEntityBoundingBox().minY - posY;
        if (up < -0.4 || up > dy + 0.4) { return false; }
        double k = Math.max(0, Math.min(1, up / dy)), ox = p.posX - posX - dx * k, oz = p.posZ - posZ - dz * k;
        return ox * ox + oz * oz < 0.42;
    }

    @Override public AxisAlignedBB getRenderBoundingBox() {
        double h = dy + 2;
        return new AxisAlignedBB(posX - h, posY - 1, posZ - h, posX + h, posY + h, posZ + h);
    }
    @Override public boolean isInRangeToRenderDist(double d) { return d < 176 * 176; }
    @Override public boolean canBeCollidedWith() { return false; }
    @Override public boolean canBePushed() { return false; }
    @Override public void applyEntityCollision(Entity e) { }
    @Override public AxisAlignedBB getCollisionBoundingBox() { return null; }
    @Override public boolean attackEntityFrom(DamageSource source, float amount) { return false; }
    @Override public boolean isImmuneToExplosions() { return true; }
    @Override public boolean doesEntityNotTriggerPressurePlate() { return true; }
    @Override public EnumPushReaction getPushReaction() { return EnumPushReaction.IGNORE; }
    @Override public void move(net.minecraft.entity.MoverType type, double x, double y, double z) { }
    @Override public boolean writeToNBTOptional(NBTTagCompound c) { return false; }
    @Override protected void readEntityFromNBT(NBTTagCompound c) { }
    @Override protected void writeEntityToNBT(NBTTagCompound c) { }
    @Override public void writeSpawnData(ByteBuf b) { b.writeFloat(dx); b.writeFloat(dy); b.writeFloat(dz); }
    @Override public void readSpawnData(ByteBuf b) { dx = b.readFloat(); dy = b.readFloat(); dz = b.readFloat(); }
}
