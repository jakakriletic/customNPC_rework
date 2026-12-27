package noppes.npcs.rework.core;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.util.math.MathHelper;

/**
 * M30: the lowest section of the world. Vanilla starts at 0; with Cave Biomes API (a world down to -256) the lists of
 * a chunk start lower, so a list's place is its section minus this. Without that mod it is always 0.
 */
public final class Floor {
    private static final MethodHandle MIN = find();

    private Floor() {
    }

    private static MethodHandle find() {
        try {
            return MethodHandles.publicLookup().findStatic(Class.forName("net.celestiald.cavebiomes.api.WorldHeightAPI"), "getMinSection",
                    MethodType.methodType(int.class));
        } catch (ReflectiveOperationException absent) {
            return MethodHandles.constant(int.class, 0);
        } catch (LinkageError absent) {
            return MethodHandles.constant(int.class, 0);
        }
    }

    public static int section() {
        try {
            return (int) MIN.invokeExact();
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    /** The place of a height in a chunk's lists, kept inside them. */
    static int place(double y, int floor, int lists) {
        return MathHelper.clamp(MathHelper.floor(y / 16.0D) - floor, 0, lists - 1);
    }
}
