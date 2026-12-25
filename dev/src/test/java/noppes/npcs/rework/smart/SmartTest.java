package noppes.npcs.rework.smart;

import static org.junit.Assert.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.junit.BeforeClass;
import org.junit.Test;

/** What the smart NPC knows and understands, without a world. */
public class SmartTest {
    @BeforeClass public static void game() { Bootstrap.register(); }

    @Test public void ordersAreReadAndWrittenBack() {
        Task t = Task.parse("ubij Jaka");
        assertEquals(Task.Kind.KILL, t.kind);
        assertEquals("Jaka", t.arg);
        t = Task.parse("gather diamond 10");
        assertEquals("diamond", t.arg);
        assertEquals(10, t.n);
        assertArrayEquals(new int[] {100, 64, -20}, Task.parse("go 100 64 -20").place());
        assertArrayEquals(new int[] {5, -1, 7}, Task.parse("go 5 7").place());
        assertArrayEquals(new int[] {1, 2, 3}, Task.parse("raid 1 2 3").place());
        assertEquals(20, Task.parse("raid Jaka 20").n);
        assertNull(Task.parse("dober dan"));
        assertNull(Task.parse(" "));
        for (String s : new String[] {"kill Jaka", "beat", "raid Jaka 20", "gather iron_ingot 3", "recruit 6", "fight Tine"}) { assertEquals(s, Task.parse(s).toString()); }
    }

    @Test public void namesMatchWithoutHooks() {
        assertTrue(Talk.same("Primož", "primoz"));
        assertTrue(Talk.same("Gašper", "GAŠPER"));
        assertFalse(Talk.same("Tine", "Tina"));
        assertEquals("Čšž".length(), Talk.fold("Čšž").length());
    }

    /** Every step from bare hands to the eyes of ender has a source, and no thing hangs on itself alone. */
    @Test public void knowsTheWayToTheDragon() {
        for (String s : new String[] {"log", "planks", "stick", "wooden_pickaxe", "cobblestone", "stone_pickaxe", "furnace", "coal", "iron_ore", "iron_ingot", "iron_pickaxe", "iron_sword", "iron_chestplate", "shield",
                "bucket", "diamond", "diamond_pickaxe", "diamond_chestplate", "bow", "arrow", "flint_and_steel", "ender_pearl", "blaze_rod", "blaze_powder", "ender_eye", "bed", "wooden_door", "torch", "chest", "crafting_table"}) {
            Know.Thing t = Know.thing(s);
            assertNotNull(s, t);
            assertFalse(s + " has no source", t.sources.isEmpty());
        }
    }

    @Test public void packTakesCountsAndChooses() {
        Pack p = new Pack();
        assertTrue(p.add(new ItemStack(Blocks.COBBLESTONE, 40)).isEmpty());
        assertTrue(p.add(new ItemStack(Blocks.COBBLESTONE, 40)).isEmpty());
        Item cobble = Item.getItemFromBlock(Blocks.COBBLESTONE);
        assertEquals(80, p.count(cobble));
        assertEquals(34, p.free());
        int n = 0;
        for (ItemStack s : p.take(s -> s.getItem() == cobble, 70)) { n += s.getCount(); }
        assertEquals(70, n);
        assertEquals(10, p.count(cobble));
        p.add(new ItemStack(Items.WOODEN_SWORD));
        p.add(new ItemStack(Items.IRON_SWORD));
        p.add(new ItemStack(Items.STONE_PICKAXE));
        assertSame(Items.IRON_SWORD, p.getStackInSlot(p.weapon()).getItem());
        assertEquals(1, p.pickTier());
        assertFalse(p.canShoot());
        p.add(new ItemStack(Items.BOW));
        p.add(new ItemStack(Items.ARROW, 5));
        assertTrue(p.canShoot());
        Pack q = new Pack();
        q.load(p.save());
        assertEquals(p.summary(), q.summary());
    }

    /** The arrow leaves at the angle at which the arrow of the game comes down on the target. */
    @Test public void aimsOverTheWholeRange() {
        for (double[] t : new double[][] {{10, 0}, {25, 5}, {40, -8}, {30, 20}, {44, 0}}) {
            double[] a = Hands.aim(t[0], t[1], 0);
            double x = 0, y = 0, vx = a[0] * 3, vy = a[1] * 3;
            while (x + vx < t[0]) { x += vx; y += vy; vx *= 0.99; vy = vy * 0.99 - 0.05; }
            assertEquals("at " + t[0], t[1], y + vy * (t[0] - x) / vx, 0.6);
        }
    }

