package noppes.npcs.rework.corpse;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.EntityEntryBuilder;
import noppes.npcs.CustomNpcs;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * Dead body (13. 12. 2026, owner): leaves the corpse of a fallen NPC whose Respawn setting "Dead body" is on.
 * The entity type {@code customnpcs:corpse} is registered on both sides, whatever the switches.
 */
public final class Corpses {
    public static final ResourceLocation ID = new ResourceLocation("customnpcs", "corpse");
    /** Spawn-data keys a body must not carry: role, job, a running rig clip, the switch itself. */
    static final String[] STRIP = {"Role", "Job", "Bard", "Puppet", "Companion", "RwRigClip", "RwRigAge", "RwRigSeq", "RwDeadBody"};
    /** How far down a body that fell in the air looks for the ground. */
    static final int DROP = 32;

    private Corpses() {
    }

    /** The look a body keeps of this NPC (its spawn data, without role, job and clip). */
    public static NBTTagCompound look(EntityNPCInterface npc) {
        NBTTagCompound look = npc.writeSpawnData();
        for (String key : STRIP) {
            look.removeTag(key);
        }
        return look;
    }

    /** Server, from onDeath: the body of this NPC, lying where it fell. Never throws. */
    public static EntityRwCorpse leave(EntityNPCInterface npc) {
        World world = npc.world;
        if (world == null || world.isRemote) {
            return null;
        }
        try {
            EntityRwCorpse body = new EntityRwCorpse(world);
            body.look = look(npc);
            ResourceLocation type = EntityList.getKey(npc);
            body.type = type == null ? "customnpcs:customnpc" : type.toString();
            body.seed = world.rand.nextInt();
            body.born = world.getTotalWorldTime();
            body.yaw = npc.renderYawOffset + (world.rand.nextFloat() - 0.5F) * 50F;
            body.size = Math.max(1, Math.min(30, npc.display.getSize()));
            body.setLocationAndAngles(npc.posX, ground(world, npc), npc.posZ, body.yaw, 0);
            makeRoom(world, CustomNpcs.RwCorpseMax);
            world.spawnEntity(body);
            return body;
        } catch (RuntimeException e) {
            LogWriter.error("Dead body of " + npc.getName() + " could not be left", e);
            return null;
        }
    }

    /** Height the body lies at: the NPC's own on the ground, else the first solid top below it. */
    static double ground(World world, EntityNPCInterface npc) {
        if (npc.onGround && !npc.isRiding()) {
            return npc.posY;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int x = (int) Math.floor(npc.posX), z = (int) Math.floor(npc.posZ);
        int top = (int) Math.floor(npc.posY);
        for (int y = top; y >= Math.max(0, top - DROP); --y) {
            pos.setPos(x, y, z);
            IBlockState state = world.getBlockState(pos);
            AxisAlignedBB box = state.getCollisionBoundingBox(world, pos);
            if (box != null && box != net.minecraft.block.Block.NULL_AABB && y + box.maxY <= npc.posY + 1e-3) {
                return y + box.maxY;
            }
        }
        return npc.posY;
    }

    /** Keeps at most {@code max} loaded bodies in this world: the oldest go first. 0 = no limit. */
    static void makeRoom(World world, int max) {
        if (max <= 0) {
            return;
        }
        int count = 0;
        EntityRwCorpse oldest = null;
        for (Entity e : world.loadedEntityList) {
            if (e instanceof EntityRwCorpse && !e.isDead) {
                ++count;
                if (oldest == null || ((EntityRwCorpse) e).born < oldest.born) {
                    oldest = (EntityRwCorpse) e;
                }
            }
        }
        if (count >= max && oldest != null) {
            oldest.setDead();
            if (count - 1 >= max) {
                makeRoom(world, max);
            }
        }
    }

    /** Registered on the Forge bus in preInit, both sides. */
    public static final class Registration {
        @SubscribeEvent
        public void entities(RegistryEvent.Register<EntityEntry> event) {
            event.getRegistry().register(EntityEntryBuilder.create()
                    .entity(EntityRwCorpse.class).id(ID, 99).name("customnpcs.corpse")
                    .tracker(128, 40, false).build());
        }
    }
}
