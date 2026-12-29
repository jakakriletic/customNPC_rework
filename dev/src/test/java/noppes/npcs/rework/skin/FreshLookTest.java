package noppes.npcs.rework.skin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;

public class FreshLookTest {
    @Test
    public void onlyTheNoteOfTheLookIsForgotten() {
        for (String note : FreshLook.NOTES) {
            NBTTagCompound stored = new NBTTagCompound(), forge = new NBTTagCompound(), entity = new NBTTagCompound();
            stored.setInteger(note, 1);
            stored.setInteger("bes", 1);
            forge.setTag("CNPCStoredData", stored);
            entity.setTag("ForgeData", forge);
            assertTrue(FreshLook.forget(entity));
            assertEquals(1, stored.getKeySet().size());
            assertTrue(stored.hasKey("bes"));
            assertFalse(FreshLook.forget(entity));
        }
    }

    @Test
    public void anNpcWithoutStoredDataStaysAsItIs() {
        NBTTagCompound entity = new NBTTagCompound();
        assertFalse(FreshLook.forget(entity));
        assertTrue(entity.getKeySet().isEmpty());
    }
}
