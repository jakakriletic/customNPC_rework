package noppes.npcs.rework.entity;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.util.math.AxisAlignedBB;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.dragon.EntityIceDragon;
import noppes.npcs.rework.rig.EntityBehemoth;
import noppes.npcs.rework.smart.RoleSmart;

/** The physical hull is the existing body, never a weapon, wing, or render box. */
public final class SolidBodies {
    private SolidBodies() {}

    static boolean selected(String name, String rig, String soul) {
        return "gorgon".equalsIgnoreCase(soul) || "behemoth".equals(rig) || "teptac".equals(rig)
            || "ice_dragon".equals(rig) || "ice_wyvern".equals(rig)
            || "Gorgon".equalsIgnoreCase(name) || "Vitez Gorgon".equalsIgnoreCase(name)
            || "Teptač".equalsIgnoreCase(name) || "Teptači".equalsIgnoreCase(name)
            || "Teptac".equalsIgnoreCase(name) || "Teptaci".equalsIgnoreCase(name)
            || "Behemoth".equalsIgnoreCase(name) || "Zmaj".equalsIgnoreCase(name)
            || "Ice dragon".equalsIgnoreCase(name) || "Thunder dragon".equalsIgnoreCase(name)
            || "Relic dragon".equalsIgnoreCase(name) || "Dragon".equalsIgnoreCase(name)
            || "Jug legionar".equalsIgnoreCase(name) || "Jug legionar elite".equalsIgnoreCase(name);
    }

    public static boolean active(EntityNPCInterface n) {
        if (n.display == null || n.rwCorpseLook != null || n.isDead) { return false; }
        if (!(n instanceof EntityIceDragon || n instanceof EntityBehemoth ||
                selected(n.display.getName(), n.rwRig == null ? null : n.rwRig.model,
                         n.roleInterface instanceof RoleSmart ? ((RoleSmart)n.roleInterface).soul : null))) { return false; }
        return n.display.getHasHitbox() && !n.isRiding() && n.isEntityAlive()
            && (!n.noClip || n instanceof EntityIceDragon && ((EntityIceDragon)n).aloft());
    }

    static boolean sameSide(String army, String otherArmy, int faction, int otherFaction) {
        return (!army.isEmpty() && army.equalsIgnoreCase(otherArmy))
                || (faction >= 0 && faction == otherFaction);
    }

    private static boolean allies(EntityNPCInterface a, EntityNPCInterface b) {
        return sameSide(a.getRwArmy(), b.getRwArmy(),
                a.faction == null ? -1 : a.faction.id, b.faction == null ? -1 : b.faction.id);
    }

    // Mounted troops move the horse. Never grant passage to a player riding one.
    private static EntityNPCInterface soldier(Entity e) {
        if (e instanceof AbstractHorse) { e = e.getControllingPassenger(); }
        return e instanceof EntityNPCInterface ? (EntityNPCInterface)e : null;
    }

    static boolean passes(Entity mover, Entity hull) {
        if (!(hull instanceof EntityNPCInterface)) { return false; }
        EntityNPCInterface a = soldier(mover), b = (EntityNPCInterface)hull;
        return a != null && a != b && allies(a, b) && active(b);
    }

    /** Filter only the movement query. Keep targeting boxes and the world's source list intact. */
    public static List<Entity> obstacles(Entity mover, List<Entity> nearby) {
        if (nearby.isEmpty() || soldier(mover) == null) { return nearby; }
        List<Entity> kept = null;
        for (int i = 0; i < nearby.size(); i++) {
            Entity other = nearby.get(i);
            if (passes(mover, other)) {
                if (kept == null) {
                    kept = new ArrayList<Entity>(nearby.size() - 1);
                    for (int j = 0; j < i; j++) { kept.add(nearby.get(j)); }
                }
            } else if (kept != null) { kept.add(other); }
        }
        return kept == null ? nearby : kept;
    }

    /** Vanilla clips a move at a hull, but cannot resolve a pair that starts inside one another.
     * Move along the shallowest axis, with opposite deterministic directions even for coincident centres. */
    static double correction(double gap, double span, int id, int other, double share) {
        double depth = span - Math.abs(gap);
        if (depth <= 0) { return 0; }
        double sign = gap == 0 ? (id < other ? -1 : 1) : Math.signum(gap);
        return sign * Math.min(depth, Math.min(0.18, depth + 0.02) * share);
    }

    public static void separate(EntityNPCInterface n) {
        if (!active(n)) { return; }
        AxisAlignedBB box = n.getEntityBoundingBox();
        double x = 0, z = 0;
        for (EntityNPCInterface other : n.world.getEntitiesWithinAABB(EntityNPCInterface.class, box)) {
            if (n == other || n.isRidingSameEntity(other) || allies(n, other) || !active(other)) { continue; }
            AxisAlignedBB b = other.getEntityBoundingBox();
            double dx = n.posX - other.posX, dz = n.posZ - other.posZ;
            double sx = (box.maxX - box.minX + b.maxX - b.minX) * 0.5;
            double sz = (box.maxZ - box.minZ + b.maxZ - b.minZ) * 0.5;
            int a = n.getEntityId(), c = other.getEntityId();
            double m = HitboxWeights.mass(n.width, n.height, 1);
            double o = HitboxWeights.mass(other.width, other.height, 1);
            double share = o / (m + o);
            double diff = (sx - Math.abs(dx)) - (sz - Math.abs(dz));
            if (diff < 0 || diff == 0 && ((a ^ c) & 1) == 0) { x += correction(dx, sx, a, c, share); }
            else { z += correction(dz, sz, a, c, share); }
        }
        double length = Math.hypot(x, z);
        if (length < 1e-6) { return; }
        double scale = Math.min(1, 0.18 / length);
        // Keep terrain clipping and smart cliff avoidance. Do not accumulate velocity or lift a stack.
        boolean grounded = n.onGround;
        float step = n.stepHeight;
        try {
            n.stepHeight = 0;
            n.move(MoverType.SELF, x * scale, 0, z * scale);
        } finally {
            n.stepHeight = step;
            n.onGround = grounded;
        }
    }
}
