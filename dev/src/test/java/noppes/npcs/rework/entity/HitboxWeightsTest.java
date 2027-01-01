package noppes.npcs.rework.entity;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import net.minecraft.util.math.AxisAlignedBB;

public class HitboxWeightsTest {
    private static final double EPS = 1e-9;
    private static final int O = HitboxWeights.ORIGINAL;
    private static final int S = HitboxWeights.SOLID;
    private static final int M = HitboxWeights.SMART;

    @Test
    public void friendlyHullExceptionsArePairwise() {
        assertTrue(SolidBodies.sameSide("Jug", "jug", 1, 2));
        assertTrue(SolidBodies.sameSide("Jug", "West", 0, 0));
        assertTrue(SolidBodies.sameSide("", "", 3, 3));
        assertTrue(!SolidBodies.sameSide("", "", 1, 2));
        assertTrue(!SolidBodies.sameSide("", "", -1, -1));
        assertTrue(!SolidBodies.sameSide("Jug", "Jug-2", 1, 2));
    }

    @Test
    public void solidRoster() {
        for (String name : new String[]{"Vitez Gorgon", "Tepta\u010d", "Behemoth", "Thunder dragon",
                "Jug legionar", "Jug legionar elite"}) {
            assertTrue(name, SolidBodies.selected(name, null, null));
        }
        assertTrue(SolidBodies.selected("renamed", "teptac", null));
        assertTrue(SolidBodies.selected("renamed", null, "gorgon"));
        assertTrue(!SolidBodies.selected("Dragon rider", null, null));
        assertTrue(!SolidBodies.selected("Viking", null, null));
    }

    @Test
    public void separateSpawnThenClipApproach() {
        double a = 0, b = 0;
        for (int i = 0; i < 40; ++i) {
            a += SolidBodies.correction(a - b, 2, 1, 2, .5);
            b += SolidBodies.correction(b - a, 2, 2, 1, .5);
        }
        assertEquals(2, b - a, EPS);
        AxisAlignedBB hull = new AxisAlignedBB(0, 0, 0, 2, 3, 2);
        AxisAlignedBB mover = hull.offset(-3, 0, 0);
        assertEquals(1, hull.calculateXOffset(mover, 4), EPS);
        assertEquals(4, hull.calculateXOffset(mover.offset(0, 3, 0), 4), EPS);
        assertEquals(-.018, SolidBodies.correction(0, 2, 1, 2, .1), EPS);
        assertEquals(.162, SolidBodies.correction(0, 2, 2, 1, .9), EPS);
        assertEquals(0, SolidBodies.correction(2, 2, 1, 2, .5), EPS);
    }

    private static double m(double w, double h) {
        return HitboxWeights.mass(w, h, 1.0);
    }

    @Test
    public void originalJeVanilla() {
        assertArrayEquals(new double[] {1, 1}, HitboxWeights.shares(O, m(0.6, 1.8), O, m(6, 18)), EPS);
    }

    @Test
    public void solidSeNePremakneDrugegaOdrineKotVanilla() {
        assertArrayEquals(new double[] {0, 1}, HitboxWeights.shares(S, m(0.6, 1.8), O, m(0.6, 1.8)), EPS);
        assertArrayEquals(new double[] {1, 0}, HitboxWeights.shares(M, m(6, 18), S, m(0.6, 1.8)), EPS);
    }

    @Test
    public void dvaSolidSeRazdelitaPoMasi() {
        assertArrayEquals(new double[] {1, 1}, HitboxWeights.shares(S, m(0.6, 1.8), S, m(0.6, 1.8)), EPS);
    }

    @Test
    public void smartEnakaVelikostJeVanilla() {
        assertArrayEquals(new double[] {1, 1}, HitboxWeights.shares(M, m(0.6, 1.8), M, m(0.6, 1.8)), EPS);
        assertArrayEquals(new double[] {1, 1}, HitboxWeights.shares(M, m(0.6, 1.8), O, m(0.6, 1.8)), EPS);
    }

    @Test
    public void smartMaliNePremakneVelikana() {
        // NPC velikosti 1 proti velikosti 10 (sirina in visina x10 -> masa x1000)
        double[] s = HitboxWeights.shares(M, m(0.6, 1.8), M, m(6, 18));
        assertEquals(2.0 * 1000 / 1001, s[0], EPS);
        assertEquals(2.0 / 1001, s[1], EPS);
        assertTrue("velikan se premakne manj kot 0,2 % vanilla", s[1] < 0.002);
    }

    @Test
    public void scitPodvojiMaso() {
        double brez = HitboxWeights.mass(0.6, 1.8, 1.0);
        double s = HitboxWeights.mass(0.6, 1.8, 2.0);
        assertEquals(2 * brez, s, EPS);
        double[] d = HitboxWeights.shares(M, s, M, brez);
        assertEquals(2.0 / 3.0, d[0], EPS);
        assertEquals(4.0 / 3.0, d[1], EPS);
    }

    @Test
    public void brezTlorisaNeDeliZNic() {
        double[] s = HitboxWeights.shares(M, HitboxWeights.mass(1.0E-5, 1.8, 1.0), M, 0.0);
        assertEquals(2.0, s[0] + s[1], EPS);
    }

    /**
     * M3.9: igralec je vedno ORIGINAL (ni NPC). Ob SOLID NPC-ju dobi tocno vanilla potisk, ob
     * SMART najvec 2x vanilla - nikoli trdnega trka, zato ga NPC ne more ujeti ali stisniti v blok.
     */
    @Test
    public void igralecDobiNajvecDvakratVanilla() {
        double igralec = m(0.6, 1.8);
        assertArrayEquals(new double[] {1, 0}, HitboxWeights.shares(O, igralec, S, m(0.6, 1.8)), EPS);
        assertArrayEquals(new double[] {0, 1}, HitboxWeights.shares(S, m(6, 18), O, igralec), EPS);
        for (double sirina = 0.1; sirina <= 10; sirina *= 1.7) {
            double[] s = HitboxWeights.shares(O, igralec, M, m(sirina, 3 * sirina));
            assertTrue("igralec dobi najvec 2x vanilla", s[0] > 0 && s[0] <= 2.0);
        }
    }

    @Test
    public void imenaInNeznaniNacini() {
        assertEquals(S, HitboxWeights.parse("solid"));
        assertEquals(M, HitboxWeights.parse("2"));
        assertEquals(-1, HitboxWeights.parse("trdo"));
        assertEquals(O, HitboxWeights.sanitize(7));
        assertEquals("smart", HitboxWeights.name(M));
    }
}
