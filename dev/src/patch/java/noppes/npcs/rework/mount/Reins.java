package noppes.npcs.rework.mount;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * M22.1, M28: how an NPC in the saddle takes a horse from here to there. He plans the way of a horse ({@link Ride}: wider than a man, over steps, hedges and
 * water), rides it in long straight lines and bends, and thinks again when he is thrown off it. Steers like a player: by where he looks and how far he
 * holds the key; the horse itself is the game's. Used by smart riders, by riders of armies who are stuck, and by every other rider.
 */
public class Reins {
    private static final boolean TRACE = Boolean.getBoolean("rwsmart.trace");
    /** Searches of all riders in one tick, and what they may cost together. */
    private static final int MOST = 3;
    private static final long NANOS = 2500000L;

    private final EntityNPCInterface npc;
    private final List<Ride.Spot> way = new ArrayList<Ride.Spot>();
    private final List<int[]> dead = new ArrayList<int[]>();
    private String want = "";
    private int step, stuckAt, fails, planned, joined, joins;
    private boolean whole;
    private double least;
    private static long planTick, spent;
    private static int plans;
    /** Places the last search looked at. */
    public int looked;
    private float yaw, ahead;
    private final float[] keys = new float[2];

    public Reins(EntityNPCInterface npc) { this.npc = npc; }

    /** Where he looks while he rides. */
    protected void looks(double x, double y, double z) { }

    private static boolean jumper(AbstractHorse h) { return h.getHorseJumpStrength() >= 0.62; }

    /** He has just got on. */
    public void take() { yaw = npc.rotationYaw; drop(); }
    /** Forgets the way. */
    public void drop() { way.clear(); step = 0; want = ""; ahead = 0; }
    public void halt() { ahead = 0; }
    public float yaw() { return yaw; }
    public void yaw(float to) { yaw = to; }
    public boolean moves() { return ahead > 0; }
    public String state() { return step + "/" + way.size() + (whole ? " whole" : "") + " fails " + fails; }

    /** One tick on the way to a place; key: what he rides for, a new one is thought about afresh. False = no horse gets there. */
    public boolean go(AbstractHorse h, String key, double tx, double tz, double r, float speed) {
        if (!key.equals(want)) { want = key; way.clear(); step = 0; fails = 0; dead.clear(); planned = -1000; }
        World w = npc.world;
        if (npc.ticksExisted - planned > 1200) { dead.clear(); }
        boolean out = step >= way.size();
        if ((out || !whole && way.size() - step < 16) && (h.onGround || h.isInWater()) && npc.ticksExisted - planned > (out ? 5 : 20) && turn()) {
            planned = npc.ticksExisted;
            // Goes on from the end of the known way, so that he never has to stop and think.
            Ride.Spot end = out ? null : way.get(way.size() - 1);
            Ride ride = new Ride(w, jumper(h));
            ride.taste = npc.getEntityId();
            BlockPos from = end == null ? ride.start(h.posX, h.posY, h.posZ) : new BlockPos(end.x, end.y, end.z);
            if (from == null) { looked = -1; return ++fails < 6; }
            int x = from.getX(), y = from.getY(), z = from.getZ();
            long t = System.nanoTime();
            List<Ride.Spot> next = ride.find(x, y, z, tx, tz, r, fails == 0 ? 2500 : 9000, dead);
            spent += System.nanoTime() - t;
            looked = ride.looked;
            whole = ride.whole;
            double won = next.size() < 2 ? 0 : Math.hypot(tx - x, tz - z) - Math.hypot(tx - next.get(next.size() - 1).x, tz - next.get(next.size() - 1).z);
            if (TRACE) { LogWriter.info("RWTRACE RIDE " + npc.getName() + " at " + x + " " + y + " " + z + " way " + next.size() + " won " + (int) won + (whole ? " whole" : "") + " looked " + looked + " fails " + fails); }
            if (!whole && won < 6) {
                // Inside a house, behind a wall: the last stretch is for his own feet.
                if (out && Math.hypot(tx - h.posX, tz - h.posZ) < 18) { return false; }
                if (!edge(w, tx, tz, x, z)) { dead.add(new int[] {x, z}); if (++fails > 5) { return false; } }
            } else { fails = Math.max(0, fails - 1); }
            if (out) { way.clear(); step = 0; stuckAt = npc.ticksExisted; least = 1e9; }
            // What lies behind is forgotten.
            else if (step > 64) { way.subList(0, step - 4).clear(); step = 4; }
            way.addAll(out || next.isEmpty() ? next : next.subList(1, next.size()));
        }
        if (step >= way.size()) { ahead = 0; return true; }
        return follow(h, speed);
    }

