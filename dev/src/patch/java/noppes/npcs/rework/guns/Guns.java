package noppes.npcs.rework.guns;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import io.netty.buffer.Unpooled;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.PacketBuffer;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLEventChannel;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.internal.FMLProxyPacket;
import noppes.npcs.entity.EntityNPCInterface;

/** M24, the server's side of a gun: who may shoot, what he hits, how he reloads, and who hears of it. Clients only ask and draw. */
public final class Guns {
    public static final String CHANNEL = "rwguns";
    public static final byte SHOOT = 1, RELOAD = 2, AIM = 3, FIRED = 10, RELOADS = 11, AIMS = 12, HIT = 13, BLAST = 14;
    /** How far a shot is heard and seen. */
    private static final double HEARD = 220;
    public static FMLEventChannel channel;
    private static final Map<EntityPlayer, Shooter> SHOOTERS = new WeakHashMap<EntityPlayer, Shooter>();

    /** What a player does with his gun. */
    private static final class Shooter {
        double credit = 1;
        long last;
        boolean aim;
        // the reload that runs
        GunSpec gun;
        int slot, loaded;
        float at, length;
        boolean filled;
    }

    private Guns() { }

    public static void install() {
        channel = NetworkRegistry.INSTANCE.newEventDrivenChannel(CHANNEL);
        Guns g = new Guns();
        channel.register(g);
        MinecraftForge.EVENT_BUS.register(g);
        MinecraftForge.EVENT_BUS.register(new GunItems.Registration());
        GunNpc.install();
    }

    // ---- packets

    public static PacketBuffer packet(byte kind) { PacketBuffer b = new PacketBuffer(Unpooled.buffer()); b.writeByte(kind); return b; }

    @SubscribeEvent public void packet(FMLNetworkEvent.ServerCustomPacketEvent ev) {
        final EntityPlayerMP p = ((NetHandlerPlayServer) ev.getHandler()).player;
        io.netty.buffer.ByteBuf b = ev.getPacket().payload();
        if (b.readableBytes() < 1) { return; }
        final byte kind = b.readByte();
        if (kind == SHOOT && b.readableBytes() >= 17) {
            final int seed = b.readInt();
            final float yaw = b.readFloat(), pitch = b.readFloat(), spread = b.readFloat();
            final boolean aim = b.readBoolean();
            if (Float.isNaN(yaw + pitch + spread) || Float.isInfinite(yaw + pitch + spread)) { return; }
            p.getServerWorld().addScheduledTask(new Runnable() { @Override public void run() { shoot(p, seed, yaw, pitch, spread, aim); } });
        } else if (kind == RELOAD) {
            p.getServerWorld().addScheduledTask(new Runnable() { @Override public void run() { reload(p); } });
        } else if (kind == AIM && b.readableBytes() >= 1) {
            final boolean on = b.readBoolean();
            p.getServerWorld().addScheduledTask(new Runnable() { @Override public void run() { Shooter s = of(p); if (s.aim != on) { s.aim = on; PacketBuffer o = packet(AIMS); o.writeInt(p.getEntityId()); o.writeBoolean(on); tell(p.world, p.getPositionVector(), 64, p, o); } } });
        }
    }

    private static Shooter of(EntityPlayer p) { Shooter s = SHOOTERS.get(p); if (s == null) { SHOOTERS.put(p, s = new Shooter()); } return s; }

    private static void tell(World w, Vec3d at, double far, EntityPlayer but, PacketBuffer b) {
        for (EntityPlayer p : w.playerEntities) {
            if (p == but || !(p instanceof EntityPlayerMP) || p.getDistanceSq(at.x, at.y, at.z) > far * far) { continue; }
            channel.sendTo(new FMLProxyPacket(new PacketBuffer(b.copy()), CHANNEL), (EntityPlayerMP) p);
        }
        b.release();
    }

    // ---- shooting

