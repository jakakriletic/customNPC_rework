package noppes.npcs.rework.smart;

import java.lang.reflect.Method;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Loader;

/**
 * M22: the ships of MovingWorld (Davinci's Vessels), if that mod is there. The blocks of a ship are real blocks in chunks of their own, far away;
 * a transform says where in the world they appear. Everything by name, so that nothing here needs the mod.
 */
final class Ships {
    private Ships() { }

    private static final String P = "com.elytradev.movingworld.common.";
    private static Boolean there;
    private static Method under, spot, land, near, manager, transform, toWorld, toShip;

    static boolean available() {
        if (there == null) {
            boolean yes = false;
            if (Loader.isModLoaded("movingworld")) {
                try {
                    Class<?> ship = Class.forName(P + "ship.ShipObject"), boarding = Class.forName(P + "ship.entity.ShipBoarding"), all = Class.forName(P + "ship.ShipWorldManager"), t = Class.forName(P + "transform.ShipTransform");
                    under = boarding.getMethod("shipUnder", Entity.class);
                    spot = boarding.getMethod("deckSpotNear", World.class, ship, Vec3d.class, int.class);
                    land = boarding.getMethod("landSpotNear", World.class, Vec3d.class, int.class);
                    manager = all.getMethod("getIfPresent", World.class);
                    near = all.getMethod("getShipsNear", AxisAlignedBB.class);
                    transform = ship.getMethod("getTransform");
                    toWorld = t.getMethod("shipToWorld", Vec3d.class);
                    toShip = t.getMethod("worldToShip", Vec3d.class);
                    yes = true;
                } catch (ReflectiveOperationException | LinkageError other) { noppes.npcs.LogWriter.info("RWSMART this MovingWorld has other ships: " + other); }
            }
            there = yes;
        }
        return there;
    }

    private static Object ask(Method m, Object on, Object... with) {
        try { return m.invoke(on, with); }
        catch (ReflectiveOperationException | RuntimeException e) { there = false; noppes.npcs.LogWriter.error("RWSMART ships", e); return null; }
    }

    /** The ship he stands on, or stood on a moment ago. */
    static Object under(Entity e) { return available() ? ask(under, null, e) : null; }
    static Vec3d world(Object ship, Vec3d local) { Object v = ask(toWorld, ask(transform, ship), local); return v == null ? local : (Vec3d) v; }
    static Vec3d local(Object ship, Vec3d world) { Object v = ask(toShip, ask(transform, ship), world); return v == null ? world : (Vec3d) v; }

    /** Ships whose hull comes within r of a place. */
    static List<?> around(World w, Vec3d p, double r) {
        Object all = available() ? ask(manager, null, w) : null, l = all == null ? null : ask(near, all, new AxisAlignedBB(p.x - r, p.y - r, p.z - r, p.x + r, p.y + r, p.z + r));
        return l == null ? java.util.Collections.emptyList() : (List<?>) l;
    }

    /** A free place on the deck of whichever ship is there, or null. */
    static Vec3d deck(World w, Vec3d p, int r) {
        for (Object s : around(w, p, 1)) { Object v = ask(spot, null, w, s, p, r); if (v != null) { return (Vec3d) v; } }
        return null;
    }
}
