package noppes.npcs.rework.village;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public class NorthTest {
    @Test public void hungerIsBoundedAndReversible() {
        int lost=North.debt(0,20,0);
        assertEquals(.8F,North.strength(lost),.001F);
        for (int i=0;i<20;i++) { lost=North.debt(lost,20,0); }
        assertEquals(.6F,North.strength(lost),.001F);
        for (int i=0;i<4;i++) { lost=North.debt(lost,20,20); }
        assertEquals(1F,North.strength(lost),.001F);
        assertEquals(1,North.debt(0,20,15));
    }
    @Test public void scarcityRedirectsWorkersWithoutCreatingAny() {
        Map<String,Integer> jobs=new LinkedHashMap<>();
        jobs.put("FARM",1); jobs.put("BUILD",2); jobs.put("MINE",0); jobs.put("HERD",1);
        North.assign(jobs,"MINE",1);
        assertEquals(1,(int)jobs.get("MINE"));
        North.assign(jobs,"FARM",5);
        assertEquals(1,(int)jobs.get("BUILD"));
        assertEquals(3,(int)jobs.get("FARM"));
        assertEquals(4,jobs.values().stream().mapToInt(Integer::intValue).sum());
    }
    @Test public void merchantKeepsTheLocalReserve() {
        assertFalse(North.surplus(63,48,16));
        assertTrue(North.surplus(64,48,16));
    }
}
