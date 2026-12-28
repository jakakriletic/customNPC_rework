package noppes.npcs.rework.staffs;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import io.netty.buffer.Unpooled;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import org.junit.Test;

/** M44: a heart that learns. */
public class WizardTest {
    private static Wizard wizard() { Wizard w = new Wizard(); w.heart = true; return w; }

    @Test public void spellsTeach() {
        Wizard w = wizard();
        assertEquals(0, w.learn(w.next() - 1)); assertEquals(1, w.level);
        assertEquals(1, w.learn(1)); assertEquals(2, w.level); assertEquals(0, w.xp); assertEquals(w.most(), w.mana, 0);
        int next = w.next();
        assertEquals(1, w.learn(next + 5)); assertEquals(3, w.level); assertEquals(5, w.xp);
        assertEquals(Wizard.TOP - 3, w.learn(1000000)); assertEquals(Wizard.TOP, w.level); assertEquals(0, w.xp); assertEquals(0, w.next());
        assertEquals(0, w.learn(1000)); assertEquals(0, w.xp);
    }

    @Test public void everyLevelIsBetterThanTheLast() {
        for (int l = 2; l <= Wizard.TOP; l++) { Wizard a = wizard(), b = wizard(); a.level = l - 1; b.level = l; assertTrue(b.most() > a.most() && b.flow() > a.flow()); if (l < Wizard.TOP) { assertTrue(b.next() > a.next()); } }
        Wizard top = wizard(); top.level = Wizard.TOP;
        assertTrue(top.power() > 1); assertEquals(1, wizard().power(), 0);
    }

    @Test public void manaComesBackUpToTheMost() {
        Wizard w = wizard();
        w.flows(20); assertEquals(w.flow(), w.mana, 1e-4);
        w.flows(100000); assertEquals(w.most(), w.mana, 0);
        Wizard none = new Wizard(); none.flows(200); assertEquals(0, none.mana, 0);
    }

    @Test public void whatIsKeptComesBack() {
        Wizard w = wizard();
        w.level = 4; w.xp = 777; w.mana = 55.5F; w.pick[3] = 2; w.pick[9] = 5;
        Wizard o = new Wizard(); o.read(w.write());
        assertTrue(o.heart); assertEquals(4, o.level); assertEquals(777, o.xp); assertEquals(55.5F, o.mana, 0); assertArrayEquals(w.pick, o.pick);
        Wizard empty = new Wizard(); empty.read(new NBTTagCompound());
        assertFalse(empty.heart); assertEquals(1, empty.level);
        NBTTagCompound bad = new NBTTagCompound(); bad.setBoolean("Heart", true); bad.setInteger("Level", 99); bad.setInteger("Xp", -5); bad.setFloat("Mana", 1e9F); bad.setByteArray("Pick", new byte[] {9, -3});
        Wizard b = new Wizard(); b.read(bad);
        assertEquals(Wizard.TOP, b.level); assertEquals(0, b.xp); assertEquals(b.most(), b.mana, 0); assertEquals(5, b.pick[0]); assertEquals(0, b.pick[1]);
    }

    @Test public void theClientHearsHowLongASpellRests() {
        PacketBuffer b = new PacketBuffer(Unpooled.buffer());
        b.writeBoolean(true); b.writeByte(3); b.writeVarInt(50); b.writeFloat(20); b.writeBytes(new byte[10]); b.writeByte(1); b.writeByte(7); b.writeVarInt(40); b.writeVarInt(10);
        Wizard w = new Wizard(); w.ready[2] = 5000;
        w.hear(b, 1000);
        assertEquals(3, w.level); assertEquals(1040, w.ready[7]); assertEquals(990, w.spent[7]); assertEquals(0, w.ready[2]); assertEquals(0, b.readableBytes());
    }
}
