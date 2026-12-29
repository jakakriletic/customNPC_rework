package noppes.npcs.rework.soul;

import static org.junit.Assert.*;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.math.BlockPos;
import noppes.npcs.rework.slave.Foreman;
import org.junit.BeforeClass;
import org.junit.Test;

public class SoulTest {
    @BeforeClass public static void start() { Bootstrap.register(); }

    private static Board draw(String s) { Board b = new Board(new Land(40), false); String w = Script.run(b, s, 5); assertNull(w, w); return b; }
    private static String wrong(String s) { String w = Script.run(new Board(new Land(40), false), s, 1); assertNotNull("allowed: " + s, w); return w; }

    // ---- speech

    @Test public void speechComesBackFromAQuarterOfItsSize() {
        short[] s = new short[16000];
        for (int i = 0; i < s.length; i++) { s[i] = (short) (9000 * Math.sin(i * 0.11) * Math.sin(i * 0.0007) + 2500 * Math.sin(i * 0.45)); }
        double noise = 0, sound = 0;
        for (int from = 0; from < s.length; from += 3201) {
            int to = Math.min(s.length, from + 3201);
            byte[] b = Adpcm.pack(s, from, to);
            assertTrue(b.length <= (to - from) / 2 + 6);
            short[] q = Adpcm.open(b);
            assertEquals(to - from, q.length);
            for (int i = 0; i < q.length; i++) { double d = q[i] - s[from + i]; noise += d * d; sound += (double) s[from + i] * s[from + i]; }
        }
        assertTrue("signal to noise " + 10 * Math.log10(sound / noise), 10 * Math.log10(sound / noise) > 22);
    }
    @Test public void brokenPiecesOfSpeechDoNoHarm() {
        assertEquals(0, Adpcm.open(new byte[0]).length);
        assertEquals(0, Adpcm.open(new byte[] {1, 2, 3}).length);
        // It claims 65535 samples and brings four.
        assertEquals(4, Adpcm.open(new byte[] {0, 0, (byte) 255, (byte) 255, (byte) 255, 7, 7}).length);
    }
    @Test public void aWavComesBackFromItsBytes() throws IOException {
        short[] s = {1, -2, 300, -32768, 32767};
        int[] rate = {0};
        assertArrayEquals(s, Voice.unwav(Voice.wav(s, 22050), rate));
        assertEquals(22050, rate[0]);
        assertEquals(16000, Voice.rate(new short[44100], 44100, 16000).length);
        try { Voice.unwav(new byte[60], rate); fail(); } catch (IOException right) { /* no wav */ }
    }

    @Test public void noiseIsNotTakenForSpeech() {
        java.util.Random r = new java.util.Random(5);
        short[] still = new short[32000], noise = new short[32000], hum = new short[32000], talk = new short[32000];
        for (int i = 0; i < 32000; i++) {
            noise[i] = (short) (r.nextGaussian() * 2000);
            hum[i] = (short) (4000 * Math.sin(i * 0.0196));
            talk[i] = (short) (r.nextGaussian() * 200 + 8000 * Math.sin(i * 0.08) * Math.max(0, Math.sin(i * 0.0015)));
        }
        assertTrue(Voice.nobodySpeaks(still)); assertTrue(Voice.nobodySpeaks(noise)); assertTrue(Voice.nobodySpeaks(hum));
        assertFalse(Voice.nobodySpeaks(talk));
    }

    @Test public void aNewVersionKeepsWhatFitsAndTakesDownTheRest() {
        // A wall of ten logs stands, three high; in the new version it has a gate in the middle.
        Land l = new Land(20);
        java.util.List<Map.Entry<BlockPos, IBlockState>> wall = new java.util.ArrayList<Map.Entry<BlockPos, IBlockState>>();
        for (int x = 0; x < 10; x++) { for (int y = 0; y < 3; y++) { wall.add(new java.util.AbstractMap.SimpleEntry<BlockPos, IBlockState>(new BlockPos(x, 64 + y, 5), Blocks.PLANKS.getDefaultState())); } }
        l.stand(wall);
        assertTrue(l.built(3, 5));
        Board hindered = new Board(l, false);
        assertNull(Script.run(hindered, "fill(0,0,5,9,2,5,'stone')", 5));
        assertTrue("somebody's wall is not touched", hindered.parts().isEmpty());
        l.without(wall);
        assertEquals(30, l.ours.size());
        assertFalse(l.built(3, 5));
        assertEquals(0, l.g(3, 5));
        assertEquals(Blocks.AIR, l.at(3, 1, 5).getBlock());
        Board b = new Board(l, false);
        assertNull(Script.run(b, "fill(0,0,5,3,2,5,'planks'); fill(6,0,5,9,2,5,'planks')", 5));
        int away = 0, set = 0;
        for (Foreman.Part p : b.parts()) { for (Map.Entry<BlockPos, IBlockState> e : p.cells) { if (e.getValue().getBlock() == Blocks.AIR) { away++; assertTrue(e.getKey().getX() == 4 || e.getKey().getX() == 5); } else { set++; } } }
        assertEquals(6, away);
        assertEquals(24, set);
    }

