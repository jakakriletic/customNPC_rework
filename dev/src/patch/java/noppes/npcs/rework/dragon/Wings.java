package noppes.npcs.rework.dragon;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * How a big flyer moves: always along its nose, in bows, never through a hill. What he wants is set anew every tick by {@link DragonMind};
 * without a wish he glides on, stands in the air or stands on his feet.
 */
final class Wings {
    static final double CRUISE = .72, FAST = 1.05, DIVE = 1.45;
    private final EntityIceDragon me;
    /** Degrees; nose up is positive. */
    float yaw, pitch;
    double speed;
    /** Blocks he is moved in this tick (standing in the air). */
    double vx, vy, vz;
    private Vec3d to, face;
    private double want, over;
    private boolean low, landing, drops;
    int stuck;

    Wings(EntityIceDragon me) { this.me = me; }

    /** Fly to there; over: how high above the ground at least on the way. */
    void fly(Vec3d p, double v, double clear) { to = p; want = v; over = clear; low = drops = false; if (me.mode() != EntityIceDragon.FLIES) { me.mode(EntityIceDragon.FLIES); } }
    /** With the wings laid back, as low as he dares. */
    void dive(Vec3d p, double v) { to = p; want = v; over = 3.2; low = true; drops = false; if (me.mode() != EntityIceDragon.DIVES) { me.mode(EntityIceDragon.DIVES); } }
    /** Straight down on that place, claws first; {@link DragonMind#landed} when he is there. */
    void drop(Vec3d p) { to = p; want = 1.7; over = 0; drops = true; if (me.mode() != EntityIceDragon.DIVES) { me.mode(EntityIceDragon.DIVES); } }
    /** Stand in the air there and look at something. */
    void hover(Vec3d p, Vec3d look) { to = p; face = look; if (me.mode() != EntityIceDragon.HOVERS) { me.mode(EntityIceDragon.HOVERS); landing = false; } }
    void land(Vec3d p) { hover(p, null); landing = true; }
    /** On foot, as fast as this (blocks a tick); 0 only turns. */
    void walk(Vec3d p, double v) { to = p; want = v; }
    void stand(Vec3d look) { to = look; want = 0; }
    void takeOff() {
        if (me.aloft()) { return; }
        me.mode(EntityIceDragon.HOVERS); landing = false;
        vx = vz = 0; vy = .5; speed = .2;
        to = new Vec3d(me.posX, me.posY + 11, me.posZ); face = null;
    }

    static double ground(World w, double x, double z) {
        BlockPos p = new BlockPos(x, 64, z);
        return w.isBlockLoaded(p) ? w.getHeight(p.getX(), p.getZ()) : Double.NaN;
    }
    /** The highest ground before his nose, as far as he needs to rise in time. NaN where the world ends. */
    private double ahead() {
        double r = Math.toRadians(yaw), sx = -Math.sin(r), sz = Math.cos(r), top = ground(me.world, me.posX, me.posZ);
        for (int d = 5; d <= 40; d += d < 20 ? 5 : 10) {
            double g = ground(me.world, me.posX + sx * d, me.posZ + sz * d);
            if (Double.isNaN(g)) { return d < 22 ? Double.NaN : top; }
            // Far hills only count for what is left to climb until there.
            top = Math.max(top, g - Math.max(0, d - 8) * .55);
        }
        return top;
    }

    private static float near(float a, float b, float most) { return a + MathHelper.clamp(MathHelper.wrapDegrees(b - a), -most, most); }

    void tick() {
        int m = me.mode();
        if (m == EntityIceDragon.FLIES || m == EntityIceDragon.DIVES) { along(); }
        else if (m == EntityIceDragon.HOVERS) { stands(); }
        else if (m == EntityIceDragon.FALLS) { falls(); }
        else { feet(); }
        me.motionX = me.motionY = me.motionZ = 0;
    }

