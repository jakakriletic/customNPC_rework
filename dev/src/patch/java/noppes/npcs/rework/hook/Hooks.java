package noppes.npcs.rework.hook;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.WeakHashMap;

import io.netty.buffer.Unpooled;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.FMLEventChannel;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.internal.FMLProxyPacket;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import noppes.npcs.rework.smart.Ships;
import noppes.npcs.entity.EntityNPCInterface;

/** Who hangs on which rope, and how it carries him. A player is moved by his own client, an NPC by the server. */
public final class Hooks {
    /** What the player of this client presses; null on a dedicated server. */
    public interface Keys { boolean mine(EntityLivingBase e); boolean jump(); boolean sneak(); boolean before(ItemStack s); }
    public static Keys keys;

    private static final String CHANNEL = "rwhook";
    private static FMLEventChannel channel;
    private static final Map<EntityLivingBase, EntityHook> SERVER = new WeakHashMap<EntityLivingBase, EntityHook>(), CLIENT = new WeakHashMap<EntityLivingBase, EntityHook>();
    private static final Map<EntityLivingBase, Ride> RIDES = new WeakHashMap<EntityLivingBase, Ride>(), MINE = new WeakHashMap<EntityLivingBase, Ride>();

    /** What the rope does with a body, and what is left of it after he let go. */
    public static final class Ride {
        /** An NPC's hands. */
        public boolean reel, down;
        /** The ledge he pulls himself onto. */
        public Vec3d ledge;
        /** A ledge on a ship: which, and where on her. */
        private Object ship;
        private Vec3d deck;
        int climbed, glide;
        private boolean air, jumped = true;
        boolean over() { return ledge == null && glide <= 0; }
    }

    private Hooks() { }

    public static void install() {
        channel = NetworkRegistry.INSTANCE.newEventDrivenChannel(CHANNEL);
        Hooks h = new Hooks();
        channel.register(h);
        MinecraftForge.EVENT_BUS.register(h);
        MinecraftForge.EVENT_BUS.register(new HookItem.Registration());
    }

    private static Map<EntityLivingBase, EntityHook> map(World w) { return w.isRemote ? CLIENT : SERVER; }
    private static Map<EntityLivingBase, Ride> rides(World w) { return w.isRemote ? MINE : RIDES; }

    /** His claw that is out, or null. */
    public static EntityHook of(EntityLivingBase e) {
        Map<EntityLivingBase, EntityHook> m = map(e.world);
        if (m.isEmpty()) { return null; }
        EntityHook h = m.get(e);
        if (h != null && (h.isDead || h.world != e.world)) { m.remove(e); return null; }
        return h;
    }
    /** All claws this client knows of. */
    public static java.util.Collection<EntityHook> seen() { return CLIENT.isEmpty() ? java.util.Collections.<EntityHook>emptyList() : new java.util.ArrayList<EntityHook>(CLIENT.values()); }
    static void put(EntityLivingBase e, EntityHook h) { if (h == null) { map(e.world).remove(e); } else { map(e.world).put(e, h); } }

    public static Ride ride(EntityLivingBase e) { return rides(e.world).get(e); }
    /** Whether the rope moves him, or he is still flying from it. */
    public static boolean rides(EntityLivingBase e) {
        if (map(e.world).isEmpty() && rides(e.world).isEmpty()) { return false; }
        EntityHook h = of(e);
        return h != null && (h.state() == EntityHook.BLOCK || h.state() == EntityHook.LEAP) || rides(e.world).containsKey(e);
    }

    static ItemStack in(EntityLivingBase e) { ItemStack s = e.getHeldItemMainhand(); return HookItem.is(s) ? s : e.getHeldItemOffhand(); }
    /** Where his hand holds the rope, for the sums. */
    static Vec3d grip(EntityLivingBase e) { return new Vec3d(e.posX, e.posY + e.height * 0.78, e.posZ); }

    static boolean foes(EntityNPCInterface a, EntityNPCInterface b) { return noppes.npcs.rework.smart.RoleSmart.foes(a, b) || a.getAttackTarget() == b || a.faction.isAggressiveToNpc(b); }

    @SubscribeEvent public void unload(net.minecraftforge.event.world.WorldEvent.Unload ev) {
        for (java.util.Iterator<EntityLivingBase> i = map(ev.getWorld()).keySet().iterator(); i.hasNext(); ) { if (i.next().world == ev.getWorld()) { i.remove(); } }
        for (java.util.Iterator<EntityLivingBase> i = rides(ev.getWorld()).keySet().iterator(); i.hasNext(); ) { if (i.next().world == ev.getWorld()) { i.remove(); } }
    }

