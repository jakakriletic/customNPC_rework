package noppes.npcs.rework.soul.client;

import static org.junit.Assert.*;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import javax.sound.sampled.DataLine;
import javax.sound.sampled.TargetDataLine;

import org.junit.Test;

/** A headset that is pulled out and put in again leaves a line that gives nothing for ever, or that never answers. */
public class MicTest {
    private static final int LIVE = 0, NOTHING = 1, HANGS = 2;

    private static TargetDataLine line(final int kind) {
        final CountDownLatch closed = new CountDownLatch(1);
        return (TargetDataLine) Proxy.newProxyInstance(MicTest.class.getClassLoader(), new Class<?>[] {TargetDataLine.class}, new InvocationHandler() {
            @Override public Object invoke(Object p, Method m, Object[] a) throws Throwable {
                switch (m.getName()) {
                    case "isOpen": return closed.getCount() > 0;
                    case "available": return 0;
                    case "close": closed.countDown(); return null;
                    case "read": {
                        if (closed.getCount() == 0) { return 0; }
                        if (kind == HANGS) { closed.await(20, TimeUnit.SECONDS); return 0; }
                        Thread.sleep(5);
                        byte[] b = (byte[]) a[0];
                        for (int i = 0; i < b.length; i++) { b[i] = (byte) (kind == LIVE ? i * 7 : 0); }
                        return b.length;
                    }
                    default: return m.getReturnType() == boolean.class ? (Object) false : m.getReturnType() == int.class ? (Object) 0 : null;
                }
            }
        });
    }
    private static AtomicInteger give(Mic m, final int... kinds) {
        final AtomicInteger n = new AtomicInteger();
        m.source = new Mic.Source() { @Override public TargetDataLine line(DataLine.Info i) { return MicTest.line(kinds[Math.min(kinds.length - 1, n.getAndIncrement())]); } };
        return n;
    }
    private static float loudest(Mic m) { float v = 0; for (int i = 0; i < 100; i++) { v = Math.max(v, m.level(i)); } return v; }

    @Test public void aLiveMicrophoneStaysOpen() throws Exception {
        Mic m = new Mic();
        AtomicInteger n = give(m, LIVE);
        m.start(); Thread.sleep(300); m.stop();
        m.start(); Thread.sleep(300); m.stop();
        assertEquals(1, n.get());
        assertTrue(loudest(m) > 0.1);
    }
    @Test public void aDeadLineIsOpenedAnewInTheSameSentence() throws Exception {
        Mic m = new Mic();
        AtomicInteger n = give(m, NOTHING, LIVE);
        m.start(); Thread.sleep(500); m.stop();
        assertEquals(2, n.get());
        assertTrue(loudest(m) > 0.1);
        assertEquals("", m.wrong);
    }
    @Test public void aMutedMicrophoneIsNotOpenedOverAndOver() throws Exception {
        Mic m = new Mic();
        AtomicInteger n = give(m, NOTHING);
        m.start(); Thread.sleep(700); m.stop();
        assertEquals(2, n.get());
    }
    @Test public void aLineThatHangsIsLeftAndTheNextWordIsHeard() throws Exception {
        Mic m = new Mic();
        AtomicInteger n = give(m, HANGS, LIVE);
        m.start(); Thread.sleep(200); m.stop();
        m.start(); Thread.sleep(300); m.stop();
        assertEquals(2, n.get());
        assertTrue(loudest(m) > 0.1);
    }
    @Test public void anOpenMicrophoneFindsItsWayBackToo() throws Exception {
        Mic m = new Mic();
        AtomicInteger n = give(m, NOTHING, LIVE);
        m.start(true); Thread.sleep(500);
        assertTrue(m.open());
        m.stop();
        assertEquals(2, n.get());
    }
}
