package noppes.npcs.rework.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** M30: a chunk's lists in an ordinary world and in one that goes down to -256. */
public class FloorTest {
    @Test
    public void ordinaryWorldStaysAsItWas() {
        assertEquals(0, Floor.section());
        assertEquals(0, Floor.place(-3, 0, 16));
        assertEquals(4, Floor.place(70, 0, 16));
        assertEquals(15, Floor.place(400, 0, 16));
    }

    @Test
    public void deepWorldStartsLower() {
        assertEquals(20, Floor.place(70, -16, 32));
        assertEquals(15, Floor.place(-0.5, -16, 32));
        assertEquals(0, Floor.place(-256, -16, 32));
        assertEquals(0, Floor.place(-300, -16, 32));
        assertEquals(31, Floor.place(300, -16, 32));
    }
}