    @SubscribeEvent public void update(LivingEvent.LivingUpdateEvent ev) {
        EntityLivingBase e = ev.getEntityLiving();
        World w = e.world;
        if (map(w).isEmpty() && rides(w).isEmpty()) { return; }
        EntityHook h = of(e);
        Ride r = rides(w).get(e);
        if (h == null && r == null) { return; }
        boolean on = h != null && (h.state() == EntityHook.BLOCK || h.state() == EntityHook.LEAP);
        if (w.isRemote) {
            if (keys != null && keys.mine(e)) { drive(e, h, on, r, e.isHandActive() && HookItem.is(e.getActiveItemStack()), keys.sneak(), keys.jump()); }
            return;
        }
        if (on || r != null) { e.fallDistance = 0; }
        if (e instanceof EntityPlayer) { if (on && e instanceof EntityPlayerMP) { hanging((EntityPlayerMP) e); } return; }
        drive(e, h, on, r, r != null && r.reel, r != null && r.down, false);
    }

    private static void drive(EntityLivingBase e, EntityHook h, boolean on, Ride r, boolean reel, boolean down, boolean jump) {
        if (r == null) { if (!on) { return; } rides(e.world).put(e, r = new Ride()); }
        boolean air = !e.onGround && !e.isInWater() && !e.isInLava();
        // The air brakes a body in this game so hard that nothing would swing; on the rope and right after it does not.
        if (air && r.air && (on || r.glide > 0)) { double k = (on ? 0.992 : 0.982) / 0.91; e.motionX *= k; e.motionZ *= k; }
        r.air = air;
        if (r.ledge != null) { climb(e, r); }
        else if (on) {
            if (e.isRiding() || e.isElytraFlying() || e instanceof EntityPlayer && ((EntityPlayer) e).capabilities.isFlying) { letGo(e, h); rides(e.world).remove(e); return; }
            boolean press = jump && !r.jumped;
            r.jumped = jump;
            if (press && air) {
                double v = Math.sqrt(e.motionX * e.motionX + e.motionZ * e.motionZ);
                e.motionY = Math.max(e.motionY, 0) * 0.9 + 0.46;
                if (v > 0.05) { double k = Math.min(1.7, v * 1.08 + 0.05) / v; e.motionX *= k; e.motionZ *= k; }
                r.glide = 45;
                letGo(e, h);
                return;
            }
            boolean leap = h.state() == EntityHook.LEAP;
            Vec3d hand = grip(e);
            if (h.rope.empty()) { return; }
            // Whom he leaps at may move, and his place comes a little late: the rope is as long as it has to be.
            if (leap) { h.rope.anchor(h.getPositionVector()); h.rope.length = Math.max(h.rope.length, Math.min(EntityHook.RANGE + 8, h.rope.used() + h.rope.pivot().distanceTo(hand))); }
            // Carried off by something else, a portal or a command: the rope does not pull him back.
            if (h.rope.pivot().distanceTo(hand) > h.rope.length + 3.5) { letGo(e, h); return; }
            if ((reel || leap) && e.onGround && h.rope.pivot().y > hand.y + 0.9) { e.motionY = Math.max(e.motionY, 0.4); }
            h.rope.move(e, hand, reel || leap, down && !reel, 1.35);
            r.glide = 30;
            if (reel && !leap && h.rope.pivot().squareDistanceTo(hand) < 2.1 * 2.1) {
                Vec3d to = landing(e, h);
                if (to != null) { r.ledge = to; r.climbed = 0; r.ship = h.rope.bends.size() == 1 ? h.hull : null; r.deck = r.ship == null ? null : Ships.local(r.ship, to); if (h.rope.bends.size() == 1) { letGo(e, h); } }
            }
        } else if (--r.glide <= 0 || !air) { r.glide = 0; }
        if (!on && r.over()) { rides(e.world).remove(e); }
    }

