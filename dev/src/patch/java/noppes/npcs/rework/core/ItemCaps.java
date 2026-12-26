package noppes.npcs.rework.core;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.INBTSerializable;
import noppes.npcs.api.wrapper.ItemArmorWrapper;
import noppes.npcs.api.wrapper.ItemBlockWrapper;
import noppes.npcs.api.wrapper.ItemBookWrapper;
import noppes.npcs.api.wrapper.ItemStackWrapper;

/**
 * M20: whether two stacks carry the same data of mods. Forge writes both into new NBT and compares that, and the game asks
 * for six slots of every creature in every tick (a tenth of the tick in a battle), although nearly always there is nothing
 * to write. The same answer without the NBT; anything unusual goes the original way. Part of {@link EntityTable}.
 */
public final class ItemCaps {
    /** Of the private field with the data of scripts; as a constant it costs no more than the field itself. */
    private static final MethodHandle STORED = stored();
    private static long compared, mismatches;

    private ItemCaps() { }

    private static MethodHandle stored() {
        try {
            Field f = ItemStackWrapper.class.getDeclaredField("storedData");
            f.setAccessible(true);
            return f.getType() != NBTTagCompound.class ? null
                    : MethodHandles.lookup().unreflectGetter(f).asType(MethodType.methodType(NBTTagCompound.class, Object.class));
        } catch (ReflectiveOperationException | RuntimeException e) { return null; }
    }

    public static long compared() { return compared; }
    public static long mismatches() { return mismatches; }
    static void reset() { compared = mismatches = 0; }

    /** From the start of {@code CapabilityDispatcher.areCompatible}: 1 the same, 0 not, -1 the original way. */
    public static int same(String[] names, INBTSerializable<?>[] a, String[] others, INBTSerializable<?>[] b) {
        if (EntityTable.mode() == EntityTable.ORIGINAL) { return -1; }
        int r = compare(names, a, others, b);
        if (EntityTable.verifying() && r >= 0) {
            compared++;
            if (written(names, a).equals(written(others, b)) != (r == 1)) { mismatches++; }
            return -1;
        }
        return r;
    }

    private static int compare(String[] names, INBTSerializable<?>[] a, String[] others, INBTSerializable<?>[] b) {
        int n = a.length;
        if (n == 0 || b.length != n || names.length != n || others.length != n) { return -1; }
        for (int i = 0; i < n; i++) { if (!names[i].equals(others[i])) { return -1; } }
        for (int i = 0; i < n; i++) {
            if (a[i] == b[i]) { continue; }
            NBTBase x, y;
            if (STORED != null && plain(a[i]) && plain(b[i])) {
                try { x = (NBTTagCompound) STORED.invokeExact((Object) a[i]); y = (NBTTagCompound) STORED.invokeExact((Object) b[i]); } catch (Throwable t) { return -1; }
            } else { x = a[i].serializeNBT(); y = b[i].serializeNBT(); }
            if (x == null || y == null) { return -1; }
            if (x != y && !(x.hasNoTags() && y.hasNoTags() && x.getId() == 10 && y.getId() == 10) && !x.equals(y)) { return 0; }
        }
        return 1;
    }

    /** Wrappers of armour, blocks and books write what every other one writes; only the scripted item adds its own. */
    private static boolean plain(Object o) {
        Class<?> c = o.getClass();
        return c == ItemStackWrapper.class || c == ItemArmorWrapper.class || c == ItemBlockWrapper.class || c == ItemBookWrapper.class;
    }

    private static NBTTagCompound written(String[] names, INBTSerializable<?>[] all) {
        NBTTagCompound c = new NBTTagCompound();
        for (int i = 0; i < all.length; i++) { c.setTag(names[i], all[i].serializeNBT()); }
        return c;
    }
}
