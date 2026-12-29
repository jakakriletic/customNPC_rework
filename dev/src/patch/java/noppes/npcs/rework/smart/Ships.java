package noppes.npcs.rework.smart;

import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Loader;

/**
 * M22: the ships of MovingWorld (Davinci's Vessels), if that mod is there. The blocks of a ship are real blocks in chunks of their own, far away;
 * a transform says where in the world they appear. Everything by name, so that nothing here needs the mod.
 */
public final class Ships {
    private Ships() { }

    private static final String P = "com.elytradev.movingworld.common.";
    private static Boolean there;
    private static Method under, spot, land, near, manager, transform, toWorld, toShip, of;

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
                    of = Class.forName(P + "ship.interaction.ShipInteractions").getMethod("shipForBlock", World.class, BlockPos.class);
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
    public static Vec3d world(Object ship, Vec3d local) { Object v = ask(toWorld, ask(transform, ship), local); return v == null ? local : (Vec3d) v; }
    public static Vec3d local(Object ship, Vec3d world) { Object v = ask(toShip, ask(transform, ship), world); return v == null ? world : (Vec3d) v; }

    /** The ship this block belongs to, or null: her blocks lie far out in the world. */
    public static Object of(World w, BlockPos p) { return available() ? ask(of, null, w, p) : null; }

    /** What a straight line meets on a ship: the block where it is stored, the point where it is seen; null = nothing. */
    public static net.minecraft.util.math.RayTraceResult trace(World w, Vec3d a, Vec3d b) {
        net.minecraft.util.math.RayTraceResult best = null;
        for (Object ship : around(w, a.add(b).scale(0.5), a.distanceTo(b) / 2 + 1)) {
            net.minecraft.util.math.RayTraceResult r = w.rayTraceBlocks(local(ship, a), local(ship, b), false, true, false);
            if (r == null || r.typeOfHit != net.minecraft.util.math.RayTraceResult.Type.BLOCK || of(w, r.getBlockPos()) != ship) { continue; }
            r.hitVec = world(ship, r.hitVec);
            if (best == null || r.hitVec.squareDistanceTo(a) < best.hitVec.squareDistanceTo(a)) { best = r; }
        }
        return best;
    }

    /** Whether no hull is at a place: the blocks of the world do not show one. */
    public static boolean clear(World w, BlockPos p, double r) { return around(w, new Vec3d(p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5), r).isEmpty(); }

    /** Ships whose hull comes within r of a place. */
    static List<?> around(World w, Vec3d p, double r) {
        Object all = available() ? ask(manager, null, w) : null, l = all == null ? null : ask(near, all, new AxisAlignedBB(p.x - r, p.y - r, p.z - r, p.x + r, p.y + r, p.z + r));
        return l == null ? java.util.Collections.emptyList() : (List<?>) l;
    }

    // ---- M22.3: a ship under orders

    private static final String D = "com.elytradev.davincisvessels.common.ship.ai.PirateFleet";
    private static Boolean helms;
    private static Method byId, all, id, bounds, local, control, blocks, debris, pilot, speed, turn, most, bowOf, take, seatShip, faction, captain;
    private static Class<?> autopilot;
    private static java.lang.reflect.Constructor<?> input;

    /** Whether ships can be steered and people can stand at a post on them. */
    static boolean steers() {
        if (helms == null) {
            boolean yes = false;
            if (available()) {
                try {
                    Class<?> ship = Class.forName(P + "ship.ShipObject"), w = Class.forName(P + "ship.ShipWorldManager"), st = Class.forName(P + "ship.ShipSteering"), in = Class.forName(P + "ship.physics.PilotInput");
                    autopilot = Class.forName(P + "ship.IShipAutopilot");
                    byId = w.getMethod("getShip", UUID.class); all = w.getMethod("getShips");
                    id = ship.getMethod("getShipId"); bounds = ship.getMethod("getWorldBounds"); local = ship.getMethod("getLocalBounds"); control = ship.getMethod("getPrimaryControlLocal");
                    blocks = ship.getMethod("hasBlocks"); debris = ship.getMethod("isDebris");
                    pilot = st.getMethod("setAutopilot", UUID.class, autopilot); speed = st.getMethod("speedOf", UUID.class); turn = st.getMethod("turnRateOf", UUID.class); most = st.getMethod("maxTurnRateOf", UUID.class); bowOf = st.getMethod("bowOf", UUID.class);
                    input = in.getConstructor(double.class, double.class, double.class, boolean.class, EnumFacing.class);
                    take = Class.forName(P + "ship.entity.ShipStation").getMethod("take", EntityLivingBase.class, ship, BlockPos.class, EnumFacing.class, boolean.class);
                    seatShip = Class.forName(P + "entity.EntityShipSeat").getMethod("getShipId");
                    yes = true;
                } catch (ReflectiveOperationException | LinkageError other) { noppes.npcs.LogWriter.info("RWSMART ships cannot be steered: " + other); }
                try { Class<?> c = Class.forName(D); faction = c.getMethod("factionOf", UUID.class); captain = c.getMethod("controllerFor", UUID.class); } catch (ReflectiveOperationException | LinkageError none) { faction = captain = null; }
            }
            helms = yes;
        }
        return helms && there;
    }

