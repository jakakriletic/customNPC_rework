package si.ladja.xaerofleet.client;

/**
 * Whether the open world map pauses a single-player game. In the Armies view no: armies keep moving while the
 * player watches and commands them, and the panel's Pause button (key P) pauses on purpose. Every other view
 * pauses as Xaero's map always did, so a player browsing the map is not attacked meanwhile.
 */
public final class MapPause {
    private static volatile boolean paused;
    private MapPause(){}
    /** Called from the patched {@code GuiMap.doesGuiPauseGame()}. */
    public static boolean pauses(){return paused || !MapMode.isArmyMap();}
    public static boolean paused(){return paused;}
    public static void toggle(){paused=!paused;}
    public static void reset(){paused=false;}
}
