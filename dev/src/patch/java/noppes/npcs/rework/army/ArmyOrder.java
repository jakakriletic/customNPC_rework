package noppes.npcs.rework.army;

import net.minecraft.nbt.NBTTagCompound;
import noppes.npcs.rework.formation.SquadOrder;

/** M11.3/Q300: durable intent, never entity references or transient Squad ids. */
public final class ArmyOrder {
    public enum Mode { FORMATION, SWARM, FREEFORALL }
    public enum Stance { PASSIVE, ENGAGE }
    public enum State { WAITING, JOINING, MOVING, ARRIVED, BLOCKED, CANCELLED }
    public final int dimension, companySize;
    public final double x, y, z, speed;
    public final SquadOrder.Shape shape;
    public final State state;
    public final Mode mode;
    public final Stance stance;
    /** Direction the formation faces at the goal (Minecraft yaw), NaN = the direction of the march. */
    public final double yaw;
    /** Files of the formation at the goal, 0 = automatic. */
    public final int files;
    /** Translate the existing ranks instead of assigning formation slots. */
    public final boolean translate;
    /** Further destinations (x, y, z) after this one, walked through without stopping. Never modified. */
    public final java.util.List<double[]> via;
    public static final int MAX_VIA = 16, MAX_FILES = 100;
    private static final java.util.List<double[]> NONE = java.util.Collections.emptyList();

    public ArmyOrder(int dimension, double x, double y, double z, SquadOrder.Shape shape,
            double speed, int companySize, State state) {
        this(dimension, x, y, z, shape, speed, companySize, state, Mode.FORMATION, Stance.ENGAGE);
    }

    public ArmyOrder(int dimension, double x, double y, double z, SquadOrder.Shape shape,
            double speed, int companySize, State state, Mode mode, Stance stance) {
        this(dimension, x, y, z, shape, speed, companySize, state, mode, stance, Double.NaN, 0, NONE);
    }

    public ArmyOrder(int dimension, double x, double y, double z, SquadOrder.Shape shape,
            double speed, int companySize, State state, Mode mode, Stance stance, double yaw, int files,
            java.util.List<double[]> via) {
        this(dimension, x, y, z, shape, speed, companySize, state, mode, stance, yaw, files, via, false);
    }

    private ArmyOrder(int dimension, double x, double y, double z, SquadOrder.Shape shape,
            double speed, int companySize, State state, Mode mode, Stance stance, double yaw, int files,
            java.util.List<double[]> via, boolean translate) {
        this.translate = translate;
        if (!valid(x, y, z, shape, speed) || companySize < 1 || companySize > 24 || state == null
                || mode == null || stance == null) {
            throw new IllegalArgumentException("invalid army order");
        }
        this.dimension = dimension;
        this.x = x; this.y = y; this.z = z;
        this.shape = shape; this.speed = speed; this.companySize = companySize; this.state = state;
        this.mode = mode; this.stance = stance;
        this.yaw = Double.isInfinite(yaw) ? Double.NaN : yaw;
        this.files = Math.max(0, Math.min(MAX_FILES, files));
        java.util.List<double[]> route = new java.util.ArrayList<double[]>();
        for (double[] p : via) {
            if (route.size() < MAX_VIA && p.length == 3 && valid(p[0], p[1], p[2], shape, speed)) { route.add(p.clone()); }
        }
        this.via = route.isEmpty() ? NONE : java.util.Collections.unmodifiableList(route);
    }

