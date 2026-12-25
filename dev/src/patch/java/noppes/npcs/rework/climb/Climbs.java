package noppes.npcs.rework.climb;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * M20: NPCs on ladders. Vanilla mobs only slide up a ladder when they happen to push against it; here a man takes hold,
 * goes up hand over hand in the middle of the ladder, keeps his distance to the one above him, opens the hatch and steps
 * onto the wall. One controller for everybody: ordinary NPCs on a path ({@link LadderPath}), a marching army, a battle.
 * Whoever wants to climb calls {@link #mount}; from then on {@link #move} moves him (called by
 * {@code EntityNPCInterface.travel}) and {@code npc.rwClimb} is set until he has firm ground under his feet or falls.
 * Server thread only.
 */
public final class Climbs {
    /** Blocks per tick up; down it goes a little faster, over the edge as at a walk. */
    static final double UP = 0.135, DOWN = 0.165, OVER = 0.14;
    private static final Map<World, Long2ObjectOpenHashMap<Rungs>> LADDERS = new IdentityHashMap<World, Long2ObjectOpenHashMap<Rungs>>();
    private static final List<Hatch> HATCHES = new ArrayList<Hatch>();
    private static boolean installed;
    /** Every climb in the log, for tests: {@code -Drework.climb.trace=true}. */
    private static final boolean TRACE = Boolean.getBoolean("rework.climb.trace");
    private static void trace(EntityNPCInterface npc, String what) {
        noppes.npcs.LogWriter.info(String.format(java.util.Locale.ROOT, "RWCLIMB t=%d %s %s at %.2f %.2f %.2f", now(npc.world), npc.getName(), what, npc.posX, npc.posY, npc.posZ));
    }

    private static final class Hatch { World world; BlockPos pos; long at; }

    private Climbs() { }

    public static void install() {
        if (installed) { return; }
        installed = true;
        MinecraftForge.EVENT_BUS.register(new Climbs.Events());
    }

    public static boolean on() { return installed && CustomNpcs.RwClimb == 1; }

    public static final class Events {
        @SubscribeEvent public void tick(TickEvent.WorldTickEvent e) {
            if (e.world.isRemote || e.phase != TickEvent.Phase.END || e.world.getTotalWorldTime() % 10 != 0) { return; }
            if (!HATCHES.isEmpty()) { shut(e.world); }
            if (e.world.getTotalWorldTime() % 200 != 0) { return; }
            Long2ObjectOpenHashMap<Rungs> all = LADDERS.get(e.world);
            if (all == null) { return; }
            int now = now(e.world);
            for (Iterator<Rungs> it = all.values().iterator(); it.hasNext();) { if (!it.next().busy(now - 200)) { it.remove(); } }
        }
        @SubscribeEvent public void hurt(net.minecraftforge.event.entity.living.LivingHurtEvent e) {
            if (TRACE && e.getSource() == net.minecraft.util.DamageSource.FALL && e.getEntity() instanceof EntityNPCInterface) { trace((EntityNPCInterface) e.getEntity(), "FELL " + e.getAmount()); }
        }
        @SubscribeEvent public void unload(WorldEvent.Unload e) {
            LADDERS.remove(e.getWorld());
            for (Iterator<Hatch> it = HATCHES.iterator(); it.hasNext();) { if (it.next().world == e.getWorld()) { it.remove(); } }
        }
    }

    public static void clear() { LADDERS.clear(); HATCHES.clear(); }

    private static int now(World world) { return (int) world.getTotalWorldTime(); }

    private static Rungs rungs(World world, long key) {
        Long2ObjectOpenHashMap<Rungs> all = LADDERS.get(world);
        if (all == null) { LADDERS.put(world, all = new Long2ObjectOpenHashMap<Rungs>()); }
        Rungs r = all.get(key);
        if (r == null) { all.put(key, r = new Rungs()); r.used = now(world); }
        return r;
    }

    /** The name of a ladder of blocks: its column and its lowest rung. */
    public static long key(int x, int y, int z) { return new BlockPos(x, y, z).toLong(); }