    private static void shoot(EntityPlayerMP p, int seed, float yaw, float pitch, float spread, boolean aim) {
        ItemStack s = p.getHeldItemMainhand();
        GunSpec g = GunItem.of(s);
        if (g == null || !p.isEntityAlive() || p.isSpectator()) { return; }
        Shooter me = of(p);
        long now = System.nanoTime() / 1000000L;
        me.credit = Math.min(1 + 350 / g.gap(), me.credit + (now - me.last) / g.gap());
        me.last = now;
        if (me.gun != null) { if (!g.single()) { return; } stop(p, me); }
        int n = GunItem.rounds(s);
        if (me.credit < 0.98 || n <= 0) { return; }
        me.credit -= 1;
        GunItem.rounds(s, n - 1);
        spread = Math.max(Math.min(spread, g.spreadHip * 2.2F + 4), aim ? g.spreadAim : Math.min(g.spreadAim, g.spreadHip) * 0.9F);
        p.markPlayerActive();
        fire(p, p.getPositionEyes(1), GunMath.look(yaw, pitch), g, s, seed, spread, GunItems.power(s), g.damage, g.head, null, p.ping);
    }

    /** One pull of the trigger. target: only for an NPC, whom his own people do not stand in the way of. */
    static void fire(EntityLivingBase who, Vec3d eye, Vec3d dir, GunSpec g, ItemStack stack, int seed, float spread, float power, float damage, float head, EntityLivingBase target, int ping) {
        World w = who.world;
        Vec3d[] ways = GunMath.spread(dir, spread, seed, g.pellets);
        List<Vec3d> ends = new ArrayList<Vec3d>();
        List<Byte> what = new ArrayList<Byte>();
        if (g.shot != null && g.shot.blast > 0) {
            for (Vec3d d : ways) { w.spawnEntity(new EntityGunShot(w, who, eye.add(d.scale(0.4)), d, g, damage * power)); ends.add(eye.add(d.scale(3))); what.add((byte) 0); }
        } else {
            Map<EntityLivingBase, float[]> hurt = new LinkedHashMap<EntityLivingBase, float[]>();
            for (Vec3d d : ways) { trace(who, eye, d, g, damage * power, head * power, target, ping, hurt, ends, what); }
            boolean hit = false, inHead = false, dead = false;
            for (Map.Entry<EntityLivingBase, float[]> e : hurt.entrySet()) {
                EntityLivingBase v = e.getKey();
                if (!hurt(v, source(who, null, g), e.getValue()[0], dir, 0.05 + 0.006 * Math.min(25, e.getValue()[0]))) { continue; }
                hit = true; inHead |= e.getValue()[1] > 0; dead |= !v.isEntityAlive();
                if (g.burn > 0) { v.setFire(g.burn); }
                if (g.slow > 0) { v.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, g.slow, 1, false, false)); }
            }
            if (hit) { feedback(who, dead ? 2 : inHead ? 1 : 0); }
        }
        PacketBuffer b = packet(FIRED);
        b.writeInt(who.getEntityId()); b.writeByte(g.index); b.writeFloat((float) eye.x); b.writeFloat((float) eye.y); b.writeFloat((float) eye.z); b.writeByte(ends.size());
        for (int i = 0; i < ends.size(); i++) { Vec3d v = ends.get(i); b.writeFloat((float) v.x); b.writeFloat((float) v.y); b.writeFloat((float) v.z); b.writeByte(what.get(i)); }
        tell(w, eye, HEARD, who instanceof EntityPlayer ? (EntityPlayer) who : null, b);
    }

    static void feedback(Entity who, int kind) {
        if (!(who instanceof EntityPlayerMP)) { return; }
        PacketBuffer b = packet(HIT);
        b.writeByte(kind);
        channel.sendTo(new FMLProxyPacket(b, CHANNEL), (EntityPlayerMP) who);
    }

    private static final class Struck { EntityLivingBase e; double d; Vec3d at; }

    /** One pellet: through as many bodies as the gun goes through, and one thin wall, or all of them, where it does that. */
    private static void trace(EntityLivingBase who, Vec3d from, Vec3d dir, GunSpec g, float damage, float head, EntityLivingBase target, int ping, Map<EntityLivingBase, float[]> hurt, List<Vec3d> ends, List<Byte> what) {
        World w = who.world;
        double reach = Math.min(300, g.rangeEnd * 1.6), wall = Double.MAX_VALUE, end = reach;
        byte last = 0;
        RayTraceResult r = block(w, from, from.add(dir.scale(reach)));
        if (r != null) {
            end = r.hitVec.distanceTo(from); last = 1;
            if (g.through) { wall = end; end = reach; last = 0; }
            else if (g.wall > 0) {
                // Out on the other side when the wall is thin.
                for (double t = 0.2; t < 1.7; t += 0.25) {
                    Vec3d q = r.hitVec.add(dir.scale(t));
                    BlockPos c = new BlockPos(q);
                    if (w.getBlockState(c).getCollisionBoundingBox(w, c) != null) { continue; }
                    wall = end;
                    RayTraceResult n = block(w, q, from.add(dir.scale(reach)));
                    end = n == null ? reach : n.hitVec.distanceTo(from); last = (byte) (n == null ? 0 : 1);
                    break;
                }
            }
        }
        Vec3d to = from.add(dir.scale(end));
        List<Struck> on = new ArrayList<Struck>();
        double back = who instanceof EntityPlayer ? Math.min(8, 2 + ping / 50.0) : 0;
        for (Entity e : w.getEntitiesWithinAABBExcludingEntity(who, new AxisAlignedBB(from.x, from.y, from.z, to.x, to.y, to.z).grow(2.5))) {
            if (!(e instanceof EntityLivingBase) || !e.isEntityAlive() || !e.canBeCollidedWith() || e.isRidingSameEntity(who) || e instanceof EntityPlayer && ((EntityPlayer) e).isSpectator()) { continue; }
            if (target != null && e != target && who instanceof EntityNPCInterface && e instanceof EntityNPCInterface && ((EntityNPCInterface) e).faction.id == ((EntityNPCInterface) who).faction.id) { continue; }
            AxisAlignedBB box = e.getEntityBoundingBox().grow(0.08);
            Vec3d h = box.contains(from) ? from : cut(box, from, to);
            if (h == null && back > 0) {
                // Where he stood when the shooter saw him.
                Vec3d v = new Vec3d(e.posX - e.prevPosX, e.posY - e.prevPosY, e.posZ - e.prevPosZ);
                double m = v.lengthVector() * back;
                if (m > 0.05) { v = v.scale(-Math.min(2.5, m) / v.lengthVector()); for (double k = 0.34; h == null && k < 1.1; k += 0.33) { h = cut(box.offset(v.scale(k)), from, to); } }
            }
            if (h == null) { continue; }
            Struck s = new Struck();
            s.e = (EntityLivingBase) e; s.at = h; s.d = h.distanceTo(from);
            on.add(s);
        }
        Collections.sort(on, new Comparator<Struck>() { @Override public int compare(Struck a, Struck b) { return Double.compare(a.d, b.d); } });
        int left = g.pierce;
        float k = 1;
        for (Struck s : on) {
            float f = k * g.left(s.d) * (s.d > wall ? g.wall : 1);
            boolean top = target == null && s.at.y > s.e.getEntityBoundingBox().minY + s.e.height * 0.8 && s.e.height > 1.2F * s.e.width;
            float[] v = hurt.get(s.e);
            if (v == null) { hurt.put(s.e, v = new float[2]); }
            v[0] += f * (top ? head : damage);
            if (top) { v[1] = 1; }
            if (left-- <= 0) { to = s.at; last = 2; break; }
            k *= 0.8F;
        }
        ends.add(to);
        what.add(last);
    }

    private static Vec3d cut(AxisAlignedBB b, Vec3d from, Vec3d to) { RayTraceResult r = b.calculateIntercept(from, to); return r == null ? null : r.hitVec; }

    /** The first thing a bullet does not go through: grass, water and the like it does. */
    public static RayTraceResult block(World w, Vec3d a, Vec3d b) { return w.rayTraceBlocks(a, b, false, true, false); }

    // ---- damage

    private static final class Source extends EntityDamageSourceIndirect {
        private final GunSpec gun;
        Source(Entity shot, Entity who, GunSpec g) { super("rwgun", shot, who); gun = g; }
        @Override public ITextComponent getDeathMessage(EntityLivingBase dead) {
            Entity by = getTrueSource();
            ITextComponent t = new TextComponentString("").appendSibling(dead.getDisplayName());
            return by == null || by == dead ? t.appendText(" was too close to a " + gun.name) : t.appendText(gun.shot != null && gun.shot.blast > 0 ? " was blown up by " : " was shot by ").appendSibling(by.getDisplayName()).appendText(" with a " + gun.name);
        }
    }

    static DamageSource source(Entity who, Entity shot, GunSpec g) {
        DamageSource s = new Source(shot == null ? who : shot, who, g).setProjectile();
        if (shot != null) { s.setExplosion(); }
        return s;
    }

    /** Every bullet counts, no half second without harm after a hit, and it pushes less than a sword. */
    static boolean hurt(EntityLivingBase v, DamageSource by, float damage, Vec3d dir, double push) {
        double x = v.motionX, y = v.motionY, z = v.motionZ;
        boolean moved = v.velocityChanged;
        v.hurtResistantTime = 0;
        if (!v.attackEntityFrom(by, damage)) { return false; }
        push *= 1 - Math.min(1, v.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.KNOCKBACK_RESISTANCE).getAttributeValue());
        v.motionX = x + dir.x * push; v.motionY = y + (push > 0.3 ? Math.max(0, dir.y) * push : 0); v.motionZ = z + dir.z * push;
        // A player moves himself; only a blast throws him.
        v.velocityChanged = v instanceof EntityPlayer ? moved || push > 0.3 : true;
        return true;
    }

    /** An explosion: most in the middle, less behind a wall, half for him who fired it. It breaks no blocks. */
    static void blast(World w, Vec3d at, GunSpec g, float damage, Entity who, Entity shot, Entity struck) {
        float radius = g.shot.blast;
        boolean hit = false, dead = false;
        for (Entity e : w.getEntitiesWithinAABBExcludingEntity(shot, new AxisAlignedBB(at.x, at.y, at.z, at.x, at.y, at.z).grow(radius))) {
            if (!(e instanceof EntityLivingBase) || !e.isEntityAlive()) { continue; }
            AxisAlignedBB b = e.getEntityBoundingBox();
            Vec3d near = new Vec3d(Math.max(b.minX, Math.min(b.maxX, at.x)), Math.max(b.minY, Math.min(b.maxY, at.y)), Math.max(b.minZ, Math.min(b.maxZ, at.z)));
            float f = e == struck ? 1 : GunMath.blast(near.distanceTo(at), radius) * Math.max(0.1F, w.getBlockDensity(at, b));
            if (f <= 0) { continue; }
            if (e == who) { f *= 0.5F; }
            Vec3d d = new Vec3d((b.minX + b.maxX) / 2, (b.minY + b.maxY) / 2, (b.minZ + b.maxZ) / 2).subtract(at);
            d = d.lengthVector() < 0.01 ? new Vec3d(0, 1, 0) : d.normalize().addVector(0, 0.35, 0);
            if (hurt((EntityLivingBase) e, source(who, shot, g), damage * f, d, 0.35 + 0.55 * f) && e != who) { hit = true; dead |= !e.isEntityAlive(); }
        }
        if (hit) { feedback(who, dead ? 2 : 0); }
        PacketBuffer b = packet(BLAST);
        b.writeFloat((float) at.x); b.writeFloat((float) at.y); b.writeFloat((float) at.z); b.writeFloat(radius);
        tell(w, at, HEARD, null, b);
    }

    // ---- reloading

    private static int items(EntityPlayer p, Item i) { int n = 0; for (int k = 0; k < p.inventory.getSizeInventory(); k++) { ItemStack s = p.inventory.getStackInSlot(k); if (s.getItem() == i) { n += s.getCount(); } } return n; }
    /** Rounds he carries for the gun in his hand, a great many in creative mode. Also for the client's counter. */
    public static int carried(EntityPlayer p, GunSpec g, ItemStack s) { return p.capabilities.isCreativeMode ? 9999 : GunItem.loose(s) + g.perItem * items(p, GunItems.ammo(g.ammo)); }

    private static void reload(EntityPlayerMP p) {
        ItemStack s = p.getHeldItemMainhand();
        GunSpec g = GunItem.of(s);
        Shooter me = of(p);
        if (g == null || me.gun != null || !p.isEntityAlive()) { return; }
        int n = GunItem.rounds(s);
        if (n >= g.magazine || carried(p, g, s) <= 0) { return; }
        me.gun = g; me.slot = p.inventory.currentItem; me.at = 0; me.filled = false; me.loaded = 0;
        me.length = g.single() ? 0 : g.reloadAnim.length(g.reload, n == 0);
        reloads(p, g, true, n == 0);
    }
    private static void reloads(EntityPlayerMP p, GunSpec g, boolean on, boolean empty) {
        PacketBuffer b = packet(RELOADS);
        b.writeInt(p.getEntityId()); b.writeByte(g.index); b.writeBoolean(on); b.writeBoolean(empty);
        tell(p.world, p.getPositionVector(), 48, p, b);
    }
    private static void stop(EntityPlayerMP p, Shooter me) { if (me.gun != null) { reloads(p, me.gun, false, false); me.gun = null; } }

    private static void fill(EntityPlayerMP p, ItemStack s, GunSpec g, int most) {
        int n = GunItem.rounds(s), lacks = Math.min(most, g.magazine - n);
        if (p.capabilities.isCreativeMode) { GunItem.rounds(s, n + lacks); return; }
        Item i = GunItems.ammo(g.ammo);
        int[] l = GunMath.load(lacks, GunItem.loose(s), g.perItem, items(p, i));
        GunItem.rounds(s, n + l[0]);
        GunItem.loose(s, l[2]);
        for (int k = 0, use = l[1]; k < p.inventory.getSizeInventory() && use > 0; k++) { ItemStack a = p.inventory.getStackInSlot(k); if (a.getItem() == i) { int t = Math.min(use, a.getCount()); a.shrink(t); use -= t; } }
        p.inventory.markDirty();
    }

    @SubscribeEvent public void tick(TickEvent.PlayerTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END || ev.player.world.isRemote) { return; }
        Shooter me = SHOOTERS.get(ev.player);
        if (me == null || me.gun == null) { return; }
        EntityPlayerMP p = (EntityPlayerMP) ev.player;
        ItemStack s = p.getHeldItemMainhand();
        GunSpec g = me.gun;
        if (GunItem.of(s) != g || p.inventory.currentItem != me.slot || !p.isEntityAlive()) { stop(p, me); return; }
        me.at += 0.05F;
        if (g.single()) {
            float t = me.at - g.reloadAnim.in;
            if (t >= (me.loaded + g.reloadAnim.fill) * g.reload) {
                me.loaded++;
                fill(p, s, g, 1);
                if (GunItem.rounds(s) >= g.magazine || carried(p, g, s) <= 0) { stop(p, me); }
            }
            return;
        }
        if (!me.filled && me.at >= g.reload * g.reloadAnim.fill) { me.filled = true; fill(p, s, g, g.magazine); }
        if (me.at >= me.length - 0.12F) { stop(p, me); }
    }

    // ---- hands and NPCs

    /** Both hands are on the gun: what the left one holds is not placed or used while he aims. */
    @SubscribeEvent public void block(PlayerInteractEvent.RightClickBlock ev) { if (ev.getHand() == EnumHand.OFF_HAND && GunItem.in(ev.getEntityPlayer()) != null) { ev.setCanceled(true); } }
    @SubscribeEvent public void item(PlayerInteractEvent.RightClickItem ev) { if (ev.getHand() == EnumHand.OFF_HAND && GunItem.in(ev.getEntityPlayer()) != null) { ev.setCanceled(true); } }
    @SubscribeEvent public void dig(PlayerInteractEvent.LeftClickBlock ev) { if (GunItem.in(ev.getEntityPlayer()) != null) { ev.setCanceled(true); } }

    @SubscribeEvent public void npc(LivingEvent.LivingUpdateEvent ev) {
        if (ev.getEntityLiving() instanceof EntityNPCInterface && ev.getEntityLiving().ticksExisted % 20 == 0 && !ev.getEntityLiving().world.isRemote) { GunNpc.arm((EntityNPCInterface) ev.getEntityLiving()); }
    }
}