    public static boolean valid(double x, double y, double z, SquadOrder.Shape shape, double speed) {
        return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z) && Double.isFinite(speed)
                && Math.abs(x) <= 29999984 && Math.abs(z) <= 29999984 && y >= 0 && y < 256
                && shape != null && shape != SquadOrder.Shape.MARCH
                && speed >= SquadOrder.MIN_SPEED && speed <= SquadOrder.MAX_SPEED;
    }

    public boolean active() {
        return state == State.WAITING || state == State.JOINING || state == State.MOVING;
    }

    ArmyOrder translating(boolean value) {
        return new ArmyOrder(dimension, x, y, z, shape, speed, companySize, state, mode, stance, yaw, files, via, value);
    }

    public ArmyOrder withState(State next) {
        return new ArmyOrder(dimension, x, y, z, shape, speed, companySize, next, mode, stance, yaw, files, via, translate);
    }

    public ArmyOrder withMode(Mode next) {
        return new ArmyOrder(dimension, x, y, z, shape, speed, companySize, state, next, stance, yaw, files, via, translate);
    }

    public ArmyOrder withStance(Stance next) {
        return new ArmyOrder(dimension, x, y, z, shape, speed, companySize, state, mode, next, yaw, files, via, translate);
    }

    /** The order for the next waypoint; this one when there is none. */
    public ArmyOrder advance() {
        if (via.isEmpty()) { return this; }
        double[] p = via.get(0);
        return new ArmyOrder(dimension, p[0], p[1], p[2], shape, speed, companySize, state, mode, stance, yaw, files,
                via.subList(1, via.size()), translate);
    }

    /** The same march with one more destination at its end, where the army takes this shape. */
    public ArmyOrder then(double nx, double ny, double nz, SquadOrder.Shape nextShape, double nextYaw, int nextFiles) {
        java.util.List<double[]> route = new java.util.ArrayList<double[]>(via);
        route.add(new double[] {nx, ny, nz});
        return new ArmyOrder(dimension, x, y, z, nextShape, speed, companySize, state, mode, stance, nextYaw, nextFiles, route);
    }

    /** Where the march finally ends. */
    public double[] end() { return via.isEmpty() ? new double[] {x, y, z} : via.get(via.size() - 1).clone(); }

    NBTTagCompound write() {
        NBTTagCompound c = new NBTTagCompound();
        c.setInteger("Dimension", dimension);
        c.setDouble("X", x); c.setDouble("Y", y); c.setDouble("Z", z);
        c.setString("Shape", shape.name()); c.setDouble("Speed", speed);
        c.setInteger("Company", companySize); c.setString("State", state.name());
        c.setString("Mode", mode.name()); c.setString("Stance", stance.name());
        if (!Double.isNaN(yaw)) { c.setDouble("Yaw", yaw); }
        if (translate) { c.setBoolean("Translate", true); }
        if (files > 0) { c.setInteger("Files", files); }
        if (!via.isEmpty()) {
            net.minecraft.nbt.NBTTagList route = new net.minecraft.nbt.NBTTagList();
            for (double[] p : via) { for (double v : p) { route.appendTag(new net.minecraft.nbt.NBTTagDouble(v)); } }
            c.setTag("Via", route);
        }
        return c;
    }

    static ArmyOrder read(NBTTagCompound c) {
        if (!c.hasKey("Dimension", 3) || !c.hasKey("X", 6) || !c.hasKey("Y", 6) || !c.hasKey("Z", 6)
                || !c.hasKey("Speed", 6) || !c.hasKey("Company", 3)) {
            return null;
        }
        try {
            java.util.List<double[]> via = new java.util.ArrayList<double[]>();
            net.minecraft.nbt.NBTTagList route = c.getTagList("Via", 6);
            for (int i = 0; i + 2 < route.tagCount(); i += 3) {
                via.add(new double[] {route.getDoubleAt(i), route.getDoubleAt(i + 1), route.getDoubleAt(i + 2)});
            }
            return new ArmyOrder(c.getInteger("Dimension"), c.getDouble("X"), c.getDouble("Y"), c.getDouble("Z"),
                    SquadOrder.Shape.valueOf(c.getString("Shape")), c.getDouble("Speed"), c.getInteger("Company"),
                    State.valueOf(c.getString("State")),
                    c.hasKey("Mode") ? Mode.valueOf(c.getString("Mode")) : Mode.FORMATION,
                    c.hasKey("Stance") ? Stance.valueOf(c.getString("Stance")) : Stance.ENGAGE,
                    c.hasKey("Yaw", 6) ? c.getDouble("Yaw") : Double.NaN, c.getInteger("Files"), via, c.getBoolean("Translate"));
        } catch (IllegalArgumentException e) {
            return null; // corrupt intent never becomes a move to the origin
        }
    }
}