    /** The land that way is not loaded yet: that is no dead end. */
    private static boolean edge(World w, double tx, double tz, int x, int z) {
        double d = Math.max(1, Math.hypot(tx - x, tz - z));
        return !Ride.ready(w, (int) (x + (tx - x) / d * Math.min(d, 20)), (int) (z + (tz - z) / d * Math.min(d, 20)));
    }

    /** Not more than a few searches a tick, whoever they are for. */
    private boolean turn() {
        long t = npc.world.getTotalWorldTime();
        if (planTick != t) { planTick = t; plans = 0; spent = 0; }
        return spent < NANOS && plans++ < MOST;
    }

    private boolean follow(AbstractHorse h, float speed) {
        while (step < way.size()) {
            Ride.Spot s = way.get(step);
            double x = s.x - h.posX, z = s.z - h.posZ;
            if (x * x + z * z < (step + 1 < way.size() && way.get(step + 1).jump ? 0.08 : h.isInWater() ? 1.5 : 0.2) && Math.abs(s.y - h.posY) < 1.3) { step++; stuckAt = npc.ticksExisted; least = 1e9; if (step > 4) { joins = 0; } } else { break; }
        }
        if (step >= way.size()) { return true; }
        Ride.Spot s = way.get(step);
        double d = Math.hypot(s.x - h.posX, s.z - h.posZ) + Math.abs(s.y - h.posY);
        if (d < least - 0.2) { least = d; stuckAt = npc.ticksExisted; }
        int stuck = npc.ticksExisted - stuckAt;
        // Thrown off the way, down a slope or by a blow: think again from here.
        if (stuck > 70 || stuck > 8 && h.onGround && Math.abs(s.y - h.posY) > 1.6 && d < 6 && !s.jump) {
            if (TRACE) { LogWriter.info("RWTRACE RIDE " + npc.getName() + " stuck at " + h.getPositionVector() + " before " + s.x + " " + s.y + " " + s.z + " jump " + s.jump); }
            way.clear();
            step = 0;
            if (stuck > 70) { dead.add(new int[] {s.x, s.z}); ++fails; }
            return fails < 6;
        }
        // Straight over open ground, a good length ahead.
        if (!s.jump && (h.onGround || h.isInWater() && npc.ticksExisted % 5 == 0)) {
            Ride ride = new Ride(npc.world, false);
            int y = MathHelper.floor(h.posY + 0.2);
            int most = step;
            while (most < way.size() - 1 && most < step + 12 && !way.get(most + 1).jump) { most++; }
            for (int i = most; i > step; i = i - step > 4 ? i - 3 : i - 1) {
                if (ride.straight(h.posX, y, h.posZ, way.get(i).x, way.get(i).z) == way.get(i).y) { step = i; s = way.get(i); least = 1e9; break; }
            }
        }
        // Pushed aside, so that a corner is in between now: back onto the way.
        if (!s.jump && h.onGround && npc.ticksExisted - joined > 12 && (stuck > 3 || h.collidedHorizontally) && new Ride(npc.world, false).straight(h.posX, MathHelper.floor(h.posY + 0.2), h.posZ, s.x, s.z) < 0) {
            joined = npc.ticksExisted;
            Ride ride = new Ride(npc.world, false);
            BlockPos from = ride.start(h.posX, h.posY, h.posZ);
            int j = Math.min(step + 6, way.size() - 1);
            while (j > step && way.get(j).jump) { j--; }
            List<Ride.Spot> in = from == null ? new ArrayList<Ride.Spot>() : ride.find(from.getX(), from.getY(), from.getZ(), way.get(j).x, way.get(j).z, 0.5, 400, new ArrayList<int[]>());
            if (ride.whole && !in.isEmpty()) { way.subList(0, j + 1).clear(); way.addAll(0, in); step = 0; s = way.get(0); if (++joins > 5) { joins = 0; way.clear(); fails++; return fails < 6; } }
        }
        steer(h, s.x, s.z, speed);
        // Head up in the water, and out of it at the bank.
        if (h.isInWater() && s.y > h.posY - 0.3) { h.motionY = Math.min(h.motionY + 0.07, h.collidedHorizontally ? 0.36 : 0.12); }
        if (s.jump && h.onGround && Math.abs(MathHelper.wrapDegrees(yaw - toward(h, s.x, s.z))) < 12) { jump(h, s.y - h.posY > 1.2 ? 0.7 : 0.62); }
        else if (stuck > 30 && stuck % 20 == 0 && h.onGround) { jump(h, 0.5); }
        return true;
    }