    static Object ship(World w, UUID k) { Object m = steers() ? ask(manager, null, w) : null; return m == null ? null : ask(byId, m, k); }
    static java.util.Collection<?> all(World w) { Object m = steers() ? ask(manager, null, w) : null, l = m == null ? null : ask(all, m); return l == null ? java.util.Collections.emptyList() : (java.util.Collection<?>) l; }
    static UUID id(Object ship) { return (UUID) ask(id, ship); }
    static AxisAlignedBB bounds(Object ship) { return (AxisAlignedBB) ask(bounds, ship); }
    static AxisAlignedBB local(Object ship) { return (AxisAlignedBB) ask(local, ship); }
    static BlockPos helm(Object ship) { return (BlockPos) ask(control, ship); }
    static boolean sound(Object ship) { return Boolean.TRUE.equals(ask(blocks, ship)) && !Boolean.TRUE.equals(ask(debris, ship)); }
    private static double number(Method m, UUID k) { Object v = ask(m, null, k); return v == null ? 0 : (Double) v; }
    static double speed(UUID k) { return number(speed, k); }
    static double turning(UUID k) { return number(turn, k); }
    static double turns(UUID k) { return number(most, k); }

    /**
     * Where her bow is: opposite to the face of the helm, as for a player at the wheel. A long hull whose helm looks across her, or which has none, goes along the
     * longer side, away from the helm, which stands at the stern.
     */
    static EnumFacing bow(World w, Object ship) {
        BlockPos h = helm(ship);
        AxisAlignedBB b = local(ship);
        double lx = b.maxX - b.minX, lz = b.maxZ - b.minZ;
        net.minecraft.block.state.IBlockState s = h == null ? null : w.getBlockState(h);
        EnumFacing f = null;
        if (s != null && s.getPropertyKeys().contains(net.minecraft.block.BlockDirectional.FACING) && s.getBlock().getClass().getName().startsWith("com.elytradev.")) { f = s.getValue(net.minecraft.block.BlockDirectional.FACING).getOpposite(); }
        if (f == null || !f.getAxis().isHorizontal()) { Object o = ask(bowOf, null, id(ship)); f = o == null ? EnumFacing.EAST : (EnumFacing) o; }
        boolean x = f.getAxis() == EnumFacing.Axis.X;
        if ((x ? lx : lz) * 1.5 >= (x ? lz : lx)) { return f; }
        double off = h == null ? -1 : x ? h.getZ() + 0.5 - (b.minZ + b.maxZ) / 2 : h.getX() + 0.5 - (b.minX + b.maxX) / 2;
        return x ? off > 0 ? EnumFacing.NORTH : EnumFacing.SOUTH : off > 0 ? EnumFacing.WEST : EnumFacing.EAST;
    }

    /** "" nobody's, "ALLY", "ENEMY", "PIRATE": whose captain stands at her wheel. */
    static String captain(UUID k) { Object v = faction == null ? null : ask(faction, null, k); return v == null ? "" : ((Enum<?>) v).name(); }

    /** What a helmsman of ours wants of the ship: throttle, wheel, lift, brake above 0; null = nothing. */
    interface Helm { double[] ask(); }

    /** Puts our man at the wheel; null gives it back to her captain, if she has one. */
    static void steer(final World w, UUID k, final EnumFacing bow, final Helm who) {
        Object a = null;
        if (who != null) {
            a = java.lang.reflect.Proxy.newProxyInstance(autopilot.getClassLoader(), new Class<?>[] {autopilot}, (self, m, args) -> {
                if (m.getName().equals("inputFor")) { double[] v = who.ask(); return v == null ? null : input.newInstance(v[0], v[1], 0.0, v[2] > 0, bow); }
                if (m.getName().equals("equals")) { return self == args[0]; }
                return m.getName().equals("hashCode") ? (Object) System.identityHashCode(self) : "smart NPC at the wheel";
            });
        } else if (captain != null) { a = ask(captain, null, k); }
        ask(pilot, null, k, a);
    }

    /** A post on the deck, where nobody slides or is pushed off. */
    static boolean station(EntityLivingBase e, Object ship, BlockPos place, EnumFacing look) { return Boolean.TRUE.equals(ask(take, null, e, ship, place, look, true)); }
    /** The ship at whose post he stands, or null. */
    static UUID stationed(Entity e) { Entity s = e.getRidingEntity(); return s != null && steers() && seatShip.getDeclaringClass().isInstance(s) ? (UUID) ask(seatShip, s) : null; }

    public static Vec3d deck(World w, Object ship, Vec3d p, int r) { return (Vec3d) ask(spot, null, w, ship, p, r); }

    /** A free place on the deck of whichever ship is there, or null. */
    static Vec3d deck(World w, Vec3d p, int r) {
        for (Object s : around(w, p, 1)) { Object v = ask(spot, null, w, s, p, r); if (v != null) { return (Vec3d) v; } }
        return null;
    }
}