    private void along() {
        me.noClip = true; me.onGround = false; stuck = 0;
        if (drops) {
            double dx = to.x - me.posX, dy = to.y - me.posY, dz = to.z - me.posZ, d = Math.sqrt(dx * dx + dy * dy + dz * dz);
            speed = Math.min(want, speed + .07);
            if (d > 6) { yaw = near(yaw, (float) (MathHelper.atan2(dz, dx) * 180 / Math.PI) - 90, 7); }
            pitch += MathHelper.clamp((float) Math.toDegrees(Math.atan2(dy, Math.max(.5, Math.hypot(dx, dz)))) - pitch, -7, 7);
            if (d <= speed + .3) { drops = false; me.setPosition(to.x, to.y, to.z); touch(); return; }
            // Out of his way into the new one, not at once.
            double k = speed / d, s = .2;
            vx += (dx * k - vx) * s; vy += (dy * k - vy) * s; vz += (dz * k - vz) * s;
            if (d < 14) { vx = dx * k; vy = dy * k; vz = dz * k; }
            me.setPosition(me.posX + vx, me.posY + vy, me.posZ + vz);
            return;
        }
        double top = ahead();
        if (Double.isNaN(top)) { // the end of the loaded world: home
            to = new Vec3d(me.getStartXPos(), me.posY, me.getStartZPos()); top = ground(me.world, me.posX, me.posZ); if (Double.isNaN(top)) { top = me.posY - 20; }
        }
        Vec3d t = to == null ? new Vec3d(me.posX - Math.sin(Math.toRadians(yaw)) * 20, me.posY, me.posZ + Math.cos(Math.toRadians(yaw)) * 20) : to;
        double dx = t.x - me.posX, dy = t.y - me.posY, dz = t.z - me.posZ, flat = Math.sqrt(dx * dx + dz * dz);
        float turn = (float) (low ? 4.2 : 3.4 - speed * .7);
        if (flat > 1.5) { yaw = near(yaw, (float) (MathHelper.atan2(dz, dx) * 180 / Math.PI) - 90, turn); }
        float nose = (float) MathHelper.clamp(Math.toDegrees(Math.atan2(dy, Math.max(4, flat))), low ? -58 : -32, 34);
        double room = me.posY - top - over;
        if (room < 0) { nose = Math.max(nose, (float) Math.min(48, 14 - room * 7)); }
        else if (room < 9 && nose < 0) { nose = (float) Math.max(nose, -room * (low ? 5.5 : 3.2)); }
        pitch += MathHelper.clamp(nose - pitch, low ? -4.5F : -2.2F, low || room < 0 ? 4.8F : 2.2F);
        // Down he gathers speed, up it costs him.
        double v = want - Math.sin(Math.toRadians(pitch)) * (pitch < 0 ? .5 : .28);
        speed += MathHelper.clamp(v - speed, -.035, .045);
        speed = MathHelper.clamp(speed, .25, 1.7);
        double r = Math.toRadians(yaw), q = Math.toRadians(pitch), f = Math.cos(q) * speed;
        go(-Math.sin(r) * f, Math.sin(q) * speed, Math.cos(r) * f);
        if (me.posY > 250) { pitch = Math.min(pitch, -5); }
    }

    private void go(double x, double y, double z) {
        double ny = me.posY + y, g = ground(me.world, me.posX + x, me.posZ + z);
        double least = landing && me.mode() == EntityIceDragon.HOVERS ? 0 : .8; // only who lands comes down to the ground itself
        if (!Double.isNaN(g) && ny < g + least && me.mode() != EntityIceDragon.FALLS) { ny = Math.min(me.posY + .9, g + least); }
        me.setPosition(me.posX + x, ny, me.posZ + z);
        vx = x; vy = y; vz = z;
    }

    private void stands() {
        me.noClip = true; me.onGround = false;
        Vec3d t = to == null ? me.getPositionVector() : to;
        double dx = t.x - me.posX, dy = t.y - me.posY, dz = t.z - me.posZ, flat = Math.sqrt(dx * dx + dz * dz), k = Math.min(.42, flat * .06) / Math.max(.01, flat);
        speed = Math.max(0, speed - .05);
        if (face != null || flat > 6) {
            double fx = face != null ? face.x - me.posX : dx, fz = face != null ? face.z - me.posZ : dz;
            yaw = near(yaw, (float) (MathHelper.atan2(fz, fx) * 180 / Math.PI) - 90, 4.5F);
        }
        pitch *= .85F;
        double g = ground(me.world, me.posX, me.posZ);
        if (landing) {
            double left = me.posY - (Double.isNaN(g) ? t.y : g);
            if (flat < 2.5 && left < .4) { me.setPosition(me.posX, me.posY, me.posZ); touch(); return; }
            double down = flat > 5 && left < 9 ? 0 : -Math.min(.62, .12 + left * .05);
            glide(dx * k, down, dz * k, .07);
            return;
        }
        double y = MathHelper.clamp(dy * .07, -.4, .45);
        if (!Double.isNaN(g) && me.posY + y < g + 4) { y = Math.max(y, .2); }
        glide(dx * k, y, dz * k, .035);
    }
    private void glide(double x, double y, double z, double most) {
        go(vx + MathHelper.clamp(x - vx, -most, most), vy + MathHelper.clamp(y - vy, -most, most), vz + MathHelper.clamp(z - vz, -most, most));
    }

