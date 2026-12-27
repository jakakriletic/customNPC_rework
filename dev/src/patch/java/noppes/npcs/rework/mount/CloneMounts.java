package noppes.npcs.rework.mount;

import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.EntityEntryBuilder;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * Horses of clone riders. A clone with {@code RwCloneHorse} spawns on a saddled, tamed horse:
 * <ul>
 * <li>no {@code Type} (as before): a vanilla horse of {@code Variant} with iron horse armour, 28 health;</li>
 * <li>{@code Type:"skeleton"}: an {@link EntityRwMount} with {@code Texture} (default the vanilla skeleton horse),
 * {@code Health} (default 60), {@code Speed} (default 0.275) and {@code Armor} points (default 8).</li>
 * </ul>
 * Rule for every clone rider (owner, 14. 12. 2026): when the rider dies or is removed, its horse dies too.
 * Clone horses carry the entity tag {@value #TAG}; a horse a rider mounted any other way is left alone.
 */
public final class CloneMounts {
    public static final String TAG = "rwCloneMount";
    public static final ResourceLocation ID = new ResourceLocation("customnpcs", "mount");

    private CloneMounts() {
    }

    /** Spawns the clone horse at the rider and seats the rider; returns the horse or null. */
    public static AbstractHorse mount(EntityNPCInterface npc, NBTTagCompound data) {
        if (npc.isRiding()) {
            return null;
        }
        AbstractHorse horse;
        double health, speed;
        if ("skeleton".equals(data.getString("Type"))) {
            EntityRwMount mount = new EntityRwMount(npc.world);
            mount.setTexture(data.getString("Texture"));
            health = data.hasKey("Health") ? data.getFloat("Health") : 60;
            speed = data.hasKey("Speed") ? data.getDouble("Speed") : 0.275;
            double armor = data.hasKey("Armor") ? data.getDouble("Armor") : 8;
            mount.getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(armor);
            horse = mount;
        } else {
            EntityHorse plain = new EntityHorse(npc.world);
            plain.setHorseVariant(data.getInteger("Variant") & 0x3ff);
            plain.replaceItemInInventory(401, new ItemStack(Items.IRON_HORSE_ARMOR));
            health = 28;
            speed = 0.275;
            horse = plain;
        }
        horse.setHorseTamed(true);
        horse.enablePersistence();
        horse.addTag(TAG);
        horse.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(Math.max(1, health));
        horse.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(speed);
        horse.setHealth((float) Math.max(1, health));
        horse.replaceItemInInventory(400, new ItemStack(Items.SADDLE));
        horse.setLocationAndAngles(npc.posX, npc.posY, npc.posZ, npc.rotationYaw, 0);
        if (npc.world.spawnEntity(horse) && !npc.startRiding(horse, true)) {
            horse.setDead();
            return null;
        }
        return horse;
    }

    /** The rider died or is being removed: its clone horse dies with it (death animation, no drops). */
    public static void riderGone(EntityNPCInterface npc) {
        if (npc.world.isRemote) {
            return;
        }
        AbstractHorse waits = Rider.waiting(npc);
        if (waits != null && waits.isEntityAlive() && waits.getTags().contains(TAG)) { waits.onKillCommand(); }
        Entity vehicle = npc.getRidingEntity();
        if (vehicle instanceof AbstractHorse && vehicle.isEntityAlive() && vehicle.getTags().contains(TAG)) {
            vehicle.onKillCommand();
        }
    }

    /** Registered on the Forge bus in preInit, both sides. */
    public static final class Registration {
        @SubscribeEvent
        public void entities(RegistryEvent.Register<EntityEntry> event) {
            event.getRegistry().register(EntityEntryBuilder.create()
                    .entity(EntityRwMount.class).id(ID, 93).name("customnpcs.mount")
                    .tracker(80, 3, true).build());
        }
    }
}
