package si.ladja.xaerofleet.client;

import org.junit.Test;
import static org.junit.Assert.*;

/** v0.1.20: a click on the map must not depend on whether a frame or a game tick comes first after the button goes up. */
public final class LostReleaseTest {
    @Test public void aButtonStillDownOrNothingHeldIsNeverLost(){
        LostRelease r=new LostRelease();
        for(int i=0;i<100;i++){assertFalse(r.tick(true,true));assertFalse(r.tick(false,false));}
    }
    @Test public void aReleaseWithoutAnEventIsLetGoAfterTwoTicks(){
        LostRelease r=new LostRelease();
        assertFalse(r.tick(true,false));assertTrue(r.tick(true,false));
        assertFalse("starts again",r.tick(true,false));
    }
    @Test public void aPressInBetweenStartsTheCountAgain(){
        LostRelease r=new LostRelease();
        assertFalse(r.tick(true,false));assertFalse(r.tick(true,true));assertFalse(r.tick(true,false));assertTrue(r.tick(true,false));
    }
    /** The loop of the game: the state is polled with every frame, the events of the frames since are handed out at a tick. */
    @Test public void everyClickArrivesAtAnyFrameRate(){
        for(int fps:new int[]{10,20,30,60,120,144,240,1000}){
            for(int phase=0;phase<50;phase++){
                LostRelease r=new LostRelease();boolean held=true,down=true,sent=false,event=false;double tick=phase;
                for(double t=0;t<1000 && held;t+=1000.0/fps){
                    boolean lost=false;
                    while(tick<=t){
                        if(event && held){sent=true;held=false;}
                        event=false;lost|=r.tick(held,down);tick+=50;
                    }
                    if(lost)held=false;
                    if(down && t>=200){down=false;event=true;}   // the poll at the end of the frame
                }
                assertTrue(fps+" fps, phase "+phase,sent);
            }
        }
    }
}