    /**
     * Takes hold of a ladder. False while there is no room on it (he waits and asks again).
     * @param way points (x, y, z) from the first one on the ladder to the firm ground at the other end
     * @param yaw where he looks while he climbs
     * @param quick 1 for an ordinary man
     */
    public static boolean mount(EntityNPCInterface npc, long key, double[] way, float yaw, double quick) {
        if (npc.rwClimb != null) { return true; }
        boolean up = way[way.length - 2] > npc.posY;
        Rungs r = rungs(npc.world, key);
        if (!r.free(up, npc.posY, now(npc.world))) { return false; }
        Rungs.Man man = new Rungs.Man(up, npc.posY);
        man.who = npc;
        r.men.add(man);
        r.used = now(npc.world);
        npc.rwClimb = new Climb(way, yaw, quick * (0.92 + (npc.getUniqueID().getLeastSignificantBits() >>> 12 & 255) / 1600.0), r, man);
        npc.rwClimbs(true);
        if (TRACE) { trace(npc, (up ? "up " : "down ") + java.util.Arrays.toString(way)); }
        return true;
    }

    /** He could take hold of it now; asking counts as waiting for his turn. */
    public static boolean free(EntityNPCInterface npc, long key, boolean up) { return rungs(npc.world, key).free(up, npc.posY, now(npc.world)); }

    /** He stands where he is until it is his turn, also at the edge of a wall. */
    public static void waits(EntityNPCInterface npc) {
        npc.getMoveHelper().action = EntityMoveHelper.Action.WAIT;
        npc.setMoveForward(0); npc.setMoveStrafing(0);
        if (npc.onGround) { npc.motionX *= 0.3; npc.motionZ *= 0.3; }
    }

    /** About so many men wait at this ladder. */
    public static int queue(World world, long key) {
        Long2ObjectOpenHashMap<Rungs> all = LADDERS.get(world);
        Rungs r = all == null ? null : all.get(key);
        return r == null ? 0 : r.queue(now(world)) + r.men.size() / 2;
    }

    /** So many are on this ladder. */
    public static int on(World world, long key) {
        Long2ObjectOpenHashMap<Rungs> all = LADDERS.get(world);
        Rungs r = all == null ? null : all.get(key);
        return r == null ? 0 : r.men.size();
    }

    public interface Crowd { void at(int x, int y, int z, int men); }
    /** Every ladder people wait at. */
    public static void crowds(World world, Crowd v) {
        Long2ObjectOpenHashMap<Rungs> all = LADDERS.get(world);
        if (all == null) { return; }
        for (it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry<Rungs> e : all.long2ObjectEntrySet()) {
            int n = e.getValue().queue(now(world)) + e.getValue().men.size() / 2;
            if (n > 0) { BlockPos p = BlockPos.fromLong(e.getLongKey()); v.at(p.getX(), p.getY(), p.getZ(), n); }
        }
    }

    /** Somebody has climbed this ladder or waited at it just now. */
    public static boolean used(World world, long key) {
        Long2ObjectOpenHashMap<Rungs> all = LADDERS.get(world);
        Rungs r = all == null ? null : all.get(key);
        return r != null && r.busy(now(world));
    }

    /** A ladder in use close to him: he stands in the crowd at its foot, not stuck. */
    public static boolean queues(EntityNPCInterface npc, double reach) {
        Long2ObjectOpenHashMap<Rungs> all = LADDERS.get(npc.world);
        if (all == null) { return false; }
        int now = now(npc.world);
        for (it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry<Rungs> e : all.long2ObjectEntrySet()) {
            if (!e.getValue().busy(now)) { continue; }
            BlockPos p = BlockPos.fromLong(e.getLongKey());
            double dx = p.getX() + 0.5 - npc.posX, dz = p.getZ() + 0.5 - npc.posZ;
            if (dx * dx + dz * dz < reach * reach && Math.abs(p.getY() - npc.posY) < 5) { return true; }
        }
        return false;
    }

    /** He is on the ground again, falls, or is dead. */
    private static void off(EntityNPCInterface npc) {
        Climb c = npc.rwClimb;
        if (c == null) { return; }
        if (TRACE) { trace(npc, "off leg=" + c.leg + " still=" + c.still); }
        c.on.men.remove(c.man);
        c.on.used = now(npc.world);
        npc.rwClimb = null;
        npc.rwClimbs(false);
    }

