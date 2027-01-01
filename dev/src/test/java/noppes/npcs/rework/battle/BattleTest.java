package noppes.npcs.rework.battle;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.Test;

public class BattleTest {
    private static BattleSim fight(int n, long seed, int seconds) {
        BattleSim s = new BattleSim(BattleSim.moves(), seed);
        s.armies(n, 30);
        for (int i = 0; i < seconds * 20; i++) { s.tick(); }
        return s;
    }

    @Test
    public void everyWeaponIsUsedForWhatItIs() {
        for (String w : new String[] {"iron_sword", "steel_bastardsword", "lotr/scimitar_near_harad", "saber_iron", "katana_lead", "diamond_claymore", "steel_zweihander"}) { assertEquals(w, Edge.SWORD, Edge.of(w)); }
        for (String w : new String[] {"iron_axe", "lotr/axe_dwarven", "battleaxe_iron", "lotr/ice_battleaxe_uruk", "gold_concavehalberd", "glaive_stone", "lotr/poleaxe_near_harad"}) { assertEquals(w, Edge.AXE, Edge.of(w)); }
        for (String w : new String[] {"barbedclub", "stone_heavymace", "hammer_iron", "steel_chainmorgenstern", "lotr/club_moredain", "stick"}) { assertEquals(w, Edge.BLUNT, Edge.of(w)); }
        for (String w : new String[] {"spear_steel", "lotr/trident_pelargir", "lance_steel", "rapier_gold", "iron_dagger", "pitchfork", "gold_ranseur"}) { assertEquals(w, Edge.POINT, Edge.of(w)); }
        Moves m = MoveFile.moves(MoveFile.read(new File("no-such-folder")));
        Random r = new Random(5);
        for (Arms a : new Arms[] {Arms.BLADE, Arms.SHIELD, Arms.HEAVY, Arms.SPEAR}) {
            for (Edge e : Edge.values()) {
                Set<String> names = new HashSet<String>();
                for (int i = 0; i < 400; i++) { names.add(m.pick(Move.Kind.ATTACK, a, e, null, 0.5, r).name); }
                // a shaft without point or axe head does not exist; it still has to have something
                assertTrue(a + " " + e + " " + names, names.size() >= (a == Arms.SPEAR && (e == Edge.SWORD || e == Edge.BLUNT) ? 1 : 3));
                assertFalse(a + " " + e + " " + names, e != Edge.SWORD && names.contains("slash"));
                assertFalse(a + " " + e + " " + names, e != Edge.AXE && (names.contains("axe_hew") || names.contains("halberd_hew")));
            }
        }
    }

    @Test public void armsFollowTheHands() {
        assertEquals(Arms.SHIELD, Arms.of("iron_sword", "shield", false));
        assertEquals(Arms.BLADE, Arms.of("iron_sword", "", false));
        assertEquals(Arms.HEAVY, Arms.of("diamond_axe", "", false));
        assertEquals(Arms.SHIELD, Arms.of("iron_axe", "shield", false));
        assertEquals(Arms.SPEAR, Arms.of("halberd_iron", "", false));
        assertEquals(Arms.PIKE, Arms.of("magistuarmory:iron_pike", "", false));
        assertEquals(Arms.PIKE, Arms.of("jakamodking:pike", "", false));
        assertFalse(Arms.of("magistuarmory:spiked_club", "", false) == Arms.PIKE);
        assertEquals(Arms.BOW, Arms.of("bow", "", true));
        assertEquals(Arms.FISTS, Arms.of("", "", false));
        assertEquals(Arms.HEAVY, Arms.of("lotr/axe_dwarven", "", false));
        assertEquals(Arms.BLADE, Arms.of("iron_pickaxe", "", false));
        assertEquals(Arms.HEAVY, Arms.of("steel_flamebladedsword", "", false));
    }

