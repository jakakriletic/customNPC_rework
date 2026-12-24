package noppes.npcs.rework.core;

import java.util.Arrays;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.EntityDataManager;
import noppes.npcs.LogWriter;

/**
 * M18: the synched values of an entity (health, flags, air, ...) by index instead of through a read lock and a
 * {@code HashMap}. {@link EntityTablePatch} adds an array to {@code EntityDataManager}, written next to the original
 * map in {@code setEntry} and read at the start of {@code getEntry}. The entries are the same objects, so a value
 * can never differ; a key that is not in the array goes the original way.
 *
 * <p>The array is replaced, never changed, when an entry is added (only while an entity is being built), and the
 * field is volatile: a reader on another thread sees a complete array without the lock.
 */
public final class EntityTable {
    public static final int ORIGINAL = 0;
    public static final int ON = 1;
    public static final int VERIFY = 2;

    private static int mode = ORIGINAL;
    static long compared;
    static long mismatches;

    private EntityTable() {
    }

    public static void setMode(int m) {
        mode = m >= ORIGINAL && m <= VERIFY ? m : ORIGINAL;
    }

    public static int mode() {
        return mode;
    }

    public static boolean on() {
        return mode == ON;
    }

    public static boolean verifying() {
        return mode == VERIFY;
    }

    public static void reset() {
        compared = 0;
        mismatches = 0;
    }

    public static long compared() {
        return compared;
    }

    public static long mismatches() {
        return mismatches;
    }

    /** From {@code setEntry}: the array with the new entry. */
    public static EntityDataManager.DataEntry<?>[] put(EntityDataManager.DataEntry<?>[] table, DataParameter<?> key,
            EntityDataManager.DataEntry<?> entry) {
        int id = key.getId();
        if (id < 0) {
            return table;
        }
        int length = table == null ? 0 : table.length;
        EntityDataManager.DataEntry<?>[] next = table == null ? new EntityDataManager.DataEntry<?>[Math.max(id + 1, 24)]
                : Arrays.copyOf(table, Math.max(id + 1, length));
        next[id] = entry;
        return next;
    }

    /** From the start of {@code getEntry}: the entry, or null for the original way. */
    public static EntityDataManager.DataEntry<?> find(EntityDataManager.DataEntry<?>[] table, DataParameter<?> key) {
        if (mode != ON || table == null) {
            return null;
        }
        int id = key.getId();
        return id >= 0 && id < table.length ? table[id] : null;
    }

    /** From the end of the original {@code getEntry}: compares in {@link #VERIFY}. */
    public static EntityDataManager.DataEntry<?> check(EntityDataManager.DataEntry<?> original,
            EntityDataManager.DataEntry<?>[] table, DataParameter<?> key) {
        if (mode == VERIFY) {
            int id = key.getId();
            differs("entry " + id, original != (table != null && id >= 0 && id < table.length ? table[id] : null));
        }
        return original;
    }

    /** One comparison of any part of the package. */
    public static void differs(String what, boolean different) {
        ++compared;
        if (different && ++mismatches <= 5) {
            LogWriter.info("RWFAST table mismatch: " + what);
        }
    }
}