    /** Hit or shaken off: he falls, away from the wall. */
    public static void letGo(EntityNPCInterface npc, double push) {
        Climb c = npc.rwClimb;
        if (c == null) { return; }
        off(npc);
        double a = Math.toRadians(c.yaw);
        npc.motionX = Math.sin(a) * push; npc.motionZ = -Math.cos(a) * push; npc.motionY = Math.min(npc.motionY, 0.05);
        npc.velocityChanged = true;
    }

    /** The ladder goes over: everybody on it falls. */
    public static void shake(World world, long key, double push) {
        Long2ObjectOpenHashMap<Rungs> all = LADDERS.get(world);
        Rungs r = all == null ? null : all.get(key);
        if (r == null) { return; }
        for (Rungs.Man m : new ArrayList<Rungs.Man>(r.men)) { if (m.who instanceof EntityNPCInterface) { letGo((EntityNPCInterface) m.who, push); } }
        r.men.clear();
    }

    /** One tick on the ladder; sets his motion just before the game moves him. */
    public static void move(EntityNPCInterface npc) {
        Climb c = npc.rwClimb;
        if (!npc.isEntityAlive() || npc.isKilled() || npc.isRiding()) { off(npc); return; }
        npc.getMoveHelper().action = EntityMoveHelper.Action.WAIT;
        npc.setMoveForward(0); npc.setMoveStrafing(0);
        npc.fallDistance = 0;
        c.man.y = npc.posY;
        if (c.hangs > 0) { hang(npc, c); return; }
        int i = c.leg * 3;
        double dx = c.way[i] - npc.posX, dy = c.way[i + 1] - npc.posY, dz = c.way[i + 2] - npc.posZ, d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        // A hair too low he would sink into the floor he steps onto.
        if (dy > 0 && dy < 0.1 && dx * dx + dz * dz < 1.5) { npc.setPosition(npc.posX, c.way[i + 1], npc.posZ); dy = 0; d = Math.sqrt(dx * dx + dz * dz); }
        if (d < 0.08 || c.leaving() && dx * dx + dz * dz < 0.09 && Math.abs(dy) < 0.6) {
            if (c.leaving()) { if (way(c) && rung(npc.world, npc)) { c.hangs = 1; hang(npc, c); } else { if (dy > 0) { npc.setPosition(npc.posX, c.way[i + 1], npc.posZ); } off(npc); } return; }
            c.leg++; i += 3; c.left = 1e9;
            dx = c.way[i] - npc.posX; dy = c.way[i + 1] - npc.posY; dz = c.way[i + 2] - npc.posZ; d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
        boolean flat = Math.abs(dy) < 0.4 * d;
        double v = (flat ? OVER : c.up() ? UP : DOWN) * c.pace;
        // Hand over hand: in pulls, not like a lift.
        if (!flat) { v *= 1 + 0.35 * Math.sin(npc.posY * 5.2); v = Math.min(v, c.on.room(c.man)); }
        v = Math.min(v, d);
        boolean held = false;
        if (d < c.left - 0.02) { c.left = d; c.still = 0; }
        else if (v < 0.01) { if (++c.still > 300) { letGo(npc, 0); return; } }
        else if ((c.still += 4) > 160) { letGo(npc, 0); return; } // something is in his way
        else { held = c.still > 4; }
        if (d > 1.0E-4) { npc.motionX = dx / d * v; npc.motionY = dy / d * v; npc.motionZ = dz / d * v; }
        if (flat && c.up()) { npc.motionY = Math.max(npc.motionY, 0); }
        // Between the ladder and an open hatch there is a finger's breadth of room on either side: he keeps to the middle.
        if (!flat && dx * dx + dz * dz < 0.12) { npc.motionX = MathHelper.clamp(dx, -0.08, 0.08); npc.motionZ = MathHelper.clamp(dz, -0.08, 0.08); }
        if (held && clear(npc)) { npc.noClip = true; } // for this step only: he caught his sleeve on a rung, a hatch or an edge
        npc.rotationYaw += MathHelper.clamp(MathHelper.wrapDegrees(c.yaw - npc.rotationYaw), -25, 25);
        npc.renderYawOffset = npc.rotationYaw;
        if (!flat && ++c.since % 9 == 0 && v > 0.03) { npc.playSound(net.minecraft.init.SoundEvents.BLOCK_LADDER_STEP, 0.25F, 0.9F + npc.getRNG().nextFloat() * 0.2F); }
        if (c.up()) { hatch(npc, npc.posY + 2.05); hatch(npc, npc.posY + 1.05); } else { hatch(npc, npc.posY - 0.3); }
    }

    /** Nothing solid where his body would be after this step; what only brushes his sides does not count. */
    private static boolean clear(EntityNPCInterface npc) {
        double x = npc.posX + npc.motionX, y = npc.posY + npc.motionY, z = npc.posZ + npc.motionZ;
        return npc.world.getCollisionBoxes(null, new AxisAlignedBB(x - 0.12, y + 0.05, z - 0.12, x + 0.12, y + npc.height - 0.1, z + 0.12)).isEmpty();
    }

    /** Straight up or down, not over an edge: the way ends in the column of the ladder. */
    private static boolean way(Climb c) { int n = c.way.length; return n >= 6 && c.way[n - 6] == c.way[n - 3] && c.way[n - 4] == c.way[n - 1]; }

    /** Under his feet there is a ladder and no ground. */
    private static boolean rung(World world, EntityNPCInterface npc) {
        BlockPos p = new BlockPos(npc.posX, npc.posY - 0.4, npc.posZ);
        return LadderPath.ladder(world, p, npc);
    }

    /** He holds on in the middle of the ladder; when nothing comes of it he goes down again. */
    private static void hang(EntityNPCInterface npc, Climb c) {
        npc.motionX = npc.motionY = npc.motionZ = 0;
        if (++c.hangs < 60) { return; }
        int x = MathHelper.floor(npc.posX), y = MathHelper.floor(npc.posY), z = MathHelper.floor(npc.posZ);
        while (y > 1 && LadderPath.ladder(npc.world, new BlockPos(x, y - 1, z), npc)) { y--; }
        float yaw = c.yaw;
        off(npc);
        mount(npc, key(x, y, z), new double[] {x + 0.5, npc.posY, z + 0.5, x + 0.5, y, z + 0.5}, yaw, 1);
    }

    /** Lets a man who only holds on go on with a new way. */
    static void release(EntityNPCInterface npc) { if (npc.rwClimb != null && npc.rwClimb.waits()) { off(npc); } }

    private static void hatch(EntityNPCInterface npc, double y) {
        BlockPos p = new BlockPos(npc.posX, y, npc.posZ);
        IBlockState s = npc.world.getBlockState(p);
        if (!(s.getBlock() instanceof BlockTrapDoor) || s.getMaterial() == Material.IRON || s.getValue(BlockTrapDoor.OPEN)) { return; }
        npc.world.setBlockState(p, s.withProperty(BlockTrapDoor.OPEN, true), 2);
        npc.world.playEvent(null, 1007, p, 0);
        Hatch h = new Hatch();
        h.world = npc.world; h.pos = p; h.at = npc.world.getTotalWorldTime() + 50;
        HATCHES.add(h);
    }

    /** A hatch they opened falls shut again behind the last of them. */
    private static void shut(World world) {
        for (Iterator<Hatch> it = HATCHES.iterator(); it.hasNext();) {
            Hatch h = it.next();
            if (h.world != world || world.getTotalWorldTime() < h.at) { continue; }
            IBlockState s = world.getBlockState(h.pos);
            if (!(s.getBlock() instanceof BlockTrapDoor) || !s.getValue(BlockTrapDoor.OPEN)) { it.remove(); continue; }
            if (!world.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(h.pos).grow(0.3, 2.5, 0.3)).isEmpty()) { continue; }
            world.setBlockState(h.pos, s.withProperty(BlockTrapDoor.OPEN, false), 2);
            world.playEvent(null, 1013, h.pos, 0);
            it.remove();
        }
    }

    /** Where a man on this ladder looks: at the wall it hangs on, else the way given. */
    public static float facing(World world, int x, int y, int z, double toX, double toZ) {
        for (int d = 0; d < 3; d++) {
            IBlockState s = world.getBlockState(new BlockPos(x, y - d, z));
            if (s.getBlock() instanceof BlockLadder) { return ((EnumFacing) s.getValue(BlockLadder.FACING)).getOpposite().getHorizontalAngle(); }
        }
        return (float) Math.toDegrees(Math.atan2(-toX, toZ));
    }
}
