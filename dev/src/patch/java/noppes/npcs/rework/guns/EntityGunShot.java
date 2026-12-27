package noppes.npcs.rework.guns;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData;

/** A rocket or a grenade in flight. Both sides fly it by the same sums; the server says where it goes off. */
public final class EntityGunShot extends Entity implements IEntityAdditionalSpawnData {
    private Entity who;
    private int whoId;
    public GunSpec gun;
    private float damage;

    public EntityGunShot(World w) { super(w); setSize(0.25F, 0.25F); noClip = true; }
    EntityGunShot(World w, EntityLivingBase who, Vec3d at, Vec3d dir, GunSpec g, float damage) {
        this(w);
        this.who = who; gun = g; this.damage = damage;
        setPosition(at.x, at.y, at.z);
        motionX = dir.x * g.shot.speed; motionY = dir.y * g.shot.speed; motionZ = dir.z * g.shot.speed;
        turn();
        prevRotationYaw = rotationYaw; prevRotationPitch = rotationPitch;
    }

    private void turn() {
        prevRotationYaw = rotationYaw; prevRotationPitch = rotationPitch;
        rotationYaw = (float) Math.toDegrees(Math.atan2(-motionX, motionZ));
        rotationPitch = (float) -Math.toDegrees(Math.atan2(motionY, Math.sqrt(motionX * motionX + motionZ * motionZ)));
    }

    @Override protected void entityInit() { }
    @Override public boolean writeToNBTOptional(NBTTagCompound t) { return false; }
    @Override protected void readEntityFromNBT(NBTTagCompound t) { setDead(); }
    @Override protected void writeEntityToNBT(NBTTagCompound t) { }
    @Override public boolean isInRangeToRenderDist(double d) { return d < 200 * 200; }
    @Override public void setPositionAndRotationDirect(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) { if (getDistanceSq(x, y, z) > 4) { setPosition(x, y, z); } }
    @Override public void setVelocity(double x, double y, double z) { }

    @Override public void onUpdate() {
        if (gun == null || gun.shot == null) { setDead(); return; }
        super.onUpdate();
        Vec3d a = getPositionVector(), b = a.addVector(motionX, motionY, motionZ);
        if (!world.isRemote) {
            RayTraceResult r = Guns.block(world, a, b);
            Vec3d end = r == null ? b : r.hitVec;
            Entity struck = null;
            for (Entity e : world.getEntitiesWithinAABBExcludingEntity(this, new AxisAlignedBB(a.x, a.y, a.z, end.x, end.y, end.z).grow(1))) {
                if (!(e instanceof EntityLivingBase) || !e.isEntityAlive() || !e.canBeCollidedWith() || who != null && (e == who || e.isRidingSameEntity(who)) && ticksExisted < 20) { continue; }
                AxisAlignedBB box = e.getEntityBoundingBox().grow(0.2);
                RayTraceResult h = box.calculateIntercept(a, end);
                if (h != null || box.contains(a)) { struck = e; end = h == null ? a : h.hitVec; }
            }
            if (r != null || struck != null || ticksExisted > 140) {
                Vec3d back = new Vec3d(motionX, motionY, motionZ).normalize().scale(-0.15);
                Guns.blast(world, end.add(back), gun, damage, who, this, struck);
                setDead();
                return;
            }
        } else if (Guns.block(world, a, b) != null) { motionX = motionY = motionZ = 0; return; }
        motionY -= gun.shot.drop;
        setPosition(b.x, b.y, b.z);
        turn();
    }

    @Override public void writeSpawnData(ByteBuf b) { b.writeByte(gun.index); b.writeInt(who == null ? 0 : who.getEntityId()); b.writeDouble(motionX); b.writeDouble(motionY); b.writeDouble(motionZ); }
    @Override public void readSpawnData(ByteBuf b) { gun = GunSpec.of(b.readByte()); whoId = b.readInt(); motionX = b.readDouble(); motionY = b.readDouble(); motionZ = b.readDouble(); turn(); prevRotationYaw = rotationYaw; prevRotationPitch = rotationPitch; }
    public int shooter() { return whoId; }
}
