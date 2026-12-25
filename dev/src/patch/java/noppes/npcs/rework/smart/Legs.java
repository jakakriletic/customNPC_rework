package noppes.npcs.rework.smart;

import net.minecraftforge.fml.common.Loader;

/** Whether NPC Baritone is there. Apart from Body, which cannot even be loaded without it. */
final class Legs {
    private Legs() { }
    private static Boolean there;

    static boolean available() {
        if (there == null) {
            boolean yes = false;
            if (Loader.isModLoaded("npcbaritone")) { try { yes = Api.good(); } catch (LinkageError old) { noppes.npcs.LogWriter.info("RWSMART this NPC Baritone is too old: " + old); } }
            there = yes;
        }
        return there;
    }

    private static final class Api { static boolean good() { return si.ladja.npcbaritone.api.NpcBaritone.available() && si.ladja.npcbaritone.api.NpcBaritone.apiVersion() >= 4; } }
}
