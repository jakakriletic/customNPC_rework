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
    static final String[] STRIP = {"Role", "Job", "Bard", "Puppet", "Companion", "RwRigClip", "RwRigAge", "RwRigSeq", "RwDeadBody", "RwBanner", "RwPike", "RwLadder"};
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
        return leave(npc, 0);
    }

    /** M19: a body without what flew away as he fell (1 weapon, 2 helmet, 4 the other hand). */
    private static void take(NBTTagCompound look, int lost) {
        if ((lost & 5) != 0) { take(look.getTagList("Weapons", 10), (lost & 1) != 0 ? 0 : -1, (lost & 4) != 0 ? 2 : -1); }
        if ((lost & 2) != 0) { take(look.getTagList("Armor", 10), 0, -1); }
    }

    private static void take(net.minecraft.nbt.NBTTagList items, int a, int b) {
        for (int i = items.tagCount() - 1; i >= 0; --i) {
            int slot = items.getCompoundTagAt(i).getByte("Slot") & 255;
            if (slot == a || slot == b) {
                items.removeTag(i);
            }
        }
    }

    /** As {@link #leave(EntityNPCInterface)}; {@code lost}: what the body no longer has. */
    public static EntityRwCorpse leave(EntityNPCInterface npc, int lost) {
        World world = npc.world;
        if (world == null || world.isRemote) {
            return null;
        }
        try {
            EntityRwCorpse body = new EntityRwCorpse(world);
            body.look = look(npc);
            take(body.look, lost);
            ResourceLocation type = EntityList.getKey(npc);
            body.type = type == null ? "customnpcs:customnpc" : type.toString();
            body.of = npc.getEntityId();
            body.seed = world.rand.nextInt();
            body.born = world.getTotalWorldTime();
            body.yaw = npc.renderYawOffset + (world.rand.nextFloat() - 0.5F) * 50F;
            body.size = Math.max(1, Math.min(30, npc.display.getSize()));
            Fall fall = fall(world, npc);
            if (fall != null) {
                body.fall = fall;
                body.setLocationAndAngles(fall.restX, fall.restY, fall.restZ, body.yaw, 0);
            } else {
                body.setLocationAndAngles(npc.posX, ground(world, npc), npc.posZ, body.yaw, 0);
            }
            makeRoom(world, CustomNpcs.RwCorpseMax);
            world.spawnEntity(body);
            return body;
        } catch (RuntimeException e) {
            LogWriter.error("Dead body of " + npc.getName() + " could not be left", e);
            return null;
        }
    }

    /** M19: a war horse (clone mount) that falls in a battle; the horse itself is gone at once, with what it wore. */
    public static void leave(net.minecraft.entity.passive.AbstractHorse horse) {
        World world = horse.world;
        ResourceLocation type = EntityList.getKey(horse);
        if (type == null) { return; }
        try {
            NBTTagCompound all = horse.writeToNBT(new NBTTagCompound()), look = new NBTTagCompound();
            for (String key : new String[] {"Variant", "ArmorItem", "RwMountTexture", "Age"}) { if (all.hasKey(key)) { look.setTag(key, all.getTag(key).copy()); } }
            look.setBoolean("Saddle", horse.isHorseSaddled());
            look.setFloat("Limb", horse.limbSwing);
            EntityRwCorpse body = new EntityRwCorpse(world);
            body.look = look; body.type = type.toString(); body.seed = world.rand.nextInt(); body.born = world.getTotalWorldTime();
            body.yaw = horse.renderYawOffset; body.size = 8;
            body.setLocationAndAngles(horse.posX, ground(world, horse), horse.posZ, body.yaw, 0);
            makeRoom(world, CustomNpcs.RwCorpseMax);
            world.spawnEntity(body);
            horse.replaceItemInInventory(400, net.minecraft.item.ItemStack.EMPTY); horse.replaceItemInInventory(401, net.minecraft.item.ItemStack.EMPTY);
            horse.setDead();
        } catch (RuntimeException e) {
            LogWriter.error("Body of a horse could not be left", e);
        }
    }

    /** Dies in the air (a flyer, somebody thrown off a wall): how it comes down. Null: he stands, rides or just hops. */
    static Fall fall(World world, EntityNPCInterface npc) {
        if (npc.onGround && !npc.rwAloft || npc.isRiding() && !npc.rwAloft || npc.isInWater()) { return null; }
        double[] v = npc.rwAloft && npc.rwFlyer != null ? npc.rwFlyer.speed() : new double[] {npc.motionX, npc.motionY, npc.motionZ};
        Fall f = Fall.plan(Fall.of(world), npc.posX, npc.posY, npc.posZ, v[0], v[1], v[2]);
        if (f == null || npc.posY - f.restY < 1.6) { return null; }
        f.flat = npc.rwAloft;
        return f;
    }

    /** Height the body lies at: the NPC's own on the ground, else the first solid top below it. */
    static double ground(World world, net.minecraft.entity.EntityLivingBase npc) {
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
