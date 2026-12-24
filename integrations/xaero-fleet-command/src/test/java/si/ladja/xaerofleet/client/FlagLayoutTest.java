package si.ladja.xaerofleet.client;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class FlagLayoutTest {
    @Test public void scaleFiveAndAdjacentArmies(){
        assertEquals(1,FlagLayout.pixelSize(1));
        for(int scale=2;scale<=8;scale++){
            int unit=FlagLayout.pixelSize(scale);
            assertEquals(2,unit);
            List<FlagLayout> used=new ArrayList<>();
            for(int countWidth:new int[]{12,12,18}) {
                FlagLayout f=FlagLayout.place(used,650,315,true,countWidth,495,1280,70,675);
                assertTrue(f.width>=countWidth+2);
                assertTrue((f.width+3)*unit<=48);
                assertEquals(315,f.y+4);
                double mouseX=f.cx()*unit/scale,mouseY=f.cy()*unit/scale;
                assertEquals(0,f.distance(mouseX*scale/unit,mouseY*scale/unit),0.00001);
                for(FlagLayout other:used){
                    assertTrue(Double.isInfinite(other.distance(f.cx(),f.cy())));
                    assertTrue(Double.isInfinite(f.distance(other.cx(),other.cy())));
                    assertTrue(f.x+f.width+3<=other.x-2 || f.x-2>=other.x+other.width+3);
                }
                used.add(f);
            }
        }
    }
    @Test public void edgeDoesNotEatFlags(){
        List<FlagLayout> used=new ArrayList<>();
        for(int i=0;i<8;i++){
            FlagLayout f=FlagLayout.place(used,639,280,true,18,0,640,28,400);
            assertTrue(f.x+f.width+3<=640);
            assertTrue(f.x>=2);
            for(FlagLayout p:used)assertTrue(Double.isInfinite(p.distance(f.cx(),f.cy())));
            used.add(f);
        }
    }
}