    /** Ground to stand on at the corner or the claw he has reached, with the way there open: up first, then over. */
    private static Vec3d landing(EntityLivingBase e, EntityHook h) {
        World w = e.world;
        Vec3d p = h.rope.pivot(), way;
        if (h.hull != null && h.rope.bends.size() == 1) {
            Vec3d to = Ships.deck(w, h.hull, p.addVector(0, 0.5, 0), 2);
            return to == null || to.y - e.posY < 0.1 || to.y - e.posY > 3.6 ? null : to;
        }
        if (h.rope.bends.size() > 1) { way = h.rope.bends.get(h.rope.bends.size() - 2).subtract(p); }
        else { way = new Vec3d(-h.face().getFrontOffsetX(), 0, -h.face().getFrontOffsetZ()); if (way.lengthSquared() < 0.1) { way = p.subtract(e.posX, p.y, e.posZ); } }
        way = new Vec3d(way.x, 0, way.z).normalize();
        BlockPos c = new BlockPos(p.x + way.x * 0.3, p.y - 0.2, p.z + way.z * 0.3);
        AxisAlignedBB b = e.getEntityBoundingBox().grow(-0.03, 0, -0.03);
        Vec3d best = null;
        double low = 1e9;
        for (int y = 0; y < 4; y++) {
            for (int x = -1; x < 2; x++) {
                for (int z = -1; z < 2; z++) {
                    BlockPos q = c.add(x, y, z);
                    double up = q.getY() - e.posY;
                    if (up < 0.1 || up > 3.6) { continue; }
                    double s = up + Math.abs(q.getX() + 0.5 - p.x) + Math.abs(q.getZ() + 0.5 - p.z) - (q.getX() + 0.5 - p.x) * way.x - (q.getZ() + 0.5 - p.z) * way.z;
                    if (s >= low || w.getBlockState(q.down()).getCollisionBoundingBox(w, q.down()) == null || !w.getBlockState(q.down()).getMaterial().isSolid()) { continue; }
                    AxisAlignedBB high = b.offset(0, up + 0.02, 0);
                    if (!w.getCollisionBoxes(e, b.expand(0, up, 0)).isEmpty() || !w.getCollisionBoxes(e, high.expand(q.getX() + 0.5 - e.posX, 0, q.getZ() + 0.5 - e.posZ)).isEmpty()) { continue; }
                    low = s;
                    best = new Vec3d(q.getX() + 0.5, q.getY(), q.getZ() + 0.5);
                }
            }
        }
        return best;
    }

    private static void climb(EntityLivingBase e, Ride r) {
        if (r.ship != null) { r.ledge = Ships.world(r.ship, r.deck); }
        double x = r.ledge.x - e.posX, z = r.ledge.z - e.posZ, d = Math.sqrt(x * x + z * z), up = r.ledge.y - e.posY;
        if (++r.climbed > 30 || d < 0.3 && up < 0.05 || up < -1.2) { r.ledge = null; r.glide = 0; e.motionX *= 0.4; e.motionZ *= 0.4; return; }
        if (up > 0.02) { e.motionX = e.motionZ = 0; e.motionY = Math.min(0.46, up + 0.12); return; }
        double v = Math.min(0.3, d);
        e.motionX = x / d * v;
        e.motionZ = z / d * v;
        e.motionY = Math.max(e.motionY, 0.02);
    }

    /** Off the rope, on whatever side the body is moved. */
    public static void letGo(EntityLivingBase e, EntityHook h) {
        if (h == null) { return; }
        h.release();
        if (e.world.isRemote) { PacketBuffer b = new PacketBuffer(Unpooled.buffer()); b.writeByte(1); channel.sendToServer(new FMLProxyPacket(b, CHANNEL)); }
    }

    @SubscribeEvent public void packet(FMLNetworkEvent.ServerCustomPacketEvent ev) {
        final EntityPlayerMP p = ((NetHandlerPlayServer) ev.getHandler()).player;
        if (ev.getPacket().payload().readableBytes() < 1 || ev.getPacket().payload().readByte() != 1) { return; }
        p.getServerWorld().addScheduledTask(new Runnable() { @Override public void run() { EntityHook h = of(p); if (h != null) { h.release(); p.fallDistance = 0; } } });
    }

    private static Field floating;
    /** A man on a rope is not cheating his way through the air. */
    private static void hanging(EntityPlayerMP p) {
        try {
            if (floating == null) { floating = ReflectionHelper.findField(NetHandlerPlayServer.class, "floatingTickCount", "field_147365_f"); }
            floating.setInt(p.connection, 0);
        } catch (IllegalAccessException | RuntimeException e) { noppes.npcs.LogWriter.error("RWHOOK floating", e); }
    }

    // ---- for NPCs

    /** An NPC throws it; from then on {@link Ride#reel} and {@link Ride#down} are his hands. */
    public static EntityHook shoot(EntityLivingBase e, Vec3d at) {
        rides(e.world).remove(e);
        return EntityHook.shoot(e, at.subtract(e.posX, e.posY + e.getEyeHeight() - 0.15, e.posZ));
    }
    /** What his hands do on the rope from now on. */
    public static void hands(EntityLivingBase e, boolean reel, boolean down) {
        Ride r = ride(e);
        if (r == null) { rides(e.world).put(e, r = new Ride()); r.glide = 5; }
        r.reel = reel; r.down = down;
    }
    public static boolean climbing(EntityLivingBase e) { Ride r = ride(e); return r != null && r.ledge != null; }
}
