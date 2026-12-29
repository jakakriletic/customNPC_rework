package noppes.npcs.rework.skin;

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

    /** Lets the scripts of a just spawned NPC pick again. A server may start scripts of a crowd a few ticks late, so {@link #settled} waits for them. */
    public static void pick(EntityNPCInterface npc, NBTTagCompound caught) {
        npc.rwCaught = caught;
        EventHooks.onNPCInit(npc);
        settled(npc);
    }

    /** As soon as the script has picked, he gets back what he wore and held in the stone; asked every tick until then, ten seconds at most. */
    public static void settled(EntityNPCInterface npc) {
        if (picked(npc.getEntityData())) {
            npc.inventory.readEntityFromNBT(npc.rwCaught);
            npc.rwCaught = null;
            npc.updateClient = true;
        } else if (npc.ticksExisted > 200) {
            npc.rwCaught = null;
        }
    }

    static boolean picked(NBTTagCompound forgeData) {
        NBTTagCompound stored = forgeData.getCompoundTag("CNPCStoredData");
        for (String note : NOTES) {
            if (stored.hasKey(note)) {
                return true;
            }
        }
        return false;
    }
}
