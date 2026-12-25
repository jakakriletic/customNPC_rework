package noppes.npcs.rework.nav;

import net.minecraftforge.fml.common.Loader;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.formation.SquadManager;

/**
 * M7: opt-in selection of the NPC Baritone navigator. This class has no dependency on
 * the optional API, so an installation without npcbaritone follows the original path.
 */
public final class RwNavBackend {
    private RwNavBackend() {
    }

    public static boolean selected(int global, int npc, int movementType,
                                   boolean riding, boolean carrying, boolean inSquad, boolean killed) {
        return global == 1 && npc == 1 && movementType == 0
                && !riding && !carrying && !inSquad && !killed;
    }

    /** The system property is an explicit test override for scripted A/B runs. */
    public static int globalMode() {
        String override = System.getProperty("rwnavbackend");
        if ("1".equals(override)) {
            return 1;
        }
        if ("0".equals(override)) {
            return 0;
        }
        return CustomNpcs.RwNavBackend == 1 ? 1 : 0;
    }

    /** Called after updateTasks has installed all new vanilla AI tasks. */
    public static void afterTasks(EntityNPCInterface npc) {
        apply(npc, true);
    }

    /** Detect riding and squad membership changes before the entity's navigation tick. */
    public static void beforeTick(EntityNPCInterface npc) {
        if (npc.getRwNavBackend() == 0) {
            return;
        }
        apply(npc, false);
    }

    /** M7.6: is the library navigator attached right now (false without the optional mod). */
    public static boolean attached(EntityNPCInterface npc) {
        if (!Loader.isModLoaded("npcbaritone")) {
            return false;
        }
        try {
            return NpcBaritoneBridge.attached(npc);
        } catch (LinkageError incompatibleApi) {
            return false;
        }
    }

    /** Called when the per-NPC switch changes. */
    public static void changed(EntityNPCInterface npc) {
        apply(npc, true);
    }

    private static void apply(EntityNPCInterface npc, boolean afterRebuild) {
        // M21: a smart NPC drives the library himself.
        if (npc.world != null && !npc.world.isRemote && noppes.npcs.rework.smart.RoleSmart.on(npc)) {
            if (afterRebuild) { ((noppes.npcs.rework.smart.RoleSmart) npc.roleInterface).rebuilt(); }
            return;
        }
        if (npc.world == null || npc.world.isRemote || !Loader.isModLoaded("npcbaritone")) {
            return;
        }
        try {
            boolean use = selected(globalMode(), npc.getRwNavBackend(),
                    npc.ais.movementType, npc.isRiding(), npc.isBeingRidden(),
                    SquadManager.contains(npc) || noppes.npcs.rework.army.ArmyFreeMarch.contains(npc)
                            || noppes.npcs.rework.commandstaff.StaffOrder.active(npc), npc.isKilled());
            if (use) {
                if (afterRebuild || !NpcBaritoneBridge.attached(npc)) {
                    NpcBaritoneBridge.attach(npc);
                }
            } else if (afterRebuild || NpcBaritoneBridge.attached(npc)) {
                NpcBaritoneBridge.detach(npc);
            }
        } catch (LinkageError incompatibleApi) {
            // A missing or older optional API must never prevent CNPC from using vanilla.
        }
    }
}