    private void touch() {
        landing = false; vx = vy = vz = speed = 0; pitch = 0; to = null;
        // Not into the ground: up until nothing is in the way.
        for (int i = 0; i < 6 && !me.world.getCollisionBoxes(null, me.getEntityBoundingBox()).isEmpty(); i++) { me.setPosition(me.posX, Math.floor(me.posY) + 1, me.posZ); }
        me.noClip = false;
        me.mode(EntityIceDragon.STANDS);
        me.mind.landed();
    }

    private void feet() {
        me.noClip = false;
        pitch = 0;
        boolean awake = me.mode() == EntityIceDragon.STANDS;
        double v = 0;
        if (awake && to != null) {
            double dx = to.x - me.posX, dz = to.z - me.posZ;
            if (dx * dx + dz * dz > 1) {
                float a = (float) (MathHelper.atan2(dz, dx) * 180 / Math.PI) - 90, off = Math.abs(MathHelper.wrapDegrees(a - yaw));
                yaw = near(yaw, a, me.act == DragonPose.NONE ? 5 : 2);
                v = want * Math.max(0, 1 - off / 70);
            }
        }
        speed += MathHelper.clamp(v - speed, -.03, .02);
        double r = Math.toRadians(yaw), x = me.posX, z = me.posZ;
        vy = me.onGround ? -.08 : Math.max(-1.4, vy - .08);
        me.push(-Math.sin(r) * speed, vy, Math.cos(r) * speed);
        if (me.isInWater() && me.world.getBlockState(new BlockPos(me.posX, me.posY + 2, me.posZ)).getMaterial() == Material.WATER) { me.setPosition(me.posX, me.posY + .12, me.posZ); }
        double went = Math.hypot(me.posX - x, me.posZ - z);
        stuck = v > .08 && went < v * .25 ? stuck + 1 : Math.max(0, stuck - 1);
    }

    /** Dead or as good as: down, turning, faster and faster. */
    private void falls() {
        yaw += 6; pitch = Math.max(-50, pitch - 2);
        vy = Math.max(-1.5, vy - .045); vx *= .985; vz *= .985;
        double g = ground(me.world, me.posX, me.posZ);
        me.noClip = true;
        me.setPosition(me.posX + vx, me.posY + vy, me.posZ + vz);
        if (Double.isNaN(g) || me.posY <= g) {
            if (!Double.isNaN(g)) { me.setPosition(me.posX, g, me.posZ); }
            me.noClip = false; vx = vy = vz = speed = 0; pitch = 0;
            me.mode(EntityIceDragon.LIES);
            me.mind.crashed();
        }
    }

    // ---- where he can stand

    /** Room for his feet near there: even, dry, no tree tops. Null when there is none. */
    static Vec3d room(World w, double x, double z, int reach) {
        Vec3d best = null; double least = 1e9;
        for (int i = 0; i < 26; i++) {
            double a = i * 2.4, r = reach * Math.sqrt(i / 26.0), px = Math.floor(x + Math.cos(a) * r) + .5, pz = Math.floor(z + Math.sin(a) * r) + .5, lo = 1e9, hi = -1e9;
            boolean bad = false;
            for (int k = 0; k < 9 && !bad; k++) {
                double g = ground(w, px + (k % 3 - 1) * 2.5, pz + (k / 3 - 1) * 2.5);
                if (Double.isNaN(g)) { bad = true; break; }
                lo = Math.min(lo, g); hi = Math.max(hi, g);
                IBlockState s = w.getBlockState(new BlockPos(px + (k % 3 - 1) * 2.5, g - 1, pz + (k / 3 - 1) * 2.5));
                if (s.getMaterial() == Material.LEAVES || s.getMaterial().isLiquid()) { bad = true; }
            }
            if (bad) { continue; }
            double score = (hi - lo) * 4 + r * .5;
            if (score < least) { least = score; best = new Vec3d(px, hi, pz); }
        }
        return least > 27 ? null : best;
    }
}