    private static float toward(Entity h, double x, double z) { return (float) (MathHelper.atan2(z - h.posZ, x - h.posX) * 57.29577951308232) - 90; }

    /** Turns the horse towards a place and lets it run; a sharp turn takes the speed out of it. */
    public void steer(AbstractHorse h, double x, double z, float speed) {
        float off = MathHelper.wrapDegrees(toward(h, x, z) - yaw);
        yaw += MathHelper.clamp(off, -22, 22);
        double near = Math.hypot(x - h.posX, z - h.posZ);
        ahead = Math.abs(off) > 100 ? Math.min(speed, 0.15F) : Math.abs(off) > 45 ? 0.45F * speed : near < 1.6 ? Math.min(speed, 0.7F) : speed;
        looks(h.posX - MathHelper.sin(yaw * 0.017453292F) * 12, npc.posY + npc.getEyeHeight() - 0.5, h.posZ + MathHelper.cos(yaw * 0.017453292F) * 12);
    }

    private void jump(AbstractHorse h, double lift) {
        h.motionY = Math.min(h.getHorseJumpStrength(), lift);
        h.setHorseJumping(true);
        h.isAirBorne = true;
        h.motionX -= MathHelper.sin(yaw * 0.017453292F) * 0.3;
        h.motionZ += MathHelper.cos(yaw * 0.017453292F) * 0.3;
        h.playSound(SoundEvents.ENTITY_HORSE_JUMP, 0.4F, 1);
    }

    /** Rides in a direction, or in the nearest one that is open. False when that is quite another one, or none. */
    public boolean free(Ride ride, AbstractHorse h, int y, double x, double z, float speed) {
        double a = MathHelper.atan2(z - h.posZ, x - h.posX), best = 0, at = a;
        for (int i = 0; i < 13; i++) {
            double b = a + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * 0.45, r = ride.run(h.posX, y, h.posZ, Math.cos(b), Math.sin(b), 6);
            if (r > best + 0.5) { best = r; at = b; }
            if (r >= 6) { break; }
        }
        if (best < 1) { ahead = 0; return false; }
        steer(h, h.posX + Math.cos(at) * 6, h.posZ + Math.sin(at) * 6, best < 3 ? Math.min(speed, 0.45F) : speed);
        return Math.abs(at - a) < 1;
    }

    /** What the horse reads off him: the way he faces and how he holds the reins (sideways, ahead). */
    public float[] keys() {
        npc.rotationYaw = yaw;
        npc.renderYawOffset = yaw;
        keys[0] = 0;
        keys[1] = ahead * 0.98F;
        return keys;
    }
}
