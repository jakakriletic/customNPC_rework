package noppes.npcs.rework.skin;

import org.junit.Test;
import static org.junit.Assert.*;

public class SkinUploadsTest {
    @Test public void countAndBytesArePerFrameIncludingMaximumAllowedSkin() {
        SkinUploads b = new SkinUploads();
        assertFalse(b.take(0)); assertFalse(b.take(SkinUploads.BYTES + 1));
        assertTrue(b.take(16L * 1024 * 1024)); assertTrue(b.take(16L * 1024 * 1024));
        assertFalse(b.take(1)); assertEquals(2, b.count()); assertEquals(SkinUploads.BYTES, b.bytes());
        b.beginFrame(); assertTrue(b.take(16384)); assertTrue(b.take(16384)); assertFalse(b.take(16384));
        b.beginFrame(); assertTrue(b.take(16L * 1024 * 1024));
    }
}
