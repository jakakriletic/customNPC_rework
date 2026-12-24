package si.ladja.xaerofleet;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class ArmiesLevelTest {
    @Test public void aNewerServerKeepsWhatThisClientKnows(){
        assertEquals(3,XaeroFleetCommandMod.armiesLevel(XaeroFleetCommandMod.VERSION));
        assertEquals(0,XaeroFleetCommandMod.armiesLevel("0.6.0-armies"));assertEquals(2,XaeroFleetCommandMod.armiesLevel("0.6.2-armies"));
        assertEquals(12,XaeroFleetCommandMod.armiesLevel("0.6.12-armies"));
        assertEquals(-1,XaeroFleetCommandMod.armiesLevel("0.5.0-winter"));assertEquals(-1,XaeroFleetCommandMod.armiesLevel(null));
    }
}