    @Test public void theAnswerIsFoundAmongOtherLines() throws Exception {
        String env = "{\"type\":\"result\",\"is_error\":false,\"result\":\"Here: {\\\"say\\\": \\\"Grem.\\\", \\\"order\\\": \\\"\\\"} \"}";
        assertEquals("Grem.", Claude.form("[claude-code:unrecognized_model] {\"model\":\"x\"}\r\n" + env + "\n").get("say").getAsString());
        assertEquals("Grem.", Claude.form(env).get("say").getAsString());
        try { Claude.form("Not logged in"); fail(); } catch (java.io.IOException told) { assertTrue(told.getMessage().contains("Not logged in")); }
        try { Claude.form("{\"is_error\":true,\"result\":\"limit\"}"); fail(); } catch (java.io.IOException told) { assertEquals("limit", told.getMessage()); }
    }

    @Test public void aPickaxeAboutToBreakIsNone() {
        ItemStack s = new ItemStack(Items.STONE_PICKAXE);
        assertFalse(Pack.spent(s));
        s.setItemDamage(s.getMaxDamage() - 5);
        assertTrue(Pack.spent(s));
        assertFalse(Pack.spent(new ItemStack(Items.STONE_SWORD)));
    }

    @Test public void everyCharacterHasAName() {
        Set<String> seen = new HashSet<String>();
        for (Persona p : Persona.values()) { assertTrue(seen.add(p.name())); assertSame(p, Persona.of(p.name())); }
        assertTrue(seen.size() >= 6);
    }

    @Test public void generalGivesEveryUnitItsPeople() {
        List<WarPlan.Soldier> l = new ArrayList<WarPlan.Soldier>();
        for (int i = 0; i < 19; i++) { l.add(new WarPlan.Soldier(true, i == 3 ? 2 : 0, i == 5 ? 2 : 0)); }
        WarPlan.split(l);
        int[] n = new int[WarPlan.Unit.values().length];
        for (WarPlan.Soldier s : l) { n[s.unit.ordinal()]++; }
        assertEquals(3, n[WarPlan.Unit.ASSASSIN.ordinal()]);
        assertEquals(2, n[WarPlan.Unit.GUARD.ordinal()]);
        assertEquals(7, n[WarPlan.Unit.CAVALRY.ordinal()]);
        assertEquals(7, n[WarPlan.Unit.INFANTRY.ordinal()]);
        assertEquals(WarPlan.Unit.ASSASSIN, l.get(3).unit);
        assertEquals(WarPlan.Unit.GUARD, l.get(5).unit);
        List<WarPlan.Soldier> few = new ArrayList<WarPlan.Soldier>();
        for (int i = 0; i < 3; i++) { few.add(new WarPlan.Soldier(false, 0, 0)); }
        WarPlan.split(few);
        for (WarPlan.Soldier s : few) { assertEquals(WarPlan.Unit.INFANTRY, s.unit); }
    }

    @Test public void ranksStandBehindEachOther() {
        // Facing east: the second rank stands to the west of the first, the ranks are centred.
        double[] a = WarPlan.slot(0, 6, 3, 2, 100, 50, 1, 0), b = WarPlan.slot(2, 6, 3, 2, 100, 50, 1, 0), c = WarPlan.slot(3, 6, 3, 2, 100, 50, 1, 0);
        assertEquals(100, a[0], 1e-9); assertEquals(48, a[1], 1e-9);
        assertEquals(52, b[1], 1e-9);
        assertEquals(98, c[0], 1e-9); assertEquals(48, c[1], 1e-9);
    }

    @Test public void generalKeepsHisDistanceAndKnowsWhenItIsLost() {
        List<double[]> foes = new ArrayList<double[]>();
        assertEquals(38, WarPlan.reach(foes, 0, 0, 1, 0), 1e-9);
        foes.add(new double[] {30, 0});
        assertEquals(60, WarPlan.reach(foes, 0, 0, 1, 0), 1e-9);
        assertEquals(38, WarPlan.reach(foes, 0, 0, -1, 0), 1e-9);
        assertTrue(WarPlan.rough(new double[] {64, 64, 65, 65}) < WarPlan.rough(new double[] {64, Double.NaN, 64, 70}));
        assertFalse(WarPlan.lost(60, 100, 200, 0.5));
        assertTrue(WarPlan.lost(40, 100, 200, 0.5));
        assertFalse(WarPlan.lost(40, 100, 30, 0.5));
    }

    @Test public void onlyAGeneralUnderstandsTheseWords() {
        assertEquals("me", War.words("Ti si general!"));
        assertEquals("me", War.words("zdaj si poveljnik"));
        assertEquals("retreat", War.words("Umik!"));
        assertEquals("now", War.words("Juriš!"));
        assertNull(War.words("napadi Jaka"));
        assertNull(War.words("general je zanič"));
    }
}
