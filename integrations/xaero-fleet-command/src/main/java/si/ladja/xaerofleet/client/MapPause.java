package si.ladja.xaerofleet.client;

/**
 * Whether the open world map pauses a single-player game. Default no: armies and ships keep moving while the
 * player watches and commands them. The army panel's Pause button (key P) pauses on purpose.
 */
public final class MapPause {
    private static volatile boolean paused;
    private MapPause(){}
    /** Called from the patched {@code GuiMap.doesGuiPauseGame()}. */
    public static boolean pauses(){return paused;}
    public static boolean paused(){return paused;}
    public static void toggle(){paused=!paused;}
    public static void reset(){paused=false;}
}
