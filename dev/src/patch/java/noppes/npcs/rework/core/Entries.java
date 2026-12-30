package noppes.npcs.rework.core;

import net.minecraftforge.fml.common.FMLCommonHandler;

/**
 * Whether the entries of a feature (items, blocks, sounds, recipes, entities) go into the registries of Forge here: on every
 * client whatever its settings, on a dedicated server only with the switch. Forge compares the registries when a player
 * joins, and a client that lacks an entry of the server is turned away with "Fatally missing registry entries"; entries
 * that only the client has do no harm. A new entry of the mod is registered behind this and nothing else.
 */
public final class Entries {
    /** Only for tests: the side to answer for; null = the real one. */
    static Boolean client;

    private Entries() { }

    public static boolean here(boolean on) { return on || (client != null ? client : FMLCommonHandler.instance().getSide().isClient()); }
}
