package noppes.npcs.rework.skin;

import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import noppes.npcs.EventHooks;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * A new skin for every NPC out of a soulstone. The clone scripts pick a random skin once and note it in the stored data;
 * the stone holds that note too, so without this all NPCs of one stone look the same.
 */
public final class FreshLook {
    /** Notes "I have picked my look" of the clone scripts (tools/clones, the Elza army, Wall City). A new script uses {@code videz}. */
    static final String[] NOTES = {"videz", "elza_variant", "wallcity_variant"};

    private FreshLook() {
    }

    /** Takes the notes out of the entity data of a copy; true if there was one. */
    public static boolean forget(NBTTagCompound entity) {
        NBTTagCompound stored = entity.getCompoundTag("ForgeData").getCompoundTag("CNPCStoredData");
        boolean had = false;
        for (String note : NOTES) {
            had |= stored.hasKey(note);
            stored.removeTag(note);
        }
        return had;
    }

    /** What he wears and holds; asked before he enters the world, because his scripts may run while he does. */
    public static ItemStack[] worn(EntityNPCInterface npc) {
        EntityEquipmentSlot[] slots = EntityEquipmentSlot.values();
        ItemStack[] had = new ItemStack[slots.length];
        for (int i = 0; i < slots.length; i++) {
            had[i] = npc.getItemStackFromSlot(slots[i]).copy();
        }
        return had;
    }

    /** Lets the scripts of a just spawned NPC pick again, if they have not yet; what he wears and holds stays as it was caught. */
    public static void pick(EntityNPCInterface npc, ItemStack[] worn) {
        EventHooks.onNPCInit(npc);
        EntityEquipmentSlot[] slots = EntityEquipmentSlot.values();
        for (int i = 0; i < slots.length; i++) {
            if (!ItemStack.areItemStacksEqual(worn[i], npc.getItemStackFromSlot(slots[i]))) {
                npc.setItemStackToSlot(slots[i], worn[i]);
            }
        }
        npc.updateClient = true;
    }
}
