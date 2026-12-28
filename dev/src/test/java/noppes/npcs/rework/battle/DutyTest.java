package noppes.npcs.rework.battle;

import static org.junit.Assert.*;

import java.util.Random;
import noppes.npcs.rework.army.ArmyStaffCodec;
import noppes.npcs.rework.general.Order;
import org.junit.Test;

/** M31: the class of a soldier is what his owner says, whatever he holds. */
public class DutyTest {
    @Test public void theOwnerDecidesNotTheWeapon() {
        assertEquals(Arms.PIKE, Duty.PIKE.arms("iron_sword", "", false));
        assertEquals(Arms.PIKE, Duty.PIKE.arms("", "", false));
        assertEquals(Arms.BLADE, Duty.SWORD.arms("iron_pike", "", false));
        assertEquals(Arms.SHIELD, Duty.SWORD.arms("iron_sword", "shield", false));
        assertEquals(Arms.BLADE, Duty.SWORD.arms("bow", "", true));
        assertEquals(Arms.BOW, Duty.BOW.arms("iron_sword", "", true));
        assertEquals("nothing to shoot", Arms.BLADE, Duty.BOW.arms("iron_sword", "", false));
        assertEquals("one hand holds the banner", Arms.SPEAR, Duty.BANNER.arms("iron_pike", "", false));
    }
    @Test public void automaticIsAsBefore() {
        for (String main : new String[] {"", "iron_sword", "iron_pike", "bow", "diamond_axe", "halberd_iron", "ladder"}) {
            for (String off : new String[] {"", "shield"}) { for (int s = 0; s < 2; s++) { assertEquals(Arms.of(main, off, s == 1), Duty.AUTO.arms(main, off, s == 1)); } }
        }
    }
    @Test public void namesAreReadAndUnknownOnesAreAutomatic() {
        for (Duty d : Duty.values()) { assertEquals(d, Duty.of(d.id)); assertEquals(d, Duty.of(d.ordinal())); }
        assertEquals(Duty.AUTO, Duty.of("")); assertEquals(Duty.AUTO, Duty.of("general")); assertNull(Duty.find("general")); assertNull(Duty.of(99));
        assertTrue(Duty.look("customnpcs:lotr/pike_iron") && Duty.look("") && Duty.look("rwpike:ice"));
        assertFalse(Duty.look("no colon") || Duty.look(null) || Duty.look("a:B"));
    }
    @Test public void everyArmyHasItsPikes() {
        assertEquals(PikeStyle.ICE, PikeStyle.by("iron_pike", "elza-2"));
        assertEquals(PikeStyle.IRON, PikeStyle.by("", "vojska", "Williams knight"));
        assertEquals(PikeStyle.WOOD, PikeStyle.by("iron_pike", "Sani_1"));
        assertEquals(PikeStyle.WOOD, PikeStyle.by("iron_pike", "sani"));
        assertEquals("whole words only", PikeStyle.CLASSIC, PikeStyle.by("iron_pike", "police", "Sanitar"));
        assertEquals("by what he holds", PikeStyle.ICE, PikeStyle.by("lotr/ice_pike_uruk", "garda"));
        for (PikeStyle s : PikeStyle.values()) { assertEquals(s, PikeStyle.of(s.look())); assertTrue(Duty.look(s.look())); }
        assertNull(PikeStyle.of("customnpcs:lotr/pike_iron")); assertNull(PikeStyle.of(""));
    }
    @Test public void packetsComeThroughAndRubbishDoesNot() {
        ArmyStaffCodec.DutyRequest r = ArmyStaffCodec.dutyRequest(new ArmyStaffCodec.DutyRequest(7, 1234, Duty.PIKE, "customnpcs:lotr/pike_near_harad").encode());
        assertEquals(1234, r.npc); assertEquals(Duty.PIKE, r.duty); assertEquals("customnpcs:lotr/pike_near_harad", r.look);
        Order o = new Order(); o.what = Order.Do.DUTY; o.target = Duty.BANNER.ordinal(); o.look = "rwpike:wood";
        Order.Group g = new Order.Group(); g.unit = "Sani"; g.men = new int[] {1, 2}; o.groups.add(g);
        Order q = Order.decode(o.encode());
        assertEquals("rwpike:wood", q.look); assertEquals(Duty.BANNER.ordinal(), q.target);
        o.target = 50; assertNull(Order.decode(o.encode())); o.target = 1; o.look = "x"; assertNull(Order.decode(o.encode())); o.look = "-"; assertNotNull(Order.decode(o.encode()));
        byte[] a = new ArmyStaffCodec.DutyRequest(7, 1, Duty.BOW, "rwpike:ice").encode(), b = o.encode(); Random n = new Random(3);
        for (int i = 0; i < 4000; i++) { byte[] c = a.clone(), d = b.clone(); c[n.nextInt(c.length)] = (byte) n.nextInt(); d[n.nextInt(d.length)] = (byte) n.nextInt(); ArmyStaffCodec.dutyRequest(c); Order.decode(d); ArmyStaffCodec.dutyRequest(java.util.Arrays.copyOf(a, n.nextInt(a.length))); }
    }
}