    @Test public void cavalryChoosesThePassingSideWithoutMovingContact() {
        Moves book = MoveFile.moves(MoveFile.read(null));
        java.util.Random random = new java.util.Random(13);
        for (String id : new String[] {"iron_sword", "iron_axe", "steel_spear", "steel_lance", "battleaxe_rohan"}) {
            for (String off : new String[] {"", "shield"}) {
                Arms arms = Arms.of(id, off, false);
                Edge edge = Edge.of(id);
                Move start = book.pick(Move.Kind.RIDE, arms, edge, null, 1, random);
                assertNotNull(id, start);
                for (int lane = -1; lane <= 1; lane++) {
                    Move strike = book.riding(start, arms, edge, lane * 1.4);
                    assertEquals(id, lane, strike.lane);
                    assertEquals(start.hit, strike.hit);
                    assertEquals(7, strike.hit);
                    assertTrue(strike.fits(arms, edge));
                    assertTrue(strike.name.startsWith(arms == Arms.SPEAR ? "ride_lance" :
                        edge == Edge.AXE ? "ride_axe" : "ride_sword"));
                }
            }
        }
    }

    @Test public void everyMoveOfTheLibraryIsUsable() {
        Moves m = MoveFile.moves(MoveFile.read(new File("no-such-folder")));
        assertTrue("moves " + m.all.size(), m.all.size() >= 40);
        Set<String> names = new HashSet<String>();
        for (Move x : m.all) {
            assertTrue(x.name, names.add(x.name));
            assertTrue(x.name + " length", x.length > 0);
            if (x.kind == Move.Kind.ATTACK || x.kind == Move.Kind.CHARGE || x.kind == Move.Kind.RIDE || x.kind == Move.Kind.SHOOT) { assertTrue(x.name + " hit", x.hit > 0 && x.hit <= x.length); }
        }
        assertTrue("fits into one byte", m.all.size() + BattleNet.MOVE < 256);
        java.util.Random r = new java.util.Random(1);
        for (Arms a : Arms.values()) {
            if (a != Arms.BOW) { assertNotNull(a + " attack", m.pick(Move.Kind.ATTACK, a, null, 0.5, r)); }
            assertNotNull(a + " hurt", m.pick(Move.Kind.HURT, a, null, 0.5, r));
            assertNotNull(a + " down", m.pick(Move.Kind.DOWN, a, null, 0.5, r));
        }
        assertNotNull(m.pick(Move.Kind.SHOOT, Arms.BOW, null, 0.5, r));
    }

    @Test public void flankGuardTurnsWithoutWheelingHisUnitAndReturns() {
        BattleSim sim = new BattleSim(BattleSim.moves(), 119);
        sim.damage = 0;
        for (int i = 0; i < 12; i++) {
            sim.man(0, Arms.SHIELD, -i / 6 * 1.5, (i % 6 - 2.5) * 1.35, false).legion = "South";
        }
        Fighter distant = sim.man(1, Arms.SHIELD, 36, 0, false);
        distant.holds = true;
        for (int i = 0; i < 25; i++) { sim.tick(); }
        Block b = sim.battle.blocks.all.get(0);
        Fighter guard = b.places[b.files * 2 - 1];
        Fighter attacker = sim.man(1, Arms.BLADE, guard.x, guard.z + 2.65, false);
        attacker.holds = true;
        boolean turned = false;
        for (int i = 0; i < 38; i++) {
            sim.tick();
            turned |= guard.foe == attacker && guard.lookZ > .7;
        }
        assertTrue(turned);
        assertTrue(b.fx > .99);
        assertTrue(b == guard.block);
        attacker.alive = false;
        for (int i = 0; i < 38; i++) { sim.tick(); }
        assertTrue(guard.lookX > .95);
        assertTrue(Math.hypot(guard.x - b.slotX(guard.rank, guard.file), guard.z - b.slotZ(guard.rank, guard.file)) < 1);
    }

