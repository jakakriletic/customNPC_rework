package si.ladja.xaerofleet.client;

/**
 * v0.1.20: tells a mouse release that is still on its way from one that never comes. The state of a button changes with
 * every frame, its event is handed out only with the next game tick: at 120 frames a second five frames in six are drawn
 * between the two. Whoever drops the held order as soon as the button reads "up" loses most of the player's clicks.
 */
final class LostRelease {
    /** Ticks a button may read "up" before its event counts as lost (let go outside the window, taken by another screen). */
    static final int TICKS=2;
    private int up;
    /** Once a tick, after the input of the tick: is something still held although the button is up and no event has come? */
    boolean tick(boolean held,boolean down){
        if(!held || down){up=0;return false;}
        if(++up<TICKS)return false;
        up=0;return true;
    }
}