    // ---- the drawing board

    @Test public void aDrawingBecomesPartsOfAPlan() {
        Board b = draw("lot('Stolp', 'house'); walls(-3, 0, -3, 3, 5, 3, 'cobblestone'); fill(-3, 6, -3, 3, 6, 3, 'planks'); lot('Pot', 'street'); fill(-3, -1, 5, 3, -1, 6, 'gravel');");
        int stone = 0, gravel = 0;
        java.util.List<Foreman.Part> l = b.parts();
        assertEquals(2, l.size());
        for (Foreman.Part p : l) { for (Map.Entry<BlockPos, IBlockState> e : p.cells) { if (e.getValue().getBlock() == Blocks.COBBLESTONE) { stone++; assertTrue(e.getKey().getY() >= 64 && e.getKey().getY() <= 69); } if (e.getValue().getBlock() == Blocks.GRAVEL) { gravel++; assertEquals(63, e.getKey().getY()); } } }
        assertEquals(24 * 6, stone);
        assertEquals(14, gravel);
    }
    @Test public void aScriptHasOnlyTheBoard() {
        for (String s : new String[] {
                "Java.type('java.io.File')", "new java.io.File('x')", "Packages.java.lang.System.exit(1)", "load('http://127.0.0.1/')", "quit()", "exit(1)", "new JavaImporter()",
                "set.getClass()", "(function () { return this; }).constructor('return Java')().type('java.lang.Runtime').getRuntime()", "readFully('a')", "$EXEC('dir')", "__op.op('set', 1, 1, 1, 'stone')", "importClass(java.lang.System)"}) { wrong(s); }
    }
    @Test public void anEndlessScriptIsStopped() { long t = System.nanoTime(); wrong("while (true) { }"); wrong("while (true) { set(0, 0, 0, 'stone'); }"); assertTrue(System.nanoTime() - t < 9000000000L); }
    @Test public void everyWordTheArchitectIsToldExists() throws IOException {
        String t = Souls.text("architect.md");
        java.util.Set<String> l = new java.util.TreeSet<String>();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?<![\\w.])([a-z][A-Za-z]+)\\((?=[a-z\\[{'])").matcher(t);
        while (m.find()) { l.add(m.group(1)); }
        l.removeAll(java.util.Arrays.asList("function"));
        assertTrue(l.toString(), l.contains("doorway") && l.contains("watchtower") && l.contains("gate") && l.size() > 30);
        StringBuilder s = new StringBuilder();
        for (String w : l) { s.append("if (typeof ").append(w).append(" !== 'function') { print('MISSING ").append(w).append("'); }\n"); }
        Board b = draw(s.toString());
        assertFalse(b.said.toString(), b.said.toString().contains("MISSING"));
    }
    @Test public void newerNamesOfBlocksAreUnderstood() { draw("slab(0, 0, 0, 'oak', true); set(1, 0, 0, 'spruce_slab[type=top]'); set(2, 0, 0, 'stone_brick_stairs[facing=north,half=top]'); set(3, 0, 0, 'white_wool'); doorway(4, 0, 4, 'south', 'oak');"); }
    @Test public void everyNameTheArchitectMayUseIsABlock() {
        java.util.List<String> all = new java.util.ArrayList<String>(Blocks12.ALIAS.keySet());
        StringBuilder bad = new StringBuilder();
        for (String w : new String[] {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak"}) { for (String t : new String[] {"planks", "log", "wood", "leaves", "sapling", "slab", "stairs", "fence", "fence_gate", "door", "trapdoor", "pressure_plate", "button"}) { all.add(w + "_" + t); } }
        all.remove("flowing_lava"); // refused on purpose, as are signs
        for (String n : all) { try { Blocks12.of(n); } catch (Blocks12.Unknown u) { bad.append(u.getMessage()).append("; "); } }
        assertEquals("", bad.toString());
        assertEquals(Blocks.OAK_FENCE, Blocks12.of("fence").getBlock());
        assertEquals(Blocks.OAK_FENCE_GATE, Blocks12.of("oak_fence_gate[facing=east]").getBlock());
    }
    @Test public void aWrongBlockIsNamed() { assertTrue(wrong("set(0, 0, 0, 'unobtainium')").contains("unobtainium")); }

    // ---- the tools

    private static int post(String config, String auth, String body, StringBuilder out) throws IOException {
        String url = new JsonParser().parse(config).getAsJsonObject().getAsJsonObject("mcpServers").getAsJsonObject("world").get("url").getAsString();
        assertTrue(url.startsWith("http://127.0.0.1:"));
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod("POST"); c.setDoOutput(true);
        if (auth != null) { c.setRequestProperty("Authorization", "Bearer " + auth); }
        c.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
        int code = c.getResponseCode();
        if (code == 200) { java.util.Scanner s = new java.util.Scanner(c.getInputStream(), "UTF-8").useDelimiter("\\A"); out.append(s.hasNext() ? s.next() : ""); }
        return code;
    }
    @Test public void onlyWhoHasTheSecretGetsTheTools() throws IOException {
        String key = Mcp.open(new Mcp.Kit() {
            @Override public JsonArray tools() { return Tools.LIST; }
            @Override public JsonArray call(String tool, JsonObject a) { if (tool.equals("no")) { throw new Mcp.Refused("not that"); } return Mcp.text(tool + " " + a.get("x").getAsInt()); }
        });
        try {
            String conf = Mcp.config(key), call = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/call\",\"params\":{\"name\":\"NAME\",\"arguments\":{\"x\":5}}}";
            StringBuilder b = new StringBuilder();
            assertEquals(401, post(conf, null, call, b));
            assertEquals(401, post(conf, "0123", call, b));
            assertEquals(200, post(conf, key, call.replace("NAME", "yes"), b));
            assertTrue(b.toString(), b.toString().contains("yes 5"));
            b.setLength(0);
            assertEquals(200, post(conf, key, call.replace("NAME", "no"), b));
            assertTrue(b.toString(), b.toString().contains("not that") && b.toString().contains("\"isError\":true"));
            Mcp.close(key);
            assertEquals(401, post(conf, key, call, b));
        } finally { Mcp.stop(); }
    }
    @Test public void everyToolHasAnHonestDescription() {
        java.util.Set<String> seen = new java.util.HashSet<String>();
        for (com.google.gson.JsonElement e : Tools.LIST) {
            JsonObject t = e.getAsJsonObject();
            assertTrue(seen.add(t.get("name").getAsString()));
            assertTrue(t.get("description").getAsString().length() > 20);
            assertEquals("object", t.getAsJsonObject("inputSchema").get("type").getAsString());
        }
        assertTrue(seen.containsAll(java.util.Arrays.asList("design", "plan", "recruit_slaves", "assign_slaves", "place_chests", "raise_army", "army_order", "garrison")));
    }
    @Test public void normanMakesNoMenOutOfNowhere() throws IOException {
        try (java.io.InputStream in = SoulTest.class.getResourceAsStream("/assets/rwsoul/characters/norman.json")) {
            assertFalse(Mcp.yes(new JsonParser().parse(new java.io.InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject(), "calls", true));
        }
        String all = Tools.LEADS.toString();
        for (String n : new String[] {"\"soldiers\"", "raise_army", "garrison", "companions", "gather|call", "\"call\"", "out of nowhere", "call: kinds"}) { assertFalse(n, all.contains(n)); }
        for (String n : new String[] {"my_men", "army_create", "army_order", "gather", "ship", "work"}) { assertTrue(n, all.contains(n)); }
        assertEquals(Tools.LIST.size() - 4, Tools.LEADS.size());
        assertTrue(Tools.LIST.toString().contains("call = new ones come out of nowhere."));
        String t; try (java.io.InputStream in = SoulTest.class.getResourceAsStream("/assets/rwsoul/soul.md"); java.util.Scanner z = new java.util.Scanner(in, "UTF-8").useDelimiter("\\A")) { t = z.next(); }
        String may = Soul.which(t, true), not = Soul.which(t, false);
        assertTrue(may.contains("raise_army") && !may.contains("cannot make soldiers appear"));
        assertTrue(!not.contains("raise_army") && !not.contains("garrison") && not.contains("cannot make soldiers appear"));
        for (String x : new String[] {may, not}) { assertFalse(x.contains("{calls}") || x.contains("{leads}") || x.contains("{/")); assertTrue(x.contains("{memory}")); }
    }
    @Test public void aCaptainOfSoldiersHasNoHandInLabour() {
        String all = Tools.of(false, false).toString();
        for (String n : new String[] {"design", "plans", "plan", "town", "slaves", "recruit_slaves", "assign_slaves", "place_chests", "dig_mine", "fell_trees", "materials", "raise_army"}) { assertFalse(n, all.contains("\"name\":\"" + n + "\"")); }
        for (String n : new String[] {"my_men", "army", "army_order", "army_create", "ship", "move", "work", "team_order"}) { assertTrue(n, all.contains("\"name\":\"" + n + "\"")); }
        assertSame(Tools.LIST, Tools.of(true, true));
        assertSame(Tools.LEADS, Tools.of(false, true));
        assertTrue(Tools.toil("get log 8; build planks 1 2 3") && Tools.toil("Dig 1 2 3"));
        assertFalse(Tools.toil("get porkchop 4; hunt pig 2; give food to builder"));
    }
    @Test public void heFollowsOnlyWhenToldSo() {
        for (String x : new String[] {"Follow me, Norman.", "come with me", "Norman, stay close!", "sledi mi", "Norman, sledite mi", "pojdi z mano", "hodi za mano", "Let\u2019s go!"}) { assertTrue(x, Tools.escort(x)); }
        for (String x : new String[] {"", "All right, Norman, leave the slaves to work and you come here.", "Norman, prudi do mene!", "pridi sem", "Great job on the church, Norman.", "Stop following me and come here", "don't follow me", "ne sledi mi vec", "nehaj mi slediti"}) { assertFalse(x, Tools.escort(x)); }
        assertTrue(Tools.LIST.toString().contains("come|follow|stay") || Tools.LIST.toString().contains("\"come\""));
    }
    @Test public void theStoryOfTheRealmGrowsAndEverybodyHearsOfIt() {
        Realm r = new Realm("test");
        assertNull(r.tell("The war now", "We wait for Williams.", false));
        assertNull(r.mark("Castle", new BlockPos(750, 96, 295), "Seat of the king"));
        assertNull(r.mark("Castle gate", new BlockPos(733, 102, 272), ""));
        assertEquals(new BlockPos(750, 96, 295), r.place("castle").at());
        assertEquals(102, r.place("the castle gate").y);
        assertNull("two gates, two castles: never a guess", r.place("cas"));
        assertNull(r.tell("war now", "He has sent an envoy.", true));
        assertEquals("We wait for Williams. He has sent an envoy.", r.story.get("The war now"));
        assertNull(r.tell("the war now", "There is peace.", false));
        assertEquals(1, r.story.size());
        assertNotNull(r.tell("x", new String(new char[Realm.LONG + 1]).replace((char) 0, 'a'), false));
        assertNull(r.mark("castle", null, "Burnt down"));
        assertEquals(750, r.place("Castle").x);
        Realm q = new Realm("copy");
        q.read(r.write());
        assertEquals(r.text(), q.text());
        int n = q.news.size();
        q.read(r.write());
        assertEquals("what has not changed is no news", n, q.news.size());
        r.drop("the war now"); assertTrue(r.unmark("castle"));
        q.read(r.write());
        assertEquals(n + 2, q.news.size());
        assertTrue(q.text().contains("Castle gate") && !q.text().contains("peace"));
    }
    @Test public void aRoadIsTakenUpAndDownButNotForAStroll() {
        Realm r = new Realm("test");
        r.read("{\"roads\":{\"Castle road\":[[670,77,292],[659,97,298],[620,108,260],[700,104,272],[745,106,271],[747,96,290]]}}");
        BlockPos market = new BlockPos(685, 77, 285), hall = new BlockPos(750, 96, 295), camps = new BlockPos(782, 79, 270);
        assertEquals("from the market by the stairs, not up the rock", 6, r.way(market, hall).size());
        assertEquals(new BlockPos(670, 77, 292), r.way(market, hall).get(0));
        assertEquals("and down again", new BlockPos(670, 77, 292), r.way(hall, market).get(5));
        assertEquals("under the high road he does not jump onto it", new BlockPos(670, 77, 292), r.way(new BlockPos(700, 77, 271), hall).get(0));
        assertEquals("on the high road he goes on ahead", new BlockPos(745, 106, 271), r.way(new BlockPos(705, 104, 272), hall).get(1));
        assertTrue(r.way(market, new BlockPos(700, 76, 266)).isEmpty());
        assertTrue(r.way(market, camps).isEmpty());
        Realm q = new Realm("copy");
        q.read(r.write());
        assertEquals("a character who writes keeps the roads", r.roads, q.roads);
        assertTrue(new Realm("none").way(market, hall).isEmpty());
    }
}