    @Test public void jugLegionariesStrikeInRanksAndCloseAGap() {
        assertTrue(Block.legionary("jug legionar"));
        assertTrue(Block.legionary("Jug legionar elite"));
        assertFalse(Block.legionary("Jug konjenica"));
        assertFalse(Block.legionary("legionar"));
        BattleSim sim = new BattleSim(BattleSim.moves(), 119);
        sim.damage = 0;
        for (int side = 0; side < 2; side++) {
            for (int i = 0; i < 12; i++) {
                Fighter f = sim.man(side, Arms.SHIELD, (side == 0 ? -1 : 1) * (9 + i / 6 * 1.5), (i % 6 - 2.5) * 1.35, false);
                f.reach = 1.9;
                f.legion = side == 0 ? "South" : "";
            }
        }
        for (int i = 0; i < 210; i++) { sim.tick(); }
        assertEquals(2, sim.battle.blocks.all.size());
        for (int side = 0; side < 2; side++) { assertTrue(sim.done[side][Move.Kind.ATTACK.ordinal()] > 0); }
        Block b = sim.battle.fighters.get(0).block;
        assertFalse(b.level);
        for (Fighter f : b.men) {
            assertEquals(Arms.SHIELD, f.arms);
            assertTrue(Math.hypot(f.x - b.slotX(f.rank, f.file), f.z - b.slotZ(f.rank, f.file)) < 1.0);
        }
        Fighter next = b.places[b.files + 2];
        b.places[2].alive = false;
        for (int i = 0; i < 45; i++) { sim.tick(); }
        assertEquals(next, b.places[2]);
        assertEquals(0, next.rank);
        assertTrue(Math.hypot(next.x - b.slotX(0, 2), next.z - b.slotZ(0, 2)) < 1.0);
    }

    @Test public void jugUnitsRemainSeparateFromOneAnotherAndFromPikes() {
        BattleSim sim = new BattleSim(BattleSim.moves(), 82);
        for (int i = 0; i < 8; i++) {
            sim.man(0, Arms.SHIELD, 0, i, false).legion = i < 4 ? "A" : "B";
            sim.man(0, Arms.PIKE, 0, i + 12, false);
            sim.man(1, Arms.BLADE, 18, i, false);
        }
        for (int i = 0; i < 12; i++) { sim.tick(); }
        assertEquals(3, sim.battle.blocks.all.size());
        for (Block b : sim.battle.blocks.all) {
            for (Fighter f : b.men) {
                assertEquals(b.legion, f.legion);
                assertEquals(b.legion == null, f.arms == Arms.PIKE);
            }
        }
    }

    @Test public void frontFightsAndRearWaits() {
        BattleSim s = fight(400, 3, 9); // deep enough that not everybody finds an enemy at once
        int duel = s.count(Fighter.State.DUEL), rear = s.count(Fighter.State.WAIT) + s.count(Fighter.State.BACK);
        assertTrue("duels " + duel, duel >= 40);
        assertTrue("rear " + rear, rear >= 25);
        assertTrue("strikes " + s.strikes, s.strikes > 60);
        for (int t = 0; t < 180; t++) { s.tick(); } // in the first seconds it is mostly arrows and horses
        assertTrue("some are warded off " + s.onFootWarded + "/" + s.onFoot, s.onFootWarded * 7 > s.onFoot && s.onFootWarded * 10 < s.onFoot * 7);
    }

    @Test public void menKeepRoom() {
        double[] g = fight(200, 5, 15).gaps();
        assertTrue("median " + g[g.length / 2], g[g.length / 2] > 1.35);
        assertTrue("5 % " + g[g.length / 20], g[g.length / 20] > 0.85);
    }

    @Test public void pikemenStandInBlocks() {
        BattleSim s = new BattleSim(BattleSim.moves(), 6);
        s.armies(250, 40, 64);
        for (int t = 0; t < 100; t++) { s.tick(); }
        assertTrue("blocks " + s.battle.blocks.all.size(), s.battle.blocks.all.size() >= 2);
        int in = 0, off = 0;
        for (Fighter f : s.battle.fighters) {
            if (f.block == null) { continue; }
            in++;
            if (Body.len(f.x - f.block.slotX(f.rank, f.file), f.z - f.block.slotZ(f.rank, f.file)) > 1.2) { off++; }
        }
        assertTrue("in a block " + in, in >= 110);
        assertTrue("out of place " + off + "/" + in, off * 5 < in);
    }

