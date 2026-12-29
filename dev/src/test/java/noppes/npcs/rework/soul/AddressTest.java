package noppes.npcs.rework.soul;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import org.junit.Test;

public class AddressTest {
    private static final Set<String> ALL = new HashSet<String>(Arrays.asList("gregor", "marija", "senca"));
    private static void is(int k, String name, String... said) { for (String s : said) { assertEquals(name + ": " + s, k, Address.name(s, name, ALL)); } }

    @Test public void aNameAtTheBeginningOrTheEndCallsHim() {
        is(Address.CALL, "Gregor", "Gregor, zgradi zid.", "Ej Gregor, dej mi nared en zid", "gregor zgradi mi stolp", "Okej, Gregor, začni.", "Gregor!", "Pridi sem, Gregor.", "Pridi sem Gregor", "Dej ustavi se, Gregor, čaki malo.",
                "Greger, kje si?", "Gregur zgradi zid", "Gre gor, zgradi zid", "Marija in Gregor, pridita sem.", "Gospod general Gregor, kako kaže?", "Gregor, je zid končan?", "A je že gotovo, Gregor?");
        is(Address.CALL, "Marija", "Marija, nariši mi cerkev.", "Marija in Gregor, pridita sem.", "Ej Marja, kaj praviš?");
        is(Address.CALL, "Senca", "Senca, sledi mu.");
        is(Address.CALL, "mojstrica", "Mojstrica, kako kaže?");
    }
    @Test public void aNameWithinASentenceIsOnlyAboutHim() {
        is(Address.ABOUT, "Gregor", "Povej Gregorju, naj počaka.", "Gregor je pa res smešen, a ne?", "Kje je Gregor", "Ta Gregor ima dober glas", "Grem z Gregorjem v rudnik.", "Marko, a si videl Gregorja?", "Gregor bo to naredil, brez skrbi.");
        is(Address.ABOUT, "Marija", "Marijo sem prosil za cerkev.", "Gregor, povej Mariji, da pridem.");
        is(Address.NOT, "Gregor", "Zgradi mi zid.", "Gremo gor na hrib", "Grem gor", "", "Grega je prišel domov", "Greva na goro.");
        is(Address.NOT, "Senca", "Sonce sije.", "Cena je previsoka.");
    }
    @Test public void onlyTheNameIsACallAndNothingMore() {
        assertTrue(Address.only("Ej, Gregor!", "Gregor"));
        assertFalse(Address.only("Gregor, pridi.", "Gregor"));
        assertEquals("sledi mi", Address.without("Gregor, sledi mi", "Gregor"));
    }
    @Test public void hisOwnWordsFromTheLoudspeakerAreNotHeard() {
        String said = "Razumem, gospodar, takoj zberem ljudi in postavim skrinje ob jaso.";
        assertTrue(Address.echo("razumem gospodar takoj zberem ljudi", said));
        assertTrue(Address.echo("Takoj zberam ljudi in postavi skrinje ob jaso", said));
        assertFalse(Address.echo("Ne, skrinje daj raje k mlinu.", said));
        assertFalse(Address.echo("Zberi še deset ljudi iz vasi", said));
        assertFalse(Address.echo("Takoj.", said));
        assertTrue(Address.echo("Dolgo gospodar.", "Dolgo, gospodar? Naslednjo povem na kratko."));
        assertFalse(Address.echo("Na kratko.", "Dolgo, gospodar? Naslednjo povem na kratko."));
    }
    @org.junit.BeforeClass public static void start() { net.minecraft.init.Bootstrap.register(); }
    @Test public void whatWhisperRepeatsFromItsExampleIsNotSpeech() {
        assertTrue(Voice.invented("Gregor, zgradi obzidje okoli gradu. Dovolj, tiho bodi."));
        assertFalse("he may mean it", Voice.invented("Pokaži mi načrt in začni graditi."));
        assertFalse(Voice.invented("Gregor, zgradi obzidje okoli vasi in dodaj stolpe."));
        assertFalse(Voice.invented("Gregor"));
    }

    @Test public void enoughStopsHimAtOnce() {
        assertTrue(Address.stop("Dovolj, tiho bodi."));
        assertTrue(Address.stop("Čaki, čaki."));
        assertFalse(Address.stop("Zid naj se ustavi pri reki, potem pa naj gre naprej do hriba."));
        assertFalse(Address.stop("Kako kaže?"));
    }

    // ---- the open microphone

    private static short[] sound(double... parts) {
        // Pairs of seconds and loudness: loud ones are syllables four times a second, the room hums softly all the time.
        Random r = new Random(3);
        double all = 0;
        for (int i = 0; i < parts.length; i += 2) { all += parts[i]; }
        short[] s = new short[(int) (all * Voice.RATE)];
        int at = 0;
        for (int i = 0; i < parts.length; i += 2) { for (int k = 0; k < (int) (parts[i] * Voice.RATE) && at < s.length; k++, at++) { double t = at / (double) Voice.RATE; s[at] = (short) (r.nextGaussian() * 25 + parts[i + 1] * Math.max(0.05, Math.abs(Math.sin(t * Math.PI * 4))) * Math.sin(t * 2 * Math.PI * 180)); } }
        return s;
    }
    /** "b" begins, "e" ends, "n" it was nothing, each with tenths of a second. */
    private static String gate(short[] s) { Gate g = new Gate(); StringBuilder b = new StringBuilder(); for (int i = 0; i + Gate.FRAME <= s.length; i += Gate.FRAME) { int k = g.feed(s, i); if (k == Gate.BEGINS || k == Gate.ENDS || k == Gate.WAS_NOTHING) { b.append(k == Gate.BEGINS ? 'b' : k == Gate.ENDS ? 'e' : 'n'); } } return b.toString(); }

    @Test public void theGateOpensForSpeechOnly() {
        assertEquals("", gate(sound(20, 0)));
        assertEquals("one sentence with a pause for thought", "be", gate(sound(2, 0, 1.5, 3000, 0.6, 0, 1.2, 3000, 2, 0)));
        assertEquals("two sentences", "bebe", gate(sound(2, 0, 1.5, 3000, 1.6, 0, 1.2, 3000, 2, 0)));
        assertEquals("a quiet microphone", "be", gate(sound(2, 0, 1.5, 420, 2, 0)));
        assertEquals("a click", "", gate(sound(2, 0, 0.04, 9000, 2, 0)));
        assertEquals("a bare yes", "be", gate(sound(2, 0, 0.3, 4000, 2, 0)));
    }
    @Test public void aFanThatStartsDoesNotKeepItOpen() {
        Random r = new Random(9);
        short[] s = new short[Voice.RATE * 130];
        for (int i = 0; i < s.length; i++) { s[i] = (short) (r.nextGaussian() * (i < Voice.RATE * 3 ? 20 : 220)); }
        String g = gate(s);
        assertTrue(g, g.length() <= 8);
    }
}