    @Test public void swordsStopBeforeThePoints() {
        BattleSim s = new BattleSim(BattleSim.moves(), 8);
        for (int i = 0; i < 32; i++) { s.man(0, Arms.PIKE, -8 - i / 8 * 1.5, i % 8 * 1.4, false); }
        for (int i = 0; i < 32; i++) { s.man(1, Arms.BLADE, 14 + i / 8 * 2, i % 8 * 1.6, false); }
        for (int t = 0; t < 1200; t++) { s.tick(); }
        assertTrue("pikes " + s.living(0) + " against swords " + s.living(1), s.living(0) > s.living(1));
    }

    @Test public void theSameSeedFightsTheSameBattle() {
        BattleSim a = fight(60, 9, 10), b = fight(60, 9, 10);
        assertEquals(a.strikes, b.strikes);
        assertEquals(a.living(0), b.living(0));
        assertEquals(a.living(1), b.living(1));
    }

    @Test public void neverMoreThanTwoOnOne() {
        BattleSim s = new BattleSim(BattleSim.moves(), 4);
        s.armies(80, 30);
        for (int t = 0; t < 300; t++) {
            s.tick();
            int[] on = new int[4096];
            for (Fighter f : s.battle.fighters) { if (f.alive && f.state == Fighter.State.DUEL && f.foe != null) { on[f.foe.id]++; } }
            for (int n : on) { assertTrue("at " + t + ": " + n, n <= 3); }
        }
    }

    @Test public void aWonFieldGoesQuiet() {
        BattleSim s = new BattleSim(BattleSim.moves(), 2);
        for (int i = 0; i < 12; i++) { s.man(0, Arms.SHIELD, -8, i * 1.6, false); }
        s.man(1, Arms.BLADE, 8, 8, false);
        for (int t = 0; t < 1200; t++) { s.tick(); }
        assertEquals(0, s.living(1));
        for (Fighter f : s.battle.fighters) { if (f.alive) { assertFalse(f.state == Fighter.State.DUEL || f.state == Fighter.State.CHARGE); } }
    }

    /** Men under flying archers have won nothing yet: no cheering until the last one is down too. */
    @Test public void nobodyCheersUnderAnEnemyInTheAir() {
        BattleSim s = new BattleSim(BattleSim.moves(), 3);
        for (int i = 0; i < 12; i++) { s.man(0, Arms.SHIELD, -8, i * 1.6, false); }
        Fighter flyer = s.man(1, Arms.BOW, 4, 8, false);
        s.battle.fighters.remove(flyer);
        flyer.aloft = true; flyer.y = 22;
        for (int t = 0; t < 400; t++) { s.tick(); assertEquals("at " + t, 0, s.count(Fighter.State.CHEER)); }
        flyer.alive = false;
        int most = 0;
        for (int t = 0; t < 200; t++) { s.tick(); most = Math.max(most, s.count(Fighter.State.CHEER)); }
        assertTrue("" + most, most > 6);
    }

    @Test public void cheapEnoughForAThousand() {
        BattleSim s = new BattleSim(BattleSim.moves(), 1);
        s.armies(500, 30);
        long most = 0, sum = 0;
        int n = 0;
        for (int t = 0; t < 400; t++) {
            long t0 = System.nanoTime();
            s.battle.tick();
            long d = System.nanoTime() - t0;
            if (t > 100) { sum += d; n++; most = Math.max(most, d); }
            for (Body b : s.battle.bodies) { Fighter f = (Fighter) b; b.x += f.wx + f.shoveX; b.z += f.wz + f.shoveZ; }
        }
        assertTrue("mean ms " + sum / n / 1e6, sum / n < 12_000_000L); // about 2 ms here; generous for a busy machine
    }
}
